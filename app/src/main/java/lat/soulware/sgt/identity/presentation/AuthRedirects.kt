package lat.soulware.sgt.identity.presentation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/**
 * Where the deep links staff sends the person back on wait until the sign-in takes them: the
 * activity delivers each, the sign-in screen takes it once. Holding the latest one, rather than
 * passing it straight on, keeps an answer that arrives while no screen listens, as when Android
 * brought the app back from the background.
 */
class AuthRedirects(private val scheme: String) {

    private val pending = MutableStateFlow<Redirect?>(null)

    /** The deep link waiting to be taken, if any. */
    val waiting: StateFlow<Redirect?> = pending.asStateFlow()

    /**
     * Keeps `uri` when it is one of the app's own deep links.
     *
     * @return whether it was
     */
    fun deliver(uri: String?): Boolean {
        val redirect = uri?.let(::parse) ?: return false
        pending.value = redirect
        return true
    }

    /** @return the deep link waiting, if any, which no one else will get */
    fun take(): Redirect? = pending.getAndUpdate { null }

    private fun parse(uri: String): Redirect? {
        val prefix = "$scheme://"
        if (!uri.startsWith(prefix, ignoreCase = true)) return null
        val rest = uri.substring(prefix.length)
        val host = rest.substringBefore('?').substringBefore('/').lowercase()
        val query = rest.substringAfter('?', missingDelimiterValue = "")
        return when (host) {
            CALLBACK -> Redirect.SignInAnswer(query)
            SIGNED_OUT -> Redirect.SignedOut
            else -> Redirect.Opened
        }
    }

    sealed interface Redirect {
        /** Staff's answer to a sign-in, as the query string it came with. */
        data class SignInAnswer(val query: String) : Redirect

        /** Staff ended the single sign-on and came back. */
        data object SignedOut : Redirect

        /** The app was opened from a link, such as staff's hub. */
        data object Opened : Redirect
    }

    private companion object {
        const val CALLBACK = "callback"
        const val SIGNED_OUT = "signed-out"
    }
}
