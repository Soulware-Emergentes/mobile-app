package lat.soulware.sgt.identity.presentation

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import lat.soulware.sgt.identity.application.IdentityService
import lat.soulware.sgt.identity.application.StaffAuthException
import lat.soulware.sgt.identity.application.StaffAuthFailure
import lat.soulware.sgt.identity.application.StaffAuthorization
import lat.soulware.sgt.identity.application.StaffResource
import lat.soulware.sgt.shared.domain.FailureReason
import lat.soulware.sgt.shared.domain.Outcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

internal enum class SignInPhase { IDLE, OPENING, IN_BROWSER, COMPLETING }

enum class SignInNotice {
    NOT_A_FIELD_AGENT, OFFLINE, FAILED, CANCELLED, NO_BROWSER, SESSION_ENDED, SIGNED_OUT, SIGN_OUT_UNCONFIRMED,
}

internal data class SignInUiState(
    val phase: SignInPhase = SignInPhase.IDLE,
    val notice: SignInNotice? = null,
)

internal data class BeneficiaryAuthorizationState(
    val busy: Boolean = false,
    val error: StaffAuthFailure? = null,
    val revision: Int = 0,
)

internal sealed interface StaffAuthEvent {
    data class OpenBrowser(val intent: Intent) : StaffAuthEvent
    data object SignedIn : StaffAuthEvent
    data class SignedOut(val staffConfirmed: Boolean) : StaffAuthEvent
}

