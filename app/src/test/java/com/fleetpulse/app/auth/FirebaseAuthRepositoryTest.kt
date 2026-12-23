package com.fleetpulse.app.auth

import android.content.Context
import android.content.ContextWrapper
import com.fleetpulse.app.data.cloud.CloudDataCleaner
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections

class FirebaseAuthRepositoryTest {

    private val context: Context = ContextWrapper(null)
    private val events = Collections.synchronizedList(mutableListOf<String>())

    private val gateway = FakeAuthGateway(events)
    private val tokenProvider = FakeTokenProvider()
    private val linkStore = FakeLinkStore()
    private val datasetIdStore = FakeLocalDatasetIdStore()
    private val cloudCleaner = FakeCloudDataCleaner(events)

    private fun repository(webClientId: String? = "web-client-id") = FirebaseAuthRepository(
        gateway = gateway,
        tokenProvider = tokenProvider,
        linkStore = linkStore,
        localDatasetIdStore = datasetIdStore,
        cloudDataCleaner = cloudCleaner,
        serverClientIdProvider = { webClientId },
    )

    @Test
    fun signInSuccessLinksAccountAndPreservesLocalDatasetIdentity() = runTest {
        val repo = repository()

        val outcome = repo.signInWithGoogle(context)

        assertEquals(SignInOutcome.Success(AccountIdentity("uid-1", "Test User", "user@example.com")), outcome)
        assertEquals("uid-1", linkStore.linkedUid)
        assertEquals(1, linkStore.linkCalls)
        assertEquals(1, datasetIdStore.calls)
        assertEquals("web-client-id", tokenProvider.lastClientId)
        assertEquals(1, gateway.signInCalls)
        assertEquals(AuthSessionState.SignedIn(AccountIdentity("uid-1", "Test User", "user@example.com")), repo.session.first())
    }

    @Test
    fun signInCancellationDoesNotCallFirebaseOrLinkAccount() = runTest {
        tokenProvider.outcome = GoogleIdTokenOutcome.Cancelled

        val outcome = repository().signInWithGoogle(context)

        assertEquals(SignInOutcome.Cancelled, outcome)
        assertEquals(0, gateway.signInCalls)
        assertNull(linkStore.linkedUid)
        assertEquals(0, datasetIdStore.calls)
    }

    @Test
    fun noGoogleAccountIsReportedWithoutCallingFirebase() = runTest {
        tokenProvider.outcome = GoogleIdTokenOutcome.NoCredential

        val outcome = repository().signInWithGoogle(context)

        assertEquals(SignInOutcome.Failure(AuthError.NO_GOOGLE_ACCOUNT), outcome)
        assertEquals(0, gateway.signInCalls)
        assertNull(linkStore.linkedUid)
    }

    @Test
    fun networkUnavailableMapsAndDoesNotLinkAccount() = runTest {
        gateway.signInError = AuthGatewayException(AuthError.NETWORK_UNAVAILABLE)

        val outcome = repository().signInWithGoogle(context)

        assertEquals(SignInOutcome.Failure(AuthError.NETWORK_UNAVAILABLE), outcome)
        assertNull(linkStore.linkedUid)
        assertEquals(0, datasetIdStore.calls)
    }

    @Test
    fun invalidCredentialsAndExpiredSessionMapToExplicitErrors() = runTest {
        gateway.signInError = AuthGatewayException(AuthError.INVALID_CREDENTIALS)
        assertEquals(
            SignInOutcome.Failure(AuthError.INVALID_CREDENTIALS),
            repository().signInWithGoogle(context),
        )

        gateway.signInError = AuthGatewayException(AuthError.EXPIRED_SESSION)
        assertEquals(
            SignInOutcome.Failure(AuthError.EXPIRED_SESSION),
            repository().signInWithGoogle(context),
        )
    }

    @Test
    fun reauthRequiredDuringSignInBecomesExpiredSession() = runTest {
        gateway.signInError = AuthGatewayException(AuthError.REAUTH_REQUIRED)

        assertEquals(
            SignInOutcome.Failure(AuthError.EXPIRED_SESSION),
            repository().signInWithGoogle(context),
        )
    }

