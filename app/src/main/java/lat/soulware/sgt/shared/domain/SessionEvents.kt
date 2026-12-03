package lat.soulware.sgt.shared.domain

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Tells the app the SGT session has ended so the app can return to sign-in from any screen.
 */
class SessionEvents {
    private val ended = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    val sessionEnded: SharedFlow<Unit> = ended.asSharedFlow()

    fun reportEnded() {
        ended.tryEmit(Unit)
    }
}
