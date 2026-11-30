package com.quare.blitzsplit.core.groups.data.datasource

import com.quare.blitzsplit.core.groups.domain.model.GroupReminder
import com.quare.blitzsplit.core.provider.room.dao.GroupDao
import com.quare.blitzsplit.core.provider.room.entity.GroupEntity
import com.quare.blitzsplit.core.provider.room.entity.GroupMemberEntity
import com.quare.blitzsplit.core.provider.room.entity.MemberPhotoEntity
import kotlinx.coroutines.flow.Flow

class RoomGroupLocalDataSource(
    private val dao: GroupDao,
) : GroupLocalDataSource {
    override fun observeGroups(): Flow<List<GroupEntity>> = dao.observeGroups()

    override fun observeHasGroups(): Flow<Boolean> = dao.observeHasGroups()

    override fun observeMembers(): Flow<List<GroupMemberEntity>> = dao.observeMembers()

    override fun observeHasPending(): Flow<Boolean> = dao.observeHasPending()

    override fun observeMemberPhotos(): Flow<List<MemberPhotoEntity>> = dao.observeMemberPhotos()

    override fun observeMemberShareCode(userId: String): Flow<String?> = dao.observeMemberShareCode(userId)

    override suspend fun replaceMemberPhotos(entities: List<MemberPhotoEntity>) {
        dao.replaceMemberPhotos(entities)
    }

    override suspend fun getPendingGroups(ownerUserId: String): List<GroupEntity> = dao.getPendingGroups(ownerUserId)

    override suspend fun getPendingMembers(ownerUserId: String): List<GroupMemberEntity> =
        dao.getPendingMembers(ownerUserId)

    override suspend fun getRemovedMemberIds(ownerUserId: String): List<String> = dao.getRemovedMemberIds(ownerUserId)

    override suspend fun insertMember(entity: GroupMemberEntity) {
        dao.insertMemberIntoGroup(entity)
    }

    override suspend fun renameMember(
        id: String,
        name: String,
        updatedAt: Long,
    ) {
        dao.renameMember(
            id = id,
            name = name,
            updatedAt = updatedAt,
        )
    }

    override suspend fun updateGroupPhoto(
        id: String,
        photoUrl: String?,
        pendingPhoto: ByteArray?,
        updatedAt: Long,
    ) {
        dao.updateGroupPhoto(
            id = id,
            photoUrl = photoUrl,
            pendingPhoto = pendingPhoto,
            updatedAt = updatedAt,
        )
    }

    override suspend fun updateGroup(
        id: String,
        name: String,
        type: String,
        color: String,
        shape: String?,
        photoUrl: String?,
        pendingPhoto: ByteArray?,
        currency: String,
        reminder: GroupReminder,
        updatedAt: Long,
    ) {
        /*
         * Why: compared as this version reads the stored row, so a value a newer app wrote that reads as the same
         * schedule isn't a change; a change is stamped after the stored stamp, as updatedAt is after the row's.
         */
        val stored = dao.findGroup(id)
        val reminderUpdatedAt = stored
            ?.takeIf {
                reminder !=
                    GroupReminder.of(
                        isEnabled = it.reminderEnabled,
                        kindCode = it.reminderKind,
                        day = it.reminderDay,
                        minute = it.reminderMinute,
                    )
            }?.let { maxOf(updatedAt, it.reminderUpdatedAt + 1) }
        dao.updateGroup(
            id = id,
            name = name,
            type = type,
            color = color,
            shape = shape,
            photoUrl = photoUrl,
            pendingPhoto = pendingPhoto,
            currency = currency,
            reminderEnabled = reminder.isEnabled,
            reminderKind = reminder.kind.code,
            reminderDay = reminder.day,
            reminderMinute = reminder.minute,
            reminderUpdatedAt = reminderUpdatedAt,
            updatedAt = updatedAt,
        )
    }

    override suspend fun dismissReminder(
        id: String,
        occurrenceAt: Long,
    ) {
        dao.dismissReminder(
            id = id,
            occurrenceAt = occurrenceAt,
        )
    }

    override suspend fun updateDefaultSplit(
        id: String,
        defaultSplit: String?,
        updatedAt: Long,
    ) {
        dao.updateDefaultSplit(
            id = id,
            defaultSplit = defaultSplit,
            updatedAt = updatedAt,
        )
    }

    override suspend fun updateSimplifyDebts(
        id: String,
        simplifyDebts: Boolean,
        change: String?,
        changedAt: Long,
        by: String?,
    ) {
        dao.updateSimplifyDebts(
            id = id,
            simplifyDebts = simplifyDebts,
            change = change,
            changedAt = changedAt,
            by = by,
        )
    }

    override suspend fun markSimplifyDebtsSynced(
        id: String,
        syncedAt: Long,
    ) {
        dao.markSimplifyDebtsSynced(
            id = id,
            syncedAt = syncedAt,
        )
    }

    override suspend fun clearSimplifyDebtsConflict(id: String) {
        dao.clearSimplifyDebtsConflict(id)
    }

    override suspend fun getDefaultSplit(id: String): String? = dao.getDefaultSplit(id)

    override suspend fun removeMember(
        id: String,
        removedAt: Long,
    ) {
        dao.removeMember(
            id = id,
            removedAt = removedAt,
        )
    }

    override suspend fun deleteRemovedMembers(ids: List<String>) {
        dao.deleteRemovedMembers(ids)
    }

    override suspend fun insertGroupWithMembers(
        group: GroupEntity,
        members: List<GroupMemberEntity>,
    ) {
        dao.insertGroupWithMembers(
            group = group,
            members = members,
        )
    }

    override suspend fun markGroupPhotoUploaded(
        id: String,
        jpeg: ByteArray,
        photoUrl: String,
    ) {
        dao.markGroupPhotoUploaded(
            id = id,
            jpeg = jpeg,
            photoUrl = photoUrl,
        )
    }

    override suspend fun dropRefusedGroupPhoto(
        id: String,
        jpeg: ByteArray,
    ) {
        dao.dropRefusedGroupPhoto(
            id = id,
            jpeg = jpeg,
        )
    }

    override suspend fun markGroupSynced(
        id: String,
        syncedUpdatedAt: Long,
        syncedSimplifyDebtsAt: Long,
    ) {
        dao.markGroupSynced(
            id = id,
            syncedUpdatedAt = syncedUpdatedAt,
            syncedSimplifyDebtsAt = syncedSimplifyDebtsAt,
        )
    }

    override suspend fun markMemberSynced(
        id: String,
        syncedUpdatedAt: Long,
    ) {
        dao.markMemberSynced(
            id = id,
            syncedUpdatedAt = syncedUpdatedAt,
        )
    }

    override suspend fun applyRemoteGroup(entity: GroupEntity) {
        dao.applyRemoteGroup(entity)
    }

    override suspend fun updateInviteCode(
        id: String,
        inviteCode: String,
    ) {
        dao.updateInviteCode(
            id = id,
            inviteCode = inviteCode,
        )
    }

    override suspend fun isOnServer(id: String): Boolean = dao.isOnServer(id)

    override suspend fun markGroupsOnServer(ids: List<String>) {
        dao.markGroupsOnServer(ids)
    }

    override suspend fun replaceInviteCodeBeforeUpload(
        id: String,
        inviteCode: String,
    ) {
        dao.replaceInviteCodeBeforeUpload(
            id = id,
            inviteCode = inviteCode,
        )
    }

    override suspend fun updateMemberInviteCodes(codesById: Map<String, String>) {
        dao.updateMemberInviteCodes(codesById)
    }

    override suspend fun dropMemberAccounts(ids: List<String>) {
        dao.dropMemberAccounts(ids)
    }

    override suspend fun applyRemoteMember(entity: GroupMemberEntity) {
        dao.applyRemoteMember(entity)
    }

    override suspend fun claimUnowned(ownerUserId: String) {
        dao.claimUnowned(ownerUserId)
    }

    override suspend fun deleteOtherUsersGroups(ownerUserId: String) {
        dao.deleteOtherUsersGroups(ownerUserId)
    }

    override suspend fun deleteGoneFromServer(
        ownerUserId: String,
        serverGroupIds: Set<String>,
        serverMemberIds: Set<String>,
    ) {
        dao.deleteGoneFromServer(
            ownerUserId = ownerUserId,
            serverGroupIds = serverGroupIds,
            serverMemberIds = serverMemberIds,
        )
    }

    override suspend fun getUploadedGroupIds(ownerUserId: String): List<String> = dao.getGroupIdsOnServer(ownerUserId)

    override suspend fun deleteGroups(ids: List<String>) {
        dao.deleteGroupsWithMembers(ids)
    }

    override suspend fun clear() {
        dao.deleteAll()
    }
}
