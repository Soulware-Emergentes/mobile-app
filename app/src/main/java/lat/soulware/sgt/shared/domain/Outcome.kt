package lat.soulware.sgt.shared.domain

/**
 * What asking something outside the app came to: the answer, or why there is none. Ports answer
 * with one rather than throwing, so the application layer handles every failure on purpose and never
 * sees an HTTP status or an exception of the library that talks to the backend.
 */
sealed interface Outcome<out T> {
    data class Success<out T>(val value: T) : Outcome<T>
    data class Failure(val reason: FailureReason) : Outcome<Nothing>
}

/** Why something outside the app gave no answer, in terms the app can act on. */
sealed interface FailureReason {
    /** No connection to the backend: the person may try again once they have signal. */
    data object Offline : FailureReason

    /** The login has ended: the person has to sign in again. */
    data object SessionEnded : FailureReason

    /** The registry needs a new token. The main SGT session may still be valid. */
    data object BeneficiaryAuthorizationRequired : FailureReason

    /** The person may not do this, such as without the field agent role it needs. */
    data object NotAllowed : FailureReason

    /** The backend refused the request, in its own words when it gave them. */
    data class Rejected(val message: String?) : FailureReason

    /** Anything else, such as the backend failing. */
    data object Unexpected : FailureReason
}

inline fun <T, R> Outcome<T>.map(transform: (T) -> R): Outcome<R> = when (this) {
    is Outcome.Success -> Outcome.Success(transform(value))
    is Outcome.Failure -> this
}
