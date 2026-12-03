package lat.soulware.sgt.shared.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke

/** The faint contour lines the designs lay behind sgt's navy headers, as on a topographic map. */
@Composable
fun ContourLines(modifier: Modifier = Modifier, colour: Color = Color.White.copy(alpha = 0.08f)) {
    Canvas(modifier) {
        val stroke = Stroke(width = 1.4f * density)
        repeat(LINES) { index ->
            val offset = index * size.width * 0.07f
            val path = Path().apply {
                moveTo(size.width * 0.55f + offset, -10f)
                cubicTo(
                    size.width * 0.95f + offset, size.height * 0.2f,
                    size.width * 0.35f + offset, size.height * 0.55f,
                    size.width * 0.8f + offset, size.height * 0.8f,
                )
                cubicTo(
                    size.width * 1.0f + offset, size.height * 0.92f,
                    size.width * 0.75f + offset, size.height,
                    size.width * 0.9f + offset, size.height + 10f,
                )
            }
            drawPath(path, colour, style = stroke)
        }
    }
}

private const val LINES = 5
