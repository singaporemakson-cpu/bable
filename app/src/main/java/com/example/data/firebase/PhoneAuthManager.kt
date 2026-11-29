package com.example.data.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.util.Patterns
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

sealed interface PhoneOtpSendOutcome {
    data class CodeSent(
        val verificationId: String,
        val resendToken: PhoneAuthProvider.ForceResendingToken,
    ) : PhoneOtpSendOutcome

    data class AutoVerified(val user: FirebaseUser) : PhoneOtpSendOutcome
    data class Error(val message: String) : PhoneOtpSendOutcome
}

sealed interface PhoneOtpVerifyOutcome {
    data class Success(val user: FirebaseUser) : PhoneOtpVerifyOutcome
    data class Error(val message: String) : PhoneOtpVerifyOutcome
}

data class PasswordStrength(
    val score: Int, // 0..4
    val label: String,
)

object AuthInputValidator {
    fun isValidEmail(input: String): Boolean {
        val trimmed = input.trim()
        return trimmed.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
    }

    fun isValidPhoneDigits(rawDigits: String): Boolean {
        val digits = rawDigits.filter { it.isDigit() }
        return digits.length in 7..15
    }

    fun formatE164(dialCode: String, rawDigits: String): String {
        val cleanDial = dialCode.trim().let { if (it.startsWith("+")) it else "+$it" }
        val digits = rawDigits.filter { it.isDigit() }
        return "$cleanDial$digits"
    }

    fun evaluatePasswordStrength(password: String): PasswordStrength {
        if (password.isEmpty()) return PasswordStrength(0, "")
        var score = 0
        if (password.length >= 8) score++
        if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
        if (password.any { it.isDigit() }) score++
        if (password.any { !it.isLetterOrDigit() }) score++
        val label = when (score) {
            0, 1 -> "Weak"
            2 -> "Fair"
            3 -> "Strong"
            else -> "Cosmic strong"
        }
        return PasswordStrength(score.coerceIn(1, 4), label)
    }
}

object PhoneAuthManager {
    private const val TAG = "PhoneAuth"

    fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    suspend fun sendVerificationCode(
        context: Context,
        e164PhoneNumber: String,
        resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    ): PhoneOtpSendOutcome {
        val activity = findActivity(context)
            ?: return PhoneOtpSendOutcome.Error("Unable to start phone verification from this context.")

        return try {
            val outcome = suspendCancellableCoroutine<PhoneOtpSendOutcome> { cont ->
                val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                    override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                        if (!cont.isActive) return
                        Firebase.auth.signInWithCredential(credential)
                            .addOnSuccessListener { result ->
                                if (cont.isActive) {
                                    val user = result.user
                                    if (user != null) {
                                        cont.resume(PhoneOtpSendOutcome.AutoVerified(user))
                                    } else {
                                        cont.resume(PhoneOtpSendOutcome.Error("Verification completed without an active user."))
                                    }
                                }
                            }
                            .addOnFailureListener { e ->
                                if (cont.isActive) {
                                    cont.resume(PhoneOtpSendOutcome.Error(friendlyAuthError(e)))
                                }
                            }
                    }

                    override fun onVerificationFailed(e: FirebaseException) {
                        Log.w(TAG, "Phone verification failed: ${e.message}", e)
                        if (cont.isActive) {
                            cont.resume(PhoneOtpSendOutcome.Error(friendlyAuthError(e)))
                        }
                    }

                    override fun onCodeSent(
                        verificationId: String,
                        token: PhoneAuthProvider.ForceResendingToken,
                    ) {
                        if (cont.isActive) {
                            cont.resume(PhoneOtpSendOutcome.CodeSent(verificationId, token))
                        }
                    }
                }

                val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
                    .setPhoneNumber(e164PhoneNumber)
                    .setTimeout(60L, TimeUnit.SECONDS)
                    .setActivity(activity)
                    .setCallbacks(callbacks)
                if (resendToken != null) {
                    builder.setForceResendingToken(resendToken)
                }
                PhoneAuthProvider.verifyPhoneNumber(builder.build())
            }
            outcome
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Phone verification error", e)
            PhoneOtpSendOutcome.Error(friendlyAuthError(e))
        }
    }

    suspend fun verifySmsCode(
        verificationId: String,
        smsCode: String,
    ): PhoneOtpVerifyOutcome {
        val cleanCode = smsCode.filter { it.isDigit() }
        if (cleanCode.length != 6) {
            return PhoneOtpVerifyOutcome.Error("Enter the 6-digit verification code.")
        }
        return try {
            val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
            val result = Firebase.auth.signInWithCredential(credential).await()
            val user = result.user
            if (user != null) {
                PhoneOtpVerifyOutcome.Success(user)
            } else {
                PhoneOtpVerifyOutcome.Error("Could not complete phone sign-in.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "SMS code verification failed: ${e.message}", e)
            PhoneOtpVerifyOutcome.Error(friendlyAuthError(e))
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        val clean = email.trim()
        if (!AuthInputValidator.isValidEmail(clean)) {
            return Result.failure(IllegalArgumentException("Enter a valid email address."))
        }
        return try {
            Firebase.auth.sendPasswordResetEmail(clean).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Password reset failed: ${e.message}", e)
            Result.failure(IllegalStateException(friendlyAuthError(e)))
        }
    }

    private fun friendlyAuthError(e: Exception): String {
        val code = (e as? FirebaseAuthException)?.errorCode
        return when (code) {
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "Enable this provider in Firebase Console (Authentication → Sign-in method) to activate it, or use Continue with Google below."
            "ERROR_INVALID_VERIFICATION_CODE" ->
                "That 6-digit code doesn't match. Please check and try again."
            "ERROR_SESSION_EXPIRED" ->
                "This verification code expired. Tap Resend code to get a new one."
            "ERROR_INVALID_PHONE_NUMBER" ->
                "Please enter a valid phone number with country code."
            "ERROR_TOO_MANY_REQUESTS" ->
                "Too many attempts right now. Please wait a moment and try again."
            else -> e.localizedMessage
                ?: "Authentication provider not yet enabled in Firebase Console. You can sign in immediately with Google below."
        }
    }
}
