package lat.soulware.sgt.plots.application

import lat.soulware.sgt.plots.domain.model.BoundingBox
import lat.soulware.sgt.plots.domain.model.LngLat
import lat.soulware.sgt.plots.domain.model.Perimeter
import lat.soulware.sgt.plots.domain.model.PlotFootprint
import lat.soulware.sgt.plots.domain.model.UtmZone
import lat.soulware.sgt.plots.domain.ports.PlotRegistry
import lat.soulware.sgt.plots.domain.services.OverlapDetector
import lat.soulware.sgt.plots.domain.services.UtmProjection
import lat.soulware.sgt.shared.domain.FailureReason
import lat.soulware.sgt.shared.domain.Outcome

/**
 * Looks at a drafted perimeter against the registered plots around it, before anything is sent:
 * which of them it looks like it crosses. Only a hint, as on the web: sgt measures the shared area
 * when the plot is registered and has the final say.
 */
class CheckCrossings(private val registry: PlotRegistry) {

    suspend operator fun invoke(perimeter: Perimeter, zone: UtmZone): CrossingCheck {
        val ring = UtmProjection.ringOf(perimeter, zone)
        return when (val around = registry.within(BoundingBox.around(ring))) {
            is Outcome.Failure -> CrossingCheck.Failed(ring, around.reason)
            is Outcome.Success -> {
                val nearby = around.value.plots
                CrossingCheck.Done(
                    ring = ring,
                    nearby = nearby,
                    crossedIds = nearby.filter { OverlapDetector.overlaps(ring, it.ring) }.map { it.id }.toSet(),
                )
            }
        }
    }
}

/** A drafted perimeter on the map, and the registered plots around it. */
sealed interface CrossingCheck {
    /** The perimeter on WGS 84, a closed ring. */
    val ring: List<LngLat>

    /**
     * @property nearby     the registered plots around the perimeter
     * @property crossedIds those it looks like it crosses
     */
    data class Done(
        override val ring: List<LngLat>,
        val nearby: List<PlotFootprint>,
        val crossedIds: Set<String>,
    ) : CrossingCheck {
        val crosses: Boolean get() = crossedIds.isNotEmpty()
    }

    /** The registered plots could not be read; the perimeter still shows. */
    data class Failed(override val ring: List<LngLat>, val reason: FailureReason) : CrossingCheck
}
