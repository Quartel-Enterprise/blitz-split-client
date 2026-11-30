package com.quare.blitzsplit.feature.groupdetail

import com.quare.blitzsplit.core.account.domain.usecase.impl.ObserveAccountUseCase
import com.quare.blitzsplit.core.account.testing.FakeAccountRepository
import com.quare.blitzsplit.core.expenses.billmenu.BillMenuUseCases
import com.quare.blitzsplit.core.expenses.data.repository.InMemoryCategoryTeachRepository
import com.quare.blitzsplit.core.expenses.data.repository.InMemoryDeletedBillRepository
import com.quare.blitzsplit.core.expenses.data.repository.InMemoryRecordedPaymentRepository
import com.quare.blitzsplit.core.expenses.domain.model.AppCategory
import com.quare.blitzsplit.core.expenses.domain.model.CategoryTeachOffer
import com.quare.blitzsplit.core.expenses.domain.model.DebtKind
import com.quare.blitzsplit.core.expenses.domain.model.DebtRow
import com.quare.blitzsplit.core.expenses.domain.model.Expense
import com.quare.blitzsplit.core.expenses.domain.model.ExpensePayer
import com.quare.blitzsplit.core.expenses.domain.model.ExpenseShare
import com.quare.blitzsplit.core.expenses.domain.model.GroupFace
import com.quare.blitzsplit.core.expenses.domain.model.MemberBalance
import com.quare.blitzsplit.core.expenses.domain.model.Settlement
import com.quare.blitzsplit.core.expenses.domain.model.SettlementMethod
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.expenses.domain.usecase.ExportGroup
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ConsumeCategoryTeachOfferUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ConsumeDeletedBillNoticeUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ConsumeRecordedPaymentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DeleteExpenseUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DeleteSettlementUseCase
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
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.RecordSettlementUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.SaveCategoryTermUseCase
import com.quare.blitzsplit.core.expenses.testing.FakeCategoryRepository
import com.quare.blitzsplit.core.expenses.testing.FakeCategoryTermRepository
import com.quare.blitzsplit.core.expenses.testing.FakeExpenseRepository
import com.quare.blitzsplit.core.expenses.testing.FakeSettlementRepository
import com.quare.blitzsplit.core.groups.data.repository.InMemoryGroupDeletionRepository
import com.quare.blitzsplit.core.groups.domain.model.Group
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
import com.quare.blitzsplit.core.model.AccountStatus
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupShape
import com.quare.blitzsplit.core.model.GroupTab
import com.quare.blitzsplit.core.model.GroupType
import com.quare.blitzsplit.core.navigation.BackStackNavigator
import com.quare.blitzsplit.core.navigation.Route
import com.quare.blitzsplit.core.sync.domain.model.FirstDownloadProgress
import com.quare.blitzsplit.core.sync.domain.usecase.DeleteGroup
import com.quare.blitzsplit.core.sync.domain.usecase.LeaveGroup
import com.quare.blitzsplit.core.sync.domain.usecase.ObserveFirstDownload
import com.quare.blitzsplit.feature.groupdetail.presentation.model.GroupDetailUiAction
import com.quare.blitzsplit.feature.groupdetail.presentation.model.GroupDetailUiEvent
import com.quare.blitzsplit.feature.groupdetail.presentation.viewmodel.CategoryTeachUseCases
import com.quare.blitzsplit.feature.groupdetail.presentation.viewmodel.GroupDetailViewModel
import com.quare.blitzsplit.feature.groupdetail.presentation.viewmodel.GroupScreenUseCases
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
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
import kotlin.time.Instant

