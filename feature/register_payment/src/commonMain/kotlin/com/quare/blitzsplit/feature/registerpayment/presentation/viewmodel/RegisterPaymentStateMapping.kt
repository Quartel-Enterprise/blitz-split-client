package com.quare.blitzsplit.feature.registerpayment.presentation.viewmodel

import com.quare.blitzsplit.core.expenses.domain.model.AmountInput
import com.quare.blitzsplit.core.expenses.domain.model.RelativeDay
import com.quare.blitzsplit.core.expenses.domain.model.SettlementMethod
import com.quare.blitzsplit.core.expenses.domain.model.TypedText
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.PaymentMethod
import com.quare.blitzsplit.core.navigation.Route
import com.quare.blitzsplit.feature.registerpayment.presentation.model.RegisterPaymentUiState
import software.quare.loadable.Loadable

internal fun createInitialRegisterPaymentUiState(
    route: Route,
    now: Long,
    paidDay: RelativeDay,
): RegisterPaymentUiState = RegisterPaymentUiState(
    currency = GroupCurrency.BRL,
    showsSats = false,
    from = null,
    to = null,
    debtMinor = 0L,
    groupParts = emptyList(),
    amountText = "",
    hasEditedAmount = false,
    method = SettlementMethod.PIX,
    openedMethod = SettlementMethod.PIX,
    paidAt = now,
    openedPaidAt = now,
    paidDay = paidDay,
    latestPaidAt = now,
    isOnline = true,
    isSaving = false,
    isLoaded = false,
    receiverKeys = Loadable.Loading,
    areReceiverKeysUnknown = false,
    groupName = null,
    keyMethod = PaymentMethod.PIX,
    showsPix = true,
    offersReceiverKeys = (route as? Route.RegisterPayment)?.offersReceiverKeys ?: true,
    prefersForm = false,
    pixCode = null,
    pixQrCode = null,
    simplifiedNote = null,
    simplifyChange = null,
)

// Why: a language whose separator is neither (Arabic's "٫") would fill in text AmountInput can't read back.
internal fun formatPaymentAmount(
    amountMinor: Long,
    currency: GroupCurrency,
    showsSats: Boolean,
    decimalSeparator: Char,
): String = AmountInput.format(
    amountMinor = amountMinor,
    currency = currency,
    showsSats = showsSats,
    decimalSeparator = TypedText.amountSeparatorOf(decimalSeparator),
)

internal fun RegisterPaymentUiState.withShowsSatsUnit(
    showsSats: Boolean,
    decimalSeparator: Char,
): RegisterPaymentUiState = copy(
    showsSats = showsSats,
    amountText = TypedText.toUnit(
        text = amountText,
        currency = currency,
        showedSats = this.showsSats,
        showsSats = showsSats,
        decimalSeparator = decimalSeparator,
    ),
)

internal fun RegisterPaymentUiState.withPaidAtLimitRefreshed(
    now: Long,
    paidDay: RelativeDay,
): RegisterPaymentUiState = copy(
    paidDay = paidDay,
    latestPaidAt = now,
)

internal fun RegisterPaymentUiState.withPaidAtChanged(
    paidAt: Long,
    paidDay: RelativeDay,
    latestPaidAt: Long,
): RegisterPaymentUiState = copy(
    paidAt = paidAt,
    paidDay = paidDay,
    latestPaidAt = latestPaidAt,
)

// Why: the Pix rule turning off moves the form off Pix only while nobody picked it.
internal fun RegisterPaymentUiState.withShowsPixApplied(
    showsPix: Boolean,
    hasPickedMethod: Boolean,
): RegisterPaymentUiState {
    val isMoved = !showsPix && !hasPickedMethod && method == SettlementMethod.PIX
    val newMethod = if (isMoved) SettlementMethod.TRANSFER else method
    // Why: the form opens on the method the rule picks, so that one is not a change.
    return copy(
        showsPix = showsPix,
        method = newMethod,
        openedMethod = if (hasPickedMethod) openedMethod else newMethod,
    )
}
