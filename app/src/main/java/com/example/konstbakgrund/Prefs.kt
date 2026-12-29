package com.example.konstbakgrund

import android.content.Context
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

internal const val PREFS_NAME = "konstbakgrund"
internal const val PREVIEW_FILE = "today.jpg"
internal const val CURRENT_INTRO_VERSION = 1

const val SOURCE_CMA = "cma"
const val SOURCE_MET = "met"
const val SOURCE_NMA = "nma"

val SOURCE_LABELS: Map<String, String> = mapOf(
    SOURCE_CMA to "Cleveland Museum of Art",
    SOURCE_MET to "The Metropolitan Museum of Art",
    SOURCE_NMA to "Nationalmuseum"
)

val ALL_SOURCES: List<String> = listOf(SOURCE_CMA, SOURCE_MET, SOURCE_NMA)

fun sourceLabel(source: String): String = SOURCE_LABELS[source] ?: source

private fun normalizeSource(value: String?): String = when (value) {
    SOURCE_MET -> SOURCE_MET
    SOURCE_NMA -> SOURCE_NMA
    SOURCE_CMA -> SOURCE_CMA
    else -> SOURCE_CMA
}

fun loadSettings(context: Context): AppSettings {
    val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val storedSource = normalizeSource(p.getString("source", SOURCE_CMA))
    val enabledSources = p.getStringSet("enabledSources", null)
        ?.map(::normalizeSource)
        ?.filter { it in ALL_SOURCES }
        ?.toSet()
        ?.ifEmpty { null }
        ?: if (p.contains("source")) setOf(storedSource) else setOf(SOURCE_CMA, SOURCE_MET)

    val legacyUser = p.contains("source") || p.contains("title")
    val onboardingComplete = if (p.contains("onboardingComplete")) {
        p.getBoolean("onboardingComplete", false)
    } else {
        legacyUser
    }

    return AppSettings(
        themeMode = p.getString("themeMode", "system") ?: "system",
        target = p.getString("target", "both") ?: "both",
        wide = p.getBoolean("wide", true),
        source = storedSource,
        autoDaily = p.getBoolean("autoDaily", true),
        notifyOnDaily = p.getBoolean("notifyOnDaily", false),
        enabledSources = enabledSources,
        imageFormat = when (p.getString("imageFormat", "mobile")) {
            "balanced", "all" -> p.getString("imageFormat", "mobile") ?: "mobile"
            else -> "mobile"
        },
        preferredOrientations = p.getStringSet("preferredOrientations", emptySet())
            ?.toSet().orEmpty(),
        preferredEra = p.getString("preferredEra", "any") ?: "any",
        favoriteArtists = p.getString("favoriteArtists", "") ?: "",
        notifyTimeMinutes = p.getInt("notifyTimeMinutes", 480).coerceIn(0, 23 * 60 + 59),
        disabledSpecialDays = p.getStringSet("disabledSpecialDays", emptySet())
            ?.toSet().orEmpty(),
        personalDaysJson = p.getString("personalDaysJson", "[]") ?: "[]",
        onboardingComplete = onboardingComplete,
        introSeenVersion = p.getInt("introSeenVersion", 0),
        cropFocusY = p.getFloat("cropFocusY", 0.5f).coerceIn(0f, 1f),
        fitMode = if (p.getString("fitMode", "fill") == "fit") "fit" else "fill",
        statusShade = p.getBoolean("statusShade", false),
        linuxSyncEnabled = p.getBoolean("linuxSyncEnabled", false)
    )
}

fun saveSettings(context: Context, s: AppSettings) {
    val enabled = s.enabledSources.filter { it in ALL_SOURCES }.toSet().ifEmpty { setOf(SOURCE_CMA) }
    val primarySource = when {
        s.source in enabled -> s.source
        else -> enabled.sorted().first()
    }
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        .putString("themeMode", s.themeMode)
        .putString("target", s.target)
        .putBoolean("wide", s.wide)
        .putString("source", primarySource)
        .putBoolean("autoDaily", s.autoDaily)
        .putBoolean("notifyOnDaily", s.notifyOnDaily)
        .putStringSet("enabledSources", enabled)
        .putString("imageFormat", s.imageFormat)
        .putStringSet("preferredOrientations", s.preferredOrientations)
        .putString("preferredEra", s.preferredEra)
        .putString("favoriteArtists", s.favoriteArtists)
        .putInt("notifyTimeMinutes", s.notifyTimeMinutes)
        .putStringSet("disabledSpecialDays", s.disabledSpecialDays)
        .putString("personalDaysJson", s.personalDaysJson)
        .putBoolean("onboardingComplete", s.onboardingComplete)
        .putInt("introSeenVersion", s.introSeenVersion)
        .putFloat("cropFocusY", s.cropFocusY.coerceIn(0f, 1f))
        .putString("fitMode", if (s.fitMode == "fit") "fit" else "fill")
        .putBoolean("statusShade", s.statusShade)
        .putBoolean("linuxSyncEnabled", s.linuxSyncEnabled)
        .apply()
}

