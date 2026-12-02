package com.soulware.sgt.shared.domain

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Tells the app the login has ended, wherever that was found out: any call the BFF answers saying
 * so. The app then sends the person to sign in again, whatever screen they are on.
 */
class SessionEvents {
    private val ended = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    val sessionEnded: SharedFlow<Unit> = ended.asSharedFlow()

    fun reportEnded() {
        ended.tryEmit(Unit)
    }
}
