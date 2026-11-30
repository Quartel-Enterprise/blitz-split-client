package com.quare.blitzsplit.feature.groupdetail

import com.quare.blitzsplit.core.account.domain.usecase.impl.ObserveAccountUseCase
import com.quare.blitzsplit.core.account.testing.FakeAccountRepository
import com.quare.blitzsplit.core.expenses.billmenu.BillMenuUseCases
import com.quare.blitzsplit.core.expenses.data.repository.InMemoryCategoryTeachRepository
import com.quare.blitzsplit.core.expenses.data.repository.InMemoryDeletedBillRepository
import com.quare.blitzsplit.core.expenses.data.repository.InMemoryRecordedPaymentRepository
import com.quare.blitzsplit.core.expenses.domain.model.AppCategory
import com.quare.blitzsplit.core.expenses.domain.model.CategoryIcon
import com.quare.blitzsplit.core.expenses.domain.model.CategoryTeachOffer
import com.quare.blitzsplit.core.expenses.domain.model.CategoryTermChange
import com.quare.blitzsplit.core.expenses.domain.model.CategoryTree
import com.quare.blitzsplit.core.expenses.domain.model.DebtKind
import com.quare.blitzsplit.core.expenses.domain.model.Expense
import com.quare.blitzsplit.core.expenses.domain.model.ExpensePayer
import com.quare.blitzsplit.core.expenses.domain.model.ExpenseShare
import com.quare.blitzsplit.core.expenses.domain.model.GroupCategory
import com.quare.blitzsplit.core.expenses.domain.model.GroupDeletedNotice
import com.quare.blitzsplit.core.expenses.domain.model.GroupExitDialog
import com.quare.blitzsplit.core.expenses.domain.model.GroupFace
import com.quare.blitzsplit.core.expenses.domain.model.RelativeDay
import com.quare.blitzsplit.core.expenses.domain.model.Settlement
import com.quare.blitzsplit.core.expenses.domain.model.SettlementMethod
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.expenses.domain.usecase.ExportGroup
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveExpenses
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ConsumeCategoryTeachOfferUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ConsumeDeletedBillNoticeUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ConsumeRecordedPaymentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DeleteExpenseUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DeleteSettlementUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ExportGroupUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveBillDeletionUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveCategoryMapUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveCategoryTeachOfferUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveCategoryTreeUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveDeletedBillNoticeUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveExpenseUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveExpensesUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveMapCategoriesUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveRecordedPaymentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveSettlementsUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.SaveCategoryTermUseCase
import com.quare.blitzsplit.core.expenses.export.GroupExportFormat
import com.quare.blitzsplit.core.expenses.export.GroupExportWords
import com.quare.blitzsplit.core.expenses.testing.FakeCategoryRepository
import com.quare.blitzsplit.core.expenses.testing.FakeCategoryTermRepository
import com.quare.blitzsplit.core.expenses.testing.FakeExpenseRepository
import com.quare.blitzsplit.core.expenses.testing.FakePayingMethodRepository
import com.quare.blitzsplit.core.expenses.testing.FakeSettlementRepository
import com.quare.blitzsplit.core.groups.data.repository.InMemoryGroupDeletionRepository
import com.quare.blitzsplit.core.groups.domain.model.Group
import com.quare.blitzsplit.core.groups.domain.model.GroupDeletion
import com.quare.blitzsplit.core.groups.domain.model.GroupExitOutcome
import com.quare.blitzsplit.core.groups.domain.model.GroupMember
import com.quare.blitzsplit.core.groups.domain.model.GroupReminder
import com.quare.blitzsplit.core.groups.domain.usecase.ObserveAddPersonRequest
import com.quare.blitzsplit.core.groups.domain.usecase.ObserveGroup
import com.quare.blitzsplit.core.groups.domain.usecase.impl.BuildReminderCalendarEventUseCase
import com.quare.blitzsplit.core.groups.domain.usecase.impl.ConsumeGroupDeletionUseCase
import com.quare.blitzsplit.core.groups.domain.usecase.impl.ConsumeSimplifyDebtsConflictUseCase
import com.quare.blitzsplit.core.groups.domain.usecase.impl.DismissGroupReminderUseCase
import com.quare.blitzsplit.core.groups.domain.usecase.impl.ObserveGroupDeletionsUseCase
import com.quare.blitzsplit.core.groups.domain.usecase.impl.ObserveGroupUseCase
import com.quare.blitzsplit.core.groups.domain.usecase.impl.ObservePinnedGroupIdsUseCase
import com.quare.blitzsplit.core.groups.domain.usecase.impl.SetGroupPinnedUseCase
import com.quare.blitzsplit.core.groups.testing.FakeGroupPinRepository
import com.quare.blitzsplit.core.groups.testing.FakeGroupRepository
import com.quare.blitzsplit.core.model.AccountProvider
import com.quare.blitzsplit.core.model.AccountStatus
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupDeleteFailure
import com.quare.blitzsplit.core.model.GroupShape
import com.quare.blitzsplit.core.model.GroupTab
import com.quare.blitzsplit.core.model.GroupType
import com.quare.blitzsplit.core.model.HomeTab
import com.quare.blitzsplit.core.navigation.BackStackNavigator
import com.quare.blitzsplit.core.navigation.Route
import com.quare.blitzsplit.core.sync.domain.usecase.DeleteGroup
import com.quare.blitzsplit.core.sync.domain.usecase.LeaveGroup
import com.quare.blitzsplit.core.sync.domain.usecase.ObserveFirstDownload
import com.quare.blitzsplit.core.sync.exit.GroupExitDialogKind
import com.quare.blitzsplit.feature.groupdetail.presentation.model.ExpenseDay
import com.quare.blitzsplit.feature.groupdetail.presentation.model.ExpenseRow
import com.quare.blitzsplit.feature.groupdetail.presentation.model.ExpenseRowPayer
import com.quare.blitzsplit.feature.groupdetail.presentation.model.GroupDetailUiAction
import com.quare.blitzsplit.feature.groupdetail.presentation.model.GroupDetailUiEvent
import com.quare.blitzsplit.feature.groupdetail.presentation.viewmodel.CategoryTeachUseCases
import com.quare.blitzsplit.feature.groupdetail.presentation.viewmodel.GroupDetailViewModel
import com.quare.blitzsplit.feature.groupdetail.presentation.viewmodel.GroupScreenUseCases
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import software.quare.connectivity.NetworkConnectivityObserver
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class GroupDetailViewModelTest {
    private val trackedEvents = mutableListOf<Pair<String, Map<String, Any>>>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var groups: FakeGroupRepository
    private lateinit var expenses: FakeExpenseRepository
    private lateinit var navigator: BackStackNavigator
    private val addPersonAsk = MutableStateFlow<String?>(null)
    private lateinit var pins: FakeGroupPinRepository
    private lateinit var viewModel: GroupDetailViewModel
    private val teach = InMemoryCategoryTeachRepository()
    private val terms = FakeCategoryTermRepository()
    private lateinit var account: FakeAccountRepository
    private val actions = mutableListOf<GroupDetailUiAction>()
    private val deletedBills = InMemoryDeletedBillRepository()
    private val recordedPayments = InMemoryRecordedPaymentRepository()
    private lateinit var settlements: FakeSettlementRepository
    private val deletions = InMemoryGroupDeletionRepository()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `GIVEN bills with and without a category WHEN the screen opens THEN each row has the one it reads as`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "market",
                        spentAt = thisMorning,
                        categoryId = AppCategory.FOOD_MARKET.key,
                    ),
                    expense(
                        id = "raffle",
                        spentAt = thisMorning - 1_000L,
                    ),
                ),
            )

            // When
            val rows = viewModel.uiState.value.days
                .flatMap { it.entries }
                .filterIsInstance<ExpenseRow>()

            // Then
            assertEquals(listOf(AppCategory.FOOD_MARKET.key, AppCategory.OTHER.key), rows.map { it.category.id })
        }

    @Test
    fun `GIVEN a bill saved in a category the map would not pick WHEN the screen shows THEN asks to teach it once`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            teach.post(teachOffer)
            val state = viewModel.uiState.value

            // Then
            val asking = state.teach
            assertEquals(AppCategory.LEISURE_SPORTS.key, asking?.category?.id)
            assertEquals(AppCategory.HOME_RENT.key, asking?.mapCategory?.id)
            assertEquals(listOf("aluguel", "prancha"), asking?.words?.map { it.term })
            assertEquals("prancha", asking?.selectedKey)
            assertEquals(
                AppCategory.HOME_RENT.key,
                asking
                    ?.words
                    ?.first()
                    ?.currentCategory
                    ?.id,
            )
            assertEquals(null, teach.observeOffer().first())
        }

    @Test
    fun `GIVEN the teach question WHEN teaching the word picked THEN the map sends it to the bill category`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            teach.post(teachOffer)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnTeachClicked)
            val picking = viewModel.uiState.value.teach
            viewModel.onEvent(GroupDetailUiEvent.OnTeachWordPicked("aluguel"))
            viewModel.onEvent(GroupDetailUiEvent.OnTeachConfirmed)

            // Then
            assertTrue(picking?.isPickingWord ?: false)
            assertEquals(null, viewModel.uiState.value.teach)
            val change = terms.changes.value.single()
            assertEquals("aluguel" to AppCategory.LEISURE_SPORTS.key, change.term to change.categoryId)
        }

    @Test
    fun `GIVEN a word in another group category WHEN teaching it THEN says where it moves from and moves it`() =
        runTest(testDispatcher) {
            // Given
            terms.changes.value = listOf(termChange("prancha", BEACH_CATEGORY_ID), termChange("da", BEACH_CATEGORY_ID))
            prepareScenario(groupCategories = listOf(beachCategory))
            teach.post(teachOffer)

            // When
            val asking = viewModel.uiState.value.teach
            viewModel.onEvent(GroupDetailUiEvent.OnTeachClicked)
            viewModel.onEvent(GroupDetailUiEvent.OnTeachWordPicked("prancha"))
            viewModel.onEvent(GroupDetailUiEvent.OnTeachConfirmed)

            // Then
            assertEquals(listOf("aluguel", "da", "prancha"), asking?.words?.map { it.term })
            assertEquals(
                BEACH_CATEGORY_ID,
                asking
                    ?.words
                    ?.last()
                    ?.currentCategory
                    ?.id,
            )
            val change = terms.changes.value.first { it.key == "prancha" }
            assertEquals(AppCategory.LEISURE_SPORTS.key, change.categoryId)
        }

    @Test
    fun `GIVEN a word of a group no longer on the device WHEN asking to teach THEN it is new in the map`() =
        runTest(testDispatcher) {
            // Given
            terms.changes.value = listOf(termChange("prancha", "gone-category"), termChange("da", "gone-category"))
            prepareScenario()

            // When
            teach.post(teachOffer)

            // Then
            val words = viewModel.uiState.value.teach
                ?.words
            assertEquals(listOf("aluguel", "prancha"), words?.map { it.term })
            assertEquals(null, words?.last()?.currentCategory)
        }

    @Test
    fun `GIVEN the teach question WHEN not now or another group THEN nothing goes into the map`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            teach.post(teachOffer.copy(groupId = "another-group"))
            val otherGroup = viewModel.uiState.value.teach
            teach.post(teachOffer)
            viewModel.onEvent(GroupDetailUiEvent.OnTeachDismissed)

            // Then
            assertEquals(null, otherGroup)
            assertEquals(null, viewModel.uiState.value.teach)
            assertTrue(terms.changes.value.isEmpty())
        }

    @Test
    fun `GIVEN Room not read yet WHEN the screen opens THEN nothing is loaded`() = runTest(testDispatcher) {
        // Given
        prepareScenario(isRoomRead = false)

        // When
        val state = viewModel.uiState.value

        // Then
        assertFalse(state.isLoaded)
        assertFalse(state.isEmpty)
        assertFalse(state.showsSplitBillButton)
    }

    @Test
    fun `GIVEN a group on the device WHEN the screen opens THEN shows its name initials color and currency`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isLoaded)
            assertEquals("Viagem de Floripa", state.header.groupName)
            assertEquals("VF", state.header.groupInitials)
            assertEquals(AvatarColor.LILAC, state.header.groupColor)
            assertEquals(GroupCurrency.USD, state.header.currency)
        }

    @Test
    fun `GIVEN a group with four members and two joined WHEN the screen opens THEN counts them`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(4, state.header.memberCount)
            assertEquals(2, state.header.notJoinedCount)
        }

    @Test
    fun `GIVEN a group with four members WHEN the screen opens THEN shows the four faces and no more bubble`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(
                GroupFace(
                    initials = "A",
                    color = AvatarColor.PEACH,
                    photoUrl = null,
                ),
                state.header.faces.first(),
            )
            assertEquals(listOf("A", "P", "B", "C"), state.header.faces.map { it.initials })
            assertEquals(0, state.header.extraMemberCount)
        }

    @Test
    fun `GIVEN a group with six members WHEN the screen opens THEN shows the first four faces and two more`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(members = trip.members + diego + elisa))

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(listOf("A", "P", "B", "C"), state.header.faces.map { it.initials })
            assertEquals(2, state.header.extraMemberCount)
            assertEquals(6, state.header.memberCount)
            assertEquals(4, state.header.notJoinedCount)
        }

    @Test
    fun `GIVEN a member whose name starts with a space WHEN the screen opens THEN the face shows the first letter`() =
        runTest(testDispatcher) {
            // Given
            val spaced = member(
                id = "member-9",
                name = "  eva",
                color = AvatarColor.SAND,
            )
            prepareScenario(storedGroup = trip.copy(members = listOf(spaced)))

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(
                listOf(
                    GroupFace(
                        initials = "E",
                        color = AvatarColor.SAND,
                        photoUrl = null,
                    ),
                ),
                state.header.faces,
            )
        }

    @Test
    fun `GIVEN a group without bills WHEN the screen opens THEN shows the empty state without the split button`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedExpenses = emptyList())

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isLoaded)
            assertTrue(state.isEmpty)
            assertFalse(state.showsSplitBillButton)
            assertTrue(state.days.isEmpty())
        }

    @Test
    fun `GIVEN a group with bills WHEN the screen opens THEN shows the split button and no empty state`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedExpenses = listOf(expense("expense-1", spentAt = thisMorning)))

            // When
            val state = viewModel.uiState.value

            // Then
            assertFalse(state.isEmpty)
            assertTrue(state.showsSplitBillButton)
        }

    @Test
    fun `GIVEN bills in this group and another WHEN the screen opens THEN lists only this group bills`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "expense-1",
                        spentAt = thisMorning,
                        amountMinor = 64_200,
                    ),
                    expense(
                        id = "expense-2",
                        spentAt = yesterdayEvening,
                        amountMinor = 12_345,
                    ),
                    expense(
                        id = "expense-3",
                        spentAt = thisMorning,
                        amountMinor = 99_999,
                        groupId = "group-2",
                    ),
                ),
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(listOf("expense-1", "expense-2"), state.days.flatMap { day -> day.entries.map { it.id } })
        }

    @Test
    fun `GIVEN bills today yesterday and a week ago WHEN the screen opens THEN groups them by day most recent first`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense("week-ago", spentAt = weekAgo),
                    expense("today", spentAt = thisMorning),
                    expense("yesterday", spentAt = yesterdayEvening),
                ),
            )

            // When
            val days = viewModel.uiState.value.days

            // Then
            assertEquals(
                listOf(RelativeDay.TODAY, RelativeDay.YESTERDAY, RelativeDay.OTHER),
                days.map { it.relativeDay },
            )
            assertEquals(
                listOf(
                    Instant.parse("2026-10-30T00:00:00Z").toEpochMilliseconds(),
                    Instant.parse("2026-10-29T00:00:00Z").toEpochMilliseconds(),
                    Instant.parse("2026-10-23T00:00:00Z").toEpochMilliseconds(),
                ),
                days.map { it.dayStartMillis },
            )
            assertEquals(listOf(listOf("today"), listOf("yesterday"), listOf("week-ago")), days.map { it.ids() })
        }

    @Test
    fun `GIVEN two bills on the same day WHEN the screen opens THEN they share the day with the most recent first`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense("breakfast", spentAt = thisMorning),
                    expense("lunch", spentAt = thisAfternoon),
                ),
            )

            // When
            val days = viewModel.uiState.value.days

            // Then
            assertEquals(1, days.size)
            assertEquals(listOf("lunch", "breakfast"), days.single().ids())
        }

    @Test
    fun `GIVEN a bill late at night in Sao Paulo WHEN the screen opens THEN it counts on its local day`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                timeZone = saoPaulo,
                storedExpenses = listOf(
                    expense("late-dinner", spentAt = lateEveningInSaoPaulo),
                    expense("breakfast", spentAt = thisMorningInSaoPaulo),
                ),
            )

            // When
            val days = viewModel.uiState.value.days

            // Then
            assertEquals(listOf(listOf("breakfast"), listOf("late-dinner")), days.map { it.ids() })
            assertEquals(listOf(RelativeDay.TODAY, RelativeDay.YESTERDAY), days.map { it.relativeDay })
            assertEquals(
                listOf(
                    Instant.parse("2026-10-30T03:00:00Z").toEpochMilliseconds(),
                    Instant.parse("2026-10-29T03:00:00Z").toEpochMilliseconds(),
                ),
                days.map { it.dayStartMillis },
            )
        }

    @Test
    fun `GIVEN a bill Bruno paid that this device user shares WHEN the screen opens THEN shows what is owed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "dinner",
                        description = "Jantar no Ostradamus",
                        spentAt = thisMorning,
                        amountMinor = 64_200,
                        payers = listOf(ExpensePayer(BRUNO, 64_200)),
                        shares = listOf(
                            share(ANA, 16_050),
                            share(PIERRE, 16_050),
                            share(BRUNO, 16_050),
                            share(CARLA, 16_050),
                        ),
                        isPending = true,
                    ),
                ),
            )

            // When
            val row = viewModel.uiState.value.days
                .single()
                .entries
                .filterIsInstance<ExpenseRow>()
                .single()

            // Then
            assertEquals(
                ExpenseRow(
                    id = "dinner",
                    description = "Jantar no Ostradamus",
                    spentAt = thisMorning,
                    payers = listOf(
                        ExpenseRowPayer(
                            name = "Bruno",
                            isMe = false,
                        ),
                    ),
                    totalMinor = 64_200,
                    currency = GroupCurrency.USD,
                    myBalanceMinor = -16_050,
                    category = CategoryTree.appOnly.other,
                    isPending = true,
                ),
                row,
            )
        }

    @Test
    fun `GIVEN a bill this device user paid for everyone WHEN the screen opens THEN shows what the others owe`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "market",
                        spentAt = thisMorning,
                        amountMinor = 80_000,
                        payers = listOf(ExpensePayer(PIERRE, 80_000)),
                        shares = listOf(
                            share(ANA, 20_000),
                            share(PIERRE, 20_000),
                            share(BRUNO, 20_000),
                            share(CARLA, 20_000),
                        ),
                    ),
                ),
            )

            // When
            val row = viewModel.uiState.value.days
                .single()
                .entries
                .filterIsInstance<ExpenseRow>()
                .single()

            // Then
            assertEquals(
                listOf(
                    ExpenseRowPayer(
                        name = "Pierre",
                        isMe = true,
                    ),
                ),
                row.payers,
            )
            assertEquals(60_000L, row.myBalanceMinor)
            assertFalse(row.isPending)
        }

    @Test
    fun `GIVEN a bill this device user paid without a share WHEN the screen opens THEN the balance is all paid`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "gift",
                        spentAt = thisMorning,
                        amountMinor = 10_000,
                        payers = listOf(ExpensePayer(PIERRE, 10_000)),
                        shares = listOf(share(ANA, 5_000), share(BRUNO, 5_000)),
                    ),
                ),
            )

            // When
            val row = viewModel.uiState.value.days
                .single()
                .entries
                .filterIsInstance<ExpenseRow>()
                .single()

            // Then
            assertTrue(row.payers.single().isMe)
            assertEquals(10_000L, row.myBalanceMinor)
        }

    @Test
    fun `GIVEN a bill this device user paid only their own share of WHEN the screen opens THEN the balance is zero`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "split-payment",
                        spentAt = thisMorning,
                        amountMinor = 10_000,
                        payers = listOf(ExpensePayer(ANA, 5_000), ExpensePayer(PIERRE, 5_000)),
                        shares = listOf(share(ANA, 5_000), share(PIERRE, 5_000)),
                    ),
                ),
            )

            // When
            val row = viewModel.uiState.value.days
                .single()
                .entries
                .filterIsInstance<ExpenseRow>()
                .single()

            // Then
            assertEquals(0L, row.myBalanceMinor)
        }

    @Test
    fun `GIVEN a bill two people paid with this device user second WHEN the screen opens THEN lists them before Ana`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "hotel",
                        spentAt = thisMorning,
                        amountMinor = 100_000,
                        payers = listOf(ExpensePayer(ANA, 60_000), ExpensePayer(PIERRE, 40_000)),
                        shares = listOf(
                            share(ANA, 25_000),
                            share(PIERRE, 25_000),
                            share(BRUNO, 25_000),
                            share(CARLA, 25_000),
                        ),
                    ),
                ),
            )

            // When
            val row = viewModel.uiState.value.days
                .single()
                .entries
                .filterIsInstance<ExpenseRow>()
                .single()

            // Then
            assertEquals(
                listOf(
                    ExpenseRowPayer(
                        name = "Pierre",
                        isMe = true,
                    ),
                    ExpenseRowPayer(
                        name = "Ana",
                        isMe = false,
                    ),
                ),
                row.payers,
            )
            assertEquals(15_000L, row.myBalanceMinor)
        }

    @Test
    fun `GIVEN Carla a former member and Bruno paid WHEN the screen opens THEN lists them in group order`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "boat",
                        spentAt = thisMorning,
                        amountMinor = 90_000,
                        payers = listOf(
                            ExpensePayer(CARLA, 30_000),
                            ExpensePayer(FORMER, 30_000),
                            ExpensePayer(BRUNO, 30_000),
                        ),
                        shares = listOf(
                            share(PIERRE, 45_000),
                            share(ANA, 45_000),
                        ),
                    ),
                ),
            )

            // When
            val row = viewModel.uiState.value.days
                .single()
                .entries
                .filterIsInstance<ExpenseRow>()
                .single()

            // Then
            assertEquals(
                listOf(
                    ExpenseRowPayer(
                        name = "Bruno",
                        isMe = false,
                    ),
                    ExpenseRowPayer(
                        name = "Carla",
                        isMe = false,
                    ),
                    ExpenseRowPayer(
                        name = null,
                        isMe = false,
                    ),
                ),
                row.payers,
            )
        }

    @Test
    fun `GIVEN a bill this device user neither paid nor shares WHEN the screen opens THEN has no balance`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "taxi",
                        spentAt = thisMorning,
                        amountMinor = 4_000,
                        payers = listOf(ExpensePayer(ANA, 4_000)),
                        shares = listOf(share(ANA, 2_000), share(BRUNO, 2_000)),
                    ),
                ),
            )

            // When
            val row = viewModel.uiState.value.days
                .single()
                .entries
                .filterIsInstance<ExpenseRow>()
                .single()

            // Then
            assertEquals(
                listOf(
                    ExpenseRowPayer(
                        name = "Ana",
                        isMe = false,
                    ),
                ),
                row.payers,
            )
            assertNull(row.myBalanceMinor)
        }

    @Test
    fun `GIVEN a bill paid by someone no longer in the group WHEN the screen opens THEN the row has no payer name`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "drinks",
                        spentAt = thisMorning,
                        amountMinor = 6_000,
                        payers = listOf(ExpensePayer("member-gone", 6_000)),
                        shares = listOf(share(PIERRE, 3_000), share("member-gone", 3_000)),
                    ),
                ),
            )

            // When
            val row = viewModel.uiState.value.days
                .single()
                .entries
                .filterIsInstance<ExpenseRow>()
                .single()

            // Then
            assertEquals(
                listOf(
                    ExpenseRowPayer(
                        name = null,
                        isMe = false,
                    ),
                ),
                row.payers,
            )
            assertEquals(-3_000L, row.myBalanceMinor)
        }

    @Test
    fun `GIVEN a group without this device user WHEN the screen opens THEN no row has a balance or is paid by me`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(members = listOf(ana, bruno)),
                storedExpenses = listOf(
                    expense(
                        id = "taxi",
                        spentAt = thisMorning,
                        amountMinor = 4_000,
                        payers = listOf(ExpensePayer(ANA, 4_000)),
                        shares = listOf(share(ANA, 2_000), share(BRUNO, 2_000)),
                    ),
                ),
            )

            // When
            val row = viewModel.uiState.value.days
                .single()
                .entries
                .filterIsInstance<ExpenseRow>()
                .single()

            // Then
            assertFalse(row.payers.single().isMe)
            assertNull(row.myBalanceMinor)
        }

    @Test
    fun `GIVEN the screen open WHEN a bill is added THEN shows it on top and adds it to the total`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "breakfast",
                        spentAt = thisMorning,
                        amountMinor = 3_000,
                    ),
                ),
            )
            val lunch = expense(
                id = "lunch",
                spentAt = thisAfternoon,
                amountMinor = 5_000,
            )

            // When
            expenses.expenses.value = expenses.expenses.value + lunch

            // Then
            val state = viewModel.uiState.value
            assertEquals(listOf("lunch", "breakfast"), state.days.single().ids())
            assertTrue(state.showsSplitBillButton)
        }

    @Test
    fun `GIVEN an empty group open WHEN its first bill arrives THEN leaves the empty state`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedExpenses = emptyList())
            val first = expense("first", spentAt = thisMorning)

            // When
            expenses.expenses.value = listOf(first)

            // Then
            assertFalse(viewModel.uiState.value.isEmpty)
            assertTrue(viewModel.uiState.value.showsSplitBillButton)
        }

    @Test
    fun `GIVEN the screen open WHEN a sync renames the group and adds someone THEN shows the change`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val synced = trip.copy(
                name = "Praia do Rosa",
                members = trip.members + diego,
            )

            // When
            groups.groups.value = listOf(synced)

            // Then
            val state = viewModel.uiState.value
            assertEquals("Praia do Rosa", state.header.groupName)
            assertEquals("PR", state.header.groupInitials)
            assertEquals(5, state.header.memberCount)
            assertEquals(3, state.header.notJoinedCount)
            assertEquals(0, state.header.extraMemberCount)
        }

    @Test
    fun `GIVEN the screen on top WHEN the group disappears THEN goes back`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val noGroups = emptyList<Group>()

        // When
        groups.groups.value = noGroups

        // Then
        assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a native back already closed the screen WHEN the group disappears THEN the back stack stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.navigateBack()
            navigator.navigate(Route.Profile)
            val noGroups = emptyList<Group>()

            // When
            groups.groups.value = noGroups

            // Then
            assertEquals(listOf(Route.Home, Route.Groups, Route.Profile), navigator.backStack.value)
        }

    @Test
    fun `GIVEN Rachar conta opened on top WHEN the group disappears THEN leaves Rachar conta in place`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnSplitBillClicked)
            val noGroups = emptyList<Group>()

            // When
            groups.groups.value = noGroups

            // Then
            assertEquals(
                listOf(
                    Route.Home,
                    Route.Groups,
                    route,
                    Route.SplitBill(
                        groupId = GROUP_ID,
                        expenseId = null,
                        picksGroupFirst = false,
                        scansReceipt = false,
                        duplicatesExpenseId = null,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the group opened from a new bill form WHEN Rachar conta is clicked THEN goes back to that form`() =
        runTest(testDispatcher) {
            // Given
            val form = Route.SplitBill.createPickingGroup(GROUP_ID)
            prepareScenario(
                routesBelow = listOf(form),
                isOverBill = true,
            )

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnSplitBillClicked)

            // Then
            assertEquals(listOf(Route.Home, form), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the group opened from Editar conta WHEN Rachar conta is clicked THEN opens a new bill over it`() =
        runTest(testDispatcher) {
            // Given
            val form = Route.SplitBill.createEditing(
                groupId = GROUP_ID,
                expenseId = "expense-1",
            )
            prepareScenario(
                routesBelow = listOf(form),
                isOverBill = true,
            )

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnSplitBillClicked)

            // Then
            assertEquals(
                listOf(Route.Home, form, route, Route.SplitBill.createNew(GROUP_ID)),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the group gone while Rachar conta was on top WHEN Rachar conta closes THEN goes back`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnSplitBillClicked)
            groups.groups.value = emptyList()

            // When
            navigator.navigateBack()

            // Then
            assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the group gone and back again while covered WHEN the cover closes THEN stays on the group`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnInviteClicked)
            groups.groups.value = emptyList()
            groups.groups.value = listOf(trip)

            // When
            navigator.navigateBack()

            // Then
            assertEquals(listOf(Route.Home, Route.Groups, route), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the screen on top WHEN tapping back THEN returns to the groups`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val event = GroupDetailUiEvent.OnBackClicked

        // When
        viewModel.onEvent(event)

        // Then
        assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN another screen on top WHEN tapping back THEN the back stack stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        navigator.navigate(Route.Invite(GROUP_ID, isNewGroup = false))

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnBackClicked)

        // Then
        assertEquals(
            listOf(Route.Home, Route.Groups, route, Route.Invite(GROUP_ID, isNewGroup = false)),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN the screen on top WHEN tapping Rachar conta THEN opens it for the group`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val event = GroupDetailUiEvent.OnSplitBillClicked

        // When
        viewModel.onEvent(event)

        // Then
        assertEquals(
            listOf(
                Route.Home,
                Route.Groups,
                route,
                Route.SplitBill(
                    groupId = GROUP_ID,
                    expenseId = null,
                    picksGroupFirst = false,
                    scansReceipt = false,
                    duplicatesExpenseId = null,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN Convidar already opened WHEN tapping Rachar conta THEN the back stack stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnInviteClicked)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnSplitBillClicked)

            // Then
            assertEquals(
                listOf(Route.Home, Route.Groups, route, Route.Invite(GROUP_ID, isNewGroup = false)),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the screen on top WHEN tapping Convidar THEN opens the invite of the group`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val event = GroupDetailUiEvent.OnInviteClicked

        // When
        viewModel.onEvent(event)

        // Then
        assertEquals(
            listOf(Route.Home, Route.Groups, route, Route.Invite(GROUP_ID, isNewGroup = false)),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN the screen on top WHEN tapping the group avatar THEN opens the photo of the group`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val event = GroupDetailUiEvent.OnPhotoClicked

            // When
            viewModel.onEvent(event)

            // Then
            assertEquals(listOf(Route.Home, Route.Groups, route, Route.GroupPhoto(GROUP_ID)), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the screen on top WHEN tapping Estatisticas THEN opens the statistics of the group`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val event = GroupDetailUiEvent.OnStatsClicked

            // When
            viewModel.onEvent(event)

            // Then
            assertEquals(listOf(Route.Home, Route.Groups, route, Route.GroupStats(GROUP_ID)), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the screen on top WHEN tapping See all THEN opens all the bills of the group over it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedExpenses = listOf(expense("dinner", spentAt = thisMorning)))
            val event = GroupDetailUiEvent.OnSeeAllBillsClicked

            // When
            viewModel.onEvent(event)

            // Then
            assertEquals(
                listOf(Route.Home, Route.Groups, route, Route.AllExpenses.create(groupId = GROUP_ID)),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN a bill of the group beside it WHEN tapping See all THEN all the bills take the place of the bill`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedExpenses = listOf(expense("dinner", spentAt = thisMorning)))
            navigator.navigate(
                Route.BillDetail(
                    groupId = GROUP_ID,
                    expenseId = "dinner",
                    focusCommentId = null,
                ),
            )

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnSeeAllBillsClicked)

            // Then
            assertEquals(
                listOf(Route.Home, Route.Groups, route, Route.AllExpenses.create(groupId = GROUP_ID)),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN another screen over the group WHEN tapping See all THEN the back stack stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedExpenses = listOf(expense("dinner", spentAt = thisMorning)))
            navigator.navigate(Route.EditGroup(GROUP_ID))

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnSeeAllBillsClicked)

            // Then
            assertEquals(
                listOf(Route.Home, Route.Groups, route, Route.EditGroup(GROUP_ID)),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN all the bills opened over the group WHEN going back THEN the group is on top again`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedExpenses = listOf(expense("dinner", spentAt = thisMorning)))
            viewModel.onEvent(GroupDetailUiEvent.OnSeeAllBillsClicked)

            // When
            navigator.navigateBack()

            // Then
            assertEquals(listOf(Route.Home, Route.Groups, route), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a bill and a payment on the list WHEN the screen opens THEN shows See all`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedExpenses = listOf(expense("dinner", spentAt = thisMorning)),
            storedSettlements = listOf(settlement(id = "pay-1")),
        )

        // When
        val state = viewModel.uiState.value

        // Then
        assertTrue(state.showsSeeAllBills)
    }

    @Test
    fun `GIVEN only payments on the list WHEN the screen opens THEN hides See all`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedSettlements = listOf(settlement(id = "pay-1")))

        // When
        val state = viewModel.uiState.value

        // Then
        assertTrue(state.days.isNotEmpty())
        assertFalse(state.showsSeeAllBills)
    }

    @Test
    fun `GIVEN a group without bills WHEN the screen opens THEN hides See all`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        val state = viewModel.uiState.value

        // Then
        assertFalse(state.showsSeeAllBills)
    }

    @Test
    fun `GIVEN the screen open WHEN its first bill arrives THEN shows See all`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        expenses.expenses.value = listOf(expense("dinner", spentAt = thisMorning))

        // Then
        assertTrue(viewModel.uiState.value.showsSeeAllBills)
    }

    @Test
    fun `GIVEN Rachar conta already opened WHEN tapping Convidar THEN the back stack stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnSplitBillClicked)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnInviteClicked)

            // Then
            assertEquals(
                listOf(
                    Route.Home,
                    Route.Groups,
                    route,
                    Route.SplitBill(
                        groupId = GROUP_ID,
                        expenseId = null,
                        picksGroupFirst = false,
                        scansReceipt = false,
                        duplicatesExpenseId = null,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the group opened on Despesas WHEN it opens THEN Despesas is picked`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        val state = viewModel.uiState.value

        // Then
        assertEquals(GroupTab.EXPENSES, state.tab)
    }

    @Test
    fun `GIVEN Despesas picked WHEN Invite asks for Add person in this group THEN picks Membros`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            addPersonAsk.value = GROUP_ID

            // Then
            assertEquals(GroupTab.MEMBERS, viewModel.uiState.value.tab)
        }

    @Test
    fun `GIVEN Invite over the group WHEN asked for Add person THEN picks Membros once the group is on top`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.navigate(Route.Invite(GROUP_ID, isNewGroup = false))
            addPersonAsk.value = GROUP_ID
            val tabUnderInvite = viewModel.uiState.value.tab

            // When
            navigator.navigateBack()

            // Then
            assertEquals(GroupTab.EXPENSES, tabUnderInvite)
            assertEquals(GroupTab.MEMBERS, viewModel.uiState.value.tab)
        }

    @Test
    fun `GIVEN Membros picked for an ask WHEN picking Despesas and coming back over a screen THEN Despesas stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            addPersonAsk.value = GROUP_ID
            viewModel.onEvent(GroupDetailUiEvent.OnTabSelected(GroupTab.EXPENSES))

            // When
            navigator.navigate(Route.Profile)
            navigator.navigateBack()

            // Then
            assertEquals(GroupTab.EXPENSES, viewModel.uiState.value.tab)
        }

    @Test
    fun `GIVEN Despesas picked WHEN another group asks for Add person THEN Despesas stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        addPersonAsk.value = "group-2"

        // Then
        assertEquals(GroupTab.EXPENSES, viewModel.uiState.value.tab)
    }

    @Test
    fun `GIVEN the screen on top WHEN tapping Membros THEN picks Membros and the back stack stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnTabSelected(GroupTab.MEMBERS))

            // Then
            assertEquals(GroupTab.MEMBERS, viewModel.uiState.value.tab)
            assertEquals(listOf(Route.Home, Route.Groups, route), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the screen open WHEN tapping the balances tab THEN picks Saldos and the back stack stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnTabSelected(GroupTab.BALANCES))

            // Then
            assertEquals(GroupTab.BALANCES, viewModel.uiState.value.tab)
            assertEquals(listOf(Route.Home, Route.Groups, route), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the page drawn anew WHEN the tab picked before comes back THEN picks it and tracks nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnTabRestored(GroupTab.BALANCES))

            // Then
            assertEquals(GroupTab.BALANCES, viewModel.uiState.value.tab)
            assertEquals(listOf(Route.Home, Route.Groups, route), navigator.backStack.value)
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN Saldos picked WHEN tapping back THEN leaves the group`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(GroupDetailUiEvent.OnTabSelected(GroupTab.BALANCES))

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnBackClicked)

        // Then
        assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN Saldos picked WHEN a sync renames the group THEN the header follows on that tab`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnTabSelected(GroupTab.BALANCES))

            // When
            groups.groups.value = listOf(trip.copy(name = "Floripa 2026"))

            // Then
            assertEquals("Floripa 2026", viewModel.uiState.value.header.groupName)
            assertEquals(GroupTab.BALANCES, viewModel.uiState.value.tab)
        }

    @Test
    fun `GIVEN the group drawn alone WHEN its rail opens Contatos THEN Contatos takes the groups place`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val event = GroupDetailUiEvent.OnRailTabClicked(HomeTab.CONTACTS)

            // When
            viewModel.onEvent(event)

            // Then
            assertEquals(listOf(Route.Home, Route.Contacts), navigator.backStack.value)
            assertTrue(actions.isEmpty())
        }

    @Test
    fun `GIVEN the group drawn alone WHEN its rail opens Grupos THEN goes back to the groups`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val event = GroupDetailUiEvent.OnRailTabClicked(HomeTab.GROUPS)

            // When
            viewModel.onEvent(event)

            // Then
            assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the group drawn alone WHEN its rail opens Buscar THEN the search opens over the groups`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnRailSearchClicked)

            // Then
            assertEquals(listOf(Route.Home, Route.Groups, Route.Search), navigator.backStack.value)
            assertEquals(listOf("search_opened" to mapOf<String, Any>("source" to "group_detail")), trackedEvents)
        }

    @Test
    fun `GIVEN a bill over the group WHEN a late Buscar arrives THEN nothing changes`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        navigator.navigate(
            Route.BillDetail(
                groupId = GROUP_ID,
                expenseId = "dinner",
                focusCommentId = null,
            ),
        )
        val stack = navigator.backStack.value

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnRailSearchClicked)

        // Then
        assertEquals(stack, navigator.backStack.value)
        assertTrue(trackedEvents.none { (name, _) -> name == "search_opened" })
    }

    @Test
    fun `GIVEN a bill over the group WHEN its rail is tapped THEN nothing changes`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        navigator.navigate(
            Route.BillDetail(
                groupId = GROUP_ID,
                expenseId = "dinner",
                focusCommentId = null,
            ),
        )
        val event = GroupDetailUiEvent.OnRailTabClicked(HomeTab.GROUPS)

        // When
        viewModel.onEvent(event)

        // Then
        assertEquals(
            listOf(
                Route.Home,
                Route.Groups,
                route,
                Route.BillDetail(
                    groupId = GROUP_ID,
                    expenseId = "dinner",
                    focusCommentId = null,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN a group a row of Grupos opened WHEN drawn THEN its rail selects Grupos`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        val state = viewModel.uiState.value

        // Then
        assertEquals(HomeTab.GROUPS, state.homeTab)
    }

    @Test
    fun `GIVEN a group Inicio opened WHEN drawn THEN its rail selects Inicio`() = runTest(testDispatcher) {
        // Given
        prepareScenario(routesBelow = emptyList())

        // When
        val state = viewModel.uiState.value

        // Then
        assertEquals(HomeTab.HOME, state.homeTab)
    }

    @Test
    fun `GIVEN a bill on the list WHEN tapping it THEN opens the bill`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedExpenses = listOf(expense("dinner", spentAt = thisMorning)))
        val event = GroupDetailUiEvent.OnExpenseClicked("dinner")

        // When
        viewModel.onEvent(event)

        // Then
        assertTrue(actions.isEmpty())
        assertEquals(
            listOf(
                Route.Home,
                Route.Groups,
                route,
                Route.BillDetail(
                    groupId = GROUP_ID,
                    expenseId = "dinner",
                    focusCommentId = null,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN a bill of the group beside it WHEN tapping another bill THEN takes its place`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense("dinner", spentAt = thisMorning),
                    expense("taxi", spentAt = thisMorning),
                ),
            )
            navigator.navigate(
                Route.BillDetail(
                    groupId = GROUP_ID,
                    expenseId = "dinner",
                    focusCommentId = null,
                ),
            )

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnExpenseClicked("taxi"))

            // Then
            assertEquals(
                listOf(
                    Route.Home,
                    Route.Groups,
                    route,
                    Route.BillDetail(
                        groupId = GROUP_ID,
                        expenseId = "taxi",
                        focusCommentId = null,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN a bill of the group beside it WHEN opening the stats THEN they take the place of the bill`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedExpenses = listOf(expense("dinner", spentAt = thisMorning)))
            navigator.navigate(
                Route.BillDetail(
                    groupId = GROUP_ID,
                    expenseId = "dinner",
                    focusCommentId = null,
                ),
            )

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnStatsClicked)

            // Then
            assertEquals(
                listOf(Route.Home, Route.Groups, route, Route.GroupStats(GROUP_ID)),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN a bill of the group beside it WHEN protecting the access THEN the profile opens over the bill`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedExpenses = listOf(expense("dinner", spentAt = thisMorning)))
            navigator.navigate(
                Route.BillDetail(
                    groupId = GROUP_ID,
                    expenseId = "dinner",
                    focusCommentId = null,
                ),
            )

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnProtectAccessClicked)

            // Then
            assertEquals(
                listOf(
                    Route.Home,
                    Route.Groups,
                    route,
                    Route.BillDetail(
                        groupId = GROUP_ID,
                        expenseId = "dinner",
                        focusCommentId = null,
                    ),
                    Route.Profile,
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the joined notice WHEN dismissing it THEN it and the protect access leave`() = runTest(testDispatcher) {
        // Given
        prepareScenario(joinedAs = "Bruno")
        assertEquals("Bruno", viewModel.uiState.value.joinedAs)
        assertTrue(viewModel.uiState.value.showsProtectAccess)

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnJoinedNoticeDismissed)

        // Then
        assertNull(viewModel.uiState.value.joinedAs)
        assertFalse(viewModel.uiState.value.showsProtectAccess)
    }

    @Test
    fun `GIVEN another screen over the group WHEN tapping a bill THEN stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedExpenses = listOf(expense("dinner", spentAt = thisMorning)))
        navigator.navigate(Route.EditGroup(GROUP_ID))

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnExpenseClicked("dinner"))

        // Then
        assertEquals(
            listOf(Route.Home, Route.Groups, route, Route.EditGroup(GROUP_ID)),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN an open bill deleted elsewhere WHEN its screen closes THEN says it was deleted once`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedExpenses = listOf(expense("dinner", spentAt = thisMorning)))
            navigator.navigate(
                Route.BillDetail(
                    groupId = GROUP_ID,
                    expenseId = "dinner",
                    focusCommentId = null,
                ),
            )
            deletedBills.postNotice(GROUP_ID)

            // When
            navigator.navigateBack()

            // Then
            assertTrue(viewModel.uiState.value.showsBillDeletedNotice)
            assertNull(deletedBills.observeNoticeGroupId().first())
        }

    @Test
    fun `GIVEN the deleted notice on screen WHEN it was shown THEN it hides`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        deletedBills.postNotice(GROUP_ID)

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnBillDeletedNoticeShown)

        // Then
        assertFalse(viewModel.uiState.value.showsBillDeletedNotice)
    }

    @Test
    fun `GIVEN a bill of another group deleted elsewhere WHEN this group is on top THEN leaves the notice waiting`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            deletedBills.postNotice("group-2")

            // Then
            assertFalse(viewModel.uiState.value.showsBillDeletedNotice)
            assertEquals("group-2", deletedBills.observeNoticeGroupId().first())
        }

    @Test
    fun `GIVEN the screen on top WHEN tapping Editar grupo THEN opens the edit of the group`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val event = GroupDetailUiEvent.OnEditGroupClicked

            // When
            viewModel.onEvent(event)

            // Then
            assertEquals(listOf(Route.Home, Route.Groups, route, Route.EditGroup(GROUP_ID)), navigator.backStack.value)
        }

    @Test
    fun `GIVEN Rachar conta already opened WHEN tapping Editar grupo THEN the back stack stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnSplitBillClicked)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnEditGroupClicked)

            // Then
            assertEquals(
                listOf(
                    Route.Home,
                    Route.Groups,
                    route,
                    Route.SplitBill(
                        groupId = GROUP_ID,
                        expenseId = null,
                        picksGroupFirst = false,
                        scansReceipt = false,
                        duplicatesExpenseId = null,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN this person owes someone WHEN tapping Sair do grupo THEN says to settle first with Acertar`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "bill-1",
                        spentAt = thisMorning,
                    ),
                ),
            )

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)

            // Then
            val dialog = viewModel.uiState.value.exit.dialog
            assertIs<GroupExitDialog.LeaveBlocked>(dialog)
            assertTrue(dialog.canSettle)
            assertEquals(listOf(DebtKind.YOU_OWE), dialog.debts.map { it.kind })
            assertEquals(listOf(6_000L), dialog.debts.map { it.amountMinor })
        }

    @Test
    fun `GIVEN this person is only owed WHEN tapping Sair do grupo THEN says to settle first with Ver saldos`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "bill-1",
                        spentAt = thisMorning,
                        payers = listOf(ExpensePayer(PIERRE, 12_000)),
                    ),
                ),
            )

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)

            // Then
            val dialog = viewModel.uiState.value.exit.dialog
            assertIs<GroupExitDialog.LeaveBlocked>(dialog)
            assertFalse(dialog.canSettle)
            assertEquals(listOf(DebtKind.OWES_YOU), dialog.debts.map { it.kind })
        }

    @Test
    fun `GIVEN a settled balance WHEN tapping Sair do grupo THEN asks first counting the others`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)

            // Then
            assertEquals(
                GroupExitDialog.ConfirmLeave(
                    groupName = "Viagem de Floripa",
                    otherMemberCount = 3,
                    deletesGroup = false,
                ),
                viewModel.uiState.value.exit.dialog,
            )
        }

    @Test
    fun `GIVEN nobody else joined WHEN tapping Sair do grupo THEN says the group goes for good`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(members = listOf(pierre, bruno, carla)))

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)

            // Then
            assertEquals(
                GroupExitDialog.ConfirmLeave(
                    groupName = "Viagem de Floripa",
                    otherMemberCount = 2,
                    deletesGroup = true,
                ),
                viewModel.uiState.value.exit.dialog,
            )
        }

    @Test
    fun `GIVEN the device offline WHEN tapping Sair do grupo THEN nothing opens`() = runTest(testDispatcher) {
        // Given
        prepareScenario(isOnline = false)

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)

        // Then
        assertFalse(viewModel.uiState.value.exit.isOnline)
        assertNull(viewModel.uiState.value.exit.dialog)
    }

    @Test
    fun `GIVEN Sair do grupo asked WHEN confirming THEN leaves and goes back to Grupos`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

        // Then
        assertEquals(listOf(GROUP_ID), groups.leftGroupIds)
        assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
        assertTrue(actions.isEmpty())
    }

    @Test
    fun `GIVEN the server unreachable WHEN confirming Sair THEN says so and stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario(exitError = IllegalStateException("offline"))
        viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

        // Then
        assertEquals(listOf<GroupDetailUiAction>(GroupDetailUiAction.ShowLeaveError), actions)
        assertNull(viewModel.uiState.value.exit.dialog)
        assertFalse(viewModel.uiState.value.exit.isRunning)
        assertEquals(listOf(Route.Home, Route.Groups, route), navigator.backStack.value)
    }

    @Test
    fun `GIVEN the server knows of a balance WHEN confirming Sair THEN says to settle first`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(exitOutcome = GroupExitOutcome.HAS_BALANCE)
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

            // Then
            assertIs<GroupExitDialog.LeaveBlocked>(viewModel.uiState.value.exit.dialog)
            assertFalse(viewModel.uiState.value.exit.isRunning)
            assertEquals(listOf(Route.Home, Route.Groups, route), navigator.backStack.value)
        }

    @Test
    fun `GIVEN Acerte antes de sair open WHEN the sync brings the bill THEN lists it and offers Acertar`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(exitOutcome = GroupExitOutcome.HAS_BALANCE)
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

            // When
            expenses.expenses.value = listOf(
                expense(
                    id = "bill-1",
                    spentAt = nowMillis,
                ),
            )

            // Then
            val dialog = assertIs<GroupExitDialog.LeaveBlocked>(viewModel.uiState.value.exit.dialog)
            assertEquals(listOf(PIERRE to ANA), dialog.debts.map { it.fromMemberId to it.toMemberId })
            assertTrue(dialog.canSettle)
        }

    @Test
    fun `GIVEN the server still answering WHEN dismissing the dialog THEN it stays open`() = runTest(testDispatcher) {
        // Given
        prepareScenario(exitGate = CompletableDeferred())
        viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)
        viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnGroupExitDismissed)

        // Then
        assertIs<GroupExitDialog.ConfirmLeave>(viewModel.uiState.value.exit.dialog)
        assertTrue(viewModel.uiState.value.exit.isRunning)
    }

    @Test
    fun `GIVEN Sair do grupo asked WHEN dismissing THEN the dialog closes and nobody leaves`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitDismissed)

            // Then
            assertNull(viewModel.uiState.value.exit.dialog)
            assertTrue(groups.leftGroupIds.isEmpty())
        }

    @Test
    fun `GIVEN Acerte antes de sair open WHEN tapping Acertar THEN opens Registrar pagamento to the creditor`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "bill-1",
                        spentAt = thisMorning,
                    ),
                ),
            )
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

            // Then
            assertNull(viewModel.uiState.value.exit.dialog)
            assertEquals(
                listOf(
                    Route.Home,
                    Route.Groups,
                    route,
                    Route.RegisterPayment(
                        groupId = GROUP_ID,
                        fromMemberId = PIERRE,
                        toMemberId = ANA,
                        currency = GroupCurrency.USD,
                        offersReceiverKeys = true,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN someone still owes WHEN tapping Apagar grupo THEN lists every pair still open`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "bill-1",
                        spentAt = thisMorning,
                        shares = listOf(share(BRUNO, 6_000), share(CARLA, 6_000)),
                    ),
                ),
            )

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnDeleteGroupClicked)

            // Then
            val dialog = viewModel.uiState.value.exit.dialog
            assertIs<GroupExitDialog.DeleteBlocked>(dialog)
            assertEquals(listOf(DebtKind.BETWEEN_OTHERS, DebtKind.BETWEEN_OTHERS), dialog.debts.map { it.kind })
        }

    @Test
    fun `GIVEN the open balances dialog WHEN tapping Ver saldos THEN picks the Saldos tab`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedExpenses = listOf(
                expense(
                    id = "bill-1",
                    spentAt = thisMorning,
                ),
            ),
        )
        viewModel.onEvent(GroupDetailUiEvent.OnDeleteGroupClicked)

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

        // Then
        assertEquals(GroupTab.BALANCES, viewModel.uiState.value.tab)
        assertEquals(listOf(Route.Home, Route.Groups, route), navigator.backStack.value)
        assertTrue(groups.deletedGroupIds.isEmpty())
    }

    @Test
    fun `GIVEN everyone settled WHEN tapping Apagar grupo THEN asks first counting bills and members`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "bill-1",
                        spentAt = thisMorning,
                        shares = listOf(share(ANA, 12_000)),
                    ),
                ),
            )

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnDeleteGroupClicked)

            // Then
            assertEquals(
                GroupExitDialog.ConfirmDelete(
                    groupName = "Viagem de Floripa",
                    billCount = 1,
                    memberCount = 4,
                ),
                viewModel.uiState.value.exit.dialog,
            )
        }

    @Test
    fun `GIVEN Apagar grupo asked WHEN confirming THEN deletes it and goes back to Grupos`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(GroupDetailUiEvent.OnDeleteGroupClicked)

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

        // Then
        assertEquals(listOf(GROUP_ID), groups.deletedGroupIds)
        assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN someone else deleted the group WHEN a sync takes it off THEN says so and stays until asked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            deletions.post(
                GroupDeletion(
                    groupId = GROUP_ID,
                    groupName = "Viagem de Floripa",
                    deletedByName = "Ana",
                    failure = null,
                ),
            )

            // When
            groups.groups.value = emptyList()

            // Then
            assertEquals(
                GroupDeletedNotice(
                    groupName = "Viagem de Floripa",
                    deletedByName = "Ana",
                ),
                viewModel.uiState.value.exit.deletedNotice,
            )
            assertEquals(listOf(Route.Home, Route.Groups, route), navigator.backStack.value)
            assertTrue(deletions.observeDeletions().first().isEmpty())
        }

    @Test
    fun `GIVEN its own deletion turned down WHEN the group leaves the device THEN closes with no Grupo apagado`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            deletions.post(
                GroupDeletion(
                    groupId = GROUP_ID,
                    groupName = "Viagem de Floripa",
                    deletedByName = null,
                    failure = GroupDeleteFailure.FAILED,
                ),
            )

            // When
            groups.groups.value = emptyList()

            // Then
            assertNull(viewModel.uiState.value.exit.deletedNotice)
            assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
            assertEquals(1, deletions.observeDeletions().first().size)
        }

    @Test
    fun `GIVEN Grupo apagado shown WHEN tapping Voltar para Grupos THEN goes back to Grupos`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            deletions.post(
                GroupDeletion(
                    groupId = GROUP_ID,
                    groupName = "Viagem de Floripa",
                    deletedByName = "Ana",
                    failure = null,
                ),
            )
            groups.groups.value = emptyList()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnBackToGroupsClicked)

            // Then
            assertNull(viewModel.uiState.value.exit.deletedNotice)
            assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a bill open over a group someone else deleted WHEN the bill closes THEN Grupo apagado shows`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.navigate(
                Route.BillDetail(
                    groupId = GROUP_ID,
                    expenseId = "bill-1",
                    focusCommentId = null,
                ),
            )
            deletions.post(
                GroupDeletion(
                    groupId = GROUP_ID,
                    groupName = "Viagem de Floripa",
                    deletedByName = null,
                    failure = null,
                ),
            )
            groups.groups.value = emptyList()

            // When
            navigator.navigateBack()

            // Then
            assertEquals(
                GroupDeletedNotice(
                    groupName = "Viagem de Floripa",
                    deletedByName = null,
                ),
                viewModel.uiState.value.exit.deletedNotice,
            )
        }

    @Test
    fun `GIVEN a group nobody pinned WHEN the screen opens THEN the header is not pinned`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        val header = viewModel.uiState.value.header

        // Then
        assertFalse(header.isPinned)
    }

    @Test
    fun `GIVEN the group pinned to Inicio WHEN the screen opens THEN the header is pinned`() = runTest(testDispatcher) {
        // Given
        prepareScenario(pinnedGroupIds = setOf(GROUP_ID))

        // When
        val header = viewModel.uiState.value.header

        // Then
        assertTrue(header.isPinned)
    }

    @Test
    fun `GIVEN only another group pinned WHEN the screen opens THEN the header is not pinned`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(pinnedGroupIds = setOf("group-2"))

            // When
            val header = viewModel.uiState.value.header

            // Then
            assertFalse(header.isPinned)
        }

    @Test
    fun `GIVEN the screen open WHEN a sync brings a pin made on another device THEN the header is pinned`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val pinnedElsewhere = setOf(GROUP_ID)

            // When
            pins.pinnedGroupIds.value = pinnedElsewhere

            // Then
            assertTrue(viewModel.uiState.value.header.isPinned)
        }

    @Test
    fun `GIVEN the group pinned WHEN a sync brings its unpin THEN the header is not pinned`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(pinnedGroupIds = setOf(GROUP_ID))
            val unpinnedElsewhere = emptySet<String>()

            // When
            pins.pinnedGroupIds.value = unpinnedElsewhere

            // Then
            assertFalse(viewModel.uiState.value.header.isPinned)
        }

    @Test
    fun `GIVEN a group not pinned WHEN tapping Fixar no Inicio THEN pins it now and the header shows it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val event = GroupDetailUiEvent.OnPinToggled

            // When
            viewModel.onEvent(event)

            // Then
            assertEquals(
                listOf(
                    Triple(
                        first = GROUP_ID,
                        second = true,
                        third = nowMillis,
                    ),
                ),
                pins.pinUpdates,
            )
            assertTrue(viewModel.uiState.value.header.isPinned)
        }

    @Test
    fun `GIVEN the group pinned WHEN tapping Desafixar do Inicio THEN unpins it now and the header shows it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(pinnedGroupIds = setOf(GROUP_ID, "group-2"))
            val event = GroupDetailUiEvent.OnPinToggled

            // When
            viewModel.onEvent(event)

            // Then
            assertEquals(
                listOf(
                    Triple(
                        first = GROUP_ID,
                        second = false,
                        third = nowMillis,
                    ),
                ),
                pins.pinUpdates,
            )
            assertEquals(setOf("group-2"), pins.pinnedGroupIds.value)
            assertFalse(viewModel.uiState.value.header.isPinned)
        }

    @Test
    fun `GIVEN the group just pinned WHEN tapping the item again THEN unpins it`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(GroupDetailUiEvent.OnPinToggled)

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnPinToggled)

        // Then
        assertEquals(listOf(true, false), pins.pinUpdates.map { it.second })
        assertFalse(viewModel.uiState.value.header.isPinned)
    }

    @Test
    fun `GIVEN the screen on top WHEN tapping Fixar no Inicio THEN the back stack stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val event = GroupDetailUiEvent.OnPinToggled

        // When
        viewModel.onEvent(event)

        // Then
        assertEquals(listOf(Route.Home, Route.Groups, route), navigator.backStack.value)
        assertTrue(actions.isEmpty())
    }

    @Test
    fun `GIVEN Room not read yet WHEN tapping Fixar no Inicio THEN nothing is pinned`() = runTest(testDispatcher) {
        // Given
        prepareScenario(isRoomRead = false)
        val event = GroupDetailUiEvent.OnPinToggled

        // When
        viewModel.onEvent(event)

        // Then
        assertTrue(pins.pinUpdates.isEmpty())
        assertTrue(pins.pinnedGroupIds.value.isEmpty())
    }

    @Test
    fun `GIVEN the group gone while covered WHEN tapping Fixar no Inicio THEN nothing is pinned`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnInviteClicked)
            groups.groups.value = emptyList()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnPinToggled)

            // Then
            assertTrue(pins.pinUpdates.isEmpty())
            assertTrue(pins.pinnedGroupIds.value.isEmpty())
        }

    @Test
    fun `GIVEN the device fails to save the pin WHEN tapping Fixar no Inicio THEN the header stays unpinned`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            pins.updatePinnedError = IllegalStateException("disk full")

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnPinToggled)

            // Then
            assertEquals(
                listOf(
                    Triple(
                        first = GROUP_ID,
                        second = true,
                        third = nowMillis,
                    ),
                ),
                pins.pinUpdates,
            )
            assertFalse(viewModel.uiState.value.header.isPinned)
        }

    @Test
    fun `GIVEN the group opened from Inicio WHEN confirming Sair THEN goes back to Grupos above Inicio`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(routesBelow = emptyList())
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

            // Then
            assertEquals(listOf(GROUP_ID), groups.leftGroupIds)
            assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the group opened from Inicio WHEN confirming Apagar THEN goes back to Grupos above Inicio`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(routesBelow = emptyList())
            viewModel.onEvent(GroupDetailUiEvent.OnDeleteGroupClicked)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

            // Then
            assertEquals(listOf(GROUP_ID), groups.deletedGroupIds)
            assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
        }

    @Test
    fun `GIVEN Grupo apagado on a group opened from Inicio WHEN tapping Voltar para Grupos THEN opens Grupos`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(routesBelow = emptyList())
            deletions.post(
                GroupDeletion(
                    groupId = GROUP_ID,
                    groupName = "Viagem de Floripa",
                    deletedByName = "Ana",
                    failure = null,
                ),
            )
            groups.groups.value = emptyList()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnBackToGroupsClicked)

            // Then
            assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a group on the device WHEN the screen opens THEN tracks nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedExpenses = listOf(
                expense(
                    id = "bill-1",
                    spentAt = thisMorning,
                ),
            ),
        )

        // When
        val tracked = trackedEvents.toList()

        // Then
        assertTrue(tracked.isEmpty())
    }

    @Test
    fun `GIVEN the screen on top WHEN tapping back THEN tracks nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnBackClicked)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN Esta conta foi apagada on screen WHEN it was shown THEN tracks nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnBillDeletedNoticeShown)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the recorded payment notice WHEN it goes away THEN tracks nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnRecordedPaymentNoticeShown)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the simplify debts conflict notice WHEN it goes away THEN tracks nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnSimplifyConflictDismissed)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the screen on top WHEN tapping Rachar conta THEN tracks split_bill_clicked with only the source`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnSplitBillClicked)

            // Then
            assertEquals(listOf("split_bill_clicked" to fromGroupDetail), trackedEvents)
        }

    @Test
    fun `GIVEN the screen on top WHEN tapping Convidar THEN tracks invite_clicked with only the source`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnInviteClicked)

            // Then
            assertEquals(listOf("invite_clicked" to fromGroupDetail), trackedEvents)
        }

    @Test
    fun `GIVEN the screen on top WHEN tapping Sair do grupo THEN tracks leave_group_clicked with only the source`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)

            // Then
            assertEquals(listOf("leave_group_clicked" to fromGroupDetail), trackedEvents)
        }

    @Test
    fun `GIVEN the screen on top WHEN tapping See all THEN tracks group_see_all_bills_clicked without params`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedExpenses = listOf(expense("dinner", spentAt = thisMorning)))

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnSeeAllBillsClicked)

            // Then
            assertEquals(listOf("group_see_all_bills_clicked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN the screen on top WHEN tapping Apagar grupo THEN tracks delete_group_clicked with only the source`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnDeleteGroupClicked)

            // Then
            assertEquals(listOf("delete_group_clicked" to fromGroupDetail), trackedEvents)
        }

    @Test
    fun `GIVEN a bill on the list WHEN tapping it THEN tracks bill_clicked without the bill id`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "bill-1",
                        spentAt = thisMorning,
                    ),
                ),
            )

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnExpenseClicked("bill-1"))

            // Then
            assertEquals(listOf("bill_clicked" to fromGroupDetail), trackedEvents)
        }

    @Test
    fun `GIVEN this person owes Ana WHEN tapping Acertar on the balance card THEN tracks settle_clicked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "bill-1",
                        spentAt = thisMorning,
                    ),
                ),
            )

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnSettleClicked)

            // Then
            assertEquals(listOf("settle_clicked" to fromGroupDetail), trackedEvents)
        }

    @Test
    fun `GIVEN a pair on Saldos WHEN tapping it THEN tracks debt_clicked without the member ids`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "bill-1",
                        spentAt = thisMorning,
                    ),
                ),
            )

            // When
            viewModel.onEvent(
                GroupDetailUiEvent.OnDebtClicked(
                    fromMemberId = PIERRE,
                    toMemberId = ANA,
                ),
            )

            // Then
            assertEquals(listOf("debt_clicked" to fromGroupDetail), trackedEvents)
        }

    @Test
    fun `GIVEN a payment on the list WHEN asking to delete it THEN tracks payment_delete_clicked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedSettlements = listOf(settlement(id = "pay-1")))

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnPaymentDeleteClicked("pay-1"))

            // Then
            assertEquals(listOf("payment_delete_clicked" to fromGroupDetail), trackedEvents)
        }

    @Test
    fun `GIVEN a payment on the list WHEN tapping it THEN tracks payment_clicked without the payment id`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedSettlements = listOf(settlement(id = "pay-1")))

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnPaymentClicked("pay-1"))

            // Then
            assertEquals(listOf("payment_clicked" to fromGroupDetail), trackedEvents)
        }

    @Test
    fun `GIVEN the payment notice WHEN tapping Desfazer THEN tracks payment_undo_clicked with only the source`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnUndoPaymentClicked)

            // Then
            assertEquals(listOf("payment_undo_clicked" to fromGroupDetail), trackedEvents)
        }

    @Test
    fun `GIVEN just joined as Bruno WHEN tapping Proteja seu acesso THEN tracks protect_access_clicked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(joinedAs = "Bruno")

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnProtectAccessClicked)

            // Then
            assertEquals(listOf("protect_access_clicked" to fromGroupDetail), trackedEvents)
        }

    @Test
    fun `GIVEN just joined as Bruno WHEN tapping the X of the notice THEN tracks joined_notice_dismissed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(joinedAs = "Bruno")

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnJoinedNoticeDismissed)

            // Then
            assertEquals(listOf("joined_notice_dismissed" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN Saldos picked WHEN tapping Como funciona THEN tracks simplify_debts_info_clicked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnTabSelected(GroupTab.BALANCES))
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnSimplifyDebtsInfoClicked)

            // Then
            assertEquals(listOf("simplify_debts_info_clicked" to fromGroupDetail), trackedEvents)
        }

    @Test
    fun `GIVEN the simplify debts conflict notice WHEN tapping Ver na Atividade THEN tracks it with only the source`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnSimplifyConflictActivityClicked)

            // Then
            assertEquals(listOf("simplify_conflict_activity_clicked" to fromGroupDetail), trackedEvents)
        }

    @Test
    fun `GIVEN the screen on top WHEN tapping Estatisticas THEN tracks group_stats_clicked with no params`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnStatsClicked)

            // Then
            assertEquals(listOf("group_stats_clicked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN the screen on top WHEN tapping Editar grupo THEN tracks edit_group_clicked with no params`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnEditGroupClicked)

            // Then
            assertEquals(listOf("edit_group_clicked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN Grupo apagado shown WHEN tapping Voltar para Grupos THEN tracks group_deleted_back_clicked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            deletions.post(
                GroupDeletion(
                    groupId = GROUP_ID,
                    groupName = "Viagem de Floripa",
                    deletedByName = "Ana",
                    failure = null,
                ),
            )
            groups.groups.value = emptyList()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnBackToGroupsClicked)

            // Then
            assertEquals(listOf("group_deleted_back_clicked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN no payment asked to delete WHEN a confirmation arrives THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedSettlements = listOf(settlement(id = "pay-1")))

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnPaymentDeleteConfirmed)

        // Then
        assertEquals(emptyList(), trackedEvents)
    }

    @Test
    fun `GIVEN no Grupo apagado notice WHEN Voltar para Grupos arrives THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnBackToGroupsClicked)

        // Then
        assertEquals(emptyList(), trackedEvents)
    }

    @Test
    fun `GIVEN Apagar este acerto asked WHEN confirming THEN tracks payment_delete_confirmed with no params`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedSettlements = listOf(settlement(id = "pay-1")))
            viewModel.onEvent(GroupDetailUiEvent.OnPaymentDeleteClicked("pay-1"))
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnPaymentDeleteConfirmed)

            // Then
            assertEquals(listOf("payment_delete_confirmed" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN the teach question WHEN tapping Ensinar THEN tracks category_teach_clicked with no params`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            teach.post(teachOffer)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnTeachClicked)

            // Then
            assertEquals(listOf("category_teach_clicked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN the teach question WHEN tapping Agora nao THEN tracks category_teach_dismissed with no params`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            teach.post(teachOffer)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnTeachDismissed)

            // Then
            assertEquals(listOf("category_teach_dismissed" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN asked which word WHEN picking aluguel THEN tracks category_teach_word_picked without the word`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            teach.post(teachOffer)
            viewModel.onEvent(GroupDetailUiEvent.OnTeachClicked)
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnTeachWordPicked("aluguel"))

            // Then
            assertEquals(listOf("category_teach_word_picked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN a word picked to teach WHEN confirming THEN tracks category_teach_confirmed with no params`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            teach.post(teachOffer)
            viewModel.onEvent(GroupDetailUiEvent.OnTeachClicked)
            viewModel.onEvent(GroupDetailUiEvent.OnTeachWordPicked("aluguel"))
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnTeachConfirmed)

            // Then
            assertEquals(listOf("category_teach_confirmed" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN a word picked to teach WHEN confirming twice THEN tracks category_teach_confirmed once`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            teach.post(teachOffer)
            viewModel.onEvent(GroupDetailUiEvent.OnTeachClicked)
            viewModel.onEvent(GroupDetailUiEvent.OnTeachWordPicked("aluguel"))
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnTeachConfirmed)
            viewModel.onEvent(GroupDetailUiEvent.OnTeachConfirmed)

            // Then
            assertEquals(listOf("category_teach_confirmed" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN the teach question closed WHEN a late Agora nao arrives THEN tracks nothing more`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            teach.post(teachOffer)
            viewModel.onEvent(GroupDetailUiEvent.OnTeachDismissed)
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnTeachDismissed)

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN the screen on top WHEN tapping Membros THEN tracks group_tab_clicked with the tab`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnTabSelected(GroupTab.MEMBERS))

            // Then
            assertEquals(listOf("group_tab_clicked" to mapOf<String, Any>("tab" to GroupTab.MEMBERS)), trackedEvents)
        }

    @Test
    fun `GIVEN the group drawn alone WHEN its rail opens Contatos THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnRailTabClicked(HomeTab.CONTACTS))

        // Then
        assertEquals(emptyList(), trackedEvents)
    }

    @Test
    fun `GIVEN a group not pinned WHEN tapping Fixar no Inicio THEN tracks group_pin_toggled as pinned`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnPinToggled)

            // Then
            assertEquals(listOf("group_pin_toggled" to mapOf<String, Any>("is_pinned" to true)), trackedEvents)
        }

    @Test
    fun `GIVEN the group pinned WHEN tapping Desafixar do Inicio THEN tracks group_pin_toggled as not pinned`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(pinnedGroupIds = setOf(GROUP_ID))

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnPinToggled)

            // Then
            assertEquals(listOf("group_pin_toggled" to mapOf<String, Any>("is_pinned" to false)), trackedEvents)
        }

    @Test
    fun `GIVEN the group just pinned WHEN tapping the item again THEN tracks it as not pinned`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnPinToggled)
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnPinToggled)

            // Then
            assertEquals(listOf("group_pin_toggled" to mapOf<String, Any>("is_pinned" to false)), trackedEvents)
        }

    @Test
    fun `GIVEN Room not read yet WHEN tapping Fixar no Inicio THEN tracks nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(isRoomRead = false)

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnPinToggled)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the group gone while covered WHEN tapping Fixar no Inicio THEN tracks no pin`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnInviteClicked)
            groups.groups.value = emptyList()
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnPinToggled)

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN Sair do grupo asked WHEN confirming THEN tracks group_exit_confirmed on confirm_leave`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

            // Then
            assertEquals(listOf("group_exit_confirmed" to exitParams(GroupExitDialogKind.CONFIRM_LEAVE)), trackedEvents)
        }

    @Test
    fun `GIVEN Sair do grupo asked WHEN dismissing THEN tracks group_exit_cancelled on confirm_leave`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitDismissed)

            // Then
            assertEquals(listOf("group_exit_cancelled" to exitParams(GroupExitDialogKind.CONFIRM_LEAVE)), trackedEvents)
        }

    @Test
    fun `GIVEN Acerte antes de sair open WHEN tapping Acertar THEN tracks group_exit_confirmed on leave_blocked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "bill-1",
                        spentAt = thisMorning,
                    ),
                ),
            )
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

            // Then
            assertEquals(listOf("group_exit_confirmed" to exitParams(GroupExitDialogKind.LEAVE_BLOCKED)), trackedEvents)
        }

    @Test
    fun `GIVEN Acerte antes de sair open WHEN dismissing THEN tracks group_exit_cancelled on leave_blocked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "bill-1",
                        spentAt = thisMorning,
                    ),
                ),
            )
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitDismissed)

            // Then
            assertEquals(listOf("group_exit_cancelled" to exitParams(GroupExitDialogKind.LEAVE_BLOCKED)), trackedEvents)
        }

    @Test
    fun `GIVEN Apagar grupo asked WHEN confirming THEN tracks group_exit_confirmed on confirm_delete`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnDeleteGroupClicked)
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

            // Then
            assertEquals(
                listOf("group_exit_confirmed" to exitParams(GroupExitDialogKind.CONFIRM_DELETE)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN Apagar grupo asked WHEN dismissing THEN tracks group_exit_cancelled on confirm_delete`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnDeleteGroupClicked)
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitDismissed)

            // Then
            assertEquals(
                listOf("group_exit_cancelled" to exitParams(GroupExitDialogKind.CONFIRM_DELETE)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN an open balance WHEN tapping Ver saldos on Apagar grupo THEN tracks it on delete_blocked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "bill-1",
                        spentAt = thisMorning,
                    ),
                ),
            )
            viewModel.onEvent(GroupDetailUiEvent.OnDeleteGroupClicked)
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

            // Then
            assertEquals(
                listOf("group_exit_confirmed" to exitParams(GroupExitDialogKind.DELETE_BLOCKED)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN Ainda ha saldo em aberto open WHEN dismissing THEN tracks group_exit_cancelled on delete_blocked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    expense(
                        id = "bill-1",
                        spentAt = thisMorning,
                    ),
                ),
            )
            viewModel.onEvent(GroupDetailUiEvent.OnDeleteGroupClicked)
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitDismissed)

            // Then
            assertEquals(
                listOf("group_exit_cancelled" to exitParams(GroupExitDialogKind.DELETE_BLOCKED)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN no dialog open WHEN confirming one THEN tracks nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN no dialog open WHEN dismissing one THEN tracks nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnGroupExitDismissed)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN Sair confirmed and the server still answering WHEN dismissing THEN tracks no cancel`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(exitGate = CompletableDeferred())
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitDismissed)

            // Then
            assertEquals(
                listOf(
                    "leave_group_clicked" to fromGroupDetail,
                    "group_exit_confirmed" to exitParams(GroupExitDialogKind.CONFIRM_LEAVE),
                ),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN Sair confirmed and the server still answering WHEN confirming again THEN tracks no second confirm`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(exitGate = CompletableDeferred())
            viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN Sair failed and its dialog closed WHEN dismissing THEN tracks nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(exitError = IllegalStateException("offline"))
        viewModel.onEvent(GroupDetailUiEvent.OnLeaveGroupClicked)
        viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)
        trackedEvents.clear()

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnGroupExitDismissed)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN Apagar este acerto asked WHEN dismissing THEN tracks payment_delete_cancelled with no params`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedSettlements = listOf(settlement(id = "pay-1")))
            viewModel.onEvent(GroupDetailUiEvent.OnPaymentDeleteClicked("pay-1"))
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnPaymentDeleteDismissed)

            // Then
            assertEquals(listOf("payment_delete_cancelled" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN no delete question open WHEN dismissing it THEN tracks nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedSettlements = listOf(settlement(id = "pay-1")))

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnPaymentDeleteDismissed)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN an unknown payment asked to delete WHEN dismissing the question THEN tracks no cancel`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedSettlements = listOf(settlement(id = "pay-1")))
            viewModel.onEvent(GroupDetailUiEvent.OnPaymentDeleteClicked("pay-unknown"))
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnPaymentDeleteDismissed)

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN Apagar este acerto confirmed WHEN the alert also dismisses THEN tracks no cancel`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedSettlements = listOf(settlement(id = "pay-1")))
            viewModel.onEvent(GroupDetailUiEvent.OnPaymentDeleteClicked("pay-1"))
            viewModel.onEvent(GroupDetailUiEvent.OnPaymentDeleteConfirmed)
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnPaymentDeleteDismissed)

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    private val fromGroupDetail = mapOf<String, Any>("source" to "group_detail")

    private fun exitParams(dialog: GroupExitDialogKind): Map<String, Any> = mapOf(
        "dialog" to dialog,
        "source" to "group_detail",
    )

    private fun settlement(id: String): Settlement = Settlement(
        id = id,
        groupId = GROUP_ID,
        fromMemberId = PIERRE,
        toMemberId = ANA,
        currency = GroupCurrency.USD,
        amountMinor = 5_000,
        method = SettlementMethod.PIX,
        paidAt = thisAfternoon,
        isPending = false,
        updatedAt = 0L,
    )

    private fun ExpenseDay.ids(): List<String> = entries.map { it.id }

    private var route = Route.GroupDetail(
        groupId = GROUP_ID,
        joinedAs = null,
        tab = GroupTab.EXPENSES,
        isOverBill = false,
    )

    private val nowMillis = Instant.parse("2026-10-30T15:00:00Z").toEpochMilliseconds()
    private val thisMorning = Instant.parse("2026-10-30T09:00:00Z").toEpochMilliseconds()
    private val thisAfternoon = Instant.parse("2026-10-30T13:00:00Z").toEpochMilliseconds()
    private val yesterdayEvening = Instant.parse("2026-10-29T20:00:00Z").toEpochMilliseconds()
    private val weekAgo = Instant.parse("2026-10-23T15:00:00Z").toEpochMilliseconds()

    // Why: São Paulo, with no daylight saving since 2019, as a fixed offset: the JS target has no time-zone database.
    private val saoPaulo = UtcOffset(hours = -3).asTimeZone()

    // Why: 22:00 of the 29th in São Paulo, while UTC is already on the 30th.
    private val lateEveningInSaoPaulo = Instant.parse("2026-10-30T01:00:00Z").toEpochMilliseconds()

    // Why: 09:00 of the 30th in São Paulo, the same UTC day as the late dinner.
    private val thisMorningInSaoPaulo = Instant.parse("2026-10-30T12:00:00Z").toEpochMilliseconds()

    private val ana = member(
        id = ANA,
        name = "Ana",
        color = AvatarColor.PEACH,
        hasJoined = true,
    )
    private val pierre = member(
        id = PIERRE,
        name = "Pierre",
        color = AvatarColor.BLUE,
        isMe = true,
        hasJoined = true,
    )
    private val bruno = member(
        id = BRUNO,
        name = "Bruno",
        color = AvatarColor.GREEN,
    )
    private val carla = member(
        id = CARLA,
        name = "Carla",
        color = AvatarColor.LILAC,
    )
    private val diego = member(
        id = DIEGO,
        name = "Diego",
        color = AvatarColor.SAND,
    )
    private val elisa = member(
        id = ELISA,
        name = "Elisa",
        color = AvatarColor.PEACH,
    )

    private val trip = Group(
        id = GROUP_ID,
        name = "Viagem de Floripa",
        type = GroupType.TRIP,
        color = AvatarColor.LILAC,
        shape = GroupShape.SQUARE,
        photo = null,
        currency = GroupCurrency.USD,
        members = listOf(ana, pierre, bruno, carla),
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
        color: AvatarColor,
        isMe: Boolean = false,
        hasJoined: Boolean = false,
    ): GroupMember = GroupMember(
        id = id,
        name = name,
        avatarColor = color,
        isMe = isMe,
        hasJoined = hasJoined,
        userId = null,
        inviteCode = null,
        photoUrl = null,
    )

    private fun share(
        memberId: String,
        amountMinor: Long,
    ): ExpenseShare = ExpenseShare(
        memberId = memberId,
        amountMinor = amountMinor,
        weight = 1,
    )

    private fun expense(
        id: String,
        spentAt: Long,
        amountMinor: Long = 12_000,
        description: String = "Conta $id",
        groupId: String = GROUP_ID,
        payers: List<ExpensePayer> = listOf(ExpensePayer(ANA, amountMinor)),
        shares: List<ExpenseShare> = listOf(share(ANA, amountMinor / 2), share(PIERRE, amountMinor / 2)),
        isPending: Boolean = false,
        categoryId: String? = null,
    ): Expense = Expense(
        id = id,
        groupId = groupId,
        description = description,
        currency = GroupCurrency.USD,
        amountMinor = amountMinor,
        splitMode = SplitMode.EQUAL,
        payers = payers,
        shares = shares,
        items = null,
        categoryId = categoryId,
        spentAt = spentAt,
        isPending = isPending,
        updatedAt = spentAt,
        updatedByMemberId = null,
    )

    @Test
    fun `GIVEN the group was just joined as Bruno WHEN the screen opens THEN says Bruno joined`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(joinedAs = "Bruno")

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals("Bruno", state.joinedAs)
        }

    @Test
    fun `GIVEN the screen opened from the groups list WHEN it opens THEN there is no joined notice`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(joinedAs = null)

            // When
            val state = viewModel.uiState.value

            // Then
            assertNull(state.joinedAs)
        }

    @Test
    fun `GIVEN just joined with a local only account WHEN the screen opens THEN asks to protect the access`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                joinedAs = "Bruno",
                accountStatus = AccountStatus.LocalOnly,
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isAccountUnprotected)
            assertTrue(state.showsProtectAccess)
        }

    @Test
    fun `GIVEN just joined with an anonymous account WHEN the screen opens THEN asks to protect the access`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                joinedAs = "Bruno",
                accountStatus = AccountStatus.Anonymous(FakeAccountRepository.ANONYMOUS_USER_ID),
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.showsProtectAccess)
        }

    @Test
    fun `GIVEN just joined with Apple WHEN the screen opens THEN does not ask to protect the access`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                joinedAs = "Bruno",
                accountStatus = AccountStatus.Connected(FakeAccountRepository.CONNECTED_USER_ID, AccountProvider.APPLE),
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertFalse(state.isAccountUnprotected)
            assertFalse(state.showsProtectAccess)
        }

    @Test
    fun `GIVEN asked to protect the access WHEN Google gets connected THEN stops asking`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            joinedAs = "Bruno",
            accountStatus = AccountStatus.Anonymous(FakeAccountRepository.ANONYMOUS_USER_ID),
        )

        // When
        account.status = AccountStatus.Connected(FakeAccountRepository.CONNECTED_USER_ID, AccountProvider.GOOGLE)

        // Then
        assertFalse(viewModel.uiState.value.showsProtectAccess)
        assertEquals("Bruno", viewModel.uiState.value.joinedAs)
    }

    @Test
    fun `GIVEN opened from the groups list with Google WHEN Google is removed THEN does not ask to protect`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                joinedAs = null,
                accountStatus = AccountStatus.Connected(
                    FakeAccountRepository.CONNECTED_USER_ID,
                    AccountProvider.GOOGLE,
                ),
            )

            // When
            account.status = AccountStatus.Anonymous(FakeAccountRepository.CONNECTED_USER_ID)

            // Then
            assertFalse(viewModel.uiState.value.isAccountUnprotected)
            assertFalse(viewModel.uiState.value.showsProtectAccess)
        }

    @Test
    fun `GIVEN asked to protect the access WHEN tapping it THEN opens the profile over the expenses`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(joinedAs = "Bruno")

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnProtectAccessClicked)

            // Then
            assertEquals(
                listOf(
                    Route.Home,
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = GROUP_ID,
                        joinedAs = "Bruno",
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                    Route.Profile,
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN another screen on top WHEN tapping protect the access THEN the back stack stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(joinedAs = "Bruno")
            navigator.navigate(Route.Invite(GROUP_ID, isNewGroup = false))

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnProtectAccessClicked)

            // Then
            assertEquals(
                listOf(
                    Route.Home,
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = GROUP_ID,
                        joinedAs = "Bruno",
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                    Route.Invite(GROUP_ID, isNewGroup = false),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the group read WHEN tapping Export group data THEN asks for the format`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnExportClicked)

        // Then
        assertTrue(viewModel.uiState.value.showsExportFormats)
        assertTrue(actions.isEmpty())
    }

    @Test
    fun `GIVEN Room not read yet WHEN tapping Export group data THEN no format is asked`() = runTest(testDispatcher) {
        // Given
        prepareScenario(isRoomRead = false)

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnExportClicked)

        // Then
        assertFalse(viewModel.uiState.value.showsExportFormats)
    }

    @Test
    fun `GIVEN the group read WHEN tapping Export group data THEN tracks group_export_clicked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnExportClicked)

            // Then
            assertEquals(listOf("group_export_clicked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN the formats asked offline WHEN picking CSV THEN saves the group file made from the device`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                isOnline = false,
                storedExpenses = listOf(
                    expense(
                        id = "dinner",
                        spentAt = thisMorning,
                        description = "Jantar no centro",
                    ),
                ),
            )
            viewModel.onEvent(GroupDetailUiEvent.OnExportClicked)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnExportFormatPicked(GroupExportFormat.CSV, exportWords))
            val action = actions.last()

            // Then
            val file = assertIs<GroupDetailUiAction.SaveExport>(action).file
            assertEquals("Viagem-de-Floripa-2026-10-30.csv", file.fileName)
            assertEquals(GroupExportFormat.CSV, file.format)
            val text = file.bytes.decodeToString()
            assertTrue(text.contains("Contas"), text)
            assertTrue(text.contains("Data,Descrição"), text)
            assertTrue(text.contains("Jantar no centro"), text)
        }

    @Test
    fun `GIVEN the formats asked WHEN picking Excel THEN saves a non empty xlsx file`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(GroupDetailUiEvent.OnExportClicked)

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnExportFormatPicked(GroupExportFormat.XLSX, exportWords))
        val action = actions.last()

        // Then
        val file = assertIs<GroupDetailUiAction.SaveExport>(action).file
        assertEquals("Viagem-de-Floripa-2026-10-30.xlsx", file.fileName)
        assertEquals(GroupExportFormat.XLSX, file.format)
        assertTrue(file.bytes.isNotEmpty())
    }

    @Test
    fun `GIVEN the formats asked WHEN picking one THEN the formats close`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(GroupDetailUiEvent.OnExportClicked)

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnExportFormatPicked(GroupExportFormat.JSON, exportWords))

        // Then
        assertFalse(viewModel.uiState.value.showsExportFormats)
    }

    @Test
    fun `GIVEN a format picked WHEN picking again before the file is made THEN saves it once`() =
        runTest(testDispatcher) {
            // Given
            val gate = CompletableDeferred<Unit>()
            prepareScenario(exportGate = gate)
            viewModel.onEvent(GroupDetailUiEvent.OnExportClicked)
            viewModel.onEvent(GroupDetailUiEvent.OnExportFormatPicked(GroupExportFormat.CSV, exportWords))

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnExportFormatPicked(GroupExportFormat.CSV, exportWords))
            gate.complete(Unit)

            // Then
            assertEquals(1, actions.count { it is GroupDetailUiAction.SaveExport })
            assertEquals(1, trackedEvents.count { (name, _) -> name == "group_export_format_picked" })
        }

    @Test
    fun `GIVEN the formats already closed by Apple WHEN the pick arrives THEN still saves the file`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnExportFormatPicked(GroupExportFormat.TXT, exportWords))
            val action = actions.last()

            // Then
            val file = assertIs<GroupDetailUiAction.SaveExport>(action).file
            assertEquals("Viagem-de-Floripa-2026-10-30.txt", file.fileName)
            assertFalse(viewModel.uiState.value.showsExportFormats)
        }

    @Test
    fun `GIVEN the group gone while covered WHEN picking a format THEN says the export failed and saves nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnExportClicked)
            viewModel.onEvent(GroupDetailUiEvent.OnInviteClicked)
            groups.groups.value = emptyList()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnExportFormatPicked(GroupExportFormat.CSV, exportWords))

            // Then
            assertEquals(listOf<GroupDetailUiAction>(GroupDetailUiAction.ShowExportError), actions)
        }

    @Test
    fun `GIVEN the formats asked WHEN picking Excel THEN tracks group_export_format_picked as xlsx`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnExportClicked)
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnExportFormatPicked(GroupExportFormat.XLSX, exportWords))

            // Then
            assertEquals(
                listOf("group_export_format_picked" to mapOf<String, Any>("format" to "xlsx")),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN Room not read yet WHEN tapping Export group data THEN tracks nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(isRoomRead = false)
        trackedEvents.clear()

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnExportClicked)

        // Then
        assertEquals(emptyList(), trackedEvents.filter { (name, _) -> name.startsWith("group_export") })
    }

    @Test
    fun `GIVEN the formats asked WHEN cancelling THEN the formats close and nothing is saved`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnExportClicked)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnExportDismissed)

            // Then
            assertFalse(viewModel.uiState.value.showsExportFormats)
            assertTrue(actions.isEmpty())
        }

    @Test
    fun `GIVEN the formats asked WHEN cancelling THEN tracks group_export_cancelled`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(GroupDetailUiEvent.OnExportClicked)
        trackedEvents.clear()

        // When
        viewModel.onEvent(GroupDetailUiEvent.OnExportDismissed)

        // Then
        assertEquals(listOf("group_export_cancelled" to emptyMap<String, Any>()), trackedEvents)
    }

    @Test
    fun `GIVEN the formats closed after a pick WHEN Apple reports the close THEN tracks nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(GroupDetailUiEvent.OnExportClicked)
            viewModel.onEvent(GroupDetailUiEvent.OnExportFormatPicked(GroupExportFormat.CSV, exportWords))
            trackedEvents.clear()

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnExportDismissed)

            // Then
            assertTrue(trackedEvents.isEmpty())
            assertFalse(viewModel.uiState.value.showsExportFormats)
        }

    @Test
    fun `GIVEN the formats never asked WHEN a close arrives THEN nothing changes nor is tracked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val before = viewModel.uiState.value

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnExportDismissed)

            // Then
            assertEquals(before, viewModel.uiState.value)
            assertTrue(trackedEvents.isEmpty())
            assertTrue(actions.isEmpty())
        }

    private val exportWords = GroupExportWords(
        bills = "Contas",
        payments = "Pagamentos",
        balances = "Saldos",
        date = "Data",
        billDescription = "Descrição",
        category = "Categoria",
        amount = "Valor",
        currency = "Moeda",
        paid = "Pagou",
        share = "Parte",
        from = "De",
        to = "Para",
        member = "Pessoa",
        balance = "Saldo",
        formerMember = "Ex-membro",
        appCategoryNames = emptyMap(),
        paymentMethod = "Payment method",
        payingMethodTypeNames = emptyMap(),
    )

    private val beachCategory = GroupCategory(
        id = BEACH_CATEGORY_ID,
        groupId = "another-group",
        parentId = null,
        name = "Praia",
        icon = CategoryIcon.SUN,
        color = null,
        createdByMemberId = null,
        isDeleted = false,
        isPending = false,
    )

    private fun termChange(
        term: String,
        categoryId: String,
    ): CategoryTermChange = CategoryTermChange(
        key = term,
        term = term,
        categoryId = categoryId,
        isRestored = false,
        isPending = false,
    )

    private val teachOffer = CategoryTeachOffer(
        expenseId = "bill-1",
        groupId = GROUP_ID,
        title = "Aluguel da prancha",
        categoryId = AppCategory.LEISURE_SPORTS.key,
        mapCategoryId = AppCategory.HOME_RENT.key,
    )

    private fun TestScope.prepareScenario(
        storedGroup: Group = trip,
        storedExpenses: List<Expense> = emptyList(),
        storedSettlements: List<Settlement> = emptyList(),
        isRoomRead: Boolean = true,
        timeZone: TimeZone = TimeZone.UTC,
        isOnline: Boolean = true,
        exitOutcome: GroupExitOutcome = GroupExitOutcome.DONE,
        exitError: Throwable? = null,
        exitGate: CompletableDeferred<Unit>? = null,
        pinnedGroupIds: Set<String> = emptySet(),
        routesBelow: List<Route> = listOf(Route.Groups),
        isOverBill: Boolean = false,
        joinedAs: String? = null,
        accountStatus: AccountStatus = AccountStatus.LocalOnly,
        groupCategories: List<GroupCategory> = emptyList(),
        exportGate: CompletableDeferred<Unit>? = null,
    ) {
        route = Route.GroupDetail(
            groupId = GROUP_ID,
            joinedAs = joinedAs,
            tab = GroupTab.EXPENSES,
            isOverBill = isOverBill,
        )
        val categories = FakeCategoryRepository(initialGroupCategories = groupCategories)
        account = FakeAccountRepository(initialStatus = accountStatus)
        groups = FakeGroupRepository(initialGroups = listOf(storedGroup)).also {
            it.exitOutcome = exitOutcome
            it.exitError = exitError
            it.exitGate = exitGate
        }
        expenses = FakeExpenseRepository(initialExpenses = storedExpenses)
        settlements = FakeSettlementRepository(initialSettlements = storedSettlements)
        pins = FakeGroupPinRepository(initialPinnedGroupIds = pinnedGroupIds)
        navigator = BackStackNavigator(startRoute = Route.Home).also {
            routesBelow.forEach(it::navigate)
            it.navigate(route)
        }
        val groupNeverAnswers = MutableSharedFlow<Group?>()
        val expensesNeverAnswer = MutableSharedFlow<List<Expense>>()
        viewModel = GroupDetailViewModel(
            trackEvent = { name, params -> trackedEvents += name to params },
            route = route,
            currentTimeMillis = { nowMillis },
            currentTimeZone = { timeZone },
            consumeDeletedBillNotice = ConsumeDeletedBillNoticeUseCase(deletedBills),
            consumeSimplifyDebtsConflict = ConsumeSimplifyDebtsConflictUseCase(groups),
            dismissGroupReminder = DismissGroupReminderUseCase(groups),
            buildReminderCalendarEvent = BuildReminderCalendarEventUseCase(currentTimeMillis = { 1_000L }),
            billMenuUseCases = BillMenuUseCases(
                observeExpense = ObserveExpenseUseCase(expenses),
                observeBillDeletion = ObserveBillDeletionUseCase(
                    groups = groups,
                    expenses = expenses,
                    settlements = settlements,
                ),
                deleteExpense = DeleteExpenseUseCase(
                    repository = expenses,
                    deletedBills = deletedBills,
                    currentTimeMillis = { nowMillis },
                ),
            ),
            observeDeletedBillNotice = ObserveDeletedBillNoticeUseCase(deletedBills),
            observeAddPersonRequest = ObserveAddPersonRequest { addPersonAsk },
            observeCategoryTree = ObserveCategoryTreeUseCase(categories),
            teachUseCases = CategoryTeachUseCases(
                observeOffer = ObserveCategoryTeachOfferUseCase(teach),
                consumeOffer = ConsumeCategoryTeachOfferUseCase(teach),
                observeMap = ObserveCategoryMapUseCase(terms),
                observeMapCategories = ObserveMapCategoriesUseCase(categories),
                saveTerm = SaveCategoryTermUseCase(terms) { nowMillis },
            ),
            observeAccount = ObserveAccountUseCase(account),
            observeFirstDownload = ObserveFirstDownload { flowOf(null) },
            useCases = GroupScreenUseCases(
                navigator = navigator,
                observeGroup = if (isRoomRead) ObserveGroupUseCase(groups) else ObserveGroup { groupNeverAnswers },
                observeExpenses = if (isRoomRead) {
                    ObserveExpensesUseCase(expenses)
                } else {
                    ObserveExpenses { expensesNeverAnswer }
                },
                observeSettlements = ObserveSettlementsUseCase(settlements),
                observeRecordedPayment = ObserveRecordedPaymentUseCase(recordedPayments),
                consumeRecordedPayment = ConsumeRecordedPaymentUseCase(recordedPayments),
                deleteSettlement = DeleteSettlementUseCase(settlements, recordedPayments) { nowMillis },
                observeGroupDeletions = ObserveGroupDeletionsUseCase(deletions),
                consumeGroupDeletion = ConsumeGroupDeletionUseCase(deletions),
                connectivityObserver = NetworkConnectivityObserver { MutableStateFlow(isOnline) },
                leaveGroup = LeaveGroup { groups.requestLeaveGroup(it) },
                deleteGroup = DeleteGroup { groupId, _ ->
                    groups.hideGroup(groupId)
                    groups.deletedGroupIds += groupId
                },
                observePinnedGroupIds = ObservePinnedGroupIdsUseCase(pins),
                setGroupPinned = SetGroupPinnedUseCase(pins) { nowMillis },
                exportGroup = run {
                    val export = ExportGroupUseCase(
                        groupRepository = groups,
                        expenseRepository = expenses,
                        settlementRepository = settlements,
                        categoryRepository = categories,
                        payingMethodRepository = FakePayingMethodRepository(),
                        currentTimeZone = { timeZone },
                        currentTimeMillis = { nowMillis },
                        encodeDispatcher = testDispatcher,
                    )
                    ExportGroup { groupId, format, words ->
                        exportGate?.await()
                        export(
                            groupId = groupId,
                            format = format,
                            words = words,
                        )
                    }
                },
            ),
        )
        backgroundScope.launch { viewModel.uiAction.collect(actions::add) }
    }

    private companion object {
        const val GROUP_ID = "group-1"
        const val BEACH_CATEGORY_ID = "beach"
        const val ANA = "member-1"
        const val PIERRE = "member-2"
        const val BRUNO = "member-3"
        const val CARLA = "member-4"
        const val DIEGO = "member-5"
        const val ELISA = "member-6"
        const val FORMER = "member-left"
    }
}
