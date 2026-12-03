package lat.soulware.sgt.shell.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import lat.soulware.sgt.identity.application.IdentityService
import lat.soulware.sgt.identity.domain.model.FieldAgent
import lat.soulware.sgt.plots.application.RecentRegistrations
import lat.soulware.sgt.plots.domain.model.RegisteredPlot
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** The field agent and the plots they registered in this session. */
class HomeViewModel(
    identity: IdentityService,
    recent: RecentRegistrations,
) : ViewModel() {

    val uiState: StateFlow<HomeState> = combine(identity.agent, recent.registered) { agent, plots ->
        HomeState(agent, plots)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

}

data class HomeState(
    val agent: FieldAgent? = null,
    val registered: List<RegisteredPlot> = emptyList(),
)
