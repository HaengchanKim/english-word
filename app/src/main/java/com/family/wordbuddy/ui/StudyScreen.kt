package com.family.wordbuddy.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.family.wordbuddy.data.Word
import com.family.wordbuddy.data.WordRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PRAISE = listOf("잘했어요! 🎉", "정답! 👏", "대단해요! 🌟", "완벽해요! 💯", "멋져요! 😎")

@Composable
fun StudyScreen(repo: WordRepository, speaker: Speaker, screen: Screen.Study, onExit: () -> Unit) {
    val words = remember {
        val all = repo.allWords().associateBy { it.id }
        screen.wordIds.mapNotNull { all[it] }.filter { it.ko.isNotBlank() }
    }
    val pool = remember { repo.allWords().filter { it.ko.isNotBlank() && it.en.isNotBlank() } }

    Column(Modifier.fillMaxSize()) {
        Header("${screen.mode.label} | ${screen.title}", onExit)

        val needsChoices = screen.mode == StudyMode.MEANING || screen.mode == StudyMode.WORD
        val distinctKeys = if (screen.mode == StudyMode.MEANING) pool.map { it.ko }.distinct().size else pool.map { it.en.lowercase() }.distinct().size
        if (needsChoices && distinctKeys < 2) {
            CenterMessage("보기를 만들려면 단어가 2개 이상 필요해요.\n단어를 더 추가해 주세요.")
            return@Column
        }

        StudyRound(
            initial = words,
            onRecord = { w, ok -> repo.recordAnswer(w.id, ok) },
            onExit = onExit,
        ) { word, onAnswer ->
            when (screen.mode) {
                StudyMode.CARD -> FlashCard(word, speaker, onAnswer)
                StudyMode.MEANING -> ChoiceQuestion(word, pool, true, speaker, onAnswer)
                StudyMode.WORD -> ChoiceQuestion(word, pool, false, speaker, onAnswer)
                StudyMode.SPELL -> SpellQuestion(word, speaker, onAnswer)
            }
        }
    }
}

@Composable
private fun CenterMessage(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 18.sp, textAlign = TextAlign.Center, lineHeight = 28.sp)
    }
}

/** 한 판(라운드)의 진행, 점수, 결과 화면, 틀린 단어 다시 풀기를 맡습니다. */
@Composable
private fun StudyRound(
    initial: List<Word>,
    onRecord: (Word, Boolean) -> Unit,
    onExit: () -> Unit,
    question: @Composable (Word, (Boolean) -> Unit) -> Unit,
) {
    var round by remember { mutableStateOf(initial.shuffled()) }
    var roundNo by remember { mutableIntStateOf(0) }
    var index by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    val wrong = remember { mutableStateListOf<Word>() }

    if (round.isEmpty()) {
        CenterMessage("공부할 단어가 없어요.")
        return
    }

    if (index >= round.size) {
        ResultView(
            correct = correct,
            total = round.size,
            wrong = wrong.toList(),
            onRetryWrong = {
                round = wrong.toList().shuffled()
                wrong.clear()
                correct = 0
                index = 0
                roundNo++
            },
            onRetryAll = {
                round = initial.shuffled()
                wrong.clear()
                correct = 0
                index = 0
                roundNo++
            },
            onExit = onExit,
        )
        return
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        LinearProgressIndicator(
            progress = { index.toFloat() / round.size },
            modifier = Modifier.fillMaxWidth().height(10.dp),
            color = GreenMain,
        )
        Text(
            "${index + 1} / ${round.size}   맞힌 개수 $correct",
            fontSize = 15.sp,
            color = Color.Gray,
            modifier = Modifier.padding(vertical = 6.dp),
        )
        val current = round[index]
        key(roundNo, index) {
            question(current) { ok ->
                onRecord(current, ok)
                if (ok) correct++ else wrong.add(current)
                index++
            }
        }
    }
}

