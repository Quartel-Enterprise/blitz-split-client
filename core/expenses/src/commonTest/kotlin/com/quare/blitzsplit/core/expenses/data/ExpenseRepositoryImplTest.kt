package com.quare.blitzsplit.core.expenses.data

import com.quare.blitzsplit.core.expenses.data.datasource.ExpenseLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.ExpenseRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.dto.ExpenseDto
import com.quare.blitzsplit.core.expenses.data.dto.ExpensePayerDto
import com.quare.blitzsplit.core.expenses.data.dto.ExpenseShareDto
import com.quare.blitzsplit.core.expenses.data.dto.ServerBillDto
import com.quare.blitzsplit.core.expenses.data.mapper.ExpenseMapperImpl
import com.quare.blitzsplit.core.expenses.data.repository.ExpenseRepositoryImpl
import com.quare.blitzsplit.core.expenses.domain.model.Expense
import com.quare.blitzsplit.core.expenses.domain.model.ExpensePayer
import com.quare.blitzsplit.core.expenses.domain.model.ExpenseShare
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.expenses.domain.model.StoredBill
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.provider.room.entity.ExpenseEntity
import com.quare.blitzsplit.core.provider.room.entity.ExpenseWithEditor
import com.quare.blitzsplit.core.provider.room.entity.StoredBillRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExpenseRepositoryImplTest {
    private lateinit var local: FakeExpenseLocalDataSource
    private lateinit var remote: FakeExpenseRemoteDataSource
    private lateinit var repository: ExpenseRepositoryImpl

    @Test
    fun `GIVEN bills of the group on the device WHEN observing the group THEN shows them`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(
                entity(id = "bill-1"),
                entity(
                    id = "bill-2",
                    pendingSync = true,
                ),
            ),
        )

        // When
        val expenses = repository.observeExpenses(GROUP_ID).first()

        // Then
        assertEquals(listOf("bill-1", "bill-2"), expenses.map { it.id })
        assertEquals(listOf(false, true), expenses.map { it.isPending })
    }

    @Test
    fun `GIVEN a bill with a split mode this version does not know WHEN observing the group THEN skips it`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(
                entity(id = "bill-1"),
                entity(
                    id = "bill-new-mode",
                    splitMode = "itemized",
                ),
            ),
        )

        // When
        val expenses = repository.observeExpenses(GROUP_ID).first()

        // Then
        assertEquals(listOf("bill-1"), expenses.map { it.id })
    }

    @Test
    fun `GIVEN bills of two groups and one this version cannot read WHEN observing every group THEN shows the rest`() =
        runTest {
            // Given
            prepareScenario(
                stored = listOf(
                    entity(id = "bill-1"),
                    entity(id = "bill-2").copy(groupId = "group-2"),
                    entity(
                        id = "bill-new-mode",
                        splitMode = "itemized",
                    ),
                ),
            )

            // When
            val expenses = repository.observeAllExpenses().first()

            // Then
            assertEquals(listOf("bill-1" to GROUP_ID, "bill-2" to "group-2"), expenses.map { it.id to it.groupId })
        }

    @Test
    fun `GIVEN my bills of two groups one pending WHEN observing my bills THEN shows them as bills`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(
                entity(id = "bill-1"),
                entity(
                    id = "bill-2",
                    groupId = OTHER_GROUP_ID,
                    pendingSync = true,
                ),
            ),
            editors = mapOf("bill-1" to "ana"),
        )

        // When
        val expenses = repository.observeMyExpenses(limit = 10).first()

        // Then
        assertEquals(
            listOf(
                Triple(
                    first = "bill-1",
                    second = GROUP_ID,
                    third = false,
                ),
                Triple(
                    first = "bill-2",
                    second = OTHER_GROUP_ID,
                    third = true,
                ),
            ),
            expenses.map {
                Triple(
                    first = it.id,
                    second = it.groupId,
                    third = it.isPending,
                )
            },
        )
        assertEquals(listOf("ana", null), expenses.map { it.updatedByMemberId })
    }

    @Test
    fun `GIVEN my bills of two groups WHEN observing those of one THEN shows only its bills as bills`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(
                entity(id = "bill-1"),
                entity(
                    id = "bill-new-mode",
                    splitMode = "itemized",
                ),
                entity(
                    id = "bill-2",
                    groupId = OTHER_GROUP_ID,
                ),
            ),
        )

        // When
        val expenses = repository.observeMyExpensesIn(setOf(GROUP_ID), limit = 10).first()

        // Then
        assertEquals(listOf("bill-1" to GROUP_ID), expenses.map { it.id to it.groupId })
    }

    @Test
    fun `GIVEN one of my bills this version cannot read WHEN observing my bills THEN shows the rest`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(
                entity(id = "bill-1"),
                entity(
                    id = "bill-new-mode",
                    splitMode = "itemized",
                ),
                entity(id = "bill-2"),
            ),
        )

        // When
        val expenses = repository.observeMyExpenses(limit = 10).first()

        // Then
        assertEquals(listOf("bill-1", "bill-2"), expenses.map { it.id })
    }

    @Test
    fun `GIVEN bills deleted here and elsewhere WHEN observing pending deletions THEN gives the first group`() =
        runTest {
            // Given
            prepareScenario(
                stored = listOf(
                    entity(
                        id = "deleted-here",
                        isDeleted = true,
                        pendingSync = true,
                    ),
                    entity(
                        id = "deleted-elsewhere",
                        isDeleted = true,
                    ),
                    entity(
                        id = "edited-here",
                        pendingSync = true,
                    ),
                ),
            )

            // When
            val groupIds = repository.observePendingDeletionGroupIds().first()

            // Then
            assertEquals(listOf(GROUP_ID), groupIds)
        }

    @Test
    fun `GIVEN a pending bill WHEN observing pending changes THEN reports them`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(
                entity(
                    id = "bill-1",
                    pendingSync = true,
                ),
            ),
        )

        // When
        val hasPendingChanges = repository.observeHasPendingChanges().first()

        // Then
        assertTrue(hasPendingChanges)
    }

    @Test
    fun `GIVEN only synced bills WHEN observing pending changes THEN reports none`() = runTest {
        // Given
        prepareScenario(stored = listOf(entity(id = "bill-1")))

        // When
        val hasPendingChanges = repository.observeHasPendingChanges().first()

        // Then
        assertFalse(hasPendingChanges)
    }

    @Test
    fun `GIVEN a new bill offline WHEN creating it THEN the group shows it pending`() = runTest {
        // Given
        prepareScenario()

        // When
        val result = repository.createExpense(newExpense, createdAt = 7_000L)

        // Then
        assertTrue(result.isSuccess)
        assertEquals(listOf(newExpense), repository.observeExpenses(GROUP_ID).first())
        assertEquals(
            7_000L,
            local.entities.value
                .single()
                .updatedAt,
        )
        assertTrue(remote.upserted.isEmpty())
    }

    @Test
    fun `GIVEN a bill in an unknown currency WHEN creating or editing it THEN fails`() = runTest {
        // Given
        prepareScenario()
        val unknown = newExpense.copy(currency = GroupCurrency.fromCode("XYZ"))

        // When
        val created = repository.createExpense(unknown, createdAt = 7_000L)
        val updated = repository.updateExpense(unknown, updatedAt = 8_000L)

        // Then
        assertIs<IllegalArgumentException>(created.exceptionOrNull())
        assertIs<IllegalArgumentException>(updated.exceptionOrNull())
        assertTrue(local.entities.value.isEmpty())
    }

    @Test
    fun `GIVEN the group is no longer on the device WHEN creating a bill THEN fails`() = runTest {
        // Given
        prepareScenario(insertError = IllegalStateException("No group group-1"))

        // When
        val result = repository.createExpense(newExpense, createdAt = 7_000L)

        // Then
        assertIs<IllegalStateException>(result.exceptionOrNull())
        assertTrue(local.entities.value.isEmpty())
    }

    @Test
    fun `GIVEN a bill another member saved WHEN observing it THEN shows it with that member as its editor`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(entity(id = "bill-1"), entity(id = "bill-2")),
            editors = mapOf("bill-1" to "ana"),
        )

        // When
        val expense = repository.observeExpense("bill-1").first()

        // Then
        assertEquals("bill-1", expense?.id)
        assertEquals("ana", expense?.updatedByMemberId)
        assertEquals(false, expense?.isPending)
    }

    @Test
    fun `GIVEN a bill not up on the server yet WHEN observing it THEN shows it pending`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(
                entity(
                    id = "bill-1",
                    pendingSync = true,
                ),
            ),
        )

        // When
        val expense = repository.observeExpense("bill-1").first()

        // Then
        assertEquals(true, expense?.isPending)
    }

    @Test
    fun `GIVEN a deleted bill WHEN observing it THEN shows no bill`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(
                entity(
                    id = "bill-1",
                    isDeleted = true,
                ),
            ),
        )

        // When
        val expense = repository.observeExpense("bill-1").first()

        // Then
        assertNull(expense)
    }

    @Test
    fun `GIVEN a bill with a split mode this version does not know WHEN observing it THEN nothing shows`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(
                entity(
                    id = "bill-1",
                    splitMode = "itemized",
                ),
            ),
        )

        // When
        val shown = mutableListOf<Expense?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repository.observeExpense("bill-1").toList(shown)
        }

        // Then
        assertTrue(shown.isEmpty())
    }

    @Test
    fun `GIVEN an open bill WHEN an unreadable version syncs THEN keeps the bill instead of a deletion`() = runTest {
        // Given
        prepareScenario(stored = listOf(entity(id = "bill-1")))
        val shown = mutableListOf<Expense?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repository.observeExpense("bill-1").toList(shown)
        }

        // When
        local.entities.value = listOf(
            entity(
                id = "bill-1",
                splitMode = "itemized",
            ),
        )

        // Then
        assertEquals(listOf<String?>("bill-1"), shown.map { it?.id })
    }

    @Test
    fun `GIVEN a synced bill offline WHEN editing it THEN the bill shows the edit pending and nothing goes up`() =
        runTest {
            // Given
            prepareScenario(stored = listOf(entity(id = "bill-1")))
            val edited = newExpense.copy(
                id = "bill-1",
                description = "Feira",
                amountMinor = 1_500L,
            )

            // When
            val result = repository.updateExpense(edited, updatedAt = 9_000L)

            // Then
            assertTrue(result.isSuccess)
            val shown = repository.observeExpense("bill-1").first()
            assertEquals("Feira" to 1_500L, shown?.description to shown?.amountMinor)
            assertEquals(true, shown?.isPending)
            assertEquals(9_000L, shown?.updatedAt)
            assertEquals(listOf(9_000L), local.updates.map { it.second })
            assertTrue(remote.upserted.isEmpty())
        }

    @Test
    fun `GIVEN a bill deleted meanwhile WHEN editing it THEN fails`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(
                entity(
                    id = "bill-1",
                    isDeleted = true,
                ),
            ),
        )
        val edited = newExpense.copy(id = "bill-1")

        // When
        val result = repository.updateExpense(edited, updatedAt = 9_000L)

        // Then
        assertIs<IllegalStateException>(result.exceptionOrNull())
        assertNull(repository.observeExpense("bill-1").first())
    }

    @Test
    fun `GIVEN a synced bill offline WHEN deleting it THEN it leaves the group and a tombstone waits for the sync`() =
        runTest {
            // Given
            prepareScenario(stored = listOf(entity(id = "bill-1")))

            // When
            val result = repository.deleteExpense("bill-1", deletedAt = 9_000L)

            // Then
            assertTrue(result.isSuccess)
            assertEquals(listOf("bill-1" to 9_000L), local.deletions)
            assertTrue(repository.observeExpenses(GROUP_ID).first().isEmpty())
            assertNull(repository.observeExpense("bill-1").first())
            assertTrue(repository.observeHasPendingChanges().first())
            assertTrue(remote.upserted.isEmpty())
        }

    @Test
    fun `GIVEN a bill already deleted WHEN deleting it THEN fails`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(
                entity(
                    id = "bill-1",
                    isDeleted = true,
                ),
            ),
        )

        // When
        val result = repository.deleteExpense("bill-1", deletedAt = 9_000L)

        // Then
        assertIs<IllegalStateException>(result.exceptionOrNull())
    }

    @Test
    fun `GIVEN a bill deleted offline WHEN uploading THEN the server gets it deleted and saved by the user`() =
        runTest {
            // Given
            prepareScenario(
                stored = listOf(
                    entity(
                        id = "bill-1",
                        isDeleted = true,
                        pendingSync = true,
                        updatedBy = "user-2",
                    ),
                ),
            )

            // When
            val result = repository.uploadPendingExpenses("user-1")

            // Then
            assertTrue(result.isSuccess)
            val pushed = remote.upserted.single().single()
            assertTrue(pushed.isDeleted)
            assertEquals("user-1", pushed.updatedBy)
        }

    @Test
    fun `GIVEN nothing pending WHEN uploading THEN sends nothing to the server`() = runTest {
        // Given
        prepareScenario(stored = listOf(entity(id = "bill-1")))

        // When
        val result = repository.uploadPendingExpenses("user-1")

        // Then
        assertTrue(result.isSuccess)
        assertTrue(remote.upserted.isEmpty())
    }

    @Test
    fun `GIVEN pending bills WHEN uploading THEN pushes those of the user all sent as created by the user`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(
                entity(
                    id = "bill-new",
                    createdBy = null,
                    pendingSync = true,
                ),
                entity(
                    id = "bill-edited",
                    createdBy = "user-2",
                    pendingSync = true,
                ),
                entity(id = "bill-synced"),
            ),
        )

        // When
        repository.uploadPendingExpenses("user-1")

        // Then
        assertEquals(listOf("user-1"), local.pendingOwners)
        val pushed = remote.upserted.single()
        assertEquals(listOf("bill-new", "bill-edited"), pushed.map { it.id })
        assertEquals(listOf("user-1", "user-1"), pushed.map { it.createdBy })
    }

    @Test
    fun `GIVEN pending bills WHEN the upload succeeds THEN marks each synced at the version pushed`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(
                entity(
                    id = "bill-1",
                    pendingSync = true,
                    updatedAt = 5L,
                ),
                entity(
                    id = "bill-2",
                    pendingSync = true,
                    updatedAt = 8L,
                ),
            ),
        )

        // When
        val result = repository.uploadPendingExpenses("user-1")

        // Then
        assertTrue(result.isSuccess)
        assertEquals(listOf("bill-1" to 5L, "bill-2" to 8L), local.syncedVersions)
        assertFalse(repository.observeHasPendingChanges().first())
    }

    @Test
    fun `GIVEN the server fails WHEN uploading THEN fails and the bills stay pending`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(
                entity(
                    id = "bill-1",
                    pendingSync = true,
                ),
            ),
            upsertError = IllegalStateException("server down"),
        )

        // When
        val result = repository.uploadPendingExpenses("user-1")

        // Then
        assertIs<IllegalStateException>(result.exceptionOrNull())
        assertTrue(local.syncedVersions.isEmpty())
        assertTrue(repository.observeHasPendingChanges().first())
    }

    @Test
    fun `GIVEN bills on the server WHEN downloading THEN the group shows them synced`() = runTest {
        // Given
        prepareScenario(serverRows = listOf(dto(id = "bill-1"), dto(id = "bill-2")))

        // When
        val result = repository.downloadExpenses("user-1")

        // Then
        assertTrue(result.isSuccess)
        val expenses = repository.observeExpenses(GROUP_ID).first()
        assertEquals(listOf("bill-1", "bill-2"), expenses.map { it.id })
        assertTrue(expenses.none { it.isPending })
        assertEquals(
            listOf(
                ExpensePayer(
                    memberId = "ana",
                    amountMinor = 9_000L,
                ),
            ),
            expenses.first().payers,
        )
    }

    @Test
    fun `GIVEN bills on the server WHEN downloading THEN drops the synced bills the server no longer has`() = runTest {
        // Given
        prepareScenario(serverRows = listOf(dto(id = "bill-1"), dto(id = "bill-2")))

        // When
        repository.downloadExpenses("user-1")

        // Then
        assertEquals(listOf("user-1" to setOf("bill-1", "bill-2")), local.goneFromServerCalls)
    }

    @Test
    fun `GIVEN a server bill with an unknown split mode WHEN downloading THEN the group does not show it`() = runTest {
        // Given
        prepareScenario(
            serverRows = listOf(
                dto(id = "bill-1"),
                dto(
                    id = "bill-new-mode",
                    splitMode = "itemized",
                ),
            ),
        )

        // When
        repository.downloadExpenses("user-1")

        // Then
        assertEquals(listOf("bill-1"), repository.observeExpenses(GROUP_ID).first().map { it.id })
    }

    @Test
    fun `GIVEN the server fails WHEN downloading THEN fails and removes nothing from the device`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(entity(id = "bill-1")),
            fetchError = IllegalStateException("server down"),
        )

        // When
        val result = repository.downloadExpenses("user-1")

        // Then
        assertIs<IllegalStateException>(result.exceptionOrNull())
        assertTrue(local.goneFromServerCalls.isEmpty())
        assertEquals(listOf("bill-1"), local.entities.value.map { it.id })
    }

    @Test
    fun `GIVEN bills of two groups on the server WHEN downloading one group THEN only its bills come down synced`() =
        runTest {
            // Given
            prepareScenario(
                serverRows = listOf(
                    dto(id = "bill-1"),
                    dto(
                        id = "bill-other",
                        groupId = OTHER_GROUP_ID,
                    ),
                ),
            )

            // When
            val result = repository.fetchGroupExpenses(GROUP_ID)
            result.getOrNull()?.invoke()

            // Then
            assertTrue(result.isSuccess)
            val expenses = repository.observeExpenses(GROUP_ID).first()
            assertEquals(listOf("bill-1"), expenses.map { it.id })
            assertTrue(expenses.none { it.isPending })
            assertEquals(listOf("bill-1"), local.entities.value.map { it.id })
        }

    @Test
    fun `GIVEN synced bills the server no longer has WHEN downloading one group THEN removes none of them`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(
                entity(id = "bill-gone"),
                entity(
                    id = "bill-of-other-group",
                    groupId = OTHER_GROUP_ID,
                ),
            ),
            serverRows = listOf(dto(id = "bill-1")),
        )

        // When
        repository.fetchGroupExpenses(GROUP_ID).getOrThrow()()

        // Then
        assertTrue(local.goneFromServerCalls.isEmpty())
        assertEquals(
            setOf("bill-gone", "bill-of-other-group", "bill-1"),
            local.entities.value
                .map { it.id }
                .toSet(),
        )
    }

    @Test
    fun `GIVEN the server fails WHEN downloading one group THEN fails and changes nothing on the device`() = runTest {
        // Given
        prepareScenario(
            stored = listOf(entity(id = "bill-1")),
            serverRows = listOf(dto(id = "bill-2")),
            fetchError = IllegalStateException("server down"),
        )

        // When
        val result = repository.fetchGroupExpenses(GROUP_ID)
        result.getOrNull()?.invoke()

        // Then
        assertIs<IllegalStateException>(result.exceptionOrNull())
        assertTrue(local.goneFromServerCalls.isEmpty())
        assertEquals(listOf("bill-1"), local.entities.value.map { it.id })
    }

    @Test
    fun `GIVEN a live bill of the users group on the server WHEN fetching it THEN reads its group not deleted`() =
        runTest {
            // Given
            prepareScenario(
                serverRows = listOf(
                    dto(
                        id = "bill-1",
                        groupId = OTHER_GROUP_ID,
                    ),
                ),
            )

            // When
            val result = repository.fetchServerBill("bill-1")

            // Then
            assertEquals(
                StoredBill(
                    groupId = OTHER_GROUP_ID,
                    isDeleted = false,
                ),
                result.getOrThrow(),
            )
        }

    @Test
    fun `GIVEN a bill the server keeps deleted WHEN fetching it THEN reads it deleted in its group`() = runTest {
        // Given
        prepareScenario(
            serverRows = listOf(
                dto(
                    id = "bill-1",
                    isDeleted = true,
                ),
            ),
        )

        // When
        val result = repository.fetchServerBill("bill-1")

        // Then
        assertEquals(
            StoredBill(
                groupId = GROUP_ID,
                isDeleted = true,
            ),
            result.getOrThrow(),
        )
    }

    @Test
    fun `GIVEN the server answers nothing for the bill WHEN fetching it THEN reads no bill`() = runTest {
        // Given
        prepareScenario(serverRows = listOf(dto(id = "bill-2")))

        // When
        val result = repository.fetchServerBill("bill-1")

        // Then
        assertTrue(result.isSuccess)
        assertNull(result.getOrThrow())
    }

    @Test
    fun `GIVEN no internet WHEN fetching a bill from the server THEN fails`() = runTest {
        // Given
        prepareScenario(fetchError = IllegalStateException("offline"))

        // When
        val result = repository.fetchServerBill("bill-1")

        // Then
        assertIs<IllegalStateException>(result.exceptionOrNull())
    }

    private val newExpense = Expense(
        id = "bill-new",
        groupId = GROUP_ID,
        description = "Mercado",
        currency = GroupCurrency.BRL,
        amountMinor = 1_000L,
        splitMode = SplitMode.EQUAL,
        payers = listOf(
            ExpensePayer(
                memberId = "pierre",
                amountMinor = 1_000L,
            ),
        ),
        shares = listOf(
            ExpenseShare(
                memberId = "pierre",
                amountMinor = 500L,
                weight = 1L,
            ),
            ExpenseShare(
                memberId = "ana",
                amountMinor = 500L,
                weight = 1L,
            ),
        ),
        items = null,
        categoryId = null,
        spentAt = 5_000L,
        isPending = true,
        // Why: the version it is stored at, the createdAt the tests pass.
        updatedAt = 7_000L,
        updatedByMemberId = null,
    )

    private fun entity(
        id: String,
        splitMode: String = "equal",
        createdBy: String? = "user-1",
        pendingSync: Boolean = false,
        updatedAt: Long = 1L,
        isDeleted: Boolean = false,
        updatedBy: String? = null,
        groupId: String = GROUP_ID,
    ): ExpenseEntity = ExpenseEntity(
        id = id,
        groupId = groupId,
        createdBy = createdBy,
        description = "Mercado",
        currency = "BRL",
        amountMinor = 1_000L,
        splitMode = splitMode,
        payersJson = "[]",
        sharesJson = "[]",
        itemsJson = null,
        categoryId = null,
        spentAt = 5_000L,
        isDeleted = isDeleted,
        addedAt = 1L,
        updatedAt = updatedAt,
        updatedBy = updatedBy,
        pendingSync = pendingSync,
    )

    private fun dto(
        id: String,
        splitMode: String = "amount",
        groupId: String = GROUP_ID,
        isDeleted: Boolean = false,
    ): ExpenseDto = ExpenseDto(
        id = id,
        groupId = groupId,
        createdBy = "user-2",
        description = "Pizza",
        currency = "BRL",
        amountMinor = 9_000L,
        splitMode = splitMode,
        payers = listOf(
            ExpensePayerDto(
                memberId = "ana",
                amountMinor = 9_000L,
            ),
        ),
        shares = listOf(
            ExpenseShareDto(
                memberId = "ana",
                amountMinor = 9_000L,
                weight = 9_000L,
            ),
        ),
        items = null,
        categoryId = null,
        spentAt = 5_000L,
        isDeleted = isDeleted,
        addedAt = 2L,
        updatedAt = 9L,
        updatedBy = null,
    )

    private fun prepareScenario(
        stored: List<ExpenseEntity> = emptyList(),
        serverRows: List<ExpenseDto> = emptyList(),
        insertError: Throwable? = null,
        upsertError: Throwable? = null,
        fetchError: Throwable? = null,
        editors: Map<String, String> = emptyMap(),
    ) {
        local = FakeExpenseLocalDataSource(
            insertError = insertError,
            editors = editors,
            stored = stored,
        )
        remote = FakeExpenseRemoteDataSource(
            rows = serverRows,
            upsertError = upsertError,
            fetchError = fetchError,
        )
        repository = ExpenseRepositoryImpl(
            local = local,
            remote = remote,
            mapper = ExpenseMapperImpl(),
        )
    }

    private companion object {
        const val GROUP_ID = "group-1"
        const val OTHER_GROUP_ID = "group-2"
    }
}

