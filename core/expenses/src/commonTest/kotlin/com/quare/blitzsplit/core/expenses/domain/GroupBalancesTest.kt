package com.quare.blitzsplit.core.expenses.domain

import com.quare.blitzsplit.core.expenses.domain.model.Debt
import com.quare.blitzsplit.core.expenses.domain.model.Expense
import com.quare.blitzsplit.core.expenses.domain.model.ExpensePayer
import com.quare.blitzsplit.core.expenses.domain.model.ExpenseShare
import com.quare.blitzsplit.core.expenses.domain.model.GroupBalances
import com.quare.blitzsplit.core.expenses.domain.model.MemberBalance
import com.quare.blitzsplit.core.expenses.domain.model.Settlement
import com.quare.blitzsplit.core.expenses.domain.model.SettlementMethod
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.model.GroupCurrency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GroupBalancesTest {
    @Test
    fun `GIVEN no bills WHEN computing the balances THEN nobody owes and the group is not settled yet`() {
        // Given
        val expenses = emptyList<Expense>()

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = expenses,
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // Then
        assertTrue(balances.debts.isEmpty())
        assertFalse(balances.hasBills)
        assertFalse(balances.isEveryoneSettled)
    }

    @Test
    fun `GIVEN one bill paid by one member WHEN computing the balances THEN everyone else owes the payer their part`() {
        // Given
        val expenses = listOf(
            bill(
                id = "dinner",
                payers = listOf(paid(PIERRE, 1_000L)),
                shares = listOf(
                    share(PIERRE, 334L),
                    share(ANA, 333L),
                    share(BIA, 333L),
                ),
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = expenses,
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = PIERRE,
                    amountMinor = 333L,
                ),
                Debt(
                    fromMemberId = BIA,
                    toMemberId = PIERRE,
                    amountMinor = 333L,
                ),
            ),
            balances.debts,
        )
        assertTrue(balances.hasBills)
        assertFalse(balances.isEveryoneSettled)
    }

    @Test
    fun `GIVEN a bill with two payers WHEN computing THEN who paid less owes who paid more in the bill order`() {
        // Given
        val expenses = listOf(
            bill(
                id = "trip",
                payers = listOf(
                    paid(PIERRE, 700L),
                    paid(ANA, 300L),
                ),
                shares = listOf(
                    share(PIERRE, 250L),
                    share(ANA, 250L),
                    share(BIA, 250L),
                    share(CARLA, 250L),
                ),
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = expenses,
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = BIA,
                    toMemberId = PIERRE,
                    amountMinor = 250L,
                ),
                Debt(
                    fromMemberId = CARLA,
                    toMemberId = PIERRE,
                    amountMinor = 200L,
                ),
                Debt(
                    fromMemberId = CARLA,
                    toMemberId = ANA,
                    amountMinor = 50L,
                ),
            ),
            balances.debts,
        )
    }

    @Test
    fun `GIVEN two payers and a cents remainder WHEN computing THEN the debts add up to the cent`() {
        // Given
        val expenses = listOf(
            bill(
                id = "trip",
                payers = listOf(
                    paid(PIERRE, 600L),
                    paid(ANA, 401L),
                ),
                shares = listOf(
                    share(PIERRE, 334L),
                    share(ANA, 334L),
                    share(BIA, 333L),
                ),
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = expenses,
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // Then
        assertEquals(266L, balances.balanceOf(PIERRE).receivesMinor)
        assertEquals(67L, balances.balanceOf(ANA).receivesMinor)
        assertEquals(333L, balances.balanceOf(BIA).owesMinor)
        assertEquals(333L, balances.debts.sumOf { it.amountMinor })
    }

    @Test
    fun `GIVEN two members owing each other WHEN computing the balances THEN only the difference shows`() {
        // Given
        val expenses = listOf(
            bill(
                id = "dinner",
                payers = listOf(paid(PIERRE, 100L)),
                shares = listOf(share(ANA, 100L)),
            ),
            bill(
                id = "taxi",
                payers = listOf(paid(ANA, 30L)),
                shares = listOf(share(PIERRE, 30L)),
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = expenses,
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = PIERRE,
                    amountMinor = 70L,
                ),
            ),
            balances.debts,
        )
    }

    @Test
    fun `GIVEN two members owing each other the same WHEN computing THEN the pair disappears`() {
        // Given
        val expenses = listOf(
            bill(
                id = "dinner",
                payers = listOf(paid(PIERRE, 100L)),
                shares = listOf(share(ANA, 100L)),
            ),
            bill(
                id = "taxi",
                payers = listOf(paid(ANA, 100L)),
                shares = listOf(share(PIERRE, 100L)),
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = expenses,
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // Then
        assertTrue(balances.debts.isEmpty())
        assertTrue(balances.isEveryoneSettled)
    }

    @Test
    fun `GIVEN Ana owes Bia and Bia owes Carla WHEN computing the balances THEN both debts stay without simplifying`() {
        // Given
        val expenses = listOf(
            bill(
                id = "dinner",
                payers = listOf(paid(BIA, 100L)),
                shares = listOf(share(ANA, 100L)),
            ),
            bill(
                id = "taxi",
                payers = listOf(paid(CARLA, 100L)),
                shares = listOf(share(BIA, 100L)),
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = expenses,
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = BIA,
                    amountMinor = 100L,
                ),
                Debt(
                    fromMemberId = BIA,
                    toMemberId = CARLA,
                    amountMinor = 100L,
                ),
            ),
            balances.debts,
        )
    }

    @Test
    fun `GIVEN debts of different amounts WHEN computing THEN the largest come first and ties follow the ids`() {
        // Given
        val expenses = listOf(
            bill(
                id = "small",
                payers = listOf(paid(PIERRE, 50L)),
                shares = listOf(share(CARLA, 50L)),
            ),
            bill(
                id = "large",
                payers = listOf(paid(PIERRE, 300L)),
                shares = listOf(share(BIA, 300L)),
            ),
            bill(
                id = "tie-b",
                payers = listOf(paid(CARLA, 100L)),
                shares = listOf(share(BIA, 100L)),
            ),
            bill(
                id = "tie-a",
                payers = listOf(paid(PIERRE, 100L)),
                shares = listOf(share(ANA, 100L)),
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = expenses,
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = BIA,
                    toMemberId = PIERRE,
                    amountMinor = 300L,
                ),
                Debt(
                    fromMemberId = ANA,
                    toMemberId = PIERRE,
                    amountMinor = 100L,
                ),
                Debt(
                    fromMemberId = BIA,
                    toMemberId = CARLA,
                    amountMinor = 100L,
                ),
                Debt(
                    fromMemberId = CARLA,
                    toMemberId = PIERRE,
                    amountMinor = 50L,
                ),
            ),
            balances.debts,
        )
    }

    @Test
    fun `GIVEN Ana owes Pierre WHEN she records a partial payment THEN she owes only the rest`() {
        // Given
        val expenses = listOf(anaOwesPierre100)
        val settlements = listOf(
            payment(
                from = ANA,
                to = PIERRE,
                amountMinor = 40L,
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = expenses,
            settlements = settlements,
            currency = GroupCurrency.BRL,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = PIERRE,
                    amountMinor = 60L,
                ),
            ),
            balances.debts,
        )
    }

    @Test
    fun `GIVEN Ana owes Pierre WHEN she pays all of it THEN everyone is settled`() {
        // Given
        val expenses = listOf(anaOwesPierre100)
        val settlements = listOf(
            payment(
                from = ANA,
                to = PIERRE,
                amountMinor = 100L,
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = expenses,
            settlements = settlements,
            currency = GroupCurrency.BRL,
        )

        // Then
        assertTrue(balances.debts.isEmpty())
        assertTrue(balances.isEveryoneSettled)
    }

    @Test
    fun `GIVEN Ana owes Pierre WHEN she pays more than she owes THEN Pierre owes her the difference`() {
        // Given
        val expenses = listOf(anaOwesPierre100)
        val settlements = listOf(
            payment(
                from = ANA,
                to = PIERRE,
                amountMinor = 150L,
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = expenses,
            settlements = settlements,
            currency = GroupCurrency.BRL,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = PIERRE,
                    toMemberId = ANA,
                    amountMinor = 50L,
                ),
            ),
            balances.debts,
        )
    }

    @Test
    fun `GIVEN Ana owes Pierre WHEN she records two payments THEN both count`() {
        // Given
        val expenses = listOf(anaOwesPierre100)
        val settlements = listOf(
            payment(
                from = ANA,
                to = PIERRE,
                amountMinor = 30L,
            ),
            payment(
                from = ANA,
                to = PIERRE,
                amountMinor = 20L,
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = expenses,
            settlements = settlements,
            currency = GroupCurrency.BRL,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = PIERRE,
                    amountMinor = 50L,
                ),
            ),
            balances.debts,
        )
    }

    @Test
    fun `GIVEN only payments and no bill WHEN computing the balances THEN the group has no bills and is not settled`() {
        // Given
        val settlements = listOf(
            payment(
                from = ANA,
                to = PIERRE,
                amountMinor = 40L,
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = emptyList(),
            currency = GroupCurrency.BRL,
            settlements = settlements,
        )

        // Then
        assertFalse(balances.hasBills)
        assertFalse(balances.isEveryoneSettled)
    }

    @Test
    fun `GIVEN a member owed by one and owing another WHEN reading their balance THEN sums both`() {
        // Given
        val balances = GroupBalances.createUnsimplified(
            expenses = listOf(anaOwesBia100, biaOwesCarla30),
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // When
        val balance = balances.balanceOf(BIA)

        // Then
        assertEquals(
            MemberBalance(
                receivesMinor = 100L,
                owesMinor = 30L,
            ),
            balance,
        )
    }

    @Test
    fun `GIVEN a member in no debt WHEN reading their balance THEN receives and owes nothing`() {
        // Given
        val balances = GroupBalances.createUnsimplified(
            expenses = listOf(anaOwesBia100),
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // When
        val balance = balances.balanceOf(PIERRE)

        // Then
        assertEquals(
            MemberBalance(
                receivesMinor = 0L,
                owesMinor = 0L,
            ),
            balance,
        )
    }

    @Test
    fun `GIVEN Ana owes Pierre in netted bills WHEN reading the debt from Ana to Pierre THEN gets the netted amount`() {
        // Given
        val pierreOwesAna30 = bill(
            id = "taxi",
            payers = listOf(paid(ANA, 30L)),
            shares = listOf(share(PIERRE, 30L)),
        )
        val balances = GroupBalances.createUnsimplified(
            expenses = listOf(anaOwesPierre100, pierreOwesAna30),
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // When
        val debt = balances.debtOf(
            fromMemberId = ANA,
            toMemberId = PIERRE,
        )

        // Then
        assertEquals(70L, debt)
    }

    @Test
    fun `GIVEN Ana owes Pierre WHEN reading the debt from Pierre to Ana THEN it is zero`() {
        // Given
        val balances = GroupBalances.createUnsimplified(
            expenses = listOf(anaOwesPierre100),
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // When
        val debt = balances.debtOf(
            fromMemberId = PIERRE,
            toMemberId = ANA,
        )

        // Then
        assertEquals(0L, debt)
    }

    @Test
    fun `GIVEN two members with no debt between them WHEN reading their debt THEN it is zero`() {
        // Given
        val balances = GroupBalances.createUnsimplified(
            expenses = listOf(anaOwesPierre100),
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // When
        val debt = balances.debtOf(
            fromMemberId = BIA,
            toMemberId = CARLA,
        )

        // Then
        assertEquals(0L, debt)
    }

    @Test
    fun `GIVEN a member who owes two others WHEN finding their largest creditor THEN gets whom they owe the most`() {
        // Given
        val anaOwesCarla300 = bill(
            id = "hotel",
            payers = listOf(paid(CARLA, 300L)),
            shares = listOf(share(ANA, 300L)),
        )
        val balances = GroupBalances.createUnsimplified(
            expenses = listOf(anaOwesPierre100, anaOwesCarla300),
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // When
        val creditor = balances.findLargestCreditorOrNull(ANA)

        // Then
        assertEquals(CARLA, creditor)
    }

    @Test
    fun `GIVEN a member who is only owed WHEN finding their largest creditor THEN there is none`() {
        // Given
        val balances = GroupBalances.createUnsimplified(
            expenses = listOf(anaOwesPierre100),
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // When
        val creditor = balances.findLargestCreditorOrNull(PIERRE)

        // Then
        assertNull(creditor)
    }

    @Test
    fun `GIVEN no bills nor payments WHEN reading the balance or null of a member THEN there is none`() {
        // Given
        val balances = GroupBalances.createUnsimplified(
            expenses = emptyList(),
            currency = GroupCurrency.BRL,
            settlements = emptyList(),
        )

        // When
        val balance = balances.balanceOrNull(ANA)

        // Then
        assertNull(balance)
    }

    @Test
    fun `GIVEN only a payment WHEN reading the balance or null of the payer THEN gets what the payment moved`() {
        // Given
        val balances = GroupBalances.createUnsimplified(
            expenses = emptyList(),
            currency = GroupCurrency.BRL,
            settlements = listOf(
                payment(
                    from = ANA,
                    to = PIERRE,
                    amountMinor = 40L,
                ),
            ),
        )

        // When
        val balance = balances.balanceOrNull(ANA)

        // Then
        assertEquals(
            MemberBalance(
                receivesMinor = 40L,
                owesMinor = 0L,
            ),
            balance,
        )
    }

    @Test
    fun `GIVEN bills WHEN reading the balance or null of no member THEN there is none`() {
        // Given
        val balances = GroupBalances.createUnsimplified(
            expenses = listOf(anaOwesPierre100),
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // When
        val balance = balances.balanceOrNull(null)

        // Then
        assertNull(balance)
    }

    @Test
    fun `GIVEN a bill with two payers and one paid by its debtor WHEN computing THEN the pair nets across both`() {
        // Given
        val taxi = bill(
            id = "taxi",
            payers = listOf(paid(BIA, 60L)),
            shares = listOf(
                share(PIERRE, 30L),
                share(BIA, 30L),
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = listOf(anaPaidHerPartBiaOwesPierre, taxi),
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = BIA,
                    toMemberId = PIERRE,
                    amountMinor = 70L,
                ),
            ),
            balances.debts,
        )
    }

    @Test
    fun `GIVEN a payer who paid exactly their part WHEN reading their balance THEN they are settled`() {
        // Given
        val balances = GroupBalances.createUnsimplified(
            expenses = listOf(anaPaidHerPartBiaOwesPierre),
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // When
        val balance = balances.balanceOf(ANA)

        // Then
        assertTrue(balance.isSettled)
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = BIA,
                    toMemberId = PIERRE,
                    amountMinor = 100L,
                ),
            ),
            balances.debts,
        )
    }

    @Test
    fun `GIVEN a payer of a bill is the largest debtor of another WHEN computing THEN their debts net across both`() {
        // Given
        val trip = bill(
            id = "trip",
            payers = listOf(
                paid(PIERRE, 300L),
                paid(ANA, 300L),
            ),
            shares = listOf(
                share(PIERRE, 200L),
                share(ANA, 200L),
                share(BIA, 200L),
            ),
        )
        val hotel = bill(
            id = "hotel",
            payers = listOf(paid(BIA, 900L)),
            shares = listOf(
                share(PIERRE, 100L),
                share(ANA, 500L),
                share(BIA, 300L),
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = listOf(trip, hotel),
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = BIA,
                    amountMinor = 400L,
                ),
            ),
            balances.debts,
        )
        assertTrue(balances.balanceOf(PIERRE).isSettled)
    }

    @Test
    fun `GIVEN a member owing two payers of a bill WHEN finding their largest creditor THEN gets the one owed most`() {
        // Given
        val balances = GroupBalances.createUnsimplified(
            expenses = listOf(biaOwesPierre60AndAna40),
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // When
        val creditor = balances.findLargestCreditorOrNull(BIA)

        // Then
        assertEquals(PIERRE, creditor)
    }

    @Test
    fun `GIVEN a member owing two payers of one bill WHEN she pays one of them in full THEN she owes only the other`() {
        // Given
        val settlements = listOf(
            payment(
                from = BIA,
                to = ANA,
                amountMinor = 40L,
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = listOf(biaOwesPierre60AndAna40),
            settlements = settlements,
            currency = GroupCurrency.BRL,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = BIA,
                    toMemberId = PIERRE,
                    amountMinor = 60L,
                ),
            ),
            balances.debts,
        )
        assertEquals(
            MemberBalance(
                receivesMinor = 0L,
                owesMinor = 60L,
            ),
            balances.balanceOf(BIA),
        )
    }

    @Test
    fun `GIVEN a member owing two payers of one bill WHEN she pays both in full THEN everyone is settled`() {
        // Given
        val settlements = listOf(
            payment(
                from = BIA,
                to = PIERRE,
                amountMinor = 60L,
            ),
            payment(
                from = BIA,
                to = ANA,
                amountMinor = 40L,
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = listOf(biaOwesPierre60AndAna40),
            settlements = settlements,
            currency = GroupCurrency.BRL,
        )

        // Then
        assertTrue(balances.debts.isEmpty())
        assertTrue(balances.isEveryoneSettled)
    }

    @Test
    fun `GIVEN two payers of one bill WHEN one records a payment to the other THEN the other owes it back`() {
        // Given
        val settlements = listOf(
            payment(
                from = PIERRE,
                to = ANA,
                amountMinor = 25L,
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = listOf(biaOwesPierre60AndAna40),
            settlements = settlements,
            currency = GroupCurrency.BRL,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = BIA,
                    toMemberId = PIERRE,
                    amountMinor = 60L,
                ),
                Debt(
                    fromMemberId = BIA,
                    toMemberId = ANA,
                    amountMinor = 40L,
                ),
                Debt(
                    fromMemberId = ANA,
                    toMemberId = PIERRE,
                    amountMinor = 25L,
                ),
            ),
            balances.debts,
        )
    }

    @Test
    fun `GIVEN 100 million paid by two and part of it paid back WHEN computing THEN the rest stays to the cent`() {
        // Given
        val expenses = listOf(
            bill(
                id = "house",
                payers = listOf(
                    paid(PIERRE, 5_000_000_000L),
                    paid(ANA, 5_000_000_000L),
                ),
                shares = listOf(share(BIA, 10_000_000_000L)),
            ),
        )
        val settlements = listOf(
            payment(
                from = BIA,
                to = PIERRE,
                amountMinor = 4_999_999_999L,
            ),
        )

        // When
        val balances = GroupBalances.createUnsimplified(
            expenses = expenses,
            settlements = settlements,
            currency = GroupCurrency.BRL,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = BIA,
                    toMemberId = ANA,
                    amountMinor = 5_000_000_000L,
                ),
                Debt(
                    fromMemberId = BIA,
                    toMemberId = PIERRE,
                    amountMinor = 1L,
                ),
            ),
            balances.debts,
        )
    }

    private val biaOwesPierre60AndAna40 = bill(
        id = "lunch",
        payers = listOf(
            paid(PIERRE, 160L),
            paid(ANA, 140L),
        ),
        shares = listOf(
            share(PIERRE, 100L),
            share(ANA, 100L),
            share(BIA, 100L),
        ),
    )

    private val anaPaidHerPartBiaOwesPierre = bill(
        id = "market",
        payers = listOf(
            paid(PIERRE, 200L),
            paid(ANA, 100L),
        ),
        shares = listOf(
            share(PIERRE, 100L),
            share(ANA, 100L),
            share(BIA, 100L),
        ),
    )

    private val anaOwesPierre100 = bill(
        id = "dinner",
        payers = listOf(paid(PIERRE, 100L)),
        shares = listOf(share(ANA, 100L)),
    )

    private val anaOwesBia100 = bill(
        id = "market",
        payers = listOf(paid(BIA, 100L)),
        shares = listOf(share(ANA, 100L)),
    )

    private val biaOwesCarla30 = bill(
        id = "coffee",
        payers = listOf(paid(CARLA, 30L)),
        shares = listOf(share(BIA, 30L)),
    )

    private fun bill(
        id: String,
        payers: List<ExpensePayer>,
        shares: List<ExpenseShare>,
    ): Expense = Expense(
        id = id,
        groupId = GROUP_ID,
        description = "Conta",
        currency = GroupCurrency.BRL,
        amountMinor = payers.sumOf { it.amountMinor },
        splitMode = SplitMode.AMOUNT,
        payers = payers,
        shares = shares,
        items = null,
        categoryId = null,
        spentAt = 1_000L,
        isPending = false,
        updatedAt = 1_000L,
        updatedByMemberId = null,
    )

    private fun paid(
        memberId: String,
        amountMinor: Long,
    ): ExpensePayer = ExpensePayer(
        memberId = memberId,
        amountMinor = amountMinor,
    )

    private fun share(
        memberId: String,
        amountMinor: Long,
    ): ExpenseShare = ExpenseShare(
        memberId = memberId,
        amountMinor = amountMinor,
        weight = amountMinor,
    )

    private fun payment(
        from: String,
        to: String,
        amountMinor: Long,
    ): Settlement = Settlement(
        id = "payment-$from-$to-$amountMinor",
        groupId = GROUP_ID,
        fromMemberId = from,
        toMemberId = to,
        currency = GroupCurrency.BRL,
        amountMinor = amountMinor,
        method = SettlementMethod.PIX,
        paidAt = 2_000L,
        isPending = false,
        updatedAt = 0L,
    )

    private companion object {
        const val GROUP_ID = "group-1"
        const val PIERRE = "pierre"
        const val ANA = "ana"
        const val BIA = "bia"
        const val CARLA = "carla"
    }
}
