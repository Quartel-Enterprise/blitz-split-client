package com.quare.blitzsplit.core.account.data

import com.quare.blitzsplit.core.account.data.datasource.AccountLocalDataSource
import com.quare.blitzsplit.core.account.data.datasource.AccountRemoteDataSource
import com.quare.blitzsplit.core.account.data.datasource.BrowserCallback
import com.quare.blitzsplit.core.account.data.datasource.RemoteSession
import com.quare.blitzsplit.core.account.data.repository.AccountRepositoryImpl
import com.quare.blitzsplit.core.account.domain.model.AbandonedBrowserSignIn
import com.quare.blitzsplit.core.account.domain.model.AccountExpiredException
import com.quare.blitzsplit.core.account.domain.model.AccountSnapshot
import com.quare.blitzsplit.core.account.domain.model.AppleToken
import com.quare.blitzsplit.core.account.domain.model.ConnectResult
import com.quare.blitzsplit.core.account.domain.model.IdentityAlreadyLinkedException
import com.quare.blitzsplit.core.account.domain.model.InvalidRecoveryCodeException
import com.quare.blitzsplit.core.account.domain.model.RecoveryCredentials
import com.quare.blitzsplit.core.account.domain.model.SessionRefreshingException
import com.quare.blitzsplit.core.account.domain.model.SessionUser
import com.quare.blitzsplit.core.account.domain.model.SocialAccountHasNoRecoveryCodeException
import com.quare.blitzsplit.core.model.AccountProvider
import com.quare.blitzsplit.core.model.AccountStatus
import com.quare.blitzsplit.core.model.InactivityExpiry
import com.quare.blitzsplit.core.model.RecoveryCodePrompt
import com.quare.blitzsplit.core.provider.room.entity.AccountEntity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

private const val RECOVERY_CODE = "legal winner thank year wave sausage worth useful legal winner thank yellow"

class AccountRepositoryImplTest {
    private lateinit var local: FakeAccountLocalDataSource
    private lateinit var remote: FakeAccountRemoteDataSource
    private lateinit var repository: AccountRepositoryImpl

    private var abandonedSignIns = 0
    private val abandoned = mutableListOf<AbandonedBrowserSignIn>()

    @Test
    fun `GIVEN no session WHEN ensuring registration THEN signs in anonymously and stores the user`() = runTest {
        // Given
        prepareScenario(currentUser = null)

        // When
        val result = repository.ensureRegistered()

        // Then
        assertEquals("anonymous", result.getOrNull())
        assertEquals(1, remote.anonymousSignIns)
        assertEquals(AccountStatus.Anonymous("anonymous"), repository.observeStatus().first())
    }

    @Test
    fun `GIVEN a session waiting for its refresh WHEN ensuring registration THEN fails without a new user`() = runTest {
        // Given
        prepareScenario(currentUser = null)
        remote.isRefreshing = true

        // When
        val result = repository.ensureRegistered()

        // Then
        assertIs<SessionRefreshingException>(result.exceptionOrNull())
        assertEquals(0, remote.anonymousSignIns)
        assertEquals(AccountStatus.LocalOnly, repository.observeStatus().first())
    }

    @Test
    fun `GIVEN a session WHEN ensuring registration THEN reuses it`() = runTest {
        // Given
        prepareScenario(currentUser = anonymousUser)

        // When
        val result = repository.ensureRegistered()

        // Then
        assertEquals("anonymous", result.getOrNull())
        assertEquals(0, remote.anonymousSignIns)
    }

    @Test
    fun `GIVEN an anonymous user WHEN connecting Google THEN links the identity`() = runTest {
        // Given
        prepareScenario(currentUser = anonymousUser)

        // When
        val result = repository.signInWithIdToken(
            provider = AccountProvider.GOOGLE,
            idToken = "token",
            rawNonce = "nonce",
            fullName = null,
            authorizationCode = null,
        )

        // Then
        assertEquals(ConnectResult.LINKED, result.getOrNull())
        assertEquals(listOf("token"), remote.linkedTokens)
        assertTrue(remote.signedInTokens.isEmpty())
    }

    @Test
    fun `GIVEN a session waiting for its refresh WHEN connecting Google THEN fails without signing in`() = runTest {
        // Given
        prepareScenario(currentUser = null)
        remote.isRefreshing = true

        // When
        val result = repository.signInWithIdToken(
            provider = AccountProvider.GOOGLE,
            idToken = "token",
            rawNonce = "nonce",
            fullName = null,
            authorizationCode = null,
        )

        // Then
        assertIs<SessionRefreshingException>(result.exceptionOrNull())
        assertTrue(remote.signedInTokens.isEmpty())
        assertTrue(remote.linkedTokens.isEmpty())
    }

    @Test
    fun `GIVEN a session waiting for its refresh WHEN connecting Apple in the browser THEN fails without leaving`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            remote.isRefreshing = true

