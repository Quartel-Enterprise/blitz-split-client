@file:JsExport

package com.quare.blitzsplit.shared.bridge

import com.quare.blitzsplit.core.model.ExpensePeriod
import com.quare.blitzsplit.core.navigation.Route
import com.quare.blitzsplit.core.presentation.bridge.FlowWatcher
import com.quare.blitzsplit.core.presentation.bridge.ViewModelHolder
import com.quare.blitzsplit.feature.groups.presentation.model.AllExpensesUiAction
import com.quare.blitzsplit.feature.groups.presentation.model.AllExpensesUiEvent
import com.quare.blitzsplit.feature.groups.presentation.model.ExpenseSort
import com.quare.blitzsplit.feature.groups.presentation.model.ShareFilter
import com.quare.blitzsplit.feature.groups.presentation.viewmodel.AllExpensesViewModel
import kotlinx.coroutines.flow.map
import org.koin.core.parameter.parametersOf
import org.koin.mp.KoinPlatform

// Why: "Todas as despesas", the bills by day as Início draws them, read a page at a time.
// Why: a group the Group filter offers, with its rounded square.
class JsFilterGroupOption(
    val id: String,
    val name: String,
    val initials: String,
    val color: String,
    val photoUrl: String?,
)

// Why: a person Who paid offers; isMe is the user, whom the page calls "You".
class JsFilterPayerOption(
    val key: String,
    val name: String,
    val isMe: Boolean,
    val initials: String,
    val color: String,
    val photoUrl: String?,
)

class JsAllExpensesState(
    val days: Array<JsHomeBillDay>,
    // Why: sorted by amount the one entry of days has no day to write.
    val showsDayHeadings: Boolean,
    val query: String,
    val groupIds: Array<String>,
    val categoryIds: Array<String>,
    // Why: ExpensePeriod's name ("ALL", "THIS_MONTH", "CUSTOM"…), with CUSTOM's days (noon of each) once picked.
    val period: String,
    val customStartMillis: Double?,
    val customEndMillis: Double?,
    // Why: AllExpensesFilter's names in the order the row draws its chips ("SORT", "GROUP"…).
    val filterOrder: Array<String>,
    // Why: ShareFilter's and ExpenseSort's names: "ALL", "TO_RECEIVE", "LARGEST"…
    val share: String,
    // Why: the people Who paid picked (JsFilterPayerOption.key); none: anyone.
    val payerKeys: Array<String>,
    val sort: String,
    val isFiltering: Boolean,
    val groupOptions: Array<JsFilterGroupOption>,
    val categoryOptions: Array<JsCategory>,
    val payerOptions: Array<JsFilterPayerOption>,
    val showsNoResults: Boolean,
    val showsSkeleton: Boolean,
    val showsEmpty: Boolean,
    val showsMoreSkeleton: Boolean,
    // Why: more bills are on the device; the list's end coming into view asks for them (loadMore).
    val hasMore: Boolean,
    val billToDelete: JsBillDeletion?,
    val isDeletingBill: Boolean,
    // Why: the sidebar's tab: "home", or the tab of the group whose "See all" opened it.
    val homeTab: String,
)

