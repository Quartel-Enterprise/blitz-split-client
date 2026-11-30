package com.quare.blitzsplit.core.navigation

import com.quare.blitzsplit.core.model.GroupTab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GroupTabsTest {
    private lateinit var navigator: BackStackNavigator

    @Test
    fun `GIVEN Convidar over the home WHEN opening the group on Membros THEN the group takes its place`() {
        // Given
        prepareScenario(Route.Groups, Route.Invite(GROUP_ID, isNewGroup = true))

        // When
        navigator.openGroup(
            from = Route.Invite(GROUP_ID, isNewGroup = true),
            groupId = GROUP_ID,
            tab = GroupTab.MEMBERS,
        )

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.MEMBERS,
                    isOverBill = false,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN Convidar over Despesas WHEN opening Despesas THEN goes back to it`() {
        // Given
        prepareScenario(
            routes = arrayOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                Route.Invite(GROUP_ID, isNewGroup = false),
            ),
        )

        // When
        navigator.openGroup(
            from = Route.Invite(GROUP_ID, isNewGroup = false),
            groupId = GROUP_ID,
            tab = GroupTab.EXPENSES,
        )

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN Convidar over Despesas just joined WHEN opening Despesas THEN goes back to it`() {
        // Given
        prepareScenario(
            routes = arrayOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = "Bruno",
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                Route.Invite(GROUP_ID, isNewGroup = false),
            ),
        )

        // When
        navigator.openGroup(
            from = Route.Invite(GROUP_ID, isNewGroup = false),
            groupId = GROUP_ID,
            tab = GroupTab.EXPENSES,
        )

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = "Bruno",
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN Convidar over Despesas WHEN opening Membros THEN puts the group on Membros in its place`() {
        // Given
        prepareScenario(
            routes = arrayOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                Route.Invite(GROUP_ID, isNewGroup = false),
            ),
        )

        // When
        navigator.openGroup(
            from = Route.Invite(GROUP_ID, isNewGroup = false),
            groupId = GROUP_ID,
            tab = GroupTab.MEMBERS,
        )

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.MEMBERS,
                    isOverBill = false,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN Convidar over Despesas WHEN opening Membros THEN the group below is never on top in between`() {
        // Given
        prepareScenario(
            routes = arrayOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                Route.Invite(GROUP_ID, isNewGroup = false),
            ),
        )
        val recording = StackRecordingNavigator(navigator)

        // When
        recording.openGroup(
            from = Route.Invite(GROUP_ID, isNewGroup = false),
            groupId = GROUP_ID,
            tab = GroupTab.MEMBERS,
        )

        // Then
        assertEquals(
            listOf(
                listOf(
                    Route.Groups,
                    Route.GroupDetail(
                        groupId = GROUP_ID,
                        joinedAs = null,
                        tab = GroupTab.MEMBERS,
                        isOverBill = false,
                    ),
                ),
            ),
            recording.stacks,
        )
    }

    @Test
    fun `GIVEN Convidar over the group opened on Membros WHEN opening Membros THEN goes back to it`() {
        // Given
        prepareScenario(
            routes = arrayOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.MEMBERS,
                    isOverBill = false,
                ),
                Route.Invite(GROUP_ID, isNewGroup = false),
            ),
        )

        // When
        navigator.openGroup(
            from = Route.Invite(GROUP_ID, isNewGroup = false),
            groupId = GROUP_ID,
            tab = GroupTab.MEMBERS,
        )

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.MEMBERS,
                    isOverBill = false,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN Convidar over the group opened over a bill WHEN opening Membros THEN keeps it over the bill`() {
        // Given
        val membersUnderBill = Route.GroupDetail(
            groupId = GROUP_ID,
            joinedAs = null,
            tab = GroupTab.MEMBERS,
            isOverBill = false,
        )
        val bill = Route.SplitBill.createNew(GROUP_ID)
        prepareScenario(
            routes = arrayOf(
                Route.Groups,
                membersUnderBill,
                bill,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = true,
                ),
                Route.Invite(GROUP_ID, isNewGroup = false),
            ),
        )

        // When
        navigator.openGroup(
            from = Route.Invite(GROUP_ID, isNewGroup = false),
            groupId = GROUP_ID,
            tab = GroupTab.MEMBERS,
        )

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                membersUnderBill,
                bill,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.MEMBERS,
                    isOverBill = true,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN Convidar over another group WHEN opening the group THEN takes the place of Convidar`() {
        // Given
        prepareScenario(
            routes = arrayOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = OTHER_GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                Route.Invite(GROUP_ID, isNewGroup = false),
            ),
        )

        // When
        navigator.openGroup(
            from = Route.Invite(GROUP_ID, isNewGroup = false),
            groupId = GROUP_ID,
            tab = GroupTab.EXPENSES,
        )

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = OTHER_GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN the screen no longer on top WHEN opening the group THEN keeps the back stack`() {
        // Given
        prepareScenario(
            Route.Groups,
            Route.GroupDetail(
                groupId = GROUP_ID,
                joinedAs = null,
                tab = GroupTab.EXPENSES,
                isOverBill = false,
            ),
        )

        // When
        navigator.openGroup(
            from = Route.Invite(GROUP_ID, isNewGroup = false),
            groupId = GROUP_ID,
            tab = GroupTab.MEMBERS,
        )

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN the group screen WHEN reading its group THEN is the group`() {
        // Given
        val route = Route.GroupDetail(
            groupId = GROUP_ID,
            joinedAs = null,
            tab = GroupTab.BALANCES,
            isOverBill = false,
        )

        // When
        val groupId = groupScreenIdOrNull(route)

        // Then
        assertEquals(GROUP_ID, groupId)
    }

    @Test
    fun `GIVEN another screen of the group WHEN reading its group THEN is null`() {
        // Given
        val route = Route.Invite(GROUP_ID, isNewGroup = false)

        // When
        val groupId = groupScreenIdOrNull(route)

        // Then
        assertNull(groupId)
    }

    @Test
    fun `GIVEN a bill opened from All expenses over the group WHEN asking whether it is over the group THEN is not`() {
        // Given
        prepareScenario(
            routes = arrayOf(
                Route.Home,
                Route.GroupDetail.expensesOf(GROUP_ID),
                Route.AllExpenses.create(groupId = GROUP_ID),
                Route.BillDetail(
                    groupId = GROUP_ID,
                    expenseId = "dinner",
                    focusCommentId = null,
                ),
            ),
        )

        // When
        val isOver = navigator.isOverGroupScreen(GROUP_ID)

        // Then
        assertFalse(isOver)
    }

    @Test
    fun `GIVEN a bill opened from the group WHEN asking whether it is over the group THEN is`() {
        // Given
        prepareScenario(
            routes = arrayOf(
                Route.Home,
                Route.GroupDetail.expensesOf(GROUP_ID),
                Route.BillDetail(
                    groupId = GROUP_ID,
                    expenseId = "dinner",
                    focusCommentId = null,
                ),
            ),
        )

        // When
        val isOver = navigator.isOverGroupScreen(GROUP_ID)

        // Then
        assertTrue(isOver)
    }

    // Why: the back stack after each change, so a case sees whether a screen in between ever was on top.
    private class StackRecordingNavigator(
        private val navigator: Navigator,
    ) : Navigator by navigator {
        val stacks = mutableListOf<List<Route>>()

        override fun navigate(route: Route) {
            record { navigator.navigate(route) }
        }

        override fun navigateBack() {
            record { navigator.navigateBack() }
        }

        override fun replaceTop(route: Route) {
            record { navigator.replaceTop(route) }
        }

        override fun replaceAll(route: Route) {
            record { navigator.replaceAll(route) }
        }

        override fun replaceAbove(
            size: Int,
            route: Route,
        ) {
            record { navigator.replaceAbove(size, route) }
        }

        override fun replaceAbove(
            size: Int,
            routes: List<Route>,
        ) {
            record { navigator.replaceAbove(size, routes) }
        }

        override fun popTo(size: Int) {
            record { navigator.popTo(size) }
        }

        private fun record(change: () -> Unit) {
            change()
            stacks += navigator.backStack.value
        }
    }

    private fun prepareScenario(vararg routes: Route) {
        navigator = BackStackNavigator(startRoute = routes.first())
        routes.drop(1).forEach(navigator::navigate)
    }

    private companion object {
        const val GROUP_ID = "group-1"
        const val OTHER_GROUP_ID = "group-2"
    }
}
