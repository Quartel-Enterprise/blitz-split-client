package com.quare.blitzsplit.feature.splitbill

import com.quare.blitzsplit.core.expenses.data.repository.InMemoryDeletedBillRepository
import com.quare.blitzsplit.core.expenses.domain.model.BillAttachmentAddition
import com.quare.blitzsplit.core.expenses.domain.model.ReceiptReadFailure
import com.quare.blitzsplit.core.expenses.domain.model.ReceiptScan
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.CreateExpenseUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DeleteExpenseUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.NoticeBillGoneUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveCategoryMapUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveCategoryTreeUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveExpenseUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveExpensesUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.UpdateExpenseUseCase
import com.quare.blitzsplit.core.expenses.testing.FakeCategoryRepository
import com.quare.blitzsplit.core.expenses.testing.FakeCategoryTermRepository
import com.quare.blitzsplit.core.expenses.testing.FakeExpenseRepository
import com.quare.blitzsplit.core.expenses.testing.createFakeCustomColorUseCases
import com.quare.blitzsplit.core.groups.domain.model.Group
import com.quare.blitzsplit.core.groups.domain.model.GroupMember
import com.quare.blitzsplit.core.groups.domain.model.GroupReminder
import com.quare.blitzsplit.core.groups.domain.usecase.impl.ObserveGroupUseCase
import com.quare.blitzsplit.core.groups.testing.FakeGroupRepository
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupShape
import com.quare.blitzsplit.core.model.GroupTab
import com.quare.blitzsplit.core.model.GroupType
import com.quare.blitzsplit.core.navigation.BackStackNavigator
import com.quare.blitzsplit.core.navigation.Route
import com.quare.blitzsplit.feature.splitbill.presentation.model.BillGroup
import com.quare.blitzsplit.feature.splitbill.presentation.model.GroupSelection
import com.quare.blitzsplit.feature.splitbill.presentation.model.SplitBillUiEvent
import com.quare.blitzsplit.feature.splitbill.presentation.viewmodel.BillCategoryUseCases
import com.quare.blitzsplit.feature.splitbill.presentation.viewmodel.SplitBillViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone
import software.quare.connectivity.NetworkConnectivityObserver
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Why: "Rachar em qual grupo?" (7.1i), first from the home's "Rachar conta", then from the group's chip of a new bill.
class PickGroupViewModelTest {
    private val trackedEvents = mutableListOf<Pair<String, Map<String, Any>>>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var groups: FakeGroupRepository
    private lateinit var expenses: FakeExpenseRepository
    private lateinit var navigator: BackStackNavigator
    private lateinit var viewModel: SplitBillViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `GIVEN several groups WHEN Rachar conta opens from the home THEN asks which group with the recent marked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromHome)

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(GroupSelection(groupId = TRIP_ID), state.groupSelection)
            assertEquals(
                BillGroup(
                    id = TRIP_ID,
                    name = "Viagem Floripa",
                    initials = "VF",
                    color = AvatarColor.GREEN,
                    photoUrl = null,
                    memberCount = 3,
                ),
                state.groups.first(),
            )
            assertEquals(listOf(TRIP_ID, HOME_ID), state.groups.map { it.id })
            assertEquals(listOf(3, 2), state.groups.map { it.memberCount })
            assertEquals(TRIP_ID, state.groupId)
            assertEquals("Viagem Floripa", state.groupName)
            assertTrue(state.canChangeGroup)
        }

    @Test
    fun `GIVEN a single group WHEN Rachar conta opens from the home THEN goes straight to the bill`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                screen = fromHome,
                storedGroups = listOf(trip),
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertNull(state.groupSelection)
            assertFalse(state.canChangeGroup)
            assertEquals("Viagem Floripa", state.groupName)
        }

    @Test
    fun `GIVEN a single group from the home WHEN a sync brings another group THEN does not ask which group`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                screen = fromHome,
                storedGroups = listOf(trip),
            )

            // When
            groups.groups.value = listOf(trip, home)

            // Then
            assertNull(viewModel.uiState.value.groupSelection)
            assertTrue(viewModel.uiState.value.canChangeGroup)
        }

    @Test
    fun `GIVEN Rachar conta from the group WHEN it opens THEN does not ask which group`() = runTest(testDispatcher) {
        // Given
        prepareScenario(screen = fromGroup)

        // When
        val state = viewModel.uiState.value

        // Then
        assertNull(state.groupSelection)
        assertTrue(state.canChangeGroup)
    }

    @Test
    fun `GIVEN a new bill WHEN tapping its group THEN asks which group with its own marked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromGroup)

            // When
            viewModel.onEvent(SplitBillUiEvent.OnGroupClicked)

            // Then
            assertEquals(GroupSelection(groupId = TRIP_ID), viewModel.uiState.value.groupSelection)
        }

    @Test
    fun `GIVEN the question open WHEN picking another group THEN marks it and the bill stays in its group`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromHome)

            // When
            viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(HOME_ID))

            // Then
            assertEquals(GroupSelection(groupId = HOME_ID), viewModel.uiState.value.groupSelection)
            assertEquals(TRIP_ID, viewModel.uiState.value.groupId)
        }

    @Test
    fun `GIVEN the question open WHEN picking a group not on the device THEN keeps the mark`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromHome)

            // When
            viewModel.onEvent(SplitBillUiEvent.OnGroupPicked("gone"))

            // Then
            assertEquals(GroupSelection(groupId = TRIP_ID), viewModel.uiState.value.groupSelection)
        }

    @Test
    fun `GIVEN another group marked WHEN tapping Continuar THEN the bill goes to that group with its people`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromHome)
            viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(HOME_ID))

            // When
            viewModel.onEvent(SplitBillUiEvent.OnGroupDone)

            // Then
            val state = viewModel.uiState.value
            assertNull(state.groupSelection)
            assertEquals(HOME_ID, state.groupId)
            assertEquals("Apê 302", state.groupName)
            assertEquals(GroupCurrency.USD, state.currency)
            assertEquals(listOf(PIERRE_HOME, CARLA), state.people.map { it.id })
            assertEquals(PIERRE_HOME, state.payerId)
            assertEquals(listOf(PIERRE_HOME, CARLA), state.split.included.map { it.id })
        }

    @Test
    fun `GIVEN a bill filled in WHEN moving it to another group THEN keeps what it was and how much`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromGroup)
            viewModel.onEvent(SplitBillUiEvent.OnAmountChanged("90"))
            viewModel.onEvent(SplitBillUiEvent.OnDescriptionChanged("Mercado"))
            viewModel.onEvent(SplitBillUiEvent.OnGroupClicked)
            viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(HOME_ID))

            // When
            viewModel.onEvent(SplitBillUiEvent.OnGroupDone)

            // Then
            val state = viewModel.uiState.value
            assertEquals("90,00", state.amountText)
            assertEquals("Mercado", state.description)
            assertEquals(9_000L, state.split.totalMinor)
            assertTrue(state.canSave)
        }

    @Test
    fun `GIVEN someone else paying split by parts WHEN moving the bill to another group THEN starts over equally`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromGroup)
            viewModel.onEvent(SplitBillUiEvent.OnAmountChanged("90"))
            viewModel.onEvent(SplitBillUiEvent.OnPayerClicked)
            viewModel.onEvent(SplitBillUiEvent.OnPayerPicked(ANA))
            viewModel.onEvent(SplitBillUiEvent.OnPayerDone)
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            viewModel.onEvent(SplitBillUiEvent.OnSplitModeClicked(SplitMode.SHARES))
            viewModel.onEvent(SplitBillUiEvent.OnSplitDone)
            viewModel.onEvent(SplitBillUiEvent.OnGroupClicked)
            viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(HOME_ID))

            // When
            viewModel.onEvent(SplitBillUiEvent.OnGroupDone)

            // Then
            val state = viewModel.uiState.value
            assertEquals(PIERRE_HOME, state.payerId)
            assertEquals(SplitMode.EQUAL, state.split.mode)
            assertEquals(listOf(4_500L, 4_500L), state.split.shares?.map { it.amountMinor })
        }

    @Test
    fun `GIVEN another group marked WHEN closing the question THEN the bill stays in its group`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromHome)
            viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(HOME_ID))

            // When
            viewModel.onEvent(SplitBillUiEvent.OnGroupDismissed)

            // Then
            assertNull(viewModel.uiState.value.groupSelection)
            assertEquals(TRIP_ID, viewModel.uiState.value.groupId)
            assertEquals("Viagem Floripa", viewModel.uiState.value.groupName)
        }

    @Test
    fun `GIVEN another group marked WHEN a sync takes it off the device THEN the mark goes back to the bills group`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromHome)
            viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(HOME_ID))

            // When
            groups.groups.value = listOf(trip, soccer)

            // Then
            assertEquals(GroupSelection(groupId = TRIP_ID), viewModel.uiState.value.groupSelection)
        }

    @Test
    fun `GIVEN a bill moved to another group WHEN a sync deletes that group THEN goes back to its own group`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                screen = fromGroup,
                storedGroups = listOf(trip, home, soccer),
            )
            fillIn()
            viewModel.pickSpentAt(YESTERDAY)
            viewModel.onEvent(SplitBillUiEvent.OnGroupClicked)
            viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(HOME_ID))
            viewModel.onEvent(SplitBillUiEvent.OnGroupDone)
            viewModel.onEvent(SplitBillUiEvent.OnPayerClicked)
            viewModel.onEvent(SplitBillUiEvent.OnPayerPicked(CARLA))
            viewModel.onEvent(SplitBillUiEvent.OnPayerDone)

            // When
            groups.groups.value = listOf(trip, soccer)

            // Then
            val state = viewModel.uiState.value
            assertEquals(fromGroup, navigator.backStack.value.last())
            assertEquals(TRIP_ID, state.groupId)
            assertEquals("Viagem Floripa", state.groupName)
            assertEquals("90,00", state.amountText)
            assertEquals("Mercado", state.description)
            assertEquals(YESTERDAY, state.spentAt)
            assertEquals(PIERRE_TRIP, state.payerId)
            assertEquals(listOf(ANA, PIERRE_TRIP, BRUNO), state.split.included.map { it.id })
            assertTrue(state.canSave)
        }

    @Test
    fun `GIVEN a bill moved to another group WHEN a sync deletes both groups THEN closes`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            screen = fromGroup,
            storedGroups = listOf(trip, home, soccer),
        )
        viewModel.onEvent(SplitBillUiEvent.OnGroupClicked)
        viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(HOME_ID))
        viewModel.onEvent(SplitBillUiEvent.OnGroupDone)

        // When
        groups.groups.value = listOf(soccer)

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = TRIP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN a bill being edited WHEN tapping its group THEN nothing opens`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            screen = Route.SplitBill(
                groupId = TRIP_ID,
                expenseId = "bill-1",
                picksGroupFirst = false,
                scansReceipt = false,
                duplicatesExpenseId = null,
            ),
        )

        // When
        viewModel.onEvent(SplitBillUiEvent.OnGroupClicked)

        // Then
        assertNull(viewModel.uiState.value.groupSelection)
        assertTrue(
            viewModel.uiState.value.groups
                .isEmpty(),
        )
        assertFalse(viewModel.uiState.value.canChangeGroup)
    }

    @Test
    fun `GIVEN the bill from the home WHEN saving THEN opens Despesas of its group in its place`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromHome)
            viewModel.onEvent(SplitBillUiEvent.OnGroupDismissed)
            fillIn()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // Then
            assertEquals(TRIP_ID, expenses.createdExpenses.single().groupId)
            assertEquals(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = TRIP_ID,
                        joinedAs = null,
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the bill moved to another group from the home WHEN saving THEN saves it there and opens that group`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromHome)
            viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(HOME_ID))
            viewModel.onEvent(SplitBillUiEvent.OnGroupDone)
            fillIn()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // Then
            val saved = expenses.createdExpenses.single()
            assertEquals(HOME_ID, saved.groupId)
            assertEquals(listOf(PIERRE_HOME), saved.payers.map { it.memberId })
            assertEquals(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = HOME_ID,
                        joinedAs = null,
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the bill moved to another group from a group WHEN saving THEN opens the other group over it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromGroup)
            viewModel.onEvent(SplitBillUiEvent.OnGroupClicked)
            viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(HOME_ID))
            viewModel.onEvent(SplitBillUiEvent.OnGroupDone)
            fillIn()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // Then
            assertEquals(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = TRIP_ID,
                        joinedAs = null,
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                    Route.GroupDetail(
                        groupId = HOME_ID,
                        joinedAs = null,
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN a new bill WHEN tapping its group THEN sends the group clicked`() = runTest(testDispatcher) {
        // Given
        prepareScenario(screen = fromGroup)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnGroupClicked)

        // Then
        assertEquals(listOf("split_bill_group_clicked" to emptyMap<String, Any>()), trackedEvents)
    }

    @Test
    fun `GIVEN the question open WHEN marking another group THEN sends the group picked without it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromHome)

            // When
            viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(HOME_ID))

            // Then
            assertEquals(listOf("split_bill_group_picked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN the question open WHEN marking the group already marked THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(screen = fromHome)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(TRIP_ID))

        // Then
        assertEquals(GroupSelection(groupId = TRIP_ID), viewModel.uiState.value.groupSelection)
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the question closed by Continuar WHEN a late group pick arrives THEN sends nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromHome)
            viewModel.onEvent(SplitBillUiEvent.OnGroupDone)
            trackedEvents.clear()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(HOME_ID))

            // Then
            assertNull(viewModel.uiState.value.groupSelection)
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN another group marked WHEN tapping Continuar THEN sends the group confirmed as another`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromHome)
            viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(HOME_ID))
            trackedEvents.clear()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnGroupDone)

            // Then
            assertEquals(
                listOf("split_bill_group_confirmed" to mapOf<String, Any>("is_another" to true)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN the bills own group marked WHEN tapping Continuar THEN sends the group confirmed as the same`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromHome)

            // When
            viewModel.onEvent(SplitBillUiEvent.OnGroupDone)

            // Then
            assertEquals(
                listOf("split_bill_group_confirmed" to mapOf<String, Any>("is_another" to false)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN the question closed WHEN a late Continuar arrives THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(screen = fromGroup)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnGroupDone)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the question open and the bill saving WHEN tapping Continuar THEN sends nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(screen = fromHome)
            fillIn()
            expenses.createGate = CompletableDeferred()
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)
            viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(HOME_ID))
            trackedEvents.clear()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnGroupDone)

            // Then
            assertTrue(viewModel.uiState.value.isSaving)
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN another group marked WHEN closing the question THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(screen = fromHome)
        viewModel.onEvent(SplitBillUiEvent.OnGroupPicked(HOME_ID))
        trackedEvents.clear()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnGroupDismissed)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    private fun fillIn() {
        viewModel.onEvent(SplitBillUiEvent.OnAmountChanged("90"))
        viewModel.onEvent(SplitBillUiEvent.OnDescriptionChanged("Mercado"))
    }

    private val fromHome = Route.SplitBill(
        groupId = TRIP_ID,
        expenseId = null,
        picksGroupFirst = true,
        scansReceipt = false,
        duplicatesExpenseId = null,
    )

    private val fromGroup = Route.SplitBill(
        groupId = TRIP_ID,
        expenseId = null,
        picksGroupFirst = false,
        scansReceipt = false,
        duplicatesExpenseId = null,
    )

    private val trip = group(
        id = TRIP_ID,
        name = "Viagem Floripa",
        color = AvatarColor.GREEN,
        currency = GroupCurrency.BRL,
        members = listOf(
            member(ANA, "Ana"),
            member(
                id = PIERRE_TRIP,
                name = "Pierre",
                isMe = true,
            ),
            member(BRUNO, "Bruno"),
        ),
    )

    private val home = group(
        id = HOME_ID,
        name = "Apê 302",
        color = AvatarColor.BLUE,
        currency = GroupCurrency.USD,
        members = listOf(
            member(
                id = PIERRE_HOME,
                name = "Pierre",
                isMe = true,
            ),
            member(CARLA, "Carla"),
        ),
    )

    private val soccer = group(
        id = "soccer",
        name = "Futebol de quinta",
        color = AvatarColor.SAND,
        currency = GroupCurrency.BRL,
        members = listOf(
            member(
                id = "soccer-me",
                name = "Pierre",
                isMe = true,
            ),
        ),
    )

    private fun group(
        id: String,
        name: String,
        color: AvatarColor,
        currency: GroupCurrency,
        members: List<GroupMember>,
    ): Group = Group(
        id = id,
        name = name,
        type = GroupType.TRIP,
        color = color,
        shape = GroupShape.SQUARE,
        photo = null,
        currency = currency,
        members = members,
        isPending = false,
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

    private fun member(
        id: String,
        name: String,
        isMe: Boolean = false,
    ): GroupMember = GroupMember(
        id = id,
        name = name,
        avatarColor = AvatarColor.PEACH,
        isMe = isMe,
        hasJoined = true,
        userId = null,
        inviteCode = null,
        photoUrl = null,
    )

    private fun prepareScenario(
        screen: Route.SplitBill,
        storedGroups: List<Group> = listOf(trip, home),
    ) {
        groups = FakeGroupRepository(initialGroups = storedGroups)
        expenses = FakeExpenseRepository()
        navigator = BackStackNavigator(startRoute = Route.Groups).also {
            if (!screen.picksGroupFirst) {
                it.navigate(
                    Route.GroupDetail(
                        groupId = screen.groupId,
                        joinedAs = null,
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                )
            }
            it.navigate(screen)
        }
        val deletedBills = InMemoryDeletedBillRepository()
        viewModel = SplitBillViewModel(
            noteReviewMoment = {},
            paidWithUseCases = paidWithUseCasesOf(),
            trackEvent = { name, params -> trackedEvents += name to params },
            route = screen,
            navigator = navigator,
            createExpense = CreateExpenseUseCase(expenses) { NOW },
            updateExpense = UpdateExpenseUseCase(expenses) { NOW },
            deleteExpense = DeleteExpenseUseCase(expenses, deletedBills) { NOW },
            noticeBillGone = NoticeBillGoneUseCase(deletedBills),
            currentTimeMillis = { NOW },
            currentTimeZone = { TimeZone.UTC },
            decimalSeparator = { ',' },
            observeGroup = ObserveGroupUseCase(groups),
            observeGroupIncomes = { flowOf(emptyMap()) },
            observeExpense = ObserveExpenseUseCase(expenses),
            observeGroupsByActivity = { groups.groups },
            observeExpenses = ObserveExpensesUseCase(expenses),
            observeSettlements = { flowOf(emptyList()) },
            categoryUseCases = BillCategoryUseCases(
                observeCategoryTree = ObserveCategoryTreeUseCase(FakeCategoryRepository()),
                observeCategoryMap = ObserveCategoryMapUseCase(FakeCategoryTermRepository()),
                saveGroupCategory = { _, _, _, _, _, _, _ -> Result.success("") },
                deleteGroupCategory = { Result.success(Unit) },
                customColors = createFakeCustomColorUseCases(),
            ),
            saveSplitAsDefault = { _, _, _, _, _ -> Result.success(Unit) },
            offerCategoryTeach = {},
            takePickedReceipt = { null },
            readReceipt = { _, _, _ ->
                ReceiptScan.Failed(ReceiptReadFailure.UNREADABLE)
            },
            attachBillImage = { _, _, _, _, _, _ -> Result.success(BillAttachmentAddition.ADDED) },
            observeBitcoinInSats = { flowOf(false) },
            connectivityObserver = NetworkConnectivityObserver { MutableStateFlow(true) },
        )
    }

    private companion object {
        const val NOW = 1_761_836_400_000L
        const val YESTERDAY = NOW - 86_400_000L
        const val TRIP_ID = "trip"
        const val HOME_ID = "home"
        const val ANA = "ana"
        const val PIERRE_TRIP = "pierre-trip"
        const val BRUNO = "bruno"
        const val PIERRE_HOME = "pierre-home"
        const val CARLA = "carla"
    }
}
