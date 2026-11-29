package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.firebase.AuthInputValidator
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableAmbientAura
import com.example.ui.theme.bableInteractiveLight
import com.example.ui.theme.bableLuminousEdge
import kotlinx.coroutines.delay

enum class AuthMode(val label: String) {
    LOG_IN("Log In"),
    SIGN_UP("Sign Up"),
}

enum class AuthChannel(val loginLabel: String, val signupLabel: String) {
    EMAIL_OR_USERNAME("Username / Email", "Email"),
    PHONE_CODE("Phone Code", "Phone"),
}

data class CountryDialCode(
    val name: String,
    val iso: String,
    val dialCode: String,
)

val DEFAULT_DIAL_CODES = listOf(
    CountryDialCode("Singapore", "SG", "+65"),
    CountryDialCode("United States", "US", "+1"),
    CountryDialCode("United Kingdom", "GB", "+44"),
    CountryDialCode("India", "IN", "+91"),
    CountryDialCode("Bangladesh", "BD", "+880"),
    CountryDialCode("Australia", "AU", "+61"),
    CountryDialCode("Canada", "CA", "+1"),
    CountryDialCode("Japan", "JP", "+81"),
    CountryDialCode("South Korea", "KR", "+82"),
    CountryDialCode("Malaysia", "MY", "+60"),
    CountryDialCode("Indonesia", "ID", "+62"),
    CountryDialCode("Philippines", "PH", "+63"),
    CountryDialCode("Germany", "DE", "+49"),
    CountryDialCode("France", "FR", "+33"),
)

enum class AuthBannerTone {
    ERROR,
    INFO,
    SUCCESS,
}

@Composable
fun AuthModeSegmentedControl(
    selectedMode: AuthMode,
    onSelectMode: (AuthMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BableRadii.pill))
            .background(tokens.surfaceElevated)
            .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AuthMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val bgColor by animateColorAsState(
                targetValue = if (selected) tokens.primary else Color.Transparent,
                animationSpec = tween(180),
                label = "auth_mode_bg",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(BableRadii.pill))
                    .background(bgColor)
                    .clickable { onSelectMode(mode) }
                    .testTag("auth_mode_${mode.name.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) tokens.onPrimary else tokens.textSecondary,
                )
            }
        }
    }
}

