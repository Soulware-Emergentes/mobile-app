package lat.soulware.sgt.identity.infrastructure

import lat.soulware.sgt.identity.domain.model.FieldAgent
import lat.soulware.sgt.identity.domain.model.SignInFailure
import lat.soulware.sgt.identity.domain.model.SignInStep
import lat.soulware.sgt.identity.domain.ports.IdentityProvider
import lat.soulware.sgt.shared.domain.Outcome
import lat.soulware.sgt.shared.domain.map
import lat.soulware.sgt.shared.infrastructure.http.SessionCookieJar
import lat.soulware.sgt.shared.infrastructure.http.envelope
import lat.soulware.sgt.shared.infrastructure.http.remoteCall
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import retrofit2.HttpException
import java.io.IOException

/**
 * Staff, reached through sgt's BFF, which holds the client secret and the person's tokens. The app
 * only carries the BFF's session cookie, which [SessionCookieJar] keeps.
 */
class BffIdentityProvider(
    private val api: BffIdentityApi,
    private val cookies: SessionCookieJar,
) : IdentityProvider {

    override suspend fun startSignIn(): SignInStep = step {
        // Whatever session the app held is over: a sign-in starts from scratch.
        cookies.clear()
        SignInStep.OpenInBrowser(api.startLogin(UI_LOCALES).authorizationUrl)
    }

    override suspend fun continueSignIn(callbackQuery: String): SignInStep = step {
        val next = api.handIn(CallbackRequest(callbackQuery)).next
        if (next != null) SignInStep.OpenInBrowser(next) else SignInStep.SignedIn
    }

    override suspend fun currentAgent(): Outcome<FieldAgent> = remoteCall { api.me() }.map(::agentOf)

    override suspend fun signOut(): String? {
        val outcome = remoteCall { api.logout(UI_LOCALES).endSessionUrl }
        cookies.clear()
        return (outcome as? Outcome.Success)?.value
    }

    private suspend fun step(call: suspend () -> SignInStep): SignInStep = try {
        call()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: IOException) {
        SignInStep.Failed(SignInFailure.OFFLINE)
    } catch (refused: HttpException) {
        val notAFieldAgent = refused.code() == 403 && refused.envelope()?.code == ACCESS_DENIED
        SignInStep.Failed(if (notAFieldAgent) SignInFailure.NOT_A_FIELD_AGENT else SignInFailure.FAILED)
    } catch (_: RuntimeException) {
        SignInStep.Failed(SignInFailure.FAILED)
    }

    private fun agentOf(me: MeResponse): FieldAgent = FieldAgent(
        id = me.idToken.text("sub") ?: me.accessToken.text("sub").orEmpty(),
        name = me.idToken.text("name") ?: me.idToken.text("preferred_username").orEmpty(),
        username = me.idToken.text("preferred_username"),
        roles = (me.accessToken["roles"] as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            .toSet(),
        sessionSecondsLeft = me.expiresIn,
    )

    private fun JsonObject.text(claim: String): String? = (this[claim] as? JsonPrimitive)?.contentOrNull

    private companion object {
        /** Staff's pages in Spanish, the language of the field. */
        const val UI_LOCALES = "es"

        /** What the BFF answers a sign-in staff refused for lacking the role with. */
        const val ACCESS_DENIED = "access-denied"
    }
}
