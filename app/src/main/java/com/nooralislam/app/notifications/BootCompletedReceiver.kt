package com.nooralislam.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nooralislam.app.widget.PrayerWidgetProvider

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NotificationScheduler.rescheduleAll(context)
        PrayerWidgetProvider.updateAllWidgets(context)
    }
}
