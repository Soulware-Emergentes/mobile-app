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
import lat.soulware.sgt.identity.application.StaffAuthFailure
import lat.soulware.sgt.identity.presentation.BeneficiaryAuthorizationState
import lat.soulware.sgt.shared.domain.FailureReason
import lat.soulware.sgt.shared.presentation.Formats
import lat.soulware.sgt.shared.presentation.components.BackAndNextActions
import lat.soulware.sgt.shared.presentation.components.LinkButton
import lat.soulware.sgt.shared.presentation.components.Notice
import lat.soulware.sgt.shared.presentation.components.NoticeTone
import lat.soulware.sgt.shared.presentation.components.PrimaryButton
import lat.soulware.sgt.shared.presentation.components.WizardScaffold
import lat.soulware.sgt.shared.presentation.theme.SgtPalette

/** Step 1: verifies the owner in the beneficiary registry and checks that they have no plot yet. */
@Composable
internal fun BeneficiaryStep(
    state: RegisterPlotState,
    viewModel: RegisterPlotViewModel,
    authorization: BeneficiaryAuthorizationState,
    onAuthorize: () -> Unit,
    onBack: () -> Unit,
) {
    val check = state.beneficiary
    val eligible = check is BeneficiaryCheck.Eligible
    val needsAuthorization = (check as? BeneficiaryCheck.Unavailable)?.reason ==
        FailureReason.BeneficiaryAuthorizationRequired
    val busy = check == BeneficiaryCheck.Checking || authorization.busy
    val validate = if (needsAuthorization) onAuthorize else viewModel::validateBeneficiary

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
            onDone = validate,
            enabled = !eligible && !busy,
            error = if (state.showFormatError) stringResource(formatHelp(state.documentType)) else null,
        )

        if (!eligible) {
            PrimaryButton(
                text = stringResource(
                    when {
                        authorization.busy -> R.string.beneficiary_reauthorizing
                        check == BeneficiaryCheck.Checking -> R.string.validating
                        needsAuthorization -> R.string.beneficiary_reauthorize
                        check == BeneficiaryCheck.NotFound || check == BeneficiaryCheck.AlreadyRegistered -> R.string.validate_again
                        check is BeneficiaryCheck.Unavailable || check == BeneficiaryCheck.PlotRegistryUnavailable -> R.string.action_retry
                        else -> R.string.validate_action
                    },
                ),
                onClick = validate,
                modifier = Modifier.fillMaxWidth(),
                enabled = state.documentNumber.isNotEmpty(),
                loading = busy,
            )
        }

        when (check) {
            is BeneficiaryCheck.Eligible -> EligibleBeneficiary(check.beneficiary, viewModel::changeDocument)
            BeneficiaryCheck.NotFound -> Notice(
                NoticeTone.ERROR,
                stringResource(R.string.beneficiary_not_found_text),
                title = stringResource(R.string.beneficiary_not_found_title),
            )
            BeneficiaryCheck.AlreadyRegistered -> Notice(
                NoticeTone.WARNING,
                stringResource(R.string.beneficiary_already_registered_text),
                title = stringResource(R.string.beneficiary_already_registered_title),
            )
            BeneficiaryCheck.PlotRegistryUnavailable -> Notice(
                NoticeTone.WARNING,
                stringResource(R.string.beneficiary_plot_check_failed),
                title = stringResource(R.string.beneficiary_offline_title),
            )
            is BeneficiaryCheck.Unavailable -> Notice(
                NoticeTone.WARNING,
                stringResource(
                    when (check.reason) {
                        FailureReason.Offline -> R.string.beneficiary_offline_text
                        FailureReason.NotAllowed -> R.string.beneficiary_not_allowed_text
                        FailureReason.BeneficiaryAuthorizationRequired -> when (authorization.error) {
                            StaffAuthFailure.DENIED -> R.string.beneficiary_not_allowed_text
                            StaffAuthFailure.OFFLINE -> R.string.beneficiary_offline_text
                            StaffAuthFailure.NO_BROWSER -> R.string.sign_in_no_browser
                            StaffAuthFailure.CANCELLED -> R.string.sign_in_cancelled
                            StaffAuthFailure.FAILED -> R.string.beneficiary_reauthorize_failed
                            null -> R.string.beneficiary_reauthorize_text
                        }
                        else -> R.string.beneficiary_failed_text
                    },
                ),
                title = stringResource(R.string.beneficiary_offline_title),
            )
            BeneficiaryCheck.NotChecked, BeneficiaryCheck.Checking -> Unit
        }
    }
}

@Composable
private fun EligibleBeneficiary(beneficiary: Beneficiary, onChange: () -> Unit) {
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
