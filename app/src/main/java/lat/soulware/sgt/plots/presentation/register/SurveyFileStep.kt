package lat.soulware.sgt.plots.presentation.register

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import lat.soulware.sgt.R
import lat.soulware.sgt.plots.application.StationFileLoad
import lat.soulware.sgt.plots.domain.model.StationFile
import lat.soulware.sgt.shared.presentation.Formats
import lat.soulware.sgt.shared.presentation.components.BackAndNextActions
import lat.soulware.sgt.shared.presentation.components.DetailList
import lat.soulware.sgt.shared.presentation.components.LinkButton
import lat.soulware.sgt.shared.presentation.components.Notice
import lat.soulware.sgt.shared.presentation.components.NoticeTone
import lat.soulware.sgt.shared.presentation.components.SecondaryButton
import lat.soulware.sgt.shared.presentation.components.SgtCard
import lat.soulware.sgt.shared.presentation.components.StatusPill
import lat.soulware.sgt.shared.presentation.components.WizardScaffold
import lat.soulware.sgt.shared.presentation.theme.SgtPalette

/** The kinds of files the picker offers: a total station's export is plain text, usually CSV or TXT. */
private val STATION_FILE_TYPES = arrayOf("text/*", "text/csv", "text/plain", "application/csv", "application/octet-stream")

/** Step 2: the total station's export, read into the plot's perimeter. */
@Composable
fun SurveyFileStep(state: RegisterPlotState, viewModel: RegisterPlotViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.onFilePicked(it.toString()) }
    }
    val pick = { picker.launch(STATION_FILE_TYPES) }
    val file = state.file

    WizardScaffold(
        title = stringResource(R.string.wizard_title),
        step = WizardStep.SURVEY.number,
        steps = WizardStep.COUNT,
        heading = stringResource(
            when (file) {
                is FileState.Loaded -> R.string.survey_ready_title
                is FileState.Rejected -> R.string.survey_error_title
                else -> R.string.survey_title
            },
        ),
        description = when (file) {
            is FileState.Loaded -> stringResource(R.string.survey_ready_subtitle)
            is FileState.Rejected -> stringResource(R.string.survey_error_subtitle)
            else -> stringResource(R.string.survey_subtitle)
        },
        actions = {
            BackAndNextActions({ viewModel.back() }, stringResource(R.string.action_continue), viewModel::next, nextEnabled = state.canContinue)
        },
    ) {
        when (file) {
            FileState.None -> {
                DropZone(onPick = pick)
                SecondaryButton(stringResource(R.string.survey_pick_action), pick, Modifier.fillMaxWidth())
                Notice(NoticeTone.NEUTRAL, stringResource(R.string.survey_info, state.utmZone.label))
            }
            FileState.Reading -> Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = SgtPalette.Teal600)
                Text(stringResource(R.string.survey_reading), style = MaterialTheme.typography.bodyMedium)
            }
            is FileState.Loaded -> {
                LoadedFile(file.file, state, onChange = pick)
                StatusPill(NoticeTone.SUCCESS, stringResource(R.string.survey_attached))
                VertexList(file.file)
            }
            is FileState.Rejected -> {
                RejectedFile(file.load, onChange = pick)
                StatusPill(NoticeTone.ERROR, rejectionText(file.load))
            }
        }
    }
}

@Composable
private fun DropZone(onPick: () -> Unit) {
    val border = SgtPalette.Gray300
    Box(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                drawRoundRect(
                    color = border,
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                )
            }
            .padding(vertical = 40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.FileUpload, contentDescription = null, tint = SgtPalette.Gray700)
            Text(stringResource(R.string.survey_pick_title), style = MaterialTheme.typography.titleSmall, color = SgtPalette.Gray900)
            Text(stringResource(R.string.survey_pick_hint), style = MaterialTheme.typography.bodySmall, color = SgtPalette.Gray600)
            LinkButton(stringResource(R.string.survey_pick_action), onPick)
        }
    }
}

@Composable
private fun FileCard(name: String, meta: String, metaIsError: Boolean, action: String, onAction: () -> Unit, extra: @Composable () -> Unit = {}) {
    SgtCard {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(48.dp)
                    .background(SgtPalette.Teal50, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Description, contentDescription = null, tint = SgtPalette.Teal600)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(meta, style = MaterialTheme.typography.bodySmall, color = if (metaIsError) SgtPalette.Red600 else SgtPalette.Gray600)
            }
        }
        extra()
        HorizontalDivider(color = SgtPalette.Gray100)
        LinkButton(action, onAction)
    }
}

@Composable
private fun LoadedFile(file: StationFile, state: RegisterPlotState, onChange: () -> Unit) {
    FileCard(
        name = file.name,
        meta = stringResource(R.string.survey_file_meta, Formats.fileSize(file.sizeBytes)),
        metaIsError = false,
        action = stringResource(R.string.survey_change_action),
        onAction = onChange,
    ) {
        DetailList(
            listOf(
                stringResource(R.string.survey_area) to stringResource(R.string.hectares, Formats.hectares(file.perimeter.areaHectares)),
                stringResource(R.string.survey_vertices) to file.perimeter.points.size.toString(),
                stringResource(R.string.survey_zone) to state.utmZone.label,
            ),
        )
    }
}

@Composable
private fun RejectedFile(load: StationFileLoad, onChange: () -> Unit) {
    val name = when (load) {
        is StationFileLoad.TooLarge -> load.name
        is StationFileLoad.NoPoints -> load.name
        is StationFileLoad.TooFewPoints -> load.name
        else -> null
    }
    FileCard(
        name = name ?: stringResource(R.string.survey_pick_title),
        meta = if (load is StationFileLoad.TooLarge) Formats.fileSize(load.sizeBytes) else rejectionText(load),
        metaIsError = true,
        action = stringResource(R.string.survey_pick_action),
        onAction = onChange,
    )
}

/** Why a picked file cannot make a perimeter, in the person's words. */
@Composable
internal fun rejectionText(load: StationFileLoad): String = when (load) {
    is StationFileLoad.TooLarge -> stringResource(R.string.survey_too_large)
    is StationFileLoad.NoPoints -> stringResource(R.string.survey_no_points)
    is StationFileLoad.TooFewPoints -> stringResource(R.string.survey_too_few, load.count)
    else -> stringResource(R.string.survey_unreadable)
}

/** The perimeter's corners as read, so the person can check them against the survey. */
@Composable
private fun VertexList(file: StationFile) {
    var expanded by remember { mutableStateOf(false) }
    val points = file.perimeter.points
    SgtCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.survey_vertex_list), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            LinkButton(
                if (expanded) stringResource(R.string.survey_vertex_hide) else stringResource(R.string.survey_vertex_show, points.size),
                { expanded = !expanded },
            )
        }
        if (expanded) {
            points.forEachIndexed { index, point ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(R.string.survey_vertex_row, index + 1),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = SgtPalette.Teal600,
                    )
                    Text(
                        stringResource(R.string.survey_vertex_coordinates, Formats.metres(point.easting), Formats.metres(point.northing)),
                        style = MaterialTheme.typography.bodySmall,
                        color = SgtPalette.Gray700,
                    )
                }
            }
        }
    }
}
