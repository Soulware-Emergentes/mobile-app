package lat.soulware.sgt.identity.infrastructure

import android.content.Context
import android.content.Intent
import android.net.Uri
import lat.soulware.sgt.identity.application.StaffAuthException
import lat.soulware.sgt.identity.application.StaffAuthFailure
import lat.soulware.sgt.identity.application.StaffAuthorization
import lat.soulware.sgt.identity.application.StaffResource
import lat.soulware.sgt.identity.domain.model.FieldAgent
import lat.soulware.sgt.identity.domain.ports.IdentityProvider
import lat.soulware.sgt.shared.domain.FailureReason
import lat.soulware.sgt.shared.domain.Outcome
import lat.soulware.sgt.shared.infrastructure.config.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import net.openid.appauth.AppAuthConfiguration
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.EndSessionRequest
import net.openid.appauth.EndSessionResponse
import net.openid.appauth.ResponseTypeValues
import net.openid.appauth.TokenResponse
import net.openid.appauth.connectivity.ConnectionBuilder
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okio.ByteString.Companion.decodeBase64
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class StaffIdentityProvider(
    context: Context,
    private val config: AppConfig,
    private val sessions: StaffSessionStore,
    private val now: () -> Long = System::currentTimeMillis,
) : IdentityProvider, StaffAuthorization<Intent> {
    private val issuer = config.issuer.toString().trimEnd('/')
    private val connection = ConnectionBuilder { uri ->
        if (!onStaffOrigin(uri)) throw IOException("Unexpected Staff endpoint")
        (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 60_000
            instanceFollowRedirects = false
        }
    }
    private val authorization = AuthorizationService(
        context.applicationContext,
        AppAuthConfiguration.Builder()
            .setConnectionBuilder(connection)
            .setSkipIssuerHttpsCheck(!config.issuer.isHttps)
            .build(),
    )
    private var discovery: AuthorizationServiceConfiguration? = null

    override suspend fun authorizationIntent(resource: StaffResource, silent: Boolean): Intent {
        val request = AuthorizationRequest.Builder(
            configuration(), config.clientId, ResponseTypeValues.CODE, Uri.parse(config.authRedirectUri),
        )
            .setScope("openid profile ${config.audience(resource)} act-as:field-agent")
            .setUiLocales("en")
            .apply { if (silent) setPrompt("none") }
            .build()
        return authorization.getAuthorizationRequestIntent(request)
    }

    override suspend fun acceptAuthorization(resource: StaffResource, result: Intent?) {
        if (result == null) throw StaffAuthException(StaffAuthFailure.CANCELLED)
        val response = AuthorizationResponse.fromIntent(result)
            ?: throw failureFrom(AuthorizationException.fromIntent(result))
        val request = response.request
        if (request.clientId != config.clientId || request.redirectUri.toString() != config.authRedirectUri ||
            config.audience(resource) !in request.scope.orEmpty().split(' ') ||
            !onStaffOrigin(request.configuration.tokenEndpoint)
        ) {
            throw StaffAuthException(StaffAuthFailure.FAILED)
        }

        val tokens = exchange(response)
        withContext(Dispatchers.IO) {
            val idToken = tokens.idToken ?: throw StaffAuthException(StaffAuthFailure.FAILED)
            val id = claims(idToken)
            val accessToken = tokens.accessToken ?: throw StaffAuthException(StaffAuthFailure.FAILED)
            val access = claims(accessToken)
            val subject = id.text("sub")
            val audience = config.audience(resource)
            val expiresAt = access.number("exp")?.times(1_000) ?: throw StaffAuthException(StaffAuthFailure.FAILED)
            if (subject.isNullOrBlank() || subject != access.text("sub") ||
                id.text("iss") != issuer || access.text("iss") != issuer ||
                config.clientId !in id.strings("aud") || access.strings("aud") != setOf(audience) ||
                access.text("token_use") != "user" || expiresAt <= now()
            ) {
                throw StaffAuthException(StaffAuthFailure.FAILED)
            }
            val roles = access.strings("roles")
            if (FieldAgent.FIELD_AGENT !in roles) throw StaffAuthException(StaffAuthFailure.DENIED)

            val grant = AccessGrant(accessToken, audience, expiresAt)
            when (resource) {
                StaffResource.SGT -> sessions.start(
                    StaffSession(
                        config.issuer.toString(), config.clientId, subject,
                        id.text("name") ?: id.text("preferred_username").orEmpty(), id.text("preferred_username"),
                        roles, idToken, grant,
                    ),
                )
                StaffResource.BENEFICIARIES -> if (!sessions.authorizeBeneficiaries(subject, grant)) {
                    throw StaffAuthException(StaffAuthFailure.DENIED)
                }
            }
        }
    }

    override suspend fun logoutIntent(): Intent {
        withContext(Dispatchers.IO) { sessions.clear() }
        // Staff confirms sign-out in the browser when the app identifies itself by client_id.
        val request = EndSessionRequest.Builder(configuration())
            .setPostLogoutRedirectUri(Uri.parse(config.logoutRedirectUri))
            .setUiLocales("en")
            .setAdditionalParameters(mapOf("client_id" to config.clientId))
            .build()
        return authorization.getEndSessionRequestIntent(request)
    }

    override fun logoutConfirmed(result: Intent?): Boolean =
        result?.let(EndSessionResponse::fromIntent) != null

    override suspend fun currentAgent(): Outcome<FieldAgent> = withContext(Dispatchers.IO) {
        sessions.agent()?.let { Outcome.Success(it) } ?: Outcome.Failure(FailureReason.SessionEnded)
    }

    override suspend fun clearSession() = withContext(Dispatchers.IO) { sessions.clear() }

    private suspend fun configuration(): AuthorizationServiceConfiguration {
        discovery?.let { return it }
        return suspendCancellableCoroutine<AuthorizationServiceConfiguration> { continuation ->
            AuthorizationServiceConfiguration.fetchFromIssuer(Uri.parse(issuer), { found, error ->
                val valid = found?.takeIf {
                    it.discoveryDoc?.issuer == issuer && onStaffOrigin(it.authorizationEndpoint) &&
                        onStaffOrigin(it.tokenEndpoint) && onStaffOrigin(it.endSessionEndpoint)
                }
                if (valid == null) continuation.resumeWithException(failureFrom(error))
                else continuation.resume(valid)
            }, connection)
        }.also { discovery = it }
    }

    private suspend fun exchange(response: AuthorizationResponse): TokenResponse =
        suspendCancellableCoroutine { continuation ->
            authorization.performTokenRequest(response.createTokenExchangeRequest()) { tokens, error ->
                if (tokens == null) continuation.resumeWithException(failureFrom(error))
                else continuation.resume(tokens)
            }
        }

    private fun onStaffOrigin(uri: Uri?): Boolean = uri?.toString()?.toHttpUrlOrNull()?.let { url ->
        url.scheme == config.issuer.scheme && url.host == config.issuer.host && url.port == config.issuer.port &&
            url.username.isEmpty() && url.password.isEmpty()
    } == true

    private fun claims(token: String): JsonObject {
        val payload = token.split('.').getOrNull(1)?.decodeBase64()?.utf8()
            ?: throw StaffAuthException(StaffAuthFailure.FAILED)
        return Json.parseToJsonElement(payload) as? JsonObject ?: throw StaffAuthException(StaffAuthFailure.FAILED)
    }

    private fun JsonObject.text(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.number(key: String) = (get(key) as? JsonPrimitive)?.longOrNull

    private fun JsonObject.strings(key: String): Set<String> = when (val claim = get(key)) {
        is JsonPrimitive -> setOfNotNull(claim.contentOrNull)
        is JsonArray -> claim.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.toSet()
        else -> emptySet()
    }

    private fun failureFrom(error: AuthorizationException?): StaffAuthException = StaffAuthException(
        when {
            error == AuthorizationException.GeneralErrors.USER_CANCELED_AUTH_FLOW -> StaffAuthFailure.CANCELLED
            error == AuthorizationException.GeneralErrors.NETWORK_ERROR -> StaffAuthFailure.OFFLINE
            error?.error == "access_denied" -> StaffAuthFailure.DENIED
            else -> StaffAuthFailure.FAILED
        },
    )

}
