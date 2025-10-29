package com.example.autoclicker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.example.autoclicker.models.ClickStep

class AutoClickService : Service() {
    
    companion object {
        private const val TAG = "AutoClickService"
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "auto_click_channel"
    }
    
    private val binder = AutoClickBinder()
    private var isServiceRunning = false
    
    inner class AutoClickBinder : Binder() {
        fun getService(): AutoClickService = this@AutoClickService
    }
    
    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "AutoClickService created")
        createNotificationChannel()
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "AutoClickService started")
        
        val notification = createNotification()
        startForeground(NOTIFICATION_ID, notification)
        isServiceRunning = true
        
        return START_STICKY
    }
    
    override fun onBind(intent: Intent?): IBinder {
        return binder
    }
    
    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "AutoClickService destroyed")
        isServiceRunning = false
    }
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Auto Click Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Service for auto clicking functionality"
            }
            
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }
    
    private fun createNotification(): Notification {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Auto Clicker")
                .setContentText("Auto click service is running")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .build()
        } else {
            Notification.Builder(this)
                .setContentTitle("Auto Clicker")
                .setContentText("Auto click service is running")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .build()
        }
    }
    
    fun startAutoClickSequence(steps: List<ClickStep>) {
        // Service ini akan berkomunikasi dengan Accessibility Service
        Log.d(TAG, "Starting auto click sequence with ${steps.size} steps")
    }
    
    fun stopAutoClickSequence() {
        Log.d(TAG, "Stopping auto click sequence")
    }
    
    fun isRunning(): Boolean = isServiceRunning
}