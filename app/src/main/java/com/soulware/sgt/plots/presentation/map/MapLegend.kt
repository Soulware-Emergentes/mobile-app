package com.soulware.sgt.plots.presentation.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.soulware.sgt.R
import com.soulware.sgt.shared.presentation.theme.SgtPalette

/** What the colours on a plot map mean. */
@Composable
fun MapLegend(modifier: Modifier = Modifier, showDraft: Boolean = true, showCrossing: Boolean = true) {
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showDraft) LegendItem(SgtPalette.Navy600, stringResource(R.string.legend_draft))
        LegendItem(SgtPalette.Teal500, stringResource(R.string.legend_registered))
        if (showCrossing) LegendItem(SgtPalette.Red600, stringResource(R.string.legend_crossing))
    }
}

@Composable
private fun LegendItem(colour: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .size(14.dp)
                .background(colour.copy(alpha = 0.3f), RoundedCornerShape(3.dp))
                .border(2.dp, colour, RoundedCornerShape(3.dp)),
        )
        Text(label, style = MaterialTheme.typography.bodySmall, color = SgtPalette.Gray700)
    }
}
