package com.quare.blitzsplit.feature.splitbill

import com.quare.blitzsplit.core.expenses.customcolor.CustomColorState
import com.quare.blitzsplit.core.expenses.domain.model.CategoryColor
import com.quare.blitzsplit.core.expenses.domain.model.CategoryTree
import com.quare.blitzsplit.core.expenses.domain.model.PayingMethod
import com.quare.blitzsplit.core.expenses.domain.model.PayingMethodType
import com.quare.blitzsplit.core.expenses.domain.model.RelativeDay
import com.quare.blitzsplit.core.expenses.domain.model.SettledPairChange
import com.quare.blitzsplit.core.expenses.domain.model.SettledPairOutcome
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.core.expenses.domain.model.tint
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.ReceiptPhotoSource
import com.quare.blitzsplit.feature.splitbill.presentation.model.BillConflict
import com.quare.blitzsplit.feature.splitbill.presentation.model.BillGroup
import com.quare.blitzsplit.feature.splitbill.presentation.model.BillIncomes
import com.quare.blitzsplit.feature.splitbill.presentation.model.BillPerson
import com.quare.blitzsplit.feature.splitbill.presentation.model.BillReceipt
import com.quare.blitzsplit.feature.splitbill.presentation.model.GroupSelection
import com.quare.blitzsplit.feature.splitbill.presentation.model.PaidWith
import com.quare.blitzsplit.feature.splitbill.presentation.model.PayerAmountRow
import com.quare.blitzsplit.feature.splitbill.presentation.model.PayerAmounts
import com.quare.blitzsplit.feature.splitbill.presentation.model.ReceiptRequest
import com.quare.blitzsplit.feature.splitbill.presentation.model.ReceiptStatus
import com.quare.blitzsplit.feature.splitbill.presentation.model.SplitBillUiState
import com.quare.blitzsplit.feature.splitbill.presentation.model.SplitEditor
import com.quare.blitzsplit.feature.splitbill.presentation.model.SplitRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SplitBillUiStateTest {
    @Test
    fun `GIVEN a bill filled in WHEN reading Salvar THEN it is enabled`() {
        // Given
        val state = state()

        // When
        val canSave = state.canSave

        // Then
        assertTrue(canSave)
    }

    @Test
    fun `GIVEN a payer who is not in the group WHEN reading Salvar THEN it is disabled`() {
        // Given
        val state = state(payerId = "someone-else")

        // When
        val canSave = state.canSave

        // Then
        assertNull(state.payer)
        assertFalse(canSave)
    }

    @Test
    fun `GIVEN a save in flight WHEN reading Salvar THEN it is disabled`() {
        // Given
        val state = state(isSaving = true)

        // When
        val canSave = state.canSave

        // Then
        assertFalse(canSave)
    }

    @Test
    fun `GIVEN Room not read WHEN reading Salvar THEN it is disabled`() {
        // Given
        val state = state(isLoaded = false)

        // When
        val canSave = state.canSave

        // Then
        assertFalse(canSave)
    }

    @Test
    fun `GIVEN a split that does not add up WHEN reading Salvar and the help THEN it is disabled with no refund`() {
        // Given
        val state = state(splitMode = SplitMode.AMOUNT)

        // When
        val canSave = state.canSave

        // Then
        assertFalse(canSave)
        assertNull(state.refundMinor)
        assertNull(state.myShareMinor)
    }

    @Test
    fun `GIVEN this device user paid WHEN reading the help THEN shows their share and refund`() {
        // Given
        val state = state()

        // When
        val refund = state.refundMinor

        // Then
        assertEquals(5_000L, state.myShareMinor)
        assertEquals(5_000L, refund)
    }

    @Test
    fun `GIVEN nobody on the device in the group WHEN reading the help THEN shows no share`() {
        // Given
        val state = state(people = listOf(person(ANA, isMe = false), person(PIERRE, isMe = false)))

        // When
        val share = state.myShareMinor

        // Then
        assertNull(share)
        assertFalse(state.payerIsMe)
        assertNull(state.refundMinor)
    }

    @Test
    fun `GIVEN no internet WHEN reading the screen THEN shows the offline notice`() {
        // Given
        val state = state(isOnline = false)

        // When
        val showsOfflineNotice = state.showsOfflineNotice

        // Then
        assertTrue(showsOfflineNotice)
    }

    @Test
    fun `GIVEN a saved bill being edited WHEN reading Apagar conta and the hint THEN both show`() {
        // Given
        val state = state(isEditing = true)

        // When
        val canDelete = state.canDelete

        // Then
        assertTrue(canDelete)
        assertTrue(state.showsAnyoneCanEditHint)
    }

    @Test
    fun `GIVEN a new bill WHEN reading Apagar conta and the hint THEN neither shows`() {
        // Given
        val state = state(isEditing = false)

        // When
        val canDelete = state.canDelete

        // Then
        assertFalse(canDelete)
        assertFalse(state.showsAnyoneCanEditHint)
    }

    @Test
    fun `GIVEN someone else saved the bill meanwhile WHEN reading the hint THEN the warning takes its place`() {
        // Given
        val state = state(
            isEditing = true,
            conflict = BillConflict(
                changerName = "Ana",
                changerIsMe = false,
                changedAt = 1L,
            ),
        )

        // When
        val showsHint = state.showsAnyoneCanEditHint

        // Then
        assertFalse(showsHint)
        assertTrue(state.canDelete)
        assertTrue(state.canSave)
    }

    @Test
    fun `GIVEN the change unsettles a payment WHEN reading the hint THEN the warning takes its place`() {
        // Given
        val state = state(
            isEditing = true,
            settledPair = SettledPairChange(
                payerName = "Elisa",
                payerIsMe = false,
                receiverName = "Bruno",
                receiverIsMe = false,
                outcome = SettledPairOutcome.OWES_AGAIN,
                debtorIsPayer = true,
                amountMinor = 2_000L,
                currency = GroupCurrency.BRL,
            ),
        )

        // When
        val showsHint = state.showsAnyoneCanEditHint

        // Then
        assertFalse(showsHint)
        assertTrue(state.canSave)
    }

    @Test
    fun `GIVEN the edit being saved WHEN reading Apagar conta THEN it is disabled`() {
        // Given
        val state = state(
            isEditing = true,
            isSaving = true,
        )

        // When
        val canDelete = state.canDelete

        // Then
        assertFalse(canDelete)
    }

    @Test
    fun `GIVEN the bill being deleted WHEN reading Salvar and Apagar conta THEN both are disabled`() {
        // Given
        val state = state(
            isEditing = true,
            isDeleting = true,
        )

        // When
        val canDelete = state.canDelete

        // Then
        assertFalse(canDelete)
        assertFalse(state.canSave)
    }

    @Test
    fun `GIVEN Room not read while editing WHEN reading Apagar conta THEN it is disabled`() {
        // Given
        val state = state(
            isEditing = true,
            isLoaded = false,
        )

        // When
        val canDelete = state.canDelete

        // Then
        assertFalse(canDelete)
    }

    @Test
    fun `GIVEN a by-amount bill being edited WHEN reading the amount help THEN says a new total rescales it`() {
        // Given
        val state = state(
            isEditing = true,
            splitMode = SplitMode.AMOUNT,
        )

        // When
        val showsHint = state.showsProportionalAmountHint

        // Then
        assertTrue(showsHint)
    }

    @Test
    fun `GIVEN a by-amount bill with no valid total WHEN reading the amount help THEN only the error shows`() {
        // Given
        val state = state(
            isEditing = true,
            splitMode = SplitMode.AMOUNT,
            amountText = "",
        )

        // When
        val showsHint = state.showsProportionalAmountHint

        // Then
        assertFalse(showsHint)
    }

    @Test
    fun `GIVEN a new by-amount bill WHEN reading the amount help THEN says nothing of rescaling`() {
        // Given
        val state = state(splitMode = SplitMode.AMOUNT)

        // When
        val showsHint = state.showsProportionalAmountHint

        // Then
        assertFalse(showsHint)
    }

    @Test
    fun `GIVEN an edited bill whose payer left the group WHEN reading Salvar THEN a former member paid and it saves`() {
        // Given
        val state = state(
            isEditing = true,
            payerId = FORMER,
        )

        // When
        val canSave = state.canSave

        // Then
        assertTrue(state.isPayerFormerMember)
        assertTrue(canSave)
    }

    @Test
    fun `GIVEN a new bill whose payer is no member WHEN reading Salvar THEN it is disabled`() {
        // Given
        val state = state(payerId = FORMER)

        // When
        val canSave = state.canSave

        // Then
        assertFalse(state.isPayerFormerMember)
        assertFalse(canSave)
    }

    @Test
    fun `GIVEN several payers one of them blank WHEN reading who paid THEN lists those with an amount`() {
        // Given
        val state = state(
            payerId = "",
            severalPayers = several(typed = arrayOf(ANA to "20,00", PIERRE to "80,00", BRUNO to "")),
        )

        // When
        val payerIds = state.payerIds

        // Then
        assertEquals(listOf(ANA, PIERRE), payerIds)
    }

    @Test
    fun `GIVEN one payer WHEN reading who paid THEN lists only them`() {
        // Given
        val state = state(payerId = ANA)

        // When
        val payerIds = state.payerIds

        // Then
        assertEquals(listOf(ANA), payerIds)
    }

    @Test
    fun `GIVEN nobody paying yet WHEN reading who paid THEN lists nobody`() {
        // Given
        val state = state(payerId = "")

        // When
        val payerIds = state.payerIds

        // Then
        assertTrue(payerIds.isEmpty())
        assertFalse(state.isPayerValid)
    }

    @Test
    fun `GIVEN several payers with this device user WHEN reading what they paid THEN it is their amount`() {
        // Given
        val state = state(
            payerId = "",
            severalPayers = several(ANA to "20,00", PIERRE to "80,00"),
        )

        // When
        val paid = state.myPaidMinor

        // Then
        assertEquals(8_000L, paid)
    }

    @Test
    fun `GIVEN several payers without this device user WHEN reading what they paid THEN it is nothing`() {
        // Given
        val state = state(
            payerId = "",
            severalPayers = several(ANA to "60,00", BRUNO to "40,00"),
        )

        // When
        val paid = state.myPaidMinor

        // Then
        assertEquals(0L, paid)
        assertNull(state.refundMinor)
    }

    @Test
    fun `GIVEN this device user paid alone WHEN reading what they paid THEN it is the whole total`() {
        // Given
        val state = state(payerId = PIERRE)

        // When
        val paid = state.myPaidMinor

        // Then
        assertEquals(10_000L, paid)
    }

    @Test
    fun `GIVEN someone else paid alone WHEN reading what this device user paid THEN it is nothing`() {
        // Given
        val state = state(payerId = ANA)

        // When
        val paid = state.myPaidMinor

        // Then
        assertEquals(0L, paid)
        assertNull(state.refundMinor)
    }

    @Test
    fun `GIVEN several payers adding up WHEN reading the help THEN refunds what this user paid over their part`() {
        // Given
        val state = state(
            payerId = "",
            severalPayers = several(ANA to "20,00", PIERRE to "80,00"),
        )

        // When
        val refund = state.refundMinor

        // Then
        assertEquals(5_000L, state.myShareMinor)
        assertEquals(3_000L, refund)
    }

    @Test
    fun `GIVEN this user paid less than their part WHEN reading the help THEN shows no refund`() {
        // Given
        val state = state(
            payerId = "",
            severalPayers = several(ANA to "60,00", PIERRE to "40,00"),
        )

        // When
        val refund = state.refundMinor

        // Then
        assertNull(refund)
    }

    @Test
    fun `GIVEN this user paid exactly their part WHEN reading the help THEN shows no refund`() {
        // Given
        val state = state(
            payerId = "",
            severalPayers = several(ANA to "50,00", PIERRE to "50,00"),
        )

        // When
        val refund = state.refundMinor

        // Then
        assertNull(refund)
    }

    @Test
    fun `GIVEN several payers not adding up WHEN reading the help and Salvar THEN no refund and it is disabled`() {
        // Given
        val state = state(
            payerId = "",
            severalPayers = several(ANA to "20,00", PIERRE to "90,00"),
        )

        // When
        val canSave = state.canSave

        // Then
        assertFalse(canSave)
        assertFalse(state.isPayerValid)
        assertNull(state.refundMinor)
        assertEquals(9_000L, state.myPaidMinor)
    }

    @Test
    fun `GIVEN several payers adding up WHEN reading Salvar THEN it is enabled with no single payer`() {
        // Given
        val state = state(
            payerId = "",
            severalPayers = several(ANA to "20,00", PIERRE to "80,00"),
        )

        // When
        val canSave = state.canSave

        // Then
        assertTrue(canSave)
        assertTrue(state.isPayerValid)
        assertNull(state.payer)
        assertFalse(state.isPayerFormerMember)
    }

    @Test
    fun `GIVEN several payers adding up and an amount over the limit WHEN reading the help THEN shows no refund`() {
        // Given
        val state = state(
            payerId = "",
            severalPayers = several(ANA to "20,00", PIERRE to "80,00"),
            amountText = "100000000,01",
        )

        // When
        val refund = state.refundMinor

        // Then
        assertNull(refund)
        assertFalse(state.canSave)
    }

    @Test
    fun `GIVEN a bitcoin bill in sats WHEN reading the amount THEN it is whole sats`() {
        // Given
        val state = state(
            amountText = "12.345",
            currency = GroupCurrency.BTC,
            showsSats = true,
        )

        // When
        val amountMinor = state.amountMinor

        // Then
        assertEquals(12_345L, amountMinor)
    }

    @Test
    fun `GIVEN a bitcoin bill not in sats WHEN reading the amount THEN it has 8 decimals`() {
        // Given
        val state = state(
            amountText = "0,00012345",
            currency = GroupCurrency.BTC,
            showsSats = false,
        )

        // When
        val amountMinor = state.amountMinor

        // Then
        assertEquals(12_345L, amountMinor)
    }

    @Test
    fun `GIVEN an ether bill and sats on WHEN reading the amount THEN sats change nothing`() {
        // Given
        val state = state(
            amountText = "0,00012345",
            currency = GroupCurrency.ETH,
            showsSats = true,
        )

        // When
        val amountMinor = state.amountMinor

        // Then
        assertEquals(12_345L, amountMinor)
    }

    @Test
    fun `GIVEN a bitcoin bill of 21 million bitcoin WHEN reading Salvar THEN it is enabled`() {
        // Given
        val state = state(
            amountText = "21.000.000,00000000",
            currency = GroupCurrency.BTC,
        )

        // When
        val canSave = state.canSave

        // Then
        assertTrue(state.isAmountValid)
        assertTrue(canSave)
    }

    @Test
    fun `GIVEN a bitcoin bill 1 sat over 21 million bitcoin WHEN reading Salvar THEN it is disabled`() {
        // Given
        val state = state(
            amountText = "21.000.000,00000001",
            currency = GroupCurrency.BTC,
        )

        // When
        val canSave = state.canSave

        // Then
        assertFalse(state.isAmountValid)
        assertFalse(canSave)
    }

    @Test
    fun `GIVEN a bitcoin bill in sats 1 sat over 21 million bitcoin WHEN reading Salvar THEN it is disabled`() {
        // Given
        val state = state(
            amountText = "2.100.000.000.000.001",
            currency = GroupCurrency.BTC,
            showsSats = true,
        )

        // When
        val canSave = state.canSave

        // Then
        assertEquals(2_100_000_000_000_001L, state.amountMinor)
        assertFalse(state.isAmountValid)
        assertFalse(canSave)
    }

    @Test
    fun `GIVEN an ether bill of 90 million ether WHEN reading Salvar THEN it is enabled`() {
        // Given
        val state = state(
            amountText = "90.000.000,00000000",
            currency = GroupCurrency.ETH,
        )

        // When
        val canSave = state.canSave

        // Then
        assertTrue(state.isAmountValid)
        assertTrue(canSave)
    }

    @Test
    fun `GIVEN an ether bill just over 90 million ether WHEN reading Salvar THEN it is disabled`() {
        // Given
        val state = state(
            amountText = "90.000.000,00000001",
            currency = GroupCurrency.ETH,
        )

        // When
        val canSave = state.canSave

        // Then
        assertFalse(state.isAmountValid)
        assertFalse(canSave)
    }

    @Test
    fun `GIVEN a bill of 100 million reais WHEN reading Salvar THEN it is enabled`() {
        // Given
        val state = state(amountText = "100.000.000,00")

        // When
        val canSave = state.canSave

        // Then
        assertTrue(state.isAmountValid)
        assertTrue(canSave)
    }

    @Test
    fun `GIVEN a new bill in reais online WHEN reading Ler cupom fiscal THEN it shows enabled`() {
        // Given
        val state = state()

        // When
        val showsScanReceipt = state.showsScanReceipt

        // Then
        assertTrue(showsScanReceipt)
        assertTrue(state.canScanReceipt)
    }

    @Test
    fun `GIVEN a new bill in bitcoin online WHEN reading Ler cupom fiscal THEN it is not offered`() {
        // Given
        val state = state(currency = GroupCurrency.BTC)

        // When
        val showsScanReceipt = state.showsScanReceipt

        // Then
        assertFalse(showsScanReceipt)
        assertFalse(state.canScanReceipt)
    }

    @Test
    fun `GIVEN a new bill in ether online WHEN reading Ler cupom fiscal THEN it is not offered`() {
        // Given
        val state = state(currency = GroupCurrency.ETH)

        // When
        val showsScanReceipt = state.showsScanReceipt

        // Then
        assertFalse(showsScanReceipt)
        assertFalse(state.canScanReceipt)
    }

    @Test
    fun `GIVEN the source asked for in reais WHEN reading the choice THEN it opens`() {
        // Given
        val state = state(
            isReceiptSourceRequested = true,
            groups = listOf(billGroup),
        )

        // When
        val showsChoice = state.showsReceiptSourceChoice

        // Then
        assertTrue(showsChoice)
    }

    @Test
    fun `GIVEN the source asked for in bitcoin WHEN reading the choice THEN it does not open`() {
        // Given
        val state = state(
            isReceiptSourceRequested = true,
            groups = listOf(billGroup),
            currency = GroupCurrency.BTC,
        )

        // When
        val showsChoice = state.showsReceiptSourceChoice

        // Then
        assertFalse(showsChoice)
    }

    @Test
    fun `GIVEN the source asked for in ether WHEN reading the choice THEN it does not open`() {
        // Given
        val state = state(
            isReceiptSourceRequested = true,
            groups = listOf(billGroup),
            currency = GroupCurrency.ETH,
        )

        // When
        val showsChoice = state.showsReceiptSourceChoice

        // Then
        assertFalse(showsChoice)
    }

    @Test
    fun `GIVEN the camera picked in reais WHEN reading the source shown THEN the camera opens`() {
        // Given
        val state = state(
            receiptSource = ReceiptPhotoSource.CAMERA,
            groups = listOf(billGroup),
        )

        // When
        val shown = state.shownReceiptSource

        // Then
        assertEquals(ReceiptPhotoSource.CAMERA, shown)
    }

    @Test
    fun `GIVEN the camera picked and a save in flight WHEN reading the source shown THEN none opens`() {
        // Given
        val state = state(
            receiptSource = ReceiptPhotoSource.CAMERA,
            groups = listOf(billGroup),
            isSaving = true,
        )

        // When
        val shown = state.shownReceiptSource

        // Then
        assertNull(shown)
    }

    @Test
    fun `GIVEN the camera picked in bitcoin WHEN reading the source shown THEN none opens`() {
        // Given
        val state = state(
            receiptSource = ReceiptPhotoSource.CAMERA,
            groups = listOf(billGroup),
            currency = GroupCurrency.BTC,
        )

        // When
        val shown = state.shownReceiptSource

        // Then
        assertNull(shown)
    }

    @Test
    fun `GIVEN the camera picked and Rachar em qual grupo open WHEN reading the source shown THEN none opens`() {
        // Given
        val state = state(
            receiptSource = ReceiptPhotoSource.CAMERA,
            groups = listOf(billGroup),
            groupSelection = GroupSelection(groupId = "group-1"),
        )

        // When
        val shown = state.shownReceiptSource

        // Then
        assertNull(shown)
    }

    @Test
    fun `GIVEN the camera picked and the group picked still read WHEN reading the source shown THEN none opens`() {
        // Given
        val state = state(
            receiptSource = ReceiptPhotoSource.CAMERA,
            groups = listOf(billGroup),
            pickedGroupId = "group-2",
        )

        // When
        val shown = state.shownReceiptSource

        // Then
        assertNull(shown)
    }

    @Test
    fun `GIVEN the camera picked before the groups are read WHEN reading the source shown THEN none opens`() {
        // Given
        val state = state(
            receiptSource = ReceiptPhotoSource.CAMERA,
        )

        // When
        val shown = state.shownReceiptSource

        // Then
        assertNull(shown)
    }

    @Test
    fun `GIVEN the camera picked before the bill is loaded WHEN reading the source shown THEN none opens`() {
        // Given
        val state = state(
            receiptSource = ReceiptPhotoSource.CAMERA,
            groups = listOf(billGroup),
            isLoaded = false,
        )

        // When
        val shown = state.shownReceiptSource

        // Then
        assertNull(shown)
    }

    @Test
    fun `GIVEN the group picked still read WHEN reading if the currency can change THEN it cannot`() {
        // Given
        val state = state(
            groups = listOf(billGroup),
            pickedGroupId = "group-2",
        )

        // When
        val canChange = state.canChangeCurrency

        // Then
        assertFalse(canChange)
    }

    @Test
    fun `GIVEN a new bill loaded in a group alone WHEN reading if its group opens THEN it does`() {
        // Given
        val state = state()

        // When
        val canOpen = state.canOpenGroup

        // Then
        assertFalse(state.canChangeGroup)
        assertTrue(canOpen)
    }

    @Test
    fun `GIVEN a bill being edited WHEN reading if its group opens THEN it does`() {
        // Given
        val state = state(isEditing = true)

        // When
        val canOpen = state.canOpenGroup

        // Then
        assertTrue(canOpen)
    }

    @Test
    fun `GIVEN Room not read WHEN reading if the group opens THEN it does not`() {
        // Given
        val state = state(isLoaded = false)

        // When
        val canOpen = state.canOpenGroup

        // Then
        assertFalse(canOpen)
    }

    @Test
    fun `GIVEN a save in flight WHEN reading if the group opens THEN it does not`() {
        // Given
        val state = state(isSaving = true)

        // When
        val canOpen = state.canOpenGroup

        // Then
        assertFalse(canOpen)
    }

    @Test
    fun `GIVEN a receipt being read WHEN reading if the group opens THEN it does not`() {
        // Given
        val state = state(receipt = receipt(ReceiptStatus.READING))

        // When
        val canOpen = state.canOpenGroup

        // Then
        assertTrue(state.isFormLocked)
        assertFalse(canOpen)
    }

    @Test
    fun `GIVEN a receipt already read WHEN reading if the group opens THEN it does`() {
        // Given
        val state = state(receipt = receipt(ReceiptStatus.READ))

        // When
        val canOpen = state.canOpenGroup

        // Then
        assertTrue(canOpen)
    }

    @Test
    fun `GIVEN nobody on the device in the group WHEN reading Paid with THEN it is hidden`() {
        // Given
        val state = state(
            people = listOf(person(ANA, isMe = false), person(PIERRE, isMe = false)),
            paidWith = cashPicked,
        )

        // When
        val showsPaidWith = state.showsPaidWith

        // Then
        assertFalse(showsPaidWith)
    }

    @Test
    fun `GIVEN this device user among several payers WHEN reading Paid with THEN it shows`() {
        // Given
        val state = state(
            severalPayers = several(ANA to "60,00", PIERRE to "40,00"),
            paidWith = cashPicked,
        )

        // When
        val showsPaidWith = state.showsPaidWith

        // Then
        assertTrue(showsPaidWith)
    }

    @Test
    fun `GIVEN this device user pays and has no method WHEN reading Add a payment method THEN it shows`() {
        // Given
        val state = state(paidWith = noMethods)

        // When
        val showsAddPayingMethod = state.showsAddPayingMethod

        // Then
        assertTrue(showsAddPayingMethod)
    }

    @Test
    fun `GIVEN the methods not read yet WHEN reading Add a payment method THEN it is hidden`() {
        // Given
        val state = state(paidWith = noMethods.copy(isLoaded = false))

        // When
        val showsAddPayingMethod = state.showsAddPayingMethod

        // Then
        assertFalse(showsAddPayingMethod)
    }

    @Test
    fun `GIVEN this device user pays and has methods WHEN reading Add a payment method THEN it is hidden`() {
        // Given
        val state = state(paidWith = cashPicked)

        // When
        val showsAddPayingMethod = state.showsAddPayingMethod

        // Then
        assertFalse(showsAddPayingMethod)
    }

    @Test
    fun `GIVEN someone else pays and no method saved WHEN reading Add a payment method THEN it is hidden`() {
        // Given
        val state = state(
            payerId = ANA,
            paidWith = noMethods,
        )

        // When
        val showsAddPayingMethod = state.showsAddPayingMethod

        // Then
        assertFalse(showsAddPayingMethod)
    }

    @Test
    fun `GIVEN nobody on the device in the group WHEN reading Add a payment method THEN it is hidden`() {
        // Given
        val state = state(
            people = listOf(person(ANA, isMe = false), person(PIERRE, isMe = false)),
            paidWith = noMethods,
        )

        // When
        val showsAddPayingMethod = state.showsAddPayingMethod

        // Then
        assertFalse(showsAddPayingMethod)
    }

    @Test
    fun `GIVEN this device user among several payers with no method WHEN reading Add a payment method THEN it shows`() {
        // Given
        val state = state(
            severalPayers = several(ANA to "60,00", PIERRE to "40,00"),
            paidWith = noMethods,
        )

        // When
        val showsAddPayingMethod = state.showsAddPayingMethod

        // Then
        assertTrue(showsAddPayingMethod)
    }

    @Test
    fun `GIVEN several others pay without this device user WHEN reading Add a payment method THEN it is hidden`() {
        // Given
        val state = state(
            people = listOf(person(ANA, isMe = false), person(PIERRE, isMe = true), person(BRUNO, isMe = false)),
            severalPayers = several(ANA to "60,00", BRUNO to "40,00"),
            paidWith = noMethods,
        )

        // When
        val showsAddPayingMethod = state.showsAddPayingMethod

        // Then
        assertFalse(showsAddPayingMethod)
    }

    @Test
    fun `GIVEN someone else pays and methods saved WHEN reading the locked Paid with THEN it shows`() {
        // Given
        val state = state(
            payerId = ANA,
            paidWith = cashPicked,
        )

        // When
        val showsLockedPaidWith = state.showsLockedPaidWith

        // Then
        assertTrue(showsLockedPaidWith)
        assertFalse(state.showsPaidWith)
    }

    @Test
    fun `GIVEN someone else pays and no method saved WHEN reading the locked Paid with THEN it shows`() {
        // Given
        val state = state(
            payerId = ANA,
            paidWith = noMethods,
        )

        // When
        val showsLockedPaidWith = state.showsLockedPaidWith

        // Then
        assertTrue(showsLockedPaidWith)
        assertFalse(state.showsAddPayingMethod)
    }

    @Test
    fun `GIVEN several others pay without this device user WHEN reading the locked Paid with THEN it shows`() {
        // Given
        val state = state(
            people = listOf(person(ANA, isMe = false), person(PIERRE, isMe = true), person(BRUNO, isMe = false)),
            severalPayers = several(ANA to "60,00", BRUNO to "40,00"),
            paidWith = cashPicked,
        )

        // When
        val showsLockedPaidWith = state.showsLockedPaidWith

        // Then
        assertTrue(showsLockedPaidWith)
    }

    @Test
    fun `GIVEN this device user pays alone WHEN reading the locked Paid with THEN it is hidden`() {
        // Given
        val state = state(paidWith = cashPicked)

        // When
        val showsLockedPaidWith = state.showsLockedPaidWith

        // Then
        assertFalse(showsLockedPaidWith)
        assertTrue(state.showsPaidWith)
    }

    @Test
    fun `GIVEN this device user pays alone with no method WHEN reading the locked Paid with THEN it is hidden`() {
        // Given
        val state = state(paidWith = noMethods)

        // When
        val showsLockedPaidWith = state.showsLockedPaidWith

        // Then
        assertFalse(showsLockedPaidWith)
        assertTrue(state.showsAddPayingMethod)
    }

    @Test
    fun `GIVEN this device user among several payers WHEN reading the locked Paid with THEN it is hidden`() {
        // Given
        val state = state(
            severalPayers = several(ANA to "60,00", PIERRE to "40,00"),
            paidWith = cashPicked,
        )

        // When
        val showsLockedPaidWith = state.showsLockedPaidWith

        // Then
        assertFalse(showsLockedPaidWith)
    }

    @Test
    fun `GIVEN someone else pays and Room not read WHEN reading the locked Paid with THEN it is hidden`() {
        // Given
        val state = state(
            payerId = ANA,
            isLoaded = false,
            paidWith = cashPicked,
        )

        // When
        val showsLockedPaidWith = state.showsLockedPaidWith

        // Then
        assertFalse(showsLockedPaidWith)
    }

    @Test
    fun `GIVEN someone else pays and the methods not read yet WHEN reading the locked Paid with THEN it is hidden`() {
        // Given
        val state = state(
            payerId = ANA,
            paidWith = noMethods.copy(isLoaded = false),
        )

        // When
        val showsLockedPaidWith = state.showsLockedPaidWith

        // Then
        assertFalse(showsLockedPaidWith)
    }

    @Test
    fun `GIVEN nobody on the device in the group WHEN reading the locked Paid with THEN it is hidden`() {
        // Given
        val state = state(
            people = listOf(person(ANA, isMe = false), person(PIERRE, isMe = false)),
            paidWith = cashPicked,
        )

        // When
        val showsLockedPaidWith = state.showsLockedPaidWith

        // Then
        assertFalse(showsLockedPaidWith)
    }

    @Test
    fun `GIVEN another method picked while someone else pays WHEN reading the unsaved input THEN there is none`() {
        // Given
        val state = state(
            payerId = ANA,
            paidWith = cashPicked,
        ).let { it.copy(openedInputs = it.inputs) }

        // When
        val hasUnsavedInput = state.hasUnsavedInput

        // Then
        assertFalse(hasUnsavedInput)
    }

    @Test
    fun `GIVEN another method picked while this device user pays WHEN reading the unsaved input THEN there is some`() {
        // Given
        val state = state(paidWith = cashPicked).let { it.copy(openedInputs = it.inputs) }

        // When
        val hasUnsavedInput = state.hasUnsavedInput

        // Then
        assertTrue(hasUnsavedInput)
    }

    @Test
    fun `GIVEN a method picked while someone else pays WHEN reading what Paid with saves THEN it is none`() {
        // Given
        val state = state(
            payerId = ANA,
            paidWith = cashPicked,
        )

        // When
        val toSave = state.paidWithToSave

        // Then
        assertNull(toSave)
    }

    @Test
    fun `GIVEN the method picked was deleted WHEN reading what Paid with saves THEN it is none`() {
        // Given
        val state = state(paidWith = cashPicked.copy(methods = listOf(nubank)))

        // When
        val toSave = state.paidWithToSave

        // Then
        assertNull(toSave)
    }

    @Test
    fun `GIVEN a method picked while this device user pays WHEN reading what Paid with saves THEN it is that method`() {
        // Given
        val state = state(paidWith = cashPicked)

        // When
        val toSave = state.paidWithToSave

        // Then
        assertEquals(CASH, toSave)
    }

    @Test
    fun `GIVEN only Paid with changed on a saved bill WHEN reading the change THEN only Paid with changed`() {
        // Given
        val state = state(
            isEditing = true,
            paidWith = cashPicked,
        ).let { it.copy(openedInputs = it.inputs) }

        // When
        val isOnlyPaidWithChanged = state.isOnlyPaidWithChanged

        // Then
        assertTrue(isOnlyPaidWithChanged)
    }

    @Test
    fun `GIVEN Paid with and the description changed on a saved bill WHEN reading the change THEN more changed`() {
        // Given
        val state = state(
            isEditing = true,
            paidWith = cashPicked,
        ).let { it.copy(openedInputs = it.inputs) }
            .copy(description = "Feira")

        // When
        val isOnlyPaidWithChanged = state.isOnlyPaidWithChanged

        // Then
        assertFalse(isOnlyPaidWithChanged)
    }

    @Test
    fun `GIVEN only Paid with changed on a new bill WHEN reading the change THEN it is no edit`() {
        // Given
        val state = state(paidWith = cashPicked).let { it.copy(openedInputs = it.inputs) }

        // When
        val isOnlyPaidWithChanged = state.isOnlyPaidWithChanged

        // Then
        assertFalse(isOnlyPaidWithChanged)
    }

    private val billGroup = BillGroup(
        id = "group-1",
        name = "Viagem Floripa",
        initials = "VF",
        color = AvatarColor.GREEN,
        photoUrl = null,
        memberCount = 2,
    )

    private val nubank = PayingMethod(
        id = NUBANK,
        type = PayingMethodType.CREDIT_CARD,
        name = "Nubank",
        cardColor = CategoryColor.PURPLE.tint,
        isDefault = true,
        addedAt = 1L,
    )

    private val cash = PayingMethod(
        id = CASH,
        type = PayingMethodType.CASH,
        name = "",
        cardColor = null,
        isDefault = false,
        addedAt = 2L,
    )

    // Why: "Paid with" opened on the default Nubank, then cash picked.
    private val cashPicked = PaidWith(
        methods = listOf(nubank, cash),
        methodId = CASH,
        openedMethodId = NUBANK,
        isLoaded = true,
    )

    // Why: the methods read, and the person has none.
    private val noMethods = PaidWith(
        methods = emptyList(),
        methodId = null,
        openedMethodId = null,
        isLoaded = true,
    )

    private fun person(
        id: String,
        isMe: Boolean,
    ): BillPerson = BillPerson(
        id = id,
        name = id,
        initials = "",
        avatarColor = AvatarColor.BLUE,
        photoUrl = null,
        isMe = isMe,
        hasJoined = true,
    )

    private fun receipt(status: ReceiptStatus): BillReceipt = BillReceipt(
        status = status,
        itemCount = 0,
        hasPhoto = true,
        error = null,
    )

    // Why: "Várias pessoas pagaram" of the 100,00 bill, with what each one typed.
    private fun several(vararg typed: Pair<String, String>): PayerAmounts = PayerAmounts(
        rows = typed.map { (memberId, text) ->
            PayerAmountRow(
                memberId = memberId,
                person = person(memberId, isMe = memberId == PIERRE),
                amountText = text,
            )
        },
        totalMinor = 10_000L,
        currency = GroupCurrency.BRL,
        showsSats = false,
    )

    // Why: a 100,00 bill between Ana and Pierre, who paid, split equally unless the mode says otherwise.
    private fun state(
        people: List<BillPerson> = listOf(person(ANA, isMe = false), person(PIERRE, isMe = true)),
        payerId: String = PIERRE,
        splitMode: SplitMode = SplitMode.EQUAL,
        isSaving: Boolean = false,
        isLoaded: Boolean = true,
        isOnline: Boolean = true,
        isEditing: Boolean = false,
        isDeleting: Boolean = false,
        conflict: BillConflict? = null,
        settledPair: SettledPairChange? = null,
        amountText: String = "100,00",
        severalPayers: PayerAmounts? = null,
        groups: List<BillGroup> = emptyList(),
        currency: GroupCurrency = GroupCurrency.BRL,
        showsSats: Boolean = false,
        isReceiptSourceRequested: Boolean = false,
        receiptSource: ReceiptPhotoSource? = null,
        groupSelection: GroupSelection? = null,
        pickedGroupId: String = "group-1",
        receipt: BillReceipt? = null,
        paidWith: PaidWith = PaidWith(
            methods = emptyList(),
            methodId = null,
            openedMethodId = null,
            isLoaded = true,
        ),
    ): SplitBillUiState = SplitBillUiState(
        isEditing = isEditing,
        groupId = "group-1",
        pickedGroupId = pickedGroupId,
        groupName = "Viagem Floripa",
        groupInitials = "VF",
        groupColor = AvatarColor.GREEN,
        groupPhotoUrl = null,
        groups = groups,
        groupSelection = groupSelection,
        currency = currency,
        pickedCurrency = null,
        showsSats = showsSats,
        people = people,
        amountText = amountText,
        description = "Mercado",
        hasEditedAmount = true,
        hasEditedDescription = true,
        payerId = payerId,
        severalPayers = severalPayers,
        payerSelection = null,
        payerAmounts = null,
        spentAt = 0L,
        spentDay = RelativeDay.TODAY,
        latestSpentAt = 0L,
        split = SplitEditor(
            mode = splitMode,
            rows = people.map {
                SplitRow(
                    person = it,
                    isIncluded = true,
                    valueText = "",
                    parts = 0L,
                    shareMinor = null,
                )
            },
            totalMinor = 10_000L,
            payerIds = severalPayers?.payers?.map { it.memberId } ?: listOf(payerId),
            items = null,
            currency = currency,
            showsSats = showsSats,
        ),
        splitEditor = null,
        isSplitEditorAsDefaultChecked = false,
        itemsEditor = null,
        itemEditor = null,
        itemDeletion = null,
        feeEditor = null,
        defaultSplit = null,
        defaultSplitExceptionId = null,
        splitAsDefault = null,
        incomes = BillIncomes.None,
        categories = CategoryTree.appOnly,
        categoryId = null,
        isCategoryPicked = false,
        categoryMatches = emptyList(),
        categoryUsage = emptyMap(),
        categoryPicker = null,
        categoryForm = null,
        categoryDeletion = null,
        customColors = CustomColorState.idle,
        receipt = receipt,
        receiptCategoryId = null,
        receiptRequest = receiptSource?.let(ReceiptRequest::Open)
            ?: ReceiptRequest.Choice.takeIf { isReceiptSourceRequested },
        conflict = conflict,
        settledPair = settledPair,
        deletion = null,
        isOnline = isOnline,
        isSaving = isSaving,
        isDeleting = isDeleting,
        isLoaded = isLoaded,
        openedInputs = null,
        paidWith = paidWith,
    )

    private companion object {
        const val ANA = "member-1"
        const val PIERRE = "member-2"
        const val BRUNO = "member-3"
        const val FORMER = "member-9"
        const val NUBANK = "method-nubank"
        const val CASH = "method-cash"
    }
}
