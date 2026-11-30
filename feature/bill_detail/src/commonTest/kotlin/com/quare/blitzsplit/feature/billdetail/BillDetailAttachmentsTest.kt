package com.quare.blitzsplit.feature.billdetail

import com.quare.blitzsplit.core.activity.domain.usecase.impl.LoadBillHistoryUseCase
import com.quare.blitzsplit.core.activity.domain.usecase.impl.ObserveBillHistoryUseCase
import com.quare.blitzsplit.core.activity.testing.FakeActivityRepository
import com.quare.blitzsplit.core.expenses.data.repository.InMemoryDeletedBillRepository
import com.quare.blitzsplit.core.expenses.domain.model.BillAttachment
import com.quare.blitzsplit.core.expenses.domain.model.BillAttachmentAddition
import com.quare.blitzsplit.core.expenses.domain.model.BillAttachmentKind
import com.quare.blitzsplit.core.expenses.domain.model.Expense
import com.quare.blitzsplit.core.expenses.domain.model.ExpensePayer
import com.quare.blitzsplit.core.expenses.domain.model.ExpenseShare
import com.quare.blitzsplit.core.expenses.domain.model.RelativeDay
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.expenses.domain.usecase.AttachBillImage
import com.quare.blitzsplit.core.expenses.domain.usecase.LoadBillAttachmentUrls
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveExpense
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.AddBillCommentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DeleteBillCommentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DeleteExpenseUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.EditBillCommentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.LikeBillCommentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.LoadBillAttachmentImageUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.LoadBillAttachmentUrlsUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.NoticeBillGoneUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveBillAttachmentsUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveBillCommentsUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveBillPayingMethodUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveCategoryTreeUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveExpenseUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveExpensesUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveSettlementsUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.RemoveBillAttachmentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.UpdateExpenseUseCase
import com.quare.blitzsplit.core.expenses.testing.FakeBillAttachmentRepository
import com.quare.blitzsplit.core.expenses.testing.FakeBillCommentRepository
import com.quare.blitzsplit.core.expenses.testing.FakeCategoryRepository
import com.quare.blitzsplit.core.expenses.testing.FakeExpenseRepository
import com.quare.blitzsplit.core.expenses.testing.FakePayingMethodRepository
import com.quare.blitzsplit.core.expenses.testing.FakeSettlementRepository
import com.quare.blitzsplit.core.groups.domain.model.Group
import com.quare.blitzsplit.core.groups.domain.model.GroupMember
import com.quare.blitzsplit.core.groups.domain.model.GroupReminder
import com.quare.blitzsplit.core.groups.domain.usecase.ObserveGroup
import com.quare.blitzsplit.core.groups.domain.usecase.impl.ObserveGroupUseCase
import com.quare.blitzsplit.core.groups.testing.FakeGroupRepository
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.CropPhoto
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupShape
import com.quare.blitzsplit.core.model.GroupTab
import com.quare.blitzsplit.core.model.GroupType
import com.quare.blitzsplit.core.model.PhotoCrop
import com.quare.blitzsplit.core.model.PhotoCropEvent
import com.quare.blitzsplit.core.model.PhotoFrame
import com.quare.blitzsplit.core.navigation.BackStackNavigator
import com.quare.blitzsplit.core.navigation.Route
import com.quare.blitzsplit.core.profile.domain.model.PhotoTooLargeException
import com.quare.blitzsplit.core.profile.domain.model.PreparedBillPhoto
import com.quare.blitzsplit.core.profile.domain.usecase.LoadCropPhoto
import com.quare.blitzsplit.core.profile.domain.usecase.PrepareBillPhoto
import com.quare.blitzsplit.core.provider.image.BillImage
import com.quare.blitzsplit.core.provider.image.ImageTooLargeException
import com.quare.blitzsplit.core.provider.image.UnsupportedImageException
import com.quare.blitzsplit.core.sync.domain.usecase.ObserveFirstDownload
import com.quare.blitzsplit.core.utils.MinuteTicks
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillDetailUiAction
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillDetailUiEvent
import com.quare.blitzsplit.feature.billdetail.presentation.model.BillPhotoError
import com.quare.blitzsplit.feature.billdetail.presentation.viewmodel.BillDetailViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone
import software.quare.connectivity.NetworkConnectivityObserver
import software.quare.loadable.Loadable
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

