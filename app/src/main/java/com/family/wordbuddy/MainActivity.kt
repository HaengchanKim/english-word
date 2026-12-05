package com.family.wordbuddy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.family.wordbuddy.data.WordRepository
import com.family.wordbuddy.ui.Speaker
import com.family.wordbuddy.ui.WordApp
import com.family.wordbuddy.ui.WordTheme

class MainActivity : ComponentActivity() {

    private lateinit var speaker: Speaker

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = WordRepository.get(applicationContext)
        speaker = Speaker(applicationContext)
        setContent {
            WordTheme {
                WordApp(repo, speaker)
            }
        }
    }

    override fun onDestroy() {
        speaker.shutdown()
        super.onDestroy()
    }
}
