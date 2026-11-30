package com.quare.blitzsplit.android.feature.billdetail

import com.quare.blitzsplit.android.designsystem.layout.previewInitialsOf
import com.quare.blitzsplit.core.expenses.domain.model.AppCategory
import com.quare.blitzsplit.core.expenses.domain.model.BillLinkVisibility
import com.quare.blitzsplit.core.expenses.domain.model.CategoryTree
import com.quare.blitzsplit.core.expenses.domain.model.RelativeDay
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillAttachmentTile
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillCommentLiker
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillCommentRow
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillCommentThread
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillDetailUiState
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillHistoryChange
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillHistoryDay
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillHistoryEntry
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillHistoryKind
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillHistoryPart
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillPayer
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillReplyTarget
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillShareRow
import com.quare.blitzsplit.feature.billdetail.presentation.model.MyPartNote
import software.quare.loadable.toLoaded

private const val PREVIEW_SPENT_AT = 1_761_683_400_000L
private const val PREVIEW_TOTAL_MINOR = 64_200L
private const val PREVIEW_SHARE_MINOR = 12_840L
private const val PREVIEW_NOW = 1_761_726_600_000L

internal fun createPreviewBillDetailState(
    isMePayer: Boolean = false,
    isPending: Boolean = false,
    // Why: answering Diego offline, with an earlier reply of this device's user still in the queue.
    isReplyingOffline: Boolean = false,
    // Why: this device's user editing their own comment, "Editando comentário" over the composer.
    isEditingComment: Boolean = false,
): BillDetailUiState {
    val payerId = if (isMePayer) "me" else "bruno"
    val people = listOf(
        createPreviewRow(
            id = "me",
            name = "Pierre",
            initials = previewInitialsOf("Pierre"),
            color = AvatarColor.PEACH,
            isMe = true,
        ),
        createPreviewRow(
            id = "bruno",
            name = "Bruno",
            initials = previewInitialsOf("Bruno"),
            color = AvatarColor.GREEN,
        ),
        createPreviewRow(
            id = "ana",
            name = "Ana",
            initials = previewInitialsOf("Ana"),
            color = AvatarColor.BLUE,
        ),
        createPreviewRow(
            id = "carla",
            name = "Carla",
            initials = previewInitialsOf("Carla"),
            color = AvatarColor.LILAC,
        ),
        createPreviewRow(
            id = "diego",
            name = "Diego",
            initials = previewInitialsOf("Diego"),
            color = AvatarColor.SAND,
            hasJoined = false,
        ),
        createPreviewRow(
            id = "elisa",
            name = "Elisa",
            initials = previewInitialsOf("Elisa"),
            color = AvatarColor.BLUE,
        ),
    ).map { row ->
        row.copy(
            paidMinor = PREVIEW_TOTAL_MINOR.takeIf { row.memberId == payerId },
            shareMinor = PREVIEW_SHARE_MINOR.takeIf { row.memberId != "elisa" },
        )
    }
    return BillDetailUiState(
        groupName = "Viagem Floripa",
        groupInitials = "VF",
        groupColor = AvatarColor.GREEN,
        groupPhotoUrl = null,
        currency = GroupCurrency.BRL,
        description = "Jantar no Ostradamus",
        totalMinor = PREVIEW_TOTAL_MINOR,
        spentAt = PREVIEW_SPENT_AT,
        spentDay = RelativeDay.YESTERDAY,
        payers = listOf(
            BillPayer(
                memberId = if (isMePayer) "pierre" else "bruno",
                name = if (isMePayer) "Pierre" else "Bruno",
                initials = if (isMePayer) "P" else "B",
                avatarColor = if (isMePayer) AvatarColor.PEACH else AvatarColor.GREEN,
                photoUrl = null,
                isMe = isMePayer,
                opensProfile = true,
            ),
        ),
        categoryId = AppCategory.FOOD_MARKET.key,
        categories = CategoryTree.appOnly,
        isPending = isPending,
        myBalanceMinor = if (isMePayer) PREVIEW_TOTAL_MINOR - PREVIEW_SHARE_MINOR else -PREVIEW_SHARE_MINOR,
        myPartNote = if (isMePayer) {
            MyPartNote.OwedBy(
                names = listOf("Bruno", "Ana", "Carla", "Diego"),
                eachMinor = PREVIEW_SHARE_MINOR,
                totalMinor = PREVIEW_SHARE_MINOR * 4,
            )
        } else {
            MyPartNote.OwesPayers(listOf("Bruno"))
        },
        splitMode = SplitMode.EQUAL,
        people = people,
        deletion = null,
        isDeleting = false,
        isLoaded = true,
        threads = (
            if (isPending) {
                emptyList()
            } else {
                createPreviewThreads(
                    isReplyingOffline || isEditingComment,
                )
            }
        ).toLoaded(),
        commentDraft = when {
            isReplyingOffline -> "Sem pressa, Diego!"
            isEditingComment -> "Pode ser no Pix ou em dinheiro."
            else -> ""
        },
        replyTarget = if (isReplyingOffline) {
            BillReplyTarget(
                threadId = "c4",
                commentId = "c4",
                name = "Diego",
                isMe = false,
            )
        } else {
            null
        },
        editingCommentId = "c5".takeIf { isEditingComment },
        commentToDelete = null,
        likesCommentId = null,
        focusedCommentId = null,
        postedCommentId = null,
        history = (if (isPending) createPendingPreviewHistory() else createPreviewHistory()).toLoaded(),
        isHistoryFromDeviceOnly = isReplyingOffline,
        isOnline = !isReplyingOffline,
        isUndoing = false,
        attachments = (if (isPending) createPendingPreviewAttachments() else createPreviewAttachments()).toLoaded(),
        viewedAttachmentId = null,
        isAddingPhoto = false,
        photoCrop = null,
        keepsWholePhoto = true,
        paidWith = null,
    )
}

