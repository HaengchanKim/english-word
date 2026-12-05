package com.family.wordbuddy.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.family.wordbuddy.data.WordRepository
import com.family.wordbuddy.data.WordSet
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    repo: WordRepository,
    speaker: Speaker,
    onImport: () -> Unit,
    onOpenSet: (String) -> Unit,
    onReview: () -> Unit,
) {
    val sets = repo.sets.sortedByDescending { it.createdAt }
    val dueCount = repo.dueWords().size
    val streak = repo.streak()
    val todayCount = repo.todayCount()
    val todayCorrect = repo.todayCorrect()

    val appContext = LocalContext.current
    var importMsg by remember { mutableStateOf<String?>(null) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importMsg = try {
                val text = appContext.contentResolver.openInputStream(uri)!!.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val (newSets, added) = repo.importJson(text)
                if (added == 0) "새로 추가할 단어가 없어요. (이미 모두 들어 있어요)"
                else "단어장 ${newSets}개를 새로 만들고, 단어 ${added}개를 추가했어요!"
            } catch (e: Exception) {
                "단어장 파일을 읽지 못했어요. 쑥쑥 영단어용 .json 파일인지 확인해 주세요."
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("쑥쑥 영단어 🌱", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Text("사진 찍고, 듣고, 맞히면서 외워요!", fontSize = 16.sp, color = Color.Gray)
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF4E8)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("🔥 연속 ${streak}일째", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (todayCount == 0) "오늘은 아직 공부를 시작하지 않았어요"
                            else "오늘 ${todayCount}문제 풀고 ${todayCorrect}개 맞혔어요",
                            fontSize = 16.sp,
                        )
                    }
                    Text(if (todayCount >= 30) "🏆" else if (todayCount > 0) "👍" else "💪", fontSize = 40.sp)
                }
            }
        }

        if (speaker.englishMissing) {
            item {
                val context = LocalContext.current
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEEEE)),
                    modifier = Modifier.fillMaxWidth().clickable { speaker.openInstall(context) },
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("🔇 미국 영어 음성이 없어요", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "여기를 눌러 영어(미국) 음성 데이터를 설치해 주세요. 설치 후 앱을 다시 열면 원어민 발음으로 읽어 줘요.",
                            fontSize = 15.sp,
                        )
                    }
                }
            }
        }

        item { BigButton("📸 사진으로 단어 추가", onImport) }

        item {
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("📂 단어장 파일 가져오기", fontSize = 17.sp)
            }
            importMsg?.let { m ->
                Spacer(Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1)),
                    modifier = Modifier.fillMaxWidth().clickable { importMsg = null },
                ) {
                    Text(m, Modifier.padding(12.dp), fontSize = 15.sp)
                }
            }
        }

        if (dueCount > 0) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F0FF)),
                    modifier = Modifier.fillMaxWidth().clickable { onReview() },
                ) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("⏰ 오늘의 복습", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text("다시 볼 때가 된 단어 ${dueCount}개", fontSize = 16.sp)
                        }
                        Text("시작 ›", fontSize = 18.sp, color = BlueMain, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Text("내 단어장", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
        }

        if (sets.isEmpty()) {
            item {
                Text(
                    "아직 단어장이 없어요.\n학교나 학원 단어 시험 범위를 사진으로 찍어서 추가해 보세요.",
                    fontSize = 16.sp,
                    color = Color.Gray,
                    lineHeight = 24.sp,
                )
            }
        }

        items(sets, key = { it.id }) { set ->
            SetCard(set) { onOpenSet(set.id) }
        }
    }
}

@Composable
private fun SetCard(set: WordSet, onClick: () -> Unit) {
    val total = set.words.size
    val mastered = set.words.count { it.mastered }
    val date = SimpleDateFormat("M월 d일", Locale.KOREA).format(Date(set.createdAt))
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(set.title, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("$date 추가 | 단어 ${total}개 | 외운 단어 ${mastered}개", fontSize = 14.sp, color = Color.Gray)
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { if (total == 0) 0f else mastered.toFloat() / total },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = GreenMain,
            )
        }
    }
}
