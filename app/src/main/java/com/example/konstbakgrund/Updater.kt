package com.example.konstbakgrund

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

private const val GITHUB_OWNER = "jko-ridder"
private const val GITHUB_REPO = "Konstbakgrund"
private const val RELEASES_API =
    "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases?per_page=10"
private const val RELEASES_PAGE = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"

internal fun splitVersion(version: String): Pair<List<Int>, String?> {
    val cleaned = version.trim()
        .removePrefix("v")
        .removePrefix("V")
        .substringBefore('+')
        .trim()
    val dash = cleaned.indexOf('-')
    val base = if (dash >= 0) cleaned.substring(0, dash) else cleaned
    val pre = if (dash >= 0) cleaned.substring(dash + 1).ifBlank { null } else null
    val nums = Regex("\\d+").findAll(base)
        .mapNotNull { it.value.toIntOrNull() }
        .toList()
        .ifEmpty { listOf(0) }
    return nums to pre
}

private fun compareNumericTokens(a: String, b: String): Int {
    val na = a.trimStart('0').ifEmpty { "0" }
    val nb = b.trimStart('0').ifEmpty { "0" }
    if (na.length != nb.length) return na.length.compareTo(nb.length)
    return na.compareTo(nb)
}

private fun comparePrerelease(a: String, b: String): Int {
    val tokensA = Regex("[A-Za-z]+|[0-9]+").findAll(a).map { it.value.lowercase() }.toList()
    val tokensB = Regex("[A-Za-z]+|[0-9]+").findAll(b).map { it.value.lowercase() }.toList()
    val length = maxOf(tokensA.size, tokensB.size)
    for (i in 0 until length) {
        val ta = tokensA.getOrNull(i) ?: return -1
        val tb = tokensB.getOrNull(i) ?: return 1
        val numA = ta.all { it.isDigit() }
        val numB = tb.all { it.isDigit() }
        val cmp = when {
            numA && numB -> compareNumericTokens(ta, tb)
            numA -> -1
            numB -> 1
            else -> ta.compareTo(tb)
        }
        if (cmp != 0) return cmp
    }
    return 0
}

internal fun compareVersions(a: String, b: String): Int {
    val (numsA, preA) = splitVersion(a)
    val (numsB, preB) = splitVersion(b)
    val length = maxOf(numsA.size, numsB.size)
    for (i in 0 until length) {
        val diff = numsA.getOrElse(i) { 0 }.compareTo(numsB.getOrElse(i) { 0 })
        if (diff != 0) return diff
    }
    if (preA == null && preB == null) return 0
    if (preA == null) return 1
    if (preB == null) return -1
    return comparePrerelease(preA, preB)
}

internal fun isNewerVersion(candidate: String, current: String): Boolean =
    compareVersions(candidate, current) > 0

fun currentVersionName(context: Context): String =
    runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull().orEmpty().ifBlank { "0.0.0" }

internal fun chooseApkDownloadUrl(tagName: String, assets: List<Pair<String, String>>): String? {
    data class Candidate(val score: Int, val index: Int, val url: String)

    val cleanTag = tagName.trim().removePrefix("v").removePrefix("V").lowercase()
    val candidates = assets.mapIndexedNotNull { index, (name, url) ->
        val lower = name.lowercase()
        if (url.isBlank() || !lower.endsWith(".apk")) return@mapIndexedNotNull null
        var score = 0
        if (lower.contains("konstbakgrund")) score += 20
        if (cleanTag.isNotBlank() && lower.contains(cleanTag)) score += 10
        if (lower.contains("release")) score += 4
        if (lower.contains("debug")) score -= 3
        Candidate(score, index, url)
    }
    return candidates.maxWithOrNull(
        compareBy<Candidate> { it.score }.thenBy { -it.index }
    )?.url
}

internal fun parseReleases(raw: String): List<ReleaseInfo> {
    val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
    return (0 until array.length()).mapNotNull { i ->
        val obj = array.optJSONObject(i) ?: return@mapNotNull null
        if (obj.optBoolean("draft")) return@mapNotNull null
        val tag = obj.str("tag_name").ifBlank { obj.str("name") }.trim()
        if (tag.isBlank()) return@mapNotNull null

        val assets = mutableListOf<Pair<String, String>>()
        val jsonAssets = obj.optJSONArray("assets")
        if (jsonAssets != null) {
            for (j in 0 until jsonAssets.length()) {
                val asset = jsonAssets.optJSONObject(j) ?: continue
                val state = asset.str("state")
                if (state.isNotBlank() && state != "uploaded") continue
                val name = asset.str("name")
                val url = asset.str("browser_download_url")
                if (name.isNotBlank() && url.isNotBlank()) assets += name to url
            }
        }
        ReleaseInfo(
            tagName = tag,
            name = obj.str("name").ifBlank { tag },
            notes = obj.str("body"),
            htmlUrl = obj.str("html_url").ifBlank { RELEASES_PAGE },
            apkUrl = chooseApkDownloadUrl(tag, assets),
            publishedAt = obj.str("published_at")
        )
    }
}

