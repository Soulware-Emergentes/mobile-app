package lat.soulware.sgt.plots.presentation.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lat.soulware.sgt.R
import lat.soulware.sgt.beneficiaries.domain.model.LegalDocumentType
import lat.soulware.sgt.beneficiaries.presentation.formatHelp
import lat.soulware.sgt.beneficiaries.presentation.sanitize
import lat.soulware.sgt.plots.presentation.PerimeterVertices
import lat.soulware.sgt.shared.presentation.Formats
import lat.soulware.sgt.shared.presentation.appContainer
import lat.soulware.sgt.shared.presentation.appViewModel
import lat.soulware.sgt.shared.presentation.components.DetailRow
import lat.soulware.sgt.shared.presentation.components.Notice
import lat.soulware.sgt.shared.presentation.components.NoticeTone
import lat.soulware.sgt.shared.presentation.theme.SgtPalette

/**
 * The registered plots on a map, searchable by the owner's document, with access to registration.
 *
 * @param focusPlotId a plot to show as the map opens, such as one just registered
 */
@Composable
fun PlotsMapScreen(
    focusPlotId: String?,
    latestRegisteredId: String?,
    onRegisterPlot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = appViewModel { PlotsMapViewModel(it.plotLookup) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val tilesUrl = appContainer().config.mapTilesUrl
    var searchHeight by remember { mutableStateOf(0) }

    LaunchedEffect(focusPlotId) {
        focusPlotId?.let { viewModel.select(it, focus = true) }
    }
    LaunchedEffect(latestRegisteredId) {
        viewModel.refreshAfterRegistration(latestRegisteredId)
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val detailMaxHeight = maxHeight * 0.4f
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                PlotMap(
                    tilesUrl = tilesUrl,
                    modifier = Modifier.fillMaxSize(),
                    registered = state.drawn,
                    selectedId = state.selection?.plotId,
                    focus = state.focus,
                    focusRequest = state.focusRequest,
                    focusTopInsetPx = searchHeight,
                    onViewIdle = viewModel::onViewIdle,
                    onPlotTap = { viewModel.select(it, focus = true) },
                    controls = { zoomBy ->
                        if (state.selection == null) {
                            Column(
                                Modifier.align(Alignment.BottomEnd).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.End,
                            ) {
                                MapZoomControls(zoomBy)
                                ExtendedFloatingActionButton(
                                    onClick = onRegisterPlot,
                                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                                    text = { Text(stringResource(R.string.plots_map_create)) },
                                    containerColor = SgtPalette.Teal600,
                                    contentColor = SgtPalette.Gray0,
                                )
                            }
                        }
                    },
                )

                Column(Modifier.align(Alignment.TopCenter)) {
                    Box(
                        Modifier.onSizeChanged { searchHeight = it.height }.statusBarsPadding().padding(12.dp),
                    ) {
                        SearchBar(
                            type = state.searchType,
                            number = state.searchNumber,
                            searching = state.search == SearchStatus.SEARCHING,
                            onTypeChange = viewModel::onSearchTypeChange,
                            onNumberChange = viewModel::onSearchNumberChange,
                            onSearch = {
                                focusManager.clearFocus()
                                viewModel.search()
                            },
                        )
                    }
                    Box(Modifier.padding(horizontal = 12.dp)) {
                        when (state.search) {
                            SearchStatus.FORMAT -> Notice(NoticeTone.WARNING, stringResource(formatHelp(state.searchType)))
                            SearchStatus.NOT_FOUND -> Notice(NoticeTone.INFO, stringResource(R.string.search_not_found))
                            SearchStatus.FAILED -> Notice(NoticeTone.ERROR, stringResource(R.string.search_failed))
                            else -> if (state.selection == null) ViewStatusChip(state.view, state.plots.isEmpty())
                        }
                    }
                }
            }
            state.selection?.let {
                PlotDetailCard(it, viewModel::dismissSelection, Modifier.heightIn(max = detailMaxHeight))
            }
        }
    }
}

@Composable
private fun MapZoomControls(zoomBy: (Double) -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = SgtPalette.Gray0, shadowElevation = 4.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { zoomBy(-1.0) }) {
                Icon(Icons.Outlined.Remove, contentDescription = stringResource(R.string.plots_map_zoom_out), tint = SgtPalette.Teal700)
            }
            VerticalDivider(Modifier.height(22.dp), color = SgtPalette.Gray200)
            IconButton(onClick = { zoomBy(1.0) }) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.plots_map_zoom_in), tint = SgtPalette.Teal700)
            }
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
                placeholder = {
                    Text(
                        stringResource(R.string.search_label),
                        color = SgtPalette.Gray500,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                singleLine = true,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (type.numeric) KeyboardType.Number else KeyboardType.Ascii,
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
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = SgtPalette.Teal600)
                }
            } else {
                IconButton(
                    onClick = onSearch,
                    enabled = number.isNotEmpty(),
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = SgtPalette.Teal600, disabledContentColor = SgtPalette.Gray400,
                    ),
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.search_action))
                }
            }
        }
    }
}

@Composable
private fun ViewStatusChip(status: ViewStatus, showLoading: Boolean) {
    val text = when (status) {
        ViewStatus.LOADING -> if (showLoading) R.string.plots_map_loading else return
        ViewStatus.TRUNCATED -> R.string.plots_map_truncated
        ViewStatus.FAILED -> R.string.plots_map_load_failed
        else -> return
    }
    Surface(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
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

@Composable
private fun PlotDetailCard(selection: Selection, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = SgtPalette.Gray0,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.plot_detail_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = SgtPalette.Navy700,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.plot_detail_close), tint = SgtPalette.Gray600)
                }
            }
            HorizontalDivider(color = SgtPalette.Gray100)
            key(selection.plotId) {
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (selection) {
                        is Selection.Loading -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp, color = SgtPalette.Teal600)
                        is Selection.Failed -> Text(stringResource(R.string.plot_detail_failed), style = MaterialTheme.typography.bodyMedium, color = SgtPalette.Red600)
                        is Selection.Loaded -> {
                            val plot = selection.details.plot
                            listOfNotNull(
                                stringResource(R.string.plot_owner) to (selection.details.ownerName ?: stringResource(R.string.plot_owner_unknown)),
                                plot.owner?.let { stringResource(Formats.documentTypeName(it.type)) to it.number },
                                stringResource(R.string.plot_area) to stringResource(R.string.hectares, Formats.hectares(plot.perimeter.areaHectares)),
                                stringResource(R.string.plot_ubigeo) to plot.ubigeo,
                                Formats.dateTime(plot.registeredAt)?.let { stringResource(R.string.plot_registered_at) to it },
                                stringResource(R.string.plot_zone) to plot.utmZone.label,
                            ).forEach { (label, value) -> DetailRow(label, value) }
                            HorizontalDivider(color = SgtPalette.Gray100)
                            PerimeterVertices(plot.perimeter.points)
                        }
                    }
                }
            }
        }
    }
}
