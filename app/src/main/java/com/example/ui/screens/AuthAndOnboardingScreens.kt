package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.firebase.AuthInputValidator
import com.example.data.firebase.GoogleAuthManager
import com.example.data.firebase.GoogleSignInOutcome
import com.example.data.firebase.PhoneAuthManager
import com.example.data.firebase.PhoneOtpSendOutcome
import com.example.data.firebase.PhoneOtpVerifyOutcome
import com.example.data.firebase.UsernameStatus
import com.example.data.firebase.UsernameValidator
import com.example.data.model.BeingAccessory
import com.example.data.model.BeingExpression
import com.example.data.model.DigitalBeingConfig
import com.example.ui.components.AuthBannerTone
import com.example.ui.components.AuthDividerWithOr
import com.example.ui.components.AuthStatusBanner
import com.example.ui.components.BableAuthTextField
import com.example.ui.components.BableBrandMark
import com.example.ui.components.BableConnectingStatusPill
import com.example.ui.components.BablePasswordField
import com.example.ui.components.BablePillButton
import com.example.ui.components.DigitalBeingAvatar
import com.example.ui.components.ForgotPasswordDialog
import com.example.ui.components.GoogleSignInPrimaryButton
import com.example.ui.components.OtpCodeVerificationSection
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableAmbientAura
import com.example.ui.theme.bableCosmicBackdrop
import com.example.ui.theme.bableLuminousEdge
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun looksLikePhoneInput(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.startsWith("+")) return true
    val compact = trimmed.replace(" ", "").replace("-", "").replace("(", "").replace(")", "")
    return compact.length >= 6 && compact.all { it.isDigit() }
}

private fun normalizeToE164(raw: String): String {
    val trimmed = raw.trim()
    val digits = trimmed.filter { it.isDigit() }
    return if (trimmed.startsWith("+")) "+$digits" else "+$digits"
}

/**
 * Minimal, serene Bable Authentication screen with a single clean Sign In / Sign Up toggle.
 * Automatically adapts between username/email + password and phone + 6-digit SMS code,
 * alongside one-tap Google Sign-In via Jetpack Credential Manager.
 */
