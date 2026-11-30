package com.quare.blitzsplit.android.feature.groups

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quare.blitzsplit.android.designsystem.component.AvatarStackRow
import com.quare.blitzsplit.android.designsystem.component.GroupBadge
import com.quare.blitzsplit.android.designsystem.component.PendingIndicator
import com.quare.blitzsplit.android.designsystem.component.StackFace
import com.quare.blitzsplit.android.designsystem.component.amountColorOf
import com.quare.blitzsplit.android.designsystem.component.groupedRowShapeOf
import com.quare.blitzsplit.android.designsystem.component.rememberGroupSharedModifiers
import com.quare.blitzsplit.android.designsystem.component.selectableRowColorOf
import com.quare.blitzsplit.android.designsystem.format.DateTimeTextFormatter
import com.quare.blitzsplit.android.designsystem.format.rememberDateTimeTextFormatter
import com.quare.blitzsplit.android.designsystem.format.rememberMoneyFormatter
import com.quare.blitzsplit.feature.groups.presentation.model.ActivityAge
import com.quare.blitzsplit.feature.groups.presentation.model.GroupBalanceKind
import com.quare.blitzsplit.feature.groups.presentation.model.GroupRow
import com.quare.blitzsplit.feature.groups.presentation.model.GroupRowDetail
import com.quare.blitzsplit.feature.groups.presentation.model.GroupsUiEvent
import com.quare.blitzsplit.feature.groups.presentation.model.GroupsUiState
import com.quare.blitzsplit.feature.groups.presentation.model.LastActivity
import com.quare.blitzsplit.feature.groups.presentation.model.MemberFace

// Why: Room and the layout are still being read (a first download draws its own card and rows instead).
internal val GroupsUiState.isReadingGroups: Boolean
    get() = !hasLoadedGroups && firstDownload == null

// Why: what isn't a card of the grid takes the whole line, so the list is a grid of one column.
internal val fullLine: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

/*
 * Why: the home's list: "Saldo geral", the open groups by their latest activity, as rows or as the grid's cards, and,
 * collapsed, the settled ones, always rows. A row or a card opens the group; its ⋮ menu and its long press hold the
 * group's actions. "Buscar" takes the list's place (GroupsSearchPane).
 */
