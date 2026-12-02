package com.soulware.sgt.plots.presentation.register

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soulware.sgt.R
import com.soulware.sgt.shared.presentation.appViewModel
import com.soulware.sgt.shared.presentation.components.StatusBarIcons
import com.soulware.sgt.shared.presentation.theme.SgtPalette

/**
 * Registering a plot, step by step. Leaving with a draft under way asks first, since the draft lives
 * only here until sgt registers it.
 */
@Composable
fun RegisterPlotScreen(onExit: () -> Unit) {
    val viewModel = appViewModel {
        RegisterPlotViewModel(it.findBeneficiary, it.loadStationFile, it.checkCrossings, it.registerPlot)
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmingDiscard by rememberSaveable { mutableStateOf(false) }
    StatusBarIcons(light = false)

    val leave = {
        if (state.hasDraft) confirmingDiscard = true else onExit()
    }
    val back = {
        if (!viewModel.back()) leave()
    }

    BackHandler(enabled = state.step != WizardStep.DONE) { back() }

    when (state.step) {
        WizardStep.BENEFICIARY -> BeneficiaryStep(state, viewModel, onBack = leave)
        WizardStep.SURVEY -> SurveyFileStep(state, viewModel)
        WizardStep.MAP -> MapReviewStep(state, viewModel)
        WizardStep.REVIEW -> ReviewStep(state, viewModel)
        WizardStep.DONE -> state.registered?.let { plot ->
            RegisteredScreen(plot, onGoHome = onExit, onRegisterAnother = viewModel::startOver)
        }
    }

    if (confirmingDiscard) {
        AlertDialog(
            onDismissRequest = { confirmingDiscard = false },
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDiscard = false
                    onExit()
                }) { Text(stringResource(R.string.discard_confirm), color = SgtPalette.Red600) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDiscard = false }) { Text(stringResource(R.string.discard_keep)) }
            },
        )
    }
}
