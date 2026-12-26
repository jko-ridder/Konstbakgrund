package com.example.konstbakgrund

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private suspend fun exportSavedForLinux(context: Context, saved: SavedArt): Boolean =
    withContext(Dispatchers.IO) {
        val original = runCatching { loadOriginalForSaved(saved) }.getOrNull()?.bitmap
        exportForLinuxSync(context, saved, original)
    }

data class NotificationOpenRequest(
    val info: ArtworkInfo?,
    val dateKey: String
)

private sealed interface Screen {
    data object Home : Screen
    data object Settings : Screen
    data object History : Screen
    data object Gallery : Screen
    data class Details(val info: ArtworkInfo, val preview: Bitmap?) : Screen
}

@Composable
fun AppTheme(themeMode: String, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (dark) darkColorScheme() else lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

class MainActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)
    private var pendingNotificationOpen by mutableStateOf<NotificationOpenRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            val notificationOpen = pendingNotificationOpen
            AppRoot(
                resumeTick = resumeTick,
                notificationOpen = notificationOpen,
                onNotificationOpenConsumed = { pendingNotificationOpen = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_SHOW_ARTWORK_DETAILS, false)) {
            val info = intent.getStringExtra(EXTRA_NOTIFICATION_ART_JSON)?.let { json ->
                runCatching { artworkInfoFromJson(JSONObject(json)) }.getOrNull()
            }
            pendingNotificationOpen = NotificationOpenRequest(
                info = info,
                dateKey = intent.getStringExtra(EXTRA_NOTIFICATION_DATE).orEmpty()
            )
            intent.removeExtra(EXTRA_SHOW_ARTWORK_DETAILS)
        }
    }
}