            // When
            val result = repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = true)

            // Then
            assertIs<SessionRefreshingException>(result.exceptionOrNull())
            assertTrue(remote.browserSignIns.isEmpty())
            assertTrue(remote.browserLinks.isEmpty())
        }

    @Test
    fun `GIVEN a session whose refresh failed WHEN it gets a token again THEN tells its recovery`() = runTest {
        // Given
        prepareScenario(currentUser = anonymousUser)
        val recoveries = mutableListOf<Unit>()
        backgroundScope.launch { repository.observeSessionRecoveries().collect { recoveries += it } }
        runCurrent()

        // When
        remote.sessionRecoveries.emit(Unit)
        runCurrent()

        // Then
        assertEquals(1, recoveries.size)
    }

    @Test
    fun `GIVEN the identity belongs to another user WHEN connecting THEN signs in to that user`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            linkError = IdentityAlreadyLinkedException(),
        )

        // When
        val result = repository.signInWithIdToken(
            provider = AccountProvider.APPLE,
            idToken = "token",
            rawNonce = null,
            fullName = null,
            authorizationCode = null,
        )

        // Then
        assertEquals(ConnectResult.SWITCHED, result.getOrNull())
        assertEquals(listOf("token"), remote.signedInTokens)
    }

    @Test
    fun `GIVEN no session WHEN connecting THEN signs in with the token`() = runTest {
        // Given
        prepareScenario(currentUser = null)

        // When
        val result = repository.signInWithIdToken(
            provider = AccountProvider.GOOGLE,
            idToken = "token",
            rawNonce = null,
            fullName = null,
            authorizationCode = null,
        )

        // Then
        assertEquals(ConnectResult.SIGNED_IN, result.getOrNull())
        assertTrue(remote.linkedTokens.isEmpty())
    }

    @Test
    fun `GIVEN a Google session WHEN ensuring registration THEN the status is connected and the prompt settled`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            remote.sessionUsers.value =
                SessionUser(
                    userId = "user-1",
                    socialProvider = AccountProvider.GOOGLE,
                    displayName = "Pierre",
                    photoUrl = null,
                    email = null,
                    linkedProviders = listOf(AccountProvider.GOOGLE),
                )

            // When
            repository.ensureRegistered()

            // Then
            assertEquals(AccountStatus.Connected("user-1", AccountProvider.GOOGLE), repository.observeStatus().first())
            assertEquals(RecoveryCodePrompt.SAVED, repository.observeAccount().first().recoveryCodePrompt)
        }

    @Test
    fun `GIVEN an anonymous user WHEN issuing a recovery code THEN stores it and makes the prompt due`() = runTest {
        // Given
        prepareScenario(currentUser = anonymousUser)

        // When
        val result = repository.createRecoveryCode()

        // Then
        assertEquals(RECOVERY_CODE, result.getOrNull())
        assertEquals(RECOVERY_CODE, repository.observeAccount().first().recoveryCode)
        assertEquals(RecoveryCodePrompt.DUE, repository.observeAccount().first().recoveryCodePrompt)
    }

    @Test
    fun `GIVEN a recovery code WHEN observing the account THEN emits the status code and prompt together`() = runTest {
        // Given
        prepareScenario(currentUser = null)
        repository.ensureRegistered()
        repository.createRecoveryCode()

        // When
        val account = repository.observeAccount().first()

        // Then
        assertEquals(
            AccountSnapshot(
                status = AccountStatus.Anonymous("anonymous"),
                recoveryCode = RECOVERY_CODE,
                recoveryCodePrompt = RecoveryCodePrompt.DUE,
                email = null,
                signOutWhenSynced = false,
                awaitsFullSync = false,
                inactivityExpiry = null,
                hasLostAnonymousUser = false,
            ),
            account,
        )
    }

    @Test
    fun `GIVEN a social account WHEN issuing a recovery code THEN settles the prompt`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            issueError = SocialAccountHasNoRecoveryCodeException(),
        )

        // When
        val result = repository.createRecoveryCode()

        // Then
        assertIs<SocialAccountHasNoRecoveryCodeException>(result.exceptionOrNull())
        assertEquals(RecoveryCodePrompt.SAVED, repository.observeAccount().first().recoveryCodePrompt)
    }

    @Test
    fun `GIVEN a mistyped code WHEN restoring THEN fails without calling the server`() = runTest {
        // Given
        prepareScenario(currentUser = null)

        // When
        val result = repository.restoreWithRecoveryCode("legal winner thank")

        // Then
        assertIs<InvalidRecoveryCodeException>(result.exceptionOrNull())
        assertTrue(remote.exchangedCodes.isEmpty())
    }

    @Test
    fun `GIVEN loosely typed words WHEN restoring THEN signs in with the credentials and keeps the code as saved`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)

            // When
            val result = repository.restoreWithRecoveryCode(TYPED_RECOVERY_CODE)

            // Then
            assertTrue(result.isSuccess)
            assertEquals(listOf(RECOVERY_CODE), remote.exchangedCodes)
            assertEquals(AccountStatus.Anonymous("restored"), repository.observeStatus().first())
            assertEquals(RecoveryCodePrompt.SAVED, repository.observeAccount().first().recoveryCodePrompt)
        }

    @Test
    fun `GIVEN no session WHEN a watch signs in with its pairing token THEN mirrors the user and never asks a code`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)

            // When
            val result = repository.signInWithPairingToken("token-hash")

            // Then
            assertTrue(result.isSuccess)
            assertEquals(listOf("token-hash"), remote.magicLinkTokens)
            assertEquals(AccountStatus.Anonymous("paired"), repository.observeStatus().first())
            assertEquals(RecoveryCodePrompt.SAVED, repository.observeAccount().first().recoveryCodePrompt)
        }

    @Test
    fun `GIVEN an anonymous user WHEN connecting Apple in the browser THEN links and remembers the pending link`() =
        runTest {
            // Given
            prepareScenario(currentUser = anonymousUser)

            // When
            val result = repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)

            // Then
            assertTrue(result.isSuccess)
            assertEquals(listOf(AccountProvider.APPLE), remote.browserLinks)
            assertTrue(remote.browserSignIns.isEmpty())
            assertEquals(AccountProvider.APPLE.code, local.get().pendingLinkProvider)
        }

    @Test
    fun `GIVEN no session WHEN connecting Google in the browser THEN signs in without a pending link`() = runTest {
        // Given
        prepareScenario(currentUser = null)

        // When
        val result = repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)

        // Then
        assertTrue(result.isSuccess)
        assertEquals(listOf(AccountProvider.GOOGLE), remote.browserSignIns)
        assertTrue(remote.browserLinks.isEmpty())
        assertNull(local.get().pendingLinkProvider)
    }

    @Test
    fun `GIVEN a Google session WHEN connecting Apple in the browser THEN signs in without a pending link`() = runTest {
        // Given
        prepareScenario(currentUser = googleUser)

        // When
        val result = repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)

        // Then
        assertTrue(result.isSuccess)
        assertEquals(listOf(AccountProvider.APPLE), remote.browserSignIns)
        assertTrue(remote.browserLinks.isEmpty())
        assertNull(local.get().pendingLinkProvider)
    }

    @Test
    fun `GIVEN no session and a stale pending link WHEN connecting in the browser THEN clears the pending link`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                pendingLinkProvider = AccountProvider.GOOGLE,
            )

            // When
            repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)

            // Then
            assertEquals(listOf(AccountProvider.APPLE), remote.browserSignIns)
            assertNull(local.get().pendingLinkProvider)
        }

    @Test
    fun `GIVEN a pending link WHEN a URL that is not a callback arrives THEN keeps the pending link`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            pendingLinkProvider = AccountProvider.APPLE,
            callback = null,
        )
        val url = "https://app.example/"

        // When
        val result = repository.handleBrowserCallback(url)

        // Then
        assertTrue(result.isSuccess)
        assertEquals(listOf(url), remote.readCallbackUrls)
        assertTrue(remote.browserSignIns.isEmpty())
        assertEquals(AccountProvider.APPLE.code, local.get().pendingLinkProvider)
    }

    @Test
    fun `GIVEN a pending Apple link WHEN the identity belongs to another user THEN signs in to it with Apple`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                pendingLinkProvider = AccountProvider.APPLE,
                callback = BrowserCallback.IDENTITY_ALREADY_LINKED,
            )
            val url = "borarachar://auth-callback?error_code=identity_already_exists"

            // When
            val result = repository.handleBrowserCallback(url)

            // Then
            assertTrue(result.isSuccess)
            assertEquals(listOf(url), remote.readCallbackUrls)
            assertEquals(listOf(AccountProvider.APPLE), remote.browserSignIns)
            assertTrue(remote.browserLinks.isEmpty())
            assertNull(local.get().pendingLinkProvider)
        }

    @Test
    fun `GIVEN a pending Google link WHEN the identity belongs to another user THEN signs in to it with Google`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                pendingLinkProvider = AccountProvider.GOOGLE,
                callback = BrowserCallback.IDENTITY_ALREADY_LINKED,
            )
            val url = "https://app.example/#error_code=identity_already_exists"

            // When
            repository.handleBrowserCallback(url)

            // Then
            assertEquals(listOf(AccountProvider.GOOGLE), remote.browserSignIns)
            assertNull(local.get().pendingLinkProvider)
        }

    @Test
    fun `GIVEN a pending link WHEN the link succeeded THEN clears the pending link without signing in again`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                pendingLinkProvider = AccountProvider.APPLE,
                callback = BrowserCallback.SIGNED_IN,
            )
            val url = "borarachar://auth-callback?code=abc"

            // When
            val result = repository.handleBrowserCallback(url)

            // Then
            assertTrue(result.isSuccess)
            assertTrue(remote.browserSignIns.isEmpty())
            assertNull(local.get().pendingLinkProvider)
        }

    @Test
    fun `GIVEN a pending link WHEN the link failed THEN clears the pending link without signing in`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            pendingLinkProvider = AccountProvider.GOOGLE,
            callback = BrowserCallback.FAILED,
        )
        val url = "https://app.example/#error=access_denied"

        // When
        val result = repository.handleBrowserCallback(url)

        // Then
        assertTrue(result.isSuccess)
        assertTrue(remote.browserSignIns.isEmpty())
        assertNull(local.get().pendingLinkProvider)
    }

    @Test
    fun `GIVEN no pending link WHEN the identity belongs to another user THEN does not start the sign in`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            callback = BrowserCallback.IDENTITY_ALREADY_LINKED,
        )
        val url = "https://app.example/#error_code=identity_already_exists"

        // When
        val result = repository.handleBrowserCallback(url)

        // Then
        assertTrue(result.isSuccess)
        assertTrue(remote.browserSignIns.isEmpty())
        assertTrue(remote.browserLinks.isEmpty())
    }

    @Test
    fun `GIVEN no pending link WHEN a sign in callback arrives THEN does nothing`() = runTest {
        // Given
        prepareScenario(
            currentUser = googleUser,
            callback = BrowserCallback.SIGNED_IN,
        )
        val url = "borarachar://auth-callback?code=abc"

        // When
        val result = repository.handleBrowserCallback(url)

        // Then
        assertTrue(result.isSuccess)
        assertTrue(remote.browserSignIns.isEmpty())
        assertNull(local.get().pendingLinkProvider)
    }

    @Test
    fun `GIVEN a pending link WHEN the second browser trip fails to start THEN fails and keeps the pending link`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                pendingLinkProvider = AccountProvider.APPLE,
                callback = BrowserCallback.IDENTITY_ALREADY_LINKED,
                browserSignInError = IllegalStateException("browser unavailable"),
            )
            val url = "borarachar://auth-callback?error_code=identity_already_exists"

            // When
            val result = repository.handleBrowserCallback(url)

            // Then
            assertIs<IllegalStateException>(result.exceptionOrNull())
            assertEquals(AccountProvider.APPLE.code, local.get().pendingLinkProvider)
        }

    @Test
    fun `GIVEN an anonymous user WHEN the browser link fails to start THEN fails and leaves no pending link`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                linkError = IllegalStateException("offline"),
            )

            // When
            val result = repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)

            // Then
            assertIs<IllegalStateException>(result.exceptionOrNull())
            assertNull(local.get().pendingLinkProvider)
        }

    @Test
    fun `GIVEN a pending link WHEN the session signs out THEN clears the pending link`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            pendingLinkProvider = AccountProvider.APPLE,
        )
        remote.sessionUpdates = flowOf(null)

        // When
        repository.mirrorSession()

        // Then
        assertNull(local.get().pendingLinkProvider)
    }

    @Test
    fun `GIVEN no session and the Apple name WHEN signing in with Apple THEN keeps the name on the new user`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                idTokenUser = appleUserWithoutName,
            )

            // When
            val result = signInWithApple(fullName = appleName)

            // Then
            assertEquals(ConnectResult.SIGNED_IN, result.getOrNull())
            assertEquals(listOf(appleName), remote.savedDisplayNames)
            assertEquals(appleName, repository.getCurrentUserOrNull()?.displayName)
        }

    @Test
    fun `GIVEN an anonymous user and the Apple name WHEN connecting Apple THEN keeps the name on the same user`() =
        runTest {
            // Given
            prepareScenario(currentUser = anonymousUser)

            // When
            val result = signInWithApple(fullName = appleName)

            // Then
            assertEquals(ConnectResult.LINKED, result.getOrNull())
            assertEquals(listOf(appleName), remote.savedDisplayNames)
            assertEquals(
                AccountStatus.Connected("anonymous", AccountProvider.APPLE),
                repository.observeStatus().first(),
            )
            assertEquals(appleName, repository.getCurrentUserOrNull()?.displayName)
        }

    @Test
    fun `GIVEN an Apple identity of a user without a name WHEN connecting it THEN keeps the name on that user`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                linkError = IdentityAlreadyLinkedException(),
                idTokenUser = appleUserWithoutName,
            )

            // When
            val result = signInWithApple(fullName = appleName)

            // Then
            assertEquals(ConnectResult.SWITCHED, result.getOrNull())
            assertEquals(listOf(appleName), remote.savedDisplayNames)
            assertEquals(
                AccountStatus.Connected("apple-user", AccountProvider.APPLE),
                repository.observeStatus().first(),
            )
            assertEquals(appleName, repository.getCurrentUserOrNull()?.displayName)
        }

    @Test
    fun `GIVEN an Apple identity of a user with a name WHEN connecting it THEN keeps the name that user has`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                linkError = IdentityAlreadyLinkedException(),
                idTokenUser = appleUserWithName,
            )

            // When
            val result = signInWithApple(fullName = appleName)

            // Then
            assertEquals(ConnectResult.SWITCHED, result.getOrNull())
            assertTrue(remote.savedDisplayNames.isEmpty())
            assertEquals("Pierre", repository.getCurrentUserOrNull()?.displayName)
        }

    @Test
    fun `GIVEN a Google session WHEN switching to an Apple user without a name THEN keeps the Apple name on it`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = googleUser,
                idTokenUser = appleUserWithoutName,
            )

            // When
            val result = signInWithApple(fullName = appleName)

            // Then
            assertEquals(ConnectResult.SWITCHED, result.getOrNull())
            assertEquals(listOf(appleName), remote.savedDisplayNames)
            assertEquals(
                AccountStatus.Connected("apple-user", AccountProvider.APPLE),
                repository.observeStatus().first(),
            )
        }

    @Test
    fun `GIVEN a Google session WHEN switching to an Apple user with a name THEN keeps the name that user has`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = googleUser,
                idTokenUser = appleUserWithName,
            )

            // When
            val result = signInWithApple(fullName = appleName)

            // Then
            assertEquals(ConnectResult.SWITCHED, result.getOrNull())
            assertTrue(remote.savedDisplayNames.isEmpty())
        }

    @Test
    fun `GIVEN no session and a Google user that has a name WHEN signing in with a name THEN keeps the Google name`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                idTokenUser = googleUser,
            )

            // When
            val result = repository.signInWithIdToken(
                provider = AccountProvider.GOOGLE,
                idToken = "token",
                rawNonce = null,
                fullName = appleName,
                authorizationCode = null,
            )

            // Then
            assertEquals(ConnectResult.SIGNED_IN, result.getOrNull())
            assertTrue(remote.savedDisplayNames.isEmpty())
            assertEquals("Pierre", repository.getCurrentUserOrNull()?.displayName)
        }

    @Test
    fun `GIVEN a later Apple sign in without a name WHEN signing in THEN saves no name`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            idTokenUser = appleUserWithoutName,
        )

        // When
        val result = signInWithApple(fullName = null)

        // Then
        assertEquals(ConnectResult.SIGNED_IN, result.getOrNull())
        assertTrue(remote.savedDisplayNames.isEmpty())
    }

    @Test
    fun `GIVEN an anonymous user connecting Google without a name WHEN linking THEN saves no name`() = runTest {
        // Given
        prepareScenario(currentUser = anonymousUser)

        // When
        val result = repository.signInWithIdToken(
            provider = AccountProvider.GOOGLE,
            idToken = "token",
            rawNonce = "nonce",
            fullName = null,
            authorizationCode = null,
        )

        // Then
        assertEquals(ConnectResult.LINKED, result.getOrNull())
        assertTrue(remote.savedDisplayNames.isEmpty())
    }

    @Test
    fun `GIVEN saving the name fails WHEN an anonymous user connects Apple THEN still links and mirrors the account`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                saveDisplayNameError = IllegalStateException("offline"),
            )

            // When
            val result = signInWithApple(fullName = appleName)

            // Then
            assertEquals(ConnectResult.LINKED, result.getOrNull())
            assertTrue(remote.savedDisplayNames.isEmpty())
            assertEquals(
                AccountStatus.Connected("anonymous", AccountProvider.APPLE),
                repository.observeStatus().first(),
            )
        }

    @Test
    fun `GIVEN saving the name fails WHEN switching to an Apple user THEN still switches and mirrors the account`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                linkError = IdentityAlreadyLinkedException(),
                idTokenUser = appleUserWithoutName,
                saveDisplayNameError = IllegalStateException("offline"),
            )

            // When
            val result = signInWithApple(fullName = appleName)

            // Then
            assertEquals(ConnectResult.SWITCHED, result.getOrNull())
            assertEquals(
                AccountStatus.Connected("apple-user", AccountProvider.APPLE),
                repository.observeStatus().first(),
            )
        }

    @Test
    fun `GIVEN a Google sign in in the browser WHEN the app resumes without a callback THEN reports it abandoned`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            observeAbandonedSignIns()
            repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)

            // When
            repository.handleAppPaused()
            repository.handleAppResumed()
            runCurrent()

            // Then
            assertEquals(1, abandonedSignIns)
        }

    @Test
    fun `GIVEN a Google session signing in to Apple in the browser WHEN the app resumes THEN reports it abandoned`() =
        runTest {
            // Given
            prepareScenario(currentUser = googleUser)
            observeAbandonedSignIns()
            repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)

            // When
            repository.handleAppPaused()
            repository.handleAppResumed()
            runCurrent()

            // Then
            assertEquals(1, abandonedSignIns)
        }

    @Test
    fun `GIVEN an anonymous user linking Apple in the browser WHEN the app resumes THEN reports it abandoned`() =
        runTest {
            // Given
            prepareScenario(currentUser = anonymousUser)
            observeAbandonedSignIns()
            repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)

            // When
            repository.handleAppPaused()
            repository.handleAppResumed()
            runCurrent()

            // Then
            assertEquals(listOf(AccountProvider.APPLE), remote.browserLinks)
            assertEquals(1, abandonedSignIns)
        }

    @Test
    fun `GIVEN an abandoned sign in already reported WHEN the app resumes again THEN reports nothing more`() = runTest {
        // Given
        prepareScenario(currentUser = null)
        observeAbandonedSignIns()
        repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)
        repository.handleAppPaused()
        repository.handleAppResumed()
        runCurrent()

        // When
        repository.handleAppPaused()
        repository.handleAppResumed()
        runCurrent()

        // Then
        assertEquals(1, abandonedSignIns)
    }

    @Test
    fun `GIVEN no browser trip WHEN the app resumes THEN reports nothing`() = runTest {
        // Given
        prepareScenario(currentUser = null)
        observeAbandonedSignIns()

        // When
        repository.handleAppPaused()
        repository.handleAppResumed()
        runCurrent()

        // Then
        assertEquals(0, abandonedSignIns)
    }

    @Test
    fun `GIVEN the browser sign in failed to start WHEN the app resumes THEN reports nothing`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            browserSignInError = IllegalStateException("browser unavailable"),
        )
        observeAbandonedSignIns()
        val result = repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)

        // When
        repository.handleAppPaused()
        repository.handleAppResumed()
        runCurrent()

        // Then
        assertIs<IllegalStateException>(result.exceptionOrNull())
        assertEquals(0, abandonedSignIns)
    }

    @Test
    fun `GIVEN the browser link failed to start WHEN the app resumes THEN reports nothing`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            linkError = IllegalStateException("offline"),
        )
        observeAbandonedSignIns()
        val result = repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)

        // When
        repository.handleAppPaused()
        repository.handleAppResumed()
        runCurrent()

        // Then
        assertIs<IllegalStateException>(result.exceptionOrNull())
        assertEquals(0, abandonedSignIns)
    }

    @Test
    fun `GIVEN a browser sign in whose callback signed in WHEN the app resumes THEN reports nothing`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            callback = BrowserCallback.SIGNED_IN,
        )
        observeAbandonedSignIns()
        repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)
        repository.handleBrowserCallback(signInCallbackUrl)
        runCurrent()

        // When
        repository.handleAppPaused()
        repository.handleAppResumed()
        runCurrent()

        // Then
        assertEquals(0, abandonedSignIns)
    }

    @Test
    fun `GIVEN a browser link whose callback linked WHEN the app resumes THEN reports nothing`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            callback = BrowserCallback.SIGNED_IN,
        )
        observeAbandonedSignIns()
        repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)
        repository.handleBrowserCallback(signInCallbackUrl)
        runCurrent()

        // When
        repository.handleAppPaused()
        repository.handleAppResumed()
        runCurrent()

        // Then
        assertEquals(0, abandonedSignIns)
    }

    @Test
    fun `GIVEN a sign in callback still completing WHEN the app resumes THEN reports nothing`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            callback = BrowserCallback.SIGNED_IN,
        )
        observeAbandonedSignIns()
        repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)
        local.reads = CompletableDeferred()
        val completing = backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            repository.handleBrowserCallback(signInCallbackUrl)
        }

        // When
        repository.handleAppPaused()
        repository.handleAppResumed()
        runCurrent()

        // Then
        assertTrue(completing.isActive)
        assertEquals(0, abandonedSignIns)
    }

    @Test
    fun `GIVEN a browser sign in WHEN the callback says it failed THEN reports it abandoned right away`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            callback = BrowserCallback.FAILED,
        )
        observeAbandonedSignIns()
        repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)
        val url = "borarachar://auth-callback?error=access_denied"

        // When
        val result = repository.handleBrowserCallback(url)
        runCurrent()

        // Then
        assertTrue(result.isSuccess)
        assertEquals(1, abandonedSignIns)
    }

    @Test
    fun `GIVEN a browser link WHEN the callback says it failed THEN reports it abandoned right away`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            callback = BrowserCallback.FAILED,
        )
        observeAbandonedSignIns()
        repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)
        val url = "borarachar://auth-callback?error=access_denied"

        // When
        val result = repository.handleBrowserCallback(url)
        runCurrent()

        // Then
        assertTrue(result.isSuccess)
        assertEquals(1, abandonedSignIns)
        assertNull(local.get().pendingLinkProvider)
    }

    @Test
    fun `GIVEN a failed callback already reported WHEN the app resumes THEN reports nothing more`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            callback = BrowserCallback.FAILED,
        )
        observeAbandonedSignIns()
        repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)
        repository.handleBrowserCallback("borarachar://auth-callback?error=access_denied")
        runCurrent()

        // When
        repository.handleAppPaused()
        repository.handleAppResumed()
        runCurrent()

        // Then
        assertEquals(1, abandonedSignIns)
    }

    @Test
    fun `GIVEN a link whose identity belongs to another user WHEN the app resumes from that sign in THEN reports it`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                callback = BrowserCallback.IDENTITY_ALREADY_LINKED,
            )
            observeAbandonedSignIns()
            repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)
            repository.handleBrowserCallback("borarachar://auth-callback?error_code=identity_already_exists")
            runCurrent()

            // When
            repository.handleAppPaused()
            repository.handleAppResumed()
            runCurrent()

            // Then
            assertEquals(listOf(AccountProvider.APPLE), remote.browserSignIns)
            assertNull(local.get().pendingLinkProvider)
            assertEquals(1, abandonedSignIns)
        }

    @Test
    fun `GIVEN the sign in to the identity owner signed in WHEN the app resumes THEN reports nothing`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            callback = BrowserCallback.IDENTITY_ALREADY_LINKED,
        )
        observeAbandonedSignIns()
        repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)
        repository.handleBrowserCallback("borarachar://auth-callback?error_code=identity_already_exists")
        remote.callback = BrowserCallback.SIGNED_IN
        repository.handleBrowserCallback(signInCallbackUrl)
        runCurrent()

        // When
        repository.handleAppPaused()
        repository.handleAppResumed()
        runCurrent()

        // Then
        assertEquals(0, abandonedSignIns)
    }

    @Test
    fun `GIVEN a link whose owner sign in fails to start WHEN the app resumes THEN reported it abandoned once`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                callback = BrowserCallback.IDENTITY_ALREADY_LINKED,
                browserSignInError = IllegalStateException("browser unavailable"),
            )
            observeAbandonedSignIns()
            repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)
            val result =
                repository.handleBrowserCallback("borarachar://auth-callback?error_code=identity_already_exists")

            // When
            repository.handleAppPaused()
            repository.handleAppResumed()
            runCurrent()

            // Then
            assertIs<IllegalStateException>(result.exceptionOrNull())
            assertEquals(1, abandonedSignIns)
        }

    @Test
    fun `GIVEN a browser sign in and a URL that is not a callback WHEN the app resumes THEN reports it abandoned`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                callback = null,
            )
            observeAbandonedSignIns()
            repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)
            repository.handleBrowserCallback("https://app.example/")
            runCurrent()

            // When
            repository.handleAppPaused()
            repository.handleAppResumed()
            runCurrent()

            // Then
            assertEquals(1, abandonedSignIns)
        }

    @Test
    fun `GIVEN a sign in abandoned while nobody observed WHEN a screen starts observing THEN receives nothing`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)
            repository.handleAppPaused()
            repository.handleAppResumed()

            // When
            observeAbandonedSignIns()
            runCurrent()

            // Then
            assertEquals(0, abandonedSignIns)
        }

    @Test
    fun `GIVEN a browser sign in just opened WHEN the app resumes without having left THEN reports nothing`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            observeAbandonedSignIns()
            repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)

            // When
            repository.handleAppResumed()
            runCurrent()

            // Then
            assertTrue(abandoned.isEmpty())
        }

    @Test
    fun `GIVEN a resume with the browser still open WHEN the app leaves and comes back THEN it was cancelled`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            observeAbandonedSignIns()
            repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)
            repository.handleAppResumed()
            runCurrent()

            // When
            repository.handleAppPaused()
            repository.handleAppResumed()
            runCurrent()

            // Then
            assertEquals(listOf(AbandonedBrowserSignIn.CANCELLED), abandoned)
        }

    @Test
    fun `GIVEN a pause before the browser opened WHEN the app resumes without leaving THEN reports nothing`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            observeAbandonedSignIns()
            repository.handleAppPaused()
            repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)

            // When
            repository.handleAppResumed()
            runCurrent()

            // Then
            assertTrue(abandoned.isEmpty())
        }

    @Test
    fun `GIVEN a browser sign in the app left for WHEN the app comes back without a callback THEN it was cancelled`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            observeAbandonedSignIns()
            repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)
            repository.handleAppPaused()

            // When
            repository.handleAppResumed()
            runCurrent()

            // Then
            assertEquals(listOf(AbandonedBrowserSignIn.CANCELLED), abandoned)
        }

    @Test
    fun `GIVEN a link whose identity has an owner WHEN the return resumes the app THEN keeps the owner sign in open`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                callback = BrowserCallback.IDENTITY_ALREADY_LINKED,
            )
            observeAbandonedSignIns()
            repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)
            repository.handleAppPaused()
            repository.handleBrowserCallback("borarachar://auth-callback?error_code=identity_already_exists")

            // When
            repository.handleAppResumed()
            runCurrent()

            // Then
            assertEquals(listOf(AccountProvider.APPLE), remote.browserSignIns)
            assertTrue(abandoned.isEmpty())
        }

    @Test
    fun `GIVEN the owner sign in kept open WHEN the app leaves and comes back THEN it was cancelled`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            callback = BrowserCallback.IDENTITY_ALREADY_LINKED,
        )
        observeAbandonedSignIns()
        repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)
        repository.handleAppPaused()
        repository.handleBrowserCallback("borarachar://auth-callback?error_code=identity_already_exists")
        repository.handleAppResumed()
        runCurrent()

        // When
        repository.handleAppPaused()
        repository.handleAppResumed()
        runCurrent()

        // Then
        assertEquals(listOf(AbandonedBrowserSignIn.CANCELLED), abandoned)
    }

    @Test
    fun `GIVEN a browser sign in WHEN the callback says the person cancelled THEN cancels at once`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            callback = BrowserCallback.CANCELLED,
        )
        observeAbandonedSignIns()
        repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)
        repository.handleAppPaused()

        // When
        val result = repository.handleBrowserCallback("borarachar://auth-callback?error=access_denied")
        runCurrent()

        // Then
        assertTrue(result.isSuccess)
        assertEquals(listOf(AbandonedBrowserSignIn.CANCELLED), abandoned)
    }

    @Test
    fun `GIVEN a browser link WHEN the callback says the person cancelled THEN cancels and clears the link`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                callback = BrowserCallback.CANCELLED,
            )
            observeAbandonedSignIns()
            repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)
            repository.handleAppPaused()

            // When
            val result = repository.handleBrowserCallback("borarachar://auth-callback?error=user_cancelled_authorize")
            runCurrent()

            // Then
            assertTrue(result.isSuccess)
            assertEquals(listOf(AbandonedBrowserSignIn.CANCELLED), abandoned)
            assertNull(local.get().pendingLinkProvider)
            assertTrue(remote.browserSignIns.isEmpty())
        }

    @Test
    fun `GIVEN a cancel callback already reported WHEN the app comes back THEN reports nothing more`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            callback = BrowserCallback.CANCELLED,
        )
        observeAbandonedSignIns()
        repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)
        repository.handleAppPaused()
        repository.handleBrowserCallback("borarachar://auth-callback?error=access_denied")
        runCurrent()

        // When
        repository.handleAppResumed()
        runCurrent()

        // Then
        assertEquals(listOf(AbandonedBrowserSignIn.CANCELLED), abandoned)
    }

    @Test
    fun `GIVEN a browser sign in WHEN the callback says it failed THEN reports a failure`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            callback = BrowserCallback.FAILED,
        )
        observeAbandonedSignIns()
        repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)
        repository.handleAppPaused()

        // When
        repository.handleBrowserCallback("borarachar://auth-callback?error=server_error")
        runCurrent()

        // Then
        assertEquals(listOf(AbandonedBrowserSignIn.FAILED), abandoned)
    }

    @Test
    fun `GIVEN a Google session signing in to Apple WHEN the identity has an owner THEN reports a failure`() = runTest {
        // Given
        prepareScenario(
            currentUser = googleUser,
            callback = BrowserCallback.IDENTITY_ALREADY_LINKED,
        )
        observeAbandonedSignIns()
        repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)
        repository.handleAppPaused()

        // When
        val result =
            repository.handleBrowserCallback("borarachar://auth-callback?error_code=identity_already_exists")
        runCurrent()

        // Then
        assertTrue(result.isSuccess)
        assertEquals(listOf(AccountProvider.APPLE), remote.browserSignIns)
        assertEquals(listOf(AbandonedBrowserSignIn.FAILED), abandoned)
    }

    @Test
    fun `GIVEN a link whose owner sign in fails to start WHEN the callback arrives THEN reports a failure`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            callback = BrowserCallback.IDENTITY_ALREADY_LINKED,
            browserSignInError = IllegalStateException("browser unavailable"),
        )
        observeAbandonedSignIns()
        repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)
        repository.handleAppPaused()

        // When
        val result =
            repository.handleBrowserCallback("borarachar://auth-callback?error_code=identity_already_exists")
        runCurrent()

        // Then
        assertIs<IllegalStateException>(result.exceptionOrNull())
        assertEquals(listOf(AbandonedBrowserSignIn.FAILED), abandoned)
    }

    @Test
    fun `GIVEN an open browser trip and an unreadable account WHEN an error callback arrives THEN reports a failure`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                callback = BrowserCallback.FAILED,
            )
            observeAbandonedSignIns()
            repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)
            repository.handleAppPaused()
            local.getError = IllegalStateException("database closed")

            // When
            val result = repository.handleBrowserCallback("borarachar://auth-callback?error=server_error")
            runCurrent()

            // Then
            assertIs<IllegalStateException>(result.exceptionOrNull())
            assertEquals(listOf(AbandonedBrowserSignIn.FAILED), abandoned)
        }

    @Test
    fun `GIVEN an open browser trip and an unreadable account WHEN a sign in callback arrives THEN reports nothing`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                callback = BrowserCallback.SIGNED_IN,
            )
            observeAbandonedSignIns()
            repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)
            repository.handleAppPaused()
            local.getError = IllegalStateException("database closed")

            // When
            val result = repository.handleBrowserCallback(signInCallbackUrl)
            runCurrent()

            // Then
            assertIs<IllegalStateException>(result.exceptionOrNull())
            assertTrue(abandoned.isEmpty())
        }

    @Test
    fun `GIVEN a failed callback after a process death WHEN the app comes back THEN reports nothing`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            callback = BrowserCallback.FAILED,
        )
        observeAbandonedSignIns()
        repository.handleBrowserCallback("borarachar://auth-callback?error=server_error")

        // When
        repository.handleAppResumed()
        runCurrent()

        // Then
        assertTrue(abandoned.isEmpty())
    }

    @Test
    fun `GIVEN no browser trip and an unreadable account WHEN a callback arrives THEN fails and reports nothing`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                callback = BrowserCallback.SIGNED_IN,
            )
            observeAbandonedSignIns()
            local.getError = IllegalStateException("database closed")

            // When
            val result = repository.handleBrowserCallback(signInCallbackUrl)
            runCurrent()

            // Then
            assertIs<IllegalStateException>(result.exceptionOrNull())
            assertTrue(abandoned.isEmpty())
        }

    @Test
    fun `GIVEN a pending link from before a process death WHEN the owner sign in fails THEN reports nothing`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                pendingLinkProvider = AccountProvider.APPLE,
                callback = BrowserCallback.IDENTITY_ALREADY_LINKED,
                browserSignInError = IllegalStateException("browser unavailable"),
            )
            observeAbandonedSignIns()

            // When
            val result =
                repository.handleBrowserCallback("borarachar://auth-callback?error_code=identity_already_exists")
            runCurrent()

            // Then
            assertIs<IllegalStateException>(result.exceptionOrNull())
            assertTrue(abandoned.isEmpty())
        }

    @Test
    fun `GIVEN linking Apple fails for another reason WHEN connecting it with the name THEN fails and saves no name`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                linkError = IllegalStateException("offline"),
            )

            // When
            val result = signInWithApple(fullName = appleName)

            // Then
            assertIs<IllegalStateException>(result.exceptionOrNull())
            assertTrue(remote.savedDisplayNames.isEmpty())
            assertTrue(remote.signedInTokens.isEmpty())
            assertEquals(AccountStatus.LocalOnly, repository.observeStatus().first())
        }

    @Test
    fun `GIVEN no session WHEN signing in with Google in the browser THEN remembers Google as the browser sign in`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)

            // When
            repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)

            // Then
            assertEquals(AccountProvider.GOOGLE.code, local.get().browserSignInProvider)
        }

    @Test
    fun `GIVEN a Google session WHEN signing in with Apple in the browser THEN remembers the Apple browser sign in`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = googleUser,
                browserSignInProvider = AccountProvider.GOOGLE,
            )

            // When
            repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)

            // Then
            assertEquals(AccountProvider.APPLE.code, local.get().browserSignInProvider)
        }

    @Test
    fun `GIVEN an anonymous user WHEN linking Google in the browser THEN remembers Google as the browser sign in`() =
        runTest {
            // Given
            prepareScenario(currentUser = anonymousUser)

            // When
            repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)

            // Then
            assertEquals(listOf(AccountProvider.GOOGLE), remote.browserLinks)
            assertEquals(AccountProvider.GOOGLE.code, local.get().browserSignInProvider)
            assertEquals(AccountProvider.GOOGLE.code, local.get().pendingLinkProvider)
        }

    @Test
    fun `GIVEN an app start without a callback WHEN observing the returning browser sign in THEN there is none`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                browserSignInProvider = AccountProvider.GOOGLE,
            )

            // When
            val returning = repository.observeReturningBrowserSignIn().first()

            // Then
            assertNull(returning)
        }

    @Test
    fun `GIVEN a Google browser sign in WHEN its callback arrives THEN shows Google as the returning sign in`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                browserSignInProvider = AccountProvider.GOOGLE,
                callback = BrowserCallback.SIGNED_IN,
            )
            val url = "https://app.example/#access_token=abc"

            // When
            val result = repository.handleBrowserCallback(url)

            // Then
            assertTrue(result.isSuccess)
            assertEquals(AccountProvider.GOOGLE, repository.observeReturningBrowserSignIn().first())
        }

    @Test
    fun `GIVEN an anonymous user linking Apple in the browser WHEN its callback arrives THEN shows Apple`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            callback = BrowserCallback.SIGNED_IN,
        )
        repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)
        val url = "https://app.example/#access_token=abc"

        // When
        repository.handleBrowserCallback(url)

        // Then
        assertEquals(AccountProvider.APPLE, repository.observeReturningBrowserSignIn().first())
        assertNull(local.get().pendingLinkProvider)
    }

    @Test
    fun `GIVEN a returning Google sign in WHEN the Google session is mirrored THEN the returning sign in ends`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                browserSignInProvider = AccountProvider.GOOGLE,
                callback = BrowserCallback.SIGNED_IN,
            )
            startMirroring()
            repository.handleBrowserCallback("https://app.example/#access_token=abc")

            // When
            sessions.emit(googleUser)
            runCurrent()

            // Then
            assertNull(repository.observeReturningBrowserSignIn().first())
            assertEquals(AccountStatus.Connected("user-1", AccountProvider.GOOGLE), repository.observeStatus().first())
        }

    @Test
    fun `GIVEN a returning Apple sign in WHEN an anonymous session is mirrored THEN the returning sign in ends`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                browserSignInProvider = AccountProvider.APPLE,
                callback = BrowserCallback.SIGNED_IN,
            )
            startMirroring()
            repository.handleBrowserCallback("https://app.example/#access_token=abc")

            // When
            sessions.emit(anonymousUser)
            runCurrent()

            // Then
            assertNull(repository.observeReturningBrowserSignIn().first())
        }

    @Test
    fun `GIVEN a returning Google sign in WHEN no session is mirrored THEN the returning sign in ends`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            browserSignInProvider = AccountProvider.GOOGLE,
            callback = BrowserCallback.SIGNED_IN,
        )
        startMirroring()
        repository.handleBrowserCallback("https://app.example/#access_token=abc")

        // When
        sessions.emit(null)
        runCurrent()

        // Then
        assertNull(repository.observeReturningBrowserSignIn().first())
    }

    @Test
    fun `GIVEN the session mirrored before the saved provider is read WHEN the callback arrives THEN shows nothing`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                browserSignInProvider = AccountProvider.GOOGLE,
                callback = BrowserCallback.SIGNED_IN,
            )
            startMirroring()
            local.beforeNextGet = {
                sessions.emit(googleUser)
                yield()
            }

            // When
            repository.handleBrowserCallback("https://app.example/#access_token=abc")

            // Then
            assertNull(repository.observeReturningBrowserSignIn().first())
            assertEquals(AccountStatus.Connected("user-1", AccountProvider.GOOGLE), repository.observeStatus().first())
        }

    @Test
    fun `GIVEN a Google browser sign in WHEN a URL that is not a callback arrives THEN shows no returning sign in`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                browserSignInProvider = AccountProvider.GOOGLE,
                callback = null,
            )
            val url = "https://app.example/"

            // When
            repository.handleBrowserCallback(url)

            // Then
            assertNull(repository.observeReturningBrowserSignIn().first())
        }

    @Test
    fun `GIVEN a Google browser sign in WHEN its callback failed THEN shows no returning sign in`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            browserSignInProvider = AccountProvider.GOOGLE,
            callback = BrowserCallback.FAILED,
        )
        val url = "https://app.example/#error=access_denied"

        // When
        repository.handleBrowserCallback(url)

        // Then
        assertNull(repository.observeReturningBrowserSignIn().first())
    }

    @Test
    fun `GIVEN a pending Apple link WHEN the identity belongs to another user THEN shows no returning sign in`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                pendingLinkProvider = AccountProvider.APPLE,
                browserSignInProvider = AccountProvider.APPLE,
                callback = BrowserCallback.IDENTITY_ALREADY_LINKED,
            )
            val url = "https://app.example/#error_code=identity_already_exists"

            // When
            repository.handleBrowserCallback(url)

            // Then
            assertNull(repository.observeReturningBrowserSignIn().first())
            assertEquals(listOf(AccountProvider.APPLE), remote.browserSignIns)
        }

    @Test
    fun `GIVEN an old install with no saved browser sign in WHEN a sign in callback arrives THEN shows nothing`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                callback = BrowserCallback.SIGNED_IN,
            )
            val url = "https://app.example/#access_token=abc"

            // When
            val result = repository.handleBrowserCallback(url)

            // Then
            assertTrue(result.isSuccess)
            assertNull(repository.observeReturningBrowserSignIn().first())
        }

    @Test
    fun `GIVEN an earlier returning sign in already mirrored WHEN a second callback arrives THEN shows it again`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = googleUser,
                browserSignInProvider = AccountProvider.GOOGLE,
                callback = BrowserCallback.SIGNED_IN,
            )
            startMirroring()
            repository.handleBrowserCallback("borarachar://auth-callback?code=first")
            sessions.emit(googleUser)
            runCurrent()
            repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)

            // When
            repository.handleBrowserCallback("borarachar://auth-callback?code=second")

            // Then
            assertEquals(AccountProvider.APPLE, repository.observeReturningBrowserSignIn().first())
        }

    @Test
    fun `GIVEN a Google session with an email WHEN the session is mirrored THEN the account keeps that email`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            startMirroring()

            // When
            sessions.emit(googleUserWithEmail)
            runCurrent()

            // Then
            assertEquals(pierreEmail, repository.observeAccount().first().email)
        }

    @Test
    fun `GIVEN an Apple session with an email WHEN the session is mirrored THEN the account keeps that email`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            startMirroring()

            // When
            sessions.emit(appleUserWithEmail)
            runCurrent()

            // Then
            assertEquals(appleRelayEmail, repository.observeAccount().first().email)
        }

    @Test
    fun `GIVEN a Google session without an email WHEN the session is mirrored THEN the account has no email`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            startMirroring()

            // When
            sessions.emit(googleUser)
            runCurrent()

            // Then
            val account = repository.observeAccount().first()
            assertEquals(AccountStatus.Connected("user-1", AccountProvider.GOOGLE), account.status)
            assertNull(account.email)
        }

    @Test
    fun `GIVEN an anonymous session with a recovery email WHEN it is mirrored THEN the account has no email`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            startMirroring()

            // When
            sessions.emit(restoredUserWithRecoveryEmail)
            runCurrent()

            // Then
            val account = repository.observeAccount().first()
            assertEquals(AccountStatus.Anonymous("restored"), account.status)
            assertNull(account.email)
        }

    @Test
    fun `GIVEN a connected account with an email WHEN the session ends THEN the account has no email`() = runTest {
        // Given
        prepareScenario(currentUser = null)
        startMirroring()
        sessions.emit(googleUserWithEmail)
        runCurrent()

        // When
        sessions.emit(null)
        runCurrent()

        // Then
        val account = repository.observeAccount().first()
        assertEquals(AccountStatus.LocalOnly, account.status)
        assertNull(account.email)
    }

    @Test
    fun `GIVEN a connected account with an email WHEN an anonymous session is mirrored THEN drops the email`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            startMirroring()
            sessions.emit(googleUserWithEmail)
            runCurrent()

            // When
            sessions.emit(anonymousUser)
            runCurrent()

            // Then
            val account = repository.observeAccount().first()
            assertEquals(AccountStatus.Anonymous("anonymous"), account.status)
            assertNull(account.email)
        }

    @Test
    fun `GIVEN no session WHEN signing in with Google THEN the account keeps the Google email`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            idTokenUser = googleUserWithEmail,
        )

        // When
        val result = repository.signInWithIdToken(
            provider = AccountProvider.GOOGLE,
            idToken = "token",
            rawNonce = null,
            fullName = null,
            authorizationCode = null,
        )

        // Then
        assertEquals(ConnectResult.SIGNED_IN, result.getOrNull())
        assertEquals(pierreEmail, repository.observeAccount().first().email)
    }

    @Test
    fun `GIVEN a Google session with an email WHEN ensuring registration THEN the account keeps that email`() =
        runTest {
            // Given
            prepareScenario(currentUser = googleUserWithEmail)

            // When
            repository.ensureRegistered()

            // Then
            assertEquals(pierreEmail, repository.observeAccount().first().email)
        }

    @Test
    fun `GIVEN no sign out scheduled WHEN scheduling the sign out once synced THEN the account reports it`() = runTest {
        // Given
        prepareScenario(currentUser = googleUserWithEmail)
        val isScheduled = true

        // When
        repository.updateSignOutWhenSynced(isScheduled)

        // Then
        assertTrue(repository.observeAccount().first().signOutWhenSynced)
    }

    @Test
    fun `GIVEN a sign out scheduled once synced WHEN turning it off THEN the account no longer reports it`() = runTest {
        // Given
        prepareScenario(currentUser = googleUserWithEmail)
        repository.updateSignOutWhenSynced(true)
        val isScheduled = false

        // When
        repository.updateSignOutWhenSynced(isScheduled)

        // Then
        assertFalse(repository.observeAccount().first().signOutWhenSynced)
    }

    @Test
    fun `GIVEN a Google account with a scheduled sign out WHEN it comes back anonymous THEN drops the schedule`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            remote.sessionUsers.value = googleUser
            repository.ensureRegistered()
            repository.updateSignOutWhenSynced(true)
            remote.sessionUsers.value = googleUser.copy(
                socialProvider = null,
                linkedProviders = emptyList(),
            )

            // When
            repository.ensureRegistered()

            // Then
            val account = repository.observeAccount().first()
            assertEquals(AccountStatus.Anonymous("user-1"), account.status)
            assertFalse(account.signOutWhenSynced)
        }

    @Test
    fun `GIVEN an anonymous account with a scheduled sign out WHEN ensuring registration THEN keeps the schedule`() =
        runTest {
            // Given
            prepareScenario(currentUser = anonymousUser)
            repository.ensureRegistered()
            repository.updateSignOutWhenSynced(true)

            // When
            repository.ensureRegistered()

            // Then
            assertTrue(repository.observeAccount().first().signOutWhenSynced)
        }

    @Test
    fun `GIVEN a Google account with a scheduled sign out WHEN signing out THEN ends the session as local only`() =
        runTest {
            // Given
            prepareScenario(currentUser = googleUserWithEmail)
            repository.ensureRegistered()
            repository.updateSignOutWhenSynced(true)

            // When
            repository.signOut()

            // Then
            val account = repository.observeAccount().first()
            assertEquals(1, remote.signOutCount)
            assertEquals(AccountStatus.LocalOnly, account.status)
            assertNull(account.email)
            assertNull(account.recoveryCode)
            assertFalse(account.signOutWhenSynced)
        }

    @Test
    fun `GIVEN an anonymous user with a recovery code WHEN signing out THEN forgets the code and goes local only`() =
        runTest {
            // Given
            prepareScenario(currentUser = anonymousUser)
            repository.ensureRegistered()
            repository.createRecoveryCode()

            // When
            repository.signOut()

            // Then
            val account = repository.observeAccount().first()
            assertEquals(1, remote.signOutCount)
            assertEquals(AccountStatus.LocalOnly, account.status)
            assertNull(account.recoveryCode)
            assertNull(account.email)
            assertFalse(account.signOutWhenSynced)
            assertNull(repository.getCurrentUserOrNull())
        }

    @Test
    fun `GIVEN ending the server session fails WHEN signing out THEN fails and keeps the account as it was`() =
        runTest {
            // Given
            prepareScenario(currentUser = googleUserWithEmail)
            repository.ensureRegistered()
            repository.updateSignOutWhenSynced(true)
            val before = repository.observeAccount().first()
            remote.signOutError = IllegalStateException("offline")

            // When
            val error = runCatching { repository.signOut() }.exceptionOrNull()

            // Then
            assertIs<IllegalStateException>(error)
            assertEquals(before, repository.observeAccount().first())
            assertEquals(AccountStatus.Connected("user-1", AccountProvider.GOOGLE), before.status)
            assertEquals(pierreEmail, before.email)
            assertTrue(before.signOutWhenSynced)
        }

    @Test
    fun `GIVEN a Google sign in and its session WHEN the session ends on its own THEN drops the scheduled sign out`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            startMirroring()
            sessions.emit(googleUserWithEmail)
            runCurrent()
            repository.updateSignOutWhenSynced(true)

            // When
            sessions.emit(null)
            runCurrent()

            // Then
            val account = repository.observeAccount().first()
            assertEquals(AccountStatus.LocalOnly, account.status)
            assertFalse(account.signOutWhenSynced)
        }

    @Test
    fun `GIVEN a Google account with a scheduled sign out WHEN the session switches to another user THEN drops it`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            startMirroring()
            sessions.emit(googleUserWithEmail)
            runCurrent()
            repository.updateSignOutWhenSynced(true)

            // When
            sessions.emit(appleUserWithEmail)
            runCurrent()

            // Then
            val account = repository.observeAccount().first()
            assertEquals(AccountStatus.Connected("apple-user", AccountProvider.APPLE), account.status)
            assertFalse(account.signOutWhenSynced)
        }

    @Test
    fun `GIVEN a Google account WHEN the session switches to another user THEN the account awaits its full sync`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            startMirroring()
            sessions.emit(googleUserWithEmail)
            runCurrent()

            // When
            sessions.emit(appleUserWithEmail)
            runCurrent()

            // Then
            assertTrue(repository.observeAccount().first().awaitsFullSync)
        }

    @Test
    fun `GIVEN a Google account WHEN its session refreshes THEN the account awaits no full sync`() = runTest {
        // Given
        prepareScenario(currentUser = null)
        startMirroring()
        sessions.emit(googleUserWithEmail)
        runCurrent()

        // When
        sessions.emit(googleUserWithEmail.copy(displayName = "Pierre Vieira"))
        runCurrent()

        // Then
        assertFalse(repository.observeAccount().first().awaitsFullSync)
    }

    @Test
    fun `GIVEN an account awaiting its full sync WHEN the session ends THEN it awaits no more`() = runTest {
        // Given
        prepareScenario(currentUser = null)
        startMirroring()
        sessions.emit(googleUserWithEmail)
        runCurrent()
        repository.updateAwaitsFullSync(true)

        // When
        sessions.emit(null)
        runCurrent()

        // Then
        assertFalse(repository.observeAccount().first().awaitsFullSync)
    }

    @Test
    fun `GIVEN a Google account with a scheduled sign out WHEN its session refreshes THEN keeps it`() = runTest {
        // Given
        prepareScenario(currentUser = null)
        startMirroring()
        sessions.emit(googleUserWithEmail)
        runCurrent()
        repository.updateSignOutWhenSynced(true)

        // When
        sessions.emit(googleUserWithEmail.copy(displayName = "Pierre Vieira"))
        runCurrent()

        // Then
        assertTrue(repository.observeAccount().first().signOutWhenSynced)
    }

    @Test
    fun `GIVEN a sign in left from the profile WHEN its callback relaunches the app THEN returns to the profile`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                browserSignInProvider = AccountProvider.GOOGLE,
                browserSignInFromProfile = true,
                callback = BrowserCallback.SIGNED_IN,
            )
            val url = "https://app.example/#access_token=abc"

            // When
            repository.handleBrowserCallback(url)

            // Then
            assertEquals(AccountProvider.GOOGLE, repository.observeBrowserSignInReturningToProfile().first())
        }

    @Test
    fun `GIVEN a sign in left from the groups WHEN its callback relaunches the app THEN stays where it lands`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                browserSignInProvider = AccountProvider.GOOGLE,
                callback = BrowserCallback.SIGNED_IN,
            )
            val url = "https://app.example/#access_token=abc"

            // When
            repository.handleBrowserCallback(url)

            // Then
            assertEquals(AccountProvider.GOOGLE, repository.observeReturningBrowserSignIn().first())
            assertNull(repository.observeBrowserSignInReturningToProfile().first())
        }

    @Test
    fun `GIVEN a profile link opened by this app WHEN its callback arrives THEN keeps the profile on screen`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                callback = BrowserCallback.SIGNED_IN,
            )
            repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = true)
            val url = "https://app.example/#access_token=abc"

            // When
            repository.handleBrowserCallback(url)

            // Then
            assertTrue(local.get().browserSignInFromProfile)
            assertEquals(AccountProvider.APPLE, repository.observeReturningBrowserSignIn().first())
            assertNull(repository.observeBrowserSignInReturningToProfile().first())
        }

    @Test
    fun `GIVEN no session WHEN signing in with Apple natively THEN keeps its authorization code`() = runTest {
        // Given
        prepareScenario(currentUser = null)

        // When
        val result = signInWithApple(authorizationCode = appleAuthorizationCode)

        // Then
        assertEquals(ConnectResult.SIGNED_IN, result.getOrNull())
        assertEquals(listOf<AppleToken>(AppleToken.AuthorizationCode(appleAuthorizationCode)), remote.keptAppleTokens)
    }

    @Test
    fun `GIVEN an anonymous user WHEN connecting Apple natively THEN keeps its authorization code`() = runTest {
        // Given
        prepareScenario(currentUser = anonymousUser)

        // When
        val result = signInWithApple(authorizationCode = appleAuthorizationCode)

        // Then
        assertEquals(ConnectResult.LINKED, result.getOrNull())
        assertEquals(listOf<AppleToken>(AppleToken.AuthorizationCode(appleAuthorizationCode)), remote.keptAppleTokens)
    }

    @Test
    fun `GIVEN a Google session WHEN switching to Apple natively THEN keeps its authorization code`() = runTest {
        // Given
        prepareScenario(currentUser = googleUser)

        // When
        val result = signInWithApple(authorizationCode = appleAuthorizationCode)

        // Then
        assertEquals(ConnectResult.SWITCHED, result.getOrNull())
        assertEquals(listOf<AppleToken>(AppleToken.AuthorizationCode(appleAuthorizationCode)), remote.keptAppleTokens)
    }

    @Test
    fun `GIVEN an Apple identity of another user WHEN connecting Apple natively THEN keeps its authorization code`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = anonymousUser,
                linkError = IdentityAlreadyLinkedException(),
            )

            // When
            val result = signInWithApple(authorizationCode = appleAuthorizationCode)

            // Then
            assertEquals(ConnectResult.SWITCHED, result.getOrNull())
            assertEquals(
                listOf<AppleToken>(AppleToken.AuthorizationCode(appleAuthorizationCode)),
                remote.keptAppleTokens,
            )
        }

    @Test
    fun `GIVEN a Google sign in with a code WHEN signing in with Google THEN keeps no Apple token`() = runTest {
        // Given
        prepareScenario(currentUser = null)

        // When
        val result = repository.signInWithIdToken(
            provider = AccountProvider.GOOGLE,
            idToken = "token",
            rawNonce = null,
            fullName = null,
            authorizationCode = appleAuthorizationCode,
        )

        // Then
        assertEquals(ConnectResult.SIGNED_IN, result.getOrNull())
        assertTrue(remote.keptAppleTokens.isEmpty())
    }

    @Test
    fun `GIVEN an Apple sign in without a code WHEN signing in with Apple THEN keeps no Apple token`() = runTest {
        // Given
        prepareScenario(currentUser = null)

        // When
        val result = signInWithApple(authorizationCode = null)

        // Then
        assertEquals(ConnectResult.SIGNED_IN, result.getOrNull())
        assertTrue(remote.keptAppleTokens.isEmpty())
    }

    @Test
    fun `GIVEN the server fails to keep the Apple token WHEN signing in with Apple THEN still signs in`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            idTokenUser = appleUserWithName,
        )
        remote.keepAppleTokenError = IllegalStateException("server error")

        // When
        val result = signInWithApple(authorizationCode = appleAuthorizationCode)

        // Then
        assertEquals(ConnectResult.SIGNED_IN, result.getOrNull())
        assertTrue(remote.keptAppleTokens.isEmpty())
        assertEquals(AccountStatus.Connected("apple-user", AccountProvider.APPLE), repository.observeStatus().first())
    }

    @Test
    fun `GIVEN linking Apple fails WHEN connecting Apple natively THEN fails and keeps no Apple token`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            linkError = IllegalStateException("offline"),
        )

        // When
        val result = signInWithApple(authorizationCode = appleAuthorizationCode)

        // Then
        assertIs<IllegalStateException>(result.exceptionOrNull())
        assertTrue(remote.keptAppleTokens.isEmpty())
    }

    @Test
    fun `GIVEN a failed read of the account WHEN an Apple refresh token arrives THEN keeps the next one`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            browserSignInProvider = AccountProvider.APPLE,
        )
        startKeepingAppleTokens()
        local.getError = IllegalStateException("database closed")
        remote.appleRefreshTokens.emit("refresh-lost")
        runCurrent()
        local.getError = null

        // When
        remote.appleRefreshTokens.emit("refresh-next")
        runCurrent()

        // Then
        assertEquals(listOf<AppleToken>(AppleToken.RefreshToken("refresh-next")), remote.keptAppleTokens)
    }

    @Test
    fun `GIVEN a Google account WHEN the same user is mirrored without Google THEN offers no new recovery code`() =
        runTest {
            // Given
            prepareScenario(currentUser = googleUser)
            repository.ensureRegistered()
            startMirroring()

            // When
            sessions.emit(googleUser.copy(socialProvider = null))
            runCurrent()

            // Then
            val account = repository.observeAccount().first()
            assertEquals(AccountStatus.Anonymous("user-1"), account.status)
            assertNull(account.recoveryCode)
            assertEquals(RecoveryCodePrompt.SAVED, account.recoveryCodePrompt)
        }

    @Test
    fun `GIVEN both identities WHEN signing in with Apple THEN the device shows Apple whichever was linked first`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = googleUser,
                idTokenUser = googleAndAppleUser,
            )

            // When
            repository.signInWithIdToken(
                provider = AccountProvider.APPLE,
                idToken = "token",
                rawNonce = "nonce",
                fullName = null,
                authorizationCode = null,
            )

            // Then
            val status = repository.observeAccount().first().status
            assertEquals(AccountStatus.Connected("user-1", AccountProvider.APPLE), status)
        }

    @Test
    fun `GIVEN a sign in with Apple WHEN a refresh ranks Google first THEN the device keeps showing Apple`() = runTest {
        // Given
        prepareScenario(
            currentUser = googleUser,
            idTokenUser = googleAndAppleUser,
        )
        repository.signInWithIdToken(
            provider = AccountProvider.APPLE,
            idToken = "token",
            rawNonce = "nonce",
            fullName = null,
            authorizationCode = null,
        )
        startMirroring()

        // When
        sessions.emit(googleAndAppleUser)
        runCurrent()

        // Then
        val status = repository.observeAccount().first().status
        assertEquals(AccountStatus.Connected("user-1", AccountProvider.APPLE), status)
    }

    @Test
    fun `GIVEN no provider kept on the device WHEN the session is mirrored THEN follows the latest sign in`() =
        runTest {
            // Given
            prepareScenario(currentUser = googleUser)
            repository.ensureRegistered()
            startMirroring()

            // When
            sessions.emit(
                googleAndAppleUser.copy(
                    socialProvider = AccountProvider.APPLE,
                    linkedProviders = appleFirst,
                ),
            )
            runCurrent()

            // Then
            val status = repository.observeAccount().first().status
            assertEquals(AccountStatus.Connected("user-1", AccountProvider.APPLE), status)
        }

    @Test
    fun `GIVEN a sign in with Apple WHEN the user no longer holds Apple THEN falls back to the one it holds`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = googleUser,
                idTokenUser = googleAndAppleUser,
            )
            repository.signInWithIdToken(
                provider = AccountProvider.APPLE,
                idToken = "token",
                rawNonce = "nonce",
                fullName = null,
                authorizationCode = null,
            )
            startMirroring()

            // When
            sessions.emit(googleUser)
            runCurrent()

            // Then
            val status = repository.observeAccount().first().status
            assertEquals(AccountStatus.Connected("user-1", AccountProvider.GOOGLE), status)
        }

    @Test
    fun `GIVEN a sign in with Apple WHEN another user is mirrored THEN does not carry Apple over`() = runTest {
        // Given
        prepareScenario(
            currentUser = googleUser,
            idTokenUser = googleAndAppleUser,
        )
        repository.signInWithIdToken(
            provider = AccountProvider.APPLE,
            idToken = "token",
            rawNonce = "nonce",
            fullName = null,
            authorizationCode = null,
        )
        startMirroring()

        // When
        sessions.emit(googleAndAppleUser.copy(userId = "user-2"))
        runCurrent()

        // Then
        val status = repository.observeAccount().first().status
        assertEquals(AccountStatus.Connected("user-2", AccountProvider.GOOGLE), status)
    }

    @Test
    fun `GIVEN a browser sign in with Apple WHEN its session and a refresh are mirrored THEN shows Apple`() = runTest {
        // Given
        prepareScenario(
            currentUser = googleUser,
            callback = BrowserCallback.SIGNED_IN,
        )
        repository.ensureRegistered()
        startMirroring()
        repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = true)
        repository.handleBrowserCallback(signInCallbackUrl)

        // When
        sessions.emit(googleAndAppleUser)
        runCurrent()
        sessions.emit(googleAndAppleUser.copy(displayName = "Pierre V"))
        runCurrent()

        // Then
        val status = repository.observeAccount().first().status
        assertEquals(AccountStatus.Connected("user-1", AccountProvider.APPLE), status)
    }

    @Test
    fun `GIVEN a Google account WHEN another anonymous user is mirrored THEN keeps its recovery code prompt`() =
        runTest {
            // Given
            prepareScenario(currentUser = googleUser)
            repository.ensureRegistered()
            startMirroring()

            // When
            sessions.emit(anonymousUser)
            runCurrent()

            // Then
            assertEquals(RecoveryCodePrompt.SAVED, repository.observeAccount().first().recoveryCodePrompt)
        }

    @Test
    fun `GIVEN an Apple browser sign in WHEN its refresh token arrives THEN keeps it`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            browserSignInProvider = AccountProvider.APPLE,
        )
        startKeepingAppleTokens()

        // When
        remote.appleRefreshTokens.emit("refresh-1")
        runCurrent()

        // Then
        assertEquals(listOf<AppleToken>(AppleToken.RefreshToken("refresh-1")), remote.keptAppleTokens)
    }

    @Test
    fun `GIVEN no browser sign in WHEN a refresh token arrives THEN keeps nothing`() = runTest {
        // Given
        prepareScenario(currentUser = null)
        startKeepingAppleTokens()

        // When
        remote.appleRefreshTokens.emit("refresh-1")
        runCurrent()

        // Then
        assertTrue(remote.keptAppleTokens.isEmpty())
    }

    @Test
    fun `GIVEN a Google browser sign in WHEN a refresh token arrives THEN keeps nothing`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            browserSignInProvider = AccountProvider.GOOGLE,
        )
        startKeepingAppleTokens()

        // When
        remote.appleRefreshTokens.emit("refresh-1")
        runCurrent()

        // Then
        assertTrue(remote.keptAppleTokens.isEmpty())
    }

    @Test
    fun `GIVEN keeping one refresh token failed WHEN the next one arrives THEN keeps the next one`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            browserSignInProvider = AccountProvider.APPLE,
        )
        startKeepingAppleTokens()
        remote.keepAppleTokenError = IllegalStateException("server error")
        remote.appleRefreshTokens.emit("refresh-1")
        advanceTimeBy(10.seconds)
        runCurrent()
        remote.keepAppleTokenError = null

        // When
        remote.appleRefreshTokens.emit("refresh-2")
        runCurrent()

        // Then
        assertEquals(listOf<AppleToken>(AppleToken.RefreshToken("refresh-2")), remote.keptAppleTokens)
    }

    @Test
    fun `GIVEN a failed upload of an Apple refresh token WHEN the server is back THEN a retry keeps it`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            browserSignInProvider = AccountProvider.APPLE,
        )
        startKeepingAppleTokens()
        remote.keepAppleTokenError = IllegalStateException("server error")
        remote.appleRefreshTokens.emit("refresh-1")
        runCurrent()

        // When
        remote.keepAppleTokenError = null
        advanceTimeBy(10.seconds)
        runCurrent()

        // Then
        assertEquals(listOf<AppleToken>(AppleToken.RefreshToken("refresh-1")), remote.keptAppleTokens)
    }

    @Test
    fun `GIVEN a token that came before the Apple browser sign in WHEN one comes after it THEN keeps only the later`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            startKeepingAppleTokens()
            remote.appleRefreshTokens.emit("refresh-early")
            runCurrent()
            repository.signInWithBrowser(AccountProvider.APPLE, isFromProfile = false)

            // When
            remote.appleRefreshTokens.emit("refresh-late")
            runCurrent()

            // Then
            assertEquals(listOf<AppleToken>(AppleToken.RefreshToken("refresh-late")), remote.keptAppleTokens)
        }

    @Test
    fun `GIVEN a Google account WHEN deleting the account THEN deletes it on the server only`() = runTest {
        // Given
        prepareScenario(currentUser = googleUserWithEmail)
        repository.ensureRegistered()
        val before = local.get()

        // When
        val result = repository.deleteAccount()

        // Then
        assertTrue(result.isSuccess)
        assertEquals(1, remote.deleteAccountCount)
        assertEquals(0, remote.clearedLocalSessions)
        assertEquals(before, local.get())
    }

    @Test
    fun `GIVEN a deleted account WHEN ending its session THEN ends it here without a logout`() = runTest {
        // Given
        prepareScenario(currentUser = googleUserWithEmail)
        repository.ensureRegistered()

        // When
        repository.endDeletedSession()

        // Then
        assertEquals(1, remote.clearedLocalSessions)
        assertEquals(0, remote.signOutCount)
        assertEquals(AccountStatus.LocalOnly, repository.observeStatus().first())
    }

    @Test
    fun `GIVEN the server fails WHEN deleting the account THEN fails and keeps the device data`() = runTest {
        // Given
        prepareScenario(currentUser = googleUserWithEmail)
        repository.ensureRegistered()
        val before = local.get()
        remote.deleteAccountError = IllegalStateException("server error")

        // When
        val result = repository.deleteAccount()

        // Then
        assertIs<IllegalStateException>(result.exceptionOrNull())
        assertEquals(0, remote.deleteAccountCount)
        assertEquals(before, local.get())
    }

    @Test
    fun `GIVEN an anonymous account WHEN its session ends on its own THEN remembers that user without expiring it`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            startMirroring()
            sessions.emit(lostUser)
            runCurrent()

            // When
            sessions.emit(null)
            runCurrent()

            // Then
            val account = repository.observeAccount().first()
            assertEquals(AccountStatus.LocalOnly, account.status)
            assertNull(account.inactivityExpiry)
            assertEquals("lost-anonymous", local.get().lostAnonymousUserId)
            assertTrue(remote.expiryQuestions.isEmpty())
        }

    @Test
    fun `GIVEN a Google account WHEN its session ends on its own THEN remembers no lost user`() = runTest {
        // Given
        prepareScenario(currentUser = null)
        startMirroring()
        sessions.emit(googleUser)
        runCurrent()

        // When
        sessions.emit(null)
        runCurrent()

        // Then
        val account = repository.observeAccount().first()
        assertEquals(AccountStatus.LocalOnly, account.status)
        assertNull(account.inactivityExpiry)
        assertNull(local.get().lostAnonymousUserId)
    }

    @Test
    fun `GIVEN an anonymous account that linked Apple WHEN its session ends on its own THEN remembers no lost user`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            startMirroring()
            sessions.emit(lostUser)
            runCurrent()
            sessions.emit(lostUser.copy(socialProvider = AccountProvider.APPLE))
            runCurrent()

            // When
            sessions.emit(null)
            runCurrent()

            // Then
            assertNull(local.get().lostAnonymousUserId)
            assertNull(repository.observeAccount().first().inactivityExpiry)
        }

    @Test
    fun `GIVEN a device with no account WHEN no session is mirrored THEN remembers no lost user`() = runTest {
        // Given
        prepareScenario(currentUser = null)
        startMirroring()

        // When
        sessions.emit(null)
        runCurrent()

        // Then
        val account = repository.observeAccount().first()
        assertEquals(AccountStatus.LocalOnly, account.status)
        assertNull(account.inactivityExpiry)
        assertNull(local.get().lostAnonymousUserId)
    }

    @Test
    fun `GIVEN a lost anonymous account WHEN no session is mirrored again THEN still remembers that user`() = runTest {
        // Given
        prepareScenario(currentUser = null)
        startLostAnonymousAccount()

        // When
        sessions.emit(null)
        runCurrent()

        // Then
        assertEquals("lost-anonymous", local.get().lostAnonymousUserId)
        assertNull(repository.observeAccount().first().inactivityExpiry)
    }

    @Test
    fun `GIVEN a lost anonymous account WHEN a new anonymous session is mirrored THEN forgets the lost user`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            startLostAnonymousAccount()

            // When
            sessions.emit(anonymousUser)
            runCurrent()

            // Then
            assertNull(local.get().lostAnonymousUserId)
            assertEquals(AccountStatus.Anonymous("anonymous"), repository.observeStatus().first())
        }

    @Test
    fun `GIVEN a lost anonymous account WHEN a Google session is mirrored THEN forgets the lost user`() = runTest {
        // Given
        prepareScenario(currentUser = null)
        startLostAnonymousAccount()

        // When
        sessions.emit(googleUser)
        runCurrent()

        // Then
        assertNull(local.get().lostAnonymousUserId)
        assertEquals(AccountStatus.Connected("user-1", AccountProvider.GOOGLE), repository.observeStatus().first())
    }

    @Test
    fun `GIVEN a lost anonymous account WHEN signing in with Apple THEN forgets the lost user`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            idTokenUser = appleUserWithName,
        )
        startLostAnonymousAccount()

        // When
        val result = signInWithApple()

        // Then
        assertEquals(ConnectResult.SIGNED_IN, result.getOrNull())
        assertNull(local.get().lostAnonymousUserId)
        assertNull(repository.observeAccount().first().inactivityExpiry)
    }

    @Test
    fun `GIVEN a lost anonymous account WHEN restoring with a code THEN forgets the lost user`() = runTest {
        // Given
        prepareScenario(currentUser = null)
        startLostAnonymousAccount()

        // When
        val result = repository.restoreWithRecoveryCode(TYPED_RECOVERY_CODE)

        // Then
        assertTrue(result.isSuccess)
        assertNull(local.get().lostAnonymousUserId)
        assertEquals(AccountStatus.Anonymous("restored"), repository.observeStatus().first())
    }

    @Test
    fun `GIVEN an anonymous session WHEN ensuring registration THEN asks the server nothing`() = runTest {
        // Given
        prepareScenario(
            currentUser = anonymousUser,
            wasAccountExpired = true,
        )

        // When
        val result = repository.ensureRegistered()

        // Then
        assertEquals("anonymous", result.getOrNull())
        assertTrue(remote.expiryQuestions.isEmpty())
        assertNull(repository.observeAccount().first().inactivityExpiry)
    }

    @Test
    fun `GIVEN a lost anonymous account and a new session WHEN ensuring registration THEN registers it unasked`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )
            startLostAnonymousAccount()
            remote.sessionUsers.value = googleUser

            // When
            val result = repository.ensureRegistered()

            // Then
            val account = repository.observeAccount().first()
            assertEquals("user-1", result.getOrNull())
            assertTrue(remote.expiryQuestions.isEmpty())
            assertEquals(AccountStatus.Connected("user-1", AccountProvider.GOOGLE), account.status)
            assertNull(account.inactivityExpiry)
            assertNull(local.get().lostAnonymousUserId)
        }

    @Test
    fun `GIVEN a device with no account WHEN ensuring registration THEN signs in anonymously without asking`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )

            // When
            val result = repository.ensureRegistered()

            // Then
            assertEquals("anonymous", result.getOrNull())
            assertEquals(1, remote.anonymousSignIns)
            assertTrue(remote.expiryQuestions.isEmpty())
            assertNull(repository.observeAccount().first().inactivityExpiry)
        }

    @Test
    fun `GIVEN a lost Google account WHEN ensuring registration THEN signs in anonymously without asking`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            wasAccountExpired = true,
        )
        startMirroring()
        sessions.emit(googleUser)
        runCurrent()
        sessions.emit(null)
        runCurrent()

        // When
        val result = repository.ensureRegistered()

        // Then
        val account = repository.observeAccount().first()
        assertEquals("anonymous", result.getOrNull())
        assertEquals(1, remote.anonymousSignIns)
        assertTrue(remote.expiryQuestions.isEmpty())
        assertEquals(AccountStatus.Anonymous("anonymous"), account.status)
        assertNull(account.inactivityExpiry)
    }

    // Why: at launch the sync may ask for the user before the mirror has seen the refused session.
    @Test
    fun `GIVEN a Google account whose lost session is not mirrored yet WHEN ensuring registration THEN asks nothing`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )
            startMirroring()
            sessions.emit(googleUser)
            runCurrent()

            // When
            val result = repository.ensureRegistered()

            // Then
            assertEquals("anonymous", result.getOrNull())
            assertEquals(1, remote.anonymousSignIns)
            assertTrue(remote.expiryQuestions.isEmpty())
            assertNull(repository.observeAccount().first().inactivityExpiry)
        }

    @Test
    fun `GIVEN a lost anonymous account the server deleted WHEN ensuring registration THEN it is pending its expiry`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )
            startLostAnonymousAccount()

            // When
            val result = repository.ensureRegistered()

            // Then
            val account = repository.observeAccount().first()
            assertIs<AccountExpiredException>(result.exceptionOrNull())
            assertEquals(listOf("lost-anonymous"), remote.expiryQuestions)
            assertEquals(0, remote.anonymousSignIns)
            assertEquals(AccountStatus.LocalOnly, account.status)
            assertEquals(InactivityExpiry.PENDING, account.inactivityExpiry)
        }

    // Why: at launch the sync may ask for the user before the mirror has seen the refused session.
    @Test
    fun `GIVEN a deleted account whose refused session is not mirrored yet WHEN ensuring registration THEN pending`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )
            startMirroring()
            sessions.emit(lostUser)
            runCurrent()

            // When
            val result = repository.ensureRegistered()

            // Then
            val account = repository.observeAccount().first()
            assertIs<AccountExpiredException>(result.exceptionOrNull())
            assertEquals(listOf("lost-anonymous"), remote.expiryQuestions)
            assertEquals(0, remote.anonymousSignIns)
            assertEquals(AccountStatus.LocalOnly, account.status)
            assertEquals(InactivityExpiry.PENDING, account.inactivityExpiry)
        }

    @Test
    fun `GIVEN a lost anonymous account the server still has WHEN ensuring registration THEN signs in a new user`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = false,
            )
            startLostAnonymousAccount()

            // When
            val result = repository.ensureRegistered()

            // Then
            val account = repository.observeAccount().first()
            assertEquals("anonymous", result.getOrNull())
            assertEquals(listOf("lost-anonymous"), remote.expiryQuestions)
            assertEquals(1, remote.anonymousSignIns)
            assertEquals(AccountStatus.Anonymous("anonymous"), account.status)
            assertNull(account.inactivityExpiry)
            assertNull(local.get().lostAnonymousUserId)
        }

    @Test
    fun `GIVEN a kept account whose lost session is not mirrored yet WHEN a new user registers THEN awaits a sync`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = false,
            )
            startMirroring()
            sessions.emit(lostUser)
            runCurrent()

            // When
            val result = repository.ensureRegistered()

            // Then
            val account = repository.observeAccount().first()
            assertEquals("anonymous", result.getOrNull())
            assertEquals(listOf("lost-anonymous"), remote.expiryQuestions)
            assertEquals(AccountStatus.Anonymous("anonymous"), account.status)
            assertTrue(account.awaitsFullSync)
            assertNull(account.inactivityExpiry)
        }

    @Test
    fun `GIVEN a lost anonymous account and the server unreachable WHEN ensuring registration THEN fails as it was`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                expiryQuestionError = IllegalStateException("offline"),
            )
            startLostAnonymousAccount()
            val before = local.get()

            // When
            val result = repository.ensureRegistered()

            // Then
            val account = repository.observeAccount().first()
            assertIs<IllegalStateException>(result.exceptionOrNull())
            assertEquals(0, remote.anonymousSignIns)
            assertEquals(AccountStatus.LocalOnly, account.status)
            assertNull(account.inactivityExpiry)
            assertEquals(before, local.get())
            assertEquals("lost-anonymous", local.get().lostAnonymousUserId)
        }

    @Test
    fun `GIVEN an unmirrored lost session and a server error WHEN ensuring registration THEN fails as it was`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                expiryQuestionError = IllegalStateException("server error"),
            )
            startMirroring()
            sessions.emit(lostUser)
            runCurrent()
            val before = local.get()

            // When
            val result = repository.ensureRegistered()

            // Then
            assertIs<IllegalStateException>(result.exceptionOrNull())
            assertEquals(0, remote.anonymousSignIns)
            assertEquals(before, local.get())
            assertNull(repository.observeAccount().first().inactivityExpiry)
        }

    @Test
    fun `GIVEN a question to the server that failed WHEN ensuring registration again THEN asks the server again`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                expiryQuestionError = IllegalStateException("offline"),
            )
            startLostAnonymousAccount()
            repository.ensureRegistered()

            // When
            val result = repository.ensureRegistered()

            // Then
            assertIs<IllegalStateException>(result.exceptionOrNull())
            assertEquals(listOf("lost-anonymous", "lost-anonymous"), remote.expiryQuestions)
            assertEquals(0, remote.anonymousSignIns)
        }

    @Test
    fun `GIVEN a lost anonymous account and a session waiting for its refresh WHEN ensuring registration THEN waits`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )
            startLostAnonymousAccount()
            remote.isRefreshing = true

            // When
            val result = repository.ensureRegistered()

            // Then
            assertIs<SessionRefreshingException>(result.exceptionOrNull())
            assertTrue(remote.expiryQuestions.isEmpty())
            assertEquals(0, remote.anonymousSignIns)
            assertNull(repository.observeAccount().first().inactivityExpiry)
        }

    @Test
    fun `GIVEN an account pending its expiry WHEN no session is mirrored again THEN it stays pending`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            wasAccountExpired = true,
        )
        startExpiredAccount()

        // When
        sessions.emit(null)
        runCurrent()

        // Then
        assertEquals(InactivityExpiry.PENDING, repository.observeAccount().first().inactivityExpiry)
    }

    @Test
    fun `GIVEN an account pending its expiry WHEN ensuring registration THEN fails without asking the server again`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )
            startExpiredAccount()

            // When
            val result = repository.ensureRegistered()

            // Then
            val account = repository.observeAccount().first()
            assertIs<AccountExpiredException>(result.exceptionOrNull())
            assertEquals(listOf("lost-anonymous"), remote.expiryQuestions)
            assertEquals(0, remote.anonymousSignIns)
            assertEquals(AccountStatus.LocalOnly, account.status)
            assertEquals(InactivityExpiry.PENDING, account.inactivityExpiry)
        }

    @Test
    fun `GIVEN an account pending its expiry WHEN signing in with Google THEN fails and signs nobody in`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            idTokenUser = googleUser,
            wasAccountExpired = true,
        )
        startExpiredAccount()

        // When
        val result = repository.signInWithIdToken(
            provider = AccountProvider.GOOGLE,
            idToken = "token",
            rawNonce = null,
            fullName = null,
            authorizationCode = null,
        )

        // Then
        val account = repository.observeAccount().first()
        assertIs<AccountExpiredException>(result.exceptionOrNull())
        assertTrue(remote.signedInTokens.isEmpty())
        assertTrue(remote.linkedTokens.isEmpty())
        assertEquals(AccountStatus.LocalOnly, account.status)
        assertEquals(InactivityExpiry.PENDING, account.inactivityExpiry)
    }

    @Test
    fun `GIVEN an account pending its expiry WHEN signing in with Apple natively THEN keeps no name nor token`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                idTokenUser = appleUserWithoutName,
                wasAccountExpired = true,
            )
            startExpiredAccount()

            // When
            val result = signInWithApple(
                fullName = appleName,
                authorizationCode = appleAuthorizationCode,
            )

            // Then
            assertIs<AccountExpiredException>(result.exceptionOrNull())
            assertTrue(remote.signedInTokens.isEmpty())
            assertTrue(remote.savedDisplayNames.isEmpty())
            assertTrue(remote.keptAppleTokens.isEmpty())
            assertEquals(InactivityExpiry.PENDING, repository.observeAccount().first().inactivityExpiry)
        }

    @Test
    fun `GIVEN an account pending its expiry WHEN signing in with Google in the browser THEN fails without leaving`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )
            startExpiredAccount()
            val before = local.get()

            // When
            val result = repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = true)

            // Then
            assertIs<AccountExpiredException>(result.exceptionOrNull())
            assertTrue(remote.browserSignIns.isEmpty())
            assertTrue(remote.browserLinks.isEmpty())
            assertEquals(before, local.get())
        }

    @Test
    fun `GIVEN an account pending its expiry WHEN restoring with a code THEN fails and signs nobody in`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            wasAccountExpired = true,
        )
        startExpiredAccount()
        val before = local.get()

        // When
        val result = repository.restoreWithRecoveryCode(TYPED_RECOVERY_CODE)

        // Then
        assertIs<AccountExpiredException>(result.exceptionOrNull())
        assertTrue(remote.exchangedCodes.isEmpty())
        assertNull(repository.getCurrentUserOrNull())
        assertEquals(before, local.get())
    }

    @Test
    fun `GIVEN an account pending its expiry and a new session WHEN ensuring registration THEN registers its user`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )
            startExpiredAccount()
            remote.sessionUsers.value = googleUser

            // When
            val result = repository.ensureRegistered()

            // Then
            val account = repository.observeAccount().first()
            assertEquals("user-1", result.getOrNull())
            assertEquals(AccountStatus.Connected("user-1", AccountProvider.GOOGLE), account.status)
            assertNull(account.inactivityExpiry)
            assertEquals(listOf("lost-anonymous"), remote.expiryQuestions)
        }

    @Test
    fun `GIVEN an account pending its expiry WHEN a Google session is mirrored THEN the account has no expiry`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )
            startExpiredAccount()

            // When
            sessions.emit(googleUser)
            runCurrent()

            // Then
            assertNull(repository.observeAccount().first().inactivityExpiry)
            assertNull(local.get().lostAnonymousUserId)
        }

    @Test
    fun `GIVEN an account pending its expiry WHEN an anonymous session is mirrored THEN the account has no expiry`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )
            startExpiredAccount()

            // When
            sessions.emit(anonymousUser)
            runCurrent()

            // Then
            assertNull(repository.observeAccount().first().inactivityExpiry)
            assertNull(local.get().lostAnonymousUserId)
        }

    @Test
    fun `GIVEN an account pending its expiry WHEN its session is ended THEN leaves only the notice`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            wasAccountExpired = true,
        )
        startMirroring()
        sessions.emit(lostUser)
        runCurrent()
        repository.createRecoveryCode()
        sessions.emit(null)
        runCurrent()
        repository.ensureRegistered()

        // When
        repository.endExpiredSession()

        // Then
        val account = repository.observeAccount().first()
        assertEquals(InactivityExpiry.NOTICE, account.inactivityExpiry)
        assertEquals(AccountStatus.LocalOnly, account.status)
        assertNull(account.recoveryCode)
        assertEquals(RecoveryCodePrompt.NOT_DUE, account.recoveryCodePrompt)
        assertNull(local.get().lostAnonymousUserId)
    }

    @Test
    fun `GIVEN a sign out that got ahead of the expiry WHEN the expired session is ended THEN leaves no notice`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )
            startExpiredAccount()
            repository.signOut()
            val before = local.get()

            // When
            repository.endExpiredSession()

            // Then
            assertNull(repository.observeAccount().first().inactivityExpiry)
            assertEquals(before, local.get())
        }

    @Test
    fun `GIVEN an anonymous account with no expiry WHEN the expired session is ended THEN changes nothing`() = runTest {
        // Given
        prepareScenario(currentUser = anonymousUser)
        repository.ensureRegistered()
        repository.createRecoveryCode()
        val before = local.get()

        // When
        repository.endExpiredSession()

        // Then
        assertEquals(before, local.get())
        assertNull(repository.observeAccount().first().inactivityExpiry)
    }

    @Test
    fun `GIVEN a lost anonymous account not asked about yet WHEN the expired session is ended THEN changes nothing`() =
        runTest {
            // Given
            prepareScenario(currentUser = null)
            startMirroring()
            sessions.emit(lostUser)
            runCurrent()
            repository.createRecoveryCode()
            sessions.emit(null)
            runCurrent()
            val before = local.get()

            // When
            repository.endExpiredSession()

            // Then
            assertEquals(before, local.get())
            assertEquals("lost-anonymous", local.get().lostAnonymousUserId)
            assertNull(repository.observeAccount().first().inactivityExpiry)
        }

    @Test
    fun `GIVEN the notice of an expired account WHEN the expired session is ended again THEN keeps the notice`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )
            startExpiredAccount()
            repository.endExpiredSession()

            // When
            repository.endExpiredSession()

            // Then
            assertEquals(InactivityExpiry.NOTICE, repository.observeAccount().first().inactivityExpiry)
        }

    @Test
    fun `GIVEN the notice of an expired account WHEN it is dismissed THEN the account has no expiry`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            wasAccountExpired = true,
        )
        startExpiredAccount()
        repository.endExpiredSession()

        // When
        repository.dismissExpiredNotice()

        // Then
        assertNull(repository.observeAccount().first().inactivityExpiry)
    }

    @Test
    fun `GIVEN an account pending its expiry WHEN the notice is dismissed THEN it stays pending`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            wasAccountExpired = true,
        )
        startExpiredAccount()
        val before = local.get()

        // When
        repository.dismissExpiredNotice()

        // Then
        assertEquals(InactivityExpiry.PENDING, repository.observeAccount().first().inactivityExpiry)
        assertEquals(before, local.get())
    }

    @Test
    fun `GIVEN an account with no expiry WHEN the notice is dismissed THEN changes nothing`() = runTest {
        // Given
        prepareScenario(currentUser = anonymousUser)
        repository.ensureRegistered()
        val before = local.get()

        // When
        repository.dismissExpiredNotice()

        // Then
        assertEquals(before, local.get())
    }

    @Test
    fun `GIVEN the notice of an expired account WHEN ensuring registration THEN signs in a new user unasked`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )
            startExpiredAccount()
            repository.endExpiredSession()

            // When
            val result = repository.ensureRegistered()

            // Then
            val account = repository.observeAccount().first()
            assertEquals("anonymous", result.getOrNull())
            assertEquals(1, remote.anonymousSignIns)
            assertEquals(listOf("lost-anonymous"), remote.expiryQuestions)
            assertEquals(AccountStatus.Anonymous("anonymous"), account.status)
            assertNull(account.inactivityExpiry)
        }

    @Test
    fun `GIVEN the notice of an expired account WHEN signing in with Google THEN the account has no expiry`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                idTokenUser = googleUser,
                wasAccountExpired = true,
            )
            startExpiredAccount()
            repository.endExpiredSession()

            // When
            val result = repository.signInWithIdToken(
                provider = AccountProvider.GOOGLE,
                idToken = "token",
                rawNonce = null,
                fullName = null,
                authorizationCode = null,
            )

            // Then
            val account = repository.observeAccount().first()
            assertEquals(ConnectResult.SIGNED_IN, result.getOrNull())
            assertEquals(AccountStatus.Connected("user-1", AccountProvider.GOOGLE), account.status)
            assertNull(account.inactivityExpiry)
        }

    @Test
    fun `GIVEN the notice of an expired account WHEN signing in with Google in the browser THEN opens the browser`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )
            startExpiredAccount()
            repository.endExpiredSession()

            // When
            val result = repository.signInWithBrowser(AccountProvider.GOOGLE, isFromProfile = false)

            // Then
            assertTrue(result.isSuccess)
            assertEquals(listOf(AccountProvider.GOOGLE), remote.browserSignIns)
        }

    @Test
    fun `GIVEN the notice of an expired account WHEN an Apple session is mirrored THEN the account has no expiry`() =
        runTest {
            // Given
            prepareScenario(
                currentUser = null,
                wasAccountExpired = true,
            )
            startExpiredAccount()
            repository.endExpiredSession()

            // When
            sessions.emit(appleUserWithName)
            runCurrent()

            // Then
            assertNull(repository.observeAccount().first().inactivityExpiry)
        }

    @Test
    fun `GIVEN the notice of an expired account WHEN restoring with a code THEN the account has no expiry`() = runTest {
        // Given
        prepareScenario(
            currentUser = null,
            wasAccountExpired = true,
        )
        startExpiredAccount()
        repository.endExpiredSession()

        // When
        val result = repository.restoreWithRecoveryCode(TYPED_RECOVERY_CODE)

        // Then
        val account = repository.observeAccount().first()
        assertTrue(result.isSuccess)
        assertEquals(AccountStatus.Anonymous("restored"), account.status)
        assertNull(account.inactivityExpiry)
    }

    private val anonymousUser =
        SessionUser(
            userId = "anonymous",
            socialProvider = null,
            displayName = null,
            photoUrl = null,
            email = null,
            linkedProviders = emptyList(),
        )

    // Why: not the id of the user an anonymous sign in creates, so a case tells the lost user from the new one.
    private val lostUser = anonymousUser.copy(userId = "lost-anonymous")

    private val googleUser =
        SessionUser(
            userId = "user-1",
            socialProvider = AccountProvider.GOOGLE,
            displayName = "Pierre",
            photoUrl = null,
            email = null,
            linkedProviders = listOf(AccountProvider.GOOGLE),
        )

    private val googleAndAppleUser = googleUser.copy(
        linkedProviders = listOf(AccountProvider.GOOGLE, AccountProvider.APPLE),
    )

    private val appleFirst = listOf(AccountProvider.APPLE, AccountProvider.GOOGLE)

    private val appleName = "Pierre Vieira"

    private val pierreEmail = "pierre@example.com"

    private val appleRelayEmail = "abc123@privaterelay.appleid.com"

    private val googleUserWithEmail = googleUser.copy(email = pierreEmail)

    private val appleUserWithEmail =
        SessionUser(
            userId = "apple-user",
            socialProvider = AccountProvider.APPLE,
            displayName = "Pierre",
            photoUrl = null,
            email = appleRelayEmail,
            linkedProviders = listOf(AccountProvider.APPLE),
        )

    // Why: a user restored with its code signs in with the hidden recovery address, which is not worth showing.
    private val restoredUserWithRecoveryEmail =
        SessionUser(
            userId = "restored",
            socialProvider = null,
            displayName = null,
            photoUrl = null,
            email = "restored@recovery.borarachar.com",
            linkedProviders = emptyList(),
        )

    private val appleUserWithoutName =
        SessionUser(
            userId = "apple-user",
            socialProvider = AccountProvider.APPLE,
            displayName = null,
            photoUrl = null,
            email = null,
            linkedProviders = listOf(AccountProvider.APPLE),
        )

    private val appleUserWithName =
        SessionUser(
            userId = "apple-user",
            socialProvider = AccountProvider.APPLE,
            displayName = "Pierre",
            photoUrl = null,
            email = null,
            linkedProviders = listOf(AccountProvider.APPLE),
        )

    // Why: a session flow the test emits into while mirrorSession collects it in the background.
    private val sessions = MutableSharedFlow<SessionUser?>()

    private fun TestScope.startMirroring() {
        remote.sessionUpdates = sessions
        backgroundScope.launch { repository.mirrorSession() }
        runCurrent()
    }

    // Why: an anonymous account whose session ended on its own, as the mirror saw it.
    private suspend fun TestScope.startLostAnonymousAccount() {
        startMirroring()
        sessions.emit(lostUser)
        runCurrent()
        sessions.emit(null)
        runCurrent()
    }

    // Why: a lost anonymous account the server said it deleted, in a scenario whose server answers so.
    private suspend fun TestScope.startExpiredAccount() {
        startLostAnonymousAccount()
        repository.ensureRegistered()
    }

    private val signInCallbackUrl = "borarachar://auth-callback?code=abc"

    private fun TestScope.observeAbandonedSignIns() {
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            repository.observeAbandonedBrowserSignIn().collect {
                abandonedSignIns++
                abandoned += it
            }
        }
    }

    private suspend fun signInWithApple(
        fullName: String? = null,
        authorizationCode: String? = null,
    ): Result<ConnectResult> = repository.signInWithIdToken(
        provider = AccountProvider.APPLE,
        idToken = "token",
        rawNonce = "nonce",
        fullName = fullName,
        authorizationCode = authorizationCode,
    )

    private val appleAuthorizationCode = "apple-authorization-code"

    private fun TestScope.startKeepingAppleTokens() {
        backgroundScope.launch { repository.keepAppleTokens() }
        runCurrent()
    }

    private fun prepareScenario(
        currentUser: SessionUser?,
        linkError: Throwable? = null,
        issueError: Throwable? = null,
        pendingLinkProvider: AccountProvider? = null,
        browserSignInProvider: AccountProvider? = null,
        browserSignInFromProfile: Boolean = false,
        callback: BrowserCallback? = null,
        browserSignInError: Throwable? = null,
        idTokenUser: SessionUser? = null,
        saveDisplayNameError: Throwable? = null,
        wasAccountExpired: Boolean = false,
        expiryQuestionError: Throwable? = null,
    ) {
        local = FakeAccountLocalDataSource(
            pendingLinkProvider = pendingLinkProvider?.code,
            browserSignInProvider = browserSignInProvider?.code,
            browserSignInFromProfile = browserSignInFromProfile,
        )
        remote = FakeAccountRemoteDataSource(
            currentUser = currentUser,
            linkError = linkError,
            issueError = issueError,
            callback = callback,
            browserSignInError = browserSignInError,
            idTokenUser = idTokenUser,
            wasAccountExpired = wasAccountExpired,
            expiryQuestionError = expiryQuestionError,
        ).also { it.saveDisplayNameError = saveDisplayNameError }
        repository = AccountRepositoryImpl(
            local = local,
            remote = remote,
            // Why: runs what a sign in leaves to the app's scope right away, so a test reads it on return.
            scope = CoroutineScope(Dispatchers.Unconfined),
        )
    }

    private companion object {
        // Why: a list's numbers, any case and only the first four letters of a word, as people type them.
        private const val TYPED_RECOVERY_CODE =
            "1. Legal 2. winn\n3. thank year wave sausage worth useful legal winner thank yellow"
    }
}