// Conta's "Anexos" (7.3g): the tiles, the signed URLs, adding and removing a photo and the viewer.
class BillDetailAttachmentsTest {
    private val payingMethods = FakePayingMethodRepository()
    private val trackedEvents = mutableListOf<Pair<String, Map<String, Any>>>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var groups: FakeGroupRepository
    private lateinit var expenses: FakeExpenseRepository
    private lateinit var navigator: BackStackNavigator
    private lateinit var attachments: FakeBillAttachmentRepository
    private val isOnline = MutableStateFlow(true)
    private val minutes = MutableSharedFlow<Unit>()
    private lateinit var viewModel: BillDetailViewModel
    private val actions = mutableListOf<BillDetailUiAction>()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `GIVEN the receipt and two photos WHEN the bill opens THEN lists the receipt then Foto 1 and Foto 2`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(receipt, photoA, photoB))

            // When
            val tiles = viewModel.uiState.value.attachments
                .loadedItems()

            // Then
            assertEquals(listOf(RECEIPT, PHOTO_A, PHOTO_B), tiles.map { it.id })
            assertEquals(listOf(true, false, false), tiles.map { it.isReceipt })
            assertEquals(listOf(null, 1, 2), tiles.map { it.photoNumber })
        }

    @Test
    fun `GIVEN photos of another bill WHEN the bill opens THEN lists only the photos of this one`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(
                    photoA,
                    attachment(
                        id = "other",
                        expenseId = "expense-2",
                    ),
                ),
            )

            // When
            val tiles = viewModel.uiState.value.attachments
                .loadedItems()

            // Then
            assertEquals(listOf(PHOTO_A), tiles.map { it.id })
        }

    @Test
    fun `GIVEN Room not read yet WHEN the bill opens THEN the attachments load and a photo cannot be added`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(photoA),
                isRoomRead = false,
            )

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(Loadable.Loading, state.attachments)
            assertFalse(state.canAddPhoto)
        }

    @Test
    fun `GIVEN a photo by Ana and one by the device user WHEN the bill opens THEN says who added each`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(
                    attachment(
                        id = PHOTO_A,
                        addedByMemberId = ANA,
                    ),
                    attachment(
                        id = PHOTO_B,
                        addedByMemberId = PIERRE,
                    ),
                ),
            )

            // When
            val tiles = viewModel.uiState.value.attachments
                .loadedItems()

            // Then
            assertEquals(listOf("Ana", "Pierre"), tiles.map { it.adderName })
            assertEquals(listOf(false, true), tiles.map { it.isAddedByMe })
        }

    @Test
    fun `GIVEN a photo by someone who left the group WHEN the bill opens THEN it has no name`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(attachment(addedByMemberId = FORMER)))

            // When
            val tile = viewModel.uiState.value.attachments
                .loadedItems()
                .single()

            // Then
            assertNull(tile.adderName)
            assertFalse(tile.isAddedByMe)
        }

    @Test
    fun `GIVEN a photo by Ana WHEN a sync renames her THEN the photo shows her new name`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = listOf(attachment(addedByMemberId = ANA)))
        val renamed = trip.copy(members = listOf(ana.copy(name = "Ana Paula"), pierre, bruno))

        // When
        groups.groups.value = listOf(renamed)

        // Then
        assertEquals(
            "Ana Paula",
            viewModel.uiState.value.attachments
                .loadedItems()
                .single()
                .adderName,
        )
    }

    @Test
    fun `GIVEN a photo added today WHEN midnight passes with the bill open THEN it reads as yesterday`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(attachment(addedAt = earlierToday)))
            assertEquals(
                RelativeDay.TODAY,
                viewModel.uiState.value.attachments
                    .loadedItems()
                    .single()
                    .addedDay,
            )
            nowMillis += 1.days.inWholeMilliseconds

            // When
            minutes.emit(Unit)

            // Then
            assertEquals(
                RelativeDay.YESTERDAY,
                viewModel.uiState.value.attachments
                    .loadedItems()
                    .single()
                    .addedDay,
            )
        }

    @Test
    fun `GIVEN synced photos online WHEN the bill opens THEN asks their signed URLs and draws them`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(photoA, photoB),
                imageUrls = mapOf(PHOTO_A to URL_A, PHOTO_B to URL_B),
            )

            // When
            val tiles = viewModel.uiState.value.attachments
                .loadedItems()

            // Then
            assertEquals(listOf(listOf(PHOTO_A, PHOTO_B)), attachments.urlRequests)
            assertEquals(listOf(URL_A, URL_B), tiles.map { it.imageUrl })
        }

    @Test
    fun `GIVEN synced photos offline WHEN the bill opens THEN asks no URL and draws no image`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(photoA),
                imageUrls = mapOf(PHOTO_A to URL_A),
                online = false,
            )

            // When
            val tile = viewModel.uiState.value.attachments
                .loadedItems()
                .single()

            // Then
            assertTrue(attachments.urlRequests.isEmpty())
            assertNull(tile.imageUrl)
        }

    @Test
    fun `GIVEN the bill open offline with a synced photo WHEN the internet comes back THEN draws its signed URL`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(photoA),
                imageUrls = mapOf(PHOTO_A to URL_A),
                online = false,
            )

            // When
            isOnline.value = true

            // Then
            assertEquals(listOf(listOf(PHOTO_A)), attachments.urlRequests)
            assertEquals(
                URL_A,
                viewModel.uiState.value.attachments
                    .loadedItems()
                    .single()
                    .imageUrl,
            )
        }

    @Test
    fun `GIVEN only photos added here not up yet WHEN the bill opens online THEN asks no URL and draws their JPEG`() =
        runTest(testDispatcher) {
            // Given
            val jpeg = byteArrayOf(1, 2, 3)
            prepareScenario(
                storedAttachments = listOf(
                    attachment(
                        id = PHOTO_A,
                        isPending = true,
                        hasPendingImage = true,
                    ),
                ),
                pendingImages = mapOf(PHOTO_A to jpeg),
            )

            // When
            val tile = viewModel.uiState.value.attachments
                .loadedItems()
                .single()

            // Then
            assertTrue(attachments.urlRequests.isEmpty())
            assertTrue(jpeg.contentEquals(tile.localImage))
            assertNull(tile.imageUrl)
            assertTrue(tile.isPending)
        }

    @Test
    fun `GIVEN photos drawn WHEN a minute passes and the repository signs them again THEN draws the new URLs`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(photoA),
                imageUrls = mapOf(PHOTO_A to URL_A),
            )
            attachments.imageUrls = mapOf(PHOTO_A to "https://signed/a-again")

            // When
            minutes.emit(Unit)

            // Then
            assertEquals(2, attachments.urlRequests.size)
            assertEquals(
                "https://signed/a-again",
                viewModel.uiState.value.attachments
                    .loadedItems()
                    .single()
                    .imageUrl,
            )
        }

    @Test
    fun `GIVEN the signed URLs failed WHEN a minute passes THEN tries again and draws them`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(photoA),
                imageUrls = mapOf(PHOTO_A to URL_A),
                urlsError = IllegalStateException("bucket unreachable"),
            )
            attachments.urlsError = null

            // When
            minutes.emit(Unit)

            // Then
            assertEquals(2, attachments.urlRequests.size)
            assertEquals(
                URL_A,
                viewModel.uiState.value.attachments
                    .loadedItems()
                    .single()
                    .imageUrl,
            )
        }

    @Test
    fun `GIVEN photos offline WHEN a minute passes THEN asks no URL`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedAttachments = listOf(photoA),
            imageUrls = mapOf(PHOTO_A to URL_A),
            online = false,
        )

        // When
        minutes.emit(Unit)

        // Then
        assertTrue(attachments.urlRequests.isEmpty())
    }

    @Test
    fun `GIVEN a photo drawn WHEN a sync brings another synced photo THEN asks again and draws the new one`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(photoA),
                imageUrls = mapOf(PHOTO_A to URL_A, PHOTO_B to URL_B),
            )

            // When
            attachments.attachments.value = listOf(photoA, photoB)

            // Then
            assertEquals(2, attachments.urlRequests.size)
            assertEquals(
                listOf(URL_A, URL_B),
                viewModel.uiState.value.attachments
                    .loadedItems()
                    .map { it.imageUrl },
            )
        }

    @Test
    fun `GIVEN a photo added here WHEN the sync takes it up THEN keeps drawing its JPEG without asking its URL`() =
        runTest(testDispatcher) {
            // Given
            val jpeg = byteArrayOf(1, 2, 3)
            val pending = attachment(
                id = PHOTO_A,
                isPending = true,
                hasPendingImage = true,
            )
            prepareScenario(
                storedAttachments = listOf(pending),
                imageUrls = mapOf(PHOTO_A to URL_A),
                pendingImages = mapOf(PHOTO_A to jpeg),
            )

            // When
            attachments.attachments.value = listOf(
                pending.copy(
                    isPending = false,
                    hasPendingImage = false,
                ),
            )

            // Then
            // Why: no placeholder blinks while a signed URL comes, nor a second download of the same photo.
            val tile = viewModel.uiState.value.attachments
                .loadedItems()
                .single()
            assertTrue(jpeg.contentEquals(tile.localImage))
            assertEquals(listOf(PHOTO_A), attachments.imageRequests)
            assertFalse(tile.isPending)
            assertTrue(attachments.urlRequests.isEmpty())
        }

    @Test
    fun `GIVEN the signed URLs fail WHEN the bill opens online THEN draws no image and says nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(photoA),
                imageUrls = mapOf(PHOTO_A to URL_A),
                urlsError = IllegalStateException("bucket unreachable"),
            )

            // When
            val tile = viewModel.uiState.value.attachments
                .loadedItems()
                .single()

            // Then
            assertEquals(1, attachments.urlRequests.size)
            assertNull(tile.imageUrl)
            assertTrue(actions.isEmpty())
        }

    @Test
    fun `GIVEN online a synced photo whose URL is being signed WHEN the bill opens THEN its tile is loading`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(photoA),
                imageUrls = mapOf(PHOTO_A to URL_A),
                urlsGate = CompletableDeferred(),
            )

            // When
            val tile = viewModel.uiState.value.attachments
                .loadedItems()
                .single()

            // Then
            assertTrue(tile.isImageLoading)
            assertNull(tile.imageUrl)
        }

    @Test
    fun `GIVEN a photo whose URL is being signed WHEN the URL comes THEN its tile draws it and is not loading`() =
        runTest(testDispatcher) {
            // Given
            val gate = CompletableDeferred<Unit>()
            prepareScenario(
                storedAttachments = listOf(photoA),
                imageUrls = mapOf(PHOTO_A to URL_A),
                urlsGate = gate,
            )

            // When
            gate.complete(Unit)

            // Then
            val tile = viewModel.uiState.value.attachments
                .loadedItems()
                .single()
            assertEquals(URL_A, tile.imageUrl)
            assertFalse(tile.isImageLoading)
        }

    @Test
    fun `GIVEN synced photos offline WHEN the bill opens THEN no tile is loading`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedAttachments = listOf(receipt, photoA, photoB),
            imageUrls = mapOf(RECEIPT to URL_A, PHOTO_A to URL_A, PHOTO_B to URL_B),
            online = false,
        )

        // When
        val tiles = viewModel.uiState.value.attachments
            .loadedItems()

        // Then
        assertEquals(listOf(false, false, false), tiles.map { it.isImageLoading })
    }

    @Test
    fun `GIVEN online the signed URLs fail WHEN the bill opens THEN the tile keeps loading`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(photoA),
                imageUrls = mapOf(PHOTO_A to URL_A),
                urlsError = IllegalStateException("bucket unreachable"),
            )

            // When
            val tile = viewModel.uiState.value.attachments
                .loadedItems()
                .single()

            // Then
            assertTrue(tile.isImageLoading)
        }

    @Test
    fun `GIVEN the signed URLs failed WHEN a minute passes and they are signed THEN the tile is no longer loading`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(photoA),
                imageUrls = mapOf(PHOTO_A to URL_A),
                urlsError = IllegalStateException("bucket unreachable"),
            )
            attachments.urlsError = null

            // When
            minutes.emit(Unit)

            // Then
            assertFalse(
                viewModel.uiState.value.attachments
                    .loadedItems()
                    .single()
                    .isImageLoading,
            )
        }

    @Test
    fun `GIVEN online a photo added here not up yet WHEN the bill opens THEN its tile is not loading`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(
                    attachment(
                        id = PHOTO_A,
                        isPending = true,
                        hasPendingImage = true,
                    ),
                ),
                pendingImages = mapOf(PHOTO_A to byteArrayOf(1, 2, 3)),
                urlsGate = CompletableDeferred(),
            )

            // When
            val tile = viewModel.uiState.value.attachments
                .loadedItems()
                .single()

            // Then
            assertFalse(tile.isImageLoading)
        }

    @Test
    fun `GIVEN online a photo added here WHEN the sync takes it up THEN its tile is still not loading`() =
        runTest(testDispatcher) {
            // Given
            val pending = attachment(
                id = PHOTO_A,
                isPending = true,
                hasPendingImage = true,
            )
            prepareScenario(
                storedAttachments = listOf(pending),
                imageUrls = mapOf(PHOTO_A to URL_A),
                pendingImages = mapOf(PHOTO_A to byteArrayOf(1, 2, 3)),
                urlsGate = CompletableDeferred(),
            )

            // When
            attachments.attachments.value = listOf(
                pending.copy(
                    isPending = false,
                    hasPendingImage = false,
                ),
            )

            // Then
            assertFalse(
                viewModel.uiState.value.attachments
                    .loadedItems()
                    .single()
                    .isImageLoading,
            )
        }

    @Test
    fun `GIVEN a synced photo whose URL is being signed WHEN the internet goes THEN its tile is no longer loading`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(photoA),
                imageUrls = mapOf(PHOTO_A to URL_A),
                urlsGate = CompletableDeferred(),
            )

            // When
            isOnline.value = false

            // Then
            assertFalse(
                viewModel.uiState.value.attachments
                    .loadedItems()
                    .single()
                    .isImageLoading,
            )
        }

    @Test
    fun `GIVEN the bill open offline with a synced photo WHEN the internet comes back THEN its tile loads its URL`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(photoA),
                imageUrls = mapOf(PHOTO_A to URL_A),
                online = false,
                urlsGate = CompletableDeferred(),
            )

            // When
            isOnline.value = true

            // Then
            assertTrue(
                viewModel.uiState.value.attachments
                    .loadedItems()
                    .single()
                    .isImageLoading,
            )
        }

    @Test
    fun `GIVEN a synced photo drawn WHEN the internet goes THEN keeps its URL and is not loading`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(photoA),
                imageUrls = mapOf(PHOTO_A to URL_A),
            )

            // When
            isOnline.value = false

            // Then
            val tile = viewModel.uiState.value.attachments
                .loadedItems()
                .single()
            assertEquals(URL_A, tile.imageUrl)
            assertFalse(tile.isImageLoading)
        }

    @Test
    fun `GIVEN the receipt and two photos WHEN the bill opens THEN counts two of five photos and one can be added`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(receipt, photoA, photoB))

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(2, state.photoCount)
            assertEquals(5, state.photoLimit)
            assertTrue(state.showsAddPhoto)
            assertTrue(state.canAddPhoto)
        }

    @Test
    fun `GIVEN a bill without attachments WHEN it opens offline THEN counts no photo and one can be added`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(online = false)

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(0, state.photoCount)
            assertTrue(state.canAddPhoto)
        }

    @Test
    fun `GIVEN the receipt and five photos WHEN the bill opens THEN no more photo can be added`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(receipt) + fivePhotos)

            // When
            val state = viewModel.uiState.value

            // Then
            assertEquals(5, state.photoCount)
            assertFalse(state.canAddPhoto)
            assertFalse(state.showsAddPhoto)
        }

    @Test
    fun `GIVEN four photos WHEN a sync brings a fifth THEN no more photo can be added`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = fivePhotos.take(4))

        // When
        attachments.attachments.value = fivePhotos

        // Then
        assertFalse(viewModel.uiState.value.canAddPhoto)
    }

    @Test
    fun `GIVEN the bill is being deleted WHEN reading Anexos THEN no photo can be added`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedAttachments = listOf(photoA),
            deleteGate = CompletableDeferred(),
        )
        viewModel.onEvent(BillDetailUiEvent.OnDeleteClicked)
        viewModel.onEvent(BillDetailUiEvent.OnDeleteConfirmed)

        // When
        val state = viewModel.uiState.value

        // Then
        assertTrue(state.showsAddPhoto)
        assertFalse(state.canAddPhoto)
    }

    @Test
    fun `GIVEN the bill is open WHEN picking a photo THEN adds it by the device user to this bill`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val picked = byteArrayOf(9, 8, 7)

            // When
            addPhoto(picked)

            // Then
            val added = attachments.attachments.value
                .single()
            assertEquals(BillAttachmentKind.PHOTO, added.kind)
            assertEquals(EXPENSE_ID, added.expenseId)
            assertEquals(GROUP_ID, added.groupId)
            assertEquals(PIERRE, added.addedByMemberId)
            assertTrue(added.hasPendingImage)
            assertTrue(picked.contentEquals(attachments.pendingImages[added.id]))
            assertFalse(viewModel.uiState.value.isAddingPhoto)
            assertTrue(actions.isEmpty())
        }

    @Test
    fun `GIVEN the bill is open WHEN picking a photo THEN shows it as Foto 1 by the device user waiting to go up`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val picked = byteArrayOf(9, 8, 7)

            // When
            addPhoto(picked)

            // Then
            val state = viewModel.uiState.value
            val tile = state.attachments.loadedItems().single()
            assertEquals(1, tile.photoNumber)
            assertTrue(tile.isAddedByMe)
            assertEquals("Pierre", tile.adderName)
            assertTrue(tile.isPending)
            assertTrue(picked.contentEquals(tile.localImage))
            assertEquals(RelativeDay.TODAY, tile.addedDay)
            assertEquals(1, state.photoCount)
            assertTrue(attachments.urlRequests.isEmpty())
        }

    @Test
    fun `GIVEN no internet WHEN picking a photo THEN still adds it`() = runTest(testDispatcher) {
        // Given
        prepareScenario(online = false)

        // When
        addPhoto(byteArrayOf(1))

        // Then
        assertEquals(1, attachments.attachments.value.size)
        assertEquals(1, viewModel.uiState.value.photoCount)
        assertTrue(actions.isEmpty())
    }

    @Test
    fun `GIVEN the photo is being made ready WHEN reading Anexos THEN it is adding and no other can be added`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(addGate = CompletableDeferred())

            // When
            addPhoto(byteArrayOf(1))

            // Then
            val state = viewModel.uiState.value
            assertTrue(state.isAddingPhoto)
            assertFalse(state.canAddPhoto)
        }

    @Test
    fun `GIVEN a photo being made ready WHEN it is kept THEN is no longer adding`() = runTest(testDispatcher) {
        // Given
        val gate = CompletableDeferred<Unit>()
        prepareScenario(addGate = gate)
        addPhoto(byteArrayOf(1))

        // When
        gate.complete(Unit)

        // Then
        assertFalse(viewModel.uiState.value.isAddingPhoto)
        assertEquals(1, attachments.attachments.value.size)
    }

    @Test
    fun `GIVEN a photo being made ready WHEN picking another THEN only the first is added`() = runTest(testDispatcher) {
        // Given
        prepareScenario(addGate = CompletableDeferred())
        addPhoto(byteArrayOf(1))

        // When
        addPhoto(byteArrayOf(2))

        // Then
        assertEquals(1, additions)
        assertTrue(viewModel.uiState.value.isAddingPhoto)
    }

    @Test
    fun `GIVEN five photos WHEN picking another THEN nothing is added and nothing is said`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = fivePhotos)

        // When
        addPhoto(byteArrayOf(1))

        // Then
        assertEquals(0, additions)
        assertEquals(5, attachments.attachments.value.size)
        assertTrue(actions.isEmpty())
    }

    @Test
    fun `GIVEN Room not read yet WHEN picking a photo THEN nothing is added`() = runTest(testDispatcher) {
        // Given
        prepareScenario(isRoomRead = false)

        // When
        addPhoto(byteArrayOf(1))

        // Then
        assertEquals(0, additions)
    }

    @Test
    fun `GIVEN the bill is being deleted WHEN picking a photo THEN nothing is added`() = runTest(testDispatcher) {
        // Given
        prepareScenario(deleteGate = CompletableDeferred())
        viewModel.onEvent(BillDetailUiEvent.OnDeleteClicked)
        viewModel.onEvent(BillDetailUiEvent.OnDeleteConfirmed)

        // When
        addPhoto(byteArrayOf(1))

        // Then
        assertEquals(0, additions)
    }

    @Test
    fun `GIVEN a photo framed while the bill is deleted WHEN tapping Done THEN adds nothing and counts no confirm`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(deleteGate = CompletableDeferred())
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            viewModel.onEvent(BillDetailUiEvent.OnDeleteClicked)
            viewModel.onEvent(BillDetailUiEvent.OnDeleteConfirmed)
            trackedEvents.clear()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            assertEquals(0, additions)
            assertNotNull(viewModel.uiState.value.photoCrop)
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN a deletion while the photo is read WHEN it is read THEN Adjust photo stays closed`() =
        runTest(testDispatcher) {
            // Given
            val loadGate = CompletableDeferred<Unit>()
            prepareScenario(
                loadGate = loadGate,
                deleteGate = CompletableDeferred(),
            )
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            viewModel.onEvent(BillDetailUiEvent.OnDeleteClicked)
            viewModel.onEvent(BillDetailUiEvent.OnDeleteConfirmed)

            // When
            loadGate.complete(Unit)

            // Then
            val state = viewModel.uiState.value
            assertNull(state.photoCrop)
            assertFalse(state.isAddingPhoto)
            assertEquals(0, additions)
        }

    @Test
    fun `GIVEN another device filled the five photos WHEN picking a photo THEN says the bill has no room`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(hasRoom = false)

            // When
            addPhoto(byteArrayOf(1))

            // Then
            assertEquals(listOf<BillDetailUiAction>(BillDetailUiAction.ShowPhotoError(BillPhotoError.NO_ROOM)), actions)
            assertFalse(viewModel.uiState.value.isAddingPhoto)
            assertTrue(attachments.attachments.value.isEmpty())
        }

    @Test
    fun `GIVEN a file that is no image WHEN picking it THEN says it cannot be opened`() = runTest(testDispatcher) {
        // Given
        prepareScenario(loadError = UnsupportedImageException())

        // When
        addPhoto(byteArrayOf(1))

        // Then
        assertEquals(listOf<BillDetailUiAction>(BillDetailUiAction.ShowPhotoError(BillPhotoError.UNREADABLE)), actions)
        assertFalse(viewModel.uiState.value.isAddingPhoto)
        assertTrue(attachments.attachments.value.isEmpty())
    }

    @Test
    fun `GIVEN the device cannot keep the photo WHEN picking it THEN says it failed`() = runTest(testDispatcher) {
        // Given
        prepareScenario(addError = IllegalStateException("bill gone"))

        // When
        addPhoto(byteArrayOf(1))

        // Then
        assertEquals(listOf<BillDetailUiAction>(BillDetailUiAction.ShowPhotoError(BillPhotoError.FAILED)), actions)
        assertFalse(viewModel.uiState.value.isAddingPhoto)
    }

    @Test
    fun `GIVEN the bill is open WHEN picking a photo THEN opens Adjust photo on it as picked and adds nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val picked = byteArrayOf(9, 8, 7)

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(picked))

            // Then
            val state = viewModel.uiState.value
            val editor = state.photoCrop
            assertTrue(picked.contentEquals(editor?.photo?.jpeg))
            assertEquals(
                PhotoCrop.of(
                    photoWidth = 1600,
                    photoHeight = 1200,
                    canFit = true,
                ),
                editor?.crop,
            )
            assertFalse(state.isAddingPhoto)
            assertEquals(0, additions)
            assertTrue(preparations.isEmpty())
            assertTrue(actions.isEmpty())
        }

    @Test
    fun `GIVEN Adjust photo on a long photo WHEN zooming all the way out THEN the whole photo fits in the square`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(9, 8, 7)))
            val minZoom = viewModel.uiState.value.photoCrop
                ?.crop
                ?.minZoom ?: error("no editor")

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnZoomChanged(minZoom)))

            // Then
            val crop = viewModel.uiState.value.photoCrop
                ?.crop
            assertEquals(
                expected = 1f,
                actual = (crop?.photoWidthInFrame ?: 0f) * (crop?.zoom ?: 0f),
                absoluteTolerance = 0.001f,
            )
            assertEquals(
                expected = 0.75f,
                actual = (crop?.photoHeightInFrame ?: 0f) * (crop?.zoom ?: 0f),
                absoluteTolerance = 0.001f,
            )
        }

    @Test
    fun `GIVEN the picked photo is being read WHEN reading Anexos THEN the tile spins and Adjust photo is closed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(loadGate = CompletableDeferred())

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

            // Then
            val state = viewModel.uiState.value
            assertTrue(state.isAddingPhoto)
            assertNull(state.photoCrop)
            assertFalse(state.canAddPhoto)
        }

    @Test
    fun `GIVEN Adjust photo is open WHEN reading Anexos THEN no other photo can be added`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

        // When
        val state = viewModel.uiState.value

        // Then
        assertFalse(state.canAddPhoto)
    }

    @Test
    fun `GIVEN Adjust photo is open WHEN picking another photo THEN keeps framing the first and reads no other`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            val first = byteArrayOf(1)
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(first))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(2)))

            // Then
            assertEquals(1, loads)
            assertTrue(
                first.contentEquals(
                    viewModel.uiState.value.photoCrop
                        ?.photo
                        ?.jpeg,
                ),
            )
        }

    @Test
    fun `GIVEN Adjust photo is open WHEN tapping Rotate THEN the photo turns a quarter in the frame`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnTurnClicked))

            // Then
            val crop = viewModel.uiState.value.photoCrop
                ?.crop
            assertEquals(1, crop?.quarterTurns)
            assertEquals(
                PhotoCrop
                    .of(
                        photoWidth = 1600,
                        photoHeight = 1200,
                        canFit = true,
                    ).toTurned(),
                crop,
            )
        }

    @Test
    fun `GIVEN Adjust photo is open WHEN dragging the photo THEN it moves in the frame`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

        // When
        viewModel.onEvent(
            BillDetailUiEvent.OnPhotoCrop(
                PhotoCropEvent.OnDragged(
                    dx = 0.1f,
                    dy = 0f,
                ),
            ),
        )

        // Then
        assertEquals(
            PhotoCrop
                .of(
                    photoWidth = 1600,
                    photoHeight = 1200,
                    canFit = true,
                ).toDragged(0.1f, 0f),
            viewModel.uiState.value.photoCrop
                ?.crop,
        )
    }

    @Test
    fun `GIVEN the photo turned in Adjust photo WHEN tapping Done THEN makes the square of that photo as framed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnTurnClicked))
            val editor = viewModel.uiState.value.photoCrop

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            val (photo, crop) = preparations.single()
            assertSame(editor?.photo, photo)
            assertEquals(editor?.crop, crop)
            assertEquals(1, crop.quarterTurns)
        }

    @Test
    fun `GIVEN Adjust photo is open WHEN tapping Done THEN attaches exactly the square made from it`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            assertSame(preparedImages.single(), attachedImages.single())
            val added = attachments.attachments.value
                .single()
            assertEquals(BillAttachmentKind.PHOTO, added.kind)
            assertEquals(PIERRE, added.addedByMemberId)
            assertEquals(1200, added.width)
            assertEquals(1200, added.height)
        }

    @Test
    fun `GIVEN the square is still being kept WHEN tapping Done THEN Adjust photo closes at once and the tile spins`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(addGate = CompletableDeferred())
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            val state = viewModel.uiState.value
            assertNull(state.photoCrop)
            assertTrue(state.isAddingPhoto)
            assertFalse(state.canAddPhoto)
        }

    @Test
    fun `GIVEN Adjust photo is open WHEN tapping Cancel THEN it closes and nothing is added nor said`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnDismissed))

            // Then
            val state = viewModel.uiState.value
            assertNull(state.photoCrop)
            assertFalse(state.isAddingPhoto)
            assertTrue(state.canAddPhoto)
            assertTrue(preparations.isEmpty())
            assertEquals(0, additions)
            assertTrue(attachments.attachments.value.isEmpty())
            assertTrue(actions.isEmpty())
        }

    @Test
    fun `GIVEN Adjust photo was cancelled WHEN a late Done arrives THEN nothing is added`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
        viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnDismissed))

        // When
        viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

        // Then
        assertTrue(preparations.isEmpty())
        assertEquals(0, additions)
        assertFalse(viewModel.uiState.value.isAddingPhoto)
        assertTrue(actions.isEmpty())
    }

    @Test
    fun `GIVEN Adjust photo is not open WHEN a Rotate arrives THEN nothing opens`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnTurnClicked))

        // Then
        assertNull(viewModel.uiState.value.photoCrop)
        assertTrue(viewModel.uiState.value.canAddPhoto)
    }

    @Test
    fun `GIVEN a photo too large to read WHEN picking it THEN says it is too large and opens nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(loadError = PhotoTooLargeException())

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

            // Then
            assertEquals(
                listOf<BillDetailUiAction>(BillDetailUiAction.ShowPhotoError(BillPhotoError.TOO_LARGE)),
                actions,
            )
            val state = viewModel.uiState.value
            assertNull(state.photoCrop)
            assertFalse(state.isAddingPhoto)
            assertEquals(0, additions)
        }

    @Test
    fun `GIVEN the photo cannot be read for another reason WHEN picking it THEN says it failed and opens nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(loadError = IllegalStateException("disk"))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

            // Then
            assertEquals(listOf<BillDetailUiAction>(BillDetailUiAction.ShowPhotoError(BillPhotoError.FAILED)), actions)
            val state = viewModel.uiState.value
            assertNull(state.photoCrop)
            assertFalse(state.isAddingPhoto)
            assertEquals(0, additions)
        }

    @Test
    fun `GIVEN the square stays too large WHEN tapping Done THEN says it is too large and adds nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(prepareError = ImageTooLargeException())
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            assertEquals(
                listOf<BillDetailUiAction>(BillDetailUiAction.ShowPhotoError(BillPhotoError.TOO_LARGE)),
                actions,
            )
            assertFalse(viewModel.uiState.value.isAddingPhoto)
            assertEquals(0, additions)
        }

    @Test
    fun `GIVEN the square cannot be decoded WHEN tapping Done THEN says the image cannot be opened and adds nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(prepareError = UnsupportedImageException())
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            assertEquals(
                listOf<BillDetailUiAction>(BillDetailUiAction.ShowPhotoError(BillPhotoError.UNREADABLE)),
                actions,
            )
            assertFalse(viewModel.uiState.value.isAddingPhoto)
            assertEquals(0, additions)
        }

    @Test
    fun `GIVEN the square cannot be made for another reason WHEN tapping Done THEN says it failed and adds nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(prepareError = IllegalStateException("out of memory"))
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            assertEquals(listOf<BillDetailUiAction>(BillDetailUiAction.ShowPhotoError(BillPhotoError.FAILED)), actions)
            assertFalse(viewModel.uiState.value.isAddingPhoto)
            assertEquals(0, additions)
        }

    @Test
    fun `GIVEN another device filled the five photos meanwhile WHEN tapping Done THEN says there is no room`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = (1..4).map { attachment(id = "photo-$it") })
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            attachments.hasRoom = false

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            assertEquals(listOf<BillDetailUiAction>(BillDetailUiAction.ShowPhotoError(BillPhotoError.NO_ROOM)), actions)
            assertFalse(viewModel.uiState.value.isAddingPhoto)
            assertEquals(4, attachments.attachments.value.size)
        }

    @Test
    fun `GIVEN the platform could not read the file WHEN it says so THEN says the image cannot be opened`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoUnreadable)

            // Then
            assertEquals(
                listOf<BillDetailUiAction>(BillDetailUiAction.ShowPhotoError(BillPhotoError.UNREADABLE)),
                actions,
            )
            assertEquals(0, additions)
        }

    @Test
    fun `GIVEN the bill opens WHEN reading the viewer THEN it is closed`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = listOf(receipt, photoA))

        // When
        val state = viewModel.uiState.value

        // Then
        assertNull(state.viewedAttachmentId)
        assertNull(state.viewedAttachmentIndex)
        assertNull(state.viewedAttachment)
    }

    @Test
    fun `GIVEN the receipt and two photos WHEN tapping Foto 2 THEN the viewer opens on it`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = listOf(receipt, photoA, photoB))

        // When
        viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_B))

        // Then
        val state = viewModel.uiState.value
        assertEquals(PHOTO_B, state.viewedAttachmentId)
        assertEquals(2, state.viewedAttachmentIndex)
        assertEquals(PHOTO_B, state.viewedAttachment?.id)
    }

    @Test
    fun `GIVEN the bill is open WHEN tapping an attachment that is not there THEN the viewer stays closed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(photoA))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked("gone"))

            // Then
            assertNull(viewModel.uiState.value.viewedAttachmentId)
        }

    @Test
    fun `GIVEN the viewer on the receipt WHEN swiping to Foto 1 THEN shows Foto 1`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = listOf(receipt, photoA, photoB))
        viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(RECEIPT))

        // When
        viewModel.onEvent(BillDetailUiEvent.OnViewerPageChanged(PHOTO_A))

        // Then
        val state = viewModel.uiState.value
        assertEquals(PHOTO_A, state.viewedAttachmentId)
        assertEquals(1, state.viewedAttachmentIndex)
    }

    @Test
    fun `GIVEN the viewer on Foto 1 WHEN swiping to an attachment that is not there THEN stays on Foto 1`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(photoA, photoB))
            viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_A))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnViewerPageChanged("gone"))

            // Then
            assertEquals(PHOTO_A, viewModel.uiState.value.viewedAttachmentId)
        }

    @Test
    fun `GIVEN the viewer open WHEN dismissing it THEN it closes`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = listOf(photoA))
        viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_A))

        // When
        viewModel.onEvent(BillDetailUiEvent.OnViewerDismissed)

        // Then
        val state = viewModel.uiState.value
        assertNull(state.viewedAttachmentId)
        assertNull(state.viewedAttachment)
    }

    @Test
    fun `GIVEN the viewer on Foto 2 WHEN another device removes it THEN the viewer has nothing to show`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(photoA, photoB))
            viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_B))

            // When
            attachments.attachments.value = listOf(photoA)

            // Then
            val state = viewModel.uiState.value
            assertNull(state.viewedAttachmentIndex)
            assertNull(state.viewedAttachment)
        }

    @Test
    fun `GIVEN the viewer on Foto 2 WHEN another device removes Foto 1 THEN still shows Foto 2 one page earlier`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(photoA, photoB))
            viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_B))

            // When
            attachments.attachments.value = listOf(photoB)

            // Then
            val state = viewModel.uiState.value
            assertEquals(0, state.viewedAttachmentIndex)
            assertEquals(PHOTO_B, state.viewedAttachment?.id)
        }

    @Test
    fun `GIVEN a photo WHEN removing it THEN it leaves the bill with no question`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = listOf(receipt, photoA, photoB))

        // When
        viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked(PHOTO_A))

        // Then
        assertEquals(listOf(PHOTO_A to nowMillis), attachments.removals)
        assertEquals(
            listOf(RECEIPT, PHOTO_B),
            viewModel.uiState.value.attachments
                .loadedItems()
                .map { it.id },
        )
        assertEquals(
            listOf(null, 1),
            viewModel.uiState.value.attachments
                .loadedItems()
                .map { it.photoNumber },
        )
        assertTrue(actions.isEmpty())
    }

    @Test
    fun `GIVEN no internet WHEN removing a photo THEN still removes it`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedAttachments = listOf(photoA),
            online = false,
        )

        // When
        viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked(PHOTO_A))

        // Then
        assertEquals(listOf(PHOTO_A), attachments.removedIds)
        assertTrue(
            viewModel.uiState.value.attachments
                .loadedItems()
                .isEmpty(),
        )
    }

    @Test
    fun `GIVEN the viewer on Foto 1 of two WHEN removing it THEN the viewer goes on to Foto 2`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(receipt, photoA, photoB))
            viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_A))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked(PHOTO_A))

            // Then
            val state = viewModel.uiState.value
            assertEquals(PHOTO_B, state.viewedAttachmentId)
            assertEquals(1, state.viewedAttachmentIndex)
        }

    @Test
    fun `GIVEN the viewer on the last photo WHEN removing it THEN the viewer goes back to the one before`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(photoA, photoB))
            viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_B))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked(PHOTO_B))

            // Then
            val state = viewModel.uiState.value
            assertEquals(PHOTO_A, state.viewedAttachmentId)
            assertEquals(0, state.viewedAttachmentIndex)
        }

    @Test
    fun `GIVEN the viewer on the only photo after the receipt WHEN removing it THEN the viewer goes to the receipt`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(receipt, photoA))
            viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_A))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked(PHOTO_A))

            // Then
            assertEquals(RECEIPT, viewModel.uiState.value.viewedAttachmentId)
        }

    @Test
    fun `GIVEN the viewer on the only attachment WHEN removing it THEN the viewer closes`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = listOf(photoA))
        viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_A))

        // When
        viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked(PHOTO_A))

        // Then
        val state = viewModel.uiState.value
        assertNull(state.viewedAttachmentId)
        assertNull(state.viewedAttachment)
    }

    @Test
    fun `GIVEN the viewer on Foto 2 WHEN removing Foto 1 THEN the viewer stays on Foto 2`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = listOf(photoA, photoB))
        viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_B))

        // When
        viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked(PHOTO_A))

        // Then
        assertEquals(PHOTO_B, viewModel.uiState.value.viewedAttachmentId)
        assertEquals(listOf(PHOTO_A), attachments.removedIds)
    }

    @Test
    fun `GIVEN the receipt WHEN removing it THEN it stays`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = listOf(receipt, photoA))
        viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(RECEIPT))

        // When
        viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked(RECEIPT))

        // Then
        assertTrue(attachments.removedIds.isEmpty())
        assertEquals(RECEIPT, viewModel.uiState.value.viewedAttachmentId)
        assertEquals(
            listOf(RECEIPT, PHOTO_A),
            viewModel.uiState.value.attachments
                .loadedItems()
                .map { it.id },
        )
    }

    @Test
    fun `GIVEN the bill is open WHEN removing an attachment that is not there THEN nothing is removed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(photoA))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked("gone"))

            // Then
            assertTrue(attachments.removedIds.isEmpty())
            assertTrue(actions.isEmpty())
        }

    @Test
    fun `GIVEN the bill is being deleted WHEN removing a photo THEN nothing is removed`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedAttachments = listOf(photoA),
            deleteGate = CompletableDeferred(),
        )
        viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_A))
        viewModel.onEvent(BillDetailUiEvent.OnDeleteClicked)
        viewModel.onEvent(BillDetailUiEvent.OnDeleteConfirmed)

        // When
        viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked(PHOTO_A))

        // Then
        assertTrue(attachments.removedIds.isEmpty())
        assertEquals(PHOTO_A, viewModel.uiState.value.viewedAttachmentId)
    }

    @Test
    fun `GIVEN the device cannot remove the photo WHEN removing it THEN keeps it and says it failed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(
                storedAttachments = listOf(photoA),
                removeError = IllegalStateException("disk full"),
            )

            // When
            viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked(PHOTO_A))

            // Then
            assertEquals(listOf<BillDetailUiAction>(BillDetailUiAction.ShowRemovePhotoError), actions)
            assertEquals(
                listOf(PHOTO_A),
                viewModel.uiState.value.attachments
                    .loadedItems()
                    .map { it.id },
            )
        }

    @Test
    fun `GIVEN the bill is open WHEN picking a photo THEN sends the photo picked from Conta`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

            // Then
            assertEquals(listOf("photo_picked" to mapOf<String, Any>("source" to "bill_detail")), trackedEvents)
        }

    @Test
    fun `GIVEN no internet WHEN picking a photo THEN still sends the photo picked`() = runTest(testDispatcher) {
        // Given
        prepareScenario(online = false)

        // When
        viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

        // Then
        assertEquals(listOf("photo_picked" to mapOf<String, Any>("source" to "bill_detail")), trackedEvents)
    }

    @Test
    fun `GIVEN five photos WHEN picking another THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = fivePhotos)

        // When
        viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN a photo being made ready WHEN picking another THEN sends nothing more`() = runTest(testDispatcher) {
        // Given
        prepareScenario(addGate = CompletableDeferred())
        viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
        trackedEvents.clear()

        // When
        viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(2)))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN Room not read yet WHEN picking a photo THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(isRoomRead = false)

        // When
        viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the bill is being deleted WHEN picking a photo THEN sends nothing more`() = runTest(testDispatcher) {
        // Given
        prepareScenario(deleteGate = CompletableDeferred())
        viewModel.onEvent(BillDetailUiEvent.OnDeleteClicked)
        viewModel.onEvent(BillDetailUiEvent.OnDeleteConfirmed)
        trackedEvents.clear()

        // When
        viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN Adjust photo is open WHEN tapping Rotate THEN sends the photo turned from Conta`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            trackedEvents.clear()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnTurnClicked))

            // Then
            assertEquals(listOf("photo_crop_turned" to mapOf<String, Any>("source" to "bill_detail")), trackedEvents)
        }

    @Test
    fun `GIVEN Adjust photo is open WHEN mirroring it sideways THEN sends the photo mirrored horizontally`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            trackedEvents.clear()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnMirrorHorizontallyClicked))

            // Then
            assertEquals(
                listOf("photo_crop_mirrored" to mapOf<String, Any>("source" to "bill_detail", "axis" to "horizontal")),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN Adjust photo is open WHEN mirroring it upside down THEN sends the photo mirrored vertically`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            trackedEvents.clear()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnMirrorVerticallyClicked))

            // Then
            assertEquals(
                listOf("photo_crop_mirrored" to mapOf<String, Any>("source" to "bill_detail", "axis" to "vertical")),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN Adjust photo is open WHEN tapping Done THEN sends the photo confirmed from Conta`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            trackedEvents.clear()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            assertEquals(listOf("photo_crop_confirmed" to mapOf<String, Any>("source" to "bill_detail")), trackedEvents)
        }

    @Test
    fun `GIVEN Adjust photo is open WHEN tapping Cancel THEN sends the photo dismissed from Conta`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            trackedEvents.clear()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnDismissed))

            // Then
            assertEquals(listOf("photo_crop_dismissed" to mapOf<String, Any>("source" to "bill_detail")), trackedEvents)
        }

    @Test
    fun `GIVEN Adjust photo is open WHEN dragging pinching and sliding the zoom THEN sends nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            trackedEvents.clear()

            // When
            viewModel.onEvent(
                BillDetailUiEvent.OnPhotoCrop(
                    PhotoCropEvent.OnDragged(
                        dx = 0.1f,
                        dy = 0f,
                    ),
                ),
            )
            viewModel.onEvent(
                BillDetailUiEvent.OnPhotoCrop(
                    PhotoCropEvent.OnPinched(
                        zoomChange = 1.5f,
                        focusX = 0f,
                        focusY = 0f,
                    ),
                ),
            )
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnZoomChanged(2f)))

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN Adjust photo is not open WHEN a Rotate arrives THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnTurnClicked))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN Adjust photo was cancelled WHEN a late Done arrives THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
        viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnDismissed))
        trackedEvents.clear()

        // When
        viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN Adjust photo is open WHEN picking another photo THEN sends nothing more`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
        trackedEvents.clear()

        // When
        viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(2)))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the platform could not read the file WHEN it says so THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario()

        // When
        viewModel.onEvent(BillDetailUiEvent.OnPhotoUnreadable)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the receipt and two photos WHEN tapping Foto 2 THEN sends the attachment clicked from Conta`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(receipt, photoA, photoB))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_B))

            // Then
            assertEquals(
                listOf("bill_attachment_clicked" to mapOf<String, Any>("source" to "bill_detail")),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN the bill is open WHEN tapping an attachment that is not there THEN sends nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(photoA))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked("gone"))

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN Room not read yet WHEN tapping an attachment THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedAttachments = listOf(photoA),
            isRoomRead = false,
        )

        // When
        viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_A))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the viewer on the receipt WHEN swiping to Foto 1 THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = listOf(receipt, photoA))
        viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(RECEIPT))
        trackedEvents.clear()

        // When
        viewModel.onEvent(BillDetailUiEvent.OnViewerPageChanged(PHOTO_A))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the viewer open WHEN dismissing it THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = listOf(photoA))
        viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_A))
        trackedEvents.clear()

        // When
        viewModel.onEvent(BillDetailUiEvent.OnViewerDismissed)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the viewer on Foto 2 WHEN tapping Download THEN sends the download clicked from Conta`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(receipt, photoA, photoB))
            viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_B))
            trackedEvents.clear()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnDownloadClicked)

            // Then
            assertEquals(
                listOf("bill_attachment_download_clicked" to mapOf<String, Any>("source" to "bill_detail")),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN the viewer swiped to Foto 1 WHEN tapping Download THEN sends the download clicked`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(receipt, photoA))
            viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(RECEIPT))
            viewModel.onEvent(BillDetailUiEvent.OnViewerPageChanged(PHOTO_A))
            trackedEvents.clear()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnDownloadClicked)

            // Then
            assertEquals(
                listOf("bill_attachment_download_clicked" to mapOf<String, Any>("source" to "bill_detail")),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN the viewer on Foto 2 WHEN tapping Download THEN nothing changes and no action is sent`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(receipt, photoA, photoB))
            viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_B))
            actions.clear()
            val before = viewModel.uiState.value

            // When
            viewModel.onEvent(BillDetailUiEvent.OnDownloadClicked)

            // Then
            assertEquals(before, viewModel.uiState.value)
            assertEquals(PHOTO_B, viewModel.uiState.value.viewedAttachmentId)
            assertTrue(actions.isEmpty())
            assertEquals(listOf(Route.Groups, groupRoute, route), navigator.backStack.value)
        }

    @Test
    fun `GIVEN the bill open and the viewer never opened WHEN tapping Download THEN sends nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(receipt, photoA))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnDownloadClicked)

            // Then
            assertTrue(trackedEvents.isEmpty())
            assertTrue(actions.isEmpty())
        }

    @Test
    fun `GIVEN the viewer dismissed WHEN a late Download tap arrives THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = listOf(photoA))
        viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_A))
        viewModel.onEvent(BillDetailUiEvent.OnViewerDismissed)
        trackedEvents.clear()

        // When
        viewModel.onEvent(BillDetailUiEvent.OnDownloadClicked)

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the viewer closed by removing its photo WHEN a late Download tap arrives THEN sends nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(photoA))
            viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_A))
            viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked(PHOTO_A))
            trackedEvents.clear()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnDownloadClicked)

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN the viewer on Foto 2 removed by another device WHEN tapping Download THEN sends nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(photoA, photoB))
            viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked(PHOTO_B))
            attachments.attachments.value = listOf(photoA)
            trackedEvents.clear()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnDownloadClicked)

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN a tap on an attachment that is not there WHEN tapping Download THEN sends nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(photoA))
            viewModel.onEvent(BillDetailUiEvent.OnAttachmentClicked("gone"))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnDownloadClicked)

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN a photo WHEN removing it THEN sends the attachment removed`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = listOf(receipt, photoA))

        // When
        viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked(PHOTO_A))

        // Then
        assertEquals(listOf("bill_attachment_removed" to emptyMap<String, Any>()), trackedEvents)
    }

    @Test
    fun `GIVEN the receipt WHEN removing it THEN sends nothing`() = runTest(testDispatcher) {
        // Given
        prepareScenario(storedAttachments = listOf(receipt, photoA))

        // When
        viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked(RECEIPT))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the bill is open WHEN removing an attachment that is not there THEN sends nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(storedAttachments = listOf(photoA))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked("gone"))

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    @Test
    fun `GIVEN the bill is being deleted WHEN removing a photo THEN sends nothing more`() = runTest(testDispatcher) {
        // Given
        prepareScenario(
            storedAttachments = listOf(photoA),
            deleteGate = CompletableDeferred(),
        )
        viewModel.onEvent(BillDetailUiEvent.OnDeleteClicked)
        viewModel.onEvent(BillDetailUiEvent.OnDeleteConfirmed)
        trackedEvents.clear()

        // When
        viewModel.onEvent(BillDetailUiEvent.OnRemoveAttachmentClicked(PHOTO_A))

        // Then
        assertTrue(trackedEvents.isEmpty())
    }

    @Test
    fun `GIVEN the bill opens WHEN reading Adjust photo THEN shows the whole photo when opened`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            val state = viewModel.uiState.value

            // Then
            assertTrue(state.keepsWholePhoto)
        }

    @Test
    fun `GIVEN the bill is open WHEN picking a photo THEN Adjust photo opens showing the whole photo`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

            // Then
            val state = viewModel.uiState.value
            assertNotNull(state.photoCrop)
            assertTrue(state.keepsWholePhoto)
        }

    @Test
    fun `GIVEN Adjust photo is open WHEN turning off the whole photo THEN it is off and the editor stays open`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            val editor = viewModel.uiState.value.photoCrop

            // When
            viewModel.onEvent(BillDetailUiEvent.OnKeepWholePhotoChanged(isOn = false))

            // Then
            val state = viewModel.uiState.value
            assertFalse(state.keepsWholePhoto)
            assertEquals(editor, state.photoCrop)
            assertTrue(preparations.isEmpty())
            assertEquals(0, additions)
        }

    @Test
    fun `GIVEN the whole photo turned off in Adjust photo WHEN turning it on again THEN it is on`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            viewModel.onEvent(BillDetailUiEvent.OnKeepWholePhotoChanged(isOn = false))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnKeepWholePhotoChanged(isOn = true))

            // Then
            assertTrue(viewModel.uiState.value.keepsWholePhoto)
        }

    @Test
    fun `GIVEN the whole photo turned off for a photo cancelled WHEN picking another THEN it is on again`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            viewModel.onEvent(BillDetailUiEvent.OnKeepWholePhotoChanged(isOn = false))
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnDismissed))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(2)))

            // Then
            val state = viewModel.uiState.value
            assertNotNull(state.photoCrop)
            assertTrue(state.keepsWholePhoto)
        }

    @Test
    fun `GIVEN the whole photo turned off for a photo added WHEN picking another THEN it is on again`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            viewModel.onEvent(BillDetailUiEvent.OnKeepWholePhotoChanged(isOn = false))
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(2)))

            // Then
            val state = viewModel.uiState.value
            assertNotNull(state.photoCrop)
            assertTrue(state.keepsWholePhoto)
        }

    @Test
    fun `GIVEN Adjust photo is not open WHEN the whole photo is turned off THEN it stays on`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnKeepWholePhotoChanged(isOn = false))

            // Then
            val state = viewModel.uiState.value
            assertTrue(state.keepsWholePhoto)
            assertNull(state.photoCrop)
        }

    @Test
    fun `GIVEN the picked photo is being read WHEN the whole photo is turned off THEN it stays on`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario(loadGate = CompletableDeferred())
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnKeepWholePhotoChanged(isOn = false))

            // Then
            assertTrue(viewModel.uiState.value.keepsWholePhoto)
        }

    @Test
    fun `GIVEN Adjust photo as it opened WHEN tapping Done THEN makes the whole photo`() = runTest(testDispatcher) {
        // Given
        prepareScenario()
        viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

        // When
        viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

        // Then
        assertEquals(listOf(true), keepsWholePhotoPrepared)
    }

    @Test
    fun `GIVEN the whole photo turned off WHEN tapping Done THEN makes only the square framed`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            viewModel.onEvent(BillDetailUiEvent.OnKeepWholePhotoChanged(isOn = false))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            assertEquals(listOf(false), keepsWholePhotoPrepared)
        }

    @Test
    fun `GIVEN the whole photo turned off and on again WHEN tapping Done THEN makes the whole photo`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            viewModel.onEvent(BillDetailUiEvent.OnKeepWholePhotoChanged(isOn = false))
            viewModel.onEvent(BillDetailUiEvent.OnKeepWholePhotoChanged(isOn = true))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            assertEquals(listOf(true), keepsWholePhotoPrepared)
        }

    @Test
    fun `GIVEN the whole photo on WHEN tapping Done THEN the photo added keeps the square its tile shows`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            val added = attachments.attachments.value
                .single()
            assertEquals(preparedFrame, added.frame)
            val tile = viewModel.uiState.value.attachments
                .loadedItems()
                .single()
            assertEquals(preparedFrame.toPlacement(1200, 1200), tile.thumbnailPlacement)
        }

    @Test
    fun `GIVEN the whole photo turned off WHEN tapping Done THEN the photo added has no frame and fills its tile`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            viewModel.onEvent(BillDetailUiEvent.OnKeepWholePhotoChanged(isOn = false))

            // When
            viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))

            // Then
            val added = attachments.attachments.value
                .single()
            assertNull(added.frame)
            val tile = viewModel.uiState.value.attachments
                .loadedItems()
                .single()
            assertNull(tile.thumbnailPlacement)
        }

    @Test
    fun `GIVEN Adjust photo is open WHEN turning off the whole photo THEN sends the switch turned off`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            trackedEvents.clear()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnKeepWholePhotoChanged(isOn = false))

            // Then
            assertEquals(
                listOf("bill_photo_keep_whole_toggled" to mapOf<String, Any>("is_on" to false)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN the whole photo turned off WHEN turning it on again THEN sends the switch turned on`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()
            viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(byteArrayOf(1)))
            viewModel.onEvent(BillDetailUiEvent.OnKeepWholePhotoChanged(isOn = false))
            trackedEvents.clear()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnKeepWholePhotoChanged(isOn = true))

            // Then
            assertEquals(
                listOf("bill_photo_keep_whole_toggled" to mapOf<String, Any>("is_on" to true)),
                trackedEvents,
            )
        }

    @Test
    fun `GIVEN Adjust photo is not open WHEN the whole photo is turned off THEN sends nothing`() =
        runTest(testDispatcher) {
            // Given
            prepareScenario()

            // When
            viewModel.onEvent(BillDetailUiEvent.OnKeepWholePhotoChanged(isOn = false))

            // Then
            assertTrue(trackedEvents.isEmpty())
        }

    private val route = Route.BillDetail(
        groupId = GROUP_ID,
        expenseId = EXPENSE_ID,
        focusCommentId = null,
    )
    private val groupRoute = Route.GroupDetail(
        groupId = GROUP_ID,
        joinedAs = null,
        tab = GroupTab.EXPENSES,
        isOverBill = false,
    )

    private var nowMillis = Instant.parse("2026-10-30T15:00:00Z").toEpochMilliseconds()
    private val earlierToday = Instant.parse("2026-10-30T12:00:00Z").toEpochMilliseconds()

    // Why: how many framed photos the attach use case was asked to keep, whatever came of it.
    private var additions = 0

    // Why: how many picked photos were read for "Ajustar foto", whatever came of it.
    private var loads = 0

    // Why: the photo and the framing "Pronto" handed to be made a square, and the squares made.
    private val preparations = mutableListOf<Pair<CropPhoto, PhotoCrop>>()
    private val preparedImages = mutableListOf<BillImage>()
    private val keepsWholePhotoPrepared = mutableListOf<Boolean>()
    private val preparedFrame = PhotoFrame(
        left = 0f,
        top = 0.25f,
        width = 1f,
        height = 0.5f,
    )
    private val attachedImages = mutableListOf<BillImage>()

    private val ana = member(ANA, "Ana")
    private val pierre = member(
        id = PIERRE,
        name = "Pierre",
        isMe = true,
    )
    private val bruno = member(BRUNO, "Bruno")

    private val trip = Group(
        id = GROUP_ID,
        name = "Viagem de Floripa",
        type = GroupType.TRIP,
        color = AvatarColor.LILAC,
        shape = GroupShape.SQUARE,
        photo = null,
        currency = GroupCurrency.BRL,
        members = listOf(ana, pierre, bruno),
        isPending = false,
        inviteCode = null,
        isCreatedByMe = true,
        defaultSplit = null,
        updatedAt = 0L,
        simplifiesDebts = false,
        isSimplifyDebtsPending = false,
        simplifyDebtsChangedBy = null,
        simplifyDebtsConflictBy = null,
        reminder = GroupReminder.Default,
        reminderDismissedAt = 0L,
        reminderCountsFrom = 0L,
    )

    private fun member(
        id: String,
        name: String,
        isMe: Boolean = false,
    ): GroupMember = GroupMember(
        id = id,
        name = name,
        avatarColor = AvatarColor.PEACH,
        isMe = isMe,
        hasJoined = true,
        userId = null,
        inviteCode = null,
        photoUrl = null,
    )

    // Why: Ana paid R$ 300 split equally among the three.
    private val bill = Expense(
        id = EXPENSE_ID,
        groupId = GROUP_ID,
        description = "Mercado",
        currency = GroupCurrency.BRL,
        amountMinor = 30_000,
        splitMode = SplitMode.EQUAL,
        payers = listOf(
            ExpensePayer(
                memberId = ANA,
                amountMinor = 30_000,
            ),
        ),
        shares = listOf(ANA, PIERRE, BRUNO).map {
            ExpenseShare(
                memberId = it,
                amountMinor = 10_000,
                weight = 1,
            )
        },
        items = null,
        categoryId = null,
        spentAt = earlierToday,
        isPending = false,
        updatedAt = earlierToday,
        updatedByMemberId = null,
    )

    private fun attachment(
        id: String = PHOTO_A,
        kind: BillAttachmentKind = BillAttachmentKind.PHOTO,
        expenseId: String = EXPENSE_ID,
        addedByMemberId: String? = ANA,
        addedAt: Long = earlierToday,
        isPending: Boolean = false,
        hasPendingImage: Boolean = false,
    ): BillAttachment = BillAttachment(
        id = id,
        expenseId = expenseId,
        groupId = GROUP_ID,
        kind = kind,
        width = 1600,
        height = 1200,
        addedByUserId = null,
        addedByMemberId = addedByMemberId,
        addedAt = addedAt,
        updatedAt = addedAt,
        isPending = isPending,
        hasPendingImage = hasPendingImage,
        frame = null,
    )

    private val receipt = attachment(
        id = RECEIPT,
        kind = BillAttachmentKind.RECEIPT,
    )
    private val photoA = attachment(id = PHOTO_A)
    private val photoB = attachment(id = PHOTO_B)
    private val fivePhotos = (1..5).map { attachment(id = "photo-$it") }

    // Why: a photo picked, then "Pronto" in "Ajustar foto" as it opened.
    private fun addPhoto(source: ByteArray) {
        viewModel.onEvent(BillDetailUiEvent.OnPhotoPicked(source))
        viewModel.onEvent(BillDetailUiEvent.OnPhotoCrop(PhotoCropEvent.OnConfirmClicked))
    }

    private fun TestScope.prepareScenario(
        storedAttachments: List<BillAttachment> = emptyList(),
        isRoomRead: Boolean = true,
        online: Boolean = true,
        imageUrls: Map<String, String> = emptyMap(),
        pendingImages: Map<String, ByteArray> = emptyMap(),
        urlsError: Throwable? = null,
        hasRoom: Boolean = true,
        loadError: Throwable? = null,
        loadGate: CompletableDeferred<Unit>? = null,
        prepareError: Throwable? = null,
        addError: Throwable? = null,
        addGate: CompletableDeferred<Unit>? = null,
        removeError: Throwable? = null,
        deleteGate: CompletableDeferred<Unit>? = null,
        urlsGate: CompletableDeferred<Unit>? = null,
    ) {
        isOnline.value = online
        groups = FakeGroupRepository(initialGroups = listOf(trip))
        expenses = FakeExpenseRepository(initialExpenses = listOf(bill)).also { it.deleteGate = deleteGate }
        navigator = BackStackNavigator(startRoute = Route.Groups).also {
            it.navigate(groupRoute)
            it.navigate(route)
        }
        attachments = FakeBillAttachmentRepository(initialAttachments = storedAttachments).also {
            it.imageUrls = imageUrls
            it.pendingImages += pendingImages
            it.urlsError = urlsError
            it.hasRoom = hasRoom
            it.addError = addError
            it.removeError = removeError
        }
        val deletedBills = InMemoryDeletedBillRepository()
        val comments = FakeBillCommentRepository()
        val activity = FakeActivityRepository()
        val groupNeverAnswers = MutableSharedFlow<Group?>()
        val expenseNeverAnswers = MutableSharedFlow<Expense?>()
        viewModel = BillDetailViewModel(
            trackEvent = { name, params -> trackedEvents += name to params },
            route = route,
            navigator = navigator,
            deleteExpense = DeleteExpenseUseCase(
                repository = expenses,
                deletedBills = deletedBills,
                currentTimeMillis = { nowMillis },
            ),
            noticeBillGone = NoticeBillGoneUseCase(deletedBills),
            currentTimeMillis = { nowMillis },
            currentTimeZone = { TimeZone.UTC },
            observeGroup = if (isRoomRead) ObserveGroupUseCase(groups) else ObserveGroup { groupNeverAnswers },
            observeExpense = if (isRoomRead) {
                ObserveExpenseUseCase(
                    expenses,
                )
            } else {
                ObserveExpense { expenseNeverAnswers }
            },
            observeExpenses = ObserveExpensesUseCase(expenses),
            observeSettlements = ObserveSettlementsUseCase(FakeSettlementRepository()),
            observeCategoryTree = ObserveCategoryTreeUseCase(FakeCategoryRepository()),
            observeBillPayingMethod = ObserveBillPayingMethodUseCase(payingMethods),
            addBillComment = AddBillCommentUseCase(comments, currentTimeMillis = { nowMillis }),
            editBillComment = EditBillCommentUseCase(comments, currentTimeMillis = { nowMillis }),
            deleteBillComment = DeleteBillCommentUseCase(comments),
            likeBillComment = LikeBillCommentUseCase(comments, currentTimeMillis = { nowMillis }),
            updateExpense = UpdateExpenseUseCase(expenses, currentTimeMillis = { nowMillis }),
            loadBillHistory = LoadBillHistoryUseCase(activity),
            observeFirstDownload = ObserveFirstDownload { flowOf(null) },
            observeBillComments = ObserveBillCommentsUseCase(comments),
            observeBillHistory = ObserveBillHistoryUseCase(activity),
            // Why: the real use cases decode and crop on the platform; these keep the picked bytes as the JPEG.
            loadCropPhoto = LoadCropPhoto { source ->
                loads++
                loadGate?.await()
                loadError?.let { return@LoadCropPhoto Result.failure(it) }
                Result.success(
                    CropPhoto(
                        jpeg = source,
                        width = 1600,
                        height = 1200,
                    ),
                )
            },
            prepareBillPhoto = PrepareBillPhoto { photo, crop, keepsWholePhoto ->
                preparations += photo to crop
                keepsWholePhotoPrepared += keepsWholePhoto
                prepareError?.let { return@PrepareBillPhoto Result.failure(it) }
                val image = BillImage(
                    jpeg = photo.jpeg,
                    width = 1200,
                    height = 1200,
                )
                preparedImages += image
                Result.success(PreparedBillPhoto(image, preparedFrame.takeIf { keepsWholePhoto }))
            },
            attachBillImage = AttachBillImage { expenseId, groupId, kind, image, memberId, frame ->
                additions++
                attachedImages += image
                addGate?.await()
                attachments
                    .addAttachment(
                        BillAttachment(
                            id = "added-$additions",
                            expenseId = expenseId,
                            groupId = groupId,
                            kind = kind,
                            width = image.width,
                            height = image.height,
                            addedByUserId = null,
                            addedByMemberId = memberId,
                            addedAt = nowMillis,
                            updatedAt = nowMillis,
                            isPending = true,
                            hasPendingImage = true,
                            frame = frame,
                        ),
                        jpeg = image.jpeg,
                    ).map { added -> if (added) BillAttachmentAddition.ADDED else BillAttachmentAddition.NO_ROOM }
            },
            removeBillAttachment = RemoveBillAttachmentUseCase(attachments, currentTimeMillis = { nowMillis }),
            // Why: a gate holds the signing, as a slow bucket would, so a case reads the tiles while it is on its way.
            loadBillAttachmentUrls = LoadBillAttachmentUrls { list ->
                urlsGate?.await()
                LoadBillAttachmentUrlsUseCase(attachments)(list)
            },
            loadBillAttachmentImage = LoadBillAttachmentImageUseCase(attachments),
            observeBillAttachments = ObserveBillAttachmentsUseCase(attachments),
            connectivityObserver = NetworkConnectivityObserver { isOnline },
            // Why: at once, then on each minute, as SystemMinuteTicks.
            minuteTicks = MinuteTicks { minutes.onStart { emit(Unit) } },
            observeSpokenLanguage = { flowOf("pt") },
        )
        backgroundScope.launch { viewModel.uiAction.collect(actions::add) }
    }

    private companion object {
        const val GROUP_ID = "group-1"
        const val EXPENSE_ID = "expense-1"
        const val ANA = "member-1"
        const val PIERRE = "member-2"
        const val BRUNO = "member-3"
        const val FORMER = "member-9"
        const val RECEIPT = "receipt"
        const val PHOTO_A = "photo-a"
        const val PHOTO_B = "photo-b"
        const val URL_A = "https://bucket/photo-a.jpg"
        const val URL_B = "https://bucket/photo-b.jpg"
    }
}
