package com.example.fishtank.notification

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.fishtank.R
import com.example.fishtank.data.EarbudState
import com.example.fishtank.data.FishTankRepository
import com.example.fishtank.ui.MainActivity

/**
 * Unified Live Update / Promoted Ongoing notification builder targeting One UI 9 (Android 16/17).
 *
 * Key Android 16+ / One UI 9 promotion rules (matching HopOntoIsland):
 * - Use `androidx.core:core-ktx:1.17.0` `NotificationCompat.Builder` with `setRequestPromotedOngoing(true)`
 *   and `setShortCriticalText(...)`.
 * - NEVER call `setColorized(true)` — colorized notifications are explicitly disqualified from Live Updates.
 * - Use `setColor(...)` + `setOngoing(true)` + a promotable style (`BigTextStyle`).
 */
object LiveCapsuleNotifications {

    const val BATTERY_CHANNEL_ID = "live_capsule_battery"
    const val BATTERY_NOTIFICATION_ID = 999

    const val NOTE_CHANNEL_ID = "live_capsule_final"
    const val NOTE_NOTIFICATION_ID = 8888

    fun ensureBatteryChannel(context: Context) {
        ensureChannel(
            context = context,
            channelId = BATTERY_CHANNEL_ID,
            name = "电量监控(实时)",
            description = "在状态栏与实时通知胶囊中展示蓝牙耳机电量"
        )
    }

    fun ensureNoteChannel(context: Context) {
        ensureChannel(
            context = context,
            channelId = NOTE_CHANNEL_ID,
            name = "实时便签",
            description = "在状态栏与实时通知胶囊中置顶便签内容"
        )
    }

    private fun ensureChannel(
        context: Context,
        channelId: String,
        name: String,
        description: String
    ) {
        val manager = NotificationManagerCompat.from(context)
        val channel = NotificationChannelCompat.Builder(
            channelId,
            NotificationManagerCompat.IMPORTANCE_MAX
        )
            .setName(name)
            .setDescription(description)
            .setShowBadge(true)
            .build()
        manager.createNotificationChannel(channel)
    }

    fun buildBatteryPlaceholder(context: Context, startTimeMillis: Long): Notification {
        ensureBatteryChannel(context)
        return NotificationCompat.Builder(context, BATTERY_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_headset)
            .setContentTitle("电子鱼缸")
            .setContentText("正在检测蓝牙设备...")
            .setContentIntent(createMainPendingIntent(context, requestCode = 100, targetTab = 0))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setWhen(startTimeMillis)
            .setShowWhen(false)
            .build()
    }

    fun buildBatteryCapsule(
        context: Context,
        state: EarbudState,
        startTimeMillis: Long
    ): Notification {
        ensureBatteryChannel(context)
        val title = if (state.hasBatteryLevel) "${state.batteryLevel}%" else "已连接"
        val text = state.deviceName.ifBlank { "电子鱼缸" }
        val shortText = if (state.hasBatteryLevel) "${state.batteryLevel}%" else "已连"
        val accentColor = FishTankRepository.readBatteryCapsuleColor(context)

        return NotificationCompat.Builder(context, BATTERY_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_headset)
            .setOngoing(true)
            .setRequestPromotedOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentTitle(title)
            .setContentText(text)
            .setShortCriticalText(shortText)
            .setColor(accentColor)
            .setContentIntent(createMainPendingIntent(context, requestCode = 101, targetTab = 0))
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOnlyAlertOnce(true)
            .setWhen(startTimeMillis)
            .setShowWhen(false)
            .build()
    }

    fun buildNoteCapsule(
        context: Context,
        content: String,
        startTimeMillis: Long
    ): Notification {
        ensureNoteChannel(context)
        val shortText = formatCapsuleShortText(content)
        val accentColor = FishTankRepository.readNoteCapsuleColor(context)

        return NotificationCompat.Builder(context, NOTE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_edit)
            .setOngoing(true)
            .setRequestPromotedOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentTitle("胶囊便签")
            .setContentText(content)
            .setShortCriticalText(shortText)
            .setColor(accentColor)
            .setContentIntent(createMainPendingIntent(context, requestCode = 102, targetTab = 1))
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setWhen(startTimeMillis)
            .setShowWhen(false)
            .build()
    }

    fun canPostPromotedNotifications(context: Context): Boolean {
        return try {
            NotificationManagerCompat.from(context).canPostPromotedNotifications()
        } catch (_: Exception) {
            true
        }
    }

    fun formatCapsuleShortText(content: String, maxChars: Int = 6): String {
        val singleLine = content.trim().replace(Regex("\\s+"), " ")
        if (singleLine.length <= maxChars) return singleLine
        return singleLine.take(maxChars) + ".."
    }

    private fun createMainPendingIntent(
        context: Context,
        requestCode: Int,
        targetTab: Int = 0
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = if (targetTab == 1) MainActivity.ACTION_OPEN_NOTE else MainActivity.ACTION_OPEN_MONITOR
            putExtra(MainActivity.EXTRA_INITIAL_TAB, targetTab)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
