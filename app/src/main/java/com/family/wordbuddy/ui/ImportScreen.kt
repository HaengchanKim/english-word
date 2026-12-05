package com.family.wordbuddy.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.family.wordbuddy.data.WordInput
import com.family.wordbuddy.data.WordRepository
import com.family.wordbuddy.ocr.MeaningTranslator
import com.family.wordbuddy.ocr.WordExtractor
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class EditItem(
    val key: Long,
    val id: String?,
    val en: String,
    val ko: String,
    val checked: Boolean = true,
    val autoKo: Boolean = false,
)

private var keyCounter = 0L
private fun nextKey(): Long = ++keyCounter

@Composable
fun ImportScreen(
    repo: WordRepository,
    editSetId: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val editing = remember { editSetId?.let { id -> repo.sets.find { it.id == id } } }

    var title by remember {
        mutableStateOf(editing?.title ?: SimpleDateFormat("M월 d일 단어", Locale.KOREA).format(Date()))
    }
    val words = remember {
        mutableStateListOf<EditItem>().apply {
            editing?.words?.forEach { add(EditItem(nextKey(), it.id, it.en, it.ko)) }
        }
    }
    var busy by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var pendingPhoto by rememberSaveable { mutableStateOf<String?>(null) }

    fun update(key: Long, change: (EditItem) -> EditItem) {
        val i = words.indexOfFirst { it.key == key }
        if (i >= 0) words[i] = change(words[i])
    }

    suspend fun fillMeanings() {
        val targets = words.filter { it.ko.isBlank() && it.en.isNotBlank() }.map { it.key }
        if (targets.isEmpty()) return
        busy = "뜻을 찾는 중… (처음 한 번은 번역 자료를 내려받느라 조금 걸려요)"
        try {
            MeaningTranslator.prepare()
            for (k in targets) {
                val item = words.firstOrNull { it.key == k } ?: continue
                val ko = MeaningTranslator.translate(item.en)
                update(k) { it.copy(ko = ko, autoKo = true) }
            }
        } catch (e: Exception) {
            message = "뜻 자동 채우기에 실패했어요. 인터넷 연결을 확인한 뒤 '뜻 자동 채우기'를 다시 눌러 주세요."
        } finally {
            busy = null
        }
    }

    fun runOcr(uris: List<Uri>) {
        scope.launch {
            val existing = words.map { it.en.lowercase() }.toMutableSet()
            var found = 0
            try {
                uris.forEachIndexed { index, uri ->
                    busy = "사진 ${index + 1}/${uris.size} 읽는 중…"
                    val pairs = WordExtractor.extract(context, uri)
                    for ((en, ko) in pairs) {
                        if (existing.add(en.lowercase())) {
                            words.add(EditItem(nextKey(), null, en, ko))
                            found++
                        }
                    }
                }
                message = if (found == 0) {
                    "단어를 찾지 못했어요. 글씨가 크고 반듯하게 보이도록 다시 찍어 주세요."
                } else {
                    "단어 ${found}개를 찾았어요! 잘못 읽힌 글자는 고치고, 필요 없는 줄은 체크를 풀어 주세요."
                }
                busy = null
                fillMeanings()
            } catch (e: Exception) {
                message = "사진을 읽지 못했어요. (${e.message ?: "알 수 없는 오류"})"
            } finally {
                busy = null
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val p = pendingPhoto
        if (ok && p != null) runOcr(listOf(Uri.parse(p)))
    }
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) runOcr(uris)
    }

    fun takePhoto() {
        try {
            val dir = File(context.cacheDir, "photos").apply { mkdirs() }
            val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            pendingPhoto = uri.toString()
            cameraLauncher.launch(uri)
        } catch (e: Exception) {
            message = "카메라를 열지 못했어요. '앨범에서 고르기'를 이용해 주세요."
        }
    }

    val isBusy = busy != null
    val checkedCount = words.count { it.checked && it.en.isNotBlank() }

    Column(Modifier.fillMaxSize()) {
        Header(if (editing != null) "단어장 고치기" else "사진으로 단어 추가", onBack)

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("단어장 이름") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton("📷 사진 찍기", { takePhoto() }, Modifier.weight(1f), enabled = !isBusy)
                    BigButton(
                        "🖼️ 앨범에서",
                        {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        Modifier.weight(1f),
                        color = BlueMain,
                        enabled = !isBusy,
                    )
                }
                if (words.isEmpty() && !isBusy) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "💡 단어 목록이 화면에 꽉 차고 글씨가 반듯하게 보이도록 찍으면 더 잘 읽어요. 앨범에서는 여러 장을 한 번에 고를 수 있어요.",
                        fontSize = 15.sp,
                        color = Color.Gray,
                        lineHeight = 22.sp,
                    )
                }
            }

            busy?.let { b ->
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(b, fontSize = 16.sp)
                    }
                }
            }

            message?.let { m ->
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1)),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(m, Modifier.padding(12.dp), fontSize = 15.sp, lineHeight = 22.sp)
                    }
                }
            }

            if (words.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("단어 ${words.size}개", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (words.any { it.ko.isBlank() }) {
                            TextButton(onClick = { scope.launch { fillMeanings() } }, enabled = !isBusy) {
                                Text("뜻 자동 채우기")
                            }
                        }
                    }
                }
            }

            items(words, key = { it.key }) { item ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (item.checked) Color.White else Color(0xFFF0F0F0)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = item.checked, onCheckedChange = { c -> update(item.key) { it.copy(checked = c) } })
                        Column(Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = item.en,
                                onValueChange = { v -> update(item.key) { it.copy(en = v) } },
                                label = { Text("영어") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = item.ko,
                                onValueChange = { v -> update(item.key) { it.copy(ko = v, autoKo = false) } },
                                label = { Text(if (item.autoKo) "뜻 (자동 번역이라 확인해 주세요)" else "뜻") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        TextButton(onClick = { words.removeAll { it.key == item.key } }, enabled = !isBusy) {
                            Text("삭제", color = WrongColor)
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { words.add(EditItem(nextKey(), null, "", "")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("＋ 단어 직접 추가", fontSize = 16.sp)
                }
            }
        }

        BigButton(
            text = if (checkedCount > 0) "저장하기 (${checkedCount}개)" else "저장하기",
            onClick = {
                val chosen = words.filter { it.checked && it.en.isNotBlank() }
                if (chosen.isEmpty()) {
                    message = "저장할 단어가 없어요. 사진을 찍거나 단어를 직접 추가해 주세요."
                } else {
                    val inputs = chosen.map { WordInput(it.id, it.en.trim(), it.ko.trim()) }
                    val id = if (editing != null) {
                        repo.updateSet(editing.id, title, inputs)
                        editing.id
                    } else {
                        repo.addSet(title, inputs)
                    }
                    onSaved(id)
                }
            },
            enabled = !isBusy,
            modifier = Modifier.padding(16.dp),
        )
    }
}
