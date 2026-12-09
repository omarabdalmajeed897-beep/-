package com.nooralislam.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import com.nooralislam.app.MainActivity
import com.nooralislam.app.R
import com.nooralislam.app.data.ADHAN_SOUNDS
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

class AdhanForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "noor_adhan_playback_channel"
        const val NOTIF_ID = 7001
        const val ACTION_PLAY_ADHAN = "com.nooralislam.app.ACTION_PLAY_ADHAN"
        const val ACTION_PLAY_SALAWAT = "com.nooralislam.app.ACTION_PLAY_SALAWAT"
        const val ACTION_STOP_ALERT = "com.nooralislam.app.ACTION_STOP_ALERT"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_SOUND_ID = "extra_sound_id"
        const val EXTRA_PHRASE = "extra_phrase"

        private val _isPlaying = MutableStateFlow(false)
        val isPlaying: StateFlow<Boolean> = _isPlaying

        fun startAdhan(context: Context, title: String, body: String, soundId: String) {
            val intent = Intent(context, AdhanForegroundService::class.java).apply {
                action = ACTION_PLAY_ADHAN
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_BODY, body)
                putExtra(EXTRA_SOUND_ID, soundId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun startSalawatVoice(context: Context, title: String, phrase: String) {
            val intent = Intent(context, AdhanForegroundService::class.java).apply {
                action = ACTION_PLAY_SALAWAT
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_PHRASE, phrase)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopPlayback(context: Context) {
            _isPlaying.value = false
            val intent = Intent(context, AdhanForegroundService::class.java).apply {
                action = ACTION_STOP_ALERT
            }
            runCatching { context.stopService(intent) }
        }
    }

    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val autoStopRunnable = Runnable { stopAllAndFinish() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        val action = intent?.action ?: ACTION_PLAY_ADHAN
        if (action == ACTION_STOP_ALERT) {
            stopAllAndFinish()
            return START_NOT_STICKY
        }

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "نور الإسلام"
        val body = intent?.getStringExtra(EXTRA_BODY)
            ?: intent?.getStringExtra(EXTRA_PHRASE)
            ?: "اللهم صلِّ وسلِّم على نبينا محمد"

        val notif = buildForegroundNotification(title, body)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        releaseAudioOnly()
        _isPlaying.value = true

        if (action == ACTION_PLAY_SALAWAT) {
            val phrase = intent?.getStringExtra(EXTRA_PHRASE)
                ?: "اللهم صلِّ وسلِّم وبارك على نبينا محمد وعلى آله وصحبه أجمعين"
            speakSalawat(phrase)
        } else {
            val soundId = intent?.getStringExtra(EXTRA_SOUND_ID) ?: "makkah"
            playAdhanAudio(soundId)
        }

        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "تشغيل الأذان والتذكير الصوتي",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "تشغيل الأذان والتذكير بالصلاة على النبي في الخلفية مع زر كتم فوري"
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun buildForegroundNotification(title: String, body: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            101,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val muteIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, AdhanForegroundService::class.java).apply { action = ACTION_STOP_ALERT },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.noor_logo)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_lock_silent_mode, "كتم الصوت", muteIntent)
            .build()
    }

    private fun playAdhanAudio(soundId: String) {
        val url = ADHAN_SOUNDS.find { it.id == soundId }?.url
        if (url.isNullOrBlank()) {
            playGentleToneFallback()
            return
        }
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(url)
                setOnPreparedListener { it.start() }
                setOnCompletionListener { stopAllAndFinish() }
                setOnErrorListener { _, _, _ ->
                    playGentleToneFallback()
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
            mainHandler.postDelayed(autoStopRunnable, 210_000L)
        } catch (_: Exception) {
            playGentleToneFallback()
        }
    }

    private fun playGentleToneFallback() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_ALARM, 85)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 1200)
            mainHandler.postDelayed({ runCatching { tone.release() } }, 1400L)
        }
        mainHandler.postDelayed(autoStopRunnable, 1800L)
    }

    private fun speakSalawat(phrase: String) {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 220)
            mainHandler.postDelayed({ runCatching { tone.release() } }, 400L)
        }

        tts = TextToSpeech(applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val saLocale = Locale("ar", "SA")
                val res = engine.setLanguage(saLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale("ar"))
                }
                engine.setSpeechRate(0.92f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        mainHandler.post { stopAllAndFinish() }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post { stopAllAndFinish() }
                    }
                })
                engine.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "salawat_tts")
                mainHandler.postDelayed(autoStopRunnable, 15_000L)
            } else {
                mainHandler.postDelayed(autoStopRunnable, 1600L)
            }
        }
    }

    private fun releaseAudioOnly() {
        mainHandler.removeCallbacks(autoStopRunnable)
        mediaPlayer?.let {
            runCatching {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        mediaPlayer = null
        tts?.let {
            runCatching {
                it.stop()
                it.shutdown()
            }
        }
        tts = null
    }

    private fun stopAllAndFinish() {
        releaseAudioOnly()
        _isPlaying.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        releaseAudioOnly()
        _isPlaying.value = false
        super.onDestroy()
    }
}