/** Owns the active browser operation across navigation and activity recreation. */
internal class StaffAuthViewModel(
    private val staff: StaffAuthorization<Intent>,
    private val identity: IdentityService,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private enum class Operation { SIGN_IN, INITIAL_BENEFICIARIES, REAUTHORIZE_BENEFICIARIES, SIGN_OUT }

    private var active = Operation.entries.firstOrNull { it.name == savedState.get<String>(BROWSER_OPERATION) }
    private var awaitingBrowser = active != null

    private val signInState = MutableStateFlow(SignInUiState(
        phase = when (active) {
            Operation.SIGN_IN -> SignInPhase.IN_BROWSER
            Operation.INITIAL_BENEFICIARIES -> SignInPhase.COMPLETING
            else -> SignInPhase.IDLE
        },
    ))
    val signIn = signInState.asStateFlow()
    private val beneficiaryState = MutableStateFlow(
        BeneficiaryAuthorizationState(busy = active == Operation.REAUTHORIZE_BENEFICIARIES),
    )
    val beneficiaries = beneficiaryState.asStateFlow()
    private val pendingEvents = Channel<StaffAuthEvent>(Channel.BUFFERED)
    val events = pendingEvents.receiveAsFlow()

    fun startSignIn() {
        if (active != null) return
        signInState.value = SignInUiState(SignInPhase.OPENING)
        beneficiaryState.value = BeneficiaryAuthorizationState()
        active = Operation.SIGN_IN
        runStep(Operation.SIGN_IN) {
            identity.signOut()
            open(staff.authorizationIntent(StaffResource.SGT, silent = false))
        }
    }

    fun authorizeBeneficiaries() {
        if (active != null) return
        beneficiaryState.value = beneficiaryState.value.copy(busy = true, error = null)
        active = Operation.REAUTHORIZE_BENEFICIARIES
        runStep(Operation.REAUTHORIZE_BENEFICIARIES) {
            open(staff.authorizationIntent(StaffResource.BENEFICIARIES, silent = false))
        }
    }

    fun signOut() {
        if (active != null) return
        active = Operation.SIGN_OUT
        runStep(Operation.SIGN_OUT) {
            try {
                open(staff.logoutIntent())
            } finally {
                identity.forget()
            }
        }
    }

    fun browserResult(data: Intent?) {
        val operation = active?.takeIf { awaitingBrowser } ?: return
        clearBrowserOperation()
        runStep(operation) {
            when (operation) {
                Operation.SIGN_IN -> {
                    signInState.value = SignInUiState(SignInPhase.COMPLETING)
                    staff.acceptAuthorization(StaffResource.SGT, data)
                    active = Operation.INITIAL_BENEFICIARIES
                    runStep(Operation.INITIAL_BENEFICIARIES) {
                        open(staff.authorizationIntent(StaffResource.BENEFICIARIES, silent = true))
                    }
                }
                Operation.INITIAL_BENEFICIARIES -> {
                    staff.acceptAuthorization(StaffResource.BENEFICIARIES, data)
                    finishSignIn()
                }
                Operation.REAUTHORIZE_BENEFICIARIES -> {
                    staff.acceptAuthorization(StaffResource.BENEFICIARIES, data)
                    beneficiaryState.value = BeneficiaryAuthorizationState(revision = beneficiaryState.value.revision + 1)
                    active = null
                }
                Operation.SIGN_OUT -> signedOut(staff.logoutConfirmed(data))
            }
        }
    }

    fun browserUnavailable() {
        val operation = active ?: return
        clearBrowserOperation()
        runStep(operation) { throw StaffAuthException(StaffAuthFailure.NO_BROWSER) }
    }

    private fun open(intent: Intent) {
        awaitingBrowser = true
        savedState[BROWSER_OPERATION] = active?.name
        if (active == Operation.SIGN_IN) signInState.value = SignInUiState(SignInPhase.IN_BROWSER)
        pendingEvents.trySend(StaffAuthEvent.OpenBrowser(intent))
    }

    private fun clearBrowserOperation() {
        awaitingBrowser = false
        savedState.remove<String>(BROWSER_OPERATION)
    }

    private suspend fun finishSignIn() {
        active = null
        when (val result = identity.resolveAgent()) {
            is Outcome.Success -> {
                signInState.value = SignInUiState()
                pendingEvents.trySend(StaffAuthEvent.SignedIn)
            }
            is Outcome.Failure -> signInState.value = SignInUiState(
                notice = if (result.reason == FailureReason.NotAllowed) {
                    SignInNotice.NOT_A_FIELD_AGENT
                } else {
                    SignInNotice.FAILED
                },
            )
        }
    }

    private fun signedOut(staffConfirmed: Boolean) {
        active = null
        beneficiaryState.value = BeneficiaryAuthorizationState()
        pendingEvents.trySend(StaffAuthEvent.SignedOut(staffConfirmed))
    }

    private fun runStep(operation: Operation, action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                val reason = when (failure) {
                    is StaffAuthException -> failure.reason
                    is ActivityNotFoundException -> StaffAuthFailure.NO_BROWSER
                    else -> StaffAuthFailure.FAILED
                }
                when (operation) {
                    Operation.SIGN_IN -> {
                        active = null
                        signInState.value = SignInUiState(notice = reason.signInNotice())
                    }
                    Operation.INITIAL_BENEFICIARIES -> finishSignIn()
                    Operation.REAUTHORIZE_BENEFICIARIES -> {
                        active = null
                        beneficiaryState.value = beneficiaryState.value.copy(busy = false, error = reason)
                    }
                    Operation.SIGN_OUT -> signedOut(staffConfirmed = false)
                }
            }
        }
    }

    private fun StaffAuthFailure.signInNotice(): SignInNotice = when (this) {
        StaffAuthFailure.DENIED -> SignInNotice.NOT_A_FIELD_AGENT
        StaffAuthFailure.OFFLINE -> SignInNotice.OFFLINE
        StaffAuthFailure.CANCELLED -> SignInNotice.CANCELLED
        StaffAuthFailure.NO_BROWSER -> SignInNotice.NO_BROWSER
        StaffAuthFailure.FAILED -> SignInNotice.FAILED
    }

    private companion object {
        const val BROWSER_OPERATION = "staff-browser-operation"
    }
}
