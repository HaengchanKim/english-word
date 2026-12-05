package com.family.wordbuddy.ocr

import android.content.Context
import android.net.Uri
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import kotlinx.coroutines.tasks.await

/** 사진에서 글자를 읽어 단어 목록을 만듭니다. (인터넷 없이 폰 안에서 동작) */
object WordExtractor {

    private val recognizer by lazy {
        TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
    }

    suspend fun extract(context: Context, uri: Uri): List<Pair<String, String>> {
        val image = InputImage.fromFilePath(context, uri)
        val text = recognizer.process(image).await()
        val lines = text.textBlocks.flatMap { block ->
            block.lines.map { line ->
                val r = line.boundingBox
                WordParser.Line(
                    line.text,
                    r?.let { WordParser.Box(it.left, it.top, it.right, it.bottom) },
                )
            }
        }
        return WordParser.parse(lines)
    }
}

/** 뜻이 없는 영어 단어를 한국어로 번역합니다. 처음 한 번은 번역 자료(약 30MB)를 내려받습니다. */
object MeaningTranslator {

    private val translator by lazy {
        Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(TranslateLanguage.KOREAN)
                .build()
        )
    }

    suspend fun prepare() {
        translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
    }

    suspend fun translate(text: String): String = translator.translate(text).await()
}
