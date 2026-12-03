package lat.soulware.sgt

import android.content.Context
import android.content.Intent
import lat.soulware.sgt.beneficiaries.application.FindBeneficiary
import lat.soulware.sgt.beneficiaries.infrastructure.BeneficiariesApi
import lat.soulware.sgt.beneficiaries.infrastructure.StaffBeneficiaryRegistry
import lat.soulware.sgt.identity.application.IdentityService
import lat.soulware.sgt.identity.application.StaffAuthorization
import lat.soulware.sgt.identity.application.StaffResource
import lat.soulware.sgt.identity.infrastructure.EncryptedStaffSessionFile
import lat.soulware.sgt.identity.infrastructure.StaffIdentityProvider
import lat.soulware.sgt.identity.infrastructure.StaffSessionStore
import lat.soulware.sgt.plots.application.CheckCrossings
import lat.soulware.sgt.plots.application.LoadStationFile
import lat.soulware.sgt.plots.application.PlotLookup
import lat.soulware.sgt.plots.application.RecentRegistrations
import lat.soulware.sgt.plots.application.RegisterPlot
import lat.soulware.sgt.plots.infrastructure.ContentResolverStationFileReader
import lat.soulware.sgt.plots.infrastructure.SgtPlotsApi
import lat.soulware.sgt.plots.infrastructure.StaffPlotRegistry
import lat.soulware.sgt.shared.domain.SessionEvents
import lat.soulware.sgt.shared.infrastructure.config.AppConfig
import lat.soulware.sgt.shared.infrastructure.http.publicHttp
import lat.soulware.sgt.shared.infrastructure.http.resourceRetrofit
import lat.soulware.sgt.shared.infrastructure.security.KeystoreCipher
import java.io.File

/**
 * The composition root: the one place that knows which adapter fills each port. Everything else
 * depends on the ports and the application services alone, so an adapter can change (another
 * backend, a fake in a test) without the domain or the screens noticing.
 */
class AppContainer(context: Context) {

    val config: AppConfig = AppConfig.fromBuild()
    val sessionEvents = SessionEvents()
    private val sessionFile = EncryptedStaffSessionFile(
        file = File(context.noBackupFilesDir, "staff-session.bin"),
        cipher = KeystoreCipher(alias = "sgt-staff-session"),
    )
    private val sessions = StaffSessionStore(config, sessionFile)
    private val staffProvider = StaffIdentityProvider(context, config, sessions)
    internal val staff: StaffAuthorization<Intent> = staffProvider

    val mapHttp = publicHttp()

    private val beneficiaryRegistry = StaffBeneficiaryRegistry(
        resourceRetrofit(config.beneficiariesApi, StaffResource.BENEFICIARIES, sessions, sessionEvents)
            .create(BeneficiariesApi::class.java),
    )
    private val plotRegistry = StaffPlotRegistry(
        resourceRetrofit(config.sgtApi, StaffResource.SGT, sessions, sessionEvents).create(SgtPlotsApi::class.java),
    )

    val identity = IdentityService(staffProvider)
    val recentRegistrations = RecentRegistrations()
    val findBeneficiary = FindBeneficiary(beneficiaryRegistry)
    val loadStationFile = LoadStationFile(ContentResolverStationFileReader(context.contentResolver))
    val checkCrossings = CheckCrossings(plotRegistry)
    val registerPlot = RegisterPlot(plotRegistry, recentRegistrations)
    val plotLookup = PlotLookup(plotRegistry, beneficiaryRegistry)

    init {
        File(context.noBackupFilesDir, "bff-session.bin").delete()
        File(context.noBackupFilesDir, "bff-session.bin.tmp").delete()
    }
}
