package com.example.konstbakgrund

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.view.WindowManager
import androidx.glance.appwidget.updateAll
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min

private val wallpaperMutex = Mutex()

internal fun screenSize(context: Context): Pair<Int, Int> {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val wm = context.getSystemService(WindowManager::class.java)
        val bounds = wm.maximumWindowMetrics.bounds
        if (bounds.width() > 0 && bounds.height() > 0) return bounds.width() to bounds.height()
    }
    @Suppress("DEPRECATION")
    val metrics = context.resources.displayMetrics
    return metrics.widthPixels to metrics.heightPixels
}

private fun writePreviewAtomically(file: File, bitmap: Bitmap, quality: Int = 90) {
    val tmp = File(file.parentFile, file.name + ".tmp")
    val ok = runCatching {
        FileOutputStream(tmp).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
    }.getOrDefault(false)
    if (!ok || !tmp.renameTo(file)) {
        tmp.delete()
        throw IllegalStateException("Kunde inte spara förhandsbilden")
    }
}

/** Sparar dagens konstverk (text + mindre bild) så att det finns kvar när appen stängs. */
fun saveArt(context: Context, art: SavedArt) {
    val previewFile = File(context.filesDir, PREVIEW_FILE)
    writePreviewAtomically(previewFile, art.preview)
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        .putString("title", art.title)
        .putString("artist", art.artist)
        .putString("date", art.date)
        .putString("medium", art.medium)
        .putString("credit", art.credit)
        .putString("description", art.description)
        .putBoolean("daily", art.isDaily)
        // Använd en egen nyckel för konstverkets källa så att användarens valda källa inte skrivs över.
        .putString("artSource", art.source)
        .putString("artSourceLabel", art.sourceLabel)
        .putString("objectId", art.objectId)
        .putString("pageUrl", art.pageUrl)
        .putString("imageUrl", art.imageUrl)
        .putString("license", art.license)
        .putString("attribution", art.attribution)
        .putInt("artImageWidth", art.imageWidth)
        .putInt("artImageHeight", art.imageHeight)
        .putString("artDateKey", art.dateKey)
        .apply()
    runCatching { addArtworkToHistory(context, art) }
}

/** Läser tillbaka det sparade konstverket, eller null om inget har sparats än. */
fun loadSavedArt(context: Context): SavedArt? {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val title = prefs.getString("title", null) ?: return null
    val file = File(context.filesDir, PREVIEW_FILE)
    if (!file.exists()) return null
    val bmp = BitmapFactory.decodeFile(file.path) ?: return null
    val daily = prefs.getBoolean("daily", true)
    // Äldre versioner sparade inte konstverkets källa/datum; fall tillbaka på vald källa och dagens datum.
    val source = prefs.getString("artSource", null)?.ifBlank { null }
        ?: prefs.getString("source", SOURCE_CMA)?.ifBlank { null }
        ?: SOURCE_CMA
    val storedDateKey = prefs.getString("artDateKey", "") ?: ""
    val today = stockholmDateKey()
    val effectiveDateKey = storedDateKey.ifBlank {
        // Äldre sparade verk saknade datumnyckel; avgör dagstillhörighet från senaste applicering/filtid.
        val wasAppliedToday = prefs.getString("lastAutomaticWallpaperDate", "") == today ||
            prefs.getString("lastWallpaperDate", "") == today ||
            stockholmDateKey(file.lastModified()) == today
        if (daily && wasAppliedToday) today else ""
    }
    return SavedArt(
        title = title,
        artist = prefs.getString("artist", "") ?: "",
        date = prefs.getString("date", "") ?: "",
        medium = prefs.getString("medium", "") ?: "",
        credit = prefs.getString("credit", "") ?: "",
        description = prefs.getString("description", "") ?: "",
        isDaily = daily,
        preview = bmp,
        source = source,
        sourceLabel = prefs.getString("artSourceLabel", "").orEmpty().ifBlank { sourceLabel(source) },
        objectId = prefs.getString("objectId", "") ?: "",
        pageUrl = prefs.getString("pageUrl", "") ?: "",
        imageUrl = prefs.getString("imageUrl", "") ?: "",
        license = prefs.getString("license", "") ?: "",
        attribution = prefs.getString("attribution", "") ?: "",
        imageWidth = prefs.getInt("artImageWidth", bmp.width),
        imageHeight = prefs.getInt("artImageHeight", bmp.height),
        dateKey = effectiveDateKey
    )
}