internal fun LazyGridScope.groupsListItems(
    state: GroupsUiState,
    onEvent: (GroupsUiEvent) -> Unit,
    onLongPress: (GroupRow) -> Unit,
    // Why: the group open beside the list in a list and detail, its row or card highlighted; null on a phone.
    selectedGroupId: String?,
    // Why: a phone lying down keeps "Saldo geral" still in the column beside the list (GroupsSideColumn).
    showsSummary: Boolean = true,
) {
    val firstDownload = state.firstDownload
    if (state.isReadingGroups) {
        groupsSkeletonItems(showsSummary)
        return
    }
    // Why: "Trazendo seus grupos" takes Saldo geral's place while the first download brings the groups down.
    if (showsSummary) {
        item(
            key = if (firstDownload != null) "first-download" else "summary",
            span = fullLine,
            contentType = "summary",
        ) {
            if (firstDownload != null) {
                GroupsFirstDownloadCard(
                    progress = firstDownload,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            } else {
                GroupsSummaryCard(
                    summary = state.summary,
                    onEvent = onEvent,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
    }
    val open = state.openGroups
    item(
        key = "open-header",
        span = fullLine,
        contentType = "header",
    ) {
        OpenHeader(
            count = open.size,
            state = state,
            onEvent = onEvent,
        )
    }
    if (state.showsNoOpenGroups) {
        item(
            key = "no-open",
            span = fullLine,
            contentType = "empty",
        ) {
            Text(
                text = stringResource(R.string.groups_no_open),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (state.showsGrid) {
        items(
            items = open,
            key = { group -> group.id },
            contentType = { "card" },
        ) { group ->
            GroupGridCard(
                group = group,
                isSelected = group.id == selectedGroupId,
                size = state.layout.gridSize,
                isOnline = state.exit.isOnline,
                onEvent = onEvent,
                onLongPress = { onLongPress(group) },
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
    } else {
        itemsIndexed(
            items = open,
            key = { _, group -> group.id },
            span = { _, _ -> fullLine() },
            contentType = { _, _ -> "group" },
        ) { index, group ->
            GroupListRow(
                group = group,
                isSelected = group.id == selectedGroupId,
                shape = groupedRowShapeOf(index, open.size),
                isOnline = state.exit.isOnline,
                onEvent = onEvent,
                onLongPress = { onLongPress(group) },
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }
    }
    firstDownload?.let { groupSkeletonItems(it.placeholderCount) }
    val settled = state.settledGroups
    if (settled.isEmpty()) return
    item(
        key = "settled-header",
        span = fullLine,
        contentType = "header",
    ) {
        SettledToggle(
            count = settled.size,
            isExpanded = state.showsSettledGroups,
            onToggle = { onEvent(GroupsUiEvent.OnShowSettledChanged(!state.showsSettledGroups)) },
        )
    }
    if (!state.showsSettledGroups) return
    itemsIndexed(
        items = settled,
        key = { _, group -> group.id },
        span = { _, _ -> fullLine() },
        contentType = { _, _ -> "group" },
    ) { index, group ->
        GroupListRow(
            group = group,
            isSelected = group.id == selectedGroupId,
            shape = groupedRowShapeOf(index, settled.size),
            isOnline = state.exit.isOnline,
            onEvent = onEvent,
            onLongPress = { onLongPress(group) },
            modifier = Modifier.padding(bottom = 2.dp),
        )
    }
}

@Composable
private fun OpenHeader(
    count: Int,
    state: GroupsUiState,
    onEvent: (GroupsUiEvent) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 4.dp,
                top = 12.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.groups_open_count, count),
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GroupsDisplayMenu(
            layout = state.layout,
            canPickGridSize = state.canPickGridSize,
            onEvent = onEvent,
        )
        FilledTonalButton(onClick = { onEvent(GroupsUiEvent.OnCreateGroupClicked) }) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.groups_new_group),
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

@Composable
private fun SettledToggle(
    count: Int,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    val rotation by animateFloatAsState(if (isExpanded) 180f else 0f)
    TextButton(
        onClick = onToggle,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = 12.dp,
                bottom = 4.dp,
            ).heightIn(min = 48.dp),
    ) {
        Text(
            text = stringResource(R.string.groups_settled_count, count),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Icon(
            imageVector = Icons.Outlined.ExpandMore,
            contentDescription = null,
            modifier = Modifier.rotate(rotation),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GroupListRow(
    group: GroupRow,
    isSelected: Boolean,
    shape: Shape,
    isOnline: Boolean,
    onEvent: (GroupsUiEvent) -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val money = rememberMoneyFormatter(group.currency)
    val dates = rememberDateTimeTextFormatter()
    val shared = rememberGroupSharedModifiers(group.id)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { selected = isSelected },
        shape = shape,
        color = selectableRowColorOf(isSelected),
    ) {
        Row(
            modifier = Modifier
                .combinedClickable(
                    onClick = { onEvent(GroupsUiEvent.OnGroupClicked(group.id)) },
                    onLongClickLabel = stringResource(R.string.groups_actions_title, group.name),
                    onLongClick = onLongPress,
                ).padding(
                    start = 16.dp,
                    end = 4.dp,
                    top = 14.dp,
                    bottom = 14.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GroupBadge(
                initials = group.initials,
                color = group.color,
                photoUrl = group.photoUrl,
                modifier = shared.avatar,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = group.name,
                    modifier = shared.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (group.usesTwoNameLines) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                GroupMetaRow(
                    group = group,
                    facesModifier = shared.faces,
                    detail = detailTextOf(
                        group = group,
                        amountText = money::toAmountText,
                        dates = dates,
                    ),
                    ringColor = selectableRowColorOf(isSelected),
                )
            }
            if (group.isSettled) {
                SettledLabel()
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = money.toSignedText(group.netMinor),
                        modifier = shared.balance,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = amountColorOf(group.netMinor),
                        maxLines = 1,
                    )
                    Text(
                        text = stringResource(balanceLabelOf(group.balanceKind)),
                        modifier = shared.balanceWord,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            GroupRowMenuButton(
                group = group,
                isOnline = isOnline,
                onEvent = onEvent,
            )
        }
    }
}

@Composable
internal fun SettledLabel() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Check,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.groups_balance_everyone_settled),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GroupMetaRow(
    group: GroupRow,
    detail: String,
    ringColor: Color,
    // Why: the faces fly into the group's own faces under its header (beta feedback of 2026-11-16).
    facesModifier: Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MemberFacesRow(
            group = group,
            ringColor = ringColor,
            modifier = facesModifier,
        )
        if (group.isPending) PendingIndicator()
        Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// Why: the faces only show who is in it; TalkBack reads the member count instead.
@Composable
internal fun MemberFacesRow(
    group: GroupRow,
    ringColor: Color,
    modifier: Modifier = Modifier,
) {
    val members = membersTextOf(group.memberCount)
    FacesRow(
        faces = group.faces,
        extraCount = group.extraMemberCount,
        size = 22.dp,
        ringColor = ringColor,
        modifier = modifier.clearAndSetSemantics { contentDescription = members },
    )
}

// Why: the faces the ViewModel picked and "+N" for the rest: a group's members, or who paid a bill on Início.
@Composable
internal fun FacesRow(
    faces: List<MemberFace>,
    extraCount: Int,
    size: Dp,
    ringColor: Color,
    modifier: Modifier = Modifier,
) {
    AvatarStackRow(
        faces = faces.map {
            StackFace(
                initials = it.initial,
                color = it.color,
                photoUrl = it.photoUrl,
            )
        },
        extraCount = extraCount,
        size = size,
        ringColor = ringColor,
        modifier = modifier,
        ringWidth = 1.5.dp,
    )
}

@Composable
internal fun membersTextOf(count: Int): String = if (count == 1) {
    stringResource(R.string.groups_only_you)
} else {
    pluralStringResource(R.plurals.groups_member_count, count, count)
}

// Why: "na fila · Mercado", "você recebe 120,00 e deve 218,00", "outros ainda acertam" or the last activity.
@Composable
internal fun detailTextOf(
    group: GroupRow,
    amountText: (Long) -> String,
    dates: DateTimeTextFormatter,
): String = when (group.detail) {
    GroupRowDetail.QUEUED ->
        group.pendingBillDescription
            ?.let { stringResource(R.string.groups_meta_queued_bill, it) }
            ?: stringResource(R.string.groups_meta_queued)

    GroupRowDetail.MIXED -> stringResource(
        R.string.groups_meta_mixed,
        amountText(group.receivesMinor),
        amountText(group.owesMinor),
    )

    GroupRowDetail.OTHERS_STILL_SETTLING -> stringResource(R.string.groups_meta_others_settling)

    GroupRowDetail.INVITE_SOMEONE -> stringResource(R.string.groups_meta_invite)

    GroupRowDetail.EVERYONE_SETTLED -> stringResource(
        R.string.groups_meta_everyone_settled,
        membersTextOf(group.memberCount),
        dates.toDateText(group.lastActivity.epochMillis),
    )

    GroupRowDetail.ACTIVITY -> activityTextOf(group.lastActivity, dates)
}

// Why: "hoje", "ontem", "3 dias", "1 semana" or "3 de out.".
@Composable
private fun activityTextOf(
    activity: LastActivity,
    dates: DateTimeTextFormatter,
): String = when (activity.age) {
    ActivityAge.TODAY -> stringResource(R.string.groups_activity_today)
    ActivityAge.YESTERDAY -> stringResource(R.string.groups_activity_yesterday)
    ActivityAge.DAYS -> pluralStringResource(R.plurals.groups_activity_days, activity.count, activity.count)
    ActivityAge.WEEKS -> pluralStringResource(R.plurals.groups_activity_weeks, activity.count, activity.count)
    ActivityAge.DATE -> dates.toDateText(activity.epochMillis)
}

internal fun balanceLabelOf(kind: GroupBalanceKind): Int = when (kind) {
    GroupBalanceKind.TO_RECEIVE -> R.string.groups_balance_to_receive
    GroupBalanceKind.YOU_OWE -> R.string.groups_balance_you_owe
    GroupBalanceKind.YOU_ARE_SETTLED -> R.string.groups_balance_you_are_settled
    GroupBalanceKind.NO_EXPENSES -> R.string.groups_no_expenses
    GroupBalanceKind.EVERYONE_SETTLED -> R.string.groups_balance_everyone_settled
}
