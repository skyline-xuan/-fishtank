package com.example.fishtank.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.fishtank.data.FishTankRepository
import com.example.fishtank.notification.LiveCapsuleNotifications

class NoteService : Service() {

    private val serviceStartTime = System.currentTimeMillis()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        FishTankRepository.ensureInitialized(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_UPDATE_NOTE -> {
                val note = intent.getStringExtra(EXTRA_CONTENT).orEmpty().trim()
                return applyNoteUpdate(note)
            }

            ACTION_CLEAR_NOTE -> {
                return applyNoteUpdate("")
            }

            else -> {
                val savedNote = FishTankRepository.readPersistedNote(this).trim()
                return if (savedNote.isNotEmpty()) {
                    if (showForegroundCapsule(savedNote)) START_STICKY else {
                        stopSelf()
                        START_NOT_STICKY
                    }
                } else {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    START_NOT_STICKY
                }
            }
        }
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
    }

    private fun applyNoteUpdate(content: String): Int {
        FishTankRepository.updateNote(this, content)
        return if (content.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            getSystemService(NotificationManager::class.java)
                ?.cancel(LiveCapsuleNotifications.NOTE_NOTIFICATION_ID)
            stopSelf()
            START_NOT_STICKY
        } else {
            if (showForegroundCapsule(content)) START_STICKY else {
                stopSelf()
                START_NOT_STICKY
            }
        }
    }

    private fun showForegroundCapsule(content: String): Boolean {
        val notification = LiveCapsuleNotifications.buildNoteCapsule(
            context = this,
            content = content,
            startTimeMillis = serviceStartTime
        )
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    LiveCapsuleNotifications.NOTE_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(LiveCapsuleNotifications.NOTE_NOTIFICATION_ID, notification)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start foreground for NoteService", e)
            false
        }
    }

    companion object {
        private const val TAG = "NoteService"

        const val ACTION_UPDATE_NOTE = "com.example.fishtank.action.UPDATE_NOTE"
        const val ACTION_CLEAR_NOTE = "com.example.fishtank.action.CLEAR_NOTE"
        const val EXTRA_CONTENT = "EXTRA_CONTENT"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun showNote(context: Context, rawContent: String): Boolean {
            val content = rawContent.trim()
            if (content.isEmpty()) {
                clearNote(context)
                return false
            }
            val appContext = context.applicationContext
            FishTankRepository.updateNote(appContext, content)
            val intent = Intent(appContext, NoteService::class.java).apply {
                action = ACTION_UPDATE_NOTE
                putExtra(EXTRA_CONTENT, content)
            }
            return try {
                ContextCompat.startForegroundService(appContext, intent)
                true
            } catch (e: Exception) {
                Log.w(TAG, "Failed to start NoteService", e)
                false
            }
        }

        fun clearNote(context: Context) {
            val appContext = context.applicationContext
            FishTankRepository.updateNote(appContext, "")
            appContext.stopService(Intent(appContext, NoteService::class.java))
            appContext.getSystemService(NotificationManager::class.java)
                ?.cancel(LiveCapsuleNotifications.NOTE_NOTIFICATION_ID)
        }

        fun refreshStyleIfRunning(context: Context) {
            if (!isRunning) return
            val note = FishTankRepository.readPersistedNote(context).trim()
            if (note.isNotEmpty()) {
                showNote(context, note)
            }
        }
    }
}