@Composable
fun AuthChannelTabs(
    mode: AuthMode,
    selectedChannel: AuthChannel,
    onSelectChannel: (AuthChannel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AuthChannel.entries.forEach { channel ->
            val selected = channel == selectedChannel
            val label = if (mode == AuthMode.LOG_IN) channel.loginLabel else channel.signupLabel
            val icon = if (channel == AuthChannel.EMAIL_OR_USERNAME) {
                if (mode == AuthMode.LOG_IN) Icons.Outlined.AlternateEmail else Icons.Outlined.Email
            } else {
                Icons.Outlined.Phone
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .bableInteractiveLight(
                        glowColor = tokens.primary,
                        pressedScale = 0.97f,
                        restingGlowAlpha = if (selected) 0.14f else 0f,
                        spread = 8.dp,
                    )
                    .clip(RoundedCornerShape(BableRadii.md))
                    .background(if (selected) tokens.primarySoft else tokens.surfaceElevated)
                    .bableLuminousEdge(cornerRadius = BableRadii.md, active = selected)
                    .border(
                        width = 1.dp,
                        color = if (selected) tokens.primary else tokens.borderSubtle,
                        shape = RoundedCornerShape(BableRadii.md),
                    )
                    .clickable { onSelectChannel(channel) }
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .testTag("auth_channel_${channel.name.lowercase()}"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) tokens.primary else tokens.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) tokens.primary else tokens.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun BableAuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    prefixText: String? = null,
    errorText: String? = null,
    helperText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    testTag: String = "",
) {
    val tokens = BableThemeTokens.colors
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = tokens.primary,
        unfocusedBorderColor = tokens.borderSubtle,
        errorBorderColor = tokens.accentRose,
        focusedTextColor = tokens.textPrimary,
        unfocusedTextColor = tokens.textPrimary,
        focusedLabelColor = tokens.primary,
        unfocusedLabelColor = tokens.textSecondary,
        cursorColor = tokens.primary,
        focusedLeadingIconColor = tokens.primary,
        unfocusedLeadingIconColor = tokens.textSecondary,
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = { Text(placeholder, color = tokens.textTertiary) },
            leadingIcon = {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                )
            },
            prefix = prefixText?.let { p ->
                { Text(p, color = tokens.primary, fontWeight = FontWeight.Medium) }
            },
            isError = !errorText.isNullOrBlank(),
            singleLine = true,
            shape = RoundedCornerShape(BableRadii.md),
            colors = fieldColors,
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = imeAction,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        )
        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.accentRose,
                modifier = Modifier.padding(start = 4.dp),
            )
        } else if (!helperText.isNullOrBlank()) {
            Text(
                text = helperText,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textTertiary,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
fun BablePasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    showStrengthMeter: Boolean = false,
    errorText: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    testTag: String = "auth_password_input",
) {
    val tokens = BableThemeTokens.colors
    var passwordVisible by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = tokens.primary,
        unfocusedBorderColor = tokens.borderSubtle,
        errorBorderColor = tokens.accentRose,
        focusedTextColor = tokens.textPrimary,
        unfocusedTextColor = tokens.textPrimary,
        focusedLabelColor = tokens.primary,
        unfocusedLabelColor = tokens.textSecondary,
        cursorColor = tokens.primary,
        focusedLeadingIconColor = tokens.primary,
        unfocusedLeadingIconColor = tokens.textSecondary,
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = { Text(placeholder, color = tokens.textTertiary) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                )
            },
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                        tint = tokens.textSecondary,
                    )
                }
            },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            isError = !errorText.isNullOrBlank(),
            singleLine = true,
            shape = RoundedCornerShape(BableRadii.md),
            colors = fieldColors,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = imeAction,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        )

        if (showStrengthMeter && value.isNotEmpty()) {
            PasswordStrengthMeter(password = value)
        }

        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.accentRose,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
fun PasswordStrengthMeter(password: String) {
    val tokens = BableThemeTokens.colors
    val strength = remember(password) { AuthInputValidator.evaluatePasswordStrength(password) }
    val activeColor = when (strength.score) {
        1 -> tokens.accentRose
        2 -> Color(0xFFE9A958)
        3 -> tokens.primary
        else -> tokens.accentMint
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (bar in 1..4) {
                val filled = bar <= strength.score
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(BableRadii.pill))
                        .background(if (filled) activeColor else tokens.borderSubtle),
                )
            }
        }
        Text(
            text = "Password strength: ${strength.label}",
            style = MaterialTheme.typography.labelSmall,
            color = activeColor,
        )
    }
}

