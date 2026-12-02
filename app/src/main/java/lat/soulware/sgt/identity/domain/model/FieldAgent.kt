package lat.soulware.sgt.identity.domain.model

/**
 * The person signed in: a field agent, the only person the app is for, as staff describes them.
 *
 * @property id                 their objectGUID in the directory
 * @property name               their display name
 * @property username           their directory username, when staff gives it
 * @property roles              the roles they act as in sgt
 * @property sessionSecondsLeft how long the login lasts before they must sign in again
 */
data class FieldAgent(
    val id: String,
    val name: String,
    val username: String?,
    val roles: Set<String>,
    val sessionSecondsLeft: Long,
) {
    /** What the app greets them by: the first word of their name. */
    val firstName: String get() = name.trim().substringBefore(' ').ifBlank { name }

    /** Whether they may register plots: as a field agent, or as an admin, who acts as anyone. */
    val mayRegisterPlots: Boolean get() = FIELD_AGENT in roles || ADMIN in roles

    companion object {
        const val FIELD_AGENT = "field-agent"
        const val ADMIN = "admin"
    }
}
