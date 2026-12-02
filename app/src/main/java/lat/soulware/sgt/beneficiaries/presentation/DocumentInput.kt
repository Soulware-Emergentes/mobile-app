package lat.soulware.sgt.beneficiaries.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import lat.soulware.sgt.R
import lat.soulware.sgt.beneficiaries.domain.model.LegalDocumentType
import lat.soulware.sgt.shared.presentation.Formats
import lat.soulware.sgt.shared.presentation.components.LabeledTextField
import lat.soulware.sgt.shared.presentation.theme.SgtPalette

/**
 * A beneficiary's document: its kind, then its number, which only takes the characters that kind
 * carries, up to its length.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentInput(
    type: LegalDocumentType,
    number: String,
    onTypeChange: (LegalDocumentType) -> Unit,
    onNumberChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    help: String? = stringResource(R.string.document_number_help),
    error: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.document_type_label), style = MaterialTheme.typography.labelMedium, color = SgtPalette.Gray900)
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { if (enabled) expanded = it }) {
                OutlinedTextField(
                    value = stringResource(Formats.documentTypeName(type)),
                    onValueChange = {},
                    readOnly = true,
                    enabled = enabled,
                    singleLine = true,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SgtPalette.Teal600,
                        unfocusedBorderColor = SgtPalette.Gray300,
                        focusedContainerColor = SgtPalette.Gray0,
                        unfocusedContainerColor = SgtPalette.Gray0,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled),
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    LegalDocumentType.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(stringResource(Formats.documentTypeName(option))) },
                            onClick = {
                                expanded = false
                                onTypeChange(option)
                            },
                        )
                    }
                }
            }
        }
        LabeledTextField(
            label = stringResource(R.string.document_number_label),
            value = number,
            onValueChange = { typed -> onNumberChange(sanitize(typed, type)) },
            placeholder = stringResource(
                if (type == LegalDocumentType.DNI) R.string.document_number_hint_dni else R.string.document_number_hint_other,
            ),
            help = help,
            error = error,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (type.numeric) KeyboardType.NumberPassword else KeyboardType.Ascii,
                capitalization = KeyboardCapitalization.Characters,
                imeAction = ImeAction.Done,
                autoCorrectEnabled = false,
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
        )
    }
}

/** What a kind of document's number may hold, as typed: its characters only, up to its length. */
fun sanitize(typed: String, type: LegalDocumentType): String = typed
    .filter { if (type.numeric) it.isDigit() else it.isLetterOrDigit() && it.code < 128 }
    .uppercase()
    .take(type.maxLength)

/** The resource explaining what number a kind of document carries. */
fun formatHelp(type: LegalDocumentType): Int = when (type) {
    LegalDocumentType.DNI -> R.string.document_format_dni
    LegalDocumentType.FOREIGNER_ID_CARD -> R.string.document_format_foreigner
    LegalDocumentType.PASSPORT -> R.string.document_format_passport
}
