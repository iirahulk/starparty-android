package com.starparty.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.starparty.app.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

object WatchPartySession {
    @Volatile var isActive: Boolean = false
    @Volatile var isPlaying: Boolean = false
    @Volatile var title: String = ""
    @Volatile var isFullscreen: Boolean = false
}

/**
 * Lightweight mediaPlayback foreground service so Hotstar Watch Party audio stays alive
 * smoothly while the user minimizes StarParty or enters PiP mode.
 */
class WatchPartyMediaService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "StarParty Playback",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Keeps Hotstar Watch Party active while minimized"
                setShowBadge(false)
            }
            mgr.createNotificationChannel(ch)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "StarParty Active" }
        val roomName = intent?.getStringExtra(EXTRA_ROOM).orEmpty().ifBlank { "Watch Party" }
        val notif = buildNotification(title, roomName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, notif)
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(title: String, roomName: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText("$roomName • Tap to return")
            .setContentIntent(pi)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "starparty_playback"
        private const val NOTIF_ID = 3101
        private const val ACTION_START = "com.starparty.app.START_PARTY"
        private const val ACTION_STOP = "com.starparty.app.STOP_PARTY"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_ROOM = "room"

        fun start(context: Context, title: String, roomName: String) {
            val intent = Intent(context, WatchPartyMediaService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ROOM, roomName)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
                else context.startService(intent)
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, WatchPartyMediaService::class.java).apply { action = ACTION_STOP }) }
        }
    }
}

/**
 * Captures real microphone amplitude while the user unmutes inside a room so the speaking
 * ring and live voice indicator pulse with actual voice input.
 * Note: Multi-device remote audio transport plugs into VoiceChatRepository (LiveKit / WebRTC / Agora).
 */
class LiveMicLevelMonitor {
    @Volatile
    private var running = false

    @Suppress("MissingPermission")
    suspend fun monitor(onLevel: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val sampleRate = 16_000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) return@withContext

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf,
            )
        }.getOrNull() ?: return@withContext

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return@withContext
        }

        val buffer = ShortArray(minBuf / 2)
        running = true
        try {
            recorder.startRecording()
            while (running) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    var peak = 0
                    for (i in 0 until read) {
                        val v = abs(buffer[i].toInt())
                        if (v > peak) peak = v
                    }
                    onLevel((peak / 16_000f).coerceIn(0f, 1f))
                }
                kotlinx.coroutines.delay(90L)
            }
        } catch (_: Throwable) {
            // Gracefully stop on permission revoke or audio focus loss
        } finally {
            running = false
            runCatching { recorder.stop() }
            recorder.release()
            onLevel(0f)
        }
    }

    fun stop() {
        running = false
    }
}
