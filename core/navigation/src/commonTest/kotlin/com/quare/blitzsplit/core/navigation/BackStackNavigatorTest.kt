package com.quare.blitzsplit.core.navigation

import com.quare.blitzsplit.core.model.GroupTab
import kotlin.test.Test
import kotlin.test.assertEquals

class BackStackNavigatorTest {
    private lateinit var navigator: BackStackNavigator

    @Test
    fun `GIVEN the start route WHEN navigating THEN pushes the route on top`() {
        // Given
        prepareScenario(startRoute = Route.Welcome)

        // When
        navigator.navigate(Route.ProfileSetup)

        // Then
        assertEquals(listOf(Route.Welcome, Route.ProfileSetup), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a route on top WHEN navigating to it again THEN does not push it twice`() {
        // Given
        prepareScenario(startRoute = Route.Groups)
        navigator.navigate(Route.Profile)

        // When
        navigator.navigate(Route.Profile)

        // Then
        assertEquals(listOf(Route.Groups, Route.Profile), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a route lower in the stack WHEN navigating to it THEN goes back to it`() {
        // Given
        prepareScenario(startRoute = Route.Groups)
        navigator.navigate(Route.Profile)
        navigator.navigate(Route.CategoryMap)

        // When
        navigator.navigate(Route.Profile)

        // Then
        assertEquals(listOf(Route.Groups, Route.Profile), navigator.backStack.value)
    }

    @Test
    fun `GIVEN only the start route WHEN navigating back THEN keeps it`() {
        // Given
        prepareScenario(startRoute = Route.Welcome)

        // When
        navigator.navigateBack()

        // Then
        assertEquals(listOf(Route.Welcome), navigator.backStack.value)
    }

    @Test
    fun `GIVEN two routes WHEN navigating back THEN drops the top one`() {
        // Given
        prepareScenario(startRoute = Route.Welcome)
        navigator.navigate(Route.Restore)

        // When
        navigator.navigateBack()

        // Then
        assertEquals(listOf(Route.Welcome), navigator.backStack.value)
    }

    @Test
    fun `GIVEN two routes WHEN replacing the top THEN puts the new route in its place`() {
        // Given
        prepareScenario(startRoute = Route.Groups)
        navigator.navigate(Route.CreateGroup)

        // When
        navigator.replaceTop(
            Route.Invite(
                groupId = "group-1",
                isNewGroup = false,
            ),
        )

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                Route.Invite(
                    groupId = "group-1",
                    isNewGroup = false,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN a deep stack WHEN replacing all THEN leaves only the new route`() {
        // Given
        prepareScenario(startRoute = Route.Welcome)
        navigator.navigate(Route.ProfileSetup)

        // When
        navigator.replaceAll(Route.Groups)

        // Then
        assertEquals(listOf(Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN three routes WHEN popping to one THEN keeps the first`() {
        // Given
        prepareScenario(startRoute = Route.Welcome)
        navigator.navigate(Route.Restore)
        navigator.navigate(Route.ProfileSetup)

        // When
        navigator.popTo(size = 1)

        // Then
        assertEquals(listOf(Route.Welcome), navigator.backStack.value)
    }

    @Test
    fun `GIVEN two routes WHEN popping to zero THEN never empties the stack`() {
        // Given
        prepareScenario(startRoute = Route.Welcome)
        navigator.navigate(Route.Restore)

        // When
        navigator.popTo(size = 0)

        // Then
        assertEquals(listOf(Route.Welcome), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a group over the groups WHEN replacing above the groups THEN the route takes the place of the group`() {
        // Given
        prepareScenario(startRoute = Route.Groups)
        navigator.navigate(
            Route.GroupDetail(
                groupId = "trip",
                joinedAs = null,
                tab = GroupTab.EXPENSES,
                isOverBill = false,
            ),
        )
        navigator.navigate(Route.GroupStats("trip"))

        // When
        navigator.replaceAbove(
            size = 1,
            route = Route.GroupDetail(
                groupId = "flat",
                joinedAs = null,
                tab = GroupTab.EXPENSES,
                isOverBill = false,
            ),
        )

        // Then
        assertEquals(
            listOf(
                Route.Groups,
                Route.GroupDetail(
                    groupId = "flat",
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
            ),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN one route WHEN replacing above zero entries THEN keeps the start route under it`() {
        // Given
        prepareScenario(startRoute = Route.Groups)

        // When
        navigator.replaceAbove(
            size = 0,
            route = Route.Profile,
        )

        // Then
        assertEquals(listOf(Route.Groups, Route.Profile), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a group over the home WHEN replacing above the home with two routes THEN both take its place`() {
        // Given
        prepareScenario(startRoute = Route.Home)
        navigator.navigate(
            Route.GroupDetail(
                groupId = "trip",
                joinedAs = null,
                tab = GroupTab.MEMBERS,
                isOverBill = false,
            ),
        )
        val group = Route.GroupDetail(
            groupId = "flat",
            joinedAs = null,
            tab = GroupTab.EXPENSES,
            isOverBill = false,
        )

        // When
        navigator.replaceAbove(
            size = 1,
            routes = listOf(Route.Groups, group),
        )

        // Then
        assertEquals(listOf(Route.Home, Route.Groups, group), navigator.backStack.value)
    }

    private fun prepareScenario(startRoute: Route) {
        navigator = BackStackNavigator(startRoute = startRoute)
    }
}
