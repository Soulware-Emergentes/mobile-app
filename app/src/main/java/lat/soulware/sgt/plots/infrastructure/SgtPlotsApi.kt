package lat.soulware.sgt.plots.infrastructure

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** sgt's plots API, through the BFF. */
interface SgtPlotsApi {

    @POST("api/sgt/plots")
    suspend fun register(@Body request: RegisterPlotRequest): PlotResponse

    @GET("api/sgt/plots/{plotId}")
    suspend fun byId(@Path("plotId") plotId: String): PlotResponse

    @GET("api/sgt/plots/owner")
    suspend fun ofOwner(
        @Query("documentType") documentType: String,
        @Query("documentNumber") documentNumber: String,
    ): PlotResponse

    /** @param bbox west,south,east,north in degrees */
    @GET("api/sgt/plots/within")
    suspend fun within(@Query("bbox") bbox: String): PlotFeatureCollection
}

@Serializable
data class VertexDto(val easting: Double, val northing: Double)

@Serializable
data class RegisterPlotRequest(
    val ownerDocumentType: String,
    val ownerDocumentNumber: String,
    val utmZone: String,
    val boundary: List<VertexDto>,
)

@Serializable
data class PlotResponse(
    val id: String,
    val ownerDocumentType: String? = null,
    val ownerDocumentNumber: String? = null,
    val ubigeo: String = "",
    val utmZone: String,
    val boundary: List<VertexDto> = emptyList(),
    val registrationDate: String? = null,
)

/** The plots a map view shows, as GeoJSON on WGS 84. */
@Serializable
data class PlotFeatureCollection(
    val features: List<PlotFeature> = emptyList(),
    val truncated: Boolean = false,
)

@Serializable
data class PlotFeature(
    val id: String,
    val geometry: PolygonGeometry,
    val properties: PlotProperties? = null,
)

/** @property coordinates the polygon's one ring, as positions of longitude and latitude, closed */
@Serializable
data class PolygonGeometry(val coordinates: List<List<List<Double>>>)

@Serializable
data class PlotProperties(val ubigeo: String? = null)
