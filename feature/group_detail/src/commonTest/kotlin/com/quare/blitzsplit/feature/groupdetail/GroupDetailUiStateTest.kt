package com.quare.blitzsplit.feature.groupdetail

import com.quare.blitzsplit.core.expenses.domain.model.CategoryTree
import com.quare.blitzsplit.core.expenses.domain.model.DebtKind
import com.quare.blitzsplit.core.expenses.domain.model.DebtRow
import com.quare.blitzsplit.core.expenses.domain.model.DebtSimplificationSummary
import com.quare.blitzsplit.core.expenses.domain.model.GroupExitState
import com.quare.blitzsplit.core.expenses.domain.model.GroupFace
import com.quare.blitzsplit.core.expenses.domain.model.RelativeDay
import com.quare.blitzsplit.core.expenses.domain.model.SettlementMethod
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupTab
import com.quare.blitzsplit.core.model.HomeTab
import com.quare.blitzsplit.feature.groupdetail.presentation.model.ExpenseDay
import com.quare.blitzsplit.feature.groupdetail.presentation.model.ExpenseRow
import com.quare.blitzsplit.feature.groupdetail.presentation.model.ExpenseRowPayer
import com.quare.blitzsplit.feature.groupdetail.presentation.model.GroupDetailUiState
import com.quare.blitzsplit.feature.groupdetail.presentation.model.GroupHeader
import com.quare.blitzsplit.feature.groupdetail.presentation.model.PaymentRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GroupDetailUiStateTest {
    @Test
    fun `GIVEN six members and four faces WHEN reading the extra count THEN it is two`() {
        // Given
        val state = state(
            memberCount = 6,
            faceCount = 4,
        )

        // When
        val extra = state.header.extraMemberCount

        // Then
        assertEquals(2, extra)
    }

    @Test
    fun `GIVEN as many members as faces WHEN reading the extra count THEN it is zero`() {
        // Given
        val state = state(
            memberCount = 3,
            faceCount = 3,
        )

        // When
        val extra = state.header.extraMemberCount

        // Then
        assertEquals(0, extra)
    }

    @Test
    fun `GIVEN fewer members than faces WHEN reading the extra count THEN it is never negative`() {
        // Given
        val state = state(
            memberCount = 0,
            faceCount = 2,
        )

        // When
        val extra = state.header.extraMemberCount

        // Then
        assertEquals(0, extra)
    }

    @Test
    fun `GIVEN Room not read yet WHEN reading the empty state and split button THEN neither shows`() {
        // Given
        val state = state(
            isLoaded = false,
            hasBills = false,
        )

        // When
        val showsEmptyOrButton = state.isEmpty || state.showsSplitBillButton

        // Then
        assertFalse(showsEmptyOrButton)
    }

    @Test
    fun `GIVEN loaded without bills WHEN reading the empty state and split button THEN only the empty state shows`() {
        // Given
        val state = state(
            isLoaded = true,
            hasBills = false,
        )

        // When
        val isEmpty = state.isEmpty

        // Then
        assertTrue(isEmpty)
        assertFalse(state.showsSplitBillButton)
    }

    @Test
    fun `GIVEN loaded with bills WHEN reading the empty state and split button THEN only the split button shows`() {
        // Given
        val state = state(
            isLoaded = true,
            hasBills = true,
        )

        // When
        val showsSplitBillButton = state.showsSplitBillButton

        // Then
        assertTrue(showsSplitBillButton)
        assertFalse(state.isEmpty)
    }

    @Test
    fun `GIVEN just joined with an unprotected account WHEN checking the protect access invite THEN it shows`() {
        // Given
        val state = state(
            joinedAs = "Bruno",
            isAccountUnprotected = true,
        )

        // When
        val shows = state.showsProtectAccess

        // Then
        assertTrue(shows)
    }

    @Test
    fun `GIVEN just joined with a protected account WHEN checking the protect access invite THEN it hides`() {
        // Given
        val state = state(
            joinedAs = "Bruno",
            isAccountUnprotected = false,
        )

        // When
        val shows = state.showsProtectAccess

        // Then
        assertFalse(shows)
    }

    @Test
    fun `GIVEN not opened from a join with an unprotected account WHEN checking the invite THEN it hides`() {
        // Given
        val state = state(
            joinedAs = null,
            isAccountUnprotected = true,
        )

        // When
        val shows = state.showsProtectAccess

        // Then
        assertFalse(shows)
    }

    @Test
    fun `GIVEN Membros picked WHEN reading the split button THEN it shows as on the other tabs`() {
        // Given
        val state = state().copy(tab = GroupTab.MEMBERS)

        // When
        val showsSplitBillButton = state.showsSplitBillButton

        // Then
        assertTrue(showsSplitBillButton)
    }

    @Test
    fun `GIVEN Membros picked in a group without bills WHEN reading the split button THEN it still shows`() {
        // Given
        val state = state(hasBills = false).copy(tab = GroupTab.MEMBERS)

        // When
        val showsSplitBillButton = state.showsSplitBillButton

        // Then
        assertTrue(showsSplitBillButton)
    }

    @Test
    fun `GIVEN Membros picked before Room is read WHEN reading the split button THEN it does not show`() {
        // Given
        val state = state(isLoaded = false).copy(tab = GroupTab.MEMBERS)

        // When
        val showsSplitBillButton = state.showsSplitBillButton

        // Then
        assertFalse(showsSplitBillButton)
    }

    @Test
    fun `GIVEN Room not read yet WHEN reading the Saldos empty state THEN it does not show`() {
        // Given
        val state = balancesState(isLoaded = false)

        // When
        val isEmpty = state.isBalancesEmpty

        // Then
        assertFalse(isEmpty)
    }

    @Test
    fun `GIVEN loaded before the first bill WHEN reading the Saldos empty state THEN it shows`() {
        // Given
        val state = balancesState()

        // When
        val isEmpty = state.isBalancesEmpty

        // Then
        assertTrue(isEmpty)
    }

    @Test
    fun `GIVEN bills that everyone settled WHEN reading the Saldos empty state THEN it does not show`() {
        // Given
        val state = balancesState(hasBills = true)

        // When
        val isEmpty = state.isBalancesEmpty

        // Then
        assertFalse(isEmpty)
    }

    @Test
    fun `GIVEN a debt with this device user and no bill WHEN reading the Saldos empty state THEN it does not show`() {
        // Given
        val state = balancesState(myDebts = listOf(debt(DebtKind.OWES_YOU)))

        // When
        val isEmpty = state.isBalancesEmpty

        // Then
        assertFalse(isEmpty)
    }

    @Test
    fun `GIVEN a debt between others and no bill WHEN reading the Saldos empty state THEN it does not show`() {
        // Given
        val state = balancesState(otherDebts = listOf(debt(DebtKind.BETWEEN_OTHERS)))

        // When
        val isEmpty = state.isBalancesEmpty

        // Then
        assertFalse(isEmpty)
    }

    @Test
    fun `GIVEN no debt WHEN reading the debt note THEN it does not show`() {
        // Given
        val state = balancesState(hasBills = true)

        // When
        val showsDebtNote = state.showsDebtNote

        // Then
        assertFalse(showsDebtNote)
    }

    @Test
    fun `GIVEN a debt with this device user WHEN reading the debt note THEN it shows`() {
        // Given
        val state = balancesState(
            hasBills = true,
            myDebts = listOf(debt(DebtKind.YOU_OWE)),
        )

        // When
        val showsDebtNote = state.showsDebtNote

        // Then
        assertTrue(showsDebtNote)
    }

    @Test
    fun `GIVEN only debts between others WHEN reading the debt note THEN it shows`() {
        // Given
        val state = balancesState(
            hasBills = true,
            otherDebts = listOf(debt(DebtKind.BETWEEN_OTHERS)),
        )

        // When
        val showsDebtNote = state.showsDebtNote

        // Then
        assertTrue(showsDebtNote)
    }

    @Test
    fun `GIVEN Room not read yet WHEN reading the Saldos split button THEN it does not show`() {
        // Given
        val state = balancesState(isLoaded = false)

        // When
        val showsSplitBillButton = state.showsSplitBillButton

        // Then
        assertFalse(showsSplitBillButton)
    }

    @Test
    fun `GIVEN loaded before the first bill WHEN reading the Saldos split button THEN it shows`() {
        // Given
        val state = balancesState()

        // When
        val showsSplitBillButton = state.showsSplitBillButton

        // Then
        assertTrue(showsSplitBillButton)
    }

    @Test
    fun `GIVEN the switch on and a pair between others WHEN reading the simplification card THEN it shows`() {
        // Given
        val state = balancesState(
            otherDebts = listOf(debt(DebtKind.BETWEEN_OTHERS)),
            simplification = simplified,
        )

        // When
        val showsCard = state.showsSimplificationCard

        // Then
        assertTrue(showsCard)
    }

    @Test
    fun `GIVEN the switch on and a pair with me WHEN reading the simplification card THEN it shows`() {
        // Given
        val state = balancesState(
            myDebts = listOf(debt(DebtKind.OWES_YOU)),
            simplification = simplified,
        )

        // When
        val showsCard = state.showsSimplificationCard

        // Then
        assertTrue(showsCard)
    }

    @Test
    fun `GIVEN the switch on and no pair left WHEN reading the simplification card THEN it hides`() {
        // Given
        val state = balancesState(
            hasBills = true,
            simplification = DebtSimplificationSummary(
                paymentCount = 0,
                unsimplifiedPaymentCount = 2,
            ),
        )

        // When
        val showsCard = state.showsSimplificationCard

        // Then
        assertFalse(showsCard)
    }

    @Test
    fun `GIVEN the switch off and pairs WHEN reading the simplification card THEN it hides`() {
        // Given
        val state = balancesState(
            myDebts = listOf(debt(DebtKind.YOU_OWE)),
            otherDebts = listOf(debt(DebtKind.BETWEEN_OTHERS)),
        )

        // When
        val showsCard = state.showsSimplificationCard

        // Then
        assertFalse(showsCard)
    }

    @Test
    fun `GIVEN no day on Despesas WHEN reading See all THEN it hides`() {
        // Given
        val state = state(hasBills = false)

        // When
        val showsSeeAll = state.showsSeeAllBills

        // Then
        assertFalse(showsSeeAll)
    }

    @Test
    fun `GIVEN a bill on Despesas WHEN reading See all THEN it shows`() {
        // Given
        val state = state(hasBills = true)

        // When
        val showsSeeAll = state.showsSeeAllBills

        // Then
        assertTrue(showsSeeAll)
    }

    @Test
    fun `GIVEN only bills this person has no part in WHEN reading See all THEN it hides`() {
        // Given
        val notMine = day.copy(
            entries = day.entries.map { (it as ExpenseRow).copy(myBalanceMinor = null) },
        )
        val state = state(hasBills = true).copy(days = listOf(notMine))

        // When
        val showsSeeAll = state.showsSeeAllBills

        // Then
        assertFalse(showsSeeAll)
    }

    @Test
    fun `GIVEN days holding only payments WHEN reading See all THEN it hides`() {
        // Given
        val state = state().copy(days = listOf(paymentDay, paymentDay.copy(dayStartMillis = -86_400_000L)))

        // When
        val showsSeeAll = state.showsSeeAllBills

        // Then
        assertFalse(showsSeeAll)
    }

    @Test
    fun `GIVEN a first day of payments and a bill on an older day WHEN reading See all THEN it shows`() {
        // Given
        val olderBillDay = day.copy(
            dayStartMillis = -86_400_000L,
            relativeDay = RelativeDay.YESTERDAY,
        )
        val state = state().copy(days = listOf(paymentDay, olderBillDay))

        // When
        val showsSeeAll = state.showsSeeAllBills

        // Then
        assertTrue(showsSeeAll)
    }

    @Test
    fun `GIVEN a day mixing a payment and a bill WHEN reading See all THEN it shows`() {
        // Given
        val state = state().copy(
            days = listOf(day.copy(entries = paymentDay.entries + day.entries)),
        )

        // When
        val showsSeeAll = state.showsSeeAllBills

        // Then
        assertTrue(showsSeeAll)
    }

    private val simplified = DebtSimplificationSummary(
        paymentCount = 1,
        unsimplifiedPaymentCount = 2,
    )

    private fun debt(kind: DebtKind): DebtRow = DebtRow(
        fromMemberId = "member-1",
        toMemberId = "member-2",
        fromName = "Ana",
        fromFace = null,
        toName = "Pierre",
        toFace = null,
        amountMinor = 5_000,
        currency = GroupCurrency.USD,
        kind = kind,
        isSimplified = false,
    )

    private fun balancesState(
        isLoaded: Boolean = true,
        hasBills: Boolean = false,
        myDebts: List<DebtRow> = emptyList(),
        otherDebts: List<DebtRow> = emptyList(),
        simplification: DebtSimplificationSummary? = null,
    ): GroupDetailUiState = state(
        isLoaded = isLoaded,
        hasBills = hasBills,
    ).copy(
        tab = GroupTab.BALANCES,
        myDebts = myDebts,
        otherDebts = otherDebts,
        simplification = simplification,
    )

    private fun state(
        memberCount: Int = 4,
        faceCount: Int = 4,
        isLoaded: Boolean = true,
        hasBills: Boolean = true,
        joinedAs: String? = null,
        isAccountUnprotected: Boolean = false,
    ): GroupDetailUiState = GroupDetailUiState(
        header = GroupHeader(
            groupName = "Viagem de Floripa",
            groupInitials = "VF",
            groupColor = AvatarColor.LILAC,
            groupPhotoUrl = null,
            currency = GroupCurrency.BRL,
            currencies = listOf(GroupCurrency.USD),
            faces = List(faceCount) {
                GroupFace(
                    initials = "A",
                    color = AvatarColor.PEACH,
                    photoUrl = null,
                )
            },
            memberCount = memberCount,
            notJoinedCount = 0,
            myBalance = null,
            isEveryoneSettled = false,
            isPinned = false,
        ),
        tab = GroupTab.EXPENSES,
        days = if (hasBills) listOf(day) else emptyList(),
        paymentToView = null,
        paymentToDelete = null,
        billToDelete = null,
        isDeletingBill = false,
        myDebts = emptyList(),
        otherDebts = emptyList(),
        hasBills = hasBills,
        recordedPayment = null,
        showsBillDeletedNotice = false,
        exit = GroupExitState.idle,
        isLoaded = isLoaded,
        awaitsFullSync = false,
        isWaitingForInternet = false,
        teach = null,
        homeTab = HomeTab.GROUPS,
        joinedAs = joinedAs,
        isAccountUnprotected = isAccountUnprotected,
        simplification = null,
        simplifyConflict = null,
        showsExportFormats = false,
        reminderBanner = null,
        reminder = null,
    )

    private val day = ExpenseDay(
        dayStartMillis = 0L,
        relativeDay = RelativeDay.TODAY,
        entries = listOf(
            ExpenseRow(
                id = "dinner",
                description = "Jantar",
                spentAt = 0L,
                payers = listOf(
                    ExpenseRowPayer(
                        name = "Ana",
                        isMe = false,
                    ),
                ),
                totalMinor = 12_000,
                currency = GroupCurrency.USD,
                myBalanceMinor = -6_000,
                category = CategoryTree.appOnly.other,
                isPending = false,
            ),
        ),
    )

    private val paymentDay = ExpenseDay(
        dayStartMillis = 0L,
        relativeDay = RelativeDay.TODAY,
        entries = listOf(
            PaymentRow(
                id = "pay-1",
                paidAt = 0L,
                paidDay = RelativeDay.TODAY,
                fromName = "Ana",
                fromIsMe = false,
                toName = "Pierre",
                toIsMe = true,
                amountMinor = 5_000,
                currency = GroupCurrency.USD,
                method = SettlementMethod.PIX,
                isPending = false,
            ),
        ),
    )
}
