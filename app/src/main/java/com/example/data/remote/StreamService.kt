package com.example.data.remote

import com.example.data.model.DirectStream
import com.example.data.model.DirectSubtitle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

class StreamService(
    private val catalogRepository: CatalogRepository,
    private val client: OkHttpClient = defaultStreamClient(),
) {

    private data class Addon(
        val host: String,
        val name: String,
        val ptBrFocused: Boolean = false,
    )

    private val addons = listOf(
        Addon("https://addon.thsolucoes.site", "CS Dublado", ptBrFocused = true),
        Addon("https://bscine.alwaysdata.net", "BsCine", ptBrFocused = true),
        Addon("https://magnetflix.flixbr.online", "MagnetFlix", ptBrFocused = true),
        Addon("https://fenixflix.fenixhub.online", "FenixFlix", ptBrFocused = true),
        Addon("https://pleiadesstream.duckdns.org/addon/pleiades", "Pleiades", ptBrFocused = true),
        Addon("https://froststream.cloutteam.com", "FrostStream", ptBrFocused = true),
        Addon("https://bestcine.dpdns.org", "BestCine", ptBrFocused = true),
    )

    suspend fun findDirectStreams(
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        deepDubbedSearch: Boolean = false,
        onPartial: (List<DirectStream>) -> Unit = {},
    ): Pair<List<DirectStream>, String?> = withContext(Dispatchers.IO) {
        if (tmdbId < 1) return@withContext emptyList<DirectStream>() to null

        val isSeries = type == "tv"
        val safeSeason = if (season >= 0) season else 1
        val safeEpisode = if (episode > 0) episode else 1
        val providerTimeout = if (deepDubbedSearch) DEEP_TIMEOUT_MS else TIMEOUT_MS
        val overallTimeout = if (deepDubbedSearch) DEEP_OVERALL_TIMEOUT_MS else OVERALL_TIMEOUT_MS

        val mutex = Mutex()
        val byUrl = LinkedHashMap<String, DirectStream>()
        val discoveredSubtitles = mutableListOf<DirectSubtitle>()

        suspend fun mergeSources(incoming: List<DirectStream>) {
            if (incoming.isEmpty()) return
            val snapshot = mutex.withLock {
                var changed = false
                for (s in incoming) {
                    if (!byUrl.containsKey(s.url)) {
                        byUrl[s.url] = s
                        changed = true
                    }
                }
                if (changed) {
                    val merged = attachSharedSubtitles(byUrl.values.toList(), discoveredSubtitles)
                    sortAndDeduplicate(merged)
                } else null
            }
            if (snapshot != null) {
                onPartial(snapshot)
            }
        }

        var resolvedImdbId: String? = null

        withTimeoutOrNull(overallTimeout) {
            coroutineScope {
                val imdbDeferred = async {
                    runCatching { catalogRepository.getImdbId(tmdbId, if (isSeries) "tv" else "movie") }
                        .getOrNull()
                }

                // 1. ZunderFlix PT-BR Dublado primeiro (alta prioridade em português)
                val zunderDubJob = async {
                    runCatching {
                        mergeSources(fetchZunderflix(tmdbId, isSeries, safeSeason, safeEpisode, "dub", providerTimeout))
                    }
                }

                // 2. ZunderFlix Legendado em paralelo (fallback imediato se não houver dublado)
                val zunderLegJob = async {
                    runCatching {
                        mergeSources(fetchZunderflix(tmdbId, isSeries, safeSeason, safeEpisode, "leg", providerTimeout))
                    }
                }

                // 3. Add-ons brasileiros por TMDb ID (direto e via worker fallback)
                val tmdbAddonJobs = addons.map { addon ->
                    async {
                        runCatching {
                            mergeSources(
                                queryAddon(addon, "tmdb:$tmdbId", isSeries, safeSeason, safeEpisode, providerTimeout)
                            )
                        }
                    }
                }

                // 4. Add-ons por IMDb ID + Kairou Extract (streams + legendas PT-BR)
                val imdbBasedJobs = async {
                    val imdbId = withTimeoutOrNull(3_000L) { imdbDeferred.await() }
                    resolvedImdbId = imdbId
                    val subJobs = mutableListOf<kotlinx.coroutines.Deferred<Unit>>()
                    if (!imdbId.isNullOrBlank()) {
                        addons.forEach { addon ->
                            subJobs += async {
                                runCatching {
                                    mergeSources(
                                        queryAddon(addon, imdbId, isSeries, safeSeason, safeEpisode, providerTimeout)
                                    )
                                }
                                Unit
                            }
                        }
                    }
                    subJobs += async {
                        runCatching {
                            val (kairouStreams, kairouSubs) = fetchKairouExtract(
                                tmdbId = tmdbId,
                                isSeries = isSeries,
                                season = safeSeason,
                                episode = safeEpisode,
                                imdbId = imdbId,
                            )
                            if (kairouSubs.isNotEmpty()) {
                                mutex.withLock {
                                    discoveredSubtitles.addAll(kairouSubs)
                                }
                            }
                            mergeSources(kairouStreams)
                        }
                        Unit
                    }
                    subJobs.awaitAll()
                }

                zunderDubJob.await()
                tmdbAddonJobs.awaitAll()
                zunderLegJob.await()
                imdbBasedJobs.await()
            }
        }

        val finalStreams = mutex.withLock {
            val merged = attachSharedSubtitles(byUrl.values.toList(), discoveredSubtitles)
            sortAndDeduplicate(merged)
        }
        finalStreams to resolvedImdbId
    }

    private fun attachSharedSubtitles(
        streams: List<DirectStream>,
        sharedSubs: List<DirectSubtitle>,
    ): List<DirectStream> {
        if (sharedSubs.isEmpty()) return streams
        return streams.map { stream ->
            if (stream.subtitles.isEmpty()) stream.copy(subtitles = sharedSubs) else stream
        }
    }

    private fun buildStreamPath(id: String, isSeries: Boolean, season: Int, episode: Int): String =
        if (isSeries) "/stream/series/$id:$season:$episode.json" else "/stream/movie/$id.json"

    private fun queryAddon(
        addon: Addon,
        id: String,
        isSeries: Boolean,
        season: Int,
        episode: Int,
        timeoutMs: Long,
    ): List<DirectStream> {
        val url = addon.host + buildStreamPath(id, isSeries, season, episode)
        val json = getProviderJson(url, referer = "${addon.host}/", timeoutMs = timeoutMs) ?: return emptyList()
        return parseAddonStreamsJson(addon.name, id, json)
    }

    internal fun parseAddonStreamsJson(
        addonName: String,
        id: String,
        json: JSONObject,
    ): List<DirectStream> {
        val arr = json.optJSONArray("streams") ?: return emptyList()

        val results = mutableListOf<DirectStream>()
        for (i in 0 until arr.length()) {
            val raw = arr.optJSONObject(i) ?: continue
            val behaviorHints = raw.optJSONObject("behaviorHints")
            if (raw.has("infoHash") || behaviorHints?.optBoolean("p2p", false) == true) continue
            val sourceUrl = raw.optString("url", "").trim()
            if (isRejected(sourceUrl)) continue

            val metadataParts = listOfNotNull(
                raw.optString("title", "").takeIf { it.isNotBlank() },
                raw.optString("description", "").takeIf { it.isNotBlank() },
                raw.optString("name", "").takeIf { it.isNotBlank() },
                raw.optString("language", "").takeIf { it.isNotBlank() },
                raw.optString("audio", "").takeIf { it.isNotBlank() },
                behaviorHints?.optString("filename", "")?.takeIf { it.isNotBlank() },
                behaviorHints?.optString("bingeGroup", "")?.takeIf { it.isNotBlank() },
            )
            val descriptionParts = listOfNotNull(
                raw.optString("title", "").takeIf { it.isNotBlank() },
                raw.optString("description", "").takeIf { it.isNotBlank() },
                raw.optString("name", "").takeIf { it.isNotBlank() },
            )
            val fullMeta = metadataParts.joinToString(" ").replace(Regex("\\s+"), " ").trim()
            val description = descriptionParts.joinToString(" ").replace(Regex("\\s+"), " ").trim()
            val (quality, rank) = parseQuality(fullMeta, sourceUrl)
            val isDash = isDashUrl(sourceUrl)
            val isHls = !isDash && isHlsUrl(sourceUrl)
            val isDubbed = looksDubbed("$fullMeta ${sourceUrl.substringBefore('?')}")

            // Only attach Referer for hosts known to require it (e.g. zunderflix, cnvods);
            // external CDNs like hubfenixflix.duckdns.org reject requests with HTTP 403 if Referer is sent.
            val referer = providerReferer(sourceUrl)
            val subtitles = parseSubtitles(raw.optJSONArray("subtitles"))
            val label = description.ifEmpty { addonName }.take(80)

            results += DirectStream(
                id = "$addonName-$id-$i-direct",
                provider = addonName,
                label = label,
                url = sourceUrl,
                isHls = isHls,
                quality = quality,
                qualityRank = rank,
                isDubbed = isDubbed,
                proxied = isKairouProxy(sourceUrl),
                referer = referer,
                subtitles = subtitles,
                isDash = isDash,
            )

            if (!isKairouProxy(sourceUrl)) {
                results += DirectStream(
                    id = "$addonName-$id-$i-worker",
                    provider = "$addonName · Relay",
                    label = label,
                    url = makeWorkerRelayUrl(sourceUrl, referer),
                    isHls = isHls,
                    quality = quality,
                    qualityRank = rank,
                    isDubbed = isDubbed,
                    proxied = true,
                    referer = null,
                    subtitles = subtitles,
                    isDash = isDash,
                )
            }
        }
        return results
    }

    private fun fetchZunderflix(
        tmdbId: Int,
        isSeries: Boolean,
        season: Int,
        episode: Int,
        audio: String,
        timeoutMs: Long,
    ): List<DirectStream> {
        val builder = "https://zunderflix.lat/api/media/sources".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("id", tmdbId.toString())
            ?.addQueryParameter("audio", audio) ?: return emptyList()
        if (isSeries) {
            builder.addQueryParameter("s", season.toString())
            builder.addQueryParameter("e", episode.toString())
        }
        val json = getProviderJson(
            url = builder.build().toString(),
            referer = "https://zunderflix.lat/",
            timeoutMs = timeoutMs,
        ) ?: return emptyList()
        return parseZunderflixJson(audio, json)
    }

    internal fun parseZunderflixJson(audio: String, json: JSONObject): List<DirectStream> {
        val arr = json.optJSONArray("sources") ?: return emptyList()

        val results = mutableListOf<DirectStream>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val path = item.optString("src", "").trim()
            if (path.isEmpty()) continue
            val rawUrl = if (path.startsWith("http")) path else "https://zunderflix.lat$path"
            if (isRejected(rawUrl)) continue

            val itemLabel = item.optString("label", "")
            val (parsedQ, rank) = parseQuality(itemLabel, rawUrl)
            val quality = if (Regex("\\d{3,4}p", RegexOption.IGNORE_CASE).containsMatchIn(itemLabel)) itemLabel else parsedQ
            val isDash = isDashUrl(rawUrl)
            val isHls = !isDash && (
                path.contains(".m3u8", ignoreCase = true) ||
                    item.optBoolean("nativeHls", false) ||
                    item.optBoolean("hls", false) ||
                    isHlsUrl(rawUrl)
                )
            val isDub = audio == "dub"
            val displayLabel = "${if (isDub) "Dublado PT-BR" else "Legendado"} · Opção ${i + 1}"
            val referer = providerReferer(rawUrl)

            results += DirectStream(
                id = "zunder-$audio-$i-direct",
                provider = "ZunderFlix",
                label = displayLabel,
                url = rawUrl,
                isHls = isHls,
                quality = quality,
                qualityRank = rank,
                isDubbed = isDub,
                proxied = isKairouProxy(rawUrl),
                referer = referer,
                isDash = isDash,
            )

            if (!isKairouProxy(rawUrl)) {
                results += DirectStream(
                    id = "zunder-$audio-$i-worker",
                    provider = "ZunderFlix · Worker",
                    label = displayLabel,
                    url = makeWorkerRelayUrl(rawUrl, referer),
                    isHls = isHls,
                    quality = quality,
                    qualityRank = rank,
                    isDubbed = isDub,
                    proxied = true,
                    referer = null,
                    isDash = isDash,
                )
            }
        }
        return results
    }

    private fun fetchKairouExtract(
        tmdbId: Int,
        isSeries: Boolean,
        season: Int,
        episode: Int,
        imdbId: String?,
    ): Pair<List<DirectStream>, List<DirectSubtitle>> {
        val builder = "$KAIRON/api/extract".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("type", if (isSeries) "series" else "movie")
            ?.addQueryParameter("season", season.toString())
            ?.addQueryParameter("episode", episode.toString())
            ?.addQueryParameter("tmdbId", tmdbId.toString())
            ?.addQueryParameter("_cb", "${System.currentTimeMillis()}") ?: return emptyList<DirectStream>() to emptyList()
        if (!imdbId.isNullOrBlank()) builder.addQueryParameter("imdbId", imdbId)

        val json = getJson(builder.build().toString(), timeoutMs = KAIRON_TIMEOUT_MS)
            ?: return emptyList<DirectStream>() to emptyList()

        return parseKairouJson(json)
    }

    internal fun parseKairouJson(json: JSONObject): Pair<List<DirectStream>, List<DirectSubtitle>> {
        val rootSubtitles = parseSubtitles(json.optJSONArray("subtitles"), baseOrigin = KAIRON)
        val arr = json.optJSONArray("sources")
            ?: json.optJSONArray("streams")
            ?: return emptyList<DirectStream>() to rootSubtitles

        val results = mutableListOf<DirectStream>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            if (item.has("infoHash")) continue
            val rawUrl = item.optString("url", "").trim()
                .ifBlank { item.optString("proxiedUrl", "").trim() }
            if (rawUrl.isEmpty()) continue
            val absoluteUrl = resolveKairouUrl(rawUrl) ?: continue
            if (isRejected(absoluteUrl)) continue

            val providerCode = item.optString("provider", "").trim()
            val serverLabel = item.optString("serverLabel", "").trim()
            val itemTitle = item.optString("title", "").trim()
            val providerName = item.optString("providerName", "").trim()
            val itemName = item.optString("name", "").trim()
            val resolution = item.optString("resolution", "").trim()
            val height = item.optInt("height", 0)
            val itemQuality = resolution
                .ifBlank { item.optString("quality", "").trim() }
                .ifBlank { if (height > 0) "${height}p" else "" }
            val kind = item.optString("kind", "").trim()
                .ifBlank { item.optString("type", "").trim() }
                .lowercase()
            val audioTracks = item.optJSONArray("audioTracks")

            val text = listOf(serverLabel, itemTitle, providerName, itemName, providerCode, itemQuality)
                .filter { it.isNotBlank() }
                .joinToString(" ")
            val parsed = parseQuality(text, absoluteUrl)
            val isDash = kind == "dash" || isDashUrl(absoluteUrl)
            val isHls = !isDash && (
                item.optBoolean("isHls", false) ||
                    kind == "hls" ||
                    isHlsUrl(absoluteUrl)
                )
            val isDub = looksDubbed(text) ||
                item.optBoolean("isDub", false) ||
                hasPortugueseAudioTrack(audioTracks)
            val cleanTitle = serverLabel
                .ifBlank { providerName }
                .ifBlank { itemName }
                .ifBlank { itemTitle }
                .ifBlank { "Kairou Alta Velocidade" }
                .replace(Regex("\\s*\\[[^\\]]*\\]\\s*$"), "")
            val displayProvider = if (providerCode.isNotBlank()) {
                "Kairou · ${providerCode.replaceFirstChar { it.uppercaseChar() }}"
            } else {
                "Kairou Worker"
            }
            val itemSubtitles = (parseSubtitles(item.optJSONArray("subtitles"), baseOrigin = KAIRON) + rootSubtitles)
                .distinctBy { it.url }
            val itemId = item.optString("id", "").trim().ifBlank { "kairou-$i" }
            val qualityStr = itemQuality.ifBlank { parsed.first }
            val rank = if (item.has("rank")) item.optInt("rank", parsed.second) else parsed.second
            val directReferer = providerReferer(absoluteUrl)
            val proxied = isKairouProxy(absoluteUrl)

            results += DirectStream(
                id = "$itemId-direct",
                provider = displayProvider,
                label = cleanTitle,
                url = absoluteUrl,
                isHls = isHls,
                quality = qualityStr,
                qualityRank = rank,
                isDubbed = isDub,
                proxied = proxied,
                referer = directReferer,
                subtitles = itemSubtitles,
                isDash = isDash,
            )

            if (!proxied) {
                results += DirectStream(
                    id = "$itemId-worker",
                    provider = "$displayProvider · Relay",
                    label = cleanTitle,
                    url = makeWorkerRelayUrl(absoluteUrl, directReferer),
                    isHls = isHls,
                    quality = qualityStr,
                    qualityRank = rank,
                    isDubbed = isDub,
                    proxied = true,
                    referer = null,
                    subtitles = itemSubtitles,
                    isDash = isDash,
                )
            }

            // Extract any explicit Portuguese track-level URLs bundled inside audioTracks
            if (audioTracks != null) {
                for (tIdx in 0 until audioTracks.length()) {
                    val track = audioTracks.optJSONObject(tIdx) ?: continue
                    val trackRawUrl = track.optString("url", "").trim()
                    if (trackRawUrl.isEmpty()) continue
                    val trackLang = track.optString("language", "").lowercase()
                    val trackLabel = track.optString("label", "").trim()
                    if (!trackLang.startsWith("pt") && !looksDubbed("$trackLang $trackLabel")) continue
                    val trackAbsUrl = resolveKairouUrl(trackRawUrl) ?: continue
                    if (trackAbsUrl == absoluteUrl || isRejected(trackAbsUrl)) continue
                    val trackIsDash = isDashUrl(trackAbsUrl)
                    val trackIsHls = !trackIsDash && isHlsUrl(trackAbsUrl)
                    results += DirectStream(
                        id = "$itemId-pttrack-$tIdx",
                        provider = displayProvider,
                        label = "$cleanTitle · ${trackLabel.ifBlank { "PT-BR" }}",
                        url = trackAbsUrl,
                        isHls = trackIsHls,
                        quality = qualityStr,
                        qualityRank = rank,
                        isDubbed = true,
                        proxied = isKairouProxy(trackAbsUrl),
                        referer = providerReferer(trackAbsUrl),
                        subtitles = itemSubtitles,
                        isDash = trackIsDash,
                    )
                }
            }
        }
        return results to rootSubtitles
    }

    private fun resolveKairouUrl(rawUrl: String): String? = when {
        rawUrl.startsWith("http://", ignoreCase = true) || rawUrl.startsWith("https://", ignoreCase = true) -> rawUrl
        else -> runCatching { URI(KAIRON).resolve(rawUrl).toString() }.getOrNull()
    }

    private fun hasPortugueseAudioTrack(arr: JSONArray?): Boolean {
        if (arr == null) return false
        for (i in 0 until arr.length()) {
            val track = arr.optJSONObject(i) ?: continue
            val lang = track.optString("language", "").lowercase()
            val label = track.optString("label", "").lowercase()
            if (lang.startsWith("pt") || looksDubbed("$lang $label")) return true
        }
        return false
    }

    private fun parseSubtitles(arr: JSONArray?, baseOrigin: String? = null): List<DirectSubtitle> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val rawUrl = obj.optString("url", "").trim()
                if (rawUrl.isEmpty()) continue
                val url = when {
                    rawUrl.startsWith("http") -> rawUrl
                    baseOrigin != null -> runCatching { URI(baseOrigin).resolve(rawUrl).toString() }.getOrNull() ?: continue
                    else -> continue
                }
                val lang = obj.optString("lang", "").ifBlank { obj.optString("language", "pt") }
                val label = obj.optString("label", "").ifBlank { lang.uppercase() }
                add(DirectSubtitle(id = obj.optString("id", "sub-$i"), url = url, language = lang, label = label))
            }
        }
    }

    private fun getProviderJson(
        url: String,
        referer: String? = null,
        timeoutMs: Long = TIMEOUT_MS,
    ): JSONObject? {
        val directTimeout = minOf(timeoutMs, 5_000L)
        getJson(url, timeoutMs = directTimeout, referer = referer)?.let { return it }
        return getJson(makeWorkerRelayUrl(url, referer), timeoutMs = timeoutMs)
    }

    private fun getJson(
        url: String,
        timeoutMs: Long = TIMEOUT_MS,
        referer: String? = null,
    ): JSONObject? {
        return try {
            val callClient = client.newBuilder()
                .connectTimeout(minOf(timeoutMs, 5_000L), TimeUnit.MILLISECONDS)
                .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .callTimeout(timeoutMs + 1_500L, TimeUnit.MILLISECONDS)
                .build()
            val builder = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
            if (!referer.isNullOrBlank()) {
                builder.header("Referer", referer)
            }
            callClient.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                JSONObject(body)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun makeWorkerRelayUrl(url: String, referer: String? = null): String {
        val builder = "$KAIRON/api/proxy".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("cf", "0")
            ?.addQueryParameter("url", url) ?: return url
        if (!referer.isNullOrBlank()) builder.addQueryParameter("referer", referer)
        return builder.build().toString()
    }

    private fun isHlsUrl(url: String): Boolean {
        val decoded = runCatching { URLDecoder.decode(url, "UTF-8") }.getOrDefault(url).lowercase()
        val pathOnly = decoded.substringBefore('?')
        return decoded.contains(".m3u8") ||
            pathOnly.contains("/hls/") ||
            decoded.contains("format=hls")
    }

    private fun isDashUrl(url: String): Boolean {
        val decoded = runCatching { URLDecoder.decode(url, "UTF-8") }.getOrDefault(url).lowercase()
        val pathOnly = decoded.substringBefore('?')
        return pathOnly.endsWith(".mpd") ||
            decoded.contains(".mpd?") ||
            decoded.contains("manifest.mpd") ||
            decoded.contains("format=dash")
    }

    private fun isKairouProxy(url: String): Boolean = runCatching {
        val uri = URI(url)
        val host = uri.host?.lowercase() ?: return@runCatching false
        (host == "www.kairou.space" || host == "kairou.space") &&
            uri.path?.startsWith("/api/proxy") == true
    }.getOrDefault(false)

    internal fun providerReferer(rawUrl: String): String? {
        val host = runCatching { URI(rawUrl).host?.lowercase() }.getOrNull() ?: return null
        return when {
            host.endsWith("zunderflix.lat") -> "https://zunderflix.lat/"
            host.endsWith("fenixflix.fenixhub.online") -> "https://fenixflix.fenixhub.online/"
            host.endsWith("cnvods.com") -> "https://cnvods.com/"
            host.endsWith("cloutteam.com") -> "https://froststream.cloutteam.com/"
            else -> null
        }
    }

    private fun isUsableUrl(raw: String): Boolean {
        val v = raw.trim()
        if (!Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(v)) return false
        if (Regex("manutencao\\.mp4|rickroll|honeypot", RegexOption.IGNORE_CASE).containsMatchIn(v)) return false
        return runCatching {
            val uri = URI(v)
            (uri.scheme == "http" || uri.scheme == "https") && uri.userInfo.isNullOrEmpty()
        }.getOrDefault(false)
    }

    internal fun isRejected(url: String): Boolean {
        if (!isUsableUrl(url)) return true
        val decoded = runCatching { URLDecoder.decode(url, "UTF-8") }.getOrDefault(url).lowercase()
        val pathOnly = decoded.substringBefore('?')
        return decoded.contains("manutencao.mp4") ||
            decoded.contains("rickroll") ||
            decoded.contains("honeypot") ||
            decoded.contains("youtube.com") ||
            decoded.contains("youtu.be") ||
            decoded.contains(".torrent") ||
            pathOnly.endsWith(".html") ||
            pathOnly.endsWith(".htm")
    }

    private fun isLowTrustUrl(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull() ?: return true
        return LOW_TRUST_HOSTS.any { domain -> host == domain || host.endsWith(".$domain") }
    }

    private fun parseQuality(text: String, url: String = ""): Pair<String, Int> {
        val haystack = "$text ${url.substringBefore('?')}".lowercase()
        return when {
            Regex("\\b(4k|uhd|2160p?|ultra\\s*hd)\\b").containsMatchIn(haystack) -> "4K" to 1
            Regex("\\b(1440p?|2k|qhd)\\b").containsMatchIn(haystack) -> "1440p" to 2
            Regex("\\b(1080p?|fhd|full\\s*hd)\\b").containsMatchIn(haystack) -> "1080p" to 3
            Regex("\\b(720p?|hd)\\b").containsMatchIn(haystack) -> "720p" to 4
            Regex("\\b(480p?|sd)\\b").containsMatchIn(haystack) -> "480p" to 5
            else -> "HD" to 6
        }
    }

    internal fun looksDubbed(text: String): Boolean {
        val v = text.lowercase()
        return v.contains("dublado") ||
            Regex("\\bdub\\b").containsMatchIn(v) ||
            Regex("\\bcs\\b").containsMatchIn(v) ||
            v.contains("pt-br") ||
            v.contains("ptbr") ||
            v.contains("pt_br") ||
            v.contains("português") ||
            v.contains("portugues") ||
            v.contains("portuguese") ||
            v.contains("brazilian") ||
            v.contains("nacional") ||
            v.contains("dual audio") ||
            v.contains("dual áudio") ||
            v.contains("🇧🇷")
    }

    private fun looksHevcOrHdr(stream: DirectStream): Boolean {
        val text = "${stream.label} ${stream.url.substringBefore('?')}".lowercase()
        return text.contains("hevc") ||
            text.contains("h265") ||
            text.contains("h.265") ||
            text.contains("x265") ||
            text.contains("10bit") ||
            text.contains("10-bit") ||
            text.contains("hdr") ||
            text.contains("dolby.vision") ||
            text.contains("dovi")
    }

    internal fun scoreStream(stream: DirectStream): Int {
        val dubbedBonus = if (stream.isDubbed) 1_600 else 0
        val directBonus = if (!stream.proxied) 1_400 else 0
        val formatScore = when {
            stream.isDash -> -900
            stream.isHls -> 200
            else -> 600
        }
        val mkvPenalty = if (stream.url.substringBefore('?').endsWith(".mkv", ignoreCase = true)) -300 else 0
        val qualityScore = when (stream.qualityRank) {
            3 -> 700 // 1080p: ideal mobile/emulator hardware compatibility
            4 -> 600 // 720p: fast & universal fallback
            6 -> 450 // HD (untagged)
            2 -> 350 // 1440p
            1 -> 200 // 4K: often exceeds mobile/emulator MediaCodec capabilities
            else -> 150
        }
        val hevcPenalty = if (looksHevcOrHdr(stream)) -1_800 else 0
        val lowTrust = if (isLowTrustUrl(stream.url)) -5_000 else 0
        return dubbedBonus + directBonus + formatScore + mkvPenalty + qualityScore + hevcPenalty + lowTrust
    }

    internal fun sortAndDeduplicate(streams: List<DirectStream>): List<DirectStream> {
        val unique = LinkedHashMap<String, DirectStream>()
        for (stream in streams) {
            val existing = unique[stream.url]
            if (existing == null || scoreStream(stream) > scoreStream(existing)) {
                unique[stream.url] = stream
            }
        }
        return unique.values.sortedByDescending { scoreStream(it) }
    }

    companion object {
        private const val KAIRON = "https://www.kairou.space"
        private const val TIMEOUT_MS = 8_000L
        private const val DEEP_TIMEOUT_MS = 12_000L
        private const val KAIRON_TIMEOUT_MS = 13_000L
        private const val OVERALL_TIMEOUT_MS = 15_000L
        private const val DEEP_OVERALL_TIMEOUT_MS = 20_000L
        private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
        private val LOW_TRUST_HOSTS = listOf("koyeb.app", "squareweb.app", "shardweb.app", "archive.org", "v-net.work")

        fun defaultStreamClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .callTimeout(TIMEOUT_MS + 2_000L, TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
