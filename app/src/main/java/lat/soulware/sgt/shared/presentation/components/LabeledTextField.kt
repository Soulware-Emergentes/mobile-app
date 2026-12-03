package lat.soulware.sgt.shared.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import lat.soulware.sgt.shared.presentation.theme.SgtPalette

/**
 * A text field as the designs draw it: its label above, a hint inside, and below it a line of
 * help, or the error in red when its value is refused.
 */
@Composable
fun LabeledTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    help: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = SgtPalette.Gray900)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { if (error != null) error(error) },
            enabled = enabled,
            singleLine = true,
            isError = error != null,
            placeholder = placeholder?.let { { Text(it, color = SgtPalette.Gray500) } },
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SgtPalette.Teal600,
                unfocusedBorderColor = SgtPalette.Gray300,
                errorBorderColor = SgtPalette.Red600,
                focusedContainerColor = SgtPalette.Gray0,
                unfocusedContainerColor = SgtPalette.Gray0,
                disabledContainerColor = SgtPalette.Gray50,
            ),
        )
        val note = error ?: help
        if (note != null) {
            Text(
                note,
                style = MaterialTheme.typography.bodySmall,
                color = if (error != null) SgtPalette.Red600 else SgtPalette.Gray600,
            )
        }
    }
}
