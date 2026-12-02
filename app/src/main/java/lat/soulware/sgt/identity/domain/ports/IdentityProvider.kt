package lat.soulware.sgt.identity.domain.ports

import lat.soulware.sgt.identity.domain.model.FieldAgent
import lat.soulware.sgt.identity.domain.model.SignInStep
import lat.soulware.sgt.shared.domain.Outcome

/**
 * Who signs the person in and knows who they are. The app never sees a password nor a token: it
 * opens staff's page, hands staff's answer on, and holds a session it cannot read.
 */
interface IdentityProvider {

    /** Starts a sign-in, answering with the page in staff to open first. */
    suspend fun startSignIn(): SignInStep

    /**
     * Hands on the answer staff sent to the app's deep link.
     *
     * @param callbackQuery the query string the deep link arrived with, as it came
     */
    suspend fun continueSignIn(callbackQuery: String): SignInStep

    /** @return the person signed in, or why there is none, such as their session having ended */
    suspend fun currentAgent(): Outcome<FieldAgent>

    /**
     * Ends the session.
     *
     * @return staff's page that ends the single sign-on too, to open in a browser tab; null when it
     *         could not be reached, the session here being over all the same
     */
    suspend fun signOut(): String?
}
