package com.example.konstbakgrund

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.text.Html
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Random
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min

private const val CMA_API = "https://openaccess-api.clevelandart.org/api/artworks/"
private const val MET_SEARCH_API = "https://collectionapi.metmuseum.org/public/collection/v1.1/search"
private const val MET_OBJECT_API = "https://collectionapi.metmuseum.org/public/collection/v1/objects/"
private const val COMMONS_API = "https://commons.wikimedia.org/w/api.php"
private const val NMA_CATEGORY = "Category:Paintings in the Nationalmuseum Stockholm"
internal const val DEFAULT_DESCRIPTION = "Ingen beskrivning finns för det här verket."

internal data class LoadedImage(val bitmap: Bitmap, val originalWidth: Int, val originalHeight: Int)

internal class HttpStatusException(
    val statusCode: Int,
    val requestUrl: String,
    val responseBody: String = ""
) : IllegalStateException(
    "HTTP $statusCode för $requestUrl" +
        if (responseBody.isNotBlank()) ": ${responseBody.take(300)}" else ""
)

internal object Http {
    fun headersFor(source: String, extra: Map<String, String> = emptyMap()): Map<String, String> {
        val headers = mutableMapOf(
            "User-Agent" to "KonstBakgrund/0.3 (Android; https://github.com/jko-ridder/Konstbakgrund)",
            "Accept" to "*/*"
        )
        headers.putAll(extra)
        return headers
    }

    private fun open(url: String, headers: Map<String, String>, connectTimeout: Int = 15_000, readTimeout: Int = 30_000): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = connectTimeout
        conn.readTimeout = readTimeout
        headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
        return conn
    }

    fun getString(url: String, headers: Map<String, String> = emptyMap(), readTimeout: Int = 30_000): String {
        val conn = open(url, headers, readTimeout = readTimeout)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw HttpStatusException(code, url, err)
            }
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    fun getBytes(url: String, headers: Map<String, String> = emptyMap(), maxBytes: Int = 30_000_000): ByteArray {
        val conn = open(url, headers, readTimeout = 60_000)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw HttpStatusException(code, url)
            }
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) throw IllegalStateException("Bilden är för stor")
                    out.write(buf, 0, n)
                }
                return out.toByteArray()
            }
        } finally {
            conn.disconnect()
        }
    }

    fun downloadToFile(
        url: String,
        output: java.io.File,
        headers: Map<String, String> = emptyMap(),
        maxBytes: Long = 250_000_000L,
        onProgress: (bytes: Long) -> Unit = {}
    ) {
        val conn = open(url, headers, connectTimeout = 20_000, readTimeout = 120_000)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw HttpStatusException(code, url)
            }
            conn.inputStream.use { input ->
                output.outputStream().use { out ->
                    val buf = ByteArray(32 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > maxBytes) throw IllegalStateException("Filen är för stor")
                        out.write(buf, 0, n)
                        onProgress(total)
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }
}

/** Laddar ner och dekoder en bild med sampling så att minnet hålls under kontroll. */
internal fun loadBitmap(url: String, source: String, maxSide: Int = 3200): LoadedImage {
    val bytes = Http.getBytes(url, Http.headersFor(source))
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val ow = bounds.outWidth
    val oh = bounds.outHeight
    if (ow <= 0 || oh <= 0) throw IllegalStateException("Kunde inte läsa bildmått för $url")

    var sample = 1
    val longest = max(ow, oh)
    // Håll neddekoderingen nära maxSide för att undvika onödigt hög minnesanvändning.
    while (longest / sample > maxSide * 1.25f) sample *= 2

    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    var bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        ?: throw IllegalStateException("Kunde inte läsa bilden från $url")
    val currentLongest = max(bmp.width, bmp.height)
    if (currentLongest > maxSide) {
        val scale = maxSide.toFloat() / currentLongest
        val scaled = Bitmap.createScaledBitmap(
            bmp,
            (bmp.width * scale).toInt().coerceAtLeast(1),
            (bmp.height * scale).toInt().coerceAtLeast(1),
            true
        )
        if (scaled !== bmp) bmp.recycle()
        bmp = scaled
    }
    return LoadedImage(bmp, ow, oh)
}

internal fun loadPreviewBitmap(url: String, source: String, maxSide: Int = 400): LoadedImage =
    loadBitmap(url, source, maxSide)

internal fun stripHtml(s: String): String =
    runCatching { Html.fromHtml(s, Html.FROM_HTML_MODE_COMPACT).toString() }.getOrDefault(s).trim()

internal fun JSONObject.str(key: String): String =
    if (isNull(key)) "" else optString(key, "").let { if (it == "null") "" else it }

internal fun JSONArray.objects(): List<JSONObject> =
    (0 until length()).mapNotNull { optJSONObject(it) }

