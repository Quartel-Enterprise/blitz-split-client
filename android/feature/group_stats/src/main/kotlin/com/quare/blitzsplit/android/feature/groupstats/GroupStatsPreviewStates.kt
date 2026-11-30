package com.quare.blitzsplit.android.feature.groupstats

import com.quare.blitzsplit.android.designsystem.layout.previewInitialsOf
import com.quare.blitzsplit.core.expenses.domain.model.AppCategory
import com.quare.blitzsplit.core.expenses.domain.model.CategoryTree
import com.quare.blitzsplit.core.expenses.domain.model.SplitBarColors
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.HomeTab
import com.quare.blitzsplit.core.model.StatsChartType
import com.quare.blitzsplit.core.model.StatsGrain
import com.quare.blitzsplit.feature.groupstats.presentation.model.GroupStatsUiState
import com.quare.blitzsplit.feature.groupstats.presentation.model.RoundedPercents
import com.quare.blitzsplit.feature.groupstats.presentation.model.StatsBar
import com.quare.blitzsplit.feature.groupstats.presentation.model.StatsBiggestExpense
import com.quare.blitzsplit.feature.groupstats.presentation.model.StatsCategoryRow
import com.quare.blitzsplit.feature.groupstats.presentation.model.StatsGrainNote
import com.quare.blitzsplit.feature.groupstats.presentation.model.StatsGrainOption
import com.quare.blitzsplit.feature.groupstats.presentation.model.StatsPayer
import com.quare.blitzsplit.feature.groupstats.presentation.model.StatsPeopleView
import com.quare.blitzsplit.feature.groupstats.presentation.model.StatsPeriod
import com.quare.blitzsplit.feature.groupstats.presentation.model.StatsPeriodOption
import com.quare.blitzsplit.feature.groupstats.presentation.model.StatsPersonRow
import com.quare.blitzsplit.feature.groupstats.presentation.model.StatsRangeStyle
import com.quare.blitzsplit.feature.groupstats.presentation.model.StatsSettler
import com.quare.blitzsplit.feature.groupstats.presentation.model.StatsSettling
import kotlin.time.Duration.Companion.days

// Why: Viagem Floripa as the canvas draws it, 24 to 29 October 2026.
private const val PREVIEW_START = 1_793_329_200_000L
private val previewDay = 1.days.inWholeMilliseconds
private val previewDays = listOf(56_100L, 0L, 0L, 0L, 145_800L, 39_960L)
private val previewPeople = listOf(
    Triple(
        first = "Bruno",
        second = AvatarColor.PEACH,
        third = 48_110L,
    ),
    Triple(
        first = "Pierre",
        second = AvatarColor.BLUE,
        third = 47_110L,
    ),
    Triple(
        first = "Ana",
        second = AvatarColor.GREEN,
        third = 46_310L,
    ),
    Triple(
        first = "Carla",
        second = AvatarColor.LILAC,
        third = 41_990L,
    ),
    Triple(
        first = "Elisa",
        second = AvatarColor.SAND,
        third = 32_990L,
    ),
    Triple(
        first = "Diego",
        second = AvatarColor.GREEN,
        third = 25_350L,
    ),
)
private val previewPercents = RoundedPercents.of(previewPeople.map { it.third })

