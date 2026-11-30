package com.quare.blitzsplit.android.feature.creategroup

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.quare.blitzsplit.android.designsystem.component.CurrencyMenuContent
import com.quare.blitzsplit.android.designsystem.component.GroupBadge
import com.quare.blitzsplit.android.designsystem.component.freeTextKeyboardOptions
import com.quare.blitzsplit.android.designsystem.format.groupCurrencyLabel
import com.quare.blitzsplit.android.designsystem.format.labelRes
import com.quare.blitzsplit.android.designsystem.layout.DevicePreviews
import com.quare.blitzsplit.android.designsystem.layout.FormLayout
import com.quare.blitzsplit.android.designsystem.layout.previewInitialsOf
import com.quare.blitzsplit.android.designsystem.layout.rememberDeviceLayout
import com.quare.blitzsplit.android.designsystem.theme.BlitzSplitTheme
import com.quare.blitzsplit.android.platform.PhotoPickers
import com.quare.blitzsplit.core.groups.domain.model.GroupReminder
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupType
import com.quare.blitzsplit.feature.creategroup.presentation.model.CreateGroupMember
import com.quare.blitzsplit.feature.creategroup.presentation.model.CreateGroupSuggestion
import com.quare.blitzsplit.feature.creategroup.presentation.model.CreateGroupUiEvent
import com.quare.blitzsplit.feature.creategroup.presentation.model.CreateGroupUiState

internal val listEndRadius = 20.dp
internal val listInnerRadius = 6.dp
private val previewPhotoPickers = PhotoPickers(
    onTakePhotoClick = {},
    onChoosePhotoClick = {},
)

/*
 * Why: full screen on a phone, in two columns lying down (who the group is on the left, "Quem participa" on the
 * right); anything wider draws it as a dialog over the home.
 */
@Composable
fun CreateGroupContent(
    state: CreateGroupUiState,
    // Why: anything wider than a phone draws the new group as a dialog over the home.
    isDialog: Boolean,
    onEvent: (CreateGroupUiEvent) -> Unit,
    photoPickers: PhotoPickers,
    modifier: Modifier = Modifier,
) {
    val usesTwoColumns = !isDialog && rememberDeviceLayout().usesTwoColumns
    FormLayout(
        isDialog = isDialog,
        topBar = { isInDialog ->
            CreateGroupTopBar(
                state = state,
                onEvent = onEvent,
                isDialog = isInDialog,
            )
        },
        modifier = modifier,
        secondColumn = if (usesTwoColumns) {
            {
                MembersColumn(
                    state = state,
                    onEvent = onEvent,
                )
            }
        } else {
            null
        },
    ) {
        if (usesTwoColumns) {
            IdentityColumn(
                state = state,
                onEvent = onEvent,
                photoPickers = photoPickers,
            )
        } else {
            CreateGroupFormColumn(
                state = state,
                onEvent = onEvent,
                photoPickers = photoPickers,
            )
        }
    }
}

// Why: lying down, the group itself (name, type, currency) on the left.
@Composable
private fun IdentityColumn(
    state: CreateGroupUiState,
    onEvent: (CreateGroupUiEvent) -> Unit,
    photoPickers: PhotoPickers,
) {
    CreateErrorText(state)
    IdentitySection(
        state = state,
        onEvent = onEvent,
        photoPickers = photoPickers,
    )
    TypeChipRow(
        state = state,
        onEvent = onEvent,
    )
    CurrencyRow(
        state = state,
        onEvent = onEvent,
    )
    ReminderRow(
        state = state,
        onEvent = onEvent,
    )
}

// Why: lying down, who takes part on the right, with what the names say under them.
@Composable
private fun MembersColumn(
    state: CreateGroupUiState,
    onEvent: (CreateGroupUiEvent) -> Unit,
) {
    MembersSection(
        state = state,
        onEvent = onEvent,
    )
    NoAppNoticeText()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateGroupTopBar(
    state: CreateGroupUiState,
    onEvent: (CreateGroupUiEvent) -> Unit,
    isDialog: Boolean,
) {
    TopAppBar(
        title = { Text(stringResource(R.string.create_group_title)) },
        navigationIcon = {
            IconButton(
                onClick = { onEvent(CreateGroupUiEvent.OnCloseClicked) },
                enabled = !state.isCreating,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.create_group_close),
                )
            }
        },
        actions = {
            Button(
                onClick = { onEvent(CreateGroupUiEvent.OnCreateClicked) },
                enabled = state.canCreate,
                modifier = Modifier.padding(end = 12.dp),
            ) { Text(stringResource(R.string.create_group_create)) }
        },
        windowInsets = if (isDialog) WindowInsets(0) else TopAppBarDefaults.windowInsets,
        colors = if (isDialog) {
            TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        } else {
            TopAppBarDefaults.topAppBarColors()
        },
    )
}

