package lat.soulware.sgt.plots.presentation.register

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import lat.soulware.sgt.R
import lat.soulware.sgt.beneficiaries.domain.model.Beneficiary
import lat.soulware.sgt.beneficiaries.presentation.DocumentInput
import lat.soulware.sgt.beneficiaries.presentation.formatHelp
import lat.soulware.sgt.shared.domain.FailureReason
import lat.soulware.sgt.shared.presentation.Formats
import lat.soulware.sgt.shared.presentation.components.BackAndNextActions
import lat.soulware.sgt.shared.presentation.components.LinkButton
import lat.soulware.sgt.shared.presentation.components.Notice
import lat.soulware.sgt.shared.presentation.components.NoticeTone
import lat.soulware.sgt.shared.presentation.components.PrimaryButton
import lat.soulware.sgt.shared.presentation.components.WizardScaffold
import lat.soulware.sgt.shared.presentation.theme.SgtPalette

/** Step 1: the plot's owner, found by their document in the beneficiary registry. */
@Composable
fun BeneficiaryStep(state: RegisterPlotState, viewModel: RegisterPlotViewModel, onBack: () -> Unit) {
    val check = state.beneficiary
    val found = check is BeneficiaryCheck.Found

    WizardScaffold(
        title = stringResource(R.string.wizard_title),
        step = WizardStep.BENEFICIARY.number,
        steps = WizardStep.COUNT,
        heading = stringResource(R.string.beneficiary_title),
        description = stringResource(R.string.beneficiary_subtitle),
        actions = {
            BackAndNextActions(onBack, stringResource(R.string.action_continue), viewModel::next, nextEnabled = state.canContinue)
        },
    ) {
        DocumentInput(
            type = state.documentType,
            number = state.documentNumber,
            onTypeChange = viewModel::onDocumentTypeChange,
            onNumberChange = viewModel::onDocumentNumberChange,
            onDone = viewModel::validateBeneficiary,
            enabled = !found && check != BeneficiaryCheck.Checking,
            help = stringResource(if (found) R.string.beneficiary_found_help else R.string.document_number_help),
            error = when {
                state.showFormatError -> stringResource(formatHelp(state.documentType))
                check == BeneficiaryCheck.NotFound -> stringResource(R.string.beneficiary_not_found_field)
                else -> null
            },
        )

        if (!found) {
            PrimaryButton(
                text = stringResource(
                    when (check) {
                        BeneficiaryCheck.Checking -> R.string.validating
                        BeneficiaryCheck.NotFound -> R.string.validate_again
                        is BeneficiaryCheck.Unavailable -> R.string.action_retry
                        else -> R.string.validate_action
                    },
                ),
                onClick = viewModel::validateBeneficiary,
                modifier = Modifier.fillMaxWidth(),
                enabled = state.documentNumber.isNotEmpty(),
                loading = check == BeneficiaryCheck.Checking,
            )
        }

        when (check) {
            is BeneficiaryCheck.Found -> FoundBeneficiary(check.beneficiary, viewModel::changeDocument)
            BeneficiaryCheck.NotFound -> Notice(
                NoticeTone.ERROR,
                stringResource(R.string.beneficiary_not_found_text),
                title = stringResource(R.string.beneficiary_not_found_title),
            )
            is BeneficiaryCheck.Unavailable -> Notice(
                NoticeTone.WARNING,
                stringResource(
                    when (check.reason) {
                        FailureReason.Offline -> R.string.beneficiary_offline_text
                        FailureReason.NotAllowed -> R.string.beneficiary_not_allowed_text
                        else -> R.string.beneficiary_failed_text
                    },
                ),
                title = stringResource(R.string.beneficiary_offline_title),
            )
            else -> Notice(
                NoticeTone.INFO,
                stringResource(R.string.beneficiary_confirm_text),
                title = stringResource(R.string.beneficiary_confirm_title),
            )
        }
    }
}

@Composable
private fun FoundBeneficiary(beneficiary: Beneficiary, onChange: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(SgtPalette.Teal50, RoundedCornerShape(12.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SgtPalette.Teal600, modifier = Modifier.size(28.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.beneficiary_found_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(
                    R.string.beneficiary_found_text,
                    beneficiary.fullName,
                    stringResource(Formats.documentTypeName(beneficiary.document.type)),
                    beneficiary.document.number,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = SgtPalette.Gray700,
            )
            LinkButton(stringResource(R.string.beneficiary_change), onChange, Modifier.padding(start = 0.dp))
        }
    }
}
