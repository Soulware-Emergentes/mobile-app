package lat.soulware.sgt.plots.application

import lat.soulware.sgt.beneficiaries.domain.model.LegalDocument
import lat.soulware.sgt.beneficiaries.domain.ports.BeneficiaryRegistry
import lat.soulware.sgt.plots.domain.model.BoundingBox
import lat.soulware.sgt.plots.domain.model.PlotsInView
import lat.soulware.sgt.plots.domain.model.RegisteredPlot
import lat.soulware.sgt.plots.domain.ports.PlotRegistry
import lat.soulware.sgt.shared.domain.Outcome
import lat.soulware.sgt.shared.domain.map

/**
 * Finds registered plots to look at, never to change: by the map's view, by id, or by their owner's
 * document, with the owner named as the beneficiary registry names them.
 */
class PlotLookup(
    private val registry: PlotRegistry,
    private val beneficiaries: BeneficiaryRegistry,
) {
    suspend fun inView(box: BoundingBox): Outcome<PlotsInView> = registry.within(box)

    suspend fun details(id: String): Outcome<PlotDetails> = when (val plot = registry.byId(id)) {
        is Outcome.Failure -> plot
        is Outcome.Success -> Outcome.Success(detailsOf(plot.value))
    }

    /** @return the plot `document`'s holder owns, null when they own none */
    suspend fun ofOwner(document: LegalDocument): Outcome<PlotDetails?> = when (val plot = registry.ofOwner(document)) {
        is Outcome.Failure -> plot
        is Outcome.Success -> Outcome.Success(plot.value?.let { detailsOf(it) })
    }

    /** Checks ownership for registration without asking the beneficiary registry again. */
    suspend fun hasPlot(document: LegalDocument): Outcome<Boolean> =
        registry.ofOwner(document).map { it != null }

    private suspend fun detailsOf(plot: RegisteredPlot): PlotDetails {
        // The owner's name is a courtesy: without the registry, the plot still shows.
        val ownerName = plot.owner?.let { owner ->
            (beneficiaries.holderOf(owner) as? Outcome.Success)?.value?.fullName
        }
        return PlotDetails(plot, ownerName)
    }
}

/** A registered plot, and its owner's name when the registry could give it. */
data class PlotDetails(val plot: RegisteredPlot, val ownerName: String?)
