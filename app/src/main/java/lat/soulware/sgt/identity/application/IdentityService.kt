package lat.soulware.sgt.identity.application

import lat.soulware.sgt.identity.domain.model.FieldAgent
import lat.soulware.sgt.identity.domain.ports.IdentityProvider
import lat.soulware.sgt.shared.domain.FailureReason
import lat.soulware.sgt.shared.domain.Outcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Signs field agents in and out, and remembers who is signed in for the screens that greet them.
 * Someone staff lets in without the field agent role is turned away: the app is only for them.
 */
class IdentityService(private val identityProvider: IdentityProvider) {

    private val signedIn = MutableStateFlow<FieldAgent?>(null)

    /** The field agent signed in, null before anyone is or once they sign out. */
    val agent: StateFlow<FieldAgent?> = signedIn.asStateFlow()

    /**
     * @return the field agent signed in, from the backend, or why there is none: [FailureReason.NotAllowed]
     *         for someone signed in who is no field agent, whose session is ended at once
     */
    suspend fun resolveAgent(): Outcome<FieldAgent> {
        val outcome = identityProvider.currentAgent()
        if (outcome is Outcome.Success && !outcome.value.mayRegisterPlots) {
            signOut()
            return Outcome.Failure(FailureReason.NotAllowed)
        }
        signedIn.value = (outcome as? Outcome.Success)?.value
        return outcome
    }

    suspend fun signOut() {
        signedIn.value = null
        identityProvider.clearSession()
    }

    /** Forgets who was signed in, once the backend says the session has ended. */
    fun forget() {
        signedIn.value = null
    }
}