@Composable
private fun AppRoot(
    resumeTick: Int,
    notificationOpen: NotificationOpenRequest?,
    onNotificationOpenConsumed: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var settings by remember { mutableStateOf(loadSettings(context)) }
    var onboardingSettings by remember { mutableStateOf(settings) }
    var introReplay by remember { mutableStateOf(false) }
    var notificationPermissionGranted by remember { mutableStateOf(hasNotificationPermission(context)) }

    var saved by remember { mutableStateOf<SavedArt?>(null) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var pendingSelection by remember { mutableStateOf<PendingApply?>(null) }
    var historyItems by remember { mutableStateOf<List<ArtworkHistoryItem>>(emptyList()) }
    var artworkChoices by remember { mutableStateOf<List<ArtworkChoice>>(emptyList()) }
    var galleryError by remember { mutableStateOf("") }
    var diagnostics by remember { mutableStateOf(loadDiagnostics(context)) }
    var pendingPermissionCallback by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val actual = granted || hasNotificationPermission(context)
        notificationPermissionGranted = actual
        val callback = pendingPermissionCallback
        pendingPermissionCallback = null
        callback?.invoke(actual)
    }

    fun requestNotificationPermission(onResult: (Boolean) -> Unit) {
        if (hasNotificationPermission(context)) {
            notificationPermissionGranted = true
            onResult(true)
        } else {
            pendingPermissionCallback = onResult
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun persistSettings(updated: AppSettings) {
        val previous = settings
        settings = updated
        saveSettings(context, updated)
        if (previous.autoDaily != updated.autoDaily) {
            if (updated.autoDaily) DailyWallpaperScheduler.ensureScheduled(context)
            else DailyWallpaperScheduler.disable(context)
        }
        if (previous.notifyOnDaily != updated.notifyOnDaily ||
            previous.notifyTimeMinutes != updated.notifyTimeMinutes
        ) {
            NotificationScheduler.ensureScheduled(context)
        }
        if (previous.enabledSources != updated.enabledSources || previous.source != updated.source) {
            artworkChoices = emptyList()
            galleryError = ""
        }
        if (!previous.linuxSyncEnabled && updated.linuxSyncEnabled) {
            val currentSaved = saved
            if (currentSaved != null) {
                scope.launch {
                    // Snabb export med tillgänglig förhandsvisning; nästa bakgrundsbyte exporterar originalet.
                    val ok = withContext(Dispatchers.IO) { exportForLinuxSync(context, currentSaved) }
                    if (!ok) {
                        android.widget.Toast.makeText(
                            context,
                            "Kunde inte exportera till Linux-mappen",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
        diagnostics = loadDiagnostics(context)
    }

    // Ladda sparat verk, uppdatera diagnostik och se till att schemaläggningen finns.
    LaunchedEffect(resumeTick) {
        notificationPermissionGranted = hasNotificationPermission(context)
        if (settings.onboardingComplete) {
            DailyWallpaperScheduler.ensureScheduled(context)
            NotificationScheduler.ensureScheduled(context)
        }
        val loaded = withContext(Dispatchers.IO) { loadSavedArt(context) }
        if (loaded != null) saved = loaded
        diagnostics = loadDiagnostics(context)
    }

    // Öppna dagens konstverk när användaren trycker på notisen.
    LaunchedEffect(notificationOpen) {
        val request = notificationOpen ?: return@LaunchedEffect
        val info = request.info ?: runCatching {
            withContext(Dispatchers.IO) { loadLastNotificationArt(context) }
        }.getOrNull() ?: saved?.toArtworkInfo()
        if (info != null) {
            val currentSaved = saved
            val preview = if (currentSaved != null &&
                currentSaved.title == info.title &&
                currentSaved.source == info.source
            ) currentSaved.preview else null
            screen = Screen.Details(info, preview)
        }
        onNotificationOpenConsumed()
    }

    fun refresh(daily: Boolean) {
        if (loading) return
        loading = true
        status = if (daily) "Hämtar dagens konstverk..." else "Slumpar ett förslag..."
        scope.launch {
            try {
                val recent = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("recentArtworkTitles", "").orEmpty()
                    .split('\n').filter(String::isNotBlank).toSet()
                val today = stockholmDateKey()
                val artwork = fetchArtwork(
                    daily = daily,
                    // Välj bland alla aktiverade samlingar; ingen särskild primärkälla behövs.
                    source = "",
                    recentTitles = recent,
                    settings = settings,
                    dateKey = today
                )
                val preview = withContext(Dispatchers.Default) { previewOf(artwork.image) }
                val candidate = artwork.toSavedArt(
                    isDaily = daily,
                    dateKey = if (daily) today else "",
                    preview = preview
                )
                pendingSelection = PendingApply(candidate, artwork.image)
                status = ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "Fel: ${e.javaClass.simpleName}: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    fun loadGallery() {
        if (loading) return
        loading = true
        galleryError = ""
        scope.launch {
            try {
                artworkChoices = fetchArtworkChoices(settings)
                if (artworkChoices.isEmpty()) {
                    galleryError = "Inga bilder kunde hämtas. Kontrollera anslutningen och försök igen."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                galleryError = "Kunde inte hämta urvalet: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                loading = false
            }
        }
    }

    fun openHistory() {
        scope.launch {
            historyItems = withContext(Dispatchers.IO) { loadArtworkHistory(context) }
            screen = Screen.History
        }
    }

    fun selectHistoryItem(item: ArtworkHistoryItem) {
        if (loading) return
        loading = true
        status = "Laddar originalbilden..."
        scope.launch {
            try {
                val original = loadOriginalForSaved(item.saved)
                val today = stockholmDateKey()
                val isTodayDaily = item.saved.isDaily && item.saved.dateKey == today
                val base = item.saved.copy(
                    isDaily = isTodayDaily,
                    dateKey = if (isTodayDaily) today else ""
                )
                if (original != null) {
                    val candidate = base.copy(
                        imageWidth = original.originalWidth,
                        imageHeight = original.originalHeight
                    )
                    pendingSelection = PendingApply(candidate, original.bitmap)
                    status = ""
                } else {
                    pendingSelection = PendingApply(base, item.saved.preview)
                    status = "Originalbilden kunde inte hämtas – använder förhandsvisningen."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "Kunde inte ladda konstverket: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    fun selectGalleryChoice(choice: ArtworkChoice) {
        if (loading) return
        loading = true
        scope.launch {
            try {
                val (selected, original) = loadArtworkChoice(choice)
                pendingSelection = PendingApply(selected, original)
                status = ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "Kunde inte läsa bilden: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    fun confirmApply(
        pending: PendingApply,
        focus: Float,
        fitMode: String,
        shade: Boolean,
        wide: Boolean
    ) {
        if (loading) return
        loading = true
        scope.launch {
            try {
                val updated = settings.copy(
                    cropFocusY = focus.coerceIn(0f, 1f),
                    fitMode = if (fitMode == "fit") "fit" else "fill",
                    statusShade = shade,
                    wide = wide
                )
                settings = updated
                saveSettings(context, updated)
                applyArtwork(
                    context = context,
                    saved = pending.saved,
                    originalImage = pending.original,
                    settings = updated,
                    focusY = focus,
                    fitMode = fitMode,
                    statusShade = shade
                )
                saved = withContext(Dispatchers.IO) { loadSavedArt(context) } ?: pending.saved
                pendingSelection = null
                screen = Screen.Home
                status = "Bakgrunden är uppdaterad!"
                diagnostics = loadDiagnostics(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "Fel när bakgrunden skulle ändras: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    val showIntro = introReplay ||
        !settings.onboardingComplete ||
        settings.introSeenVersion < CURRENT_INTRO_VERSION

    fun finishIntro(saveDraft: Boolean) {
        val previous = settings
        val base = if (saveDraft) onboardingSettings else settings
        val done = base.copy(
            onboardingComplete = true,
            introSeenVersion = CURRENT_INTRO_VERSION
        )
        settings = done
        onboardingSettings = done
        introReplay = false
        if (previous.enabledSources != done.enabledSources || previous.source != done.source) {
            artworkChoices = emptyList()
            galleryError = ""
        }
        saveSettings(context, done)
        if (done.autoDaily) DailyWallpaperScheduler.ensureScheduled(context)
        else DailyWallpaperScheduler.disable(context)
        NotificationScheduler.ensureScheduled(context)
        diagnostics = loadDiagnostics(context)
    }

    val effectiveTheme = if (showIntro) onboardingSettings.themeMode else settings.themeMode
    AppTheme(effectiveTheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            if (showIntro) {
                OnboardingScreen(
                    settings = onboardingSettings,
                    onRequestNotificationPermission = { callback ->
                        requestNotificationPermission(callback)
                    },
                    onChange = { onboardingSettings = it },
                    onFinish = { finishIntro(saveDraft = true) },
                    onSkip = { finishIntro(saveDraft = false) }
                )
            } else {
                when (val currentScreen = screen) {
                    Screen.Home -> HomeScreen(
                        saved = saved,
                        loading = loading,
                        status = status,
                        onDaily = { refresh(true) },
                        onRandom = { refresh(false) },
                        onSettings = {
                            diagnostics = loadDiagnostics(context)
                            screen = Screen.Settings
                        },
                        onHistory = { openHistory() },
                        onGallery = {
                            screen = Screen.Gallery
                            if (artworkChoices.isEmpty()) loadGallery()
                        },
                        onDetails = { info, preview -> screen = Screen.Details(info, preview) }
                    )

                    Screen.Settings -> SettingsScreen(
                        settings = settings,
                        diagnostics = diagnostics,
                        notificationPermissionGranted = notificationPermissionGranted,
                        onRequestNotificationPermission = { callback ->
                            requestNotificationPermission(callback)
                        },
                        onChange = { persistSettings(it) },
                        onShowIntro = {
                            onboardingSettings = settings
                            introReplay = true
                        },
                        onExportForLinux = saved?.let { currentSaved ->
                            {
                                scope.launch {
                                    val ok = exportSavedForLinux(context, currentSaved)
                                    android.widget.Toast.makeText(
                                        context,
                                        if (ok) "Exporterat för Linux-synk" else "Exporten misslyckades",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        onBack = {
                            diagnostics = loadDiagnostics(context)
                            screen = Screen.Home
                        }
                    )

                    Screen.History -> HistoryScreen(
                        items = historyItems,
                        loading = loading,
                        onBack = { screen = Screen.Home },
                        onSelect = { item -> selectHistoryItem(item) },
                        onToggleFavorite = { id ->
                            scope.launch {
                                withContext(Dispatchers.IO) { toggleFavorite(context, id) }
                                historyItems = withContext(Dispatchers.IO) { loadArtworkHistory(context) }
                            }
                        }
                    )

                    Screen.Gallery -> GalleryScreen(
                        choices = artworkChoices,
                        loading = loading,
                        error = galleryError,
                        settings = settings,
                        onBack = { screen = Screen.Home },
                        onReload = {
                            artworkChoices = emptyList()
                            loadGallery()
                        },
                        onSelect = { choice -> selectGalleryChoice(choice) }
                    )

                    is Screen.Details -> ArtworkDetailsScreen(
                        info = currentScreen.info,
                        initialPreview = currentScreen.preview,
                        onBack = { screen = Screen.Home }
                    )
                }

                pendingSelection?.let { pending ->
                    ApplyPreviewDialog(
                        pending = pending,
                        settings = settings,
                        loading = loading,
                        onConfirm = { focus, fit, shade, wide ->
                            confirmApply(pending, focus, fit, shade, wide)
                        },
                        onDismiss = { if (!loading) pendingSelection = null }
                    )
                }
            }
        }
    }
}
