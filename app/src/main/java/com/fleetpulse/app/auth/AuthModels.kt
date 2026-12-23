package com.fleetpulse.app.auth

/**
 * Minimal Google account identity shown in the optional account UI. Deliberately
 * excludes tokens, photo URLs, and other unnecessary profile data.
 */
data class AccountIdentity(
    val uid: String,
    val displayName: String? = null,
    val email: String? = null,
)

sealed interface AuthSessionState {
    /** Initial state while the persisted Firebase session is being read. */
    data object Loading : AuthSessionState

    /** Firebase configuration is missing from this build; guest mode only. */
    data object NotConfigured : AuthSessionState

    /** No account is signed in; FleetPulse is running in guest mode. */
    data object SignedOut : AuthSessionState

    data class SignedIn(val account: AccountIdentity) : AuthSessionState
}

enum class AuthError {
    NETWORK_UNAVAILABLE,
    INVALID_CREDENTIALS,
    EXPIRED_SESSION,
    REAUTH_REQUIRED,
    NO_GOOGLE_ACCOUNT,
    CANCELLED,
    CONFIGURATION,
    RATE_LIMITED,
    CLOUD_DATA_CLEANUP,
    UNEXPECTED,
}

sealed interface SignInOutcome {
    data class Success(val account: AccountIdentity) : SignInOutcome
    data object Cancelled : SignInOutcome
    data class Failure(val error: AuthError) : SignInOutcome
}

sealed interface DeleteAccountOutcome {
    data object Deleted : DeleteAccountOutcome
    data object ReauthRequired : DeleteAccountOutcome
    data class Failure(val error: AuthError) : DeleteAccountOutcome
}
