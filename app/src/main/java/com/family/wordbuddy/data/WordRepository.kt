package com.family.wordbuddy.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.min

/** 모든 단어장과 학습 기록을 폰 내부 저장소의 JSON 파일 하나에 보관합니다. */
class WordRepository private constructor(context: Context) {

    private val file = File(context.filesDir, "words.json")

    var sets: List<WordSet> by mutableStateOf(emptyList())
        private set

    var stats: Stats by mutableStateOf(Stats())
        private set

    init {
        load()
    }

    // ---------------- 조회 ----------------

    fun allWords(): List<Word> = sets.flatMap { it.words }

    /** 한 번 이상 공부했고 다시 볼 때가 된 단어들. */
    fun dueWords(): List<Word> {
        val now = System.currentTimeMillis()
        return allWords().filter { it.lastReviewed > 0L && it.nextReview <= now && it.ko.isNotBlank() }
    }

    fun todayCount(): Int = if (stats.todayDate == today()) stats.todayCount else 0
    fun todayCorrect(): Int = if (stats.todayDate == today()) stats.todayCorrect else 0

    fun streak(): Int {
        val days = stats.studyDays
        val cal = Calendar.getInstance()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        if (!days.contains(fmt.format(cal.time))) cal.add(Calendar.DAY_OF_YEAR, -1)
        var n = 0
        while (days.contains(fmt.format(cal.time))) {
            n++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return n
    }

    // ---------------- 변경 ----------------

    fun addSet(title: String, inputs: List<WordInput>): String {
        val set = WordSet(
            id = UUID.randomUUID().toString(),
            title = title.ifBlank { "새 단어장" },
            createdAt = System.currentTimeMillis(),
            words = inputs.map { Word(UUID.randomUUID().toString(), it.en, it.ko) },
        )
        sets = sets + set
        save()
        return set.id
    }

    fun updateSet(setId: String, title: String, inputs: List<WordInput>) {
        sets = sets.map { s ->
            if (s.id != setId) {
                s
            } else {
                val old = s.words.associateBy { it.id }
                s.copy(
                    title = title.ifBlank { s.title },
                    words = inputs.map { inp ->
                        val prev = inp.id?.let { old[it] }
                        prev?.copy(en = inp.en, ko = inp.ko)
                            ?: Word(UUID.randomUUID().toString(), inp.en, inp.ko)
                    },
                )
            }
        }
        save()
    }

    /**
     * 단어장 파일(JSON)을 가져옵니다.
     * 형식: {"sets":[{"title":"Day 01","words":[{"en":"selfish","ko":"이기적인"}, ...]}, ...]}
     * 같은 이름의 단어장이 이미 있으면 빠진 단어만 추가하고, 기존 학습 기록은 그대로 둡니다.
     * 돌려주는 값: (새로 만든 단어장 수, 추가된 단어 수)
     */
    fun importJson(text: String): Pair<Int, Int> {
        val arr = JSONObject(text).getJSONArray("sets")
        val list = sets.toMutableList()
        val now = System.currentTimeMillis()
        var newSets = 0
        var added = 0
        for (i in 0 until arr.length()) {
            val so = arr.getJSONObject(i)
            val title = so.optString("title").trim()
            if (title.isEmpty()) continue
            val wArr = so.optJSONArray("words") ?: JSONArray()
            val incoming = (0 until wArr.length())
                .map { wArr.getJSONObject(it) }
                .map { it.optString("en").trim() to it.optString("ko").trim() }
                .filter { it.first.isNotEmpty() }
                .distinctBy { it.first.lowercase() }
            val idx = list.indexOfFirst { it.title == title }
            if (idx >= 0) {
                val s = list[idx]
                val have = s.words.map { it.en.lowercase() }.toMutableSet()
                val extra = incoming
                    .filter { have.add(it.first.lowercase()) }
                    .map { Word(UUID.randomUUID().toString(), it.first, it.second) }
                if (extra.isNotEmpty()) {
                    list[idx] = s.copy(words = s.words + extra)
                    added += extra.size
                }
            } else {
                // 파일 앞쪽 단어장(Day 01)이 목록 맨 위에 오도록 만든 시각을 조금씩 다르게 둡니다.
                list += WordSet(
                    UUID.randomUUID().toString(), title, now - i * 1000L,
                    incoming.map { Word(UUID.randomUUID().toString(), it.first, it.second) },
                )
                newSets++
                added += incoming.size
            }
        }
        sets = list
        save()
        return newSets to added
    }

    fun deleteSet(setId: String) {
        sets = sets.filterNot { it.id == setId }
        save()
    }

    /** 정답/오답을 기록하고 다음 복습 날짜를 정합니다. */
    fun recordAnswer(wordId: String, ok: Boolean) {
        val now = System.currentTimeMillis()
        sets = sets.map { s ->
            if (s.words.none { it.id == wordId }) {
                s
            } else {
                s.copy(words = s.words.map { w ->
                    if (w.id != wordId) {
                        w
                    } else {
                        val box = if (ok) min(w.box + 1, 5) else 0
                        val days = INTERVAL_DAYS[box]
                        val next = if (days == 0) now else now + days * DAY_MS - 3 * HOUR_MS
                        w.copy(
                            box = box,
                            correct = w.correct + if (ok) 1 else 0,
                            wrong = w.wrong + if (ok) 0 else 1,
                            lastReviewed = now,
                            nextReview = next,
                        )
                    }
                })
            }
        }
        val t = today()
        val base = if (stats.todayDate == t) stats else stats.copy(todayDate = t, todayCount = 0, todayCorrect = 0)
        stats = base.copy(
            studyDays = base.studyDays + t,
            todayCount = base.todayCount + 1,
            todayCorrect = base.todayCorrect + if (ok) 1 else 0,
        )
        save()
    }

    // ---------------- 저장/불러오기 ----------------

    private fun load() {
        if (!file.exists()) return
        try {
            val root = JSONObject(file.readText())
            val setArr = root.optJSONArray("sets") ?: JSONArray()
            val loaded = mutableListOf<WordSet>()
            for (i in 0 until setArr.length()) {
                val so = setArr.getJSONObject(i)
                val wArr = so.optJSONArray("words") ?: JSONArray()
                val words = mutableListOf<Word>()
                for (j in 0 until wArr.length()) {
                    val wo = wArr.getJSONObject(j)
                    words += Word(
                        id = wo.getString("id"),
                        en = wo.optString("en"),
                        ko = wo.optString("ko"),
                        box = wo.optInt("box"),
                        correct = wo.optInt("correct"),
                        wrong = wo.optInt("wrong"),
                        lastReviewed = wo.optLong("lastReviewed"),
                        nextReview = wo.optLong("nextReview"),
                    )
                }
                loaded += WordSet(so.getString("id"), so.optString("title"), so.optLong("createdAt"), words)
            }
            sets = loaded

            val st = root.optJSONObject("stats")
            if (st != null) {
                val daysArr = st.optJSONArray("studyDays") ?: JSONArray()
                val days = mutableSetOf<String>()
                for (i in 0 until daysArr.length()) days += daysArr.getString(i)
                stats = Stats(days, st.optString("todayDate"), st.optInt("todayCount"), st.optInt("todayCorrect"))
            }
        } catch (e: Exception) {
            // 파일이 깨졌으면 지우지 않고 옆에 보관해 둡니다.
            file.copyTo(File(file.parentFile, "words_broken_${System.currentTimeMillis()}.json"), overwrite = true)
        }
    }

    private fun save() {
        val root = JSONObject()
        val setArr = JSONArray()
        for (s in sets) {
            val wArr = JSONArray()
            for (w in s.words) {
                wArr.put(
                    JSONObject()
                        .put("id", w.id).put("en", w.en).put("ko", w.ko)
                        .put("box", w.box).put("correct", w.correct).put("wrong", w.wrong)
                        .put("lastReviewed", w.lastReviewed).put("nextReview", w.nextReview)
                )
            }
            setArr.put(
                JSONObject().put("id", s.id).put("title", s.title)
                    .put("createdAt", s.createdAt).put("words", wArr)
            )
        }
        root.put("sets", setArr)
        root.put(
            "stats",
            JSONObject()
                .put("studyDays", JSONArray(stats.studyDays.toList()))
                .put("todayDate", stats.todayDate)
                .put("todayCount", stats.todayCount)
                .put("todayCorrect", stats.todayCorrect)
        )
        val tmp = File(file.parentFile, "words.json.tmp")
        tmp.writeText(root.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(root.toString())
            tmp.delete()
        }
    }

    companion object {
        private val INTERVAL_DAYS = intArrayOf(0, 1, 2, 4, 7, 14)
        private const val HOUR_MS = 60L * 60L * 1000L
        private const val DAY_MS = 24L * HOUR_MS

        fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        @Volatile
        private var instance: WordRepository? = null

        fun get(context: Context): WordRepository =
            instance ?: synchronized(this) {
                instance ?: WordRepository(context.applicationContext).also { instance = it }
            }
    }
}
