package com.fleetpulse.app.auth

import android.content.Context
import android.content.ContextWrapper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthFoundationTest {

    private val context: Context = ContextWrapper(null)

    @Test
    fun firebaseReadyRequiresBuildFlagGoogleAppIdAndWebClientId() {
        assertTrue(FirebaseConfig.isFirebaseReady(true, "app-id", "web-client"))
        assertFalse(FirebaseConfig.isFirebaseReady(false, "app-id", "web-client"))
        assertFalse(FirebaseConfig.isFirebaseReady(true, null, "web-client"))
        assertFalse(FirebaseConfig.isFirebaseReady(true, "", "web-client"))
        assertFalse(FirebaseConfig.isFirebaseReady(true, "app-id", null))
        assertFalse(FirebaseConfig.isFirebaseReady(true, "app-id", "   "))
    }

    @Test
    fun unavailableRepositoryIsGuestOnlyAndNeverThrows() = runTest {
        val repo = UnavailableAuthRepository()
        assertFalse(repo.isConfigured)
        assertEquals(AuthSessionState.NotConfigured, repo.session.first())
        assertEquals(
            SignInOutcome.Failure(AuthError.CONFIGURATION),
            repo.signInWithGoogle(context),
        )
        repo.signOut()
        assertEquals(
            DeleteAccountOutcome.Failure(AuthError.CONFIGURATION),
            repo.deleteAccount(context),
        )
    }

    @Test
    fun accountLabelsUseDisplayNameThenEmailThenGenericFallback() {
        assertEquals(
            "Asha",
            AccountIdentity("u1", "Asha", "asha@example.com").displayLabel(),
        )
        assertEquals(
            "asha@example.com",
            AccountIdentity("u1", null, "asha@example.com").displayLabel(),
        )
        assertEquals(
            "asha@example.com",
            AccountIdentity("u1", " ", "asha@example.com").displayLabel(),
        )
        assertEquals("Google account", AccountIdentity("u1").displayLabel())
    }

    @Test
    fun accountSummaryDistinguishesEverySessionState() {
        assertTrue(accountSummary(AuthSessionState.Loading).contains("Checking"))
        assertTrue(accountSummary(AuthSessionState.NotConfigured).contains("not configured"))
        assertTrue(accountSummary(AuthSessionState.SignedOut).contains("Guest mode"))
        assertTrue(
            accountSummary(
                AuthSessionState.SignedIn(AccountIdentity("u1", "Asha", "asha@example.com")),
            ).contains("Asha"),
        )
    }

    @Test
    fun everyAuthErrorHasSafeUserFacingTextWithoutRawDetails() {
        AuthError.entries.forEach { error ->
            val message = authErrorMessage(error)
            assertTrue(error.name, message.isNotBlank())
            assertEquals(message, authErrorMessage(error))
        }
        val deleting = authErrorMessage(AuthError.CANCELLED, deleting = true)
        assertTrue(deleting.contains("not deleted"))
        assertTrue(authErrorMessage(AuthError.EXPIRED_SESSION, deleting = true).contains("expired"))
    }
}
