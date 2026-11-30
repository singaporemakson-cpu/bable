package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.firebase.GoogleAuthManager
import com.example.data.firebase.GoogleSignInOutcome
import com.example.data.model.BeingAccessory
import com.example.data.model.BeingExpression
import com.example.data.model.DigitalBeingConfig
import com.example.ui.components.AuthBannerTone
import com.example.ui.components.AuthStatusBanner
import com.example.ui.components.BableBrandMark
import com.example.ui.components.BableConnectingStatusPill
import com.example.ui.components.DigitalBeingAvatar
import com.example.ui.components.GoogleSignInPrimaryButton
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableCosmicBackdrop
import com.example.ui.theme.bableLuminousEdge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Minimal, SpaceX/GitHub-inspired Bable sign-in screen.
 * - Silently attempts returning-user Google sign-in on launch with a sleek orbital connecting pill.
 * - New users are provisioned silently in the background right after one-tap Google Sign-In
 *   (zero long sign-up forms).
 */
@Composable
fun BableAuthScreen() {
    val tokens = BableThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var bannerMessage by remember { mutableStateOf<String?>(null) }
    var bannerTone by remember { mutableStateOf(AuthBannerTone.INFO) }
    var isGoogleBusy by remember { mutableStateOf(false) }
    var isSilentConnecting by remember { mutableStateOf(false) }

    val previewBeing = remember {
        DigitalBeingConfig(
            bodyColorHex = 0xFF9C86FAL,
            auraColorHex = 0xFFD9CFFFL,
            cheekColorHex = 0xFFFFA8BEL,
            accessory = BeingAccessory.HALO,
            expression = BeingExpression.STARRY,
            moodLabel = "Ready to sync",
        )
    }

    // Attempt silent returning-user sign-in once on launch with minimal orbital connecting motion
    LaunchedEffect(Unit) {
        val job = launch {
            delay(280)
            isSilentConnecting = true
            try {
                GoogleAuthManager.attemptAutoSignIn(context)
            } finally {
                isSilentConnecting = false
            }
        }
        GoogleAuthManager.registerAutoSignInJob(job)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .bableCosmicBackdrop(alphaScale = 1.15f)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("bable_auth_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            DigitalBeingAvatar(
                being = previewBeing,
                size = 92.dp,
                animateFloat = true,
                personalAtmosphere = true,
                contentDescription = "Bable Digital Being mascot",
            )
            BableBrandMark(showTagline = true)

            // Sleek GitHub / SpaceX-style orbital connecting pill
            BableConnectingStatusPill(
                visible = isSilentConnecting || isGoogleBusy,
                label = if (isGoogleBusy) "Connecting with Google…" else "Connecting to Bable…",
            )

            // Minimal single-action luminous card (no long sign-up form)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(BableRadii.xl))
                    .background(tokens.surface)
                    .bableLuminousEdge(cornerRadius = BableRadii.xl, active = true)
                    .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.xl))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Welcome to Bable",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Sign in with Google to connect instantly. New accounts are set up automatically in the background.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(2.dp))

                GoogleSignInPrimaryButton(
                    isLoading = isGoogleBusy,
                    onClick = {
                        bannerMessage = null
                        isGoogleBusy = true
                        scope.launch {
                            val outcome = GoogleAuthManager.signInWithGoogle(context)
                            isGoogleBusy = false
                            when (outcome) {
                                is GoogleSignInOutcome.Success -> Unit
                                is GoogleSignInOutcome.Cancelled -> Unit
                                is GoogleSignInOutcome.NoSavedCredential -> {
                                    bannerTone = AuthBannerTone.ERROR
                                    bannerMessage = "No Google account found on this device. Add a Google account in Android Settings and try again."
                                }
                                is GoogleSignInOutcome.Error -> {
                                    bannerTone = AuthBannerTone.ERROR
                                    bannerMessage = outcome.message
                                }
                            }
                        }
                    },
                )

                AuthStatusBanner(message = bannerMessage, tone = bannerTone)
            }

            Text(
                text = "Your profile, moments, and messages stay synced across Android & Web.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}