private class FakeAccountLocalDataSource(
    pendingLinkProvider: String?,
    browserSignInProvider: String?,
    browserSignInFromProfile: Boolean,
) : AccountLocalDataSource {
    // Why: runs once, right before the next read of the row, so a test can interleave another coroutine there.
    var beforeNextGet: (suspend () -> Unit)? = null

    // Why: a case sets it to hold reads, so a callback stays suspended midway while the app resumes.
    var reads: Deferred<Unit>? = null

    var getError: Throwable? = null

    private val row = MutableStateFlow(
        AccountEntity(
            id = "me",
            userId = null,
            provider = null,
            recoveryCode = null,
            recoveryCodePrompt = RecoveryCodePrompt.NOT_DUE.code,
            pendingLinkProvider = pendingLinkProvider,
            browserSignInProvider = browserSignInProvider,
            browserSignInFromProfile = browserSignInFromProfile,
            email = null,
            signOutWhenSynced = false,
            awaitsFullSync = false,
            lostAnonymousUserId = null,
            inactivityExpiry = null,
            signedInProvider = null,
        ),
    )

    override fun observe(): Flow<AccountEntity> = row

    override suspend fun get(): AccountEntity {
        beforeNextGet?.also { beforeNextGet = null }?.invoke()
        reads?.await()
        getError?.let { throw it }
        return row.value
    }

    override suspend fun update(transform: (AccountEntity) -> AccountEntity) {
        row.value = transform(row.value)
    }

    override suspend fun clear() {
        row.value = row.value.copy(
            userId = null,
            provider = null,
            recoveryCode = null,
            recoveryCodePrompt = RecoveryCodePrompt.NOT_DUE.code,
            pendingLinkProvider = null,
            browserSignInProvider = null,
            email = null,
            signOutWhenSynced = false,
            lostAnonymousUserId = null,
            inactivityExpiry = null,
        )
    }
}