class AllExpensesPresenter(
    route: JsRoute,
) {
    private val allExpensesRoute = route.route as Route.AllExpenses
    private val holder = ViewModelHolder(AllExpensesViewModel::class) {
        KoinPlatform.getKoin().get { parametersOf(allExpensesRoute) }
    }
    private val viewModel get() = holder.viewModel

    // Why: a bill's ⋮, the row's right click too.
    val billMenu: JsBillMenu = JsBillMenu { event -> viewModel.onEvent(event) }

    fun observeState(onChange: (JsAllExpensesState) -> Unit): JsWatch {
        val states = viewModel.uiState.map { state ->
            JsAllExpensesState(
                days = state.days.map(::toJsHomeBillDay).toTypedArray(),
                showsDayHeadings = state.showsDayHeadings,
                query = state.filters.query,
                groupIds = state.filters.groupIds.toTypedArray(),
                categoryIds = state.filters.categoryIds.toTypedArray(),
                period = state.filters.period.name,
                customStartMillis = state.filters.customStartMillis?.toDouble(),
                customEndMillis = state.filters.customEndMillis?.toDouble(),
                filterOrder = state.filterOrder.map { it.name }.toTypedArray(),
                share = state.filters.share.name,
                payerKeys = state.filters.payerKeys.toTypedArray(),
                sort = state.filters.sort.name,
                isFiltering = state.filters.isFiltering,
                groupOptions = state.groupOptions
                    .map {
                        JsFilterGroupOption(
                            id = it.id,
                            name = it.name,
                            initials = it.initials,
                            color = it.color.code,
                            photoUrl = it.photoUrl,
                        )
                    }.toTypedArray(),
                categoryOptions = state.categoryOptions.map(::toJsCategory).toTypedArray(),
                payerOptions = state.payerOptions
                    .map {
                        JsFilterPayerOption(
                            key = it.key,
                            name = it.name,
                            isMe = it.isMe,
                            initials = it.face.initials,
                            color = it.face.color.code,
                            photoUrl = it.face.photoUrl,
                        )
                    }.toTypedArray(),
                showsNoResults = state.showsNoResults,
                showsSkeleton = state.showsSkeleton,
                showsEmpty = state.showsEmpty,
                showsMoreSkeleton = state.showsMoreSkeleton,
                hasMore = state.hasMore,
                billToDelete = state.billToDelete?.let(::toJsBillDeletion),
                isDeletingBill = state.isDeletingBill,
                homeTab = toJsHomeTab(state.homeTab),
            )
        }
        val watch = FlowWatcher(states).observe(onChange)
        return JsWatch(watch::cancel)
    }

    // Why: "bill-delete-error", a toast in the page's words.
    fun observeActions(onAction: (String) -> Unit): JsWatch {
        val actions = viewModel.uiAction.map { action ->
            when (action) {
                AllExpensesUiAction.ShowBillDeleteError -> "bill-delete-error"
            }
        }
        val watch = FlowWatcher(actions).observe(onAction)
        return JsWatch(watch::cancel)
    }

    fun back() {
        viewModel.onEvent(AllExpensesUiEvent.OnBackClicked)
    }

    fun openBill(
        groupId: String,
        expenseId: String,
    ) {
        viewModel.onEvent(AllExpensesUiEvent.OnBillClicked(groupId, expenseId))
    }

    // Why: the list's end came into view; the ViewModel reads the next page once.
    fun loadMore() {
        viewModel.onEvent(AllExpensesUiEvent.OnEndReached)
    }

    fun search(query: String) {
        viewModel.onEvent(AllExpensesUiEvent.OnQueryChanged(query))
    }

    fun toggleGroup(groupId: String) {
        viewModel.onEvent(AllExpensesUiEvent.OnGroupToggled(groupId))
    }

    fun toggleCategory(categoryId: String) {
        viewModel.onEvent(AllExpensesUiEvent.OnCategoryToggled(categoryId))
    }

    // Why: by ShareFilter's and ExpenseSort's names, as the state sends them.
    fun pickShare(share: String) {
        viewModel.onEvent(AllExpensesUiEvent.OnShareFilterPicked(ShareFilter.valueOf(share)))
    }

    // Why: by ExpensePeriod's name; "CUSTOM" only switches back to days already picked.
    fun pickPeriod(period: String) {
        viewModel.onEvent(AllExpensesUiEvent.OnPeriodPicked(ExpensePeriod.valueOf(period)))
    }

    fun pickCustomPeriod(
        startMillis: Double,
        endMillis: Double,
    ) {
        viewModel.onEvent(AllExpensesUiEvent.OnCustomPeriodPicked(startMillis.toLong(), endMillis.toLong()))
    }

    fun togglePayer(key: String) {
        viewModel.onEvent(AllExpensesUiEvent.OnPayerToggled(key))
    }

    // Why: Who paid's "Anyone".
    fun pickAnyPayer() {
        viewModel.onEvent(AllExpensesUiEvent.OnAnyPayerPicked)
    }

    fun pickSort(sort: String) {
        viewModel.onEvent(AllExpensesUiEvent.OnSortPicked(ExpenseSort.valueOf(sort)))
    }

    fun clearFilters() {
        viewModel.onEvent(AllExpensesUiEvent.OnClearFiltersClicked)
    }

    fun dispose() {
        holder.clear()
    }
}
