package com.ba.notebook.settings

import android.app.Activity
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

class GoogleCredentialManagerSignIn(
    private val credentialManager: CredentialManager,
    private val webClientId: String
) {

    private var isCancelled = false

    suspend fun getIdTokenForSignIn(activity: Activity): String {
        return getIdToken(activity, autoSelectEnabled = false)
    }

    suspend fun getIdTokenForDeleteAccount(activity: Activity): String {
        return getIdToken(activity, autoSelectEnabled = true)
    }

    private suspend fun getIdToken(
        activity: Activity,
        autoSelectEnabled: Boolean
    ): String {

        if (isCancelled) {
            Log.w("GoogleCredentialManager", "Credential selection was cancelled previously, not retrying.")
            return ""
        }

        val clientId = webClientId.trim()
        if (clientId.isBlank()) {
            Log.e("GoogleCredentialManager", "Web client ID is blank.")
            return ""
        }

        Log.d(
            "GoogleCredentialManager",
            "Attempting to retrieve ID token. autoSelectEnabled=$autoSelectEnabled"
        )

        var tokenFromAuthorized = ""
        try {
            tokenFromAuthorized = getIdTokenInternal(
                activity = activity,
                clientId = clientId,
                filterByAuthorizedAccounts = true,
                autoSelectEnabled = autoSelectEnabled
            )
        } catch (e: NoCredentialException) {
            Log.w("GoogleCredentialManager", "No credentials found in authorized accounts.")
        }

        if (tokenFromAuthorized.isNotBlank()) {
            Log.d("GoogleCredentialManager", "ID token retrieved from authorized accounts.")
            return tokenFromAuthorized
        }

        Log.d("GoogleCredentialManager", "No authorized accounts found, trying all accounts.")


        return try {
            getIdTokenInternal(
                activity = activity,
                clientId = clientId,
                filterByAuthorizedAccounts = false,
                autoSelectEnabled = autoSelectEnabled
            )
        } catch (e: GetCredentialCancellationException) {
            Log.w("GoogleCredentialManager", "User canceled credential selection.")
            isCancelled = true
            ""
        } catch (e: GetCredentialCustomException) {

            Log.e("GoogleCredentialManager", "CredentialManager custom error: ${e.type}", e)
            ""
        } catch (e: GetCredentialException) {

            Log.e("GoogleCredentialManager", "CredentialManager getCredential failed", e)
            ""
        }
    }

    private suspend fun getIdTokenInternal(
        activity: Activity,
        clientId: String,
        filterByAuthorizedAccounts: Boolean,
        autoSelectEnabled: Boolean
    ): String {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(clientId)
            .setFilterByAuthorizedAccounts(filterByAuthorizedAccounts)
            .setAutoSelectEnabled(autoSelectEnabled)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        Log.d(
            "GoogleCredentialManager",
            "Requesting credentials. filterByAuthorizedAccounts=$filterByAuthorizedAccounts, autoSelectEnabled=$autoSelectEnabled"
        )

        val result = credentialManager.getCredential(
            request = request,
            context = activity
        )

        val credential = result.credential

        if (
            credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            Log.d("GoogleCredentialManager", "Successfully retrieved Google ID token.")
            return GoogleIdTokenCredential.createFrom(credential.data).idToken
        }

        Log.e("GoogleCredentialManager", "Retrieved credential is not a Google ID token.")
        return ""
    }
}