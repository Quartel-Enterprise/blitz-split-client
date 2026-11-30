package com.quare.blitzsplit.feature.splitbill.presentation.viewmodel

import com.quare.blitzsplit.core.model.GroupTab
import com.quare.blitzsplit.core.navigation.Navigator
import com.quare.blitzsplit.core.navigation.Route
import com.quare.blitzsplit.core.navigation.groupScreenIdOrNull
import com.quare.blitzsplit.core.navigation.isOverGroupScreen
import kotlinx.coroutines.flow.first

// Why: where "Rachar conta" and "Editar conta" go once closed, saved or deleted, only while still on top.
internal class SplitBillExits(
    private val navigator: Navigator,
    private val route: Route.SplitBill,
) {
    fun isOnTop(): Boolean = navigator.backStack.value.lastOrNull() == route

    // Why: "Mapa de categorias" from "Categoria" (9.0), over Rachar conta, which keeps what was typed.
    fun openCategoryMap() {
        if (isOnTop()) navigator.navigate(Route.CategoryMap)
    }

    /*
     * Why: "New payment method" from Paid with's "Add a payment method", over Rachar conta, which keeps what was typed;
     * the route it opened, or null while another screen covers the form.
     */
    fun openNewPayingMethod(): Route? {
        if (!isOnTop()) return null
        val form = Route.PayingMethod(
            methodId = null,
            isOverBill = true,
        )
        navigator.navigate(form)
        return form
    }

    // Why: returns once the screen opened over the form is gone, saved, cancelled or swiped away.
    suspend fun awaitClosed(route: Route) {
        navigator.backStack.first { route !in it }
    }

    /*
     * Why: the bill's group, its Despesas over Rachar conta, which keeps what was typed; says whether it opened. The
     * group's "Rachar conta" there comes back to this bill rather than opening a second one (GroupScreen).
     */
    fun openGroup(groupId: String): Boolean {
        if (!isOnTop()) return false
        navigator.navigate(
            Route.GroupDetail(
                groupId = groupId,
                joinedAs = null,
                tab = GroupTab.EXPENSES,
                isOverBill = true,
            ),
        )
        return true
    }

    fun isOverGroupScreen(groupId: String): Boolean = navigator.isOverGroupScreen(groupId)

    // Why: only while it is still on top: a native back (a swipe, the browser's) may have closed it.
    fun leave() {
        if (isOnTop()) navigator.navigateBack()
    }

    /*
     * Why: the bill was saved or deleted, or its group or the bill went: there is nothing left to save, so leaving
     * never asks "Discard changes?".
     */
    fun leaveSettled() {
        settle()
        leave()
    }

    private fun settle() {
        navigator.markUnsaved(route, false)
    }

    /*
     * Why: a new bill goes back to the group's screen it was split from (a tab, or its Estatísticas' empty "Rachar
     * conta", which sits over a tab), or opens its group's Despesas in its place: from the home, or once another
     * group was picked.
     */
    fun leaveToBillGroup(groupId: String) {
        if (!isOnTop()) return
        settle()
        if (isBackOnGroupScreen(groupId)) {
            navigator.navigateBack()
        } else {
            navigator.replaceTop(Route.GroupDetail.expensesOf(groupId))
        }
    }

    /*
     * Why: whether leaveToBillGroup lands on the group's screen, not on its Estatísticas: only its Despesas asks
     * "Ensinar ao mapa?", and the group's ViewModel knows which tab is picked.
     */
    fun isLandingOnGroup(groupId: String): Boolean {
        if (!isOnTop()) return false
        return !isBackOnGroupScreen(groupId) || belowOrNull() is Route.GroupDetail
    }

    private fun isBackOnGroupScreen(groupId: String): Boolean {
        val below = belowOrNull() ?: return false
        return groupScreenIdOrNull(below) == groupId || below == Route.GroupStats(groupId)
    }

    private fun belowOrNull(): Route? {
        val stack = navigator.backStack.value
        return stack.getOrNull(stack.lastIndex - 1)
    }

    // Why: back past "Conta", which would show a bill that is gone, to what opened it (Despesas do grupo, Início).
    fun leaveToGroup() {
        if (!isOnTop()) return
        settle()
        val stack = navigator.backStack.value
        val detailIndex = stack.indexOfLast { it is Route.BillDetail && it.expenseId == route.expenseId }
        if (detailIndex > 0) navigator.popTo(detailIndex) else navigator.navigateBack()
    }
}