@Composable
fun CountryDialCodePhoneField(
    selectedCountry: CountryDialCode,
    onSelectCountry: (CountryDialCode) -> Unit,
    phoneDigits: String,
    onPhoneDigitsChange: (String) -> Unit,
    errorText: String? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    var showCountryPicker by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = tokens.primary,
        unfocusedBorderColor = tokens.borderSubtle,
        errorBorderColor = tokens.accentRose,
        focusedTextColor = tokens.textPrimary,
        unfocusedTextColor = tokens.textPrimary,
        focusedLabelColor = tokens.primary,
        unfocusedLabelColor = tokens.textSecondary,
        cursorColor = tokens.primary,
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(BableRadii.md))
                    .background(tokens.surfaceElevated)
                    .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.md))
                    .clickable { showCountryPicker = true }
                    .padding(horizontal = 12.dp)
                    .testTag("auth_country_code_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${selectedCountry.iso} ${selectedCountry.dialCode}",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.textPrimary,
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Choose country dial code",
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }

            OutlinedTextField(
                value = phoneDigits,
                onValueChange = { next -> onPhoneDigitsChange(next.filter { it.isDigit() || it == ' ' || it == '-' }.take(18)) },
                label = { Text("Phone number") },
                placeholder = { Text("8123 4567", color = tokens.textTertiary) },
                isError = !errorText.isNullOrBlank(),
                singleLine = true,
                shape = RoundedCornerShape(BableRadii.md),
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("auth_phone_input"),
            )
        }

        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.accentRose,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }

    if (showCountryPicker) {
        AlertDialog(
            onDismissRequest = { showCountryPicker = false },
            containerColor = tokens.surface,
            title = {
                Text(
                    text = "Select Country Code",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary,
                )
            },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(DEFAULT_DIAL_CODES, key = { "${it.iso}_${it.dialCode}" }) { country ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectCountry(country)
                                    showCountryPicker = false
                                }
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${country.name} (${country.iso})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textPrimary,
                            )
                            Text(
                                text = country.dialCode,
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.primary,
                            )
                        }
                        HorizontalDivider(thickness = 0.6.dp, color = tokens.borderSubtle)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCountryPicker = false }) {
                    Text("Close", color = tokens.primary)
                }
            },
        )
    }
}

@Composable
fun OtpCodeVerificationSection(
    destinationLabel: String,
    code: String,
    onCodeChange: (String) -> Unit,
    isVerifying: Boolean,
    onVerifyClick: () -> Unit,
    onResendClick: () -> Unit,
    onChangeNumberClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    var resendCooldown by remember(destinationLabel) { mutableIntStateOf(60) }

    LaunchedEffect(resendCooldown) {
        if (resendCooldown > 0) {
            delay(1000)
            resendCooldown--
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Enter 6-digit verification code",
            style = MaterialTheme.typography.titleSmall,
            color = tokens.textPrimary,
        )
        Text(
            text = "Sent to $destinationLabel",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
            textAlign = TextAlign.Center,
        )

        // Single accessible BasicTextField overlaid cleanly onto 6 luminous digit cells
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            BasicTextField(
                value = code,
                onValueChange = { next ->
                    onCodeChange(next.filter { it.isDigit() }.take(6))
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Done,
                ),
                cursorBrush = SolidColor(Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .alpha(0.01f)
                    .testTag("auth_otp_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (index in 0 until 6) {
                    val char = code.getOrNull(index)?.toString().orEmpty()
                    val isFocusedCell = index == code.length.coerceAtMost(5)
                    val isFilled = char.isNotEmpty()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .bableAmbientAura(
                                active = isFocusedCell,
                                color = tokens.primary,
                                spread = 6.dp,
                                alphaMultiplier = 0.55f,
                            )
                            .clip(RoundedCornerShape(BableRadii.md))
                            .background(if (isFilled) tokens.primarySoft else tokens.surfaceElevated)
                            .border(
                                width = if (isFocusedCell) 1.6.dp else 1.dp,
                                color = if (isFocusedCell || isFilled) tokens.primary else tokens.borderSubtle,
                                shape = RoundedCornerShape(BableRadii.md),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = char,
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.textPrimary,
                        )
                    }
                }
            }
        }

        BablePillButton(
            text = if (isVerifying) "Verifying…" else "Verify Code",
            filled = true,
            enabled = code.length == 6 && !isVerifying,
            onClick = onVerifyClick,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_verify_code_button"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Change number",
                style = MaterialTheme.typography.labelMedium,
                color = tokens.textSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(BableRadii.pill))
                    .clickable(onClick = onChangeNumberClick)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
            Text(
                text = if (resendCooldown > 0) "Resend in ${resendCooldown}s" else "Resend code",
                style = MaterialTheme.typography.labelMedium,
                color = if (resendCooldown > 0) tokens.textTertiary else tokens.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(BableRadii.pill))
                    .clickable(enabled = resendCooldown == 0 && !isVerifying) {
                        resendCooldown = 60
                        onResendClick()
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("auth_resend_code_button"),
            )
        }
    }
}

