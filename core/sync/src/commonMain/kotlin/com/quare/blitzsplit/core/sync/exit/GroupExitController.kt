package com.quare.blitzsplit.core.sync.exit

import com.quare.blitzsplit.core.expenses.domain.model.Debt
import com.quare.blitzsplit.core.expenses.domain.model.DebtRow
import com.quare.blitzsplit.core.expenses.domain.model.GroupDeletedNotice
import com.quare.blitzsplit.core.expenses.domain.model.GroupExitDialog
import com.quare.blitzsplit.core.expenses.domain.model.GroupExitState
import com.quare.blitzsplit.core.expenses.domain.model.debtRowOf
import com.quare.blitzsplit.core.expenses.domain.model.openDebts
import com.quare.blitzsplit.core.groups.domain.model.GroupExitOutcome
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.sync.domain.usecase.DeleteGroup
import com.quare.blitzsplit.core.sync.domain.usecase.LeaveGroup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/*
 * Why: "Sair do grupo" and "Apagar grupo" ask the same and end the same from the group's ⋮ menu and from a row of the
 * home: the dialog each opens, kept up to date while a sync changes the balances, and the server's answer. The screen
 * says where "Acertar" and "Ver saldos" go, what follows a group that left (onExited) and how leaving fails. Deleting
 * doesn't wait for the server: the group leaves at once, and Grupos or Início say if it comes back (DeleteGroup).
 */
