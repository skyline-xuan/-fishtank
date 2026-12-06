package com.example.fishtank.data

import android.content.Context
import android.content.SharedPreferences
import com.example.fishtank.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object FishTankRepository {

    const val PREFS_NAME = "FishTankPrefs"
    const val KEY_DEVICE_NAME = "KEY_DEVICE_NAME"
    const val KEY_BATTERY_LEVEL = "KEY_BATTERY_LEVEL"
    const val KEY_IS_CONNECTED = "KEY_IS_CONNECTED"
    const val KEY_NOTE = "KEY_NOTE"
    const val KEY_PROMOTED_HINT_DISMISSED = "KEY_PROMOTED_HINT_DISMISSED"

    @Volatile
    private var initialized = false

    private val _earbudState = MutableStateFlow(EarbudState())
    val earbudState: StateFlow<EarbudState> = _earbudState.asStateFlow()

    private val _noteContent = MutableStateFlow("")
    val noteContent: StateFlow<String> = _noteContent.asStateFlow()

    private val _promotedHintDismissed = MutableStateFlow(false)
    val promotedHintDismissed: StateFlow<Boolean> = _promotedHintDismissed.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val sp = prefs(context)
            val savedLevel = sp.getInt(KEY_BATTERY_LEVEL, -1)
            val savedName = sp.getString(KEY_DEVICE_NAME, "") ?: ""
            val savedConnected = sp.getBoolean(KEY_IS_CONNECTED, savedLevel in 0..100 && savedName.isNotBlank())
            _earbudState.value = EarbudState(
                isConnected = savedConnected,
                deviceName = if (savedConnected) savedName else "",
                batteryLevel = if (savedConnected) savedLevel else -1
            )
            _noteContent.value = sp.getString(KEY_NOTE, "") ?: ""
            _promotedHintDismissed.value = sp.getBoolean(KEY_PROMOTED_HINT_DISMISSED, false)
            initialized = true
        }
    }

    fun readPersistedEarbudState(context: Context): EarbudState {
        ensureInitialized(context)
        return _earbudState.value
    }

    fun readPersistedNote(context: Context): String {
        ensureInitialized(context)
        return _noteContent.value
    }

    fun updateEarbudState(
        context: Context,
        deviceName: String? = null,
        batteryLevel: Int? = null,
        isConnected: Boolean = true
    ): EarbudState {
        ensureInitialized(context)
        val current = _earbudState.value
        val resolvedName = deviceName?.takeIf { it.isNotBlank() } ?: current.deviceName
        val resolvedLevel = when {
            batteryLevel != null && batteryLevel in 0..100 -> batteryLevel
            batteryLevel == -1 && !isConnected -> -1
            else -> current.batteryLevel
        }
        val next = EarbudState(
            isConnected = isConnected,
            deviceName = if (isConnected) resolvedName else "",
            batteryLevel = if (isConnected) resolvedLevel else -1
        )
        if (next != current) {
            _earbudState.value = next
            prefs(context).edit()
                .putBoolean(KEY_IS_CONNECTED, next.isConnected)
                .putString(KEY_DEVICE_NAME, next.deviceName)
                .putInt(KEY_BATTERY_LEVEL, next.batteryLevel)
                .apply()
            WidgetUpdater.requestUpdate(context)
        }
        return next
    }

    fun clearEarbudState(context: Context) {
        ensureInitialized(context)
        val cleared = EarbudState()
        _earbudState.value = cleared
        prefs(context).edit()
            .putBoolean(KEY_IS_CONNECTED, false)
            .putString(KEY_DEVICE_NAME, "")
            .putInt(KEY_BATTERY_LEVEL, -1)
            .apply()
        WidgetUpdater.requestUpdate(context)
    }

    fun updateNote(context: Context, content: String) {
        ensureInitialized(context)
        val normalized = content.trim()
        _noteContent.value = normalized
        prefs(context).edit()
            .putString(KEY_NOTE, normalized)
            .apply()
        WidgetUpdater.requestUpdate(context)
    }

    fun dismissPromotedHint(context: Context) {
        ensureInitialized(context)
        _promotedHintDismissed.value = true
        prefs(context).edit()
            .putBoolean(KEY_PROMOTED_HINT_DISMISSED, true)
            .apply()
    }
}
