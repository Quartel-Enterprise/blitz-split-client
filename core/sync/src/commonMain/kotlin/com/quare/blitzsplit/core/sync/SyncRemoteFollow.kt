package com.quare.blitzsplit.core.sync

import com.quare.blitzsplit.core.account.domain.repository.AccountRepository
import com.quare.blitzsplit.core.groups.domain.repository.GroupRepository
import com.quare.blitzsplit.core.model.userIdOrNull
import com.quare.blitzsplit.core.profile.domain.repository.ProfileRepository
import com.quare.blitzsplit.core.sync.domain.model.RemoteChange
import com.quare.blitzsplit.core.sync.domain.model.RemotePull
import com.quare.blitzsplit.core.utils.suspendRunCatching
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import software.quare.connectivity.NetworkConnectivityObserver

/*
 * Why: the first sync of a signed-in account brings each group in full before starting the next, so Início and Grupos
 * show groups as they arrive with "Baixando 2 de 7 grupos" instead of a blank list, and no screen
 * shows a group with its bills and without its payments (RemotePuller.downloadGroup). The count stays until the sync
 * settles; the full download right after it takes off what left meanwhile and brings the rest of the account.
 */
internal suspend fun downloadGroupsOneByOne(
    userId: String,
    groupRepository: GroupRepository,
    remotePuller: RemotePuller,
    firstDownload: FirstDownload,
) {
    val groupIds = groupRepository.fetchFirstDownloadGroupIds().getOrThrow()
    // Why: with none coming there is nothing to count, so it never reads "0 de 0 grupos".
    if (groupIds.isNotEmpty()) firstDownload.expect(groupIds.size)
    groupIds.forEach { groupId ->
        remotePuller.downloadGroup(userId, groupId)
        firstDownload.groupArrived()
    }
    // Why: "7 de 7 grupos" stays until the rest of the sync settles, which ends it, never a bar that runs again.
}

/*
 * Why: under the sync lock, like any download, so a sync's writes and the pull's never interleave. It doesn't count
 * as a sync for the badge, which only asks for attention, but moves the time of the last sync ("Updated at"). What
 * only the full sync drops, and a pull that failed, go to the full sync, which tries again and reports it.
 */
internal suspend fun isRemoteChangeBatchPulled(
    userId: String,
    changes: List<RemoteChange>,
    syncLock: Mutex,
    accountRepository: AccountRepository,
    profileRepository: ProfileRepository,
    remotePuller: RemotePuller,
): Boolean? = syncLock.withLock {
    suspendRunCatching {
        // Why: a sign out, an erased profile or another user may have taken the lock first: nothing pulled.
        val isSignedInWithProfile = accountRepository.observeStatus().first().userIdOrNull() == userId &&
            profileRepository.observeProfile().first() != null
        if (!isSignedInWithProfile) return@suspendRunCatching null
        val pull = RemotePull.of(
            changes = changes,
            userId = userId,
        )
        if (!pull.isFullSync) remotePuller.pull(userId, pull)
        !pull.isFullSync
    }.getOrDefault(false)
}

/*
 * Why: a first download ends with a sync, which never runs offline, so offline its count goes; the account still
 * awaits its full sync, which Início and Grupos show as waiting for the internet (see ObserveFirstDownload).
 */
internal suspend fun observeOfflineFirstDownloadEnd(
    connectivityObserver: NetworkConnectivityObserver,
    profileRepository: ProfileRepository,
    firstDownload: FirstDownload,
) {
    combine(
        connectivityObserver.observe(),
        profileRepository.observeProfile(),
    ) { isOnline, profile -> !isOnline && profile != null }
        .distinctUntilChanged()
        .collect { isOfflineWithProfile -> if (isOfflineWithProfile) firstDownload.end() }
}

/*
 * Why: what happened while nobody listened (in the background, offline, the socket down) comes with a full sync,
 * unless one read the groups since the channel joined, which already brought everything after it.
 */
internal suspend fun catchUpAfterJoin(
    readsBeforeJoin: Long,
    groupReadsStarted: () -> Long,
    runUnderSyncLock: suspend (suspend () -> Result<Unit>) -> Result<Unit>,
    syncLocked: suspend () -> Result<Unit>,
    hasPendingChanges: suspend () -> Boolean,
    syncUntilSettled: suspend () -> Unit,
) {
    // Why: checked again under the lock, but first without it, so a catch-up with nothing to do never shows as a sync.
    if (groupReadsStarted() > readsBeforeJoin) return
    val result = runUnderSyncLock {
        if (groupReadsStarted() > readsBeforeJoin) Result.success(Unit) else syncLocked()
    }
    if (result.isSuccess && hasPendingChanges()) syncUntilSettled()
}
