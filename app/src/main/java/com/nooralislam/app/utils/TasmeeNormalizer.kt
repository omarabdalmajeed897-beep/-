package com.nooralislam.app.utils

data class TasmeeWordResult(
    val expected: String,
    val matched: Boolean
)

data class TasmeeEvalResult(
    val accuracyPercent: Int,
    val matchedCount: Int,
    val totalTargetWords: Int,
    val missedWords: List<String>,
    val wordResults: List<TasmeeWordResult>,
    val passed: Boolean
)

object TasmeeNormalizer {
    private val UTHMANI_SPECIAL = mapOf(
        "الرحمن" to "الرحمان",
        "رحمن" to "رحمان",
        "السموات" to "السماوات",
        "سموات" to "سماوات",
        "الصلوة" to "الصلاة",
        "صلوة" to "صلاة",
        "الزكوة" to "الزكاة",
        "زكوة" to "زكاة",
        "الحيوة" to "الحياة",
        "حيوة" to "حياة",
        "ذلك" to "ذالك",
        "هذا" to "هاذا",
        "هؤلاء" to "هاؤلاء"
    )

    fun normalize(raw: String): String {
        val s = raw
            .replace("ٱ", "ا")
            .replace("\u0670", "ا")
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace("ى", "ي")
            .replace("ة", "ه")
            .replace("ؤ", "و")
            .replace("ئ", "ي")
            .replace(Regex("[\\u064B-\\u065F\\u06D6-\\u06ED\\u0640]"), "")
            .replace(Regex("[^\\u0621-\\u064A\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        val cleanedIstiadhah = s
            .replace(Regex("^اعوذ بالله من الشيطان الرجيم\\s*"), "")
            .trim()

        return cleanedIstiadhah.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { UTHMANI_SPECIAL[it] ?: it }
    }

    fun compare(targetText: String, spokenText: String): TasmeeEvalResult {
        val targetDisplay = targetText.split(Regex("\\s+"))
            .filter { it.isNotBlank() && !it.startsWith("﴿") }
        val targetNorm = targetDisplay.map { normalize(it) }
        val spokenNorm = normalize(spokenText).split(" ").filter { it.isNotBlank() }

        val n = targetNorm.size
        val m = spokenNorm.size
        if (n == 0) {
            return TasmeeEvalResult(0, 0, 0, emptyList(), emptyList(), false)
        }

        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 1..n) {
            for (j in 1..m) {
                dp[i][j] = if (targetNorm[i - 1] == spokenNorm[j - 1]) {
                    dp[i - 1][j - 1] + 1
                } else {
                    maxOf(dp[i - 1][j], dp[i][j - 1])
                }
            }
        }

        val matchedFlags = BooleanArray(n)
        var i = n
        var j = m
        while (i > 0 && j > 0) {
            when {
                targetNorm[i - 1] == spokenNorm[j - 1] -> {
                    matchedFlags[i - 1] = true
                    i--
                    j--
                }
                dp[i - 1][j] >= dp[i][j - 1] -> i--
                else -> j--
            }
        }

        val wordResults = targetDisplay.mapIndexed { idx, w ->
            TasmeeWordResult(expected = w, matched = matchedFlags[idx])
        }
        val matchedCount = matchedFlags.count { it }
        val pct = ((matchedCount.toDouble() / n) * 100.0).toInt()
        val missed = wordResults.filter { !it.matched }.map { it.expected }

        return TasmeeEvalResult(
            accuracyPercent = pct,
            matchedCount = matchedCount,
            totalTargetWords = n,
            missedWords = missed,
            wordResults = wordResults,
            passed = pct >= 80
        )
    }
}
