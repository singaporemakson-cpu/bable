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
import com.example.ui.components.AuthChannel
import com.example.ui.components.AuthChannelTabs
import com.example.ui.components.AuthDividerWithOr
import com.example.ui.components.AuthMode
import com.example.ui.components.AuthModeSegmentedControl
import com.example.ui.components.AuthStatusBanner
import com.example.ui.components.BableAuthTextField
import com.example.ui.components.BableBrandMark
import com.example.ui.components.BablePasswordField
import com.example.ui.components.BablePillButton
import com.example.ui.components.CountryDialCodePhoneField
import com.example.ui.components.DEFAULT_DIAL_CODES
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

/**
 * Full Bable Authentication Experience:
 * - Log In: Username / Email + Password, Phone + 6-digit SMS Code, Forgot Password reset
 * - Sign Up: Email + Password + Unique Handle, or Phone + 6-digit SMS Code
 * - Always-available Google Sign-In via Jetpack Credential Manager (GetSignInWithGoogleOption)
 */
@Composable
fun BableAuthScreen() {
    val tokens = BableThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var authMode by remember { mutableStateOf(AuthMode.LOG_IN) }
    var authChannel by remember { mutableStateOf(AuthChannel.EMAIL_OR_USERNAME) }

    // Form field states
    var loginIdentifier by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }

    var signupDisplayName by remember { mutableStateOf("") }
    var signupUsername by remember { mutableStateOf("") }
    var signupEmail by remember { mutableStateOf("") }
    var signupPassword by remember { mutableStateOf("") }
    var signupConfirmPassword by remember { mutableStateOf("") }
    var acceptedTerms by remember { mutableStateOf(true) }

    // Phone & 6-digit OTP verification state
    var selectedCountry by remember { mutableStateOf(DEFAULT_DIAL_CODES.first()) }
    var phoneDigits by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var isOtpStep by remember { mutableStateOf(false) }

    // Inline field validation & status banners
    var fieldError by remember { mutableStateOf<String?>(null) }
    var bannerMessage by remember { mutableStateOf<String?>(null) }
    var bannerTone by remember { mutableStateOf(AuthBannerTone.INFO) }

    var isPrimaryBusy by remember { mutableStateOf(false) }
    var isGoogleBusy by remember { mutableStateOf(false) }

    // Forgot password dialog state
    var showForgotDialog by remember { mutableStateOf(false) }
    var isSendingReset by remember { mutableStateOf(false) }
    var resetFeedback by remember { mutableStateOf<String?>(null) }
    var resetSuccess by remember { mutableStateOf(false) }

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

    // Attempt silent returning-user sign-in once on launch (GetGoogleIdOption)
    LaunchedEffect(Unit) {
        GoogleAuthManager.attemptAutoSignIn(context)
    }

    fun clearErrors() {
        fieldError = null
        bannerMessage = null
    }

    fun sendPhoneOtp(forceResend: Boolean) {
        clearErrors()
        if (!AuthInputValidator.isValidPhoneDigits(phoneDigits)) {
            fieldError = "phone"
            bannerTone = AuthBannerTone.ERROR
            bannerMessage = "Enter a valid phone number (7–15 digits)."
            return
        }
        if (authMode == AuthMode.SIGN_UP && !acceptedTerms) {
            bannerTone = AuthBannerTone.ERROR
            bannerMessage = "Please accept Bable's terms and privacy policy to continue."
            return
        }
        val e164 = AuthInputValidator.formatE164(selectedCountry.dialCode, phoneDigits)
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

    fun submitEmailOrUsernameForm() {
        clearErrors()
        if (authMode == AuthMode.LOG_IN) {
            val trimmedId = loginIdentifier.trim()
            val isEmail = trimmedId.contains("@") && AuthInputValidator.isValidEmail(trimmedId)
            val isUsername = !trimmedId.contains("@") && UsernameValidator.validateLocally(trimmedId) == null
            if (!isEmail && !isUsername) {
                fieldError = "identifier"
                bannerTone = AuthBannerTone.ERROR
                bannerMessage = "Enter a valid @username or email address."
                return
            }
            if (loginPassword.length < 6) {
                fieldError = "password"
                bannerTone = AuthBannerTone.ERROR
                bannerMessage = "Enter your password (at least 6 characters)."
                return
            }
            bannerTone = AuthBannerTone.INFO
            bannerMessage = if (isUsername) {
                "Enable Email/Password in Firebase Console and connect your @username lookup function to activate password login, or tap Continue with Google below."
            } else {
                "Enable Email/Password in Firebase Console (Authentication → Sign-in method) to activate email login, or tap Continue with Google below."
            }
        } else {
            val cleanName = signupDisplayName.trim()
            if (cleanName.length < 2) {
                fieldError = "displayName"
                bannerTone = AuthBannerTone.ERROR
                bannerMessage = "Enter your display name (at least 2 characters)."
                return
            }
            val usernameCheck = UsernameValidator.validateLocally(signupUsername)
            if (usernameCheck != null) {
                fieldError = "username"
                bannerTone = AuthBannerTone.ERROR
                bannerMessage = when (usernameCheck) {
                    is UsernameStatus.Reserved -> "@${usernameCheck.normalized} is reserved by Bable."
                    is UsernameStatus.Invalid -> usernameCheck.reason
                    else -> "Choose a valid unique @username."
                }
                return
            }
            if (!AuthInputValidator.isValidEmail(signupEmail)) {
                fieldError = "email"
                bannerTone = AuthBannerTone.ERROR
                bannerMessage = "Enter a valid email address."
                return
            }
            if (signupPassword.length < 8) {
                fieldError = "password"
                bannerTone = AuthBannerTone.ERROR
                bannerMessage = "Use at least 8 characters for your password."
                return
            }
            if (signupPassword != signupConfirmPassword) {
                fieldError = "confirmPassword"
                bannerTone = AuthBannerTone.ERROR
                bannerMessage = "Passwords do not match."
                return
            }
            if (!acceptedTerms) {
                bannerTone = AuthBannerTone.ERROR
                bannerMessage = "Please accept Bable's terms and privacy policy."
                return
            }
            bannerTone = AuthBannerTone.INFO
            bannerMessage = "Form validated! Enable Email/Password in Firebase Console (Authentication → Sign-in method) to complete email registration, or tap Continue with Google below to create @${UsernameValidator.normalize(signupUsername)} now."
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
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header: Compact floating Digital Being + Brand Mark
            DigitalBeingAvatar(
                being = previewBeing,
                size = 86.dp,
                animateFloat = true,
                personalAtmosphere = true,
            )
            BableBrandMark(showTagline = true)

            // Main Luminous Auth Card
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
                AuthModeSegmentedControl(
                    selectedMode = authMode,
                    onSelectMode = { next ->
                        authMode = next
                        isOtpStep = false
                        clearErrors()
                    },
                )

                AuthChannelTabs(
                    mode = authMode,
                    selectedChannel = authChannel,
                    onSelectChannel = { next ->
                        authChannel = next
                        isOtpStep = false
                        clearErrors()
                    },
                )

                AnimatedContent(
                    targetState = Triple(authMode, authChannel, isOtpStep),
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                    label = "auth_form_transition",
                ) { (mode, channel, otpActive) ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when {
                            // 6-digit SMS Verification Code Step (shared by Phone Login & Phone Signup)
                            channel == AuthChannel.PHONE_CODE && otpActive -> {
                                OtpCodeVerificationSection(
                                    destinationLabel = AuthInputValidator.formatE164(
                                        selectedCountry.dialCode,
                                        phoneDigits,
                                    ),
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
                            }

                            // LOG IN — Username or Email + Password
                            mode == AuthMode.LOG_IN && channel == AuthChannel.EMAIL_OR_USERNAME -> {
                                BableAuthTextField(
                                    value = loginIdentifier,
                                    onValueChange = {
                                        loginIdentifier = it.take(120)
                                        if (fieldError == "identifier") fieldError = null
                                    },
                                    label = "Username or email",
                                    placeholder = "@your.being or you@example.com",
                                    leadingIcon = Icons.Outlined.AlternateEmail,
                                    errorText = if (fieldError == "identifier") "Enter a valid @username or email" else null,
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next,
                                    testTag = "auth_identifier_input",
                                )

                                BablePasswordField(
                                    value = loginPassword,
                                    onValueChange = {
                                        loginPassword = it.take(64)
                                        if (fieldError == "password") fieldError = null
                                    },
                                    label = "Password",
                                    placeholder = "Enter your password",
                                    errorText = if (fieldError == "password") "Password must be at least 6 characters" else null,
                                    imeAction = ImeAction.Done,
                                    testTag = "auth_password_input",
                                )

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
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                            .testTag("auth_forgot_password_button"),
                                    )
                                }

                                BablePillButton(
                                    text = "Log In",
                                    filled = true,
                                    enabled = !isPrimaryBusy,
                                    onClick = { submitEmailOrUsernameForm() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_submit_button"),
                                )
                            }

                            // LOG IN — Phone + Verification Code
                            mode == AuthMode.LOG_IN && channel == AuthChannel.PHONE_CODE -> {
                                CountryDialCodePhoneField(
                                    selectedCountry = selectedCountry,
                                    onSelectCountry = { selectedCountry = it },
                                    phoneDigits = phoneDigits,
                                    onPhoneDigitsChange = {
                                        phoneDigits = it
                                        if (fieldError == "phone") fieldError = null
                                    },
                                    errorText = if (fieldError == "phone") "Enter a valid phone number" else null,
                                )
                                Text(
                                    text = "We'll send a one-time 6-digit verification code via SMS to sign you in.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                )
                                BablePillButton(
                                    text = if (isPrimaryBusy) "Sending code…" else "Send Verification Code",
                                    filled = true,
                                    enabled = !isPrimaryBusy,
                                    onClick = { sendPhoneOtp(forceResend = false) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_send_code_button"),
                                )
                            }

                            // SIGN UP — Email + Username + Password
                            mode == AuthMode.SIGN_UP && channel == AuthChannel.EMAIL_OR_USERNAME -> {
                                val localHandleState = remember(signupUsername) {
                                    UsernameValidator.validateLocally(signupUsername)
                                }
                                BableAuthTextField(
                                    value = signupDisplayName,
                                    onValueChange = {
                                        signupDisplayName = it.take(50)
                                        if (fieldError == "displayName") fieldError = null
                                    },
                                    label = "Display name",
                                    placeholder = "e.g. Sora Lin",
                                    leadingIcon = Icons.Outlined.Person,
                                    errorText = if (fieldError == "displayName") "Enter at least 2 characters" else null,
                                    testTag = "auth_signup_name_input",
                                )

                                BableAuthTextField(
                                    value = signupUsername,
                                    onValueChange = {
                                        signupUsername = it.take(30)
                                        if (fieldError == "username") fieldError = null
                                    },
                                    label = "Unique username",
                                    placeholder = "your.being",
                                    leadingIcon = Icons.Outlined.AlternateEmail,
                                    prefixText = "@",
                                    errorText = when {
                                        fieldError == "username" && localHandleState is UsernameStatus.Invalid ->
                                            localHandleState.reason
                                        fieldError == "username" && localHandleState is UsernameStatus.Reserved ->
                                            "@${localHandleState.normalized} is reserved"
                                        fieldError == "username" -> "Choose a valid username"
                                        else -> null
                                    },
                                    helperText = if (signupUsername.isNotBlank() && localHandleState == null) {
                                        "@${UsernameValidator.normalize(signupUsername)} format looks great"
                                    } else {
                                        "3–30 chars · letters, numbers, underscores, or periods"
                                    },
                                    testTag = "auth_signup_username_input",
                                )

                                BableAuthTextField(
                                    value = signupEmail,
                                    onValueChange = {
                                        signupEmail = it.take(120)
                                        if (fieldError == "email") fieldError = null
                                    },
                                    label = "Email address",
                                    placeholder = "you@example.com",
                                    leadingIcon = Icons.Outlined.Email,
                                    errorText = if (fieldError == "email") "Enter a valid email address" else null,
                                    keyboardType = KeyboardType.Email,
                                    testTag = "auth_email_input",
                                )

                                BablePasswordField(
                                    value = signupPassword,
                                    onValueChange = {
                                        signupPassword = it.take(64)
                                        if (fieldError == "password") fieldError = null
                                    },
                                    label = "Password",
                                    placeholder = "At least 8 characters",
                                    showStrengthMeter = true,
                                    errorText = if (fieldError == "password") "Use at least 8 characters" else null,
                                    imeAction = ImeAction.Next,
                                    testTag = "auth_password_input",
                                )

                                BablePasswordField(
                                    value = signupConfirmPassword,
                                    onValueChange = {
                                        signupConfirmPassword = it.take(64)
                                        if (fieldError == "confirmPassword") fieldError = null
                                    },
                                    label = "Confirm password",
                                    placeholder = "Re-enter password",
                                    errorText = if (fieldError == "confirmPassword") "Passwords do not match" else null,
                                    imeAction = ImeAction.Done,
                                    testTag = "auth_confirm_password_input",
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
                                        modifier = Modifier.testTag("auth_terms_checkbox"),
                                    )
                                    Text(
                                        text = "I accept Bable's Terms & Privacy Policy.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary,
                                    )
                                }

                                BablePillButton(
                                    text = "Create Account",
                                    filled = true,
                                    enabled = !isPrimaryBusy,
                                    onClick = { submitEmailOrUsernameForm() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_submit_button"),
                                )
                            }

                            // SIGN UP — Phone + Verification Code
                            else -> {
                                BableAuthTextField(
                                    value = signupDisplayName,
                                    onValueChange = { signupDisplayName = it.take(50) },
                                    label = "Display name",
                                    placeholder = "e.g. Sora Lin",
                                    leadingIcon = Icons.Outlined.Person,
                                    testTag = "auth_signup_phone_name_input",
                                )
                                CountryDialCodePhoneField(
                                    selectedCountry = selectedCountry,
                                    onSelectCountry = { selectedCountry = it },
                                    phoneDigits = phoneDigits,
                                    onPhoneDigitsChange = {
                                        phoneDigits = it
                                        if (fieldError == "phone") fieldError = null
                                    },
                                    errorText = if (fieldError == "phone") "Enter a valid phone number" else null,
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
                                        modifier = Modifier.testTag("auth_phone_terms_checkbox"),
                                    )
                                    Text(
                                        text = "I accept Bable's Terms & Privacy Policy.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary,
                                    )
                                }
                                BablePillButton(
                                    text = if (isPrimaryBusy) "Sending code…" else "Send Verification Code",
                                    filled = true,
                                    enabled = !isPrimaryBusy,
                                    onClick = { sendPhoneOtp(forceResend = false) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_send_code_button"),
                                )
                            }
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

                Text(
                    text = "Protected by Firebase Authentication & real-time Cloud Firestore security rules.",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showForgotDialog) {
        val prefillEmail = if (loginIdentifier.contains("@")) loginIdentifier.trim() else ""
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
