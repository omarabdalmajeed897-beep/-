package com.nooralislam.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.nooralislam.app.MainActivity
import com.nooralislam.app.R
import com.nooralislam.app.data.AppStateStore
import com.nooralislam.app.data.FardPrayerKey
import com.nooralislam.app.data.PrayerLogStatus
import com.nooralislam.app.service.AdhanForegroundService
import com.nooralislam.app.utils.PrayerQiblaMath
import com.nooralislam.app.widget.PrayerWidgetProvider

class PrayerAlarmReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_ALERTS = "noor_prayer_alerts_channel"
        const val CHANNEL_CHECKIN = "noor_prayer_checkin_channel"
        const val CHANNEL_SALAWAT = "noor_salawat_channel"

        const val ACTION_PRE_PRAYER_ALARM = "com.nooralislam.app.ACTION_PRE_PRAYER_ALARM"
        const val ACTION_POST_PRAYER_CHECKIN = "com.nooralislam.app.ACTION_POST_PRAYER_CHECKIN"
        const val ACTION_QUICK_LOG_PRAYER = "com.nooralislam.app.ACTION_QUICK_LOG_PRAYER"
        const val ACTION_SALAWAT_REMINDER = "com.nooralislam.app.ACTION_SALAWAT_REMINDER"
        const val ACTION_MUTE_ADHAN = "com.nooralislam.app.ACTION_MUTE_ADHAN"

        const val EXTRA_PRAYER_KEY = "prayer_key"
        const val EXTRA_TIME_TEXT = "time_text"
        const val EXTRA_STATUS_KEY = "status_key"
        const val EXTRA_NOTIF_ID = "notif_id"

        private val SALAWAT_PHRASES = listOf(
            "اللهم صلِّ وسلِّم وبارك على نبينا محمد وعلى آله وصحبه أجمعين",
            "صلِّ على محمد — من صلّى عليّ صلاةً صلّى الله عليه بها عشراً",
            "اللهم صلِّ على محمد وعلى آل محمد كما صلّيت على إبراهيم وعلى آل إبراهيم"
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        ensureChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        when (intent.action) {
            ACTION_MUTE_ADHAN -> {
                AdhanForegroundService.stopPlayback(context)
                PrayerWidgetProvider.updateAllWidgets(context)
            }

            ACTION_PRE_PRAYER_ALARM -> {
                val prefs = AppStateStore.loadPrefs(context)
                val pKey = intent.getStringExtra(EXTRA_PRAYER_KEY) ?: "dhuhr"
                val timeTxt = intent.getStringExtra(EXTRA_TIME_TEXT) ?: ""
                val pName = PrayerQiblaMath.PRAYER_NAMES_AR[pKey] ?: pKey
                val title = if (prefs.notifyBeforeMinutes > 0) {
                    "اقترب موعد صلاة $pName (بعد ${prefs.notifyBeforeMinutes} دقيقة)"
                } else {
                    "حان الآن موعد أذان صلاة $pName"
                }
                val body = "التوقيت: $timeTxt — حيّ على الصلاة، حيّ على الفلاح"

                AdhanForegroundService.startAdhan(context, title, body, prefs.adhanSoundId)

                val openPi = PendingIntent.getActivity(
                    context, 501, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val mutePi = PendingIntent.getBroadcast(
                    context, 502,
                    Intent(context, PrayerAlarmReceiver::class.java).apply { action = ACTION_MUTE_ADHAN },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val notif = NotificationCompat.Builder(context, CHANNEL_ALERTS)
                    .setSmallIcon(R.drawable.noor_logo)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(openPi)
                    .addAction(android.R.drawable.ic_lock_silent_mode, "كتم الأذان", mutePi)
                    .build()
                runCatching { nm.notify(7100 + pKey.hashCode(), notif) }
                NotificationScheduler.rescheduleAll(context)
                PrayerWidgetProvider.updateAllWidgets(context)
            }

            ACTION_POST_PRAYER_CHECKIN -> {
                val pKey = intent.getStringExtra(EXTRA_PRAYER_KEY) ?: return
                val fard = FardPrayerKey.fromKey(pKey) ?: return
                val existing = AppStateStore.getTodayPrayers(context)[fard.key] ?: PrayerLogStatus.NONE
                if (existing != PrayerLogStatus.NONE) return

                val timeTxt = intent.getStringExtra(EXTRA_TIME_TEXT) ?: ""
                val notifId = 7200 + fard.ordinal
                val title = "هل صليت صلاة ${fard.labelAr}؟"
                val body = "مرت ثلث ساعة (20 دقيقة) على موعد صلاة ${fard.labelAr} ($timeTxt) — سجّل صلاتك الآن لتُضاف لإحصائياتك."

                fun actionPi(req: Int, status: PrayerLogStatus): PendingIntent {
                    val i = Intent(context, PrayerAlarmReceiver::class.java).apply {
                        action = ACTION_QUICK_LOG_PRAYER
                        putExtra(EXTRA_PRAYER_KEY, fard.key)
                        putExtra(EXTRA_STATUS_KEY, status.key)
                        putExtra(EXTRA_NOTIF_ID, notifId)
                    }
                    return PendingIntent.getBroadcast(
                        context, req, i,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                }

                val openPi = PendingIntent.getActivity(
                    context, 600 + fard.ordinal, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val notif = NotificationCompat.Builder(context, CHANNEL_CHECKIN)
                    .setSmallIcon(R.drawable.noor_logo)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(openPi)
                    .addAction(android.R.drawable.checkbox_on_background, "صليت ✓", actionPi(710 + fard.ordinal * 3, PrayerLogStatus.ON_TIME))
                    .addAction(android.R.drawable.ic_menu_recent_history, "متأخرة", actionPi(711 + fard.ordinal * 3, PrayerLogStatus.LATE))
                    .addAction(android.R.drawable.ic_delete, "لم أصلِّ", actionPi(712 + fard.ordinal * 3, PrayerLogStatus.MISSED))
                    .build()

                runCatching { nm.notify(notifId, notif) }
            }

            ACTION_QUICK_LOG_PRAYER -> {
                val pKey = intent.getStringExtra(EXTRA_PRAYER_KEY) ?: return
                val sKey = intent.getStringExtra(EXTRA_STATUS_KEY) ?: return
                val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 0)
                val fard = FardPrayerKey.fromKey(pKey) ?: return
                val status = PrayerLogStatus.fromKey(sKey)

                AppStateStore.setPrayerStatus(context, fard, status)
                if (notifId != 0) runCatching { nm.cancel(notifId) }
                PrayerWidgetProvider.updateAllWidgets(context)
            }

            ACTION_SALAWAT_REMINDER -> {
                val prefs = AppStateStore.loadPrefs(context)
                if (!prefs.salawatEnabled) return
                val idx = ((System.currentTimeMillis() / 60000L) % SALAWAT_PHRASES.size).toInt()
                val phrase = SALAWAT_PHRASES[idx]
                val title = "تذكير بالصلاة على النبي ﷺ"

                if (prefs.salawatPlayVoice) {
                    AdhanForegroundService.startSalawatVoice(context, title, phrase)
                }

                val mutePi = PendingIntent.getBroadcast(
                    context, 801,
                    Intent(context, PrayerAlarmReceiver::class.java).apply { action = ACTION_MUTE_ADHAN },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val openPi = PendingIntent.getActivity(
                    context, 802, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val notif = NotificationCompat.Builder(context, CHANNEL_SALAWAT)
                    .setSmallIcon(R.drawable.noor_logo)
                    .setContentTitle(title)
                    .setContentText(phrase)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(phrase))
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setContentIntent(openPi)
                    .addAction(android.R.drawable.ic_lock_silent_mode, "كتم الصوت", mutePi)
                    .build()

                runCatching { nm.notify(7301, notif) }
                NotificationScheduler.rescheduleAll(context)
            }
        }
    }

    private fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channels = listOf(
                NotificationChannel(CHANNEL_ALERTS, "تنبيهات الأذان", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(CHANNEL_CHECKIN, "متابعة هل صليت؟ (بعد ثلث ساعة)", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(CHANNEL_SALAWAT, "تذكير الصلاة على النبي ﷺ", NotificationManager.IMPORTANCE_DEFAULT)
            )
            channels.forEach { if (nm.getNotificationChannel(it.id) == null) nm.createNotificationChannel(it) }
        }
    }
}
