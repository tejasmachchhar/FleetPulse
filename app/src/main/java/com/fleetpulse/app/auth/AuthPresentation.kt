package com.fleetpulse.app.auth

/**
 * Pure user-facing account state labels/errors. Keeps wording out of screens and
 * ensures raw exception messages or tokens are never shown.
 */
fun AccountIdentity.displayLabel(): String =
    displayName?.takeIf { it.isNotBlank() }
        ?: email?.takeIf { it.isNotBlank() }
        ?: "Google account"

fun accountSummary(session: AuthSessionState): String = when (session) {
    AuthSessionState.Loading -> "Checking account…"
    AuthSessionState.NotConfigured -> "Guest mode · optional sign-in not configured in this build"
    AuthSessionState.SignedOut -> "Guest mode · optional Google sign-in available"
    is AuthSessionState.SignedIn -> "${session.account.displayLabel()} · local data stays on this device"
}

fun authErrorMessage(error: AuthError, deleting: Boolean = false): String = when (error) {
    AuthError.NETWORK_UNAVAILABLE ->
        "No internet connection. Check your network and try again — FleetPulse still works offline as a guest."
    AuthError.INVALID_CREDENTIALS ->
        "Google sign-in could not be verified. Please try again."
    AuthError.EXPIRED_SESSION ->
        if (deleting) {
            "Your sign-in session expired. Sign in again before deleting the account."
        } else {
            "Your sign-in session expired. Please sign in again."
        }
    AuthError.REAUTH_REQUIRED ->
        "Please verify with Google again to continue."
    AuthError.NO_GOOGLE_ACCOUNT ->
        "No Google account is available on this device. You can continue without an account."
    AuthError.CANCELLED ->
        if (deleting) {
            "Account not deleted — Google verification was cancelled."
        } else {
            "Sign-in was cancelled."
        }
    AuthError.CONFIGURATION ->
        "Google sign-in is not configured in this build. Continue using FleetPulse without an account."
    AuthError.RATE_LIMITED ->
        "Too many attempts. Wait a moment and try again."
    AuthError.CLOUD_DATA_CLEANUP ->
        "Your account was not deleted because cloud data could not be cleared. Try again when online."
    AuthError.UNEXPECTED ->
        "Something went wrong while contacting Google. Your local data is unchanged."
}
