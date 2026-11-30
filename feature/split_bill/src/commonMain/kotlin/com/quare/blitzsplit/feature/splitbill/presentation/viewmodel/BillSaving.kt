package com.quare.blitzsplit.feature.splitbill.presentation.viewmodel

import com.quare.blitzsplit.core.expenses.domain.model.BillDeletion
import com.quare.blitzsplit.core.expenses.domain.model.BillItems
import com.quare.blitzsplit.core.expenses.domain.model.CategoryTeachOffer
import com.quare.blitzsplit.core.expenses.domain.model.Expense
import com.quare.blitzsplit.core.expenses.domain.model.ExpensePayer
import com.quare.blitzsplit.core.expenses.domain.model.ExpenseShare
import com.quare.blitzsplit.core.expenses.domain.model.SettledPairChange
import com.quare.blitzsplit.core.expenses.domain.model.SplitEntry
import com.quare.blitzsplit.core.expenses.domain.usecase.CreateExpense
import com.quare.blitzsplit.core.expenses.domain.usecase.DeleteExpense
import com.quare.blitzsplit.core.expenses.domain.usecase.OfferCategoryTeach
import com.quare.blitzsplit.core.expenses.domain.usecase.UpdateExpense
import com.quare.blitzsplit.core.groups.domain.model.Group
import com.quare.blitzsplit.core.groups.domain.usecase.SaveSplitAsDefault
import com.quare.blitzsplit.core.support.domain.model.ReviewMoment
import com.quare.blitzsplit.core.support.domain.usecase.NoteReviewMoment
import com.quare.blitzsplit.feature.splitbill.presentation.model.BillPerson
import com.quare.blitzsplit.feature.splitbill.presentation.model.SplitBillUiAction
import com.quare.blitzsplit.feature.splitbill.presentation.model.SplitBillUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/*
 * Why: "Salvar" on a new bill, or on a duplicate, which is one: the form as typed, in the group it was opened for. A
 * new bill saved is a moment the app may ask for a review after; an edit is none.
 */
internal suspend fun CreateExpense.saveNew(
    state: SplitBillUiState,
    amountMinor: Long,
    payers: List<ExpensePayer>,
    shares: List<ExpenseShare>,
    noteReviewMoment: NoteReviewMoment,
): Result<String> = invoke(
    groupId = state.groupId,
    description = state.description,
    amountMinor = amountMinor,
    currency = state.currency,
    payers = payers,
    splitMode = state.split.mode.savedMode,
    shares = shares,
    items = state.split.items,
    categoryId = state.categoryIdToSave,
    spentAt = state.spentAt,
).onSuccess { noteReviewMoment(ReviewMoment.BillCreated) }

/*
 * Why: "Salvar" on "Editar conta": the form as typed, over the bill it was opened for. A bill whose only change is the
 * person's own "Paid with" stays as it was, so the group sees no edit of it. The items are compared with the bill's
 * own, since SplitBillInputs leaves them out: an item renamed keeps everyone's share, and would otherwise be lost.
 */
internal suspend fun UpdateExpense.saveEdit(
    expenseId: String,
    groupId: String,
    state: SplitBillUiState,
    amountMinor: Long,
    payers: List<ExpensePayer>,
    shares: List<ExpenseShare>,
    savedItems: BillItems?,
): Result<Unit> = if (state.isOnlyPaidWithChanged && state.split.items == savedItems) {
    Result.success(Unit)
} else {
    invoke(
        expenseId = expenseId,
        groupId = groupId,
        description = state.description,
        amountMinor = amountMinor,
        currency = state.currency,
        payers = payers,
        splitMode = state.split.mode.savedMode,
        shares = shares,
        items = state.split.items,
        categoryId = state.categoryIdToSave,
        spentAt = state.spentAt,
    )
}

// Why: a duplicate that keeps its original's category doesn't ask "Ensinar ao mapa?" again, which the original did.
internal fun SplitBillUiState.findTeachOfferUnlessKept(
    expenseId: String,
    keptCategoryId: String?,
): CategoryTeachOffer? = teachOfferOrNull(expenseId).takeUnless { categoryId == keptCategoryId }

