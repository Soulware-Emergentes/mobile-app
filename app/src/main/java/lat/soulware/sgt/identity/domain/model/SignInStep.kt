package lat.soulware.sgt.identity.domain.model

/**
 * Where a sign-in stands after each answer from staff. Signing in follows the single sign-on
 * standard (OpenID Connect): the person signs in on staff's own page, opened in a browser tab, and
 * staff sends the answer back to the app's deep link. One trip signs them into sgt; a second, silent
 * one, gets them into the beneficiary registry too.
 */
sealed interface SignInStep {
    /** Staff's page to open next, in a browser tab. */
    data class OpenInBrowser(val url: String) : SignInStep

    /** The person is signed in. */
    data object SignedIn : SignInStep

    /** The sign-in did not go through. */
    data class Failed(val reason: SignInFailure) : SignInStep
}

/** Why a sign-in did not go through. */
enum class SignInFailure {
    /** Staff let them in, but they hold no field agent role: the app is not for them. */
    NOT_A_FIELD_AGENT,

    /** No connection to the backend. */
    OFFLINE,

    /** Anything else, such as an answer from staff that belongs to no sign-in under way. */
    FAILED,
}
