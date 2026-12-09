package com.nooralislam.app.data

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AppPrefsState(
    val cityId: String = "cairo",
    val methodId: String = "egyptian",
    val isDark: Boolean = false,
    val use12Hour: Boolean = true,
    val selectedReciterId: String = "afs",
    val selectedSurahId: Int = 1,
    val quranFontSizeSp: Int = 24,
    val notificationsEnabled: Boolean = true,
    val notifyBeforeMinutes: Int = 0,
    val adhanSoundId: String = "makkah",
    val postPrayerCheckInEnabled: Boolean = true,
    val postPrayerCheckInMinutes: Int = 20,
    val salawatEnabled: Boolean = true,
    val salawatIntervalMinutes: Int = 60,
    val salawatPlayVoice: Boolean = true,
    val asrHanafi: Boolean = false,
    val xp: Int = 0,
    val tasbihCount: Int = 0,
    val tasbihTarget: Int = 33,
    val tasbihLifetime: Int = 0
)

object AppStateStore {
    private const val PREF_NAME = "noor_al_islam_prefs"
    private val gson = Gson()
    private val _tick = MutableStateFlow(0L)
    val stateTick: StateFlow<Long> = _tick

    private fun prefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun loadPrefs(context: Context): AppPrefsState {
        val p = prefs(context)
        return AppPrefsState(
            cityId = p.getString("cityId", "cairo") ?: "cairo",
            methodId = p.getString("methodId", "egyptian") ?: "egyptian",
            isDark = p.getBoolean("isDark", false),
            use12Hour = p.getBoolean("use12Hour", true),
            selectedReciterId = p.getString("selectedReciterId", "afs") ?: "afs",
            selectedSurahId = p.getInt("selectedSurahId", 1),
            quranFontSizeSp = p.getInt("quranFontSizeSp", 24),
            notificationsEnabled = p.getBoolean("notificationsEnabled", true),
            notifyBeforeMinutes = p.getInt("notifyBeforeMinutes", 0),
            adhanSoundId = p.getString("adhanSoundId", "makkah") ?: "makkah",
            postPrayerCheckInEnabled = p.getBoolean("postPrayerCheckInEnabled", true),
            postPrayerCheckInMinutes = p.getInt("postPrayerCheckInMinutes", 20),
            salawatEnabled = p.getBoolean("salawatEnabled", true),
            salawatIntervalMinutes = p.getInt("salawatIntervalMinutes", 60),
            salawatPlayVoice = p.getBoolean("salawatPlayVoice", true),
            asrHanafi = p.getBoolean("asrHanafi", false),
            xp = p.getInt("xp", 0),
            tasbihCount = p.getInt("tasbihCount", 0),
            tasbihTarget = p.getInt("tasbihTarget", 33),
            tasbihLifetime = p.getInt("tasbihLifetime", 0)
        )
    }

    fun updatePrefs(context: Context, transform: (AppPrefsState) -> AppPrefsState): AppPrefsState {
        val cur = loadPrefs(context)
        val next = transform(cur)
        prefs(context).edit()
            .putString("cityId", next.cityId)
            .putString("methodId", next.methodId)
            .putBoolean("isDark", next.isDark)
            .putBoolean("use12Hour", next.use12Hour)
            .putString("selectedReciterId", next.selectedReciterId)
            .putInt("selectedSurahId", next.selectedSurahId)
            .putInt("quranFontSizeSp", next.quranFontSizeSp)
            .putBoolean("notificationsEnabled", next.notificationsEnabled)
            .putInt("notifyBeforeMinutes", next.notifyBeforeMinutes)
            .putString("adhanSoundId", next.adhanSoundId)
            .putBoolean("postPrayerCheckInEnabled", next.postPrayerCheckInEnabled)
            .putInt("postPrayerCheckInMinutes", next.postPrayerCheckInMinutes)
            .putBoolean("salawatEnabled", next.salawatEnabled)
            .putInt("salawatIntervalMinutes", next.salawatIntervalMinutes)
            .putBoolean("salawatPlayVoice", next.salawatPlayVoice)
            .putBoolean("asrHanafi", next.asrHanafi)
            .putInt("xp", next.xp)
            .putInt("tasbihCount", next.tasbihCount)
            .putInt("tasbihTarget", next.tasbihTarget)
            .putInt("tasbihLifetime", next.tasbihLifetime)
            .apply()
        _tick.value = _tick.value + 1
        return next
    }

