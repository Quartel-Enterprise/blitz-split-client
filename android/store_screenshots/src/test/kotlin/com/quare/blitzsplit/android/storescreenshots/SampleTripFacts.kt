package com.quare.blitzsplit.android.storescreenshots

import com.quare.blitzsplit.android.designsystem.layout.previewInitialsOf
import com.quare.blitzsplit.core.expenses.domain.model.BillItemsSplit
import com.quare.blitzsplit.core.expenses.domain.model.BillSplit
import com.quare.blitzsplit.core.expenses.domain.model.Category
import com.quare.blitzsplit.core.expenses.domain.model.CategoryTree
import com.quare.blitzsplit.core.expenses.domain.model.Debt
import com.quare.blitzsplit.core.expenses.domain.model.Expense
import com.quare.blitzsplit.core.expenses.domain.model.ExpensePayer
import com.quare.blitzsplit.core.expenses.domain.model.ExpenseShare
import com.quare.blitzsplit.core.expenses.domain.model.GroupBalances
import com.quare.blitzsplit.core.expenses.domain.model.GroupFace
import com.quare.blitzsplit.core.expenses.domain.model.RelativeDay
import com.quare.blitzsplit.core.expenses.domain.model.Settlement
import com.quare.blitzsplit.core.expenses.domain.model.SplitEntry
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.shared.storescreenshots.SampleBill
import com.quare.blitzsplit.shared.storescreenshots.SampleTrip
import com.quare.blitzsplit.shared.storescreenshots.SampleTrips

internal const val DAY_MILLIS = 86_400_000L

// Friday 23 October 2026, 00:00 UTC: the day the Play shots are "taken". The iOS capture seeds relative to now.
private const val PLAY_SHOTS_DAY_MILLIS = 1_792_713_600_000L

// Why: the README's image (ReadmeHeroScreens) sets the Android phone beside the iPhone, Mac and web captures, which
// count the trip's days back from the day they run, so its "Tue, Oct 20" would sit beside their "Fri, Nov 13".
internal val TODAY_MILLIS: Long =
    if (System.getProperty("readmeHero.outputDir") != null) {
        System.currentTimeMillis() / DAY_MILLIS * DAY_MILLIS
    } else {
        PLAY_SHOTS_DAY_MILLIS
    }
internal const val MINUTE_MILLIS = 60_000L

/** Member ids are the people's indexes, as in SampleTrip's items. */
internal fun memberIdOf(person: Int): String = person.toString()

internal fun avatarColorOf(person: Int): AvatarColor = SampleTrips.avatarColorOf(person)

// Why: the trip group's color, the same on every screen that draws its avatar.
internal val tripColor: AvatarColor = AvatarColor.PEACH

internal fun SampleTrip.faceOf(person: Int): GroupFace = GroupFace(
    initials = previewInitialsOf(people[person]),
    color = avatarColorOf(person),
    photoUrl = photoUrlOf(person),
)

internal fun SampleTrip.initialsOf(person: Int): String = previewInitialsOf(people[person])

internal fun categoryOf(key: String): Category = CategoryTree.appOnly.resolve(key)

internal fun startOfDayOf(daysAgo: Int): Long = TODAY_MILLIS - daysAgo * DAY_MILLIS

internal fun momentOf(
    daysAgo: Int,
    minuteOfDay: Int,
): Long = startOfDayOf(daysAgo) + minuteOfDay * MINUTE_MILLIS

internal fun relativeDayOf(daysAgo: Int): RelativeDay = when (daysAgo) {
    0 -> RelativeDay.TODAY
    1 -> RelativeDay.YESTERDAY
    else -> RelativeDay.OTHER
}

/**
 * Each person's part of [bill], by index: the items' totals for a bill split by items, an equal fifth otherwise, its
 * cents left over handed out as the app's own split does.
 */
