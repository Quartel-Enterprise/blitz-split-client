package com.quare.blitzsplit.android.feature.creategroup

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.quare.blitzsplit.android.designsystem.component.AvatarBadge
import com.quare.blitzsplit.android.designsystem.component.personNameKeyboardOptions
import com.quare.blitzsplit.feature.creategroup.presentation.model.CreateGroupMember
import com.quare.blitzsplit.feature.creategroup.presentation.model.CreateGroupSuggestion
import com.quare.blitzsplit.feature.creategroup.presentation.model.CreateGroupUiEvent
import com.quare.blitzsplit.feature.creategroup.presentation.model.CreateGroupUiState

@Composable
internal fun MembersSection(
    state: CreateGroupUiState,
    onEvent: (CreateGroupUiEvent) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = 24.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.create_group_members_title),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = pluralStringResource(R.plurals.create_group_member_count, state.members.size, state.members.size),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    var isDraftFocused by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        state.members.forEachIndexed { index, member ->
            MemberRow(
                member = member,
                shape = RoundedCornerShape(
                    topStart = if (index == 0) listEndRadius else listInnerRadius,
                    topEnd = if (index == 0) listEndRadius else listInnerRadius,
                    bottomStart = listInnerRadius,
                    bottomEnd = listInnerRadius,
                ),
                onEvent = onEvent,
            )
        }
        AddMemberRow(
            state = state,
            onEvent = onEvent,
            onFocusChanged = { isDraftFocused = it },
            shape = RoundedCornerShape(
                topStart = if (state.members.isEmpty()) listEndRadius else listInnerRadius,
                topEnd = if (state.members.isEmpty()) listEndRadius else listInnerRadius,
                bottomStart = if (state.suggestions.isEmpty()) listEndRadius else listInnerRadius,
                bottomEnd = if (state.suggestions.isEmpty()) listEndRadius else listInnerRadius,
            ),
        )
        /*
         * Why: the app's Contacts matching the name typed, so the group is created with that same person. They show
         * under the field, where the keyboard would cover them, so the form scrolls to the last once they show while
         * the name is being typed; not on each later keystroke, nor when a sync brings them while another field is
         * edited, which would undo a scroll of the person's own.
         */
        val lastSuggestion = remember { BringIntoViewRequester() }
        val showsSuggestions = state.suggestions.isNotEmpty()
        LaunchedEffect(showsSuggestions) {
            if (showsSuggestions && isDraftFocused) lastSuggestion.bringIntoView()
        }
        state.suggestions.forEachIndexed { index, suggestion ->
            val isLast = index == state.suggestions.lastIndex
            SuggestionRow(
                suggestion = suggestion,
                shape = RoundedCornerShape(
                    topStart = listInnerRadius,
                    topEnd = listInnerRadius,
                    bottomStart = if (isLast) listEndRadius else listInnerRadius,
                    bottomEnd = if (isLast) listEndRadius else listInnerRadius,
                ),
                onEvent = onEvent,
                modifier = if (isLast) Modifier.bringIntoViewRequester(lastSuggestion) else Modifier,
            )
        }
    }
}

@Composable
private fun SuggestionRow(
    suggestion: CreateGroupSuggestion,
    shape: RoundedCornerShape,
    onEvent: (CreateGroupUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Why: TalkBack reads the name, then "double tap to Add".
                .clickable(onClickLabel = stringResource(R.string.create_group_add)) {
                    onEvent(CreateGroupUiEvent.OnSuggestionClicked(suggestion.key))
                }.heightIn(min = 56.dp)
                .padding(
                    start = 16.dp,
                    end = 20.dp,
                    top = 6.dp,
                    bottom = 6.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AvatarBadge(
                initial = suggestion.initials,
                color = suggestion.avatarColor,
                photoUrl = suggestion.photoUrl,
                size = 36.dp,
            )
            Text(
                text = suggestion.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
            )
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun MemberRow(
    member: CreateGroupMember,
    shape: RoundedCornerShape,
    onEvent: (CreateGroupUiEvent) -> Unit,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(
                    start = 16.dp,
                    end = 8.dp,
                    top = 6.dp,
                    bottom = 6.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AvatarBadge(
                initial = member.initials,
                color = member.avatarColor,
                photoUrl = member.photoUrl,
                size = 36.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = member.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (member.isMe) {
                    Text(
                        text = stringResource(R.string.create_group_me),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (!member.isMe) {
                IconButton(onClick = { onEvent(CreateGroupUiEvent.OnRemoveMemberClicked(member.id)) }) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.create_group_remove_member, member.name),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/*
 * Why: a tap anywhere on the row, the + included, focuses the name and opens the keyboard, as a tap on the field does
 * (beta feedback 3 item 6). The field and "Adicionar" take their own taps first.
 */
@Composable
private fun AddMemberRow(
    state: CreateGroupUiState,
    onEvent: (CreateGroupUiEvent) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    shape: RoundedCornerShape,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(focusRequester, keyboard) {
                    detectTapGestures {
                        focusRequester.requestFocus()
                        // Why: the field may already hold the focus with the keyboard put away.
                        keyboard?.show()
                    }
                }.heightIn(min = 56.dp)
                .padding(
                    start = 16.dp,
                    end = 8.dp,
                    top = 8.dp,
                    bottom = 8.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .border(
                        width = 2.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(18.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val placeholder = stringResource(R.string.create_group_add_placeholder)
            BasicTextField(
                value = state.draft,
                onValueChange = { onEvent(CreateGroupUiEvent.OnDraftChanged(it)) },
                /*
                 * Why: no contentDescription, which TalkBack would read instead of the name typed; the placeholder
                 * below is the field's label while it is empty.
                 */
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .onFocusChanged { onFocusChanged(it.isFocused) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                singleLine = true,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = personNameKeyboardOptions.copy(imeAction = ImeAction.Done),
                // Why: the keyboard stays open, so several names go in one after the other.
                keyboardActions = KeyboardActions(onDone = { onEvent(CreateGroupUiEvent.OnAddMemberClicked) }),
                decorationBox = { field ->
                    Box {
                        if (state.draft.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        field()
                    }
                },
            )
            FilledTonalButton(
                onClick = { onEvent(CreateGroupUiEvent.OnAddMemberClicked) },
                enabled = state.canAddMember,
            ) { Text(stringResource(R.string.create_group_add)) }
        }
    }
}
