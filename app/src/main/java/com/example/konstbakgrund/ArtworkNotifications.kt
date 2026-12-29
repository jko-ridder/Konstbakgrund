package com.example.konstbakgrund

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

const val CHANNEL_ID = "daily_artwork"
const val EXTRA_SHOW_ARTWORK_DETAILS = "show_artwork_details"
const val EXTRA_NOTIFICATION_ART_JSON = "notification_art_json"
const val EXTRA_NOTIFICATION_DATE = "notification_date"
private const val NOTIFICATION_ID = 1

/**
 * Visar en notis om dagens konstverk. Returnerar false om notisbehörighet saknas.
 * Tryck på notisen öppnar appen med dagens konstverk i detaljvyn.
 */
@android.annotation.SuppressLint("MissingPermission")
fun postArtworkNotification(
    context: Context,
    art: ArtworkInfo,
    dateKey: String,
    greeting: SpecialDayGreeting? = null
): Boolean {
    if (!hasNotificationPermission(context)) return false

    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Dagens konstverk",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "En daglig påminnelse om dagens konstverk"
        }
        manager.createNotificationChannel(channel)
    }

    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(EXTRA_SHOW_ARTWORK_DETAILS, true)
        putExtra(EXTRA_NOTIFICATION_ART_JSON, artworkInfoToJson(art).toString())
        putExtra(EXTRA_NOTIFICATION_DATE, dateKey)
    }
    val pendingIntent = PendingIntent.getActivity(
        context,
        1,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val sourceName = art.sourceLabel.ifBlank { sourceLabel(art.source) }
    val text = listOf(art.artist, art.date, sourceName)
        .filter(String::isNotBlank)
        .joinToString(" · ")
    val contentTitle = greeting?.title ?: "Dagens konstverk: ${art.title}"
    val contentText = if (greeting != null) {
        "Dagens konstverk: ${art.title}"
    } else {
        text.ifBlank { "Ett nytt konstverk har blivit din bakgrund." }
    }
    val bigText = if (greeting != null) {
        listOf(
            greeting.message,
            "Dagens konstverk: ${art.title}",
            text,
            "Tryck för att se dagens konstverk i appen."
        ).filter(String::isNotBlank).joinToString("\n")
    } else {
        listOf(
            art.title,
            text,
            "Tryck för att se dagens konstverk i appen."
        ).filter(String::isNotBlank).joinToString("\n")
    }
    val builder = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_menu_gallery)
        .setContentTitle(contentTitle)
        .setContentText(contentText)
        .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
        .setContentIntent(pendingIntent)
        .setAutoCancel(true)
        .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)

    NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
    return true
}
