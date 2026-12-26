package com.example.konstbakgrund

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

private const val HISTORY_INDEX_FILE = "artwork_history.json"
private const val HISTORY_IMAGE_PREFIX = "artwork_history_"
private const val MAX_HISTORY_ITEMS = 30
private val historyLock = Any()

private fun sameArtwork(art: SavedArt, entry: JSONObject): Boolean {
    val entrySource = entry.str("source")
    val entryObject = entry.str("objectId")
    if (art.source.isNotBlank() && art.objectId.isNotBlank() &&
        entrySource == art.source && entryObject == art.objectId
    ) return true
    return entry.str("title") == art.title
}

private fun entryToSaved(context: Context, entry: JSONObject, preview: Bitmap): SavedArt = SavedArt(
    title = entry.str("title"),
    artist = entry.str("artist"),
    date = entry.str("date"),
    medium = entry.str("medium"),
    credit = entry.str("credit"),
    description = entry.str("description"),
    isDaily = entry.optBoolean("daily", true),
    preview = preview,
    source = entry.str("source"),
    sourceLabel = entry.str("sourceLabel"),
    objectId = entry.str("objectId"),
    pageUrl = entry.str("pageUrl"),
    imageUrl = entry.str("imageUrl"),
    license = entry.str("license"),
    attribution = entry.str("attribution"),
    imageWidth = entry.optInt("imageWidth", preview.width),
    imageHeight = entry.optInt("imageHeight", preview.height),
    dateKey = entry.str("dateKey")
)

private fun entryFromSaved(art: SavedArt, id: String, imageName: String, favorite: Boolean, savedAt: Long): JSONObject =
    JSONObject()
        .put("id", id)
        .put("image", imageName)
        .put("title", art.title)
        .put("artist", art.artist)
        .put("date", art.date)
        .put("medium", art.medium)
        .put("credit", art.credit)
        .put("description", art.description)
        .put("daily", art.isDaily)
        .put("favorite", favorite)
        .put("savedAt", savedAt)
        .put("source", art.source)
        .put("sourceLabel", art.sourceLabel)
        .put("objectId", art.objectId)
        .put("pageUrl", art.pageUrl)
        .put("imageUrl", art.imageUrl)
        .put("license", art.license)
        .put("attribution", art.attribution)
        .put("imageWidth", art.imageWidth)
        .put("imageHeight", art.imageHeight)
        .put("dateKey", art.dateKey)

private fun writeHistoryIndex(context: Context, entries: List<JSONObject>) {
    val array = JSONArray()
    entries.forEach(array::put)
    val target = File(context.filesDir, HISTORY_INDEX_FILE)
    val tmp = File(context.filesDir, "$HISTORY_INDEX_FILE.tmp")
    tmp.writeText(array.toString())
    if (!tmp.renameTo(target)) {
        target.writeText(array.toString())
        tmp.delete()
    }
}

private fun writePreviewFile(file: File, bitmap: Bitmap, quality: Int = 86): Boolean {
    val tmp = File(file.parentFile, file.name + ".tmp")
    val ok = runCatching {
        FileOutputStream(tmp).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        }
    }.getOrDefault(false)
    if (!ok) {
        tmp.delete()
        return false
    }
    if (!tmp.renameTo(file)) {
        tmp.delete()
        return false
    }
    return true
}

fun addArtworkToHistory(context: Context, art: SavedArt) = synchronized(historyLock) {
    val oldItems = readHistoryIndex(context)
    val existing = oldItems.firstOrNull { sameArtwork(art, it) }
    val id = existing?.str("id")?.ifBlank { null } ?: UUID.randomUUID().toString()
    val imageName = existing?.str("image")?.ifBlank { null } ?: "$HISTORY_IMAGE_PREFIX$id.jpg"
    val imageFile = File(context.filesDir, imageName)

    val scale = minOf(1f, 640f / max(art.preview.width, art.preview.height))
    val historyPreview = if (scale < 1f) {
        Bitmap.createScaledBitmap(
            art.preview,
            (art.preview.width * scale).toInt().coerceAtLeast(1),
            (art.preview.height * scale).toInt().coerceAtLeast(1),
            true
        )
    } else art.preview

    if (!imageFile.exists()) {
        val wrote = writePreviewFile(imageFile, historyPreview, 86)
        if (historyPreview !== art.preview) historyPreview.recycle()
        if (!wrote) return@synchronized
    } else if (historyPreview !== art.preview) {
        historyPreview.recycle()
    }

    val favorite = existing?.optBoolean("favorite", false) ?: false
    val newItem = entryFromSaved(art, id, imageName, favorite, System.currentTimeMillis())
    val others = oldItems.filter { !sameArtwork(art, it) }
    val all = listOf(newItem) + others

    // Favoriter sparas permanent; historiken (icke-favoriter) behåller senaste 30.
    var nonFavoriteCount = 0
    val kept = all.filter { entry ->
        if (entry.optBoolean("favorite", false)) true
        else if (nonFavoriteCount < MAX_HISTORY_ITEMS) {
            nonFavoriteCount += 1
            true
        } else false
    }
    writeHistoryIndex(context, kept)

    val keepFiles = kept.map { it.str("image") }.toSet()
    context.filesDir.listFiles().orEmpty()
        .filter { it.name.startsWith(HISTORY_IMAGE_PREFIX) && it.name !in keepFiles }
        .forEach(File::delete)
}

fun loadArtworkHistory(context: Context): List<ArtworkHistoryItem> =
    readHistoryIndex(context).mapNotNull { entry ->
        val imageName = entry.str("image").ifBlank { entry.optString("image") }
        if (imageName.isBlank()) return@mapNotNull null
        val imageFile = File(context.filesDir, imageName)
        if (!imageFile.exists()) return@mapNotNull null
        val preview = BitmapFactory.decodeFile(imageFile.path) ?: return@mapNotNull null
        ArtworkHistoryItem(
            id = entry.str("id"),
            saved = entryToSaved(context, entry, preview),
            savedAt = entry.optLong("savedAt"),
            favorite = entry.optBoolean("favorite", false)
        )
    }

fun loadFavoriteArt(context: Context): List<ArtworkHistoryItem> =
    loadArtworkHistory(context).filter { it.favorite }

/** Växlar favoritstatus för en historikpost. Returnerar ny status, eller null om posten saknas. */
fun toggleFavorite(context: Context, id: String): Boolean? = synchronized(historyLock) {
    val items = readHistoryIndex(context)
    var newValue: Boolean? = null
    for (entry in items) {
        if (entry.str("id") == id) {
            val value = !entry.optBoolean("favorite", false)
            entry.put("favorite", value)
            newValue = value
            break
        }
    }
    if (newValue != null) writeHistoryIndex(context, items)
    newValue
}

private fun readHistoryIndex(context: Context): List<JSONObject> {
    val file = File(context.filesDir, HISTORY_INDEX_FILE)
    if (!file.exists()) return emptyList()
    return runCatching {
        val array = JSONArray(file.readText())
        (0 until array.length()).mapNotNull { array.optJSONObject(it) }
    }.getOrDefault(emptyList())
}
