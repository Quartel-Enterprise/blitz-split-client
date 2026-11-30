package com.quare.blitzsplit.android.feature.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quare.blitzsplit.android.designsystem.component.AvatarBadge
import com.quare.blitzsplit.android.designsystem.component.GroupBadge
import com.quare.blitzsplit.android.designsystem.component.TappableCard
import com.quare.blitzsplit.android.designsystem.component.amountColorOf
import com.quare.blitzsplit.android.designsystem.component.groupedRowShapeOf
import com.quare.blitzsplit.android.designsystem.format.paidTextOrNull
import com.quare.blitzsplit.android.designsystem.format.rememberDateTimeTextFormatter
import com.quare.blitzsplit.android.designsystem.format.rememberMoneyFormatter
import com.quare.blitzsplit.android.designsystem.layout.DeviceLayout
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.feature.groups.presentation.model.GroupRowDetail
import com.quare.blitzsplit.feature.groups.presentation.model.GroupsSearch
import com.quare.blitzsplit.feature.groups.presentation.model.SearchBillHit
import com.quare.blitzsplit.feature.groups.presentation.model.SearchContactHit
import com.quare.blitzsplit.feature.groups.presentation.model.SearchGroupHit
import com.quare.blitzsplit.feature.groups.presentation.model.SearchPersonHit
import com.quare.blitzsplit.feature.groups.presentation.model.SearchUiEvent
import com.quare.blitzsplit.feature.groups.presentation.model.TextMatch

/*
 * Why: "Buscar" in the list's place: "Grupos", "Pessoas" and "Despesas" with what was found marked, or "Nada com
 * “pizza”". Always a list, even with the grid picked. A tablet keeps it in the list's centered column.
 */
@Composable
internal fun GroupsSearchPane(
    search: GroupsSearch,
    onEvent: (SearchUiEvent) -> Unit,
    layout: DeviceLayout,
    modifier: Modifier = Modifier,
    // Why: none beside a phone lying down's column, whose own padding already keeps the results off the edge.
    horizontalPadding: Dp = 16.dp,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val listModifier = Modifier
            .then(if (layout.isTablet) Modifier.widthIn(max = 560.dp) else Modifier)
            .fillMaxSize()
        when {
            search.showsNoResults -> SearchNoResultsColumn(
                query = search.trimmedQuery,
                onClear = { onEvent(SearchUiEvent.OnQueryChanged("")) },
                modifier = listModifier,
            )

            !search.hasQuery -> SearchHintText(modifier = listModifier)

            else -> LazyColumn(
                modifier = listModifier,
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    bottom = 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                searchResultItems(
                    search = search,
                    onEvent = onEvent,
                )
            }
        }
    }
}

