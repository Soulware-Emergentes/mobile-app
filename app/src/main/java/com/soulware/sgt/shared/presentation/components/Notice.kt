package com.soulware.sgt.shared.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.soulware.sgt.shared.presentation.theme.SgtPalette

/** What a notice tells: a plain fact, that something went well, a caution, or a refusal. */
enum class NoticeTone(val background: Color, val accent: Color, val title: Color, val text: Color) {
    INFO(SgtPalette.Sky50, SgtPalette.Sky500, SgtPalette.Navy700, SgtPalette.Sky700),
    NEUTRAL(SgtPalette.Teal50, SgtPalette.Teal600, SgtPalette.Teal800, SgtPalette.Teal700),
    SUCCESS(SgtPalette.Teal50, SgtPalette.Teal600, SgtPalette.Navy700, SgtPalette.Gray700),
    WARNING(SgtPalette.Amber50, SgtPalette.Amber500, SgtPalette.Amber700, SgtPalette.Amber700),
    ERROR(SgtPalette.Red50, SgtPalette.Red600, SgtPalette.Red700, SgtPalette.Red700),
}

/**
 * A notice with an accent bar down its left side, as the designs draw them. Screen readers announce
 * it as it appears.
 */
@Composable
fun Notice(
    tone: NoticeTone,
    text: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    content: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(10.dp))
            .background(tone.background)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Box(
            Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(tone.accent),
        )
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = tone.title)
            }
            Text(text, style = MaterialTheme.typography.bodySmall, color = tone.text)
            content?.invoke()
        }
    }
}

/** A short status with a dot before it, such as "Archivo leído correctamente". */
@Composable
fun StatusPill(tone: NoticeTone, text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(tone.background)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(tone.accent),
        )
        Text(text, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = tone.title)
    }
}
