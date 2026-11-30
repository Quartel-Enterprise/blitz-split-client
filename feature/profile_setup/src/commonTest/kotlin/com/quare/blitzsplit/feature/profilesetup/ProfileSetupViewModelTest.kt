package com.quare.blitzsplit.feature.profilesetup

import com.quare.blitzsplit.core.account.domain.model.SessionUser
import com.quare.blitzsplit.core.account.domain.usecase.impl.GetSessionUserUseCase
import com.quare.blitzsplit.core.account.testing.FakeAccountRepository
import com.quare.blitzsplit.core.model.AccountProvider
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.PhotoCropEvent
import com.quare.blitzsplit.core.model.ProfilePhoto
import com.quare.blitzsplit.core.model.UserProfile
import com.quare.blitzsplit.core.navigation.BackStackNavigator
import com.quare.blitzsplit.core.navigation.Route
import com.quare.blitzsplit.core.profile.domain.usecase.impl.LoadCropPhotoUseCase
import com.quare.blitzsplit.core.profile.domain.usecase.impl.ObserveProfileUseCase
import com.quare.blitzsplit.core.profile.domain.usecase.impl.PrepareProfilePhotoUseCase
import com.quare.blitzsplit.core.profile.domain.usecase.impl.SaveProfileUseCase
import com.quare.blitzsplit.core.profile.domain.usecase.impl.ValidateDisplayNameUseCase
import com.quare.blitzsplit.core.profile.testing.FakeProfileRepository
import com.quare.blitzsplit.core.provider.image.AvatarImageEncoder
import com.quare.blitzsplit.core.provider.image.BillImage
import com.quare.blitzsplit.core.provider.image.BillImageEncoder
import com.quare.blitzsplit.core.provider.image.UnsupportedImageException
import com.quare.blitzsplit.feature.profilesetup.presentation.model.NameError
import com.quare.blitzsplit.feature.profilesetup.presentation.model.ProfileSetupUiEvent
import com.quare.blitzsplit.feature.profilesetup.presentation.viewmodel.ProfileSetupViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProfileSetupViewModelTest {
    private val trackedEvents = mutableListOf<Pair<String, Map<String, Any>>>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var profiles: FakeProfileRepository
    private lateinit var navigator: BackStackNavigator
    private lateinit var viewModel: ProfileSetupViewModel
    private lateinit var heldPhotos: MutableList<CompletableDeferred<Unit>>

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `GIVEN a Google session WHEN the screen opens THEN prefills its name and photo`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            sessionUser = SessionUser(
                userId = "u",
                socialProvider = AccountProvider.GOOGLE,
                displayName = "Pierre Vieira",
                photoUrl = "https://photo",
                email = null,
                linkedProviders = listOf(AccountProvider.GOOGLE),
            ),
        )

        // When
        val state = viewModel.uiState.value

        // Then
        assertEquals("Pierre Vieira", state.name)
        assertEquals("https://photo", state.photoUrl)
        assertTrue(state.canContinue)
    }

    @Test
    fun `GIVEN no account WHEN the screen opens THEN starts empty and blocked`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        val state = viewModel.uiState.value

        // Then
        assertEquals("", state.name)
        assertFalse(state.canContinue)
        assertNull(state.nameError)
    }

    @Test
    fun `GIVEN one letter WHEN typing THEN shows the too short error`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("P"))

        // Then
        assertEquals(NameError.TOO_SHORT, viewModel.uiState.value.nameError)
        assertFalse(viewModel.uiState.value.canContinue)
        assertEquals("P", viewModel.uiState.value.avatarInitial)
    }

    @Test
    fun `GIVEN a long paste WHEN typing THEN keeps it whole with the too long error`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("a".repeat(60)))

        // Then
        val state = viewModel.uiState.value
        assertEquals(60, state.name.length)
        assertEquals(NameError.TOO_LONG, state.nameError)
        assertFalse(state.canContinue)
    }

    @Test
    fun `GIVEN a name too long WHEN shortened to 40 characters THEN hides the error and allows continuing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("a".repeat(41)))

            // When
            viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("a".repeat(40)))

            // Then
            assertNull(viewModel.uiState.value.nameError)
            assertTrue(viewModel.uiState.value.canContinue)
        }

    @Test
    fun `GIVEN a Google name over 40 characters WHEN the screen opens THEN prefills it whole with the error`() =
        runTest(testDispatcher) {
            // Given
            val longName = "Pierre Vieira de Souza Albuquerque Cavalcanti"
            prepareScenario(
                sessionUser = SessionUser(
                    userId = "u",
                    socialProvider = AccountProvider.GOOGLE,
                    displayName = longName,
                    photoUrl = null,
                    email = null,
                    linkedProviders = listOf(AccountProvider.GOOGLE),
                ),
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(longName, state.name)
            assertEquals(NameError.TOO_LONG, state.nameError)
            assertFalse(state.canContinue)
        }

    @Test
    fun `GIVEN a one letter Google name WHEN the screen opens THEN prefills it with the too short error`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                sessionUser = SessionUser(
                    userId = "u",
                    socialProvider = AccountProvider.GOOGLE,
                    displayName = "P",
                    photoUrl = null,
                    email = null,
                    linkedProviders = listOf(AccountProvider.GOOGLE),
                ),
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals("P", state.name)
            assertEquals(NameError.TOO_SHORT, state.nameError)
            assertFalse(state.canContinue)
        }

    @Test
    fun `GIVEN a valid name and color WHEN continuing THEN saves the profile and opens the groups`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("Pierre"))
            viewModel.onEvent(ProfileSetupUiEvent.OnAvatarColorSelected(AvatarColor.SAND))

            // When
            viewModel.onEvent(ProfileSetupUiEvent.OnContinueClicked)

            // Then
            assertEquals(
                listOf(
                    UserProfile(
                        displayName = "Pierre",
                        avatarColor = AvatarColor.SAND,
                        photo = null,
                    ),
                ),
                profiles.savedProfiles,
            )
            assertEquals(listOf(Route.Home), navigator.backStack.value)
        }

    @Test
    fun `GIVEN an invalid name WHEN continuing THEN saves nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("P"))

        // When
        viewModel.onEvent(ProfileSetupUiEvent.OnContinueClicked)

        // Then
        assertTrue(profiles.savedProfiles.isEmpty())
    }

    @Test
    fun `GIVEN the setup screen WHEN going back THEN pops it`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(ProfileSetupUiEvent.OnBackClicked)

        // Then
        assertEquals(listOf(Route.Welcome), navigator.backStack.value)
    }

    @Test
    fun `GIVEN the setup over Restore WHEN going back twice THEN only the setup closes`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        navigator.replaceAll(Route.Welcome)
        navigator.navigate(Route.Restore)
        navigator.navigate(Route.ProfileSetup)

        // When
        viewModel.onEvent(ProfileSetupUiEvent.OnBackClicked)
        viewModel.onEvent(ProfileSetupUiEvent.OnBackClicked)

        // Then
        assertEquals(listOf(Route.Welcome, Route.Restore), navigator.backStack.value)
    }

    @Test
    fun `GIVEN an Apple session with a photo WHEN the screen opens THEN shows that photo`() = runTest(testDispatcher) {
        // Given
        prepareScenario(sessionUser = appleUser)

        // When
        val state = viewModel.uiState.value

        // Then
        assertEquals(ProfilePhoto.Remote(APPLE_PHOTO_URL), state.photo)
        assertEquals(APPLE_PHOTO_URL, state.photoUrl)
    }

    @Test
    fun `GIVEN a stored picked photo and a Google session WHEN the screen opens THEN the stored photo wins`() =
        runTest(testDispatcher) {
            // Given
            val stored =
                UserProfile(
                    displayName = "Pierre",
                    avatarColor = AvatarColor.SAND,
                    photo = ProfilePhoto.Pending(jpegOf(photoSource)),
                )
            prepareScenario(
                sessionUser = googleUser,
                storedProfile = stored,
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(ProfilePhoto.Pending(jpegOf(photoSource)), state.photo)
            assertEquals("Pierre", state.name)
            assertEquals(AvatarColor.SAND, state.avatarColor)
        }

    @Test
    fun `GIVEN a stored uploaded photo and a Google session WHEN the screen opens THEN the uploaded photo wins`() =
        runTest(testDispatcher) {
            // Given
            val stored =
                UserProfile(
                    displayName = "Pierre",
                    avatarColor = AvatarColor.SAND,
                    photo = ProfilePhoto.Remote(UPLOADED_PHOTO_URL),
                )
            prepareScenario(
                sessionUser = googleUser,
                storedProfile = stored,
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(ProfilePhoto.Remote(UPLOADED_PHOTO_URL), state.photo)
        }

    @Test
    fun `GIVEN a stored profile without photo and Google WHEN the screen opens THEN shows the Google photo`() =
        runTest(testDispatcher) {
            // Given
            val stored = UserProfile(
                displayName = "Pierre",
                avatarColor = AvatarColor.SAND,
                photo = null,
            )
            prepareScenario(
                sessionUser = googleUser,
                storedProfile = stored,
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(ProfilePhoto.Remote(GOOGLE_PHOTO_URL), state.photo)
        }

    @Test
    fun `GIVEN no account WHEN the screen opens THEN shows no photo`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        val state = viewModel.uiState.value

        // Then
        assertNull(state.photo)
        assertNull(state.photoUrl)
        assertFalse(state.isPreparingPhoto)
        assertFalse(state.showsPhotoError)
    }

    @Test
    fun `GIVEN an anonymous session WHEN the screen opens THEN shows no photo`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            sessionUser = SessionUser(
                userId = "anonymous",
                socialProvider = null,
                displayName = null,
                photoUrl = null,
                email = null,
                linkedProviders = emptyList(),
            ),
        )

        // When
        val state = viewModel.uiState.value

        // Then
        assertNull(state.photo)
    }

    @Test
    fun `GIVEN a photo picked before the session arrives WHEN the session arrives THEN keeps the picked photo`() =
        runTest(testDispatcher) {
            // Given
            val sessionArrival = CompletableDeferred<Unit>()
            prepareScenario(
                sessionUser = googleUser,
                sessionArrival = sessionArrival,
            )
            pickAndConfirmPhoto(photoSource)

            // When
            sessionArrival.complete(Unit)

            // Then
            assertEquals(ProfilePhoto.Pending(jpegOf(photoSource)), viewModel.uiState.value.photo)
            assertEquals("Pierre Vieira", viewModel.uiState.value.name)
        }

    @Test
    fun `GIVEN the setup screen WHEN picking a photo THEN shows the prepared JPEG before any upload`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(sessionUser = googleUser)

            // When
            pickAndConfirmPhoto(photoSource)

            // Then
            val state = viewModel.uiState.value
            assertEquals(ProfilePhoto.Pending(jpegOf(photoSource)), state.photo)
            assertEquals("data:image/jpeg;base64,/9j/AQID", state.photoUrl)
            assertFalse(state.isPreparingPhoto)
            assertFalse(state.showsPhotoError)
        }

    @Test
    fun `GIVEN a Google photo WHEN a pick is still being prepared THEN shows it preparing over the Google photo`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                sessionUser = googleUser,
                holdsPhotos = true,
            )

            // When
            pickAndConfirmPhoto(photoSource)

            // Then
            val state = viewModel.uiState.value
            assertTrue(state.isPreparingPhoto)
            assertEquals(ProfilePhoto.Remote(GOOGLE_PHOTO_URL), state.photo)
        }

    @Test
    fun `GIVEN a Google photo WHEN picking a file that is not an image THEN shows the error and keeps it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(sessionUser = googleUser)

            // When
            pickAndConfirmPhoto(notAnImage)

            // Then
            val state = viewModel.uiState.value
            assertTrue(state.showsPhotoError)
            assertFalse(state.isPreparingPhoto)
            assertEquals(ProfilePhoto.Remote(GOOGLE_PHOTO_URL), state.photo)
            assertEquals(GOOGLE_PHOTO_URL, state.photoUrl)
        }

    @Test
    fun `GIVEN an earlier pick WHEN picking a photo too large THEN shows the error and keeps the earlier one`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            pickAndConfirmPhoto(photoSource)
            val tooLarge = ByteArray(30 * 1024 * 1024 + 1)

            // When
            pickAndConfirmPhoto(tooLarge)

            // Then
            val state = viewModel.uiState.value
            assertTrue(state.showsPhotoError)
            assertFalse(state.isPreparingPhoto)
            assertEquals(ProfilePhoto.Pending(jpegOf(photoSource)), state.photo)
        }

    @Test
    fun `GIVEN the photo error WHEN picking another photo THEN hides the error while preparing it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(holdsPhotos = true)
            pickAndConfirmPhoto(notAnImage)

            // When
            pickAndConfirmPhoto(photoSource)

            // Then
            assertFalse(viewModel.uiState.value.showsPhotoError)
            assertTrue(viewModel.uiState.value.isPreparingPhoto)
        }

    @Test
    fun `GIVEN two picks being prepared WHEN the older one finishes after the newer THEN keeps showing the newer`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(holdsPhotos = true)
            pickAndConfirmPhoto(photoSource)
            pickAndConfirmPhoto(otherPhotoSource)
            heldPhotos[1].complete(Unit)

            // When
            heldPhotos[0].complete(Unit)

            // Then
            val state = viewModel.uiState.value
            assertEquals(ProfilePhoto.Pending(jpegOf(otherPhotoSource)), state.photo)
            assertFalse(state.isPreparingPhoto)
        }

    @Test
    fun `GIVEN two picks being prepared WHEN the older finishes first THEN keeps preparing the newer one`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(holdsPhotos = true)
            pickAndConfirmPhoto(photoSource)
            pickAndConfirmPhoto(otherPhotoSource)

            // When
            heldPhotos[0].complete(Unit)

            // Then
            val state = viewModel.uiState.value
            assertNull(state.photo)
            assertTrue(state.isPreparingPhoto)
        }

    @Test
    fun `GIVEN a pick still being prepared WHEN continuing THEN waits for it before saving`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(holdsPhotos = true)
            viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("Pierre"))
            pickAndConfirmPhoto(photoSource)

            // When
            viewModel.onEvent(ProfileSetupUiEvent.OnContinueClicked)

            // Then
            assertTrue(profiles.savedProfiles.isEmpty())
            assertTrue(viewModel.uiState.value.isSaving)
            assertEquals(listOf(Route.Welcome, Route.ProfileSetup), navigator.backStack.value)
        }

    @Test
    fun `GIVEN continue tapped during a pick WHEN the photo is ready THEN saves it and opens the groups`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(holdsPhotos = true)
            viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("Pierre"))
            viewModel.onEvent(ProfileSetupUiEvent.OnAvatarColorSelected(AvatarColor.SAND))
            pickAndConfirmPhoto(photoSource)
            viewModel.onEvent(ProfileSetupUiEvent.OnContinueClicked)

            // When
            heldPhotos[0].complete(Unit)

            // Then
            val expected =
                UserProfile(
                    displayName = "Pierre",
                    avatarColor = AvatarColor.SAND,
                    photo = ProfilePhoto.Pending(jpegOf(photoSource)),
                )
            assertEquals(listOf(expected), profiles.savedProfiles)
            assertEquals(listOf(Route.Home), navigator.backStack.value)
        }

    @Test
    fun `GIVEN continue tapped during a pick WHEN the pick fails THEN stays on the screen with the error`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                sessionUser = googleUser,
                holdsPhotos = true,
            )
            pickAndConfirmPhoto(unencodable)
            viewModel.onEvent(ProfileSetupUiEvent.OnContinueClicked)

            // When
            heldPhotos[0].complete(Unit)

            // Then
            val state = viewModel.uiState.value
            assertTrue(state.showsPhotoError)
            assertFalse(state.isSaving)
            assertTrue(profiles.savedProfiles.isEmpty())
            assertEquals(listOf(Route.Welcome, Route.ProfileSetup), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a Google photo and a failed pick WHEN continuing THEN saves the Google photo`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(sessionUser = googleUser)
            pickAndConfirmPhoto(notAnImage)

            // When
            viewModel.onEvent(ProfileSetupUiEvent.OnContinueClicked)

            // Then
            assertEquals(ProfilePhoto.Remote(GOOGLE_PHOTO_URL), profiles.savedProfiles.single().photo)
            assertEquals(listOf(Route.Home), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a Google photo WHEN the picked photo is unreadable THEN shows the error and keeps it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(sessionUser = googleUser)

            // When
            viewModel.onEvent(ProfileSetupUiEvent.OnPhotoUnreadable)

            // Then
            val state = viewModel.uiState.value
            assertTrue(state.showsPhotoError)
            assertEquals(ProfilePhoto.Remote(GOOGLE_PHOTO_URL), state.photo)
        }

    @Test
    fun `GIVEN a pick being prepared WHEN the next pick is unreadable THEN stops preparing and keeps the error`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                sessionUser = googleUser,
                holdsPhotos = true,
            )
            pickAndConfirmPhoto(photoSource)
            viewModel.onEvent(ProfileSetupUiEvent.OnPhotoUnreadable)

            // When
            heldPhotos.forEach { it.complete(Unit) }

            // Then
            val state = viewModel.uiState.value
            assertFalse(state.isPreparingPhoto)
            assertTrue(state.showsPhotoError)
            assertEquals(ProfilePhoto.Remote(GOOGLE_PHOTO_URL), state.photo)
        }

    @Test
    fun `GIVEN a prepared photo WHEN continuing THEN saves the profile with it`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("Pierre"))
        pickAndConfirmPhoto(photoSource)

        // When
        viewModel.onEvent(ProfileSetupUiEvent.OnContinueClicked)

        // Then
        val expected =
            UserProfile(
                displayName = "Pierre",
                avatarColor = AvatarColor.default,
                photo = ProfilePhoto.Pending(jpegOf(photoSource)),
            )
        assertEquals(listOf(expected), profiles.savedProfiles)
        assertEquals(listOf(Route.Home), navigator.backStack.value)
    }

    @Test
    fun `GIVEN the Google photo untouched WHEN continuing THEN saves the profile with the Google photo`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(sessionUser = googleUser)

            // When
            viewModel.onEvent(ProfileSetupUiEvent.OnContinueClicked)

            // Then
            val expected =
                UserProfile(
                    displayName = "Pierre Vieira",
                    avatarColor = AvatarColor.default,
                    photo = ProfilePhoto.Remote(GOOGLE_PHOTO_URL),
                )
            assertEquals(listOf(expected), profiles.savedProfiles)
        }

    @Test
    fun `GIVEN an invalid name and a picked photo WHEN continuing THEN saves nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("P"))
        pickAndConfirmPhoto(photoSource)

        // When
        viewModel.onEvent(ProfileSetupUiEvent.OnContinueClicked)

        // Then
        assertTrue(profiles.savedProfiles.isEmpty())
        assertFalse(viewModel.uiState.value.isSaving)
        assertEquals(listOf(Route.Welcome, Route.ProfileSetup), navigator.backStack.value)
    }

    @Test
    fun `GIVEN continue tapped twice during a pick WHEN the photo is ready THEN saves the profile once`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(holdsPhotos = true)
            viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("Pierre"))
            pickAndConfirmPhoto(photoSource)
            viewModel.onEvent(ProfileSetupUiEvent.OnContinueClicked)
            viewModel.onEvent(ProfileSetupUiEvent.OnContinueClicked)

            // When
            heldPhotos[0].complete(Unit)

            // Then
            assertEquals(1, profiles.savedProfiles.size)
        }

    @Test
    fun `GIVEN continue tapped during a pick WHEN picking another photo THEN ignores it and saves the first`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(holdsPhotos = true)
            viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("Pierre"))
            pickAndConfirmPhoto(photoSource)
            viewModel.onEvent(ProfileSetupUiEvent.OnContinueClicked)

            // When
            pickAndConfirmPhoto(otherPhotoSource)
            heldPhotos.forEach { it.complete(Unit) }

            // Then
            val expected =
                UserProfile(
                    displayName = "Pierre",
                    avatarColor = AvatarColor.default,
                    photo = ProfilePhoto.Pending(jpegOf(photoSource)),
                )
            assertEquals(listOf(expected), profiles.savedProfiles)
        }

    @Test
    fun `GIVEN a Google session WHEN the screen opens and prefills THEN tracks nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(sessionUser = googleUser)

        // When
        val state = viewModel.uiState.value

        // Then
        assertEquals("Pierre Vieira", state.name)
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the setup screen WHEN typing a name THEN tracks nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("P"))
        viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("Pierre"))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the setup screen WHEN picking an avatar color THEN tracks the color from the setup`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(ProfileSetupUiEvent.OnAvatarColorSelected(AvatarColor.SAND))

            // Then
            assertEquals(
                listOf("avatar_color_selected" to mapOf<String, Any>("color" to AvatarColor.SAND, "source" to SOURCE)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN the setup screen WHEN picking a photo THEN tracks the pick with only its source`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(ProfileSetupUiEvent.OnPhotoPicked(photoSource))

            // Then
            assertEquals(listOf(photoPickedEvent), trackedEvents)
        }

    @Test
    fun `GIVEN a picked photo in Ajustar foto WHEN dragging pinching and zooming THEN tracks nothing more`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(ProfileSetupUiEvent.OnPhotoPicked(photoSource))

            // When
            viewModel.onEvent(
                ProfileSetupUiEvent.OnPhotoCrop(
                    PhotoCropEvent.OnDragged(
                        dx = 0.1f,
                        dy = -0.2f,
                    ),
                ),
            )
            viewModel.onEvent(
                ProfileSetupUiEvent.OnPhotoCrop(
                    PhotoCropEvent.OnPinched(
                        zoomChange = 1.5f,
                        focusX = 0f,
                        focusY = 0f,
                    ),
                ),
            )
            viewModel.onEvent(ProfileSetupUiEvent.OnPhotoCrop(PhotoCropEvent.OnZoomChanged(2f)))

            // Then
            assertEquals(listOf(photoPickedEvent), trackedEvents)
        }

    @Test
    fun `GIVEN a picked photo in Ajustar foto WHEN turning it THEN tracks the turn from the setup`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(ProfileSetupUiEvent.OnPhotoPicked(photoSource))

            // When
            viewModel.onEvent(ProfileSetupUiEvent.OnPhotoCrop(PhotoCropEvent.OnTurnClicked))

            // Then
            assertEquals(
                listOf(photoPickedEvent, "photo_crop_turned" to mapOf<String, Any>("source" to SOURCE)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN a picked photo in Ajustar foto WHEN confirming it THEN tracks the confirmation from the setup`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(ProfileSetupUiEvent.OnPhotoPicked(photoSource))

            // When
            viewModel.onEvent(ProfileSetupUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            assertEquals(
                listOf(photoPickedEvent, "photo_crop_confirmed" to mapOf<String, Any>("source" to SOURCE)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN a picked photo in Ajustar foto WHEN dismissing it THEN tracks the dismissal from the setup`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(ProfileSetupUiEvent.OnPhotoPicked(photoSource))

            // When
            viewModel.onEvent(ProfileSetupUiEvent.OnPhotoCrop(PhotoCropEvent.OnDismissed))

            // Then
            assertEquals(
                listOf(photoPickedEvent, "photo_crop_dismissed" to mapOf<String, Any>("source" to SOURCE)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN the setup screen WHEN the picked photo is unreadable THEN tracks nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(sessionUser = googleUser)

        // When
        viewModel.onEvent(ProfileSetupUiEvent.OnPhotoUnreadable)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN a valid name WHEN continuing THEN tracks the continue click with no params`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("Pierre"))

        // When
        viewModel.onEvent(ProfileSetupUiEvent.OnContinueClicked)

        // Then
        assertEquals(listOf(continueClickedEvent), trackedEvents)
        assertEquals(1, profiles.savedProfiles.size)
    }

    @Test
    fun `GIVEN an invalid name WHEN continuing THEN still tracks the continue click though nothing is saved`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("P"))

            // When
            viewModel.onEvent(ProfileSetupUiEvent.OnContinueClicked)

            // Then
            assertEquals(listOf(continueClickedEvent), trackedEvents)
            assertTrue(profiles.savedProfiles.isEmpty())
        }

    @Test
    fun `GIVEN the setup screen WHEN going back THEN sends no event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(ProfileSetupUiEvent.OnBackClicked)

        // Then
        assertEquals(emptyList(), trackedEvents)
    }

    private val photoPickedEvent = "photo_picked" to mapOf<String, Any>("source" to SOURCE)
    private val continueClickedEvent = "profile_setup_continue_clicked" to emptyMap<String, Any>()

    private val googleUser =
        SessionUser(
            userId = "u",
            socialProvider = AccountProvider.GOOGLE,
            displayName = "Pierre Vieira",
            photoUrl = GOOGLE_PHOTO_URL,
            email = null,
            linkedProviders = listOf(AccountProvider.GOOGLE),
        )
    private val appleUser =
        SessionUser(
            userId = "u",
            socialProvider = AccountProvider.APPLE,
            displayName = "Pierre Vieira",
            photoUrl = APPLE_PHOTO_URL,
            email = null,
            linkedProviders = listOf(AccountProvider.APPLE),
        )
    private val photoSource = byteArrayOf(1, 2, 3)
    private val otherPhotoSource = byteArrayOf(4, 5, 6)
    private val notAnImage = "not an image".encodeToByteArray()

    // Why: an image the editor opens but the avatar can't be made of, so the pick fails only once it is confirmed.
    private val unencodable = "unencodable".encodeToByteArray()

    // Why: a JPEG header in front of the source, so the state shows the encoder's output, not what was picked.
    private fun jpegOf(source: ByteArray): ByteArray = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()) + source

    @Test
    fun `GIVEN a picked photo in Ajustar foto WHEN continuing THEN saves nothing until it is confirmed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(ProfileSetupUiEvent.OnNameChanged("Pierre"))
            viewModel.onEvent(ProfileSetupUiEvent.OnPhotoPicked(photoSource))

            // When
            viewModel.onEvent(ProfileSetupUiEvent.OnContinueClicked)

            // Then
            assertTrue(profiles.savedProfiles.isEmpty())
            assertFalse(viewModel.uiState.value.isSaving)
            assertEquals(listOf(Route.Welcome, Route.ProfileSetup), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a picked photo in Ajustar foto WHEN dismissing it THEN keeps no photo`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(ProfileSetupUiEvent.OnPhotoPicked(photoSource))

        // When
        viewModel.onEvent(ProfileSetupUiEvent.OnPhotoCrop(PhotoCropEvent.OnDismissed))

        // Then
        val state = viewModel.uiState.value
        assertNull(state.photoCrop)
        assertNull(state.photo)
        assertFalse(state.isPreparingPhoto)
    }

    // Why: a picked photo opens "Ajustar foto" first; Concluir there, as it opened, makes the avatar.
    private fun pickAndConfirmPhoto(source: ByteArray) {
        viewModel.onEvent(ProfileSetupUiEvent.OnPhotoPicked(source))
        viewModel.onEvent(ProfileSetupUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))
    }

    private fun prepareScenario(
        sessionUser: SessionUser? = null,
        storedProfile: UserProfile? = null,
        holdsPhotos: Boolean = false,
        sessionArrival: CompletableDeferred<Unit>? = null,
    ) {
        profiles = FakeProfileRepository(initialProfile = storedProfile)
        navigator = BackStackNavigator(startRoute = Route.Welcome).also { it.navigate(Route.ProfileSetup) }
        heldPhotos = mutableListOf()
        val account = FakeAccountRepository().also { it.sessionUser = sessionUser }
        val getSessionUser = GetSessionUserUseCase(account)
        viewModel = ProfileSetupViewModel(
            trackEvent = { name, params -> trackedEvents += name to params },
            observeProfile = ObserveProfileUseCase(profiles),
            getSessionUser = {
                sessionArrival?.await()
                getSessionUser()
            },
            validateDisplayName = ValidateDisplayNameUseCase(),
            loadCropPhoto = LoadCropPhotoUseCase(
                encodeImage = BillImageEncoder { source ->
                    if (source.contentEquals(notAnImage)) throw UnsupportedImageException()
                    BillImage(
                        jpeg = source,
                        width = 1200,
                        height = 900,
                    )
                },
            ),
            prepareProfilePhoto = PrepareProfilePhotoUseCase(
                encodeAvatar = AvatarImageEncoder { source, _ ->
                    if (holdsPhotos) CompletableDeferred<Unit>().also(heldPhotos::add).await()
                    if (source.contentEquals(unencodable)) throw UnsupportedImageException()
                    jpegOf(source)
                },
            ),
            saveProfile = SaveProfileUseCase(profiles),
            navigator = navigator,
        )
    }

    private companion object {
        const val GOOGLE_PHOTO_URL = "https://lh3.googleusercontent.com/a/pierre"
        const val APPLE_PHOTO_URL = "https://apple/pierre"
        const val UPLOADED_PHOTO_URL = "https://supabase/storage/avatars/pierre.jpg"
        const val SOURCE = "profile_setup"
    }
}