@Composable
fun BableAuthScreen() {
    val tokens = BableThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isSignUpMode by remember { mutableStateOf(false) }

    // Unified smart identifier (username, email, or phone with country code)
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    // 6-digit SMS OTP state
    var otpCode by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var isOtpStep by remember { mutableStateOf(false) }

    // Validation & status state
    var fieldError by remember { mutableStateOf<String?>(null) }
    var bannerMessage by remember { mutableStateOf<String?>(null) }
    var bannerTone by remember { mutableStateOf(AuthBannerTone.INFO) }
    var isPrimaryBusy by remember { mutableStateOf(false) }
    var isGoogleBusy by remember { mutableStateOf(false) }
    var isSilentConnecting by remember { mutableStateOf(false) }

    // Forgot password dialog state
    var showForgotDialog by remember { mutableStateOf(false) }
    var isSendingReset by remember { mutableStateOf(false) }
    var resetFeedback by remember { mutableStateOf<String?>(null) }
    var resetSuccess by remember { mutableStateOf(false) }

    val isPhoneMode = remember(identifier) { looksLikePhoneInput(identifier) }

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

    // Attempt silent returning-user sign-in once on launch with a sleek "Connecting..." motion
    LaunchedEffect(Unit) {
        val job = launch {
            delay(360)
            isSilentConnecting = true
            try {
                GoogleAuthManager.attemptAutoSignIn(context)
            } finally {
                isSilentConnecting = false
            }
        }
        GoogleAuthManager.registerAutoSignInJob(job)
    }

    fun clearErrors() {
        fieldError = null
        bannerMessage = null
    }

    fun sendPhoneOtp(forceResend: Boolean) {
        clearErrors()
        val digits = identifier.filter { it.isDigit() }
        if (!AuthInputValidator.isValidPhoneDigits(digits)) {
            fieldError = "identifier"
            bannerTone = AuthBannerTone.ERROR
            bannerMessage = "Include country code and phone number (e.g. +65 8123 4567)."
            return
        }
        val e164 = normalizeToE164(identifier)
        isPrimaryBusy = true
        scope.launch {
            val outcome = PhoneAuthManager.sendVerificationCode(
                context = context,
                e164PhoneNumber = e164,
                resendToken = if (forceResend) resendToken else null,
            )
            isPrimaryBusy = false
            when (outcome) {
                is PhoneOtpSendOutcome.AutoVerified -> Unit
                is PhoneOtpSendOutcome.CodeSent -> {
                    verificationId = outcome.verificationId
                    resendToken = outcome.resendToken
                    otpCode = ""
                    isOtpStep = true
                    bannerTone = AuthBannerTone.SUCCESS
                    bannerMessage = "Verification code sent to $e164."
                }
                is PhoneOtpSendOutcome.Error -> {
                    bannerTone = AuthBannerTone.ERROR
                    bannerMessage = outcome.message
                }
            }
        }
    }

    fun verifyPhoneOtp() {
        clearErrors()
        val vid = verificationId
        if (vid.isNullOrBlank()) {
            bannerTone = AuthBannerTone.ERROR
            bannerMessage = "Request a verification code first."
            return
        }
        isPrimaryBusy = true
        scope.launch {
            val outcome = PhoneAuthManager.verifySmsCode(vid, otpCode)
            isPrimaryBusy = false
            when (outcome) {
                is PhoneOtpVerifyOutcome.Success -> Unit
                is PhoneOtpVerifyOutcome.Error -> {
                    bannerTone = AuthBannerTone.ERROR
                    bannerMessage = outcome.message
                }
            }
        }
    }

    fun handlePrimarySubmit() {
        clearErrors()
        if (isPhoneMode) {
            sendPhoneOtp(forceResend = false)
            return
        }

        val trimmed = identifier.trim()
        if (isSignUpMode) {
            if (!AuthInputValidator.isValidEmail(trimmed)) {
                fieldError = "identifier"
                bannerTone = AuthBannerTone.ERROR
                bannerMessage = "Enter a valid email address or phone number (+country code)."
                return
            }
            if (password.length < 8) {
                fieldError = "password"
                bannerTone = AuthBannerTone.ERROR
                bannerMessage = "Create a password with at least 8 characters."
                return
            }
            bannerTone = AuthBannerTone.INFO
            bannerMessage = "Enable Email/Password in Firebase Console (Authentication → Sign-in method) to complete email signup, or tap Continue with Google below."
        } else {
            val isEmail = trimmed.contains("@") && AuthInputValidator.isValidEmail(trimmed)
            val isUsername = !trimmed.contains("@") && UsernameValidator.validateLocally(trimmed) == null
            if (!isEmail && !isUsername) {
                fieldError = "identifier"
                bannerTone = AuthBannerTone.ERROR
                bannerMessage = "Enter a valid username, email, or phone number."
                return
            }
            if (password.length < 6) {
                fieldError = "password"
                bannerTone = AuthBannerTone.ERROR
                bannerMessage = "Enter your password (at least 6 characters)."
                return
            }
            bannerTone = AuthBannerTone.INFO
            bannerMessage = "Enable Email/Password in Firebase Console (Authentication → Sign-in method) to activate password login, or tap Continue with Google below."
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .bableCosmicBackdrop(alphaScale = 1.15f)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("bable_auth_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Minimal Brand Header
            DigitalBeingAvatar(
                being = previewBeing,
                size = 84.dp,
                animateFloat = true,
                personalAtmosphere = true,
            )
            BableBrandMark(showTagline = true)

            // Sleek GitHub / SpaceX-style minimal connecting pill during silent sign-in or Google auth
            BableConnectingStatusPill(
                visible = isSilentConnecting || isGoogleBusy,
                label = if (isGoogleBusy) "Connecting with Google…" else "Connecting to Bable…",
            )

            // Single Clean Luminous Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(BableRadii.xl))
                    .background(tokens.surface)
                    .bableLuminousEdge(cornerRadius = BableRadii.xl, active = true)
                    .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.xl))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AnimatedContent(
                    targetState = Pair(isSignUpMode, isOtpStep),
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                    label = "clean_auth_content",
                ) { (signUp, otpActive) ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = when {
                                otpActive -> "Verify your code"
                                signUp -> "Create your Being"
                                else -> "Sign in"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.textPrimary,
                        )

                        if (otpActive) {
                            OtpCodeVerificationSection(
                                destinationLabel = normalizeToE164(identifier),
                                code = otpCode,
                                onCodeChange = {
                                    otpCode = it
                                    clearErrors()
                                },
                                isVerifying = isPrimaryBusy,
                                onVerifyClick = { verifyPhoneOtp() },
                                onResendClick = { sendPhoneOtp(forceResend = true) },
                                onChangeNumberClick = {
                                    isOtpStep = false
                                    otpCode = ""
                                    clearErrors()
                                },
                            )
                        } else {
                            BableAuthTextField(
                                value = identifier,
                                onValueChange = {
                                    identifier = it.take(120)
                                    if (fieldError == "identifier") fieldError = null
                                },
                                label = if (signUp) "Email or phone" else "Username, email, or phone",
                                placeholder = if (signUp) "you@example.com or +65 8123 4567" else "@being, email, or +phone",
                                leadingIcon = if (signUp) Icons.Outlined.Email else Icons.Outlined.AlternateEmail,
                                errorText = if (fieldError == "identifier") {
                                    if (signUp) "Enter a valid email or +phone" else "Enter a valid username, email, or +phone"
                                } else null,
                                helperText = if (isPhoneMode) {
                                    "We'll send a 6-digit SMS verification code"
                                } else null,
                                keyboardType = KeyboardType.Email,
                                imeAction = if (isPhoneMode) ImeAction.Done else ImeAction.Next,
                                testTag = "auth_identifier_input",
                            )

                            AnimatedVisibility(visible = !isPhoneMode) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    BablePasswordField(
                                        value = password,
                                        onValueChange = {
                                            password = it.take(64)
                                            if (fieldError == "password") fieldError = null
                                        },
                                        label = "Password",
                                        placeholder = if (signUp) "At least 8 characters" else "Enter your password",
                                        showStrengthMeter = signUp,
                                        errorText = if (fieldError == "password") {
                                            if (signUp) "Use at least 8 characters" else "Enter your password"
                                        } else null,
                                        imeAction = ImeAction.Done,
                                        testTag = "auth_password_input",
                                    )

                                    if (!signUp) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                        ) {
                                            Text(
                                                text = "Forgot password?",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = tokens.primary,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(BableRadii.pill))
                                                    .clickable {
                                                        resetFeedback = null
                                                        resetSuccess = false
                                                        showForgotDialog = true
                                                    }
                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                                    .testTag("auth_forgot_password_button"),
                                            )
                                        }
                                    }
                                }
                            }

                            BablePillButton(
                                text = when {
                                    isPrimaryBusy && isPhoneMode -> "Sending code…"
                                    isPhoneMode -> "Send Code"
                                    signUp -> "Sign Up"
                                    else -> "Sign In"
                                },
                                filled = true,
                                enabled = !isPrimaryBusy,
                                onClick = { handlePrimarySubmit() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_submit_button"),
                            )
                        }
                    }
                }

                AuthStatusBanner(message = bannerMessage, tone = bannerTone)

                AuthDividerWithOr()

                GoogleSignInPrimaryButton(
                    isLoading = isGoogleBusy,
                    onClick = {
                        clearErrors()
                        isGoogleBusy = true
                        scope.launch {
                            val outcome = GoogleAuthManager.signInWithGoogle(context)
                            isGoogleBusy = false
                            when (outcome) {
                                is GoogleSignInOutcome.Success -> Unit
                                is GoogleSignInOutcome.Cancelled -> Unit
                                is GoogleSignInOutcome.NoSavedCredential -> {
                                    bannerTone = AuthBannerTone.ERROR
                                    bannerMessage = "No Google account available on this device."
                                }
                                is GoogleSignInOutcome.Error -> {
                                    bannerTone = AuthBannerTone.ERROR
                                    bannerMessage = outcome.message
                                }
                            }
                        }
                    },
                )
            }

            // Single Clean Sign In / Sign Up Toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(BableRadii.pill))
                    .clickable {
                        isSignUpMode = !isSignUpMode
                        isOtpStep = false
                        password = ""
                        otpCode = ""
                        clearErrors()
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("auth_mode_toggle"),
            ) {
                Text(
                    text = if (isSignUpMode) "Already have an account? " else "New to Bable? ",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                )
                Text(
                    text = if (isSignUpMode) "Sign in" else "Sign up",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.primary,
                )
            }
        }
    }

    if (showForgotDialog) {
        val prefillEmail = if (identifier.contains("@")) identifier.trim() else ""
        ForgotPasswordDialog(
            initialEmail = prefillEmail,
            isSending = isSendingReset,
            feedbackMessage = resetFeedback,
            feedbackSuccess = resetSuccess,
            onDismiss = { showForgotDialog = false },
            onSendReset = { emailToReset ->
                isSendingReset = true
                resetFeedback = null
                scope.launch {
                    val result = PhoneAuthManager.sendPasswordReset(emailToReset)
                    isSendingReset = false
                    result.onSuccess {
                        resetSuccess = true
                        resetFeedback = "Password reset link sent to ${emailToReset.trim()}."
                    }.onFailure { err ->
                        resetSuccess = false
                        resetFeedback = err.message ?: "Could not send password reset email."
                    }
                }
            },
        )
    }
}

