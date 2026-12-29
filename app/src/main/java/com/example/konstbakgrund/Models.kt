package com.example.konstbakgrund

import android.graphics.Bitmap

/** Metadata + nedladdad bild för ett konstverk. */
data class Artwork(
    val title: String,
    val artist: String,
    val date: String,
    val medium: String,
    val credit: String,
    val description: String,
    val image: Bitmap,
    val source: String = SOURCE_CMA,
    val sourceLabel: String = "",
    val objectId: String = "",
    val pageUrl: String = "",
    val imageUrl: String = "",
    val license: String = "",
    val attribution: String = "",
    val imageWidth: Int = image.width,
    val imageHeight: Int = image.height
)

/** Metadata utan bild (används för notiser och förhandsvalidering). */
data class ArtworkInfo(
    val title: String,
    val artist: String,
    val date: String,
    val medium: String,
    val credit: String,
    val description: String,
    val imageUrl: String,
    val source: String = SOURCE_CMA,
    val sourceLabel: String = "",
    val objectId: String = "",
    val pageUrl: String = "",
    val license: String = "",
    val attribution: String = "",
    val imageWidth: Int = 0,
    val imageHeight: Int = 0
)

/** Det som sparas på telefonen och visas i appen/widgeten. */
data class SavedArt(
    val title: String,
    val artist: String,
    val date: String,
    val medium: String,
    val credit: String,
    val description: String,
    val isDaily: Boolean,
    val preview: Bitmap,
    val source: String = SOURCE_CMA,
    val sourceLabel: String = "",
    val objectId: String = "",
    val pageUrl: String = "",
    val imageUrl: String = "",
    val license: String = "",
    val attribution: String = "",
    val imageWidth: Int = preview.width,
    val imageHeight: Int = preview.height,
    val dateKey: String = ""
)

/** Användarens inställningar. Nya fält har kompatibla standardvärden. */
data class AppSettings(
    val themeMode: String = "system",
    val target: String = "both",
    val wide: Boolean = true,
    /** Bakåtkompatibel primär källa; används om enabledSources saknas. */
    val source: String = SOURCE_CMA,
    val autoDaily: Boolean = true,
    val notifyOnDaily: Boolean = false,
    val enabledSources: Set<String> = setOf(SOURCE_CMA, SOURCE_MET),
    /** "mobile" (mobilanpassat), "balanced" eller "all". */
    val imageFormat: String = "mobile",
    /** Valfria mjuk preferenser: "portrait", "landscape", "stilllife". */
    val preferredOrientations: Set<String> = emptySet(),
    /** "any", "before1800", "1800-1900", "after1900". */
    val preferredEra: String = "any",
    /** Kommaseparerade konstnärsnamn, tomt = alla. */
    val favoriteArtists: String = "",
    /** Minuter efter midnatt, 480 = 08:00. */
    val notifyTimeMinutes: Int = 480,
    val disabledSpecialDays: Set<String> = emptySet(),
    val personalDaysJson: String = "[]",
    val onboardingComplete: Boolean = false,
    /** Version av introduktionen som användaren har sett. 0 = ingen. */
    val introSeenVersion: Int = 0,
    /** 0 = toppen, 1 = botten. Standard centrerat. */
    val cropFocusY: Float = 0.5f,
    /** "fill" (fyll skärmen) eller "fit" (visa hela verket). */
    val fitMode: String = "fill",
    /** Mjuk mörk gradient överst/nederst för bättre läsbarhet. */
    val statusShade: Boolean = false,
    /** Skriv dagens verk till en delad mapp för Linux-synk. */
    val linuxSyncEnabled: Boolean = false
)

/**
 * En dag där du själv bestämmer konstverket. Fyll i ANTINGEN:
 *  - accession: museets nummer för ett specifikt verk, ELLER
 *  - query: ett sökord (på engelska), så väljs ett passande verk ur träffarna.
 */
data class SpecialDay(
    val accession: String? = null,
    val query: String? = null
)

/** En fördefinierad eller användardefinierad specialdag. */
data class SpecialDayRule(
    val id: String,
    val label: String,
    val month: Int,
    val day: Int,
    val movable: String? = null,
    val query: String? = null,
    val accession: String? = null
)

/** Personlig dag, t.ex. födelsedag (MM-DD) eller ett visst år (ÅÅÅÅ-MM-DD). */
data class PersonalDay(
    val id: String,
    val month: Int,
    val day: Int,
    val label: String,
    val query: String? = null,
    val accession: String? = null,
    val year: Int? = null,
    /** Förvalt tema, t.ex. "birthday". Används när ingen egen sökfras/objekt-ID angetts. */
    val preset: String? = null
)

data class ArtworkHistoryItem(
    val id: String,
    val saved: SavedArt,
    val savedAt: Long,
    val favorite: Boolean = false
)

data class ArtworkChoice(
    val id: String,
    val title: String,
    val artist: String,
    val date: String,
    val medium: String,
    val credit: String,
    val description: String,
    val imageUrl: String,
    val thumbnail: Bitmap,
    val source: String,
    val sourceLabel: String = "",
    val objectId: String = "",
    val pageUrl: String = "",
    val license: String = "",
    val attribution: String = "",
    val imageWidth: Int = thumbnail.width,
    val imageHeight: Int = thumbnail.height
)

data class ReleaseInfo(
    val tagName: String,
    val name: String,
    val notes: String,
    val htmlUrl: String,
    val apkUrl: String?,
    val publishedAt: String = ""
)
