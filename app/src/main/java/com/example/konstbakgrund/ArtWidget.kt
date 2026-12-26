package com.example.konstbakgrund

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.action.clickable
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
@SuppressLint("RestrictedApi")
class ArtWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val title = preferences.getString("title", null)
        val artist = preferences.getString("artist", null)
        val isDaily = preferences.getBoolean("daily", true)
        // Nyckeln heter artDateKey i nya sparformatet; dateKey finns för bakåtkompatibilitet.
        val dateKey = preferences.getString("artDateKey", "").orEmpty()
            .ifBlank { preferences.getString("dateKey", "").orEmpty() }
        val isToday = isDaily && (dateKey.isBlank() || dateKey == stockholmDateKey())
        val label = if (isToday) "DAGENS VERK" else "SENASTE VERK"
        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalAlignment = Alignment.Start
            ) {
                if (!title.isNullOrBlank() || !artist.isNullOrBlank()) {
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .clickable(actionStartActivity(Intent(context, MainActivity::class.java)))
                            .background(ImageProvider(R.drawable.widget_text_panel))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = label,
                            style = TextStyle(
                                color = ColorProvider(android.R.color.darker_gray),
                                fontSize = 11.sp
                            )
                        )
                        if (!title.isNullOrBlank()) {
                            Text(
                                text = title,
                                style = TextStyle(
                                    color = ColorProvider(android.R.color.white),
                                    fontSize = 18.sp,
                                )
                            )
                        }
                        if (!artist.isNullOrBlank()) {
                            Text(
                                text = artist,
                                style = TextStyle(
                                    color = ColorProvider(android.R.color.white),
                                    fontSize = 13.sp,
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

class ArtWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ArtWidget()
}
