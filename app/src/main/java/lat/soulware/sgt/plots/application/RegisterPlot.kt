package lat.soulware.sgt.plots.application

import lat.soulware.sgt.plots.domain.model.NewPlot
import lat.soulware.sgt.plots.domain.model.RegisteredPlot
import lat.soulware.sgt.plots.domain.model.RegistrationResult
import lat.soulware.sgt.plots.domain.ports.PlotRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Sends a drafted plot to sgt, which validates it and has the final say. Until sgt confirms it, the
 * plot is a draft held on the phone only; once it does, it joins the plots registered this session.
 */
class RegisterPlot(
    private val registry: PlotRegistry,
    private val recent: RecentRegistrations,
) {
    suspend operator fun invoke(plot: NewPlot): RegistrationResult =
        registry.register(plot).also { result ->
            if (result is RegistrationResult.Registered) {
                recent.add(result.plot)
            }
        }
}

/**
 * The plots this field agent registered since signing in, most recent first, which the home screen
 * follows up on. Held in memory: sgt keeps the plots themselves.
 */
class RecentRegistrations {
    private val plots = MutableStateFlow<List<RegisteredPlot>>(emptyList())

    val registered: StateFlow<List<RegisteredPlot>> = plots.asStateFlow()

    fun add(plot: RegisteredPlot) {
        plots.update { listOf(plot) + it.filterNot { kept -> kept.id == plot.id } }
    }

    fun clear() {
        plots.value = emptyList()
    }
}
