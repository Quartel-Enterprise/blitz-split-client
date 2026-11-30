package com.quare.blitzsplit.core.groups.domain

import com.quare.blitzsplit.core.groups.domain.model.CategorySplit
import com.quare.blitzsplit.core.groups.domain.model.Group
import com.quare.blitzsplit.core.groups.domain.model.GroupDefaultSplit
import com.quare.blitzsplit.core.groups.domain.model.GroupReminder
import com.quare.blitzsplit.core.groups.domain.usecase.impl.ObserveGroupUseCase
import com.quare.blitzsplit.core.groups.domain.usecase.impl.SaveSplitAsDefaultUseCase
import com.quare.blitzsplit.core.groups.domain.usecase.impl.UpdateDefaultSplitUseCase
import com.quare.blitzsplit.core.groups.testing.FakeGroupIncomeRepository
import com.quare.blitzsplit.core.groups.testing.FakeGroupRepository
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.DefaultSplitMode
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupShape
import com.quare.blitzsplit.core.model.GroupType
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SaveSplitAsDefaultUseCaseTest {
    private lateinit var repository: FakeGroupRepository
    private lateinit var incomeRepository: FakeGroupIncomeRepository
    private lateinit var useCase: SaveSplitAsDefaultUseCase

    @Test
    fun `GIVEN a default with exceptions WHEN saving as the group default THEN it keeps every exception`() = runTest {
        // Given
        prepareScenario(
            defaultSplit = split(
                mode = DefaultSplitMode.PERCENT,
                weights = mapOf(ANA to 60L, BRUNO to 40L),
                exceptions = arrayOf(market, bar),
            ),
        )
        val weights = mapOf(ANA to 3L, BRUNO to 1L)

        // When
        val result =
            useCase(
                groupId = GROUP_ID,
                categoryId = null,
                mode = DefaultSplitMode.SHARES,
                weights = weights,
                incomes = emptyMap(),
            )

        // Then
        assertTrue(result.isSuccess)
        assertEquals(
            GROUP_ID to split(
                mode = DefaultSplitMode.SHARES,
                weights = weights,
                exceptions = arrayOf(market, bar),
            ),
            repository.savedDefaultSplits.single(),
        )
    }

    @Test
    fun `GIVEN a group without a default WHEN saving as the group default THEN it becomes the default`() = runTest {
        // Given
        prepareScenario(defaultSplit = null)
        val weights = mapOf(ANA to 70L, BRUNO to 30L)

        // When
        useCase(
            groupId = GROUP_ID,
            categoryId = null,
            mode = DefaultSplitMode.PERCENT,
            weights = weights,
            incomes = emptyMap(),
        )

        // Then
        assertEquals(split(DefaultSplitMode.PERCENT, weights), repository.savedDefaultSplits.single().second)
    }

    @Test
    fun `GIVEN a Pela renda default WHEN saving Partes as the group default THEN the incomes stay`() = runTest {
        // Given
        prepareScenario(defaultSplit = split(DefaultSplitMode.INCOME, mapOf(ANA to 75L, BRUNO to 25L)))
        val weights = mapOf(ANA to 2L, BRUNO to 1L)

        // When
        useCase(
            groupId = GROUP_ID,
            categoryId = null,
            mode = DefaultSplitMode.SHARES,
            weights = weights,
            incomes = emptyMap(),
        )

        // Then
        assertEquals(split(DefaultSplitMode.SHARES, weights), repository.savedDefaultSplits.single().second)
        assertTrue(incomeRepository.savedIncomes.isEmpty())
    }

    @Test
    fun `GIVEN a bill split by income WHEN saving as the group default THEN its incomes become the group incomes`() =
        runTest {
            // Given
            prepareScenario(defaultSplit = null)
            val weights = mapOf(ANA to 75L, BRUNO to 25L)
            val incomes = mapOf(ANA to 900_000L, BRUNO to 300_000L)

            // When
            useCase(
                groupId = GROUP_ID,
                categoryId = null,
                mode = DefaultSplitMode.INCOME,
                weights = weights,
                incomes = incomes,
            )

            // Then
            assertEquals(split(DefaultSplitMode.INCOME, weights), repository.savedDefaultSplits.single().second)
            assertEquals(incomes, incomeRepository.savedIncomes.single().second)
        }

    @Test
    fun `GIVEN a bill split by income WHEN saving as an exception THEN it is its percentages`() = runTest {
        // Given
        prepareScenario(defaultSplit = null)
        val weights = mapOf(ANA to 75L, BRUNO to 25L)

        // When
        useCase(
            groupId = GROUP_ID,
            categoryId = MARKET,
            mode = DefaultSplitMode.INCOME,
            weights = weights,
            incomes = mapOf(ANA to 900_000L, BRUNO to 300_000L),
        )

        // Then
        assertEquals(
            listOf(
                CategorySplit(
                    categoryId = MARKET,
                    mode = DefaultSplitMode.PERCENT,
                    weights = weights,
                ),
            ),
            repository.savedDefaultSplits
                .single()
                .second!!
                .exceptions,
        )
        assertTrue(incomeRepository.savedIncomes.isEmpty())
    }

    @Test
    fun `GIVEN no exception WHEN saving Igual with everyone in as the group default THEN none is kept`() = runTest {
        // Given
        prepareScenario(defaultSplit = split(DefaultSplitMode.SHARES, mapOf(ANA to 3L, BRUNO to 1L)))
        val weights = mapOf(ANA to 1L, BRUNO to 1L)

        // When
        val result =
            useCase(
                groupId = GROUP_ID,
                categoryId = null,
                mode = DefaultSplitMode.EQUAL,
                weights = weights,
                incomes = emptyMap(),
            )

        // Then
        assertTrue(result.isSuccess)
        assertEquals(GROUP_ID to null, repository.savedDefaultSplits.single())
        assertNull(
            repository.groups.value
                .single()
                .defaultSplit,
        )
    }

    @Test
    fun `GIVEN an exception WHEN saving Igual with everyone in as the group default THEN it is kept`() = runTest {
        // Given
        prepareScenario(
            defaultSplit = split(
                mode = DefaultSplitMode.SHARES,
                weights = mapOf(ANA to 3L, BRUNO to 1L),
                exceptions = arrayOf(market),
            ),
        )
        val weights = mapOf(ANA to 1L, BRUNO to 1L)

        // When
        useCase(
            groupId = GROUP_ID,
            categoryId = null,
            mode = DefaultSplitMode.EQUAL,
            weights = weights,
            incomes = emptyMap(),
        )

        // Then
        assertEquals(
            split(
                mode = DefaultSplitMode.EQUAL,
                weights = weights,
                exceptions = arrayOf(market),
            ),
            repository.savedDefaultSplits.single().second,
        )
    }

    @Test
    fun `GIVEN the category has an exception WHEN saving as it THEN only it changes in its place`() = runTest {
        // Given
        val main =
            split(
                mode = DefaultSplitMode.SHARES,
                weights = mapOf(ANA to 3L, BRUNO to 1L),
                exceptions = arrayOf(bar, market, rent),
            )
        prepareScenario(defaultSplit = main)
        val weights = mapOf(ANA to 1L, BRUNO to 0L)

        // When
        val result =
            useCase(
                groupId = GROUP_ID,
                categoryId = MARKET,
                mode = DefaultSplitMode.EQUAL,
                weights = weights,
                incomes = emptyMap(),
            )

        // Then
        assertTrue(result.isSuccess)
        assertEquals(
            main.copy(
                exceptions = listOf(
                    bar,
                    CategorySplit(
                        categoryId = MARKET,
                        mode = DefaultSplitMode.EQUAL,
                        weights = weights,
                    ),
                    rent,
                ),
            ),
            repository.savedDefaultSplits.single().second,
        )
    }

    @Test
    fun `GIVEN no exception for the category WHEN saving as its exception THEN it comes after the others`() = runTest {
        // Given
        val main =
            split(
                mode = DefaultSplitMode.SHARES,
                weights = mapOf(ANA to 3L, BRUNO to 1L),
                exceptions = arrayOf(bar),
            )
        prepareScenario(defaultSplit = main)
        val weights = mapOf(ANA to 50L, BRUNO to 50L)

        // When
        useCase(
            groupId = GROUP_ID,
            categoryId = MARKET,
            mode = DefaultSplitMode.PERCENT,
            weights = weights,
            incomes = emptyMap(),
        )

        // Then
        assertEquals(
            main.copy(
                exceptions = listOf(
                    bar,
                    CategorySplit(
                        categoryId = MARKET,
                        mode = DefaultSplitMode.PERCENT,
                        weights = weights,
                    ),
                ),
            ),
            repository.savedDefaultSplits.single().second,
        )
    }

    @Test
    fun `GIVEN a Pela renda default WHEN saving as an exception THEN the default and its incomes stay`() = runTest {
        // Given
        val main = split(DefaultSplitMode.INCOME, mapOf(ANA to 75L, BRUNO to 25L))
        prepareScenario(defaultSplit = main)
        val weights = mapOf(ANA to 1L, BRUNO to 1L)

        // When
        useCase(
            groupId = GROUP_ID,
            categoryId = MARKET,
            mode = DefaultSplitMode.EQUAL,
            weights = weights,
            incomes = emptyMap(),
        )

        // Then
        assertEquals(
            main.copy(
                exceptions = listOf(
                    CategorySplit(
                        categoryId = MARKET,
                        mode = DefaultSplitMode.EQUAL,
                        weights = weights,
                    ),
                ),
            ),
            repository.savedDefaultSplits.single().second,
        )
        assertTrue(incomeRepository.savedIncomes.isEmpty())
    }

    @Test
    fun `GIVEN a group without a default WHEN saving as an exception THEN Igual among everyone has it`() = runTest {
        // Given
        prepareScenario(defaultSplit = null)
        val weights = mapOf(ANA to 2L, BRUNO to 1L)

        // When
        val result =
            useCase(
                groupId = GROUP_ID,
                categoryId = MARKET,
                mode = DefaultSplitMode.SHARES,
                weights = weights,
                incomes = emptyMap(),
            )

        // Then
        assertTrue(result.isSuccess)
        assertEquals(
            split(
                mode = DefaultSplitMode.EQUAL,
                weights = emptyMap(),
                exceptions = arrayOf(
                    CategorySplit(
                        categoryId = MARKET,
                        mode = DefaultSplitMode.SHARES,
                        weights = weights,
                    ),
                ),
            ),
            repository.savedDefaultSplits.single().second,
        )
    }

    @Test
    fun `GIVEN the device fails to save WHEN saving as the group default THEN it fails`() = runTest {
        // Given
        val error = IllegalStateException("disk full")
        prepareScenario(
            defaultSplit = null,
            defaultSplitError = error,
        )

        // When
        val result =
            useCase(
                groupId = GROUP_ID,
                categoryId = null,
                mode = DefaultSplitMode.SHARES,
                weights = mapOf(ANA to 2L, BRUNO to 1L),
                incomes = emptyMap(),
            )

        // Then
        assertSame(error, result.exceptionOrNull())
        assertTrue(repository.savedDefaultSplits.isEmpty())
    }

    @Test
    fun `GIVEN the device fails to save WHEN saving as an exception THEN it fails`() = runTest {
        // Given
        val error = IllegalStateException("disk full")
        prepareScenario(
            defaultSplit = split(DefaultSplitMode.SHARES, mapOf(ANA to 3L, BRUNO to 1L)),
            defaultSplitError = error,
        )

        // When
        val result =
            useCase(
                groupId = GROUP_ID,
                categoryId = MARKET,
                mode = DefaultSplitMode.EQUAL,
                weights = mapOf(ANA to 1L, BRUNO to 0L),
                incomes = emptyMap(),
            )

        // Then
        assertSame(error, result.exceptionOrNull())
        assertTrue(repository.savedDefaultSplits.isEmpty())
    }

    private val market = CategorySplit(
        categoryId = MARKET,
        mode = DefaultSplitMode.SHARES,
        weights = mapOf(
            ANA to 2L,
            BRUNO to 1L,
        ),
    )
    private val bar = CategorySplit(
        categoryId = "food.bar",
        mode = DefaultSplitMode.EQUAL,
        weights = mapOf(
            ANA to 1L,
            BRUNO to 0L,
        ),
    )
    private val rent =
        CategorySplit(
            categoryId = "home.rent",
            mode = DefaultSplitMode.PERCENT,
            weights = mapOf(ANA to 70L, BRUNO to 30L),
        )

    private fun split(
        mode: DefaultSplitMode,
        weights: Map<String, Long>,
        vararg exceptions: CategorySplit,
    ): GroupDefaultSplit = GroupDefaultSplit(
        mode = mode,
        weights = weights,
        exceptions = exceptions.toList(),
    )

    private fun prepareScenario(
        defaultSplit: GroupDefaultSplit?,
        defaultSplitError: Throwable? = null,
    ) {
        val group = Group(
            id = GROUP_ID,
            name = "Apê 302",
            type = GroupType.HOME,
            color = AvatarColor.PEACH,
            shape = GroupShape.COOKIE,
            photo = null,
            currency = GroupCurrency.BRL,
            members = emptyList(),
            isPending = false,
            inviteCode = null,
            isCreatedByMe = true,
            defaultSplit = defaultSplit,
            updatedAt = 0L,
            simplifiesDebts = false,
            isSimplifyDebtsPending = false,
            simplifyDebtsChangedBy = null,
            simplifyDebtsConflictBy = null,
            reminder = GroupReminder.Default,
            reminderDismissedAt = 0L,
            reminderCountsFrom = 0L,
        )
        repository = FakeGroupRepository(listOf(group)).also {
            it.defaultSplitError = defaultSplitError
        }
        incomeRepository = FakeGroupIncomeRepository()
        useCase = SaveSplitAsDefaultUseCase(
            observeGroup = ObserveGroupUseCase(repository),
            updateDefaultSplit = UpdateDefaultSplitUseCase(repository, incomeRepository) { 1_000L },
        )
    }

    private companion object {
        const val GROUP_ID = "group-1"
        const val ANA = "m-ana"
        const val BRUNO = "m-bruno"
        const val MARKET = "food.market"
    }
}
