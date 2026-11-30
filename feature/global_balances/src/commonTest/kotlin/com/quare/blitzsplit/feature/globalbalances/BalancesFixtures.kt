package com.quare.blitzsplit.feature.globalbalances

import com.quare.blitzsplit.core.activity.domain.model.ChargeSent
import com.quare.blitzsplit.core.expenses.domain.model.Expense
import com.quare.blitzsplit.core.expenses.domain.model.ExpensePayer
import com.quare.blitzsplit.core.expenses.domain.model.ExpenseShare
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.groups.domain.model.Group
import com.quare.blitzsplit.core.groups.domain.model.GroupMember
import com.quare.blitzsplit.core.groups.domain.model.GroupReminder
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupShape
import com.quare.blitzsplit.core.model.GroupType
import com.quare.blitzsplit.core.model.PaymentKey
import com.quare.blitzsplit.core.model.PaymentKeyType

// Why: the people Saldos and Cobrar are tested on, the canvas's, shared so both tests read the same balances.
internal const val TRIP = "trip"
internal const val ME_TRIP = "me-trip"
internal const val BRUNO_TRIP = "bruno-trip"
internal const val DIEGO_TRIP = "diego-trip"
internal const val FLORIPA = "floripa"
internal const val APE = "ape"
internal const val CHURRASCO = "churrasco"
internal const val ME_FLORIPA = "me-floripa"
internal const val ME_APE = "me-ape"
internal const val ME_CHURRASCO = "me-churrasco"
internal const val ANA_FLORIPA = "ana-floripa"
internal const val BRUNO_FLORIPA = "bruno-floripa"
internal const val CARLA_FLORIPA = "carla-floripa"
internal const val CARLA_APE = "carla-ape"
internal const val CARLA_CHURRASCO = "carla-churrasco"
internal const val DIEGO_CHURRASCO = "diego-churrasco"

internal val pixKey = PaymentKey(
    id = "key-1",
    type = PaymentKeyType.EMAIL,
    value = "pierre@email.com",
    isDefault = true,
    addedAt = 0L,
)

internal val bitcoinKey =
    PaymentKey(
        id = "key-2",
        type = PaymentKeyType.LIGHTNING,
        value = "pierre@ln.com",
        isDefault = true,
        addedAt = 1L,
    )

// Why: the canvas's people, a little simpler: Bruno you owe, Ana, Diego (a guest) and Carla (across three groups).
internal val defaultBills = listOf(
    owes(
        groupId = FLORIPA,
        fromMemberId = ME_FLORIPA,
        toMemberId = BRUNO_FLORIPA,
        amountMinor = 12_600L,
        id = "e1",
    ),
    owes(
        groupId = FLORIPA,
        fromMemberId = ANA_FLORIPA,
        toMemberId = ME_FLORIPA,
        amountMinor = 16_230L,
        id = "e2",
    ),
    owes(
        groupId = FLORIPA,
        fromMemberId = CARLA_FLORIPA,
        toMemberId = ME_FLORIPA,
        amountMinor = 9_840L,
        id = "e3",
    ),
    owes(
        groupId = APE,
        fromMemberId = ME_APE,
        toMemberId = CARLA_APE,
        amountMinor = 9_800L,
        id = "e4",
    ),
    owes(
        groupId = CHURRASCO,
        fromMemberId = CARLA_CHURRASCO,
        toMemberId = ME_CHURRASCO,
        amountMinor = 3_250L,
        id = "e5",
    ),
    owes(
        groupId = CHURRASCO,
        fromMemberId = DIEGO_CHURRASCO,
        toMemberId = ME_CHURRASCO,
        amountMinor = 4_500L,
        id = "e6",
        description = "Carne",
    ),
)

internal val defaultGroups = listOf(
    group(
        id = FLORIPA,
        name = "Viagem Floripa",
        members = arrayOf(
            me(ME_FLORIPA),
            joined(
                id = ANA_FLORIPA,
                name = "Ana",
                userId = "ana",
            ),
            joined(
                id = BRUNO_FLORIPA,
                name = "Bruno",
                userId = "bruno",
            ),
            joined(
                id = CARLA_FLORIPA,
                name = "Carla",
                userId = "carla",
            ),
        ),
    ),
    group(
        id = APE,
        name = "Apê 302",
        members = arrayOf(
            me(ME_APE),
            joined(
                id = CARLA_APE,
                name = "Carla",
                userId = "carla",
            ),
        ),
    ),
    group(
        id = CHURRASCO,
        name = "Churrasco de sábado",
        members = arrayOf(
            me(ME_CHURRASCO),
            joined(
                id = CARLA_CHURRASCO,
                name = "Carla",
                userId = "carla",
            ),
            GroupMember(
                id = DIEGO_CHURRASCO,
                name = "Diego",
                avatarColor = AvatarColor.GREEN,
                isMe = false,
                hasJoined = false,
                userId = null,
                inviteCode = null,
                photoUrl = null,
            ),
        ),
    ),
)

