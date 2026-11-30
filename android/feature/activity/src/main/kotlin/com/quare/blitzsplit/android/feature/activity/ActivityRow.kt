package com.quare.blitzsplit.android.feature.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quare.blitzsplit.android.designsystem.component.AvatarBadge
import com.quare.blitzsplit.android.designsystem.component.GroupAvatarShape
import com.quare.blitzsplit.android.designsystem.component.GroupPhotoImage
import com.quare.blitzsplit.android.designsystem.component.ShimmerBox
import com.quare.blitzsplit.android.designsystem.component.ShimmerRowSkeleton
import com.quare.blitzsplit.android.designsystem.component.groupedRowShapeOf
import com.quare.blitzsplit.android.designsystem.component.opensProfile
import com.quare.blitzsplit.android.designsystem.component.rememberProfileFlightSource
import com.quare.blitzsplit.android.designsystem.component.selectableRowColorOf
import com.quare.blitzsplit.android.designsystem.component.simplifyDebtsIcon
import com.quare.blitzsplit.android.designsystem.format.DateTimeTextFormatter
import com.quare.blitzsplit.android.designsystem.format.forwardArrowUi
import com.quare.blitzsplit.android.designsystem.theme.LocalIsDarkTheme
import com.quare.blitzsplit.android.designsystem.theme.neutralDataColorOf
import com.quare.blitzsplit.android.designsystem.theme.pendingColor
import com.quare.blitzsplit.android.designsystem.theme.toDataColor
import com.quare.blitzsplit.core.activity.domain.model.ActivityKind
import com.quare.blitzsplit.core.activity.domain.model.ActivityType
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.feature.activity.presentation.model.ActivityItem
import com.quare.blitzsplit.feature.activity.presentation.model.ActivityUiEvent

private val groupDotSize = 12.dp

// Why: the small badge on the avatar says what kind of event it is; a deleted target shows the trash.
internal fun iconOf(item: ActivityItem): ImageVector = when {
    item.isTargetDeleted -> Icons.Outlined.Delete
    item.kind == ActivityKind.INVITE_LINK_CHANGED -> Icons.Outlined.Link
    item.kind == ActivityKind.GROUP_CREATED || item.kind == ActivityKind.GROUP_EDITED -> Icons.Outlined.Edit
    else -> iconOf(item.kind.type)
}

internal fun iconOf(type: ActivityType): ImageVector = when (type) {
    ActivityType.BILLS -> Icons.AutoMirrored.Outlined.ReceiptLong
    ActivityType.PAYMENTS -> Icons.Outlined.CheckCircle
    ActivityType.COMMENTS -> Icons.AutoMirrored.Outlined.Chat
    ActivityType.PEOPLE_AND_GROUPS -> Icons.Outlined.PersonAdd
    ActivityType.CHARGES -> Icons.AutoMirrored.Outlined.Send
}

// Why: "Simplificar dívidas" draws its own icon (13.7), a drawable rather than one of Material's.
private val ActivityItem.isSimplifyBadge: Boolean
    get() = kind == ActivityKind.SIMPLIFY_DEBTS_CHANGED && !isTargetDeleted

@Composable
private fun badgeColorsOf(item: ActivityItem): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    return when {
        item.isTargetDeleted -> colors.errorContainer to colors.onErrorContainer

        item.kind.type == ActivityType.BILLS || item.kind.type == ActivityType.CHARGES ->
            colors.primaryContainer to colors.onPrimaryContainer

        item.kind.type == ActivityType.PAYMENTS -> colors.tertiaryContainer to colors.onTertiaryContainer

        item.kind == ActivityKind.SIMPLIFY_DEBTS_CHANGED -> colors.secondaryContainer to colors.onSecondaryContainer

        else -> colors.surfaceContainerHigh to colors.onSurfaceVariant
    }
}

/*
 * Why: who did it, with the kind of event at its corner, as every row and the detail draw it. The face opens their
 * profile (Perfil for this device's user), apart from the row, which opens the item.
 */
