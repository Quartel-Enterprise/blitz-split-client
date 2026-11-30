package com.quare.blitzsplit.core.expenses.domain

import com.quare.blitzsplit.core.expenses.domain.model.Expense
import com.quare.blitzsplit.core.expenses.domain.model.ExpensePayer
import com.quare.blitzsplit.core.expenses.domain.model.ExpenseShare
import com.quare.blitzsplit.core.expenses.domain.model.GroupMoney
import com.quare.blitzsplit.core.expenses.domain.model.PeopleBalances
import com.quare.blitzsplit.core.expenses.domain.model.PeopleTotal
import com.quare.blitzsplit.core.expenses.domain.model.Settlement
import com.quare.blitzsplit.core.expenses.domain.model.SettlementLeg
import com.quare.blitzsplit.core.expenses.domain.model.SettlementMethod
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.groups.domain.model.Group
import com.quare.blitzsplit.core.groups.domain.model.GroupMember
import com.quare.blitzsplit.core.groups.domain.model.GroupReminder
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupShape
import com.quare.blitzsplit.core.model.GroupType
import com.quare.blitzsplit.core.model.ProfilePhoto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PeopleBalancesTest {
    @Test
    fun `GIVEN someone who owes you in one group and whom you owe in another WHEN netting THEN shows them once`() {
        // Given
        val groups = listOf(
            group(
                id = "floripa",
                name = "Viagem Floripa",
                members = arrayOf(me, carla),
            ),
            group(
                id = "ape",
                name = "Apê 302",
                members = arrayOf(me, carla),
            ),
            group(
                id = "churrasco",
                name = "Churrasco de sábado",
                members = arrayOf(me, carla),
            ),
        )
        val money = mapOf(
            "floripa" to
                moneyOf(
                    owes(
                        groupId = "floripa",
                        fromMemberId = carla.id,
                        toMemberId = me.id,
                        amountMinor = 9_840L,
                    ),
                ),
            "ape" to moneyOf(
                owes(
                    groupId = "ape",
                    fromMemberId = me.id,
                    toMemberId = carla.id,
                    amountMinor = 9_800L,
                ),
            ),
            "churrasco" to
                moneyOf(
                    owes(
                        groupId = "churrasco",
                        fromMemberId = carla.id,
                        toMemberId = me.id,
                        amountMinor = 3_250L,
                    ),
                ),
        )

        // When
        val people = PeopleBalances.of(groups, money).people

        // Then
        val person = people.single()
        assertEquals("user:carla", person.key)
        assertEquals("Carla", person.name)
        assertEquals(3_290L, person.netMinor)
        assertEquals(listOf("floripa", "ape", "churrasco"), person.groups.map { it.groupId })
        assertEquals(listOf(9_840L, -9_800L, 3_250L), person.groups.map { it.amountMinor })
        assertFalse(person.isGuest)
    }

    @Test
    fun `GIVEN groups with and without photos WHEN netting THEN Por grupo carries each group photo url`() {
        // Given
        val picked = ProfilePhoto.Pending(byteArrayOf(1, 2, 3))
        val groups = listOf(
            group(
                id = "floripa",
                name = "Viagem Floripa",
                members = arrayOf(
                    me,
                    carla,
                ),
                photo = ProfilePhoto.Remote("https://example.com/floripa.jpg"),
            ),
            group(
                id = "ape",
                name = "Apê 302",
                members = arrayOf(me, carla),
            ),
            group(
                id = "churrasco",
                name = "Churrasco de sábado",
                members = arrayOf(me, carla),
                photo = picked,
            ),
        )
        val money = mapOf(
            "floripa" to
                moneyOf(
                    owes(
                        groupId = "floripa",
                        fromMemberId = carla.id,
                        toMemberId = me.id,
                        amountMinor = 9_840L,
                    ),
                ),
            "ape" to moneyOf(
                owes(
                    groupId = "ape",
                    fromMemberId = me.id,
                    toMemberId = carla.id,
                    amountMinor = 9_800L,
                ),
            ),
            "churrasco" to
                moneyOf(
                    owes(
                        groupId = "churrasco",
                        fromMemberId = carla.id,
                        toMemberId = me.id,
                        amountMinor = 3_250L,
                    ),
                ),
        )

        // When
        val person = PeopleBalances.of(groups, money).people.single()

        // Then
        assertEquals(
            listOf("https://example.com/floripa.jpg", null, picked.dataUri),
            person.groups.map { it.groupPhotoUrl },
        )
    }

    @Test
    fun `GIVEN someone across groups WHEN settling up THEN each group pays the way its pair owes`() {
        // Given
        val groups =
            listOf(
                group(
                    id = "floripa",
                    name = "Viagem Floripa",
                    members = arrayOf(me, carla),
                ),
                group(
                    id = "ape",
                    name = "Apê 302",
                    members = arrayOf(me, carla),
                ),
            )
        val money = mapOf(
            "floripa" to
                moneyOf(
                    owes(
                        groupId = "floripa",
                        fromMemberId = carla.id,
                        toMemberId = me.id,
                        amountMinor = 9_840L,
                    ),
                ),
            "ape" to moneyOf(
                owes(
                    groupId = "ape",
                    fromMemberId = me.id,
                    toMemberId = carla.id,
                    amountMinor = 9_800L,
                ),
            ),
        )

        // When
        val legs = PeopleBalances
            .of(groups, money)
            .people
            .single()
            .legs

        // Then
        assertEquals(
            listOf(
                SettlementLeg(
                    groupId = "floripa",
                    fromMemberId = carla.id,
                    toMemberId = me.id,
                    currency = GroupCurrency.BRL,
                    amountMinor = 9_840L,
                ),
                SettlementLeg(
                    groupId = "ape",
                    fromMemberId = me.id,
                    toMemberId = carla.id,
                    currency = GroupCurrency.BRL,
                    amountMinor = 9_800L,
                ),
            ),
            legs,
        )
    }

    @Test
    fun `GIVEN a payment recorded WHEN netting THEN counts what is still open`() {
        // Given
        val groups = listOf(
            group(
                id = "floripa",
                name = "Viagem Floripa",
                members = arrayOf(me, carla),
            ),
        )
        val money = mapOf(
            "floripa" to GroupMoney(
                expenses = listOf(
                    owes(
                        groupId = "floripa",
                        fromMemberId = carla.id,
                        toMemberId = me.id,
                        amountMinor = 9_840L,
                    ),
                ),
                settlements = listOf(
                    paid(
                        groupId = "floripa",
                        fromMemberId = carla.id,
                        toMemberId = me.id,
                        amountMinor = 4_000L,
                    ),
                ),
                pendingDeletionCount = 0,
            ),
        )

        // When
        val people = PeopleBalances.of(groups, money).people

        // Then
        assertEquals(5_840L, people.single().netMinor)
    }

    @Test
    fun `GIVEN a name nobody joined as in two groups WHEN netting THEN it is one guest written either way`() {
        // Given
        val diegoHere = member("d1", "Diego")
        val diegoThere = member("d2", " diego ")
        val groups =
            listOf(
                group(
                    id = "churrasco",
                    name = "Churrasco",
                    members = arrayOf(me, diegoHere),
                ),
                group(
                    id = "futebol",
                    name = "Futebol",
                    members = arrayOf(me, diegoThere),
                ),
            )
        val money = mapOf(
            "churrasco" to
                moneyOf(
                    owes(
                        groupId = "churrasco",
                        fromMemberId = diegoHere.id,
                        toMemberId = me.id,
                        amountMinor = 4_500L,
                    ),
                ),
            "futebol" to
                moneyOf(
                    owes(
                        groupId = "futebol",
                        fromMemberId = diegoThere.id,
                        toMemberId = me.id,
                        amountMinor = 1_000L,
                    ),
                ),
        )

        // When
        val people = PeopleBalances.of(groups, money).people

        // Then
        val person = people.single()
        assertEquals("name:diego", person.key)
        assertEquals("Diego", person.name)
        assertEquals(5_500L, person.netMinor)
        assertTrue(person.isGuest)
    }

    @Test
    fun `GIVEN someone who joined and a name nobody joined as WHEN they share a name THEN they stay apart`() {
        // Given
        val anaGuest = member("a2", "Ana")
        val groups =
            listOf(
                group(
                    id = "floripa",
                    name = "Floripa",
                    members = arrayOf(me, ana),
                ),
                group(
                    id = "ape",
                    name = "Apê",
                    members = arrayOf(me, anaGuest),
                ),
            )
        val money = mapOf(
            "floripa" to
                moneyOf(
                    owes(
                        groupId = "floripa",
                        fromMemberId = ana.id,
                        toMemberId = me.id,
                        amountMinor = 2_000L,
                    ),
                ),
            "ape" to
                moneyOf(
                    owes(
                        groupId = "ape",
                        fromMemberId = anaGuest.id,
                        toMemberId = me.id,
                        amountMinor = 1_000L,
                    ),
                ),
        )

        // When
        val people = PeopleBalances.of(groups, money).people

        // Then
        assertEquals(listOf("user:ana", "name:ana"), people.map { it.key })
    }

    @Test
    fun `GIVEN a debt with someone no longer in the group WHEN netting THEN shows them nameless on their own`() {
        // Given
        val groups = listOf(
            group(
                id = "floripa",
                name = "Floripa",
                members = arrayOf(me),
            ),
        )
        val money = mapOf(
            "floripa" to
                moneyOf(
                    owes(
                        groupId = "floripa",
                        fromMemberId = "gone-member",
                        toMemberId = me.id,
                        amountMinor = 1_500L,
                    ),
                ),
        )

        // When
        val person = PeopleBalances.of(groups, money).people.single()

        // Then
        assertEquals("gone:floripa:gone-member", person.key)
        assertNull(person.name)
        assertNull(person.face)
        assertFalse(person.isGuest)
    }

    @Test
    fun `GIVEN groups that offset each other to zero WHEN netting THEN the person is not listed`() {
        // Given
        val groups =
            listOf(
                group(
                    id = "floripa",
                    name = "Floripa",
                    members = arrayOf(me, carla),
                ),
                group(
                    id = "ape",
                    name = "Apê",
                    members = arrayOf(me, carla),
                ),
            )
        val money = mapOf(
            "floripa" to
                moneyOf(
                    owes(
                        groupId = "floripa",
                        fromMemberId = carla.id,
                        toMemberId = me.id,
                        amountMinor = 2_000L,
                    ),
                ),
            "ape" to moneyOf(
                owes(
                    groupId = "ape",
                    fromMemberId = me.id,
                    toMemberId = carla.id,
                    amountMinor = 2_000L,
                ),
            ),
        )

        // When
        val people = PeopleBalances.of(groups, money).people

        // Then
        assertTrue(people.isEmpty())
    }

    @Test
    fun `GIVEN debts between other members WHEN netting THEN only your pairs count`() {
        // Given
        val groups = listOf(
            group(
                id = "floripa",
                name = "Floripa",
                members = arrayOf(me, ana, carla),
            ),
        )
        val money = mapOf(
            "floripa" to
                moneyOf(
                    owes(
                        groupId = "floripa",
                        fromMemberId = ana.id,
                        toMemberId = carla.id,
                        amountMinor = 2_000L,
                    ),
                ),
        )

        // When
        val people = PeopleBalances.of(groups, money).people

        // Then
        assertTrue(people.isEmpty())
    }

    @Test
    fun `GIVEN several people WHEN listing THEN the largest net comes first whichever its direction`() {
        // Given
        val groups = listOf(
            group(
                id = "floripa",
                name = "Floripa",
                members = arrayOf(me, ana, carla, bruno),
            ),
        )
        val money = mapOf(
            "floripa" to GroupMoney(
                expenses = listOf(
                    owes(
                        groupId = "floripa",
                        fromMemberId = ana.id,
                        toMemberId = me.id,
                        amountMinor = 1_000L,
                        id = "e1",
                    ),
                    owes(
                        groupId = "floripa",
                        fromMemberId = me.id,
                        toMemberId = bruno.id,
                        amountMinor = 5_000L,
                        id = "e2",
                    ),
                    owes(
                        groupId = "floripa",
                        fromMemberId = carla.id,
                        toMemberId = me.id,
                        amountMinor = 3_000L,
                        id = "e3",
                    ),
                ),
                settlements = emptyList(),
                pendingDeletionCount = 0,
            ),
        )

        // When
        val people = PeopleBalances.of(groups, money).people

        // Then
        assertEquals(listOf("Bruno", "Carla", "Ana"), people.map { it.name })
    }

    @Test
    fun `GIVEN groups in two currencies WHEN netting THEN each currency has its own row and total`() {
        // Given
        val groups = listOf(
            group(
                id = "floripa",
                name = "Floripa",
                members = arrayOf(me, carla),
            ),
            group(
                id = "ape",
                name = "Apê",
                members = arrayOf(me, carla),
            ),
            group(
                id = "lisboa",
                name = "Lisboa",
                members = arrayOf(me, carla),
                currency = GroupCurrency.EUR,
            ),
        )
        val money = mapOf(
            "floripa" to
                moneyOf(
                    owes(
                        groupId = "floripa",
                        fromMemberId = carla.id,
                        toMemberId = me.id,
                        amountMinor = 1_000L,
                    ),
                ),
            "ape" to moneyOf(
                owes(
                    groupId = "ape",
                    fromMemberId = me.id,
                    toMemberId = ana.id,
                    amountMinor = 0L,
                ),
            ),
            "lisboa" to
                moneyOf(
                    owes(
                        groupId = "lisboa",
                        fromMemberId = me.id,
                        toMemberId = carla.id,
                        amountMinor = 700L,
                        currency = GroupCurrency.EUR,
                    ),
                ),
        )

        // When
        val balances = PeopleBalances.of(groups, money)

        // Then
        assertEquals(listOf(1_000L, -700L), balances.people.map { it.netMinor })
        assertEquals(listOf(GroupCurrency.BRL, GroupCurrency.EUR), balances.people.map { it.currency })
        assertEquals(
            listOf(
                PeopleTotal(
                    currency = GroupCurrency.BRL,
                    netMinor = 1_000L,
                    toReceiveMinor = 1_000L,
                    toPayMinor = 0L,
                    toReceiveCount = 1,
                    toPayCount = 0,
                ),
                PeopleTotal(
                    currency = GroupCurrency.EUR,
                    netMinor = -700L,
                    toReceiveMinor = 0L,
                    toPayMinor = 700L,
                    toReceiveCount = 0,
                    toPayCount = 1,
                ),
            ),
            balances.totals,
        )
        assertEquals(balances.people.first(), balances.findPersonOrNull("user:carla", "BRL"))
    }

    @Test
    fun `GIVEN people you owe and people who owe you WHEN totalling THEN the net is what the groups add up to`() {
        // Given
        val groups = listOf(
            group(
                id = "floripa",
                name = "Floripa",
                members = arrayOf(me, ana, bruno, carla),
            ),
        )
        val money = mapOf(
            "floripa" to GroupMoney(
                expenses = listOf(
                    owes(
                        groupId = "floripa",
                        fromMemberId = me.id,
                        toMemberId = bruno.id,
                        amountMinor = 12_600L,
                        id = "e1",
                    ),
                    owes(
                        groupId = "floripa",
                        fromMemberId = ana.id,
                        toMemberId = me.id,
                        amountMinor = 16_230L,
                        id = "e2",
                    ),
                    owes(
                        groupId = "floripa",
                        fromMemberId = carla.id,
                        toMemberId = me.id,
                        amountMinor = 3_290L,
                        id = "e3",
                    ),
                ),
                settlements = emptyList(),
                pendingDeletionCount = 0,
            ),
        )

        // When
        val total = PeopleBalances.of(groups, money).totals.single()

        // Then
        assertEquals(
            PeopleTotal(
                currency = GroupCurrency.BRL,
                netMinor = 6_920L,
                toReceiveMinor = 19_520L,
                toPayMinor = 12_600L,
                toReceiveCount = 2,
                toPayCount = 1,
            ),
            total,
        )
    }

    @Test
    fun `GIVEN a guest who paid part of the bills WHEN netting THEN names their bills and what they paid`() {
        // Given
        val diego = member("d1", "Diego")
        val groups = listOf(
            group(
                id = "churrasco",
                name = "Churrasco",
                members = arrayOf(me, diego),
            ),
        )
        val money = mapOf(
            "churrasco" to GroupMoney(
                expenses = listOf(
                    bill(
                        id = "bebidas",
                        groupId = "churrasco",
                        description = "Bebidas",
                        payers = listOf(ExpensePayer(diego.id, 18_250L)),
                        shares = listOf(share(me.id, 5_500L), share(diego.id, 12_750L)),
                    ),
                    bill(
                        id = "carne",
                        groupId = "churrasco",
                        description = "Carne",
                        payers = listOf(ExpensePayer(me.id, 20_000L)),
                        shares = listOf(share(me.id, 10_000L), share(diego.id, 10_000L)),
                    ),
                ),
                settlements = emptyList(),
                pendingDeletionCount = 0,
            ),
        )

        // When
        val person = PeopleBalances.of(groups, money).people.single()

        // Then
        assertEquals(4_500L, person.netMinor)
        assertEquals(listOf("Bebidas", "Carne"), person.guestBills)
        assertEquals(18_250L, person.guestPaidMinor)
    }

    @Test
    fun `GIVEN a guest whose bills also involve others WHEN netting THEN leaves out what they paid`() {
        // Given
        val diego = member("d1", "Diego")
        val groups = listOf(
            group(
                id = "churrasco",
                name = "Churrasco",
                members = arrayOf(me, diego, ana),
            ),
        )
        val money = mapOf(
            "churrasco" to moneyOf(
                bill(
                    id = "carne",
                    groupId = "churrasco",
                    description = "Carne",
                    payers = listOf(ExpensePayer(me.id, 10_000L)),
                    shares = listOf(share(me.id, 5_000L), share(diego.id, 5_000L)),
                ),
                bill(
                    id = "gelo",
                    groupId = "churrasco",
                    description = "Gelo",
                    payers = listOf(ExpensePayer(ana.id, 5_000L), ExpensePayer(diego.id, 1_000L)),
                    shares = listOf(share(ana.id, 3_000L), share(diego.id, 3_000L)),
                ),
            ),
        )

        // When
        val person = PeopleBalances.of(groups, money).people.first { it.key == "name:diego" }

        // Then
        assertEquals(5_000L, person.netMinor)
        assertEquals(listOf("Carne", "Gelo"), person.guestBills)
        assertNull(person.guestPaidMinor)
    }

    @Test
    fun `GIVEN a guest with bills in two groups WHEN netting THEN names their bills the most recent first`() {
        // Given
        val diegoHere = member("d1", "Diego")
        val diegoThere = member("d2", "Diego")
        val groups =
            listOf(
                group(
                    id = "churrasco",
                    name = "Churrasco",
                    members = arrayOf(me, diegoHere),
                ),
                group(
                    id = "futebol",
                    name = "Futebol",
                    members = arrayOf(me, diegoThere),
                ),
            )
        val money = mapOf(
            "churrasco" to moneyOf(
                guestBill(
                    id = "carne",
                    groupId = "churrasco",
                    description = "Carne",
                    guestId = diegoHere.id,
                    spentAt = 1_000L,
                ),
                guestBill(
                    id = "bebidas",
                    groupId = "churrasco",
                    description = "Bebidas",
                    guestId = diegoHere.id,
                    spentAt = 2_000L,
                ),
            ),
            "futebol" to
                moneyOf(
                    guestBill(
                        id = "pizza",
                        groupId = "futebol",
                        description = "Pizza",
                        guestId = diegoThere.id,
                        spentAt = 3_000L,
                    ),
                ),
        )

        // When
        val person = PeopleBalances.of(groups, money).people.single()

        // Then
        assertEquals(listOf("Pizza", "Bebidas", "Carne"), person.guestBills)
    }

    @Test
    fun `GIVEN someone who joined WHEN netting THEN has no guest details`() {
        // Given
        val groups = listOf(
            group(
                id = "floripa",
                name = "Floripa",
                members = arrayOf(me, ana),
            ),
        )
        val money = mapOf(
            "floripa" to
                moneyOf(
                    owes(
                        groupId = "floripa",
                        fromMemberId = ana.id,
                        toMemberId = me.id,
                        amountMinor = 1_000L,
                    ),
                ),
        )

        // When
        val person = PeopleBalances.of(groups, money).people.single()

        // Then
        assertTrue(person.guestBills.isEmpty())
        assertNull(person.guestPaidMinor)
    }

    @Test
    fun `GIVEN groups WHEN netting THEN this device user is as the most recent group has them`() {
        // Given
        val renamedMe = me.copy(
            id = "me-2",
            name = "Pierre V.",
        )
        val groups =
            listOf(
                group(
                    id = "ape",
                    name = "Apê",
                    members = arrayOf(renamedMe),
                ),
                group(
                    id = "floripa",
                    name = "Floripa",
                    members = arrayOf(me),
                ),
            )

        // When
        val balances = PeopleBalances.of(groups, emptyMap())

        // Then
        assertEquals(renamedMe, balances.me)
        assertTrue(balances.people.isEmpty())
        assertEquals(listOf(GroupCurrency.BRL), balances.totals.map { it.currency })
    }

    @Test
    fun `GIVEN a group with simplifying on WHEN netting THEN its line is simplified and names whom the payer owed`() {
        // Given
        val groups = listOf(
            group(
                id = "floripa",
                name = "Viagem Floripa",
                members = arrayOf(me, bruno, diego),
                simplifiesDebts = true,
            ),
            group(
                id = "ape",
                name = "Apê 302",
                members = arrayOf(me, diego),
            ),
        )
        val money = mapOf(
            "floripa" to moneyOf(
                owes(
                    groupId = "floripa",
                    fromMemberId = diego.id,
                    toMemberId = bruno.id,
                    amountMinor = 10_000L,
                    id = "uber",
                ),
                owes(
                    groupId = "floripa",
                    fromMemberId = bruno.id,
                    toMemberId = me.id,
                    amountMinor = 10_000L,
                    id = "pousada",
                ),
            ),
            "ape" to moneyOf(
                owes(
                    groupId = "ape",
                    fromMemberId = diego.id,
                    toMemberId = me.id,
                    amountMinor = 5_000L,
                ),
            ),
        )

        // When
        val people = PeopleBalances.of(groups, money).people

        // Then
        val person = people.single()
        assertEquals("user:diego", person.key)
        assertEquals(15_000L, person.netMinor)
        assertEquals(listOf("floripa", "ape"), person.groups.map { it.groupId })
        assertEquals(listOf(true, false), person.groups.map { it.isSimplified })
        assertEquals(listOf(listOf("Bruno"), emptyList()), person.groups.map { it.insteadOfNames })
    }

    @Test
    fun `GIVEN a pair simplified past someone no longer in the group WHEN netting THEN names nobody instead`() {
        // Given
        val groups =
            listOf(
                group(
                    id = "floripa",
                    name = "Viagem Floripa",
                    members = arrayOf(me, diego),
                    simplifiesDebts = true,
                ),
            )
        val money = mapOf(
            "floripa" to moneyOf(
                owes(
                    groupId = "floripa",
                    fromMemberId = diego.id,
                    toMemberId = "ex-member",
                    amountMinor = 10_000L,
                    id = "uber",
                ),
                owes(
                    groupId = "floripa",
                    fromMemberId = "ex-member",
                    toMemberId = me.id,
                    amountMinor = 10_000L,
                    id = "pousada",
                ),
            ),
        )

        // When
        val people = PeopleBalances.of(groups, money).people

        // Then
        val line = people.single().groups.single()
        assertEquals(diego.id, line.memberId)
        assertEquals(10_000L, line.amountMinor)
        assertTrue(line.isSimplified)
        assertEquals(emptyList(), line.insteadOfNames)
    }

    private val me = member(
        id = "me",
        name = "Pierre",
        isMe = true,
    )
    private val ana = member(
        id = "ana",
        name = "Ana",
        userId = "ana",
    )
    private val bruno = member(
        id = "bruno",
        name = "Bruno",
        userId = "bruno",
    )
    private val carla = member(
        id = "carla",
        name = "Carla",
        userId = "carla",
    )
    private val diego = member(
        id = "diego",
        name = "Diego",
        userId = "diego",
    )

    private fun member(
        id: String,
        name: String,
        userId: String? = null,
        isMe: Boolean = false,
    ): GroupMember = GroupMember(
        id = id,
        name = name,
        avatarColor = AvatarColor.BLUE,
        isMe = isMe,
        hasJoined = isMe || userId != null,
        userId = userId,
        inviteCode = null,
        photoUrl = null,
    )

    private fun group(
        id: String,
        name: String,
        vararg members: GroupMember,
        currency: GroupCurrency = GroupCurrency.BRL,
        simplifiesDebts: Boolean = false,
        photo: ProfilePhoto? = null,
    ): Group = Group(
        id = id,
        name = name,
        type = GroupType.OTHER,
        color = AvatarColor.GREEN,
        shape = GroupShape.SQUARE,
        photo = photo,
        currency = currency,
        members = members.toList(),
        isPending = false,
        inviteCode = null,
        isCreatedByMe = true,
        defaultSplit = null,
        updatedAt = 0L,
        simplifiesDebts = simplifiesDebts,
        isSimplifyDebtsPending = false,
        simplifyDebtsChangedBy = null,
        simplifyDebtsConflictBy = null,
        reminder = GroupReminder.Default,
        reminderDismissedAt = 0L,
        reminderCountsFrom = 0L,
    )

    private fun moneyOf(vararg expenses: Expense): GroupMoney = GroupMoney(
        expenses = expenses.toList(),
        settlements = emptyList(),
        pendingDeletionCount = 0,
    )

    // Why: a bill only one member paid, all of it on another, so the second owes the first that much.
    private fun owes(
        groupId: String,
        fromMemberId: String,
        toMemberId: String,
        amountMinor: Long,
        id: String = "bill-$groupId",
        currency: GroupCurrency = GroupCurrency.BRL,
    ): Expense = bill(
        id = id,
        currency = currency,
        groupId = groupId,
        description = id,
        payers = listOf(ExpensePayer(toMemberId, amountMinor)),
        shares = listOf(share(fromMemberId, amountMinor)),
    )

    private fun bill(
        id: String,
        groupId: String,
        description: String,
        payers: List<ExpensePayer>,
        shares: List<ExpenseShare>,
        spentAt: Long = 0L,
        currency: GroupCurrency = GroupCurrency.BRL,
    ): Expense = Expense(
        id = id,
        groupId = groupId,
        description = description,
        currency = currency,
        amountMinor = payers.sumOf { it.amountMinor },
        splitMode = SplitMode.AMOUNT,
        payers = payers,
        shares = shares,
        items = null,
        categoryId = null,
        spentAt = spentAt,
        isPending = false,
        updatedAt = 0L,
        updatedByMemberId = null,
    )

    // Why: this device's user paid a bill all on the guest.
    private fun guestBill(
        id: String,
        groupId: String,
        description: String,
        guestId: String,
        spentAt: Long,
    ): Expense = bill(
        id = id,
        groupId = groupId,
        description = description,
        payers = listOf(ExpensePayer(me.id, 1_000L)),
        shares = listOf(share(guestId, 1_000L)),
        spentAt = spentAt,
    )

    private fun share(
        memberId: String,
        amountMinor: Long,
    ): ExpenseShare = ExpenseShare(
        memberId = memberId,
        amountMinor = amountMinor,
        weight = amountMinor,
    )

    private fun paid(
        groupId: String,
        fromMemberId: String,
        toMemberId: String,
        amountMinor: Long,
    ): Settlement = Settlement(
        id = "payment-$groupId",
        groupId = groupId,
        fromMemberId = fromMemberId,
        toMemberId = toMemberId,
        currency = GroupCurrency.BRL,
        amountMinor = amountMinor,
        method = SettlementMethod.PIX,
        paidAt = 0L,
        isPending = false,
        updatedAt = 0L,
    )
}
