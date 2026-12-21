package com.example.server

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
import com.example.AirBridgeApp
import com.example.MainActivity
import com.example.R

class TransferServerService : Service() {
  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val app = application as AirBridgeApp
    when (intent?.action) {
      ACTION_STOP -> {
        app.serverManager.stopServer(stopService = false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return START_NOT_STICKY
      }
      else -> {
        val url = intent?.getStringExtra(EXTRA_URL) ?: "local Wi-Fi"
        ensureChannel()
        val notification = buildNotification(url)
        runCatching {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
              NOTIFICATION_ID,
              notification,
              ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
          } else {
            startForeground(NOTIFICATION_ID, notification)
          }
        }
        return START_STICKY
      }
    }
  }

  private fun ensureChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java)
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          getString(R.string.notif_channel_name),
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          description = getString(R.string.notif_channel_desc)
          setShowBadge(false)
        }
      manager.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(url: String): Notification {
    val openIntent =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    val stopIntent =
      PendingIntent.getService(
        this,
        1,
        Intent(this, TransferServerService::class.java).apply { action = ACTION_STOP },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_stat_airbridge)
      .setContentTitle(getString(R.string.notif_server_title))
      .setContentText(getString(R.string.notif_server_body, url))
      .setOngoing(true)
      .setContentIntent(openIntent)
      .addAction(0, getString(R.string.notif_action_stop), stopIntent)
      .build()
  }

  companion object {
    const val CHANNEL_ID = "airbridge_server_channel"
    const val NOTIFICATION_ID = 1042
    const val ACTION_START = "com.example.action.START_SERVER"
    const val ACTION_STOP = "com.example.action.STOP_SERVER"
    const val EXTRA_URL = "extra_url"
  }
}
