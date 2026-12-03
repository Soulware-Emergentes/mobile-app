package lat.soulware.sgt.plots.presentation.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import lat.soulware.sgt.beneficiaries.domain.model.LegalDocument
import lat.soulware.sgt.beneficiaries.domain.model.LegalDocumentType
import lat.soulware.sgt.plots.application.PlotDetails
import lat.soulware.sgt.plots.application.PlotLookup
import lat.soulware.sgt.plots.domain.model.BoundingBox
import lat.soulware.sgt.plots.domain.model.LngLat
import lat.soulware.sgt.plots.domain.model.PlotFootprint
import lat.soulware.sgt.plots.domain.services.UtmProjection
import lat.soulware.sgt.shared.domain.Outcome
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Loads plots by map cell and opens their details when tapped or found by document. */
class PlotsMapViewModel(private val lookup: PlotLookup) : ViewModel() {

    private val state = MutableStateFlow(PlotsMapState())
    val uiState: StateFlow<PlotsMapState> = state.asStateFlow()

    private var viewJob: Job? = null
    private var selectionJob: Job? = null
    private val loadedCells = LoadedPlotCells()
    private var lastViewport: Pair<BoundingBox, Double>? = null
    private var lastRegisteredId: String? = null

    fun onViewIdle(box: BoundingBox, zoom: Double) {
        lastViewport = box to zoom
        viewJob?.cancel()
        val cells = cellsAround(box, zoom)
        val pending = loadedCells.missing(cells)
        showLoaded(cells, loading = pending.isNotEmpty())
        if (pending.isEmpty()) return

        viewJob = viewModelScope.launch {
            delay(SETTLE_MS)
            var failed = false
            for (batch in pending.chunked(PARALLEL_REQUESTS)) {
                coroutineScope {
                    batch.forEach { cell ->
                        launch {
                            when (val inView = lookup.inView(cell.bounds())) {
                                is Outcome.Success -> {
                                    loadedCells.store(cell, inView.value)
                                    showLoaded(cells, loading = true)
                                }
                                is Outcome.Failure -> failed = true
                            }
                        }
                    }
                }
            }
            showLoaded(cells, loading = false, failed = failed)
        }
    }

    fun refreshAfterRegistration(plotId: String?) {
        if (plotId == null || plotId == lastRegisteredId) return
        lastRegisteredId = plotId
        loadedCells.clear()
        lastViewport?.let { (box, zoom) -> onViewIdle(box, zoom) }
    }

    private fun showLoaded(cells: List<PlotCell>, loading: Boolean, failed: Boolean = false) {
        val loaded = loadedCells.snapshot(cells)
        val status = when {
            failed -> ViewStatus.FAILED
            loading -> ViewStatus.LOADING
            loaded.truncated -> ViewStatus.TRUNCATED
            else -> ViewStatus.SHOWN
        }
        state.update { it.copy(plots = loaded.plots, view = status) }
    }

    /** Shows a plot's details, and moves the map to it when `focus` is on. */
    fun select(plotId: String, focus: Boolean = false) {
        selectionJob?.cancel()
        state.update { it.copy(selection = Selection.Loading(plotId), focus = null, search = SearchStatus.IDLE) }
        selectionJob = viewModelScope.launch {
            val details = lookup.details(plotId)
            state.update { current ->
                when (details) {
                    is Outcome.Success -> current.selectedAndFocused(details.value, focus)
                    is Outcome.Failure -> current.copy(selection = Selection.Failed(plotId))
                }
            }
        }
    }

    fun dismissSelection() {
        selectionJob?.cancel()
        state.update { it.copy(selection = null, focus = null, search = SearchStatus.IDLE) }
    }

    fun onSearchTypeChange(type: LegalDocumentType) = state.update {
        it.copy(searchType = type, searchNumber = it.searchNumber.take(type.maxLength), search = SearchStatus.IDLE)
    }

    fun onSearchNumberChange(number: String) = state.update { it.copy(searchNumber = number, search = SearchStatus.IDLE) }

    /** Finds the plot the holder of the document entered owns, and moves the map to it. */
    fun search() {
        val document = LegalDocument(state.value.searchType, state.value.searchNumber)
        if (!document.isComplete) {
            state.update { it.copy(search = SearchStatus.FORMAT) }
            return
        }
        state.update { it.copy(search = SearchStatus.SEARCHING, selection = null, focus = null) }
        selectionJob?.cancel()
        selectionJob = viewModelScope.launch {
            val found = lookup.ofOwner(document)
            state.update { current ->
                if (current.searchType != document.type || current.searchNumber != document.number) current
                else when (found) {
                    is Outcome.Success -> found.value
                        ?.let { current.selectedAndFocused(it, focus = true).copy(search = SearchStatus.IDLE) }
                        ?: current.copy(search = SearchStatus.NOT_FOUND)
                    is Outcome.Failure -> current.copy(search = SearchStatus.FAILED)
                }
            }
        }
    }

    private fun PlotsMapState.selectedAndFocused(details: PlotDetails, focus: Boolean): PlotsMapState {
        val ring = UtmProjection.ringOf(details.plot.perimeter, details.plot.utmZone)
        return copy(
            selection = Selection.Loaded(details, PlotFootprint(details.plot.id, details.plot.ubigeo, ring)),
            focus = if (focus) ring else this.focus,
            focusRequest = if (focus) focusRequest + 1 else focusRequest,
        )
    }

    private companion object {
        const val SETTLE_MS = 250L
        const val PARALLEL_REQUESTS = 6
    }
}

enum class ViewStatus { IDLE, LOADING, SHOWN, TRUNCATED, FAILED }

enum class SearchStatus { IDLE, FORMAT, SEARCHING, NOT_FOUND, FAILED }

sealed interface Selection {
    val plotId: String

    data class Loading(override val plotId: String) : Selection
    data class Loaded(val details: PlotDetails, val footprint: PlotFootprint) : Selection {
        override val plotId: String get() = details.plot.id
    }
    data class Failed(override val plotId: String) : Selection
}

/**
 * @property focus        points the map fits when [focusRequest] changes
 */
data class PlotsMapState(
    val plots: List<PlotFootprint> = emptyList(),
    val view: ViewStatus = ViewStatus.IDLE,
    val selection: Selection? = null,
    val searchType: LegalDocumentType = LegalDocumentType.DNI,
    val searchNumber: String = "",
    val search: SearchStatus = SearchStatus.IDLE,
    val focus: List<LngLat>? = null,
    val focusRequest: Int = 0,
) {
    /** The selected plot is drawn even when its map cell has yet to load. */
    val drawn: List<PlotFootprint>
        get() = (listOfNotNull((selection as? Selection.Loaded)?.footprint) + plots).distinctBy { it.id }
}
