package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class WatchHistoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tmdbId: Int = 0,
    val type: String = "movie",
    val title: String = "",
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null,
    val progress: Double = 0.0,
    val duration: Double = 0.0,
    val percentage: Double = 0.0,
    val lastWatched: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
