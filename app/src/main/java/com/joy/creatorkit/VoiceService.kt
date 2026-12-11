package com.joy.creatorkit

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.MediaStore
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** স্ক্রিন বন্ধ থাকলেও ভয়েস নোট রেকর্ড চালু রাখে (foreground service)। */
class VoiceService : Service() {

    companion object {
        const val ACTION_START = "com.joy.creatorkit.START"
        const val ACTION_STOP = "com.joy.creatorkit.STOP"
        @Volatile var recording = false
        @Volatile var startedAt = 0L
        private const val CHANNEL = "voice"
    }

    private var rec: MediaRecorder? = null
    private var pfd: ParcelFileDescriptor? = null
    private var uri: Uri? = null
    private val main = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) stopRec() else startRec()
        return START_NOT_STICKY
    }

    private fun startFg() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Voice", NotificationManager.IMPORTANCE_LOW))
        val stopPi = PendingIntent.getService(
            this, 0, Intent(this, VoiceService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_pause), "⏹ থামান", stopPi
        ).build()
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("আইডিয়া রেকর্ড হচ্ছে")
            .setContentText("থামাতে নিচের বাটন চাপুন")
            .setOngoing(true)
            .addAction(stopAction)
            .build()
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(1, n)
        }
    }

    @Suppress("DEPRECATION")
    private fun startRec() {
        startFg()
        if (recording) return
        try {
            val name = "idea-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".m4a"
            val cv = ContentValues()
            cv.put(MediaStore.Audio.Media.DISPLAY_NAME, name)
            cv.put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
            cv.put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/IdeaNotes")
            cv.put(MediaStore.Audio.Media.IS_PENDING, 1)
            val u = contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cv)
                ?: throw IllegalStateException("ফাইল বানানো যায়নি")
            uri = u
            val p = contentResolver.openFileDescriptor(u, "rw")
                ?: throw IllegalStateException("ফাইল খোলা যায়নি")
            pfd = p

            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(128000)
            r.setAudioSamplingRate(44100)
            r.setAudioChannels(1)
            r.setOutputFile(p.fileDescriptor)
            r.prepare()
            r.start()
            rec = r
            startedAt = SystemClock.elapsedRealtime()
            recording = true
        } catch (e: Exception) {
            safe { rec?.release() }
            rec = null
            safe { pfd?.close() }
            safe { uri?.let { contentResolver.delete(it, null, null) } }
            main.post { Toast.makeText(applicationContext, "রেকর্ড শুরু করা যায়নি: " + e.message, Toast.LENGTH_LONG).show() }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun stopRec() {
        if (!recording) {
            stopSelf()
            return
        }
        var tooShort = false
        try { rec?.stop() } catch (_: RuntimeException) { tooShort = true }
        safe { rec?.release() }
        rec = null
        safe { pfd?.close() }
        pfd = null
        val u = uri
        if (u != null) {
            if (tooShort) {
                safe { contentResolver.delete(u, null, null) }
            } else {
                safe {
                    val cv = ContentValues()
                    cv.put(MediaStore.Audio.Media.IS_PENDING, 0)
                    contentResolver.update(u, cv, null, null)
                }
            }
        }
        recording = false
        val msg = if (tooShort) "রেকর্ডিং খুব ছোট ছিল, সেভ হয়নি" else "সেভ হয়েছে ✅"
        main.post { Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show() }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private inline fun safe(block: () -> Unit) {
        try { block() } catch (_: Exception) { }
    }
}
