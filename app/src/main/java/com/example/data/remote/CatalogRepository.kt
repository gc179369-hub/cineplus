package com.example.data.remote

import com.example.data.model.Episode
import com.example.data.model.Genre
import com.example.data.model.MediaDetails
import com.example.data.model.MediaItem
import com.example.data.model.Season
import com.example.data.model.SortOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class CatalogRepository(
    private val client: OkHttpClient = defaultHttpClient(),
) {

    suspend fun getTrending(page: Int = 1): List<MediaItem> = withContext(Dispatchers.IO) {
        val url = tmdbUrl("/trending/all/week", mapOf("page" to page.toString()))
        val json = getJson(url) ?: return@withContext emptyList()
        parseMediaArray(json.optJSONArray("results"))
            .filter { it.mediaType == "movie" || it.mediaType == "tv" }
    }

    suspend fun getPopularMovies(page: Int = 1, sort: SortOption = SortOption.POPULAR): List<MediaItem> =
        withContext(Dispatchers.IO) {
            val endpoint = when (sort) {
                SortOption.TOP_RATED -> "/movie/top_rated"
                SortOption.LATEST -> "/movie/now_playing"
                SortOption.POPULAR -> "/movie/popular"
            }
            val url = tmdbUrl(endpoint, mapOf("page" to page.toString()))
            val json = getJson(url) ?: return@withContext emptyList()
            parseMediaArray(json.optJSONArray("results"), forcedType = "movie")
        }

    suspend fun getPopularSeries(page: Int = 1, sort: SortOption = SortOption.POPULAR): List<MediaItem> =
        withContext(Dispatchers.IO) {
            val endpoint = when (sort) {
                SortOption.TOP_RATED -> "/tv/top_rated"
                SortOption.LATEST -> "/tv/on_the_air"
                SortOption.POPULAR -> "/tv/popular"
            }
            val url = tmdbUrl(endpoint, mapOf("page" to page.toString()))
            val json = getJson(url) ?: return@withContext emptyList()
            parseMediaArray(json.optJSONArray("results"), forcedType = "tv")
        }

    suspend fun getAnimes(page: Int = 1, sort: SortOption = SortOption.POPULAR): List<MediaItem> =
        withContext(Dispatchers.IO) {
            val sortBy = when (sort) {
                SortOption.TOP_RATED -> "vote_average.desc"
                SortOption.LATEST -> "first_air_date.desc"
                SortOption.POPULAR -> "popularity.desc"
            }
            val params = buildMap {
                put("with_genres", "16")
                put("with_original_language", "ja")
                put("sort_by", sortBy)
                put("page", page.toString())
                if (sort == SortOption.TOP_RATED) put("vote_count.gte", "100")
            }
            val url = tmdbUrl("/discover/tv", params)
            val json = getJson(url) ?: return@withContext emptyList()
            parseMediaArray(json.optJSONArray("results"), forcedType = "tv")
        }

    suspend fun getCartoons(page: Int = 1, sort: SortOption = SortOption.POPULAR): List<MediaItem> =
        withContext(Dispatchers.IO) {
            val sortBy = when (sort) {
                SortOption.TOP_RATED -> "vote_average.desc"
                SortOption.LATEST -> "first_air_date.desc"
                SortOption.POPULAR -> "popularity.desc"
            }
            val params = buildMap {
                put("with_genres", "16")
                put("without_original_language", "ja")
                put("sort_by", sortBy)
                put("page", page.toString())
                if (sort == SortOption.TOP_RATED) put("vote_count.gte", "50")
            }
            val url = tmdbUrl("/discover/tv", params)
            val json = getJson(url) ?: return@withContext emptyList()
            parseMediaArray(json.optJSONArray("results"), forcedType = "tv")
        }

    suspend fun search(query: String, page: Int = 1): List<MediaItem> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val url = tmdbUrl("/search/multi", mapOf("query" to trimmed, "page" to page.toString()))
        val json = getJson(url) ?: return@withContext emptyList()
        parseMediaArray(json.optJSONArray("results"))
            .filter { it.mediaType == "movie" || it.mediaType == "tv" }
    }

    suspend fun getDetails(id: Int, type: String): MediaDetails? = withContext(Dispatchers.IO) {
        val safeType = if (type == "tv") "tv" else "movie"
        val url = tmdbUrl("/$safeType/$id")
        val json = getJson(url) ?: return@withContext null

        val genresArr = json.optJSONArray("genres")
        val genres = buildList {
            if (genresArr != null) {
                for (i in 0 until genresArr.length()) {
                    val g = genresArr.optJSONObject(i) ?: continue
                    val name = g.optString("name")
                    if (name.isNotBlank()) add(Genre(g.optInt("id"), name))
                }
            }
        }

        val seasonsArr = json.optJSONArray("seasons")
        val seasons = buildList {
            if (seasonsArr != null) {
                for (i in 0 until seasonsArr.length()) {
                    val s = seasonsArr.optJSONObject(i) ?: continue
                    val number = s.optInt("season_number", i)
                    if (number < 0) continue
                    val label = if (number == 0) {
                        "Especiais"
                    } else {
                        s.optString("name").takeIf { it.isNotBlank() } ?: "Temporada $number"
                    }
                    add(
                        Season(
                            id = s.optInt("id", number),
                            seasonNumber = number,
                            name = label,
                            episodeCount = s.optInt("episode_count", 0),
                            posterPath = s.optNullableString("poster_path"),
                        )
                    )
                }
            }
        }

        val epRunTimes = json.optJSONArray("episode_run_time")
        val runtime = when {
            json.has("runtime") && !json.isNull("runtime") && json.optInt("runtime") > 0 ->
                json.optInt("runtime")
            epRunTimes != null && epRunTimes.length() > 0 && epRunTimes.optInt(0) > 0 ->
                epRunTimes.optInt(0)
            else -> null
        }

        val title = json.optNullableString("title")
            ?: json.optNullableString("name")
            ?: "Título #$id"

        MediaDetails(
            id = json.optInt("id", id),
            type = safeType,
            title = title,
            overview = json.optString("overview", ""),
            posterPath = json.optNullableString("poster_path"),
            backdropPath = json.optNullableString("backdrop_path"),
            voteAverage = json.optDouble("vote_average", 0.0),
            releaseDate = json.optNullableString("release_date") ?: json.optNullableString("first_air_date"),
            runtimeMinutes = runtime,
            genres = genres,
            seasons = seasons,
        )
    }

    suspend fun getSeasonEpisodes(tvId: Int, seasonNumber: Int): List<Episode> =
        withContext(Dispatchers.IO) {
            val url = tmdbUrl("/tv/$tvId/season/$seasonNumber")
            val json = getJson(url) ?: return@withContext emptyList()
            val arr = json.optJSONArray("episodes") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val ep = arr.optJSONObject(i) ?: continue
                    val epNum = ep.optInt("episode_number", i + 1)
                    add(
                        Episode(
                            id = ep.optInt("id", epNum),
                            episodeNumber = epNum,
                            seasonNumber = ep.optInt("season_number", seasonNumber),
                            name = ep.optString("name").takeIf { it.isNotBlank() } ?: "Episódio $epNum",
                            overview = ep.optString("overview", ""),
                            stillPath = ep.optNullableString("still_path"),
                            runtime = if (ep.has("runtime") && !ep.isNull("runtime")) ep.optInt("runtime") else null,
                        )
                    )
                }
            }
        }

    suspend fun getRecommendations(id: Int, type: String, title: String = ""): List<MediaItem> =
        withContext(Dispatchers.IO) {
            val safeType = if (type == "tv") "tv" else "movie"
            fun normalize(items: List<MediaItem>): List<MediaItem> {
                val seen = HashSet<Int>().apply { add(id) }
                return items.filter { it.id > 0 && seen.add(it.id) }
            }

            getJson(tmdbUrl("/$safeType/$id/recommendations"))?.let { json ->
                val list = normalize(parseMediaArray(json.optJSONArray("results"), forcedType = safeType))
                if (list.isNotEmpty()) return@withContext list
            }

            getJson(tmdbUrl("/$safeType/$id/similar"))?.let { json ->
                val list = normalize(parseMediaArray(json.optJSONArray("results"), forcedType = safeType))
                if (list.isNotEmpty()) return@withContext list
            }

            val terms = listOf(title.trim(), title.substringBefore(':').trim())
                .filter { it.isNotBlank() }
                .distinct()
            for (term in terms) {
                getJson(tmdbUrl("/search/multi", mapOf("query" to term)))?.let { json ->
                    val matches = parseMediaArray(json.optJSONArray("results"))
                        .filter { it.mediaType == safeType }
                    val list = normalize(matches)
                    if (list.isNotEmpty()) return@withContext list
                }
            }

            emptyList()
        }

    suspend fun getImdbId(tmdbId: Int, type: String): String? = withContext(Dispatchers.IO) {
        val safeType = if (type == "tv") "tv" else "movie"
        val json = getJson(tmdbUrl("/$safeType/$tmdbId/external_ids")) ?: return@withContext null
        json.optNullableString("imdb_id")
    }

    private fun tmdbUrl(path: String, extraParams: Map<String, String> = emptyMap()): String {
        val builder = (TMDB_BASE_URL + path).toHttpUrl().newBuilder()
            .addQueryParameter("api_key", TMDB_API_KEY)
            .addQueryParameter("language", "pt-BR")
        extraParams.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build().toString()
    }

    private fun getJson(url: String): JSONObject? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                JSONObject(body)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseMediaArray(array: JSONArray?, forcedType: String? = null): List<MediaItem> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optInt("id", -1)
                if (id <= 0) continue
                val mediaType = forcedType ?: obj.optNullableString("media_type") ?: "movie"
                val genresArr = obj.optJSONArray("genre_ids")
                val genres = buildList {
                    if (genresArr != null) {
                        for (g in 0 until genresArr.length()) add(genresArr.optInt(g))
                    }
                }
                add(
                    MediaItem(
                        id = id,
                        title = obj.optNullableString("title"),
                        name = obj.optNullableString("name"),
                        overview = obj.optString("overview", ""),
                        posterPath = obj.optNullableString("poster_path"),
                        backdropPath = obj.optNullableString("backdrop_path"),
                        mediaType = mediaType,
                        voteAverage = obj.optDouble("vote_average", 0.0),
                        releaseDate = obj.optNullableString("release_date"),
                        firstAirDate = obj.optNullableString("first_air_date"),
                        genreIds = genres,
                    )
                )
            }
        }
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val value = optString(key, "").trim()
        return value.takeIf { it.isNotEmpty() && it != "null" }
    }

    companion object {
        private const val TMDB_API_KEY = "b07e721c77daa9ef0f0d429764a11a20"
        private const val TMDB_BASE_URL = "https://api.themoviedb.org/3"

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()

        fun imageUrl(path: String?, size: String = "w500"): String? {
            val clean = path?.trim()?.takeIf { it.isNotEmpty() && it != "null" } ?: return null
            return if (clean.startsWith("http")) clean else "https://image.tmdb.org/t/p/$size$clean"
        }
    }
}
