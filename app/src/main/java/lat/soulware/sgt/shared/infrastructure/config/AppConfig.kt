package lat.soulware.sgt.shared.infrastructure.config

import lat.soulware.sgt.BuildConfig
import lat.soulware.sgt.identity.application.StaffResource
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URI

/** Public build settings. Staff issues the credentials at runtime. */
class AppConfig(
    val issuer: HttpUrl,
    val clientId: String,
    val authRedirectUri: String,
    val logoutRedirectUri: String,
    val sgtApi: HttpUrl,
    val sgtAudience: String,
    val beneficiariesApi: HttpUrl,
    val beneficiariesAudience: String,
    val mapTilesUrl: String,
) {
    internal fun audience(resource: StaffResource): String = when (resource) {
        StaffResource.SGT -> sgtAudience
        StaffResource.BENEFICIARIES -> beneficiariesAudience
    }

    companion object {
        fun fromBuild(): AppConfig = AppConfig(
            issuer = serviceUrl("SGT_STAFF_ISSUER", BuildConfig.STAFF_ISSUER),
            clientId = BuildConfig.STAFF_CLIENT_ID,
            authRedirectUri = BuildConfig.AUTH_REDIRECT_URI,
            logoutRedirectUri = BuildConfig.LOGOUT_REDIRECT_URI,
            sgtApi = serviceUrl("SGT_API_URL", BuildConfig.SGT_API_URL),
            sgtAudience = BuildConfig.SGT_API_AUDIENCE,
            beneficiariesApi = serviceUrl("SGT_BENEFICIARIOS_API_URL", BuildConfig.BENEFICIARIOS_API_URL),
            beneficiariesAudience = BuildConfig.BENEFICIARIOS_API_AUDIENCE,
            mapTilesUrl = BuildConfig.MAP_TILES_URL.also { url ->
                endpointUrl("SGT_MAP_TILES_URL", url.replace("{z}", "0").replace("{x}", "0").replace("{y}", "0"))
            },
        )

        private fun serviceUrl(name: String, value: String): HttpUrl = endpointUrl(name, value).also {
            require(it.encodedPath == "/" && it.query == null) { "$name must be a service origin" }
        }

        private fun endpointUrl(name: String, value: String): HttpUrl {
            val url = requireNotNull(value.toHttpUrlOrNull()) { "$name must be an HTTP(S) URL" }
            require(URI.create(value).rawUserInfo == null && url.fragment == null) {
                "$name must not include credentials or a fragment"
            }
            require(url.isHttps || BuildConfig.DEBUG && url.host in setOf("localhost", "10.0.2.2")) {
                "$name requires HTTPS outside local Android debug builds"
            }
            return url
        }
    }
}
