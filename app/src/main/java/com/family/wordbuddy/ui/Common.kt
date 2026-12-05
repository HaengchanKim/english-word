package com.family.wordbuddy.ui

import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

val GreenMain = Color(0xFF2E9E5B)
val OrangeMain = Color(0xFFFF8A3D)
val BlueMain = Color(0xFF3D7BFF)
val PurpleMain = Color(0xFF8E5CF7)
val RightColor = Color(0xFF2EAD5B)
val WrongColor = Color(0xFFE5484D)

@Composable
fun WordTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = GreenMain,
            secondary = OrangeMain,
            tertiary = BlueMain,
            background = Color(0xFFF6FAF3),
            surface = Color.White,
            surfaceVariant = Color(0xFFEAF4E4),
        ),
        content = content,
    )
}

/**
 * 영어 발음 읽어주기.
 * 폰의 기본 음성이 한국어이면 영어를 한국어 음성으로 읽어 버리므로,
 * 미국 영어(en-US) 음성을 직접 골라서 씁니다. 구글 음성 엔진이 있으면 그것을 우선 사용합니다.
 * 미국 영어 음성이 없으면 한국어 음성으로 대신 읽지 않고, 설치 안내를 띄웁니다.
 */
class Speaker(context: Context) : TextToSpeech.OnInitListener {
    private var ready = false

    /** 미국 영어 음성을 찾지 못했을 때 true (홈 화면에 설치 안내 표시) */
    var englishMissing by mutableStateOf(false)
        private set

    /** 지금 쓰는 음성 이름 (확인용) */
    var voiceName by mutableStateOf("")
        private set

    private val tts: TextToSpeech = createTts(context)

    private fun createTts(context: Context): TextToSpeech {
        val engines = try {
            context.packageManager
                .queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0)
                .map { it.serviceInfo.packageName }
        } catch (e: Exception) {
            emptyList()
        }
        return if (GOOGLE_TTS in engines) TextToSpeech(context, this, GOOGLE_TTS) else TextToSpeech(context, this)
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            englishMissing = true
            return
        }
        val voices: Set<Voice> = try {
            tts.voices ?: emptySet()
        } catch (e: Exception) {
            emptySet()
        }
        val best = voices
            .filter { v ->
                v.locale.language == "en" && v.locale.country == "US" &&
                    !v.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
            }
            // 인터넷 없이 되는 음성을 먼저, 그다음 음질이 좋은 순서
            .sortedWith(compareBy<Voice> { it.isNetworkConnectionRequired }.thenByDescending { it.quality })
            .firstOrNull()

        if (best != null && tts.setVoice(best) == TextToSpeech.SUCCESS) {
            voiceName = best.name
            ready = true
        } else {
            val r = tts.setLanguage(Locale.US)
            ready = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
            voiceName = if (ready) "en-US" else ""
        }
        tts.setSpeechRate(0.9f)
        englishMissing = !ready
    }

    fun speak(text: String) {
        if (ready && text.isNotBlank()) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word")
        }
    }

    /** 영어 음성 데이터 설치 화면 열기 */
    fun openInstall(context: Context) {
        try {
            context.startActivity(
                Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            try {
                context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e2: Exception) {
            }
        }
    }

    companion object {
        private const val GOOGLE_TTS = "com.google.android.tts"
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }
}

@Composable
fun Header(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            TextButton(onClick = onBack) { Text("‹ 뒤로", fontSize = 18.sp) }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = title,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = GreenMain,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(60.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color),
    ) {
        Text(text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SpeakButton(onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, shape = RoundedCornerShape(14.dp)) {
        Text("🔊 듣기", fontSize = 16.sp)
    }
}
