package lat.soulware.sgt.plots.presentation.register

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import lat.soulware.sgt.R
import lat.soulware.sgt.plots.domain.model.RegisteredPlot
import lat.soulware.sgt.shared.presentation.Formats
import lat.soulware.sgt.shared.presentation.components.DetailList
import lat.soulware.sgt.shared.presentation.components.LinkButton
import lat.soulware.sgt.shared.presentation.components.NoticeTone
import lat.soulware.sgt.shared.presentation.components.PrimaryButton
import lat.soulware.sgt.shared.presentation.components.SgtCard
import lat.soulware.sgt.shared.presentation.components.StatusPill
import lat.soulware.sgt.shared.presentation.theme.SgtPalette

/** sgt registered the plot: what it holds now, and where to go next. */
@Composable
fun RegisteredScreen(plot: RegisteredPlot, onGoHome: () -> Unit, onRegisterAnother: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(SgtPalette.Gray0)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                Modifier
                    .padding(top = 32.dp)
                    .size(104.dp)
                    .background(SgtPalette.Teal50, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = SgtPalette.Teal600, modifier = Modifier.size(52.dp))
            }
            Text(
                stringResource(R.string.registered_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.registered_text),
                style = MaterialTheme.typography.bodyMedium,
                color = SgtPalette.Gray600,
                textAlign = TextAlign.Center,
            )
            SgtCard {
                DetailList(
                    listOfNotNull(
                        plot.owner?.let { owner ->
                            stringResource(R.string.review_document) to "${stringResource(Formats.documentTypeName(owner.type))} ${owner.number}"
                        },
                        stringResource(R.string.registered_ubigeo) to plot.ubigeo,
                        stringResource(R.string.review_area) to stringResource(R.string.hectares, Formats.hectares(plot.perimeter.areaHectares)),
                        stringResource(R.string.review_vertices) to plot.perimeter.points.size.toString(),
                        Formats.dateTime(plot.registeredAt)?.let { stringResource(R.string.registered_date) to it },
                    ),
                )
                StatusPill(NoticeTone.SUCCESS, stringResource(R.string.registered_status))
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PrimaryButton(stringResource(R.string.action_go_home), onGoHome, Modifier.fillMaxWidth())
            LinkButton(stringResource(R.string.action_register_another), onRegisterAnother)
        }
    }
}