@Composable
internal fun ActorAvatarIcon(
    item: ActivityItem,
    onEvent: (ActivityUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val (container, content) = badgeColorsOf(item)
    val rowColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val name = personNameOf(item.actor.name, item.actor.isMe)
    // Why: the face flies into the profile it opens and back (beta feedback of 2026-11-15).
    val flight = rememberProfileFlightSource()
    Box(modifier = modifier) {
        AvatarBadge(
            initial = item.actor.initials,
            color = item.actor.color,
            photoUrl = item.actor.photoUrl,
            modifier = flight.face
                .clip(CircleShape)
                .semantics { if (item.actor.opensProfile) contentDescription = name }
                .opensProfile(
                    flight.toFlyingClickOrNull(
                        { onEvent(ActivityUiEvent.OnActorClicked(item.id)) }.takeIf { item.actor.opensProfile },
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(
                    x = 5.dp,
                    y = 5.dp,
                ).size(20.dp)
                .background(container, CircleShape)
                .border(
                    width = 2.dp,
                    color = rowColor,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (item.isSimplifyBadge) simplifyDebtsIcon() else iconOf(item),
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = content,
            )
        }
    }
}

/*
 * Why: the group's own shape from Grupos in its color's data tone, small before its name, with the group's photo over
 * it when it has one (beta feedback of Nov 15, 2026); the color shows while the photo loads or if it fails to.
 */
@Composable
internal fun GroupDotIcon(
    color: AvatarColor?,
    photoUrl: String?,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current
    Box(
        modifier = modifier
            .size(groupDotSize)
            .background(
                // Why: a group with no color still shows its dot at 3:1, in the neutral's data tone.
                color?.toDataColor(isDark) ?: neutralDataColorOf(isDark),
                GroupAvatarShape,
            ),
    ) {
        GroupPhotoImage(photoUrl)
    }
}

/*
 * Why: one event of the feed: the sentence (bold names, bolder while unread), its detail, the group and the time, the
 * blue dot while unread and the amber one while waiting to go up. A bill's edit opens its changes in the row.
 */
@Composable
internal fun ActivityRow(
    item: ActivityItem,
    index: Int,
    count: Int,
    isExpanded: Boolean,
    isSelected: Boolean,
    dates: DateTimeTextFormatter,
    onEvent: (ActivityUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val unread = stringResource(R.string.activity_unread)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                if (item.isUnread) stateDescription = unread
            },
        shape = groupedRowShapeOf(index, count),
        color = selectableRowColorOf(isSelected),
        onClick = { onEvent(ActivityUiEvent.OnItemClicked(item.id)) },
    ) {
        Column(
            modifier = Modifier.padding(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = if (item.hasChangesToShow) 4.dp else 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ActorAvatarIcon(
                    item = item,
                    onEvent = onEvent,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = sentenceTextOf(item),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (item.isUnread) FontWeight.Medium else FontWeight.Normal,
                    )
                    detailTextOf(item)?.let { detail ->
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    MetaLine(
                        item = item,
                        dates = dates,
                    )
                }
                StatusDotIndicator(item = item)
            }
            if (item.hasChangesToShow) {
                ChangesToggle(
                    item = item,
                    isExpanded = isExpanded,
                    onEvent = onEvent,
                )
            }
        }
    }
}

@Composable
private fun MetaLine(
    item: ActivityItem,
    dates: DateTimeTextFormatter,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GroupDotIcon(
            color = item.groupColor,
            photoUrl = item.groupPhotoUrl,
        )
        Text(
            text = groupAndTimeTextOf(item, dates),
            style = MaterialTheme.typography.bodySmall,
            color = if (item.isPending) {
                pendingColor()
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatusDotIndicator(item: ActivityItem) {
    val color = when {
        item.isUnread -> MaterialTheme.colorScheme.primary
        item.isPending -> pendingColor()
        else -> return
    }
    Box(
        modifier = Modifier
            .padding(top = 6.dp)
            .size(10.dp)
            .background(color, CircleShape),
    )
}

// Why: "Ver mudanças" opens the bill's changes in the row, "Abrir conta" beside it opens the bill.
@Composable
private fun ChangesToggle(
    item: ActivityItem,
    isExpanded: Boolean,
    onEvent: (ActivityUiEvent) -> Unit,
) {
    Column(modifier = Modifier.padding(start = 52.dp)) {
        if (isExpanded) {
            ChangeList(
                item = item,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onEvent(ActivityUiEvent.OnChangesToggled(item.id)) }) {
                Text(
                    stringResource(
                        if (isExpanded) R.string.activity_hide_changes else R.string.activity_show_changes,
                    ),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(if (isExpanded) 180f else 0f),
                )
            }
            if (isExpanded && !item.isTargetDeleted) {
                TextButton(onClick = { onEvent(ActivityUiEvent.OnOpenTargetClicked(item.id)) }) {
                    Text(openLabelOf(item))
                }
            }
        }
    }
}

// Why: "Valor  R$ 612,00 → R$ 642,00", one line per field, as the bill's history writes them; per person for 13.7b.
@Composable
internal fun ChangeList(
    item: ActivityItem,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val simplification = item.simplification
        if (simplification != null) {
            SimplificationChangeList(simplification = simplification)
            return@Column
        }
        item.changes.forEach { change ->
            ChangeLineRow(
                label = fieldLabelOf(change.field),
                before = changeValueTextOf(change.field, change.before),
                after = changeValueTextOf(change.field, change.after),
            )
        }
    }
}

@Composable
internal fun ChangeLineRow(
    label: String,
    before: String,
    after: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = "$label: $before → $after" },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.width(96.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = before,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = forwardArrowUi(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = after,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

// Why: the rows' places while the feed is read or a new device waits for its first page, in the rows' own shape.
@Composable
internal fun ActivityFeedSkeleton(
    count: Int,
    modifier: Modifier = Modifier,
) {
    ShimmerBox(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(count) { index ->
                ShimmerRowSkeleton(
                    trailingWidth = null,
                    containerShape = groupedRowShapeOf(index, count),
                    verticalPadding = 14.dp,
                    spacing = 12.dp,
                )
            }
        }
    }
}
