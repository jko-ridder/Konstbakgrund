package com.example.konstbakgrund

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/** Mindre kopia för visning och sparning (mycket stora bilder kan krascha Compose). */
fun previewOf(bmp: Bitmap, maxSide: Int = 1600): Bitmap {
    val s = maxSide.toFloat() / max(bmp.width, bmp.height)
    if (s >= 1f) return bmp
    return Bitmap.createScaledBitmap(bmp, (bmp.width * s).toInt().coerceAtLeast(1), (bmp.height * s).toInt().coerceAtLeast(1), true)
}

private fun boxBlurPass(
    input: IntArray,
    w: Int,
    h: Int,
    radius: Int,
    horizontal: Boolean
): IntArray {
    val out = IntArray(input.size)
    if (horizontal) {
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var a = 0
                var r = 0
                var g = 0
                var b = 0
                var count = 0
                for (dx in -radius..radius) {
                    val sx = (x + dx).coerceIn(0, w - 1)
                    val p = input[row + sx]
                    a += (p ushr 24) and 0xFF
                    r += (p ushr 16) and 0xFF
                    g += (p ushr 8) and 0xFF
                    b += p and 0xFF
                    count++
                }
                out[row + x] = ((a / count) shl 24) or
                    ((r / count) shl 16) or
                    ((g / count) shl 8) or
                    (b / count)
            }
        }
    } else {
        for (y in 0 until h) {
            for (x in 0 until w) {
                var a = 0
                var r = 0
                var g = 0
                var b = 0
                var count = 0
                for (dy in -radius..radius) {
                    val sy = (y + dy).coerceIn(0, h - 1)
                    val p = input[sy * w + x]
                    a += (p ushr 24) and 0xFF
                    r += (p ushr 16) and 0xFF
                    g += (p ushr 8) and 0xFF
                    b += p and 0xFF
                    count++
                }
                out[y * w + x] = ((a / count) shl 24) or
                    ((r / count) shl 16) or
                    ((g / count) shl 8) or
                    (b / count)
            }
        }
    }
    return out
}

/** Liten, mjukt suddig färgkarta som används som stämningsfull bakgrund bakom hela verket. */
private fun blurredBackdrop(art: Bitmap, maxSide: Int = 64): Bitmap {
    val scale = maxSide.toFloat() / max(art.width, art.height)
    val w = (art.width * scale).toInt().coerceAtLeast(1)
    val h = (art.height * scale).toInt().coerceAtLeast(1)
    val small = Bitmap.createScaledBitmap(art, w, h, true)
    val pixels = IntArray(w * h)
    small.getPixels(pixels, 0, w, 0, 0, w, h)
    if (small !== art) small.recycle()
    val once = boxBlurPass(pixels, w, h, radius = 4, horizontal = true)
    val twice = boxBlurPass(once, w, h, radius = 4, horizontal = false)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    out.setPixels(twice, 0, w, 0, 0, w, h)
    return out
}

/** Mörk "liquid glass"-bakgrund: suddiga färger från verket + mjuk mörk gradient. */
private fun drawFitBackdrop(canvas: Canvas, art: Bitmap, outW: Int, outH: Int) {
    val blurred = blurredBackdrop(art)
    val scale = max(outW.toFloat() / blurred.width, outH.toFloat() / blurred.height)
    val dw = blurred.width * scale
    val dh = blurred.height * scale
    val dx = (outW - dw) / 2f
    val dy = (outH - dh) / 2f
    val backdropPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    canvas.drawBitmap(blurred, null, RectF(dx, dy, dx + dw, dy + dh), backdropPaint)
    blurred.recycle()

    val scrim = Paint().apply {
        shader = LinearGradient(
            0f, 0f, 0f, outH.toFloat(),
            intArrayOf(0xE0000000.toInt(), 0xA6000000.toInt(), 0xE0000000.toInt()),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), scrim)
}