// Why: the receipt the bill was read from, then Ana's two photos; previews load no image, so the placeholders show.
private fun createPreviewAttachments(): List<BillAttachmentTile> = listOf(
    createPreviewAttachment(
        id = "a1",
        photoNumber = null,
        adderName = "Bruno",
    ),
    createPreviewAttachment(
        id = "a2",
        photoNumber = 1,
        adderName = "Ana",
    ),
    createPreviewAttachment(
        id = "a3",
        photoNumber = 2,
        adderName = "Ana",
    ),
)

// Why: a photo taken offline, waiting in the queue with its bill.
private fun createPendingPreviewAttachments(): List<BillAttachmentTile> = listOf(
    createPreviewAttachment(
        id = "a1",
        photoNumber = 1,
        adderName = "Pierre",
        isAddedByMe = true,
        isPending = true,
    ),
)

private fun createPreviewAttachment(
    id: String,
    photoNumber: Int?,
    adderName: String,
    isAddedByMe: Boolean = false,
    isPending: Boolean = false,
): BillAttachmentTile = BillAttachmentTile(
    id = id,
    isReceipt = photoNumber == null,
    localImage = null,
    imageUrl = null,
    isImageLoading = false,
    width = null,
    height = null,
    thumbnailPlacement = null,
    photoNumber = photoNumber,
    adderName = adderName,
    isAddedByMe = isAddedByMe,
    addedAt = PREVIEW_SPENT_AT,
    addedDay = if (isPending) RelativeDay.TODAY else RelativeDay.YESTERDAY,
    isPending = isPending,
    canRemove = photoNumber != null,
)