private class FakeAccountRemoteDataSource(
    private var currentUser: SessionUser?,
    private val linkError: Throwable?,
    private val issueError: Throwable?,
    var callback: BrowserCallback?,
    private val browserSignInError: Throwable?,
    // Why: the user the ID token belongs to, whom a sign in switches the session to; null keeps the session as is.
    private val idTokenUser: SessionUser?,
    // Why: what the server answers when asked whether it deleted an account for inactivity.
    private val wasAccountExpired: Boolean,
    private val expiryQuestionError: Throwable?,
) : AccountRemoteDataSource {
    val expiryQuestions = mutableListOf<String>()
    val sessionUsers = MutableStateFlow<SessionUser?>(null)
    val linkedTokens = mutableListOf<String>()
    val signedInTokens = mutableListOf<String>()
    val exchangedCodes = mutableListOf<String>()
    val magicLinkTokens = mutableListOf<String>()
    val browserLinks = mutableListOf<AccountProvider>()
    val browserSignIns = mutableListOf<AccountProvider>()
    val readCallbackUrls = mutableListOf<String>()
    val savedDisplayNames = mutableListOf<String>()
    var saveDisplayNameError: Throwable? = null
    var anonymousSignIns = 0
    var isRefreshing = false
    val sessionRecoveries = MutableSharedFlow<Unit>()
    var signOutCount = 0
    var signOutError: Throwable? = null
    var sessionUpdates: Flow<SessionUser?> = emptyFlow()
    val appleRefreshTokens = MutableSharedFlow<String>()
    val keptAppleTokens = mutableListOf<AppleToken>()
    var keepAppleTokenError: Throwable? = null
    var deleteAccountError: Throwable? = null
    var deleteAccountCount = 0
    var clearedLocalSessions = 0

    override fun observeSessionUser(): Flow<SessionUser?> = sessionUpdates

    override fun observeAppleRefreshTokens(): Flow<String> = appleRefreshTokens

    override suspend fun getCurrentUserOrNull(): SessionUser? = currentUser ?: sessionUsers.value

    override suspend fun getSession(): RemoteSession = if (isRefreshing) {
        RemoteSession.Refreshing
    } else {
        getCurrentUserOrNull()?.let(RemoteSession::Active) ?: RemoteSession.None
    }

    override fun observeSessionRecoveries(): Flow<Unit> = sessionRecoveries

    override suspend fun signInAnonymously(): SessionUser {
        anonymousSignIns++
        return SessionUser(
            userId = "anonymous",
            socialProvider = null,
            displayName = null,
            photoUrl = null,
            email = null,
            linkedProviders = emptyList(),
        ).also {
            currentUser =
                it
        }
    }

    override suspend fun linkIdToken(
        provider: AccountProvider,
        idToken: String,
        rawNonce: String?,
    ) {
        linkError?.let { throw it }
        linkedTokens += idToken
        currentUser = currentUser?.copy(socialProvider = provider)
    }

    override suspend fun signInWithIdToken(
        provider: AccountProvider,
        idToken: String,
        rawNonce: String?,
    ) {
        signedInTokens += idToken
        idTokenUser?.let { currentUser = it }
    }

    override suspend fun saveDisplayName(name: String) {
        saveDisplayNameError?.let { throw it }
        savedDisplayNames += name
        currentUser = (currentUser ?: sessionUsers.value)?.copy(displayName = name)
    }

    override suspend fun linkWithBrowser(provider: AccountProvider) {
        linkError?.let { throw it }
        browserLinks += provider
    }

    override suspend fun signInWithBrowser(provider: AccountProvider) {
        browserSignInError?.let { throw it }
        browserSignIns += provider
    }

    override fun readBrowserCallback(url: String): BrowserCallback? {
        readCallbackUrls += url
        return callback
    }

    override suspend fun signInWithPassword(credentials: RecoveryCredentials) {
        currentUser =
            SessionUser(
                userId = "restored",
                socialProvider = null,
                displayName = null,
                photoUrl = null,
                email = null,
                linkedProviders = emptyList(),
            )
    }

    override suspend fun signInWithMagicLink(tokenHash: String) {
        magicLinkTokens += tokenHash
        currentUser =
            SessionUser(
                userId = "paired",
                socialProvider = null,
                displayName = null,
                photoUrl = null,
                email = null,
                linkedProviders = emptyList(),
            )
    }

    override suspend fun fetchRecoveryCredentials(code: String): RecoveryCredentials {
        exchangedCodes += code
        return RecoveryCredentials(
            email = "restored@recovery.borarachar.com",
            password = "secret",
        )
    }

    override suspend fun createRecoveryCode(): String {
        issueError?.let { throw it }
        return RECOVERY_CODE
    }

    override suspend fun keepAppleToken(token: AppleToken) {
        keepAppleTokenError?.let { throw it }
        keptAppleTokens += token
    }

    override suspend fun deleteAccount() {
        deleteAccountError?.let { throw it }
        deleteAccountCount++
    }

    override suspend fun clearLocalSession() {
        clearedLocalSessions++
        currentUser = null
        sessionUsers.value = null
    }

    override suspend fun signOut() {
        signOutError?.let { throw it }
        signOutCount++
        currentUser = null
        sessionUsers.value = null
    }

    override suspend fun wasAccountExpired(userId: String): Boolean {
        expiryQuestions += userId
        expiryQuestionError?.let { throw it }
        return wasAccountExpired
    }
}
