package com.example.data.model

data class Genre(
    val id: Int,
    val name: String,
)

data class Season(
    val id: Int,
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int = 0,
    val posterPath: String? = null,
)

data class Episode(
    val id: Int,
    val episodeNumber: Int,
    val seasonNumber: Int,
    val name: String,
    val overview: String,
    val stillPath: String?,
    val runtime: Int?,
)

data class MediaItem(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    val overview: String = "",
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val mediaType: String = "movie",
    val voteAverage: Double = 0.0,
    val releaseDate: String? = null,
    val firstAirDate: String? = null,
    val genreIds: List<Int> = emptyList(),
) {
    val displayTitle: String
        get() = title?.takeIf { it.isNotBlank() } ?: name?.takeIf { it.isNotBlank() } ?: "Sem título"

    val releaseYear: String
        get() {
            val raw = releaseDate?.takeIf { it.isNotBlank() } ?: firstAirDate?.takeIf { it.isNotBlank() }
            return raw?.take(4) ?: ""
        }
}

data class MediaDetails(
    val id: Int,
    val type: String,
    val title: String,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val voteAverage: Double,
    val releaseDate: String?,
    val runtimeMinutes: Int?,
    val genres: List<Genre>,
    val seasons: List<Season>,
) {
    val releaseYear: String
        get() = releaseDate?.take(4) ?: ""
}

data class DirectSubtitle(
    val id: String,
    val url: String,
    val language: String,
    val label: String,
)

data class DirectStream(
    val id: String,
    val provider: String,
    val label: String,
    val url: String,
    val isHls: Boolean,
    val quality: String,
    val qualityRank: Int,
    val isDubbed: Boolean,
    val proxied: Boolean = false,
    val referer: String? = null,
    val subtitles: List<DirectSubtitle> = emptyList(),
    val isDash: Boolean = false,
)

enum class CategoryType(
    val routeId: String,
    val title: String,
    val subtitle: String,
) {
    MOVIES("movies", "Filmes", "Os maiores sucessos, estreias e clássicos do cinema em alta definição."),
    SERIES("series", "Séries", "Séries viciantes, temporadas completas e episódios atualizados."),
    ANIMES("animes", "Animes", "Animes japoneses populares, lançamentos da temporada e clássicos."),
    CARTOONS("cartoons", "Desenhos", "Animações e desenhos para assistir a qualquer hora com a família.");

    companion object {
        fun fromRouteId(routeId: String): CategoryType =
            entries.firstOrNull { it.routeId == routeId } ?: MOVIES
    }
}

enum class SortOption(val label: String) {
    POPULAR("Em Alta"),
    LATEST("Lançamentos"),
    TOP_RATED("Mais Recomendados"),
}
