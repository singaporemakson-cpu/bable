package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.firebase.AuthSessionState
import com.example.data.firebase.GoogleAuthManager
import com.example.data.firebase.ProfileBootstrapState
import com.example.data.links.BableDeepLinkTarget
import com.example.data.links.BableDeepLinks
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ThemePreferencesRepository
import com.example.ui.BableApp
import com.example.ui.components.BableBrandMark
import com.example.ui.components.BableConnectingScreen
import com.example.ui.components.BableLaunchSplashOverlay
import com.example.ui.components.BablePillButton
import com.example.ui.screens.BableAuthScreen
import com.example.ui.screens.CreateYourBeingScreen
import com.example.ui.theme.BableTheme
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableCosmicBackdrop
import com.example.viewmodel.BableViewModel
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val pendingDeepLinkFlow = MutableStateFlow<BableDeepLinkTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLinkFlow.value = BableDeepLinks.parse(intent?.data)

        setContent {
            val context = LocalContext.current
            val prefsRepo = remember(context) { ThemePreferencesRepository(context.applicationContext) }
            val prefs by prefsRepo.preferences.collectAsState(initial = AppPreferences())
            val authSession by remember { GoogleAuthManager.authStateFlow() }
                .collectAsStateWithLifecycle(initialValue = AuthSessionState.Loading)
            val pendingDeepLink by pendingDeepLinkFlow.collectAsStateWithLifecycle()

            var showLaunchAnimation by rememberSaveable { mutableStateOf(true) }

            BableTheme(
                themeMode = prefs.themeMode,
                glowIntensity = prefs.glowIntensity,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when (val session = authSession) {
                        AuthSessionState.Loading -> {
                            BableConnectingScreen(
                                title = "Connecting to Bable",
                                subtitle = "Verifying session",
                            )
                        }

                        AuthSessionState.SignedOut -> {
                            BableAuthScreen()
                        }

                        is AuthSessionState.SignedIn -> {
                            val firebaseUser = session.user
                            val databaseId = remember(context) {
                                context.getString(R.string.firestore_database_id)
                            }
                            // Strict per-UID keying guarantees zero cross-user ViewModel or listener leakage
                            key(firebaseUser.uid) {
                                val bableViewModel: BableViewModel = viewModel(
                                    key = firebaseUser.uid,
                                    factory = BableViewModel.factory(
                                        appContext = context.applicationContext,
                                        databaseId = databaseId,
                                        userId = firebaseUser.uid,
                                        userEmail = firebaseUser.email.orEmpty(),
                                    ),
                                )
                                val bootstrapState by bableViewModel.profileBootstrapState.collectAsStateWithLifecycle()

                                when (val state = bootstrapState) {
                                    ProfileBootstrapState.Loading -> {
                                        BableConnectingScreen(
                                            title = "Connecting to Bable",
                                            subtitle = "Syncing your Digital Being",
                                        )
                                    }

                                    ProfileBootstrapState.NeedsOnboarding -> {
                                        CreateYourBeingScreen(
                                            suggestedDisplayName = firebaseUser.displayName.orEmpty(),
                                            suggestedEmail = firebaseUser.email.orEmpty(),
                                            onCheckUsername = bableViewModel::checkUsernameAvailability,
                                            onCompleteOnboarding = bableViewModel::completeBeingOnboarding,
                                            onSignOut = { bableViewModel.signOut(context) },
                                        )
                                    }

                                    is ProfileBootstrapState.Error -> {
                                        BableBootstrapErrorScreen(
                                            message = state.message,
                                            onSignOut = { bableViewModel.signOut(context) },
                                        )
                                    }

                                    is ProfileBootstrapState.Ready -> {
                                        BableApp(
                                            viewModel = bableViewModel,
                                            pendingDeepLink = pendingDeepLink,
                                            onConsumeDeepLink = { pendingDeepLinkFlow.value = null },
                                            onSignOut = { bableViewModel.signOut(context) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Cute 120fps animated launch splash plays on every app opening (signed out or signed in)
                    if (showLaunchAnimation) {
                        BableLaunchSplashOverlay(
                            onFinished = { showLaunchAnimation = false },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        BableDeepLinks.parse(intent.data)?.let { target ->
            pendingDeepLinkFlow.value = target
        }
    }
}

@Composable
private fun BableBootstrapErrorScreen(
    message: String,
    onSignOut: () -> Unit,
) {
    val tokens = BableThemeTokens.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .bableCosmicBackdrop(alphaScale = 0.9f)
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BableBrandMark(showTagline = false)
            Text(
                text = "Could not sync your Being",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
                textAlign = TextAlign.Center,
            )
            BablePillButton(
                text = "Sign out and try again",
                filled = true,
                onClick = onSignOut,
            )
        }
    }
}
