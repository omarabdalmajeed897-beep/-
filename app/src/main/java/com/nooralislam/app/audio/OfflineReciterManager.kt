package com.nooralislam.app.audio

import android.content.Context
import com.nooralislam.app.data.ReciterInfo
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

object OfflineReciterManager {
    private fun dirForReciter(context: Context, reciterId: String): File {
        val d = File(context.filesDir, "offline_reciters/$reciterId")
        if (!d.exists()) d.mkdirs()
        return d
    }

    fun localSurahFile(context: Context, reciterId: String, surahId: Int): File {
        val fileName = String.format(Locale.US, "%03d.mp3", surahId)
        return File(dirForReciter(context, reciterId), fileName)
    }

    fun buildSurahUrl(reciter: ReciterInfo, surahId: Int): String {
        val base = reciter.serverBaseUrl.trimEnd('/')
        return String.format(Locale.US, "%s/%03d.mp3", base, surahId)
    }

    fun isSurahDownloaded(context: Context, reciterId: String, surahId: Int): Boolean {
        val f = localSurahFile(context, reciterId, surahId)
        return f.exists() && f.length() > 4096L
    }

    fun downloadedCount(context: Context, reciterId: String): Int {
        val d = File(context.filesDir, "offline_reciters/$reciterId")
        if (!d.exists()) return 0
        return d.listFiles()?.count { it.name.endsWith(".mp3") && it.length() > 4096L } ?: 0
    }

    fun downloadSurah(context: Context, reciter: ReciterInfo, surahId: Int): Boolean {
        val target = localSurahFile(context, reciter.id, surahId)
        val tmp = File(target.parentFile, "${target.name}.part")
        return try {
            val conn = URL(buildSurahUrl(reciter, surahId)).openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.connect()
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return false
            }
            conn.inputStream.use { input ->
                FileOutputStream(tmp).use { output ->
                    val buf = ByteArray(16384)
                    while (true) {
                        val r = input.read(buf)
                        if (r <= 0) break
                        output.write(buf, 0, r)
                    }
                }
            }
            conn.disconnect()
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        } catch (_: Exception) {
            if (tmp.exists()) tmp.delete()
            false
        }
    }
}
