package com.multimice.app.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder

class ControlService : Service() {
    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("multimice", "multimice connection", NotificationManager.IMPORTANCE_LOW))
        val notification = Notification.Builder(this, "multimice").setContentTitle("multimice active").setContentText("Connected controls are ready").setSmallIcon(android.R.drawable.ic_menu_mylocation).build()
        startForeground(1, notification)
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
