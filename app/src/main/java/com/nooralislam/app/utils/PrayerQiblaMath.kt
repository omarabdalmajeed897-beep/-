package com.nooralislam.app.utils

import java.util.Calendar
import java.util.Locale
import kotlin.math.*

data class PrayerTimesResult(
    val fajr: Double,
    val sunrise: Double,
    val dhuhr: Double,
    val asr: Double,
    val maghrib: Double,
    val isha: Double
)

data class NextPrayerInfo(
    val key: String,
    val labelAr: String,
    val timeHours: Double,
    val remainingMillis: Long,
    val targetEpochMillis: Long
)

object PrayerQiblaMath {
    private const val KAABA_LAT = 21.422487
    private const val KAABA_LNG = 39.826206

    val PRAYER_NAMES_AR = mapOf(
        "fajr" to "الفجر",
        "sunrise" to "الشروق",
        "dhuhr" to "الظهر",
        "asr" to "العصر",
        "maghrib" to "المغرب",
        "isha" to "العشاء"
    )

    private val HIJRI_MONTHS_AR = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر",
        "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
        "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )

    private fun julianDay(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    fun calculatePrayerTimes(
        cal: Calendar,
        lat: Double,
        lng: Double,
        tzHours: Double,
        fajrAngle: Double = 19.5,
        ishaAngle: Double = 17.5,
        isUmmAlQura: Boolean = false,
        asrFactor: Int = 1,
        adjustments: Map<String, Int> = emptyMap()
    ): PrayerTimesResult {
        val jd = julianDay(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH)) - lng / (15.0 * 24.0)
        val d = jd - 2451545.0
        val g = Math.toRadians((357.529 + 0.98560028 * d) % 360.0)
        val q = (280.459 + 0.98564736 * d) % 360.0
        val lRad = Math.toRadians((q + 1.915 * sin(g) + 0.020 * sin(2 * g)) % 360.0)
        val e = Math.toRadians(23.439 - 0.00000036 * d)
        val decl = asin(sin(e) * sin(lRad))

        var ra = Math.toDegrees(atan2(cos(e) * sin(lRad), cos(lRad))) / 15.0
        ra = ((ra % 24.0) + 24.0) % 24.0
        var eqt = q / 15.0 - ra
        if (eqt > 12) eqt -= 24.0
        if (eqt < -12) eqt += 24.0

        val dhuhr = 12.0 + tzHours - lng / 15.0 - eqt
        val latRad = Math.toRadians(lat)

        fun sunHourAngle(angleDeg: Double): Double? {
            val top = -sin(Math.toRadians(angleDeg)) - sin(latRad) * sin(decl)
            val bot = cos(latRad) * cos(decl)
            val c = top / bot
            if (c < -1.0 || c > 1.0) return null
            return Math.toDegrees(acos(c)) / 15.0
        }

        val sunriseDiff = sunHourAngle(0.833) ?: 6.0
        val fajrDiff = sunHourAngle(fajrAngle) ?: 7.5
        val ishaDiff = sunHourAngle(ishaAngle) ?: 7.5

        val sunrise = dhuhr - sunriseDiff
        val maghrib = dhuhr + sunriseDiff
        val fajr = dhuhr - fajrDiff
        val isha = if (isUmmAlQura) maghrib + 1.5 else dhuhr + ishaDiff

        val angleRad = atan(1.0 / (asrFactor + tan(abs(latRad - decl))))
        val asrTop = sin(angleRad) - sin(latRad) * sin(decl)
        val asrBot = cos(latRad) * cos(decl)
        val asrDiff = Math.toDegrees(acos((asrTop / asrBot).coerceIn(-1.0, 1.0))) / 15.0
        val asr = dhuhr + asrDiff

        fun adj(k: String, h: Double): Double = h + (adjustments[k] ?: 0) / 60.0

        return PrayerTimesResult(
            fajr = adj("fajr", fajr),
            sunrise = adj("sunrise", sunrise),
            dhuhr = adj("dhuhr", dhuhr),
            asr = adj("asr", asr),
            maghrib = adj("maghrib", maghrib),
            isha = adj("isha", isha)
        )
    }

