package com.quare.blitzsplit.android.feature.join

import com.quare.blitzsplit.android.designsystem.layout.previewInitialsOf
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.feature.join.presentation.model.JoinMember

// Why: the previews of the invite and of "Quem é você no grupo?" show the same group.
internal fun createPreviewMembers(): List<JoinMember> = listOf(
    JoinMember(
        id = "1",
        name = "Pierre",
        initials = previewInitialsOf("Pierre"),
        avatarColor = AvatarColor.BLUE,
        hasJoined = true,
        photoUrl = null,
    ),
    JoinMember(
        id = "2",
        name = "Ana",
        initials = previewInitialsOf("Ana"),
        avatarColor = AvatarColor.GREEN,
        hasJoined = true,
        photoUrl = null,
    ),
    JoinMember(
        id = "3",
        name = "Bruno",
        initials = previewInitialsOf("Bruno"),
        avatarColor = AvatarColor.PEACH,
        hasJoined = false,
        photoUrl = null,
    ),
    JoinMember(
        id = "4",
        name = "Carla",
        initials = previewInitialsOf("Carla"),
        avatarColor = AvatarColor.LILAC,
        hasJoined = false,
        photoUrl = null,
    ),
)