@Composable
private fun CreateGroupFormColumn(
    state: CreateGroupUiState,
    onEvent: (CreateGroupUiEvent) -> Unit,
    photoPickers: PhotoPickers,
) {
    CreateErrorText(state)
    IdentitySection(
        state = state,
        onEvent = onEvent,
        photoPickers = photoPickers,
    )
    TypeChipRow(
        state = state,
        onEvent = onEvent,
    )
    MembersColumn(
        state = state,
        onEvent = onEvent,
    )
    CurrencyRow(
        state = state,
        onEvent = onEvent,
    )
    ReminderRow(
        state = state,
        onEvent = onEvent,
    )
}

@Composable
private fun CreateErrorText(state: CreateGroupUiState) {
    if (state.showsCreateError) {
        Text(
            text = stringResource(R.string.create_group_save_error),
            modifier = Modifier
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    top = 8.dp,
                ).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

// Why: "Ninguém precisa ter o app agora"; a name may repeat another member's (beta feedback 3, item 29).
@Composable
private fun NoAppNoticeText() {
    Text(
        text = stringResource(R.string.create_group_no_app_notice),
        modifier = Modifier.padding(
            start = 20.dp,
            end = 20.dp,
            top = 8.dp,
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun IdentitySection(
    state: CreateGroupUiState,
    onEvent: (CreateGroupUiEvent) -> Unit,
    photoPickers: PhotoPickers,
) {
    Row(
        modifier = Modifier.padding(
            start = 20.dp,
            end = 20.dp,
            top = 16.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GroupIconWithPhotoButton(
            state = state,
            onEvent = onEvent,
            photoPickers = photoPickers,
        )
        OutlinedTextField(
            value = state.name,
            onValueChange = { onEvent(CreateGroupUiEvent.OnNameChanged(it)) },
            modifier = Modifier.weight(1f),
            label = { Text(stringResource(R.string.create_group_name_label)) },
            singleLine = true,
            keyboardOptions = freeTextKeyboardOptions.copy(imeAction = ImeAction.Next),
        )
    }
    if (state.showsPhotoError) {
        Text(
            text = stringResource(R.string.create_group_photo_error),
            modifier = Modifier.padding(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
            ),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/*
 * Why: the group's rounded square, as every group is drawn; tapping it steps through the colors while no photo covers
 * it. The button on its corner takes or picks a photo, which opens "Ajustar foto", or removes it.
 */
@Composable
private fun GroupIconWithPhotoButton(
    state: CreateGroupUiState,
    onEvent: (CreateGroupUiEvent) -> Unit,
    photoPickers: PhotoPickers,
) {
    var isPhotoMenuOpen by rememberSaveable { mutableStateOf(false) }
    val changeIconLabel = stringResource(R.string.create_group_change_color)
    Box(modifier = Modifier.size(76.dp)) {
        GroupBadge(
            initials = state.initials,
            color = state.color,
            size = 72.dp,
            photoUrl = state.photoUrl,
            modifier = Modifier
                .clickable(
                    enabled = state.canChangeColor,
                    role = Role.Button,
                    onClick = { onEvent(CreateGroupUiEvent.OnColorClicked) },
                ).semantics { contentDescription = changeIconLabel },
        )
        if (state.isPreparingPhoto) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(32.dp),
            )
        }
        Box(modifier = Modifier.align(Alignment.BottomEnd)) {
            FilledIconButton(
                onClick = { isPhotoMenuOpen = true },
                modifier = Modifier
                    .size(32.dp)
                    .border(
                        width = 2.dp,
                        color = MaterialTheme.colorScheme.surface,
                        shape = CircleShape,
                    ),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoCamera,
                    contentDescription = stringResource(R.string.create_group_photo),
                    modifier = Modifier.size(16.dp),
                )
            }
            DropdownMenu(
                expanded = isPhotoMenuOpen,
                onDismissRequest = { isPhotoMenuOpen = false },
            ) {
                photoPickers.onTakePhotoClick?.let { onTakePhotoClick ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.create_group_take_photo)) },
                        leadingIcon = { Icon(Icons.Outlined.PhotoCamera, contentDescription = null) },
                        onClick = {
                            isPhotoMenuOpen = false
                            onTakePhotoClick()
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.create_group_choose_photo)) },
                    leadingIcon = { Icon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
                    onClick = {
                        isPhotoMenuOpen = false
                        photoPickers.onChoosePhotoClick()
                    },
                )
                if (state.hasPhoto) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.create_group_remove_photo)) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                        onClick = {
                            isPhotoMenuOpen = false
                            onEvent(CreateGroupUiEvent.OnPhotoRemoved)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TypeChipRow(
    state: CreateGroupUiState,
    onEvent: (CreateGroupUiEvent) -> Unit,
) {
    FlowRow(
        modifier = Modifier.padding(
            start = 20.dp,
            end = 20.dp,
            top = 18.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.types.forEach { type ->
            val isSelected = type == state.type
            FilterChip(
                selected = isSelected,
                onClick = { onEvent(CreateGroupUiEvent.OnTypeSelected(type)) },
                label = { Text(stringResource(type.labelRes)) },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun CurrencyRow(
    state: CreateGroupUiState,
    onEvent: (CreateGroupUiEvent) -> Unit,
) {
    var isMenuOpen by rememberSaveable { mutableStateOf(false) }
    val locale = LocalLocale.current.platformLocale
    Box(
        modifier = Modifier.padding(
            start = 16.dp,
            end = 16.dp,
            top = 24.dp,
        ),
    ) {
        Surface(
            onClick = { isMenuOpen = true },
            shape = RoundedCornerShape(listEndRadius),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.create_group_currency),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(R.string.create_group_currency_caption),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = groupCurrencyLabel(state.currency, locale),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DropdownMenu(
            expanded = isMenuOpen,
            onDismissRequest = { isMenuOpen = false },
        ) {
            CurrencyMenuContent(
                currencies = state.currencies,
                selected = state.currency,
                onSelected = { currency ->
                    isMenuOpen = false
                    onEvent(CreateGroupUiEvent.OnCurrencySelected(currency))
                },
            )
        }
    }
}

@DevicePreviews
@Composable
private fun CreateGroupPreview() {
    BlitzSplitTheme {
        CreateGroupContent(
            state = buildPreviewState(draft = ""),
            photoPickers = previewPhotoPickers,
            isDialog = false,
            onEvent = {},
        )
    }
}

private fun buildPreviewState(draft: String): CreateGroupUiState = CreateGroupUiState(
    name = "Viagem Floripa",
    initials = previewInitialsOf("Viagem Floripa"),
    color = AvatarColor.PEACH,
    photo = null,
    isPreparingPhoto = false,
    showsPhotoError = false,
    photoCrop = null,
    type = GroupType.TRIP,
    currency = GroupCurrency.BRL,
    members = listOf(
        CreateGroupMember(
            id = "1",
            name = "Pierre",
            initials = previewInitialsOf("Pierre"),
            avatarColor = AvatarColor.BLUE,
            photoUrl = null,
            isMe = true,
            userId = null,
        ),
        CreateGroupMember(
            id = "2",
            name = "Ana",
            initials = previewInitialsOf("Ana"),
            avatarColor = AvatarColor.GREEN,
            photoUrl = null,
            isMe = false,
            userId = null,
        ),
        CreateGroupMember(
            id = "3",
            name = "Bruno",
            initials = previewInitialsOf("Bruno"),
            avatarColor = AvatarColor.PEACH,
            photoUrl = null,
            isMe = false,
            userId = null,
        ),
        CreateGroupMember(
            id = "4",
            name = "Carla",
            initials = previewInitialsOf("Carla"),
            avatarColor = AvatarColor.LILAC,
            photoUrl = null,
            isMe = false,
            userId = null,
        ),
    ),
    draft = draft,
    suggestions = if (draft.isEmpty()) {
        emptyList()
    } else {
        listOf(
            CreateGroupSuggestion(
                key = "user:diego",
                name = "Diego Souza",
                initials = previewInitialsOf("Diego Souza"),
                avatarColor = AvatarColor.SAND,
                photoUrl = null,
            ),
        )
    },
    isCreating = false,
    showsCreateError = false,
    openedColor = AvatarColor.PEACH,
    openedCurrency = GroupCurrency.BRL,
    reminder = GroupReminder.Default,
    addsReminderToCalendar = false,
)
