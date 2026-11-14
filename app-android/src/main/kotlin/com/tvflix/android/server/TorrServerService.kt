package com.tvflix.android.server

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.tvflix.android.MainActivity
import java.io.File
import kotlin.concurrent.thread

class TorrServerService : Service() {
    private val installer by lazy { TorrServerAssetInstaller(applicationContext) }
    private val serverCacheDir by lazy { File(applicationContext.cacheDir, "torrserver").apply { mkdirs() } }
    private var process: Process? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundWithNotification()
        if (process.isNotRunning()) {
            thread(name = "tvflix-torrserver-start") {
                try {
                    startProcess()
                } catch (error: Throwable) {
                    android.util.Log.e("TorrServerService", "Cannot start TorrServe", error)
                    stopSelf()
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        process?.destroy()
        process = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    @Synchronized
    private fun startProcess() {
        if (!process.isNotRunning()) return
        val binary = installer.install()
        val logFile = File(serverCacheDir, "torrserver.log")
        process = ProcessBuilder(
            binary.absolutePath,
            "--path", serverCacheDir.absolutePath,
            "--logpath", logFile.absolutePath
        )
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.appendTo(logFile))
            .start()
    }

    private fun Process?.isNotRunning(): Boolean {
        if (this == null) return true
        return try {
            exitValue()
            true
        } catch (_: IllegalThreadStateException) {
            false
        }
    }

    private fun startForegroundWithNotification() {
        val notification = createNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "TorrServe", NotificationManager.IMPORTANCE_LOW)
            )
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return builder
            .setContentTitle("TV-Flix")
            .setContentText("TorrServe запущен")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setContentIntent(contentIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "com.tvflix.android.action.START_TORRSERVER"
        const val ACTION_STOP = "com.tvflix.android.action.STOP_TORRSERVER"
        private const val CHANNEL_ID = "torrserver"
        private const val NOTIFICATION_ID = 145
    }
}
