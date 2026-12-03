package lat.soulware.sgt.identity.application

internal enum class StaffResource { SGT, BENEFICIARIES }

internal enum class StaffAuthFailure { CANCELLED, NO_BROWSER, OFFLINE, DENIED, FAILED }

internal class StaffAuthException(val reason: StaffAuthFailure) : Exception()

/** Browser handoff supplied by the platform adapter. Credentials stay inside the adapter. */
internal interface StaffAuthorization<BrowserIntent> {
    suspend fun authorizationIntent(resource: StaffResource, silent: Boolean): BrowserIntent
    suspend fun acceptAuthorization(resource: StaffResource, result: BrowserIntent?)
    suspend fun logoutIntent(): BrowserIntent
    fun logoutConfirmed(result: BrowserIntent?): Boolean
}