fun SavedArt.toArtworkInfo(): ArtworkInfo = ArtworkInfo(
    title = title,
    artist = artist,
    date = date,
    medium = medium,
    credit = credit,
    description = description,
    imageUrl = imageUrl,
    source = source,
    sourceLabel = sourceLabel,
    objectId = objectId,
    pageUrl = pageUrl,
    license = license,
    attribution = attribution,
    imageWidth = imageWidth,
    imageHeight = imageHeight
)

fun Artwork.toSavedArt(isDaily: Boolean, dateKey: String, preview: Bitmap): SavedArt = SavedArt(
    title = title,
    artist = artist,
    date = date,
    medium = medium,
    credit = credit,
    description = description,
    isDaily = isDaily,
    preview = preview,
    source = source,
    sourceLabel = sourceLabel,
    objectId = objectId,
    pageUrl = pageUrl,
    imageUrl = imageUrl,
    license = license,
    attribution = attribution,
    imageWidth = imageWidth,
    imageHeight = imageHeight,
    dateKey = dateKey
)

private fun updateRecentTitles(context: Context, title: String) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val titles = prefs.getString("recentArtworkTitles", "").orEmpty()
        .split('\n')
        .filter { it.isNotBlank() && it != title }
        .toMutableList()
    titles.add(title)
    prefs.edit().putString("recentArtworkTitles", titles.takeLast(30).joinToString("\n")).apply()
}

private suspend fun applyArtworkLocked(
    context: Context,
    saved: SavedArt,
    originalImage: Bitmap,
    settings: AppSettings,
    focusY: Float,
    fitMode: String,
    statusShade: Boolean,
    automatic: Boolean
) {
    val (w, h) = screenSize(context)
    val wallpaper = withContext(Dispatchers.Default) {
        composeWallpaper(
            originalImage,
            w,
            h,
            settings.wide,
            focusY.coerceIn(0f, 1f),
            if (fitMode == "fit") "fit" else "fill",
            statusShade
        )
    }
    applyWallpaper(context, wallpaper, settings.target)
    withContext(Dispatchers.IO) {
        saveArt(context, saved)
        updateRecentTitles(context, saved.title)
        val dateKey = saved.dateKey.ifBlank {
            if (saved.isDaily) stockholmDateKey() else ""
        }
        recordWallpaperSuccess(context, dateKey, saved.isDaily, automatic)
        if (loadSettings(context).linuxSyncEnabled) {
            exportForLinuxSync(context, saved, originalImage)
        }
    }
    runCatching { ArtWidget().updateAll(context) }
}

/** Sparar och applicerar ett valt verk. Ser till att automatiska jobb inte kör samtidigt. */
suspend fun applyArtwork(
    context: Context,
    saved: SavedArt,
    originalImage: Bitmap,
    settings: AppSettings,
    focusY: Float = settings.cropFocusY,
    fitMode: String = settings.fitMode,
    statusShade: Boolean = settings.statusShade
): Unit = wallpaperMutex.withLock {
    applyArtworkLocked(
        context = context,
        saved = saved,
        originalImage = originalImage,
        settings = settings,
        focusY = focusY,
        fitMode = fitMode,
        statusShade = statusShade,
        automatic = false
    )
}

sealed class DailyRunResult {
    data class Success(val saved: SavedArt) : DailyRunResult()
    object AlreadyDone : DailyRunResult()
    object Disabled : DailyRunResult()
    data class Failure(val error: Exception) : DailyRunResult()
}

/**
 * Kör dagens automatiska uppdatering om den inte redan är gjord för dagen.
 * Allt sker under en mutex så att appen och WorkManager aldrig krockar.
 */
