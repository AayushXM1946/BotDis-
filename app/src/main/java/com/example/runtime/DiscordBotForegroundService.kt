package com.example.runtime

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.BotStudioApplication
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Play-Policy compliant dataSync Foreground Service that keeps active Discord Gateway v10
 * WebSocket runtimes alive while the user switches apps.
 */
class DiscordBotForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val initialNotification = buildNotification(
            title = "ReXTer Live Runtime",
            statusText = "Starting Discord Gateway v10 service..."
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }

        val app = application as? BotStudioApplication ?: return
        serviceScope.launch {
            var hadActiveSession = false
            app.container.runtimeEngine.runtimeStates.collectLatest { map ->
                val onlineSnapshots = map.values.filter { it.status == RuntimeConnectionStatus.ONLINE }
                val connectingCount = map.values.count {
                    it.status == RuntimeConnectionStatus.CONNECTING || it.status == RuntimeConnectionStatus.RECONNECTING
                }
                if (onlineSnapshots.isNotEmpty() || connectingCount > 0) {
                    hadActiveSession = true
                }
                val title: String
                val text: String
                when {
                    onlineSnapshots.isNotEmpty() -> {
                        val onlineCount = onlineSnapshots.size
                        val primary = onlineSnapshots.first()
                        val tag = primary.connectedAsTag?.takeIf { it.isNotBlank() }
                        val pingSuffix = if (primary.latencyMs > 0L) " • ${primary.latencyMs}ms ping" else ""
                        title = if (onlineCount == 1 && tag != null) {
                            "$tag is Online"
                        } else {
                            "$onlineCount Discord Bot${if (onlineCount == 1) "" else "s"} Online"
                        }
                        text = "Connected to Discord Gateway v10$pingSuffix"
                    }
                    connectingCount > 0 -> {
                        title = "ReXTer Live Runtime"
                        text = "Connecting to Discord Gateway v10..."
                    }
                    !hadActiveSession -> {
                        title = "ReXTer Live Runtime"
                        text = "Initializing Discord Gateway v10..."
                    }
                    else -> {
                        title = "ReXTer Live Runtime"
                        text = "No active bots running"
                    }
                }
                val nm = getSystemService(NotificationManager::class.java)
                nm?.notify(NOTIFICATION_ID, buildNotification(title, text))
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_ALL) {
            (application as? BotStudioApplication)?.container?.runtimeEngine?.stopAllBots()
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.runtime_notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.runtime_notification_channel_desc)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, statusText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DiscordBotForegroundService::class.java).setAction(ACTION_STOP_ALL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val safeTitle = title.ifBlank { "ReXTer Live Runtime" }
        val safeBody = statusText.ifBlank { "Connected to Discord Gateway v10" }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_rexter)
            .setColor(0xFF00B8D4.toInt())
            .setContentTitle(safeTitle)
            .setContentText(safeBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(R.drawable.ic_notification_rexter, "Stop All", stopIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "discord_bot_runtime_channel_v2"
        const val NOTIFICATION_ID = 4201
        const val ACTION_STOP_ALL = "com.example.runtime.STOP_ALL"
    }
}
