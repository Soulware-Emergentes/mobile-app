package com.soulware.sgt.identity.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soulware.sgt.identity.application.IdentityService
import com.soulware.sgt.shared.domain.FailureReason
import com.soulware.sgt.shared.domain.Outcome
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Finds out, while the splash shows, whether a field agent is still signed in. */
class SplashViewModel(private val identity: IdentityService) : ViewModel() {

    private val state = MutableStateFlow<SplashState>(SplashState.Preparing)
    val uiState: StateFlow<SplashState> = state.asStateFlow()

    init {
        resolve()
    }

    fun retry() = resolve()

    private fun resolve() {
        state.value = SplashState.Preparing
        viewModelScope.launch {
            // Long enough for the splash to read as one, short enough not to keep anyone waiting.
            val shown = async { delay(MIN_SPLASH_MS) }
            val agent = identity.resolveAgent()
            shown.await()
            state.value = when {
                agent is Outcome.Success -> SplashState.SignedIn
                agent is Outcome.Failure && agent.reason == FailureReason.Offline -> SplashState.Offline
                else -> SplashState.SignedOut
            }
        }
    }

    private companion object {
        const val MIN_SPLASH_MS = 900L
    }
}

sealed interface SplashState {
    data object Preparing : SplashState
    data object SignedIn : SplashState
    data object SignedOut : SplashState
    data object Offline : SplashState
}