fun parsePersonalDays(json: String): List<PersonalDay> = runCatching {
    val arr = JSONArray(json)
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val month = o.optInt("month", 0)
        val day = o.optInt("day", 0)
        if (month !in 1..12 || day !in 1..31) return@mapNotNull null
        PersonalDay(
            id = o.optString("id").ifBlank { "personal-$month-$day" },
            month = month,
            day = day,
            label = o.optString("label").ifBlank { String.format("%02d-%02d", month, day) },
            query = o.optString("query").takeIf { it.isNotBlank() },
            accession = o.optString("accession").takeIf { it.isNotBlank() },
            year = o.optInt("year", 0).takeIf { it in 1900..2200 },
            preset = o.optString("preset").takeIf { it.isNotBlank() }
        )
    }
}.getOrDefault(emptyList())

fun encodePersonalDays(days: List<PersonalDay>): String {
    val arr = JSONArray()
    days.forEach { d ->
        arr.put(JSONObject().apply {
            put("id", d.id)
            put("month", d.month)
            put("day", d.day)
            put("label", d.label)
            put("query", d.query.orEmpty())
            put("accession", d.accession.orEmpty())
            if (d.year != null) put("year", d.year)
            if (d.preset != null) put("preset", d.preset)
        })
    }
    return arr.toString()
}

// --- Diagnostik ---

data class Diagnostics(
    val lastSuccessTime: Long,
    val lastSuccessDate: String,
    val lastAutomaticDate: String,
    val lastError: String,
    val lastErrorTime: Long,
    val lastNotificationTime: Long,
    val lastNotificationDate: String
)

fun loadDiagnostics(context: Context): Diagnostics {
    val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return Diagnostics(
        lastSuccessTime = p.getLong("lastWallpaperSuccessTime", 0L),
        lastSuccessDate = p.getString("lastWallpaperDate", "") ?: "",
        lastAutomaticDate = p.getString("lastAutomaticWallpaperDate", "") ?: "",
        lastError = p.getString("lastError", "") ?: "",
        lastErrorTime = p.getLong("lastErrorTime", 0L),
        lastNotificationTime = p.getLong("lastNotificationTime", 0L),
        lastNotificationDate = p.getString("lastNotificationDate", "") ?: ""
    )
}

fun recordWallpaperSuccess(context: Context, dateKey: String, isDaily: Boolean, automatic: Boolean) {
    val now = System.currentTimeMillis()
    val edit = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        .putLong("lastWallpaperSuccessTime", now)
        .putString("lastWallpaperDate", dateKey)
        .putString("lastError", "")
        .putLong("lastErrorTime", 0L)
    if (isDaily && dateKey == stockholmDateKey()) {
        // En manuell daglig applicering av dagens verk räknas som dagens dagliga uppdatering.
        edit.putString("lastAutomaticWallpaperDate", dateKey)
    }
    if (automatic && dateKey.isNotBlank()) {
        edit.putString("lastAutomaticWallpaperDate", dateKey)
    }
    edit.apply()
}

fun recordWallpaperError(context: Context, message: String) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        .putString("lastError", message.take(300))
        .putLong("lastErrorTime", System.currentTimeMillis())
        .apply()
}

fun recordNotificationPosted(context: Context, dateKey: String, info: ArtworkInfo) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        .putLong("lastNotificationTime", System.currentTimeMillis())
        .putString("lastNotificationDate", dateKey)
        .putString("lastNotificationArtJson", artworkInfoToJson(info).toString())
        .apply()
}

fun loadLastNotificationArt(context: Context): ArtworkInfo? {
    val json = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString("lastNotificationArtJson", null) ?: return null
    return runCatching { artworkInfoFromJson(JSONObject(json)) }.getOrNull()
}

fun hasNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < 33) return true
    return context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED
}