internal fun SampleTrip.sharesOf(bill: SampleBill): Map<Int, Long> {
    val items = bill.items
    val payerIds = bill.payers.map { memberIdOf(it.person) }
    if (items != null) {
        return BillItemsSplit
            .breakdownOf(items, payerIds)
            .people
            .associate { it.memberId.toInt() to it.totalMinor }
    }
    val shares = BillSplit.split(
        totalMinor = bill.totalMinor,
        mode = SplitMode.EQUAL,
        entries = people.indices.map {
            SplitEntry(
                memberId = memberIdOf(it),
                value = 1,
            )
        },
        payerIds = payerIds,
    )
    return checkNotNull(shares) { "${bill.description} doesn't split" }.associate {
        it.memberId.toInt() to it.amountMinor
    }
}

/** What [person] is owed (positive) or owes (negative) for [bill]. */
internal fun SampleTrip.balanceOf(
    bill: SampleBill,
    person: Int,
): Long {
    val paid = bill.payers.filter { it.person == person }.sumOf { it.amountMinor }
    return paid - (sharesOf(bill)[person] ?: 0L)
}

/** Everyone's net in the group's currency, the payment included. */
internal val SampleTrip.netBalances: Map<Int, Long>
    get() = people.indices.associateWith { person ->
        val bills = bills.filter { it.currency == currency }.sumOf { balanceOf(it, person) }
        val payment = when (person) {
            payment.fromPerson -> payment.amountMinor
            payment.toPerson -> -payment.amountMinor
            else -> 0L
        }
        bills + payment
    }

/**
 * Who owes whom in the group's currency, bill by bill, as Balances shows a group with "Simplify debts" off, the way
 * the iOS seed creates it: the app's own GroupBalances works it out from the trip's bills and payment.
 */
internal val SampleTrip.debts: List<Debt>
    get() {
        val expenses = bills.mapIndexed { index, bill ->
            Expense(
                id = "bill-$index",
                groupId = "trip",
                description = bill.description,
                amountMinor = bill.totalMinor,
                currency = bill.currency,
                splitMode = if (bill.items == null) SplitMode.EQUAL else SplitMode.ITEMS,
                payers = bill.payers.map { ExpensePayer(memberIdOf(it.person), it.amountMinor) },
                shares = sharesOf(bill).map { (person, amount) ->
                    ExpenseShare(
                        memberId = memberIdOf(person),
                        amountMinor = amount,
                        weight = amount,
                    )
                },
                items = bill.items,
                categoryId = bill.categoryKey,
                spentAt = momentOf(bill.daysAgo, bill.minuteOfDay),
                isPending = false,
                updatedAt = momentOf(bill.daysAgo, bill.minuteOfDay),
                updatedByMemberId = null,
            )
        }
        val settlement = Settlement(
            id = "payment",
            groupId = "trip",
            fromMemberId = memberIdOf(payment.fromPerson),
            toMemberId = memberIdOf(payment.toPerson),
            amountMinor = payment.amountMinor,
            currency = currency,
            method = payment.method,
            paidAt = momentOf(payment.daysAgo, payment.minuteOfDay),
            isPending = false,
            updatedAt = momentOf(payment.daysAgo, payment.minuteOfDay),
        )
        return GroupBalances
            .createUnsimplified(
                expenses = expenses,
                settlements = listOf(settlement),
                currency = currency,
            ).debts
    }

internal val SampleTrip.me: Int
    get() = SampleTrips.ME.toInt()

/** A sample person's face: an AI-generated portrait (scripts/store-screenshots/faces), which [SamplePhotosComponent] loads. */
internal fun photoUrlOf(person: Int): String = "$FACE_SCHEME$person"

internal const val FACE_SCHEME = "face://person"

/**
 * A sample group's photo: an AI-generated image of the bank (scripts/store-screenshots/bank/groups), loaded as the
 * faces are.
 */
internal fun groupPhotoUrlOf(photo: String): String = "$GROUP_PHOTO_SCHEME$photo"

internal val tripPhotoUrl: String = groupPhotoUrlOf(SampleTrips.TRIP_PHOTO)

internal const val GROUP_PHOTO_SCHEME = "group://"
