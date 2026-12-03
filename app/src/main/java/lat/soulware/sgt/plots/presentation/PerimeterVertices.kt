package lat.soulware.sgt.plots.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import lat.soulware.sgt.R
import lat.soulware.sgt.plots.domain.model.SurveyPoint
import lat.soulware.sgt.shared.presentation.Formats
import lat.soulware.sgt.shared.presentation.components.LinkButton
import lat.soulware.sgt.shared.presentation.theme.SgtPalette

@Composable
internal fun PerimeterVertices(points: List<SurveyPoint>) {
    var expanded by remember(points) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.survey_vertex_list),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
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
