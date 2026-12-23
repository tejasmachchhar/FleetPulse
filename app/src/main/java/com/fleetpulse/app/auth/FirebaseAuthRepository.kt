package com.fleetpulse.app.auth

import android.content.Context
import com.fleetpulse.app.data.cloud.CloudDataCleaner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Orchestrates optional Google sign-in, session observation, sign-out and
 * account deletion. All Firebase/Credential Manager work is delegated to
 * injectable boundaries, making the flows JVM-testable with test doubles.
 */
class FirebaseAuthRepository(
    private val gateway: AuthGateway,
    private val tokenProvider: GoogleIdTokenProvider,
    private val linkStore: AccountLinkStore,
    private val localDatasetIdStore: LocalDatasetIdStore,
    private val cloudDataCleaner: CloudDataCleaner,
    private val serverClientIdProvider: () -> String?,
) : AuthRepository {

    override val isConfigured: Boolean = true

    override val session: Flow<AuthSessionState> = gateway.observeAccount().map { account ->
        if (account == null) AuthSessionState.SignedOut else AuthSessionState.SignedIn(account)
    }

    private val signInMutex = Mutex()
    private val deleteMutex = Mutex()

    override suspend fun signInWithGoogle(activityContext: Context): SignInOutcome =
        signInMutex.withLock {
            // Repeated attempts (including after a successful sign-in) reuse the
            // existing session instead of creating another account or prompt.
            gateway.currentAccount()?.let { existing ->
                linkSafely(existing.uid)
                return@withLock SignInOutcome.Success(existing)
            }
            val webClientId = serverClientIdProvider()
            if (webClientId.isNullOrBlank()) {
                return@withLock SignInOutcome.Failure(AuthError.CONFIGURATION)
            }
            when (val token = tokenProvider.getIdToken(activityContext, webClientId)) {
                is GoogleIdTokenOutcome.Token -> {
                    try {
                        val account = gateway.signInWithGoogleIdToken(token.idToken)
                        // Ensure the local dataset identifier exists before any
                        // future sync phase; existing Room rows are never touched.
                        localDatasetIdStore.localDatasetId()
                        linkSafely(account.uid)
                        SignInOutcome.Success(account)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: AuthGatewayException) {
                        SignInOutcome.Failure(e.error.normalizedSignInError())
                    } catch (e: Exception) {
                        SignInOutcome.Failure(AuthError.UNEXPECTED)
                    }
                }
                GoogleIdTokenOutcome.Cancelled -> SignInOutcome.Cancelled
                GoogleIdTokenOutcome.NoCredential ->
                    SignInOutcome.Failure(AuthError.NO_GOOGLE_ACCOUNT)
                is GoogleIdTokenOutcome.Failure -> SignInOutcome.Failure(token.error)
            }
        }

    override suspend fun signOut() {
        gateway.signOut()
        runCatching { linkStore.clearLink() }
    }

    override suspend fun deleteAccount(activityContext: Context): DeleteAccountOutcome =
        deleteMutex.withLock {
            val account = gateway.currentAccount()
                ?: return@withLock DeleteAccountOutcome.Failure(AuthError.EXPIRED_SESSION)
            val webClientId = serverClientIdProvider()
            if (webClientId.isNullOrBlank()) {
                return@withLock DeleteAccountOutcome.Failure(AuthError.CONFIGURATION)
            }
            when (val token = tokenProvider.getIdToken(activityContext, webClientId)) {
                is GoogleIdTokenOutcome.Token -> {
                    try {
                        // Sensitive operation: always verify a fresh Google
                        // credential before clearing cloud data or deleting.
                        gateway.reauthenticateWithGoogleIdToken(token.idToken)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: AuthGatewayException) {
                        return@withLock when (e.error) {
                            AuthError.REAUTH_REQUIRED -> DeleteAccountOutcome.ReauthRequired
                            AuthError.CANCELLED -> DeleteAccountOutcome.Failure(AuthError.CANCELLED)
                            else -> DeleteAccountOutcome.Failure(e.error)
                        }
                    } catch (e: Exception) {
                        return@withLock DeleteAccountOutcome.Failure(AuthError.UNEXPECTED)
                    }
                }
                GoogleIdTokenOutcome.Cancelled ->
                    return@withLock DeleteAccountOutcome.Failure(AuthError.CANCELLED)
                GoogleIdTokenOutcome.NoCredential ->
                    return@withLock DeleteAccountOutcome.Failure(AuthError.NO_GOOGLE_ACCOUNT)
                is GoogleIdTokenOutcome.Failure ->
                    return@withLock DeleteAccountOutcome.Failure(token.error)
            }

            // Clear any cloud-owned account data first so deleting the auth
            // account cannot leave inaccessible/orphaned documents behind.
            try {
                cloudDataCleaner.clearAccountData(account.uid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return@withLock DeleteAccountOutcome.Failure(AuthError.CLOUD_DATA_CLEANUP)
            }

            val outcome = try {
                gateway.deleteCurrentUser()
                DeleteAccountOutcome.Deleted
            } catch (e: CancellationException) {
                throw e
            } catch (e: AuthGatewayException) {
                if (e.error == AuthError.REAUTH_REQUIRED) {
                    DeleteAccountOutcome.ReauthRequired
                } else {
                    DeleteAccountOutcome.Failure(e.error)
                }
            } catch (e: Exception) {
                DeleteAccountOutcome.Failure(AuthError.UNEXPECTED)
            }
            if (outcome == DeleteAccountOutcome.Deleted) {
                runCatching { linkStore.clearLink() }
            }
            outcome
        }

    private suspend fun linkSafely(uid: String) {
        runCatching { linkStore.linkAccount(uid) }
    }

    private fun AuthError.normalizedSignInError(): AuthError = when (this) {
        AuthError.REAUTH_REQUIRED -> AuthError.EXPIRED_SESSION
        else -> this
    }
}
