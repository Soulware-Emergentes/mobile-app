package lat.soulware.sgt.plots.domain.model

import lat.soulware.sgt.beneficiaries.domain.model.LegalDocument
import lat.soulware.sgt.shared.domain.FailureReason

/** A surveyed plot about to be registered to its beneficiary; sgt works out its district itself. */
data class NewPlot(val owner: LegalDocument, val utmZone: UtmZone, val perimeter: Perimeter)

/**
 * A plot sgt holds.
 *
 * @property ubigeo         the district it lies in
 * @property registeredAt   when it was registered, as sgt writes it (ISO 8601, local time)
 */
data class RegisteredPlot(
    val id: String,
    val owner: LegalDocument?,
    val ubigeo: String,
    val utmZone: UtmZone,
    val perimeter: Perimeter,
    val registeredAt: String?,
)

/** A registered plot as a map draws it: its footprint on WGS 84, the ring closed. */
data class PlotFootprint(val id: String, val ubigeo: String?, val ring: List<LngLat>)

/** The registered plots a map view shows, and whether more touch it than sgt answered at once. */
data class PlotsInView(val plots: List<PlotFootprint>, val truncated: Boolean)

/** How registering a plot came out: sgt validates it, and has the final say on overlaps. */
sealed interface RegistrationResult {
    data class Registered(val plot: RegisteredPlot) : RegistrationResult

    /** sgt refused it for sharing ground with registered plots, which it names. */
    data class Overlapping(val plotIds: List<String>) : RegistrationResult

    data object BeneficiaryAlreadyHasPlot : RegistrationResult

    data class Failed(val reason: FailureReason) : RegistrationResult
}
