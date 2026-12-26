package com.example.konstbakgrund

import android.graphics.Bitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Random
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min

private const val GALLERY_CMA_API = "https://openaccess-api.clevelandart.org/api/artworks/"
private const val GALLERY_MET_SEARCH = "https://collectionapi.metmuseum.org/public/collection/v1.1/search"
private const val GALLERY_MET_OBJECT = "https://collectionapi.metmuseum.org/public/collection/v1/objects/"

private fun choiceFromInfo(info: ArtworkInfo, thumb: Bitmap, source: String, thumbW: Int, thumbH: Int): ArtworkChoice {
    val id = "${info.source}:${info.objectId}:${info.imageUrl}"
    return ArtworkChoice(
        id = id,
        title = info.title.ifBlank { "Utan titel" },
        artist = info.artist.ifBlank { "Okänd konstnär" },
        date = info.date,
        medium = info.medium,
        credit = info.credit,
        description = info.description,
        imageUrl = info.imageUrl,
        thumbnail = thumb,
        source = info.source.ifBlank { source },
        sourceLabel = info.sourceLabel.ifBlank { sourceLabel(info.source.ifBlank { source }) },
        objectId = info.objectId,
        pageUrl = info.pageUrl,
        license = info.license,
        attribution = info.attribution,
        imageWidth = if (info.imageWidth > 0) info.imageWidth else thumbW,
        imageHeight = if (info.imageHeight > 0) info.imageHeight else thumbH
    )
}

private fun cmaChoices(random: Random, policy: SelectionPolicy, limit: Int): List<ArtworkChoice> {
    val out = mutableListOf<ArtworkChoice>()
    if (limit <= 0) return out
    val headers = Http.headersFor(SOURCE_CMA)
    val filter = "cc0=1&has_image=1&type=Painting"
    val total = runCatching {
        JSONObject(Http.getString("$GALLERY_CMA_API?$filter&limit=1", headers))
            .optJSONObject("info")?.optInt("total", 0) ?: 0
    }.getOrDefault(0)
    if (total <= 0) return out
    val maxSkip = (total - 100).coerceAtLeast(0)
    val skip = if (maxSkip == 0) 0 else random.nextInt(maxSkip + 1)
    val items = runCatching {
        JSONObject(Http.getString("$GALLERY_CMA_API?$filter&limit=100&skip=$skip", headers))
            .optJSONArray("data")?.objects().orEmpty()
    }.getOrDefault(emptyList())
    for (item in items.shuffled(random)) {
        if (out.size >= limit) break
        if (!isUsableCma(item)) continue
        val info = cmaInfo(item)
        if (info.imageWidth > 0 && !aspectAllowedByFormat(info.imageWidth, info.imageHeight, policy.format)) continue
        val thumbUrl = item.optJSONObject("images")?.optJSONObject("web")?.str("url").orEmpty().ifBlank { info.imageUrl }
        val loaded = try {
            loadPreviewBitmap(thumbUrl, SOURCE_CMA, 400)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            continue
        }
        if (!aspectAllowedByFormat(loaded.originalWidth, loaded.originalHeight, policy.format)) {
            loaded.bitmap.recycle()
            continue
        }
        out += choiceFromInfo(info, loaded.bitmap, SOURCE_CMA, loaded.originalWidth, loaded.originalHeight)
    }
    return out
}

private fun metChoices(random: Random, policy: SelectionPolicy, limit: Int): List<ArtworkChoice> {
    val out = mutableListOf<ArtworkChoice>()
    if (limit <= 0) return out
    val terms = listOf("painting", "portrait", "landscape", "still life", "oil painting")
    val headers = Http.headersFor(SOURCE_MET)
    val seenIds = mutableSetOf<String>()
    for (termRaw in terms) {
        if (out.size >= limit) break
        val term = URLEncoder.encode(termRaw, "UTF-8")
        val baseUrl = "$GALLERY_MET_SEARCH?hasImages=true&isPublicDomain=true&q=$term"
        val total = runCatching {
            JSONObject(Http.getString("$baseUrl&limit=1&offset=0", headers)).optInt("total", 0)
        }.getOrDefault(0)
        if (total <= 0) continue
        val maxOffset = (total - 100).coerceAtLeast(0)
        val offset = if (maxOffset == 0) 0 else random.nextInt(maxOffset + 1)
        val ids = runCatching {
            JSONObject(Http.getString("$baseUrl&limit=100&offset=$offset", headers)).optJSONArray("objectIDs")
        }.getOrNull() ?: continue
        if (ids.length() == 0) continue
        val candidateCount = min(24, ids.length())
        val candidates = (0 until candidateCount).map { ids.optInt(random.nextInt(ids.length())) }.distinct()
        for (id in candidates) {
            if (out.size >= limit) break
            if (!seenIds.add(id.toString())) continue
            val item = try {
                JSONObject(Http.getString("$GALLERY_MET_OBJECT$id", headers))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                continue
            }
            val info = metInfo(item) ?: continue
            val thumbUrl = item.str("primaryImageSmall").ifBlank { info.imageUrl }
            val loaded = try {
                loadPreviewBitmap(thumbUrl, SOURCE_MET, 400)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                continue
            }
            if (!aspectAllowedByFormat(loaded.originalWidth, loaded.originalHeight, policy.format)) {
                loaded.bitmap.recycle()
                continue
            }
            out += choiceFromInfo(info, loaded.bitmap, SOURCE_MET, loaded.originalWidth, loaded.originalHeight)
        }
    }
    return out
}

