package com.example.fishtank.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import com.example.fishtank.R

class FishTankWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            // Box 是一个容器，可以把东西叠在一起
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    // 给整个背景加个颜色，比如浅蓝色，模拟
            ) {
                Image(
                    provider = ImageProvider(R.drawable.fish_icon),
                    contentDescription = "Fish",
                    modifier = GlanceModifier.size(200.dp) // 图片大小设置为 100dp
                )
            }
        }
    }
}