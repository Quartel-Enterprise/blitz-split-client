package com.quare.blitzsplit.android.feature.recoverycode

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quare.blitzsplit.android.designsystem.layout.DialogPlacement
import com.quare.blitzsplit.android.designsystem.layout.FoldDialog
import com.quare.blitzsplit.android.designsystem.layout.alertDialogPane
import com.quare.blitzsplit.android.designsystem.layout.rememberDeviceLayout
import com.quare.blitzsplit.android.designsystem.layout.rememberDialogPlacement
import com.quare.blitzsplit.android.designsystem.layout.rememberFullSheetState
import com.quare.blitzsplit.android.platform.GoogleSignInResult
import com.quare.blitzsplit.android.platform.RecoveryCodeSaver
import com.quare.blitzsplit.android.platform.rememberGoogleSignInLauncher
import com.quare.blitzsplit.core.model.AccountProvider
import com.quare.blitzsplit.feature.recoverycode.presentation.model.RecoveryCodeUiAction
import com.quare.blitzsplit.feature.recoverycode.presentation.model.RecoveryCodeUiEvent
import com.quare.blitzsplit.feature.recoverycode.presentation.viewmodel.RecoveryCodeViewModel
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

private val landscapeSheetMaxWidth = 640.dp
private const val TEXT_MIME_TYPE = "text/plain"

/*
 * Why: shown over the groups once the first sync issued a code. A phone gets a bottom sheet (at
 * most 640dp wide when lying down) and a tablet a centred dialog; a book and a tabletop lying down
 * get it in the right half (on the tabletop, above its hinge), never over the hinge, with the groups
 * under the scrim (1.4). Dismissing it counts as "Lembrar depois", so the code comes back on the
 * next launch.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecoveryCodeSheet(
    /*
     * Why: from the screen's entry, which outlives the sheet, so a save sheet still open when the prompt goes keeps
     * its result and writes the file instead of leaving it empty.
     */
    saveFile: (fileName: String, mimeType: String, bytes: ByteArray) -> Unit,
    viewModel: RecoveryCodeViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RecoveryCodeActionsEffect(
        viewModel = viewModel,
        saveFile = saveFile,
    )
    val words = state.recoveryWords ?: return
    val layout = rememberDeviceLayout()
    val onDismiss = { viewModel.onEvent(RecoveryCodeUiEvent.OnRemindLaterClicked) }
    if (layout.isTablet) {
        val placement = rememberDialogPlacement()
        val isInHalf = placement != DialogPlacement.Centered
        FoldDialog(
            onDismissRequest = onDismiss,
            placement = placement,
        ) {
            Surface(
                modifier = Modifier.alertDialogPane(stringResource(R.string.recovery_code_title)),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                RecoveryCodeContent(
                    words = words,
                    state = state,
                    layout = layout,
                    isInHalf = isInHalf,
                    onEvent = viewModel::onEvent,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(if (isInHalf) 20.dp else 24.dp),
                )
            }
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberFullSheetState(),
            sheetMaxWidth = landscapeSheetMaxWidth,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            RecoveryCodeContent(
                words = words,
                state = state,
                layout = layout,
                isInHalf = false,
                onEvent = viewModel::onEvent,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(
                        start = 24.dp,
                        end = 24.dp,
                        bottom = 16.dp,
                    ),
            )
        }
    }
}

@Suppress("ktlint:quare:named-arguments-required")
@Composable
private fun RecoveryCodeActionsEffect(
    viewModel: RecoveryCodeViewModel,
    saveFile: (fileName: String, mimeType: String, bytes: ByteArray) -> Unit,
) {
    val context = LocalContext.current
    val saver = remember(context) { RecoveryCodeSaver(context) }
    val scope = rememberCoroutineScope()
    // Why: the collector outlives a recomposition, so it reads the current language's resources and saver.
    val resources by rememberUpdatedState(LocalResources.current)
    val currentSaveFile by rememberUpdatedState(saveFile)
    val launchGoogleSignIn = rememberGoogleSignInLauncher { result ->
        viewModel.onEvent(
            when (result) {
                is GoogleSignInResult.Success -> RecoveryCodeUiEvent.OnIdTokenReceived(
                    provider = AccountProvider.GOOGLE,
                    idToken = result.idToken,
                    rawNonce = result.rawNonce,
                    fullName = null,
                    authorizationCode = null,
                )

                GoogleSignInResult.Cancelled -> RecoveryCodeUiEvent.OnNativeSignInCancelled

                GoogleSignInResult.Failed -> RecoveryCodeUiEvent.OnNativeSignInFailed
            },
        )
    }
    LaunchedEffect(viewModel) {
        viewModel.uiAction.collect { action ->
            when (action) {
                is RecoveryCodeUiAction.CopyToClipboard -> saver.copyToClipboard(action.code)

                is RecoveryCodeUiAction.DownloadFile -> currentSaveFile(
                    resources.getString(R.string.recovery_code_file_name),
                    TEXT_MIME_TYPE,
                    resources
                        .getString(
                            R.string.recovery_code_file_text,
                            action.numberedWords,
                        ).encodeToByteArray(),
                )

                is RecoveryCodeUiAction.SaveToPasswordManager -> scope.launch {
                    saver.saveToPasswordManager(action.code)
                }

                is RecoveryCodeUiAction.LaunchNativeSignIn -> launchGoogleSignIn()
            }
        }
    }
}