class GroupDetailBalancesViewModelTest {
    private val trackedEvents = mutableListOf<Pair<String, Map<String, Any>>>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private val teach = InMemoryCategoryTeachRepository()
    private val terms = FakeCategoryTermRepository()
    private lateinit var groups: FakeGroupRepository
    private lateinit var expenses: FakeExpenseRepository
    private lateinit var settlements: FakeSettlementRepository
    private lateinit var navigator: BackStackNavigator
    private lateinit var pins: FakeGroupPinRepository
    private lateinit var recordSettlement: RecordSettlementUseCase
    private lateinit var viewModel: GroupDetailViewModel
    private val actions = mutableListOf<GroupDetailUiAction>()
    private val recordedPayments = InMemoryRecordedPaymentRepository()
    private val isRoomRead = MutableStateFlow(true)
    private val firstDownload = MutableStateFlow<FirstDownloadProgress?>(null)
    private val deletions = InMemoryGroupDeletionRepository()
    private val deletedBills = InMemoryDeletedBillRepository()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `GIVEN Room not read yet WHEN Saldos opens THEN nothing is drawn`() = runTest(testDispatcher) {
        // Given
        prepareScenario(isRoomReadAtStart = false)

        // When
        val state = viewModel.uiState.value

        // Then
        assertFalse(state.isLoaded)
        assertFalse(state.isBalancesEmpty)
        assertFalse(state.showsSplitBillButton)
        assertFalse(state.showsDebtNote)
    }

    @Test
    fun `GIVEN Saldos picked WHEN a bill asks to teach the map THEN it never asks even back on Despesas`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            teach.post(
                CategoryTeachOffer(
                    expenseId = "bill-1",
                    groupId = GROUP_ID,
                    title = "Aluguel da prancha",
                    categoryId = AppCategory.LEISURE_SPORTS.key,
                    mapCategoryId = AppCategory.HOME_RENT.key,
                ),
            )
            viewModel.onEvent(GroupDetailUiEvent.OnTabSelected(GroupTab.EXPENSES))

