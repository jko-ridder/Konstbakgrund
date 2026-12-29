package com.example.konstbakgrund

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.UUID

data class PendingApply(
    val saved: SavedArt,
    val original: android.graphics.Bitmap
)

private val SOURCE_DESCRIPTIONS: Map<String, String> = mapOf(
    SOURCE_CMA to "Cleveland Museum of Art – öppen CC0-samling.",
    SOURCE_MET to "The Metropolitan Museum of Art – Open Access.",
    SOURCE_NMA to "Nationalmuseum, Stockholm – målningar via Wikimedia Commons (public domain)."
)

@Composable
private fun SectionTitle(text: String) {
    Spacer(Modifier.height(20.dp))
    Text(text, style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun DividerLine() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

// ---------- Kom igång ----------

@Composable
private fun IntroFeature(title: String, text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun OnboardingScreen(
    settings: AppSettings,
    onRequestNotificationPermission: ((Boolean) -> Unit) -> Unit,
    onChange: (AppSettings) -> Unit,
    onFinish: () -> Unit,
    onSkip: () -> Unit
) {
    var step by remember { mutableStateOf(0) }
    var showTimePicker by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }
    val totalSteps = 4
    val enabled = settings.enabledSources.filter { it in ALL_SOURCES }.sorted()

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Steg ${step + 1} av $totalSteps",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (step < totalSteps - 1) {
                    TextButton(onClick = onSkip) { Text("Hoppa över") }
                }
            }
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth((step + 1f) / totalSteps)
                        .height(4.dp)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            when (step) {
                0 -> {
                    Text("Välkommen till Konstbakgrund", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Få ett nytt konstverk som bakgrund och upptäck målningar från öppna museisamlingar. Så här fungerar appen:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(16.dp))
                    IntroFeature(
                        "Dagens konstverk",
                        "Ett verk kan bytas automatiskt varje dag. Samma dagliga val används för bakgrund, widget och notis."
                    )
                    Spacer(Modifier.height(8.dp))
                    IntroFeature(
                        "Slumpa eller välj själv",
                        "Hämta ett nytt verk direkt, slumpa fram ett förslag eller välj bland upp till nio bilder i galleriet."
                    )
                    Spacer(Modifier.height(8.dp))
                    IntroFeature(
                        "Historik och favoriter",
                        "Dina senaste bakgrunder sparas lokalt så att du kan gå tillbaka till dem och markera favoriter."
                    )
                    Spacer(Modifier.height(8.dp))
                    IntroFeature(
                        "Notis, detaljer och widget",
                        "Slå på en daglig notis om dagens verk. Tryck på den för att se titel, konstnär, licens och länk till museet."
                    )
                    Spacer(Modifier.height(8.dp))
                    IntroFeature(
                        "Öppna samlingar – utan konto",
                        "Konsten hämtas från Cleveland Museum of Art, The Metropolitan Museum of Art och Nationalmuseum via Wikimedia Commons. Inga konton, annonser eller analysverktyg."
                    )
                }

                1 -> {
                    Text("Välj museisamlingar", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Välj vilka museisamlingar du vill se konst från. Alla valda samlingar används automatiskt när appen väljer dagens verk eller ett slumpat förslag – du behöver inte välja någon särskild huvudsamling.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    SectionTitle("Samlingar")
                    ALL_SOURCES.forEach { source ->
                        val checked = source in settings.enabledSources
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { want ->
                                    val newSet = when {
                                        want -> settings.enabledSources + source
                                        settings.enabledSources.size > 1 -> settings.enabledSources - source
                                        else -> settings.enabledSources
                                    }
                                    val fallback = if (settings.source in newSet) settings.source
                                    else ALL_SOURCES.firstOrNull { it in newSet } ?: SOURCE_CMA
                                    onChange(settings.copy(enabledSources = newSet, source = fallback))
                                }
                            )
                            Column(
                                Modifier
                                    .weight(1f)
                                    .padding(top = 12.dp)
                            ) {
                                Text(sourceLabel(source), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    SOURCE_DESCRIPTIONS[source].orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                2 -> {
                    Text("Anpassa efter dig", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Välj några grundinställningar nu – du kan ändra allt senare under Inställningar.",
                        style = MaterialTheme.typography.bodyMedium
                    )

                    SectionTitle("Tema")
                    OptionRow("Följ systemet", settings.themeMode == "system") {
                        onChange(settings.copy(themeMode = "system"))
                    }
                    OptionRow("Ljust läge", settings.themeMode == "light") {
                        onChange(settings.copy(themeMode = "light"))
                    }
                    OptionRow("Mörkt läge", settings.themeMode == "dark") {
                        onChange(settings.copy(themeMode = "dark"))
                    }

                    SectionTitle("Automatisk bakgrund")
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Byt bakgrund varje dag", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Sker strax efter midnatt svensk tid. Om telefonen är avstängd eller saknar nät uppdateras bilden så snart som möjligt.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = settings.autoDaily,
                            onCheckedChange = { onChange(settings.copy(autoDaily = it)) }
                        )
                    }

                    SectionTitle("Daglig notis")
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Påminn mig om dagens konstverk", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Notisen fungerar även om automatisk bakgrundsändring är avstängd. Tryck på den för att öppna dagens verk.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = settings.notifyOnDaily,
                            onCheckedChange = { want ->
                                if (want) {
                                    onRequestNotificationPermission { granted ->
                                        permissionDenied = !granted
                                        if (granted) onChange(settings.copy(notifyOnDaily = true))
                                    }
                                } else {
                                    permissionDenied = false
                                    onChange(settings.copy(notifyOnDaily = false))
                                }
                            }
                        )
                    }
                    if (settings.notifyOnDaily) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Tid för notis", style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { showTimePicker = true }) {
                                Text(formatTimeMinutes(settings.notifyTimeMinutes))
                            }
                        }
                    }
                    if (permissionDenied) {
                        Text(
                            "Notisbehörighet nekades. Du kan slå på notiser senare i Inställningar eller i Android-inställningarna.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    SectionTitle("Bildformat")
                    OptionRow("Mobilanpassat", settings.imageFormat == "mobile") {
                        onChange(settings.copy(imageFormat = "mobile"))
                    }
                    OptionRow("Balanserat", settings.imageFormat == "balanced") {
                        onChange(settings.copy(imageFormat = "balanced"))
                    }
                    OptionRow("Alla format", settings.imageFormat == "all") {
                        onChange(settings.copy(imageFormat = "all"))
                    }
                    Text(
                        "Mobilanpassat väljer i första hand porträtt, kvadratiska och smala liggande verk. Du kan ändra detta under Bakgrund.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    Text("Allt är redo", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Här är dina grundval. Du kan ändra allt när du vill.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                "Museisamlingar: ${enabled.joinToString(", ") { sourceLabel(it) }}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Automatisk bakgrund: ${if (settings.autoDaily) "På" else "Av"}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                if (settings.notifyOnDaily) {
                                    "Daglig notis: På kl ${formatTimeMinutes(settings.notifyTimeMinutes)}"
                                } else "Daglig notis: Av",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Bildformat: ${when (settings.imageFormat) {
                                    "balanced" -> "Balanserat"
                                    "all" -> "Alla format"
                                    else -> "Mobilanpassat"
                                }}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "I Inställningar finns uppdelade kategorier för utseende, museisamlingar, bakgrund, notiser, smakpreferenser, specialdagar, Linux-synk, uppdateringar och diagnostik. Introduktionen kan visas igen därifrån.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Integritet: Appen har inga konton, annonser eller analysverktyg. Konst och uppdateringar hämtas direkt från museernas tjänster respektive GitHub när du eller schemat begär det.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        DividerLine()
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (step > 0) {
                OutlinedButton(
                    onClick = { step-- },
                    modifier = Modifier.weight(1f)
                ) { Text("Tillbaka") }
            }
            Button(
                onClick = {
                    if (step < totalSteps - 1) step++ else onFinish()
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (step == totalSteps - 1) "Kom igång" else "Nästa")
            }
        }
    }

    if (showTimePicker) {
        TimePickerDialog(
            initialMinutes = settings.notifyTimeMinutes,
            onDismiss = { showTimePicker = false },
            onSet = { minutes ->
                showTimePicker = false
                onChange(settings.copy(notifyTimeMinutes = minutes))
            }
        )
    }
}

