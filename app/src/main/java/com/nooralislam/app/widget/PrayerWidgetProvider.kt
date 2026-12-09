package com.nooralislam.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.SystemClock
import android.widget.RemoteViews
import com.nooralislam.app.MainActivity
import com.nooralislam.app.R
import com.nooralislam.app.data.AppStateStore
import com.nooralislam.app.data.FardPrayerKey
import com.nooralislam.app.data.PrayerLogStatus
import com.nooralislam.app.data.QuranRepository
import com.nooralislam.app.service.AdhanForegroundService
import com.nooralislam.app.utils.PrayerQiblaMath
import java.util.Calendar
import kotlin.math.roundToInt

class PrayerWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_CYCLE_PRAYER = "com.nooralislam.app.ACTION_WIDGET_CYCLE_PRAYER"
        const val ACTION_MUTE_ADHAN = "com.nooralislam.app.ACTION_WIDGET_MUTE_ADHAN"
        const val ACTION_REFRESH = "com.nooralislam.app.ACTION_WIDGET_REFRESH"
        const val EXTRA_FARD_KEY = "extra_fard_key"

        fun updateAllWidgets(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, PrayerWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val i = Intent(context, PrayerWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(i)
            }
        }

        private fun renderWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.prayer_widget_layout)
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

            val next = PrayerQiblaMath.getNextPrayer(times, now)
            val qibla = PrayerQiblaMath.calculateQiblaBearing(city.lat, city.lng).roundToInt()

            views.setTextViewText(R.id.widget_hijri_date, PrayerQiblaMath.getHijriFormatted(now))
            views.setTextViewText(R.id.widget_city_qibla, "${city.nameAr} · قبلة ${qibla}°")
            views.setTextViewText(R.id.widget_next_prayer_label, "الصلاة القادمة: ${next.labelAr}")
            views.setTextViewText(R.id.widget_next_prayer_time, PrayerQiblaMath.formatPrayerTime(next.timeHours, prefs.use12Hour))

            val baseElapsed = SystemClock.elapsedRealtime() + next.remainingMillis
            views.setChronometer(R.id.widget_countdown_chrono, baseElapsed, null, true)
            views.setChronometerCountDown(R.id.widget_countdown_chrono, true)

            views.setTextViewText(R.id.widget_time_fajr, "فجر\n${PrayerQiblaMath.formatPrayerTime(times.fajr, prefs.use12Hour)}")
            views.setTextViewText(R.id.widget_time_sunrise, "شروق\n${PrayerQiblaMath.formatPrayerTime(times.sunrise, prefs.use12Hour)}")
            views.setTextViewText(R.id.widget_time_dhuhr, "ظهر\n${PrayerQiblaMath.formatPrayerTime(times.dhuhr, prefs.use12Hour)}")
            views.setTextViewText(R.id.widget_time_asr, "عصر\n${PrayerQiblaMath.formatPrayerTime(times.asr, prefs.use12Hour)}")
            views.setTextViewText(R.id.widget_time_maghrib, "مغرب\n${PrayerQiblaMath.formatPrayerTime(times.maghrib, prefs.use12Hour)}")
            views.setTextViewText(R.id.widget_time_isha, "عشاء\n${PrayerQiblaMath.formatPrayerTime(times.isha, prefs.use12Hour)}")

            val todayLog = AppStateStore.getTodayPrayers(context)
            val (loggedCount, commitPct) = AppStateStore.getTodayCommitmentStats(context)
            views.setTextViewText(
                R.id.widget_stats_summary,
                "متابعة صلوات اليوم (تُحسب بالإحصائيات): $loggedCount/5 · التزام $commitPct%"
            )

            val fardViews = listOf(
                FardPrayerKey.FAJR to R.id.widget_fard_fajr,
                FardPrayerKey.DHUHR to R.id.widget_fard_dhuhr,
                FardPrayerKey.ASR to R.id.widget_fard_asr,
                FardPrayerKey.MAGHRIB to R.id.widget_fard_maghrib,
                FardPrayerKey.ISHA to R.id.widget_fard_isha
            )

            fardViews.forEachIndexed { idx, (fard, viewId) ->
                val status = todayLog[fard.key] ?: PrayerLogStatus.NONE
                val bg = when (status) {
                    PrayerLogStatus.ON_TIME -> R.drawable.widget_pill_ontime
                    PrayerLogStatus.LATE -> R.drawable.widget_pill_late
                    PrayerLogStatus.MISSED -> R.drawable.widget_pill_missed
                    PrayerLogStatus.NONE -> R.drawable.widget_pill_none
                }
                val shortLabel = fard.labelAr.removePrefix("ال")
                views.setTextViewText(viewId, "$shortLabel\n${status.shortAr}")
                views.setInt(viewId, "setBackgroundResource", bg)
                views.setTextColor(viewId, Color.WHITE)

                val clickIntent = Intent(context, PrayerWidgetProvider::class.java).apply {
                    action = ACTION_CYCLE_PRAYER
                    putExtra(EXTRA_FARD_KEY, fard.key)
                }
                val pi = PendingIntent.getBroadcast(
                    context, 900 + idx, clickIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(viewId, pi)
            }

            val mutePi = PendingIntent.getBroadcast(
                context, 950,
                Intent(context, PrayerWidgetProvider::class.java).apply { action = ACTION_MUTE_ADHAN },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_mute, mutePi)

            val openPi = PendingIntent.getActivity(
                context, 951,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_next_card, openPi)

            mgr.updateAppWidget(widgetId, views)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { renderWidget(context, appWidgetManager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_CYCLE_PRAYER -> {
                val fKey = intent.getStringExtra(EXTRA_FARD_KEY) ?: return
                val fard = FardPrayerKey.fromKey(fKey) ?: return
                val current = AppStateStore.getTodayPrayers(context)[fard.key] ?: PrayerLogStatus.NONE
                AppStateStore.setPrayerStatus(context, fard, current.nextCycle())
                updateAllWidgets(context)
            }
            ACTION_MUTE_ADHAN -> {
                AdhanForegroundService.stopPlayback(context)
                updateAllWidgets(context)
            }
            ACTION_REFRESH -> {
                updateAllWidgets(context)
            }
        }
    }
}