            // Then
            assertNull(viewModel.uiState.value.teach)
            assertNull(teach.observeOffer().first())
        }

    @Test
    fun `GIVEN a group without bills WHEN Saldos opens THEN says nobody owes anything yet`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        val state = viewModel.uiState.value

        // Then
        assertTrue(state.isLoaded)
        assertTrue(state.isBalancesEmpty)
        assertFalse(state.hasBills)
        assertTrue(state.myDebts.isEmpty())
        assertTrue(state.otherDebts.isEmpty())
        assertFalse(state.showsDebtNote)
        assertTrue(state.showsSplitBillButton)
        assertNull(state.header.myBalance)
        assertFalse(state.header.isEveryoneSettled)
    }

    @Test
    fun `GIVEN the copy not whole and no bill yet WHEN Despesas opens THEN skeletons instead of no bills yet`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(downloading = downloadingOnline)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnTabSelected(GroupTab.EXPENSES))

            // Then
            val state = viewModel.uiState.value
            assertTrue(state.isLoaded)
            assertTrue(state.isLoadingBills)
            assertFalse(state.isEmpty)
            assertFalse(state.isWaitingForInternet)
        }

    @Test
    fun `GIVEN the account copy not whole and no bill yet WHEN Saldos opens THEN skeletons instead of nobody owes`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(downloading = downloadingOnline)

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isLoadingBalances)
            assertFalse(state.isBalancesEmpty)
        }

    @Test
    fun `GIVEN the account copy not whole and every bill paid back WHEN Saldos opens THEN no everyone settled card`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        id = "hotel",
                        paidBy = BRUNO,
                        amountMinor = 6_000,
                        sharedWith = PIERRE,
                    ),
                ),
                storedSettlements = listOf(
                    settlement(
                        id = "pay-1",
                        from = PIERRE,
                        to = BRUNO,
                        amountMinor = 3_000,
                    ),
                ),
                downloading = downloadingOnline,
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertFalse(state.header.isEveryoneSettled)
            assertFalse(state.isLoadingBalances)
        }

    @Test
    fun `GIVEN the account copy not whole and every bill paid back WHEN the group opens THEN no own balance yet`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        id = "hotel",
                        paidBy = BRUNO,
                        amountMinor = 6_000,
                        sharedWith = PIERRE,
                    ),
                ),
                storedSettlements = listOf(
                    settlement(
                        id = "pay-1",
                        from = PIERRE,
                        to = BRUNO,
                        amountMinor = 3_000,
                    ),
                ),
                downloading = downloadingOnline,
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertNull(state.header.myBalance)
        }

    @Test
    fun `GIVEN every bill paid back while the copy comes WHEN the copy becomes whole THEN everyone settled shows`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        id = "hotel",
                        paidBy = BRUNO,
                        amountMinor = 6_000,
                        sharedWith = PIERRE,
                    ),
                ),
                storedSettlements = listOf(
                    settlement(
                        id = "pay-1",
                        from = PIERRE,
                        to = BRUNO,
                        amountMinor = 3_000,
                    ),
                ),
                downloading = downloadingOnline,
            )

            // When
            firstDownload.value = null

            // Then
            assertTrue(viewModel.uiState.value.header.isEveryoneSettled)
        }

    @Test
    fun `GIVEN the copy waits for the internet WHEN Despesas opens with no bill THEN skeletons say it waits`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(downloading = downloadingOnline.copy(isWaitingForInternet = true))

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isWaitingForInternet)
            assertTrue(state.isLoadingBalances)
            assertFalse(state.isBalancesEmpty)
        }

    @Test
    fun `GIVEN no bill while the copy comes WHEN the copy becomes whole THEN says nobody owes anything yet`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(downloading = downloadingOnline)

            // When
            firstDownload.value = null

            // Then
            val state = viewModel.uiState.value
            assertTrue(state.isBalancesEmpty)
            assertFalse(state.isLoadingBalances)
            assertFalse(state.isWaitingForInternet)
        }

    @Test
    fun `GIVEN this device user owes Bruno WHEN Saldos opens THEN shows the pair with you owe`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        id = "hotel",
                        paidBy = BRUNO,
                        amountMinor = 6_000,
                        sharedWith = PIERRE,
                    ),
                ),
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(
                listOf(
                    DebtRow(
                        fromMemberId = PIERRE,
                        toMemberId = BRUNO,
                        fromName = "Pierre",
                        fromFace = GroupFace(
                            initials = "P",
                            color = AvatarColor.BLUE,
                            photoUrl = null,
                        ),
                        toName = "Bruno",
                        toFace = GroupFace(
                            initials = "B",
                            color = AvatarColor.GREEN,
                            photoUrl = null,
                        ),
                        amountMinor = 3_000,
                        currency = GroupCurrency.USD,
                        kind = DebtKind.YOU_OWE,
                        isSimplified = false,
                    ),
                ),
                state.myDebts,
            )
            assertTrue(state.otherDebts.isEmpty())
            assertTrue(state.showsDebtNote)
            assertFalse(state.isBalancesEmpty)
        }

    @Test
    fun `GIVEN Ana owes this device user WHEN Saldos opens THEN shows the pair with owes you`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        id = "market",
                        paidBy = PIERRE,
                        amountMinor = 10_000,
                        sharedWith = ANA,
                    ),
                ),
            )

            // When
            val row = viewModel.uiState.value.myDebts
                .single()

            // Then
            assertEquals(ANA, row.fromMemberId)
            assertEquals(PIERRE, row.toMemberId)
            assertEquals("Ana", row.fromName)
            assertEquals("Pierre", row.toName)
            assertEquals(5_000L, row.amountMinor)
            assertEquals(DebtKind.OWES_YOU, row.kind)
        }

    @Test
    fun `GIVEN debts to and from this device user WHEN Saldos opens THEN what I owe comes before what I am owed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        id = "hotel",
                        paidBy = BRUNO,
                        amountMinor = 6_000,
                        sharedWith = PIERRE,
                    ),
                    bill(
                        id = "flight",
                        paidBy = CARLA,
                        amountMinor = 18_000,
                        sharedWith = PIERRE,
                    ),
                    bill(
                        id = "market",
                        paidBy = PIERRE,
                        amountMinor = 10_000,
                        sharedWith = ANA,
                    ),
                ),
            )

            // When
            val myDebts = viewModel.uiState.value.myDebts

            // Then
            assertEquals(
                listOf(
                    Triple(
                        first = PIERRE,
                        second = CARLA,
                        third = DebtKind.YOU_OWE,
                    ),
                    Triple(
                        first = PIERRE,
                        second = BRUNO,
                        third = DebtKind.YOU_OWE,
                    ),
                    Triple(
                        first = ANA,
                        second = PIERRE,
                        third = DebtKind.OWES_YOU,
                    ),
                ),
                myDebts.map {
                    Triple(
                        first = it.fromMemberId,
                        second = it.toMemberId,
                        third = it.kind,
                    )
                },
            )
            assertEquals(listOf(9_000L, 3_000L, 5_000L), myDebts.map { it.amountMinor })
        }

    @Test
    fun `GIVEN two people owe this device user WHEN Saldos opens THEN the largest comes first`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        id = "market",
                        paidBy = PIERRE,
                        amountMinor = 4_000,
                        sharedWith = ANA,
                    ),
                    bill(
                        id = "hotel",
                        paidBy = PIERRE,
                        amountMinor = 20_000,
                        sharedWith = BRUNO,
                    ),
                ),
            )

            // When
            val myDebts = viewModel.uiState.value.myDebts

            // Then
            assertEquals(listOf(BRUNO, ANA), myDebts.map { it.fromMemberId })
            assertEquals(listOf(10_000L, 2_000L), myDebts.map { it.amountMinor })
        }

    @Test
    fun `GIVEN debts between other members WHEN Saldos opens THEN lists them between the others largest first`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        id = "taxi",
                        paidBy = ANA,
                        amountMinor = 8_000,
                        sharedWith = BRUNO,
                    ),
                    bill(
                        id = "hotel",
                        paidBy = CARLA,
                        amountMinor = 20_000,
                        sharedWith = ANA,
                    ),
                ),
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.myDebts.isEmpty())
            assertEquals(
                listOf(
                    DebtRow(
                        fromMemberId = ANA,
                        toMemberId = CARLA,
                        fromName = "Ana",
                        fromFace = GroupFace(
                            initials = "A",
                            color = AvatarColor.PEACH,
                            photoUrl = null,
                        ),
                        toName = "Carla",
                        toFace = GroupFace(
                            initials = "C",
                            color = AvatarColor.LILAC,
                            photoUrl = null,
                        ),
                        amountMinor = 10_000,
                        currency = GroupCurrency.USD,
                        kind = DebtKind.BETWEEN_OTHERS,
                        isSimplified = false,
                    ),
                    DebtRow(
                        fromMemberId = BRUNO,
                        toMemberId = ANA,
                        fromName = "Bruno",
                        fromFace = GroupFace(
                            initials = "B",
                            color = AvatarColor.GREEN,
                            photoUrl = null,
                        ),
                        toName = "Ana",
                        toFace = GroupFace(
                            initials = "A",
                            color = AvatarColor.PEACH,
                            photoUrl = null,
                        ),
                        amountMinor = 4_000,
                        currency = GroupCurrency.USD,
                        kind = DebtKind.BETWEEN_OTHERS,
                        isSimplified = false,
                    ),
                ),
                state.otherDebts,
            )
            assertTrue(state.showsDebtNote)
        }

    @Test
    fun `GIVEN debts with and without this device user WHEN Saldos opens THEN splits them into the two lists`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        id = "hotel",
                        paidBy = BRUNO,
                        amountMinor = 6_000,
                        sharedWith = PIERRE,
                    ),
                    bill(
                        id = "taxi",
                        paidBy = ANA,
                        amountMinor = 8_000,
                        sharedWith = CARLA,
                    ),
                ),
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(listOf(PIERRE to BRUNO), state.myDebts.map { it.fromMemberId to it.toMemberId })
            assertEquals(listOf(CARLA to ANA), state.otherDebts.map { it.fromMemberId to it.toMemberId })
        }

    @Test
    fun `GIVEN a debt to someone no longer in the group WHEN Saldos opens THEN the row has no name or face`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        id = "drinks",
                        paidBy = "member-gone",
                        amountMinor = 6_000,
                        sharedWith = ANA,
                    ),
                ),
            )

            // When
            val row = viewModel.uiState.value.otherDebts
                .single()

            // Then
            assertEquals(ANA, row.fromMemberId)
            assertEquals("member-gone", row.toMemberId)
            assertEquals("Ana", row.fromName)
            assertEquals(
                GroupFace(
                    initials = "A",
                    color = AvatarColor.PEACH,
                    photoUrl = null,
                ),
                row.fromFace,
            )
            assertNull(row.toName)
            assertNull(row.toFace)
        }

    @Test
    fun `GIVEN a debt from someone no longer in the group to me WHEN Saldos opens THEN it owes me without a name`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        id = "drinks",
                        paidBy = PIERRE,
                        amountMinor = 6_000,
                        sharedWith = "member-gone",
                    ),
                ),
            )

            // When
            val row = viewModel.uiState.value.myDebts
                .single()

            // Then
            assertNull(row.fromName)
            assertNull(row.fromFace)
            assertEquals(DebtKind.OWES_YOU, row.kind)
        }

    @Test
    fun `GIVEN a group without this device user WHEN Saldos opens THEN every debt is between the others`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(members = listOf(ana, bruno, carla)),
                storedExpenses = listOf(
                    bill(
                        id = "taxi",
                        paidBy = ANA,
                        amountMinor = 8_000,
                        sharedWith = BRUNO,
                    ),
                    bill(
                        id = "hotel",
                        paidBy = CARLA,
                        amountMinor = 4_000,
                        sharedWith = ANA,
                    ),
                ),
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.myDebts.isEmpty())
            assertEquals(2, state.otherDebts.size)
            assertTrue(state.otherDebts.all { it.kind == DebtKind.BETWEEN_OTHERS })
            assertNull(state.header.myBalance)
        }

    @Test
    fun `GIVEN every bill already paid back WHEN Saldos opens THEN everyone settled and no empty state`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        id = "hotel",
                        paidBy = BRUNO,
                        amountMinor = 6_000,
                        sharedWith = PIERRE,
                    ),
                ),
                storedSettlements = listOf(
                    settlement(
                        id = "pay-1",
                        from = PIERRE,
                        to = BRUNO,
                        amountMinor = 3_000,
                    ),
                ),
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.hasBills)
            assertFalse(state.isBalancesEmpty)
            assertTrue(state.myDebts.isEmpty())
            assertTrue(state.otherDebts.isEmpty())
            assertFalse(state.showsDebtNote)
            assertTrue(state.header.isEveryoneSettled)
            assertEquals(
                MemberBalance(
                    receivesMinor = 0,
                    owesMinor = 0,
                ),
                state.header.myBalance,
            )
        }

    @Test
    fun `GIVEN only a payment and no bill WHEN Saldos opens THEN shows the debt it makes and not the empty state`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedSettlements = listOf(
                    settlement(
                        id = "pay-1",
                        from = PIERRE,
                        to = ANA,
                        amountMinor = 2_000,
                    ),
                ),
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertFalse(state.hasBills)
            assertFalse(state.isBalancesEmpty)
            assertEquals(listOf(ANA to PIERRE), state.myDebts.map { it.fromMemberId to it.toMemberId })
            assertEquals(
                MemberBalance(
                    receivesMinor = 2_000,
                    owesMinor = 0,
                ),
                state.header.myBalance,
            )
            assertFalse(state.header.isEveryoneSettled)
        }

    @Test
    fun `GIVEN Saldos open WHEN a bill syncs in THEN the new pair shows`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedExpenses = listOf(
                bill(
                    id = "hotel",
                    paidBy = BRUNO,
                    amountMinor = 6_000,
                    sharedWith = PIERRE,
                ),
            ),
        )
        val taxi = bill(
            id = "taxi",
            paidBy = ANA,
            amountMinor = 8_000,
            sharedWith = CARLA,
        )

        // When
        expenses.expenses.value = expenses.expenses.value + taxi

        // Then
        val state = viewModel.uiState.value
        assertEquals(listOf(CARLA to ANA), state.otherDebts.map { it.fromMemberId to it.toMemberId })
    }

    @Test
    fun `GIVEN Saldos open WHEN a payment syncs in THEN the pair it settles goes away`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedExpenses = listOf(
                bill(
                    id = "hotel",
                    paidBy = BRUNO,
                    amountMinor = 6_000,
                    sharedWith = PIERRE,
                ),
                bill(
                    id = "flight",
                    paidBy = CARLA,
                    amountMinor = 18_000,
                    sharedWith = PIERRE,
                ),
            ),
        )
        val payment = settlement(
            id = "pay-1",
            from = PIERRE,
            to = CARLA,
            amountMinor = 9_000,
        )

        // When
        settlements.settlements.value = listOf(payment)

        // Then
        val state = viewModel.uiState.value
        assertEquals(listOf(PIERRE to BRUNO), state.myDebts.map { it.fromMemberId to it.toMemberId })
        assertEquals(
            MemberBalance(
                receivesMinor = 0,
                owesMinor = 3_000,
            ),
            state.header.myBalance,
        )
    }

    @Test
    fun `GIVEN Saldos on top WHEN tapping a pair THEN opens Registrar pagamento for it`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedExpenses = listOf(
                bill(
                    id = "taxi",
                    paidBy = ANA,
                    amountMinor = 8_000,
                    sharedWith = CARLA,
                ),
            ),
        )
        val event = GroupDetailUiEvent.OnDebtClicked(
            fromMemberId = CARLA,
            toMemberId = ANA,
        )

        // When
        viewModel.onEvent(event)

        // Then
        assertEquals(
            listOf(
                Route.Home,
                Route.Groups,
                route,
                Route.RegisterPayment(
                    groupId = GROUP_ID,
                    fromMemberId = CARLA,
                    toMemberId = ANA,
                    currency = GroupCurrency.USD,
                    offersReceiverKeys = true,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN another screen on top WHEN tapping a pair THEN the back stack stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedExpenses = listOf(
                bill(
                    id = "taxi",
                    paidBy = ANA,
                    amountMinor = 8_000,
                    sharedWith = CARLA,
                ),
            ),
        )
        navigator.navigate(Route.Invite(GROUP_ID, isNewGroup = false))

        // When
        viewModel.onEvent(
            GroupDetailUiEvent.OnDebtClicked(
                fromMemberId = CARLA,
                toMemberId = ANA,
            ),
        )

        // Then
        assertEquals(
            listOf(Route.Home, Route.Groups, route, Route.Invite(GROUP_ID, isNewGroup = false)),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN this device user owes Bruno and more to Carla WHEN tapping Acertar THEN opens the payment to Carla`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        id = "hotel",
                        paidBy = BRUNO,
                        amountMinor = 6_000,
                        sharedWith = PIERRE,
                    ),
                    bill(
                        id = "flight",
                        paidBy = CARLA,
                        amountMinor = 18_000,
                        sharedWith = PIERRE,
                    ),
                ),
            )
            val event = GroupDetailUiEvent.OnSettleClicked

            // When
            viewModel.onEvent(event)

            // Then
            assertEquals(
                listOf(
                    Route.Home,
                    Route.Groups,
                    route,
                    Route.RegisterPayment(
                        groupId = GROUP_ID,
                        fromMemberId = PIERRE,
                        toMemberId = CARLA,
                        currency = GroupCurrency.USD,
                        offersReceiverKeys = true,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN this device user owes nobody WHEN tapping Acertar THEN the back stack stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        id = "market",
                        paidBy = PIERRE,
                        amountMinor = 10_000,
                        sharedWith = ANA,
                    ),
                ),
            )
            val event = GroupDetailUiEvent.OnSettleClicked

            // When
            viewModel.onEvent(event)

            // Then
            assertEquals(listOf(Route.Home, Route.Groups, route), navigator.backStack.value)
        }

    @Test
    fun `GIVEN a group without this device user WHEN tapping Acertar THEN the back stack stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroup = trip.copy(members = listOf(ana, bruno)),
                storedExpenses = listOf(
                    bill(
                        id = "taxi",
                        paidBy = ANA,
                        amountMinor = 8_000,
                        sharedWith = BRUNO,
                    ),
                ),
            )
            val event = GroupDetailUiEvent.OnSettleClicked

            // When
            viewModel.onEvent(event)

            // Then
            assertEquals(listOf(Route.Home, Route.Groups, route), navigator.backStack.value)
        }

    @Test
    fun `GIVEN an open balance dialog on Saldos WHEN tapping Ver saldos THEN the dialog closes over Saldos`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        id = "bill-1",
                        paidBy = ANA,
                        amountMinor = 10_000,
                        sharedWith = BRUNO,
                    ),
                ),
            )
            viewModel.onEvent(GroupDetailUiEvent.OnDeleteGroupClicked)

            // When
            viewModel.onEvent(GroupDetailUiEvent.OnGroupExitConfirmed)

            // Then
            assertNull(viewModel.uiState.value.exit.dialog)
            assertEquals(listOf(Route.Home, Route.Groups, route), navigator.backStack.value)
            assertTrue(groups.deletedGroupIds.isEmpty())
        }

    private suspend fun record(
        from: String,
        to: String,
        groupId: String = GROUP_ID,
        amountMinor: Long = 5_000,
    ): String = recordSettlement(
        groupId = groupId,
        fromMemberId = from,
        toMemberId = to,
        currency = GroupCurrency.USD,
        amountMinor = amountMinor,
        method = SettlementMethod.PIX,
        paidAt = paidAt,
    ).getOrThrow()

    private val route = Route.GroupDetail(
        groupId = GROUP_ID,
        joinedAs = null,
        tab = GroupTab.BALANCES,
        isOverBill = false,
    )

    private val nowMillis = Instant.parse("2026-10-30T15:00:00Z").toEpochMilliseconds()
    private val paidAt = Instant.parse("2026-10-30T13:00:00Z").toEpochMilliseconds()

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

    // Why: one payer, split in equal halves with the other member, so the other owes the payer half the bill.
    private fun bill(
        id: String,
        paidBy: String,
        amountMinor: Long,
        sharedWith: String,
    ): Expense = Expense(
        id = id,
        groupId = GROUP_ID,
        description = "Conta $id",
        currency = GroupCurrency.USD,
        amountMinor = amountMinor,
        splitMode = SplitMode.EQUAL,
        payers = listOf(ExpensePayer(paidBy, amountMinor)),
        shares = listOf(
            ExpenseShare(
                memberId = paidBy,
                amountMinor = amountMinor / 2,
                weight = 1,
            ),
            ExpenseShare(
                memberId = sharedWith,
                amountMinor = amountMinor / 2,
                weight = 1,
            ),
        ),
        items = null,
        categoryId = null,
        spentAt = paidAt,
        isPending = false,
        updatedAt = paidAt,
        updatedByMemberId = null,
    )

    private fun settlement(
        id: String,
        from: String,
        to: String,
        amountMinor: Long = 5_000,
    ): Settlement = Settlement(
        id = id,
        groupId = GROUP_ID,
        fromMemberId = from,
        toMemberId = to,
        currency = GroupCurrency.USD,
        amountMinor = amountMinor,
        method = SettlementMethod.PIX,
        paidAt = paidAt,
        isPending = false,
        updatedAt = 0L,
    )

    private val downloadingOnline = FirstDownloadProgress(
        arrivedGroupCount = 1,
        groupCount = 3,
        isWaitingForInternet = false,
    )

    private fun TestScope.prepareScenario(
        storedGroup: Group = trip,
        storedExpenses: List<Expense> = emptyList(),
        storedSettlements: List<Settlement> = emptyList(),
        isRoomReadAtStart: Boolean = true,
        exitError: Throwable? = null,
        pinnedGroupIds: Set<String> = emptySet(),
        routesBelow: List<Route> = listOf(Route.Groups),
        downloading: FirstDownloadProgress? = null,
    ) {
        firstDownload.value = downloading
        groups = FakeGroupRepository(initialGroups = listOf(storedGroup)).also { it.exitError = exitError }
        expenses = FakeExpenseRepository(initialExpenses = storedExpenses)
        settlements = FakeSettlementRepository(initialSettlements = storedSettlements)
        pins = FakeGroupPinRepository(initialPinnedGroupIds = pinnedGroupIds)
        navigator = BackStackNavigator(startRoute = Route.Home).also {
            routesBelow.forEach(it::navigate)
            it.navigate(route)
        }
        isRoomRead.value = isRoomReadAtStart
        recordSettlement = RecordSettlementUseCase(settlements, recordedPayments) { nowMillis }
        val observeStoredGroup = ObserveGroupUseCase(groups)
        val categories = FakeCategoryRepository()
        viewModel = GroupDetailViewModel(
            trackEvent = { name, params -> trackedEvents += name to params },
            route = route,
            currentTimeMillis = { nowMillis },
            currentTimeZone = { TimeZone.UTC },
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
            observeAddPersonRequest = ObserveAddPersonRequest { flowOf(null) },
            observeCategoryTree = ObserveCategoryTreeUseCase(categories),
            teachUseCases = CategoryTeachUseCases(
                observeOffer = ObserveCategoryTeachOfferUseCase(teach),
                consumeOffer = ConsumeCategoryTeachOfferUseCase(teach),
                observeMap = ObserveCategoryMapUseCase(terms),
                observeMapCategories = ObserveMapCategoriesUseCase(categories),
                saveTerm = SaveCategoryTermUseCase(terms) { nowMillis },
            ),
            observeAccount = ObserveAccountUseCase(FakeAccountRepository(initialStatus = AccountStatus.LocalOnly)),
            observeFirstDownload = ObserveFirstDownload { firstDownload },
            useCases = GroupScreenUseCases(
                navigator = navigator,
                observeGroup = ObserveGroup { groupId ->
                    isRoomRead.flatMapLatest { isRead -> if (isRead) observeStoredGroup(groupId) else emptyFlow() }
                },
                observeExpenses = ObserveExpensesUseCase(expenses),
                observeSettlements = ObserveSettlementsUseCase(settlements),
                observeRecordedPayment = ObserveRecordedPaymentUseCase(recordedPayments),
                consumeRecordedPayment = ConsumeRecordedPaymentUseCase(recordedPayments),
                deleteSettlement = DeleteSettlementUseCase(settlements, recordedPayments) { nowMillis },
                observeGroupDeletions = ObserveGroupDeletionsUseCase(deletions),
                consumeGroupDeletion = ConsumeGroupDeletionUseCase(deletions),
                connectivityObserver = NetworkConnectivityObserver { MutableStateFlow(true) },
                leaveGroup = LeaveGroup { groups.requestLeaveGroup(it) },
                deleteGroup = DeleteGroup { groupId, _ ->
                    groups.hideGroup(groupId)
                    groups.deletedGroupIds += groupId
                },
                observePinnedGroupIds = ObservePinnedGroupIdsUseCase(pins),
                setGroupPinned = SetGroupPinnedUseCase(pins) { nowMillis },
                exportGroup = ExportGroup { _, _, _ -> Result.failure(UnsupportedOperationException()) },
            ),
        )
        backgroundScope.launch { viewModel.uiAction.collect(actions::add) }
    }

    private companion object {
        const val GROUP_ID = "group-1"
        const val ANA = "member-1"
        const val PIERRE = "member-2"
        const val BRUNO = "member-3"
        const val CARLA = "member-4"
        const val DIEGO = "member-5"
    }
}
