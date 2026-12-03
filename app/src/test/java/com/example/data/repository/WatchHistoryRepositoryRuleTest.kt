package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchHistoryRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun ensureUserProfile_authenticatedOwner_createsAndReadsProfile() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val userRepo = UserRepository(firestore)

        val currentUser = checkNotNull(auth.currentUser)
        val createResult = withTimeout(DEFAULT_TIMEOUT_MS) { userRepo.ensureUserProfile(currentUser) }
        assertTrue(createResult.isSuccess)

        val profileResult = withTimeout(DEFAULT_TIMEOUT_MS) { userRepo.getUserProfile(uid) }
        assertTrue(profileResult.isSuccess)
        val profile = profileResult.getOrNull()
        assertNotNull(profile)
        assertEquals(uid, profile?.userId)
    }

    @Test
    fun saveAndObserveProgress_authenticatedOwner_syncsMovieAndEpisode() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val historyRepo = WatchHistoryRepository(firestore)

        val saveMovie = withTimeout(DEFAULT_TIMEOUT_MS) {
            historyRepo.saveProgress(
                userId = uid,
                tmdbId = 550,
                type = "movie",
                title = "Clube da Luta",
                posterPath = "/poster.jpg",
                backdropPath = "/backdrop.jpg",
                progress = 420.0,
                duration = 8340.0,
            )
        }
        assertTrue(saveMovie.isSuccess)

        val updateMovie = withTimeout(DEFAULT_TIMEOUT_MS) {
            historyRepo.saveProgress(
                userId = uid,
                tmdbId = 550,
                type = "movie",
                title = "Clube da Luta",
                posterPath = "/poster.jpg",
                backdropPath = "/backdrop.jpg",
                progress = 960.0,
                duration = 8340.0,
            )
        }
        assertTrue(updateMovie.isSuccess)

        val items = withTimeout(FLOW_TIMEOUT_MS) {
            historyRepo.observeWatchHistory(uid).first { list ->
                list.any { it.id == "movie_550" && it.progress >= 960.0 }
            }
        }
        assertTrue(items.any { it.id == "movie_550" })
    }

    @Test
    fun crossUserHistoryAccess_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = WatchHistoryRepository(firestore)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.saveProgress(
                userId = aliceUid,
                tmdbId = 1399,
                type = "tv",
                title = "Game of Thrones",
                posterPath = "/got.jpg",
                backdropPath = "/got_bg.jpg",
                seasonNumber = 1,
                episodeNumber = 2,
                episodeTitle = "A Estrada do Rei",
                progress = 300.0,
                duration = 3300.0,
            ).getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        val bobRepo = WatchHistoryRepository(firestore)
        val result = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.getWatchHistoryOnce(aliceUid)
        }
        assertTrue(result.isFailure)
        val firestoreException = checkNotNull(result.exceptionOrNull()?.unwrapFirestoreException()) {
            "Expected FirebaseFirestoreException, got ${result.exceptionOrNull()}"
        }
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException.code)
    }

    @Test
    fun observeHistory_unauthenticatedUser_failsWithPermissionDenied() = runBlocking {
        auth.signOut()
        val repo = WatchHistoryRepository(firestore)
        var capturedError: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repo.observeWatchHistory("some_uid").first()
            }
        } catch (t: Throwable) {
            capturedError = t
        }
        val firestoreException = checkNotNull(capturedError?.unwrapFirestoreException()) {
            "Expected nested FirebaseFirestoreException, got $capturedError"
        }
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException.code)
    }

    private companion object {
        const val ALICE_EMAIL = "alice_cine@test.com"
        const val BOB_EMAIL = "bob_cine@test.com"
        const val DEFAULT_TIMEOUT_MS = 5000L
        const val FLOW_TIMEOUT_MS = 3000L
    }
}
