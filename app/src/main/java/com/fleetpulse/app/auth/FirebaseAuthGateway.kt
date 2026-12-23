package com.fleetpulse.app.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await
import java.io.IOException

/** Thin Firebase boundary so the repository can be tested with fakes. */
interface AuthGateway {
    fun currentAccount(): AccountIdentity?
    fun observeAccount(): Flow<AccountIdentity?>
    suspend fun signInWithGoogleIdToken(idToken: String): AccountIdentity
    suspend fun reauthenticateWithGoogleIdToken(idToken: String)
    suspend fun signOut()
    suspend fun deleteCurrentUser()
}

class FirebaseAuthGateway(
    private val auth: FirebaseAuth,
) : AuthGateway {

    override fun currentAccount(): AccountIdentity? = auth.currentUser?.toIdentity()

    override fun observeAccount(): Flow<AccountIdentity?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser?.toIdentity())
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser?.toIdentity())
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    override suspend fun signInWithGoogleIdToken(idToken: String): AccountIdentity {
        return try {
            val result = auth.signInWithCredential(
                GoogleAuthProvider.getCredential(idToken, null),
            ).await()
            result.user?.toIdentity() ?: throw AuthGatewayException(AuthError.UNEXPECTED)
        } catch (e: AuthGatewayException) {
            throw e
        } catch (e: Exception) {
            throw AuthGatewayException(e.toAuthError())
        }
    }

    override suspend fun reauthenticateWithGoogleIdToken(idToken: String) {
        val user = auth.currentUser ?: throw AuthGatewayException(AuthError.EXPIRED_SESSION)
        try {
            user.reauthenticate(GoogleAuthProvider.getCredential(idToken, null)).await()
        } catch (e: AuthGatewayException) {
            throw e
        } catch (e: Exception) {
            throw AuthGatewayException(e.toAuthError())
        }
    }

    override suspend fun signOut() {
        auth.signOut()
    }

    override suspend fun deleteCurrentUser() {
        val user = auth.currentUser ?: throw AuthGatewayException(AuthError.EXPIRED_SESSION)
        try {
            user.delete().await()
        } catch (e: Exception) {
            throw AuthGatewayException(e.toAuthError())
        }
    }

    private fun FirebaseUser.toIdentity(): AccountIdentity = AccountIdentity(
        uid = uid,
        displayName = displayName?.takeIf { it.isNotBlank() },
        email = email?.takeIf { it.isNotBlank() },
    )

    private fun Exception.toAuthError(): AuthError = when (this) {
        is FirebaseAuthRecentLoginRequiredException -> AuthError.REAUTH_REQUIRED
        is FirebaseAuthInvalidCredentialsException -> AuthError.INVALID_CREDENTIALS
        is FirebaseAuthInvalidUserException -> AuthError.EXPIRED_SESSION
        is FirebaseNetworkException -> AuthError.NETWORK_UNAVAILABLE
        is FirebaseTooManyRequestsException -> AuthError.RATE_LIMITED
        is IOException -> AuthError.NETWORK_UNAVAILABLE
        else -> AuthError.UNEXPECTED
    }
}