    @Test
    fun missingWebClientIdFailsBeforePrompting() = runTest {
        val outcome = repository(webClientId = null).signInWithGoogle(context)

        assertEquals(SignInOutcome.Failure(AuthError.CONFIGURATION), outcome)
        assertEquals(0, tokenProvider.calls)
        assertEquals(0, gateway.signInCalls)
    }

    @Test
    fun alreadySignedInReusesExistingAccountWithoutDuplicatePrompt() = runTest {
        val existing = AccountIdentity("uid-existing", "Existing User", "existing@example.com")
        gateway.account = existing
        gateway.observed.value = existing

        val repo = repository()
        val outcome = repo.signInWithGoogle(context)

        assertEquals(SignInOutcome.Success(existing), outcome)
        assertEquals(
            AuthSessionState.SignedIn(existing),
            repo.session.first(),
        )
        assertEquals(0, tokenProvider.calls)
        assertEquals(0, gateway.signInCalls)
        assertEquals("uid-existing", linkStore.linkedUid)
    }

    @Test
    fun concurrentSignInAttemptsOnlyPromptAndCreateOneAccount() = runTest {
        val gate = CompletableDeferred<Unit>()
        gateway.signInGate = gate
        val repo = repository()

        val first = async { repo.signInWithGoogle(context) }
        gateway.signInStarted.await()
        val second = async { repo.signInWithGoogle(context) }
        yield()
        gate.complete(Unit)

        val firstOutcome = first.await()
        val secondOutcome = second.await()

        assertTrue(firstOutcome is SignInOutcome.Success)
        assertEquals(SignInOutcome.Success(AccountIdentity("uid-1", "Test User", "user@example.com")), secondOutcome)
        assertEquals(1, tokenProvider.calls)
        assertEquals(1, gateway.signInCalls)
    }

    @Test
    fun signOutClearsLinkAndLeavesLocalDatasetUntouched() = runTest {
        val repo = repository()
        repo.signInWithGoogle(context)
        val linkedBefore = linkStore.linkedUid
        localDataEntries += "vehicle-1"

        repo.signOut()

        assertEquals("uid-1", linkedBefore)
        assertNull(linkStore.linkedUid)
        assertEquals(1, gateway.signOutCalls)
        assertEquals(1, linkStore.clearCalls)
        assertEquals(listOf("vehicle-1"), localDataEntries)
        assertEquals(AuthSessionState.SignedOut, repo.session.first())
    }

    @Test
    fun deleteAccountReauthenticatesThenClearsCloudDataThenDeletesUser() = runTest {
        val repo = repository()
        repo.signInWithGoogle(context)
        events.clear()
        tokenProvider.outcome = GoogleIdTokenOutcome.Token("fresh-token")

        val outcome = repo.deleteAccount(context)

        assertEquals(DeleteAccountOutcome.Deleted, outcome)
        assertEquals(listOf("reauth", "cloud:uid-1", "delete"), events.toList())
        assertEquals(2, tokenProvider.calls)
        assertNull(linkStore.linkedUid)
        assertEquals(0, gateway.signOutCalls)
        assertEquals(AuthSessionState.SignedOut, repo.session.first())
    }

    @Test
    fun deleteAccountCancellationStopsBeforeReauthCleanupAndDeletion() = runTest {
        val repo = repository()
        repo.signInWithGoogle(context)
        events.clear()
        tokenProvider.outcome = GoogleIdTokenOutcome.Cancelled

        val outcome = repo.deleteAccount(context)

        assertEquals(DeleteAccountOutcome.Failure(AuthError.CANCELLED), outcome)
        assertTrue(events.isEmpty())
        assertEquals(0, gateway.deleteCalls)
        assertEquals("uid-1", linkStore.linkedUid)
        assertEquals("uid-1", gateway.account?.uid)
    }

    @Test
    fun deleteAccountReauthRequiredStopsBeforeCloudCleanupAndDeletion() = runTest {
        val repo = repository()
        repo.signInWithGoogle(context)
        events.clear()
        tokenProvider.outcome = GoogleIdTokenOutcome.Token("fresh-token")
        gateway.reauthError = AuthGatewayException(AuthError.REAUTH_REQUIRED)

        val outcome = repo.deleteAccount(context)

        assertEquals(DeleteAccountOutcome.ReauthRequired, outcome)
        assertEquals(listOf("reauth"), events.toList())
        assertEquals(0, gateway.deleteCalls)
        assertEquals("uid-1", linkStore.linkedUid)
    }