private fun LazyListScope.searchResultItems(
    search: GroupsSearch,
    onEvent: (SearchUiEvent) -> Unit,
) {
    val results = search.results
    val suggestion = results.suggestion
    if (search.showsSuggestion && suggestion != null) {
        item(
            key = "suggestion",
            contentType = "suggestion",
        ) {
            SearchSuggestionRow(
                suggestion = suggestion,
                onClick = { onEvent(SearchUiEvent.OnSuggestionClicked(suggestion)) },
            )
        }
    }
    if (results.groups.isNotEmpty()) {
        item(
            key = "groups-header",
            contentType = "groups-header",
        ) {
            SearchSectionHeader(stringResource(R.string.groups_search_section_groups))
        }
        itemsIndexed(
            items = results.groups,
            key = { _, hit -> "group-${hit.group.id}" },
            contentType = { _, _ -> "group" },
        ) { index, hit ->
            SearchGroupRow(
                hit = hit,
                shape = groupedRowShapeOf(index, results.groups.size),
                onClick = { onEvent(SearchUiEvent.OnGroupClicked(hit.group.id)) },
            )
        }
    }
    // Why: each person once, opening their profile, then their row in each group, opening its Members.
    val peopleCount = results.contacts.size + results.people.size
    if (peopleCount > 0) {
        item(
            key = "people-header",
            contentType = "people-header",
        ) {
            SearchSectionHeader(stringResource(R.string.groups_search_section_people))
        }
        itemsIndexed(
            items = results.contacts,
            key = { _, hit -> "contact-${hit.personKey}" },
            contentType = { _, _ -> "contact" },
        ) { index, hit ->
            SearchContactRow(
                hit = hit,
                shape = groupedRowShapeOf(index, peopleCount),
                onClick = { onEvent(SearchUiEvent.OnContactClicked(hit.personKey)) },
            )
        }
        itemsIndexed(
            items = results.people,
            key = { _, hit -> "person-${hit.groupId}-${hit.memberId}" },
            contentType = { _, _ -> "person" },
        ) { index, hit ->
            SearchPersonRow(
                hit = hit,
                shape = groupedRowShapeOf(results.contacts.size + index, peopleCount),
                onClick = { onEvent(SearchUiEvent.OnPersonClicked(hit.groupId)) },
            )
        }
    }
    if (results.bills.isNotEmpty()) {
        item(
            key = "bills-header",
            contentType = "bills-header",
        ) {
            SearchSectionHeader(stringResource(R.string.groups_search_section_bills))
        }
        itemsIndexed(
            items = results.bills,
            key = { _, hit -> "bill-${hit.id}" },
            contentType = { _, _ -> "bill" },
        ) { index, hit ->
            SearchBillRow(
                hit = hit,
                shape = groupedRowShapeOf(index, results.bills.size),
                onClick = { onEvent(SearchUiEvent.OnBillClicked(hit.groupId, hit.id)) },
            )
        }
    }
}

