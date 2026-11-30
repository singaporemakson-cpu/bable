package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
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
import com.example.ui.theme.BableTheme
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableCosmicBackdrop
import com.example.viewmodel.BableViewModel
import kotlinx.coroutines.flow.MutableStateFlow

private enum class BootstrapCrossfadeStage {
    CONNECTING,
    ERROR,
    READY,
}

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
            var signedInContentReady by remember { mutableStateOf(false) }

            val isLaunchContentReady = when (authSession) {
                AuthSessionState.Loading -> false
                AuthSessionState.SignedOut -> true
                is AuthSessionState.SignedIn -> signedInContentReady
            }

            BableTheme(
                themeMode = prefs.themeMode,
                glowIntensity = prefs.glowIntensity,
            ) {
                val tokens = BableThemeTokens.colors
                // Solid themed backing guarantees zero blank flash during auth/feed crossfades
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(tokens.background),
                ) {
                    Crossfade(
                        targetState = authSession,
                        animationSpec = tween(durationMillis = 280, easing = LinearOutSlowInEasing),
                        label = "auth_session_crossfade",
                    ) { session ->
                        when (session) {
                            AuthSessionState.Loading -> {
                                BableConnectingScreen(
                                    title = "Connecting to Bable",
                                    subtitle = "Verifying session",
                                )
                            }

                            AuthSessionState.SignedOut -> {
                                LaunchedEffect(Unit) {
                                    signedInContentReady = false
                                }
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
                                            userDisplayName = firebaseUser.displayName.orEmpty(),
                                            userPhotoUrl = firebaseUser.photoUrl?.toString(),
                                        ),
                                    )
                                    val bootstrapState by bableViewModel.profileBootstrapState.collectAsStateWithLifecycle()
                                    val isReadyNow = bootstrapState is ProfileBootstrapState.Ready ||
                                        bootstrapState is ProfileBootstrapState.Error
                                    LaunchedEffect(isReadyNow) {
                                        signedInContentReady = isReadyNow
                                    }

                                    val bootstrapStage = when (bootstrapState) {
                                        ProfileBootstrapState.Loading,
                                        ProfileBootstrapState.NeedsOnboarding -> BootstrapCrossfadeStage.CONNECTING
                                        is ProfileBootstrapState.Error -> BootstrapCrossfadeStage.ERROR
                                        is ProfileBootstrapState.Ready -> BootstrapCrossfadeStage.READY
                                    }

                                    Crossfade(
                                        targetState = bootstrapStage,
                                        animationSpec = tween(durationMillis = 300, easing = LinearOutSlowInEasing),
                                        label = "bootstrap_stage_crossfade",
                                    ) { stage ->
                                        when (stage) {
                                            BootstrapCrossfadeStage.CONNECTING -> {
                                                BableConnectingScreen(
                                                    title = "Connecting to Bable",
                                                    subtitle = if (bootstrapState is ProfileBootstrapState.NeedsOnboarding) {
                                                        "Setting up your Digital Being"
                                                    } else {
                                                        "Syncing your Digital Being"
                                                    },
                                                )
                                            }

                                            BootstrapCrossfadeStage.ERROR -> {
                                                val errMessage = (bootstrapState as? ProfileBootstrapState.Error)?.message
                                                    ?: "Could not sync your Being."
                                                BableBootstrapErrorScreen(
                                                    message = errMessage,
                                                    onRetry = { bableViewModel.retryBootstrap() },
                                                    onSignOut = { bableViewModel.signOut(context) },
                                                )
                                            }

                                            BootstrapCrossfadeStage.READY -> {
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
                        }
                    }

                    // Smooth 120fps launch splash waits seamlessly until content behind it is ready, then dissolves gently
                    if (showLaunchAnimation) {
                        BableLaunchSplashOverlay(
                            isContentReady = isLaunchContentReady,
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
    onRetry: () -> Unit,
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
                text = "Could not connect to Bable",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
                textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BablePillButton(
                    text = "Try Again",
                    filled = true,
                    onClick = onRetry,
                    modifier = Modifier.testTag("bootstrap_retry_button"),
                )
                BablePillButton(
                    text = "Sign Out",
                    filled = false,
                    onClick = onSignOut,
                    modifier = Modifier.testTag("bootstrap_sign_out_button"),
                )
            }
        }
    }
}
