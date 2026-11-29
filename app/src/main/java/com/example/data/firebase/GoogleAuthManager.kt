package com.example.data.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface AuthSessionState {
    data object Loading : AuthSessionState
    data object SignedOut : AuthSessionState
    data class SignedIn(val user: FirebaseUser) : AuthSessionState
}

sealed interface GoogleSignInOutcome {
    data class Success(val user: FirebaseUser) : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data object NoSavedCredential : GoogleSignInOutcome
    data class Error(
        val message: String,
        val sha1Fingerprint: String? = null,
    ) : GoogleSignInOutcome
}

object GoogleAuthManager {

    private const val TAG = "Auth"
    private val autoSignInAttempted = AtomicBoolean(false)
    @Volatile
    private var activeAutoSignInJob: Job? = null

    fun authStateFlow(): Flow<AuthSessionState> = callbackFlow {
        val auth = Firebase.auth
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val current = firebaseAuth.currentUser
            trySend(
                if (current != null) AuthSessionState.SignedIn(current)
                else AuthSessionState.SignedOut,
            )
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    fun registerAutoSignInJob(job: Job) {
        activeAutoSignInJob = job
    }

    /**
     * Silent returning-user sign-in using GetGoogleIdOption (strictly one option per request).
     * Only runs once per process launch and never blocks explicit user sign-in.
     */
    suspend fun attemptAutoSignIn(context: Context): GoogleSignInOutcome {
        if (Firebase.auth.currentUser != null) {
            return GoogleSignInOutcome.Success(Firebase.auth.currentUser!!)
        }
        if (!autoSignInAttempted.compareAndSet(false, true)) {
            return GoogleSignInOutcome.NoSavedCredential
        }
        val activity = context.findActivity() ?: return GoogleSignInOutcome.NoSavedCredential
        val webClientId = try {
            activity.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.w(TAG, "default_web_client_id missing during auto sign-in", e)
            return GoogleSignInOutcome.NoSavedCredential
        }
        if (webClientId.isBlank()) return GoogleSignInOutcome.NoSavedCredential

        val credentialManager = CredentialManager.create(activity)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return executeCredentialRequest(activity, credentialManager, request, isSilent = true)
    }

    /**
     * Explicit user-initiated Google Sign-In using GetSignInWithGoogleOption (strictly one option per request).
     * Cancels any in-flight silent check first so Credential Manager requests never collide,
     * and falls back cleanly to a separate single-option GetGoogleIdOption(filterByAuthorizedAccounts = false)
     * request if the device's Play Services rejects GetSignInWithGoogleOption with NoCredentialException.
     */
    suspend fun signInWithGoogle(context: Context): GoogleSignInOutcome {
        // Cancel any in-flight silent startup check so CredentialManager never collides
        activeAutoSignInJob?.cancel()
        activeAutoSignInJob = null

        val activity = context.findActivity()
        if (activity == null) {
            Log.e(TAG, "Google Sign-In requires an Activity context")
            return GoogleSignInOutcome.Error("Unable to open Google Sign-In sheet from this screen.")
        }

        val webClientId = try {
            activity.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In configuration missing: default_web_client_id not found", e)
            return GoogleSignInOutcome.Error(
                "Google Sign-In config is missing in this APK (google-services.json).",
            )
        }
        if (webClientId.isBlank()) {
            return GoogleSignInOutcome.Error("Google Sign-In Web Client ID is empty.")
        }

        val credentialManager = CredentialManager.create(activity)

        // Primary interactive request: GetSignInWithGoogleOption (strictly 1 option per request)
        val primaryOption = GetSignInWithGoogleOption.Builder(webClientId).build()
        val primaryRequest = GetCredentialRequest.Builder()
            .addCredentialOption(primaryOption)
            .build()

        val primaryResult = executeCredentialRequest(
            activity = activity,
            credentialManager = credentialManager,
            request = primaryRequest,
            isSilent = false,
        )

        // If the device returned NoCredentialException or unsupported on GetSignInWithGoogleOption,
        // retry with a separate single-option GetGoogleIdOption(filterByAuthorizedAccounts = false)
        if (primaryResult is GoogleSignInOutcome.NoSavedCredential) {
            Log.w(TAG, "Retrying interactive Google Sign-In with GetGoogleIdOption(filterByAuthorizedAccounts=false)")
            val fallbackOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(fallbackOption)
                .build()
            return executeCredentialRequest(
                activity = activity,
                credentialManager = credentialManager,
                request = fallbackRequest,
                isSilent = false,
            )
        }

        return primaryResult
    }

    private suspend fun executeCredentialRequest(
        activity: Activity,
        credentialManager: CredentialManager,
        request: GetCredentialRequest,
        isSilent: Boolean,
    ): GoogleSignInOutcome {
        return try {
            val result = credentialManager.getCredential(
                request = request,
                context = activity,
            )
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                val authResult = Firebase.auth.signInWithCredential(firebaseCredential).await()
                val user = authResult.user
                if (user != null) {
                    GoogleSignInOutcome.Success(user)
                } else {
                    GoogleSignInOutcome.Error("Sign-in did not return an authenticated account.")
                }
            } else {
                GoogleSignInOutcome.Error("Unexpected credential type received from Google.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            val raw = e.errorMessage?.toString().orEmpty().ifBlank { e.message.orEmpty() }
            Log.w(TAG, "Google Sign-In cancelled or dismissed: $raw", e)
            if (isSilent) {
                GoogleSignInOutcome.NoSavedCredential
            } else if (looksLikeDeveloperConfigMismatch(raw)) {
                val sha1 = getAppSigningSha1(activity)
                GoogleSignInOutcome.Error(
                    message = buildShaMismatchMessage(raw, sha1),
                    sha1Fingerprint = sha1,
                )
            } else {
                GoogleSignInOutcome.Cancelled
            }
        } catch (e: NoCredentialException) {
            val raw = e.errorMessage?.toString().orEmpty().ifBlank { e.message.orEmpty() }
            Log.w(TAG, "No Google credential returned: $raw", e)
            if (isSilent) {
                GoogleSignInOutcome.NoSavedCredential
            } else if (looksLikeDeveloperConfigMismatch(raw)) {
                val sha1 = getAppSigningSha1(activity)
                GoogleSignInOutcome.Error(
                    message = buildShaMismatchMessage(raw, sha1),
                    sha1Fingerprint = sha1,
                )
            } else {
                GoogleSignInOutcome.NoSavedCredential
            }
        } catch (e: GetCredentialUnsupportedException) {
            Log.e(TAG, "Credential Manager unsupported on this device", e)
            if (isSilent) {
                GoogleSignInOutcome.NoSavedCredential
            } else {
                GoogleSignInOutcome.Error(
                    "Google Play Services Credential Manager is unavailable on this device. Update Google Play Services and try again.",
                )
            }
        } catch (e: GetCredentialException) {
            val raw = e.errorMessage?.toString().orEmpty().ifBlank { e.message.orEmpty() }
            Log.e(TAG, "Credential Manager sign-in failed (${e.type}): $raw", e)
            if (isSilent) {
                GoogleSignInOutcome.NoSavedCredential
            } else if (looksLikeDeveloperConfigMismatch(raw)) {
                val sha1 = getAppSigningSha1(activity)
                GoogleSignInOutcome.Error(
                    message = buildShaMismatchMessage(raw, sha1),
                    sha1Fingerprint = sha1,
                )
            } else {
                GoogleSignInOutcome.Error(
                    raw.ifBlank { "Google Sign-In could not be completed. Check your internet and Google Play Services." },
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Google authentication failed", e)
            GoogleSignInOutcome.Error(
                e.localizedMessage ?: "Unable to connect to Bable authentication. Please try again.",
            )
        }
    }

    private fun looksLikeDeveloperConfigMismatch(message: String): Boolean {
        if (message.isBlank()) return false
        val lower = message.lowercase()
        return lower.contains("28436") ||
            lower.contains("28444") ||
            lower.contains("developer console") ||
            lower.contains("reauth failed") ||
            lower.contains("16:") ||
            lower.contains("10:") ||
            lower.contains("sha") ||
            lower.contains("fingerprint") ||
            lower.contains("not configured")
    }

    private fun buildShaMismatchMessage(raw: String, sha1: String?): String {
        val shaHint = if (!sha1.isNullOrBlank()) " (APK SHA-1: $sha1)" else ""
        return "Google Sign-In was rejected by Google Play Services$shaHint. Install the APK built with the registered debug.keystore or add this SHA-1 in Firebase Console. Details: $raw"
    }

    @Suppress("DEPRECATION")
    private fun getAppSigningSha1(context: Context): String? = runCatching {
        val pm = context.packageManager
        val pkg = context.packageName
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
            info.signingInfo?.apkContentsSigners
        } else {
            pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures
        }
        val certBytes = signatures?.firstOrNull()?.toByteArray() ?: return@runCatching null
        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        digest.joinToString(":") { "%02X".format(it) }
    }.getOrNull()

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            autoSignInAttempted.set(false)
            activeAutoSignInJob?.cancel()
            activeAutoSignInJob = null
            runCatching {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            }.onFailure { e ->
                Log.w(TAG, "Clearing Credential Manager state failed during sign-out", e)
            }
            Firebase.auth.signOut()
        }
    }
}
