package lat.soulware.sgt.plots.presentation.register

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import lat.soulware.sgt.R
import lat.soulware.sgt.beneficiaries.domain.model.Beneficiary
import lat.soulware.sgt.plots.application.CrossingCheck
import lat.soulware.sgt.plots.domain.model.StationFile
import lat.soulware.sgt.plots.presentation.map.PlotMap
import lat.soulware.sgt.shared.domain.FailureReason
import lat.soulware.sgt.shared.presentation.Formats
import lat.soulware.sgt.shared.presentation.appContainer
import lat.soulware.sgt.shared.presentation.components.BackAndNextActions
import lat.soulware.sgt.shared.presentation.components.DetailList
import lat.soulware.sgt.shared.presentation.components.Notice
import lat.soulware.sgt.shared.presentation.components.NoticeTone
import lat.soulware.sgt.shared.presentation.components.PrimaryButton
import lat.soulware.sgt.shared.presentation.components.SgtCard
import lat.soulware.sgt.shared.presentation.components.WizardScaffold
import lat.soulware.sgt.shared.presentation.theme.SgtPalette

/** Step 4: the whole draft at a glance, the plot on its map, before it is sent to sgt. */
@Composable
fun ReviewStep(state: RegisterPlotState, viewModel: RegisterPlotViewModel) {
    val beneficiary = (state.beneficiary as? BeneficiaryCheck.Eligible)?.beneficiary ?: return
    val file = state.stationFile ?: return
    val check = (state.crossing as? CrossingState.Checked)?.check

    if (state.submission == Submission.Sending) {
        SendingScreen(file)
        return
    }

    WizardScaffold(
        title = stringResource(R.string.wizard_title),
        step = WizardStep.REVIEW.number,
        steps = WizardStep.COUNT,
        heading = stringResource(R.string.review_title),
        description = stringResource(R.string.review_subtitle),
        actions = {
            BackAndNextActions({ viewModel.back() }, stringResource(R.string.register_action), viewModel::next, nextEnabled = state.canContinue)
        },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(14.dp)),
        ) {
            PlotMap(
                tilesUrl = appContainer().config.mapTilesUrl,
                modifier = Modifier.matchParentSize(),
                registered = (check as? CrossingCheck.Done)?.nearby.orEmpty(),
                crossedIds = state.crossedIds,
                draft = check?.ring,
                draftCrossing = state.crossedIds.isNotEmpty(),
                focus = check?.ring,
            )
        }
        SgtCard { DetailList(reviewRows(beneficiary, file, state)) }
        (state.submission as? Submission.Failed)?.let { failed ->
            Notice(NoticeTone.ERROR, registrationFailure(failed.reason))
        } ?: Notice(NoticeTone.INFO, stringResource(R.string.review_draft_note))
    }
}

@Composable
private fun reviewRows(beneficiary: Beneficiary, file: StationFile, state: RegisterPlotState): List<Pair<String, String>> = listOf(
    stringResource(R.string.review_beneficiary) to beneficiary.fullName,
    stringResource(R.string.review_document) to
        "${stringResource(Formats.documentTypeName(beneficiary.document.type))} ${beneficiary.document.number}",
    stringResource(R.string.review_file) to file.name,
    stringResource(R.string.review_area) to stringResource(R.string.hectares, Formats.hectares(file.perimeter.areaHectares)),
    stringResource(R.string.review_vertices) to file.perimeter.points.size.toString(),
    stringResource(R.string.review_zone) to state.utmZone.label,
)

@Composable
private fun registrationFailure(reason: FailureReason): String = when (reason) {
    FailureReason.Offline -> stringResource(R.string.register_failed_offline)
    FailureReason.NotAllowed -> stringResource(R.string.register_failed_not_allowed)
    is FailureReason.Rejected -> reason.message?.let { stringResource(R.string.register_failed_rejected, it) }
        ?: stringResource(R.string.register_failed_rejected_generic)
    else -> stringResource(R.string.register_failed_generic)
}

/** While sgt validates and registers the plot: nothing to do but wait for its answer. */
@Composable
private fun SendingScreen(file: StationFile) {
    Column(
        Modifier
            .fillMaxSize()
            .background(SgtPalette.Gray50),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(SgtPalette.Gray0)
                .statusBarsPadding(),
        ) {
            Text(stringResource(R.string.sending_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(20.dp))
            HorizontalDivider(color = SgtPalette.Gray200)
        }
        Column(
            Modifier
                .weight(1f)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.sending_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.sending_text), style = MaterialTheme.typography.bodyMedium, color = SgtPalette.Gray600)
            SgtCard {
                Text(file.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${stringResource(R.string.hectares, Formats.hectares(file.perimeter.areaHectares))} · ${Formats.fileSize(file.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SgtPalette.Gray600,
                )
            }
            LinearProgressIndicator(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = SgtPalette.Teal600,
                trackColor = SgtPalette.Gray200,
            )
        }
        Column(
            Modifier
                .background(SgtPalette.Gray0)
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrimaryButton(stringResource(R.string.sending_title), {}, Modifier.fillMaxWidth(), loading = true)
            Text(stringResource(R.string.sending_wait), style = MaterialTheme.typography.bodySmall, color = SgtPalette.Gray600)
        }
    }
}
