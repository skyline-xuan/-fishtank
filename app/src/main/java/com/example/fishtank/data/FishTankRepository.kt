package com.example.fishtank.data

import android.content.Context
import android.content.SharedPreferences
import com.example.fishtank.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val storedValue: Int, val label: String) {
    SYSTEM(0, "跟随系统"),
    LIGHT(1, "浅色"),
    DARK(2, "深色");

    companion object {
        fun fromStored(value: Int): ThemeMode = entries.firstOrNull { it.storedValue == value } ?: SYSTEM
    }
}

object CapsuleColorDefaults {
    const val DEFAULT_BATTERY_COLOR: Int = 0xFF5DADE2.toInt()
    const val DEFAULT_NOTE_COLOR: Int = 0xFFFFD700.toInt()

    val PRESET_COLORS: List<Pair<String, Int>> = listOf(
        "天青蓝" to 0xFF5DADE2.toInt(),
        "琥珀金" to 0xFFFFD700.toInt(),
        "翡翠绿" to 0xFF34C759.toInt(),
        "珊瑚红" to 0xFFFF6B6B.toInt(),
        "梦幻紫" to 0xFFAF52DE.toInt(),
        "活力橙" to 0xFFFF9500.toInt(),
        "碧玉青" to 0xFF00C7BE.toInt(),
        "樱桃粉" to 0xFFFF2D55.toInt()
    )

    fun parseHexColorOrNull(raw: String): Int? {
        val cleaned = raw.trim().removePrefix("#")
        if (cleaned.length != 6 || !cleaned.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            return null
        }
        val rgb = cleaned.toIntOrNull(16) ?: return null
        return (0xFF shl 24) or rgb
    }

    fun formatHexColor(colorInt: Int): String {
        val rgb = colorInt and 0x00FFFFFF
        return "#%06X".format(rgb)
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val ambientMotionEnabled: Boolean = true,
    val disconnectDelaySeconds: Int = 5,
    val batteryCapsuleColor: Int = CapsuleColorDefaults.DEFAULT_BATTERY_COLOR,
    val noteCapsuleColor: Int = CapsuleColorDefaults.DEFAULT_NOTE_COLOR
)

object FishTankRepository {

    const val PREFS_NAME = "FishTankPrefs"
    const val KEY_DEVICE_NAME = "KEY_DEVICE_NAME"
    const val KEY_BATTERY_LEVEL = "KEY_BATTERY_LEVEL"
    const val KEY_IS_CONNECTED = "KEY_IS_CONNECTED"
    const val KEY_NOTE = "KEY_NOTE"
    const val KEY_PROMOTED_HINT_DISMISSED = "KEY_PROMOTED_HINT_DISMISSED"
    const val KEY_THEME_MODE = "KEY_THEME_MODE"
    const val KEY_AMBIENT_MOTION = "KEY_AMBIENT_MOTION"
    const val KEY_DISCONNECT_DELAY_SEC = "KEY_DISCONNECT_DELAY_SEC"
    const val KEY_BATTERY_CAPSULE_COLOR = "KEY_BATTERY_CAPSULE_COLOR"
    const val KEY_NOTE_CAPSULE_COLOR = "KEY_NOTE_CAPSULE_COLOR"

    @Volatile
    private var initialized = false

    private val _earbudState = MutableStateFlow(EarbudState())
    val earbudState: StateFlow<EarbudState> = _earbudState.asStateFlow()

    private val _noteContent = MutableStateFlow("")
    val noteContent: StateFlow<String> = _noteContent.asStateFlow()

    private val _promotedHintDismissed = MutableStateFlow(false)
    val promotedHintDismissed: StateFlow<Boolean> = _promotedHintDismissed.asStateFlow()

    private val _appSettings = MutableStateFlow(AppSettings())
    val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()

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
            _appSettings.value = AppSettings(
                themeMode = ThemeMode.fromStored(sp.getInt(KEY_THEME_MODE, ThemeMode.SYSTEM.storedValue)),
                ambientMotionEnabled = sp.getBoolean(KEY_AMBIENT_MOTION, true),
                disconnectDelaySeconds = sp.getInt(KEY_DISCONNECT_DELAY_SEC, 5).coerceIn(3, 15),
                batteryCapsuleColor = sp.getInt(KEY_BATTERY_CAPSULE_COLOR, CapsuleColorDefaults.DEFAULT_BATTERY_COLOR),
                noteCapsuleColor = sp.getInt(KEY_NOTE_CAPSULE_COLOR, CapsuleColorDefaults.DEFAULT_NOTE_COLOR)
            )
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

    fun readDisconnectDelayMillis(context: Context): Long {
        ensureInitialized(context)
        return _appSettings.value.disconnectDelaySeconds * 1000L
    }

    fun readBatteryCapsuleColor(context: Context): Int {
        ensureInitialized(context)
        return _appSettings.value.batteryCapsuleColor
    }

    fun readNoteCapsuleColor(context: Context): Int {
        ensureInitialized(context)
        return _appSettings.value.noteCapsuleColor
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

    fun setThemeMode(context: Context, mode: ThemeMode) {
        ensureInitialized(context)
        _appSettings.value = _appSettings.value.copy(themeMode = mode)
        prefs(context).edit().putInt(KEY_THEME_MODE, mode.storedValue).apply()
    }

    fun setAmbientMotionEnabled(context: Context, enabled: Boolean) {
        ensureInitialized(context)
        _appSettings.value = _appSettings.value.copy(ambientMotionEnabled = enabled)
        prefs(context).edit().putBoolean(KEY_AMBIENT_MOTION, enabled).apply()
    }

    fun setDisconnectDelaySeconds(context: Context, seconds: Int) {
        ensureInitialized(context)
        val clamped = seconds.coerceIn(3, 15)
        _appSettings.value = _appSettings.value.copy(disconnectDelaySeconds = clamped)
        prefs(context).edit().putInt(KEY_DISCONNECT_DELAY_SEC, clamped).apply()
    }

    fun setBatteryCapsuleColor(context: Context, colorInt: Int) {
        ensureInitialized(context)
        val opaque = (0xFF shl 24) or (colorInt and 0x00FFFFFF)
        _appSettings.value = _appSettings.value.copy(batteryCapsuleColor = opaque)
        prefs(context).edit().putInt(KEY_BATTERY_CAPSULE_COLOR, opaque).apply()
    }

    fun setNoteCapsuleColor(context: Context, colorInt: Int) {
        ensureInitialized(context)
        val opaque = (0xFF shl 24) or (colorInt and 0x00FFFFFF)
        _appSettings.value = _appSettings.value.copy(noteCapsuleColor = opaque)
        prefs(context).edit().putInt(KEY_NOTE_CAPSULE_COLOR, opaque).apply()
    }
}
