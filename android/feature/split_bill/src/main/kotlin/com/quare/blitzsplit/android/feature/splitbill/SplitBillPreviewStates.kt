package com.quare.blitzsplit.android.feature.splitbill

import com.quare.blitzsplit.android.designsystem.layout.previewInitialsOf
import com.quare.blitzsplit.core.expenses.customcolor.CustomColorState
import com.quare.blitzsplit.core.expenses.domain.model.AppCategory
import com.quare.blitzsplit.core.expenses.domain.model.BillItem
import com.quare.blitzsplit.core.expenses.domain.model.BillItems
import com.quare.blitzsplit.core.expenses.domain.model.CategoryMatch
import com.quare.blitzsplit.core.expenses.domain.model.CategoryTree
import com.quare.blitzsplit.core.expenses.domain.model.ItemSplitMode
import com.quare.blitzsplit.core.expenses.domain.model.RelativeDay
import com.quare.blitzsplit.core.expenses.domain.model.SettledPairChange
import com.quare.blitzsplit.core.expenses.domain.model.SplitEntry
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.feature.splitbill.presentation.model.BillConflict
import com.quare.blitzsplit.feature.splitbill.presentation.model.BillGroup
import com.quare.blitzsplit.feature.splitbill.presentation.model.BillIncomes
import com.quare.blitzsplit.feature.splitbill.presentation.model.BillPerson
import com.quare.blitzsplit.feature.splitbill.presentation.model.BillReceipt
import com.quare.blitzsplit.feature.splitbill.presentation.model.GroupSelection
import com.quare.blitzsplit.feature.splitbill.presentation.model.ItemEditor
import com.quare.blitzsplit.feature.splitbill.presentation.model.ItemPersonRow
import com.quare.blitzsplit.feature.splitbill.presentation.model.ItemsEditor
import com.quare.blitzsplit.feature.splitbill.presentation.model.PaidWith
import com.quare.blitzsplit.feature.splitbill.presentation.model.PayerAmountRow
import com.quare.blitzsplit.feature.splitbill.presentation.model.PayerAmounts
import com.quare.blitzsplit.feature.splitbill.presentation.model.SplitBillUiState
import com.quare.blitzsplit.feature.splitbill.presentation.model.SplitEditor
import com.quare.blitzsplit.feature.splitbill.presentation.model.SplitRow

private const val PREVIEW_SPENT_AT = 1_761_683_400_000L
private const val PREVIEW_TOTAL_MINOR = 31_200L
private const val PREVIEW_DINNER_TOTAL_MINOR = 64_200L
private const val PREVIEW_ME_ID = "pv"
private const val PREVIEW_ANA_ID = "an"
private const val PREVIEW_DIEGO_ID = "di"
private const val PREVIEW_BRUNO_ID = "br"
private const val PREVIEW_TRIP_ID = "vf"
private val previewPeople: List<BillPerson> = listOf(
    BillPerson(
        id = PREVIEW_ME_ID,
        name = "Pierre",
        initials = previewInitialsOf("Pierre"),
        avatarColor = AvatarColor.BLUE,
        photoUrl = null,
        isMe = true,
        hasJoined = true,
    ),
    BillPerson(
        id = PREVIEW_ANA_ID,
        name = "Ana",
        initials = previewInitialsOf("Ana"),
        avatarColor = AvatarColor.GREEN,
        photoUrl = null,
        isMe = false,
        hasJoined = true,
    ),
    BillPerson(
        id = PREVIEW_BRUNO_ID,
        name = "Bruno",
        initials = previewInitialsOf("Bruno"),
        avatarColor = AvatarColor.PEACH,
        photoUrl = null,
        isMe = false,
        hasJoined = true,
    ),
    BillPerson(
        id = "ca",
        name = "Carla",
        initials = previewInitialsOf("Carla"),
        avatarColor = AvatarColor.LILAC,
        photoUrl = null,
        isMe = false,
        hasJoined = true,
    ),
    BillPerson(
        id = "el",
        name = "Elisa",
        initials = previewInitialsOf("Elisa"),
        avatarColor = AvatarColor.SAND,
        photoUrl = null,
        isMe = false,
        hasJoined = true,
    ),
    BillPerson(
        id = PREVIEW_DIEGO_ID,
        name = "Diego",
        initials = previewInitialsOf("Diego"),
        avatarColor = AvatarColor.GREEN,
        photoUrl = null,
        isMe = false,
        hasJoined = false,
    ),
)
private val previewGroups = listOf(
    BillGroup(
        id = PREVIEW_TRIP_ID,
        name = "Viagem Floripa",
        initials = previewInitialsOf("Viagem Floripa"),
        color = AvatarColor.PEACH,
        photoUrl = null,
        memberCount = 6,
    ),
    BillGroup(
        id = "preview-home",
        name = "Apê 302",
        initials = previewInitialsOf("Apê 302"),
        color = AvatarColor.BLUE,
        photoUrl = null,
        memberCount = 2,
    ),
    BillGroup(
        id = "preview-soccer",
        name = "Futebol de quinta",
        initials = previewInitialsOf("Futebol de quinta"),
        color = AvatarColor.GREEN,
        photoUrl = null,
        memberCount = 10,
    ),
    BillGroup(
        id = "preview-barbecue",
        name = "Churrasco de sábado",
        initials = previewInitialsOf("Churrasco de sábado"),
        color = AvatarColor.SAND,
        photoUrl = null,
        memberCount = 8,
    ),
)

