package com.quare.blitzsplit.core.navigation

import com.quare.blitzsplit.core.model.BalancesFilter
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupTab
import com.quare.blitzsplit.core.model.HomeTab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeTabsTest {
    private lateinit var navigator: BackStackNavigator

    @Test
    fun `GIVEN a bill opened from Grupos WHEN opening Grupos THEN closes everything above Grupos`() {
        // Given
        prepareScenario(
            stack = arrayOf(
                Route.Home,
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                Route.BillDetail(
                    groupId = GROUP_ID,
                    expenseId = EXPENSE_ID,
                    focusCommentId = null,
                ),
            ),
        )
        val tab = Route.Groups

        // When
        navigator.openHomeTab(tab)

        // Then
        assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN Grupos over Inicio WHEN opening Inicio THEN leaves only Inicio`() {
        // Given
        prepareScenario(Route.Home, Route.Groups)
        val tab = Route.Home

        // When
        navigator.openHomeTab(tab)

        // Then
        assertEquals(listOf<Route>(Route.Home), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a group opened from Grupos WHEN opening Saldos THEN Saldos takes the place of Grupos and the group`() {
        // Given
        prepareScenario(
            stack = arrayOf(
                Route.Home,
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
            ),
        )
        val tab = Route.GlobalBalances(BalancesFilter.ALL)

        // When
        navigator.openHomeTab(tab)

        // Then
        assertEquals(
            listOf(Route.Home, Route.GlobalBalances(BalancesFilter.ALL)),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN Saldos with everyone WHEN opening Saldos filtered by Voce deve THEN the filtered one takes its place`() {
        // Given
        prepareScenario(Route.Home, Route.GlobalBalances(BalancesFilter.ALL))
        val tab = Route.GlobalBalances(BalancesFilter.YOU_OWE)

        // When
        navigator.openHomeTab(tab)

        // Then
        assertEquals(
            listOf(Route.Home, Route.GlobalBalances(BalancesFilter.YOU_OWE)),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN Registrar pagamento over Saldos WHEN opening the same Saldos THEN closes Registrar pagamento`() {
        // Given
        prepareScenario(
            stack = arrayOf(
                Route.Home,
                Route.GlobalBalances(BalancesFilter.ALL),
                Route.SettleUp("user:carla", GroupCurrency.BRL),
            ),
        )
        val tab = Route.GlobalBalances(BalancesFilter.ALL)

        // When
        navigator.openHomeTab(tab)

        // Then
        assertEquals(
            listOf(Route.Home, Route.GlobalBalances(BalancesFilter.ALL)),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN the profile over Inicio WHEN opening Grupos THEN Grupos takes the place of the profile`() {
        // Given
        prepareScenario(Route.Home, Route.Profile)
        val tab = Route.Groups

        // When
        navigator.openHomeTab(tab)

        // Then
        assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN only Inicio WHEN opening Grupos THEN Grupos opens over Inicio`() {
        // Given
        prepareScenario(Route.Home)
        val tab = Route.Groups

        // When
        navigator.openHomeTab(tab)

        // Then
        assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN Grupos on top WHEN opening Grupos THEN nothing changes`() {
        // Given
        prepareScenario(Route.Home, Route.Groups)
        val tab = Route.Groups

        // When
        navigator.openHomeTab(tab)

        // Then
        assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN only Inicio WHEN opening Inicio THEN nothing changes`() {
        // Given
        prepareScenario(Route.Home)
        val tab = Route.Home

        // When
        navigator.openHomeTab(tab)

        // Then
        assertEquals(listOf<Route>(Route.Home), navigator.backStack.value)
    }

    @Test
    fun `GIVEN the restore without Inicio WHEN opening Grupos THEN nothing changes`() {
        // Given
        prepareScenario(Route.Welcome, Route.Restore)
        val tab = Route.Groups

        // When
        navigator.openHomeTab(tab)

        // Then
        assertEquals(listOf(Route.Welcome, Route.Restore), navigator.backStack.value)
    }

    @Test
    fun `GIVEN the profile setup without Inicio WHEN opening Inicio THEN nothing changes`() {
        // Given
        prepareScenario(Route.Welcome, Route.ProfileSetup)
        val tab = Route.Home

        // When
        navigator.openHomeTab(tab)

        // Then
        assertEquals(listOf(Route.Welcome, Route.ProfileSetup), navigator.backStack.value)
    }

    @Test
    fun `GIVEN Registrar pagamento over Saldos WHEN going back to Grupos THEN Grupos takes the place of both`() {
        // Given
        prepareScenario(
            stack = arrayOf(
                Route.Home,
                Route.GlobalBalances(BalancesFilter.ALL),
                Route.SettleUp("user:carla", GroupCurrency.BRL),
            ),
        )

        // When
        navigator.popToGroups()

        // Then
        assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a group opened from Grupos WHEN going back to Grupos THEN closes the group`() {
        // Given
        prepareScenario(
            stack = arrayOf(
                Route.Home,
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.BALANCES,
                    isOverBill = false,
                ),
            ),
        )

        // When
        navigator.popToGroups()

        // Then
        assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN only Inicio WHEN going back to Grupos THEN Grupos opens over Inicio`() {
        // Given
        prepareScenario(Route.Home)

        // When
        navigator.popToGroups()

        // Then
        assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN the groups on top WHEN going back to Grupos THEN nothing changes`() {
        // Given
        prepareScenario(Route.Home, Route.Groups)

        // When
        navigator.popToGroups()

        // Then
        assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN neither the groups nor Inicio in the back stack WHEN going back to Grupos THEN nothing changes`() {
        // Given
        prepareScenario(Route.Welcome, Route.Restore)

        // When
        navigator.popToGroups()

        // Then
        assertEquals(listOf(Route.Welcome, Route.Restore), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a group over the groups WHEN its rail opens Grupos THEN goes back to the groups`() {
        // Given
        prepareScenario(
            stack = arrayOf(
                Route.Home,
                Route.Groups,
                Route.GroupDetail(
                    groupId = "trip",
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
            ),
        )

        // When
        navigator.openHomeTab(HomeTab.GROUPS)

        // Then
        assertEquals(listOf(Route.Home, Route.Groups), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a group over the groups WHEN its rail opens Saldos THEN Saldos takes the groups place`() {
        // Given
        prepareScenario(
            stack = arrayOf(
                Route.Home,
                Route.Groups,
                Route.GroupDetail(
                    groupId = "trip",
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                Route.GroupDetail(
                    groupId = "trip",
                    joinedAs = null,
                    tab = GroupTab.MEMBERS,
                    isOverBill = false,
                ),
            ),
        )

        // When
        navigator.openHomeTab(HomeTab.BALANCES)

        // Then
        assertEquals(
            listOf(Route.Home, Route.GlobalBalances(BalancesFilter.ALL)),
            navigator.backStack.value,
        )
    }

    @Test
    fun `GIVEN a group over Saldos filtered WHEN its rail opens Saldos THEN goes back to that Saldos`() {
        // Given
        val balances = Route.GlobalBalances(BalancesFilter.YOU_OWE)
        prepareScenario(
            stack = arrayOf(
                Route.Home,
                balances,
                Route.GroupDetail(
                    groupId = "trip",
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
            ),
        )

        // When
        navigator.openHomeTab(HomeTab.BALANCES)

        // Then
        assertEquals(listOf(Route.Home, balances), navigator.backStack.value)
    }

    @Test
    fun `GIVEN statistics over the groups WHEN its rail opens Contatos THEN Contatos takes the groups place`() {
        // Given
        prepareScenario(stack = arrayOf(Route.Home, Route.Groups, Route.GroupStats("trip")))

        // When
        navigator.openHomeTab(HomeTab.CONTACTS)

        // Then
        assertEquals(listOf(Route.Home, Route.Contacts), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a group over the groups WHEN opening Atividade THEN Atividade takes the groups place over Inicio`() {
        // Given
        prepareScenario(
            stack = arrayOf(
                Route.Home,
                Route.Groups,
                Route.GroupDetail(
                    groupId = "trip",
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
            ),
        )

        // When
        navigator.openActivity()

        // Then
        assertEquals(listOf(Route.Home, Route.Activity.all), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a bill opened from Atividade WHEN opening Atividade THEN goes back to Atividade`() {
        // Given
        prepareScenario(
            stack = arrayOf(
                Route.Home,
                Route.Activity.all,
                Route.BillDetail(
                    groupId = "trip",
                    expenseId = "dinner",
                    focusCommentId = null,
                ),
            ),
        )

        // When
        navigator.openActivity()

        // Then
        assertEquals(listOf(Route.Home, Route.Activity.all), navigator.backStack.value)
    }

    @Test
    fun `GIVEN no Inicio in the back stack WHEN opening Atividade THEN nothing changes`() {
        // Given
        prepareScenario(Route.Welcome)

        // When
        navigator.openActivity()

        // Then
        assertEquals(listOf<Route>(Route.Welcome), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a group over the groups WHEN searching from it THEN the search opens over the groups`() {
        // Given
        prepareScenario(
            stack = arrayOf(
                Route.Home,
                Route.Groups,
                Route.GroupDetail(
                    groupId = "trip",
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
            ),
        )

        // When
        val isOpen = navigator.openSearchFromPage()

        // Then
        assertTrue(isOpen)
        assertEquals(listOf(Route.Home, Route.Groups, Route.Search), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a profile over Saldos WHEN searching from it THEN the search opens over that Saldos`() {
        // Given
        val balances = Route.GlobalBalances(BalancesFilter.YOU_OWE)
        prepareScenario(stack = arrayOf(Route.Home, balances, Route.ContactProfile(PERSON_KEY)))

        // When
        navigator.openSearchFromPage()

        // Then
        assertEquals(listOf(Route.Home, balances, Route.Search), navigator.backStack.value)
    }

    @Test
    fun `GIVEN no Inicio in the back stack WHEN searching from a page THEN nothing opens`() {
        // Given
        prepareScenario(Route.Welcome)

        // When
        val isOpen = navigator.openSearchFromPage()

        // Then
        assertFalse(isOpen)
        assertEquals(listOf<Route>(Route.Welcome), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a group Inicio opened WHEN its rail opens Inicio THEN goes back to Inicio`() {
        // Given
        prepareScenario(
            Route.Home,
            Route.GroupDetail(
                groupId = "trip",
                joinedAs = null,
                tab = GroupTab.EXPENSES,
                isOverBill = false,
            ),
        )

        // When
        navigator.openHomeTab(HomeTab.HOME)

        // Then
        assertEquals(listOf<Route>(Route.Home), navigator.backStack.value)
    }

    @Test
    fun `GIVEN a group over the groups WHEN asking its home tab THEN is Grupos`() {
        // Given
        val route = Route.GroupDetail(
            groupId = "trip",
            joinedAs = null,
            tab = GroupTab.MEMBERS,
            isOverBill = false,
        )
        val stack =
            listOf(
                Route.Home,
                Route.Groups,
                Route.GroupDetail(
                    groupId = "trip",
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                route,
            )

        // When
        val tab = stack.findHomeTabUnder(route)

        // Then
        assertEquals(HomeTab.GROUPS, tab)
    }

    @Test
    fun `GIVEN a group Inicio opened WHEN asking its home tab THEN is Inicio`() {
        // Given
        val route = Route.GroupDetail(
            groupId = "trip",
            joinedAs = null,
            tab = GroupTab.EXPENSES,
            isOverBill = false,
        )

        // When
        val tab = listOf(Route.Home, route).findHomeTabUnder(route)

        // Then
        assertEquals(HomeTab.HOME, tab)
    }

    @Test
    fun `GIVEN a group over a contact WHEN asking its home tab THEN is Contatos`() {
        // Given
        val route = Route.GroupDetail(
            groupId = "trip",
            joinedAs = null,
            tab = GroupTab.EXPENSES,
            isOverBill = false,
        )
        val stack = listOf(Route.Home, Route.Contacts, Route.ContactsAgenda, route)

        // When
        val tab = stack.findHomeTabUnder(route)

        // Then
        assertEquals(HomeTab.CONTACTS, tab)
    }

    @Test
    fun `GIVEN a screen no longer in the back stack WHEN asking its home tab THEN is the top one`() {
        // Given
        val stack = listOf(Route.Home, Route.Contacts)

        // When
        val tab = stack.findHomeTabUnder(Route.GroupStats("trip"))

        // Then
        assertEquals(HomeTab.CONTACTS, tab)
    }

    @Test
    fun `GIVEN no home in the back stack WHEN asking a screen home tab THEN is Inicio`() {
        // Given
        val route = Route.GroupDetail(
            groupId = "trip",
            joinedAs = null,
            tab = GroupTab.EXPENSES,
            isOverBill = false,
        )

        // When
        val tab = listOf(Route.Welcome, route).findHomeTabUnder(route)

        // Then
        assertEquals(HomeTab.HOME, tab)
    }

    @Test
    fun `GIVEN Contatos on top WHEN opening the search over it THEN the search goes above Contatos`() {
        // Given
        prepareScenario(Route.Home, Route.Contacts)

        // When
        val isOpened = navigator.openSearchOver(HomeTab.CONTACTS)

        // Then
        assertEquals(listOf(Route.Home, Route.Contacts, Route.Search), navigator.backStack.value)
        assertTrue(isOpened)
    }

    @Test
    fun `GIVEN a profile Contatos opened WHEN a late search over Contatos arrives THEN stacks nothing`() {
        // Given
        prepareScenario(stack = arrayOf(Route.Home, Route.Contacts, Route.Profile))

        // When
        val isOpened = navigator.openSearchOver(HomeTab.CONTACTS)

        // Then
        assertEquals(listOf(Route.Home, Route.Contacts, Route.Profile), navigator.backStack.value)
        assertFalse(isOpened)
    }

    @Test
    fun `GIVEN a profile Contatos opened WHEN asking whether it is right above a home tab THEN it is`() {
        // Given
        val route = Route.ContactProfile(PERSON_KEY)
        val stack = listOf(Route.Home, Route.Contacts, route)

        // When
        val isAboveTab = stack.isRightAboveHomeTab(route)

        // Then
        assertTrue(isAboveTab)
    }

    @Test
    fun `GIVEN a profile over Saldos filtered WHEN asking if it is right above a home tab THEN it is`() {
        // Given
        val route = Route.ContactProfile(PERSON_KEY)
        val stack =
            listOf(
                Route.Home,
                Route.GlobalBalances(BalancesFilter.OWES_YOU),
                route,
            )

        // When
        val isAboveTab = stack.isRightAboveHomeTab(route)

        // Then
        assertTrue(isAboveTab)
    }

    @Test
    fun `GIVEN a profile over Atividade WHEN asking whether it is right above a home tab THEN it is not`() {
        // Given
        val route = Route.ContactProfile(PERSON_KEY)
        val stack = listOf(Route.Home, Route.Activity.all, route)

        // When
        val isAboveTab = stack.isRightAboveHomeTab(route)

        // Then
        assertFalse(isAboveTab)
    }

    @Test
    fun `GIVEN Perfil over Grupos WHEN asking whether it is right above a home tab THEN it is`() {
        // Given
        val route = Route.Profile
        val stack = listOf(Route.Home, Route.Groups, route)

        // When
        val isAboveTab = stack.isRightAboveHomeTab(route)

        // Then
        assertTrue(isAboveTab)
    }

    @Test
    fun `GIVEN Perfil over Inicio WHEN asking whether it is right above a home tab THEN it is`() {
        // Given
        val route = Route.Profile
        val stack = listOf(Route.Home, route)

        // When
        val isAboveTab = stack.isRightAboveHomeTab(route)

        // Then
        assertTrue(isAboveTab)
    }

    @Test
    fun `GIVEN a profile opened from a bill WHEN asking whether it is right above a home tab THEN it is not`() {
        // Given
        val route = Route.ContactProfile(PERSON_KEY)
        val stack =
            listOf(
                Route.Home,
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.EXPENSES,
                    isOverBill = false,
                ),
                Route.BillDetail(
                    groupId = GROUP_ID,
                    expenseId = EXPENSE_ID,
                    focusCommentId = null,
                ),
                route,
            )

        // When
        val isAboveTab = stack.isRightAboveHomeTab(route)

        // Then
        assertFalse(isAboveTab)
    }

    @Test
    fun `GIVEN a profile opened from a group WHEN asking whether it is right above a home tab THEN it is not`() {
        // Given
        val route = Route.ContactProfile(PERSON_KEY)
        val stack =
            listOf(
                Route.Home,
                Route.Groups,
                Route.GroupDetail(
                    groupId = GROUP_ID,
                    joinedAs = null,
                    tab = GroupTab.MEMBERS,
                    isOverBill = false,
                ),
                route,
            )

        // When
        val isAboveTab = stack.isRightAboveHomeTab(route)

        // Then
        assertFalse(isAboveTab)
    }

    @Test
    fun `GIVEN a profile not in the back stack WHEN asking whether it is right above a home tab THEN it is not`() {
        // Given
        val route = Route.ContactProfile(PERSON_KEY)
        val stack = listOf(Route.Home, Route.Contacts)

        // When
        val isAboveTab = stack.isRightAboveHomeTab(route)

        // Then
        assertFalse(isAboveTab)
    }

    @Test
    fun `GIVEN Inicio alone WHEN asking whether it is right above a home tab THEN it is not`() {
        // Given
        val route = Route.Home
        val stack = listOf(route)

        // When
        val isAboveTab = stack.isRightAboveHomeTab(route)

        // Then
        assertFalse(isAboveTab)
    }

    @Test
    fun `GIVEN the first entry under a home tab WHEN asking if it is right above a home tab THEN it is not`() {
        // Given
        val route = Route.Welcome
        val stack = listOf(route, Route.Home)

        // When
        val isAboveTab = stack.isRightAboveHomeTab(route)

        // Then
        assertFalse(isAboveTab)
    }

    @Test
    fun `GIVEN a profile over Contatos then over a bill WHEN asking if it is right above a home tab THEN it is not`() {
        // Given
        val route = Route.ContactProfile(PERSON_KEY)
        val stack =
            listOf(
                Route.Home,
                Route.Contacts,
                route,
                Route.BillDetail(
                    groupId = GROUP_ID,
                    expenseId = EXPENSE_ID,
                    focusCommentId = null,
                ),
                route,
            )

        // When
        val isAboveTab = stack.isRightAboveHomeTab(route)

        // Then
        assertFalse(isAboveTab)
    }

    @Test
    fun `GIVEN a profile over a bill then over Contatos WHEN asking if it is right above a home tab THEN it is`() {
        // Given
        val route = Route.ContactProfile(PERSON_KEY)
        val stack =
            listOf(
                Route.Home,
                Route.BillDetail(
                    groupId = GROUP_ID,
                    expenseId = EXPENSE_ID,
                    focusCommentId = null,
                ),
                route,
                Route.Contacts,
                route,
            )

        // When
        val isAboveTab = stack.isRightAboveHomeTab(route)

        // Then
        assertTrue(isAboveTab)
    }

    private fun prepareScenario(vararg stack: Route) {
        navigator = BackStackNavigator(startRoute = stack.first()).also { navigator ->
            stack.drop(1).forEach(navigator::navigate)
        }
    }

    private companion object {
        const val GROUP_ID = "group-1"
        const val EXPENSE_ID = "expense-1"
        const val PERSON_KEY = "name:ana"
    }
}
