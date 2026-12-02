package lat.soulware.sgt.identity.infrastructure

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/** The BFF's login endpoints for the mobile application, and who is signed in. */
interface BffIdentityApi {

    @POST("bff/mobile/login")
    suspend fun startLogin(@Query("ui_locales") uiLocales: String): StartLoginResponse

    @POST("bff/mobile/callback")
    suspend fun handIn(@Body request: CallbackRequest): CallbackResponse

    @GET("bff/me")
    suspend fun me(): MeResponse

    @POST("bff/mobile/logout")
    suspend fun logout(@Query("ui_locales") uiLocales: String): LogoutResponse
}

@Serializable
data class StartLoginResponse(val authorizationUrl: String)

/** @property query the query string staff sent to the app's deep link */
@Serializable
data class CallbackRequest(val query: String)

/** @property next the next page in staff to open, null once the person is signed in */
@Serializable
data class CallbackResponse(val next: String? = null)

/**
 * The claims of the person's ID and sgt access tokens, as the BFF reads them out.
 *
 * @property expiresIn the seconds the login has left
 */
@Serializable
data class MeResponse(
    val idToken: JsonObject = JsonObject(emptyMap()),
    val accessToken: JsonObject = JsonObject(emptyMap()),
    val expiresIn: Long = 0,
)

@Serializable
data class LogoutResponse(val endSessionUrl: String)
