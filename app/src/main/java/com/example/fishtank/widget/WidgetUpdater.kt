package com.example.fishtank.widget

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object WidgetUpdater {
    private const val TAG = "WidgetUpdater"
    private const val UPDATE_COALESCE_DELAY_MS = 180L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private var pendingJob: Job? = null

    /**
     * Coalesces rapid back-to-back state updates (e.g., ACL connect + name + battery + note)
     * into a single Glance widget IPC refresh to eliminate redundant binder & RemoteViews churn.
     */
    fun requestUpdate(context: Context, immediate: Boolean = false) {
        val appContext = context.applicationContext
        synchronized(lock) {
            pendingJob?.cancel()
            pendingJob = scope.launch {
                if (!immediate) {
                    delay(UPDATE_COALESCE_DELAY_MS)
                }
                try {
                    NoteWidget().updateAll(appContext)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to update NoteWidget", e)
                }
                try {
                    FishTankWidget().updateAll(appContext)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to update FishTankWidget", e)
                }
            }
        }
    }
}
