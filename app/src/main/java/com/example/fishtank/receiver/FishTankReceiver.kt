package com.example.fishtank.receiver

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.example.fishtank.widget.FishTankWidget

class FishTankReceiver : GlanceAppWidgetReceiver() {
    // 这里把 Receiver 和我们刚才写的 Widget 关联起来
    override val glanceAppWidget: GlanceAppWidget = FishTankWidget()
}