internal fun parseLatestRelease(raw: String): ReleaseInfo? =
    parseReleases(raw).maxWithOrNull { a, b ->
        val cmp = compareVersions(a.tagName, b.tagName)
        if (cmp != 0) cmp else a.publishedAt.compareTo(b.publishedAt)
    }

private fun releaseErrorMessage(e: HttpStatusException): String = when (e.statusCode) {
    404 -> "Hittade ingen publik release för GitHub-repot $GITHUB_OWNER/$GITHUB_REPO. " +
        "Repot måste vara publikt och ha en publicerad release med en APK-fil."
    403 -> "GitHub nekade åtkomst (HTTP 403). Försök igen lite senare."
    429 -> "För många förfrågningar till GitHub just nu. Försök igen om en liten stund."
    else -> "GitHub svarade HTTP ${e.statusCode}. Försök igen senare."
}

/** Hämtar senaste publicerade GitHub-releasen. Returnerar null om inga releaser finns. */
suspend fun fetchLatestRelease(): ReleaseInfo? = withContext(Dispatchers.IO) {
    val raw = try {
        Http.getString(
            RELEASES_API,
            mapOf(
                "Accept" to "application/vnd.github+json",
                "X-GitHub-Api-Version" to "2022-11-28"
            ),
            readTimeout = 20_000
        )
    } catch (e: HttpStatusException) {
        throw IllegalStateException(releaseErrorMessage(e), e)
    }
    parseLatestRelease(raw)
}

@Suppress("DEPRECATION")
private fun installedVersionCode(context: Context): Long =
    runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
        else info.versionCode.toLong()
    }.getOrDefault(0L)

private fun packageArchiveInfo(context: Context, apk: File): PackageInfo? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageArchiveInfo(
            apk.absolutePath,
            PackageManager.PackageInfoFlags.of(0)
        )
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageArchiveInfo(apk.absolutePath, 0)
    }

private fun validateDownloadedApk(context: Context, apk: File) {
    if (!apk.isFile || apk.length() < 512L) {
        throw IllegalStateException("Den nedladdade uppdateringsfilen är tom eller skadad.")
    }
    val info = packageArchiveInfo(context, apk)
        ?: throw IllegalStateException("Den nedladdade filen är inte en giltig APK.")
    if (info.packageName != context.packageName) {
        throw IllegalStateException("Uppdateringen tillhör en annan app (${info.packageName}).")
    }
    val apkVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        info.longVersionCode
    } else {
        @Suppress("DEPRECATION")
        info.versionCode.toLong()
    }
    val installed = installedVersionCode(context)
    if (installed > 0L && apkVersionCode <= installed) {
        throw IllegalStateException(
            "Den nedladdade APK-filen har inte en nyare versionskod än den installerade appen."
        )
    }
}

/** Laddar ner release-APK till appens cache och kontrollerar att den är en nyare version av appen. */
suspend fun downloadReleaseApk(
    context: Context,
    release: ReleaseInfo,
    onProgress: (bytes: Long) -> Unit = {}
): File = withContext(Dispatchers.IO) {
    val apkUrl = release.apkUrl ?: throw IllegalStateException("Releasen saknar APK-fil.")
    val dir = File(context.cacheDir, "updates").apply { mkdirs() }
    val output = File(dir, "update.apk")
    val tmp = File(dir, "update.apk.tmp")
    tmp.delete()
    try {
        Http.downloadToFile(
            url = apkUrl,
            output = tmp,
            headers = mapOf("Accept" to "application/octet-stream"),
            onProgress = onProgress
        )
        if (output.exists()) output.delete()
        if (!tmp.renameTo(output)) {
            tmp.copyTo(output, overwrite = true)
            tmp.delete()
        }
        validateDownloadedApk(context, output)
        output
    } catch (e: CancellationException) {
        tmp.delete()
        output.delete()
        throw e
    } catch (e: Exception) {
        tmp.delete()
        output.delete()
        throw e
    }
}

internal sealed interface InstallResult {
    data object Launched : InstallResult
    data object NeedsPermission : InstallResult
    data class Failed(val reason: String) : InstallResult
}

internal fun canInstallPackages(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

internal fun unknownSourcesSettingsIntent(context: Context): Intent =
    Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** Öppnar systemets installationsdialog eller anger att användaren först måste tillåta installation. */
internal fun installUpdateApk(context: Context, apk: File): InstallResult {
    if (!apk.isFile || apk.length() == 0L) {
        return InstallResult.Failed("APK-filen hittades inte. Ladda ner uppdateringen igen.")
    }
    if (!canInstallPackages(context)) return InstallResult.NeedsPermission
    return try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            clipData = ClipData.newRawUri("apk", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        InstallResult.Launched
    } catch (e: Exception) {
        InstallResult.Failed(e.message ?: e.javaClass.simpleName)
    }
}
