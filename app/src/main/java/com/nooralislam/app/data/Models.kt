package com.nooralislam.app.data

data class SurahMeta(
    val id: Int,
    val nameAr: String,
    val ayahCount: Int,
    val revelationType: String,
    val juz: Int
)

data class OfflineAyah(
    val n: Int,
    val g: Int,
    val p: Int,
    val j: Int,
    val t: String,
    val f: String = ""
)

data class ReciterInfo(
    val id: String,
    val nameAr: String,
    val styleAr: String,
    val countryAr: String,
    val serverBaseUrl: String
)

data class ProphetStory(
    val id: String,
    val order: Int,
    val nameAr: String,
    val titleAr: String,
    val eraOrPeople: String,
    val quranMentions: Int,
    val keySurahs: String,
    val summary: String,
    val paragraphs: List<String>,
    val miracles: List<String>,
    val lessons: List<String>
)

data class SahabiStory(
    val id: String,
    val order: Int,
    val nameAr: String,
    val titleAr: String,
    val category: String,
    val summary: String,
    val story: List<String>,
    val keyVirtue: String
)

data class QuizQuestion(
    val id: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class QuizStage(
    val stageNumber: Int,
    val titleAr: String,
    val chapterTitleAr: String,
    val questions: List<QuizQuestion>
)

data class VersePuzzle(
    val id: String,
    val kind: String,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val hint: String,
    val ref: String
)

data class DhikrCategory(
    val id: String,
    val labelAr: String
)

data class DhikrItem(
    val id: String,
    val category: String,
    val title: String,
    val text: String,
    val virtue: String,
    val targetCount: Int
)

data class AdhkarBundle(
    val categories: List<DhikrCategory>,
    val items: List<DhikrItem>
)

data class NameOfAllah(
    val number: Int,
    val name: String,
    val meaning: String
)

data class HadithItem(
    val id: Int,
    val title: String,
    val category: String,
    val narrator: String,
    val source: String,
    val text: String,
    val lesson: String
)

data class CityInfo(
    val id: String,
    val nameAr: String,
    val countryAr: String,
    val lat: Double,
    val lng: Double,
    val timezoneOffsetHours: Double,
    val method: String
)

data class CalcMethodInfo(
    val id: String,
    val nameAr: String,
    val fajrAngle: Double,
    val ishaAngle: Double
)

data class CitiesBundle(
    val cities: List<CityInfo>,
    val methods: List<CalcMethodInfo>
)

enum class FardPrayerKey(val key: String, val labelAr: String) {
    FAJR("fajr", "الفجر"),
    DHUHR("dhuhr", "الظهر"),
    ASR("asr", "العصر"),
    MAGHRIB("maghrib", "المغرب"),
    ISHA("isha", "العشاء");

    companion object {
        fun fromKey(k: String): FardPrayerKey? = entries.find { it.key == k }
    }
}

enum class PrayerLogStatus(val key: String, val labelAr: String, val shortAr: String, val xp: Int) {
    NONE("none", "لم تُسجّل", "—", 0),
    ON_TIME("on_time", "في وقتها", "✓", 10),
    LATE("late", "متأخرة", "⏱", 5),
    MISSED("missed", "فاتتني", "✗", 0);

    fun nextCycle(): PrayerLogStatus = when (this) {
        NONE -> ON_TIME
        ON_TIME -> LATE
        LATE -> MISSED
        MISSED -> NONE
    }

    companion object {
        fun fromKey(k: String): PrayerLogStatus = entries.find { it.key == k } ?: NONE
    }
}

data class AdhanSoundOption(
    val id: String,
    val nameAr: String,
    val url: String?
)

val ADHAN_SOUNDS = listOf(
    AdhanSoundOption("makkah", "أذان الحرم المكي", "https://www.islamcan.com/audio/adhan/azan1.mp3"),
    AdhanSoundOption("madinah", "أذان المسجد النبوي", "https://www.islamcan.com/audio/adhan/azan2.mp3"),
    AdhanSoundOption("aqsa", "أذان المسجد الأقصى", "https://www.islamcan.com/audio/adhan/azan3.mp3"),
    AdhanSoundOption("mishary", "الشيخ مشاري العفاسي", "https://www.islamcan.com/audio/adhan/azan15.mp3"),
    AdhanSoundOption("soft_tone", "نغمة تنبيه هادئة (بدون نت)", null)
)
