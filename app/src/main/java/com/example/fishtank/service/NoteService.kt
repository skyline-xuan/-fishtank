package com.example.fishtank.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat // 🔥 使用 Compat
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import com.example.fishtank.R
import com.example.fishtank.ui.MainActivity
import com.example.fishtank.widget.NoteWidget

// 🔥 引入我们的“便利贴”
import com.example.fishtank.util.enableCapsule
import com.example.fishtank.util.setCapsuleText

class NoteService : Service() {

    private val CHANNEL_ID = "live_capsule_final"
    private val NOTIFICATION_ID = 8888
    private val PREFS_NAME = "FishTankPrefs"

    override fun onBind(intent: Intent?): IBinder? { return null }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if ("ACTION_UPDATE_NOTE" == action) {
            val note = intent?.getStringExtra("EXTRA_CONTENT") ?: ""
            updateNote(note)
        } else if ("ACTION_CLEAR_NOTE" == action) {
            updateNote("")
        } else {
            val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedNote = prefs.getString("KEY_NOTE", "") ?: ""
            if (savedNote.isNotEmpty()) showNotification(savedNote)
        }
        return START_STICKY
    }

    private fun updateNote(content: String) {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString("KEY_NOTE", content).apply()
        MainScope().launch { try { NoteWidget().updateAll(applicationContext) } catch (e: Exception) {} }

        if (content.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            showNotification(content)
        }
    }

    private fun showNotification(content: String) {
        createNotificationChannel()

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // 使用 NotificationCompat.Builder
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_edit)
            .setContentTitle("胶囊便签")
            .setContentText(content)
            .setContentIntent(pendingIntent)
            .setColor(Color.parseColor("#FFD700"))
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)

            // 🔥 直接调用！就像那个 GitHub 项目一样！
            .enableCapsule(true)
            .setCapsuleText(if(content.length > 6) content.substring(0, 6) + ".." else content)

        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(
                    NOTIFICATION_ID,
                    builder.build(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, builder.build())
            }
        } catch (e: Exception) {
            e.printStackTrace()
            try { startForeground(NOTIFICATION_ID, builder.build()) } catch (e2: Exception) {}
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "实时便签",
                NotificationManager.IMPORTANCE_HIGH // 三星灵动岛必须是 HIGH
            ).apply {
                setShowBadge(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}