internal fun createPreviewBillState(
    amountText: String = "312,00",
    description: String = "Mercado",
    isOnline: Boolean = true,
    splitEditor: SplitEditor? = null,
    isEditing: Boolean = false,
    conflict: BillConflict? = null,
    settledPair: SettledPairChange? = null,
    groupSelection: GroupSelection? = null,
    receipt: BillReceipt? = null,
): SplitBillUiState = SplitBillUiState(
    isEditing = isEditing,
    groupId = PREVIEW_TRIP_ID,
    pickedGroupId = PREVIEW_TRIP_ID,
    groupName = "Viagem Floripa",
    groupInitials = previewInitialsOf("Viagem Floripa"),
    groupColor = AvatarColor.PEACH,
    groupPhotoUrl = null,
    groups = previewGroups,
    groupSelection = groupSelection,
    currency = GroupCurrency.BRL,
    pickedCurrency = null,
    showsSats = false,
    people = previewPeople,
    amountText = amountText,
    description = description,
    hasEditedAmount = true,
    hasEditedDescription = true,
    payerId = splitEditor?.payerIds?.firstOrNull() ?: PREVIEW_ME_ID,
    severalPayers = null,
    payerSelection = null,
    payerAmounts = null,
    spentAt = PREVIEW_SPENT_AT,
    spentDay = RelativeDay.TODAY,
    latestSpentAt = PREVIEW_SPENT_AT,
    split = createPreviewEqualEditor(
        totalMinor = if (amountText.isEmpty() || amountText == "0,00") 0L else PREVIEW_TOTAL_MINOR,
        isAnyoneIn = true,
    ),
    splitEditor = splitEditor,
    isSplitEditorAsDefaultChecked = false,
    itemsEditor = null,
    itemEditor = null,
    itemDeletion = null,
    feeEditor = null,
    defaultSplit = null,
    defaultSplitExceptionId = null,
    splitAsDefault = null,
    incomes = BillIncomes.None,
    categories = CategoryTree.appOnly,
    categoryId = AppCategory.FOOD_MARKET.key,
    isCategoryPicked = false,
    categoryMatches = listOf(
        CategoryMatch(
            term = "mercado",
            categoryId = AppCategory.FOOD_MARKET.key,
            start = 0,
            end = 7,
        ),
    ),
    categoryUsage = mapOf(AppCategory.FOOD_RESTAURANT.key to 3),
    categoryPicker = null,
    categoryForm = null,
    categoryDeletion = null,
    customColors = CustomColorState.idle,
    receipt = receipt,
    receiptCategoryId = null,
    receiptRequest = null,
    conflict = conflict,
    settledPair = settledPair,
    deletion = null,
    isOnline = isOnline,
    isSaving = false,
    isDeleting = false,
    isLoaded = true,
    openedInputs = null,
    paidWith = PaidWith(
        methods = emptyList(),
        methodId = null,
        openedMethodId = null,
        isLoaded = true,
    ),
)