/**
 * Multi-step "Create Your Being" onboarding for newly authenticated Google users.
 * Performs live Firestore username availability checks and atomic username reservation on completion.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateYourBeingScreen(
    suggestedDisplayName: String,
    suggestedEmail: String,
    onCheckUsername: suspend (String) -> UsernameStatus,
    onCompleteOnboarding: suspend (
        displayName: String,
        username: String,
        bio: String,
        being: DigitalBeingConfig,
    ) -> Result<Unit>,
    onSignOut: () -> Unit,
) {
    val tokens = BableThemeTokens.colors
    val scope = rememberCoroutineScope()

    var step by remember { mutableIntStateOf(0) } // 0 = Handle & Identity, 1 = Customize Being
    var displayName by remember { mutableStateOf(suggestedDisplayName.ifBlank { "" }) }
    var usernameInput by remember {
        val seed = suggestedDisplayName.lowercase().replace(Regex("[^a-z0-9]"), "")
            .take(16)
        mutableStateOf(if (seed.length >= 3) seed else "")
    }
    var bio by remember { mutableStateOf("") }
    var acceptedTerms by remember { mutableStateOf(true) }

    var usernameStatus by remember { mutableStateOf<UsernameStatus>(UsernameStatus.Idle) }
    var isSubmitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }

    // Customizable Being state
    val palettes = remember {
        listOf(
            "Lavender" to (0xFF9C86FAL to 0xFFD9CFFFL),
            "Mint" to (0xFF79CBB0L to 0xFFC5F2E2L),
            "Rose" to (0xFFF29BB3L to 0xFFFFD8E4L),
            "Sky" to (0xFF7DAEF5L to 0xFFCFE4FFL),
            "Peach" to (0xFFF7B58CL to 0xFFFFE1CCL),
        )
    }
    var bodyHex by remember { mutableStateOf(0xFF9C86FAL) }
    var auraHex by remember { mutableStateOf(0xFFD9CFFFL) }
    var accessory by remember { mutableStateOf(BeingAccessory.HALO) }
    var expression by remember { mutableStateOf(BeingExpression.HAPPY) }
    var moodLabel by remember { mutableStateOf("In sync") }

    val liveBeing = DigitalBeingConfig(
        bodyColorHex = bodyHex,
        auraColorHex = auraHex,
        accessory = accessory,
        expression = expression,
        moodLabel = moodLabel,
    )

    // Debounced live Firestore availability check whenever username changes
    LaunchedEffect(usernameInput) {
        submitError = null
        val local = UsernameValidator.validateLocally(usernameInput)
        if (local != null) {
            usernameStatus = local
            return@LaunchedEffect
        }
        usernameStatus = UsernameStatus.Checking
        delay(340)
        usernameStatus = onCheckUsername(usernameInput)
    }

    val canAdvanceFromIdentity = displayName.trim().isNotEmpty() &&
        usernameStatus is UsernameStatus.Available &&
        acceptedTerms

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = tokens.primary,
        unfocusedBorderColor = tokens.borderSubtle,
        focusedTextColor = tokens.textPrimary,
        unfocusedTextColor = tokens.textPrimary,
        focusedLabelColor = tokens.primary,
        unfocusedLabelColor = tokens.textSecondary,
        cursorColor = tokens.primary,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .bableCosmicBackdrop(alphaScale = 1.1f)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("create_your_being_screen"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Top bar with step indicator + Switch Account
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BableBrandMark(showTagline = false)
                Text(
                    text = "Switch account",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(BableRadii.pill))
                        .clickable(onClick = onSignOut)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }

            // Progress pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(2) { index ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(BableRadii.pill))
                            .background(if (index <= step) tokens.primary else tokens.borderSubtle),
                    )
                }
            }

            // Live 3D Being preview
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DigitalBeingAvatar(
                    being = liveBeing,
                    size = 98.dp,
                    animateFloat = true,
                    personalAtmosphere = true,
                )
                Text(
                    text = if (step == 0) "Create your Being" else "Shape your Digital Being",
                    style = MaterialTheme.typography.headlineSmall,
                    color = tokens.textPrimary,
                )
                Text(
                    text = if (step == 0) {
                        "Claim your globally unique @handle · Signed in as ${suggestedEmail.ifBlank { "Google Account" }}"
                    } else {
                        "Pick your shell aura, accessory, and expression before entering Bable."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            AnimatedContent(
                targetState = step,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                label = "onboarding_step",
            ) { currentStep ->
                if (currentStep == 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(BableRadii.xl))
                            .background(tokens.surface)
                            .bableLuminousEdge(cornerRadius = BableRadii.xl, active = true)
                            .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.xl))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it.take(50) },
                            label = { Text("Display name") },
                            placeholder = { Text("e.g. Sora Lin") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_display_name_input"),
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = usernameInput,
                                onValueChange = { usernameInput = it.take(30) },
                                label = { Text("Unique Bable username") },
                                prefix = { Text("@", color = tokens.primary) },
                                placeholder = { Text("your.being") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_username_input"),
                            )
                            UsernameAvailabilityBadge(status = usernameStatus)
                        }

                        OutlinedTextField(
                            value = bio,
                            onValueChange = { bio = it.take(180) },
                            label = { Text("Bio (optional)") },
                            placeholder = { Text("What are you syncing with today?") },
                            maxLines = 3,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_bio_input"),
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { acceptedTerms = !acceptedTerms },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = acceptedTerms,
                                onCheckedChange = { acceptedTerms = it },
                                colors = CheckboxDefaults.colors(checkedColor = tokens.primary),
                                modifier = Modifier.testTag("onboarding_terms_checkbox"),
                            )
                            Text(
                                text = "I agree to Bable's community terms and privacy guidelines.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary,
                            )
                        }

                        BablePillButton(
                            text = "Continue to Digital Being",
                            filled = true,
                            enabled = canAdvanceFromIdentity,
                            onClick = { step = 1 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_continue_button"),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(BableRadii.xl))
                            .background(tokens.surface)
                            .bableLuminousEdge(cornerRadius = BableRadii.xl, active = true)
                            .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.xl))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = "Shell Aura",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            palettes.forEach { (label, pair) ->
                                val selected = bodyHex == pair.first
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .bableAmbientAura(active = selected, color = Color(pair.first), spread = 8.dp)
                                        .clip(CircleShape)
                                        .background(Color(pair.first))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) tokens.textPrimary else tokens.borderSubtle,
                                            shape = CircleShape,
                                        )
                                        .clickable {
                                            bodyHex = pair.first
                                            auraHex = pair.second
                                        }
                                        .testTag("onboarding_palette_${label.lowercase()}"),
                                )
                            }
                        }

                        Text(
                            text = "Accessory",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BeingAccessory.entries.forEach { item ->
                                val selected = accessory == item
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(BableRadii.pill))
                                        .background(if (selected) tokens.primary else tokens.surfaceElevated)
                                        .border(1.dp, if (selected) tokens.primary else tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                                        .clickable { accessory = item }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) tokens.onPrimary else tokens.textPrimary,
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Expression",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BeingExpression.entries.forEach { item ->
                                val selected = expression == item
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(BableRadii.pill))
                                        .background(if (selected) tokens.primarySoft else tokens.surfaceElevated)
                                        .border(1.dp, if (selected) tokens.primary else tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
                                        .clickable { expression = item }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) tokens.primary else tokens.textPrimary,
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = moodLabel,
                            onValueChange = { moodLabel = it.take(36) },
                            label = { Text("Current vibe") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        AnimatedVisibility(visible = !submitError.isNullOrBlank()) {
                            Text(
                                text = submitError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.accentRose,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BablePillButton(
                                text = "Back",
                                filled = false,
                                enabled = !isSubmitting,
                                onClick = { step = 0 },
                                modifier = Modifier.weight(0.38f),
                            )
                            BablePillButton(
                                text = if (isSubmitting) "Creating…" else "Create Being",
                                filled = true,
                                enabled = !isSubmitting && canAdvanceFromIdentity,
                                onClick = {
                                    submitError = null
                                    isSubmitting = true
                                    scope.launch {
                                        val res = onCompleteOnboarding(
                                            displayName,
                                            usernameInput,
                                            bio,
                                            liveBeing,
                                        )
                                        isSubmitting = false
                                        res.onFailure { err ->
                                            submitError = err.message ?: "Could not reserve username. Please try again."
                                            if (err.message?.contains("taken", ignoreCase = true) == true) {
                                                step = 0
                                                usernameStatus = UsernameStatus.Taken(
                                                    UsernameValidator.normalize(usernameInput),
                                                )
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(0.62f)
                                    .testTag("create_being_submit_button"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsernameAvailabilityBadge(status: UsernameStatus) {
    val tokens = BableThemeTokens.colors
    when (status) {
        UsernameStatus.Idle -> {
            Text(
                text = "3–30 characters · letters, numbers, underscores, or periods",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textTertiary,
            )
        }
        UsernameStatus.Checking -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 1.8.dp,
                    color = tokens.primary,
                )
                Text(
                    text = "Checking availability…",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.primary,
                )
            }
        }
        is UsernameStatus.Available -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Available",
                    tint = tokens.accentMint,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "@${status.normalized} is available",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accentMint,
                )
            }
        }
        is UsernameStatus.Taken -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = "Taken",
                    tint = tokens.accentRose,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "@${status.normalized} is already taken",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accentRose,
                )
            }
        }
        is UsernameStatus.Reserved -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = "Reserved",
                    tint = tokens.accentRose,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "@${status.normalized} is reserved by Bable",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accentRose,
                )
            }
        }
        is UsernameStatus.Invalid -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = "Invalid username",
                    tint = tokens.accentRose,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = status.reason,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accentRose,
                )
            }
        }
    }
}
