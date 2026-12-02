package lat.soulware.sgt.shared.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SgtColors = lightColorScheme(
    primary = SgtPalette.Teal600,
    onPrimary = SgtPalette.Gray0,
    primaryContainer = SgtPalette.Teal50,
    onPrimaryContainer = SgtPalette.Teal800,
    secondary = SgtPalette.Navy700,
    onSecondary = SgtPalette.Gray0,
    secondaryContainer = SgtPalette.Navy50,
    onSecondaryContainer = SgtPalette.Navy800,
    tertiary = SgtPalette.Leaf500,
    background = SgtPalette.Gray50,
    onBackground = SgtPalette.Gray900,
    surface = SgtPalette.Gray0,
    onSurface = SgtPalette.Gray900,
    surfaceVariant = SgtPalette.Gray100,
    onSurfaceVariant = SgtPalette.Gray600,
    surfaceContainer = SgtPalette.Gray0,
    surfaceContainerLow = SgtPalette.Gray50,
    surfaceContainerHigh = SgtPalette.Gray0,
    outline = SgtPalette.Gray300,
    outlineVariant = SgtPalette.Gray200,
    error = SgtPalette.Red600,
    onError = SgtPalette.Gray0,
    errorContainer = SgtPalette.Red50,
    onErrorContainer = SgtPalette.Red700,
)

/** Headings in navy and bold, body text in Roboto as the platform draws it, as the designs set. */
private val SgtTypography = Typography(
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = SgtPalette.Navy700),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, color = SgtPalette.Navy700),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = SgtPalette.Navy700),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = SgtPalette.Navy700),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
)

private val SgtShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/**
 * sgt's look. Light only: the app is used outdoors, in the field, where the light scheme of the
 * designs reads best in sunlight.
 */
@Composable
fun SgtTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SgtColors, typography = SgtTypography, shapes = SgtShapes, content = content)
}
