package lat.soulware.sgt.plots.presentation.register

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import lat.soulware.sgt.R
import lat.soulware.sgt.plots.application.CrossingCheck
import lat.soulware.sgt.plots.presentation.map.MapLegend
import lat.soulware.sgt.plots.presentation.map.PlotMap
import lat.soulware.sgt.shared.presentation.appContainer
import lat.soulware.sgt.shared.presentation.components.BackAndNextActions
import lat.soulware.sgt.shared.presentation.components.Notice
import lat.soulware.sgt.shared.presentation.components.NoticeTone
import lat.soulware.sgt.shared.presentation.components.WizardScaffold
import lat.soulware.sgt.shared.presentation.theme.SgtPalette

/**
 * Step 3: the drafted plot on the map, among the registered plots around it, as the web application
 * shows it before registering. Those it looks like it crosses are drawn in red, as a hint: sgt has
 * the final say when it is registered, and the plots it refuses it for are drawn in red too.
 */
@Composable
fun MapReviewStep(state: RegisterPlotState, viewModel: RegisterPlotViewModel) {
    val tilesUrl = appContainer().config.mapTilesUrl
    val crossing = state.crossing
    val check = (crossing as? CrossingState.Checked)?.check
    val crossedIds = state.crossedIds
    var recentre by remember { mutableIntStateOf(0) }
    val ring = check?.ring

    WizardScaffold(
        title = stringResource(R.string.wizard_title),
        step = WizardStep.MAP.number,
        steps = WizardStep.COUNT,
        heading = stringResource(R.string.map_review_title),
        description = stringResource(R.string.map_review_subtitle),
        scrollable = false,
        actions = {
            BackAndNextActions({ viewModel.back() }, stringResource(R.string.action_continue), viewModel::next, nextEnabled = state.canContinue)
        },
    ) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp)),
        ) {
            PlotMap(
                tilesUrl = tilesUrl,
                modifier = Modifier.matchParentSize(),
                registered = (check as? CrossingCheck.Done)?.nearby.orEmpty(),
                crossedIds = crossedIds,
                draft = ring,
                draftCrossing = crossedIds.isNotEmpty(),
                focus = ring,
                focusRequest = recentre,
            )
            if (ring != null) {
                FilledTonalIconButton(
                    onClick = { recentre++ },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = SgtPalette.Gray0),
                ) {
                    Icon(Icons.Outlined.CenterFocusStrong, contentDescription = stringResource(R.string.map_recenter), tint = SgtPalette.Navy700)
                }
            }
            if (crossing == CrossingState.Checking) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .background(SgtPalette.Gray0, RoundedCornerShape(8.dp))
                        .padding(8.dp),
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.5.dp, color = SgtPalette.Teal600)
                }
            }
        }
        MapLegend(showCrossing = crossedIds.isNotEmpty(), crossingConfirmed = state.refusedFor.isNotEmpty())
        when {
            state.refusedFor.isNotEmpty() -> Notice(
                NoticeTone.ERROR,
                pluralStringResource(R.plurals.map_refused_text, state.refusedFor.size, state.refusedFor.size),
                title = stringResource(R.string.map_refused_title),
            )
            crossing == CrossingState.Checking || crossing == CrossingState.NotChecked ->
                Text(stringResource(R.string.map_checking), style = MaterialTheme.typography.bodySmall, color = SgtPalette.Gray600)
            check is CrossingCheck.Failed -> Notice(NoticeTone.WARNING, stringResource(R.string.map_check_failed))
            check is CrossingCheck.Done && check.crosses -> Notice(
                NoticeTone.WARNING,
                pluralStringResource(R.plurals.map_crossing_text, check.crossedIds.size, check.crossedIds.size),
                title = stringResource(R.string.map_crossing_title),
            )
            else -> Notice(NoticeTone.SUCCESS, stringResource(R.string.map_clear_text))
        }
    }
}
