package com.example.konstbakgrund

import android.content.Context
import android.graphics.Bitmap
import android.os.Environment
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/** Mapp som Linux-synkskriptet kan läsa via ADB, Syncthing eller en delad lagringsyta. */
fun linuxSyncDirectory(context: Context): File? =
    context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)?.resolve("Konstbakgrund")

private fun writeBitmapAtomically(target: File, bitmap: Bitmap, quality: Int): Boolean {
    val tmp = File(target.parentFile, target.name + ".tmp")
    FileOutputStream(tmp).use { out ->
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) {
            tmp.delete()
            return false
        }
    }
    if (!tmp.renameTo(target)) {
        // Vissa filsystem tillåter inte rename över en befintlig fil.
        target.delete()
        if (!tmp.renameTo(target)) {
            tmp.delete()
            return false
        }
    }
    return true
}

private fun writeTextAtomically(target: File, text: String): Boolean {
    val tmp = File(target.parentFile, target.name + ".tmp")
    tmp.writeText(text)
    if (!tmp.renameTo(target)) {
        target.delete()
        if (!tmp.renameTo(target)) {
            tmp.delete()
            return false
        }
    }
    return true
}

/**
 * Exporterar aktuellt konstverk och metadata för Linux-synk. Skrivs atomiskt och
 * påverkar inte bakgrundsappliceringen om det skulle misslyckas.
 */
fun exportForLinuxSync(
    context: Context,
    saved: SavedArt,
    imageBitmap: Bitmap? = null
): Boolean = runCatching {
    val dir = linuxSyncDirectory(context) ?: return false
    if (!dir.exists() && !dir.mkdirs()) return false

    val bitmap = imageBitmap ?: saved.preview
    if (!writeBitmapAtomically(File(dir, "current.jpg"), bitmap, 92)) return false

    val json = JSONObject().apply {
        put("exportedAt", System.currentTimeMillis())
        put("title", saved.title)
        put("artist", saved.artist)
        put("date", saved.date)
        put("medium", saved.medium)
        put("credit", saved.credit)
        put("description", saved.description)
        put("source", saved.source)
        put("sourceLabel", saved.sourceLabel.ifBlank { sourceLabel(saved.source) })
        put("objectId", saved.objectId)
        put("pageUrl", saved.pageUrl)
        put("imageUrl", saved.imageUrl)
        put("license", saved.license)
        put("attribution", saved.attribution)
        put("imageWidth", bitmap.width)
        put("imageHeight", bitmap.height)
        put("dateKey", saved.dateKey)
        put("imageFile", "current.jpg")
    }
    writeTextAtomically(File(dir, "current.json"), json.toString(2))
}.getOrDefault(false)
