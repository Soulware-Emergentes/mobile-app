package lat.soulware.sgt.shared.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import lat.soulware.sgt.shared.presentation.theme.SgtPalette

/**
 * A step of a wizard, as the designs lay them out: the wizard's title on top, the step and its
 * progress, the step's own title and what it asks, its content, and its actions pinned at the
 * bottom.
 *
 * @param scrollable whether the content scrolls; off for content filling the space, such as a map
 */
@Composable
fun WizardScaffold(
    title: String,
    step: Int,
    steps: Int,
    heading: String,
    description: String?,
    actions: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SgtPalette.Gray50),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(SgtPalette.Gray0)
                .statusBarsPadding(),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 18.dp)
                    .semantics { heading() },
            )
            HorizontalDivider(color = SgtPalette.Gray200)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StepProgress(step, steps)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(heading, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                if (description != null) {
                    Text(description, style = MaterialTheme.typography.bodyMedium, color = SgtPalette.Gray600)
                }
            }
            content()
        }
        Column(Modifier.background(SgtPalette.Gray0)) {
            HorizontalDivider(color = SgtPalette.Gray200)
            Box(
                Modifier
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .navigationBarsPadding(),
            ) { actions() }
        }
    }
}

/** The current step and the progress through the wizard. */
@Composable
fun StepProgress(step: Int, steps: Int, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.wizard_step, step, steps),
            style = MaterialTheme.typography.labelSmall,
            color = SgtPalette.Teal600,
        )
        LinearProgressIndicator(
            progress = { step.toFloat() / steps },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = SgtPalette.Teal600,
            trackColor = SgtPalette.Gray200,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

/** The usual pair of a wizard's actions: back, outlined, and the main one, filling the rest. */
@Composable
fun BackAndNextActions(
    onBack: () -> Unit,
    next: String,
    onNext: () -> Unit,
    nextEnabled: Boolean,
    nextLoading: Boolean = false,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SecondaryButton(stringResource(R.string.action_back), onBack)
        PrimaryButton(next, onNext, Modifier.weight(1f), enabled = nextEnabled, loading = nextLoading)
    }
}

/** A gap that pushes what follows to the bottom of a column. */
@Composable
fun ColumnScope.FillSpace() = Spacer(Modifier.weight(1f))
