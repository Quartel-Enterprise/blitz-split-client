package com.quare.blitzsplit.core.expenses.domain.model

import com.quare.blitzsplit.core.groups.domain.model.Group
import com.quare.blitzsplit.core.groups.domain.model.GroupMember
import com.quare.blitzsplit.core.groups.domain.model.Initials
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.toImageUrl
import kotlin.math.abs

// Why: the global Saldos, everyone this device's user has an open balance with, worked out from the device's data.
data class PeopleBalances(
    // Why: the largest net first, whichever its direction.
    val people: List<PersonBalance>,
    // Why: one per currency of the groups' bills and payments, the one with the most groups first.
    val totals: List<PeopleTotal>,
    // Why: this device's user as the most recently active group has them, the payer or receiver of "Acertar".
    val me: GroupMember?,
    /*
     * Why: whoever's groups offset each other to zero overall, left out of people; the watch still shows their pair in
     * each group, since each has its own payment.
     */
    val evenPeople: List<PersonBalance>,
) {
    fun findPersonOrNull(
        key: String,
        currency: String,
    ): PersonBalance? = people.firstOrNull { it.key == key && it.currency.code == currency }

    companion object {
        // Why: nobody with an open balance, what a screen holds before Room's first answer.
        val NONE = PeopleBalances(
            people = emptyList(),
            totals = emptyList(),
            me = null,
            evenPeople = emptyList(),
        )

        private const val USER_KEY_PREFIX = "user:"

        /*
         * Why: groups in the order of their last activity, so a person is named as in the group they were last
         * active in. Each group adds the pair between this device's user and each member, as its own Saldos nets it.
         */
        fun of(
            groups: List<Group>,
            money: Map<String, GroupMoney>,
        ): PeopleBalances {
            val parts = groups.flatMap { group ->
                val ofGroup = money[group.id] ?: GroupMoney.NONE
                partsOf(group, ofGroup)
            }
            val everyone = parts
                .groupBy { it.key to it.currency }
                .map { (keyAndCurrency, ofPerson) ->
                    personOf(
                        key = keyAndCurrency.first,
                        parts = ofPerson,
                        money = money,
                    )
                }
            val people = everyone
                // Why: someone whose groups offset each other to zero owes nothing and is owed nothing.
                .filter { it.netMinor != 0L }
                .withIndex()
                .sortedWith(
                    compareByDescending<IndexedValue<PersonBalance>> { abs(it.value.netMinor) }.thenBy { it.index },
                ).map { it.value }
            return PeopleBalances(
                people = people,
                totals = totalsOf(
                    groups = groups,
                    money = money,
                    people = people,
                ),
                me = groups.firstNotNullOfOrNull { group -> group.members.firstOrNull { it.isMe } },
                evenPeople = everyone.filter { it.netMinor == 0L },
            )
        }

        /*
         * Why: someone who joined is their account in every group. A name nobody joined as is the same person in
         * every group where it is written the same, as a group of friends tracked by one person has them; settling
         * still pays each group its own pair, so two people of one name never move money between groups. Someone no
         * longer in the group is only themselves.
         */
        fun keyOf(member: GroupMember): String = member.userId?.let(::toUserKey) ?: toNameKey(member.name)

        // Why: the key of a name nobody joined as, the same person wherever it is written the same.
        fun toNameKey(name: String): String = "name:${name.lowercase().split(
            delimiters = charArrayOf(' ', '\t', '\n'),
        ).filter { it.isNotEmpty() }.joinToString(" ")}"

        // Why: the key of an account, as keyOf makes it for whoever joined as it (a profile link names the account).
        fun toUserKey(userId: String): String = "$USER_KEY_PREFIX$userId"

        // Why: the account of a person keyOf made from one, whose keys "Pagar Ana" (4.5) shows; null for a name.
        fun userIdOf(key: String): String? =
            key.takeIf { it.startsWith(USER_KEY_PREFIX) }?.removePrefix(USER_KEY_PREFIX)

        private fun goneKeyOf(
            groupId: String,
            memberId: String,
        ): String = "gone:$groupId:$memberId"

        private fun partsOf(
            group: Group,
            money: GroupMoney,
        ): List<Part> {
            val me = group.members.firstOrNull { it.isMe } ?: return emptyList()
            return GroupBalances
                .getByCurrency(
                    group = group,
                    expenses = money.expenses,
                    settlements = money.settlements,
                ).flatMap { (currency, balances) ->
                    partsOf(
                        group = group,
                        currency = currency,
                        balances = balances,
                        me = me,
                    )
                }
        }

        private fun partsOf(
            group: Group,
            currency: GroupCurrency,
            balances: GroupBalances,
            me: GroupMember,
        ): List<Part> = balances.debts
            .filter { it.fromMemberId == me.id || it.toMemberId == me.id }
            .map { debt ->
                val otherId = if (debt.fromMemberId == me.id) debt.toMemberId else debt.fromMemberId
                val other = group.members.firstOrNull { it.id == otherId }
                Part(
                    key = other?.let(::keyOf) ?: goneKeyOf(group.id, otherId),
                    group = group,
                    currency = currency,
                    member = other,
                    balance = PersonGroupBalance(
                        groupId = group.id,
                        groupName = group.name,
                        groupInitials = Initials.of(group.name),
                        groupColor = group.color,
                        groupPhotoUrl = group.photo?.toImageUrl(),
                        memberId = otherId,
                        meMemberId = me.id,
                        amountMinor = if (debt.toMemberId == me.id) debt.amountMinor else -debt.amountMinor,
                        isSimplified = balances.isSimplified,
                        insteadOfNames = balances
                            .insteadOfOrNull(debt.fromMemberId, debt.toMemberId)
                            .orEmpty()
                            .mapNotNull { id -> group.members.firstOrNull { it.id == id }?.name },
                    ),
                )
            }

        private fun personOf(
            key: String,
            parts: List<Part>,
            money: Map<String, GroupMoney>,
        ): PersonBalance {
            val named = parts.firstOrNull { it.member != null }?.member
            val netMinor = parts.sumOf { it.balance.amountMinor }
            val isGuest = named != null && parts.none { it.member?.hasJoined == true }
            val guestBills = if (isGuest) guestExpensesOf(parts, money) else emptyList()
            return PersonBalance(
                key = key,
                name = named?.name,
                face = named?.let(::faceOf),
                currency = parts.first().currency,
                netMinor = netMinor,
                groups = parts.map { it.balance },
                isGuest = isGuest,
                guestBills = guestBills
                    .sortedByDescending { (_, expense) -> expense.spentAt }
                    .map { (_, expense) -> expense.description }
                    .distinct(),
                guestPaidMinor = if (isGuest) guestPaidOf(guestBills, netMinor) else null,
            )
        }

        // Why: the bills a guest has a part in, with their member in that bill's group, in the currency of this net.
        private fun guestExpensesOf(
            parts: List<Part>,
            money: Map<String, GroupMoney>,
        ): List<Pair<String, Expense>> = parts.flatMap { part ->
            money[part.group.id]
                ?.expenses
                .orEmpty()
                .filter { expense ->
                    expense.currency == part.currency && expense.shares.any { it.memberId == part.balance.memberId }
                }.map { part.balance.memberId to it }
        }

        private fun guestPaidOf(
            bills: List<Pair<String, Expense>>,
            netMinor: Long,
        ): Long? {
            val shareMinor = bills.sumOf { (memberId, expense) -> expense.shareOf(memberId) }
            val paidMinor = bills.sumOf { (memberId, expense) -> expense.paidAmountOf(memberId) }
            return paidMinor.takeIf { it > 0 && shareMinor - it == netMinor }
        }

        // Why: a currency counts once for each group that has money in it, its default currency too.
        private fun totalsOf(
            groups: List<Group>,
            money: Map<String, GroupMoney>,
            people: List<PersonBalance>,
        ): List<PeopleTotal> = groups
            .flatMap { group ->
                val ofGroup = money[group.id] ?: GroupMoney.NONE
                GroupBalances.currenciesOf(
                    group = group,
                    expenses = ofGroup.expenses,
                    settlements = ofGroup.settlements,
                )
            }.groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<GroupCurrency, Int>> { it.value }.thenBy { it.key.code },
            ).map { (currency, _) ->
                val ofCurrency = people.filter { it.currency == currency }
                val receiving = ofCurrency.filter { it.netMinor > 0 }
                val paying = ofCurrency.filter { it.netMinor < 0 }
                PeopleTotal(
                    currency = currency,
                    netMinor = ofCurrency.sumOf { it.netMinor },
                    toReceiveMinor = receiving.sumOf { it.netMinor },
                    toPayMinor = -paying.sumOf { it.netMinor },
                    toReceiveCount = receiving.size,
                    toPayCount = paying.size,
                )
            }
    }

    private class Part(
        val key: String,
        val group: Group,
        val currency: GroupCurrency,
        val member: GroupMember?,
        val balance: PersonGroupBalance,
    )
}