// Why: Carla's thread, where Bruno answered and fixed the split, then Diego through the bill's link.
private fun createPreviewThreads(hasQueuedReply: Boolean): List<BillCommentThread> = listOf(
    BillCommentThread(
        comment = createPreviewComment(
            id = "c1",
            name = "Carla",
            initials = previewInitialsOf("Carla"),
            color = AvatarColor.LILAC,
            body = "A cerveja que ficou comigo foi do Bruno, eu só tomei água.",
            likers = listOf(
                BillCommentLiker("Bruno", isMe = false),
                BillCommentLiker("Pierre", isMe = true),
            ),
        ),
        replies = listOf(
            createPreviewComment(
                id = "c2",
                name = "Bruno",
                initials = previewInitialsOf("Bruno"),
                color = AvatarColor.GREEN,
                body = "Verdade, passei para mim. Sua parte ficou R$ 98,00.",
                isEdited = true,
            ),
            createPreviewComment(
                id = "c3",
                name = "Carla",
                initials = previewInitialsOf("Carla"),
                color = AvatarColor.LILAC,
                body = "Valeu, Bruno!",
                replyToName = "Bruno",
            ),
        ),
    ),
    BillCommentThread(
        comment = createPreviewComment(
            id = "c4",
            name = "Diego",
            initials = previewInitialsOf("Diego"),
            color = AvatarColor.SAND,
            body = "Pago a minha parte amanhã, Bruno.",
            viaLink = true,
        ),
        replies = if (hasQueuedReply) {
            listOf(
                createPreviewComment(
                    id = "c5",
                    name = "Pierre",
                    initials = previewInitialsOf("Pierre"),
                    color = AvatarColor.PEACH,
                    body = "Pode ser no Pix.",
                    isMe = true,
                    isPending = true,
                ),
            )
        } else {
            emptyList()
        },
    ),
    // Why: a comment its author deleted, kept as "Comentário apagado" over the reply it had.
    BillCommentThread(
        comment = createPreviewComment(
            id = "c6",
            name = "Elisa",
            initials = previewInitialsOf("Elisa"),
            color = AvatarColor.BLUE,
            body = "",
            isDeleted = true,
        ),
        replies = listOf(
            createPreviewComment(
                id = "c7",
                name = "Ana",
                initials = previewInitialsOf("Ana"),
                color = AvatarColor.BLUE,
                body = "Combinado, fica para a próxima.",
            ),
        ),
    ),
)

private fun createPreviewComment(
    id: String,
    name: String,
    initials: String,
    color: AvatarColor,
    body: String,
    isMe: Boolean = false,
    viaLink: Boolean = false,
    replyToName: String? = null,
    isPending: Boolean = false,
    isEdited: Boolean = false,
    isDeleted: Boolean = false,
    likers: List<BillCommentLiker> = emptyList(),
): BillCommentRow = BillCommentRow(
    id = id,
    authorMemberId = id,
    authorName = name,
    initials = initials,
    avatarColor = color,
    photoUrl = null,
    isMe = isMe,
    isAuthor = isMe,
    viaLink = viaLink,
    replyToName = replyToName,
    body = body,
    postedAt = PREVIEW_NOW,
    postedDay = RelativeDay.TODAY,
    isEdited = isEdited,
    isDeleted = isDeleted,
    likers = likers,
    isLikedByMe = likers.any { it.isMe },
    isPending = isPending,
)

