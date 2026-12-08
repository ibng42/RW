package com.example.vidgrab

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.IBinder

class DownloadService : Service() {
    private var running = 0

    override fun onBind(i: Intent?): IBinder? = null

    private fun notif(text: String): Notification =
        Notification.Builder(this, "dl")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("VidGrab")
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .build()

    private fun refresh() {
        val active = Tasks.list.filter { it.state == 0 }
        val text = if (active.isEmpty()) "Finished" else "${active.size} active · ${active.last().progress}"
        getSystemService(NotificationManager::class.java).notify(1, notif(text))
    }

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("dl", "Downloads", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, notif("Starting..."))
        val t = Tasks.list.firstOrNull { it.id == i?.getIntExtra("id", -1) }
        val ua = i?.getStringExtra("ua") ?: "Mozilla/5.0"
        if (t == null) { stopSelf(); return START_NOT_STICKY }
        synchronized(this) { running++ }
        Thread {
            try {
                HlsDownloader(applicationContext).run(t, ua) { Tasks.changed(); refresh() }
            } finally {
                synchronized(this) {
                    running--
                    if (running == 0) { stopForeground(STOP_FOREGROUND_DETACH); stopSelf() }
                }
            }
        }.start()
        return START_NOT_STICKY
    }
}
