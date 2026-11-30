package com.quare.blitzsplit.core.expenses.domain.model

import com.quare.blitzsplit.core.model.GroupCurrency

// Why: the rules of "Rachar conta", the same the API's check keeps.
object ExpenseRules {
    const val DESCRIPTION_MAX_LENGTH = 100

    // Why: "até R$ 100 milhões", in the major unit of the bill's currency, unless it has a cap of its own below.
    private const val MAX_AMOUNT_MAJOR = 100_000_000L

    // Why: 100 million rupiah is only about US$ 6,000, less than a week's villa in Bali; this is about US$ 6 million.
    private const val MAX_RUPIAH = 100_000_000_000L

    /*
     * Why: 100 million dong is only about US$ 4,000, a month's rent in Hanoi for a few friends; this is about
     * US$ 4 million.
     */
    private const val MAX_DONG = 100_000_000_000L

    /*
     * Why: 100 million kip is only about US$ 4,500, a week's trip around Laos for a few friends; this is about
     * US$ 4.5 million, the API's cap for it too.
     */
    private const val MAX_KIP = 100_000_000_000L

    /*
     * Why: 100 million rials is less than US$ 100 (about a million rials a dollar in 2026), not even a dinner out in
     * Tehran; this is about US$ 5 million, and keeps room as the rial falls.
     */
    private const val MAX_RIAL = 5_000_000_000_000L

    // Why: never more bitcoin than will ever exist.
    private const val MAX_BITCOIN = 21_000_000L

    // Why: below the ether there is (about 120 million), and the most the web's numbers count to the unit (9e15).
    private const val MAX_ETHER = 90_000_000L

    fun maxAmountMinorFor(currency: GroupCurrency): Long = when (currency) {
        GroupCurrency.BTC -> MAX_BITCOIN
        GroupCurrency.ETH -> MAX_ETHER
        GroupCurrency.IDR -> MAX_RUPIAH
        GroupCurrency.VND -> MAX_DONG
        GroupCurrency.LAK -> MAX_KIP
        GroupCurrency.IRR -> MAX_RIAL
        else -> MAX_AMOUNT_MAJOR
    } * minorPerMajorFor(currency)

    fun isAmountValid(
        amountMinor: Long?,
        currency: GroupCurrency,
    ): Boolean = currency.isKnown && amountMinor != null && amountMinor in 1..maxAmountMinorFor(currency)

    fun isDescriptionValid(description: String): Boolean = description.isNotBlank()

    /*
     * Why: what the API's expense_adds_up check keeps, so a bill it would refuse never waits in the sync queue for
     * good: at least one payer and one share, each member once in each, no negative amount, both adding up to the
     * total, and the percentages adding up to 100 for "Porcentagem".
     */
    fun isSplitValid(
        amountMinor: Long,
        splitMode: SplitMode,
        payers: List<ExpensePayer>,
        shares: List<ExpenseShare>,
        items: BillItems?,
    ): Boolean = areItemsValid(
        splitMode = splitMode,
        payers = payers,
        shares = shares,
        items = items,
    ) &&
        payers.isNotEmpty() &&
        shares.isNotEmpty() &&
        payers.distinctBy { it.memberId }.size == payers.size &&
        shares.distinctBy { it.memberId }.size == shares.size &&
        payers.all { it.amountMinor >= 0 } &&
        shares.all { it.amountMinor >= 0 && it.weight >= 0 } &&
        payers.sumOf { it.amountMinor } == amountMinor &&
        shares.sumOf { it.amountMinor } == amountMinor &&
        (splitMode.savedMode != SplitMode.PERCENT || shares.sumOf { it.weight } == BillSplit.FULL_PERCENT)

    // Why: a bill split by its items holds them well formed, with the very shares they give; any other holds none.
    private fun areItemsValid(
        splitMode: SplitMode,
        payers: List<ExpensePayer>,
        shares: List<ExpenseShare>,
        items: BillItems?,
    ): Boolean {
        if (splitMode != SplitMode.ITEMS) return items == null
        if (items == null || !BillItemsSplit.isWellFormed(items)) return false
        return BillItemsSplit.sharesOf(items, payers.map { it.memberId }) == shares
    }

    // Why: never ends on half of an emoji, which would leave a lone surrogate on the way to JSON and Postgres.
    fun toCapped(description: String): String = toCapped(description, DESCRIPTION_MAX_LENGTH)

    // Why: the same for any text the bill keeps, such as an item's name.
    fun toCapped(
        text: String,
        maxLength: Int,
    ): String {
        val capped = text.take(maxLength)
        return if (capped.lastOrNull()?.isHighSurrogate() == true) capped.dropLast(1) else capped
    }

    fun minorPerMajorFor(currency: GroupCurrency): Long = currency.minorPerMajor
}
