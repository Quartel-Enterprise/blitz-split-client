package com.quare.blitzsplit.core.profile.domain.usecase.impl

import com.quare.blitzsplit.core.model.CropPhoto
import com.quare.blitzsplit.core.model.PhotoCrop
import com.quare.blitzsplit.core.profile.domain.model.PreparedBillPhoto
import com.quare.blitzsplit.core.profile.domain.usecase.PrepareBillPhoto
import com.quare.blitzsplit.core.profile.photo.toTransform
import com.quare.blitzsplit.core.profile.photo.toWholeTransform
import com.quare.blitzsplit.core.provider.image.BILL_IMAGE_MAX_SIDE_PX
import com.quare.blitzsplit.core.provider.image.BillCropEncoder
import com.quare.blitzsplit.core.utils.suspendRunCatching
import kotlin.math.min
import kotlin.math.roundToInt

class PrepareBillPhotoUseCase(
    private val encodeCrop: BillCropEncoder,
) : PrepareBillPhoto {
    override suspend fun invoke(
        photo: CropPhoto,
        crop: PhotoCrop,
        keepsWholePhoto: Boolean,
    ): Result<PreparedBillPhoto> = suspendRunCatching {
        if (keepsWholePhoto) {
            PreparedBillPhoto(
                image = encodeCrop(
                    source = photo.jpeg,
                    transform = crop.toWholeTransform(),
                    width = crop.turnedWidth,
                    height = crop.turnedHeight,
                ),
                frame = crop.toFrameInTurnedPhoto(),
            )
        } else {
            val side = sideOf(crop)
            PreparedBillPhoto(
                image = encodeCrop(
                    source = photo.jpeg,
                    transform = crop.toTransform(side),
                    width = side,
                    height = side,
                ),
                frame = null,
            )
        }
    }

    // Why: as many pixels as the framed square holds in the photo, so zooming in never blows a photo up.
    private fun sideOf(crop: PhotoCrop): Int =
        (min(crop.photoWidth, crop.photoHeight) / crop.zoom).roundToInt().coerceIn(1, BILL_IMAGE_MAX_SIDE_PX)
}
