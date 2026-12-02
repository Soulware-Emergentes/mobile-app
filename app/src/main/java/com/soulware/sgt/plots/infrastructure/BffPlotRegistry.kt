package com.soulware.sgt.plots.infrastructure

import com.soulware.sgt.beneficiaries.domain.model.LegalDocument
import com.soulware.sgt.beneficiaries.domain.model.LegalDocumentType
import com.soulware.sgt.plots.domain.model.BoundingBox
import com.soulware.sgt.plots.domain.model.LngLat
import com.soulware.sgt.plots.domain.model.NewPlot
import com.soulware.sgt.plots.domain.model.Perimeter
import com.soulware.sgt.plots.domain.model.PlotFootprint
import com.soulware.sgt.plots.domain.model.PlotsInView
import com.soulware.sgt.plots.domain.model.RegisteredPlot
import com.soulware.sgt.plots.domain.model.RegistrationResult
import com.soulware.sgt.plots.domain.model.SurveyPoint
import com.soulware.sgt.plots.domain.model.UtmZone
import com.soulware.sgt.plots.domain.ports.PlotRegistry
import com.soulware.sgt.shared.domain.FailureReason
import com.soulware.sgt.shared.domain.Outcome
import com.soulware.sgt.shared.domain.map
import com.soulware.sgt.shared.infrastructure.http.envelope
import com.soulware.sgt.shared.infrastructure.http.reason
import com.soulware.sgt.shared.infrastructure.http.remoteCall
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import retrofit2.HttpException
import java.io.IOException

/** sgt's register of plots, reached through the BFF. */
class BffPlotRegistry(private val api: SgtPlotsApi) : PlotRegistry {

    override suspend fun register(plot: NewPlot): RegistrationResult = try {
        RegistrationResult.Registered(toPlot(api.register(toRequest(plot))))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: IOException) {
        RegistrationResult.Failed(FailureReason.Offline)
    } catch (refused: HttpException) {
        val envelope = refused.envelope()
        if (envelope?.code == OVERLAPPING_PLOT) {
            val overlapped = (envelope.details?.get(OVERLAPPING_PLOTS) as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            RegistrationResult.Overlapping(overlapped)
        } else {
            RegistrationResult.Failed(refused.reason(envelope))
        }
    } catch (_: SerializationException) {
        RegistrationResult.Failed(FailureReason.Unexpected)
    }

    override suspend fun byId(id: String): Outcome<RegisteredPlot> = remoteCall { api.byId(id) }.map(::toPlot)

    override suspend fun ofOwner(document: LegalDocument): Outcome<RegisteredPlot?> =
        remoteCall(
            // sgt answers 404 when the holder owns no plot, which is an answer and no failure.
            onRefused = { refused -> if (refused.code() == 404) Outcome.Success(null) else null },
        ) { toPlot(api.ofOwner(document.type.name, document.number)) }

    override suspend fun within(box: BoundingBox): Outcome<PlotsInView> =
        remoteCall { api.within(box.asQuery()) }.map { collection ->
            PlotsInView(
                plots = collection.features.map { feature ->
                    PlotFootprint(
                        id = feature.id,
                        ubigeo = feature.properties?.ubigeo,
                        ring = feature.geometry.coordinates.firstOrNull().orEmpty()
                            .filter { it.size >= 2 }
                            .map { (longitude, latitude) -> LngLat(longitude, latitude) },
                    )
                },
                truncated = collection.truncated,
            )
        }

    private fun toRequest(plot: NewPlot) = RegisterPlotRequest(
        ownerDocumentType = plot.owner.type.name,
        ownerDocumentNumber = plot.owner.number,
        utmZone = plot.utmZone.name,
        boundary = plot.perimeter.points.map { VertexDto(it.easting, it.northing) },
    )

    private fun toPlot(response: PlotResponse) = RegisteredPlot(
        id = response.id,
        owner = documentOf(response.ownerDocumentType, response.ownerDocumentNumber),
        ubigeo = response.ubigeo,
        utmZone = UtmZone.entries.firstOrNull { it.name == response.utmZone } ?: UtmZone.DEFAULT,
        perimeter = Perimeter(response.boundary.map { SurveyPoint(it.easting, it.northing) }),
        registeredAt = response.registrationDate,
    )

    private fun documentOf(type: String?, number: String?): LegalDocument? {
        val documentType = LegalDocumentType.entries.firstOrNull { it.name == type } ?: return null
        return number?.let { LegalDocument(documentType, it) }
    }

    private companion object {
        /** What sgt answers a plot it refuses for overlapping registered ones with. */
        const val OVERLAPPING_PLOT = "error.plots.overlapping-plot"
        const val OVERLAPPING_PLOTS = "overlappingPlots"
    }
}
