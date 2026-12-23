package com.fleetpulse.app.auth

import android.content.Context
import kotlinx.coroutines.flow.Flow

/**
 * Optional cloud-account boundary. Firebase and Credential Manager details stay
 * behind this interface; UI and data-access code never call Firebase directly.
 */
interface AuthRepository {
    val isConfigured: Boolean

    /** Emits the current optional account session; never triggers data mutation. */
    val session: Flow<AuthSessionState>

    /**
     * Starts Google sign-in. Cancellation and all failures are returned as
     * outcomes; tokens are never exposed or logged.
     */
    suspend fun signInWithGoogle(activityContext: Context): SignInOutcome

    /** Signs out without deleting or modifying any local FleetPulse data. */
    suspend fun signOut()

    /**
     * Deletes the optional account after fresh Google reauthentication and
     * cloud-data cleanup. Local Room data and backups are never deleted here.
     */
    suspend fun deleteAccount(activityContext: Context): DeleteAccountOutcome
}
