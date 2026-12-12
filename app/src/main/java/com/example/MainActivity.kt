package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserAppPreferences
import com.example.ui.KopaSwiftAuthenticatedShell
import com.example.ui.screens.AuthAndPublicPortalScreen
import com.example.ui.theme.KopaSwiftTheme
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefsRepo = remember(context) { AppPreferencesRepository(context.applicationContext) }
            val prefs by prefsRepo.preferencesFlow.collectAsState(initial = UserAppPreferences())

            val darkTheme = when (prefs.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            KopaSwiftTheme(darkTheme = darkTheme) {
                KopaSwiftRoot()
            }
        }
    }
}

@Composable
private fun KopaSwiftRoot() {
    val context = LocalContext.current
    val app = context.applicationContext as android.app.Application
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthAndPublicPortalScreen(
            onAuthSuccess = {
                currentUser = auth.currentUser
            }
        )
    } else {
        key(user.uid) {
            val viewModel: MainViewModel = viewModel(
                key = user.uid,
                factory = MainViewModel.Factory(
                    application = app,
                    currentUserId = user.uid,
                    email = user.email ?: "",
                    displayName = user.displayName
                )
            )
            KopaSwiftAuthenticatedShell(viewModel = viewModel)
        }
    }
}
