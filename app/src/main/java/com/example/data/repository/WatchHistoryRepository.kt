package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.WatchHistoryItem
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max

class WatchHistoryRepository(
    private val db: FirebaseFirestore,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("Usuário precisa estar conectado com Google para salvar histórico.")
    }

    fun observeWatchHistory(userId: String): Flow<List<WatchHistoryItem>> =
        db.collection("users")
            .document(userId)
            .collection("watchHistory")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    WatchHistoryItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.lastWatched }
            }

    suspend fun getWatchHistoryOnce(userId: String = requireUserId()): Result<List<WatchHistoryItem>> {
        val collectionRef = db.collection("users").document(userId).collection("watchHistory")
        return try {
            val snap = collectionRef.get().await()
            val items = snap.toObjects(
                WatchHistoryItem::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedByDescending { it.lastWatched }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, collectionRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveProgress(
        userId: String = requireUserId(),
        tmdbId: Int,
        type: String,
        title: String,
        posterPath: String?,
        backdropPath: String?,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
        episodeTitle: String? = null,
        progress: Double,
        duration: Double,
    ): Result<String> {
        if (tmdbId < 1) {
            return Result.failure(IllegalArgumentException("tmdbId inválido: $tmdbId"))
        }
        val normalizedType = if (type == "tv") "tv" else "movie"
        val docId = historyId(tmdbId, normalizedType, seasonNumber, episodeNumber)
        val docRef = db.collection("users")
            .document(userId)
            .collection("watchHistory")
            .document(docId)

        val safeProgress = max(0.0, progress)
        val safeDuration = max(0.0, duration)
        val percentage = if (safeDuration > 0.0) {
            ((safeProgress / safeDuration) * 100.0).coerceIn(0.0, 100.0)
        } else {
            0.0
        }
        val safeTitle = title.trim().ifEmpty { "Título #$tmdbId" }.take(300)
        val safePoster = posterPath?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
        val safeBackdrop = backdropPath?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
        val safeEpTitle = episodeTitle?.trim()?.takeIf { it.isNotEmpty() }?.take(300)
        val timestampMs = maxOf(System.currentTimeMillis(), 1L)

        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updatePayload = buildMap<String, Any> {
                    put("title", safeTitle)
                    if (safePoster != null) put("posterPath", safePoster)
                    if (safeBackdrop != null) put("backdropPath", safeBackdrop)
                    if (normalizedType == "tv" && seasonNumber != null && seasonNumber >= 0) {
                        put("seasonNumber", seasonNumber)
                    }
                    if (normalizedType == "tv" && episodeNumber != null && episodeNumber >= 1) {
                        put("episodeNumber", episodeNumber)
                    }
                    if (safeEpTitle != null) put("episodeTitle", safeEpTitle)
                    put("progress", safeProgress)
                    put("duration", safeDuration)
                    put("percentage", percentage)
                    put("lastWatched", timestampMs)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updatePayload).await()
            } else {
                val createPayload = buildMap<String, Any> {
                    put("userId", userId)
                    put("tmdbId", tmdbId)
                    put("type", normalizedType)
                    put("title", safeTitle)
                    if (safePoster != null) put("posterPath", safePoster)
                    if (safeBackdrop != null) put("backdropPath", safeBackdrop)
                    if (normalizedType == "tv" && seasonNumber != null && seasonNumber >= 0) {
                        put("seasonNumber", seasonNumber)
                    }
                    if (normalizedType == "tv" && episodeNumber != null && episodeNumber >= 1) {
                        put("episodeNumber", episodeNumber)
                    }
                    if (safeEpTitle != null) put("episodeTitle", safeEpTitle)
                    put("progress", safeProgress)
                    put("duration", safeDuration)
                    put("percentage", percentage)
                    put("lastWatched", timestampMs)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(createPayload).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun removeFromHistory(userId: String = requireUserId(), historyId: String): Result<Unit> {
        val docRef = db.collection("users")
            .document(userId)
            .collection("watchHistory")
            .document(historyId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun clearHistory(userId: String = requireUserId()): Result<Unit> {
        val collectionRef = db.collection("users")
            .document(userId)
            .collection("watchHistory")
        return try {
            val docs = collectionRef.get().await().documents
            if (docs.isNotEmpty()) {
                val batch = db.batch()
                docs.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, collectionRef.path)
            Result.failure(e)
        }
    }

    companion object {
        fun historyId(
            tmdbId: Int,
            type: String,
            season: Int? = null,
            episode: Int? = null,
        ): String {
            return if (type == "tv" && season != null && episode != null) {
                "tv_${tmdbId}_s${season}_e${episode}"
            } else {
                "${type}_${tmdbId}"
            }
        }
    }
}