suspend fun runDailyWallpaperUpdate(context: Context): DailyRunResult {
    return wallpaperMutex.withLock {
        val settings = loadSettings(context)
        if (!settings.autoDaily) return@withLock DailyRunResult.Disabled
        val dateKey = stockholmDateKey()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString("lastAutomaticWallpaperDate", "") == dateKey) {
            return@withLock DailyRunResult.AlreadyDone
        }
        try {
            val recentTitles = prefs.getString("recentArtworkTitles", "").orEmpty()
                .split('\n').filter(String::isNotBlank).toSet()
            val artwork = fetchArtwork(
                daily = true,
                // Tom källa gör att dagsvalet väljer bland alla aktiverade källor.
                source = "",
                recentTitles = recentTitles,
                settings = settings,
                dateKey = dateKey
            )
            val saved = artwork.toSavedArt(
                isDaily = true,
                dateKey = dateKey,
                preview = withContext(Dispatchers.Default) { previewOf(artwork.image) }
            )
            // Kontrollera igen efter nätverksanropet om användaren hunnit stänga av.
            val latest = loadSettings(context)
            if (!latest.autoDaily) return@withLock DailyRunResult.Disabled
            applyArtworkLocked(
                context = context,
                saved = saved,
                originalImage = artwork.image,
                settings = latest,
                focusY = latest.cropFocusY,
                fitMode = latest.fitMode,
                statusShade = latest.statusShade,
                automatic = true
            )
            DailyRunResult.Success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recordWallpaperError(context, e.message ?: e.javaClass.simpleName)
            DailyRunResult.Failure(e)
        }
    }
}

class DailyWallpaperWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val result = runDailyWallpaperUpdate(applicationContext)
        return when (result) {
            is DailyRunResult.Success,
            DailyRunResult.AlreadyDone,
            DailyRunResult.Disabled -> {
                if (tags.contains(DailyWallpaperScheduler.NEXT_WORK_NAME)) {
                    DailyWallpaperScheduler.scheduleAfterWorker(applicationContext)
                }
                Result.success()
            }
            is DailyRunResult.Failure -> {
                if (runAttemptCount < 4) {
                    Result.retry()
                } else {
                    if (tags.contains(DailyWallpaperScheduler.NEXT_WORK_NAME)) {
                        DailyWallpaperScheduler.scheduleAfterWorker(applicationContext)
                    }
                    Result.failure()
                }
            }
        }
    }
}

object DailyWallpaperScheduler {
    const val NEXT_WORK_NAME = "daily_wallpaper_next"
    const val CATCHUP_WORK_NAME = "daily_wallpaper_catchup"
    private const val MAX_CATCHUP_ATTEMPTS = 4

    private fun request(delayMillis: Long, tag: String) =
        OneTimeWorkRequestBuilder<DailyWallpaperWorker>()
            .setInitialDelay(delayMillis.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .addTag(tag)
            .build()

    private fun needsCatchUp(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString("lastAutomaticWallpaperDate", "") != stockholmDateKey()
    }

    /** Anropas när appen startas eller efter omstart av enheten. */
    fun ensureScheduled(context: Context) {
        val settings = loadSettings(context)
        if (!settings.autoDaily) {
            disable(context)
            return
        }
        val wm = WorkManager.getInstance(context)
        wm.enqueueUniqueWork(
            NEXT_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request(nextMidnightDelayMillis(), NEXT_WORK_NAME)
        )
        if (needsCatchUp(context)) {
            wm.enqueueUniqueWork(
                CATCHUP_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                request(0L, CATCHUP_WORK_NAME)
            )
        }
    }

    /** Schemalägger nästa midnatt efter att ett jobb kört klart (appendar i samma kedja). */
    fun scheduleAfterWorker(context: Context) {
        if (!loadSettings(context).autoDaily) return
        WorkManager.getInstance(context).enqueueUniqueWork(
            NEXT_WORK_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request(nextMidnightDelayMillis(), NEXT_WORK_NAME)
        )
    }

    fun disable(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork(NEXT_WORK_NAME)
        wm.cancelUniqueWork(CATCHUP_WORK_NAME)
    }
}

private fun notificationPastDueToday(minutes: Int): Boolean {
    val now = java.util.Calendar.getInstance()
    val nowMinutes = now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE)
    return nowMinutes >= minutes
}