class GroupExitController(
    private val leaveGroup: LeaveGroup,
    private val deleteGroup: DeleteGroup,
    private val scope: CoroutineScope,
    private val openRegisterPayment: (
        groupId: String,
        fromMemberId: String,
        toMemberId: String,
        currency: GroupCurrency,
    ) -> Unit,
    private val openBalances: (groupId: String) -> Unit,
    private val onExited: () -> Unit,
    private val showLeaveError: suspend () -> Unit,
) {
    val state: StateFlow<GroupExitState>
        field = MutableStateFlow(GroupExitState.idle)

    private var target: GroupExitTarget? = null

    fun setOnline(isOnline: Boolean) {
        state.update { it.copy(isOnline = isOnline) }
    }

    /*
     * Why: a blocked dialog lists what is still open, which a sync may change while it shows; the one that follows
     * has_balance brings the bill or payment the device didn't have yet. A group gone from the device closes its
     * dialog, unless the server is still answering for it.
     */
    fun update(target: GroupExitTarget?) {
        this.target = target
        state.update { state ->
            when {
                target == null -> if (state.isRunning) state else state.copy(dialog = null)

                state.dialog is GroupExitDialog.LeaveBlocked -> state.copy(
                    dialog =
                        blockedDialogOrNull(isDelete = false) ?: state.dialog,
                )

                state.dialog is GroupExitDialog.DeleteBlocked -> state.copy(
                    dialog =
                        blockedDialogOrNull(isDelete = true) ?: state.dialog,
                )

                else -> state
            }
        }
    }

    // Why: "Sair do grupo" asks first, or says what is still open; offline it does nothing, as the menu shows.
    fun askToLeave() {
        if (!state.value.canLeaveOrDelete) return
        val target = target ?: return
        val group = target.group
        val meId = target.meIdOrNull() ?: return
        val dialog = if (target.debtsOf(meId).isEmpty()) {
            GroupExitDialog.ConfirmLeave(
                groupName = group.name,
                otherMemberCount = group.members.size - 1,
                deletesGroup = group.members.none { !it.isMe && it.hasJoined },
            )
        } else {
            leaveBlockedOf(target, meId)
        }
        state.update { it.copy(dialog = dialog) }
    }

    // Why: "Apagar grupo", by any member, asks first once nobody owes anything, or says who still does.
    fun askToDelete() {
        if (!state.value.canLeaveOrDelete) return
        val target = target ?: return
        val dialog = if (target.balances.openDebts.isEmpty()) {
            GroupExitDialog.ConfirmDelete(
                groupName = target.group.name,
                billCount = target.billCount,
                memberCount = target.group.members.size,
            )
        } else {
            deleteBlockedOf(target)
        }
        state.update { it.copy(dialog = dialog) }
    }

    // Why: the dialog's main button: "Sair" asks the server, "Apagar para todos" hands the group over to it at once.
    fun confirm() {
        val current = state.value
        if (current.isRunning) return
        val target = target ?: return
        when (val dialog = current.dialog) {
            null -> Unit

            is GroupExitDialog.LeaveBlocked -> {
                dismiss()
                if (dialog.canSettle) settle(target) else openBalances(target.group.id)
            }

            is GroupExitDialog.DeleteBlocked -> {
                dismiss()
                openBalances(target.group.id)
            }

            is GroupExitDialog.ConfirmLeave -> leave(target)

            is GroupExitDialog.ConfirmDelete -> delete(target)
        }
    }

    // Why: which dialog is open and can still be answered: null while none is open or a request runs.
    fun findAnswerableDialog(): GroupExitDialogKind? {
        val current = state.value
        if (current.isRunning) return null
        return when (current.dialog) {
            null -> null
            is GroupExitDialog.LeaveBlocked -> GroupExitDialogKind.LEAVE_BLOCKED
            is GroupExitDialog.ConfirmLeave -> GroupExitDialogKind.CONFIRM_LEAVE
            is GroupExitDialog.DeleteBlocked -> GroupExitDialogKind.DELETE_BLOCKED
            is GroupExitDialog.ConfirmDelete -> GroupExitDialogKind.CONFIRM_DELETE
        }
    }

    // Why: a request in flight can't be called back, so the dialog stays until the server answers.
    fun dismiss() {
        state.update { if (it.isRunning) it else it.copy(dialog = null) }
    }

    // Why: "Grupo apagado", which replaces any dialog, for a group someone else deleted while it was open.
    fun showDeletedNotice(notice: GroupDeletedNotice) {
        state.update {
            it.copy(
                dialog = null,
                deletedNotice = notice,
            )
        }
    }

    fun clearDeletedNotice() {
        state.update { it.copy(deletedNotice = null) }
    }

    // Why: "Acertar": this person pays whoever they owe the most.
    private fun settle(target: GroupExitTarget) {
        val meId = target.meIdOrNull() ?: return
        // Why: the first currency (the group's default) this person owes in; each is paid on its own.
        val (currency, balances) = target.balances.firstOrNull {
            // Why: a currency this version doesn't know takes no new payment (see `GroupCurrency.fromCode`).
            it.currency.isKnown && it.balances.findLargestCreditorOrNull(meId) != null
        } ?: return
        val creditorId = balances.findLargestCreditorOrNull(meId) ?: return
        openRegisterPayment(target.group.id, meId, creditorId, currency)
    }

    // Why: the screen moves on first, so the group leaving what it observes right after never closes it a second time.
    private fun delete(target: GroupExitTarget) {
        onExited()
        state.update { it.copy(dialog = null) }
        deleteGroup(target.group.id, target.group.name)
    }

    private fun leave(target: GroupExitTarget) {
        state.update { it.copy(isRunning = true) }
        val groupId = target.group.id
        scope.launch {
            leaveGroup(groupId)
                .onSuccess { outcome ->
                    when (outcome) {
                        // Why: the group already left the device.
                        GroupExitOutcome.DONE -> {
                            onExited()
                            state.update {
                                it.copy(
                                    isRunning = false,
                                    dialog = null,
                                )
                            }
                        }

                        // Why: a bill or payment this device didn't have yet; the sync just brought it.
                        GroupExitOutcome.HAS_BALANCE -> state.update {
                            it.copy(
                                isRunning = false,
                                dialog = blockedDialogOrNull(isDelete = false),
                            )
                        }
                    }
                }.onFailure {
                    state.update {
                        it.copy(
                            isRunning = false,
                            dialog = null,
                        )
                    }
                    showLeaveError()
                }
        }
    }

    private fun blockedDialogOrNull(isDelete: Boolean): GroupExitDialog? {
        val target = target ?: return null
        return if (isDelete) {
            deleteBlockedOf(target)
        } else {
            target.meIdOrNull()?.let { leaveBlockedOf(target, it) }
        }
    }

    private fun leaveBlockedOf(
        target: GroupExitTarget,
        meId: String,
    ): GroupExitDialog.LeaveBlocked {
        val myDebts = target.debtsOf(meId).sortedBy { (_, debt) -> debt.fromMemberId != meId }
        return GroupExitDialog.LeaveBlocked(
            groupName = target.group.name,
            debts = myDebts.map { (currency, debt) ->
                target.rowOf(
                    currency = currency,
                    debt = debt,
                    meId = meId,
                )
            },
            // Why: a currency this version doesn't know takes no new payment, so it offers Ver saldos instead.
            canSettle = myDebts.any { (currency, debt) -> currency.isKnown && debt.fromMemberId == meId },
        )
    }

    private fun deleteBlockedOf(target: GroupExitTarget): GroupExitDialog.DeleteBlocked = GroupExitDialog.DeleteBlocked(
        groupName = target.group.name,
        debts = target.balances.openDebts.map { (currency, debt) ->
            target.rowOf(
                currency = currency,
                debt = debt,
                meId = target.meIdOrNull(),
            )
        },
    )

    private fun GroupExitTarget.debtsOf(meId: String): List<Pair<GroupCurrency, Debt>> =
        balances.openDebts.filter { (_, debt) -> debt.fromMemberId == meId || debt.toMemberId == meId }

    private fun GroupExitTarget.rowOf(
        currency: GroupCurrency,
        debt: Debt,
        meId: String?,
    ): DebtRow = debtRowOf(
        debt = debt,
        currency = currency,
        group = group,
        meId = meId,
        balances = balances
            .first {
                it.currency ==
                    currency
            }.balances,
    )

    private fun GroupExitTarget.meIdOrNull(): String? = group.members.firstOrNull { it.isMe }?.id
}
