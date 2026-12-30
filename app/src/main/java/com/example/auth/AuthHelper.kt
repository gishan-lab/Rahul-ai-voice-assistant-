package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "AuthHelper"

fun Context?.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

sealed interface SignInResult {
    data class Success(val user: FirebaseUser) : SignInResult
    data object Cancelled : SignInResult
    data object NoCredential : SignInResult
    data class Error(val message: String) : SignInResult
}

object AuthHelper {

    @Suppress("DiscouragedApi")
    private fun getWebClientId(context: Context): String {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        return if (resId != 0) context.getString(resId) else ""
    }

    suspend fun attemptAutoSignIn(context: Context): SignInResult {
        val activity = context.findActivity() ?: return SignInResult.NoCredential
        val serverClientId = getWebClientId(context)
        if (serverClientId.isBlank()) {
            return SignInResult.Error("Missing Web OAuth client configuration (google-services.json).")
        }

        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(serverClientId)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val credentialManager = CredentialManager.create(activity)
            val result = credentialManager.getCredential(activity, request)
            handleCredentialResponse(result)
        } catch (e: NoCredentialException) {
            Log.d(TAG, "No previously authorized Google account for silent sign-in")
            SignInResult.NoCredential
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Silent Google sign-in cancelled", e)
            SignInResult.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Silent Google sign-in skipped", e)
            SignInResult.NoCredential
        }
    }

    suspend fun signInWithGoogle(context: Context): SignInResult {
        val activity = context.findActivity()
            ?: return SignInResult.Error("Unable to open sign-in screen from current context.")
        val serverClientId = getWebClientId(context)
        if (serverClientId.isBlank()) {
            return SignInResult.Error("Missing Web OAuth client configuration (google-services.json).")
        }

        return try {
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(serverClientId)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()

            val credentialManager = CredentialManager.create(activity)
            val result = credentialManager.getCredential(activity, request)
            handleCredentialResponse(result)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In was cancelled or signing certificate mismatch occurred", e)
            SignInResult.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Interactive Google Sign-In failed", e)
            SignInResult.Error(e.localizedMessage ?: "Sign-in failed. Please try again.")
        }
    }

    private suspend fun handleCredentialResponse(result: GetCredentialResponse): SignInResult {
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleToken = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleToken.idToken, null)
            val authResult = Firebase.auth.signInWithCredential(firebaseCredential).await()
            val user = authResult.user
            return if (user != null) {
                SignInResult.Success(user)
            } else {
                SignInResult.Error("Firebase returned an empty user after sign-in.")
            }
        }
        return SignInResult.Error("Unsupported credential type returned by Google Sign-In.")
    }

    suspend fun signOutSafely(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed clearing credential state during sign-out", e)
            }
            try {
                Firebase.auth.signOut()
            } catch (e: Exception) {
                Log.w(TAG, "Failed signing out of Firebase Auth", e)
            }
        }
    }
}