internal fun JSONObject.printSize(): Pair<Int, Int> {
    val p = optJSONObject("images")?.optJSONObject("print")
    val w = p?.str("width")?.toIntOrNull() ?: 0
    val h = p?.str("height")?.toIntOrNull() ?: 0
    return w to h
}

internal fun JSONObject.printUrl(): String =
    optJSONObject("images")?.optJSONObject("print")?.str("url").orEmpty()

internal fun JSONObject.artistName(): String =
    optJSONArray("creators")?.optJSONObject(0)?.str("description").orEmpty()

internal fun JSONObject.infoText(): String =
    listOf("description", "fun_fact", "did_you_know")
        .map { stripHtml(str(it)) }
        .firstOrNull { it.isNotBlank() }.orEmpty()

internal fun JSONObject.aspect(): Float {
    val (w, h) = printSize()
    return if (h > 0) w.toFloat() / h else 0f
}

internal data class SelectionPolicy(
    val format: String,
    val preferredOrientations: Set<String>,
    val preferredEra: String,
    val favoriteArtists: List<String>
) {
    companion object {
        fun from(s: AppSettings) = SelectionPolicy(
            format = s.imageFormat,
            preferredOrientations = s.preferredOrientations,
            preferredEra = s.preferredEra,
            favoriteArtists = s.favoriteArtists.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        )
    }
}

internal fun aspectAllowedByFormat(w: Int, h: Int, format: String): Boolean {
    if (w <= 0 || h <= 0) return true
    val a = w.toFloat() / h
    if (a < 0.2f) return false
    return when (format) {
        "all" -> true
        "balanced" -> a <= 2.4f
        else -> a <= 1.40f // mobilanpassat: filtrerar bort breda liggande bilder som standard
    }
}

internal const val MIN_LONG_EDGE = 1800
internal const val MIN_SHORT_EDGE = 900

/** True om måtten är kända och tillräckligt stora, eller okända (kontrolleras efter nedladdning). */
internal fun hasUsableResolution(w: Int, h: Int): Boolean {
    if (w <= 0 || h <= 0) return true
    return max(w, h) >= MIN_LONG_EDGE && min(w, h) >= MIN_SHORT_EDGE
}

internal fun aspectPriority(w: Int, h: Int, format: String): Int {
    if (w <= 0 || h <= 0) return 10 // okända mått får neutral prioritet
    val a = w.toFloat() / h
    return when (format) {
        "mobile" -> when {
            a < 0.85f -> 40
            a <= 1.15f -> 30
            a <= 1.40f -> 20
            else -> 0
        }
        "balanced" -> when {
            a < 0.85f -> 28
            a <= 1.15f -> 26
            a <= 1.40f -> 18
            else -> 8
        }
        else -> 15
    }
}

private fun infoAspect(info: ArtworkInfo): Float =
    if (info.imageWidth > 0 && info.imageHeight > 0) info.imageWidth.toFloat() / info.imageHeight else 0f

private fun infoYear(info: ArtworkInfo): Int? =
    Regex("\\b(1[0-9]{3}|20[0-2][0-9])\\b").find(info.date)?.groupValues?.getOrNull(1)?.toIntOrNull()
        ?: Regex("\\b(1[0-9]{3}|20[0-2][0-9])\\b").find(info.title)?.groupValues?.getOrNull(1)?.toIntOrNull()

private fun isStillLifeText(info: ArtworkInfo): Boolean {
    val text = (info.title + " " + info.description + " " + info.medium).lowercase()
    return listOf("still life", "stilleben", "blomster", "frukt", "fruit", "flower", "blommor").any { it in text }
}

private fun metadataScore(info: ArtworkInfo, policy: SelectionPolicy): Int {
    var score = aspectPriority(info.imageWidth, info.imageHeight, policy.format)
    val a = infoAspect(info)
    if (a > 0f) {
        if ("portrait" in policy.preferredOrientations && a < 1.0f) score += 8
        if ("landscape" in policy.preferredOrientations && a >= 1.15f) score += 8
    }
    if ("stilllife" in policy.preferredOrientations && isStillLifeText(info)) score += 8
    val year = infoYear(info)
    if (year != null) {
        val eraMatch = when (policy.preferredEra) {
            "before1800" -> year < 1800
            "1800-1900" -> year in 1800..1900
            "after1900" -> year > 1900
            else -> false
        }
        if (eraMatch) score += 6
    }
    if (policy.favoriteArtists.isNotEmpty()) {
        val artist = info.artist.lowercase()
        if (policy.favoriteArtists.any { it.isNotEmpty() && it in artist }) score += 12
    }
    if (info.imageWidth > 0 && info.imageHeight > 0) {
        val longEdge = max(info.imageWidth, info.imageHeight)
        score += when {
            longEdge >= 3000 -> 8
            longEdge >= 2400 -> 5
            longEdge >= 1800 -> 2
            else -> 0
        }
    }
    if (info.artist.isNotBlank() && info.artist != "Okänd konstnär") score += 1
    if (info.description.isNotBlank()) score += 1
    return score
}

