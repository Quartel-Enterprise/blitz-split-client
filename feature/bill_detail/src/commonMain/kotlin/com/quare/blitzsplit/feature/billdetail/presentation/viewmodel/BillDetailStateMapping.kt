package com.quare.blitzsplit.feature.billdetail.presentation.viewmodel

import com.quare.blitzsplit.core.expenses.domain.model.BillDeletion
import com.quare.blitzsplit.core.expenses.domain.model.Expense
import com.quare.blitzsplit.core.expenses.domain.model.RelativeDay
import com.quare.blitzsplit.core.expenses.domain.model.SettledPairChange
import com.quare.blitzsplit.core.expenses.domain.usecase.UpdateExpense
import com.quare.blitzsplit.core.groups.domain.model.Group
import com.quare.blitzsplit.core.groups.domain.model.GroupMember
import com.quare.blitzsplit.core.groups.domain.model.Initials
import com.quare.blitzsplit.core.model.toImageUrl
import com.quare.blitzsplit.feature.billdetail.presentation.mapper.BillUndo
import com.quare.blitzsplit.feature.billdetail.presentation.mapper.myPartNoteOf
import com.quare.blitzsplit.feature.billdetail.presentation.mapper.payersOf
import com.quare.blitzsplit.feature.billdetail.presentation.mapper.rowsOf
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillDetailUiState
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillHistoryDay
import software.quare.loadable.Loadable
import software.quare.loadable.toLoaded
import software.quare.loadable.valueOrNull

internal fun BillDetailUiState.withBill(
    group: Group,
    expense: Expense,
    me: GroupMember?,
    spentDay: RelativeDay,
    deletionSettledPair: SettledPairChange?,
): BillDetailUiState {
    val membersById = group.members.associateBy { it.id }
    return copy(
        groupName = group.name,
        groupInitials = Initials.of(group.name),
        groupColor = group.color,
        groupPhotoUrl = group.photo?.toImageUrl(),
        currency = expense.currency,
        description = expense.description,
        totalMinor = expense.amountMinor,
        spentAt = expense.spentAt,
        spentDay = spentDay,
        payers = payersOf(
            group = group,
            expense = expense,
            membersById = membersById,
        ),
        categoryId = expense.categoryId,
        isPending = expense.isPending,
        myBalanceMinor = me?.id?.let(expense::balanceOf),
        myPartNote = me?.let {
            myPartNoteOf(
                expense = expense,
                me = it,
                membersById = membersById,
            )
        },
        splitMode = expense.splitMode,
        people = rowsOf(group, expense),
        // Why: the dialog says what deleting it changes as the bill is now, after a sync changed it.
        deletion = deletion?.let {
            BillDeletion.of(
                expense = expense,
                myMemberId = me?.id,
                settledPair = deletionSettledPair,
            )
        },
        isLoaded = true,
    )
}

internal suspend fun UpdateExpense.saveUndo(
    expenseId: String,
    groupId: String,
    undo: BillUndo,
): Result<Unit> = invoke(
    expenseId = expenseId,
    groupId = groupId,
    description = undo.description,
    amountMinor = undo.amountMinor,
    currency = undo.currency,
    payers = undo.payers,
    splitMode = undo.splitMode,
    shares = undo.shares,
    items = null,
    categoryId = undo.categoryId,
    spentAt = undo.spentAt,
)

internal fun BillDetailUiState.withDeletionAsked(
    expense: Expense,
    myMemberId: String?,
    settledPair: SettledPairChange?,
): BillDetailUiState = copy(
    deletion = BillDeletion.of(
        expense = expense,
        myMemberId = myMemberId,
        settledPair = settledPair,
    ),
)

internal fun BillDetailUiState.withDeleteFailed(): BillDetailUiState = copy(
    deletion = null,
    isDeleting = false,
)

internal fun BillDetailUiState.withHistoryShown(
    history: List<BillHistoryDay>,
    isLoading: Boolean,
    hasServerAnswered: Boolean,
): BillDetailUiState = copy(
    history = if (isLoading) Loadable.Loading else history.toLoaded(),
    isHistoryFromDeviceOnly = !hasServerAnswered,
)

// Why: the viewer goes on to the next attachment, else the one before, and closes after the last.
internal fun BillDetailUiState.findNextAttachmentIdAfterRemoving(attachmentId: String): String? {
    val tiles = attachments.valueOrNull() ?: return null
    val index = tiles.indexOfFirst { it.id == attachmentId }
    if (index < 0) return null
    return (tiles.getOrNull(index + 1) ?: tiles.getOrNull(index - 1))?.id
}

internal fun BillDetailUiState.canRemoveAttachment(attachmentId: String): Boolean {
    val tile = attachments.valueOrNull()?.firstOrNull { it.id == attachmentId } ?: return false
    return tile.canRemove && areActionsEnabled
}
