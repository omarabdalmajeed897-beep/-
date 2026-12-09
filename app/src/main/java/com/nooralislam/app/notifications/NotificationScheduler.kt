package com.nooralislam.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.nooralislam.app.data.AppStateStore
import com.nooralislam.app.data.FardPrayerKey
import com.nooralislam.app.data.QuranRepository
import com.nooralislam.app.utils.PrayerQiblaMath
import java.util.Calendar
import kotlin.math.roundToInt

object NotificationScheduler {

    fun rescheduleAll(context: Context) {
        val prefs = AppStateStore.loadPrefs(context)
        val bundle = QuranRepository.getCities(context)
        val city = bundle.cities.find { it.id == prefs.cityId } ?: bundle.cities.first()
        val method = bundle.methods.find { it.id == prefs.methodId } ?: bundle.methods.first()
        val adjustments = AppStateStore.getMinutesAdjustmentMap(context)

        val now = Calendar.getInstance()
        val times = PrayerQiblaMath.calculatePrayerTimes(
            cal = now,
            lat = city.lat,
            lng = city.lng,
            tzHours = city.timezoneOffsetHours,
            fajrAngle = method.fajrAngle,
            ishaAngle = method.ishaAngle,
            isUmmAlQura = method.id == "umm_alqura",
            asrFactor = if (prefs.asrHanafi) 2 else 1,
            adjustments = adjustments
        )

        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val prayerHours = mapOf(
            "fajr" to times.fajr,
            "dhuhr" to times.dhuhr,
            "asr" to times.asr,
            "maghrib" to times.maghrib,
            "isha" to times.isha
        )

        val dayBase = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        FardPrayerKey.entries.forEachIndexed { idx, fard ->
            val hr = prayerHours[fard.key] ?: return@forEachIndexed
            val totalMin = (hr * 60.0).roundToInt()

            if (prefs.notificationsEnabled) {
                val preMin = totalMin - prefs.notifyBeforeMinutes
                val triggerCal = (dayBase.clone() as Calendar).apply {
                    add(Calendar.MINUTE, preMin)
                    if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
                }
                val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
                    action = PrayerAlarmReceiver.ACTION_PRE_PRAYER_ALARM
                    putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_KEY, fard.key)
                    putExtra(PrayerAlarmReceiver.EXTRA_TIME_TEXT, PrayerQiblaMath.formatPrayerTime(hr, prefs.use12Hour))
                }
                val pi = PendingIntent.getBroadcast(
                    context,
                    200 + idx,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                scheduleSafe(am, triggerCal.timeInMillis, pi)
            }

            if (prefs.postPrayerCheckInEnabled) {
                val delayMin = maxOf(5, prefs.postPrayerCheckInMinutes)
                val checkCal = (dayBase.clone() as Calendar).apply {
                    add(Calendar.MINUTE, totalMin + delayMin)
                    if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
                }
                val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
                    action = PrayerAlarmReceiver.ACTION_POST_PRAYER_CHECKIN
                    putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_KEY, fard.key)
                    putExtra(PrayerAlarmReceiver.EXTRA_TIME_TEXT, PrayerQiblaMath.formatPrayerTime(hr, prefs.use12Hour))
                }
                val pi = PendingIntent.getBroadcast(
                    context,
                    300 + idx,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                scheduleSafe(am, checkCal.timeInMillis, pi)
            }
        }

        val salawatPi = PendingIntent.getBroadcast(
            context,
            401,
            Intent(context, PrayerAlarmReceiver::class.java).apply {
                action = PrayerAlarmReceiver.ACTION_SALAWAT_REMINDER
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (prefs.salawatEnabled) {
            val intervalMs = maxOf(15, prefs.salawatIntervalMinutes) * 60_000L
            scheduleSafe(am, System.currentTimeMillis() + intervalMs, salawatPi)
        } else {
            runCatching { am.cancel(salawatPi) }
        }
    }

    private fun scheduleSafe(am: AlarmManager, triggerAtMillis: Long, pi: PendingIntent) {
        runCatching {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }
    }
}
