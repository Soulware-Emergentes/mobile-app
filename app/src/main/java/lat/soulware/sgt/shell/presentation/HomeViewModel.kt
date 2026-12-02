package lat.soulware.sgt.shell.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import lat.soulware.sgt.identity.application.IdentityService
import lat.soulware.sgt.identity.domain.model.FieldAgent
import lat.soulware.sgt.plots.application.RecentRegistrations
import lat.soulware.sgt.plots.domain.model.RegisteredPlot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The home screen: who is signed in, the plots they registered this session, and signing out. */
class HomeViewModel(
    private val identity: IdentityService,
    private val recent: RecentRegistrations,
) : ViewModel() {

    private val signingOut = MutableStateFlow<SignOut>(SignOut.Idle)

    val uiState: StateFlow<HomeState> = combine(identity.agent, recent.registered, signingOut) { agent, plots, signOut ->
        HomeState(agent, plots, signOut)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    init {
        // Back on the home screen after the app was closed, the agent is looked up again.
        if (identity.agent.value == null) {
            viewModelScope.launch { identity.resolveAgent() }
        }
    }

    fun signOut() {
        if (signingOut.value != SignOut.Idle) return
        signingOut.value = SignOut.InProgress
        viewModelScope.launch {
            val endSessionUrl = identity.signOut()
            recent.clear()
            signingOut.value = SignOut.Done(endSessionUrl)
        }
    }
}

sealed interface SignOut {
    data object Idle : SignOut
    data object InProgress : SignOut

    /** @property endSessionUrl staff's page ending the single sign-on too, to open, if it could be reached */
    data class Done(val endSessionUrl: String?) : SignOut
}

data class HomeState(
    val agent: FieldAgent? = null,
    val registered: List<RegisteredPlot> = emptyList(),
    val signOut: SignOut = SignOut.Idle,
)
