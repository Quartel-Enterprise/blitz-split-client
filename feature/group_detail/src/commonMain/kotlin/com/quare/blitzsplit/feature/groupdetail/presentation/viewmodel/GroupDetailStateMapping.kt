package com.quare.blitzsplit.feature.groupdetail.presentation.viewmodel

import com.quare.blitzsplit.core.expenses.domain.model.CategoryTree
import com.quare.blitzsplit.core.expenses.domain.model.CurrencyBalances
import com.quare.blitzsplit.core.expenses.domain.model.DebtSimplificationSummary
import com.quare.blitzsplit.core.expenses.domain.model.Expense
import com.quare.blitzsplit.core.expenses.domain.model.Settlement
import com.quare.blitzsplit.core.expenses.domain.model.SpentDay
import com.quare.blitzsplit.core.expenses.domain.model.debtRowOf
import com.quare.blitzsplit.core.expenses.domain.model.findSelected
import com.quare.blitzsplit.core.expenses.domain.model.hasBills
import com.quare.blitzsplit.core.groups.domain.model.Group
import com.quare.blitzsplit.core.groups.domain.model.PayerOrder
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.feature.groupdetail.presentation.model.ExpenseDay
import com.quare.blitzsplit.feature.groupdetail.presentation.model.GroupDetailUiState
import com.quare.blitzsplit.feature.groupdetail.presentation.model.PaymentRow
import com.quare.blitzsplit.feature.groupdetail.presentation.model.ReminderBanner
import kotlinx.datetime.TimeZone

internal fun GroupDetailUiState.withGroupData(
    group: Group,
    expenses: List<Expense>,
    settlements: List<Settlement>,
    byCurrency: List<CurrencyBalances>,
    pickedCurrency: GroupCurrency?,
    isPinned: Boolean,
    categoryTree: CategoryTree,
    nowMillis: Long,
    timeZone: TimeZone,
): GroupDetailUiState {
    val namesById = group.members.associate { it.id to it.name }
    val meId = group.members.firstOrNull { it.isMe }?.id
    // Why: the pairs of the currency picked; each other currency is another chip, never added to it.
    val shown = byCurrency.findSelected(pickedCurrency)
    val balances = shown?.balances
    val (mine, others) = balances?.debts.orEmpty().partition { it.fromMemberId == meId || it.toMemberId == meId }
    val payerOrder = PayerOrder(group.members)
    val entries =
        expenses.map {
            it.spentAt to
                expenseRowOf(
                    expense = it,
                    namesById = namesById,
                    meId = meId,
                    payerOrder = payerOrder,
                    categoryTree = categoryTree,
                )
        } +
            settlements.map {
                it.paidAt to paymentRowOf(
                    settlement = it,
                    namesById = namesById,
                    meId = meId,
                    paidDay = SpentDay.relativeDayOf(
                        epochMillis = it.paidAt,
                        nowMillis = nowMillis,
                        timeZone = timeZone,
                    ),
                )
            }
    val days = entries
        .sortedByDescending { (time, _) -> time }
        .groupBy { (time, _) -> SpentDay.dateOf(time, timeZone) }
        .map { (date, dayEntries) ->
            ExpenseDay(
                dayStartMillis = SpentDay.startOf(date, timeZone),
                relativeDay = SpentDay.relativeDayOf(
                    date = date,
                    nowMillis = nowMillis,
                    timeZone = timeZone,
                ),
                entries = dayEntries.map { (_, entry) -> entry },
            )
        }
    return copy(
        header = groupHeaderOf(
            group = group,
            balances = byCurrency,
            pickedCurrency = pickedCurrency,
            isPinned = isPinned,
            isCopyWhole = !awaitsFullSync,
        ),
        days = days,
        // Why: the payment as it is now; one someone else undid meanwhile has nothing left to show or delete.
        paymentToView = paymentToView?.let { target -> findPaymentRowOrNull(days, target.id) },
        paymentToDelete = paymentToDelete?.let { asked -> findPaymentRowOrNull(days, asked.id) },
        // Why: what this person owes comes first, then what they're owed.
        myDebts = mine
            .sortedBy { debt -> debt.fromMemberId != meId }
            .mapNotNull { debt ->
                shown?.let {
                    debtRowOf(
                        debt = debt,
                        currency = it.currency,
                        group = group,
                        meId = meId,
                        balances = it.balances,
                    )
                }
            },
        otherDebts = others.mapNotNull { debt ->
            shown?.let {
                debtRowOf(
                    debt = debt,
                    currency = it.currency,
                    group = group,
                    meId = meId,
                    balances = it.balances,
                )
            }
        },
        hasBills = byCurrency.hasBills,
        reminderBanner = ReminderBanner.of(
            group = group,
            byCurrency = byCurrency,
            meId = meId,
            nowMillis = nowMillis,
            timeZone = timeZone,
        ),
        reminder = group.reminder.takeIf { it.isEnabled },
        simplification = balances?.let(DebtSimplificationSummary::ofOrNull),
        isLoaded = true,
    )
}

internal fun findPaymentRowOrNull(
    days: List<ExpenseDay>,
    paymentId: String,
): PaymentRow? = days
    .asSequence()
    .flatMap { it.entries.asSequence() }
    .filterIsInstance<PaymentRow>()
    .firstOrNull { it.id == paymentId }