@Composable
private fun ResultView(
    correct: Int,
    total: Int,
    wrong: List<Word>,
    onRetryWrong: () -> Unit,
    onRetryAll: () -> Unit,
    onExit: () -> Unit,
) {
    val rate = if (total == 0) 0 else correct * 100 / total
    val (emoji, msg) = when {
        rate == 100 -> "🏆" to "모두 맞혔어요! 최고예요!"
        rate >= 80 -> "🎉" to "아주 잘했어요!"
        rate >= 50 -> "👍" to "좋아요, 조금만 더 해 봐요!"
        else -> "💪" to "괜찮아요, 다시 하면 더 잘할 수 있어요!"
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(emoji, fontSize = 72.sp)
        Text(msg, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text("$total 문제 중 ${correct}개 정답 (${rate}점)", fontSize = 18.sp)
        if (wrong.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEEEE)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("다시 볼 단어", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    wrong.forEach { w ->
                        Text("${w.en}  →  ${w.ko}", fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            BigButton("틀린 단어만 다시 하기", onRetryWrong, color = OrangeMain)
        }
        BigButton("처음부터 다시 하기", onRetryAll, color = BlueMain)
        BigButton("끝내기", onExit)
    }
}

// ---------------- 카드로 외우기 ----------------

@Composable
private fun FlashCard(word: Word, speaker: Speaker, onAnswer: (Boolean) -> Unit) {
    var flipped by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { speaker.speak(word.en) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = if (flipped) Color(0xFFEFF8EA) else Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp).clickable { flipped = !flipped },
        ) {
            Column(
                Modifier.fillMaxWidth().heightIn(min = 260.dp).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(word.en, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                if (flipped) {
                    Text(word.ko, fontSize = 26.sp, textAlign = TextAlign.Center, color = GreenMain)
                } else {
                    Text("👆 카드를 누르면 뜻이 보여요", fontSize = 16.sp, color = Color.Gray)
                }
            }
        }
        SpeakButton { speaker.speak(word.en) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigButton("😅 아직 몰라요", { onAnswer(false) }, Modifier.weight(1f), WrongColor)
            BigButton("😎 알아요", { onAnswer(true) }, Modifier.weight(1f), RightColor)
        }
    }
}

// ---------------- 뜻 고르기 / 단어 고르기 ----------------

@Composable
private fun ChoiceQuestion(
    word: Word,
    pool: List<Word>,
    askMeaning: Boolean,
    speaker: Speaker,
    onAnswer: (Boolean) -> Unit,
) {
    fun keyOf(w: Word): String = if (askMeaning) w.ko else w.en
    fun same(a: Word, b: Word): Boolean =
        if (askMeaning) a.ko == b.ko else a.en.equals(b.en, ignoreCase = true)

    val options = remember {
        val others = pool.filter { !same(it, word) }.distinctBy { keyOf(it).lowercase() }.shuffled().take(3)
        (others + word).shuffled()
    }
    var picked by remember { mutableStateOf<Word?>(null) }
    val scope = rememberCoroutineScope()
    val praise = remember { PRAISE.random() }

    LaunchedEffect(Unit) { if (askMeaning) speaker.speak(word.en) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            if (askMeaning) "이 단어의 뜻은?" else "이 뜻을 가진 영어 단어는?",
            fontSize = 17.sp,
            color = Color.Gray,
        )
        Text(
            if (askMeaning) word.en else word.ko,
            fontSize = if (askMeaning) 38.sp else 28.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
        )
        if (askMeaning) SpeakButton { speaker.speak(word.en) }
        Spacer(Modifier.height(8.dp))

        options.forEach { opt ->
            val isAnswer = same(opt, word)
            val p = picked
            val color = when {
                p == null -> Color.White
                isAnswer -> Color(0xFFCFF5DA)
                opt === p -> Color(0xFFFFD6D6)
                else -> Color.White
            }
            Button(
                onClick = {
                    if (picked == null) {
                        picked = opt
                        if (isAnswer) {
                            speaker.speak(word.en)
                            scope.launch {
                                delay(900)
                                onAnswer(true)
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.Black),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
            ) {
                Text(keyOf(opt), fontSize = 20.sp, textAlign = TextAlign.Center)
            }
        }

        val p = picked
        if (p != null) {
            if (same(p, word)) {
                Text(praise, fontSize = 22.sp, color = RightColor, fontWeight = FontWeight.Bold)
            } else {
                Text("아쉬워요! 정답은 \"${keyOf(word)}\"", fontSize = 19.sp, color = WrongColor, fontWeight = FontWeight.Bold)
                Text("${word.en} = ${word.ko}", fontSize = 17.sp)
                BigButton("다음 ›", { onAnswer(false) }, color = OrangeMain)
            }
        }
    }
}

// ---------------- 철자 쓰기 ----------------

// 철자 비교: 대소문자와 ~ [ ] 같은 기호는 무시합니다. (예: "keep on ~ing" 은 "keep on ing" 로 써도 정답)
private fun normalize(s: String): String =
    s.lowercase().replace('’', '\'').replace(Regex("[^a-z' ]"), " ").replace(Regex("\\s+"), " ").trim()

private fun hintPattern(answer: String, shown: Int): String =
    answer.mapIndexed { i, c ->
        when {
            c == ' ' -> "  "
            i < shown || !c.isLetter() -> c.toString()
            else -> "_"
        }
    }.joinToString(" ")

@Composable
private fun SpellQuestion(word: Word, speaker: Speaker, onAnswer: (Boolean) -> Unit) {
    var input by remember { mutableStateOf("") }
    var shown by remember { mutableIntStateOf(1) }
    var result by remember { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val praise = remember { PRAISE.random() }

    LaunchedEffect(Unit) {
        speaker.speak(word.en)
        try {
            focus.requestFocus()
        } catch (e: Exception) {
        }
    }

    fun check() {
        if (result != null || input.isBlank()) return
        val ok = normalize(input) == normalize(word.en)
        result = ok
        speaker.speak(word.en)
        if (ok) {
            scope.launch {
                delay(1000)
                onAnswer(true)
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Text("뜻을 보고 영어로 써 보세요", fontSize = 17.sp, color = Color.Gray)
        Text(word.ko, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        SpeakButton { speaker.speak(word.en) }
        Text(
            hintPattern(word.en, shown),
            fontSize = 26.sp,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.Center,
        )
        OutlinedTextField(
            value = input,
            onValueChange = { if (result == null) input = it },
            singleLine = true,
            label = { Text("영어 단어") },
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 24.sp),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { check() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )

        when (result) {
            null -> {
                BigButton("확인", { check() }, enabled = input.isNotBlank())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = { if (shown < word.en.length) shown++ },
                        enabled = shown < word.en.length,
                    ) { Text("💡 글자 하나 더 보기", fontSize = 16.sp) }
                    TextButton(onClick = {
                        result = false
                        speaker.speak(word.en)
                    }) { Text("🙋 모르겠어요", fontSize = 16.sp) }
                }
            }
            true -> Text(praise, fontSize = 24.sp, color = RightColor, fontWeight = FontWeight.Bold)
            false -> {
                Text("정답은", fontSize = 16.sp, color = Color.Gray)
                Text(word.en, fontSize = 34.sp, color = WrongColor, fontWeight = FontWeight.ExtraBold)
                if (input.isNotBlank()) Text("내가 쓴 답: $input", fontSize = 16.sp, color = Color.Gray)
                BigButton("다음 ›", { onAnswer(false) }, color = OrangeMain)
            }
        }
    }
}