// Why: Ana's category change with Desfazer, Bruno's split, Ana's photos, the link, and how Bruno created it.
private fun createPreviewHistory(): List<BillHistoryDay> = listOf(
    BillHistoryDay(
        dayStartMillis = PREVIEW_NOW,
        relativeDay = RelativeDay.TODAY,
        entries = listOf(
            createPreviewEntry(
                id = "h1",
                kind = BillHistoryKind.EDITED,
                actor = "Ana",
                changes = listOf(BillHistoryChange.Category(AppCategory.FOOD_BAR.key, AppCategory.FOOD_RESTAURANT.key)),
                canUndo = true,
            ),
            createPreviewEntry(
                id = "h2",
                kind = BillHistoryKind.EDITED,
                actor = "Bruno",
                changes = listOf(
                    BillHistoryChange.Split(
                        beforeMode = SplitMode.EQUAL,
                        afterMode = SplitMode.AMOUNT,
                        parts = listOf(
                            BillHistoryPart(
                                name = "Carla",
                                isMe = false,
                                beforeMinor = 11_200L,
                                afterMinor = 9_800L,
                            ),
                            BillHistoryPart(
                                name = "Bruno",
                                isMe = false,
                                beforeMinor = 13_200L,
                                afterMinor = 14_600L,
                            ),
                            BillHistoryPart(
                                name = "Elisa",
                                isMe = false,
                                beforeMinor = 8_400L,
                                afterMinor = null,
                            ),
                        ),
                    ),
                    BillHistoryChange.Amount(61_200L, PREVIEW_TOTAL_MINOR),
                ),
            ),
        ),
    ),
    BillHistoryDay(
        dayStartMillis = PREVIEW_SPENT_AT,
        relativeDay = RelativeDay.YESTERDAY,
        entries = listOf(
            createPreviewEntry(
                id = "h3",
                kind = BillHistoryKind.ATTACHMENTS_ADDED,
                actor = "Ana",
                attachmentCount = 2,
            ),
            createPreviewEntry(
                id = "h4",
                kind = BillHistoryKind.LINK_CHANGED,
                actor = "Bruno",
                linkVisibility = BillLinkVisibility.ANYONE,
            ),
            createPreviewEntry(
                id = "h5",
                kind = BillHistoryKind.CREATED,
                actor = "Bruno",
                splitMode = SplitMode.AMOUNT,
                sharesCount = 6,
            ),
        ),
    ),
)

private fun createPendingPreviewHistory(): List<BillHistoryDay> = listOf(
    BillHistoryDay(
        dayStartMillis = PREVIEW_NOW,
        relativeDay = RelativeDay.TODAY,
        entries = listOf(
            createPreviewEntry(
                id = "h1",
                kind = BillHistoryKind.CREATED,
                actor = "Pierre",
                isMe = true,
                splitMode = SplitMode.EQUAL,
                sharesCount = 5,
                isPending = true,
            ),
        ),
    ),
)

private fun createPreviewEntry(
    id: String,
    kind: BillHistoryKind,
    actor: String,
    isMe: Boolean = false,
    changes: List<BillHistoryChange> = emptyList(),
    splitMode: SplitMode? = null,
    sharesCount: Int? = null,
    attachmentCount: Int = 0,
    linkVisibility: BillLinkVisibility? = null,
    isPending: Boolean = false,
    canUndo: Boolean = false,
): BillHistoryEntry = BillHistoryEntry(
    id = id,
    kind = kind,
    actorName = actor,
    actorInitials = previewInitialsOf(actor),
    actorColor = if (isMe) AvatarColor.PEACH else AvatarColor.GREEN,
    actorPhotoUrl = null,
    actorIsMe = isMe,
    actorMemberId = id,
    occurredAt = PREVIEW_NOW,
    changes = changes,
    amountMinor = PREVIEW_TOTAL_MINOR.takeIf { kind == BillHistoryKind.CREATED },
    splitMode = splitMode,
    sharesCount = sharesCount,
    attachmentCount = attachmentCount,
    isReceipt = false,
    linkVisibility = linkVisibility,
    isPending = isPending,
    canUndo = canUndo,
)

private fun createPreviewRow(
    id: String,
    name: String,
    initials: String,
    color: AvatarColor,
    isMe: Boolean = false,
    hasJoined: Boolean = true,
): BillShareRow = BillShareRow(
    memberId = id,
    name = name,
    initials = initials,
    avatarColor = color,
    photoUrl = null,
    isMe = isMe,
    hasJoined = hasJoined,
    paidMinor = null,
    shareMinor = null,
    opensProfile = true,
)
