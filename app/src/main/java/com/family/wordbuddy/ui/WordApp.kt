package com.family.wordbuddy.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.family.wordbuddy.data.WordRepository

enum class StudyMode(val label: String) {
    CARD("카드로 외우기"),
    MEANING("뜻 고르기"),
    WORD("단어 고르기"),
    SPELL("철자 쓰기"),
}

sealed interface Screen {
    data object Home : Screen
    data class Import(val editSetId: String? = null) : Screen
    /** setId 가 null 이면 '오늘의 복습' */
    data class Detail(val setId: String?) : Screen
    data class Study(val mode: StudyMode, val wordIds: List<String>, val title: String) : Screen
}

@Composable
fun WordApp(repo: WordRepository, speaker: Speaker) {
    var stack by remember { mutableStateOf(listOf<Screen>(Screen.Home)) }

    val push: (Screen) -> Unit = { stack = stack + it }
    val pop: () -> Unit = { if (stack.size > 1) stack = stack.dropLast(1) }
    val replace: (Screen) -> Unit = { stack = stack.dropLast(1) + it }

    BackHandler(enabled = stack.size > 1) { pop() }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
            val screen = stack.last()
            key(stack.size, screen) {
                when (screen) {
                    Screen.Home -> HomeScreen(
                        repo = repo,
                        speaker = speaker,
                        onImport = { push(Screen.Import()) },
                        onOpenSet = { push(Screen.Detail(it)) },
                        onReview = { push(Screen.Detail(null)) },
                    )

                    is Screen.Import -> ImportScreen(
                        repo = repo,
                        editSetId = screen.editSetId,
                        onBack = pop,
                        onSaved = { id ->
                            if (screen.editSetId == null) replace(Screen.Detail(id)) else pop()
                        },
                    )

                    is Screen.Detail -> DetailScreen(
                        repo = repo,
                        speaker = speaker,
                        setId = screen.setId,
                        onBack = pop,
                        onEdit = { push(Screen.Import(it)) },
                        onStudy = { mode, ids, title -> push(Screen.Study(mode, ids, title)) },
                    )

                    is Screen.Study -> StudyScreen(
                        repo = repo,
                        speaker = speaker,
                        screen = screen,
                        onExit = pop,
                    )
                }
            }
        }
    }
}
