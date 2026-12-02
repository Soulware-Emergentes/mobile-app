package lat.soulware.sgt.identity.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import lat.soulware.sgt.identity.application.IdentityService
import lat.soulware.sgt.identity.domain.model.SignInFailure
import lat.soulware.sgt.identity.domain.model.SignInStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Walks a field agent through signing in with staff: opens staff's page in a browser tab, takes the
 * answer staff sends back to the app's deep link, and opens the next page until they are in.
 */
class SignInViewModel(
    private val identity: IdentityService,
    private val redirects: AuthRedirects,
    initialNotice: SignInNotice?,
) : ViewModel() {

    private val state = MutableStateFlow(SignInUiState(notice = initialNotice))
    val uiState: StateFlow<SignInUiState> = state.asStateFlow()

    init {
        // An answer can arrive while the screen shows, without it being resumed again.
        viewModelScope.launch {
            redirects.waiting.filterNotNull().collect { if (state.value.awaitingStaff) takeRedirect() }
        }
    }

    fun signIn() {
        if (state.value.phase != SignInPhase.IDLE) return
        state.value = SignInUiState(phase = SignInPhase.OPENING)
        viewModelScope.launch { follow(identity.startSignIn()) }
    }

    /** The browser tab is open on staff's page. */
    fun onBrowserOpened() = state.update { it.copy(browserOpened = true) }

    fun onNoBrowser() = state.update { SignInUiState(notice = SignInNotice.NO_BROWSER) }

    /**
     * The app is in front again: with staff's answer, or with the person having closed the tab
     * before finishing.
     */
    fun onResumed() {
        if (takeRedirect()) return
        if (state.value.phase == SignInPhase.IN_BROWSER && state.value.browserOpened) {
            state.value = SignInUiState(notice = SignInNotice.CANCELLED)
        }
    }

    private fun takeRedirect(): Boolean {
        val answer = redirects.take() as? AuthRedirects.Redirect.SignInAnswer ?: return false
        state.value = SignInUiState(phase = SignInPhase.COMPLETING)
        viewModelScope.launch { follow(identity.continueSignIn(answer.query)) }
        return true
    }

    private fun follow(step: SignInStep) {
        state.value = when (step) {
            is SignInStep.OpenInBrowser -> SignInUiState(phase = SignInPhase.IN_BROWSER, browserUrl = step.url)
            SignInStep.SignedIn -> SignInUiState(phase = SignInPhase.SIGNED_IN)
            is SignInStep.Failed -> SignInUiState(
                notice = when (step.reason) {
                    SignInFailure.NOT_A_FIELD_AGENT -> SignInNotice.NOT_A_FIELD_AGENT
                    SignInFailure.OFFLINE -> SignInNotice.OFFLINE
                    SignInFailure.FAILED -> SignInNotice.FAILED
                },
            )
        }
    }
}

enum class SignInPhase { IDLE, OPENING, IN_BROWSER, COMPLETING, SIGNED_IN }

/** What the sign-in screen tells the person, about the last attempt or why they are here. */
enum class SignInNotice { NOT_A_FIELD_AGENT, OFFLINE, FAILED, CANCELLED, NO_BROWSER, SESSION_ENDED, SIGNED_OUT }

/**
 * @property browserUrl     staff's page to open, while the sign-in waits on it
 * @property browserOpened  whether the tab was opened on it
 */
data class SignInUiState(
    val phase: SignInPhase = SignInPhase.IDLE,
    val browserUrl: String? = null,
    val browserOpened: Boolean = false,
    val notice: SignInNotice? = null,
) {
    val busy: Boolean get() = phase != SignInPhase.IDLE
    val awaitingStaff: Boolean get() = phase == SignInPhase.IN_BROWSER || phase == SignInPhase.OPENING
}