internal fun createPreviewGroupStatsState(hasBills: Boolean = true): GroupStatsUiState {
    val end = PREVIEW_START + previewDay * (previewDays.size - 1)
    return GroupStatsUiState(
        groupName = "Viagem Floripa",
        currency = GroupCurrency.BRL,
        currencies = listOf(GroupCurrency.BRL, GroupCurrency.USD),
        isTrip = true,
        period = StatsPeriod.ALL,
        periodStartMillis = PREVIEW_START,
        periodEndMillis = end,
        periodRangeStyle = StatsRangeStyle.DAYS,
        periodOptions = listOf(
            StatsPeriodOption(
                period = StatsPeriod.ALL,
                startMillis = PREVIEW_START,
                endMillis = end,
                rangeStyle = StatsRangeStyle.DAYS,
                expenseCount = 7,
            ),
            StatsPeriodOption(
                period = StatsPeriod.CUSTOM,
                startMillis = null,
                endMillis = null,
                rangeStyle = StatsRangeStyle.DAYS,
                expenseCount = 0,
            ),
        ),
        allStartMillis = PREVIEW_START.takeIf { hasBills },
        allEndMillis = end.takeIf { hasBills },
        allRangeStyle = StatsRangeStyle.DAYS,
        totalMinor = if (hasBills) 241_860L else 0L,
        isFirstDownload = false,
        isWaitingForInternet = false,
        expenseCount = if (hasBills) 7 else 0,
        pendingCount = if (hasBills) 1 else 0,
        memberCount = 6,
        averagePerPersonMinor = 40_310L,
        myShareMinor = 47_110L,
        mySharePercent = 19,
        myPaidMinor = 141_600L,
        myPaidCount = 3,
        peopleView = StatsPeopleView.CONSUMPTION,
        people = previewPeople.mapIndexed { index, (name, color, amount) ->
            StatsPersonRow(
                memberId = "member-$index",
                name = name,
                initials = previewInitialsOf(name),
                avatarColor = color,
                photoUrl = null,
                isMe = name == "Pierre",
                amountMinor = amount,
                percent = previewPercents[index],
                color = SplitBarColors.getAt(index),
            )
        },
        chartType = StatsChartType.BARS,
        grain = StatsGrain.DAY,
        grains = StatsGrain.entries.map {
            StatsGrainOption(
                it,
                isEnabled = it == StatsGrain.DAY || it == StatsGrain.WEEK,
            )
        },
        bars = previewDays.mapIndexed { index, amount ->
            StatsBar(
                startMillis = PREVIEW_START + previewDay * index,
                endMillis = PREVIEW_START + previewDay * index,
                amountMinor = amount,
                expenseCount = if (amount > 0) 2 else 0,
                isToday = index == previewDays.lastIndex,
                isPeak = index == 4,
                showsLabel = true,
                showsDot = true,
            )
        },
        chartTicksMinor = listOf(0L, 50_000L, 100_000L, 150_000L),
        chartAverageMinor = previewDays.sum() / previewDays.size,
        grainNotes = listOf(StatsGrainNote.MONTH_AND_YEAR_NEED_LONGER_PERIOD),
        biggestExpense = StatsBiggestExpense(
            expenseId = "boat",
            description = "Passeio de barco",
            spentAt = PREVIEW_START + previewDay * 4 + previewDay / 2,
            payers = listOf(StatsPayer("Pierre", isMe = true)),
            amountMinor = 72_000L,
            isPending = false,
            category = CategoryTree.appOnly.resolve(AppCategory.LEISURE.key),
        ),
        settling = StatsSettling(
            fastest = createPreviewSettler(
                name = "Ana",
                color = AvatarColor.GREEN,
                averageDays = 1,
                openMinor = 0L,
            ),
            slowest = createPreviewSettler(
                name = "Bruno",
                color = AvatarColor.PEACH,
                averageDays = 12,
                openMinor = 8_000L,
            ),
        ),
        categories = createPreviewCategories(),
        isLoaded = true,
        homeTab = HomeTab.GROUPS,
    )
}

private fun createPreviewSettler(
    name: String,
    color: AvatarColor,
    averageDays: Int,
    openMinor: Long,
): StatsSettler = StatsSettler(
    memberId = name,
    name = name,
    initials = previewInitialsOf(name),
    avatarColor = color,
    photoUrl = null,
    isMe = false,
    averageDays = averageDays,
    openMinor = openMinor,
)

// Why: a trip mostly spent on lodging and food, as the canvas draws it.
private fun createPreviewCategories(): List<StatsCategoryRow> {
    val tree = CategoryTree.appOnly
    return listOf(
        Triple(
            first = AppCategory.TRAVEL,
            second = 120_000L,
            third = 50,
        ),
        Triple(
            first = AppCategory.FOOD,
            second = 84_000L,
            third = 35,
        ),
        Triple(
            first = AppCategory.LEISURE,
            second = 36_000L,
            third = 15,
        ),
    ).map { (category, amount, percent) ->
        StatsCategoryRow(
            category = tree.resolve(category.key),
            amountMinor = amount,
            percent = percent,
            barFraction = amount / 120_000.0,
        )
    }
}
