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
                val recordHistory = intent.getBooleanExtra(EXTRA_RECORD_HISTORY, true)
                return applyNoteUpdate(note, recordHistory = recordHistory)
            }

            ACTION_CLEAR_NOTE -> {
                return applyNoteUpdate("", recordHistory = false)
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

    private fun applyNoteUpdate(content: String, recordHistory: Boolean = true): Int {
        FishTankRepository.updateNote(this, content, recordHistory = recordHistory)
        return if (content.isEmpty()) {
            activeStartTime = 0L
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
        val startTime = ensureActiveStartTime()
        val notification = LiveCapsuleNotifications.buildNoteCapsule(
            context = this,
            content = content,
            startTimeMillis = startTime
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
            getSystemService(NotificationManager::class.java)
                ?.notify(LiveCapsuleNotifications.NOTE_NOTIFICATION_ID, notification)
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
        const val EXTRA_RECORD_HISTORY = "EXTRA_RECORD_HISTORY"

        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        private var activeStartTime: Long = 0L

        private fun ensureActiveStartTime(): Long {
            val current = activeStartTime
            if (current != 0L) return current
            val now = System.currentTimeMillis()
            activeStartTime = now
            return now
        }

        fun showNote(context: Context, rawContent: String, recordHistory: Boolean = true): Boolean {
            val content = rawContent.trim()
            if (content.isEmpty()) {
                clearNote(context)
                return false
            }
            val appContext = context.applicationContext
            FishTankRepository.updateNote(appContext, content, recordHistory = recordHistory)

            // Post directly via NotificationManager first so the status-bar Live Capsule appears
            // immediately without waiting for foreground service cold start or Android 12+ deferral.
            val startTime = ensureActiveStartTime()
            val instantNotification = LiveCapsuleNotifications.buildNoteCapsule(
                context = appContext,
                content = content,
                startTimeMillis = startTime
            )
            runCatching {
                appContext.getSystemService(NotificationManager::class.java)
                    ?.notify(LiveCapsuleNotifications.NOTE_NOTIFICATION_ID, instantNotification)
            }

            val intent = Intent(appContext, NoteService::class.java).apply {
                action = ACTION_UPDATE_NOTE
                putExtra(EXTRA_CONTENT, content)
                putExtra(EXTRA_RECORD_HISTORY, false)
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
            activeStartTime = 0L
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
                showNote(context, note, recordHistory = false)
            }
        }
    }
}
