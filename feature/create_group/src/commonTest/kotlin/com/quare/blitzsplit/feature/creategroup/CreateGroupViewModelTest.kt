package com.quare.blitzsplit.feature.creategroup

import com.quare.blitzsplit.core.contacts.domain.model.Contact
import com.quare.blitzsplit.core.contacts.domain.model.ContactBookSnapshot
import com.quare.blitzsplit.core.contacts.domain.model.ContactNet
import com.quare.blitzsplit.core.groups.domain.model.GroupReminder
import com.quare.blitzsplit.core.groups.domain.model.NewGroupMember
import com.quare.blitzsplit.core.groups.domain.model.ReminderKind
import com.quare.blitzsplit.core.groups.domain.usecase.impl.BuildReminderCalendarEventUseCase
import com.quare.blitzsplit.core.groups.domain.usecase.impl.CheckMemberNameUseCase
import com.quare.blitzsplit.core.groups.domain.usecase.impl.CreateGroupUseCase
import com.quare.blitzsplit.core.groups.testing.FakeGroupRepository
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.CropPhoto
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupShape
import com.quare.blitzsplit.core.model.GroupType
import com.quare.blitzsplit.core.model.PhotoCrop
import com.quare.blitzsplit.core.model.PhotoCropEvent
import com.quare.blitzsplit.core.model.ProfilePhoto
import com.quare.blitzsplit.core.model.UserProfile
import com.quare.blitzsplit.core.navigation.BackStackNavigator
import com.quare.blitzsplit.core.navigation.Route
import com.quare.blitzsplit.core.profile.domain.usecase.impl.ObserveProfileUseCase
import com.quare.blitzsplit.core.profile.testing.FakeProfileRepository
import com.quare.blitzsplit.feature.creategroup.presentation.model.CreateGroupUiAction
import com.quare.blitzsplit.feature.creategroup.presentation.model.CreateGroupUiEvent
import com.quare.blitzsplit.feature.creategroup.presentation.viewmodel.CreateGroupViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CreateGroupViewModelTest {
    private val trackedEvents = mutableListOf<Pair<String, Map<String, Any>>>()
    private val backStacksWhenTracked = mutableListOf<List<Route>>()
    private val actions = mutableListOf<CreateGroupUiAction>()
    private val backStacksWhenActed = mutableListOf<List<Route>>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var profiles: FakeProfileRepository
    private lateinit var groups: FakeGroupRepository
    private lateinit var navigator: BackStackNavigator
    private lateinit var viewModel: CreateGroupViewModel
    private val contactBook = MutableStateFlow(
        ContactBookSnapshot(
            contacts = emptyList(),
            groups = emptyList(),
            money = emptyMap(),
        ),
    )
    private lateinit var loadGate: CompletableDeferred<Unit>
    private lateinit var prepareGate: CompletableDeferred<Unit>
    private var loadError: Throwable? = null
    private var prepareError: Throwable? = null
    private val loadedSources = mutableListOf<ByteArray>()
    private val preparedCrops = mutableListOf<PhotoCrop>()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `GIVEN a profile WHEN the screen opens THEN the creator is the only member`() = runTest(testDispatcher) {
        // Given
        prepareScenario(profile = pierre)

        // When
        val members = viewModel.uiState.value.members

        // Then
        assertEquals(1, members.size)
        val me = members.single()
        assertEquals("Pierre", me.name)
        assertEquals("P", me.initials)
        assertEquals(AvatarColor.BLUE, me.avatarColor)
        assertTrue(me.isMe)
    }

    @Test
    fun `GIVEN a profile with a photo WHEN the screen opens THEN the creator shows that photo`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(profile = pierre.copy(photo = ProfilePhoto.Remote("https://cdn.example/pierre.jpg")))

            // When
            val me = viewModel.uiState.value.members
                .single()

            // Then
            assertEquals("https://cdn.example/pierre.jpg", me.photoUrl)
        }

    @Test
    fun `GIVEN a profile without a photo WHEN the screen opens THEN the creator shows the initial`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(profile = pierre.copy(photo = null))

            // When
            val me = viewModel.uiState.value.members
                .single()

            // Then
            assertNull(me.photoUrl)
            assertEquals("P", me.initials)
        }

    @Test
    fun `GIVEN a padded lower case name WHEN the screen opens THEN the creator is trimmed with a capital initial`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(profile = pierre.copy(displayName = "  pierre vieira  "))

            // When
            val me = viewModel.uiState.value.members
                .single()

            // Then
            assertEquals("pierre vieira", me.name)
            assertEquals("P", me.initials)
        }

    @Test
    fun `GIVEN no profile yet WHEN the screen opens THEN lists no member`() = runTest(testDispatcher) {
        // Given
        prepareScenario(profile = null)

        // When
        val members = viewModel.uiState.value.members

        // Then
        assertTrue(members.isEmpty())
    }

    @Test
    fun `GIVEN no profile when the screen opened WHEN the profile is read THEN the creator becomes the first member`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(profile = null)

            // When
            profiles.profile.value = pierre.copy(avatarColor = AvatarColor.GREEN)

            // Then
            val me = viewModel.uiState.value.members
                .single()
            assertEquals("Pierre", me.name)
            assertEquals(AvatarColor.GREEN, me.avatarColor)
            assertTrue(me.isMe)
            assertEquals(AvatarColor.BLUE, viewModel.uiState.value.color)
        }

    @Test
    fun `GIVEN the creator already read WHEN the profile changes THEN the members stay as they were`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(profile = pierre)
            val membersBefore = viewModel.uiState.value.members

            // When
            profiles.profile.value = UserProfile(
                displayName = "Joana",
                avatarColor = AvatarColor.SAND,
                photo = null,
            )

            // Then
            assertEquals(membersBefore, viewModel.uiState.value.members)
            assertEquals(AvatarColor.PEACH, viewModel.uiState.value.color)
        }

    @Test
    fun `GIVEN a creator in blue WHEN the screen opens THEN the group starts in peach`() = runTest(testDispatcher) {
        // Given
        prepareScenario(profile = pierre.copy(avatarColor = AvatarColor.BLUE))

        // When
        val color = viewModel.uiState.value.color

        // Then
        assertEquals(AvatarColor.PEACH, color)
    }

    @Test
    fun `GIVEN a creator in green WHEN the screen opens THEN the group starts in blue`() = runTest(testDispatcher) {
        // Given
        prepareScenario(profile = pierre.copy(avatarColor = AvatarColor.GREEN))

        // When
        val color = viewModel.uiState.value.color

        // Then
        assertEquals(AvatarColor.BLUE, color)
    }

    @Test
    fun `GIVEN a profile WHEN the screen opens THEN starts as an unnamed trip with nothing typed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals("", state.name)
            assertEquals("", state.initials)
            assertEquals(GroupType.EVENT, state.type)
            assertEquals("", state.draft)
            assertFalse(state.isCreating)
            assertFalse(state.canCreate)
            assertFalse(state.canAddMember)
        }

    @Test
    fun `GIVEN a device in Brazil WHEN the screen opens THEN the group splits in reais`() = runTest(testDispatcher) {
        // Given
        prepareScenario(region = "BR")

        // When
        val currency = viewModel.uiState.value.currency

        // Then
        assertEquals(GroupCurrency.BRL, currency)
    }

    @Test
    fun `GIVEN a device in the United States WHEN the screen opens THEN the group splits in dollars`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(region = "US")

            // When
            val currency = viewModel.uiState.value.currency

            // Then
            assertEquals(GroupCurrency.USD, currency)
        }

    @Test
    fun `GIVEN a region with no listed currency WHEN the screen opens THEN the group splits in dollars`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(region = "NG")

            // When
            val currency = viewModel.uiState.value.currency

            // Then
            assertEquals(GroupCurrency.USD, currency)
        }

    @Test
    fun `GIVEN a device with no region WHEN the screen opens THEN the group splits in dollars`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(region = null)

            // When
            val currency = viewModel.uiState.value.currency

            // Then
            assertEquals(GroupCurrency.USD, currency)
        }

    @Test
    fun `GIVEN the screen open WHEN typing a name THEN shows the name and its initials`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val name = "Viagem Floripa"

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged(name))

        // Then
        assertEquals("Viagem Floripa", viewModel.uiState.value.name)
        assertEquals("VF", viewModel.uiState.value.initials)
    }

    @Test
    fun `GIVEN a typed name WHEN the name is cleared to blank THEN shows no initials`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("   "))

        // Then
        assertEquals("", viewModel.uiState.value.initials)
        assertFalse(viewModel.uiState.value.canCreate)
    }

    @Test
    fun `GIVEN the screen open WHEN typing a name longer than 40 characters THEN keeps the first 40`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val longName = "A".repeat(45)

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged(longName))

            // Then
            assertEquals("A".repeat(40), viewModel.uiState.value.name)
        }

    @Test
    fun `GIVEN the group in peach WHEN tapping the avatar THEN the group turns green`() = runTest(testDispatcher) {
        // Given
        prepareScenario(profile = pierre.copy(avatarColor = AvatarColor.BLUE))

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnColorClicked)

        // Then
        assertEquals(AvatarColor.GREEN, viewModel.uiState.value.color)
    }

    @Test
    fun `GIVEN the group in the last color WHEN tapping the avatar THEN wraps around to the first color`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(profile = pierre.copy(avatarColor = AvatarColor.BLUE))
            repeat(3) { viewModel.onEvent(CreateGroupUiEvent.OnColorClicked) }

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnColorClicked)

            // Then
            assertEquals(AvatarColor.BLUE, viewModel.uiState.value.color)
        }

    @Test
    fun `GIVEN a trip WHEN picking home THEN the group is a home`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val type = GroupType.HOME

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnTypeSelected(type))

        // Then
        assertEquals(GroupType.HOME, viewModel.uiState.value.type)
    }

    @Test
    fun `GIVEN reais WHEN picking euros THEN the group splits in euros`() = runTest(testDispatcher) {
        // Given
        prepareScenario(region = "BR")
        val currency = GroupCurrency.EUR

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnCurrencySelected(currency))

        // Then
        assertEquals(GroupCurrency.EUR, viewModel.uiState.value.currency)
    }

    @Test
    fun `GIVEN the screen open WHEN typing a member name longer than 40 characters THEN keeps the first 40`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val longDraft = "B".repeat(45)

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged(longDraft))

            // Then
            assertEquals("B".repeat(40), viewModel.uiState.value.draft)
        }

    @Test
    fun `GIVEN a named group with Ana WHEN typing Ana again THEN can add and create`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
        addMember("Ana")

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("Ana"))

        // Then
        val state = viewModel.uiState.value
        assertTrue(state.canAddMember)
        assertTrue(state.canCreate)
    }

    @Test
    fun `GIVEN Ana added WHEN typing a single letter THEN can neither add it nor create the group`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Floripa"))
            addMember("Ana")

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("J"))

            // Then
            val state = viewModel.uiState.value
            assertFalse(state.canAddMember)
            assertFalse(state.canCreate)
        }

    @Test
    fun `GIVEN a padded draft WHEN adding it THEN adds the trimmed name as a member and clears the draft`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("  Ana Paula  "))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnAddMemberClicked)

            // Then
            val state = viewModel.uiState.value
            assertEquals(listOf("Pierre", "Ana Paula"), state.members.map { it.name })
            val ana = state.members.last()
            assertEquals("AP", ana.initials)
            assertFalse(ana.isMe)
            assertEquals("", state.draft)
            assertFalse(state.canAddMember)
        }

    @Test
    fun `GIVEN a creator in blue WHEN adding the first member THEN the member takes the first color nobody has`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(profile = pierre.copy(avatarColor = AvatarColor.BLUE))
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("Ana"))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnAddMemberClicked)

            // Then
            assertEquals(
                AvatarColor.PEACH,
                viewModel.uiState.value.members
                    .last()
                    .avatarColor,
            )
        }

    @Test
    fun `GIVEN every color taken and the only green member removed WHEN adding a member THEN the member is green`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(profile = pierre.copy(avatarColor = AvatarColor.BLUE))
            listOf("Ana", "Bia", "Caio", "Duda", "Edu", "Fer").forEach(::addMember)
            viewModel.onEvent(CreateGroupUiEvent.OnRemoveMemberClicked(memberIdOf("Bia")))
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("Gabi"))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnAddMemberClicked)

            // Then
            assertEquals(
                AvatarColor.GREEN,
                viewModel.uiState.value.members
                    .last()
                    .avatarColor,
            )
        }

    @Test
    fun `GIVEN a blank draft WHEN adding it THEN adds nobody`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("   "))

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnAddMemberClicked)

        // Then
        assertEquals(
            listOf("Pierre"),
            viewModel.uiState.value.members
                .map { it.name },
        )
    }

    @Test
    fun `GIVEN a draft repeating Ana WHEN adding it THEN adds a second Ana as typed`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        addMember("Ana")
        viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("ana"))

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnAddMemberClicked)

        // Then
        assertEquals(
            listOf("Pierre", "Ana", "ana"),
            viewModel.uiState.value.members
                .map { it.name },
        )
        assertEquals("", viewModel.uiState.value.draft)
    }

    @Test
    fun `GIVEN Ana in the group WHEN removing Ana THEN only the creator is left`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        addMember("Ana")
        val anaId = memberIdOf("Ana")

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnRemoveMemberClicked(anaId))

        // Then
        assertEquals(
            listOf("Pierre"),
            viewModel.uiState.value.members
                .map { it.name },
        )
    }

    @Test
    fun `GIVEN the creator in the group WHEN removing the creator THEN the creator stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        addMember("Ana")
        val myId = memberIdOf("Pierre")

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnRemoveMemberClicked(myId))

        // Then
        assertEquals(
            listOf("Pierre", "Ana"),
            viewModel.uiState.value.members
                .map { it.name },
        )
        assertTrue(
            viewModel.uiState.value.members
                .first()
                .isMe,
        )
    }

    @Test
    fun `GIVEN a name and a draft not added yet WHEN reading the state THEN can create`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
        viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("Ana"))

        // When
        val state = viewModel.uiState.value

        // Then
        assertTrue(state.canCreate)
        assertTrue(state.canAddMember)
    }

    @Test
    fun `GIVEN a filled group WHEN creating THEN creates one square with the trimmed name and members in order`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                profile = pierre.copy(avatarColor = AvatarColor.BLUE),
                region = "BR",
            )
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("  Viagem Floripa  "))
            viewModel.onEvent(CreateGroupUiEvent.OnColorClicked)
            viewModel.onEvent(CreateGroupUiEvent.OnTypeSelected(GroupType.HOME))
            viewModel.onEvent(CreateGroupUiEvent.OnCurrencySelected(GroupCurrency.EUR))
            addMember("Ana")
            addMember("Bia")

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // Then
            val group = groups.createdGroups.single()
            assertEquals("Viagem Floripa", group.name)
            assertEquals(GroupType.HOME, group.type)
            assertEquals(AvatarColor.GREEN, group.color)
            assertEquals(GroupShape.SQUARE, group.shape)
            assertNull(group.photo)
            assertEquals(GroupCurrency.EUR, group.currency)
            assertEquals(
                listOf(
                    NewGroupMember(
                        name = "Pierre",
                        avatarColor = AvatarColor.BLUE,
                        isMe = true,
                        userId = null,
                    ),
                    NewGroupMember(
                        name = "Ana",
                        avatarColor = AvatarColor.PEACH,
                        isMe = false,
                        userId = null,
                    ),
                    NewGroupMember(
                        name = "Bia",
                        avatarColor = AvatarColor.GREEN,
                        isMe = false,
                        userId = null,
                    ),
                ),
                group.members.map {
                    NewGroupMember(
                        name = it.name,
                        avatarColor = it.avatarColor,
                        isMe = it.isMe,
                        userId = it.userId,
                    )
                },
            )
        }

    @Test
    fun `GIVEN a draft typed and not added WHEN creating THEN the draft goes in as the last member`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(profile = pierre.copy(avatarColor = AvatarColor.BLUE))
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            addMember("Ana")
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("  Bia  "))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // Then
            val members = groups.createdGroups.single().members
            assertEquals(listOf("Pierre", "Ana", "Bia"), members.map { it.name })
            assertEquals(AvatarColor.GREEN, members.last().avatarColor)
            assertFalse(members.last().isMe)
        }

    @Test
    fun `GIVEN a filled group WHEN tapping create twice THEN creates a single group`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

        // Then
        assertEquals(1, groups.createdGroups.size)
        assertTrue(viewModel.uiState.value.isCreating)
        assertFalse(viewModel.uiState.value.canCreate)
    }

    @Test
    fun `GIVEN a filled group WHEN creating THEN opens its invite in place of the form`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

        // Then
        val groupId = groups.createdGroups.single().id
        assertEquals(listOf(Route.Groups, Route.Invite(groupId, isNewGroup = true)), navigator.backStack.value)
    }

    @Test
    fun `GIVEN the device fails to save the group WHEN creating THEN stays on the screen and can try again`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            groups.createError = IllegalStateException("disk full")
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // Then
            assertFalse(viewModel.uiState.value.isCreating)
            assertTrue(viewModel.uiState.value.canCreate)
            assertTrue(viewModel.uiState.value.showsCreateError)
            assertEquals(listOf(Route.Groups, Route.CreateGroup), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a failed save WHEN creating again THEN hides the error while it saves`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        groups.createError = IllegalStateException("disk full")
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)
        groups.createError = null

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

        // Then
        assertFalse(viewModel.uiState.value.showsCreateError)
        assertEquals(1, groups.createdGroups.size)
    }

    @Test
    fun `GIVEN a save in flight WHEN closing THEN stays on the screen`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        groups.createGate = CompletableDeferred()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnCloseClicked)

        // Then
        assertTrue(viewModel.uiState.value.isCreating)
        assertEquals(listOf(Route.Groups, Route.CreateGroup), navigator.backStack.value)
    }

    @Test
    fun `GIVEN the screen closed by a native back WHEN creating THEN creates the group and keeps the back stack`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            navigator.navigateBack()
            navigator.confirmDiscard()
            navigator.navigate(Route.Profile)

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // Then
            assertEquals(1, groups.createdGroups.size)
            assertEquals(listOf(Route.Groups, Route.Profile), navigator.backStack.value)
        }

    @Test
    fun `GIVEN no group name WHEN creating THEN creates nothing and stays on the screen`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("   "))

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

        // Then
        assertTrue(groups.createdGroups.isEmpty())
        assertFalse(viewModel.uiState.value.isCreating)
        assertEquals(listOf(Route.Groups, Route.CreateGroup), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a draft repeating Ana WHEN creating THEN creates the group with both`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
        addMember("Ana")
        viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("ANA"))

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

        // Then
        assertEquals(
            listOf("Pierre", "Ana", "ANA"),
            groups.createdGroups
                .single()
                .members
                .map { it.name },
        )
    }

    @Test
    fun `GIVEN no profile read yet WHEN creating a named group THEN creates nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(profile = null)
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

        // Then
        assertTrue(groups.createdGroups.isEmpty())
        assertFalse(viewModel.uiState.value.canCreate)
    }

    @Test
    fun `GIVEN the screen on top WHEN closing THEN returns to the groups`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val close = CreateGroupUiEvent.OnCloseClicked

        // When
        viewModel.onEvent(close)

        // Then
        assertEquals(listOf(Route.Groups), navigator.backStack.value)
        assertTrue(groups.createdGroups.isEmpty())
    }

    @Test
    fun `GIVEN the screen already closed by a native back WHEN closing THEN leaves the back stack as it is`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.navigateBack()
            navigator.navigate(Route.Profile)

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCloseClicked)

            // Then
            assertEquals(listOf(Route.Groups, Route.Profile), navigator.backStack.value)
        }

    @Test
    fun `GIVEN no photo WHEN picking a photo THEN opens Ajustar foto with the photo as picked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

            // Then
            val state = viewModel.uiState.value
            val editor = assertNotNull(state.photoCrop)
            assertContentEquals(firstPhoto, editor.photo.jpeg)
            assertEquals(PhotoCrop.of(1200, 900), editor.crop)
            assertFalse(state.isPreparingPhoto)
            assertFalse(state.showsPhotoError)
            assertNull(state.photo)
            assertFalse(state.hasPhoto)
        }

    @Test
    fun `GIVEN a picked photo still loading WHEN reading the state THEN shows it preparing and can not create`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(isLoadHeld = true)
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isPreparingPhoto)
            assertNull(state.photoCrop)
            assertFalse(state.canCreate)
            assertFalse(state.canChangeColor)
        }

    @Test
    fun `GIVEN a named group with Ajustar foto open WHEN reading the state THEN can not create`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

            // When
            val state = viewModel.uiState.value

            // Then
            assertNotNull(state.photoCrop)
            assertFalse(state.canCreate)
        }

    @Test
    fun `GIVEN Ajustar foto open WHEN dragging the photo THEN moves the crop`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

        // When
        viewModel.onEvent(
            CreateGroupUiEvent.OnPhotoCrop(
                PhotoCropEvent.OnDragged(
                    dx = 0.1f,
                    dy = 0f,
                ),
            ),
        )

        // Then
        assertEquals(
            PhotoCrop.of(1200, 900).toDragged(0.1f, 0f),
            viewModel.uiState.value.photoCrop
                ?.crop,
        )
    }

    @Test
    fun `GIVEN Ajustar foto open WHEN pinching the photo THEN zooms the crop by the pinch`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

        // When
        viewModel.onEvent(
            CreateGroupUiEvent.OnPhotoCrop(
                PhotoCropEvent.OnPinched(
                    zoomChange = 1.5f,
                    focusX = 0f,
                    focusY = 0f,
                ),
            ),
        )

        // Then
        assertEquals(
            1.5f,
            viewModel.uiState.value.photoCrop
                ?.crop
                ?.zoom,
        )
    }

    @Test
    fun `GIVEN Ajustar foto open WHEN moving the zoom slider THEN zooms the crop to it`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnZoomChanged(zoom = 2f)))

        // Then
        assertEquals(
            2f,
            viewModel.uiState.value.photoCrop
                ?.crop
                ?.zoom,
        )
    }

    @Test
    fun `GIVEN Ajustar foto open WHEN turning the photo THEN the crop takes a quarter turn`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnTurnClicked))

            // Then
            assertEquals(
                1,
                viewModel.uiState.value.photoCrop
                    ?.crop
                    ?.quarterTurns,
            )
        }

    @Test
    fun `GIVEN Ajustar foto open WHEN mirroring the photo horizontally THEN the crop is mirrored`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnMirrorHorizontallyClicked))

            // Then
            assertEquals(
                PhotoCrop.of(1200, 900).toMirroredHorizontally(),
                viewModel.uiState.value.photoCrop
                    ?.crop,
            )
        }

    @Test
    fun `GIVEN Ajustar foto open WHEN mirroring the photo vertically THEN the crop is mirrored upside down`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnMirrorVerticallyClicked))

            // Then
            assertEquals(
                PhotoCrop.of(1200, 900).toMirroredVertically(),
                viewModel.uiState.value.photoCrop
                    ?.crop,
            )
        }

    @Test
    fun `GIVEN Ajustar foto open on the first photo WHEN dismissing it THEN the group has no photo`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnDismissed))

            // Then
            val state = viewModel.uiState.value
            assertNull(state.photoCrop)
            assertNull(state.photo)
            assertFalse(state.hasPhoto)
            assertFalse(state.isPreparingPhoto)
            assertTrue(state.canChangeColor)
            assertTrue(preparedCrops.isEmpty())
        }

    @Test
    fun `GIVEN a group photo and Ajustar foto open on another WHEN dismissing it THEN keeps the group photo`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            pickAndConfirm(firstPhoto)
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(secondPhoto))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnDismissed))

            // Then
            val state = viewModel.uiState.value
            assertNull(state.photoCrop)
            assertEquals(ProfilePhoto.Pending(firstPhoto), state.photo)
            assertFalse(state.isPreparingPhoto)
        }

    @Test
    fun `GIVEN a turned photo in Ajustar foto WHEN confirming THEN shows the square prepared from that crop`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnTurnClicked))
            val framed = viewModel.uiState.value.photoCrop
                ?.crop

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            val state = viewModel.uiState.value
            val expected = ProfilePhoto.Pending(firstPhoto)
            assertNull(state.photoCrop)
            assertEquals(expected, state.photo)
            assertEquals(expected.dataUri, state.photoUrl)
            assertTrue(state.hasPhoto)
            assertFalse(state.isPreparingPhoto)
            assertFalse(state.showsPhotoError)
            assertEquals(listOf(framed), preparedCrops)
        }

    @Test
    fun `GIVEN a named group WHEN a confirmed photo is being prepared THEN shows it preparing and can not create`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(isPrepareHeld = true)
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            val state = viewModel.uiState.value
            assertNull(state.photoCrop)
            assertTrue(state.isPreparingPhoto)
            assertNull(state.photo)
            assertFalse(state.canCreate)
            assertFalse(state.canChangeColor)
        }

    @Test
    fun `GIVEN a named group WHEN its photo is prepared THEN can create`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

        // Then
        assertTrue(viewModel.uiState.value.canCreate)
    }

    @Test
    fun `GIVEN a group photo WHEN the next picked photo fails to load THEN keeps the photo and shows the error`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            pickAndConfirm(firstPhoto)
            loadError = IllegalStateException("not an image")

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(secondPhoto))

            // Then
            val state = viewModel.uiState.value
            assertTrue(state.showsPhotoError)
            assertFalse(state.isPreparingPhoto)
            assertNull(state.photoCrop)
            assertEquals(ProfilePhoto.Pending(firstPhoto), state.photo)
        }

    @Test
    fun `GIVEN a group photo WHEN the next photo fails to prepare THEN keeps the photo and shows the error`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            pickAndConfirm(firstPhoto)
            prepareError = IllegalStateException("encoder failed")
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(secondPhoto))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            val state = viewModel.uiState.value
            assertTrue(state.showsPhotoError)
            assertFalse(state.isPreparingPhoto)
            assertNull(state.photoCrop)
            assertEquals(ProfilePhoto.Pending(firstPhoto), state.photo)
        }

    @Test
    fun `GIVEN a group photo WHEN the picked file is unreadable THEN keeps the photo and shows the error`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            pickAndConfirm(firstPhoto)

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoUnreadable)

            // Then
            val state = viewModel.uiState.value
            assertTrue(state.showsPhotoError)
            assertFalse(state.isPreparingPhoto)
            assertEquals(ProfilePhoto.Pending(firstPhoto), state.photo)
        }

    @Test
    fun `GIVEN a photo error WHEN picking another photo THEN hides the error`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoUnreadable)

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

        // Then
        assertFalse(viewModel.uiState.value.showsPhotoError)
        assertNotNull(viewModel.uiState.value.photoCrop)
    }

    @Test
    fun `GIVEN a first photo still loading WHEN picking a second photo THEN only the second opens in Ajustar foto`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(isLoadHeld = true)
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(secondPhoto))

            // When
            loadGate.complete(Unit)

            // Then
            val state = viewModel.uiState.value
            val editor = assertNotNull(state.photoCrop)
            assertContentEquals(secondPhoto, editor.photo.jpeg)
            assertEquals(listOf(firstPhoto, secondPhoto).map(ByteArray::toList), loadedSources.map(ByteArray::toList))
            assertFalse(state.isPreparingPhoto)
        }

    @Test
    fun `GIVEN a group photo and a photo error WHEN removing the photo THEN shows no photo and no error`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            pickAndConfirm(firstPhoto)
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoUnreadable)

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoRemoved)

            // Then
            val state = viewModel.uiState.value
            assertNull(state.photo)
            assertNull(state.photoUrl)
            assertFalse(state.hasPhoto)
            assertFalse(state.isPreparingPhoto)
            assertFalse(state.showsPhotoError)
        }

    @Test
    fun `GIVEN Ajustar foto open WHEN removing the photo THEN closes Ajustar foto`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoRemoved)

        // Then
        assertNull(viewModel.uiState.value.photoCrop)
        assertNull(viewModel.uiState.value.photo)
    }

    @Test
    fun `GIVEN a picked photo still loading WHEN removing the photo THEN the late photo never opens`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(isLoadHeld = true)
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoRemoved)

            // When
            loadGate.complete(Unit)

            // Then
            val state = viewModel.uiState.value
            assertNull(state.photoCrop)
            assertNull(state.photo)
            assertFalse(state.isPreparingPhoto)
            assertFalse(state.showsPhotoError)
        }

    @Test
    fun `GIVEN a confirmed photo still being prepared WHEN removing the photo THEN the late photo never shows`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(isPrepareHeld = true)
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoRemoved)

            // When
            prepareGate.complete(Unit)

            // Then
            val state = viewModel.uiState.value
            assertNull(state.photo)
            assertFalse(state.isPreparingPhoto)
            assertTrue(state.canChangeColor)
        }

    @Test
    fun `GIVEN a group photo WHEN tapping the avatar THEN the color stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        pickAndConfirm(firstPhoto)
        val color = viewModel.uiState.value.color

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnColorClicked)

        // Then
        assertFalse(viewModel.uiState.value.canChangeColor)
        assertEquals(color, viewModel.uiState.value.color)
    }

    @Test
    fun `GIVEN a confirmed photo still being prepared WHEN tapping the avatar THEN the color stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(isPrepareHeld = true)
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))
            val color = viewModel.uiState.value.color

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnColorClicked)

            // Then
            assertEquals(color, viewModel.uiState.value.color)
        }

    @Test
    fun `GIVEN the group photo removed WHEN tapping the avatar THEN the group turns green`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        pickAndConfirm(firstPhoto)
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoRemoved)

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnColorClicked)

        // Then
        assertTrue(viewModel.uiState.value.canChangeColor)
        assertEquals(AvatarColor.GREEN, viewModel.uiState.value.color)
    }

    @Test
    fun `GIVEN a named group with a photo WHEN creating THEN creates it with that photo`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
        pickAndConfirm(firstPhoto)

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

        // Then
        assertEquals(ProfilePhoto.Pending(firstPhoto), groups.createdGroups.single().photo)
    }

    @Test
    fun `GIVEN a group photo removed WHEN creating THEN creates it with no photo`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
        pickAndConfirm(firstPhoto)
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoRemoved)

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

        // Then
        assertNull(groups.createdGroups.single().photo)
    }

    @Test
    fun `GIVEN a save in flight WHEN picking a photo THEN opens nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        groups.createGate = CompletableDeferred()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

        // Then
        val state = viewModel.uiState.value
        assertTrue(state.isCreating)
        assertNull(state.photoCrop)
        assertFalse(state.isPreparingPhoto)
        assertTrue(loadedSources.isEmpty())
    }

    @Test
    fun `GIVEN a save in flight WHEN confirming Ajustar foto THEN prepares nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        groups.createGate = CompletableDeferred()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

        // Then
        assertTrue(preparedCrops.isEmpty())
        assertFalse(viewModel.uiState.value.isPreparingPhoto)
        assertNull(viewModel.uiState.value.photo)
    }

    @Test
    fun `GIVEN a save in flight with a photo WHEN removing the photo THEN keeps the photo that is being saved`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            pickAndConfirm(firstPhoto)
            groups.createGate = CompletableDeferred()
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoRemoved)

            // Then
            assertTrue(viewModel.uiState.value.isCreating)
            assertEquals(ProfilePhoto.Pending(firstPhoto), viewModel.uiState.value.photo)
        }

    @Test
    fun `GIVEN the screen on top WHEN closing THEN sends no event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val close = CreateGroupUiEvent.OnCloseClicked

        // When
        viewModel.onEvent(close)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the screen open WHEN typing the group name THEN sends no event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val typed = CreateGroupUiEvent.OnNameChanged("Viagem Floripa")

        // When
        viewModel.onEvent(typed)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the screen open WHEN typing a member name THEN sends no event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val typed = CreateGroupUiEvent.OnDraftChanged("Ana")

        // When
        viewModel.onEvent(typed)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the screen open WHEN the picked file is unreadable THEN sends no event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val unreadable = CreateGroupUiEvent.OnPhotoUnreadable

        // When
        viewModel.onEvent(unreadable)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN Ajustar foto open WHEN dragging the photo THEN sends no event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))
        trackedEvents.clear()
        val drag = CreateGroupUiEvent.OnPhotoCrop(
            PhotoCropEvent.OnDragged(
                dx = 0.1f,
                dy = 0f,
            ),
        )

        // When
        viewModel.onEvent(drag)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN Ajustar foto open WHEN pinching the photo THEN sends no event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))
        trackedEvents.clear()
        val pinch = CreateGroupUiEvent.OnPhotoCrop(
            PhotoCropEvent.OnPinched(
                zoomChange = 1.5f,
                focusX = 0.5f,
                focusY = 0.5f,
            ),
        )

        // When
        viewModel.onEvent(pinch)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN Ajustar foto open WHEN moving the zoom slider THEN sends no event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))
        trackedEvents.clear()
        val zoom = CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnZoomChanged(2f))

        // When
        viewModel.onEvent(zoom)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the screen open WHEN tapping the avatar THEN sends the color event from the form`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val tap = CreateGroupUiEvent.OnColorClicked

            // When
            viewModel.onEvent(tap)

            // Then
            assertEquals(listOf("group_color_clicked" to mapOf<String, Any>("source" to "create_group")), trackedEvents)
        }

    @Test
    fun `GIVEN a group photo WHEN tapping the avatar THEN still sends the color event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        pickAndConfirm(firstPhoto)
        trackedEvents.clear()
        val tap = CreateGroupUiEvent.OnColorClicked

        // When
        viewModel.onEvent(tap)

        // Then
        assertEquals(listOf("group_color_clicked" to mapOf<String, Any>("source" to "create_group")), trackedEvents)
    }

    @Test
    fun `GIVEN the screen open WHEN a photo is picked THEN sends the photo picked event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val picked = CreateGroupUiEvent.OnPhotoPicked(firstPhoto)

        // When
        viewModel.onEvent(picked)

        // Then
        assertEquals(listOf("photo_picked" to mapOf<String, Any>("source" to "create_group")), trackedEvents)
    }

    @Test
    fun `GIVEN Ajustar foto open WHEN confirming THEN sends the crop confirmed event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))
        trackedEvents.clear()
        val confirm = CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked)

        // When
        viewModel.onEvent(confirm)

        // Then
        assertEquals(listOf("photo_crop_confirmed" to mapOf<String, Any>("source" to "create_group")), trackedEvents)
    }

    @Test
    fun `GIVEN a group photo WHEN removing it THEN sends the photo removed event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        pickAndConfirm(firstPhoto)
        trackedEvents.clear()
        val remove = CreateGroupUiEvent.OnPhotoRemoved

        // When
        viewModel.onEvent(remove)

        // Then
        assertEquals(listOf("photo_removed" to mapOf<String, Any>("source" to "create_group")), trackedEvents)
    }

    @Test
    fun `GIVEN a trip WHEN picking home THEN sends the type event with home`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val pick = CreateGroupUiEvent.OnTypeSelected(GroupType.HOME)

        // When
        viewModel.onEvent(pick)

        // Then
        assertEquals(
            listOf("group_type_selected" to mapOf<String, Any>("type" to GroupType.HOME, "source" to "create_group")),
            trackedEvents,
        )
    }

    @Test
    fun `GIVEN reais WHEN picking euros THEN sends the currency event with euros`() = runTest(testDispatcher) {
        // Given
        prepareScenario(region = "BR")
        val pick = CreateGroupUiEvent.OnCurrencySelected(GroupCurrency.EUR)

        // When
        viewModel.onEvent(pick)

        // Then
        assertEquals(
            listOf(
                "group_currency_selected" to mapOf<String, Any>(
                    "currency" to GroupCurrency.EUR,
                    "source" to "create_group",
                ),
            ),
            trackedEvents,
        )
    }

    @Test
    fun `GIVEN a member name typed WHEN adding it THEN sends the add member event with no params`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("Ana"))
            val add = CreateGroupUiEvent.OnAddMemberClicked

            // When
            viewModel.onEvent(add)

            // Then
            assertEquals(listOf("create_group_add_member_clicked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN a blank draft WHEN adding it THEN still sends the add member event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val add = CreateGroupUiEvent.OnAddMemberClicked

        // When
        viewModel.onEvent(add)

        // Then
        assertEquals(listOf("create_group_add_member_clicked" to emptyMap<String, Any>()), trackedEvents)
    }

    @Test
    fun `GIVEN Ana in the group WHEN removing Ana THEN sends the remove member event without the id`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            addMember("Ana")
            trackedEvents.clear()
            val remove = CreateGroupUiEvent.OnRemoveMemberClicked(memberIdOf("Ana"))

            // When
            viewModel.onEvent(remove)

            // Then
            assertEquals(listOf("create_group_remove_member_clicked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN no group name WHEN creating THEN sends only the create tap`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val create = CreateGroupUiEvent.OnCreateClicked

        // When
        viewModel.onEvent(create)

        // Then
        assertEquals(listOf("create_group_create_clicked" to emptyMap<String, Any>()), trackedEvents)
    }

    @Test
    fun `GIVEN a filled group WHEN creating THEN sends the tap and then the group created with its kind`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(region = "BR")
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            viewModel.onEvent(CreateGroupUiEvent.OnTypeSelected(GroupType.HOME))
            viewModel.onEvent(CreateGroupUiEvent.OnCurrencySelected(GroupCurrency.EUR))
            addMember("Ana")
            trackedEvents.clear()
            val create = CreateGroupUiEvent.OnCreateClicked

            // When
            viewModel.onEvent(create)

            // Then
            assertEquals(
                listOf(
                    "create_group_create_clicked" to emptyMap(),
                    "group_created" to mapOf<String, Any>(
                        "type" to GroupType.HOME,
                        "currency" to GroupCurrency.EUR,
                        "members" to 2,
                        "has_photo" to false,
                        "reminder" to "weekly",
                    ),
                ),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN only the creator WHEN creating THEN the group created counts one member`() = runTest(testDispatcher) {
        // Given
        prepareScenario(region = "BR")
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
        val create = CreateGroupUiEvent.OnCreateClicked

        // When
        viewModel.onEvent(create)

        // Then
        assertEquals(
            "group_created" to mapOf<String, Any>(
                "type" to GroupType.EVENT,
                "currency" to GroupCurrency.BRL,
                "members" to 1,
                "has_photo" to false,
                "reminder" to "weekly",
            ),
            trackedEvents.last(),
        )
    }

    @Test
    fun `GIVEN a draft typed and not added WHEN creating THEN the group created counts the draft as a member`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            addMember("Ana")
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("  Bia  "))
            val create = CreateGroupUiEvent.OnCreateClicked

            // When
            viewModel.onEvent(create)

            // Then
            val (name, params) = trackedEvents.last()
            assertEquals("group_created", name)
            assertEquals(3, params["members"])
        }

    @Test
    fun `GIVEN a group photo WHEN creating THEN the group created says it has a photo`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
        pickAndConfirm(firstPhoto)
        val create = CreateGroupUiEvent.OnCreateClicked

        // When
        viewModel.onEvent(create)

        // Then
        val (name, params) = trackedEvents.last()
        assertEquals("group_created", name)
        assertEquals(true, params["has_photo"])
    }

    @Test
    fun `GIVEN a filled group WHEN creating THEN sends the group created before the invite opens`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            backStacksWhenTracked.clear()
            val create = CreateGroupUiEvent.OnCreateClicked

            // When
            viewModel.onEvent(create)

            // Then
            assertEquals(listOf(Route.Groups, Route.CreateGroup), backStacksWhenTracked.last())
            assertEquals(
                Route.Invite(groups.createdGroups.single().id, isNewGroup = true),
                navigator.backStack.value.last(),
            )
        }

    @Test
    fun `GIVEN a group with names WHEN creating THEN no event carries a group or member name`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            addMember("Ana")
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("Bia"))
            trackedEvents.clear()
            val create = CreateGroupUiEvent.OnCreateClicked

            // When
            viewModel.onEvent(create)

            // Then
            val values = trackedEvents.flatMap { it.second.values }.map { it.toString() }
            assertTrue(values.none { it.contains("Viagem") || it == "Pierre" || it == "Ana" || it == "Bia" })
        }

    @Test
    fun `GIVEN the device fails to save the group WHEN creating THEN sends only the create tap`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            groups.createError = IllegalStateException("disk full")
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            val create = CreateGroupUiEvent.OnCreateClicked

            // When
            viewModel.onEvent(create)

            // Then
            assertEquals(listOf("create_group_create_clicked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN a save in flight WHEN tapping create again THEN sends a second tap and no group created yet`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            groups.createGate = CompletableDeferred()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)
            val create = CreateGroupUiEvent.OnCreateClicked

            // When
            viewModel.onEvent(create)

            // Then
            assertEquals(
                listOf(
                    "create_group_create_clicked" to emptyMap<String, Any>(),
                    "create_group_create_clicked" to emptyMap(),
                ),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN a form as it opens WHEN reading the state THEN it holds no unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        val state = viewModel.uiState.value

        // Then
        assertFalse(state.hasUnsavedInput)
        assertEquals(state.color, state.openedColor)
        assertEquals(GroupCurrency.BRL, state.openedCurrency)
    }

    @Test
    fun `GIVEN a creator in green WHEN the screen opens THEN the color it opened with is not unsaved input`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(profile = pierre.copy(avatarColor = AvatarColor.GREEN))

            // When
            val state = viewModel.uiState.value

            // Then
            assertFalse(state.hasUnsavedInput)
        }

    @Test
    fun `GIVEN a device in the United States WHEN the screen opens THEN the opened currency is clean`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(region = "US")

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(GroupCurrency.USD, state.openedCurrency)
            assertFalse(state.hasUnsavedInput)
        }

    @Test
    fun `GIVEN the screen open WHEN typing a name THEN it holds unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem"))

        // Then
        assertTrue(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN a name with only spaces WHEN typing it THEN it holds no unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("   "))

        // Then
        assertFalse(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN a typed name WHEN clearing it THEN it holds no unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem"))
        // When
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged(""))

        // Then
        assertFalse(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN the screen open WHEN typing a draft name THEN it holds unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("Ana"))

        // Then
        assertTrue(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN the screen open WHEN typing a blank draft THEN it holds no unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("  "))

        // Then
        assertFalse(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN the screen open WHEN adding a member THEN it holds unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("Ana"))
        // When
        viewModel.onEvent(CreateGroupUiEvent.OnAddMemberClicked)

        // Then
        assertTrue(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN Ana added WHEN removing Ana THEN it holds no unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        addMember("Ana")
        // When
        viewModel.onEvent(CreateGroupUiEvent.OnRemoveMemberClicked(memberIdOf("Ana")))

        // Then
        assertFalse(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN the screen open WHEN picking home THEN it holds unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnTypeSelected(GroupType.HOME))

        // Then
        assertTrue(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN home picked WHEN picking the default type again THEN it holds no unsaved input`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnTypeSelected(GroupType.HOME))
            // When
            viewModel.onEvent(CreateGroupUiEvent.OnTypeSelected(GroupType.default))

            // Then
            assertFalse(viewModel.uiState.value.hasUnsavedInput)
        }

    @Test
    fun `GIVEN the screen open WHEN tapping the avatar THEN it holds unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnColorClicked)

        // Then
        assertTrue(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN the screen open WHEN cycling the colors back THEN it holds no unsaved input`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            repeat(AvatarColor.entries.size) { viewModel.onEvent(CreateGroupUiEvent.OnColorClicked) }

            // Then
            assertFalse(viewModel.uiState.value.hasUnsavedInput)
        }

    @Test
    fun `GIVEN reais WHEN picking euros THEN it holds unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnCurrencySelected(GroupCurrency.EUR))

        // Then
        assertTrue(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN euros picked on a device in Brazil WHEN picking reais again THEN it holds no unsaved input`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnCurrencySelected(GroupCurrency.EUR))
            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCurrencySelected(GroupCurrency.BRL))

            // Then
            assertFalse(viewModel.uiState.value.hasUnsavedInput)
        }

    @Test
    fun `GIVEN the screen open WHEN picking a photo THEN it holds unsaved input while Ajustar foto is open`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

            // Then
            assertTrue(viewModel.uiState.value.hasUnsavedInput)
        }

    @Test
    fun `GIVEN Ajustar foto open on a photo WHEN dismissing it THEN it holds no unsaved input`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))
            // When
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnDismissed))

            // Then
            assertFalse(viewModel.uiState.value.hasUnsavedInput)
        }

    @Test
    fun `GIVEN a photo confirmed WHEN reading the state THEN it holds unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        pickAndConfirm(firstPhoto)
        // When
        val state = viewModel.uiState.value

        // Then
        assertNotNull(state.photo)
        assertTrue(state.hasUnsavedInput)
    }

    @Test
    fun `GIVEN a photo confirmed WHEN removing it THEN it holds no unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        pickAndConfirm(firstPhoto)
        // When
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoRemoved)

        // Then
        assertFalse(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN a picked photo still loading WHEN reading the state THEN it holds unsaved input`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(isLoadHeld = true)
            viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(firstPhoto))

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isPreparingPhoto)
            assertTrue(state.hasUnsavedInput)
        }

    @Test
    fun `GIVEN a named group WHEN closing it THEN asks to discard and stays open`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem"))
        // When
        viewModel.onEvent(CreateGroupUiEvent.OnCloseClicked)

        // Then
        assertTrue(navigator.pendingDiscard.value)
        assertEquals(listOf(Route.Groups, Route.CreateGroup), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a closing held for the answer WHEN discarding THEN closes the form`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem"))
        viewModel.onEvent(CreateGroupUiEvent.OnCloseClicked)
        // When
        navigator.confirmDiscard()

        // Then
        assertFalse(navigator.pendingDiscard.value)
        assertEquals(listOf(Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a closing held for the answer WHEN keeping the form THEN keeps it open with its input`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem"))
            viewModel.onEvent(CreateGroupUiEvent.OnCloseClicked)
            // When
            navigator.cancelDiscard()

            // Then
            assertFalse(navigator.pendingDiscard.value)
            assertEquals(listOf(Route.Groups, Route.CreateGroup), navigator.backStack.value)
            assertEquals("Viagem", viewModel.uiState.value.name)
            assertTrue(viewModel.uiState.value.hasUnsavedInput)
        }

    @Test
    fun `GIVEN an untouched form WHEN closing it THEN closes at once without asking`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnCloseClicked)

        // Then
        assertFalse(navigator.pendingDiscard.value)
        assertEquals(listOf(Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a typed name cleared again WHEN closing it THEN closes at once without asking`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem"))
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged(""))
            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCloseClicked)

            // Then
            assertFalse(navigator.pendingDiscard.value)
            assertEquals(listOf(Route.Groups), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a named group WHEN the form being marked unsaved THEN the back stack knows it has unsaved input`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem"))
            // When
            val hasUnsaved = navigator.hasUnsavedInput.value

            // Then
            assertTrue(hasUnsaved)
        }

    @Test
    fun `GIVEN a named group WHEN creating it THEN replaces the form with the invite without asking`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // Then
            val groupId = groups.createdGroups.single().id
            assertFalse(navigator.pendingDiscard.value)
            assertFalse(navigator.hasUnsavedInput.value)
            assertEquals(listOf(Route.Groups, Route.Invite(groupId, isNewGroup = true)), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a failed save WHEN creating it THEN stays open and asks before closing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
        groups.createError = IllegalStateException("disk full")
        // When
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)
        viewModel.onEvent(CreateGroupUiEvent.OnCloseClicked)

        // Then
        assertTrue(viewModel.uiState.value.hasUnsavedInput)
        assertTrue(navigator.pendingDiscard.value)
        assertEquals(listOf(Route.Groups, Route.CreateGroup), navigator.backStack.value)
    }

    @Test
    fun `GIVEN Ana Paula in Contacts WHEN typing ana THEN suggests her`() = runTest(testDispatcher) {
        // Given
        prepareScenario(contacts = listOf(anaPaula, diego))
        val draft = CreateGroupUiEvent.OnDraftChanged("ana")

        // When
        viewModel.onEvent(draft)

        // Then
        assertEquals(
            listOf("user:u-ana"),
            viewModel.uiState.value.suggestions
                .map { it.key },
        )
    }

    @Test
    fun `GIVEN suggestions shown WHEN the draft is cleared THEN suggests nobody`() = runTest(testDispatcher) {
        // Given
        prepareScenario(contacts = listOf(anaPaula))
        viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("ana"))
        val cleared = CreateGroupUiEvent.OnDraftChanged("")

        // When
        viewModel.onEvent(cleared)

        // Then
        assertTrue(
            viewModel.uiState.value.suggestions
                .isEmpty(),
        )
    }

    @Test
    fun `GIVEN ana typed and nobody matching WHEN a sync brings Ana Paula to Contacts THEN suggests her`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(contacts = listOf(diego))
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("ana"))

            // When
            contactBook.value = contactBookOf(diego, anaPaula)

            // Then
            assertEquals(
                listOf("Ana Paula"),
                viewModel.uiState.value.suggestions
                    .map { it.name },
            )
        }

    @Test
    fun `GIVEN Ana Paula picked WHEN typing ana again THEN suggests only the other Ana`() = runTest(testDispatcher) {
        // Given
        prepareScenario(contacts = listOf(anaBia, anaPaula))
        pickSuggestion(
            draft = "ana",
            key = anaPaula.key,
        )
        val draft = CreateGroupUiEvent.OnDraftChanged("ana")

        // When
        viewModel.onEvent(draft)

        // Then
        assertEquals(
            listOf("Ana Bia"),
            viewModel.uiState.value.suggestions
                .map { it.name },
        )
    }

    @Test
    fun `GIVEN Ana Paula picked and ana typed again WHEN removing Ana Paula THEN suggests her again`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(contacts = listOf(anaPaula))
            pickSuggestion(
                draft = "ana",
                key = anaPaula.key,
            )
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("ana"))
            val remove = CreateGroupUiEvent.OnRemoveMemberClicked(memberIdOf("Ana Paula"))

            // When
            viewModel.onEvent(remove)

            // Then
            assertEquals(
                listOf("Ana Paula"),
                viewModel.uiState.value.suggestions
                    .map { it.name },
            )
        }

    @Test
    fun `GIVEN diego typed and added as a guest WHEN typing die THEN does not suggest the guest Diego`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(contacts = listOf(diego))
            addMember("diego")
            val draft = CreateGroupUiEvent.OnDraftChanged("die")

            // When
            viewModel.onEvent(draft)

            // Then
            assertTrue(
                viewModel.uiState.value.suggestions
                    .isEmpty(),
            )
        }

    @Test
    fun `GIVEN Diego typed as a guest and die typed again WHEN removing that guest THEN suggests Diego again`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(contacts = listOf(diego))
            addMember("Diego")
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("die"))
            val remove = CreateGroupUiEvent.OnRemoveMemberClicked(memberIdOf("Diego"))

            // When
            viewModel.onEvent(remove)

            // Then
            assertEquals(
                listOf("Diego"),
                viewModel.uiState.value.suggestions
                    .map { it.name },
            )
        }

    @Test
    fun `GIVEN ana typed WHEN tapping Ana Paula THEN adds her as the same person with her account and photo`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(contacts = listOf(anaPaula))
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("ana"))
            val tap = CreateGroupUiEvent.OnSuggestionClicked(anaPaula.key)

            // When
            viewModel.onEvent(tap)

            // Then
            val members = viewModel.uiState.value.members
            assertEquals(2, members.size)
            val ana = members.last()
            assertEquals("Ana Paula", ana.name)
            assertEquals("AP", ana.initials)
            assertEquals("https://cdn.example/ana.jpg", ana.photoUrl)
            assertEquals("u-ana", ana.userId)
            assertEquals("user:u-ana", ana.personKey)
            assertFalse(ana.isMe)
        }

    @Test
    fun `GIVEN ana typed WHEN tapping Ana Paula THEN clears the draft and the suggestions`() = runTest(testDispatcher) {
        // Given
        prepareScenario(contacts = listOf(anaPaula, anaBia))
        viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("ana"))
        val tap = CreateGroupUiEvent.OnSuggestionClicked(anaPaula.key)

        // When
        viewModel.onEvent(tap)

        // Then
        assertEquals("", viewModel.uiState.value.draft)
        assertTrue(
            viewModel.uiState.value.suggestions
                .isEmpty(),
        )
    }

    @Test
    fun `GIVEN die typed WHEN tapping the guest Diego THEN adds him as a guest with his key`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(contacts = listOf(diego))
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("die"))
            val tap = CreateGroupUiEvent.OnSuggestionClicked(diego.key)

            // When
            viewModel.onEvent(tap)

            // Then
            val added = viewModel.uiState.value.members
                .last()
            assertEquals("Diego", added.name)
            assertNull(added.userId)
            assertNull(added.photoUrl)
            assertEquals("name:diego", added.personKey)
        }

    @Test
    fun `GIVEN a contact in a color nobody has WHEN tapping her THEN she keeps her own color`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                profile = pierre.copy(avatarColor = AvatarColor.BLUE),
                contacts = listOf(anaPaula),
            )
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("ana"))
            val tap = CreateGroupUiEvent.OnSuggestionClicked(anaPaula.key)

            // When
            viewModel.onEvent(tap)

            // Then
            assertEquals(
                AvatarColor.GREEN,
                viewModel.uiState.value.members
                    .last()
                    .avatarColor,
            )
        }

    @Test
    fun `GIVEN a contact in the creator color WHEN tapping her THEN she takes the least used color`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                profile = pierre.copy(avatarColor = AvatarColor.GREEN),
                contacts = listOf(anaPaula),
            )
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("ana"))
            val tap = CreateGroupUiEvent.OnSuggestionClicked(anaPaula.key)

            // When
            viewModel.onEvent(tap)

            // Then
            assertEquals(
                AvatarColor.BLUE,
                viewModel.uiState.value.members
                    .last()
                    .avatarColor,
            )
        }

    @Test
    fun `GIVEN ana typed WHEN tapping a key Contacts does not list THEN adds nobody`() = runTest(testDispatcher) {
        // Given
        prepareScenario(contacts = listOf(anaPaula))
        viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("ana"))
        val tap = CreateGroupUiEvent.OnSuggestionClicked("user:u-nobody")

        // When
        viewModel.onEvent(tap)

        // Then
        assertEquals(
            listOf("Pierre"),
            viewModel.uiState.value.members
                .map { it.name },
        )
        assertEquals("ana", viewModel.uiState.value.draft)
    }

    @Test
    fun `GIVEN Ana Paula already picked WHEN tapping her again THEN adds her only once`() = runTest(testDispatcher) {
        // Given
        prepareScenario(contacts = listOf(anaPaula))
        pickSuggestion(
            draft = "ana",
            key = anaPaula.key,
        )
        val tap = CreateGroupUiEvent.OnSuggestionClicked(anaPaula.key)

        // When
        viewModel.onEvent(tap)

        // Then
        assertEquals(
            listOf("Pierre", "Ana Paula"),
            viewModel.uiState.value.members
                .map { it.name },
        )
    }

    @Test
    fun `GIVEN a save in flight WHEN tapping Ana Paula THEN adds nobody`() = runTest(testDispatcher) {
        // Given
        prepareScenario(contacts = listOf(anaPaula))
        groups.createGate = CompletableDeferred()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)
        val tap = CreateGroupUiEvent.OnSuggestionClicked(anaPaula.key)

        // When
        viewModel.onEvent(tap)

        // Then
        assertEquals(
            listOf("Pierre"),
            viewModel.uiState.value.members
                .map { it.name },
        )
    }

    @Test
    fun `GIVEN no profile read yet WHEN typing ana THEN suggests nobody`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            profile = null,
            contacts = listOf(anaPaula),
        )

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("ana"))

        // Then
        assertTrue(
            viewModel.uiState.value.suggestions
                .isEmpty(),
        )
    }

    @Test
    fun `GIVEN ana typed before the profile WHEN the profile is read THEN suggests Ana Paula`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                profile = null,
                contacts = listOf(anaPaula),
            )
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("ana"))

            // When
            profiles.profile.value = pierre

            // Then
            assertEquals(
                listOf(anaPaula.key),
                viewModel.uiState.value.suggestions
                    .map { it.key },
            )
        }

    @Test
    fun `GIVEN no profile read yet WHEN tapping Ana Paula THEN adds nobody`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            profile = null,
            contacts = listOf(anaPaula),
        )
        viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("ana"))
        val tap = CreateGroupUiEvent.OnSuggestionClicked(anaPaula.key)

        // When
        viewModel.onEvent(tap)

        // Then
        assertTrue(
            viewModel.uiState.value.members
                .isEmpty(),
        )
    }

    @Test
    fun `GIVEN Ana Paula in Contacts WHEN typing her full name and adding it THEN adds a guest of that name`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(contacts = listOf(anaPaula))
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("Ana Paula"))
            val add = CreateGroupUiEvent.OnAddMemberClicked

            // When
            viewModel.onEvent(add)

            // Then
            val added = viewModel.uiState.value.members
                .last()
            assertEquals("Ana Paula", added.name)
            assertNull(added.userId)
            assertNull(added.photoUrl)
        }

    @Test
    fun `GIVEN Ana Paula picked and guests typed WHEN creating THEN only Ana Paula goes in as her account`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(contacts = listOf(anaPaula))
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            pickSuggestion(
                draft = "ana",
                key = anaPaula.key,
            )
            addMember("Bia")
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("Ana Paula"))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // Then
            val members = groups.createdGroups.single().members
            assertEquals(
                listOf("Pierre" to null, "Ana Paula" to "u-ana", "Bia" to null, "Ana Paula" to null),
                members.map { it.name to it.userId },
            )
            assertTrue(members.single { it.userId == "u-ana" }.hasJoined)
        }

    @Test
    fun `GIVEN ana typed WHEN tapping Ana Paula THEN sends the suggestion event with no params`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(contacts = listOf(anaPaula))
            viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged("ana"))
            val tap = CreateGroupUiEvent.OnSuggestionClicked(anaPaula.key)

            // When
            viewModel.onEvent(tap)

            // Then
            assertEquals(
                listOf("create_group_contact_suggestion_clicked" to emptyMap<String, Any>()),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN a form as it opens WHEN reading the state THEN the reminder is Monday weekly with the calendar off`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(GroupReminder.Default, state.reminder)
            assertEquals(ReminderKind.WEEKLY, state.reminder.kind)
            assertEquals(1, state.reminder.day)
            assertEquals(600, state.reminder.minute)
            assertTrue(state.reminder.isEnabled)
            assertFalse(state.addsReminderToCalendar)
            assertTrue(state.canAddReminderToCalendar)
        }

    @Test
    fun `GIVEN the reminder on WHEN turning it off THEN the reminder is off with the rest of its schedule kept`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val off = CreateGroupUiEvent.OnReminderEnabledChanged(isEnabled = false)

            // When
            viewModel.onEvent(off)

            // Then
            assertEquals(GroupReminder.Default.copy(isEnabled = false), viewModel.uiState.value.reminder)
            assertFalse(viewModel.uiState.value.canAddReminderToCalendar)
        }

    @Test
    fun `GIVEN add to calendar on WHEN turning the reminder off THEN add to calendar turns off too`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = true))
            val off = CreateGroupUiEvent.OnReminderEnabledChanged(isEnabled = false)

            // When
            viewModel.onEvent(off)

            // Then
            assertFalse(viewModel.uiState.value.addsReminderToCalendar)
        }

    @Test
    fun `GIVEN the reminder turned off with add to calendar WHEN turning it back on THEN add to calendar stays off`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = true))
            viewModel.onEvent(CreateGroupUiEvent.OnReminderEnabledChanged(isEnabled = false))
            val on = CreateGroupUiEvent.OnReminderEnabledChanged(isEnabled = true)

            // When
            viewModel.onEvent(on)

            // Then
            assertTrue(viewModel.uiState.value.reminder.isEnabled)
            assertFalse(viewModel.uiState.value.addsReminderToCalendar)
        }

    @Test
    fun `GIVEN a weekly reminder on Friday WHEN picking monthly THEN the reminder is monthly on the first`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnReminderDaySelected(day = 5))
            val monthly = CreateGroupUiEvent.OnReminderKindSelected(ReminderKind.MONTHLY)

            // When
            viewModel.onEvent(monthly)

            // Then
            assertEquals(ReminderKind.MONTHLY, viewModel.uiState.value.reminder.kind)
            assertEquals(1, viewModel.uiState.value.reminder.day)
        }

    @Test
    fun `GIVEN a weekly reminder on Friday WHEN picking weekly again THEN the day stays Friday`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnReminderDaySelected(day = 5))
            val weekly = CreateGroupUiEvent.OnReminderKindSelected(ReminderKind.WEEKLY)

            // When
            viewModel.onEvent(weekly)

            // Then
            assertEquals(ReminderKind.WEEKLY, viewModel.uiState.value.reminder.kind)
            assertEquals(5, viewModel.uiState.value.reminder.day)
        }

    @Test
    fun `GIVEN a monthly reminder on the 20th WHEN picking weekly THEN the reminder is weekly on Monday`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnReminderKindSelected(ReminderKind.MONTHLY))
            viewModel.onEvent(CreateGroupUiEvent.OnReminderDaySelected(day = 20))
            val weekly = CreateGroupUiEvent.OnReminderKindSelected(ReminderKind.WEEKLY)

            // When
            viewModel.onEvent(weekly)

            // Then
            assertEquals(ReminderKind.WEEKLY, viewModel.uiState.value.reminder.kind)
            assertEquals(1, viewModel.uiState.value.reminder.day)
        }

    @Test
    fun `GIVEN a weekly reminder WHEN picking Sunday THEN the reminder is on day 7`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val sunday = CreateGroupUiEvent.OnReminderDaySelected(day = 7)

        // When
        viewModel.onEvent(sunday)

        // Then
        assertEquals(7, viewModel.uiState.value.reminder.day)
    }

    @Test
    fun `GIVEN a weekly reminder WHEN picking a day past Sunday THEN the day is clamped to 7`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val pastSunday = CreateGroupUiEvent.OnReminderDaySelected(day = 15)

            // When
            viewModel.onEvent(pastSunday)

            // Then
            assertEquals(7, viewModel.uiState.value.reminder.day)
        }

    @Test
    fun `GIVEN a weekly reminder WHEN picking day 0 THEN the day is clamped to 1`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val beforeMonday = CreateGroupUiEvent.OnReminderDaySelected(day = 0)

        // When
        viewModel.onEvent(beforeMonday)

        // Then
        assertEquals(1, viewModel.uiState.value.reminder.day)
    }

    @Test
    fun `GIVEN a monthly reminder WHEN picking the 31st THEN the reminder is on day 31`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnReminderKindSelected(ReminderKind.MONTHLY))
        val lastDay = CreateGroupUiEvent.OnReminderDaySelected(day = 31)

        // When
        viewModel.onEvent(lastDay)

        // Then
        assertEquals(31, viewModel.uiState.value.reminder.day)
    }

    @Test
    fun `GIVEN a monthly reminder WHEN picking a day past the 31st THEN the day is clamped to 31`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnReminderKindSelected(ReminderKind.MONTHLY))
            val pastLastDay = CreateGroupUiEvent.OnReminderDaySelected(day = 45)

            // When
            viewModel.onEvent(pastLastDay)

            // Then
            assertEquals(31, viewModel.uiState.value.reminder.day)
        }

    @Test
    fun `GIVEN a monthly reminder WHEN picking a negative day THEN the day is clamped to 1`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnReminderKindSelected(ReminderKind.MONTHLY))
            val negative = CreateGroupUiEvent.OnReminderDaySelected(day = -3)

            // When
            viewModel.onEvent(negative)

            // Then
            assertEquals(1, viewModel.uiState.value.reminder.day)
        }

    @Test
    fun `GIVEN the reminder at 10 in the morning WHEN picking 20 30 THEN the reminder is at minute 1230`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val evening = CreateGroupUiEvent.OnReminderTimeSelected(minute = 20 * 60 + 30)

            // When
            viewModel.onEvent(evening)

            // Then
            assertEquals(1230, viewModel.uiState.value.reminder.minute)
        }

    @Test
    fun `GIVEN the reminder at 10 in the morning WHEN picking a time past 23 59 THEN the time is clamped to 23 59`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val pastMidnight = CreateGroupUiEvent.OnReminderTimeSelected(minute = 1500)

            // When
            viewModel.onEvent(pastMidnight)

            // Then
            assertEquals(1439, viewModel.uiState.value.reminder.minute)
        }

    @Test
    fun `GIVEN the reminder at 10 in the morning WHEN picking a negative time THEN the time is clamped to midnight`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val beforeMidnight = CreateGroupUiEvent.OnReminderTimeSelected(minute = -30)

            // When
            viewModel.onEvent(beforeMidnight)

            // Then
            assertEquals(0, viewModel.uiState.value.reminder.minute)
        }

    @Test
    fun `GIVEN the reminder on WHEN turning add to calendar on THEN add to calendar is on`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val on = CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = true)

        // When
        viewModel.onEvent(on)

        // Then
        assertTrue(viewModel.uiState.value.addsReminderToCalendar)
    }

    @Test
    fun `GIVEN add to calendar on WHEN turning it off THEN add to calendar is off`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = true))
        val off = CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = false)

        // When
        viewModel.onEvent(off)

        // Then
        assertFalse(viewModel.uiState.value.addsReminderToCalendar)
    }

    @Test
    fun `GIVEN the reminder off WHEN turning add to calendar on THEN add to calendar stays off`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnReminderEnabledChanged(isEnabled = false))
            val on = CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = true)

            // When
            viewModel.onEvent(on)

            // Then
            assertFalse(viewModel.uiState.value.addsReminderToCalendar)
        }

    @Test
    fun `GIVEN the screen open WHEN turning the reminder off THEN it holds unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val off = CreateGroupUiEvent.OnReminderEnabledChanged(isEnabled = false)

        // When
        viewModel.onEvent(off)

        // Then
        assertTrue(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN the screen open WHEN picking monthly THEN it holds unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val monthly = CreateGroupUiEvent.OnReminderKindSelected(ReminderKind.MONTHLY)

        // When
        viewModel.onEvent(monthly)

        // Then
        assertTrue(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN the screen open WHEN picking another day THEN it holds unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val tuesday = CreateGroupUiEvent.OnReminderDaySelected(day = 2)

        // When
        viewModel.onEvent(tuesday)

        // Then
        assertTrue(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN the screen open WHEN picking another time THEN it holds unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val evening = CreateGroupUiEvent.OnReminderTimeSelected(minute = 1200)

        // When
        viewModel.onEvent(evening)

        // Then
        assertTrue(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN another day picked WHEN picking Monday again THEN it holds no unsaved input`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnReminderDaySelected(day = 2))
            val monday = CreateGroupUiEvent.OnReminderDaySelected(day = 1)

            // When
            viewModel.onEvent(monday)

            // Then
            assertFalse(viewModel.uiState.value.hasUnsavedInput)
        }

    @Test
    fun `GIVEN the screen open WHEN turning add to calendar on THEN it holds unsaved input`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val on = CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = true)

            // When
            viewModel.onEvent(on)

            // Then
            assertTrue(viewModel.uiState.value.hasUnsavedInput)
        }

    @Test
    fun `GIVEN add to calendar on WHEN turning it off THEN it holds no unsaved input`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = true))
        val off = CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = false)

        // When
        viewModel.onEvent(off)

        // Then
        assertFalse(viewModel.uiState.value.hasUnsavedInput)
    }

    @Test
    fun `GIVEN only the reminder changed WHEN closing the form THEN asks to discard and stays open`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnReminderKindSelected(ReminderKind.MONTHLY))
            val close = CreateGroupUiEvent.OnCloseClicked

            // When
            viewModel.onEvent(close)

            // Then
            assertTrue(navigator.pendingDiscard.value)
            assertEquals(listOf(Route.Groups, Route.CreateGroup), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the default reminder WHEN creating THEN the group is saved with the Monday weekly one`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // Then
            assertEquals(GroupReminder.Default, groups.createdGroups.single().reminder)
        }

    @Test
    fun `GIVEN a monthly reminder on the 15th at 20 30 WHEN creating THEN the group is saved with that reminder`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            viewModel.onEvent(CreateGroupUiEvent.OnReminderKindSelected(ReminderKind.MONTHLY))
            viewModel.onEvent(CreateGroupUiEvent.OnReminderDaySelected(day = 15))
            viewModel.onEvent(CreateGroupUiEvent.OnReminderTimeSelected(minute = 1230))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // Then
            val expected = GroupReminder(
                isEnabled = true,
                kind = ReminderKind.MONTHLY,
                day = 15,
                minute = 1230,
            )
            assertEquals(expected, groups.createdGroups.single().reminder)
        }

    @Test
    fun `GIVEN the reminder turned off WHEN creating THEN the group is saved with the reminder off`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            viewModel.onEvent(CreateGroupUiEvent.OnReminderEnabledChanged(isEnabled = false))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // Then
            val saved = groups.createdGroups.single()
            assertFalse(saved.reminder.isEnabled)
        }

    @Test
    fun `GIVEN a monthly reminder WHEN creating THEN the group created says the reminder is monthly`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            viewModel.onEvent(CreateGroupUiEvent.OnReminderKindSelected(ReminderKind.MONTHLY))
            val create = CreateGroupUiEvent.OnCreateClicked

            // When
            viewModel.onEvent(create)

            // Then
            val (name, params) = trackedEvents.last()
            assertEquals("group_created", name)
            assertEquals("monthly", params["reminder"])
        }

    @Test
    fun `GIVEN the reminder turned off WHEN creating THEN the group created says the reminder is off`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            viewModel.onEvent(CreateGroupUiEvent.OnReminderKindSelected(ReminderKind.MONTHLY))
            viewModel.onEvent(CreateGroupUiEvent.OnReminderEnabledChanged(isEnabled = false))
            val create = CreateGroupUiEvent.OnCreateClicked

            // When
            viewModel.onEvent(create)

            // Then
            val (name, params) = trackedEvents.last()
            assertEquals("group_created", name)
            assertEquals("off", params["reminder"])
        }

    @Test
    fun `GIVEN the default weekly reminder WHEN creating THEN the group created says the reminder is weekly`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            val create = CreateGroupUiEvent.OnCreateClicked

            // When
            viewModel.onEvent(create)

            // Then
            val (name, params) = trackedEvents.last()
            assertEquals("group_created", name)
            assertEquals("weekly", params["reminder"])
        }

    @Test
    fun `GIVEN add to calendar on and the default reminder WHEN creating THEN hands the Monday event over`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            viewModel.onEvent(CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = true))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // Then
            val action = assertIs<CreateGroupUiAction.AddReminderToCalendar>(actions.single())
            assertEquals("Viagem Floripa", action.event.groupName)
            assertEquals("FREQ=WEEKLY;BYDAY=MO", action.event.rrule)
            // Monday 5 January 1970 at 10:00 UTC, the first one after the clock's 1 second past the epoch
            assertEquals(381_600_000L, action.event.startMillis)
        }

    @Test
    fun `GIVEN add to calendar on and a monthly reminder on the 15th WHEN creating THEN hands that event over`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            viewModel.onEvent(CreateGroupUiEvent.OnReminderKindSelected(ReminderKind.MONTHLY))
            viewModel.onEvent(CreateGroupUiEvent.OnReminderDaySelected(day = 15))
            viewModel.onEvent(CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = true))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // Then
            val action = assertIs<CreateGroupUiAction.AddReminderToCalendar>(actions.single())
            assertEquals("FREQ=MONTHLY;BYMONTHDAY=15", action.event.rrule)
            // 15 January 1970 at 10:00 UTC
            assertEquals(1_245_600_000L, action.event.startMillis)
        }

    @Test
    fun `GIVEN add to calendar on WHEN creating THEN the calendar is offered before the invite opens`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            viewModel.onEvent(CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = true))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // Then
            val groupId = groups.createdGroups.single().id
            assertEquals(listOf(listOf(Route.Groups, Route.CreateGroup)), backStacksWhenActed)
            assertEquals(listOf(Route.Groups, Route.Invite(groupId, isNewGroup = true)), navigator.backStack.value)
        }

    @Test
    fun `GIVEN add to calendar off WHEN creating THEN offers nothing to the calendar`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))

        // When
        viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

        // Then
        assertTrue(actions.isEmpty())
        assertEquals(1, groups.createdGroups.size)
    }

    @Test
    fun `GIVEN add to calendar on then the reminder off WHEN creating THEN offers nothing to the calendar`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            viewModel.onEvent(CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = true))
            viewModel.onEvent(CreateGroupUiEvent.OnReminderEnabledChanged(isEnabled = false))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // Then
            assertTrue(actions.isEmpty())
        }

    @Test
    fun `GIVEN add to calendar on and the device fails to save WHEN creating THEN offers nothing and the form stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            groups.createError = IllegalStateException("disk full")
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            viewModel.onEvent(CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = true))

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // Then
            assertTrue(actions.isEmpty())
            assertTrue(viewModel.uiState.value.showsCreateError)
            assertTrue(viewModel.uiState.value.addsReminderToCalendar)
            assertEquals(listOf(Route.Groups, Route.CreateGroup), navigator.backStack.value)
        }

    @Test
    fun `GIVEN add to calendar on and a save that failed WHEN creating again THEN offers the calendar once`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            groups.createError = IllegalStateException("disk full")
            viewModel.onEvent(CreateGroupUiEvent.OnNameChanged("Viagem Floripa"))
            viewModel.onEvent(CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = true))
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)
            groups.createError = null

            // When
            viewModel.onEvent(CreateGroupUiEvent.OnCreateClicked)

            // Then
            assertEquals(1, actions.size)
            assertEquals(1, groups.createdGroups.size)
        }

    @Test
    fun `GIVEN the reminder on WHEN turning it off THEN sends the reminder enabled event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val off = CreateGroupUiEvent.OnReminderEnabledChanged(isEnabled = false)

        // When
        viewModel.onEvent(off)

        // Then
        assertEquals(
            listOf(
                "group_reminder_enabled_changed" to mapOf<String, Any>(
                    "enabled" to false,
                    "source" to "create_group",
                ),
            ),
            trackedEvents,
        )
    }

    @Test
    fun `GIVEN the screen open WHEN picking monthly THEN sends the reminder kind event`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val monthly = CreateGroupUiEvent.OnReminderKindSelected(ReminderKind.MONTHLY)

        // When
        viewModel.onEvent(monthly)

        // Then
        assertEquals(
            listOf(
                "group_reminder_kind_selected" to mapOf<String, Any>(
                    "kind" to "monthly",
                    "source" to "create_group",
                ),
            ),
            trackedEvents,
        )
    }

    @Test
    fun `GIVEN the screen open WHEN picking a day THEN sends the reminder day event with no day`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val tuesday = CreateGroupUiEvent.OnReminderDaySelected(day = 2)

            // When
            viewModel.onEvent(tuesday)

            // Then
            assertEquals(
                listOf("group_reminder_day_selected" to mapOf<String, Any>("source" to "create_group")),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN the screen open WHEN picking a time THEN sends the reminder time event with no time`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val evening = CreateGroupUiEvent.OnReminderTimeSelected(minute = 1200)

            // When
            viewModel.onEvent(evening)

            // Then
            assertEquals(
                listOf("group_reminder_time_selected" to mapOf<String, Any>("source" to "create_group")),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN the screen open WHEN turning add to calendar on THEN sends the calendar toggled event`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val on = CreateGroupUiEvent.OnAddToCalendarChanged(isEnabled = true)

            // When
            viewModel.onEvent(on)

            // Then
            assertEquals(
                listOf(
                    "group_reminder_calendar_toggled" to mapOf<String, Any>(
                        "enabled" to true,
                        "source" to "create_group",
                    ),
                ),
                trackedEvents,
            )
        }

    private val anaPaula = contact(
        key = "user:u-ana",
        name = "Ana Paula",
        userId = "u-ana",
        color = AvatarColor.GREEN,
        photoUrl = "https://cdn.example/ana.jpg",
    )

    private val anaBia = contact(
        key = "user:u-bia",
        name = "Ana Bia",
        userId = "u-bia",
    )

    private val diego = contact(
        key = "name:diego",
        name = "Diego",
        color = AvatarColor.SAND,
    )

    private fun contact(
        key: String,
        name: String,
        userId: String? = null,
        color: AvatarColor = AvatarColor.BLUE,
        photoUrl: String? = null,
    ): Contact = Contact(
        key = key,
        name = name,
        color = color,
        photoUrl = photoUrl,
        userId = userId,
        groups = emptyList(),
        nets = listOf(ContactNet(GroupCurrency.BRL, 0L)),
        isHidden = false,
    )

    private fun contactBookOf(vararg contacts: Contact): ContactBookSnapshot = ContactBookSnapshot(
        contacts = contacts.toList(),
        groups = emptyList(),
        money = emptyMap(),
    )

    private fun pickSuggestion(
        draft: String,
        key: String,
    ) {
        viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged(draft))
        viewModel.onEvent(CreateGroupUiEvent.OnSuggestionClicked(key))
    }

    private val pierre = UserProfile(
        displayName = "Pierre",
        avatarColor = AvatarColor.BLUE,
        photo = null,
    )

    private val firstPhoto = byteArrayOf(1, 2, 3)

    private val secondPhoto = byteArrayOf(4, 5, 6)

    private fun pickAndConfirm(source: ByteArray) {
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoPicked(source))
        viewModel.onEvent(CreateGroupUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))
    }

    private fun addMember(name: String) {
        viewModel.onEvent(CreateGroupUiEvent.OnDraftChanged(name))
        viewModel.onEvent(CreateGroupUiEvent.OnAddMemberClicked)
    }

    private fun memberIdOf(name: String): String = viewModel.uiState.value.members
        .first { it.name == name }
        .id

    private fun TestScope.prepareScenario(
        profile: UserProfile? = pierre,
        region: String? = "BR",
        isLoadHeld: Boolean = false,
        isPrepareHeld: Boolean = false,
        contacts: List<Contact> = emptyList(),
    ) {
        contactBook.value = contactBookOf(*contacts.toTypedArray())
        loadGate = CompletableDeferred<Unit>().also { if (!isLoadHeld) it.complete(Unit) }
        prepareGate = CompletableDeferred<Unit>().also { if (!isPrepareHeld) it.complete(Unit) }
        profiles = FakeProfileRepository(profile)
        groups = FakeGroupRepository()
        navigator = BackStackNavigator(startRoute = Route.Groups).also { it.navigate(Route.CreateGroup) }
        viewModel = CreateGroupViewModel(
            trackEvent = { name, params ->
                trackedEvents += name to params
                backStacksWhenTracked += navigator.backStack.value
            },
            navigator = navigator,
            createGroup = CreateGroupUseCase(
                repository = groups,
                currentTimeMillis = { 1_000L },
                randomCode = { length -> "AbCd1234".take(length) },
            ),
            buildReminderCalendarEvent = BuildReminderCalendarEventUseCase(
                currentTimeMillis = { 1_000L },
                timeZone = { TimeZone.UTC },
            ),
            checkMemberName = CheckMemberNameUseCase(),
            observeProfile = ObserveProfileUseCase(profiles),
            observeContactBook = { contactBook },
            deviceRegion = { region },
            loadCropPhoto = { source ->
                loadedSources += source
                loadGate.await()
                loadError?.let { Result.failure(it) } ?: Result.success(
                    CropPhoto(
                        jpeg = source,
                        width = 1200,
                        height = 900,
                    ),
                )
            },
            prepareProfilePhoto = { photo, crop ->
                preparedCrops += crop
                prepareGate.await()
                prepareError?.let { Result.failure(it) } ?: Result.success(ProfilePhoto.Pending(photo.jpeg))
            },
        )
        backgroundScope.launch {
            viewModel.uiAction.collect {
                actions += it
                backStacksWhenActed += navigator.backStack.value
            }
        }
    }
}