    fun getTodayPrayers(context: Context, dateKey: String = todayKey()): MutableMap<String, PrayerLogStatus> {
        val raw = prefs(context).getString("worship_$dateKey", null)
        val map = mutableMapOf<String, PrayerLogStatus>()
        FardPrayerKey.entries.forEach { map[it.key] = PrayerLogStatus.NONE }
        if (!raw.isNullOrBlank()) {
            runCatching {
                val type = object : TypeToken<Map<String, String>>() {}.type
                val parsed: Map<String, String> = gson.fromJson(raw, type)
                parsed.forEach { (k, v) ->
                    map[k] = PrayerLogStatus.fromKey(v)
                }
            }
        }
        return map
    }

    fun setPrayerStatus(
        context: Context,
        prayerKey: FardPrayerKey,
        status: PrayerLogStatus,
        dateKey: String = todayKey()
    ) {
        val cur = getTodayPrayers(context, dateKey)
        val oldStatus = cur[prayerKey.key] ?: PrayerLogStatus.NONE
        val xpDelta = status.xp - oldStatus.xp
        cur[prayerKey.key] = status

        val serialized = gson.toJson(cur.mapValues { it.value.key })
        val p = prefs(context)
        val oldXp = p.getInt("xp", 0)
        p.edit()
            .putString("worship_$dateKey", serialized)
            .putInt("xp", maxOf(0, oldXp + xpDelta))
            .apply()
        _tick.value = _tick.value + 1
    }

    fun getTodayCommitmentStats(context: Context, dateKey: String = todayKey()): Pair<Int, Int> {
        val m = getTodayPrayers(context, dateKey)
        val onTimeOrLate = FardPrayerKey.entries.count {
            val s = m[it.key]
            s == PrayerLogStatus.ON_TIME || s == PrayerLogStatus.LATE
        }
        val onTimeOnly = FardPrayerKey.entries.count { m[it.key] == PrayerLogStatus.ON_TIME }
        val pct = (onTimeOnly * 100) / 5
        return onTimeOrLate to pct
    }

    fun getAllLoggedDaysCount(context: Context): Int {
        val all = prefs(context).all.keys
        return all.count { it.startsWith("worship_") }
    }

    fun getCompletedJuzSet(context: Context): Set<Int> {
        val raw = prefs(context).getStringSet("khatmah_juz", emptySet()) ?: emptySet()
        return raw.mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun toggleJuz(context: Context, juz: Int) {
        val set = getCompletedJuzSet(context).toMutableSet()
        if (!set.add(juz)) set.remove(juz)
        prefs(context).edit().putStringSet("khatmah_juz", set.map { it.toString() }.toSet()).apply()
        _tick.value = _tick.value + 1
    }

    fun getReadStories(context: Context): Set<String> {
        return prefs(context).getStringSet("read_stories", emptySet())?.toSet() ?: emptySet()
    }

    fun toggleReadStory(context: Context, id: String) {
        val set = getReadStories(context).toMutableSet()
        if (!set.add(id)) set.remove(id)
        prefs(context).edit().putStringSet("read_stories", set).apply()
        _tick.value = _tick.value + 1
    }

    fun getStageScores(context: Context): Map<Int, Int> {
        val raw = prefs(context).getString("quiz_scores", null) ?: return emptyMap()
        return runCatching {
            val type = object : TypeToken<Map<Int, Int>>() {}.type
            gson.fromJson<Map<Int, Int>>(raw, type)
        }.getOrDefault(emptyMap())
    }

    fun saveStageScore(context: Context, stage: Int, score: Int) {
        val cur = getStageScores(context).toMutableMap()
        cur[stage] = maxOf(cur[stage] ?: 0, score)
        prefs(context).edit().putString("quiz_scores", gson.toJson(cur)).apply()
        _tick.value = _tick.value + 1
    }

    fun getMinutesAdjustmentMap(context: Context): MutableMap<String, Int> {
        val p = prefs(context)
        val out = mutableMapOf<String, Int>()
        listOf("fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha").forEach { k ->
            out[k] = p.getInt("adj_$k", 0)
        }
        return out
    }

    fun adjustPrayerMinutes(context: Context, key: String, delta: Int) {
        val p = prefs(context)
        val cur = p.getInt("adj_$key", 0)
        val next = (cur + delta).coerceIn(-15, 15)
        p.edit().putInt("adj_$key", next).apply()
        _tick.value = _tick.value + 1
    }
}