internal fun createPreviewEqualEditor(
    totalMinor: Long = PREVIEW_TOTAL_MINOR,
    isAnyoneIn: Boolean,
): SplitEditor = createPreviewEditor(
    mode = SplitMode.EQUAL,
    totalMinor = totalMinor,
    payerId = PREVIEW_ME_ID,
) { person ->
    SplitRow(
        person = person,
        isIncluded = isAnyoneIn && person.id != PREVIEW_DIEGO_ID,
        valueText = "",
        parts = 1L,
        shareMinor = if (isAnyoneIn && person.id != PREVIEW_DIEGO_ID) 6_240L else null,
    )
}

internal fun createPreviewAmountEditor(): SplitEditor {
    val values = mapOf(
        PREVIEW_ME_ID to "118,00",
        "an" to "132,00",
        PREVIEW_BRUNO_ID to "146,00",
        "ca" to "98,00",
        "el" to "",
        PREVIEW_DIEGO_ID to "64,00",
    )
    return createPreviewEditor(
        mode = SplitMode.AMOUNT,
        totalMinor = PREVIEW_DINNER_TOTAL_MINOR,
        payerId = PREVIEW_BRUNO_ID,
    ) { person ->
        SplitRow(
            person = person,
            isIncluded = true,
            valueText = values.getValue(person.id),
            parts = 1L,
            shareMinor = null,
        )
    }
}

internal fun createPreviewPercentEditor(): SplitEditor {
    val percents = mapOf(
        PREVIEW_ME_ID to 30L,
        "an" to 20L,
        PREVIEW_BRUNO_ID to 20L,
        "ca" to 15L,
        "el" to 15L,
        PREVIEW_DIEGO_ID to 0L,
    )
    return createPreviewEditor(
        mode = SplitMode.PERCENT,
        totalMinor = PREVIEW_TOTAL_MINOR,
        payerId = PREVIEW_ME_ID,
    ) { person ->
        val percent = percents.getValue(person.id)
        SplitRow(
            person = person,
            isIncluded = true,
            valueText = percent.toString(),
            parts = 1L,
            shareMinor = (PREVIEW_TOTAL_MINOR * percent / 100).takeIf { percent > 0 },
        )
    }
}

internal fun createPreviewSharesEditor(): SplitEditor {
    val parts = mapOf(
        PREVIEW_ME_ID to 1L,
        "an" to 2L,
        PREVIEW_BRUNO_ID to 1L,
        "ca" to 1L,
        "el" to 1L,
        PREVIEW_DIEGO_ID to 0L,
    )
    return createPreviewEditor(
        mode = SplitMode.SHARES,
        totalMinor = PREVIEW_TOTAL_MINOR,
        payerId = PREVIEW_ME_ID,
    ) { person ->
        val count = parts.getValue(person.id)
        SplitRow(
            person = person,
            isIncluded = true,
            valueText = "",
            parts = count,
            shareMinor = (5_200L * count).takeIf { count > 0 },
        )
    }
}

private fun createPreviewEditor(
    mode: SplitMode,
    totalMinor: Long,
    payerId: String,
    rowOf: (BillPerson) -> SplitRow,
): SplitEditor = SplitEditor(
    mode = mode,
    rows = previewPeople.map(rowOf),
    totalMinor = totalMinor,
    payerIds = listOf(payerId),
    currency = GroupCurrency.BRL,
    showsSats = false,
    items = null,
)

// Why: "Várias pessoas pagaram" once it adds up, as the canvas draws it: Você R$ 200,00 and Ana R$ 112,00.
internal fun createPreviewPayerAmounts(): PayerAmounts {
    val paid = mapOf(PREVIEW_ME_ID to "200,00", PREVIEW_ANA_ID to "112,00")
    return PayerAmounts(
        rows = previewPeople.map { person ->
            PayerAmountRow(
                memberId = person.id,
                person = person,
                amountText = paid[person.id].orEmpty(),
            )
        },
        totalMinor = PREVIEW_TOTAL_MINOR,
        currency = GroupCurrency.BRL,
        showsSats = false,
    )
}

/*
 * Why: "Jantar no Ostradamus" as the canvas draws 7.5, Bruno paying R$ 642,00: the items with who had them, or a
 * receipt just read with nobody marked yet (7.5b).
 */
