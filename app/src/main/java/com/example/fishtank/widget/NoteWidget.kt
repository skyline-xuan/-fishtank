package com.example.fishtank.widget

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.fishtank.R
import com.example.fishtank.data.AppSettings
import com.example.fishtank.data.EarbudState
import com.example.fishtank.data.FishTankRepository
import com.example.fishtank.data.NoteHistoryCodec
import com.example.fishtank.data.NoteHistoryEntry
import com.example.fishtank.data.ThemeMode
import com.example.fishtank.ui.MainActivity

class NoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NoteWidget()
}

class NoteWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val earbudState = FishTankRepository.readPersistedEarbudState(context)
        val activeNote = FishTankRepository.readPersistedNote(context)
        val noteHistory = FishTankRepository.readNoteHistory(context)
        val settings = FishTankRepository.readAppSettings(context)

        provideContent {
            FishTankDashboardWidgetContent(
                context = context,
                earbudState = earbudState,
                activeNote = activeNote,
                noteHistory = noteHistory,
                settings = settings
            )
        }
    }
}

@Composable
internal fun FishTankDashboardWidgetContent(
    context: Context,
    earbudState: EarbudState,
    activeNote: String,
    noteHistory: List<NoteHistoryEntry>,
    settings: AppSettings
) {
    val size = LocalSize.current
    val isCompactWidth = size.width < 210.dp
    val showTimestamps = size.width >= 165.dp
    val maxHistoryRows = when {
        size.height < 145.dp -> 1
        size.height < 205.dp -> 2
        size.height < 265.dp -> 3
        else -> 5
    }

    val systemDark = (context.resources.configuration.uiMode and
        Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val bgColor = ColorProvider(if (isDark) Color(0xF2151E28) else Color(0xF2EAF5FF))
    val cardColor = ColorProvider(if (isDark) Color(0xFF1F2D3B) else Color(0xD9FFFFFF))
    val rowColor = ColorProvider(if (isDark) Color(0xFF1B2734) else Color(0xB8FFFFFF))

    val batteryAccentRaw = readableAccentColor(Color(settings.batteryCapsuleColor), isDark)
    val noteAccentRaw = readableAccentColor(Color(settings.noteCapsuleColor), isDark)
    val batteryAccent = ColorProvider(batteryAccentRaw)
    val batteryBadgeBg = ColorProvider(batteryAccentRaw.copy(alpha = if (isDark) 0.22f else 0.14f))
    val noteAccent = ColorProvider(noteAccentRaw)
    val noteBadgeBg = ColorProvider(noteAccentRaw.copy(alpha = if (isDark) 0.24f else 0.18f))

    val titleInk = ColorProvider(if (isDark) Color(0xFFECF4FC) else Color(0xFF172738))
    val bodyInk = ColorProvider(if (isDark) Color(0xFFD5E3F0) else Color(0xFF263B50))
    val mutedInk = ColorProvider(if (isDark) Color(0xFF8EA4BA) else Color(0xFF60768C))
    val historyBarMuted = ColorProvider(if (isDark) Color(0xFF4F6B86) else Color(0xFF9AC2E0))

    val openMonitorIntent = Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_OPEN_MONITOR
        putExtra(MainActivity.EXTRA_INITIAL_TAB, 0)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val openNoteIntent = Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_OPEN_NOTE
        putExtra(MainActivity.EXTRA_INITIAL_TAB, 1)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    val nowMillis = System.currentTimeMillis()
    val displayHistory = buildList {
        if (activeNote.isNotEmpty() && noteHistory.none { it.text == activeNote }) {
            add(NoteHistoryEntry(activeNote, nowMillis))
        }
        addAll(noteHistory)
    }

    val outerPadding = if (isCompactWidth) 11.dp else 14.dp

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bgColor)
            .cornerRadius(24.dp)
            .padding(outerPadding)
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            // Top section: Bluetooth earbud battery card
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(cardColor)
                    .cornerRadius(16.dp)
                    .padding(horizontal = if (isCompactWidth) 10.dp else 12.dp, vertical = 9.dp)
                    .clickable(actionStartActivity(openMonitorIntent)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(if (isCompactWidth) 30.dp else 34.dp)
                        .background(batteryBadgeBg)
                        .cornerRadius(11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_headset),
                        contentDescription = "蓝牙耳机",
                        colorFilter = ColorFilter.tint(batteryAccent),
                        modifier = GlanceModifier.size(if (isCompactWidth) 17.dp else 19.dp)
                    )
                }

                Spacer(modifier = GlanceModifier.width(9.dp))

                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = earbudState.widgetDeviceName,
                        style = TextStyle(
                            color = titleInk,
                            fontSize = if (isCompactWidth) 13.sp else 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = when {
                            earbudState.hasBatteryLevel -> "实时监控中"
                            earbudState.isConnected -> "已连接 · 读取电量中"
                            else -> "未连接设备"
                        },
                        style = TextStyle(
                            color = mutedInk,
                            fontSize = 11.sp
                        ),
                        maxLines = 1
                    )
                }

                Spacer(modifier = GlanceModifier.width(6.dp))

                Text(
                    text = if (earbudState.hasBatteryLevel) "${earbudState.batteryLevel}%" else "--",
                    style = TextStyle(
                        color = if (earbudState.hasBatteryLevel) batteryAccent else mutedInk,
                        fontSize = if (isCompactWidth) 19.sp else 22.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            // Bottom section: Note history list
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .clickable(actionStartActivity(openNoteIntent))
            ) {
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "便签历史",
                        style = TextStyle(
                            color = mutedInk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    if (activeNote.isNotEmpty()) {
                        Box(
                            modifier = GlanceModifier
                                .background(noteBadgeBg)
                                .cornerRadius(8.dp)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "胶囊置顶中",
                                style = TextStyle(
                                    color = noteAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    } else if (displayHistory.isNotEmpty()) {
                        Text(
                            text = "最近 ${displayHistory.size} 条",
                            style = TextStyle(
                                color = mutedInk,
                                fontSize = 10.sp
                            ),
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                if (displayHistory.isEmpty()) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .background(rowColor)
                            .cornerRadius(14.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "暂无便签历史，点击添加胶囊便签...",
                            style = TextStyle(
                                color = mutedInk,
                                fontSize = 12.sp
                            ),
                            maxLines = 2
                        )
                    }
                } else {
                    val visibleEntries = displayHistory.take(maxHistoryRows)
                    visibleEntries.forEachIndexed { index, entry ->
                        val isActiveEntry = activeNote.isNotEmpty() && entry.text == activeNote
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .background(rowColor)
                                .cornerRadius(12.dp)
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = GlanceModifier
                                    .width(3.dp)
                                    .height(14.dp)
                                    .background(if (isActiveEntry) noteAccent else historyBarMuted)
                                    .cornerRadius(2.dp)
                            ) {}

                            Spacer(modifier = GlanceModifier.width(8.dp))

                            Text(
                                text = entry.text.replace('\n', ' '),
                                style = TextStyle(
                                    color = if (isActiveEntry) titleInk else bodyInk,
                                    fontSize = if (isCompactWidth) 12.sp else 13.sp,
                                    fontWeight = if (isActiveEntry) FontWeight.Bold else FontWeight.Normal
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight()
                            )

                            if (showTimestamps) {
                                Spacer(modifier = GlanceModifier.width(8.dp))
                                Text(
                                    text = NoteHistoryCodec.formatTimestamp(entry.timestampMillis, nowMillis),
                                    style = TextStyle(
                                        color = mutedInk,
                                        fontSize = 10.sp
                                    ),
                                    maxLines = 1
                                )
                            }
                        }

                        if (index < visibleEntries.lastIndex) {
                            Spacer(modifier = GlanceModifier.height(5.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun readableAccentColor(color: Color, isDark: Boolean): Color {
    val lum = color.luminance()
    return when {
        !isDark && lum > 0.72f -> Color(
            red = (color.red * 0.68f).coerceIn(0f, 1f),
            green = (color.green * 0.68f).coerceIn(0f, 1f),
            blue = (color.blue * 0.68f).coerceIn(0f, 1f),
            alpha = 1f
        )
        isDark && lum < 0.22f -> Color(
            red = (color.red + (1f - color.red) * 0.45f).coerceIn(0f, 1f),
            green = (color.green + (1f - color.green) * 0.45f).coerceIn(0f, 1f),
            blue = (color.blue + (1f - color.blue) * 0.45f).coerceIn(0f, 1f),
            alpha = 1f
        )
        else -> color
    }
}
