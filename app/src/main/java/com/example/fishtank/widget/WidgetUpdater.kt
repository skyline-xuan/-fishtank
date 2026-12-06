package com.example.fishtank.widget

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object WidgetUpdater {
    private const val TAG = "WidgetUpdater"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun requestUpdate(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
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
