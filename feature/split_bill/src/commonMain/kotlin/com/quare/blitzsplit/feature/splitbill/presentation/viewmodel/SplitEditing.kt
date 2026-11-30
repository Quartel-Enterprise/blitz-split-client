package com.quare.blitzsplit.feature.splitbill.presentation.viewmodel

import com.quare.blitzsplit.core.expenses.domain.model.SplitEntry
import com.quare.blitzsplit.core.expenses.domain.model.SplitMode
import com.quare.blitzsplit.feature.splitbill.presentation.model.SplitBillUiState
import com.quare.blitzsplit.feature.splitbill.presentation.model.SplitEditor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal class SplitEditing(
    private val uiState: MutableStateFlow<SplitBillUiState>,
    private val separator: () -> Char,
    private val tracking: SplitFormTracking,
    private val items: ItemsEditing,
    private val onSplitConfirmed: (anchor: Pair<Long, List<SplitEntry>>?) -> Unit,
) {
    fun open() {
        uiState.update { it.withSplitOpened() }
        if (uiState.value.split.mode == SplitMode.ITEMS) items.open()
    }

    fun selectMode(mode: SplitMode) {
        tracking.trackSplitModeSelected(mode)
        if (mode == SplitMode.ITEMS) {
            items.openInSplit()
        } else {
            edit {
                it.toMode(
                    mode = mode,
                    decimalSeparator = separator(),
                    incomes = uiState.value.incomes,
                )
            }
        }
    }

    fun togglePerson(memberId: String) {
        tracking.trackPersonToggled(memberId)
        edit { it.withPersonToggled(memberId) }
    }

    fun toggleEveryone() {
        tracking.trackEveryoneToggled()
        edit { it.withEveryoneToggled() }
    }

    fun changePersonValue(
        memberId: String,
        text: String,
    ) {
        edit {
            it.withValueTyped(
                memberId = memberId,
                typed = text,
                decimalSeparator = separator(),
            )
        }
    }

    fun changeParts(
        memberId: String,
        delta: Int,
    ) {
        edit { it.withPartsChanged(memberId, delta) }
    }

    fun resetToDefault() {
        uiState.update { it.withSplitEditorReset() }
    }

    fun toggleSplitAsDefault() {
        tracking.trackSplitAsDefaultToggled()
        uiState.update { it.withSplitAsDefaultToggled() }
    }

    fun confirm() {
        val editor = uiState.value.splitEditor?.takeIf { it.addsUp } ?: return
        if (editor.mode == SplitMode.ITEMS) return
        tracking.trackSplitConfirmed(editor)
        items.forget()
        onSplitConfirmed(if (editor.mode == SplitMode.AMOUNT) editor.totalMinor to editor.entries else null)
        uiState.update { it.withSplitConfirmed(editor) }
    }

    fun dismiss() {
        items.forget()
        uiState.update { it.copy(splitEditor = null) }
    }

    private fun edit(change: (SplitEditor) -> SplitEditor) {
        uiState.update { state ->
            state.copy(splitEditor = state.splitEditor?.let(change)?.withShares()).withSplitAsDefaultSettled()
        }
    }
}
