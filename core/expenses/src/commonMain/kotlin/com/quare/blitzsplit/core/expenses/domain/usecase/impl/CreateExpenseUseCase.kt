package com.quare.blitzsplit.core.expenses.domain.usecase.impl

import com.quare.blitzsplit.core.expenses.domain.model.BillItems
import com.quare.blitzsplit.core.expenses.domain.model.ExpensePayer
import com.quare.blitzsplit.core.expenses.domain.model.ExpenseRules
import com.quare.blitzsplit.core.expenses.domain.model.ExpenseShare
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.expenses.domain.repository.ExpenseRepository
import com.quare.blitzsplit.core.expenses.domain.usecase.CreateExpense
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.utils.CurrentTimeMillis
import kotlin.uuid.Uuid

// Why: the bill exists on the device right away, offline included, and counts in the balances from then on.
class CreateExpenseUseCase(
    private val repository: ExpenseRepository,
    private val currentTimeMillis: CurrentTimeMillis,
) : CreateExpense {
    override suspend fun invoke(
        groupId: String,
        description: String,
        amountMinor: Long,
        currency: GroupCurrency,
        payers: List<ExpensePayer>,
        splitMode: SplitMode,
        shares: List<ExpenseShare>,
        items: BillItems?,
        categoryId: String?,
        spentAt: Long,
    ): Result<String> {
        if (!ExpenseRules.isSplitValid(
                amountMinor = amountMinor,
                splitMode = splitMode,
                payers = payers,
                shares = shares,
                items = items,
            )
        ) {
            return Result.failure(IllegalArgumentException("The payers or the shares don't add up to the total"))
        }
        val id = Uuid.random().toString()
        val now = currentTimeMillis()
        return repository
            .createExpense(
                expense = pendingExpenseOf(
                    id = id,
                    groupId = groupId,
                    description = description,
                    amountMinor = amountMinor,
                    currency = currency,
                    payers = payers,
                    splitMode = splitMode,
                    shares = shares,
                    items = items,
                    categoryId = categoryId,
                    spentAt = spentAt,
                    now = now,
                ),
                createdAt = now,
            ).map { id }
    }
}
