package lat.soulware.sgt.shared.infrastructure.http

import lat.soulware.sgt.BuildConfig
import lat.soulware.sgt.identity.application.StaffResource
import lat.soulware.sgt.identity.infrastructure.ApiSession
import lat.soulware.sgt.identity.infrastructure.StaffSessionStore
import lat.soulware.sgt.shared.domain.SessionEvents
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

/** The basemap uses its own client and sends only these public headers. */
internal fun publicHttp(): OkHttpClient = OkHttpClient.Builder()
    .addInterceptor { chain ->
        chain.proceed(
            chain.request().newBuilder()
                .header("User-Agent", "SGT-Android/${BuildConfig.VERSION_NAME} (lat.soulware.sgt)")
                .header("Accept-Language", "es-PE,es;q=0.9")
                .build(),
        )
    }
    .connectTimeout(30, TimeUnit.SECONDS)
    .readTimeout(60, TimeUnit.SECONDS)
    .build()

internal fun resourceRetrofit(
    baseUrl: HttpUrl,
    resource: StaffResource,
    sessions: StaffSessionStore,
    sessionEvents: SessionEvents,
): Retrofit {
    val http = publicHttp().newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .addInterceptor(ResourceBearer(baseUrl, resource, sessions, sessionEvents))
        .build()
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }
    return Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(http)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}

internal class ResourceBearer(
    private val origin: HttpUrl,
    private val resource: StaffResource,
    private val sessions: StaffSessionStore,
    private val sessionEvents: SessionEvents,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url
        if (url.scheme != origin.scheme || url.host != origin.host || url.port != origin.port ||
            url.username.isNotEmpty() || url.password.isNotEmpty()
        ) {
            throw IOException("Unexpected API origin")
        }

        val access = sessions.authorization(resource)
        val grant = access.grant
        if (grant == null) {
            invalidate(access)
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(401)
                .message("Authorization required")
                .body(ByteArray(0).toResponseBody())
                .build()
        }

        return chain.proceed(
            request.newBuilder()
                .header("Accept", "application/json")
                .header("Authorization", "Bearer ${grant.token}")
                .build(),
        )
            .also { if (it.code == 401) invalidate(access) }
    }

    private fun invalidate(access: ApiSession) {
        if (sessions.invalidate(access.resource, access.session)) sessionEvents.reportEnded()
    }
}
