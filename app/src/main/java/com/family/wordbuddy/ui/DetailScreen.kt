package com.family.wordbuddy.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.family.wordbuddy.data.Word
import com.family.wordbuddy.data.WordRepository

@Composable
fun DetailScreen(
    repo: WordRepository,
    speaker: Speaker,
    setId: String?,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onStudy: (StudyMode, List<String>, String) -> Unit,
) {
    val set = setId?.let { id -> repo.sets.find { it.id == id } }
    val reviewSnapshot = remember { if (setId == null) repo.dueWords() else emptyList() }

    if (setId != null && set == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    // 복습 화면은 처음 들어올 때의 목록을 쓰되, 학습 기록은 최신 값으로 보여 줍니다.
    val words: List<Word> = if (set != null) {
        set.words
    } else {
        val latest = repo.allWords().associateBy { it.id }
        reviewSnapshot.mapNotNull { latest[it.id] }
    }
    val title = set?.title ?: "오늘의 복습"
    val studyable = words.filter { it.ko.isNotBlank() }
    val ids = studyable.map { it.id }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Header(title, onBack) {
            if (set != null) {
                TextButton(onClick = { onEdit(set.id) }) { Text("고치기") }
                TextButton(onClick = { confirmDelete = true }) { Text("삭제", color = WrongColor) }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                val mastered = words.count { it.mastered }
                Text(
                    "단어 ${words.size}개 중 ${mastered}개를 외웠어요",
                    fontSize = 16.sp,
                    color = Color.Gray,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigButton("🃏 카드 외우기", { onStudy(StudyMode.CARD, ids, title) }, Modifier.weight(1f), GreenMain, ids.isNotEmpty())
                        BigButton("✅ 뜻 고르기", { onStudy(StudyMode.MEANING, ids, title) }, Modifier.weight(1f), BlueMain, ids.isNotEmpty())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigButton("🔤 단어 고르기", { onStudy(StudyMode.WORD, ids, title) }, Modifier.weight(1f), OrangeMain, ids.isNotEmpty())
                        BigButton("✏️ 철자 쓰기", { onStudy(StudyMode.SPELL, ids, title) }, Modifier.weight(1f), PurpleMain, ids.isNotEmpty())
                    }
                }
            }

            if (words.size != studyable.size) {
                item {
                    Text(
                        "뜻이 비어 있는 단어 ${words.size - studyable.size}개는 학습에서 빠져요. '고치기'에서 뜻을 넣어 주세요.",
                        fontSize = 14.sp,
                        color = WrongColor,
                    )
                }
            }

            items(words, key = { it.id }) { w ->
                WordRow(w) { speaker.speak(w.en) }
            }
        }
    }

    if (confirmDelete && set != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("단어장 삭제") },
            text = { Text("'${set.title}' 단어장과 학습 기록을 지울까요? 되돌릴 수 없어요.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    repo.deleteSet(set.id)
                    onBack()
                }) { Text("삭제", color = WrongColor) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("취소") }
            },
        )
    }
}

@Composable
private fun WordRow(w: Word, onSpeak: () -> Unit) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(w.en, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(w.ko.ifBlank { "(뜻 없음)" }, fontSize = 16.sp, color = Color.DarkGray)
            }
            Text(
                when {
                    w.mastered -> "✅"
                    w.lastReviewed == 0L -> "🆕"
                    else -> "⭐".repeat(w.box.coerceIn(0, 3)).ifEmpty { "💦" }
                },
                fontSize = 16.sp,
                modifier = Modifier.padding(end = 6.dp),
            )
            TextButton(onClick = onSpeak) { Text("🔊", fontSize = 22.sp) }
        }
    }
}