// Why: Last-Write-Wins and the group checks are Room's, covered in core/provider/room; this one just stores rows.
private class FakeExpenseLocalDataSource(
    private val insertError: Throwable?,
    // Why: the member each bill's editor is in its group, which Room finds through group_member.
    private val editors: Map<String, String>,
    stored: List<ExpenseEntity>,
) : ExpenseLocalDataSource {
    val entities = MutableStateFlow(stored)
    val updates = mutableListOf<Pair<ExpenseEntity, Long>>()
    val deletions = mutableListOf<Pair<String, Long>>()
    val pendingOwners = mutableListOf<String>()
    val syncedVersions = mutableListOf<Pair<String, Long>>()
    val goneFromServerCalls = mutableListOf<Pair<String, Set<String>>>()

    override fun observeExpenses(groupId: String): Flow<List<ExpenseWithEditor>> = entities.map { list ->
        list.filter { it.groupId == groupId && !it.isDeleted }.map { ExpenseWithEditor(it, editors[it.id]) }
    }

    override fun observeAllExpenses(): Flow<List<ExpenseWithEditor>> = entities.map { list ->
        list.filter { !it.isDeleted }.map { ExpenseWithEditor(it, editors[it.id]) }
    }

    // Why: who takes part is Room's query, covered in core/provider/room; here every bill reads as the user's.
    override fun observeMyExpenses(limit: Int): Flow<List<ExpenseWithEditor>> = entities.map { list ->
        list.filter { !it.isDeleted }.take(limit).map { ExpenseWithEditor(it, editors[it.id]) }
    }

    override fun observeMyExpensesIn(
        groupIds: Set<String>,
        limit: Int,
    ): Flow<List<ExpenseWithEditor>> = entities.map { list ->
        list
            .filter { !it.isDeleted && it.groupId in groupIds }
            .take(limit)
            .map { ExpenseWithEditor(it, editors[it.id]) }
    }

    override fun observeExpense(id: String): Flow<ExpenseWithEditor?> = entities.map { list ->
        list.firstOrNull { it.id == id && !it.isDeleted }?.let { ExpenseWithEditor(it, editors[it.id]) }
    }

    override suspend fun findStoredBill(id: String): StoredBillRow? = entities.value.firstOrNull { it.id == id }?.let {
        StoredBillRow(
            groupId = it.groupId,
            isDeleted = it.isDeleted,
        )
    }

    override fun observePendingDeletionGroupIds(): Flow<List<String>> = entities.map { list ->
        list.filter { it.pendingSync && it.isDeleted }.map { it.groupId }
    }

    override fun observeHasPending(): Flow<Boolean> = entities.map { list -> list.any { it.pendingSync } }

    override fun observePendingVersions(): Flow<List<Long>> = entities.map { list ->
        list.filter { it.pendingSync }.map { it.updatedAt }.sorted()
    }

    override suspend fun getPendingExpenses(ownerUserId: String): List<ExpenseEntity> {
        pendingOwners += ownerUserId
        return entities.value.filter { it.pendingSync }
    }

    override suspend fun insertExpense(entity: ExpenseEntity) {
        insertError?.let { throw it }
        entities.update { it + entity }
    }

    override suspend fun updateExpense(
        entity: ExpenseEntity,
        now: Long,
    ) {
        val current = checkNotNull(entities.value.firstOrNull { it.id == entity.id && !it.isDeleted })
        updates += entity to now
        val updated = entity.copy(
            groupId = current.groupId,
            createdBy = current.createdBy,
            addedAt = current.addedAt,
            updatedAt = maxOf(now, current.updatedAt + 1),
            pendingSync = true,
        )
        entities.update { list -> list.map { if (it.id == entity.id) updated else it } }
    }

    override suspend fun markDeleted(
        id: String,
        now: Long,
    ) {
        val current = checkNotNull(entities.value.firstOrNull { it.id == id && !it.isDeleted })
        deletions += id to now
        val deleted = current.copy(
            isDeleted = true,
            updatedAt = maxOf(now, current.updatedAt + 1),
            pendingSync = true,
        )
        entities.update { list -> list.map { if (it.id == id) deleted else it } }
    }

    override suspend fun applyRemote(entities: List<ExpenseEntity>) {
        val ids = entities.map { it.id }.toSet()
        this.entities.update { list -> list.filterNot { it.id in ids } + entities }
    }

    override suspend fun markSynced(pushed: List<ExpenseEntity>) {
        syncedVersions += pushed.map { it.id to it.updatedAt }
        val versions = pushed.map { it.id to it.updatedAt }.toSet()
        entities.update { list ->
            list.map { if (it.id to it.updatedAt in versions) it.copy(pendingSync = false) else it }
        }
    }

    override suspend fun deleteGoneFromServer(
        ownerUserId: String,
        serverExpenseIds: Set<String>,
    ) {
        goneFromServerCalls += ownerUserId to serverExpenseIds
    }
}

private class FakeExpenseRemoteDataSource(
    private val rows: List<ExpenseDto>,
    private val upsertError: Throwable?,
    private val fetchError: Throwable?,
) : ExpenseRemoteDataSource {
    val upserted = mutableListOf<List<ExpenseDto>>()

    override suspend fun upsertExpenses(expenses: List<ExpenseDto>) {
        upsertError?.let { throw it }
        upserted += expenses
    }

    override suspend fun fetchExpenses(): List<ExpenseDto> {
        fetchError?.let { throw it }
        return rows
    }

    override suspend fun fetchExpenses(groupId: String): List<ExpenseDto> {
        fetchError?.let { throw it }
        return rows.filter { it.groupId == groupId }
    }

    override suspend fun fetchServerBill(id: String): ServerBillDto? {
        fetchError?.let { throw it }
        return rows.firstOrNull { it.id == id }?.let {
            ServerBillDto(
                groupId = it.groupId,
                isDeleted = it.isDeleted,
            )
        }
    }
}
