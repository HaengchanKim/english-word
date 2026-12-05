package com.family.wordbuddy.data

/** 단어 하나와 학습 기록. box 는 반복 학습 단계(0~5)로, 높을수록 잘 외운 단어입니다. */
data class Word(
    val id: String,
    val en: String,
    val ko: String,
    val box: Int = 0,
    val correct: Int = 0,
    val wrong: Int = 0,
    val lastReviewed: Long = 0L,
    val nextReview: Long = 0L,
) {
    val mastered: Boolean get() = box >= 4
}

/** 사진 한 번(또는 여러 장)으로 만든 단어장. */
data class WordSet(
    val id: String,
    val title: String,
    val createdAt: Long,
    val words: List<Word>,
)

/** 오늘 학습량과 연속 학습일 계산용 기록. */
data class Stats(
    val studyDays: Set<String> = emptySet(),
    val todayDate: String = "",
    val todayCount: Int = 0,
    val todayCorrect: Int = 0,
)

/** 단어장을 새로 만들거나 고칠 때 넘기는 입력값. id 가 있으면 기존 단어의 학습 기록을 유지합니다. */
data class WordInput(val id: String?, val en: String, val ko: String)
