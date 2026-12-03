package lat.soulware.sgt.identity.domain.ports

import lat.soulware.sgt.identity.domain.model.FieldAgent
import lat.soulware.sgt.shared.domain.Outcome

/** The signed-in user that Staff issued a session for. */
interface IdentityProvider {

    /** @return the person signed in, or why there is none, such as their session having ended */
    suspend fun currentAgent(): Outcome<FieldAgent>

    suspend fun clearSession()
}