internal fun createPreviewItemsState(hasOwners: Boolean): SplitBillUiState {
    fun createItem(
        id: String,
        name: String,
        quantity: Long,
        unitMinor: Long,
        mode: ItemSplitMode,
        vararg who: Pair<String, Long>,
    ): BillItem = BillItem(
        id = id,
        name = name,
        quantity = quantity,
        unitPriceMinor = unitMinor,
        mode = mode,
        entries = if (hasOwners) who.map { SplitEntry(it.first, it.second) } else emptyList(),
    )
    val items = listOf(
        createItem(
            id = "ost",
            name = "Ostras gratinadas (dúzia)",
            quantity = 2,
            unitMinor = 8_900,
            mode = ItemSplitMode.EQUAL,
            who = arrayOf(
                "pv" to 1,
                "an" to 1,
                "br" to 1,
                "ca" to 1,
            ),
        ),
        createItem(
            id = "seq",
            name = "Sequência de camarão",
            quantity = 1,
            unitMinor = 16_800,
            mode = ItemSplitMode.SHARES,
            who = arrayOf("br" to 2, "el" to 1, "di" to 1),
        ),
        createItem(
            id = "cer",
            name = "Cerveja long neck",
            quantity = 6,
            unitMinor = 1_400,
            mode = ItemSplitMode.UNITS,
            who = arrayOf(
                "pv" to 2,
                "an" to 1,
                "br" to 2,
                "di" to 1,
            ),
        ),
        createItem(
            id = "cai",
            name = "Caipirinha",
            quantity = 3,
            unitMinor = 2_200,
            mode = ItemSplitMode.UNITS,
            who = arrayOf("an" to 1, "ca" to 1, "el" to 1),
        ),
        createItem(
            id = "agu",
            name = "Água com gás",
            quantity = 2,
            unitMinor = 700,
            mode = ItemSplitMode.EQUAL,
            who = arrayOf("ca" to 1, "el" to 1),
        ),
        createItem(
            id = "moq",
            name = "Moqueca de peixe (meia)",
            quantity = 1,
            unitMinor = 6_000,
            mode = ItemSplitMode.AMOUNT,
            who = arrayOf("pv" to 4_000, "ca" to 2_000),
        ),
    )
    val state = createPreviewBillState(
        amountText = "642,00",
        description = "Jantar no Ostradamus",
    ).copy(payerId = PREVIEW_BRUNO_ID)
    return state.copy(
        itemsEditor = ItemsEditor(
            split = BillItems(
                items = items,
                servicePercent = 10L,
                couvertMinor = 250L,
                couvertMemberIds = previewPeople.map { it.id },
                extraMinor = 0L,
                isFromReceipt = !hasOwners,
            ),
            people = previewPeople,
            totalMinor = PREVIEW_DINNER_TOTAL_MINOR,
            payerIds = listOf(PREVIEW_BRUNO_ID),
            currency = GroupCurrency.BRL,
            showsSats = false,
        ),
    )
}

// Why: 7.6, "Cerveja long neck" by units as the canvas draws it, or by value with the moqueca.
internal fun createPreviewItemState(mode: ItemSplitMode): SplitBillUiState {
    val units = mapOf(PREVIEW_ME_ID to 2L, PREVIEW_ANA_ID to 1L, PREVIEW_BRUNO_ID to 2L, PREVIEW_DIEGO_ID to 1L)
    val amounts = mapOf(PREVIEW_ME_ID to "40,00", "ca" to "20,00")
    val isUnits = mode == ItemSplitMode.UNITS
    return createPreviewItemsState(hasOwners = true).copy(
        itemEditor = ItemEditor(
            itemId = "cer",
            name = if (isUnits) "Cerveja long neck" else "Moqueca de peixe (meia)",
            quantity = if (isUnits) 6L else 1L,
            unitPriceText = if (isUnits) "14,00" else "60,00",
            mode = mode,
            rows = previewPeople.map { person ->
                ItemPersonRow(
                    person = person,
                    isIncluded = person.id in units,
                    count = if (isUnits) units[person.id] ?: 0L else 0L,
                    valueText = if (isUnits) "" else amounts[person.id].orEmpty(),
                )
            },
            lastEditedMemberId = null,
            payerIds = listOf(PREVIEW_BRUNO_ID),
            currency = GroupCurrency.BRL,
            showsSats = false,
        ),
    )
}
