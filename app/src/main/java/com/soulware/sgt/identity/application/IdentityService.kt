package com.soulware.sgt.identity.application

import com.soulware.sgt.identity.domain.model.FieldAgent
import com.soulware.sgt.identity.domain.model.SignInFailure
import com.soulware.sgt.identity.domain.model.SignInStep
import com.soulware.sgt.identity.domain.ports.IdentityProvider
import com.soulware.sgt.shared.domain.FailureReason
import com.soulware.sgt.shared.domain.Outcome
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

    suspend fun startSignIn(): SignInStep = identityProvider.startSignIn()

    /** Hands staff's answer on; once signed in, checks the person is a field agent. */
    suspend fun continueSignIn(callbackQuery: String): SignInStep =
        when (val step = identityProvider.continueSignIn(callbackQuery)) {
            is SignInStep.SignedIn -> when (val agent = resolveAgent()) {
                is Outcome.Success -> step
                is Outcome.Failure -> SignInStep.Failed(
                    when (agent.reason) {
                        FailureReason.NotAllowed -> SignInFailure.NOT_A_FIELD_AGENT
                        FailureReason.Offline -> SignInFailure.OFFLINE
                        else -> SignInFailure.FAILED
                    },
                )
            }
            else -> step
        }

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

    /** @return staff's page ending the single sign-on, to open in a browser tab, if it could be reached */
    suspend fun signOut(): String? {
        signedIn.value = null
        return identityProvider.signOut()
    }

    /** Forgets who was signed in, once the backend says the session has ended. */
    fun forget() {
        signedIn.value = null
    }
}
