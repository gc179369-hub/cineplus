package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.remote.CatalogRepository
import com.example.data.remote.StreamService
import com.example.data.repository.UserRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.screens.MainShell
import com.example.ui.theme.CinePlusTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent {
            CinePlusTheme {
                CinePlusApp()
            }
        }
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun CinePlusApp() {
    val context = LocalContext.current
    val appContext = context.applicationContext

    val databaseId = remember(appContext) {
        appContext.getString(R.string.firestore_database_id)
    }
    val firestore = remember(databaseId) {
        FirebaseFirestore.getInstance(databaseId)
    }
    val userRepository = remember(firestore) { UserRepository(firestore) }
    val catalogRepository = remember { CatalogRepository() }
    val streamService = remember(catalogRepository) { StreamService(catalogRepository) }

    val auth = remember { Firebase.auth }
    val authFlow = remember(auth) { auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val signedInUser = currentUser
    if (signedInUser == null) {
        AuthScreen(
            userRepository = userRepository,
            onAuthSuccess = {},
        )
    } else {
        key(signedInUser.uid) {
            MainShell(
                currentUserId = signedInUser.uid,
                catalogRepository = catalogRepository,
                streamService = streamService,
            )
        }
    }
}
