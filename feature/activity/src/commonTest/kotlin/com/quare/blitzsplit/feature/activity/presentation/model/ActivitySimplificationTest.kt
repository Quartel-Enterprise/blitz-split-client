package com.quare.blitzsplit.feature.activity.presentation.model

import com.quare.blitzsplit.core.model.GroupCurrency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ActivitySimplificationTest {
    @Test
    fun `GIVEN changes where two people start owing WHEN reading the new pair THEN is the first of them`() {
        // Given
        val simplification = simplification(
            changes = arrayOf(
                change(
                    name = "Ana",
                    beforeMinor = 5_000L,
                    afterMinor = 1_000L,
                ),
                change(
                    name = "Diego",
                    beforeMinor = 0L,
                    afterMinor = -3_000L,
                ),
                change(
                    name = "Bruno",
                    beforeMinor = 0L,
                    afterMinor = 2_000L,
                ),
            ),
        )

        // When
        val newPair = simplification.newPair

        // Then
        assertEquals(
            change(
                name = "Diego",
                beforeMinor = 0L,
                afterMinor = -3_000L,
            ),
            newPair,
        )
    }

    @Test
    fun `GIVEN changes where two balances go to zero WHEN reading the gone pair THEN is the first of them`() {
        // Given
        val simplification = simplification(
            changes = arrayOf(
                change(
                    name = "Ana",
                    beforeMinor = 5_000L,
                    afterMinor = 1_000L,
                ),
                change(
                    name = "Bruno",
                    beforeMinor = 3_000L,
                    afterMinor = 0L,
                ),
                change(
                    name = "Diego",
                    beforeMinor = -2_000L,
                    afterMinor = 0L,
                ),
            ),
        )

        // When
        val gonePair = simplification.gonePair

        // Then
        assertEquals(
            change(
                name = "Bruno",
                beforeMinor = 3_000L,
                afterMinor = 0L,
            ),
            gonePair,
        )
    }

    @Test
    fun `GIVEN only balances that change amount or side WHEN reading the pairs THEN there is no new nor gone pair`() {
        // Given
        val simplification = simplification(
            change(
                name = "Ana",
                beforeMinor = 5_000L,
                afterMinor = 1_000L,
            ),
            change(
                name = "Bruno",
                beforeMinor = 3_000L,
                afterMinor = -2_000L,
            ),
        )

        // When
        val pairs = listOf(simplification.newPair, simplification.gonePair)

        // Then
        assertEquals(listOf(null, null), pairs)
    }

    @Test
    fun `GIVEN nothing changed for you WHEN reading the new pair THEN there is none`() {
        // Given
        val simplification = simplification()

        // When
        val newPair = simplification.newPair

        // Then
        assertNull(newPair)
    }

    @Test
    fun `GIVEN nothing changed for you WHEN reading the gone pair THEN there is none`() {
        // Given
        val simplification = simplification()

        // When
        val gonePair = simplification.gonePair

        // Then
        assertNull(gonePair)
    }

    @Test
    fun `GIVEN new pairs in two currencies WHEN reading the new pair THEN is the first row whatever its currency`() {
        // Given
        val simplification = simplification(
            changes = arrayOf(
                change(
                    name = "Ana",
                    beforeMinor = 1_000L,
                    afterMinor = 2_000L,
                    currency = GroupCurrency.BRL,
                ),
                change(
                    name = "Diego",
                    beforeMinor = 0L,
                    afterMinor = 3_000L,
                    currency = GroupCurrency.USD,
                ),
                change(
                    name = "Diego",
                    beforeMinor = 0L,
                    afterMinor = 4_000L,
                    currency = GroupCurrency.BRL,
                ),
            ),
        )

        // When
        val newPair = simplification.newPair

        // Then
        assertEquals(
            change(
                name = "Diego",
                beforeMinor = 0L,
                afterMinor = 3_000L,
                currency = GroupCurrency.USD,
            ),
            newPair,
        )
    }

    @Test
    fun `GIVEN gone pairs in two currencies WHEN reading the gone pair THEN is the first row whatever its currency`() {
        // Given
        val simplification = simplification(
            changes = arrayOf(
                change(
                    name = "Ana",
                    beforeMinor = 1_000L,
                    afterMinor = 2_000L,
                    currency = GroupCurrency.BRL,
                ),
                change(
                    name = "Bruno",
                    beforeMinor = 2_000L,
                    afterMinor = 0L,
                    currency = GroupCurrency.EUR,
                ),
                change(
                    name = "Bruno",
                    beforeMinor = 3_000L,
                    afterMinor = 0L,
                    currency = GroupCurrency.BRL,
                ),
            ),
        )

        // When
        val gonePair = simplification.gonePair

        // Then
        assertEquals(
            change(
                name = "Bruno",
                beforeMinor = 2_000L,
                afterMinor = 0L,
                currency = GroupCurrency.EUR,
            ),
            gonePair,
        )
    }

    private fun simplification(vararg changes: ActivityDebtChange): ActivitySimplification = ActivitySimplification(
        paymentsBefore = 7,
        paymentsAfter = 5,
        myChanges = changes.toList(),
    )

    private fun change(
        name: String,
        beforeMinor: Long,
        afterMinor: Long,
        currency: GroupCurrency? = null,
    ): ActivityDebtChange = ActivityDebtChange(
        name = name,
        beforeMinor = beforeMinor,
        afterMinor = afterMinor,
        currency = currency,
    )
}