/** Väljer bland kandidater, med högst prioritet först och slump inom samma prioritetsnivå. */
internal fun pickBestInfo(
    candidates: List<ArtworkInfo>,
    rnd: Random,
    policy: SelectionPolicy,
    recentTitles: Set<String>,
    excludeRecent: Boolean
): ArtworkInfo? {
    val usable = candidates.filter { info ->
        info.imageUrl.isNotBlank() &&
            (!excludeRecent || info.title !in recentTitles) &&
            hasUsableResolution(info.imageWidth, info.imageHeight) &&
            (info.imageWidth <= 0 || info.imageHeight <= 0 ||
                aspectAllowedByFormat(info.imageWidth, info.imageHeight, policy.format))
    }
    if (usable.isEmpty()) return null
    val scored = usable.map { it to metadataScore(it, policy) }
    val best = scored.maxOf { it.second }
    val top = scored.filter { it.second >= best - 2 }.map { it.first }
    return top[rnd.nextInt(top.size)]
}

private fun fetchCuratedArtworkInfo(item: CuratedArtwork): ArtworkInfo? {
    return when (item.source) {
        SOURCE_CMA -> {
            val id = URLEncoder.encode(item.id, "UTF-8")
            val obj = JSONObject(
                Http.getString("$CMA_API$id", Http.headersFor(SOURCE_CMA))
            ).optJSONObject("data") ?: return null
            if (!isUsableCma(obj)) return null
            cmaInfo(obj)
        }
        SOURCE_MET -> {
            val obj = JSONObject(
                Http.getString("$MET_OBJECT_API${item.id}", Http.headersFor(SOURCE_MET))
            )
            if (!obj.optBoolean("isPublicDomain")) return null
            metInfo(obj)
        }
        else -> null
    }
}

