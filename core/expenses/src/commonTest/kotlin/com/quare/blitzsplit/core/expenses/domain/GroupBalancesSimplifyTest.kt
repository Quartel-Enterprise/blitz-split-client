package com.quare.blitzsplit.core.expenses.domain

import com.quare.blitzsplit.core.expenses.domain.model.Debt
import com.quare.blitzsplit.core.expenses.domain.model.Expense
import com.quare.blitzsplit.core.expenses.domain.model.ExpensePayer
import com.quare.blitzsplit.core.expenses.domain.model.ExpenseShare
import com.quare.blitzsplit.core.expenses.domain.model.GroupBalances
import com.quare.blitzsplit.core.expenses.domain.model.Settlement
import com.quare.blitzsplit.core.expenses.domain.model.SettlementMethod
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.groups.domain.model.Group
import com.quare.blitzsplit.core.groups.domain.model.GroupMember
import com.quare.blitzsplit.core.groups.domain.model.GroupReminder
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupShape
import com.quare.blitzsplit.core.model.GroupType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GroupBalancesSimplifyTest {
    @Test
    fun `GIVEN a group with simplifying off WHEN computing its balances THEN keeps the pairs as the bills make them`() {
        // Given
        val group = group(simplifiesDebts = false)
        val expenses =
            listOf(
                owes(
                    fromMemberId = ANA,
                    toMemberId = BRUNO,
                    amountMinor = 100L,
                ),
                owes(
                    fromMemberId = BRUNO,
                    toMemberId = CARLA,
                    amountMinor = 100L,
                ),
            )

        // When
        val balances = GroupBalances.of(
            group = group,
            expenses = expenses,
            settlements = emptyList(),
            currency = group.currency,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = BRUNO,
                    amountMinor = 100L,
                ),
                Debt(
                    fromMemberId = BRUNO,
                    toMemberId = CARLA,
                    amountMinor = 100L,
                ),
            ),
            balances.debts,
        )
        assertFalse(balances.isSimplified)
        assertNull(balances.unsimplifiedDebts)
        assertEquals(2, balances.unsimplifiedCount)
    }

    @Test
    fun `GIVEN a chain of debts and simplifying on WHEN computing the balances THEN the first pays the last`() {
        // Given
        val group = group(simplifiesDebts = true)
        val expenses =
            listOf(
                owes(
                    fromMemberId = ANA,
                    toMemberId = BRUNO,
                    amountMinor = 100L,
                ),
                owes(
                    fromMemberId = BRUNO,
                    toMemberId = CARLA,
                    amountMinor = 100L,
                ),
            )

        // When
        val balances = GroupBalances.of(
            group = group,
            expenses = expenses,
            settlements = emptyList(),
            currency = group.currency,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = CARLA,
                    amountMinor = 100L,
                ),
            ),
            balances.debts,
        )
        assertTrue(balances.isSimplified)
        assertEquals(2, balances.unsimplifiedCount)
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = BRUNO,
                    amountMinor = 100L,
                ),
                Debt(
                    fromMemberId = BRUNO,
                    toMemberId = CARLA,
                    amountMinor = 100L,
                ),
            ),
            balances.unsimplifiedDebts,
        )
    }

    @Test
    fun `GIVEN a chain of debts WHEN computing the balances without the group THEN never simplifies`() {
        // Given
        val expenses =
            listOf(
                owes(
                    fromMemberId = ANA,
                    toMemberId = BRUNO,
                    amountMinor = 100L,
                ),
                owes(
                    fromMemberId = BRUNO,
                    toMemberId = CARLA,
                    amountMinor = 100L,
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
                    toMemberId = BRUNO,
                    amountMinor = 100L,
                ),
                Debt(
                    fromMemberId = BRUNO,
                    toMemberId = CARLA,
                    amountMinor = 100L,
                ),
            ),
            balances.debts,
        )
        assertFalse(balances.isSimplified)
    }

    @Test
    fun `GIVEN Viagem Floripa with 6 people and 7 pairs WHEN simplifying THEN 5 payments keep each one net`() {
        // Given
        val group = group(
            simplifiesDebts = true,
            memberIds = listOf(PIERRE, ANA, BRUNO, CARLA, DIEGO, ELISA),
        )
        val expenses = listOf(
            owes(
                fromMemberId = ANA,
                toMemberId = PIERRE,
                amountMinor = 100L,
                id = "1",
            ),
            owes(
                fromMemberId = BRUNO,
                toMemberId = PIERRE,
                amountMinor = 50L,
                id = "2",
            ),
            owes(
                fromMemberId = CARLA,
                toMemberId = BRUNO,
                amountMinor = 80L,
                id = "3",
            ),
            owes(
                fromMemberId = DIEGO,
                toMemberId = BRUNO,
                amountMinor = 60L,
                id = "4",
            ),
            owes(
                fromMemberId = ELISA,
                toMemberId = CARLA,
                amountMinor = 40L,
                id = "5",
            ),
            owes(
                fromMemberId = DIEGO,
                toMemberId = ANA,
                amountMinor = 30L,
                id = "6",
            ),
            owes(
                fromMemberId = ELISA,
                toMemberId = PIERRE,
                amountMinor = 20L,
                id = "7",
            ),
        )
        val raw = GroupBalances.createUnsimplified(
            expenses = expenses,
            settlements = emptyList(),
            currency = GroupCurrency.BRL,
        )

        // When
        val balances = GroupBalances.of(
            group = group,
            expenses = expenses,
            settlements = emptyList(),
            currency = group.currency,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = DIEGO,
                    toMemberId = PIERRE,
                    amountMinor = 90L,
                ),
                Debt(
                    fromMemberId = ANA,
                    toMemberId = BRUNO,
                    amountMinor = 70L,
                ),
                Debt(
                    fromMemberId = ELISA,
                    toMemberId = PIERRE,
                    amountMinor = 60L,
                ),
                Debt(
                    fromMemberId = CARLA,
                    toMemberId = BRUNO,
                    amountMinor = 20L,
                ),
                Debt(
                    fromMemberId = CARLA,
                    toMemberId = PIERRE,
                    amountMinor = 20L,
                ),
            ),
            balances.debts,
        )
        assertEquals(7, balances.unsimplifiedCount)
        group.members.forEach { member ->
            assertEquals(
                expected = netOf(raw.debts, member.id),
                actual = netOf(balances.debts, member.id),
                message = member.id,
            )
        }
    }

    @Test
    fun `GIVEN two debtors and two creditors WHEN simplifying THEN the greatest debtor pays the greatest creditor`() {
        // Given
        val balances = unsimplified(
            debts = arrayOf(
                Debt(
                    fromMemberId = DIEGO,
                    toMemberId = PIERRE,
                    amountMinor = 50L,
                ),
                Debt(
                    fromMemberId = DIEGO,
                    toMemberId = BRUNO,
                    amountMinor = 40L,
                ),
                Debt(
                    fromMemberId = ELISA,
                    toMemberId = PIERRE,
                    amountMinor = 50L,
                ),
                Debt(
                    fromMemberId = ELISA,
                    toMemberId = BRUNO,
                    amountMinor = 10L,
                ),
            ),
        )

        // When
        val simplified = balances.toSimplified(listOf(PIERRE, BRUNO, DIEGO, ELISA))

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = DIEGO,
                    toMemberId = PIERRE,
                    amountMinor = 90L,
                ),
                Debt(
                    fromMemberId = ELISA,
                    toMemberId = BRUNO,
                    amountMinor = 50L,
                ),
                Debt(
                    fromMemberId = ELISA,
                    toMemberId = PIERRE,
                    amountMinor = 10L,
                ),
            ),
            simplified.debts,
        )
    }

    @Test
    fun `GIVEN debtors and creditors that tie WHEN simplifying THEN they go in the order they joined the group`() {
        // Given
        val balances = unsimplified(
            debts = arrayOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = CARLA,
                    amountMinor = 50L,
                ),
                Debt(
                    fromMemberId = ANA,
                    toMemberId = DIEGO,
                    amountMinor = 50L,
                ),
                Debt(
                    fromMemberId = BRUNO,
                    toMemberId = CARLA,
                    amountMinor = 50L,
                ),
                Debt(
                    fromMemberId = BRUNO,
                    toMemberId = DIEGO,
                    amountMinor = 50L,
                ),
            ),
        )

        // When
        val simplified = balances.toSimplified(listOf(DIEGO, ANA, CARLA, BRUNO))

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = DIEGO,
                    amountMinor = 100L,
                ),
                Debt(
                    fromMemberId = BRUNO,
                    toMemberId = CARLA,
                    amountMinor = 100L,
                ),
            ),
            simplified.debts,
        )
    }

    @Test
    fun `GIVEN the same pairs listed in another order WHEN simplifying THEN every device gets the same payments`() {
        // Given
        val pairs = listOf(
            Debt(
                fromMemberId = ANA,
                toMemberId = CARLA,
                amountMinor = 50L,
            ),
            Debt(
                fromMemberId = ANA,
                toMemberId = DIEGO,
                amountMinor = 50L,
            ),
            Debt(
                fromMemberId = BRUNO,
                toMemberId = CARLA,
                amountMinor = 50L,
            ),
            Debt(
                fromMemberId = BRUNO,
                toMemberId = DIEGO,
                amountMinor = 50L,
            ),
        )
        val order = listOf(ANA, BRUNO, CARLA, DIEGO)
        val expected = unsimplified(*pairs.toTypedArray()).toSimplified(order).debts

        // When
        val simplified = unsimplified(*pairs.reversed().toTypedArray()).toSimplified(order)

        // Then
        assertEquals(expected, simplified.debts)
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = CARLA,
                    amountMinor = 100L,
                ),
                Debt(
                    fromMemberId = BRUNO,
                    toMemberId = DIEGO,
                    amountMinor = 100L,
                ),
            ),
            simplified.debts,
        )
    }

    @Test
    fun `GIVEN a member and an ex-member that tie WHEN simplifying THEN the ex-member comes after the members`() {
        // Given
        val balances = unsimplified(
            debts = arrayOf(
                Debt(
                    fromMemberId = EX_MEMBER_A,
                    toMemberId = CARLA,
                    amountMinor = 50L,
                ),
                Debt(
                    fromMemberId = EX_MEMBER_A,
                    toMemberId = DIEGO,
                    amountMinor = 50L,
                ),
                Debt(
                    fromMemberId = ZOE,
                    toMemberId = CARLA,
                    amountMinor = 50L,
                ),
                Debt(
                    fromMemberId = ZOE,
                    toMemberId = DIEGO,
                    amountMinor = 50L,
                ),
            ),
        )

        // When
        val simplified = balances.toSimplified(listOf(CARLA, DIEGO, ZOE))

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = EX_MEMBER_A,
                    toMemberId = DIEGO,
                    amountMinor = 100L,
                ),
                Debt(
                    fromMemberId = ZOE,
                    toMemberId = CARLA,
                    amountMinor = 100L,
                ),
            ),
            simplified.debts,
        )
    }

    @Test
    fun `GIVEN two ex-members that tie WHEN simplifying THEN they go by id`() {
        // Given
        val balances = unsimplified(
            debts = arrayOf(
                Debt(
                    fromMemberId = EX_MEMBER_B,
                    toMemberId = CARLA,
                    amountMinor = 50L,
                ),
                Debt(
                    fromMemberId = EX_MEMBER_B,
                    toMemberId = DIEGO,
                    amountMinor = 50L,
                ),
                Debt(
                    fromMemberId = EX_MEMBER_A,
                    toMemberId = CARLA,
                    amountMinor = 50L,
                ),
                Debt(
                    fromMemberId = EX_MEMBER_A,
                    toMemberId = DIEGO,
                    amountMinor = 50L,
                ),
            ),
        )

        // When
        val simplified = balances.toSimplified(listOf(CARLA, DIEGO))

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = EX_MEMBER_A,
                    toMemberId = CARLA,
                    amountMinor = 100L,
                ),
                Debt(
                    fromMemberId = EX_MEMBER_B,
                    toMemberId = DIEGO,
                    amountMinor = 100L,
                ),
            ),
            simplified.debts,
        )
    }

    @Test
    fun `GIVEN a circle of debts that nets to zero WHEN simplifying THEN no payment is left`() {
        // Given
        val group = group(simplifiesDebts = true)
        val expenses = listOf(
            owes(
                fromMemberId = ANA,
                toMemberId = BRUNO,
                amountMinor = 100L,
                id = "1",
            ),
            owes(
                fromMemberId = BRUNO,
                toMemberId = CARLA,
                amountMinor = 100L,
                id = "2",
            ),
            owes(
                fromMemberId = CARLA,
                toMemberId = ANA,
                amountMinor = 100L,
                id = "3",
            ),
        )

        // When
        val balances = GroupBalances.of(
            group = group,
            expenses = expenses,
            settlements = emptyList(),
            currency = group.currency,
        )

        // Then
        assertTrue(balances.debts.isEmpty())
        assertEquals(3, balances.unsimplifiedCount)
        assertTrue(balances.isEveryoneSettled)
    }

    @Test
    fun `GIVEN two people WHEN simplifying THEN keeps their pair as it is`() {
        // Given
        val group = group(
            simplifiesDebts = true,
            memberIds = listOf(ANA, BRUNO),
        )
        val expenses = listOf(
            owes(
                fromMemberId = ANA,
                toMemberId = BRUNO,
                amountMinor = 100L,
            ),
        )

        // When
        val balances = GroupBalances.of(
            group = group,
            expenses = expenses,
            settlements = emptyList(),
            currency = group.currency,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = BRUNO,
                    amountMinor = 100L,
                ),
            ),
            balances.debts,
        )
        assertTrue(balances.isSimplified)
        assertEquals(1, balances.unsimplifiedCount)
    }

    @Test
    fun `GIVEN pairs already at the fewest payments but routed otherwise WHEN simplifying THEN keeps the raw pairs`() {
        // Given
        val balances =
            unsimplified(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = DIEGO,
                    amountMinor = 50L,
                ),
                Debt(
                    fromMemberId = BRUNO,
                    toMemberId = CARLA,
                    amountMinor = 50L,
                ),
            )

        // When
        val simplified = balances.toSimplified(listOf(ANA, BRUNO, CARLA, DIEGO))

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = DIEGO,
                    amountMinor = 50L,
                ),
                Debt(
                    fromMemberId = BRUNO,
                    toMemberId = CARLA,
                    amountMinor = 50L,
                ),
            ),
            simplified.debts,
        )
        assertTrue(simplified.isSimplified)
        assertEquals(2, simplified.unsimplifiedCount)
    }

    @Test
    fun `GIVEN a partial payment recorded on a chain WHEN simplifying THEN the payments come from the nets left`() {
        // Given
        val group = group(simplifiesDebts = true)
        val expenses = listOf(
            owes(
                fromMemberId = ANA,
                toMemberId = BRUNO,
                amountMinor = 100L,
                id = "1",
            ),
            owes(
                fromMemberId = BRUNO,
                toMemberId = CARLA,
                amountMinor = 100L,
                id = "2",
            ),
            owes(
                fromMemberId = CARLA,
                toMemberId = DIEGO,
                amountMinor = 100L,
                id = "3",
            ),
        )
        val settlements = listOf(
            payment(
                fromMemberId = ANA,
                toMemberId = BRUNO,
                amountMinor = 40L,
            ),
        )

        // When
        val balances = GroupBalances.of(
            group = group,
            expenses = expenses,
            settlements = settlements,
            currency = group.currency,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = DIEGO,
                    amountMinor = 60L,
                ),
                Debt(
                    fromMemberId = BRUNO,
                    toMemberId = DIEGO,
                    amountMinor = 40L,
                ),
            ),
            balances.debts,
        )
        assertEquals(3, balances.unsimplifiedCount)
    }

    @Test
    fun `GIVEN a payment of a simplified pair recorded WHEN simplifying again THEN only what is left of it stays`() {
        // Given
        val group = group(simplifiesDebts = true)
        val expenses = listOf(
            owes(
                fromMemberId = ANA,
                toMemberId = BRUNO,
                amountMinor = 100L,
                id = "1",
            ),
            owes(
                fromMemberId = BRUNO,
                toMemberId = CARLA,
                amountMinor = 100L,
                id = "2",
            ),
            owes(
                fromMemberId = CARLA,
                toMemberId = DIEGO,
                amountMinor = 100L,
                id = "3",
            ),
        )
        val settlements = listOf(
            payment(
                fromMemberId = ANA,
                toMemberId = DIEGO,
                amountMinor = 60L,
            ),
        )

        // When
        val balances = GroupBalances.of(
            group = group,
            expenses = expenses,
            settlements = settlements,
            currency = group.currency,
        )

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = DIEGO,
                    amountMinor = 40L,
                ),
            ),
            balances.debts,
        )
    }

    @Test
    fun `GIVEN balances already simplified WHEN simplifying them again THEN they stay the same`() {
        // Given
        val order = listOf(ANA, BRUNO, CARLA)
        val once = unsimplified(
            Debt(
                fromMemberId = ANA,
                toMemberId = BRUNO,
                amountMinor = 100L,
            ),
            Debt(
                fromMemberId = BRUNO,
                toMemberId = CARLA,
                amountMinor = 100L,
            ),
        ).toSimplified(order)

        // When
        val twice = once.toSimplified(order)

        // Then
        assertEquals(once, twice)
    }

    @Test
    fun `GIVEN simplifying off WHEN asking whether a pair was simplified THEN it never is`() {
        // Given
        val balances = unsimplified(
            Debt(
                fromMemberId = ANA,
                toMemberId = CARLA,
                amountMinor = 100L,
            ),
        )

        // When
        val isSimplified = balances.isSimplifiedPair(
            Debt(
                fromMemberId = ANA,
                toMemberId = CARLA,
                amountMinor = 100L,
            ),
        )

        // Then
        assertFalse(isSimplified)
    }

    @Test
    fun `GIVEN a pair no bill made WHEN asking whether it was simplified THEN it is`() {
        // Given
        val balances = chainSimplified()

        // When
        val isSimplified = balances.isSimplifiedPair(
            Debt(
                fromMemberId = ANA,
                toMemberId = CARLA,
                amountMinor = 100L,
            ),
        )

        // Then
        assertTrue(isSimplified)
    }

    @Test
    fun `GIVEN a pair a bill made with another amount WHEN asking whether it was simplified THEN it is not`() {
        // Given
        val balances = unsimplified(
            debts = arrayOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = CARLA,
                    amountMinor = 30L,
                ),
                Debt(
                    fromMemberId = ANA,
                    toMemberId = BRUNO,
                    amountMinor = 70L,
                ),
                Debt(
                    fromMemberId = BRUNO,
                    toMemberId = CARLA,
                    amountMinor = 70L,
                ),
            ),
        ).toSimplified(listOf(ANA, BRUNO, CARLA))

        // When
        val isSimplified = balances.isSimplifiedPair(balances.debts.single())

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = CARLA,
                    amountMinor = 100L,
                ),
            ),
            balances.debts,
        )
        assertFalse(isSimplified)
    }

    @Test
    fun `GIVEN simplifying off WHEN asking whom a pair is instead of THEN there is nobody`() {
        // Given
        val balances =
            unsimplified(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = BRUNO,
                    amountMinor = 100L,
                ),
                Debt(
                    fromMemberId = BRUNO,
                    toMemberId = CARLA,
                    amountMinor = 100L,
                ),
            )

        // When
        val insteadOf = balances.insteadOfOrNull(ANA, BRUNO)

        // Then
        assertNull(insteadOf)
    }

    @Test
    fun `GIVEN a pair as the bills made it WHEN asking whom it is instead of THEN there is nobody`() {
        // Given
        val balances = unsimplified(
            Debt(
                fromMemberId = ANA,
                toMemberId = DIEGO,
                amountMinor = 50L,
            ),
            Debt(
                fromMemberId = BRUNO,
                toMemberId = CARLA,
                amountMinor = 50L,
            ),
        ).toSimplified(
            listOf(ANA, BRUNO, CARLA, DIEGO),
        )

        // When
        val insteadOf = balances.insteadOfOrNull(ANA, DIEGO)

        // Then
        assertNull(insteadOf)
    }

    @Test
    fun `GIVEN a pair the simplification made WHEN asking whom it is instead of THEN names whom the payer owed`() {
        // Given
        val balances = chainSimplified()

        // When
        val insteadOf = balances.insteadOfOrNull(ANA, CARLA)

        // Then
        assertEquals(listOf(BRUNO), insteadOf)
    }

    @Test
    fun `GIVEN a pair the simplification grew WHEN asking whom it is instead of THEN leaves the receiver out`() {
        // Given
        val balances = unsimplified(
            debts = arrayOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = CARLA,
                    amountMinor = 30L,
                ),
                Debt(
                    fromMemberId = ANA,
                    toMemberId = BRUNO,
                    amountMinor = 70L,
                ),
                Debt(
                    fromMemberId = BRUNO,
                    toMemberId = CARLA,
                    amountMinor = 70L,
                ),
            ),
        ).toSimplified(listOf(ANA, BRUNO, CARLA))

        // When
        val insteadOf = balances.insteadOfOrNull(ANA, CARLA)

        // Then
        assertEquals(listOf(BRUNO), insteadOf)
    }

    @Test
    fun `GIVEN a bill debt that only shrank WHEN asking whom the new pair replaces THEN names that creditor`() {
        // Given
        val balances = unsimplified(
            debts = arrayOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = BRUNO,
                    amountMinor = 100L,
                ),
                Debt(
                    fromMemberId = BRUNO,
                    toMemberId = CARLA,
                    amountMinor = 60L,
                ),
                Debt(
                    fromMemberId = DIEGO,
                    toMemberId = ELISA,
                    amountMinor = 10L,
                ),
                Debt(
                    fromMemberId = ELISA,
                    toMemberId = PIERRE,
                    amountMinor = 10L,
                ),
            ),
        ).toSimplified(listOf(ANA, BRUNO, CARLA, DIEGO, ELISA, PIERRE))

        // When
        val insteadOf = balances.insteadOfOrNull(ANA, CARLA)

        // Then
        assertEquals(
            listOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = CARLA,
                    amountMinor = 60L,
                ),
                Debt(
                    fromMemberId = ANA,
                    toMemberId = BRUNO,
                    amountMinor = 40L,
                ),
                Debt(
                    fromMemberId = DIEGO,
                    toMemberId = PIERRE,
                    amountMinor = 10L,
                ),
            ),
            balances.debts,
        )
        assertEquals(listOf(BRUNO), insteadOf)
    }

    @Test
    fun `GIVEN a pair the simplification only shrank WHEN asking whom it is instead of THEN there is none`() {
        // Given
        val balances = unsimplified(
            debts = arrayOf(
                Debt(
                    fromMemberId = ANA,
                    toMemberId = BRUNO,
                    amountMinor = 100L,
                ),
                Debt(
                    fromMemberId = BRUNO,
                    toMemberId = CARLA,
                    amountMinor = 60L,
                ),
                Debt(
                    fromMemberId = DIEGO,
                    toMemberId = ELISA,
                    amountMinor = 10L,
                ),
                Debt(
                    fromMemberId = ELISA,
                    toMemberId = PIERRE,
                    amountMinor = 10L,
                ),
            ),
        ).toSimplified(listOf(ANA, BRUNO, CARLA, DIEGO, ELISA, PIERRE))

        // When
        val insteadOf = balances.insteadOfOrNull(ANA, BRUNO)

        // Then
        assertNull(insteadOf)
    }

    @Test
    fun `GIVEN a pair that is not shown WHEN asking whom it is instead of THEN there is nobody`() {
        // Given
        val balances = chainSimplified()

        // When
        val insteadOf = balances.insteadOfOrNull(BRUNO, CARLA)

        // Then
        assertNull(insteadOf)
    }

    // Why: Ana owes Bruno and Bruno owes Carla the same, which simplifying turns into Ana paying Carla.
    private fun chainSimplified(): GroupBalances = unsimplified(
        Debt(
            fromMemberId = ANA,
            toMemberId = BRUNO,
            amountMinor = 100L,
        ),
        Debt(
            fromMemberId = BRUNO,
            toMemberId = CARLA,
            amountMinor = 100L,
        ),
    ).toSimplified(listOf(ANA, BRUNO, CARLA))

    private fun unsimplified(vararg debts: Debt): GroupBalances = GroupBalances(
        debts = debts.toList(),
        hasBills = true,
        unsimplifiedDebts = null,
    )

    private fun netOf(
        debts: List<Debt>,
        memberId: String,
    ): Long = debts.sumOf {
        when (memberId) {
            it.toMemberId -> it.amountMinor
            it.fromMemberId -> -it.amountMinor
            else -> 0L
        }
    }

    private fun group(
        simplifiesDebts: Boolean,
        memberIds: List<String> = listOf(ANA, BRUNO, CARLA, DIEGO),
    ): Group = Group(
        id = GROUP_ID,
        name = "Viagem Floripa",
        type = GroupType.TRIP,
        color = AvatarColor.GREEN,
        shape = GroupShape.SQUARE,
        photo = null,
        currency = GroupCurrency.BRL,
        members = memberIds.map(::member),
        isPending = false,
        inviteCode = null,
        isCreatedByMe = true,
        defaultSplit = null,
        updatedAt = 0L,
        simplifiesDebts = simplifiesDebts,
        isSimplifyDebtsPending = false,
        simplifyDebtsChangedBy = null,
        simplifyDebtsConflictBy = null,
        reminder = GroupReminder.Default,
        reminderDismissedAt = 0L,
        reminderCountsFrom = 0L,
    )

    private fun member(id: String): GroupMember = GroupMember(
        id = id,
        name = id,
        avatarColor = AvatarColor.BLUE,
        isMe = id == PIERRE,
        hasJoined = true,
        userId = id,
        inviteCode = null,
        photoUrl = null,
    )

    // Why: a bill all on one member, which another paid, so the first owes the second that much.
    private fun owes(
        fromMemberId: String,
        toMemberId: String,
        amountMinor: Long,
        id: String = "bill-$fromMemberId-$toMemberId",
    ): Expense = Expense(
        id = id,
        groupId = GROUP_ID,
        description = "Conta",
        currency = GroupCurrency.BRL,
        amountMinor = amountMinor,
        splitMode = SplitMode.AMOUNT,
        payers = listOf(ExpensePayer(toMemberId, amountMinor)),
        shares = listOf(
            ExpenseShare(
                memberId = fromMemberId,
                amountMinor = amountMinor,
                weight = amountMinor,
            ),
        ),
        items = null,
        categoryId = null,
        spentAt = 1_000L,
        isPending = false,
        updatedAt = 1_000L,
        updatedByMemberId = null,
    )

    private fun payment(
        fromMemberId: String,
        toMemberId: String,
        amountMinor: Long,
    ): Settlement = Settlement(
        id = "payment-$fromMemberId-$toMemberId",
        groupId = GROUP_ID,
        fromMemberId = fromMemberId,
        toMemberId = toMemberId,
        currency = GroupCurrency.BRL,
        amountMinor = amountMinor,
        method = SettlementMethod.PIX,
        paidAt = 2_000L,
        isPending = false,
        updatedAt = 0L,
    )

    private companion object {
        const val GROUP_ID = "floripa"
        const val PIERRE = "pierre"
        const val ANA = "ana"
        const val BRUNO = "bruno"
        const val CARLA = "carla"
        const val DIEGO = "diego"
        const val ELISA = "elisa"
        const val ZOE = "zoe"

        // Why: ids of people no longer in the group, which sort before the members' by id.
        const val EX_MEMBER_A = "a-ex"
        const val EX_MEMBER_B = "b-ex"
    }
}
