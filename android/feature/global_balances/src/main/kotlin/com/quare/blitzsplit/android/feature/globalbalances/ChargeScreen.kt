package com.quare.blitzsplit.android.feature.globalbalances

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quare.blitzsplit.android.designsystem.component.AvatarBadge
import com.quare.blitzsplit.android.designsystem.component.InfoNoteBanner
import com.quare.blitzsplit.android.designsystem.component.freeTextKeyboardOptions
import com.quare.blitzsplit.android.designsystem.format.nameListOf
import com.quare.blitzsplit.android.designsystem.format.rememberMoneyFormatter
import com.quare.blitzsplit.android.designsystem.format.wordGapUi
import com.quare.blitzsplit.android.designsystem.layout.alertDialogPane
import com.quare.blitzsplit.android.designsystem.theme.positiveAmountColor
import com.quare.blitzsplit.android.platform.copyText
import com.quare.blitzsplit.android.platform.shareText
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.PaymentKey
import com.quare.blitzsplit.core.model.PaymentKeyType
import com.quare.blitzsplit.core.navigation.Route
import com.quare.blitzsplit.feature.globalbalances.presentation.model.ChargeDraft
import com.quare.blitzsplit.feature.globalbalances.presentation.model.ChargeUiAction
import com.quare.blitzsplit.feature.globalbalances.presentation.model.ChargeUiEvent
import com.quare.blitzsplit.feature.globalbalances.presentation.viewmodel.ChargeViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import com.quare.blitzsplit.android.designsystem.R as DesignR

/*
 * Why: "Cobrar" moves no money and sends nothing by itself: a message to edit, Enviar for the system's share sheet and
 * Copiar mensagem. Its own route over the screen that opened it (Saldos, a contact's profile): a bottom sheet on a
 * phone, a 560dp dialog elsewhere, with that screen under the scrim (a book's right half, FoldDialog).
 */
@Suppress("ktlint:quare:named-arguments-required")
@Composable
fun ChargeScreen(
    route: Route.Charge,
    isDialog: Boolean,
    viewModel: ChargeViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.uiAction.collect { action ->
            when (action) {
                is ChargeUiAction.ShareMessage -> context.shareText(action.message)

                is ChargeUiAction.CopyMessage -> {
                    context.copyText(action.message)
                    // Why: Android 13 and later confirm the copy themselves; older ones get "Copiado".
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        Toast
                            .makeText(
                                context,
                                resources.getString(R.string.global_balances_copied),
                                Toast.LENGTH_SHORT,
                            ).show()
                    }
                }
            }
        }
    }
    // Why: the person's message waits for Room, read in a moment.
    val charge = state.charge ?: return
    ChargeContent(
        charge = charge,
        pixKey = state.pixKey,
        isDialog = isDialog,
        onEvent = viewModel::onEvent,
    )
}

