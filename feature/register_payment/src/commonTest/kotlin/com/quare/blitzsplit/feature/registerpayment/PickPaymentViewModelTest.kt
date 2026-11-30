package com.quare.blitzsplit.feature.registerpayment

import com.quare.blitzsplit.core.expenses.domain.model.Expense
import com.quare.blitzsplit.core.expenses.domain.model.ExpensePayer
import com.quare.blitzsplit.core.expenses.domain.model.ExpenseShare
import com.quare.blitzsplit.core.expenses.domain.model.Settlement
import com.quare.blitzsplit.core.expenses.domain.model.SettlementMethod
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveGroupsByActivity
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveGroupsByActivityUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveGroupsMoneyUseCase
import com.quare.blitzsplit.core.expenses.testing.FakeExpenseRepository
import com.quare.blitzsplit.core.expenses.testing.FakeSettlementRepository
import com.quare.blitzsplit.core.groups.domain.model.Group
import com.quare.blitzsplit.core.groups.domain.model.GroupMember
import com.quare.blitzsplit.core.groups.domain.model.GroupReminder
import com.quare.blitzsplit.core.groups.domain.usecase.impl.ObserveGroupsUseCase
import com.quare.blitzsplit.core.groups.testing.FakeGroupRepository
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupShape
import com.quare.blitzsplit.core.model.GroupType
import com.quare.blitzsplit.core.navigation.BackStackNavigator
import com.quare.blitzsplit.core.navigation.Route
import com.quare.blitzsplit.core.sync.domain.model.FirstDownloadProgress
import com.quare.blitzsplit.core.sync.domain.usecase.ObserveFirstDownload
import com.quare.blitzsplit.feature.registerpayment.presentation.model.PaymentPerson
import com.quare.blitzsplit.feature.registerpayment.presentation.model.PickPaymentGroup
import com.quare.blitzsplit.feature.registerpayment.presentation.model.PickPaymentUiEvent
import com.quare.blitzsplit.feature.registerpayment.presentation.viewmodel.PickPaymentViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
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

class PickPaymentViewModelTest {
    private val trackedEvents = mutableListOf<Pair<String, Map<String, Any>>>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var groups: FakeGroupRepository
    private lateinit var expenses: FakeExpenseRepository
    private lateinit var settlements: FakeSettlementRepository
    private lateinit var navigator: BackStackNavigator
    private lateinit var viewModel: PickPaymentViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `GIVEN the device data not read yet WHEN the picker opens THEN shows neither the pairs nor the empty state`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(isRoomRead = false)

            // When
            val state = viewModel.uiState.value

