package com.quare.blitzsplit.core.expenses.domain

import com.quare.blitzsplit.core.expenses.domain.model.BillSplit
import com.quare.blitzsplit.core.expenses.domain.model.ExpenseShare
import com.quare.blitzsplit.core.expenses.domain.model.SplitEntry
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BillSplitTest {
    @Test
    fun `GIVEN three members in an equal split WHEN the total divides evenly THEN each pays the same`() {
        // Given
        val entries = listOf(entry(ANA, 1), entry(BRUNO, 1), entry(PIERRE, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 900,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 300,
                    weight = 1,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 300,
                    weight = 1,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 300,
                    weight = 1,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN the payer in an equal split WHEN a cent is left over THEN the payer takes it`() {
        // Given
        val entries = listOf(entry(ANA, 1), entry(BRUNO, 1), entry(PIERRE, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 333,
                    weight = 1,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 333,
                    weight = 1,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 334,
                    weight = 1,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN the payer out of an equal split WHEN two cents are left THEN the first two take one each`() {
        // Given
        val entries = listOf(entry(PIERRE, 0), entry(ANA, 1), entry(BRUNO, 1), entry(CARLA, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_001,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 334,
                    weight = 1,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 334,
                    weight = 1,
                ),
                share(
                    memberId = CARLA,
                    amountMinor = 333,
                    weight = 1,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN a member left out of an equal split WHEN splitting THEN the member has no share`() {
        // Given
        val entries = listOf(entry(ANA, 1), entry(BRUNO, 0), entry(PIERRE, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 500,
                    weight = 1,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 500,
                    weight = 1,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN a member in an equal split with a value above 1 WHEN splitting THEN the member counts once`() {
        // Given
        val entries = listOf(entry(ANA, 3), entry(PIERRE, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 500,
                    weight = 1,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 500,
                    weight = 1,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN amounts that add up to the total WHEN splitting by amount THEN each pays what was typed`() {
        // Given
        val entries = listOf(entry(ANA, 650), entry(BRUNO, 0), entry(PIERRE, 350))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.AMOUNT,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 650,
                    weight = 650,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 350,
                    weight = 350,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN amounts below the total WHEN splitting by amount THEN there is no split`() {
        // Given
        val entries = listOf(entry(ANA, 600), entry(PIERRE, 399))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.AMOUNT,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertNull(shares)
    }

    @Test
    fun `GIVEN amounts above the total WHEN splitting by amount THEN there is no split`() {
        // Given
        val entries = listOf(entry(ANA, 600), entry(PIERRE, 401))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.AMOUNT,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertNull(shares)
    }

    @Test
    fun `GIVEN percentages adding up to 100 WHEN splitting by percentage THEN each pays that part of the total`() {
        // Given
        val entries = listOf(entry(ANA, 50), entry(BRUNO, 30), entry(PIERRE, 20))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.PERCENT,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 500,
                    weight = 50,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 300,
                    weight = 30,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 200,
                    weight = 20,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN percentages that leave a cent over WHEN splitting by percentage THEN the payer takes it`() {
        // Given
        val entries = listOf(entry(ANA, 33), entry(BRUNO, 33), entry(PIERRE, 34))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_001,
            mode = SplitMode.PERCENT,
            entries = entries,
            payerIds = listOf(BRUNO),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 330,
                    weight = 33,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 331,
                    weight = 33,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 340,
                    weight = 34,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN percentages adding up to less than 100 WHEN splitting by percentage THEN there is no split`() {
        // Given
        val entries = listOf(entry(ANA, 50), entry(PIERRE, 40))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.PERCENT,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertNull(shares)
    }

    @Test
    fun `GIVEN percentages adding up to more than 100 WHEN splitting by percentage THEN there is no split`() {
        // Given
        val entries = listOf(entry(ANA, 60), entry(PIERRE, 50))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.PERCENT,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertNull(shares)
    }

    @Test
    fun `GIVEN parts of 2 1 and 1 WHEN splitting by parts THEN each pays in proportion to the parts`() {
        // Given
        val entries = listOf(entry(ANA, 2), entry(BRUNO, 1), entry(PIERRE, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.SHARES,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 500,
                    weight = 2,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 250,
                    weight = 1,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 250,
                    weight = 1,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN the payer in a split by parts WHEN a cent is left over THEN the payer takes it`() {
        // Given
        val entries = listOf(entry(PIERRE, 1), entry(ANA, 1), entry(BRUNO, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.SHARES,
            entries = entries,
            payerIds = listOf(ANA),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = PIERRE,
                    amountMinor = 333,
                    weight = 1,
                ),
                share(
                    memberId = ANA,
                    amountMinor = 334,
                    weight = 1,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 333,
                    weight = 1,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN a total of 0 WHEN splitting THEN there is no split`() {
        // Given
        val entries = listOf(entry(ANA, 1), entry(PIERRE, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 0,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertNull(shares)
    }

    @Test
    fun `GIVEN a negative total WHEN splitting THEN there is no split`() {
        // Given
        val entries = listOf(entry(ANA, 1), entry(PIERRE, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = -1_000,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertNull(shares)
    }

    @Test
    fun `GIVEN every member left out WHEN splitting THEN there is no split`() {
        // Given
        val entries = listOf(entry(ANA, 0), entry(PIERRE, 0))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertNull(shares)
    }

    @Test
    fun `GIVEN no members WHEN splitting THEN there is no split`() {
        // Given
        val entries = emptyList<SplitEntry>()

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.SHARES,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertNull(shares)
    }

    @Test
    fun `GIVEN a negative value next to amounts that add up WHEN splitting by amount THEN there is no split`() {
        // Given
        val entries = listOf(entry(ANA, 1_100), entry(BRUNO, -100), entry(PIERRE, 0))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_100,
            mode = SplitMode.AMOUNT,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertNull(shares)
    }

    @Test
    fun `GIVEN 100 million in huge parts WHEN splitting by parts THEN the shares still add up`() {
        // Given
        val total = 10_000_000_000L
        val entries = listOf(
            entry(PIERRE, 0),
            entry(ANA, 999_999_999_999),
            entry(BRUNO, 999_999_999_998),
            entry(CARLA, 7),
        )

        // When
        val shares = BillSplit.split(
            totalMinor = total,
            mode = SplitMode.SHARES,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertNotNull(shares)
        assertEquals(total, shares.sumOf { it.amountMinor })
        assertTrue(shares.all { it.amountMinor >= 0 })
        assertEquals(listOf(5_000_000_000L, 5_000_000_000L, 0L), shares.map { it.amountMinor })
    }

    @Test
    fun `GIVEN 100 million split by amount WHEN splitting THEN each pays what was typed`() {
        // Given
        val entries = listOf(entry(ANA, 6_000_000_000), entry(PIERRE, 4_000_000_000))

        // When
        val shares = BillSplit.split(
            totalMinor = 10_000_000_000,
            mode = SplitMode.AMOUNT,
            entries = entries,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(listOf(6_000_000_000L, 4_000_000_000L), shares?.map { it.amountMinor })
    }

    @Test
    fun `GIVEN amounts that add up to the old total WHEN the total grows THEN they add up to the new one`() {
        // Given
        val entries = listOf(entry(ANA, 600), entry(PIERRE, 400))

        // When
        val rescaled = BillSplit.calculateRescaledAmounts(
            entries = entries,
            oldTotalMinor = 1_000,
            newTotalMinor = 1_500,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(listOf(entry(ANA, 900), entry(PIERRE, 600)), rescaled)
    }

    @Test
    fun `GIVEN amounts that add up to the old total WHEN the new total leaves a cent over THEN the payer takes it`() {
        // Given
        val entries = listOf(entry(ANA, 333), entry(BRUNO, 333), entry(PIERRE, 334))

        // When
        val rescaled = BillSplit.calculateRescaledAmounts(
            entries = entries,
            oldTotalMinor = 1_000,
            newTotalMinor = 1_001,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(listOf(entry(ANA, 333), entry(BRUNO, 333), entry(PIERRE, 335)), rescaled)
    }

    @Test
    fun `GIVEN the payer out of the amounts WHEN the new total leaves a cent over THEN the first member takes it`() {
        // Given
        val entries = listOf(entry(PIERRE, 0), entry(ANA, 500), entry(BRUNO, 500))

        // When
        val rescaled = BillSplit.calculateRescaledAmounts(
            entries = entries,
            oldTotalMinor = 1_000,
            newTotalMinor = 1_001,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(listOf(entry(PIERRE, 0), entry(ANA, 501), entry(BRUNO, 500)), rescaled)
    }

    @Test
    fun `GIVEN amounts that do not add up to the old total WHEN the total doubles THEN each keeps its proportion`() {
        // Given
        val entries = listOf(entry(ANA, 300), entry(BRUNO, 0), entry(PIERRE, 201))

        // When
        val rescaled = BillSplit.calculateRescaledAmounts(
            entries = entries,
            oldTotalMinor = 1_000,
            newTotalMinor = 2_000,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(listOf(entry(ANA, 600), entry(BRUNO, 0), entry(PIERRE, 402)), rescaled)
    }

    @Test
    fun `GIVEN amounts WHEN the total stays the same THEN they stay as typed`() {
        // Given
        val entries = listOf(entry(ANA, 300), entry(PIERRE, 200))

        // When
        val rescaled = BillSplit.calculateRescaledAmounts(
            entries = entries,
            oldTotalMinor = 1_000,
            newTotalMinor = 1_000,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(entries, rescaled)
    }

    @Test
    fun `GIVEN amounts typed before any total WHEN the total is set THEN they stay as typed`() {
        // Given
        val entries = listOf(entry(ANA, 300), entry(PIERRE, 200))

        // When
        val rescaled = BillSplit.calculateRescaledAmounts(
            entries = entries,
            oldTotalMinor = 0,
            newTotalMinor = 1_000,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(entries, rescaled)
    }

    @Test
    fun `GIVEN amounts WHEN the total is cleared THEN they stay as typed`() {
        // Given
        val entries = listOf(entry(ANA, 600), entry(PIERRE, 400))

        // When
        val rescaled = BillSplit.calculateRescaledAmounts(
            entries = entries,
            oldTotalMinor = 1_000,
            newTotalMinor = 0,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(entries, rescaled)
    }

    @Test
    fun `GIVEN every member at 0 WHEN the total changes THEN they stay at 0`() {
        // Given
        val entries = listOf(entry(ANA, 0), entry(PIERRE, 0))

        // When
        val rescaled = BillSplit.calculateRescaledAmounts(
            entries = entries,
            oldTotalMinor = 1_000,
            newTotalMinor = 2_000,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(entries, rescaled)
    }

    @Test
    fun `GIVEN amounts adding up to 100 million WHEN the total drops a cent THEN they add up to the new total`() {
        // Given
        val entries = listOf(entry(PIERRE, 0), entry(ANA, 6_000_000_000), entry(BRUNO, 4_000_000_000))

        // When
        val rescaled = BillSplit.calculateRescaledAmounts(
            entries = entries,
            oldTotalMinor = 10_000_000_000,
            newTotalMinor = 9_999_999_999,
            payerIds = listOf(PIERRE),
        )

        // Then
        assertEquals(9_999_999_999L, rescaled.sumOf { it.value })
        assertEquals(listOf(0L, 6_000_000_000L, 3_999_999_999L), rescaled.map { it.value })
    }

    @Test
    fun `GIVEN two payers in an equal split WHEN a cent is left over THEN the first in the group order takes it`() {
        // Given
        val entries = listOf(entry(ANA, 1), entry(BRUNO, 1), entry(PIERRE, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(PIERRE, BRUNO),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 333,
                    weight = 1,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 334,
                    weight = 1,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 333,
                    weight = 1,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN two payers in an equal split WHEN two cents are left over THEN each payer takes one`() {
        // Given
        val entries = listOf(entry(ANA, 1), entry(BRUNO, 1), entry(PIERRE, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_001,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(PIERRE, ANA),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 334,
                    weight = 1,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 333,
                    weight = 1,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 334,
                    weight = 1,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN two payers in an equal split WHEN three cents are left THEN the first takes two and the other one`() {
        // Given
        val entries = listOf(entry(ANA, 1), entry(BRUNO, 1), entry(CARLA, 1), entry(PIERRE, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_003,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(CARLA, ANA),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 252,
                    weight = 1,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 250,
                    weight = 1,
                ),
                share(
                    memberId = CARLA,
                    amountMinor = 251,
                    weight = 1,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 250,
                    weight = 1,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN three payers in an equal split WHEN two cents are left over THEN the first two payers take one each`() {
        // Given
        val entries = listOf(entry(ANA, 1), entry(BRUNO, 1), entry(CARLA, 1), entry(PIERRE, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_002,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(PIERRE, CARLA, BRUNO),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 250,
                    weight = 1,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 251,
                    weight = 1,
                ),
                share(
                    memberId = CARLA,
                    amountMinor = 251,
                    weight = 1,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 250,
                    weight = 1,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN a payer out of the split and one in it WHEN cents are left THEN only the one in the split takes them`() {
        // Given
        val entries = listOf(entry(PIERRE, 0), entry(ANA, 1), entry(BRUNO, 1), entry(CARLA, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_001,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(PIERRE, CARLA),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 333,
                    weight = 1,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 333,
                    weight = 1,
                ),
                share(
                    memberId = CARLA,
                    amountMinor = 335,
                    weight = 1,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN two payers both out of the split WHEN two cents are left THEN the first two members take one each`() {
        // Given
        val entries = listOf(entry(PIERRE, 0), entry(CARLA, 0), entry(ANA, 1), entry(BRUNO, 1), entry(DANI, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_001,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(PIERRE, CARLA),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 334,
                    weight = 1,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 334,
                    weight = 1,
                ),
                share(
                    memberId = DANI,
                    amountMinor = 333,
                    weight = 1,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN payers who left the group WHEN a cent is left over THEN the first member in the split takes it`() {
        // Given
        val entries = listOf(entry(ANA, 1), entry(BRUNO, 1), entry(PIERRE, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(FORMER_MEMBER, CARLA),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 334,
                    weight = 1,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 333,
                    weight = 1,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 333,
                    weight = 1,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN two payers in a split by percentage WHEN a cent is left THEN the first in the group order takes it`() {
        // Given
        val entries = listOf(entry(ANA, 33), entry(BRUNO, 33), entry(PIERRE, 34))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_001,
            mode = SplitMode.PERCENT,
            entries = entries,
            payerIds = listOf(PIERRE, ANA),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 331,
                    weight = 33,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 330,
                    weight = 33,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 340,
                    weight = 34,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN two payers in a split by percentage WHEN two cents are left over THEN each payer takes one`() {
        // Given
        val entries = listOf(entry(ANA, 33), entry(BRUNO, 33), entry(PIERRE, 34))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_002,
            mode = SplitMode.PERCENT,
            entries = entries,
            payerIds = listOf(PIERRE, ANA),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 331,
                    weight = 33,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 330,
                    weight = 33,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 341,
                    weight = 34,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN two payers in a split by parts WHEN two cents are left over THEN each payer takes one`() {
        // Given
        val entries = listOf(entry(PIERRE, 1), entry(ANA, 1), entry(BRUNO, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 200,
            mode = SplitMode.SHARES,
            entries = entries,
            payerIds = listOf(BRUNO, PIERRE),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = PIERRE,
                    amountMinor = 67,
                    weight = 1,
                ),
                share(
                    memberId = ANA,
                    amountMinor = 66,
                    weight = 1,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 67,
                    weight = 1,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN two payers WHEN splitting by amount THEN each pays what was typed`() {
        // Given
        val entries = listOf(entry(ANA, 333), entry(BRUNO, 333), entry(PIERRE, 334))

        // When
        val shares = BillSplit.split(
            totalMinor = 1_000,
            mode = SplitMode.AMOUNT,
            entries = entries,
            payerIds = listOf(ANA, BRUNO),
        )

        // Then
        assertEquals(
            listOf(
                share(
                    memberId = ANA,
                    amountMinor = 333,
                    weight = 333,
                ),
                share(
                    memberId = BRUNO,
                    amountMinor = 333,
                    weight = 333,
                ),
                share(
                    memberId = PIERRE,
                    amountMinor = 334,
                    weight = 334,
                ),
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN 100 million split equally with two payers WHEN a cent is left over THEN the first payer takes it`() {
        // Given
        val entries = listOf(entry(PIERRE, 1), entry(ANA, 1), entry(BRUNO, 1))

        // When
        val shares = BillSplit.split(
            totalMinor = 10_000_000_000,
            mode = SplitMode.EQUAL,
            entries = entries,
            payerIds = listOf(BRUNO, ANA),
        )

        // Then
        assertEquals(listOf(3_333_333_333L, 3_333_333_334L, 3_333_333_333L), shares?.map { it.amountMinor })
    }

    @Test
    fun `GIVEN 100 million in huge parts and two payers WHEN splitting by parts THEN the payers take the cents`() {
        // Given
        val total = 10_000_000_000L
        val entries = listOf(
            entry(PIERRE, 0),
            entry(ANA, 999_999_999_999),
            entry(BRUNO, 999_999_999_998),
            entry(CARLA, 7),
        )

        // When
        val shares = BillSplit.split(
            totalMinor = total,
            mode = SplitMode.SHARES,
            entries = entries,
            payerIds = listOf(PIERRE, BRUNO, CARLA),
        )

        // Then
        assertNotNull(shares)
        assertEquals(total, shares.sumOf { it.amountMinor })
        assertTrue(shares.all { it.amountMinor >= 0 })
        assertEquals(listOf(4_999_999_999L, 5_000_000_000L, 1L), shares.map { it.amountMinor })
    }

    @Test
    fun `GIVEN two payers in the amounts WHEN the new total leaves two cents over THEN each payer takes one`() {
        // Given
        val entries = listOf(entry(ANA, 333), entry(BRUNO, 333), entry(PIERRE, 334))

        // When
        val rescaled = BillSplit.calculateRescaledAmounts(
            entries = entries,
            oldTotalMinor = 1_000,
            newTotalMinor = 1_002,
            payerIds = listOf(PIERRE, ANA),
        )

        // Then
        assertEquals(listOf(entry(ANA, 334), entry(BRUNO, 333), entry(PIERRE, 335)), rescaled)
    }

    @Test
    fun `GIVEN two payers in the amounts WHEN the new total leaves a cent THEN the first in group order takes it`() {
        // Given
        val entries = listOf(entry(ANA, 333), entry(BRUNO, 333), entry(PIERRE, 334))

        // When
        val rescaled = BillSplit.calculateRescaledAmounts(
            entries = entries,
            oldTotalMinor = 1_000,
            newTotalMinor = 1_001,
            payerIds = listOf(PIERRE, BRUNO),
        )

        // Then
        assertEquals(listOf(entry(ANA, 333), entry(BRUNO, 334), entry(PIERRE, 334)), rescaled)
    }

    @Test
    fun `GIVEN a payer out of the amounts and one in them WHEN the total leaves a cent THEN the one in takes it`() {
        // Given
        val entries = listOf(entry(PIERRE, 0), entry(ANA, 500), entry(BRUNO, 500))

        // When
        val rescaled = BillSplit.calculateRescaledAmounts(
            entries = entries,
            oldTotalMinor = 1_000,
            newTotalMinor = 1_001,
            payerIds = listOf(PIERRE, BRUNO),
        )

        // Then
        assertEquals(listOf(entry(PIERRE, 0), entry(ANA, 500), entry(BRUNO, 501)), rescaled)
    }

    private fun entry(
        memberId: String,
        value: Long,
    ): SplitEntry = SplitEntry(
        memberId = memberId,
        value = value,
    )

    private fun share(
        memberId: String,
        amountMinor: Long,
        weight: Long,
    ): ExpenseShare = ExpenseShare(
        memberId = memberId,
        amountMinor = amountMinor,
        weight = weight,
    )

    private companion object {
        const val PIERRE = "pierre"
        const val ANA = "ana"
        const val BRUNO = "bruno"
        const val CARLA = "carla"
        const val DANI = "dani"
        const val FORMER_MEMBER = "former-member"
    }
}