@Composable
internal fun ChargeContent(
    charge: ChargeDraft,
    pixKey: PaymentKey?,
    isDialog: Boolean,
    onEvent: (ChargeUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = charge.name ?: stringResource(DesignR.string.designsystem_former_member)
    val title = stringResource(R.string.global_balances_charge_title, name)
    val padding = Modifier.padding(
        start = 24.dp,
        end = 24.dp,
        bottom = 24.dp,
    )
    if (isDialog) {
        Surface(
            // Why: alertDialogPane already keeps the dialog 280 to 560dp wide.
            modifier = modifier.alertDialogPane(title),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            ChargeColumn(
                charge = charge,
                name = name,
                pixKey = pixKey,
                onEvent = onEvent,
                modifier = padding.padding(top = 24.dp),
            )
        }
    } else {
        ChargeColumn(
            charge = charge,
            name = name,
            pixKey = pixKey,
            onEvent = onEvent,
            modifier = modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .semantics { paneTitle = title }
                .then(padding),
        )
    }
}

@Composable
private fun ChargeColumn(
    charge: ChargeDraft,
    name: String,
    pixKey: PaymentKey?,
    onEvent: (ChargeUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = chargeMessageOf(
        charge = charge,
        name = name,
        pixKey = pixKey,
    )
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ChargeHeader(
            charge = charge,
            name = name,
            onClose = { onEvent(ChargeUiEvent.OnDismissed) },
        )
        if (charge.isGuest) {
            InfoNoteBanner(text = stringResource(R.string.global_balances_charge_guest, name))
        }
        OutlinedTextField(
            value = message,
            onValueChange = { onEvent(ChargeUiEvent.OnMessageChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.global_balances_charge_message)) },
            minLines = 3,
            keyboardOptions = freeTextKeyboardOptions,
        )
        if (pixKey != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.global_balances_charge_pix),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(
                            R.string.global_balances_charge_pix_key,
                            keyTypeOf(pixKey.type),
                            pixKey.value,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = charge.includesPixKey,
                    onCheckedChange = { onEvent(ChargeUiEvent.OnPixKeyToggled(it)) },
                    enabled = charge.canTogglePixKey,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onEvent(ChargeUiEvent.OnCopyClicked(message)) },
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.global_balances_charge_copy))
            }
            Button(
                onClick = { onEvent(ChargeUiEvent.OnShareClicked(message)) },
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.global_balances_charge_send),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ChargeHeader(
    charge: ChargeDraft,
    name: String,
    onClose: () -> Unit,
) {
    val money = rememberMoneyFormatter(charge.currency)
    val groups = if (charge.groupNames.size > 1) {
        pluralStringResource(R.plurals.global_balances_groups, charge.groupNames.size, charge.groupNames.size)
    } else {
        charge.groupNames.firstOrNull().orEmpty()
    }
    // Why: where the amount goes in "Te deve %1$s · %2$s", so it can be drawn in the positive green.
    val amountSlot = "\u0000"
    val owes = stringResource(R.string.global_balances_charge_owes, amountSlot, groups)
    val amount = money.toText(charge.amountMinor)
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarBadge(
            initial = charge.initials,
            color = charge.color ?: AvatarColor.default,
            photoUrl = charge.photoUrl,
            size = 48.dp,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(R.string.global_balances_charge_title, name),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = buildAnnotatedString {
                    append(owes.substringBefore(amountSlot))
                    withStyle(
                        SpanStyle(
                            color = positiveAmountColor(),
                            fontWeight = FontWeight.Bold,
                        ),
                    ) {
                        append(amount)
                    }
                    append(owes.substringAfter(amountSlot))
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.global_balances_charge_close))
        }
    }
}

/*
 * Why: the message in this language, from the debt, the groups and, if wanted, the Pix key; a guest's also says what
 * went into the bill. Once edited, the text typed.
 */
@Composable
private fun chargeMessageOf(
    charge: ChargeDraft,
    name: String,
    pixKey: PaymentKey?,
): String {
    val money = rememberMoneyFormatter(charge.currency)
    val amount = money.toText(charge.amountMinor)
    val groupNames = nameListOf(charge.groupNames)
    val from = stringResource(
        if (charge.groupNames.size >
            1
        ) {
            R.string.global_balances_message_groups
        } else {
            R.string.global_balances_message_group
        },
        groupNames,
    )
    val bills = nameListOf(charge.guestBills)
    val paid = charge.guestPaidMinor
    val body = when {
        !charge.isGuest || charge.guestBills.isEmpty() -> stringResource(
            R.string.global_balances_message,
            name,
            amount,
            from,
        )

        paid != null -> stringResource(
            R.string.global_balances_message_guest_paid,
            name,
            amount,
            from,
            bills,
            money.toText(paid),
        )

        else -> stringResource(R.string.global_balances_message_guest, name, amount, from, bills)
    }
    // Why: a pair "Simplificar dívidas" made reads as a mistake to whoever owed someone else, so it says why (13.6b).
    val reroutes = charge.reroutes.map { reroute ->
        stringResource(R.string.global_balances_message_reroute, reroute.groupName, nameListOf(reroute.insteadOfNames))
    }
    val explained = (listOf(body) + reroutes).joinToString(wordGapUi())
    val composed = if (charge.includesPixKey && pixKey != null) {
        stringResource(R.string.global_balances_message_pix, explained, pixKey.value)
    } else {
        explained
    }
    return charge.editedMessage ?: composed
}

@Composable
private fun keyTypeOf(type: PaymentKeyType): String = stringResource(
    when (type) {
        PaymentKeyType.CPF -> R.string.global_balances_key_cpf
        PaymentKeyType.PHONE -> R.string.global_balances_key_phone
        PaymentKeyType.RANDOM -> R.string.global_balances_key_random
        else -> R.string.global_balances_key_email
    },
)
