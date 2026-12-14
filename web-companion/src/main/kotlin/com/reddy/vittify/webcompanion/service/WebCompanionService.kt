package com.reddy.vittify.webcompanion.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Keeps the local Wi-Fi companion server alive while the user interacts from a desktop browser,
 * displaying a persistent notification with a 1-tap Stop action.
 */
@AndroidEntryPoint
class WebCompanionService : Service() {

    @Inject
    lateinit var controller: WebCompanionController

    companion object {
        private const val CHANNEL_ID = "vittify_web_companion_channel"
        private const val NOTIFICATION_ID = 9402
        private const val ACTION_START = "com.reddy.vittify.webcompanion.ACTION_START"
        private const val ACTION_STOP = "com.reddy.vittify.webcompanion.ACTION_STOP"
        private const val EXTRA_HOST_IP = "extra_host_ip"
        private const val EXTRA_PORT = "extra_port"

        fun start(context: Context, hostIp: String, port: Int) {
            val intent = Intent(context, WebCompanionService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_HOST_IP, hostIp)
                putExtra(EXTRA_PORT, port)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, WebCompanionService::class.java).apply {
                action = ACTION_STOP
            }
            context.stopService(intent)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            controller.stopServer()
            stopSelf()
            return START_NOT_STICKY
        }

        val hostIp = intent?.getStringExtra(EXTRA_HOST_IP).orEmpty()
        val port = intent?.getIntExtra(EXTRA_PORT, WebCompanionController.DEFAULT_PORT)
            ?: WebCompanionController.DEFAULT_PORT

        ensureNotificationChannel()
        val notification = buildNotification(hostIp, port)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_NOT_STICKY
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Web Companion",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shows when local Wi-Fi access is active for vittify.in/web"
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(hostIp: String, port: Int): Notification {
        val stopIntent = Intent(this, WebCompanionService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val address = if (hostIp.isNotBlank()) "$hostIp:$port" else "port $port"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("Vittify Web active")
            .setContentText("Listening on local Wi-Fi at $address")
            .setOngoing(true)
            .addAction(0, "Stop", stopPendingIntent)
            .build()
    }
}
