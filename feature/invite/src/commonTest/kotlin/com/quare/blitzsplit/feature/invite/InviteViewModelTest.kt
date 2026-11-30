package com.quare.blitzsplit.feature.invite

import com.quare.blitzsplit.core.groups.domain.model.Group
import com.quare.blitzsplit.core.groups.domain.model.GroupMember
import com.quare.blitzsplit.core.groups.domain.model.GroupReminder
import com.quare.blitzsplit.core.groups.domain.usecase.EncodeQrCode
import com.quare.blitzsplit.core.groups.domain.usecase.ObserveGroup
import com.quare.blitzsplit.core.groups.domain.usecase.RequestAddPerson
import com.quare.blitzsplit.core.groups.domain.usecase.impl.ObserveGroupUseCase
import com.quare.blitzsplit.core.groups.testing.FakeGroupRepository
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupShape
import com.quare.blitzsplit.core.model.GroupTab
import com.quare.blitzsplit.core.model.GroupType
import com.quare.blitzsplit.core.model.QrCode
import com.quare.blitzsplit.core.model.SyncState
import com.quare.blitzsplit.core.navigation.BackStackNavigator
import com.quare.blitzsplit.core.navigation.Route
import com.quare.blitzsplit.core.sync.domain.usecase.ChangeInviteLink
import com.quare.blitzsplit.core.sync.domain.usecase.ObserveSyncState
import com.quare.blitzsplit.core.sync.domain.usecase.RetrySync
import com.quare.blitzsplit.feature.invite.presentation.model.InviteMember
import com.quare.blitzsplit.feature.invite.presentation.model.InviteUiAction
import com.quare.blitzsplit.feature.invite.presentation.model.InviteUiEvent
import com.quare.blitzsplit.feature.invite.presentation.viewmodel.InviteViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import software.quare.connectivity.NetworkConnectivityObserver
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class InviteViewModelTest {
    private val trackedEvents = mutableListOf<Pair<String, Map<String, Any>>>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var groups: FakeGroupRepository
    private lateinit var isOnline: MutableStateFlow<Boolean>
    private lateinit var syncState: MutableStateFlow<SyncState>
    private var syncRetries = 0
    private val addPersonAsks = mutableListOf<String>()
    private lateinit var navigator: BackStackNavigator
    private lateinit var viewModel: InviteViewModel
    private val encodedTexts = mutableListOf<String>()
    private val actions = mutableListOf<InviteUiAction>()
    private val linkCopiedWhenTracked = mutableListOf<Boolean>()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `GIVEN Room not read yet WHEN the screen opens THEN nothing is loaded and the link is not pending`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(isRoomRead = false)

            // When
            val state = viewModel.uiState.value

            // Then
            assertFalse(state.isLoaded)
            assertFalse(state.isLinkPending)
            assertNull(state.link)
            assertTrue(state.members.isEmpty())
        }

    @Test
    fun `GIVEN connectivity not known yet WHEN the screen opens THEN nothing is loaded`() = runTest(testDispatcher) {
        // Given
        prepareScenario(isConnectivityKnown = false)

        // When
        val state = viewModel.uiState.value

        // Then
        assertFalse(state.isLoaded)
        assertFalse(state.isLinkPending)
    }

    @Test
    fun `GIVEN a group on the device WHEN the screen opens THEN shows its name and members in order`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip)

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isLoaded)
            assertEquals("Viagem Floripa", state.groupName)
            assertEquals(
                listOf(
                    InviteMember(
                        id = "member-1",
                        name = "Pierre",
                        initials = "P",
                        avatarColor = AvatarColor.BLUE,
                        isMe = true,
                        hasJoined = true,
                        photoUrl = null,
                    ),
                    InviteMember(
                        id = "member-2",
                        name = "Ana",
                        initials = "A",
                        avatarColor = AvatarColor.PEACH,
                        isMe = false,
                        hasJoined = false,
                        photoUrl = null,
                    ),
                    InviteMember(
                        id = "member-3",
                        name = "Bruno",
                        initials = "B",
                        avatarColor = AvatarColor.GREEN,
                        isMe = false,
                        hasJoined = false,
                        photoUrl = null,
                    ),
                    InviteMember(
                        id = "member-4",
                        name = "Carla",
                        initials = "C",
                        avatarColor = AvatarColor.LILAC,
                        isMe = false,
                        hasJoined = false,
                        photoUrl = null,
                    ),
                ),
                state.members,
            )
        }

    @Test
    fun `GIVEN this device user and Ana with photos WHEN the screen opens THEN shows their photos`() =
        runTest(testDispatcher) {
            // Given
            val members = listOf(
                pierre.copy(photoUrl = "file:///photos/pierre.jpg"),
                ana.copy(photoUrl = "https://x.supabase.co/storage/v1/object/public/avatars/ana/avatar.jpg"),
                bruno,
            )
            prepareScenario(storedGroup = trip.copy(members = members))

            // When
            val photos = viewModel.uiState.value.members
                .map { it.photoUrl }

            // Then
            assertEquals(
                listOf(
                    "file:///photos/pierre.jpg",
                    "https://x.supabase.co/storage/v1/object/public/avatars/ana/avatar.jpg",
                    null,
                ),
                photos,
            )
        }

    @Test
    fun `GIVEN members with two words WHEN the screen opens THEN only the creator shows a single initial`() =
        runTest(testDispatcher) {
            // Given
            val members = listOf(
                pierre.copy(name = "Pierre Vieira"),
                ana.copy(name = "Ana Souza"),
            )
            prepareScenario(storedGroup = trip.copy(members = members))

            // When
            val initials = viewModel.uiState.value.members
                .map { it.initials }

            // Then
            assertEquals(listOf("P", "AS"), initials)
        }

    @Test
    fun `GIVEN a group without an invite code WHEN the screen opens THEN the link is pending with no QR code`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(inviteCode = null))

            // When
            val state = viewModel.uiState.value

            // Then
            assertNull(state.link)
            assertNull(state.displayLink)
            assertNull(state.qrCode)
            assertTrue(state.isLinkPending)
            assertTrue(encodedTexts.isEmpty())
        }

    @Test
    fun `GIVEN a group with an invite code WHEN the screen opens THEN shows the link and its QR code`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(inviteCode = "7Hk2pQ"))

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals("https://blitzsplit.com/g/7Hk2pQ", state.link)
            assertEquals("blitzsplit.com/g/7Hk2pQ", state.displayLink)
            assertEquals(qrCodeOf("https://blitzsplit.com/g/7Hk2pQ"), state.qrCode)
            assertFalse(state.isLinkPending)
            assertEquals(listOf("https://blitzsplit.com/g/7Hk2pQ"), encodedTexts)
        }

    @Test
    fun `GIVEN a pending link WHEN a sync brings the invite code THEN shows the link and its QR code`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(inviteCode = null))

            // When
            groups.groups.value = listOf(trip.copy(inviteCode = "7Hk2pQ"))

            // Then
            val state = viewModel.uiState.value
            assertEquals("https://blitzsplit.com/g/7Hk2pQ", state.link)
            assertEquals(qrCodeOf("https://blitzsplit.com/g/7Hk2pQ"), state.qrCode)
            assertFalse(state.isLinkPending)
        }

    @Test
    fun `GIVEN a link on screen WHEN a member is renamed THEN shows the new name without encoding the QR code again`() =
        runTest(testDispatcher) {
            // Given
            val withCode = trip.copy(inviteCode = "7Hk2pQ")
            prepareScenario(storedGroup = withCode)

            // When
            groups.groups.value =
                listOf(withCode.copy(members = listOf(pierre, ana.copy(name = "Aninha"), bruno, carla)))

            // Then
            val state = viewModel.uiState.value
            assertEquals("Aninha", state.members[1].name)
            assertEquals(qrCodeOf("https://blitzsplit.com/g/7Hk2pQ"), state.qrCode)
            assertEquals(listOf("https://blitzsplit.com/g/7Hk2pQ"), encodedTexts)
        }

    @Test
    fun `GIVEN a link on screen WHEN the invite code changes THEN encodes the QR code of the new link`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(inviteCode = "7Hk2pQ"))

            // When
            groups.groups.value = listOf(trip.copy(inviteCode = "Zx9Yw8"))

            // Then
            val state = viewModel.uiState.value
            assertEquals("https://blitzsplit.com/g/Zx9Yw8", state.link)
            assertEquals(qrCodeOf("https://blitzsplit.com/g/Zx9Yw8"), state.qrCode)
            assertEquals(listOf("https://blitzsplit.com/g/7Hk2pQ", "https://blitzsplit.com/g/Zx9Yw8"), encodedTexts)
        }

    @Test
    fun `GIVEN some members did not join WHEN the screen opens THEN names only them in order`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(members = listOf(pierre, ana, bruno.copy(hasJoined = true), carla)))

            // When
            val names = viewModel.uiState.value.notJoinedNames

            // Then
            assertEquals(listOf("Ana", "Carla"), names)
        }

    @Test
    fun `GIVEN everyone joined WHEN the screen opens THEN names nobody`() = runTest(testDispatcher) {
        // Given
        val members = listOf(pierre, ana, bruno, carla).map { it.copy(hasJoined = true) }
        prepareScenario(storedGroup = trip.copy(members = members))

        // When
        val names = viewModel.uiState.value.notJoinedNames

        // Then
        assertTrue(names.isEmpty())
    }

    @Test
    fun `GIVEN no internet WHEN the screen opens THEN it is offline`() = runTest(testDispatcher) {
        // Given
        prepareScenario(online = false)

        // When
        val state = viewModel.uiState.value

        // Then
        assertFalse(state.isOnline)
    }

    @Test
    fun `GIVEN no internet WHEN the connection comes back THEN it is online`() = runTest(testDispatcher) {
        // Given
        prepareScenario(online = false)

        // When
        isOnline.value = true

        // Then
        assertTrue(viewModel.uiState.value.isOnline)
    }

    @Test
    fun `GIVEN internet WHEN the connection drops THEN it is offline`() = runTest(testDispatcher) {
        // Given
        prepareScenario(online = true)

        // When
        isOnline.value = false

        // Then
        assertFalse(viewModel.uiState.value.isOnline)
    }

    @Test
    fun `GIVEN the group is not on the device WHEN the screen opens THEN goes back to the home`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = null)

            // When
            val backStack = navigator.backStack.value

            // Then
            assertEquals(listOf(Route.Groups), backStack)
        }

    @Test
    fun `GIVEN the screen on top WHEN the group leaves the device THEN goes back to the home`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            groups.clear()

            // Then
            assertEquals(listOf(Route.Groups), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a native back already closed the screen WHEN the group leaves the device THEN the stack stays as is`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.popTo(1)
            navigator.navigate(Route.Profile)

            // When
            groups.clear()

            // Then
            assertEquals(listOf(Route.Groups, Route.Profile), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the screen on top WHEN close is tapped THEN goes back to the home`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(InviteUiEvent.OnCloseClicked)

        // Then
        assertEquals(listOf(Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a native back already closed the screen WHEN close is tapped THEN the stack stays as is`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.popTo(1)
            navigator.navigate(Route.Profile)

            // When
            viewModel.onEvent(InviteUiEvent.OnCloseClicked)

            // Then
            assertEquals(listOf(Route.Groups, Route.Profile), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a link WHEN copy is tapped THEN copies the whole link and shows it copied`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedGroup = trip.copy(inviteCode = "7Hk2pQ"))

        // When
        viewModel.onEvent(InviteUiEvent.OnCopyClicked)

        // Then
        assertEquals(listOf<InviteUiAction>(InviteUiAction.CopyLink("https://blitzsplit.com/g/7Hk2pQ")), actions)
        assertTrue(viewModel.uiState.value.isLinkCopied)
    }

    @Test
    fun `GIVEN the link just copied WHEN two seconds pass THEN it no longer shows copied`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedGroup = trip.copy(inviteCode = "7Hk2pQ"))
        viewModel.onEvent(InviteUiEvent.OnCopyClicked)
        advanceTimeBy(1_999.milliseconds)
        runCurrent()
        val copiedJustBefore = viewModel.uiState.value.isLinkCopied

        // When
        advanceTimeBy(1.milliseconds)
        runCurrent()

        // Then
        assertTrue(copiedJustBefore)
        assertFalse(viewModel.uiState.value.isLinkCopied)
    }

    @Test
    fun `GIVEN the link copied 1500 ms ago WHEN copy is tapped again THEN shows copied 2 s from the second tap`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(inviteCode = "7Hk2pQ"))
            viewModel.onEvent(InviteUiEvent.OnCopyClicked)
            advanceTimeBy(1_500.milliseconds)
            runCurrent()

            // When
            viewModel.onEvent(InviteUiEvent.OnCopyClicked)

            // Then
            advanceTimeBy(1_000.milliseconds)
            runCurrent()
            val copiedAfterTheFirstTimer = viewModel.uiState.value.isLinkCopied
            advanceTimeBy(1_000.milliseconds)
            runCurrent()
            assertTrue(copiedAfterTheFirstTimer)
            assertFalse(viewModel.uiState.value.isLinkCopied)
            assertEquals(2, actions.size)
        }

    @Test
    fun `GIVEN a pending link WHEN copy is tapped THEN copies nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedGroup = trip.copy(inviteCode = null))

        // When
        viewModel.onEvent(InviteUiEvent.OnCopyClicked)

        // Then
        assertTrue(actions.isEmpty())
        assertFalse(viewModel.uiState.value.isLinkCopied)
    }

    @Test
    fun `GIVEN a link WHEN share is tapped THEN shares the link with the group name`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedGroup = trip.copy(inviteCode = "7Hk2pQ"))

        // When
        viewModel.onEvent(InviteUiEvent.OnShareClicked)

        // Then
        assertEquals(
            listOf<InviteUiAction>(InviteUiAction.ShareLink("https://blitzsplit.com/g/7Hk2pQ", "Viagem Floripa")),
            actions,
        )
    }

    @Test
    fun `GIVEN a pending link WHEN share is tapped THEN shares nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedGroup = trip.copy(inviteCode = null))

        // When
        viewModel.onEvent(InviteUiEvent.OnShareClicked)

        // Then
        assertTrue(actions.isEmpty())
    }

    @Test
    fun `GIVEN the screen open after creating the group WHEN see who joined is tapped THEN members take its place`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(InviteUiEvent.OnSeeWhoJoinedClicked)

            // Then
            assertEquals(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = "group-1",
                        joinedAs = null,
                        tab = GroupTab.MEMBERS,
                        isOverBill = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN a pending link WHEN go to the group is tapped THEN the group takes its place`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(inviteCode = null))

            // When
            viewModel.onEvent(InviteUiEvent.OnGoToGroupClicked)

            // Then
            assertEquals(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = "group-1",
                        joinedAs = null,
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the screen opened from the group WHEN go to the group is tapped THEN goes back to it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(inviteCode = null))
            navigator.replaceTop(
                Route.GroupDetail(
                    groupId = "group-1",
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
            )
            navigator.navigate(Route.Invite("group-1", isNewGroup = true))

            // When
            viewModel.onEvent(InviteUiEvent.OnGoToGroupClicked)

            // Then
            assertEquals(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = "group-1",
                        joinedAs = null,
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the screen open WHEN add someone without the app is tapped THEN asks for Add person on the members`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(InviteUiEvent.OnAddPersonClicked)

            // Then
            assertEquals(listOf("group-1"), addPersonAsks)
            assertEquals(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = "group-1",
                        joinedAs = null,
                        tab = GroupTab.MEMBERS,
                        isOverBill = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the screen no longer on top WHEN add someone without the app is tapped THEN asks nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.navigate(Route.Profile)

            // When
            viewModel.onEvent(InviteUiEvent.OnAddPersonClicked)

            // Then
            assertEquals(emptyList(), addPersonAsks)
        }

    @Test
    fun `GIVEN the screen opened from the members WHEN see who joined is tapped THEN goes back to them`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.replaceTop(
                Route.GroupDetail(
                    groupId = "group-1",
                    joinedAs = null,
                    tab = GroupTab.MEMBERS,
                    isOverBill = false,
                ),
            )
            navigator.navigate(Route.Invite("group-1", isNewGroup = true))

            // When
            viewModel.onEvent(InviteUiEvent.OnSeeWhoJoinedClicked)

            // Then
            assertEquals(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = "group-1",
                        joinedAs = null,
                        tab = GroupTab.MEMBERS,
                        isOverBill = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN opened over the expenses just joined WHEN going to the group THEN goes back to them`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.replaceTop(
                Route.GroupDetail(
                    groupId = "group-1",
                    joinedAs = "Bruno",
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
            )
            navigator.navigate(Route.Invite("group-1", isNewGroup = true))

            // When
            viewModel.onEvent(InviteUiEvent.OnGoToGroupClicked)

            // Then
            assertEquals(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = "group-1",
                        joinedAs = "Bruno",
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN another screen on top WHEN see who joined is tapped THEN stays where it is`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        navigator.navigate(Route.Profile)

        // When
        viewModel.onEvent(InviteUiEvent.OnSeeWhoJoinedClicked)

        // Then
        assertEquals(
            listOf(Route.Groups, Route.Invite("group-1", isNewGroup = true), Route.Profile),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN a pending link online and a failed sync WHEN the screen opens THEN the link failed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = null),
                online = true,
                sync = SyncState.FAILED,
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isLoaded)
            assertTrue(state.isLinkFailed)
        }

    @Test
    fun `GIVEN a pending link offline and a failed sync WHEN the screen opens THEN it is pending not failed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = null),
                online = false,
                sync = SyncState.FAILED,
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isLinkPending)
            assertFalse(state.isOnline)
            assertFalse(state.isLinkFailed)
        }

    @Test
    fun `GIVEN a link online and a failed sync WHEN the screen opens THEN the link is not failed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = "7Hk2pQ"),
                online = true,
                sync = SyncState.FAILED,
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals("https://blitzsplit.com/g/7Hk2pQ", state.link)
            assertFalse(state.isLinkFailed)
        }

    @Test
    fun `GIVEN a pending link online and a sync waiting to run WHEN the screen opens THEN the link is not failed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = null),
                online = true,
                sync = SyncState.PENDING,
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isLinkPending)
            assertFalse(state.isLinkFailed)
        }

    @Test
    fun `GIVEN a pending link online and a synced device WHEN the screen opens THEN the link is not failed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = null),
                online = true,
                sync = SyncState.SYNCED,
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isLinkPending)
            assertFalse(state.isLinkFailed)
        }

    @Test
    fun `GIVEN Room not read yet and a failed sync online WHEN the screen opens THEN the link is not failed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                isRoomRead = false,
                online = true,
                sync = SyncState.FAILED,
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertFalse(state.isLoaded)
            assertFalse(state.isLinkFailed)
        }

    @Test
    fun `GIVEN connectivity not known yet and a failed sync WHEN the screen opens THEN nothing is loaded nor failed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = null),
                isConnectivityKnown = false,
                sync = SyncState.FAILED,
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertFalse(state.isLoaded)
            assertFalse(state.isLinkPending)
            assertFalse(state.isLinkFailed)
        }

    @Test
    fun `GIVEN a pending link online WHEN the sync fails THEN the link failed`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedGroup = trip.copy(inviteCode = null),
            online = true,
            sync = SyncState.SYNCING,
        )

        // When
        syncState.value = SyncState.FAILED

        // Then
        assertTrue(viewModel.uiState.value.isLinkFailed)
    }

    @Test
    fun `GIVEN the link failed WHEN the sync starts again THEN the link is pending and no longer failed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = null),
                online = true,
                sync = SyncState.FAILED,
            )

            // When
            syncState.value = SyncState.SYNCING

            // Then
            val state = viewModel.uiState.value
            assertTrue(state.isLinkPending)
            assertFalse(state.isLinkFailed)
        }

    @Test
    fun `GIVEN the link failed WHEN a sync succeeds without the code THEN the link is no longer failed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = null),
                online = true,
                sync = SyncState.FAILED,
            )

            // When
            syncState.value = SyncState.SYNCED

            // Then
            assertFalse(viewModel.uiState.value.isLinkFailed)
        }

    @Test
    fun `GIVEN the link failed WHEN the invite code arrives THEN shows the link and it is not failed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = null),
                online = true,
                sync = SyncState.FAILED,
            )

            // When
            groups.groups.value = listOf(trip.copy(inviteCode = "7Hk2pQ"))

            // Then
            val state = viewModel.uiState.value
            assertEquals("https://blitzsplit.com/g/7Hk2pQ", state.link)
            assertFalse(state.isLinkFailed)
        }

    @Test
    fun `GIVEN the link failed WHEN the connection drops THEN the link is pending offline and not failed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = null),
                online = true,
                sync = SyncState.FAILED,
            )

            // When
            isOnline.value = false

            // Then
            val state = viewModel.uiState.value
            assertTrue(state.isLinkPending)
            assertFalse(state.isOnline)
            assertFalse(state.isLinkFailed)
        }

    @Test
    fun `GIVEN a pending link offline and a failed sync WHEN the connection comes back THEN the link failed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = null),
                online = false,
                sync = SyncState.FAILED,
            )

            // When
            isOnline.value = true

            // Then
            assertTrue(viewModel.uiState.value.isLinkFailed)
        }

    @Test
    fun `GIVEN the link failed WHEN retry is tapped THEN syncs again once`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedGroup = trip.copy(inviteCode = null),
            online = true,
            sync = SyncState.FAILED,
        )

        // When
        viewModel.onEvent(InviteUiEvent.OnRetryClicked)

        // Then
        assertEquals(1, syncRetries)
        assertTrue(actions.isEmpty())
        assertEquals(listOf(Route.Groups, Route.Invite("group-1", isNewGroup = true)), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a pending link offline and a failed sync WHEN retry is tapped THEN does not sync`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = null),
                online = false,
                sync = SyncState.FAILED,
            )

            // When
            viewModel.onEvent(InviteUiEvent.OnRetryClicked)

            // Then
            assertEquals(0, syncRetries)
        }

    @Test
    fun `GIVEN a link online and a failed sync WHEN retry is tapped THEN does not sync`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedGroup = trip.copy(inviteCode = "7Hk2pQ"),
            online = true,
            sync = SyncState.FAILED,
        )

        // When
        viewModel.onEvent(InviteUiEvent.OnRetryClicked)

        // Then
        assertEquals(0, syncRetries)
    }

    @Test
    fun `GIVEN a pending link online while syncing WHEN retry is tapped THEN does not sync`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = null),
                online = true,
                sync = SyncState.SYNCING,
            )

            // When
            viewModel.onEvent(InviteUiEvent.OnRetryClicked)

            // Then
            assertEquals(0, syncRetries)
        }

    @Test
    fun `GIVEN connectivity not known yet and a failed sync WHEN retry is tapped THEN does not sync`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = null),
                isConnectivityKnown = false,
                sync = SyncState.FAILED,
            )

            // When
            viewModel.onEvent(InviteUiEvent.OnRetryClicked)

            // Then
            assertEquals(0, syncRetries)
        }

    @Test
    fun `GIVEN the screen on top WHEN close is tapped THEN sends no analytics event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(InviteUiEvent.OnCloseClicked)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN a group whose link a sync brings WHEN the screen shows it THEN sends no analytics event`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(inviteCode = null))

            // When
            groups.groups.value = listOf(trip.copy(inviteCode = "7Hk2pQ"))

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN a link WHEN copy is tapped THEN sends the copy event from the invite without the link`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(inviteCode = "7Hk2pQ"))

            // When
            viewModel.onEvent(InviteUiEvent.OnCopyClicked)

            // Then
            assertEquals(listOf("invite_link_copy_clicked" to mapOf<String, Any>("source" to "invite")), trackedEvents)
        }

    @Test
    fun `GIVEN a link WHEN copy is tapped THEN sends the event before it shows copied`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedGroup = trip.copy(inviteCode = "7Hk2pQ"))

        // When
        viewModel.onEvent(InviteUiEvent.OnCopyClicked)

        // Then
        assertEquals(listOf(false), linkCopiedWhenTracked)
        assertTrue(viewModel.uiState.value.isLinkCopied)
    }

    @Test
    fun `GIVEN a pending link WHEN copy is tapped THEN still sends the copy event`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedGroup = trip.copy(inviteCode = null))

        // When
        viewModel.onEvent(InviteUiEvent.OnCopyClicked)

        // Then
        assertEquals(listOf("invite_link_copy_clicked" to mapOf<String, Any>("source" to "invite")), trackedEvents)
    }

    @Test
    fun `GIVEN a link WHEN share is tapped THEN sends the share event from the invite`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedGroup = trip.copy(inviteCode = "7Hk2pQ"))

        // When
        viewModel.onEvent(InviteUiEvent.OnShareClicked)

        // Then
        assertEquals(listOf("invite_link_share_clicked" to mapOf<String, Any>("source" to "invite")), trackedEvents)
    }

    @Test
    fun `GIVEN a pending link WHEN share is tapped THEN still sends the share event`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedGroup = trip.copy(inviteCode = null))

        // When
        viewModel.onEvent(InviteUiEvent.OnShareClicked)

        // Then
        assertEquals(listOf("invite_link_share_clicked" to mapOf<String, Any>("source" to "invite")), trackedEvents)
    }

    @Test
    fun `GIVEN the screen on top WHEN see who joined is tapped THEN sends the see who joined event`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(InviteUiEvent.OnSeeWhoJoinedClicked)

            // Then
            assertEquals(listOf("invite_see_who_joined_clicked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN another screen on top WHEN see who joined is tapped THEN still sends the see who joined event`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.navigate(Route.Profile)

            // When
            viewModel.onEvent(InviteUiEvent.OnSeeWhoJoinedClicked)

            // Then
            assertEquals(listOf("invite_see_who_joined_clicked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN a pending link WHEN go to the group is tapped THEN sends the go to group event`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(inviteCode = null))

            // When
            viewModel.onEvent(InviteUiEvent.OnGoToGroupClicked)

            // Then
            assertEquals(listOf("invite_go_to_group_clicked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN the link failed WHEN retry is tapped THEN sends the retry event from the invite`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = null),
                online = true,
                sync = SyncState.FAILED,
            )

            // When
            viewModel.onEvent(InviteUiEvent.OnRetryClicked)

            // Then
            assertEquals(listOf("retry_clicked" to mapOf<String, Any>("source" to "invite")), trackedEvents)
        }

    @Test
    fun `GIVEN a pending link offline and a failed sync WHEN retry is tapped THEN still sends the retry event`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(inviteCode = null),
                online = false,
                sync = SyncState.FAILED,
            )

            // When
            viewModel.onEvent(InviteUiEvent.OnRetryClicked)

            // Then
            assertEquals(0, syncRetries)
            assertEquals(listOf("retry_clicked" to mapOf<String, Any>("source" to "invite")), trackedEvents)
        }

    @Test
    fun `GIVEN a link WHEN copy then share are tapped THEN sends one event per tap in order`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(inviteCode = "7Hk2pQ"))

            // When
            viewModel.onEvent(InviteUiEvent.OnCopyClicked)
            viewModel.onEvent(InviteUiEvent.OnShareClicked)
            viewModel.onEvent(InviteUiEvent.OnCopyClicked)

            // Then
            assertEquals(
                listOf(
                    "invite_link_copy_clicked" to mapOf<String, Any>("source" to "invite"),
                    "invite_link_share_clicked" to mapOf<String, Any>("source" to "invite"),
                    "invite_link_copy_clicked" to mapOf<String, Any>("source" to "invite"),
                ),
                trackedEvents,
            )
        }

    private val pierre = GroupMember(
        id = "member-1",
        name = "Pierre",
        avatarColor = AvatarColor.BLUE,
        isMe = true,
        hasJoined = true,
        userId = null,
        inviteCode = null,
        photoUrl = null,
    )
    private val ana = GroupMember(
        id = "member-2",
        name = "Ana",
        avatarColor = AvatarColor.PEACH,
        isMe = false,
        hasJoined = false,
        userId = null,
        inviteCode = null,
        photoUrl = null,
    )
    private val bruno = GroupMember(
        id = "member-3",
        name = "Bruno",
        avatarColor = AvatarColor.GREEN,
        isMe = false,
        hasJoined = false,
        userId = null,
        inviteCode = null,
        photoUrl = null,
    )
    private val carla = GroupMember(
        id = "member-4",
        name = "Carla",
        avatarColor = AvatarColor.LILAC,
        isMe = false,
        hasJoined = false,
        userId = null,
        inviteCode = null,
        photoUrl = null,
    )

    private val trip = Group(
        id = "group-1",
        name = "Viagem Floripa",
        type = GroupType.TRIP,
        color = AvatarColor.BLUE,
        shape = GroupShape.SQUARE,
        photo = null,
        currency = GroupCurrency.BRL,
        members = listOf(pierre, ana, bruno, carla),
        isPending = true,
        inviteCode = null,
        isCreatedByMe = true,
        defaultSplit = null,
        updatedAt = 0L,
        simplifiesDebts = false,
        isSimplifyDebtsPending = false,
        simplifyDebtsChangedBy = null,
        simplifyDebtsConflictBy = null,
        reminder = GroupReminder.Default,
        reminderDismissedAt = 0L,
        reminderCountsFrom = 0L,
    )

    // Why: a QR code that differs per text, so a case can tell which link was encoded.
    private fun qrCodeOf(text: String): QrCode = QrCode(
        size = text.length,
        modules = text.map { it.isUpperCase() },
    )

    private fun TestScope.prepareScenario(
        storedGroup: Group? = trip,
        isRoomRead: Boolean = true,
        online: Boolean = true,
        isConnectivityKnown: Boolean = true,
        sync: SyncState = SyncState.PENDING,
        isNewGroup: Boolean = true,
    ) {
        groups = FakeGroupRepository(initialGroups = listOfNotNull(storedGroup))
        isOnline = MutableStateFlow(online)
        syncState = MutableStateFlow(sync)
        val route = Route.Invite("group-1", isNewGroup = isNewGroup)
        navigator = BackStackNavigator(startRoute = Route.Groups).also {
            if (isNewGroup) {
                it.navigate(Route.CreateGroup)
                it.replaceTop(route)
            } else {
                it.navigate(
                    Route.GroupDetail(
                        groupId = "group-1",
                        joinedAs = null,
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                )
                it.navigate(route)
            }
        }
        val roomNeverAnswers = MutableSharedFlow<Group?>()
        val connectivityNeverAnswers = MutableSharedFlow<Boolean>()
        viewModel = InviteViewModel(
            trackEvent = { name, params ->
                trackedEvents += name to params
                linkCopiedWhenTracked += viewModel.uiState.value.isLinkCopied
            },
            route = route,
            navigator = navigator,
            encodeQrCode = EncodeQrCode { text ->
                encodedTexts += text
                qrCodeOf(text)
            },
            retrySync = RetrySync { syncRetries++ },
            changeInviteLink = ChangeInviteLink { groups.rotateInviteCode(it) },
            requestAddPerson = RequestAddPerson { addPersonAsks += it },
            observeGroup = if (isRoomRead) ObserveGroupUseCase(groups) else ObserveGroup { roomNeverAnswers },
            observeSyncState = ObserveSyncState { syncState },
            connectivityObserver = NetworkConnectivityObserver {
                if (isConnectivityKnown) isOnline else connectivityNeverAnswers
            },
        )
        backgroundScope.launch { viewModel.uiAction.collect(actions::add) }
    }
}
