package com.quare.blitzsplit.feature.billdetail.presentation.viewmodel

import com.quare.blitzsplit.core.expenses.domain.model.SharedBill
import com.quare.blitzsplit.core.expenses.domain.model.SpentDay
import com.quare.blitzsplit.feature.billdetail.presentation.mapper.payersOf
import com.quare.blitzsplit.feature.billdetail.presentation.mapper.peopleOf
import com.quare.blitzsplit.feature.billdetail.presentation.mapper.sharedTilesOf
import com.quare.blitzsplit.feature.billdetail.presentation.mapper.threadsOf
import com.quare.blitzsplit.feature.billdetail.presentation.model.SharedBillStatus
import com.quare.blitzsplit.feature.billdetail.presentation.model.SharedBillUiState
import kotlinx.datetime.TimeZone

internal fun SharedBillUiState.withOpenBill(
    bill: SharedBill.Open,
    nowMillis: Long,
    timeZone: TimeZone,
): SharedBillUiState = copy(
    status = SharedBillStatus.OPEN,
    groupName = bill.groupName,
    currency = bill.currency,
    description = bill.description,
    totalMinor = bill.amountMinor,
    spentAt = bill.spentAt,
    spentDay = SpentDay.relativeDayOf(
        epochMillis = bill.spentAt,
        nowMillis = nowMillis,
        timeZone = timeZone,
    ),
    categoryId = bill.categoryId,
    splitMode = bill.splitMode,
    payers = payersOf(bill),
    people = peopleOf(bill),
    attachments = sharedTilesOf(
        attachments = bill.attachments,
        nowMillis = nowMillis,
        timeZone = timeZone,
    ),
    viewedAttachmentId = viewedAttachmentId?.takeIf { id -> bill.attachments.any { it.id == id } },
    threads = threadsOf(
        comments = bill.comments,
        members = emptyList(),
        nowMillis = nowMillis,
        timeZone = timeZone,
    ),
)