internal fun me(id: String): GroupMember = GroupMember(
    id = id,
    name = "Pierre",
    avatarColor = AvatarColor.BLUE,
    isMe = true,
    hasJoined = true,
    userId = "pierre",
    inviteCode = null,
    photoUrl = null,
)

internal fun joined(
    id: String,
    name: String,
    userId: String,
): GroupMember = GroupMember(
    id = id,
    name = name,
    avatarColor = AvatarColor.LILAC,
    isMe = false,
    hasJoined = true,
    userId = userId,
    inviteCode = null,
    photoUrl = null,
)

internal fun group(
    id: String,
    name: String,
    vararg members: GroupMember,
    currency: GroupCurrency = GroupCurrency.BRL,
): Group = Group(
    id = id,
    name = name,
    type = GroupType.OTHER,
    color = AvatarColor.PEACH,
    shape = GroupShape.SQUARE,
    photo = null,
    currency = currency,
    members = members.toList(),
    isPending = false,
    inviteCode = null,
    isCreatedByMe = true,
    defaultSplit = null,
    updatedAt = 0L,
    simplifiesDebts = false,
    isSimplifyDebtsPending = false,
    simplifyDebtsChangedBy = null,
    simplifyDebtsConflictBy = null,
    reminder = GroupReminder.Default,
    reminderDismissedAt = 0L,
    reminderCountsFrom = 0L,
)

// Why: a bill only one member paid, all of it on another, so the second owes the first that much.
internal fun owes(
    groupId: String,
    fromMemberId: String,
    toMemberId: String,
    amountMinor: Long,
    id: String = "bill-$groupId",
    description: String = "Bill",
    currency: GroupCurrency = GroupCurrency.BRL,
): Expense = Expense(
    id = id,
    groupId = groupId,
    description = description,
    currency = currency,
    amountMinor = amountMinor,
    splitMode = SplitMode.AMOUNT,
    payers = listOf(ExpensePayer(toMemberId, amountMinor)),
    shares = listOf(
        ExpenseShare(
            memberId = fromMemberId,
            amountMinor = amountMinor,
            weight = amountMinor,
        ),
    ),
    items = null,
    categoryId = null,
    spentAt = 0L,
    isPending = false,
    updatedAt = 0L,
    updatedByMemberId = null,
)

// Why: Carla owes you in Floripa and the Churrasco, while you owe her in the Apê.
internal val carlaCharges = listOf(
    ChargeSent(
        groupId = FLORIPA,
        memberId = CARLA_FLORIPA,
        memberName = "Carla",
        amountMinor = 9_840L,
    ),
    ChargeSent(
        groupId = CHURRASCO,
        memberId = CARLA_CHURRASCO,
        memberName = "Carla",
        amountMinor = 3_250L,
    ),
)

internal val simplifiedTripBills = listOf(
    owes(
        groupId = TRIP,
        fromMemberId = DIEGO_TRIP,
        toMemberId = BRUNO_TRIP,
        amountMinor = 6_400L,
        id = "bill-diego",
    ),
    owes(
        groupId = TRIP,
        fromMemberId = BRUNO_TRIP,
        toMemberId = ME_TRIP,
        amountMinor = 6_400L,
        id = "bill-bruno",
    ),
)

// Why: Diego owes Bruno and Bruno owes you the same, which simplified is Diego paying you.
internal fun simplifiedTrip(simplifies: Boolean): Group = group(
    id = TRIP,
    name = "Viagem",
    members = arrayOf(
        me(ME_TRIP),
        joined(
            id = BRUNO_TRIP,
            name = "Bruno",
            userId = "bruno",
        ),
        joined(
            id = DIEGO_TRIP,
            name = "Diego",
            userId = "diego",
        ),
    ),
).copy(simplifiesDebts = simplifies)