// ---------- Hem ----------

private fun savedLabel(saved: SavedArt): String {
    val today = stockholmDateKey()
    return when {
        saved.isDaily && saved.dateKey == today -> "Dagens konstverk"
        saved.isDaily -> "Tidigare dagens konstverk"
        else -> "Eget valt konstverk"
    }
}

@Composable
private fun HomeAction(
    title: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                "›",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun HomeScreen(
    saved: SavedArt?,
    loading: Boolean,
    status: String,
    onDaily: () -> Unit,
    onRandom: () -> Unit,
    onSettings: () -> Unit,
    onHistory: () -> Unit,
    onGallery: () -> Unit,
    onDetails: (ArtworkInfo, android.graphics.Bitmap?) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Konstbakgrund", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Ditt dagliga konstverk som bakgrund",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onSettings) { Text("Inställningar") }
        }
        Spacer(Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "Dagens konstverk",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Hämta dagens val från dina museisamlingar. Dagens val är samma hela dagen och används även i widget och notis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onDaily,
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (loading) "Hämtar…" else "Hämta dagens konstverk")
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            "Välj själv",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(8.dp))
        HomeAction(
            title = "Slumpa ett förslag",
            description = "Få ett slumpat verk från dina museisamlingar och förhandsgranska det innan du sätter bakgrunden.",
            enabled = !loading,
            onClick = onRandom
        )
        Spacer(Modifier.height(8.dp))
        HomeAction(
            title = "Välj bland 9 förslag",
            description = "Se upp till nio konstverk från dina museisamlingar och välj själv vilket som ska bli din bakgrund.",
            enabled = !loading,
            onClick = onGallery
        )
        Spacer(Modifier.height(8.dp))
        HomeAction(
            title = "Historik & favoriter",
            description = "Gå tillbaka till tidigare bakgrunder och markera dina favoriter.",
            enabled = !loading,
            onClick = onHistory
        )

        if (loading) {
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        if (status.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(status, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(16.dp))

        if (saved == null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Inget konstverk valt ännu", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Hämta dagens konstverk eller välj ett förslag för att sätta din första bakgrund.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Text(
                "Visas just nu",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(2.dp))
            Text(savedLabel(saved), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Image(
                bitmap = saved.preview.asImageBitmap(),
                contentDescription = saved.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onDetails(saved.toArtworkInfo(), saved.preview) },
                contentScale = ContentScale.Fit
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onDetails(saved.toArtworkInfo(), saved.preview) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Visa konstverkets detaljer")
            }
            Spacer(Modifier.height(12.dp))
            LabelCard(saved)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun LabelCard(a: SavedArt) {
    val name = a.artist.substringBefore(" (")
    val details = a.artist.substringAfter(" (", "").removeSuffix(")")

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (details.isNotBlank()) {
                Text(
                    details,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(a.title, style = MaterialTheme.typography.titleLarge, fontStyle = FontStyle.Italic)
            if (a.date.isNotBlank()) Text(a.date, style = MaterialTheme.typography.bodyMedium)
            if (a.medium.isNotBlank()) Text(a.medium, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
            DividerLine()
            Spacer(Modifier.height(12.dp))
            Text(a.description, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            if (a.credit.isNotBlank()) Text(a.credit, style = MaterialTheme.typography.bodySmall)
            val source = a.sourceLabel.ifBlank { sourceLabel(a.source) }
            if (source.isNotBlank()) {
                Text(
                    "Samling: $source",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ---------- Förhandsvisning / beskärning ----------

@Composable
fun ApplyPreviewDialog(
    pending: PendingApply,
    settings: AppSettings,
    loading: Boolean,
    onConfirm: (focusY: Float, fitMode: String, statusShade: Boolean, wide: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var focus by remember(pending) { mutableStateOf(settings.cropFocusY.coerceIn(0f, 1f)) }
    var fitMode by remember(pending) { mutableStateOf(settings.fitMode) }
    var statusShade by remember(pending) { mutableStateOf(settings.statusShade) }
    var wide by remember(pending) { mutableStateOf(settings.wide) }
    var preview by remember(pending) { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(pending, focus, fitMode, statusShade, wide) {
        preview = withContext(Dispatchers.Default) {
            composeWallpaper(
                pending.original,
                360,
                640,
                wide = wide,
                focusY = focus,
                fitMode = fitMode,
                statusShade = statusShade
            )
        }
    }

    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        title = { Text("Anpassa bakgrunden") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val bitmap = preview
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Förhandsvisning av bakgrunden",
                            modifier = Modifier
                                .height(280.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        CircularProgressIndicator()
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(pending.saved.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    pending.saved.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text("Beskärning (0 % = toppen, 100 % = botten)", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = focus,
                    onValueChange = { focus = it },
                    valueRange = 0f..1f
                )
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Visa hela verket", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Av = fyll skärmen (beskär kanterna). På = visa hela verket mot en suddig, mörk bakgrund.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = fitMode == "fit",
                        onCheckedChange = { fitMode = if (it) "fit" else "fill" }
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Bred bakgrund", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (fitMode == "fit") {
                                "Kan väljas när 'Visa hela verket' är avstängt. Då fyller bilden skärmen och kan dessutom göras bredare för launchers med skrollbara sidor."
                            } else {
                                "Gör bilden bredare än skärmen för launchers med skrollbara sidor."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = wide && fitMode != "fit",
                        onCheckedChange = { wide = it },
                        enabled = fitMode != "fit"
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Mörk skugga överst/nederst", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Gör klocka och ikoner lättare att läsa.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = statusShade,
                        onCheckedChange = { statusShade = it }
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Din nuvarande bakgrund ändras om du fortsätter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !loading,
                onClick = { onConfirm(focus, fitMode, statusShade, wide) }
            ) {
                Text(if (loading) "Uppdaterar…" else "Sätt som bakgrund")
            }
        },
        dismissButton = {
            TextButton(enabled = !loading, onClick = onDismiss) { Text("Avbryt") }
        }
    )
}

// ---------- Historik & favoriter ----------

@Composable
fun HistoryScreen(
    items: List<ArtworkHistoryItem>,
    loading: Boolean,
    onBack: () -> Unit,
    onSelect: (ArtworkHistoryItem) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    var onlyFavorites by remember { mutableStateOf(false) }
    val shown = if (onlyFavorites) items.filter { it.favorite } else items

    androidx.activity.compose.BackHandler { onBack() }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Tillbaka") }
            Text("Historik", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { onlyFavorites = !onlyFavorites }) {
                Text(if (onlyFavorites) "Visa alla" else "Bara favoriter")
            }
        }
        if (loading) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        if (shown.isEmpty()) {
            Text(
                if (onlyFavorites) "Inga favoriter än. Tryck på stjärnan vid ett verk i historiken."
                else "Dina valda bakgrunder visas här när du har bytt bild."
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                items(shown, key = { it.id }) { item ->
                    Card(Modifier.fillMaxWidth().clickable { onSelect(item) }) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                bitmap = item.saved.preview.asImageBitmap(),
                                contentDescription = item.saved.title,
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.saved.title, style = MaterialTheme.typography.titleMedium)
                                Text(item.saved.artist, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    listOf(item.saved.date, sourceLabel(item.saved.source))
                                        .filter(String::isNotBlank)
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            TextButton(onClick = { onToggleFavorite(item.id) }) {
                                Text(
                                    if (item.favorite) "★" else "☆",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------- Galleri ----------

@Composable
fun GalleryScreen(
    choices: List<ArtworkChoice>,
    loading: Boolean,
    error: String,
    settings: AppSettings,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onSelect: (ArtworkChoice) -> Unit
) {
    val sourceNames = settings.enabledSources.filter { it in ALL_SOURCES }.sorted()
        .joinToString(", ") { sourceLabel(it) }
    BackHandler { onBack() }
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Tillbaka") }
            Text("Välj ett konstverk", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onReload, enabled = !loading) { Text("Nya förslag") }
        }
        Text("Från dina museisamlingar: $sourceNames", style = MaterialTheme.typography.bodySmall)
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            choices.isEmpty() -> Text(
                error.ifBlank { "Inga bilder kunde hämtas. Kontrollera anslutningen och försök igen." },
                modifier = Modifier.padding(top = 16.dp)
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 145.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(choices, key = { it.id }) { choice ->
                    Card(Modifier.fillMaxWidth().clickable { onSelect(choice) }) {
                        Column {
                            Image(
                                bitmap = choice.thumbnail.asImageBitmap(),
                                contentDescription = choice.title,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp),
                                contentScale = ContentScale.Crop
                            )
                            Column(Modifier.padding(10.dp)) {
                                Text(choice.title, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                                Text(choice.artist, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                Text(
                                    listOf(choice.date, sourceLabel(choice.source))
                                        .filter(String::isNotBlank)
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------- Detaljer ----------

@Composable
fun ArtworkDetailsScreen(
    info: ArtworkInfo,
    initialPreview: android.graphics.Bitmap?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var preview by remember(info) { mutableStateOf(initialPreview) }
    var loadingImage by remember(info) { mutableStateOf(initialPreview == null && info.imageUrl.isNotBlank()) }

    LaunchedEffect(info) {
        if (preview == null && info.imageUrl.isNotBlank()) {
            loadingImage = true
            preview = runCatching {
                withContext(Dispatchers.IO) {
                    loadPreviewBitmap(info.imageUrl, info.source.ifBlank { SOURCE_CMA }, 900).bitmap
                }
            }.getOrNull()
            loadingImage = false
        }
    }

    BackHandler { onBack() }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Tillbaka") }
            Text("Konstverket", style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 420.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = preview
            when {
                bmp != null -> Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = info.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Fit
                )
                loadingImage -> CircularProgressIndicator()
                else -> Text(
                    "Ingen bild kunde visas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(info.title, style = MaterialTheme.typography.headlineSmall, fontStyle = FontStyle.Italic)
        Spacer(Modifier.height(4.dp))
        Text(info.artist.ifBlank { "Okänd konstnär" }, style = MaterialTheme.typography.titleMedium)
        if (info.date.isNotBlank()) Text(info.date, style = MaterialTheme.typography.bodyMedium)
        if (info.medium.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(info.medium, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(16.dp))
        DividerLine()
        Spacer(Modifier.height(16.dp))
        Text(info.description.ifBlank { DEFAULT_DESCRIPTION }, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))
        if (info.credit.isNotBlank()) Text(info.credit, style = MaterialTheme.typography.bodySmall)
        val src = info.sourceLabel.ifBlank { sourceLabel(info.source) }
        if (src.isNotBlank()) Text("Samling: $src", style = MaterialTheme.typography.bodySmall)
        if (info.attribution.isNotBlank()) {
            Text("Tillskrivning: ${info.attribution}", style = MaterialTheme.typography.bodySmall)
        }
        if (info.license.isNotBlank()) {
            Text("Licens: ${info.license}", style = MaterialTheme.typography.bodySmall)
        }
        if (info.pageUrl.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.pageUrl)))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Öppna i museets samling")
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ---------- Inställningar ----------

@Composable
private fun OptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label)
    }
}

@Composable
private fun TimePickerDialog(initialMinutes: Int, onDismiss: () -> Unit, onSet: (Int) -> Unit) {
    var hourText by remember { mutableStateOf((initialMinutes / 60).toString().padStart(2, '0')) }
    var minuteText by remember { mutableStateOf((initialMinutes % 60).toString().padStart(2, '0')) }
    val hour = hourText.toIntOrNull()
    val minute = minuteText.toIntOrNull()
    val valid = hour != null && hour in 0..23 && minute != null && minute in 0..59
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tid för daglig notis") },
        text = {
            Column {
                Text("Ange lokal tid med 24-timmarsformat.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) hourText = it },
                        label = { Text("Timme") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) minuteText = it },
                        label = { Text("Minut") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                if (hour != null && minute != null) onSet(hour * 60 + minute)
            }) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Avbryt") }
        }
    )
}

private fun parsePersonalDate(input: String): Triple<Int?, Int, Int>? {
    val parts = input.trim().split("-")
    val (year, month, day) = when (parts.size) {
        2 -> Triple(null, parts[0].toIntOrNull(), parts[1].toIntOrNull())
        3 -> Triple(parts[0].toIntOrNull(), parts[1].toIntOrNull(), parts[2].toIntOrNull())
        else -> return null
    }
    if (year != null && year !in 1900..2200) return null
    if (month == null || month !in 1..12) return null
    if (day == null || day !in 1..31) return null
    val checkYear = year ?: 2000 // tillåter 29 februari som återkommande dag
    val cal = Calendar.getInstance(STOCKHOLM).apply {
        clear()
        isLenient = false
        set(checkYear, month - 1, day)
    }
    if (runCatching { cal.timeInMillis }.isFailure) return null
    return Triple(year, month, day)
}

@Composable
private fun PersonalDayDialog(
    birthdayMode: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (PersonalDay) -> Unit
) {
    var dateText by remember { mutableStateOf("") }
    var label by remember { mutableStateOf(if (birthdayMode) "Födelsedag" else "") }
    var query by remember { mutableStateOf("") }
    var accession by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val birthdayPreset = specialDayPreset("birthday")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (birthdayMode) "Lägg till födelsedag" else "Lägg till personlig dag") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    if (birthdayMode) {
                        "Ange datum som MM-DD (varje år) eller ÅÅÅÅ-MM-DD (ett visst år). Appen väljer automatiskt ett tema för firande, fest och blommor."
                    } else {
                        "Ange datum som MM-DD (varje år) eller ÅÅÅÅ-MM-DD (ett visst år). Du kan ange ett sökord på engelska, ett museinummer (Nationalmuseum/CMA) eller båda."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it; error = "" },
                    label = { Text("Datum (MM-DD eller ÅÅÅÅ-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(if (birthdayMode) "Namn (valfritt)" else "Namn (t.ex. Födelsedag)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!birthdayMode) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Sökord (valfritt, engelska)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = accession,
                        onValueChange = { accession = it },
                        label = { Text("Museinummer/objekt-ID (valfritt)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        "Tema: ${birthdayPreset?.description ?: "födelsedag"}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (error.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = parsePersonalDate(dateText)
                if (parsed == null) {
                    error = "Ogiltigt datum. Använd MM-DD eller ÅÅÅÅ-MM-DD."
                    return@TextButton
                }
                val (year, month, day) = parsed
                onSave(
                    PersonalDay(
                        id = "personal-${UUID.randomUUID()}",
                        month = month,
                        day = day,
                        label = label.trim().ifBlank {
                            if (birthdayMode) "Födelsedag" else String.format("%02d-%02d", month, day)
                        },
                        query = if (birthdayMode) null else query.trim().takeIf { it.isNotBlank() },
                        accession = if (birthdayMode) null else accession.trim().takeIf { it.isNotBlank() },
                        year = year,
                        preset = if (birthdayMode) "birthday" else null
                    )
                )
            }) { Text("Spara") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Avbryt") }
        }
    )
}

@Composable
private fun UpdateSection(context: Context, showHeading: Boolean = true) {
    val scope = rememberCoroutineScope()
    val currentVersion = remember { currentVersionName(context) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var release by remember { mutableStateOf<ReleaseInfo?>(null) }
    var downloadedBytes by remember { mutableStateOf(0L) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var downloadedTag by remember { mutableStateOf("") }
    var pendingPermissionInstall by remember { mutableStateOf<File?>(null) }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val apk = pendingPermissionInstall
        pendingPermissionInstall = null
        if (apk != null) {
            when (val result = installUpdateApk(context, apk)) {
                InstallResult.Launched -> {
                    message = "Installationsdialogen öppnades. Följ instruktionerna på skärmen."
                }
                InstallResult.NeedsPermission -> {
                    message = "Behörigheten är fortfarande avstängd. Tryck på knappen igen och tillåt installation från Konstbakgrund."
                }
                is InstallResult.Failed -> {
                    downloadedApk = null
                    downloadedTag = ""
                    message = "Kunde inte öppna installationsdialogen: ${result.reason}"
                }
            }
        }
    }

    if (showHeading) SectionTitle("Uppdateringar")
    Text("Installerad version: $currentVersion", style = MaterialTheme.typography.bodySmall)
    Spacer(Modifier.height(6.dp))
    OutlinedButton(
        onClick = {
            if (checking || downloading) return@OutlinedButton
            checking = true
            release = null
            message = "Söker efter uppdateringar…"
            scope.launch {
                try {
                    val found = withContext(Dispatchers.IO) { fetchLatestRelease() }
                    release = found
                    message = when {
                        found == null -> "Inga publicerade uppdateringar hittades just nu."
                        isNewerVersion(found.tagName, currentVersion) ->
                            "Ny version hittad: ${found.name.ifBlank { found.tagName }}"
                        else -> "Du har redan den senaste versionen (${found.tagName})."
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    message = "Kunde inte söka efter uppdateringar: ${e.message ?: e.javaClass.simpleName}"
                } finally {
                    checking = false
                }
            }
        },
        enabled = !checking && !downloading
    ) {
        Text(if (checking) "Söker…" else "Sök efter uppdatering")
    }

    val found = release
    if (found != null && isNewerVersion(found.tagName, currentVersion)) {
        Spacer(Modifier.height(8.dp))
        if (found.apkUrl == null) {
            Text(
                "Releasen saknar APK-fil. Öppna releasesidan i webbläsaren i stället.",
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            if (found.notes.isNotBlank()) {
                Text(found.notes.take(1500), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
            }
            val cachedApk = downloadedApk
            val installReady = cachedApk != null &&
                downloadedTag == found.tagName &&
                cachedApk.isFile
            Button(
                enabled = !downloading && !checking,
                onClick = {
                    if (downloading) return@Button
                    downloading = true
                    downloadedBytes = 0L
                    val alreadyDownloaded = downloadedApk?.takeIf {
                        downloadedTag == found.tagName && it.isFile
                    }
                    message = if (alreadyDownloaded != null) {
                        "Öppnar installationsdialogen…"
                    } else {
                        "Laddar ner uppdateringen…"
                    }
                    scope.launch {
                        try {
                            val apk = alreadyDownloaded ?: withContext(Dispatchers.IO) {
                                var lastReported = 0L
                                downloadReleaseApk(context, found) { bytes ->
                                    if (bytes - lastReported >= 262_144L) {
                                        lastReported = bytes
                                        scope.launch(Dispatchers.Main) {
                                            downloadedBytes = bytes
                                        }
                                    }
                                }
                            }.also {
                                downloadedApk = it
                                downloadedTag = found.tagName
                                downloadedBytes = it.length()
                            }
                            when (val result = installUpdateApk(context, apk)) {
                                InstallResult.Launched -> {
                                    message = "Installationsdialogen öppnades. Följ instruktionerna på skärmen."
                                }
                                InstallResult.NeedsPermission -> {
                                    pendingPermissionInstall = apk
                                    message = "Tillåt installation från Konstbakgrund i systeminställningarna. Installationen fortsätter när du kommer tillbaka."
                                    val opened = runCatching {
                                        unknownSourcesLauncher.launch(unknownSourcesSettingsIntent(context))
                                    }
                                    if (opened.isFailure) {
                                        pendingPermissionInstall = null
                                        message = "Kunde inte öppna systeminställningarna. Tillåt installation från Konstbakgrund i Android-inställningarna och försök igen."
                                    }
                                }
                                is InstallResult.Failed -> {
                                    downloadedApk = null
                                    downloadedTag = ""
                                    message = "Kunde inte öppna installationsdialogen: ${result.reason}"
                                }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            message = "Nedladdningen misslyckades: ${e.message ?: e.javaClass.simpleName}"
                        } finally {
                            downloading = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    when {
                        downloading -> "Laddar ner…"
                        installReady -> "Installera uppdatering"
                        else -> "Ladda ner och installera"
                    }
                )
            }
            if (downloading && downloadedBytes > 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Hämtat: ${downloadedBytes / (1024 * 1024)} MB",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
    if (message.isNotBlank()) {
        Spacer(Modifier.height(6.dp))
        Text(message, style = MaterialTheme.typography.bodySmall)
    }
    if (found != null && found.htmlUrl.isNotBlank()) {
        TextButton(onClick = {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(found.htmlUrl))) }
        }) { Text("Öppna releasesidan") }
    }
}

private enum class SettingsCategory(val title: String) {
    Appearance("Utseende"),
    Sources("Museisamlingar"),
    Background("Bakgrund & format"),
    Notifications("Notiser"),
    Taste("Smakpreferenser"),
    SpecialDays("Specialdagar"),
    Linux("Linux-synk"),
    Updates("Uppdateringar"),
    About("Om & diagnostik")
}

private fun categorySummary(category: SettingsCategory, settings: AppSettings, context: Context): String =
    when (category) {
        SettingsCategory.Appearance -> when (settings.themeMode) {
            "light" -> "Ljust läge"
            "dark" -> "Mörkt läge"
            else -> "Följer systemet"
        }
        SettingsCategory.Sources -> ALL_SOURCES
            .filter { it in settings.enabledSources }
            .joinToString(", ") { sourceLabel(it) }
            .ifBlank { sourceLabel(settings.source) }
        SettingsCategory.Background -> listOf(
            if (settings.autoDaily) "Daglig uppdatering på" else "Daglig uppdatering av",
            when (settings.imageFormat) {
                "balanced" -> "Balanserat format"
                "all" -> "Alla format"
                else -> "Mobilanpassat"
            },
            when (settings.target) {
                "home" -> "Hemskärm"
                "lock" -> "Låsskärm"
                else -> "Hem & lås"
            },
            if (settings.fitMode == "fit") "Hela verket" else "Fyll skärmen"
        ).joinToString(" · ")
        SettingsCategory.Notifications ->
            if (settings.notifyOnDaily) "På kl ${formatTimeMinutes(settings.notifyTimeMinutes)}" else "Av"
        SettingsCategory.Taste -> {
            val parts = mutableListOf<String>()
            if ("portrait" in settings.preferredOrientations) parts += "Porträtt"
            if ("landscape" in settings.preferredOrientations) parts += "Landskap"
            if ("stilllife" in settings.preferredOrientations) parts += "Stilleben"
            when (settings.preferredEra) {
                "before1800" -> parts += "Före 1800"
                "1800-1900" -> parts += "1800–1900"
                "after1900" -> parts += "Efter 1900"
            }
            if (settings.favoriteArtists.isNotBlank()) parts += "Favoritkonstnärer"
            parts.ifEmpty { listOf("Standardurval") }.joinToString(" · ")
        }
        SettingsCategory.SpecialDays -> {
            val activePredefined = PREDEFINED_SPECIAL_DAYS.count { it.id !in settings.disabledSpecialDays }
            val personal = parsePersonalDays(settings.personalDaysJson).size
            "$activePredefined aktiva · $personal egna"
        }
        SettingsCategory.Linux -> if (settings.linuxSyncEnabled) "På" else "Av"
        SettingsCategory.Updates -> "Installerad version ${currentVersionName(context)}"
        SettingsCategory.About -> "Introduktion, integritet och diagnostik"
    }

@Composable
private fun SettingsCategoryPage(
    title: String,
    dirty: Boolean,
    showSaveBar: Boolean,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("Tillbaka") }
            Text(title, style = MaterialTheme.typography.headlineSmall)
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            content()
            Spacer(Modifier.height(16.dp))
        }
        if (showSaveBar) {
            DividerLine()
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (dirty) {
                    TextButton(onClick = onReset) { Text("Återställ") }
                }
                Button(
                    onClick = onSave,
                    enabled = dirty,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (dirty) "Spara ändringar" else "Spara")
                }
            }
        }
    }
}

@Composable
private fun AppearanceSettings(draft: AppSettings, onDraft: (AppSettings) -> Unit) {
    Text("Tema", style = MaterialTheme.typography.titleMedium)
    Text(
        "Temat byts när du trycker på Spara ändringar.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(8.dp))
    OptionRow("Följ systemet", draft.themeMode == "system") {
        onDraft(draft.copy(themeMode = "system"))
    }
    OptionRow("Ljust läge", draft.themeMode == "light") {
        onDraft(draft.copy(themeMode = "light"))
    }
    OptionRow("Mörkt läge", draft.themeMode == "dark") {
        onDraft(draft.copy(themeMode = "dark"))
    }
}

@Composable
private fun SourcesSettings(draft: AppSettings, onDraft: (AppSettings) -> Unit) {
    Text(
        "Välj vilka museisamlingar som får användas. Alla valda samlingar används automatiskt – både för dagens verk och när du använder Slumpa eller Välj bland 9. Du behöver inte välja någon särskild huvudsamling.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    SectionTitle("Tillgängliga museisamlingar")
    ALL_SOURCES.forEach { source ->
        val enabled = source in draft.enabledSources
        CheckRow(
            label = sourceLabel(source),
            checked = enabled,
            onChange = { want ->
                val newSet = when {
                    want -> draft.enabledSources + source
                    draft.enabledSources.size > 1 -> draft.enabledSources - source
                    else -> draft.enabledSources
                }
                val fallback = if (draft.source in newSet) draft.source
                else ALL_SOURCES.firstOrNull { it in newSet } ?: SOURCE_CMA
                onDraft(draft.copy(enabledSources = newSet, source = fallback))
            }
        )
        Text(
            SOURCE_DESCRIPTIONS[source].orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp, bottom = 4.dp)
        )
    }
}

@Composable
private fun BackgroundSettings(draft: AppSettings, onDraft: (AppSettings) -> Unit) {
    Text(
        "Ändringarna gäller nästa gång bakgrunden byts eller uppdateras automatiskt.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    SectionTitle("Automatisk bakgrund")
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text("Byt bakgrund automatiskt", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Schemaläggs strax efter midnatt svensk tid. Android kan skjuta upp jobbet för att spara batteri; appen försöker igen och kontrollerar även vid start.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = draft.autoDaily,
            onCheckedChange = { onDraft(draft.copy(autoDaily = it)) }
        )
    }

    SectionTitle("Mål och format")
    Text("Sätt bakgrund på", style = MaterialTheme.typography.bodyMedium)
    OptionRow("Hem- och låsskärm", draft.target == "both") {
        onDraft(draft.copy(target = "both"))
    }
    OptionRow("Bara hemskärmen", draft.target == "home") {
        onDraft(draft.copy(target = "home"))
    }
    OptionRow("Bara låsskärmen", draft.target == "lock") {
        onDraft(draft.copy(target = "lock"))
    }

    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text("Bred bakgrund", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Gör bilden bredare än skärmen så att den kan scrolla när du sveper mellan sidor (beror på launchers).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = draft.wide,
            onCheckedChange = { onDraft(draft.copy(wide = it)) }
        )
    }

    Text(
        "Bildformat",
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 12.dp)
    )
    OptionRow("Mobilanpassat (porträtt och kvadratiskt)", draft.imageFormat == "mobile") {
        onDraft(draft.copy(imageFormat = "mobile"))
    }
    OptionRow("Balanserat (även måttligt liggande)", draft.imageFormat == "balanced") {
        onDraft(draft.copy(imageFormat = "balanced"))
    }
    OptionRow("Alla format (även mycket breda bilder)", draft.imageFormat == "all") {
        onDraft(draft.copy(imageFormat = "all"))
    }

    SectionTitle("Avancerat")
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text("Visa hela verket", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Av = fyll skärmen och beskär kanterna. På = visa hela bilden mot en suddig, mörk bakgrund.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = draft.fitMode == "fit",
            onCheckedChange = { onDraft(draft.copy(fitMode = if (it) "fit" else "fill")) }
        )
    }
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text("Mörk skugga överst/nederst", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Ger bättre kontrast för klocka och ikoner.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = draft.statusShade,
            onCheckedChange = { onDraft(draft.copy(statusShade = it)) }
        )
    }
    Text(
        "Beskärningsfokus (0 % = toppen, 100 % = botten)",
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 12.dp)
    )
    Slider(
        value = draft.cropFocusY,
        onValueChange = { onDraft(draft.copy(cropFocusY = it)) },
        valueRange = 0f..1f
    )
}

@Composable
private fun NotificationsSettings(
    draft: AppSettings,
    onDraft: (AppSettings) -> Unit,
    notificationPermissionGranted: Boolean,
    permissionDenied: Boolean,
    onPermissionDenied: (Boolean) -> Unit,
    onRequestNotificationPermission: ((Boolean) -> Unit) -> Unit
) {
    var showTimePicker by remember { mutableStateOf(false) }
    Text(
        "Den dagliga notisen är oberoende av automatisk bakgrundsändring. Tryck på notisen för att öppna dagens konstverk.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    SectionTitle("Daglig notis")
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text("Daglig notis om konstverket", style = MaterialTheme.typography.bodyLarge)
            Text(
                "En påminnelse med dagens verk vid vald tid.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = draft.notifyOnDaily,
            onCheckedChange = { want ->
                if (want) {
                    onRequestNotificationPermission { granted ->
                        onPermissionDenied(!granted)
                        if (granted) onDraft(draft.copy(notifyOnDaily = true))
                    }
                } else {
                    onPermissionDenied(false)
                    onDraft(draft.copy(notifyOnDaily = false))
                }
            }
        )
    }
    if (draft.notifyOnDaily) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Tid för notis", style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = { showTimePicker = true }) {
                Text(formatTimeMinutes(draft.notifyTimeMinutes))
            }
        }
        if (!notificationPermissionGranted) {
            Text(
                "Notisbehörighet saknas. Tillåt notiser för att kunna få dagliga notiser.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
            TextButton(onClick = {
                onRequestNotificationPermission { granted ->
                    onPermissionDenied(!granted)
                }
            }) {
                Text("Tillåt notiser")
            }
        }
    }
    if (permissionDenied) {
        Text(
            "Notisbehörighet nekades. Du kan försöka igen eller ge behörighet i Android-inställningarna.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }
    if (showTimePicker) {
        TimePickerDialog(
            initialMinutes = draft.notifyTimeMinutes,
            onDismiss = { showTimePicker = false },
            onSet = { minutes ->
                showTimePicker = false
                onDraft(draft.copy(notifyTimeMinutes = minutes))
            }
        )
    }
}

@Composable
private fun TasteSettings(draft: AppSettings, onDraft: (AppSettings) -> Unit) {
    Text(
        "Preferenserna påverkar urvalet mjukt – andra verk kan fortfarande väljas.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    SectionTitle("Föredragna motiv")
    listOf("portrait" to "Porträtt", "landscape" to "Landskap", "stilllife" to "Stilleben").forEach { (id, label) ->
        CheckRow(label, id in draft.preferredOrientations) { checked ->
            val next = if (checked) draft.preferredOrientations + id else draft.preferredOrientations - id
            onDraft(draft.copy(preferredOrientations = next))
        }
    }
    SectionTitle("Tidsperiod")
    listOf(
        "any" to "Ingen särskild",
        "before1800" to "Före 1800",
        "1800-1900" to "1800–1900",
        "after1900" to "Efter 1900"
    ).forEach { (id, label) ->
        OptionRow(label, draft.preferredEra == id) {
            onDraft(draft.copy(preferredEra = id))
        }
    }
    SectionTitle("Favoritkonstnärer")
    OutlinedTextField(
        value = draft.favoriteArtists,
        onValueChange = { onDraft(draft.copy(favoriteArtists = it)) },
        label = { Text("Kommaseparerat, valfritt") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun SpecialDaysSettings(
    draft: AppSettings,
    onDraft: (AppSettings) -> Unit,
    onAddPersonalDay: () -> Unit,
    onAddBirthday: () -> Unit
) {
    val personalDays = remember(draft.personalDaysJson) { parsePersonalDays(draft.personalDaysJson) }
    Text(
        "Dagar då ett särskilt tema eller verk väljs. Stäng av eller lägg till egna dagar. För födelsedag räcker det att ange datum.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    SectionTitle("Fördefinierade specialdagar")
    PREDEFINED_SPECIAL_DAYS.forEach { rule ->
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text(rule.label, style = MaterialTheme.typography.bodyLarge)
                Text(
                    when (rule.movable) {
                        "easter" -> "Rörlig dag (påskdagen)"
                        "midsummer" -> "Rörlig dag (midsommarafton)"
                        else -> String.format("%02d-%02d", rule.month, rule.day)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = rule.id !in draft.disabledSpecialDays,
                onCheckedChange = { enabled ->
                    val next = if (enabled) draft.disabledSpecialDays - rule.id
                    else draft.disabledSpecialDays + rule.id
                    onDraft(draft.copy(disabledSpecialDays = next))
                }
            )
        }
    }

    SectionTitle("Egna dagar")
    if (personalDays.isEmpty()) {
        Text(
            "Inga egna dagar än.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    personalDays.forEach { day ->
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text(day.label, style = MaterialTheme.typography.bodyLarge)
                val dateLabel = if (day.year != null) {
                    String.format("%04d-%02d-%02d", day.year, day.month, day.day)
                } else String.format("%02d-%02d", day.month, day.day)
                val preset = personalDayPresetId(day)?.let(::specialDayPreset)
                    ?.takeIf { day.query == null && day.accession == null }
                Text(
                    listOfNotNull(
                        dateLabel,
                        preset?.let { "tema: ${it.label.lowercase()}" },
                        day.query?.let { "sök: $it" },
                        day.accession?.let { "id: $it" }
                    ).filter(String::isNotBlank).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = {
                val next = personalDays.filter { it.id != day.id }
                onDraft(draft.copy(personalDaysJson = encodePersonalDays(next)))
            }) { Text("Ta bort") }
        }
    }
    OutlinedButton(
        onClick = onAddBirthday,
        modifier = Modifier.padding(top = 4.dp)
    ) {
        Text("Lägg till födelsedag")
    }
    Spacer(Modifier.height(8.dp))
    OutlinedButton(
        onClick = onAddPersonalDay
    ) {
        Text("Lägg till personlig dag")
    }
}

@Composable
private fun LinuxSettings(
    draft: AppSettings,
    onDraft: (AppSettings) -> Unit,
    onExportForLinux: (() -> Unit)?
) {
    val context = LocalContext.current
    val exportDir = remember { runCatching { linuxSyncDirectory(context)?.absolutePath }.getOrNull() }
    Text(
        "Spara aktuell bild och metadata i en mapp på telefonen som Linux-synkskriptet kan läsa via ADB eller en synkad mapp.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    SectionTitle("Dela dagens verk med Linux")
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text("Aktivera export", style = MaterialTheme.typography.bodyLarge)
            Text(
                "När det är på sparas verket automatiskt varje gång bakgrunden byts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = draft.linuxSyncEnabled,
            onCheckedChange = { onDraft(draft.copy(linuxSyncEnabled = it)) }
        )
    }
    if (draft.linuxSyncEnabled) {
        if (!exportDir.isNullOrBlank()) {
            Text(
                "Exportmapp: $exportDir",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                "Enhetens sökväg: /sdcard/Android/data/${context.packageName}/files/Pictures/Konstbakgrund",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    OutlinedButton(
        onClick = { onExportForLinux?.invoke() },
        enabled = onExportForLinux != null,
        modifier = Modifier.padding(top = 12.dp)
    ) {
        Text("Exportera aktuellt verk nu")
    }
    if (onExportForLinux == null) {
        Text(
            "Hämta eller välj ett konstverk först.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Text(
        "Kör linux/konstbakgrund-sync.py på datorn (se linux/README.md) för att sätta bilden som skrivbordsbakgrund. Aktivera och spara för automatisk export.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun DiagnosticsCard(settings: AppSettings, diagnostics: Diagnostics) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                "Senaste lyckade bakgrundsbyte: ${
                    if (diagnostics.lastSuccessDate.isNotBlank()) "${diagnostics.lastSuccessDate} (${formatDateTime(diagnostics.lastSuccessTime)})"
                    else "–"
                }",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "Senast automatiska datum: ${diagnostics.lastAutomaticDate.ifBlank { "–" }}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "Senaste notis: ${
                    if (diagnostics.lastNotificationDate.isNotBlank()) "${diagnostics.lastNotificationDate} (${formatDateTime(diagnostics.lastNotificationTime)})"
                    else "–"
                }",
                style = MaterialTheme.typography.bodySmall
            )
            if (settings.notifyOnDaily) {
                Text(
                    "Nästa planerade notis: ${
                        formatDateTime(nextNotificationTimeMillis(settings.notifyTimeMinutes))
                    } (kan fördröjas av Android)",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (diagnostics.lastError.isNotBlank()) {
                Text(
                    "Senaste fel (${formatDateTime(diagnostics.lastErrorTime)}): ${diagnostics.lastError}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Text(
                "Automatiska jobb schemaläggs via WorkManager och återställs efter omstart.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun AboutSettings(
    context: Context,
    settings: AppSettings,
    diagnostics: Diagnostics,
    onShowIntro: () -> Unit,
    onShowPrivacy: () -> Unit
) {
    Text(
        "Konstbakgrund ${currentVersionName(context)}",
        style = MaterialTheme.typography.titleMedium
    )
    Text(
        "Öppna museisamlingar, lokal historik och inga konton eller annonser.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(12.dp))
    OutlinedButton(onClick = onShowIntro, modifier = Modifier.fillMaxWidth()) {
        Text("Visa introduktionen igen")
    }
    Spacer(Modifier.height(4.dp))
    OutlinedButton(onClick = onShowPrivacy, modifier = Modifier.fillMaxWidth()) {
        Text("Integritetspolicy")
    }
    Text(
        "Bakgrundsinställningarna gäller nästa gång du byter bild. Befintliga inställningar och historik från tidigare versioner behålls.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp)
    )
    SectionTitle("Diagnostik")
    DiagnosticsCard(settings, diagnostics)
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    diagnostics: Diagnostics,
    notificationPermissionGranted: Boolean,
    onRequestNotificationPermission: ((Boolean) -> Unit) -> Unit,
    onChange: (AppSettings) -> Unit,
    onExportForLinux: (() -> Unit)?,
    onShowIntro: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var activeCategory by remember { mutableStateOf<SettingsCategory?>(null) }
    var draft by remember { mutableStateOf(settings) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var showPersonalDayDialog by remember { mutableStateOf(false) }
    var showBirthdayDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }

    val category = activeCategory
    val editable = category != null && category != SettingsCategory.Updates && category != SettingsCategory.About
    val dirty = editable && draft != settings

    fun openCategory(next: SettingsCategory) {
        draft = settings
        permissionDenied = false
        activeCategory = next
    }

    fun saveDraft() {
        val candidate = draft
        if (candidate.notifyOnDaily && !notificationPermissionGranted) {
            onRequestNotificationPermission { granted ->
                if (granted) {
                    permissionDenied = false
                    onChange(candidate)
                    activeCategory = null
                } else {
                    permissionDenied = true
                    draft = candidate.copy(notifyOnDaily = false)
                }
            }
        } else {
            onChange(candidate)
            activeCategory = null
        }
    }

    fun tryBack() {
        if (dirty) showDiscardDialog = true else activeCategory = null
    }

    BackHandler {
        when {
            showPrivacyPolicy -> showPrivacyPolicy = false
            showDiscardDialog -> showDiscardDialog = false
            activeCategory != null -> tryBack()
            else -> onBack()
        }
    }

    if (category == null) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("Tillbaka") }
                Text("Inställningar", style = MaterialTheme.typography.headlineSmall)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Välj en kategori. Ändringar sparas först när du trycker på Spara ändringar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            SettingsCategory.entries.forEach { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openCategory(item) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                categorySummary(item, settings, context),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "›",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(12.dp))
        }
    } else {
        SettingsCategoryPage(
            title = category.title,
            dirty = dirty,
            showSaveBar = editable,
            onBack = { tryBack() },
            onSave = { saveDraft() },
            onReset = {
                draft = settings
                permissionDenied = false
            }
        ) {
            when (category) {
                SettingsCategory.Appearance -> AppearanceSettings(draft) { draft = it }
                SettingsCategory.Sources -> SourcesSettings(draft) { draft = it }
                SettingsCategory.Background -> BackgroundSettings(draft) { draft = it }
                SettingsCategory.Notifications -> NotificationsSettings(
                    draft = draft,
                    onDraft = { draft = it },
                    notificationPermissionGranted = notificationPermissionGranted,
                    permissionDenied = permissionDenied,
                    onPermissionDenied = { permissionDenied = it },
                    onRequestNotificationPermission = onRequestNotificationPermission
                )
                SettingsCategory.Taste -> TasteSettings(draft) { draft = it }
                SettingsCategory.SpecialDays -> SpecialDaysSettings(
                    draft = draft,
                    onDraft = { draft = it },
                    onAddPersonalDay = { showPersonalDayDialog = true },
                    onAddBirthday = { showBirthdayDialog = true }
                )
                SettingsCategory.Linux -> LinuxSettings(
                    draft = draft,
                    onDraft = { draft = it },
                    onExportForLinux = onExportForLinux
                )
                SettingsCategory.Updates -> UpdateSection(context, showHeading = false)
                SettingsCategory.About -> AboutSettings(
                    context = context,
                    settings = settings,
                    diagnostics = diagnostics,
                    onShowIntro = onShowIntro,
                    onShowPrivacy = { showPrivacyPolicy = true }
                )
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Osparade ändringar") },
            text = { Text("Vill du spara ändringarna innan du lämnar kategorin?") },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        showDiscardDialog = false
                        draft = settings
                        permissionDenied = false
                        activeCategory = null
                    }) { Text("Släng") }
                    TextButton(onClick = {
                        showDiscardDialog = false
                        saveDraft()
                    }) { Text("Spara") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Fortsätt redigera") }
            }
        )
    }

    if (showPersonalDayDialog) {
        PersonalDayDialog(
            onDismiss = { showPersonalDayDialog = false },
            onSave = { day ->
                showPersonalDayDialog = false
                val next = parsePersonalDays(draft.personalDaysJson) + day
                draft = draft.copy(personalDaysJson = encodePersonalDays(next))
            }
        )
    }

    if (showBirthdayDialog) {
        PersonalDayDialog(
            birthdayMode = true,
            onDismiss = { showBirthdayDialog = false },
            onSave = { day ->
                showBirthdayDialog = false
                val next = parsePersonalDays(draft.personalDaysJson) + day
                draft = draft.copy(personalDaysJson = encodePersonalDays(next))
            }
        )
    }

    if (showPrivacyPolicy) {
        AlertDialog(
            onDismissRequest = { showPrivacyPolicy = false },
            title = { Text("Integritetspolicy") },
            text = {
                Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                    Text(PRIVACY_POLICY_TEXT, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyPolicy = false }) { Text("Stäng") }
            }
        )
    }
}
