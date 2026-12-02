package com.soulware.sgt.plots.presentation.map

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soulware.sgt.R
import com.soulware.sgt.beneficiaries.domain.model.LegalDocumentType
import com.soulware.sgt.beneficiaries.presentation.formatHelp
import com.soulware.sgt.beneficiaries.presentation.sanitize
import com.soulware.sgt.plots.application.CrossingCheck
import com.soulware.sgt.plots.presentation.register.rejectionText
import com.soulware.sgt.shared.presentation.Formats
import com.soulware.sgt.shared.presentation.appContainer
import com.soulware.sgt.shared.presentation.appViewModel
import com.soulware.sgt.shared.presentation.components.DetailList
import com.soulware.sgt.shared.presentation.components.Notice
import com.soulware.sgt.shared.presentation.components.NoticeTone
import com.soulware.sgt.shared.presentation.theme.SgtPalette

private val STATION_FILE_TYPES = arrayOf("text/*", "text/csv", "text/plain", "application/csv", "application/octet-stream")

/**
 * The registered plots on a map, to look at: search one by its owner's document, tap one for its
 * details, or draw a total station file over them without registering it.
 *
 * @param focusPlotId a plot to show as the map opens, such as one just registered
 */
@Composable
fun PlotsMapScreen(focusPlotId: String?, modifier: Modifier = Modifier) {
    val viewModel = appViewModel { PlotsMapViewModel(it.plotLookup, it.loadStationFile, it.checkCrossings) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.preview(it.toString()) }
    }

    LaunchedEffect(focusPlotId) {
        focusPlotId?.let { viewModel.select(it, focus = true) }
    }

    val preview = state.preview as? PreviewState.Shown
    Box(modifier.fillMaxSize()) {
        PlotMap(
            tilesUrl = appContainer().config.mapTilesUrl,
            modifier = Modifier.fillMaxSize(),
            registered = state.drawn,
            crossedIds = state.crossedIds,
            selectedId = state.selection?.plotId,
            draft = preview?.check?.ring,
            draftCrossing = state.crossedIds.isNotEmpty(),
            focus = state.focus,
            focusRequest = state.focusRequest,
            onViewIdle = viewModel::onViewIdle,
            onPlotTap = { viewModel.select(it) },
        )

        Column(
            Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchBar(
                type = state.searchType,
                number = state.searchNumber,
                searching = state.search == SearchStatus.SEARCHING,
                onTypeChange = viewModel::onSearchTypeChange,
                onNumberChange = viewModel::onSearchNumberChange,
                onSearch = viewModel::search,
            )
            when (state.search) {
                SearchStatus.FORMAT -> Notice(NoticeTone.WARNING, stringResource(formatHelp(state.searchType)))
                SearchStatus.NOT_FOUND -> Notice(NoticeTone.INFO, stringResource(R.string.search_not_found))
                SearchStatus.FAILED -> Notice(NoticeTone.ERROR, stringResource(R.string.search_failed))
                else -> ViewStatusChip(state.view)
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.End,
        ) {
            if (state.preview == null && state.selection == null) {
                ExtendedFloatingActionButton(
                    onClick = { picker.launch(STATION_FILE_TYPES) },
                    icon = { Icon(Icons.Outlined.FileUpload, contentDescription = null) },
                    text = { Text(stringResource(R.string.preview_action)) },
                    containerColor = SgtPalette.Gray0,
                    contentColor = SgtPalette.Teal600,
                )
            }
            state.preview?.let { PreviewCard(it, viewModel::clearPreview) }
            state.selection?.let { PlotDetailCard(it, viewModel::dismissSelection) }
        }
    }
}

@Composable
private fun SearchBar(
    type: LegalDocumentType,
    number: String,
    searching: Boolean,
    onTypeChange: (LegalDocumentType) -> Unit,
    onNumberChange: (String) -> Unit,
    onSearch: () -> Unit,
) {
    var choosingType by remember { mutableStateOf(false) }
    Surface(shape = RoundedCornerShape(14.dp), color = SgtPalette.Gray0, shadowElevation = 4.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
            Box {
                TextButton(onClick = { choosingType = true }) {
                    Text(stringResource(Formats.documentTypeName(type)), color = SgtPalette.Navy700, maxLines = 1)
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = stringResource(R.string.document_type_label), tint = SgtPalette.Navy700)
                }
                DropdownMenu(expanded = choosingType, onDismissRequest = { choosingType = false }) {
                    LegalDocumentType.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(stringResource(Formats.documentTypeName(option))) },
                            onClick = {
                                choosingType = false
                                onTypeChange(option)
                            },
                        )
                    }
                }
            }
            TextField(
                value = number,
                onValueChange = { onNumberChange(sanitize(it, type)) },
                placeholder = { Text(stringResource(R.string.search_label), color = SgtPalette.Gray500, maxLines = 1) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (type.numeric) KeyboardType.NumberPassword else KeyboardType.Ascii,
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Search,
                ),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = SgtPalette.Gray0,
                    unfocusedContainerColor = SgtPalette.Gray0,
                    focusedIndicatorColor = SgtPalette.Gray0,
                    unfocusedIndicatorColor = SgtPalette.Gray0,
                ),
            )
            if (searching) {
                CircularProgressIndicator(Modifier.padding(12.dp).size(22.dp), strokeWidth = 2.5.dp, color = SgtPalette.Teal600)
            } else {
                IconButton(onClick = onSearch, enabled = number.isNotEmpty()) {
                    Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.search_action), tint = SgtPalette.Teal600)
                }
            }
        }
    }
}