private fun notificationAlreadyPostedToday(context: Context): Boolean {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return prefs.getString("lastNotificationDate", "") == stockholmDateKey()
}

object NotificationScheduler {
    const val WORK_NAME = "daily_artwork_notification"

    private fun request(delayMillis: Long) =
        OneTimeWorkRequestBuilder<DailyNotificationWorker>()
            .setInitialDelay(delayMillis.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()

    /** Anropas vid start, omstart och när notisinställningarna ändras. */
    fun ensureScheduled(context: Context) {
        val settings = loadSettings(context)
        val wm = WorkManager.getInstance(context)
        if (!settings.notifyOnDaily || !hasNotificationPermission(context)) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val delay = if (!notificationAlreadyPostedToday(context) &&
            notificationPastDueToday(settings.notifyTimeMinutes)
        ) {
            0L
        } else {
            nextNotificationTimeMillis(settings.notifyTimeMinutes) - System.currentTimeMillis()
        }
        wm.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request(delay))
    }

    /** Schemalägger nästa notis efter att ett jobb kört klart. */
    fun scheduleAfterWorker(context: Context) {
        val settings = loadSettings(context)
        if (!settings.notifyOnDaily || !hasNotificationPermission(context)) return
        val delay = nextNotificationTimeMillis(settings.notifyTimeMinutes) - System.currentTimeMillis()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request(delay)
        )
    }

    fun disable(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
}

class DailyNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val settings = loadSettings(context)
        if (!settings.notifyOnDaily || !hasNotificationPermission(context)) {
            return Result.success()
        }
        val dateKey = stockholmDateKey()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString("lastNotificationDate", "") == dateKey) {
            NotificationScheduler.scheduleAfterWorker(context)
            return Result.success()
        }
        return try {
            val info = resolveTodayArtworkInfo(context, settings, dateKey)
            // Inställningarna kan ha ändrats medan metadata hämtades.
            val latest = loadSettings(context)
            if (!latest.notifyOnDaily || !hasNotificationPermission(context)) {
                return Result.success()
            }
            val greeting = specialDayGreeting(dateKey, latest)
            if (!postArtworkNotification(context, info, dateKey, greeting)) {
                // Saknas behörighet (kan ha återkallats) – försök inte igen i onödan.
                return Result.success()
            }
            recordNotificationPosted(context, dateKey, info)
            NotificationScheduler.scheduleAfterWorker(context)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recordWallpaperError(context, "Notis: ${e.message ?: e.javaClass.simpleName}")
            if (runAttemptCount < 3) {
                Result.retry()
            } else {
                NotificationScheduler.scheduleAfterWorker(context)
                Result.failure()
            }
        }
    }
}

private suspend fun resolveTodayArtworkInfo(
    context: Context,
    settings: AppSettings,
    dateKey: String
): ArtworkInfo {
    val saved = withContext(Dispatchers.IO) { loadSavedArt(context) }
    if (saved != null && saved.isDaily && (saved.dateKey == dateKey || saved.dateKey.isBlank())) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedToday = saved.dateKey == dateKey ||
            prefs.getString("lastWallpaperDate", "") == dateKey
        if (savedToday) return saved.toArtworkInfo()
    }
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val recentTitles = prefs.getString("recentArtworkTitles", "").orEmpty()
        .split('\n').filter(String::isNotBlank).toSet()
    return fetchArtworkInfo(
        daily = true,
        settings = settings,
        dateKey = dateKey,
        recentTitles = recentTitles
    )
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON" -> {
                DailyWallpaperScheduler.ensureScheduled(context)
                NotificationScheduler.ensureScheduled(context)
            }
        }
    }
}