/**
 * Gör en bakgrund som fyller skärmen.
 * - fill: beskär bilden så att den täcker hela skärmen (standard).
 * - fit: visar hela verket mot en suddig, mörk glasbakgrund byggd från verkets färger.
 * focusY (0..1) styr beskärningens/placeringens vertikala fokus.
 * wide=true gör bakgrunden upp till dubbelt så bred för launchers med skrollbara skärmar.
 */
fun composeWallpaper(
    art: Bitmap,
    screenW: Int,
    screenH: Int,
    wide: Boolean,
    focusY: Float = 0.5f,
    fitMode: String = "fill",
    statusShade: Boolean = false
): Bitmap {
    val fY = focusY.coerceIn(0f, 1f)
    val isWide = wide && fitMode != "fit"
    val maxWidthFactor = if (isWide) 2f else 1f

    val scale = max(screenW.toFloat() / art.width, screenH.toFloat() / art.height)
    val outW = min(art.width * scale, screenW * maxWidthFactor).toInt().coerceAtLeast(1)
    val outH = screenH.coerceAtLeast(1)

    val srcW = outW / scale
    val srcH = outH / scale
    val left = ((art.width - srcW) / 2f).toInt().coerceAtLeast(0)
    val maxTop = (art.height - srcH).coerceAtLeast(0f)
    val top = (maxTop * fY).toInt().coerceIn(0, maxTop.toInt())
    val src = Rect(
        left,
        top,
        min(art.width, left + srcW.toInt().coerceAtLeast(1)),
        min(art.height, top + srcH.toInt().coerceAtLeast(1))
    )

    val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    if (fitMode == "fit") {
        drawFitBackdrop(canvas, art, outW, outH)
        val fitScale = min(outW.toFloat() / art.width, outH.toFloat() / art.height)
        val fitW = (art.width * fitScale).toInt().coerceAtLeast(1)
        val fitH = (art.height * fitScale).toInt().coerceAtLeast(1)
        val dx = (outW - fitW) / 2
        val extraY = (outH - fitH).coerceAtLeast(0)
        val dy = (extraY * fY).toInt()
        if (dx > 0 || dy > 0) {
            val shadowPaint = Paint().apply { color = 0x66000000 }
            canvas.drawRect(
                RectF(dx + 5f, dy + 7f, dx + fitW + 5f, dy + fitH + 7f),
                shadowPaint
            )
        }
        canvas.drawBitmap(art, null, Rect(dx, dy, dx + fitW, dy + fitH), bitmapPaint)
    } else {
        canvas.drawBitmap(art, src, Rect(0, 0, outW, outH), bitmapPaint)
    }

    if (statusShade) {
        // Mjuk mörk gradient överst och nederst för bättre läsbarhet av klocka/ikoner.
        val topH = (outH * 0.20f).toInt().coerceAtLeast(1)
        val topPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, topH.toFloat(),
                0x88000000.toInt(), 0x00000000,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, outW.toFloat(), topH.toFloat(), topPaint)

        val bottomH = (outH * 0.16f).toInt().coerceAtLeast(1)
        val bottomPaint = Paint().apply {
            shader = LinearGradient(
                0f, (outH - bottomH).toFloat(), 0f, outH.toFloat(),
                0x00000000, 0x88000000.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, (outH - bottomH).toFloat(), outW.toFloat(), outH.toFloat(), bottomPaint)
    }
    return out
}

suspend fun applyWallpaper(context: Context, bitmap: Bitmap, target: String) =
    withContext(Dispatchers.IO) {
        val flags = when (target) {
            "home" -> WallpaperManager.FLAG_SYSTEM
            "lock" -> WallpaperManager.FLAG_LOCK
            else -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
        }
        val wm = WallpaperManager.getInstance(context)
        if (!wm.isWallpaperSupported) {
            throw IllegalStateException("Enheten stöder inte bakgrundsbilder.")
        }
        if (!wm.isSetWallpaperAllowed) {
            throw IllegalStateException("Bakgrundsbyte är blockerat av enheten eller administratören.")
        }
        wm.suggestDesiredDimensions(bitmap.width, bitmap.height)
        wm.setBitmap(bitmap, null, true, flags)
    }
