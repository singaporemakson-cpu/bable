package com.example.data.firebase

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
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
import kotlinx.coroutines.CancellationException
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
    data class Error(val message: String) : GoogleSignInOutcome
}

object GoogleAuthManager {

    private const val TAG = "Auth"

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

    /**
     * Silent returning-user sign-in using GetGoogleIdOption (strictly one option per request).
     */
    suspend fun attemptAutoSignIn(activityContext: Context): GoogleSignInOutcome {
        val webClientId = try {
            activityContext.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.w(TAG, "default_web_client_id missing during auto sign-in", e)
            return GoogleSignInOutcome.NoSavedCredential
        }
        val credentialManager = CredentialManager.create(activityContext)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return executeCredentialRequest(activityContext, credentialManager, request, isSilent = true)
    }

    /**
     * Explicit user-initiated Google Sign-In using GetSignInWithGoogleOption (strictly one option per request).
     */
    suspend fun signInWithGoogle(activityContext: Context): GoogleSignInOutcome {
        val webClientId = try {
            activityContext.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In configuration missing: default_web_client_id not found", e)
            return GoogleSignInOutcome.Error("Google Sign-In configuration missing (google-services.json).")
        }
        val credentialManager = CredentialManager.create(activityContext)
        val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return executeCredentialRequest(activityContext, credentialManager, request, isSilent = false)
    }

    private suspend fun executeCredentialRequest(
        activityContext: Context,
        credentialManager: CredentialManager,
        request: GetCredentialRequest,
        isSilent: Boolean,
    ): GoogleSignInOutcome {
        return try {
            val result = credentialManager.getCredential(
                request = request,
                context = activityContext,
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
                GoogleSignInOutcome.Error("Unexpected credential type received.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google sign-in cancelled by user", e)
            GoogleSignInOutcome.Cancelled
        } catch (e: NoCredentialException) {
            if (!isSilent) {
                Log.w(TAG, "No Google credentials available on device", e)
                GoogleSignInOutcome.Error("No Google account found on this device. Add a Google account in Android Settings to continue.")
            } else {
                GoogleSignInOutcome.NoSavedCredential
            }
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Credential Manager sign-in failed", e)
            if (isSilent) {
                GoogleSignInOutcome.NoSavedCredential
            } else {
                GoogleSignInOutcome.Error(e.errorMessage?.toString() ?: "Google Sign-In could not be completed. Please try again.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Google authentication failed", e)
            GoogleSignInOutcome.Error(e.localizedMessage ?: "Unable to connect to Bable authentication.")
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            runCatching {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            }.onFailure { e ->
                Log.w(TAG, "Clearing Credential Manager state failed during sign-out", e)
            }
            Firebase.auth.signOut()
        }
    }
}