internal fun SplitBillUiState.withGroupAndSplitShown(
    group: Group,
    people: List<BillPerson>,
    isAnotherGroup: Boolean,
    hasPickedSplit: Boolean,
    amountAnchor: Pair<Long, List<SplitEntry>>?,
    decimalSeparator: Char,
): SplitBillUiState {
    val state = if (isAnotherGroup) toStartInAnotherGroup() else this
    val shown = state.withGroupShown(
        group = group,
        people = people,
        decimalSeparator = decimalSeparator,
    )
    val withSplit = shown.withSplitAmong(
        people = people,
        defaultSplit = group.defaultSplit,
        followsDefault = !state.isEditing && !hasPickedSplit,
        decimalSeparator = decimalSeparator,
    )
    // Why: another currency converts the typed amount to its own minor unit, which the split must add up to.
    return withSplit
        .withItemsAmong(people)
        .withBillTotal(amountAnchor, decimalSeparator)
        .withSplitAsDefaultSettled()
        .withReceiptRequestSettled()
}

internal fun SplitBillUiState.withDeletionRefreshed(
    expense: Expense,
    meId: String?,
    settledPair: SettledPairChange?,
): SplitBillUiState = copy(
    deletion = deletion?.let {
        BillDeletion.of(
            expense = expense,
            myMemberId = meId,
            settledPair = settledPair,
        )
    },
)

internal fun SplitBillUiState.withDeletionAsked(
    expense: Expense,
    settledPair: SettledPairChange?,
): SplitBillUiState = copy(
    deletion = BillDeletion.of(
        expense = expense,
        myMemberId = meId,
        settledPair = settledPair,
    ),
)

internal class SplitBillPersistence(
    private val scope: CoroutineScope,
    private val uiState: MutableStateFlow<SplitBillUiState>,
    private val uiAction: MutableSharedFlow<SplitBillUiAction>,
    private val expenseId: String?,
    private val routeGroupId: String,
    private val createExpense: CreateExpense,
    private val updateExpense: UpdateExpense,
    private val deleteExpense: DeleteExpense,
    private val noteReviewMoment: NoteReviewMoment,
    private val paidWith: PaidWithPicking,
    private val receipt: ReceiptScanning,
    private val saveSplitAsDefault: SaveSplitAsDefault,
    private val tracking: SplitFormTracking,
    private val exits: SplitBillExits,
    private val offerCategoryTeach: OfferCategoryTeach,
) {
    fun save(
        state: SplitBillUiState,
        amountMinor: Long,
        shares: List<ExpenseShare>,
        editedExpense: Expense?,
        duplicatedCategoryId: String?,
    ) {
        val payers = state.payersToSave
        uiState.update { it.copy(isSaving = true) }
        scope.launch {
            val result = if (expenseId == null) {
                createExpense
                    .saveNew(
                        state = state,
                        amountMinor = amountMinor,
                        payers = payers,
                        shares = shares,
                        noteReviewMoment = noteReviewMoment,
                    ).map { id ->
                        paidWith.saveTo(id, state)
                        receipt.attachTo(id, state)
                        saveSplitAsDefault.saveOf(state)
                        state.findTeachOfferUnlessKept(id, duplicatedCategoryId)
                    }
            } else {
                updateExpense
                    .saveEdit(
                        expenseId = expenseId,
                        groupId = routeGroupId,
                        state = state,
                        amountMinor = amountMinor,
                        payers = payers,
                        shares = shares,
                        savedItems = editedExpense?.items,
                    ).onSuccess { paidWith.saveTo(expenseId, state) }
                    .map { null }
            }
            result
                .onSuccess { teachOffer ->
                    tracking.trackSaved(
                        state = state,
                        isNew = expenseId == null,
                        payers = payers.size,
                    )
                    // Why: "Ensinar ao mapa?" (9.3e) only on the group the bill lands on, never later.
                    if (expenseId == null && exits.isLandingOnGroup(state.groupId)) {
                        teachOffer?.let(offerCategoryTeach::invoke)
                    }
                    if (expenseId == null) exits.leaveToBillGroup(state.groupId) else exits.leaveSettled()
                }.onFailure {
                    uiState.update { it.copy(isSaving = false) }
                    uiAction.emit(SplitBillUiAction.ShowSaveError)
                }
        }
    }

    fun delete(
        isBillMissing: () -> Boolean,
        onBillGone: () -> Unit,
    ) {
        val id = expenseId ?: return
        val state = uiState.value
        if (state.deletion == null || state.isDeleting) return
        uiState.update { it.copy(isDeleting = true) }
        scope.launch {
            deleteExpense(id)
                .onSuccess { exits.leaveToGroup() }
                .onFailure {
                    uiState.update {
                        it.copy(
                            deletion = null,
                            isDeleting = false,
                        )
                    }
                    // Why: a sync deleted it meanwhile, so the form would edit a bill that is gone.
                    if (isBillMissing()) onBillGone() else uiAction.emit(SplitBillUiAction.ShowDeleteError)
                }
        }
    }
}
