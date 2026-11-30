package com.quare.blitzsplit.android.designsystem.format

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.quare.blitzsplit.android.designsystem.R
import com.quare.blitzsplit.core.expenses.domain.model.SettledPairChange
import com.quare.blitzsplit.core.expenses.domain.model.SettledPairOutcome

/*
 * Why: "Elisa já acertou com Bruno depois desta conta. O acerto continua valendo e o saldo é refeito: com a mudança,
 * Elisa volta a dever R$ 20,00 a Bruno.", in Editar conta and in "Apagar esta conta?" (7.4b). A remaining debt that
 * shrinks "fica devendo"; one that grows or flips "passa a dever".
 */
@Composable
fun settledPairSentenceOf(change: SettledPairChange): String {
    val formerMember = stringResource(R.string.designsystem_former_member)
    val payer = change.payerName ?: formerMember
    val receiver = change.receiverName ?: formerMember
    val head = when {
        change.payerIsMe -> stringResource(R.string.designsystem_settled_pair_i_paid, receiver)
        change.receiverIsMe -> stringResource(R.string.designsystem_settled_pair_paid_me, payer)
        else -> stringResource(R.string.designsystem_settled_pair_paid, payer, receiver)
    }
    return listOf(
        head,
        stringResource(R.string.designsystem_settled_pair_redone),
        outcomeOf(change, formerMember),
    ).joinToString(wordGapUi())
}

@Composable
private fun outcomeOf(
    change: SettledPairChange,
    formerMember: String,
): String {
    // Why: the payment's own currency, which a group with money in two of them doesn't share with its bills.
    val money = rememberMoneyFormatter(change.currency)
    val debtor = change.debtorName ?: formerMember
    val creditor = change.creditorName ?: formerMember
    val amount = money.toText(change.amountMinor)
    val (named, iOwe, owesMe) = when (change.outcome) {
        SettledPairOutcome.OWES_AGAIN -> Triple(
            first = R.string.designsystem_settled_pair_owes_again,
            second = R.string.designsystem_settled_pair_i_owe_again,
            third = R.string.designsystem_settled_pair_owes_me_again,
        )

        SettledPairOutcome.OWES -> Triple(
            first = R.string.designsystem_settled_pair_owes,
            second = R.string.designsystem_settled_pair_i_owe,
            third = R.string.designsystem_settled_pair_owes_me,
        )

        SettledPairOutcome.OWES_LESS -> Triple(
            first = R.string.designsystem_settled_pair_owes_less,
            second = R.string.designsystem_settled_pair_i_owe_less,
            third = R.string.designsystem_settled_pair_owes_me_less,
        )

        SettledPairOutcome.EVEN -> return when {
            change.debtorIsMe -> stringResource(R.string.designsystem_settled_pair_even_with_me, creditor)
            change.creditorIsMe -> stringResource(R.string.designsystem_settled_pair_even_with_me, debtor)
            else -> stringResource(R.string.designsystem_settled_pair_even, debtor, creditor)
        }
    }
    return when {
        change.debtorIsMe -> stringResource(iOwe, amount, creditor)
        change.creditorIsMe -> stringResource(owesMe, debtor, amount)
        else -> stringResource(named, debtor, amount, creditor)
    }
}
