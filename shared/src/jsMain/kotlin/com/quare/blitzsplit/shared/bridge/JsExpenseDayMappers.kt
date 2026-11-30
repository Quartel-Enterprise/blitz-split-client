package com.quare.blitzsplit.shared.bridge

import com.quare.blitzsplit.feature.groupdetail.presentation.model.DayEntry
import com.quare.blitzsplit.feature.groupdetail.presentation.model.ExpenseDay
import com.quare.blitzsplit.feature.groupdetail.presentation.model.ExpenseRow
import com.quare.blitzsplit.feature.groupdetail.presentation.model.PaymentRow

internal fun toJsExpenseDay(day: ExpenseDay): JsExpenseDay = JsExpenseDay(
    dayStartMillis = day.dayStartMillis.toDouble(),
    relativeDay = toJsRelativeDay(day.relativeDay),
    entries = day.entries.map(::toJsDayEntry).toTypedArray(),
)

private fun toJsDayEntry(entry: DayEntry): JsDayEntry = JsDayEntry(
    id = entry.id,
    expense = (entry as? ExpenseRow)?.let(::toJsExpenseRow),
    payment = (entry as? PaymentRow)?.let(::toJsPaymentRow),
)

private fun toJsExpenseRow(row: ExpenseRow): JsExpenseRow = JsExpenseRow(
    id = row.id,
    description = row.description,
    spentAt = row.spentAt.toDouble(),
    payers = row.payers
        .map {
            JsExpenseRowPayer(
                name = it.name,
                isMe = it.isMe,
            )
        }.toTypedArray(),
    totalMinor = row.totalMinor.toDouble(),
    currency = row.currency.code,
    fractionDigits = row.currency.fractionDigits,
    myBalanceMinor = row.myBalanceMinor?.toDouble(),
    category = toJsCategory(row.category),
    isPending = row.isPending,
)

internal fun toJsPaymentRow(row: PaymentRow): JsPaymentRow = JsPaymentRow(
    id = row.id,
    paidAt = row.paidAt.toDouble(),
    paidDay = toJsRelativeDay(row.paidDay),
    fromName = row.fromName,
    fromIsMe = row.fromIsMe,
    toName = row.toName,
    toIsMe = row.toIsMe,
    amountMinor = row.amountMinor.toDouble(),
    currency = row.currency.code,
    fractionDigits = row.currency.fractionDigits,
    method = row.method.code,
    isPending = row.isPending,
)
