package com.quare.blitzsplit.feature.splitbill

import com.quare.blitzsplit.core.expenses.data.repository.InMemoryDeletedBillRepository
import com.quare.blitzsplit.core.expenses.domain.model.BillAttachmentAddition
import com.quare.blitzsplit.core.expenses.domain.model.ExpensePayer
import com.quare.blitzsplit.core.expenses.domain.model.ExpenseShare
import com.quare.blitzsplit.core.expenses.domain.model.ReceiptReadFailure
import com.quare.blitzsplit.core.expenses.domain.model.ReceiptScan
import com.quare.blitzsplit.core.expenses.domain.model.RelativeDay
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
import com.quare.blitzsplit.core.groups.domain.usecase.ObserveGroup
import com.quare.blitzsplit.core.groups.domain.usecase.impl.ObserveGroupUseCase
import com.quare.blitzsplit.core.groups.testing.FakeGroupRepository
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupShape
import com.quare.blitzsplit.core.model.GroupTab
import com.quare.blitzsplit.core.model.GroupType
import com.quare.blitzsplit.core.navigation.BackStackNavigator
import com.quare.blitzsplit.core.navigation.Route
import com.quare.blitzsplit.core.support.domain.model.ReviewMoment
import com.quare.blitzsplit.feature.splitbill.presentation.model.PayerSelection
import com.quare.blitzsplit.feature.splitbill.presentation.model.SplitBillUiAction
import com.quare.blitzsplit.feature.splitbill.presentation.model.SplitBillUiEvent
import com.quare.blitzsplit.feature.splitbill.presentation.model.SplitEditor
import com.quare.blitzsplit.feature.splitbill.presentation.model.SplitRow
import com.quare.blitzsplit.feature.splitbill.presentation.viewmodel.BillCategoryUseCases
import com.quare.blitzsplit.feature.splitbill.presentation.viewmodel.SplitBillViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class SplitBillViewModelTest {
    private val trackedEvents = mutableListOf<Pair<String, Map<String, Any>>>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var groups: FakeGroupRepository
    private lateinit var expenses: FakeExpenseRepository
    private lateinit var isOnline: MutableStateFlow<Boolean>
    private lateinit var navigator: BackStackNavigator
    private lateinit var viewModel: SplitBillViewModel
    private val actions = mutableListOf<SplitBillUiAction>()
    private val notedMoments = mutableListOf<ReviewMoment>()

    // Why: what the device clock says, which a case moves on after the screen opened.
    private var clockMillis = 0L

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `GIVEN Room not read yet WHEN the screen opens THEN nothing is loaded`() = runTest(testDispatcher) {
        // Given
        prepareScenario(isRoomRead = false)

        // When
        val state = viewModel.uiState.value

        // Then
        assertFalse(state.isLoaded)
        assertTrue(state.people.isEmpty())
        assertFalse(state.canSave)
    }

    @Test
    fun `GIVEN a group on the device WHEN the screen opens THEN shows the group and its members in order`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isLoaded)
            assertEquals("Viagem Floripa", state.groupName)
            assertEquals(AvatarColor.GREEN, state.groupColor)
            assertEquals(GroupCurrency.BRL, state.currency)
            assertEquals(listOf(ANA, PIERRE, BRUNO, CARLA), state.people.map { it.id })
            assertEquals(listOf(false, true, false, false), state.people.map { it.isMe })
            assertEquals(listOf(true, true, false, false), state.people.map { it.hasJoined })
        }

    @Test
    fun `GIVEN this device user is not the first member WHEN the screen opens THEN they pay`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(PIERRE, state.payerId)
            assertTrue(state.payerIsMe)
            assertNull(state.payerSelection)
        }

    @Test
    fun `GIVEN a group without this device user WHEN the screen opens THEN the first member pays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(members = listOf(ana, bruno, carla)))

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(ANA, state.payerId)
            assertFalse(state.payerIsMe)
        }

    @Test
    fun `GIVEN a group on the device WHEN the screen opens THEN the split is equal with everyone in`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(SplitMode.EQUAL, state.split.mode)
            assertEquals(listOf(ANA, PIERRE, BRUNO, CARLA), state.split.rows.map { it.person.id })
            assertTrue(state.split.rows.all { it.isIncluded })
            assertNull(state.splitEditor)
        }

    @Test
    fun `GIVEN a new bill WHEN the screen opens THEN it is now`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        val state = viewModel.uiState.value

        // Then
        assertEquals(nowMillis, state.spentAt)
        assertEquals(RelativeDay.TODAY, state.spentDay)
    }

    @Test
    fun `GIVEN a new bill WHEN the screen opens THEN no field shows an error`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        val state = viewModel.uiState.value

        // Then
        assertFalse(state.isAmountValid)
        assertFalse(state.isDescriptionValid)
        assertFalse(state.showsAmountError)
        assertFalse(state.showsDescriptionError)
        assertFalse(state.canSave)
    }

    @Test
    fun `GIVEN the bill WHEN picking yesterday THEN it was spent yesterday`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val yesterday = Instant.parse("2026-10-29T20:00:00Z").toEpochMilliseconds()

        // When
        viewModel.pickSpentAt(yesterday)

        // Then
        assertEquals(yesterday, viewModel.uiState.value.spentAt)
        assertEquals(RelativeDay.YESTERDAY, viewModel.uiState.value.spentDay)
    }

    @Test
    fun `GIVEN the bill WHEN picking a week ago THEN it was spent on another day`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val weekAgo = Instant.parse("2026-10-23T15:00:00Z").toEpochMilliseconds()

        // When
        viewModel.pickSpentAt(weekAgo)

        // Then
        assertEquals(weekAgo, viewModel.uiState.value.spentAt)
        assertEquals(RelativeDay.OTHER, viewModel.uiState.value.spentDay)
    }

    @Test
    fun `GIVEN a device in Sao Paulo late in the evening WHEN picking that morning THEN it is today there`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                now = lateEveningInSaoPaulo,
                timeZone = saoPaulo,
            )
            val thatMorning = Instant.parse("2026-10-29T12:00:00Z").toEpochMilliseconds()

            // When
            viewModel.pickSpentAt(thatMorning, saoPaulo)

            // Then
            assertEquals(RelativeDay.TODAY, viewModel.uiState.value.spentDay)
        }

    @Test
    fun `GIVEN a device in UTC at the same instant WHEN picking that morning THEN it is yesterday there`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                now = lateEveningInSaoPaulo,
                timeZone = TimeZone.UTC,
            )
            val thatMorning = Instant.parse("2026-10-29T12:00:00Z").toEpochMilliseconds()

            // When
            viewModel.pickSpentAt(thatMorning)

            // Then
            assertEquals(RelativeDay.YESTERDAY, viewModel.uiState.value.spentDay)
        }

    @Test
    fun `GIVEN a new bill WHEN the screen opens THEN the pickers cap at the time it opened`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(nowMillis, state.latestSpentAt)
        }

    @Test
    fun `GIVEN the bill WHEN picking a later time today THEN it was spent now`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val laterToday = Instant.parse("2026-10-30T17:00:00Z").toEpochMilliseconds()

        // When
        viewModel.pickSpentAt(laterToday)

        // Then
        assertEquals(nowMillis, viewModel.uiState.value.spentAt)
        assertEquals(RelativeDay.TODAY, viewModel.uiState.value.spentDay)
        assertEquals(nowMillis, viewModel.uiState.value.latestSpentAt)
    }

    @Test
    fun `GIVEN yesterday picked WHEN picking tomorrow THEN it was spent now and today`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.pickSpentAt(Instant.parse("2026-10-29T20:00:00Z").toEpochMilliseconds())
        // When
        viewModel.onEvent(
            SplitBillUiEvent.OnSpentDayPicked(
                year = 2026,
                month = 10,
                day = 31,
            ),
        )

        // Then
        assertEquals(nowMillis, viewModel.uiState.value.spentAt)
        assertEquals(RelativeDay.TODAY, viewModel.uiState.value.spentDay)
    }

    @Test
    fun `GIVEN time passed since the screen opened WHEN picking a later time THEN it was spent at the new now`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val tenMinutesLater = nowMillis + 10.minutes.inWholeMilliseconds
            clockMillis = tenMinutesLater
            val anHourLater = nowMillis + 1.hours.inWholeMilliseconds

            // When
            viewModel.pickSpentAt(anHourLater)

            // Then
            assertEquals(tenMinutesLater, viewModel.uiState.value.spentAt)
            assertEquals(tenMinutesLater, viewModel.uiState.value.latestSpentAt)
        }

    @Test
    fun `GIVEN time passed since opening WHEN picking an earlier time THEN keeps it and caps at the new now`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val tenMinutesLater = nowMillis + 10.minutes.inWholeMilliseconds
            clockMillis = tenMinutesLater
            val yesterday = Instant.parse("2026-10-29T20:00:00Z").toEpochMilliseconds()

            // When
            viewModel.pickSpentAt(yesterday)

            // Then
            assertEquals(yesterday, viewModel.uiState.value.spentAt)
            assertEquals(RelativeDay.YESTERDAY, viewModel.uiState.value.spentDay)
            assertEquals(tenMinutesLater, viewModel.uiState.value.latestSpentAt)
        }

    @Test
    fun `GIVEN time passed since the screen opened WHEN picking exactly now THEN keeps it`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val tenMinutesLater = nowMillis + 10.minutes.inWholeMilliseconds
        clockMillis = tenMinutesLater

        // When
        viewModel.pickSpentAt(tenMinutesLater)

        // Then
        assertEquals(tenMinutesLater, viewModel.uiState.value.spentAt)
        assertEquals(RelativeDay.TODAY, viewModel.uiState.value.spentDay)
        assertEquals(tenMinutesLater, viewModel.uiState.value.latestSpentAt)
    }

    @Test
    fun `GIVEN opened before midnight WHEN picking that evening after midnight THEN it is yesterday and caps at now`() =
        runTest(testDispatcher) {
            // Given
            val beforeMidnight = Instant.parse("2026-10-30T23:50:00Z").toEpochMilliseconds()
            prepareScenario(now = beforeMidnight)
            val afterMidnight = Instant.parse("2026-10-31T00:10:00Z").toEpochMilliseconds()
            clockMillis = afterMidnight
            val thatEvening = Instant.parse("2026-10-30T23:00:00Z").toEpochMilliseconds()

            // When
            viewModel.pickSpentAt(thatEvening)

            // Then
            assertEquals(thatEvening, viewModel.uiState.value.spentAt)
            assertEquals(RelativeDay.YESTERDAY, viewModel.uiState.value.spentDay)
            assertEquals(afterMidnight, viewModel.uiState.value.latestSpentAt)
        }

    @Test
    fun `GIVEN opened before midnight WHEN opening Quando after midnight THEN it reaches today and says yesterday`() =
        runTest(testDispatcher) {
            // Given
            val beforeMidnight = Instant.parse("2026-10-30T23:50:00Z").toEpochMilliseconds()
            prepareScenario(now = beforeMidnight)
            val afterMidnight = Instant.parse("2026-10-31T00:10:00Z").toEpochMilliseconds()
            clockMillis = afterMidnight

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSpentAtOpened)

            // Then
            assertEquals(beforeMidnight, viewModel.uiState.value.spentAt)
            assertEquals(RelativeDay.YESTERDAY, viewModel.uiState.value.spentDay)
            assertEquals(afterMidnight, viewModel.uiState.value.latestSpentAt)
        }

    @Test
    fun `GIVEN a device in Sao Paulo WHEN a new bill opens THEN it is now there`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            now = lateEveningInSaoPaulo,
            timeZone = saoPaulo,
        )

        // When
        val state = viewModel.uiState.value

        // Then
        assertEquals(lateEveningInSaoPaulo, state.spentAt)
        assertEquals(RelativeDay.TODAY, state.spentDay)
    }

    @Test
    fun `GIVEN a new bill WHEN picking another day THEN it is that day at the current time`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val day = SplitBillUiEvent.OnSpentDayPicked(
                year = 2026,
                month = 10,
                day = 25,
            )

            // When
            viewModel.onEvent(day)

            // Then
            val state = viewModel.uiState.value
            assertEquals(Instant.parse("2026-10-25T15:00:00Z").toEpochMilliseconds(), state.spentAt)
            assertEquals(RelativeDay.OTHER, state.spentDay)
        }

    @Test
    fun `GIVEN a device in Sao Paulo WHEN picking yesterday THEN it is yesterday at the clock it has now there`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                now = lateEveningInSaoPaulo,
                timeZone = saoPaulo,
            )
            val yesterday = SplitBillUiEvent.OnSpentDayPicked(
                year = 2026,
                month = 10,
                day = 28,
            )

            // When
            viewModel.onEvent(yesterday)

            // Then
            val state = viewModel.uiState.value
            assertEquals(Instant.parse("2026-10-29T01:00:00Z").toEpochMilliseconds(), state.spentAt)
            assertEquals(RelativeDay.YESTERDAY, state.spentDay)
        }

    @Test
    fun `GIVEN a new bill WHEN picking today again THEN it is still now`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val today = SplitBillUiEvent.OnSpentDayPicked(
            year = 2026,
            month = 10,
            day = 30,
        )

        // When
        viewModel.onEvent(today)

        // Then
        assertEquals(nowMillis, viewModel.uiState.value.spentAt)
    }

    @Test
    fun `GIVEN a bill at 20h40 WHEN picking another day THEN it keeps 20h40 on that day`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.pickSpentAt(Instant.parse("2026-10-27T20:40:00Z").toEpochMilliseconds())
        val day = SplitBillUiEvent.OnSpentDayPicked(
            year = 2026,
            month = 10,
            day = 25,
        )

        // When
        viewModel.onEvent(day)

        // Then
        val state = viewModel.uiState.value
        assertEquals(Instant.parse("2026-10-25T20:40:00Z").toEpochMilliseconds(), state.spentAt)
    }

    @Test
    fun `GIVEN a new bill WHEN picking tomorrow THEN it was spent now with a time`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val tomorrow = SplitBillUiEvent.OnSpentDayPicked(
            year = 2026,
            month = 10,
            day = 31,
        )

        // When
        viewModel.onEvent(tomorrow)

        // Then
        val state = viewModel.uiState.value
        assertEquals(nowMillis, state.spentAt)
        assertEquals(RelativeDay.TODAY, state.spentDay)
    }

    @Test
    fun `GIVEN a bill at 20h yesterday WHEN picking today before 20h THEN it was spent now`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.pickSpentAt(Instant.parse("2026-10-29T20:00:00Z").toEpochMilliseconds())
            val today = SplitBillUiEvent.OnSpentDayPicked(
                year = 2026,
                month = 10,
                day = 30,
            )

            // When
            viewModel.onEvent(today)

            // Then
            val state = viewModel.uiState.value
            assertEquals(nowMillis, state.spentAt)
            assertEquals(RelativeDay.TODAY, state.spentDay)
        }

    @Test
    fun `GIVEN a bill at 20h40 WHEN picking February 30 THEN Quando stays as it was`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.pickSpentAt(Instant.parse("2026-10-27T20:40:00Z").toEpochMilliseconds())
        val before = viewModel.uiState.value

        // When
        viewModel.onEvent(
            SplitBillUiEvent.OnSpentDayPicked(
                year = 2026,
                month = 2,
                day = 30,
            ),
        )

        // Then
        assertEquals(before, viewModel.uiState.value)
    }

    @Test
    fun `GIVEN a bill at 20h40 WHEN picking a 13th month THEN Quando stays as it was`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.pickSpentAt(Instant.parse("2026-10-27T20:40:00Z").toEpochMilliseconds())
        val before = viewModel.uiState.value

        // When
        viewModel.onEvent(
            SplitBillUiEvent.OnSpentDayPicked(
                year = 2026,
                month = 13,
                day = 1,
            ),
        )

        // Then
        assertEquals(before, viewModel.uiState.value)
    }

    @Test
    fun `GIVEN a new bill WHEN picking 9h15 THEN it was spent today at 9h15`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val time = SplitBillUiEvent.OnSpentTimePicked(
            hour = 9,
            minute = 15,
        )

        // When
        viewModel.onEvent(time)

        // Then
        val state = viewModel.uiState.value
        assertEquals(Instant.parse("2026-10-30T09:15:00Z").toEpochMilliseconds(), state.spentAt)
        assertEquals(RelativeDay.TODAY, state.spentDay)
    }

    @Test
    fun `GIVEN yesterday WHEN picking 20h40 THEN it was spent yesterday at 20h40`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(
            SplitBillUiEvent.OnSpentDayPicked(
                year = 2026,
                month = 10,
                day = 29,
            ),
        )
        val time = SplitBillUiEvent.OnSpentTimePicked(
            hour = 20,
            minute = 40,
        )

        // When
        viewModel.onEvent(time)

        // Then
        val state = viewModel.uiState.value
        assertEquals(Instant.parse("2026-10-29T20:40:00Z").toEpochMilliseconds(), state.spentAt)
        assertEquals(RelativeDay.YESTERDAY, state.spentDay)
    }

    @Test
    fun `GIVEN today WHEN picking a time later than now THEN it was spent now`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val laterToday = SplitBillUiEvent.OnSpentTimePicked(
            hour = 18,
            minute = 0,
        )

        // When
        viewModel.onEvent(laterToday)

        // Then
        val state = viewModel.uiState.value
        assertEquals(nowMillis, state.spentAt)
        assertEquals(nowMillis, state.latestSpentAt)
    }

    @Test
    fun `GIVEN a bill at 20h40 WHEN picking midnight THEN it is that day at 00h`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.pickSpentAt(Instant.parse("2026-10-27T20:40:00Z").toEpochMilliseconds())
        val midnight = SplitBillUiEvent.OnSpentTimePicked(
            hour = 0,
            minute = 0,
        )

        // When
        viewModel.onEvent(midnight)

        // Then
        val state = viewModel.uiState.value
        assertEquals(Instant.parse("2026-10-27T00:00:00Z").toEpochMilliseconds(), state.spentAt)
    }

    @Test
    fun `GIVEN a bill at 20h40 WHEN picking hour 25 THEN Quando stays as it was`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.pickSpentAt(Instant.parse("2026-10-27T20:40:00Z").toEpochMilliseconds())
        val before = viewModel.uiState.value

        // When
        viewModel.onEvent(
            SplitBillUiEvent.OnSpentTimePicked(
                hour = 25,
                minute = 0,
            ),
        )

        // Then
        assertEquals(before, viewModel.uiState.value)
    }

    @Test
    fun `GIVEN a time picked before midnight WHEN opening the time after midnight THEN only its limit and day move`() =
        runTest(testDispatcher) {
            // Given
            val beforeMidnight = Instant.parse("2026-10-30T23:50:00Z").toEpochMilliseconds()
            prepareScenario(now = beforeMidnight)
            val thatEvening = Instant.parse("2026-10-30T23:00:00Z").toEpochMilliseconds()
            viewModel.pickSpentAt(thatEvening)
            val afterMidnight = Instant.parse("2026-10-31T00:10:00Z").toEpochMilliseconds()
            clockMillis = afterMidnight

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSpentTimeOpened)

            // Then
            val state = viewModel.uiState.value
            assertEquals(thatEvening, state.spentAt)
            assertEquals(RelativeDay.YESTERDAY, state.spentDay)
            assertEquals(afterMidnight, state.latestSpentAt)
        }

    @Test
    fun `GIVEN the bill WHEN typing an amount with a decimal comma THEN reads it in cents`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        typeAmount("312,00")

        // Then
        assertEquals("312,00", viewModel.uiState.value.amountText)
        assertEquals(31_200L, viewModel.uiState.value.amountMinor)
        assertTrue(viewModel.uiState.value.isAmountValid)
        assertFalse(viewModel.uiState.value.showsAmountError)
    }

    @Test
    fun `GIVEN the bill WHEN typing an amount with thousands dots THEN reads it in cents`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        typeAmount("1.234,56")

        // Then
        assertEquals(123_456L, viewModel.uiState.value.amountMinor)
    }

    @Test
    fun `GIVEN the bill WHEN typing a currency symbol and letters THEN keeps only digits and separators`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            typeAmount("R$ 12,50 reais")

            // Then
            assertEquals("12,50", viewModel.uiState.value.amountText)
            assertEquals(1_250L, viewModel.uiState.value.amountMinor)
        }

    @Test
    fun `GIVEN the bill WHEN pasting more digits than an amount has THEN keeps the field as it was`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            typeAmount("12345678901234567890")

            // Then
            assertEquals("", viewModel.uiState.value.amountText)
        }

    @Test
    fun `GIVEN the bill WHEN typing zero THEN shows the amount error`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        typeAmount("0")

        // Then
        assertFalse(viewModel.uiState.value.isAmountValid)
        assertTrue(viewModel.uiState.value.showsAmountError)
    }

    @Test
    fun `GIVEN an amount typed WHEN clearing it THEN shows the amount error`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("10")

        // When
        typeAmount("")

        // Then
        assertTrue(viewModel.uiState.value.showsAmountError)
    }

    @Test
    fun `GIVEN the bill WHEN typing 100 million THEN the amount is valid`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        typeAmount("100.000.000,00")

        // Then
        assertEquals(10_000_000_000L, viewModel.uiState.value.amountMinor)
        assertTrue(viewModel.uiState.value.isAmountValid)
    }

    @Test
    fun `GIVEN the bill WHEN typing one cent over 100 million THEN shows the amount error`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        typeAmount("100000000,01")

        // Then
        assertFalse(viewModel.uiState.value.isAmountValid)
        assertTrue(viewModel.uiState.value.showsAmountError)
    }

    @Test
    fun `GIVEN a group in yen WHEN typing 100 million and 1 THEN shows the amount error`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedGroup = trip.copy(currency = GroupCurrency.JPY))

        // When
        typeAmount("100000001")

        // Then
        assertEquals(100_000_001L, viewModel.uiState.value.amountMinor)
        assertTrue(viewModel.uiState.value.showsAmountError)
    }

    @Test
    fun `GIVEN the bill WHEN typing only spaces as the description THEN shows the description error`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnDescriptionChanged("   "))

            // Then
            assertFalse(viewModel.uiState.value.isDescriptionValid)
            assertTrue(viewModel.uiState.value.showsDescriptionError)
        }

    @Test
    fun `GIVEN the bill WHEN typing a description THEN shows no description error`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnDescriptionChanged("Mercado"))

        // Then
        assertEquals("Mercado", viewModel.uiState.value.description)
        assertTrue(viewModel.uiState.value.isDescriptionValid)
        assertFalse(viewModel.uiState.value.showsDescriptionError)
    }

    @Test
    fun `GIVEN the bill WHEN typing a description longer than 100 characters THEN keeps the first 100`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val long = "a".repeat(120)

            // When
            viewModel.onEvent(SplitBillUiEvent.OnDescriptionChanged(long))

            // Then
            assertEquals("a".repeat(100), viewModel.uiState.value.description)
        }

    @Test
    fun `GIVEN an amount only WHEN reading Salvar THEN it is disabled`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")

        // When
        val canSave = viewModel.uiState.value.canSave

        // Then
        assertFalse(canSave)
    }

    @Test
    fun `GIVEN a description only WHEN reading Salvar THEN it is disabled`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        describe("Mercado")

        // When
        val canSave = viewModel.uiState.value.canSave

        // Then
        assertFalse(canSave)
    }

    @Test
    fun `GIVEN an amount and a description WHEN reading Salvar THEN it is enabled`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        describe("Mercado")

        // When
        val canSave = viewModel.uiState.value.canSave

        // Then
        assertTrue(canSave)
    }

    @Test
    fun `GIVEN Room not read yet WHEN filling in the bill THEN Salvar stays disabled`() = runTest(testDispatcher) {
        // Given
        prepareScenario(isRoomRead = false)
        typeAmount("100")

        // When
        describe("Mercado")

        // Then
        assertFalse(viewModel.uiState.value.canSave)
    }

    @Test
    fun `GIVEN this device user paid an equal split WHEN typing the amount THEN shows their share and refund`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            typeAmount("312,00")

            // Then
            assertEquals(7_800L, viewModel.uiState.value.myShareMinor)
            assertEquals(23_400L, viewModel.uiState.value.refundMinor)
        }

    @Test
    fun `GIVEN someone else paid WHEN typing the amount THEN shows the share but no refund`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            pickPayer(BRUNO)

            // When
            typeAmount("312,00")

            // Then
            assertEquals(7_800L, viewModel.uiState.value.myShareMinor)
            assertNull(viewModel.uiState.value.refundMinor)
        }

    @Test
    fun `GIVEN this device user paid and is out of the split WHEN typing the amount THEN gets it all back`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(PIERRE))
            viewModel.onEvent(SplitBillUiEvent.OnSplitDone)

            // When
            typeAmount("300")

            // Then
            assertNull(viewModel.uiState.value.myShareMinor)
            assertEquals(30_000L, viewModel.uiState.value.refundMinor)
        }

    @Test
    fun `GIVEN no amount WHEN reading the help THEN shows no share nor refund`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("0")

        // When
        val state = viewModel.uiState.value

        // Then
        assertNull(state.myShareMinor)
        assertNull(state.refundMinor)
    }

    @Test
    fun `GIVEN the bill WHEN tapping Quem pagou THEN opens the sheet with the payer marked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnPayerClicked)

            // Then
            assertEquals(PayerSelection(PIERRE), viewModel.uiState.value.payerSelection)
        }

    @Test
    fun `GIVEN the payer sheet WHEN marking another member THEN marks them without changing the payer`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(SplitBillUiEvent.OnPayerClicked)

            // When
            viewModel.onEvent(SplitBillUiEvent.OnPayerPicked(BRUNO))

            // Then
            assertEquals(PayerSelection(BRUNO), viewModel.uiState.value.payerSelection)
            assertEquals(PIERRE, viewModel.uiState.value.payerId)
        }

    @Test
    fun `GIVEN the payer sheet WHEN marking someone not in the group THEN keeps the mark`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(SplitBillUiEvent.OnPayerClicked)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPayerPicked("someone-else"))

        // Then
        assertEquals(PayerSelection(PIERRE), viewModel.uiState.value.payerSelection)
    }

    @Test
    fun `GIVEN another member marked WHEN tapping Pronto THEN they pay and the sheet closes`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(SplitBillUiEvent.OnPayerClicked)
            viewModel.onEvent(SplitBillUiEvent.OnPayerPicked(BRUNO))

            // When
            viewModel.onEvent(SplitBillUiEvent.OnPayerDone)

            // Then
            assertEquals(BRUNO, viewModel.uiState.value.payerId)
            assertNull(viewModel.uiState.value.payerSelection)
            assertEquals(listOf(BRUNO), viewModel.uiState.value.split.payerIds)
        }

    @Test
    fun `GIVEN another member marked WHEN dismissing the sheet THEN the payer stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(SplitBillUiEvent.OnPayerClicked)
        viewModel.onEvent(SplitBillUiEvent.OnPayerPicked(BRUNO))

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPayerDismissed)

        // Then
        assertEquals(PIERRE, viewModel.uiState.value.payerId)
        assertNull(viewModel.uiState.value.payerSelection)
    }

    @Test
    fun `GIVEN the payer sheet closed WHEN Pronto arrives THEN the payer stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        val event = SplitBillUiEvent.OnPayerDone

        // When
        viewModel.onEvent(event)

        // Then
        assertEquals(PIERRE, viewModel.uiState.value.payerId)
        assertNull(viewModel.uiState.value.payerSelection)
    }

    @Test
    fun `GIVEN an equal split with a cent left over WHEN another member pays THEN the cent moves to them`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100,01")

            // When
            pickPayer(BRUNO)

            // Then
            assertEquals(
                mapOf(ANA to 2_500L, PIERRE to 2_500L, BRUNO to 2_501L, CARLA to 2_500L),
                viewModel.uiState.value.split
                    .shareByMember(),
            )
        }

    @Test
    fun `GIVEN the bill WHEN tapping Divisao THEN opens Dividir with the bill split`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")

        // When
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)

        // Then
        assertEquals(viewModel.uiState.value.split, viewModel.uiState.value.splitEditor)
    }

    @Test
    fun `GIVEN Dividir open WHEN unchecking a person THEN the bill split stays as it was`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(CARLA))

        // Then
        assertFalse(editor().row(CARLA).isIncluded)
        assertTrue(
            viewModel.uiState.value.split
                .row(CARLA)
                .isIncluded,
        )
    }

    @Test
    fun `GIVEN a person unchecked in Dividir WHEN tapping Pronto THEN the bill splits without them`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("90")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(CARLA))

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSplitDone)

            // Then
            assertNull(viewModel.uiState.value.splitEditor)
            assertEquals(
                mapOf(ANA to 3_000L, PIERRE to 3_000L, BRUNO to 3_000L, CARLA to null),
                viewModel.uiState.value.split
                    .shareByMember(),
            )
        }

    @Test
    fun `GIVEN a person unchecked in Dividir WHEN dismissing it THEN the bill split stays as it was`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            val before = viewModel.uiState.value.split
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(CARLA))

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSplitDismissed)

            // Then
            assertNull(viewModel.uiState.value.splitEditor)
            assertEquals(before, viewModel.uiState.value.split)
        }

    @Test
    fun `GIVEN everyone unchecked in Dividir WHEN tapping Pronto THEN Dividir stays open`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        val before = viewModel.uiState.value.split
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        viewModel.onEvent(SplitBillUiEvent.OnEveryoneToggled)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnSplitDone)

        // Then
        assertNotNull(viewModel.uiState.value.splitEditor)
        assertEquals(before, viewModel.uiState.value.split)
    }

    @Test
    fun `GIVEN everyone in WHEN tapping Desmarcar todos THEN unchecks everyone`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnEveryoneToggled)

        // Then
        assertTrue(editor().rows.none { it.isIncluded })
        assertFalse(editor().isEveryoneIncluded)
        assertFalse(editor().addsUp)
    }

    @Test
    fun `GIVEN someone out WHEN tapping Marcar todos THEN checks everyone`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(BRUNO))

        // When
        viewModel.onEvent(SplitBillUiEvent.OnEveryoneToggled)

        // Then
        assertTrue(editor().rows.all { it.isIncluded })
        assertTrue(editor().isEveryoneIncluded)
    }

    @Test
    fun `GIVEN an unchecked person WHEN checking them again THEN they are back in`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(BRUNO))

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(BRUNO))

        // Then
        assertTrue(editor().row(BRUNO).isIncluded)
        assertEquals(2_500L, editor().row(BRUNO).shareMinor)
    }

    @Test
    fun `GIVEN an equal split with a cent left over WHEN reading it THEN the payer takes the cent`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100,01")

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)

            // Then
            assertEquals(2_500L, editor().perPersonMinor)
            assertEquals(
                mapOf(ANA to 2_500L, PIERRE to 2_501L, BRUNO to 2_500L, CARLA to 2_500L),
                editor().shareByMember(),
            )
        }

    @Test
    fun `GIVEN cents left over and the payer out WHEN unchecking the payer THEN the first members take one each`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100,01")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)

            // When
            viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(PIERRE))

            // Then
            assertEquals(
                mapOf(ANA to 3_334L, PIERRE to null, BRUNO to 3_334L, CARLA to 3_333L),
                editor().shareByMember(),
            )
        }

    @Test
    fun `GIVEN Dividir open WHEN unchecking everyone THEN no row shows a share`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnEveryoneToggled)

        // Then
        assertTrue(editor().rows.all { it.shareMinor == null })
    }

    @Test
    fun `GIVEN Dividir closed WHEN a person toggle arrives THEN the bill split stays as it was`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            val before = viewModel.uiState.value.split

            // When
            viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(CARLA))

            // Then
            assertNull(viewModel.uiState.value.splitEditor)
            assertEquals(before, viewModel.uiState.value.split)
        }

    @Test
    fun `GIVEN amounts typed in Valores WHEN tapping Valores again THEN keeps what was typed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            switchTo(SplitMode.AMOUNT)
            viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(ANA, "40,00"))

            // When
            switchTo(SplitMode.AMOUNT)

            // Then
            assertEquals("40,00", editor().row(ANA).valueText)
        }

    @Test
    fun `GIVEN everyone in WHEN switching to Valores THEN fills the equal amounts with a comma`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100,01")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)

            // When
            switchTo(SplitMode.AMOUNT)

            // Then
            assertEquals(SplitMode.AMOUNT, editor().mode)
            assertEquals(
                mapOf(ANA to "25,00", PIERRE to "25,01", BRUNO to "25,00", CARLA to "25,00"),
                editor().valueByMember(),
            )
            assertTrue(editor().addsUp)
        }

    @Test
    fun `GIVEN a device that writes a decimal point WHEN switching to Valores THEN fills the amounts with a point`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(decimalSeparator = '.')
            typeAmount("100")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)

            // When
            switchTo(SplitMode.AMOUNT)

            // Then
            assertEquals("25.00", editor().row(ANA).valueText)
        }

    @Test
    fun `GIVEN a device whose decimal separator is neither WHEN switching to Valores THEN fills them with a point`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(decimalSeparator = '٫')
            typeAmount("100")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)

            // When
            switchTo(SplitMode.AMOUNT)

            // Then
            assertEquals("25.00", editor().row(ANA).valueText)
            assertTrue(editor().addsUp)
        }

    @Test
    fun `GIVEN a group in yen WHEN switching to Valores THEN fills the amounts without decimals`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedGroup = trip.copy(currency = GroupCurrency.JPY))
            typeAmount("1000")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)

            // When
            switchTo(SplitMode.AMOUNT)

            // Then
            assertEquals("250", editor().row(ANA).valueText)
            assertTrue(editor().addsUp)
        }

    @Test
    fun `GIVEN someone unchecked WHEN switching to Valores THEN they start blank`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("90")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(CARLA))

        // When
        switchTo(SplitMode.AMOUNT)

        // Then
        assertEquals(
            mapOf(ANA to "30,00", PIERRE to "30,00", BRUNO to "30,00", CARLA to ""),
            editor().valueByMember(),
        )
        assertEquals(listOf(CARLA), editor().excluded.map { it.id })
    }

    @Test
    fun `GIVEN Valores WHEN typing more than the total THEN shows how much is over`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.AMOUNT)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(ANA, "40,00"))

        // Then
        assertEquals(11_500L, editor().assignedMinor)
        assertEquals(-1_500L, editor().remainingMinor)
        assertFalse(editor().addsUp)
        assertTrue(editor().rows.all { it.shareMinor == null })
    }

    @Test
    fun `GIVEN Valores WHEN clearing a field THEN shows what is missing and who has no value`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            switchTo(SplitMode.AMOUNT)

            // When
            viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(CARLA, ""))

            // Then
            assertEquals(7_500L, editor().assignedMinor)
            assertEquals(2_500L, editor().remainingMinor)
            assertEquals(listOf(CARLA), editor().withoutValue.map { it.id })
            assertFalse(editor().addsUp)
        }

    @Test
    fun `GIVEN Valores WHEN typing zero for someone THEN they are out of the split`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.AMOUNT)
        viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(ANA, "50,00"))

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(CARLA, "0"))

        // Then
        assertEquals(listOf(CARLA), editor().excluded.map { it.id })
        assertEquals(listOf(CARLA), editor().withoutValue.map { it.id })
        assertTrue(editor().addsUp)
        assertEquals(
            mapOf(ANA to 5_000L, PIERRE to 2_500L, BRUNO to 2_500L, CARLA to null),
            editor().shareByMember(),
        )
    }

    @Test
    fun `GIVEN Valores WHEN typing letters in a field THEN keeps only digits and separators`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            switchTo(SplitMode.AMOUNT)

            // When
            viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(ANA, "R$ 40,00 abc"))

            // Then
            assertEquals("40,00", editor().row(ANA).valueText)
        }

    @Test
    fun `GIVEN Valores WHEN pasting more digits than an amount has in a field THEN keeps the field as it was`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            switchTo(SplitMode.AMOUNT)
            val before = editor().row(ANA).valueText

            // When
            viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(ANA, "12345678901234567890"))

            // Then
            assertEquals(before, editor().row(ANA).valueText)
        }

    @Test
    fun `GIVEN everyone in WHEN switching to percent THEN splits 100 evenly`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)

        // When
        switchTo(SplitMode.PERCENT)

        // Then
        assertEquals(
            mapOf(ANA to "25", PIERRE to "25", BRUNO to "25", CARLA to "25"),
            editor().valueByMember(),
        )
        assertEquals(100L, editor().percentSum)
        assertEquals(0L, editor().remainingPercent)
        assertTrue(editor().addsUp)
    }

    @Test
    fun `GIVEN three in with the payer WHEN switching to percent THEN the payer takes the extra point`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(CARLA))

            // When
            switchTo(SplitMode.PERCENT)

            // Then
            assertEquals(
                mapOf(ANA to "33", PIERRE to "34", BRUNO to "33", CARLA to ""),
                editor().valueByMember(),
            )
        }

    @Test
    fun `GIVEN three in without the payer WHEN switching to percent THEN the first member takes the extra point`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(PIERRE))

            // When
            switchTo(SplitMode.PERCENT)

            // Then
            assertEquals(
                mapOf(ANA to "34", PIERRE to "", BRUNO to "33", CARLA to "33"),
                editor().valueByMember(),
            )
        }

    @Test
    fun `GIVEN percent WHEN the percentages sum more than 100 THEN shows how much is over`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.PERCENT)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(ANA, "40"))

        // Then
        assertEquals(115L, editor().percentSum)
        assertEquals(-15L, editor().remainingPercent)
        assertFalse(editor().addsUp)
    }

    @Test
    fun `GIVEN percent WHEN the percentages sum less than 100 THEN shows what is missing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.PERCENT)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(ANA, "10"))

        // Then
        assertEquals(85L, editor().percentSum)
        assertEquals(15L, editor().remainingPercent)
        assertFalse(editor().addsUp)
    }

    @Test
    fun `GIVEN percent adding up to 100 WHEN reading the rows THEN each shows its part of the total`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("200")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            switchTo(SplitMode.PERCENT)
            viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(ANA, "50"))

            // When
            viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(CARLA, "0"))

            // Then
            assertTrue(editor().addsUp)
            assertEquals(
                mapOf(ANA to 10_000L, PIERRE to 5_000L, BRUNO to 5_000L, CARLA to null),
                editor().shareByMember(),
            )
        }

    @Test
    fun `GIVEN percent WHEN typing a decimal THEN keeps only the digits`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.PERCENT)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(ANA, "2,5%"))

        // Then
        assertEquals("25", editor().row(ANA).valueText)
    }

    @Test
    fun `GIVEN percent WHEN typing four digits THEN keeps the first three`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.PERCENT)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(ANA, "1234"))

        // Then
        assertEquals("123", editor().row(ANA).valueText)
    }

    @Test
    fun `GIVEN everyone in WHEN switching to Partes THEN everyone has one part`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)

        // When
        switchTo(SplitMode.SHARES)

        // Then
        assertEquals(listOf(1L, 1L, 1L, 1L), editor().rows.map { it.parts })
        assertEquals(4L, editor().totalParts)
        assertEquals(2_500L, editor().partValueMinor)
    }

    @Test
    fun `GIVEN Partes WHEN adding a part to someone THEN they take two parts of the total`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.SHARES)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPartsIncreased(ANA))

        // Then
        assertEquals(2L, editor().row(ANA).parts)
        assertEquals(5L, editor().totalParts)
        assertEquals(2_000L, editor().partValueMinor)
        assertEquals(
            mapOf(ANA to 4_000L, PIERRE to 2_000L, BRUNO to 2_000L, CARLA to 2_000L),
            editor().shareByMember(),
        )
    }

    @Test
    fun `GIVEN Partes WHEN taking the only part from someone THEN they are out of the split`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("90")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            switchTo(SplitMode.SHARES)

            // When
            viewModel.onEvent(SplitBillUiEvent.OnPartsDecreased(CARLA))

            // Then
            assertEquals(0L, editor().row(CARLA).parts)
            assertEquals(listOf(CARLA), editor().excluded.map { it.id })
            assertEquals(listOf(ANA, PIERRE, BRUNO), editor().included.map { it.id })
            assertNull(editor().row(CARLA).shareMinor)
        }

    @Test
    fun `GIVEN someone with no parts WHEN taking another part THEN they stay at zero`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.SHARES)
        viewModel.onEvent(SplitBillUiEvent.OnPartsDecreased(CARLA))

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPartsDecreased(CARLA))

        // Then
        assertEquals(0L, editor().row(CARLA).parts)
    }

    @Test
    fun `GIVEN someone with 99 parts WHEN adding a part THEN they stay at 99`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.SHARES)
        repeat(98) { viewModel.onEvent(SplitBillUiEvent.OnPartsIncreased(ANA)) }

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPartsIncreased(ANA))

        // Then
        assertEquals(99L, editor().row(ANA).parts)
    }

    @Test
    fun `GIVEN someone unchecked in Igual WHEN switching to Partes THEN they start with no parts`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(CARLA))

            // When
            switchTo(SplitMode.SHARES)

            // Then
            assertEquals(listOf(1L, 1L, 1L, 0L), editor().rows.map { it.parts })
        }

    @Test
    fun `GIVEN nobody checked WHEN switching to Partes THEN everyone has one part`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        viewModel.onEvent(SplitBillUiEvent.OnEveryoneToggled)

        // When
        switchTo(SplitMode.SHARES)

        // Then
        assertEquals(listOf(1L, 1L, 1L, 1L), editor().rows.map { it.parts })
        assertTrue(editor().addsUp)
    }

    @Test
    fun `GIVEN someone with no parts WHEN switching to Igual THEN they are unchecked`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.SHARES)
        viewModel.onEvent(SplitBillUiEvent.OnPartsDecreased(BRUNO))

        // When
        switchTo(SplitMode.EQUAL)

        // Then
        assertEquals(listOf(true, true, false, true), editor().rows.map { it.isIncluded })
        assertEquals(
            mapOf(ANA to 3_333L, PIERRE to 3_334L, BRUNO to null, CARLA to 3_333L),
            editor().shareByMember(),
        )
    }

    @Test
    fun `GIVEN someone blank in Valores WHEN switching to percent THEN they start blank`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.AMOUNT)
        viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(ANA, ""))

        // When
        switchTo(SplitMode.PERCENT)

        // Then
        assertEquals(
            mapOf(ANA to "", PIERRE to "34", BRUNO to "33", CARLA to "33"),
            editor().valueByMember(),
        )
    }

    @Test
    fun `GIVEN a Partes split confirmed WHEN saving THEN saves the parts as weights`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        describe("Mercado")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.SHARES)
        viewModel.onEvent(SplitBillUiEvent.OnPartsIncreased(ANA))
        viewModel.onEvent(SplitBillUiEvent.OnSplitDone)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

        // Then
        val saved = expenses.createdExpenses.single()
        assertEquals(SplitMode.SHARES, saved.splitMode)
        assertEquals(
            listOf(
                ExpenseShare(
                    memberId = ANA,
                    amountMinor = 4_000L,
                    weight = 2L,
                ),
                ExpenseShare(
                    memberId = PIERRE,
                    amountMinor = 2_000L,
                    weight = 1L,
                ),
                ExpenseShare(
                    memberId = BRUNO,
                    amountMinor = 2_000L,
                    weight = 1L,
                ),
                ExpenseShare(
                    memberId = CARLA,
                    amountMinor = 2_000L,
                    weight = 1L,
                ),
            ),
            saved.shares,
        )
    }

    @Test
    fun `GIVEN an equal split WHEN changing the amount THEN the shares follow it`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")

        // When
        typeAmount("200")

        // Then
        assertEquals(20_000L, viewModel.uiState.value.split.totalMinor)
        assertEquals(
            mapOf(ANA to 5_000L, PIERRE to 5_000L, BRUNO to 5_000L, CARLA to 5_000L),
            viewModel.uiState.value.split
                .shareByMember(),
        )
    }

    @Test
    fun `GIVEN a Valores split confirmed WHEN doubling the amount THEN doubles each part`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        confirmAmounts(values = arrayOf(ANA to "60,00", PIERRE to "40,00", BRUNO to "", CARLA to ""))

        // When
        typeAmount("200")

        // Then
        assertEquals(
            mapOf(ANA to "120,00", PIERRE to "80,00", BRUNO to "", CARLA to ""),
            viewModel.uiState.value.split
                .valueByMember(),
        )
        assertTrue(viewModel.uiState.value.split.addsUp)
    }

    @Test
    fun `GIVEN a Valores split confirmed WHEN the new amount leaves a cent over THEN the payer takes it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            confirmAmounts(values = arrayOf(ANA to "50,00", PIERRE to "50,00", BRUNO to "", CARLA to ""))

            // When
            typeAmount("100,01")

            // Then
            assertEquals(
                mapOf(ANA to "50,00", PIERRE to "50,01", BRUNO to "", CARLA to ""),
                viewModel.uiState.value.split
                    .valueByMember(),
            )
            assertTrue(viewModel.uiState.value.split.addsUp)
        }

    @Test
    fun `GIVEN Valores confirmed and the amount retyped WHEN typing ten reais THEN rescales the confirmed parts`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            confirmAmounts(values = arrayOf(ANA to "33,33", PIERRE to "33,34", BRUNO to "33,33", CARLA to ""))

            // When
            typeDigits("1000")

            // Then
            assertEquals(
                mapOf(ANA to "3,33", PIERRE to "3,34", BRUNO to "3,33", CARLA to ""),
                viewModel.uiState.value.split
                    .valueByMember(),
            )
        }

    @Test
    fun `GIVEN Valores confirmed and the amount retyped WHEN reaching the confirmed amount THEN the parts are back`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            confirmAmounts(values = arrayOf(ANA to "33,33", PIERRE to "33,34", BRUNO to "33,33", CARLA to ""))
            typeDigits("1000")

            // When
            viewModel.onEvent(SplitBillUiEvent.OnAmountChanged(viewModel.uiState.value.amountText + "0"))

            // Then
            assertEquals(
                mapOf(ANA to "33,33", PIERRE to "33,34", BRUNO to "33,33", CARLA to ""),
                viewModel.uiState.value.split
                    .valueByMember(),
            )
            assertTrue(viewModel.uiState.value.split.addsUp)
        }

    @Test
    fun `GIVEN a Valores split confirmed WHEN clearing the amount THEN the split has no total and does not add up`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            describe("Mercado")
            confirmAmounts(values = arrayOf(ANA to "60,00", PIERRE to "40,00", BRUNO to "", CARLA to ""))

            // When
            typeAmount("")

            // Then
            assertEquals(0L, viewModel.uiState.value.split.totalMinor)
            assertFalse(viewModel.uiState.value.split.addsUp)
            assertFalse(viewModel.uiState.value.canSave)
        }

    @Test
    fun `GIVEN Valores confirmed and the amount cleared WHEN typing a new one THEN rescales the confirmed parts`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            confirmAmounts(values = arrayOf(ANA to "60,00", PIERRE to "40,00", BRUNO to "", CARLA to ""))
            typeAmount("")

            // When
            typeAmount("50")

            // Then
            assertEquals(
                mapOf(ANA to "30,00", PIERRE to "20,00", BRUNO to "", CARLA to ""),
                viewModel.uiState.value.split
                    .valueByMember(),
            )
            assertTrue(viewModel.uiState.value.split.addsUp)
        }

    @Test
    fun `GIVEN an equal split WHEN typing an amount over the limit THEN the split has no total`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")

            // When
            typeAmount("100000000,01")

            // Then
            assertEquals(0L, viewModel.uiState.value.split.totalMinor)
            assertFalse(viewModel.uiState.value.split.addsUp)
        }

    @Test
    fun `GIVEN the bill open WHEN a member leaves the group THEN they leave the people and the split`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("90")

            // When
            groups.groups.value = listOf(trip.copy(members = listOf(ana, pierre, carla)))

            // Then
            assertEquals(
                listOf(ANA, PIERRE, CARLA),
                viewModel.uiState.value.people
                    .map { it.id },
            )
            assertEquals(
                mapOf(ANA to 3_000L, PIERRE to 3_000L, CARLA to 3_000L),
                viewModel.uiState.value.split
                    .shareByMember(),
            )
        }

    @Test
    fun `GIVEN an amount typed WHEN the group changes currency THEN the split adds up to the amount in it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("12,5")

            // When
            groups.groups.value = listOf(trip.copy(currency = GroupCurrency.JPY))

            // Then
            val state = viewModel.uiState.value
            assertEquals("12", state.amountText)
            assertEquals(12L, state.amountMinor)
            assertEquals(12L, state.split.totalMinor)
            assertEquals(12L, state.split.shares?.sumOf { it.amountMinor })
        }

    @Test
    fun `GIVEN Valores open WHEN the group changes currency THEN each part keeps its number`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("50,00")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            switchTo(SplitMode.AMOUNT)
            viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(ANA, "12,50"))

            // When
            groups.groups.value = listOf(trip.copy(currency = GroupCurrency.JPY))

            // Then
            assertEquals("12", editor().row(ANA).valueText)
        }

    @Test
    fun `GIVEN Dividir open WHEN a member leaves the group THEN they leave Dividir too`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("90")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)

        // When
        groups.groups.value = listOf(trip.copy(members = listOf(ana, pierre, carla)))

        // Then
        assertEquals(listOf(ANA, PIERRE, CARLA), editor().rows.map { it.person.id })
    }

    @Test
    fun `GIVEN an equal split WHEN a member joins the group THEN they come into the split`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")

        // When
        groups.groups.value = listOf(trip.copy(members = trip.members + diego))

        // Then
        assertEquals(
            listOf(ANA, PIERRE, BRUNO, CARLA, DIEGO),
            viewModel.uiState.value.people
                .map { it.id },
        )
        assertTrue(
            viewModel.uiState.value.split
                .row(DIEGO)
                .isIncluded,
        )
        assertEquals(
            2_000L,
            viewModel.uiState.value.split
                .row(DIEGO)
                .shareMinor,
        )
    }

    @Test
    fun `GIVEN a Valores split confirmed WHEN a member joins the group THEN they stay out and it still adds up`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            confirmAmounts(values = arrayOf(ANA to "25,00", PIERRE to "25,00", BRUNO to "25,00", CARLA to "25,00"))

            // When
            groups.groups.value = listOf(trip.copy(members = trip.members + diego))

            // Then
            val split = viewModel.uiState.value.split
            assertEquals("", split.row(DIEGO).valueText)
            assertEquals(listOf(DIEGO), split.excluded.map { it.id })
            assertTrue(split.addsUp)
        }

    @Test
    fun `GIVEN Partes open in Dividir WHEN a member joins the group THEN they have no parts`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            switchTo(SplitMode.SHARES)

            // When
            groups.groups.value = listOf(trip.copy(members = trip.members + diego))

            // Then
            assertEquals(0L, editor().row(DIEGO).parts)
            assertEquals(listOf(DIEGO), editor().excluded.map { it.id })
            assertTrue(editor().addsUp)
        }

    @Test
    fun `GIVEN a percent split confirmed WHEN a member joins the group THEN they stay out and it still adds up`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            switchTo(SplitMode.PERCENT)
            viewModel.onEvent(SplitBillUiEvent.OnSplitDone)

            // When
            groups.groups.value = listOf(trip.copy(members = trip.members + diego))

            // Then
            val split = viewModel.uiState.value.split
            assertEquals(listOf(DIEGO), split.excluded.map { it.id })
            assertTrue(split.addsUp)
        }

    @Test
    fun `GIVEN another member paying WHEN they leave the group THEN this device user pays`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        pickPayer(BRUNO)

        // When
        groups.groups.value = listOf(trip.copy(members = listOf(ana, pierre, carla)))

        // Then
        assertEquals(PIERRE, viewModel.uiState.value.payerId)
        assertEquals(listOf(PIERRE), viewModel.uiState.value.split.payerIds)
    }

    @Test
    fun `GIVEN another member paying WHEN someone else leaves the group THEN the payer stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            pickPayer(BRUNO)

            // When
            groups.groups.value = listOf(trip.copy(members = listOf(ana, pierre, bruno)))

            // Then
            assertEquals(BRUNO, viewModel.uiState.value.payerId)
        }

    @Test
    fun `GIVEN a member marked in the payer sheet WHEN they leave the group THEN the sheet closes`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(SplitBillUiEvent.OnPayerClicked)
            viewModel.onEvent(SplitBillUiEvent.OnPayerPicked(BRUNO))

            // When
            groups.groups.value = listOf(trip.copy(members = listOf(ana, pierre, carla)))

            // Then
            assertNull(viewModel.uiState.value.payerSelection)
            assertEquals(PIERRE, viewModel.uiState.value.payerId)
        }

    @Test
    fun `GIVEN a member marked in the payer sheet WHEN someone else leaves the group THEN the mark stays`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(SplitBillUiEvent.OnPayerClicked)
            viewModel.onEvent(SplitBillUiEvent.OnPayerPicked(ANA))

            // When
            groups.groups.value = listOf(trip.copy(members = listOf(ana, pierre, carla)))

            // Then
            assertEquals(PayerSelection(ANA), viewModel.uiState.value.payerSelection)
        }

    @Test
    fun `GIVEN a Valores split confirmed WHEN a member with a part leaves the group THEN Salvar is disabled`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            describe("Mercado")
            confirmAmounts(values = arrayOf(ANA to "25,00", PIERRE to "25,00", BRUNO to "25,00", CARLA to "25,00"))

            // When
            groups.groups.value = listOf(trip.copy(members = listOf(ana, pierre, carla)))

            // Then
            assertFalse(viewModel.uiState.value.split.addsUp)
            assertFalse(viewModel.uiState.value.canSave)
        }

    @Test
    fun `GIVEN the screen on top WHEN the group is gone THEN goes back`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        groups.groups.value = emptyList()

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN another screen on top WHEN the group is gone THEN stays under it`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        navigator.navigate(
            Route.GroupDetail(
                groupId = GROUP_ID,
                joinedAs = null,
                tab = GroupTab.MEMBERS,
                isOverBill = false,
            ),
        )

        // When
        groups.groups.value = emptyList()

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                route,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.MEMBERS,
                    isOverBill = false,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN the group gone while another screen was on top WHEN that screen closes THEN goes back`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            navigator.navigate(
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.MEMBERS,
                    isOverBill = false,
                ),
            )
            groups.groups.value = emptyList()

            // When
            navigator.navigateBack()

            // Then
            assertEquals(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = GROUP_ID,
                        joinedAs = null,
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the group still there WHEN another screen on top closes THEN stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        navigator.navigate(
            Route.GroupDetail(
                groupId = GROUP_ID,
                joinedAs = null,
                tab = GroupTab.MEMBERS,
                isOverBill = false,
            ),
        )

        // When
        navigator.navigateBack()

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                route,
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN no internet WHEN the screen opens THEN shows the offline notice`() = runTest(testDispatcher) {
        // Given
        prepareScenario(online = false)

        // When
        val state = viewModel.uiState.value

        // Then
        assertTrue(state.showsOfflineNotice)
    }

    @Test
    fun `GIVEN no internet WHEN the connection comes back THEN hides the offline notice`() = runTest(testDispatcher) {
        // Given
        prepareScenario(online = false)

        // When
        isOnline.value = true

        // Then
        assertFalse(viewModel.uiState.value.showsOfflineNotice)
    }

    @Test
    fun `GIVEN internet WHEN the screen opens THEN shows no offline notice`() = runTest(testDispatcher) {
        // Given
        prepareScenario(online = true)

        // When
        val state = viewModel.uiState.value

        // Then
        assertFalse(state.showsOfflineNotice)
    }

    @Test
    fun `GIVEN no internet and a bill filled in WHEN tapping Salvar THEN saves it on the device and goes back`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(online = false)
            typeAmount("100")
            describe("Mercado")

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // Then
            assertEquals(1, expenses.createdExpenses.size)
            assertEquals(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = GROUP_ID,
                        joinedAs = null,
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN a bill filled in WHEN tapping Salvar THEN saves it as filled in`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("312,00")
        describe("  Mercado  ")

        // When
        viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

        // Then
        val saved = expenses.createdExpenses.single()
        assertEquals(GROUP_ID, saved.groupId)
        assertEquals("Mercado", saved.description)
        assertEquals(31_200L, saved.amountMinor)
        assertEquals(listOf(ExpensePayer(PIERRE, 31_200L)), saved.payers)
        assertEquals(SplitMode.EQUAL, saved.splitMode)
        assertEquals(
            listOf(
                ExpenseShare(
                    memberId = ANA,
                    amountMinor = 7_800L,
                    weight = 1L,
                ),
                ExpenseShare(
                    memberId = PIERRE,
                    amountMinor = 7_800L,
                    weight = 1L,
                ),
                ExpenseShare(
                    memberId = BRUNO,
                    amountMinor = 7_800L,
                    weight = 1L,
                ),
                ExpenseShare(
                    memberId = CARLA,
                    amountMinor = 7_800L,
                    weight = 1L,
                ),
            ),
            saved.shares,
        )
        assertEquals(nowMillis, saved.spentAt)
    }

    @Test
    fun `GIVEN a bill filled in WHEN tapping Salvar THEN goes back`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        describe("Mercado")

        // When
        viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
            ),
            navigator.backStack.value,
        )
        assertTrue(actions.isEmpty())
    }

    @Test
    fun `GIVEN a bill split from the group statistics WHEN tapping Salvar THEN goes back to them`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                openedOver = listOf(
                    Route.GroupDetail(
                        groupId = GROUP_ID,
                        joinedAs = null,
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                    Route.GroupStats(GROUP_ID),
                ),
            )
            typeAmount("100")
            describe("Mercado")

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // Then
            assertEquals(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = GROUP_ID,
                        joinedAs = null,
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                    Route.GroupStats(GROUP_ID),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN another payer a Valores split and another day WHEN tapping Salvar THEN saves them`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val yesterday = Instant.parse("2026-10-29T20:00:00Z").toEpochMilliseconds()
            typeAmount("100")
            describe("Mercado")
            pickPayer(BRUNO)
            viewModel.pickSpentAt(yesterday)
            confirmAmounts(values = arrayOf(ANA to "70,00", PIERRE to "", BRUNO to "30,00", CARLA to ""))

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // Then
            val saved = expenses.createdExpenses.single()
            assertEquals(listOf(ExpensePayer(BRUNO, 10_000L)), saved.payers)
            assertEquals(SplitMode.AMOUNT, saved.splitMode)
            assertEquals(
                listOf(
                    ExpenseShare(
                        memberId = ANA,
                        amountMinor = 7_000L,
                        weight = 7_000L,
                    ),
                    ExpenseShare(
                        memberId = BRUNO,
                        amountMinor = 3_000L,
                        weight = 3_000L,
                    ),
                ),
                saved.shares,
            )
            assertEquals(yesterday, saved.spentAt)
        }

    @Test
    fun `GIVEN no description WHEN tapping Salvar THEN saves nothing and stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")

        // When
        viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

        // Then
        assertTrue(expenses.createdExpenses.isEmpty())
        assertFalse(viewModel.uiState.value.isSaving)
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                route,
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN a save in flight WHEN reading the screen THEN shows it saving with Salvar disabled`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(createGate = CompletableDeferred())
            typeAmount("100")
            describe("Mercado")
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.isSaving)
            assertFalse(state.canSave)
        }

    @Test
    fun `GIVEN a second tap on Salvar while saving WHEN the save finishes THEN saves the bill once`() =
        runTest(testDispatcher) {
            // Given
            val gate = CompletableDeferred<Unit>()
            prepareScenario(createGate = gate)
            typeAmount("100")
            describe("Mercado")
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // When
            gate.complete(Unit)

            // Then
            assertEquals(1, expenses.createdExpenses.size)
            assertEquals(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = GROUP_ID,
                        joinedAs = null,
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the screen closed by a native back while saving WHEN the save finishes THEN does not go back again`() =
        runTest(testDispatcher) {
            // Given
            val gate = CompletableDeferred<Unit>()
            prepareScenario(createGate = gate)
            typeAmount("100")
            describe("Mercado")
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)
            navigator.navigateBack()

            // When
            gate.complete(Unit)

            // Then
            assertEquals(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = GROUP_ID,
                        joinedAs = null,
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                ),
                navigator.backStack.value,
            )
        }

    @Test
    fun `GIVEN the device fails to save WHEN tapping Salvar THEN says so and stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario(createError = IllegalStateException("disk full"))
        typeAmount("100")
        describe("Mercado")

        // When
        viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

        // Then
        assertEquals(listOf<SplitBillUiAction>(SplitBillUiAction.ShowSaveError), actions)
        assertFalse(viewModel.uiState.value.isSaving)
        assertTrue(viewModel.uiState.value.canSave)
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                route,
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN a bill filled in WHEN tapping close and discarding THEN goes back without saving`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            describe("Mercado")

            // When
            viewModel.onEvent(SplitBillUiEvent.OnCloseClicked)
            navigator.confirmDiscard()

            // Then
            assertEquals(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = GROUP_ID,
                        joinedAs = null,
                        tab = GroupTab.EXPENSES,
                        isOverBill = false,
                    ),
                ),
                navigator.backStack.value,
            )
            assertTrue(expenses.createdExpenses.isEmpty())
        }

    @Test
    fun `GIVEN a new bill filled in WHEN tapping Salvar THEN notes a bill created once for the review`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            describe("Mercado")

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // Then
            assertEquals(listOf<ReviewMoment>(ReviewMoment.BillCreated), notedMoments)
        }

    @Test
    fun `GIVEN no internet and a new bill filled in WHEN tapping Salvar THEN notes a bill created once`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(online = false)
            typeAmount("100")
            describe("Mercado")

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // Then
            assertEquals(listOf<ReviewMoment>(ReviewMoment.BillCreated), notedMoments)
        }

    @Test
    fun `GIVEN the device fails to save WHEN tapping Salvar THEN notes nothing for the review`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(createError = IllegalStateException("disk full"))
            typeAmount("100")
            describe("Mercado")

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // Then
            assertTrue(notedMoments.isEmpty())
        }

    @Test
    fun `GIVEN a new bill filled in and not saved WHEN reading the review moments THEN nothing was noted`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            describe("Mercado")

            // When
            val noted = notedMoments.toList()

            // Then
            assertTrue(noted.isEmpty())
        }

    @Test
    fun `GIVEN a bill with no description WHEN tapping Salvar THEN notes nothing for the review`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // Then
            assertTrue(notedMoments.isEmpty())
            assertTrue(expenses.createdExpenses.isEmpty())
        }

    @Test
    fun `GIVEN a save in flight WHEN reading the review moments THEN nothing is noted before it succeeds`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(createGate = CompletableDeferred())
            typeAmount("100")
            describe("Mercado")
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // When
            val noted = notedMoments.toList()

            // Then
            assertTrue(noted.isEmpty())
        }

    @Test
    fun `GIVEN a second tap on Salvar while saving WHEN the save finishes THEN notes a bill created once`() =
        runTest(testDispatcher) {
            // Given
            val gate = CompletableDeferred<Unit>()
            prepareScenario(createGate = gate)
            typeAmount("100")
            describe("Mercado")
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // When
            gate.complete(Unit)

            // Then
            assertEquals(listOf<ReviewMoment>(ReviewMoment.BillCreated), notedMoments)
        }

    @Test
    fun `GIVEN a bill filled in WHEN tapping close and discarding THEN notes nothing for the review`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            describe("Mercado")

            // When
            viewModel.onEvent(SplitBillUiEvent.OnCloseClicked)
            navigator.confirmDiscard()

            // Then
            assertTrue(notedMoments.isEmpty())
        }

    @Test
    fun `GIVEN another screen on top WHEN tapping close THEN the back stack stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        navigator.navigate(
            Route.GroupDetail(
                groupId = GROUP_ID,
                joinedAs = null,
                tab = GroupTab.MEMBERS,
                isOverBill = false,
            ),
        )

        // When
        viewModel.onEvent(SplitBillUiEvent.OnCloseClicked)

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                route,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.MEMBERS,
                    isOverBill = false,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN the bill WHEN tapping Quem pagou THEN sends the payer clicked once`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPayerClicked)

        // Then
        assertEquals(listOf("split_bill_payer_clicked" to emptyMap<String, Any>()), trackedEvents)
    }

    @Test
    fun `GIVEN the payer sheet WHEN marking another member THEN sends the payer picked without who`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(SplitBillUiEvent.OnPayerClicked)
            trackedEvents.clear()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnPayerPicked(ANA))

            // Then
            assertEquals(listOf("split_bill_payer_picked" to emptyMap<String, Any>()), trackedEvents)
        }

    @Test
    fun `GIVEN the payer sheet closed by Pronto WHEN a late payer pick arrives THEN sends nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(SplitBillUiEvent.OnPayerClicked)
            viewModel.onEvent(SplitBillUiEvent.OnPayerDone)
            trackedEvents.clear()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnPayerPicked(ANA))

            // Then
            assertEquals(emptyList(), trackedEvents)
            assertNull(viewModel.uiState.value.payerSelection)
        }

    @Test
    fun `GIVEN the payer sheet open WHEN tapping Pronto THEN sends the payer confirmed`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(SplitBillUiEvent.OnPayerClicked)
        viewModel.onEvent(SplitBillUiEvent.OnPayerPicked(ANA))
        trackedEvents.clear()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPayerDone)

        // Then
        assertEquals(listOf("split_bill_payer_confirmed" to emptyMap<String, Any>()), trackedEvents)
    }

    @Test
    fun `GIVEN the payer sheet closed WHEN a late Pronto arrives THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPayerDone)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the payer sheet open WHEN dismissing it THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(SplitBillUiEvent.OnPayerClicked)
        trackedEvents.clear()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPayerDismissed)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the bill WHEN typing the amount THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        typeDigits("31200")

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the bill WHEN typing the description THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        describe("Mercado")

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the bill WHEN opening Quando THEN sends the date clicked`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnSpentAtOpened)

        // Then
        assertEquals(listOf("split_bill_date_clicked" to emptyMap<String, Any>()), trackedEvents)
    }

    @Test
    fun `GIVEN Quando open WHEN turning its picker to another day and time THEN sends nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(SplitBillUiEvent.OnSpentAtOpened)
            trackedEvents.clear()

            // When
            viewModel.pickSpentAt(nowMillis - 1.hours.inWholeMilliseconds)
            viewModel.pickSpentAt(nowMillis - 2.hours.inWholeMilliseconds)

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN the bill WHEN opening the time THEN sends the time clicked`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnSpentTimeOpened)

        // Then
        assertEquals(listOf("split_bill_time_clicked" to emptyMap<String, Any>()), trackedEvents)
    }

    @Test
    fun `GIVEN the bill WHEN tapping Divisao THEN sends the split clicked`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)

        // Then
        assertEquals(listOf("split_bill_split_clicked" to emptyMap<String, Any>()), trackedEvents)
    }

    @Test
    fun `GIVEN Dividir on Igual WHEN picking Valores THEN sends the mode selected with Valores`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            trackedEvents.clear()

            // When
            switchTo(SplitMode.AMOUNT)

            // Then
            assertEquals(
                listOf("split_bill_split_mode_selected" to mapOf<String, Any>("mode" to SplitMode.AMOUNT)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN Dividir on Igual WHEN picking Igual again THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        trackedEvents.clear()

        // When
        switchTo(SplitMode.EQUAL)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN Dividir closed WHEN a mode arrives THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        switchTo(SplitMode.SHARES)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN everyone in Dividir WHEN unchecking a person THEN sends the person toggled as left out`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            trackedEvents.clear()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(BRUNO))

            // Then
            assertEquals(
                listOf("split_bill_person_toggled" to mapOf<String, Any>("is_included" to false)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN a person unchecked in Dividir WHEN checking them again THEN sends the person toggled as included`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(BRUNO))
            trackedEvents.clear()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(BRUNO))

            // Then
            assertEquals(
                listOf("split_bill_person_toggled" to mapOf<String, Any>("is_included" to true)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN Dividir closed WHEN a person toggle arrives THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(BRUNO))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN everyone in Dividir WHEN tapping Desmarcar todos THEN sends everyone toggled as left out`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            trackedEvents.clear()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnEveryoneToggled)

            // Then
            assertEquals(
                listOf("split_bill_everyone_toggled" to mapOf<String, Any>("is_included" to false)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN someone out of Dividir WHEN tapping Marcar todos THEN sends everyone toggled as included`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(BRUNO))
            trackedEvents.clear()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnEveryoneToggled)

            // Then
            assertEquals(
                listOf("split_bill_everyone_toggled" to mapOf<String, Any>("is_included" to true)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN Dividir closed WHEN Marcar todos arrives THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnEveryoneToggled)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN Partes WHEN adding a part THEN sends the parts changed up`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.SHARES)
        trackedEvents.clear()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPartsIncreased(ANA))

        // Then
        assertEquals(
            listOf("split_bill_parts_changed" to mapOf<String, Any>("direction" to "up")),
            trackedEvents,
        )
    }

    @Test
    fun `GIVEN Partes WHEN taking a part THEN sends the parts changed down`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.SHARES)
        trackedEvents.clear()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPartsDecreased(ANA))

        // Then
        assertEquals(
            listOf("split_bill_parts_changed" to mapOf<String, Any>("direction" to "down")),
            trackedEvents,
        )
    }

    @Test
    fun `GIVEN Valores WHEN typing what someone pays THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.AMOUNT)
        trackedEvents.clear()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(ANA, "40,00"))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN someone unchecked in Dividir WHEN tapping Pronto THEN sends the split confirmed by Igual`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
            viewModel.onEvent(SplitBillUiEvent.OnPersonToggled(BRUNO))
            trackedEvents.clear()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSplitDone)

            // Then
            assertEquals(
                listOf(
                    "split_bill_split_confirmed" to mapOf<String, Any>(
                        "mode" to SplitMode.EQUAL,
                        "is_split_as_default" to false,
                    ),
                ),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN everyone unchecked in Dividir WHEN tapping Pronto THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        viewModel.onEvent(SplitBillUiEvent.OnEveryoneToggled)
        trackedEvents.clear()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnSplitDone)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN Dividir closed WHEN a late Pronto arrives THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")

        // When
        viewModel.onEvent(SplitBillUiEvent.OnSplitDone)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN Dividir open WHEN dismissing it THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        trackedEvents.clear()

        // When
        viewModel.onEvent(SplitBillUiEvent.OnSplitDismissed)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN Room not read yet WHEN tapping the category THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(isRoomRead = false)

        // When
        viewModel.onEvent(SplitBillUiEvent.OnCategoryClicked)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the bill WHEN tapping close THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")

        // When
        viewModel.onEvent(SplitBillUiEvent.OnCloseClicked)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN a bill filled in WHEN tapping Salvar THEN sends the tap then the new bill saved`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("312,00")
            describe("Mercado")

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // Then
            assertEquals(
                listOf(
                    "split_bill_save_clicked" to emptyMap(),
                    "bill_saved" to mapOf<String, Any>(
                        "is_new" to true,
                        "split_mode" to SplitMode.EQUAL,
                        "payers" to 1,
                        "is_from_receipt" to false,
                        "is_category_picked" to false,
                        "is_split_as_default" to false,
                    ),
                ),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN another payer and a Valores split WHEN tapping Salvar THEN the bill saved says Valores`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("100")
            describe("Mercado")
            pickPayer(ANA)
            confirmAmounts(values = arrayOf(ANA to "60,00", PIERRE to "40,00", BRUNO to "", CARLA to ""))
            trackedEvents.clear()

            // When
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // Then
            assertEquals(
                "bill_saved" to mapOf<String, Any>(
                    "is_new" to true,
                    "split_mode" to SplitMode.AMOUNT,
                    "payers" to 1,
                    "is_from_receipt" to false,
                    "is_category_picked" to false,
                    "is_split_as_default" to false,
                ),
                trackedEvents.last(),
            )
        }

    @Test
    fun `GIVEN no description WHEN tapping Salvar THEN sends only the tap`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        typeAmount("100")

        // When
        viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

        // Then
        assertEquals(listOf("split_bill_save_clicked" to emptyMap<String, Any>()), trackedEvents)
    }

    @Test
    fun `GIVEN the device fails to save WHEN tapping Salvar THEN sends only the tap`() = runTest(testDispatcher) {
        // Given
        prepareScenario(createError = IllegalStateException("disk full"))
        typeAmount("100")
        describe("Mercado")

        // When
        viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

        // Then
        assertEquals(listOf("split_bill_save_clicked" to emptyMap<String, Any>()), trackedEvents)
    }

    @Test
    fun `GIVEN a second tap on Salvar while saving WHEN the save finishes THEN sends both taps and one bill saved`() =
        runTest(testDispatcher) {
            // Given
            val gate = CompletableDeferred<Unit>()
            prepareScenario(createGate = gate)
            typeAmount("100")
            describe("Mercado")
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // When
            gate.complete(Unit)

            // Then
            assertEquals(
                listOf("split_bill_save_clicked", "split_bill_save_clicked", "bill_saved"),
                trackedEvents.map { it.first },
            )
        }

    @Test
    fun `GIVEN a bill saved WHEN reading what was sent THEN no param holds its description amount nor ids`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            typeAmount("312,00")
            describe("Mercado")
            pickPayer(ANA)
            viewModel.onEvent(SplitBillUiEvent.OnSaveClicked)

            // When
            val values = trackedEvents.flatMap { it.second.values }

            // Then
            val forbidden = listOf<Any>("Mercado", 31_200L, "312,00", GROUP_ID, ANA, PIERRE, nowMillis)
            assertTrue(values.none { it in forbidden }, "sent $values")
        }

    // Why: the field emptied, then the amount put in whole, as pasting it does.
    private fun typeAmount(text: String) {
        viewModel.onEvent(SplitBillUiEvent.OnAmountChanged(""))
        viewModel.onEvent(SplitBillUiEvent.OnAmountChanged(text))
    }

    // Why: the field emptied, then each digit typed after what it shows, as the keyboard does.
    private fun typeDigits(digits: String) {
        viewModel.onEvent(SplitBillUiEvent.OnAmountChanged(""))
        digits.forEach { digit ->
            viewModel.onEvent(SplitBillUiEvent.OnAmountChanged(viewModel.uiState.value.amountText + digit))
        }
    }

    private fun describe(text: String) {
        viewModel.onEvent(SplitBillUiEvent.OnDescriptionChanged(text))
    }

    private fun pickPayer(memberId: String) {
        viewModel.onEvent(SplitBillUiEvent.OnPayerClicked)
        viewModel.onEvent(SplitBillUiEvent.OnPayerPicked(memberId))
        viewModel.onEvent(SplitBillUiEvent.OnPayerDone)
    }

    private fun switchTo(mode: SplitMode) {
        viewModel.onEvent(SplitBillUiEvent.OnSplitModeClicked(mode))
    }

    // Why: opens Dividir, switches to Valores, types each part and taps Pronto.
    private fun confirmAmounts(vararg values: Pair<String, String>) {
        viewModel.onEvent(SplitBillUiEvent.OnSplitClicked)
        switchTo(SplitMode.AMOUNT)
        values.forEach { (memberId, text) ->
            viewModel.onEvent(SplitBillUiEvent.OnPersonValueChanged(memberId, text))
        }
        viewModel.onEvent(SplitBillUiEvent.OnSplitDone)
        assertNull(viewModel.uiState.value.splitEditor, "the Valores split should add up")
    }

    private fun editor(): SplitEditor = assertNotNull(viewModel.uiState.value.splitEditor)

    private fun SplitEditor.row(memberId: String): SplitRow = rows.first { it.person.id == memberId }

    private fun SplitEditor.shareByMember(): Map<String, Long?> = rows.associate { it.person.id to it.shareMinor }

    private fun SplitEditor.valueByMember(): Map<String, String> = rows.associate { it.person.id to it.valueText }

    private val route = Route.SplitBill(
        groupId = GROUP_ID,
        expenseId = null,
        picksGroupFirst = false,
        scansReceipt = false,
        duplicatesExpenseId = null,
    )

    private val nowMillis = Instant.parse("2026-10-30T15:00:00Z").toEpochMilliseconds()

    // Why: São Paulo, with no daylight saving since 2019, as a fixed offset: the JS target has no time-zone database.
    private val saoPaulo = UtcOffset(hours = -3).asTimeZone()

    // Why: 22:00 of the 29th in São Paulo, while UTC is already on the 30th.
    private val lateEveningInSaoPaulo = Instant.parse("2026-10-30T01:00:00Z").toEpochMilliseconds()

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
        name = "Viagem Floripa",
        type = GroupType.TRIP,
        color = AvatarColor.GREEN,
        shape = GroupShape.SQUARE,
        photo = null,
        currency = GroupCurrency.BRL,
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

    private fun TestScope.prepareScenario(
        storedGroup: Group = trip,
        isRoomRead: Boolean = true,
        online: Boolean = true,
        now: Long = nowMillis,
        timeZone: TimeZone = TimeZone.UTC,
        decimalSeparator: Char = ',',
        createError: Throwable? = null,
        createGate: CompletableDeferred<Unit>? = null,
        openedOver: List<Route> = listOf(
            Route.GroupDetail(
                groupId = GROUP_ID,
                joinedAs = null,
                tab = GroupTab.EXPENSES,
                isOverBill = false,
            ),
        ),
    ) {
        clockMillis = now
        groups = FakeGroupRepository(initialGroups = listOf(storedGroup))
        expenses = FakeExpenseRepository().also {
            it.createError = createError
            it.createGate = createGate
        }
        isOnline = MutableStateFlow(online)
        navigator = BackStackNavigator(startRoute = Route.Groups).also {
            openedOver.forEach(it::navigate)
            it.navigate(route)
        }
        val roomNeverAnswers = MutableSharedFlow<Group?>()
        val deletedBills = InMemoryDeletedBillRepository()
        viewModel = SplitBillViewModel(
            noteReviewMoment = notedMoments::add,
            paidWithUseCases = paidWithUseCasesOf(),
            trackEvent = { name, params -> trackedEvents += name to params },
            route = route,
            navigator = navigator,
            createExpense = CreateExpenseUseCase(expenses) { now },
            updateExpense = UpdateExpenseUseCase(expenses) { now },
            deleteExpense = DeleteExpenseUseCase(expenses, deletedBills) { now },
            noticeBillGone = NoticeBillGoneUseCase(deletedBills),
            currentTimeMillis = { clockMillis },
            currentTimeZone = { timeZone },
            decimalSeparator = { decimalSeparator },
            observeGroup = if (isRoomRead) ObserveGroupUseCase(groups) else ObserveGroup { roomNeverAnswers },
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
            connectivityObserver = NetworkConnectivityObserver { isOnline },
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
