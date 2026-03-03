package com.example.fishtank.widget

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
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
import com.example.fishtank.ui.MainActivity

class NoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NoteWidget()
}

class NoteWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val prefs = context.getSharedPreferences("FishTankPrefs", Context.MODE_PRIVATE)
            val batteryLevel = prefs.getInt("KEY_BATTERY_LEVEL", -1)
            val noteContent = prefs.getString("KEY_NOTE", "") ?: ""
            val deviceName = prefs.getString("KEY_DEVICE_NAME", "") ?: "电子鱼缸"

            // 手动判断深色模式
            val isDark = (context.resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

            // --- 颜色配置 (纯色版) ---

            // 背景色：白天牛奶蓝，晚上磨砂黑 (不透明)
            val bgColorRaw = if (isDark) Color(0xFF1E1E1E) else Color(0xFFEBF5FB)
            val bgColor = ColorProvider(bgColorRaw)

            val primaryColorRaw = if (isDark) Color(0xFF80C4E9) else Color(0xFF5DADE2)
            val primaryColor = ColorProvider(primaryColorRaw)

            val textColorRaw = if (isDark) Color(0xFFE0E0E0) else Color(0xFF243B55)
            val textColor = ColorProvider(textColorRaw)

            val hintColor = ColorProvider(textColorRaw.copy(alpha = 0.5f))

            val dividerColor = ColorProvider(primaryColorRaw.copy(alpha = 0.2f))

            val startAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(bgColor)
                    .cornerRadius(24.dp)
                    .padding(16.dp)
                    .clickable(actionStartActivity(startAppIntent))
            ) {
                Column(modifier = GlanceModifier.fillMaxSize()) {

                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_headset),
                            contentDescription = "Icon",
                            modifier = GlanceModifier.size(24.dp)
                        )
                        Spacer(modifier = GlanceModifier.width(8.dp))

                        Text(
                            text = if(batteryLevel >= 0) deviceName else "未连接",
                            style = TextStyle(color = hintColor, fontSize = 14.sp)
                        )

                        Spacer(modifier = GlanceModifier.defaultWeight())

                        if (batteryLevel >= 0) {
                            Text(
                                text = "$batteryLevel%",
                                style = TextStyle(
                                    color = primaryColor,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        } else {
                            Text(
                                text = "--",
                                style = TextStyle(color = hintColor, fontSize = 24.sp)
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.height(12.dp))

                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(dividerColor)
                    ) {}

                    Spacer(modifier = GlanceModifier.height(12.dp))

                    if (noteContent.isNotEmpty()) {
                        Text(
                            text = noteContent,
                            style = TextStyle(
                                color = textColor,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = GlanceModifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = "点击此处添加便签...",
                            style = TextStyle(
                                color = hintColor,
                                fontSize = 14.sp
                            )
                        )
                    }
                }
            }
        }
    }
}