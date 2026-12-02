package lat.soulware.sgt.plots.presentation.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import lat.soulware.sgt.beneficiaries.domain.model.LegalDocument
import lat.soulware.sgt.beneficiaries.domain.model.LegalDocumentType
import lat.soulware.sgt.plots.application.CheckCrossings
import lat.soulware.sgt.plots.application.CrossingCheck
import lat.soulware.sgt.plots.application.LoadStationFile
import lat.soulware.sgt.plots.application.PlotDetails
import lat.soulware.sgt.plots.application.PlotLookup
import lat.soulware.sgt.plots.application.StationFileLoad
import lat.soulware.sgt.plots.domain.model.BoundingBox
import lat.soulware.sgt.plots.domain.model.LngLat
import lat.soulware.sgt.plots.domain.model.PlotFootprint
import lat.soulware.sgt.plots.domain.model.StationFile
import lat.soulware.sgt.plots.domain.model.UtmZone
import lat.soulware.sgt.plots.domain.services.UtmProjection
import lat.soulware.sgt.shared.domain.Outcome
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The map of registered plots: to look at, never to change. It loads the plots of the view as the
 * person moves it, shows one's details when tapped or found by its owner's document, and draws a
 * total station file over them without registering anything.
 */
class PlotsMapViewModel(
    private val lookup: PlotLookup,
    private val loadStationFile: LoadStationFile,
    private val checkCrossings: CheckCrossings,
) : ViewModel() {

    private val state = MutableStateFlow(PlotsMapState())
    val uiState: StateFlow<PlotsMapState> = state.asStateFlow()

    private var viewJob: Job? = null
    private var selectionJob: Job? = null

    fun onViewIdle(box: BoundingBox, zoom: Double) {
        viewJob?.cancel()
        if (zoom < MIN_ZOOM) {
            state.update { it.copy(view = ViewStatus.ZOOM_IN) }
            return
        }
        state.update { it.copy(view = ViewStatus.LOADING) }
        viewJob = viewModelScope.launch {
            when (val inView = lookup.inView(box)) {
                is Outcome.Success -> state.update {
                    it.copy(plots = inView.value.plots, view = if (inView.value.truncated) ViewStatus.TRUNCATED else ViewStatus.SHOWN)
                }
                is Outcome.Failure -> state.update { it.copy(view = ViewStatus.FAILED) }
            }
        }
    }

    /** Shows a plot's details, and moves the map to it when `focus` is on. */
    fun select(plotId: String, focus: Boolean = false) {
        selectionJob?.cancel()
        state.update { it.copy(selection = Selection.Loading(plotId)) }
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

    fun dismissSelection() = state.update { it.copy(selection = null) }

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
        state.update { it.copy(search = SearchStatus.SEARCHING) }
        selectionJob?.cancel()
        selectionJob = viewModelScope.launch {
            val found = lookup.ofOwner(document)
            state.update { current ->
                when (found) {
                    is Outcome.Success -> found.value
                        ?.let { current.selectedAndFocused(it, focus = true).copy(search = SearchStatus.IDLE) }
                        ?: current.copy(search = SearchStatus.NOT_FOUND)
                    is Outcome.Failure -> current.copy(search = SearchStatus.FAILED)
                }
            }
        }
    }

    /** Draws a total station file on the map, against the registered plots around it, registering nothing. */
    fun preview(reference: String) {
        state.update { it.copy(preview = PreviewState.Loading, selection = null) }
        viewModelScope.launch {
            when (val load = loadStationFile(reference)) {
                is StationFileLoad.Loaded -> {
                    val check = checkCrossings(load.file.perimeter, UtmZone.DEFAULT)
                    state.update {
                        it.copy(
                            preview = PreviewState.Shown(load.file, check),
                            focus = check.ring,
                            focusRequest = it.focusRequest + 1,
                        )
                    }
                }
                else -> state.update { it.copy(preview = PreviewState.Rejected(load)) }
            }
        }
    }

    fun clearPreview() = state.update { it.copy(preview = null) }

    private fun PlotsMapState.selectedAndFocused(details: PlotDetails, focus: Boolean): PlotsMapState {
        val ring = UtmProjection.ringOf(details.plot.perimeter, details.plot.utmZone)
        return copy(
            selection = Selection.Loaded(details, PlotFootprint(details.plot.id, details.plot.ubigeo, ring)),
            focus = if (focus) ring else this.focus,
            focusRequest = if (focus) focusRequest + 1 else focusRequest,
        )
    }

    private companion object {
        /** Below this zoom a view spans too many plots to ask sgt for: the map asks to zoom in. */
        const val MIN_ZOOM = 12.0
    }
}

enum class ViewStatus { IDLE, ZOOM_IN, LOADING, SHOWN, TRUNCATED, FAILED }

enum class SearchStatus { IDLE, FORMAT, SEARCHING, NOT_FOUND, FAILED }

sealed interface Selection {
    val plotId: String

    data class Loading(override val plotId: String) : Selection
    data class Loaded(val details: PlotDetails, val footprint: PlotFootprint) : Selection {
        override val plotId: String get() = details.plot.id
    }
    data class Failed(override val plotId: String) : Selection
}

sealed interface PreviewState {
    data object Loading : PreviewState
    data class Shown(val file: StationFile, val check: CrossingCheck) : PreviewState
    data class Rejected(val load: StationFileLoad) : PreviewState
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
    val preview: PreviewState? = null,
    val focus: List<LngLat>? = null,
    val focusRequest: Int = 0,
) {
    /** The registered plots to draw: those of the view, the one selected, and those around a preview. */
    val drawn: List<PlotFootprint>
        get() {
            val selected = (selection as? Selection.Loaded)?.footprint
            val aroundPreview = ((preview as? PreviewState.Shown)?.check as? CrossingCheck.Done)?.nearby.orEmpty()
            return (plots + listOfNotNull(selected) + aroundPreview).distinctBy { it.id }
        }

    val crossedIds: Set<String>
        get() = ((preview as? PreviewState.Shown)?.check as? CrossingCheck.Done)?.crossedIds.orEmpty()
}