@Composable
private fun SearchSectionHeader(title: String) {
    Text(
        text = title,
        modifier = Modifier
            .padding(
                start = 4.dp,
                top = 16.dp,
                bottom = 8.dp,
            ).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SearchGroupRow(
    hit: SearchGroupHit,
    shape: Shape,
    onClick: () -> Unit,
) {
    val group = hit.group
    val money = rememberMoneyFormatter(group.currency)
    val dates = rememberDateTimeTextFormatter()
    val billDescription = hit.billDescription
    val subtitle = if (billDescription != null) {
        templatedTextOf(
            template = stringResource(R.string.groups_search_settled_bill),
            value = highlightedTextOf(billDescription, hit.billMatch),
        )
    } else {
        val detail = detailTextOf(
            group = group,
            amountText = money::toAmountText,
            dates = dates,
        )
        // Why: "9 membros · 3 dias"; a settled group's detail already counts its members.
        AnnotatedString(
            if (group.detail == GroupRowDetail.EVERYONE_SETTLED) {
                detail
            } else {
                stringResource(R.string.groups_search_group_meta, membersTextOf(group.memberCount), detail)
            },
        )
    }
    SearchResultRow(
        shape = shape,
        onClick = onClick,
        leading = {
            GroupBadge(
                initials = group.initials,
                color = group.color,
                photoUrl = group.photoUrl,
            )
        },
        title = highlightedTextOf(group.name, hit.nameMatch),
        subtitle = subtitle,
        trailing = {
            if (group.isSettled) {
                SettledLabel()
            } else {
                Text(
                    text = money.toSignedText(group.netMinor),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = amountColorOf(group.netMinor),
                    maxLines = 1,
                )
            }
        },
    )
}

// Why: "Did you mean “Larissa”?" above what only comes close to the text typed, which a tap searches instead.
@Composable
private fun SearchSuggestionRow(
    suggestion: String,
    onClick: () -> Unit,
) {
    val template = stringResource(R.string.groups_search_suggestion)
    val value = buildAnnotatedString {
        withStyle(
            SpanStyle(
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            ),
        ) { append(suggestion) }
    }
    TappableCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = 16.dp,
                vertical = 14.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = templatedTextOf(template, value),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

// Why: the person once, "Contact · 3 groups", opening their profile as Contacts does.
@Composable
private fun SearchContactRow(
    hit: SearchContactHit,
    shape: Shape,
    onClick: () -> Unit,
) {
    SearchAvatarRow(
        initial = hit.initial,
        color = hit.color,
        photoUrl = hit.photoUrl,
        shape = shape,
        onClick = onClick,
        title = highlightedTextOf(hit.name, hit.nameMatch),
        subtitle = pluralStringResource(R.plurals.groups_search_contact_meta, hit.groupCount, hit.groupCount),
        trailing = {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    )
}

@Composable
private fun SearchPersonRow(
    hit: SearchPersonHit,
    shape: Shape,
    onClick: () -> Unit,
) {
    SearchAvatarRow(
        initial = hit.initial,
        color = hit.color,
        photoUrl = hit.photoUrl,
        shape = shape,
        onClick = onClick,
        title = highlightedTextOf(hit.name, hit.nameMatch),
        subtitle = hit.groupName,
        trailing = {},
    )
}

// Why: a person found, by their face, once as a contact or in one of their groups.
@Composable
private fun SearchAvatarRow(
    initial: String,
    color: AvatarColor,
    photoUrl: String?,
    shape: Shape,
    onClick: () -> Unit,
    title: AnnotatedString,
    subtitle: String,
    trailing: @Composable () -> Unit,
) {
    SearchResultRow(
        shape = shape,
        onClick = onClick,
        leading = {
            AvatarBadge(
                initial = initial,
                color = color,
                photoUrl = photoUrl,
                size = 48.dp,
            )
        },
        title = title,
        subtitle = AnnotatedString(subtitle),
        trailing = trailing,
    )
}

@Composable
private fun SearchBillRow(
    hit: SearchBillHit,
    shape: Shape,
    onClick: () -> Unit,
) {
    val money = rememberMoneyFormatter(hit.currency)
    val paidBy = paidTextOrNull(
        payers = hit.payers,
        isMe = { it.isMe },
        nameOf = { it.name },
    )
    SearchResultRow(
        shape = shape,
        onClick = onClick,
        leading = { SearchIconTile(Icons.AutoMirrored.Outlined.ReceiptLong) },
        title = highlightedTextOf(hit.description, hit.descriptionMatch),
        subtitle = AnnotatedString(
            paidBy?.let { stringResource(R.string.groups_search_bill_meta, hit.groupName, it) } ?: hit.groupName,
        ),
        trailing = {
            Text(
                text = money.toText(hit.totalMinor),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        },
    )
}

@Composable
private fun SearchResultRow(
    shape: Shape,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    title: AnnotatedString,
    subtitle: AnnotatedString,
    trailing: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = 16.dp,
                vertical = 12.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            trailing()
        }
    }
}

@Composable
private fun SearchIconTile(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// Why: before anything is typed, where the search looks.
@Composable
private fun SearchHintText(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.groups_search_hint),
        modifier = modifier.padding(
            horizontal = 40.dp,
            vertical = 48.dp,
        ),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SearchNoResultsColumn(
    query: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(
            start = 40.dp,
            end = 40.dp,
            top = 72.dp,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.SearchOff,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = stringResource(R.string.groups_search_none_title, query),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.groups_search_none_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        OutlinedButton(
            onClick = onClear,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Text(stringResource(R.string.groups_search_clear))
        }
    }
}

// Why: what the search found, marked in the tertiary container, as the design draws it.
@Composable
private fun highlightedTextOf(
    text: String,
    match: TextMatch?,
): AnnotatedString {
    val style = SpanStyle(
        background = MaterialTheme.colorScheme.tertiaryContainer,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
    )
    return buildAnnotatedString {
        if (match == null || match.end > text.length) {
            append(text)
            return@buildAnnotatedString
        }
        append(text.substring(0, match.start))
        withStyle(style) { append(text.substring(match.start, match.end)) }
        append(text.substring(match.end))
    }
}

// Why: a translated sentence around a marked value: "Quitado · despesa “%s”".
private fun templatedTextOf(
    template: String,
    value: AnnotatedString,
): AnnotatedString = buildAnnotatedString {
    val parts = template.split("%s", limit = 2)
    append(parts.first())
    append(value)
    if (parts.size > 1) append(parts[1])
}
