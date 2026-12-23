package com.fleetpulse.app.auth

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Safe guest-only fallback when Firebase configuration is absent. */
class UnavailableAuthRepository : AuthRepository {
    override val isConfigured: Boolean = false

    override val session: Flow<AuthSessionState> = flowOf(AuthSessionState.NotConfigured)

    override suspend fun signInWithGoogle(activityContext: android.content.Context): SignInOutcome =
        SignInOutcome.Failure(AuthError.CONFIGURATION)

    override suspend fun signOut() = Unit

    override suspend fun deleteAccount(activityContext: android.content.Context): DeleteAccountOutcome =
        DeleteAccountOutcome.Failure(AuthError.CONFIGURATION)
}

/**
 * Machine-readable failure carried from a platform gateway to the repository.
 * The message is only the enum name, so tokens or exception text can never
 * leak into diagnostics or UI.
 */
internal class AuthGatewayException(val error: AuthError) : Exception(error.name)