    fun getNextPrayer(times: PrayerTimesResult, now: Calendar = Calendar.getInstance()): NextPrayerInfo {
        val nowHours = now.get(Calendar.HOUR_OF_DAY) +
            now.get(Calendar.MINUTE) / 60.0 +
            now.get(Calendar.SECOND) / 3600.0

        val order = listOf(
            "fajr" to times.fajr,
            "sunrise" to times.sunrise,
            "dhuhr" to times.dhuhr,
            "asr" to times.asr,
            "maghrib" to times.maghrib,
            "isha" to times.isha
        )

        var chosenKey = "fajr"
        var chosenTime = times.fajr + 24.0
        for ((k, t) in order) {
            if (t > nowHours) {
                chosenKey = k
                chosenTime = t
                break
            }
        }

        val diffSec = max(1L, ((chosenTime - nowHours) * 3600.0).toLong())
        val diffMs = diffSec * 1000L
        return NextPrayerInfo(
            key = chosenKey,
            labelAr = PRAYER_NAMES_AR[chosenKey] ?: chosenKey,
            timeHours = chosenTime % 24.0,
            remainingMillis = diffMs,
            targetEpochMillis = now.timeInMillis + diffMs
        )
    }

    fun formatPrayerTime(hoursDecimal: Double, use12Hour: Boolean): String {
        val totalMin = ((((hoursDecimal % 24.0) + 24.0) % 24.0) * 60.0).roundToInt() % 1440
        val h24 = totalMin / 60
        val m = totalMin % 60
        return if (!use12Hour) {
            String.format(Locale.US, "%02d:%02d", h24, m)
        } else {
            val period = if (h24 >= 12) "م" else "ص"
            val h12 = if (h24 % 12 == 0) 12 else h24 % 12
            String.format(Locale.US, "%d:%02d %s", h12, m, period)
        }
    }

    fun formatCountdown(millis: Long): String {
        val sec = max(0L, millis / 1000L)
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    fun calculateQiblaBearing(lat: Double, lng: Double): Double {
        val phiK = Math.toRadians(KAABA_LAT)
        val phiU = Math.toRadians(lat)
        val dLambda = Math.toRadians(KAABA_LNG - lng)
        val y = sin(dLambda)
        val x = cos(phiU) * tan(phiK) - sin(phiU) * cos(dLambda)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun distanceToKaabaKm(lat: Double, lng: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(KAABA_LAT - lat)
        val dLng = Math.toRadians(KAABA_LNG - lng)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat)) * cos(Math.toRadians(KAABA_LAT)) * sin(dLng / 2).pow(2)
        return r * 2 * atan2(sqrt(a), sqrt(1 - a))
    }

    fun getHijriFormatted(cal: Calendar = Calendar.getInstance()): String {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val jd = ((1461 * (y + 4800 + (m - 14) / 12)) / 4 +
            (367 * (m - 2 - 12 * ((m - 14) / 12))) / 12 -
            (3 * ((y + 4900 + (m - 14) / 12) / 100)) / 4 +
            d - 32075)
        var l = jd - 1948440 + 10632
        val n = (l - 1) / 10631
        l = l - 10631 * n + 354
        val j = ((10985 - l) / 5316) * ((50 * l) / 17719) + (l / 5670) * ((43 * l) / 15238)
        l = l - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29
        val hijriMonth = (24 * l) / 709
        val hijriDay = l - (709 * hijriMonth) / 24
        val hijriYear = 30 * n + j - 30
        val monthName = HIJRI_MONTHS_AR.getOrElse(hijriMonth - 1) { "محرم" }
        return "$hijriDay $monthName $hijriYear هـ"
    }
}
