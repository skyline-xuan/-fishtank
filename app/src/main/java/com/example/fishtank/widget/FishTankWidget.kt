package com.example.fishtank.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import com.example.fishtank.data.FishTankRepository

class FishTankWidget : GlanceAppWidget() {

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
