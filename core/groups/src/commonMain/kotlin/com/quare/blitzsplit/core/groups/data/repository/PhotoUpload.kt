package com.quare.blitzsplit.core.groups.data.repository

import com.quare.blitzsplit.core.groups.data.datasource.GroupLocalDataSource
import com.quare.blitzsplit.core.groups.data.datasource.GroupPhotoRemoteDataSource
import com.quare.blitzsplit.core.provider.room.entity.GroupEntity
import com.quare.blitzsplit.core.utils.suspendRunCatching

// Why: how a group's photo upload ended; a failure that may pass is the Result's.
internal enum class PhotoUpload {
    UPLOADED,
    REFUSED,
}

// Why: null for a group with no photo waiting; once it is up, the device keeps the URL its row goes up with.
internal suspend fun uploadPendingGroupPhoto(
    group: GroupEntity,
    photoRemote: GroupPhotoRemoteDataSource,
    local: GroupLocalDataSource,
): Result<PhotoUpload>? {
    val jpeg = group.pendingPhoto ?: return null
    return suspendRunCatching {
        val isUploaded = photoRemote.upload(
            groupId = group.id,
            jpeg = jpeg,
        )
        if (isUploaded) {
            local.markGroupPhotoUploaded(
                id = group.id,
                jpeg = jpeg,
                photoUrl = pendingGroupPhotoUrlOf(group, photoRemote),
            )
            PhotoUpload.UPLOADED
        } else {
            local.dropRefusedGroupPhoto(
                id = group.id,
                jpeg = jpeg,
            )
            PhotoUpload.REFUSED
        }
    }
}

// Why: a photo still to upload goes up under this change's version, which keeps the caches from the old one.
internal fun groupPhotoUrlOf(
    group: GroupEntity,
    photoRemote: GroupPhotoRemoteDataSource,
): String? = if (group.pendingPhoto != null) {
    pendingGroupPhotoUrlOf(group, photoRemote)
} else {
    group.photoUrl
}

private fun pendingGroupPhotoUrlOf(
    group: GroupEntity,
    photoRemote: GroupPhotoRemoteDataSource,
): String = photoRemote.urlOf(
    groupId = group.id,
    version = group.updatedAt,
)
