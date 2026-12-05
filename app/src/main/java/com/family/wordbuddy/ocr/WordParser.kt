package com.family.wordbuddy.ocr

import kotlin.math.abs
import kotlin.math.max

/**
 * 글자 인식 결과(줄 단위)에서 "영어 단어 + 한글 뜻" 쌍을 뽑아냅니다.
 * 안드로이드에 의존하지 않는 순수 코틀린 코드라서 따로 시험해 볼 수 있습니다.
 *
 * 처리하는 형태 예시
 *  - "1. apple 사과"            → apple / 사과
 *  - "apple  n. 사과, 사과나무"   → apple / 사과, 사과나무
 *  - "사과 apple"               → apple / 사과
 *  - 영어 줄과 뜻 줄이 표처럼 따로 인식된 경우 → 같은 높이의 줄끼리 짝지음
 *  - 뜻이 없는 영어 단어         → 뜻은 빈칸(나중에 자동 번역)
 */
object WordParser {

    data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val centerX: Int get() = (left + right) / 2
        val centerY: Int get() = (top + bottom) / 2
        val height: Int get() = bottom - top
    }

    data class Line(val text: String, val box: Box?)

    private data class Parsed(val en: String?, val ko: String?, val box: Box?)

    private val LEADING_JUNK = Regex("^[\\s\\d.)(\\-•·□☐■▢✓✔*:#\\[\\]]+")
    private val POS = Regex("\\b(n|v|vt|vi|adj|adv|prep|conj|pron|int|a|ad|ph|phr)\\.", RegexOption.IGNORE_CASE)
    private val PRONUNCIATION = Regex("\\[[^\\]]*\\]|/[^/]{1,30}/")
    private val NOT_ENGLISH = Regex("[^A-Za-z'\\- ]")
    private val KO_POS = Regex("^[\\[(]?\\s*[명동형부전접대감]\\s*[\\])]\\s*")
    private val NOT_KOREAN = Regex("[^가-힣0-9 ,~()?!.]")
    private val SPACES = Regex("\\s+")

    private val HEADER_WORDS = setOf(
        "word", "words", "meaning", "meanings", "day", "unit", "lesson", "test", "name",
        "date", "score", "no", "check", "english", "korean", "voca", "vocabulary", "page",
        "review", "quiz", "class", "number",
    )

    fun parse(lines: List<Line>): List<Pair<String, String>> {
        val parsed = lines.map { line ->
            val (en, ko) = splitLine(line.text)
            Parsed(en, ko, line.box)
        }

        // 뜻만 있는 줄(표 형태에서 오른쪽 칸)은 같은 높이의 영어 줄과 짝지어 줍니다.
        val koOnly = parsed.filter { it.en == null && it.ko != null && it.box != null }.toMutableList()
        val result = mutableListOf<Pair<String, String>>()

        for (p in parsed) {
            val en = p.en ?: continue
            var ko = p.ko
            val pb = p.box
            if (ko == null && pb != null) {
                val match = koOnly
                    .filter { k -> val kb = k.box!!; sameRow(pb, kb) && kb.left >= pb.centerX }
                    .minByOrNull { k -> k.box!!.left - pb.right }
                if (match != null) {
                    ko = match.ko
                    koOnly.remove(match)
                }
            }
            if (ko == null && en.lowercase() in HEADER_WORDS) continue
            result += en to (ko ?: "")
        }

        // 같은 단어가 여러 번 나오면 뜻이 있는 쪽을 남깁니다.
        return result
            .groupBy { it.first.lowercase() }
            .map { (_, group) -> group.firstOrNull { it.second.isNotBlank() } ?: group.first() }
    }

    private fun sameRow(a: Box, b: Box): Boolean {
        val h = max(max(a.height, b.height), 1)
        return abs(a.centerY - b.centerY) < h * 0.6
    }

    /** 한 줄을 (영어, 한글 뜻) 으로 나눕니다. 없으면 null. */
    fun splitLine(raw: String): Pair<String?, String?> {
        var s = raw.replace('’', '\'').replace('‘', '\'').replace('`', '\'')
        s = LEADING_JUNK.replace(s, "")

        val firstKo = s.indexOfFirst { it in '가'..'힣' }
        val firstEn = s.indexOfFirst { it in 'A'..'Z' || it in 'a'..'z' }

        var enPart: String
        var koPart: String
        if (firstKo < 0) {
            enPart = s
            koPart = ""
        } else if (firstEn in 0 until firstKo) {
            enPart = s.substring(0, firstKo)
            koPart = s.substring(firstKo)
        } else if (firstEn > firstKo) {
            // "사과 apple" 처럼 뜻이 먼저 나온 경우
            koPart = s.substring(0, firstEn)
            enPart = s.substring(firstEn)
        } else {
            enPart = ""
            koPart = s.substring(firstKo)
        }

        enPart = PRONUNCIATION.replace(enPart, " ")
        enPart = POS.replace(enPart, " ")
        enPart = NOT_ENGLISH.replace(enPart, " ")
        enPart = SPACES.replace(enPart, " ").trim().trim('-', '\'').trim()

        koPart = KO_POS.replace(koPart, "")
        koPart = NOT_KOREAN.replace(koPart, " ")
        koPart = SPACES.replace(koPart, " ").trim().trim(',', '.').trim()

        val ko = koPart.takeIf { t -> t.any { it in '가'..'힣' } }
        return cleanEnglish(enPart) to ko
    }

    private fun cleanEnglish(t: String): String? {
        if (t.isBlank()) return null
        val words = t.split(' ').filter { it.isNotBlank() }
        if (words.size > 4) return null // 예문 같은 긴 문장은 뺍니다
        if (t.count { it.isLetter() } < 2) return null
        if (words.all { it.length == 1 }) return null
        // "Apple" 처럼 첫 글자만 대문자면 소문자로 바꿉니다. (USA 같은 약어는 그대로)
        return if (t[0].isUpperCase() && t.drop(1).none { it.isUpperCase() }) t.lowercase() else t
    }
}
