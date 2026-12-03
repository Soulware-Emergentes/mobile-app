package lat.soulware.sgt.shared.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lat.soulware.sgt.R

/** sgt's mark, and its name beside it unless `showName` is off. */
@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    markSize: Dp = 40.dp,
    showName: Boolean = true,
    nameColor: Color = Color.White,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_sgt_mark),
            contentDescription = if (showName) null else stringResource(R.string.brand_mark_description),
            modifier = Modifier.size(markSize),
        )
        if (showName) {
            Text(
                stringResource(R.string.brand_name),
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = (markSize.value * 0.75f).sp),
                fontWeight = FontWeight.Bold,
                color = nameColor,
            )
        }
    }
}