@Composable
fun AuthStatusBanner(
    message: String?,
    tone: AuthBannerTone,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    AnimatedVisibility(visible = !message.isNullOrBlank(), modifier = modifier) {
        val bg = when (tone) {
            AuthBannerTone.ERROR -> tokens.accentRoseSoft.copy(alpha = 0.45f)
            AuthBannerTone.SUCCESS -> tokens.accentMint.copy(alpha = 0.16f)
            AuthBannerTone.INFO -> tokens.primarySoft.copy(alpha = 0.55f)
        }
        val tint = when (tone) {
            AuthBannerTone.ERROR -> tokens.accentRose
            AuthBannerTone.SUCCESS -> tokens.accentMint
            AuthBannerTone.INFO -> tokens.primary
        }
        val icon = when (tone) {
            AuthBannerTone.ERROR -> Icons.Rounded.ErrorOutline
            AuthBannerTone.SUCCESS -> Icons.Rounded.CheckCircle
            AuthBannerTone.INFO -> Icons.Rounded.Info
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(BableRadii.md))
                .background(bg)
                .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(BableRadii.md))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp),
            )
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textPrimary,
            )
        }
    }
}

@Composable
fun AuthDividerWithOr(modifier: Modifier = Modifier) {
    val tokens = BableThemeTokens.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.8.dp, color = tokens.borderSubtle)
        Text(
            text = "or continue with",
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textTertiary,
        )
        HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.8.dp, color = tokens.borderSubtle)
    }
}

@Composable
fun GoogleSignInPrimaryButton(
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .bableInteractiveLight(
                glowColor = tokens.primary,
                pressedScale = 0.97f,
                restingGlowAlpha = 0.2f,
                spread = 14.dp,
            )
            .testTag("google_sign_in_button")
            .clip(RoundedCornerShape(BableRadii.pill))
            .background(tokens.surfaceElevated)
            .bableLuminousEdge(cornerRadius = BableRadii.pill, active = true)
            .border(1.2.dp, tokens.primary.copy(alpha = 0.5f), RoundedCornerShape(BableRadii.pill))
            .clickable(enabled = !isLoading, onClick = onClick)
            .padding(vertical = 13.dp, horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = tokens.primary,
                )
                Text(
                    text = "Syncing with Google…",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.textPrimary,
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(0.6.dp, tokens.borderSubtle, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "G",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF4285F4),
                    )
                }
                Text(
                    text = "Continue with Google",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.textPrimary,
                )
            }
        }
    }
}

@Composable
fun ForgotPasswordDialog(
    initialEmail: String,
    isSending: Boolean,
    feedbackMessage: String?,
    feedbackSuccess: Boolean,
    onDismiss: () -> Unit,
    onSendReset: (String) -> Unit,
) {
    val tokens = BableThemeTokens.colors
    var email by remember(initialEmail) { mutableStateOf(initialEmail) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Text(
                text = "Reset Password",
                style = MaterialTheme.typography.titleMedium,
                color = tokens.textPrimary,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Enter your Bable account email and we'll send a password reset link via Firebase Authentication.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                )
                BableAuthTextField(
                    value = email,
                    onValueChange = { email = it.take(120) },
                    label = "Email address",
                    placeholder = "you@example.com",
                    leadingIcon = Icons.Outlined.Email,
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done,
                    testTag = "forgot_password_email_input",
                )
                AuthStatusBanner(
                    message = feedbackMessage,
                    tone = if (feedbackSuccess) AuthBannerTone.SUCCESS else AuthBannerTone.ERROR,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSending && email.isNotBlank(),
                onClick = { onSendReset(email) },
                modifier = Modifier.testTag("forgot_password_send_button"),
            ) {
                Text(
                    text = if (isSending) "Sending…" else "Send Reset Link",
                    color = tokens.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = tokens.textSecondary)
            }
        },
    )
}
