package com.quare.blitzsplit.feature.join

import com.quare.blitzsplit.core.navigation.BackStackNavigator
import com.quare.blitzsplit.core.navigation.Route
import com.quare.blitzsplit.feature.join.presentation.model.CameraAccess
import com.quare.blitzsplit.feature.join.presentation.model.CameraStage
import com.quare.blitzsplit.feature.join.presentation.model.JoinWithLinkUiAction
import com.quare.blitzsplit.feature.join.presentation.model.JoinWithLinkUiEvent
import com.quare.blitzsplit.feature.join.presentation.model.JoinWithLinkUiState
import com.quare.blitzsplit.feature.join.presentation.viewmodel.JoinWithLinkViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class JoinWithLinkViewModelTest {
    private val trackedEvents = mutableListOf<Pair<String, Map<String, Any>>>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var navigator: BackStackNavigator
    private lateinit var viewModel: JoinWithLinkViewModel
    private val actions = mutableListOf<JoinWithLinkUiAction>()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `GIVEN the reader WHEN it opens THEN shows an empty field with no error and the camera not asked for`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(
                JoinWithLinkUiState(
                    link = "",
                    isLinkInvalid = false,
                    isQrInvalid = false,
                    cameraAccess = CameraAccess.NOT_REQUESTED,
                    hasCamera = true,
                    isCameraUnavailable = false,
                    hasTorch = false,
                    isTorchOn = false,
                ),
                state,
            )
            assertFalse(state.canOpen)
        }

    @Test
    fun `GIVEN the reader asking for the camera WHEN the camera is allowed THEN the camera is granted`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))

            // Then
            assertEquals(CameraAccess.GRANTED, viewModel.uiState.value.cameraAccess)
        }

    @Test
    fun `GIVEN the reader asking for the camera WHEN the camera is refused THEN the camera is denied`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = false))

            // Then
            assertEquals(CameraAccess.DENIED, viewModel.uiState.value.cameraAccess)
        }

    @Test
    fun `GIVEN the torch on WHEN the camera access is lost THEN the camera is denied and the torch goes off`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))
            viewModel.onEvent(JoinWithLinkUiEvent.OnTorchClicked)

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = false))

            // Then
            assertEquals(CameraAccess.DENIED, viewModel.uiState.value.cameraAccess)
            assertFalse(viewModel.uiState.value.isTorchOn)
        }

    @Test
    fun `GIVEN the camera open with a torch WHEN tapping the torch THEN the torch goes on`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        requestCamera()
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnTorchClicked)

        // Then
        assertTrue(viewModel.uiState.value.isTorchOn)
    }

    @Test
    fun `GIVEN the torch on WHEN tapping the torch THEN the torch goes off`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        requestCamera()
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))
        viewModel.onEvent(JoinWithLinkUiEvent.OnTorchClicked)

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnTorchClicked)

        // Then
        assertFalse(viewModel.uiState.value.isTorchOn)
    }

    @Test
    fun `GIVEN the reader still asking for the camera WHEN tapping the torch THEN the torch stays off`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnTorchClicked)

            // Then
            assertFalse(viewModel.uiState.value.isTorchOn)
        }

    @Test
    fun `GIVEN the camera denied WHEN tapping the torch THEN the torch stays off`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        requestCamera()
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = false))

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnTorchClicked)

        // Then
        assertFalse(viewModel.uiState.value.isTorchOn)
    }

    @Test
    fun `GIVEN the camera denied WHEN tapping open settings THEN opens the camera settings`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = false))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnOpenSettingsClicked)

            // Then
            assertEquals(listOf<JoinWithLinkUiAction>(JoinWithLinkUiAction.OpenCameraSettings), actions)
        }

    @Test
    fun `GIVEN the reader WHEN reading the QR of a group THEN the invite takes the place of the reader`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val content = "https://blitzsplit.com/g/$CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertEquals(listOf(Route.Home, groupInvite), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the reader WHEN reading the QR of a personal link THEN opens the invite of that member and sharer`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val content = "https://blitzsplit.com/g/$CODE/$MEMBER_CODE?from=$INVITER_CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertEquals(listOf(Route.Home, carlaInvite), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the reader WHEN reading the QR of a personal link with no sharer THEN opens that member`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val content = "https://blitzsplit.com/g/$CODE/$MEMBER_CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertEquals(
                listOf(
                    Route.Home,
                    Route.JoinInvite(
                        code = CODE,
                        memberCode = MEMBER_CODE,
                        inviterCode = null,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the QR of a group just opened the invite WHEN the camera reads the same QR again THEN opens it once`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val content = "https://blitzsplit.com/g/$CODE"
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertEquals(listOf(Route.Home, groupInvite), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a native back already closed the reader WHEN the camera reads an invite THEN nothing opens`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.navigateBack()
            val content = "https://blitzsplit.com/g/$CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertEquals(listOf(Route.Home), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the reader over other screens WHEN reading the QR of a group THEN replaces only the reader`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(under = listOf(Route.Home, Route.Profile))
            val content = "https://blitzsplit.com/g/$CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertEquals(listOf(Route.Home, Route.Profile, groupInvite), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the reader WHEN reading the QR of another site THEN warns the QR is not an invite and stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val content = "https://example.com/menu"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertTrue(viewModel.uiState.value.isQrInvalid)
            assertEquals(listOf(Route.Home, reader), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the reader WHEN reading a QR of plain text THEN warns the QR is not an invite and stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val content = "WIFI:S:Casa;T:WPA;P:12345678;;"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertTrue(viewModel.uiState.value.isQrInvalid)
            assertEquals(listOf(Route.Home, reader), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a QR that is not an invite WHEN less than 3 seconds pass THEN still warns`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned("hello"))

        // When
        advanceTimeBy(2999.milliseconds)
        runCurrent()

        // Then
        assertTrue(viewModel.uiState.value.isQrInvalid)
    }

    @Test
    fun `GIVEN a QR that is not an invite WHEN 3 seconds pass THEN the warning goes by itself`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned("hello"))

            // When
            advanceTimeBy(3.seconds)
            runCurrent()

            // Then
            assertFalse(viewModel.uiState.value.isQrInvalid)
        }

    @Test
    fun `GIVEN a wrong QR read again 2 seconds later WHEN 3 seconds pass since the first THEN still warns`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned("hello"))
            advanceTimeBy(2.seconds)
            runCurrent()
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned("hello"))

            // When
            advanceTimeBy(1.seconds)
            runCurrent()

            // Then
            assertTrue(viewModel.uiState.value.isQrInvalid)
        }

    @Test
    fun `GIVEN a wrong QR read again 2 seconds later WHEN 3 seconds pass since the second THEN the warning goes`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned("hello"))
            advanceTimeBy(2.seconds)
            runCurrent()
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned("https://example.com"))

            // When
            advanceTimeBy(3.seconds)
            runCurrent()

            // Then
            assertFalse(viewModel.uiState.value.isQrInvalid)
        }

    @Test
    fun `GIVEN the reader WHEN pasting the message shared from Convidar THEN opens the personal invite in its place`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val text = "Entra no grupo Viagem como Carla no Bora Rachar: " +
                "https://blitzsplit.com/g/$CODE/$MEMBER_CODE?from=$INVITER_CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnPasted(text))

            // Then
            assertEquals(listOf(Route.Home, carlaInvite), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the reader WHEN pasting a link without https THEN opens the group invite in its place`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val text = "blitzsplit.com/g/$CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnPasted(text))

            // Then
            assertEquals(listOf(Route.Home, groupInvite), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a native back already closed the reader WHEN pasting an invite THEN nothing opens`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.navigateBack()
            val text = "https://blitzsplit.com/g/$CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnPasted(text))

            // Then
            assertEquals(listOf(Route.Home), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the reader WHEN pasting text that is not an invite THEN shows it trimmed in the field as invalid`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val text = "  https://example.com/menu \n"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnPasted(text))

            // Then
            assertEquals("https://example.com/menu", viewModel.uiState.value.link)
            assertTrue(viewModel.uiState.value.isLinkInvalid)
            assertEquals(listOf(Route.Home, reader), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a link typed WHEN pasting blank text THEN the field stays as it was with no error`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(JoinWithLinkUiEvent.OnLinkChanged("blitzsplit.com/g/AB"))
            val text = "   \n"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnPasted(text))

            // Then
            assertEquals("blitzsplit.com/g/AB", viewModel.uiState.value.link)
            assertFalse(viewModel.uiState.value.isLinkInvalid)
            assertEquals(listOf(Route.Home, reader), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a pasted link that is not an invite WHEN typing THEN sets the link and clears the error`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(JoinWithLinkUiEvent.OnPasted("hello"))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnLinkChanged("blitzsplit.com/g/AB"))

            // Then
            assertEquals("blitzsplit.com/g/AB", viewModel.uiState.value.link)
            assertFalse(viewModel.uiState.value.isLinkInvalid)
        }

    @Test
    fun `GIVEN the reader WHEN typing some text THEN the invite can be opened`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnLinkChanged("blitz"))

        // Then
        assertTrue(viewModel.uiState.value.canOpen)
    }

    @Test
    fun `GIVEN the reader WHEN typing only spaces THEN the invite cannot be opened`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnLinkChanged("   "))

        // Then
        assertFalse(viewModel.uiState.value.canOpen)
    }

    @Test
    fun `GIVEN an invite link typed by hand WHEN tapping open THEN the invite takes the place of the reader`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(
                JoinWithLinkUiEvent.OnLinkChanged("blitzsplit.com/g/$CODE/$MEMBER_CODE?from=$INVITER_CODE"),
            )

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnOpenClicked)

            // Then
            assertEquals(listOf(Route.Home, carlaInvite), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a typed link that is not an invite WHEN tapping open THEN shows the link is invalid and stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(JoinWithLinkUiEvent.OnLinkChanged("blitzsplit.com/g/AB12"))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnOpenClicked)

            // Then
            assertTrue(viewModel.uiState.value.isLinkInvalid)
            assertEquals("blitzsplit.com/g/AB12", viewModel.uiState.value.link)
            assertEquals(listOf(Route.Home, reader), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a blank field WHEN tapping open THEN nothing happens`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(JoinWithLinkUiEvent.OnLinkChanged("   "))

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnOpenClicked)

        // Then
        assertFalse(viewModel.uiState.value.isLinkInvalid)
        assertEquals(listOf(Route.Home, reader), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a native back already closed the reader WHEN tapping open on an invite THEN nothing opens`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(JoinWithLinkUiEvent.OnLinkChanged("https://blitzsplit.com/g/$CODE"))
            navigator.navigateBack()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnOpenClicked)

            // Then
            assertEquals(listOf(Route.Home), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a link shown as invalid WHEN clearing the field THEN empties it and clears the error`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(JoinWithLinkUiEvent.OnPasted("hello"))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnClearClicked)

            // Then
            assertEquals("", viewModel.uiState.value.link)
            assertFalse(viewModel.uiState.value.isLinkInvalid)
            assertFalse(viewModel.uiState.value.canOpen)
        }

    @Test
    fun `GIVEN the reader on top WHEN closing THEN goes back to where it came from`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnCloseClicked)

        // Then
        assertEquals(listOf(Route.Home), navigator.backStack.value)
    }

    @Test
    fun `GIVEN another screen over the reader WHEN closing THEN the back stack stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        navigator.navigate(Route.Profile)

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnCloseClicked)

        // Then
        assertEquals(listOf(Route.Home, reader, Route.Profile), navigator.backStack.value)
    }

    @Test
    fun `GIVEN the torch on WHEN the camera cannot open THEN says so and the torch goes off`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))
            viewModel.onEvent(JoinWithLinkUiEvent.OnTorchClicked)

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraUnavailable)

            // Then
            assertTrue(viewModel.uiState.value.isCameraUnavailable)
            assertFalse(viewModel.uiState.value.isTorchOn)
            assertFalse(viewModel.uiState.value.showsTorch)
        }

    @Test
    fun `GIVEN the camera unavailable WHEN the camera opens again THEN the camera is available again`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraUnavailable)

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))

            // Then
            assertFalse(viewModel.uiState.value.isCameraUnavailable)
            assertTrue(viewModel.uiState.value.showsTorch)
        }

    @Test
    fun `GIVEN the torch on WHEN the camera reopens without a torch THEN the torch goes off and hides`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))
            viewModel.onEvent(JoinWithLinkUiEvent.OnTorchClicked)

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = false))

            // Then
            assertFalse(viewModel.uiState.value.isTorchOn)
            assertFalse(viewModel.uiState.value.showsTorch)
        }

    @Test
    fun `GIVEN the torch on WHEN the camera reopens with a torch THEN the torch stays on`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        requestCamera()
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))
        viewModel.onEvent(JoinWithLinkUiEvent.OnTorchClicked)

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))

        // Then
        assertTrue(viewModel.uiState.value.isTorchOn)
    }

    @Test
    fun `GIVEN the torch off WHEN the camera reopens with a torch THEN the torch stays off`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))

            // Then
            assertFalse(viewModel.uiState.value.isTorchOn)
        }

    @Test
    fun `GIVEN the camera allowed WHEN it opens with a torch THEN shows the torch`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        requestCamera()
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))

        // Then
        assertTrue(viewModel.uiState.value.hasTorch)
        assertTrue(viewModel.uiState.value.showsTorch)
    }

    @Test
    fun `GIVEN the camera allowed WHEN it opens without a torch THEN hides the torch`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        requestCamera()
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = false))

        // Then
        assertFalse(viewModel.uiState.value.showsTorch)
    }

    @Test
    fun `GIVEN the reader still asking for the camera WHEN a camera with a torch opens THEN hides the torch`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))

            // Then
            assertFalse(viewModel.uiState.value.showsTorch)
        }

    @Test
    fun `GIVEN a camera with a torch WHEN the camera access is refused THEN hides the torch`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))

            // When
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = false))

            // Then
            assertFalse(viewModel.uiState.value.showsTorch)
        }

    @Test
    fun `GIVEN the camera open without a torch WHEN tapping the torch THEN the torch stays off`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = false))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnTorchClicked)

            // Then
            assertFalse(viewModel.uiState.value.isTorchOn)
        }

    @Test
    fun `GIVEN a camera with a torch that became unavailable WHEN tapping the torch THEN the torch stays off`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraUnavailable)

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnTorchClicked)

            // Then
            assertFalse(viewModel.uiState.value.isTorchOn)
        }

    @Test
    fun `GIVEN a camera with a torch still asking for access WHEN tapping the torch THEN the torch stays off`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnTorchClicked)

            // Then
            assertFalse(viewModel.uiState.value.isTorchOn)
        }

    @Test
    fun `GIVEN a camera with a torch and the access denied WHEN tapping the torch THEN the torch stays off`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = false))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnTorchClicked)

            // Then
            assertFalse(viewModel.uiState.value.isTorchOn)
        }

    @Test
    fun `GIVEN a failed group invite WHEN the reader it reopened reads that QR THEN nothing happens`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(route = groupSkippingReader)
            val content = "https://blitzsplit.com/g/$CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertEquals(listOf(Route.Home, groupSkippingReader), navigator.backStack.value)
            assertFalse(viewModel.uiState.value.isQrInvalid)
        }

    @Test
    fun `GIVEN a failed personal invite WHEN the reader it reopened reads that QR THEN nothing happens`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(route = carlaSkippingReader)
            val content = "https://blitzsplit.com/g/$CODE/$MEMBER_CODE?from=$INVITER_CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertEquals(listOf(Route.Home, carlaSkippingReader), navigator.backStack.value)
            assertFalse(viewModel.uiState.value.isQrInvalid)
        }

    @Test
    fun `GIVEN a failed personal invite WHEN the reader reads it shared by someone else THEN nothing happens`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(route = carlaSkippingReader)
            val content = "https://blitzsplit.com/g/$CODE/$MEMBER_CODE?from=$OTHER_INVITER_CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertEquals(listOf(Route.Home, carlaSkippingReader), navigator.backStack.value)
            assertFalse(viewModel.uiState.value.isQrInvalid)
        }

    @Test
    fun `GIVEN a failed personal invite WHEN the reader reads the link of its group THEN opens the group invite`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(route = carlaSkippingReader)
            val content = "https://blitzsplit.com/g/$CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertEquals(listOf(Route.Home, groupInvite), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a failed personal invite WHEN the reader reads another member of its group THEN opens that member`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(route = carlaSkippingReader)
            val content = "https://blitzsplit.com/g/$CODE/$OTHER_MEMBER_CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertEquals(
                listOf(
                    Route.Home,
                    Route.JoinInvite(
                        code = CODE,
                        memberCode = OTHER_MEMBER_CODE,
                        inviterCode = null,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN a failed group invite WHEN the reader reads a personal link of that group THEN opens that member`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(route = groupSkippingReader)
            val content = "https://blitzsplit.com/g/$CODE/$MEMBER_CODE?from=$INVITER_CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertEquals(listOf(Route.Home, carlaInvite), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a failed group invite WHEN the reader it reopened reads another group THEN opens that group`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(route = groupSkippingReader)
            val content = "https://blitzsplit.com/g/$OTHER_CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertEquals(
                listOf(
                    Route.Home,
                    Route.JoinInvite(
                        code = OTHER_CODE,
                        memberCode = null,
                        inviterCode = null,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN a failed group invite WHEN pasting its link in the reader it reopened THEN opens it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(route = groupSkippingReader)
            val text = "https://blitzsplit.com/g/$CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnPasted(text))

            // Then
            assertEquals(listOf(Route.Home, groupInvite), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a failed personal link typed in the reader it reopened WHEN tapping open THEN opens it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(route = carlaSkippingReader)
            viewModel.onEvent(
                JoinWithLinkUiEvent.OnLinkChanged("blitzsplit.com/g/$CODE/$MEMBER_CODE?from=$INVITER_CODE"),
            )

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnOpenClicked)

            // Then
            assertEquals(listOf(Route.Home, carlaInvite), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a failed invite WHEN the reader it reopened reads a QR that is not an invite THEN warns`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(route = groupSkippingReader)
            val content = "https://example.com/menu"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertTrue(viewModel.uiState.value.isQrInvalid)
            assertEquals(listOf(Route.Home, groupSkippingReader), navigator.backStack.value)
        }

    @Test
    fun `GIVEN another screen over the reader WHEN the camera reads an invite THEN the back stack stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.navigate(Route.Profile)
            val content = "https://blitzsplit.com/g/$CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertEquals(listOf(Route.Home, reader, Route.Profile), navigator.backStack.value)
        }

    @Test
    fun `GIVEN another screen opened over the reader WHEN pasting an invite THEN the back stack stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.navigate(Route.Profile)
            val text = "https://blitzsplit.com/g/$CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnPasted(text))

            // Then
            assertEquals(listOf(Route.Home, reader, Route.Profile), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a skipping reader in place of this one WHEN this one reads an invite THEN the back stack stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.replaceTop(groupSkippingReader)
            val content = "https://blitzsplit.com/g/$OTHER_CODE"

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned(content))

            // Then
            assertEquals(listOf(Route.Home, groupSkippingReader), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the reader WHEN the platform answers the camera permission THEN sends no analytics event`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN the camera allowed WHEN the camera opens THEN sends no analytics event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        requestCamera()
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the reader WHEN the camera is unavailable THEN sends no analytics event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraUnavailable)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the camera denied WHEN opening the settings THEN sends camera settings from the reader`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = false))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnOpenSettingsClicked)

            // Then
            assertEquals(
                listOf("camera_settings_clicked" to mapOf<String, Any>("source" to "join_with_link")),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN a camera with a flashlight WHEN tapping the torch THEN sends it toggled on`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        requestCamera()
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = true))

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnTorchClicked)

        // Then
        assertEquals(listOf("join_with_link_torch_toggled" to mapOf<String, Any>("is_on" to true)), trackedEvents)
    }

    @Test
    fun `GIVEN a camera without a flashlight WHEN tapping the torch THEN sends it toggled off`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraOpened(hasTorch = false))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnTorchClicked)

            // Then
            assertEquals(listOf("join_with_link_torch_toggled" to mapOf<String, Any>("is_on" to false)), trackedEvents)
            assertFalse(viewModel.uiState.value.isTorchOn)
        }

    @Test
    fun `GIVEN the reader WHEN the camera reads an invite THEN sends no analytics event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned("https://blitzsplit.com/g/$CODE"))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the reader WHEN the camera reads a QR that is not an invite THEN sends no analytics event`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnQrScanned("https://example.com/menu"))

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN the reader WHEN typing a link THEN sends no analytics event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnLinkChanged("https://blitzsplit.com/g/$CODE"))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the reader WHEN pasting an invite THEN sends the paste event without the text`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnPasted("https://blitzsplit.com/g/$CODE"))

            // Then
            assertEquals(listOf("join_with_link_paste_clicked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN an empty clipboard WHEN pasting THEN still sends the paste event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnPasted(""))

        // Then
        assertEquals(listOf("join_with_link_paste_clicked" to emptyMap<String, Any>()), trackedEvents)
    }

    @Test
    fun `GIVEN a link typed WHEN clearing it THEN sends the clear event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(JoinWithLinkUiEvent.OnLinkChanged("blitzsplit.com/g/"))

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnClearClicked)

        // Then
        assertEquals(listOf("join_with_link_clear_clicked" to emptyMap<String, Any>()), trackedEvents)
    }

    @Test
    fun `GIVEN an invite typed WHEN tapping open THEN sends the open event without the link`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(JoinWithLinkUiEvent.OnLinkChanged("https://blitzsplit.com/g/$CODE"))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnOpenClicked)

            // Then
            assertEquals(listOf("join_with_link_open_clicked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN an empty field WHEN tapping open THEN still sends the open event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnOpenClicked)

        // Then
        assertEquals(listOf("join_with_link_open_clicked" to emptyMap<String, Any>()), trackedEvents)
        assertEquals(listOf(Route.Home, reader), navigator.backStack.value)
    }

    @Test
    fun `GIVEN the reader WHEN closing it THEN sends no analytics event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnCloseClicked)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the reader WHEN it opens THEN shows the prompt to open the camera without asking for it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(CameraStage.PROMPT, state.cameraStage)
            assertFalse(state.isCameraRequested)
            assertTrue(actions.isEmpty())
        }

    @Test
    fun `GIVEN the reader WHEN tapping open camera THEN asks for the camera`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnOpenCameraClicked)

        // Then
        assertEquals(listOf<JoinWithLinkUiAction>(JoinWithLinkUiAction.RequestCameraAccess), actions)
        assertEquals(CameraAccess.ASKING, viewModel.uiState.value.cameraAccess)
    }

    @Test
    fun `GIVEN the reader WHEN tapping open camera THEN the camera starts behind the viewfinder`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnOpenCameraClicked)

            // Then
            assertEquals(CameraStage.VIEWFINDER, viewModel.uiState.value.cameraStage)
            assertTrue(viewModel.uiState.value.isCameraRequested)
        }

    @Test
    fun `GIVEN the camera already asked for WHEN tapping open camera again THEN sends no second event`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnOpenCameraClicked)

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN a device with no camera WHEN tapping open camera THEN sends no event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraChecked(hasCamera = false))

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnOpenCameraClicked)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the reader WHEN tapping open camera THEN sends the open camera event with no params`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnOpenCameraClicked)

            // Then
            assertEquals(listOf("join_with_link_open_camera_clicked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN the reader still asking for the camera WHEN tapping open camera again THEN asks no second time`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnOpenCameraClicked)

            // Then
            assertTrue(actions.isEmpty())
            assertEquals(CameraAccess.ASKING, viewModel.uiState.value.cameraAccess)
        }

    @Test
    fun `GIVEN the camera allowed WHEN tapping open camera again THEN asks no second time and keeps the camera`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnOpenCameraClicked)

            // Then
            assertTrue(actions.isEmpty())
            assertEquals(CameraAccess.GRANTED, viewModel.uiState.value.cameraAccess)
        }

    @Test
    fun `GIVEN the camera denied WHEN tapping open camera again THEN asks no second time and stays denied`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = false))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnOpenCameraClicked)

            // Then
            assertTrue(actions.isEmpty())
            assertEquals(CameraStage.DENIED, viewModel.uiState.value.cameraStage)
        }

    @Test
    fun `GIVEN a device with no camera WHEN tapping open camera THEN nothing is asked and the state stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraChecked(hasCamera = false))
            val before = viewModel.uiState.value

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnOpenCameraClicked)

            // Then
            assertTrue(actions.isEmpty())
            assertEquals(before, viewModel.uiState.value)
        }

    @Test
    fun `GIVEN the reader WHEN the platform finds no camera THEN shows only the link without the camera`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraChecked(hasCamera = false))

            // Then
            assertEquals(CameraStage.NO_CAMERA, viewModel.uiState.value.cameraStage)
            assertFalse(viewModel.uiState.value.isCameraRequested)
        }

    @Test
    fun `GIVEN the reader WHEN the platform finds a camera THEN keeps the prompt to open it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraChecked(hasCamera = true))

            // Then
            assertEquals(CameraStage.PROMPT, viewModel.uiState.value.cameraStage)
            assertTrue(actions.isEmpty())
        }

    @Test
    fun `GIVEN the camera allowed WHEN the platform finds no camera THEN shows only the link and stops the camera`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraChecked(hasCamera = false))

            // Then
            assertEquals(CameraStage.NO_CAMERA, viewModel.uiState.value.cameraStage)
            assertFalse(viewModel.uiState.value.isCameraRequested)
        }

    @Test
    fun `GIVEN the reader WHEN the platform checks the camera THEN sends no analytics event`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraChecked(hasCamera = false))

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN open camera not tapped WHEN the platform says the camera is allowed THEN keeps the prompt`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))

            // Then
            assertEquals(CameraAccess.NOT_REQUESTED, viewModel.uiState.value.cameraAccess)
            assertEquals(CameraStage.PROMPT, viewModel.uiState.value.cameraStage)
            assertFalse(viewModel.uiState.value.isCameraRequested)
        }

    @Test
    fun `GIVEN open camera not tapped WHEN the platform says the camera is refused THEN keeps the prompt`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = false))

            // Then
            assertEquals(CameraAccess.NOT_REQUESTED, viewModel.uiState.value.cameraAccess)
            assertEquals(CameraStage.PROMPT, viewModel.uiState.value.cameraStage)
        }

    @Test
    fun `GIVEN an answer that came before open camera WHEN tapping open camera THEN still asks for the camera`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnOpenCameraClicked)

            // Then
            assertEquals(listOf<JoinWithLinkUiAction>(JoinWithLinkUiAction.RequestCameraAccess), actions)
            assertEquals(CameraAccess.ASKING, viewModel.uiState.value.cameraAccess)
        }

    @Test
    fun `GIVEN the reader asking for the camera WHEN the camera is allowed THEN shows the viewfinder`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))

            // Then
            assertEquals(CameraStage.VIEWFINDER, viewModel.uiState.value.cameraStage)
            assertTrue(viewModel.uiState.value.isCameraRequested)
        }

    @Test
    fun `GIVEN the reader asking for the camera WHEN the camera is refused THEN explains the camera is denied`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = false))

            // Then
            assertEquals(CameraStage.DENIED, viewModel.uiState.value.cameraStage)
        }

    @Test
    fun `GIVEN the camera allowed WHEN the camera cannot open THEN says the camera failed`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        requestCamera()
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))

        // When
        viewModel.onEvent(JoinWithLinkUiEvent.OnCameraUnavailable)

        // Then
        assertEquals(CameraStage.FAILED, viewModel.uiState.value.cameraStage)
    }

    @Test
    fun `GIVEN the camera allowed in a previous reader WHEN a new reader opens THEN shows the prompt again`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            requestCamera()
            viewModel.onEvent(JoinWithLinkUiEvent.OnCameraAccessChanged(isGranted = true))
            prepareScenario()

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(CameraAccess.NOT_REQUESTED, state.cameraAccess)
            assertEquals(CameraStage.PROMPT, state.cameraStage)
            assertTrue(actions.isEmpty())
        }

    @Test
    fun `GIVEN the camera never opened WHEN pasting an invite THEN the invite takes the place of the reader`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(JoinWithLinkUiEvent.OnPasted("https://blitzsplit.com/g/$CODE"))

            // Then
            assertEquals(listOf(Route.Home, groupInvite), navigator.backStack.value)
            assertTrue(actions.isEmpty())
        }

    // Why: the reader "Escanear outro QR" reopens after the group link of CODE failed.
    private val groupSkippingReader = Route.JoinWithLink(
        skippedCode = CODE,
        skippedMemberCode = null,
    )

    // Why: the reader "Escanear outro QR" reopens after Carla's personal link failed.
    private val carlaSkippingReader = Route.JoinWithLink(
        skippedCode = CODE,
        skippedMemberCode = MEMBER_CODE,
    )

    private val groupInvite = Route.JoinInvite(
        code = CODE,
        memberCode = null,
        inviterCode = null,
    )

    // Why: the reader opened from the home, which skips no invite.
    private val reader = Route.JoinWithLink(
        skippedCode = null,
        skippedMemberCode = null,
    )

    // Why: Carla's personal link, shared by whoever has INVITER_CODE.
    private val carlaInvite = Route.JoinInvite(
        code = CODE,
        memberCode = MEMBER_CODE,
        inviterCode = INVITER_CODE,
    )

    // Why: "Open camera" tapped, with its analytics event and action left out of what the test checks.
    private fun requestCamera() {
        viewModel.onEvent(JoinWithLinkUiEvent.OnOpenCameraClicked)
        trackedEvents.clear()
        actions.clear()
    }

    private fun TestScope.prepareScenario(
        under: List<Route> = listOf(Route.Home),
        route: Route.JoinWithLink = reader,
    ) {
        actions.clear()
        navigator = BackStackNavigator(startRoute = under.first()).also { navigator ->
            under.drop(1).forEach(navigator::navigate)
            navigator.navigate(route)
        }
        viewModel = JoinWithLinkViewModel(
            trackEvent = { name, params -> trackedEvents += name to params },
            route = route,
            navigator = navigator,
        )
        backgroundScope.launch { viewModel.uiAction.collect(actions::add) }
    }

    private companion object {
        const val CODE = "AB12cd34"
        const val MEMBER_CODE = "c3Rt9z"
        const val INVITER_CODE = "x1Y2z3"
        const val OTHER_CODE = "Zz98yX76"
        const val OTHER_MEMBER_CODE = "q9W8e7"
        const val OTHER_INVITER_CODE = "m5N4b3"
    }
}
