package com.fleetpulse.app.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import java.io.IOException

sealed interface GoogleIdTokenOutcome {
    data class Token(val idToken: String) : GoogleIdTokenOutcome
    data object Cancelled : GoogleIdTokenOutcome
    data object NoCredential : GoogleIdTokenOutcome
    data class Failure(val error: AuthError) : GoogleIdTokenOutcome
}

interface GoogleIdTokenProvider {
    suspend fun getIdToken(
        activityContext: Context,
        serverClientId: String,
    ): GoogleIdTokenOutcome
}

/**
 * Requests a Google ID token through Android Credential Manager. The token is
 * returned directly to the auth repository and is never stored or logged.
 */
class CredentialManagerGoogleIdTokenProvider : GoogleIdTokenProvider {

    override suspend fun getIdToken(
        activityContext: Context,
        serverClientId: String,
    ): GoogleIdTokenOutcome {
        if (serverClientId.isBlank()) {
            return GoogleIdTokenOutcome.Failure(AuthError.CONFIGURATION)
        }
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(serverClientId)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()
        return try {
            val result = CredentialManager.create(activityContext)
                .getCredential(activityContext, request)
            val credential = result.credential
            if (credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                return GoogleIdTokenOutcome.Failure(AuthError.UNEXPECTED)
            }
            val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data)
            if (googleIdToken.idToken.isBlank()) {
                GoogleIdTokenOutcome.Failure(AuthError.INVALID_CREDENTIALS)
            } else {
                GoogleIdTokenOutcome.Token(googleIdToken.idToken)
            }
        } catch (e: GetCredentialCancellationException) {
            GoogleIdTokenOutcome.Cancelled
        } catch (e: NoCredentialException) {
            GoogleIdTokenOutcome.Failure(AuthError.NO_GOOGLE_ACCOUNT)
        } catch (e: GetCredentialException) {
            if (e.cause is IOException) {
                GoogleIdTokenOutcome.Failure(AuthError.NETWORK_UNAVAILABLE)
            } else {
                GoogleIdTokenOutcome.Failure(AuthError.UNEXPECTED)
            }
        } catch (e: GoogleIdTokenParsingException) {
            GoogleIdTokenOutcome.Failure(AuthError.INVALID_CREDENTIALS)
        } catch (e: IOException) {
            GoogleIdTokenOutcome.Failure(AuthError.NETWORK_UNAVAILABLE)
        }
    }
}