@Composable
private fun ViewStatusChip(status: ViewStatus) {
    val text = when (status) {
        ViewStatus.ZOOM_IN -> R.string.plots_map_zoom_in
        ViewStatus.LOADING -> R.string.plots_map_loading
        ViewStatus.TRUNCATED -> R.string.plots_map_truncated
        ViewStatus.FAILED -> R.string.plots_map_load_failed
        else -> return
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (status == ViewStatus.FAILED) SgtPalette.Red50 else SgtPalette.Navy900.copy(alpha = 0.85f),
    ) {
        Text(
            stringResource(text),
            style = MaterialTheme.typography.bodySmall,
            color = if (status == ViewStatus.FAILED) SgtPalette.Red700 else SgtPalette.Gray0,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

/** A bottom card with a title, a way to close it, and its content. */
@Composable
private fun MapCard(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = SgtPalette.Gray0, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close), tint = SgtPalette.Gray600)
                }
            }
            content()
        }
    }
}

@Composable
private fun PlotDetailCard(selection: Selection, onClose: () -> Unit) {
    MapCard(stringResource(R.string.plot_detail_title), onClose) {
        when (selection) {
            is Selection.Loading -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp, color = SgtPalette.Teal600)
            is Selection.Failed -> Text(stringResource(R.string.plot_detail_failed), style = MaterialTheme.typography.bodyMedium, color = SgtPalette.Red600)
            is Selection.Loaded -> {
                val plot = selection.details.plot
                DetailList(
                    listOfNotNull(
                        stringResource(R.string.plot_owner) to (selection.details.ownerName ?: stringResource(R.string.plot_owner_unknown)),
                        plot.owner?.let { stringResource(R.string.plot_document) to "${stringResource(Formats.documentTypeName(it.type))} ${it.number}" },
                        stringResource(R.string.plot_area) to stringResource(R.string.hectares, Formats.hectares(plot.perimeter.areaHectares)),
                        stringResource(R.string.plot_vertices) to plot.perimeter.points.size.toString(),
                        stringResource(R.string.plot_ubigeo) to plot.ubigeo,
                        stringResource(R.string.plot_zone) to plot.utmZone.label,
                        Formats.dateTime(plot.registeredAt)?.let { stringResource(R.string.plot_registered_at) to it },
                    ),
                )
            }
        }
    }
}

@Composable
private fun PreviewCard(preview: PreviewState, onClose: () -> Unit) {
    when (preview) {
        PreviewState.Loading -> MapCard(stringResource(R.string.survey_reading), onClose) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp, color = SgtPalette.Teal600)
        }
        is PreviewState.Rejected -> MapCard(stringResource(R.string.survey_error_title), onClose) {
            Text(rejectionText(preview.load), style = MaterialTheme.typography.bodyMedium, color = SgtPalette.Red600)
        }
        is PreviewState.Shown -> MapCard(stringResource(R.string.preview_title, preview.file.name), onClose) {
            DetailList(
                listOf(
                    stringResource(R.string.survey_area) to stringResource(R.string.hectares, Formats.hectares(preview.file.perimeter.areaHectares)),
                    stringResource(R.string.survey_vertices) to preview.file.perimeter.points.size.toString(),
                ),
            )
            val check = preview.check
            val crosses = check is CrossingCheck.Done && check.crosses
            when {
                check is CrossingCheck.Done && crosses -> Notice(
                    NoticeTone.WARNING,
                    stringResource(R.string.map_crossing_text, check.crossedIds.size),
                    title = stringResource(R.string.map_crossing_title),
                )
                check is CrossingCheck.Failed -> Notice(NoticeTone.WARNING, stringResource(R.string.map_check_failed))
                else -> Notice(NoticeTone.INFO, stringResource(R.string.preview_note))
            }
            MapLegend(showCrossing = crosses)
        }
    }
}
