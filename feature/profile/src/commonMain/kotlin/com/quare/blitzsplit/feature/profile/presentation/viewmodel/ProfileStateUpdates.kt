package com.quare.blitzsplit.feature.profile.presentation.viewmodel

import com.quare.blitzsplit.core.account.domain.model.AccountSnapshot
import com.quare.blitzsplit.core.model.AccountStatus
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.UserProfile
import com.quare.blitzsplit.core.model.toImageUrl
import com.quare.blitzsplit.core.model.userIdOrNull
import com.quare.blitzsplit.core.utils.RecoveryWords
import com.quare.blitzsplit.feature.profile.presentation.model.ProfileDialog
import com.quare.blitzsplit.feature.profile.presentation.model.ProfileUiState

internal fun ProfileUiState.withProfile(profile: UserProfile?): ProfileUiState = copy(
    displayName = profile?.displayName?.trim().orEmpty(),
    avatarColor = profile?.avatarColor ?: AvatarColor.default,
    photoUrl = profile?.photo?.toImageUrl(),
)

internal fun ProfileUiState.withAccount(account: AccountSnapshot): ProfileUiState {
    val connected = account.status as? AccountStatus.Connected
    val email = account.email?.takeIf { connected != null && it.isNotBlank() }
    return copy(
        accountProvider = connected?.provider,
        userId = account.status.userIdOrNull(),
        email = email,
        // Why: the email's info explains a row that is gone once the account no longer shows an email.
        dialog = dialog.takeUnless { it == ProfileDialog.EMAIL_INFO && email == null },
        recoveryWords = account.recoveryCode?.let(RecoveryWords::wordsOf),
        showsRecoveryCodePrompt = account.recoveryCodePrompt.isShown,
        isSignOutScheduled = account.signOutWhenSynced,
    )
}

internal fun ProfileUiState.withConnectInstead(): ProfileUiState = copy(
    dialog = null,
    hasConfirmedCodeSaved = false,
    hasSignOutFailed = false,
    isConnectExpanded = true,
)

internal fun ProfileUiState.withSignOutStarted(): ProfileUiState = copy(
    isSigningOut = true,
    hasSignOutFailed = false,
)

internal fun ProfileUiState.withSignOutFailed(): ProfileUiState = copy(
    isSigningOut = false,
    hasSignOutFailed = true,
)