private fun nmaChoices(random: Random, policy: SelectionPolicy, limit: Int): List<ArtworkChoice> {
    val out = mutableListOf<ArtworkChoice>()
    if (limit <= 0) return out
    val pool = runCatching { commonsCategoryTitles(400) }.getOrDefault(emptyList())
    if (pool.isEmpty()) return out
    val titles = pool.shuffled(random).take(20)
    val infos = runCatching { commonsImageInfos(titles, 3840) }.getOrDefault(emptyList())
    for (info in infos) {
        if (out.size >= limit) break
        if (!hasUsableResolution(info.imageWidth, info.imageHeight)) continue
        if (info.imageWidth > 0 && !aspectAllowedByFormat(info.imageWidth, info.imageHeight, policy.format)) continue
        val thumbUrl = commonsThumbUrlAtWidth(info.imageUrl, 500)
        val loaded = try {
            loadPreviewBitmap(thumbUrl, SOURCE_NMA, 400)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            continue
        }
        if (!aspectAllowedByFormat(loaded.originalWidth, loaded.originalHeight, policy.format)) {
            loaded.bitmap.recycle()
            continue
        }
        out += choiceFromInfo(info, loaded.bitmap, SOURCE_NMA, loaded.originalWidth, loaded.originalHeight)
    }
    return out
}

private fun choicesFromSource(source: String, random: Random, policy: SelectionPolicy, limit: Int): List<ArtworkChoice> =
    when (source) {
        SOURCE_MET -> metChoices(random, policy, limit)
        SOURCE_NMA -> nmaChoices(random, policy, limit)
        else -> cmaChoices(random, policy, limit)
    }

/** Hämtar upp till nio urval från aktiverade källor, filtrerade enligt bildformatsinställningen. */
suspend fun fetchArtworkChoices(settings: AppSettings): List<ArtworkChoice> =
    withContext(Dispatchers.IO) {
        val policy = SelectionPolicy.from(settings)
        val sources = settings.enabledSources.filter { it in ALL_SOURCES }.sorted().ifEmpty { listOf(SOURCE_CMA) }
        val random = Random(System.currentTimeMillis())
        val results = mutableListOf<ArtworkChoice>()
        val seen = mutableSetOf<String>()
        val perSource = (9 + sources.size - 1) / sources.size
        for (source in sources) {
            coroutineContext.ensureActive()
            val got = try {
                choicesFromSource(source, random, policy, perSource)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            for (choice in got) {
                if (results.size >= 9) break
                if (seen.add(choice.id)) results += choice
            }
        }
        // Fyll på från första källan om någon annan gav för få träffar.
        if (results.size < 9) {
            for (source in sources) {
                if (results.size >= 9) break
                val remaining = 9 - results.size
                val got = try {
                    choicesFromSource(source, random, policy, remaining + results.size)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptyList()
                }
                for (choice in got) {
                    if (results.size >= 9) break
                    if (seen.add(choice.id)) results += choice
                }
            }
        }
        results.shuffled(random)
    }

/** Laddar ner originalbilden till ett gallerival och skapar en högupplöst förhandsvisning. */
suspend fun loadArtworkChoice(choice: ArtworkChoice): Pair<SavedArt, Bitmap> =
    withContext(Dispatchers.IO) {
        val loaded = loadBitmap(choice.imageUrl, choice.source, 3200)
        val preview = withContext(Dispatchers.Default) { previewOf(loaded.bitmap, 1600) }
        val saved = SavedArt(
            title = choice.title.ifBlank { "Utan titel" },
            artist = choice.artist.ifBlank { "Okänd konstnär" },
            date = choice.date,
            medium = choice.medium,
            credit = choice.credit,
            description = choice.description.ifBlank { DEFAULT_DESCRIPTION },
            isDaily = false,
            preview = preview,
            source = choice.source,
            sourceLabel = choice.sourceLabel,
            objectId = choice.objectId,
            pageUrl = choice.pageUrl,
            imageUrl = choice.imageUrl,
            license = choice.license,
            attribution = choice.attribution,
            imageWidth = loaded.originalWidth,
            imageHeight = loaded.originalHeight,
            dateKey = ""
        )
        saved to loaded.bitmap
    }
