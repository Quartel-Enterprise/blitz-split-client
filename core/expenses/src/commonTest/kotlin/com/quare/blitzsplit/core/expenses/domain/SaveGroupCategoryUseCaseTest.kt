package com.quare.blitzsplit.core.expenses.domain

import com.quare.blitzsplit.core.expenses.domain.model.CategoryColor
import com.quare.blitzsplit.core.expenses.domain.model.CategoryIcon
import com.quare.blitzsplit.core.expenses.domain.model.GroupCategory
import com.quare.blitzsplit.core.expenses.domain.model.tint
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DeleteGroupCategoryUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.SaveGroupCategoryUseCase
import com.quare.blitzsplit.core.expenses.testing.FakeCategoryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SaveGroupCategoryUseCaseTest {
    private val repository = FakeCategoryRepository()
    private val save = SaveGroupCategoryUseCase(repository) { 1_000L }

    @Test
    fun `GIVEN a new main category WHEN saving THEN stores it trimmed with its icon and who created it`() = runTest {
        // Given
        val name = "  Pet  "

        // When
        val id = save(
            categoryId = null,
            groupId = GROUP_ID,
            name = name,
            parentId = null,
            icon = CategoryIcon.PAW,
            color = CategoryColor.TEAL.tint,
            createdByMemberId = "me",
        ).getOrThrow()

        // Then
        val stored = repository.groupCategories.value.single()
        assertEquals(listOf(id, "Pet", "me"), listOf(stored.id, stored.name, stored.createdByMemberId))
        assertEquals(CategoryIcon.PAW, stored.icon)
    }

    @Test
    fun `GIVEN a new subcategory WHEN saving THEN it keeps no icon of its own`() = runTest {
        // Given
        val parentId = "food"

        // When
        save(
            categoryId = null,
            groupId = GROUP_ID,
            name = "Feira",
            parentId = parentId,
            icon = CategoryIcon.PAW,
            color = CategoryColor.TEAL.tint,
            createdByMemberId = "me",
        )

        // Then
        assertNull(
            repository.groupCategories.value
                .single()
                .icon,
        )
    }

    @Test
    fun `GIVEN a blank name WHEN saving THEN fails and stores nothing`() = runTest {
        // Given
        val name = "   "

        // When
        val result =
            save(
                categoryId = null,
                groupId = GROUP_ID,
                name = name,
                parentId = null,
                icon = CategoryIcon.PAW,
                color = CategoryColor.TEAL.tint,
                createdByMemberId = "me",
            )

        // Then
        assertTrue(result.isFailure)
        assertTrue(repository.groupCategories.value.isEmpty())
    }

    @Test
    fun `GIVEN a category WHEN editing it THEN changes its name and place and deleting it leaves a tombstone`() =
        runTest {
            // Given
            repository.groupCategories.value = listOf(
                GroupCategory(
                    id = "cat-1",
                    groupId = GROUP_ID,
                    parentId = null,
                    name = "Pet",
                    icon = CategoryIcon.PAW,
                    color = null,
                    createdByMemberId = "ana",
                    isDeleted = false,
                    isPending = false,
                ),
            )

            // When
            save(
                categoryId = "cat-1",
                groupId = GROUP_ID,
                name = "Bichos",
                parentId = "home",
                icon = CategoryIcon.PAW,
                color = CategoryColor.TEAL.tint,
                createdByMemberId = "me",
            )
            val edited = repository.observeGroupCategories(GROUP_ID).first().single()
            DeleteGroupCategoryUseCase(repository) { 2_000L }("cat-1")

            // Then
            assertEquals(
                Triple(
                    first = "Bichos",
                    second = "home",
                    third = null,
                ),
                Triple(
                    first = edited.name,
                    second = edited.parentId,
                    third = edited.icon,
                ),
            )
            assertTrue(
                repository.groupCategories.value
                    .single()
                    .isDeleted,
            )
        }

    @Test
    fun `GIVEN Outros as the parent WHEN saving THEN fails and stores nothing`() = runTest {
        // Given
        val parentId = "other"

        // When
        val result =
            save(
                categoryId = null,
                groupId = GROUP_ID,
                name = "Feira",
                parentId = parentId,
                icon = CategoryIcon.PAW,
                color = CategoryColor.TEAL.tint,
                createdByMemberId = "me",
            )

        // Then
        assertTrue(result.isFailure)
        assertTrue(repository.groupCategories.value.isEmpty())
    }

    @Test
    fun `GIVEN a group subcategory as the parent WHEN saving THEN fails`() = runTest {
        // Given
        repository.groupCategories.value = listOf(category("pet", parentId = null), category("vet", parentId = "pet"))

        // When
        val result =
            save(
                categoryId = null,
                groupId = GROUP_ID,
                name = "Banho",
                parentId = "vet",
                icon = CategoryIcon.PAW,
                color = CategoryColor.TEAL.tint,
                createdByMemberId = "me",
            )

        // Then
        assertTrue(result.isFailure)
    }

    @Test
    fun `GIVEN a live group main category as the parent WHEN saving THEN stores the subcategory under it`() = runTest {
        // Given
        repository.groupCategories.value = listOf(category("pet", parentId = null))

        // When
        val id = save(
            categoryId = null,
            groupId = GROUP_ID,
            name = "Banho",
            parentId = "pet",
            icon = CategoryIcon.PAW,
            color = CategoryColor.TEAL.tint,
            createdByMemberId = "me",
        ).getOrThrow()

        // Then
        assertEquals(
            "pet",
            repository.groupCategories.value
                .single { it.id == id }
                .parentId,
        )
    }

    @Test
    fun `GIVEN a deleted group main category as the parent WHEN saving THEN fails`() = runTest {
        // Given
        repository.groupCategories.value = listOf(
            category(
                id = "pet",
                parentId = null,
                isDeleted = true,
            ),
        )

        // When
        val result =
            save(
                categoryId = null,
                groupId = GROUP_ID,
                name = "Banho",
                parentId = "pet",
                icon = CategoryIcon.PAW,
                color = CategoryColor.TEAL.tint,
                createdByMemberId = "me",
            )

        // Then
        assertTrue(result.isFailure)
    }

    @Test
    fun `GIVEN a main category with subcategories WHEN moving it under another THEN fails and keeps it a main one`() =
        runTest {
            // Given
            repository.groupCategories.value =
                listOf(category("pet", parentId = null), category("vet", parentId = "pet"))

            // When
            val result =
                save(
                    categoryId = "pet",
                    groupId = GROUP_ID,
                    name = "Pet",
                    parentId = "home",
                    icon = CategoryIcon.PAW,
                    color = CategoryColor.TEAL.tint,
                    createdByMemberId = "me",
                )

            // Then
            assertTrue(result.isFailure)
            assertNull(
                repository.groupCategories.value
                    .single { it.id == "pet" }
                    .parentId,
            )
        }

    private fun category(
        id: String,
        parentId: String?,
        isDeleted: Boolean = false,
    ): GroupCategory = GroupCategory(
        id = id,
        groupId = GROUP_ID,
        parentId = parentId,
        name = id,
        icon = CategoryIcon.PAW.takeIf { parentId == null },
        color = null,
        createdByMemberId = "ana",
        isDeleted = isDeleted,
        isPending = false,
    )

    private companion object {
        const val GROUP_ID = "group-1"
    }
}