    @Test
    fun deleteAccountCloudCleanupFailurePreventsAccountDeletion() = runTest {
        val repo = repository()
        repo.signInWithGoogle(context)
        events.clear()
        tokenProvider.outcome = GoogleIdTokenOutcome.Token("fresh-token")
        cloudCleaner.error = IllegalStateException("offline")

        val outcome = repo.deleteAccount(context)

        assertEquals(DeleteAccountOutcome.Failure(AuthError.CLOUD_DATA_CLEANUP), outcome)
        assertEquals(listOf("reauth", "cloud:uid-1"), events.toList())
        assertEquals(0, gateway.deleteCalls)
        assertEquals("uid-1", gateway.account?.uid)
        assertEquals("uid-1", linkStore.linkedUid)
    }

    @Test
    fun deleteAccountWhenSignedOutFailsSafely() = runTest {
        val outcome = repository().deleteAccount(context)

        assertEquals(DeleteAccountOutcome.Failure(AuthError.EXPIRED_SESSION), outcome)
        assertEquals(0, tokenProvider.calls)
        assertEquals(0, gateway.deleteCalls)
    }

    private companion object {
        val localDataEntries = mutableListOf<String>()
    }

    private class FakeAuthGateway(private val events: MutableList<String>) : AuthGateway {
        var account: AccountIdentity? = null
        val observed = MutableStateFlow<AccountIdentity?>(null)
        var signInError: Exception? = null
        var reauthError: Exception? = null
        var deleteError: Exception? = null
        var signInGate: CompletableDeferred<Unit>? = null
        val signInStarted = CompletableDeferred<Unit>()
        var signInCalls = 0
        var signOutCalls = 0
        var deleteCalls = 0

        override fun currentAccount(): AccountIdentity? = account

        override fun observeAccount(): Flow<AccountIdentity?> = observed

        override suspend fun signInWithGoogleIdToken(idToken: String): AccountIdentity {
            events += "signIn"
            signInCalls++
            signInStarted.complete(Unit)
            signInGate?.await()
            signInError?.let { throw it }
            val signedIn = AccountIdentity("uid-1", "Test User", "user@example.com")
            account = signedIn
            observed.value = signedIn
            return signedIn
        }

        override suspend fun reauthenticateWithGoogleIdToken(idToken: String) {
            events += "reauth"
            reauthError?.let { throw it }
        }

        override suspend fun signOut() {
            events += "signOut"
            signOutCalls++
            account = null
            observed.value = null
        }

        override suspend fun deleteCurrentUser() {
            events += "delete"
            deleteCalls++
            deleteError?.let { throw it }
            account = null
            observed.value = null
        }
    }

    private class FakeTokenProvider : GoogleIdTokenProvider {
        var outcome: GoogleIdTokenOutcome =
            GoogleIdTokenOutcome.Token("google-id-token")
        var calls = 0
        var lastClientId: String? = null

        override suspend fun getIdToken(
            activityContext: Context,
            serverClientId: String,
        ): GoogleIdTokenOutcome {
            calls++
            lastClientId = serverClientId
            return outcome
        }
    }

    private class FakeLinkStore : AccountLinkStore {
        var linkedUid: String? = null
        var linkCalls = 0
        var clearCalls = 0

        override suspend fun linkedAccountUid(): String? = linkedUid

        override suspend fun linkAccount(uid: String) {
            linkCalls++
            linkedUid = uid
        }

        override suspend fun clearLink() {
            clearCalls++
            linkedUid = null
        }
    }

    private class FakeLocalDatasetIdStore : LocalDatasetIdStore {
        var calls = 0
        override suspend fun localDatasetId(): String {
            calls++
            return "local-dataset-1"
        }
    }

    private class FakeCloudDataCleaner(
        private val events: MutableList<String>,
    ) : CloudDataCleaner {
        var error: Exception? = null
        override suspend fun clearAccountData(uid: String) {
            events += "cloud:$uid"
            error?.let { throw it }
        }
    }
}