internal fun sourceCandidatesForSpecial(
    special: ActiveSpecialDay,
    source: String,
    random: Random,
    policy: SelectionPolicy,
    recentTitles: Set<String>,
    daily: Boolean
): List<ArtworkInfo> {
    val out = mutableListOf<ArtworkInfo>()
    val birthdayMode = special.preset == "birthday"
    val curated = curatedArtworksFor(special).filter { it.source == source }
    if (curated.isNotEmpty()) {
        val start = random.nextInt(curated.size)
        for (offset in curated.indices) {
            val item = curated[(start + offset) % curated.size]
            val info = try {
                fetchCuratedArtworkInfo(item)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (info != null &&
                info.imageUrl.isNotBlank() &&
                hasUsableResolution(info.imageWidth, info.imageHeight) &&
                (info.imageWidth <= 0 || info.imageHeight <= 0 ||
                    aspectAllowedByFormat(info.imageWidth, info.imageHeight, policy.format))
            ) {
                return listOf(info)
            }
        }
        // Om det kuraterade verket inte kunde hämtas används sökningen nedan som reserv.
    }
    try {
        when (source) {
            SOURCE_MET -> {
                for (query in specialQueriesInOrder(special)) {
                    val info = fetchMetCandidate(
                        random,
                        policy,
                        recentTitles,
                        daily,
                        specialQuery = query,
                        birthdayMode = birthdayMode
                    )
                    if (info != null) {
                        out += info
                        break
                    }
                }
            }
            SOURCE_NMA -> {
                val info = fetchNmaCandidate(random, policy, recentTitles, daily, special)
                if (info != null) out += info
            }
            else -> {
                if (special.accession != null) {
                    val id = URLEncoder.encode(special.accession, "UTF-8")
                    val obj = JSONObject(Http.getString("$CMA_API$id", Http.headersFor(SOURCE_CMA))).optJSONObject("data")
                    if (obj != null && isUsableCma(obj)) out += cmaInfo(obj)
                } else {
                    for (query in specialQueriesInOrder(special)) {
                        val q = URLEncoder.encode(query, "UTF-8")
                        val data = JSONObject(
                            Http.getString(
                                "$CMA_API?cc0=1&has_image=1&type=Painting&q=$q&limit=40",
                                Http.headersFor(SOURCE_CMA)
                            )
                        ).optJSONArray("data")
                        val infos = data?.objects()?.filter(::isUsableCma)?.map(::cmaInfo)
                            ?.filter {
                                !birthdayMode || (isBirthdayFriendlyTitle(it.title) &&
                                    matchesBirthdayQueryTitle(it.title, query))
                            }
                            .orEmpty()
                        val picked = pickBestInfo(infos, random, policy, recentTitles, excludeRecent = false)
                        if (picked != null) {
                            out += picked
                            break
                        }
                    }
                }
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // Faller tillbaka på vanligt dagligt verk.
    }
    return out
}

internal fun isUsableCma(o: JSONObject): Boolean {
    val (w, h) = o.printSize()
    return o.str("share_license_status") == "CC0" &&
        o.printUrl().isNotBlank() &&
        hasUsableResolution(w, h) &&
        aspectAllowedByFormat(w, h, "all")
}

internal fun cmaInfo(o: JSONObject): ArtworkInfo {
    val (w, h) = o.printSize()
    val accession = o.str("accession_number")
    val page = o.str("url").ifBlank {
        if (accession.isNotBlank()) "https://www.clevelandart.org/art/$accession" else ""
    }
    val title = o.str("title").ifBlank { "Utan titel" }
    val artist = o.artistName().ifBlank { "Okänd konstnär" }
    return ArtworkInfo(
        title = title,
        artist = artist,
        date = o.str("creation_date"),
        medium = o.str("technique"),
        credit = o.str("creditline"),
        description = o.infoText(),
        imageUrl = o.printUrl(),
        source = SOURCE_CMA,
        sourceLabel = sourceLabel(SOURCE_CMA),
        objectId = accession.ifBlank { o.str("id") },
        pageUrl = page,
        license = "CC0 (Public Domain)",
        attribution = "Cleveland Museum of Art",
        imageWidth = w,
        imageHeight = h
    )
}

internal fun fetchCmaCandidate(
    random: Random,
    policy: SelectionPolicy,
    recentTitles: Set<String>,
    daily: Boolean
): ArtworkInfo? {
    val filter = "cc0=1&has_image=1&type=Painting"
    val headers = Http.headersFor(SOURCE_CMA)
    repeat(10) {
        val total = JSONObject(Http.getString("$CMA_API?$filter&limit=1", headers))
            .optJSONObject("info")?.optInt("total", 0) ?: 0
        if (total <= 0) return null
        val poolSize = if (daily) min(total, 1000) else total
        val maxSkip = (poolSize - 40).coerceAtLeast(0)
        val skip = if (maxSkip == 0) 0 else random.nextInt(maxSkip + 1)
        val records = JSONObject(Http.getString("$CMA_API?$filter&limit=40&skip=$skip", headers))
            .optJSONArray("data")?.objects().orEmpty()
        val infos = records.filter(::isUsableCma).map(::cmaInfo)
        val picked = pickBestInfo(infos, random, policy, recentTitles, excludeRecent = !daily)
        if (picked != null) return picked
    }
    return null
}

internal fun fetchMetCandidate(
    random: Random,
    policy: SelectionPolicy,
    recentTitles: Set<String>,
    daily: Boolean,
    specialQuery: String? = null,
    birthdayMode: Boolean = false
): ArtworkInfo? {
    val special = !specialQuery.isNullOrBlank()
    val queries = if (special) listOf(specialQuery!!)
    else listOf("painting", "portrait", "landscape", "still life", "art")
    val headers = Http.headersFor(SOURCE_MET)
    val seen = mutableSetOf<String>()
    repeat(10) {
        val term = URLEncoder.encode(queries[random.nextInt(queries.size)], "UTF-8")
        val baseUrl = "$MET_SEARCH_API?hasImages=true&isPublicDomain=true&q=$term" +
            if (special) "&medium=Paintings" else ""
        val countResponse = runCatching { JSONObject(Http.getString("$baseUrl&limit=1&offset=0", headers)) }.getOrNull() ?: return@repeat
        val total = countResponse.optInt("total", 0).coerceAtMost(10_000)
        if (total <= 0) return@repeat
        val maxOffset = (total - 100).coerceAtLeast(0)
        val offset = if (maxOffset == 0) 0 else random.nextInt(maxOffset + 1)
        val search = runCatching { JSONObject(Http.getString("$baseUrl&limit=100&offset=$offset", headers)) }.getOrNull() ?: return@repeat
        val ids = search.optJSONArray("objectIDs") ?: return@repeat
        if (ids.length() == 0) return@repeat
        repeat(10) {
            val id = ids.optInt(random.nextInt(ids.length()))
            if (!seen.add(id.toString())) return@repeat
            val item = try {
                JSONObject(Http.getString("$MET_OBJECT_API$id", headers))
            } catch (e: Exception) {
                null
            } ?: return@repeat
            if (birthdayMode) {
                val title = item.str("title")
                if (!isBirthdayFriendlyTitle(title) ||
                    !matchesBirthdayQueryTitle(title, specialQuery.orEmpty())
                ) return@repeat
            }
            val info = metInfo(item) ?: return@repeat
            if (info.title in recentTitles && !daily) return@repeat
            if (info.imageWidth > 0 && !aspectAllowedByFormat(info.imageWidth, info.imageHeight, policy.format)) return@repeat
            return info
        }
    }
    return null
}

internal fun metInfo(item: JSONObject): ArtworkInfo? {
    val id = item.str("objectID")
    val imageUrl = item.str("primaryImage")
    val title = item.str("title").ifBlank { "Utan titel" }
    if (imageUrl.isBlank() || !item.optBoolean("isPublicDomain")) return null
    val page = item.str("objectURL").ifBlank {
        if (id.isNotBlank()) "https://www.metmuseum.org/art/collection/search/$id" else ""
    }
    return ArtworkInfo(
        title = title,
        artist = item.str("artistDisplay").ifBlank { "Okänd konstnär" },
        date = item.str("objectDate"),
        medium = item.str("medium"),
        credit = item.str("creditLine"),
        description = "", // Met saknar ofta beskrivning; objectName är inte en beskrivning.
        imageUrl = imageUrl,
        source = SOURCE_MET,
        sourceLabel = sourceLabel(SOURCE_MET),
        objectId = id,
        pageUrl = page,
        license = "The Met Open Access (Public Domain)",
        attribution = "The Metropolitan Museum of Art"
    )
}

// Nationalmuseum hämtas via Wikimedia Commons kategori (publika bilder med licensmetadata).
// Museets egna API svarade HTTP 500 vid verifiering 2026-12 och Solr-sökningen saknar stabil licensinformation.
private fun commonsUrl(params: List<Pair<String, String>>): String =
    COMMONS_API + "?" + params.joinToString("&") { (k, v) ->
        URLEncoder.encode(k, "UTF-8") + "=" + URLEncoder.encode(v, "UTF-8")
    }

internal fun commonsCategoryTitles(limit: Int = 400): List<String> {
    val out = mutableListOf<String>()
    var continuation: String? = null
    while (out.size < limit) {
        val params = mutableListOf(
            "action" to "query",
            "format" to "json",
            "list" to "categorymembers",
            "cmtitle" to NMA_CATEGORY,
            "cmtype" to "file",
            "cmlimit" to min(500, limit - out.size).toString()
        )
        if (continuation != null) params += "cmcontinue" to continuation
        val root = JSONObject(Http.getString(commonsUrl(params), Http.headersFor(SOURCE_NMA)))
        val members = root.optJSONObject("query")?.optJSONArray("categorymembers")
            ?: break
        for (i in 0 until members.length()) {
            val title = members.optJSONObject(i)?.optString("title").orEmpty()
            if (title.startsWith("File:")) out += title
        }
        continuation = root.optJSONObject("continue")?.optString("cmcontinue")?.takeIf { it.isNotBlank() }
        if (continuation == null) break
    }
    return out.distinct()
}

internal fun commonsSearchTitles(search: String, limit: Int = 30): List<String> {
    val params = listOf(
        "action" to "query",
        "format" to "json",
        "list" to "search",
        "srnamespace" to "6",
        "srsearch" to search,
        "srlimit" to limit.toString()
    )
    val root = JSONObject(Http.getString(commonsUrl(params), Http.headersFor(SOURCE_NMA)))
    val hits = root.optJSONObject("query")?.optJSONArray("search") ?: return emptyList()
    return (0 until hits.length()).mapNotNull { i ->
        hits.optJSONObject(i)?.optString("title")?.takeIf { it.startsWith("File:") }
    }
}

private fun commonsMeta(meta: JSONObject?, key: String): String =
    stripHtml(meta?.optJSONObject(key)?.str("value").orEmpty())

/** Byter ut bredden i en Wikimedia-thumbnail-URL (t.ex. 1920px -> 3840px). */
internal fun commonsThumbUrlAtWidth(url: String, width: Int): String {
    if (url.isBlank() || width <= 0) return url
    val q = url.indexOf('?')
    val path = if (q >= 0) url.substring(0, q) else url
    val query = if (q >= 0) url.substring(q) else ""
    val regex = Regex("([-/])\\d+px-")
    val match = regex.find(path) ?: return url
    return path.substring(0, match.range.first) +
        match.groupValues[1] + "${width}px-" +
        path.substring(match.range.last + 1) + query
}

internal fun nmaInfoFromCommonsPage(page: JSONObject, thumbWidth: Int = 3840): ArtworkInfo? {
    val imageInfo = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: return null
    val rawTitle = page.str("title").removePrefix("File:")
    val rawImageUrl = imageInfo.str("thumburl").ifBlank { imageInfo.str("url") }
    if (rawImageUrl.isBlank()) return null
    // Wikimedia kan returnera en mindre standardstorlek i thumburl även när större efterfrågats.
    val imageUrl = commonsThumbUrlAtWidth(rawImageUrl, thumbWidth)
    val meta = imageInfo.optJSONObject("extmetadata")
    val artist = commonsMeta(meta, "Artist").ifBlank { "Okänd konstnär" }
    val cleanedRaw = rawTitle.substringBeforeLast(".")
    val title = when {
        " - Nationalmuseum - " in cleanedRaw -> cleanedRaw.substringBefore(" - Nationalmuseum - ")
        cleanedRaw.endsWith(" - Nationalmuseum") ->
            cleanedRaw.removeSuffix(" - Nationalmuseum").substringBeforeLast(" - NM ")
        else -> cleanedRaw
    }.trim().ifBlank { "Utan titel" }
    var date = commonsMeta(meta, "DateTimeOriginal")
    if (date.equals("Unknown date", ignoreCase = true)) date = ""
    val medium = commonsMeta(meta, "Medium")
    val license = commonsMeta(meta, "LicenseShortName").ifBlank { "Public domain (Wikimedia Commons)" }
    val accession = Regex("Nationalmuseum\\s*-\\s*(\\d+)").find(rawTitle)?.groupValues?.getOrNull(1)
        ?: Regex("\\bNM\\s*(\\d+)").find(rawTitle)?.groupValues?.getOrNull(1)
        ?: page.optString("pageid")
    val pageUrl = page.str("canonicalurl").ifBlank {
        "https://commons.wikimedia.org/wiki/File:" +
            URLEncoder.encode(rawTitle, "UTF-8").replace("+", "_")
    }
    val width = imageInfo.optInt("width", imageInfo.optInt("thumbwidth", 0))
    val height = imageInfo.optInt("height", imageInfo.optInt("thumbheight", 0))
    return ArtworkInfo(
        title = title,
        artist = artist,
        date = date,
        medium = medium,
        credit = "Nationalmuseum, Stockholm (via Wikimedia Commons)",
        description = commonsMeta(meta, "ImageDescription"),
        imageUrl = imageUrl,
        source = SOURCE_NMA,
        sourceLabel = sourceLabel(SOURCE_NMA),
        objectId = accession,
        pageUrl = pageUrl,
        license = "$license (Wikimedia Commons)",
        attribution = "Nationalmuseum, Stockholm / Wikimedia Commons",
        imageWidth = width,
        imageHeight = height
    )
}

internal fun commonsImageInfos(titles: List<String>, thumbWidth: Int = 3840): List<ArtworkInfo> {
    val out = mutableListOf<ArtworkInfo>()
    for (chunk in titles.distinct().chunked(8)) {
        if (chunk.isEmpty()) continue
        val params = listOf(
            "action" to "query",
            "format" to "json",
            "prop" to "imageinfo|info",
            "inprop" to "url",
            "iiprop" to "url|size|extmetadata",
            "iiurlwidth" to thumbWidth.toString(),
            "titles" to chunk.joinToString("|")
        )
        val root = try {
            JSONObject(Http.getString(commonsUrl(params), Http.headersFor(SOURCE_NMA)))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            continue
        }
        val pages = root.optJSONObject("query")?.optJSONObject("pages") ?: continue
        val keys = pages.keys()
        while (keys.hasNext()) {
            val page = pages.optJSONObject(keys.next()) ?: continue
            nmaInfoFromCommonsPage(page, thumbWidth)?.let { out += it }
        }
    }
    return out
}

internal fun fetchNmaCandidate(
    random: Random,
    policy: SelectionPolicy,
    recentTitles: Set<String>,
    daily: Boolean,
    special: ActiveSpecialDay? = null
): ArtworkInfo? {
    val thumbWidth = 3840
    if (special != null) {
        if (special.accession != null) {
            val titles = runCatching {
                commonsSearchTitles("intitle:\"${special.accession}\" Nationalmuseum", 12)
            }.getOrDefault(emptyList())
            if (titles.isNotEmpty()) {
                val infos = runCatching { commonsImageInfos(titles.shuffled(random), thumbWidth) }
                    .getOrDefault(emptyList())
                pickBestInfo(infos, random, policy, recentTitles, excludeRecent = false)?.let { return it }
            }
        }
        for (query in specialQueriesInOrder(special)) {
            val titles = runCatching {
                commonsSearchTitles("incategory:\"${NMA_CATEGORY.removePrefix("Category:")}\" $query", 40)
            }.getOrDefault(emptyList())
                .let { if (special.preset == "birthday") it.filter(::isBirthdayFriendlyTitle) else it }
            if (titles.isEmpty()) continue
            val infos = runCatching { commonsImageInfos(titles.shuffled(random), thumbWidth) }
                .getOrDefault(emptyList())
            pickBestInfo(infos, random, policy, recentTitles, excludeRecent = false)?.let { return it }
        }
        // Låt dagens vanliga urval ta över om specialdagen inte gav någon träff.
        return null
    }
    val pool = runCatching { commonsCategoryTitles(400) }.getOrDefault(emptyList())
    if (pool.isEmpty()) return null
    // Dagliga val använder samma seed och därmed samma kandidatordning.
    val ordered = pool.shuffled(random)
    for (chunk in ordered.chunked(10).take(8)) {
        val infos = runCatching { commonsImageInfos(chunk, thumbWidth) }.getOrDefault(emptyList())
        val picked = pickBestInfo(infos, random, policy, recentTitles, excludeRecent = !daily)
        if (picked != null) return picked
    }
    return null
}

internal fun chooseSourceForDate(enabled: Set<String>, dateKey: String): String {
    val sources = enabled.filter { it in ALL_SOURCES }.sorted().ifEmpty { listOf(SOURCE_CMA) }
    if (sources.size == 1) return sources.first()
    val seed = dateKey.replace("-", "").toLongOrNull() ?: dateKey.hashCode().toLong()
    val idx = ((seed xor (seed ushr 17)) and 0x7fffffff).toInt() % sources.size
    return sources[idx]
}

/** Samma seed för bakgrund och notis så att dagens val blir identiskt i båda flödena. */
internal fun dailySelectionSeed(dateKey: String, source: String): Long {
    val num = dateKey.replace("-", "").toLongOrNull() ?: 0L
    return num * 1000 + source.hashCode()
}

/**
 * Dagens primärkälla först, därefter övriga aktiverade källor som reserv om
 * nätverket eller källan skulle fallera. Ordningen är deterministisk per datum.
 */
internal fun dailySourceOrder(enabled: Set<String>, dateKey: String): List<String> {
    val sources = enabled.filter { it in ALL_SOURCES }.sorted().ifEmpty { listOf(SOURCE_CMA) }
    val chosen = chooseSourceForDate(sources.toSet(), dateKey)
    return listOf(chosen) + sources.filter { it != chosen }
}

private fun findCandidate(
    source: String,
    daily: Boolean,
    dateKey: String,
    random: Random,
    policy: SelectionPolicy,
    recentTitles: Set<String>,
    settings: AppSettings,
    allowSpecial: Boolean
): ArtworkInfo? {
    if (daily && allowSpecial) {
        val special = activeSpecialDay(dateKey, settings)
        if (special != null) {
            val order = listOf(source) + settings.enabledSources.filter { it != source }.sorted()
            for (s in order) {
                sourceCandidatesForSpecial(special, s, random, policy, recentTitles, daily).firstOrNull()?.let { return it }
            }
        }
    }
    return when (source) {
        SOURCE_MET -> fetchMetCandidate(random, policy, recentTitles, daily)
        SOURCE_NMA -> fetchNmaCandidate(random, policy, recentTitles, daily)
        else -> fetchCmaCandidate(random, policy, recentTitles, daily)
    }
}

private fun checkImageUsable(loaded: LoadedImage, policy: SelectionPolicy): Boolean {
    val w = loaded.originalWidth
    val h = loaded.originalHeight
    if (!aspectAllowedByFormat(w, h, policy.format)) return false
    return hasUsableResolution(w, h)
}

private fun infoToArtwork(info: ArtworkInfo, loaded: LoadedImage): Artwork = Artwork(
    title = info.title.ifBlank { "Utan titel" },
    artist = info.artist.ifBlank { "Okänd konstnär" },
    date = info.date,
    medium = info.medium,
    credit = info.credit,
    description = info.description.ifBlank { DEFAULT_DESCRIPTION },
    image = loaded.bitmap,
    source = info.source,
    sourceLabel = info.sourceLabel.ifBlank { sourceLabel(info.source) },
    objectId = info.objectId,
    pageUrl = info.pageUrl,
    imageUrl = info.imageUrl,
    license = info.license,
    attribution = info.attribution,
    imageWidth = loaded.originalWidth,
    imageHeight = loaded.originalHeight
)

fun artworkInfoFromJson(json: JSONObject): ArtworkInfo? = runCatching {
    ArtworkInfo(
        title = json.str("title").ifBlank { "Utan titel" },
        artist = json.str("artist").ifBlank { "Okänd konstnär" },
        date = json.str("date"),
        medium = json.str("medium"),
        credit = json.str("credit"),
        description = json.str("description"),
        imageUrl = json.str("imageUrl"),
        source = json.str("source").ifBlank { SOURCE_CMA },
        sourceLabel = json.str("sourceLabel"),
        objectId = json.str("objectId"),
        pageUrl = json.str("pageUrl"),
        license = json.str("license"),
        attribution = json.str("attribution"),
        imageWidth = json.optInt("imageWidth", 0),
        imageHeight = json.optInt("imageHeight", 0)
    ).takeIf { it.imageUrl.isNotBlank() }
}.getOrNull()

fun artworkInfoToJson(info: ArtworkInfo): JSONObject = JSONObject().apply {
    put("title", info.title)
    put("artist", info.artist)
    put("date", info.date)
    put("medium", info.medium)
    put("credit", info.credit)
    put("description", info.description)
    put("imageUrl", info.imageUrl)
    put("source", info.source)
    put("sourceLabel", info.sourceLabel)
    put("objectId", info.objectId)
    put("pageUrl", info.pageUrl)
    put("license", info.license)
    put("attribution", info.attribution)
    put("imageWidth", info.imageWidth)
    put("imageHeight", info.imageHeight)
}

/**
 * Hämtar dagens/slumpat verk. Dagliga val är deterministiska per datum och källa.
 * Bilden dekodas med sampling (maxSide) och valideras mot bildformatsinställningen.
 */
suspend fun fetchArtwork(
    daily: Boolean,
    source: String = "",
    recentTitles: Set<String> = emptySet(),
    settings: AppSettings = AppSettings(),
    dateKey: String = stockholmDateKey(),
    maxSide: Int = 3200
): Artwork = withContext(Dispatchers.IO) {
    val policy = SelectionPolicy.from(settings)
    val enabled = settings.enabledSources.filter { it in ALL_SOURCES }.toSet()
        .ifEmpty { setOf(SOURCE_CMA) }
    val candidateSources = if (daily) {
        if (source.isNotBlank()) listOf(source) else dailySourceOrder(enabled, dateKey)
    } else {
        val chosen = source.ifBlank {
            enabled.sorted().let { it[Random(System.nanoTime()).nextInt(it.size)] }
        }
        listOf(chosen)
    }
    val hasSpecialDay = daily && activeSpecialDay(dateKey, settings) != null
    var lastError: Exception? = null
    for (candidateSource in candidateSources) {
        val random = if (daily) Random(dailySelectionSeed(dateKey, candidateSource))
        else Random(System.nanoTime())
        repeat(10) { attempt ->
            coroutineContext.ensureActive()
            val info = try {
                findCandidate(
                    source = candidateSource,
                    daily = daily,
                    dateKey = dateKey,
                    random = random,
                    policy = policy,
                    recentTitles = recentTitles,
                    settings = settings,
                    // Försök flera gånger med dagens tema innan vi faller tillbaka på vanligt verk.
                    allowSpecial = hasSpecialDay && attempt < 8
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                null
            } ?: return@repeat
            if (info.imageWidth > 0 && info.imageHeight > 0 &&
                !aspectAllowedByFormat(info.imageWidth, info.imageHeight, policy.format)
            ) return@repeat
            val actualSource = info.source.ifBlank { candidateSource }
            try {
                val loaded = loadBitmap(info.imageUrl, actualSource, maxSide)
                if (!checkImageUsable(loaded, policy)) {
                    loaded.bitmap.recycle()
                    return@repeat
                }
                return@withContext infoToArtwork(info, loaded)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
    }
    throw lastError ?: IllegalStateException(
        "Hittade inget lämpligt konstverk från ${sourceLabel(candidateSources.first())}."
    )
}

/** Hämtar bara metadata (ingen bild) för t.ex. notiser. */
suspend fun fetchArtworkInfo(
    daily: Boolean,
    settings: AppSettings = AppSettings(),
    dateKey: String = stockholmDateKey(),
    recentTitles: Set<String> = emptySet()
): ArtworkInfo = withContext(Dispatchers.IO) {
    val policy = SelectionPolicy.from(settings)
    val enabled = settings.enabledSources.filter { it in ALL_SOURCES }.toSet()
        .ifEmpty { setOf(SOURCE_CMA) }
    val candidateSources = if (daily) {
        dailySourceOrder(enabled, dateKey)
    } else {
        listOf(enabled.sorted().let { it[Random(System.nanoTime()).nextInt(it.size)] })
    }
    val hasSpecialDay = daily && activeSpecialDay(dateKey, settings) != null
    for (candidateSource in candidateSources) {
        val random = if (daily) Random(dailySelectionSeed(dateKey, candidateSource))
        else Random(System.nanoTime())
        repeat(10) { attempt ->
            coroutineContext.ensureActive()
            try {
                findCandidate(
                    source = candidateSource,
                    daily = daily,
                    dateKey = dateKey,
                    random = random,
                    policy = policy,
                    recentTitles = recentTitles,
                    settings = settings,
                    allowSpecial = hasSpecialDay && attempt < 8
                )?.let { return@withContext it }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }
    throw IllegalStateException("Kunde inte hämta konstverksinformation.")
}

/** Försöker ladda om originalbilden till ett sparat verk (för historik/favoriter). */
internal suspend fun loadOriginalForSaved(saved: SavedArt, maxSide: Int = 3200): LoadedImage? =
    withContext(Dispatchers.IO) {
        if (saved.imageUrl.isBlank()) return@withContext null
        try {
            // Äldre sparade Nationalmuseum-verk kan ha en mindre standardthumbnail; försök med hög upplösning.
            val url = if (saved.source == SOURCE_NMA) commonsThumbUrlAtWidth(saved.imageUrl, 3840) else saved.imageUrl
            loadBitmap(url, saved.source.ifBlank { SOURCE_CMA }, maxSide)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