            // Then
            assertFalse(state.isLoaded)
            assertTrue(state.groups.isEmpty())
            assertFalse(state.showsEmpty)
        }

    @Test
    fun `GIVEN a group with open pairs WHEN the picker opens THEN lists the group under its name`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isLoaded)
            assertFalse(state.showsEmpty)
            val group = state.groups.single()
            assertEquals(TRIP, group.groupId)
            assertEquals("Viagem Floripa", group.name)
            assertEquals("VF", group.initials)
            assertEquals(AvatarColor.GREEN, group.color)
            assertEquals(GroupCurrency.BRL, group.currency)
        }

    @Test
    fun `GIVEN pairs with and without you WHEN the picker opens THEN yours come first and the largest first in each`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            val pairs = viewModel.uiState.value.groups
                .single()
                .pairs

            // Then
            assertEquals(
                listOf(
                    Triple(
                        first = PIERRE,
                        second = ANA,
                        third = 5_000L,
                    ),
                    Triple(
                        first = BRUNO,
                        second = PIERRE,
                        third = 3_000L,
                    ),
                    Triple(
                        first = DIEGO,
                        second = BRUNO,
                        third = 9_000L,
                    ),
                    Triple(
                        first = ANA,
                        second = DIEGO,
                        third = 1_000L,
                    ),
                ),
                pairs.map {
                    Triple(
                        first = it.fromMemberId,
                        second = it.toMemberId,
                        third = it.amountMinor,
                    )
                },
            )
        }

    @Test
    fun `GIVEN a pair with you WHEN the picker opens THEN names both people from the group members`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            val pair = viewModel.uiState.value.groups
                .single()
                .pairs
                .first()

            // Then
            assertEquals(
                PaymentPerson(
                    id = PIERRE,
                    name = "Pierre Vieira",
                    initials = "P",
                    avatarColor = AvatarColor.BLUE,
                    photoUrl = null,
                    isMe = true,
                    personKey = "name:pierre vieira",
                ),
                pair.from,
            )
            assertEquals(
                PaymentPerson(
                    id = ANA,
                    name = "Ana Paula",
                    initials = "AP",
                    avatarColor = AvatarColor.PEACH,
                    photoUrl = null,
                    isMe = false,
                    personKey = "name:ana paula",
                ),
                pair.to,
            )
        }

    @Test
    fun `GIVEN a debt with someone no longer in the group WHEN the picker opens THEN that person is an ex-member`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        groupId = TRIP,
                        id = "gone-bill",
                        payer = GONE,
                        debtor = ANA,
                        amountMinor = 2_000L,
                    ),
                ),
            )

            // When
            val pair = viewModel.uiState.value.groups
                .single()
                .pairs
                .single()

            // Then
            assertEquals(ANA, pair.from?.id)
            assertNull(pair.to)
            assertEquals(GONE, pair.toMemberId)
            assertEquals(2_000L, pair.amountMinor)
        }

    @Test
    fun `GIVEN two people owing each other in a group WHEN the picker opens THEN shows one pair already netted`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        groupId = TRIP,
                        id = "dinner",
                        payer = ANA,
                        debtor = PIERRE,
                        amountMinor = 10_000L,
                    ),
                    bill(
                        groupId = TRIP,
                        id = "taxi",
                        payer = PIERRE,
                        debtor = ANA,
                        amountMinor = 3_000L,
                    ),
                ),
            )

            // When
            val pairs = viewModel.uiState.value.groups
                .single()
                .pairs

            // Then
            assertEquals(
                listOf(
                    Triple(
                        first = PIERRE,
                        second = ANA,
                        third = 7_000L,
                    ),
                ),
                pairs.map {
                    Triple(
                        first = it.fromMemberId,
                        second = it.toMemberId,
                        third = it.amountMinor,
                    )
                },
            )
        }

    @Test
    fun `GIVEN groups used at different times WHEN the picker opens THEN lists the most recently used first`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroups = listOf(
                    group(
                        id = APE,
                        name = "Apê 302",
                        updatedAt = 30L,
                    ),
                    group(
                        id = TRIP,
                        name = "Viagem Floripa",
                        updatedAt = 10L,
                    ),
                ),
                storedExpenses = listOf(
                    bill(
                        groupId = APE,
                        id = "rent",
                        payer = ANA,
                        debtor = PIERRE,
                        amountMinor = 1_000L,
                        updatedAt = 20L,
                    ),
                    bill(
                        groupId = TRIP,
                        id = "dinner",
                        payer = ANA,
                        debtor = PIERRE,
                        amountMinor = 1_000L,
                        updatedAt = 50L,
                    ),
                ),
            )

            // When
            val groupIds = viewModel.uiState.value.groups
                .map(PickPaymentGroup::groupId)

            // Then
            assertEquals(listOf(TRIP, APE), groupIds)
        }

    @Test
    fun `GIVEN a group without bills and a settled group WHEN the picker opens THEN leaves both out`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroups = listOf(
                    group(TRIP, "Viagem Floripa"),
                    group(APE, "Apê 302"),
                    group(BBQ, "Churrasco"),
                ),
                storedExpenses = listOf(
                    bill(
                        groupId = TRIP,
                        id = "dinner",
                        payer = ANA,
                        debtor = PIERRE,
                        amountMinor = 1_000L,
                    ),
                    bill(
                        groupId = APE,
                        id = "rent",
                        payer = ANA,
                        debtor = PIERRE,
                        amountMinor = 4_000L,
                    ),
                ),
                storedSettlements = listOf(
                    settlement(
                        groupId = APE,
                        from = PIERRE,
                        to = ANA,
                        amountMinor = 4_000L,
                    ),
                ),
            )

            // When
            val groupIds = viewModel.uiState.value.groups
                .map(PickPaymentGroup::groupId)

            // Then
            assertEquals(listOf(TRIP), groupIds)
        }

    @Test
    fun `GIVEN no pair and the copy not whole WHEN the picker opens THEN waits instead of saying nobody owes`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = emptyList(),
                downloading = FirstDownloadProgress(
                    arrivedGroupCount = 1,
                    groupCount = 4,
                    isWaitingForInternet = true,
                ),
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertFalse(state.isLoaded)
            assertFalse(state.showsEmpty)
            assertTrue(state.isWaitingForInternet)
        }

    @Test
    fun `GIVEN nobody owes anybody on the device WHEN the picker opens THEN shows the empty state`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = listOf(
                    bill(
                        groupId = TRIP,
                        id = "dinner",
                        payer = ANA,
                        debtor = PIERRE,
                        amountMinor = 1_000L,
                    ),
                ),
                storedSettlements = listOf(
                    settlement(
                        groupId = TRIP,
                        from = PIERRE,
                        to = ANA,
                        amountMinor = 1_000L,
                    ),
                ),
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isLoaded)
            assertTrue(state.groups.isEmpty())
            assertTrue(state.showsEmpty)
        }

    @Test
    fun `GIVEN the picker open WHEN a sync brings a payment that settles a pair THEN that pair leaves the list`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val payment = settlement(
                groupId = TRIP,
                from = PIERRE,
                to = ANA,
                amountMinor = 5_000L,
            )

            // When
            settlements.settlements.update { it + payment }

            // Then
            val pairs = viewModel.uiState.value.groups
                .single()
                .pairs
            assertEquals(
                listOf(
                    Triple(
                        first = BRUNO,
                        second = PIERRE,
                        third = 3_000L,
                    ),
                    Triple(
                        first = DIEGO,
                        second = BRUNO,
                        third = 9_000L,
                    ),
                    Triple(
                        first = ANA,
                        second = DIEGO,
                        third = 1_000L,
                    ),
                ),
                pairs.map {
                    Triple(
                        first = it.fromMemberId,
                        second = it.toMemberId,
                        third = it.amountMinor,
                    )
                },
            )
        }

    @Test
    fun `GIVEN the picker open WHEN a sync deletes a group THEN that group leaves the list`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroups = listOf(group(TRIP, "Viagem Floripa"), group(APE, "Apê 302")),
                storedExpenses = listOf(
                    bill(
                        groupId = TRIP,
                        id = "dinner",
                        payer = ANA,
                        debtor = PIERRE,
                        amountMinor = 1_000L,
                    ),
                    bill(
                        groupId = APE,
                        id = "rent",
                        payer = ANA,
                        debtor = PIERRE,
                        amountMinor = 4_000L,
                    ),
                ),
            )

            // When
            groups.groups.update { list -> list.filterNot { it.id == TRIP } }

            // Then
            assertEquals(
                listOf(APE),
                viewModel.uiState.value.groups
                    .map(PickPaymentGroup::groupId),
            )
        }

    @Test
    fun `GIVEN the picker over Inicio WHEN tapping a pair THEN opens Registrar pagamento in its place`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val tap = PickPaymentUiEvent.OnPairClicked(
                groupId = TRIP,
                fromMemberId = BRUNO,
                toMemberId = PIERRE,
                currency = GroupCurrency.BRL,
            )

            // When
            viewModel.onEvent(tap)

            // Then
            assertEquals(
                listOf(
                    Route.Home,
                    Route.RegisterPayment(
                        groupId = TRIP,
                        fromMemberId = BRUNO,
                        toMemberId = PIERRE,
                        currency = GroupCurrency.BRL,
                        offersReceiverKeys = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN a sync settled a pair WHEN a late tap on it arrives THEN opens nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        settlements.settlements.update {
            it + settlement(
                groupId = TRIP,
                from = PIERRE,
                to = ANA,
                amountMinor = 5_000L,
            )
        }
        val staleTap = PickPaymentUiEvent.OnPairClicked(
            groupId = TRIP,
            fromMemberId = PIERRE,
            toMemberId = ANA,
            currency = GroupCurrency.BRL,
        )

        // When
        viewModel.onEvent(staleTap)

        // Then
        assertEquals(listOf(Route.Home, Route.PickPayment), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a pair the other way round WHEN tapping it THEN opens nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val reversedTap = PickPaymentUiEvent.OnPairClicked(
            groupId = TRIP,
            fromMemberId = ANA,
            toMemberId = PIERRE,
            currency = GroupCurrency.BRL,
        )

        // When
        viewModel.onEvent(reversedTap)

        // Then
        assertEquals(listOf(Route.Home, Route.PickPayment), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a group no longer listed WHEN tapping one of its pairs THEN opens nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        groups.groups.update { emptyList() }
        val staleTap = PickPaymentUiEvent.OnPairClicked(
            groupId = TRIP,
            fromMemberId = PIERRE,
            toMemberId = ANA,
            currency = GroupCurrency.BRL,
        )

        // When
        viewModel.onEvent(staleTap)

        // Then
        assertEquals(listOf(Route.Home, Route.PickPayment), navigator.backStack.value)
    }

    @Test
    fun `GIVEN another screen over the picker WHEN tapping a pair THEN opens nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        navigator.navigate(Route.Profile)
        val tap = PickPaymentUiEvent.OnPairClicked(
            groupId = TRIP,
            fromMemberId = PIERRE,
            toMemberId = ANA,
            currency = GroupCurrency.BRL,
        )

        // When
        viewModel.onEvent(tap)

        // Then
        assertEquals(listOf(Route.Home, Route.PickPayment, Route.Profile), navigator.backStack.value)
    }

    @Test
    fun `GIVEN the picker over Inicio WHEN dismissing it THEN goes back to Inicio`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val dismiss = PickPaymentUiEvent.OnDismissed

        // When
        viewModel.onEvent(dismiss)

        // Then
        assertEquals(listOf(Route.Home), navigator.backStack.value)
    }

    @Test
    fun `GIVEN another screen over the picker WHEN dismissing it THEN stays where it is`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        navigator.navigate(Route.Profile)
        val dismiss = PickPaymentUiEvent.OnDismissed

        // When
        viewModel.onEvent(dismiss)

        // Then
        assertEquals(listOf(Route.Home, Route.PickPayment, Route.Profile), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a group with Simplificar dividas on WHEN the picker opens THEN lists the simplified pairs`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroups = listOf(
                    group(
                        id = TRIP,
                        name = "Viagem Floripa",
                        simplifiesDebts = true,
                    ),
                ),
            )

            // When
            val pairs = viewModel.uiState.value.groups
                .single()
                .pairs

            // Then
            assertEquals(
                simplifiedTripPairs,
                pairs.map {
                    Triple(
                        first = it.fromMemberId,
                        second = it.toMemberId,
                        third = it.amountMinor,
                    )
                },
            )
        }

    @Test
    fun `GIVEN the picker open WHEN someone turns Simplificar dividas on THEN lists the simplified pairs`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            groups.groups.update { list -> list.map { it.copy(simplifiesDebts = true) } }

            // Then
            val pairs = viewModel.uiState.value.groups
                .single()
                .pairs
            assertEquals(
                simplifiedTripPairs,
                pairs.map {
                    Triple(
                        first = it.fromMemberId,
                        second = it.toMemberId,
                        third = it.amountMinor,
                    )
                },
            )
        }

    @Test
    fun `GIVEN Simplificar dividas on WHEN tapping a pair only the simplification made THEN opens the form for it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedGroups = listOf(
                    group(
                        id = TRIP,
                        name = "Viagem Floripa",
                        simplifiesDebts = true,
                    ),
                ),
            )
            val tap = PickPaymentUiEvent.OnPairClicked(
                groupId = TRIP,
                fromMemberId = DIEGO,
                toMemberId = ANA,
                currency = GroupCurrency.BRL,
            )

            // When
            viewModel.onEvent(tap)

            // Then
            assertEquals(
                listOf(
                    Route.Home,
                    Route.RegisterPayment(
                        groupId = TRIP,
                        fromMemberId = DIEGO,
                        toMemberId = ANA,
                        currency = GroupCurrency.BRL,
                        offersReceiverKeys = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the picker over Inicio WHEN tapping a pair THEN tracks the pair picked without its ids`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val tap = PickPaymentUiEvent.OnPairClicked(
                groupId = TRIP,
                fromMemberId = BRUNO,
                toMemberId = PIERRE,
                currency = GroupCurrency.BRL,
            )

            // When
            viewModel.onEvent(tap)

            // Then
            assertEquals(listOf("pick_payment_pair_selected" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN the picker over Inicio WHEN dismissing it THEN tracks nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val dismiss = PickPaymentUiEvent.OnDismissed

        // When
        viewModel.onEvent(dismiss)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN open pairs in reais and in dollars WHEN the picker opens THEN lists the group once for each currency`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedExpenses = tripBills + dollarLunch)

            // When
            val groups = viewModel.uiState.value.groups

            // Then
            assertEquals(listOf(TRIP, TRIP), groups.map { it.groupId })
            assertEquals(listOf(GroupCurrency.BRL, GroupCurrency.USD), groups.map { it.currency })
            assertEquals(
                listOf(
                    Triple(
                        first = PIERRE,
                        second = ANA,
                        third = 5_000L,
                    ),
                    Triple(
                        first = BRUNO,
                        second = PIERRE,
                        third = 3_000L,
                    ),
                    Triple(
                        first = DIEGO,
                        second = BRUNO,
                        third = 9_000L,
                    ),
                    Triple(
                        first = ANA,
                        second = DIEGO,
                        third = 1_000L,
                    ),
                ),
                groups[0].pairs.map {
                    Triple(
                        first = it.fromMemberId,
                        second = it.toMemberId,
                        third = it.amountMinor,
                    )
                },
            )
            assertEquals(
                listOf(
                    Triple(
                        first = ANA,
                        second = BRUNO,
                        third = 7_000L,
                    ),
                ),
                groups[1].pairs.map {
                    Triple(
                        first = it.fromMemberId,
                        second = it.toMemberId,
                        third = it.amountMinor,
                    )
                },
            )
        }

    @Test
    fun `GIVEN the same pair owing in two currencies WHEN the picker opens THEN lists it under each without netting`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = tripBills + bill(
                    groupId = TRIP,
                    id = "dollar-dinner",
                    payer = ANA,
                    debtor = PIERRE,
                    amountMinor = 800L,
                    currency = GroupCurrency.USD,
                ),
            )

            // When
            val groups = viewModel.uiState.value.groups

            // Then
            val reais = groups.single { it.currency == GroupCurrency.BRL }
            val dollars = groups.single { it.currency == GroupCurrency.USD }
            assertEquals(5_000L, reais.pairs.single { it.fromMemberId == PIERRE && it.toMemberId == ANA }.amountMinor)
            assertEquals(
                listOf(
                    Triple(
                        first = PIERRE,
                        second = ANA,
                        third = 800L,
                    ),
                ),
                dollars.pairs.map {
                    Triple(
                        first = it.fromMemberId,
                        second = it.toMemberId,
                        third = it.amountMinor,
                    )
                },
            )
        }

    @Test
    fun `GIVEN dollars settled while reais are open WHEN the picker opens THEN lists the group in reais only`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedExpenses = tripBills + dollarLunch,
                storedSettlements = listOf(
                    settlement(
                        groupId = TRIP,
                        from = ANA,
                        to = BRUNO,
                        amountMinor = 7_000L,
                        currency = GroupCurrency.USD,
                    ),
                ),
            )

            // When
            val groups = viewModel.uiState.value.groups

            // Then
            assertEquals(listOf(GroupCurrency.BRL), groups.map { it.currency })
        }

    @Test
    fun `GIVEN a group with open pairs in dollars only WHEN the picker opens THEN lists it in dollars alone`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedExpenses = listOf(dollarLunch))

            // When
            val group = viewModel.uiState.value.groups
                .single()

            // Then
            assertEquals(GroupCurrency.USD, group.currency)
            assertEquals(1, group.pairs.size)
        }

    @Test
    fun `GIVEN a pair in dollars WHEN tapping it THEN opens Registrar pagamento in dollars`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedExpenses = tripBills + dollarLunch)
            val tap = PickPaymentUiEvent.OnPairClicked(
                groupId = TRIP,
                fromMemberId = ANA,
                toMemberId = BRUNO,
                currency = GroupCurrency.USD,
            )

            // When
            viewModel.onEvent(tap)

            // Then
            assertEquals(
                listOf(
                    Route.Home,
                    Route.RegisterPayment(
                        groupId = TRIP,
                        fromMemberId = ANA,
                        toMemberId = BRUNO,
                        currency = GroupCurrency.USD,
                        offersReceiverKeys = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN a pair owed in reais WHEN a tap names it in dollars THEN opens nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedExpenses = tripBills + dollarLunch)
        val wrongCurrency = PickPaymentUiEvent.OnPairClicked(
            groupId = TRIP,
            fromMemberId = PIERRE,
            toMemberId = ANA,
            currency = GroupCurrency.USD,
        )

        // When
        viewModel.onEvent(wrongCurrency)

        // Then
        assertEquals(listOf(Route.Home, Route.PickPayment), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a pair owed in dollars WHEN a tap names it in reais THEN opens nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedExpenses = tripBills + dollarLunch)
        val wrongCurrency = PickPaymentUiEvent.OnPairClicked(
            groupId = TRIP,
            fromMemberId = ANA,
            toMemberId = BRUNO,
            currency = GroupCurrency.BRL,
        )

        // When
        viewModel.onEvent(wrongCurrency)

        // Then
        assertEquals(listOf(Route.Home, Route.PickPayment), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a sync settled the dollar pair WHEN a late tap on it arrives THEN opens nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedExpenses = tripBills + dollarLunch)
            settlements.settlements.update {
                it + settlement(
                    groupId = TRIP,
                    from = ANA,
                    to = BRUNO,
                    amountMinor = 7_000L,
                    currency = GroupCurrency.USD,
                )
            }
            val staleTap = PickPaymentUiEvent.OnPairClicked(
                groupId = TRIP,
                fromMemberId = ANA,
                toMemberId = BRUNO,
                currency = GroupCurrency.USD,
            )

            // When
            viewModel.onEvent(staleTap)

            // Then
            assertEquals(listOf(Route.Home, Route.PickPayment), navigator.backStack.value)
        }

    // Why: Ana owes Bruno 70,00 in dollars, a pair the bills in reais do not have.
    private val dollarLunch = bill(
        groupId = TRIP,
        id = "dollar-lunch",
        payer = BRUNO,
        debtor = ANA,
        amountMinor = 7_000L,
        currency = GroupCurrency.USD,
    )

    private val pierre = member(
        id = PIERRE,
        name = "Pierre Vieira",
        color = AvatarColor.BLUE,
        isMe = true,
    )
    private val ana = member(
        id = ANA,
        name = "Ana Paula",
        color = AvatarColor.PEACH,
    )
    private val bruno = member(
        id = BRUNO,
        name = "Bruno",
        color = AvatarColor.LILAC,
    )
    private val diego = member(
        id = DIEGO,
        name = "Diego",
        color = AvatarColor.SAND,
    )

    /*
     * Why: Pierre owes Ana 50,00 and Bruno owes Pierre 30,00 (with you), Diego owes Bruno 90,00 and Ana owes Diego
     * 10,00 (between the others), so the largest pair is not one of yours.
     */
    private val tripBills = listOf(
        bill(
            groupId = TRIP,
            id = "hotel",
            payer = BRUNO,
            debtor = DIEGO,
            amountMinor = 9_000L,
        ),
        bill(
            groupId = TRIP,
            id = "dinner",
            payer = ANA,
            debtor = PIERRE,
            amountMinor = 5_000L,
        ),
        bill(
            groupId = TRIP,
            id = "taxi",
            payer = PIERRE,
            debtor = BRUNO,
            amountMinor = 3_000L,
        ),
        bill(
            groupId = TRIP,
            id = "ice cream",
            payer = DIEGO,
            debtor = ANA,
            amountMinor = 1_000L,
        ),
    )

    /*
     * Why: tripBills simplified, nets Diego -80, Pierre -20, Ana +40 and Bruno +60: Diego pays Bruno 60,00, then Pierre
     * and Diego pay Ana 20,00 each (Pierre first, joined before), three payments instead of four; yours first.
     */
    private val simplifiedTripPairs = listOf(
        Triple(
            first = PIERRE,
            second = ANA,
            third = 2_000L,
        ),
        Triple(
            first = DIEGO,
            second = BRUNO,
            third = 6_000L,
        ),
        Triple(
            first = DIEGO,
            second = ANA,
            third = 2_000L,
        ),
    )

    private fun member(
        id: String,
        name: String,
        color: AvatarColor,
        isMe: Boolean = false,
    ): GroupMember = GroupMember(
        id = id,
        name = name,
        avatarColor = color,
        isMe = isMe,
        hasJoined = true,
        userId = null,
        inviteCode = null,
        photoUrl = null,
    )

    private fun group(
        id: String,
        name: String,
        updatedAt: Long = 0L,
        simplifiesDebts: Boolean = false,
    ): Group = Group(
        id = id,
        name = name,
        type = GroupType.TRIP,
        color = AvatarColor.GREEN,
        shape = GroupShape.SQUARE,
        photo = null,
        currency = GroupCurrency.BRL,
        members = listOf(ana, pierre, bruno, diego),
        isPending = false,
        inviteCode = null,
        isCreatedByMe = true,
        defaultSplit = null,
        updatedAt = updatedAt,
        simplifiesDebts = simplifiesDebts,
        isSimplifyDebtsPending = false,
        simplifyDebtsChangedBy = null,
        simplifyDebtsConflictBy = null,
        reminder = GroupReminder.Default,
        reminderDismissedAt = 0L,
        reminderCountsFrom = 0L,
    )

    // Why: a bill the payer paid whole for the debtor alone, so the debtor owes the payer all of it.
    private fun bill(
        groupId: String,
        id: String,
        payer: String,
        debtor: String,
        amountMinor: Long,
        updatedAt: Long = 0L,
        currency: GroupCurrency = GroupCurrency.BRL,
    ): Expense = Expense(
        id = "$groupId-$id",
        groupId = groupId,
        description = id,
        currency = currency,
        amountMinor = amountMinor,
        splitMode = SplitMode.AMOUNT,
        payers = listOf(ExpensePayer(payer, amountMinor)),
        shares = listOf(
            ExpenseShare(
                memberId = debtor,
                amountMinor = amountMinor,
                weight = amountMinor,
            ),
        ),
        spentAt = 0L,
        isPending = false,
        updatedAt = updatedAt,
        updatedByMemberId = null,
        items = null,
        categoryId = null,
    )

    private fun settlement(
        groupId: String,
        from: String,
        to: String,
        amountMinor: Long,
        currency: GroupCurrency = GroupCurrency.BRL,
    ): Settlement = Settlement(
        id = "settlement-$groupId-$from-$to-${currency.code}",
        groupId = groupId,
        fromMemberId = from,
        toMemberId = to,
        currency = currency,
        amountMinor = amountMinor,
        method = SettlementMethod.PIX,
        paidAt = 0L,
        isPending = false,
        updatedAt = 0L,
    )

    private fun prepareScenario(
        storedGroups: List<Group> = listOf(group(TRIP, "Viagem Floripa")),
        storedExpenses: List<Expense> = tripBills,
        storedSettlements: List<Settlement> = emptyList(),
        isRoomRead: Boolean = true,
        downloading: FirstDownloadProgress? = null,
    ) {
        groups = FakeGroupRepository(initialGroups = storedGroups)
        expenses = FakeExpenseRepository(initialExpenses = storedExpenses)
        settlements = FakeSettlementRepository(initialSettlements = storedSettlements)
        navigator = BackStackNavigator(startRoute = Route.Home).also { it.navigate(Route.PickPayment) }
        val money = ObserveGroupsMoneyUseCase(expenses, settlements)
        val roomNeverAnswers = MutableSharedFlow<List<Group>>()
        viewModel = PickPaymentViewModel(
            trackEvent = { name, params -> trackedEvents += name to params },
            navigator = navigator,
            observeGroupsByActivity = if (isRoomRead) {
                ObserveGroupsByActivityUseCase(ObserveGroupsUseCase(groups), money)
            } else {
                ObserveGroupsByActivity { roomNeverAnswers }
            },
            observeGroupsMoney = money,
            observeFirstDownload = ObserveFirstDownload { flowOf(downloading) },
        )
    }

    private companion object {
        const val TRIP = "trip"
        const val APE = "ape"
        const val BBQ = "bbq"
        const val PIERRE = "member-pierre"
        const val ANA = "member-ana"
        const val BRUNO = "member-bruno"
        const val DIEGO = "member-diego"
        const val GONE = "member-gone"
    }
}
