package lat.soulware.sgt

import android.content.Context
import lat.soulware.sgt.beneficiaries.application.FindBeneficiary
import lat.soulware.sgt.beneficiaries.infrastructure.BeneficiariesApi
import lat.soulware.sgt.beneficiaries.infrastructure.BffBeneficiaryRegistry
import lat.soulware.sgt.identity.application.IdentityService
import lat.soulware.sgt.identity.infrastructure.BffIdentityApi
import lat.soulware.sgt.identity.infrastructure.BffIdentityProvider
import lat.soulware.sgt.identity.presentation.AuthRedirects
import lat.soulware.sgt.plots.application.CheckCrossings
import lat.soulware.sgt.plots.application.LoadStationFile
import lat.soulware.sgt.plots.application.PlotLookup
import lat.soulware.sgt.plots.application.RecentRegistrations
import lat.soulware.sgt.plots.application.RegisterPlot
import lat.soulware.sgt.plots.infrastructure.BffPlotRegistry
import lat.soulware.sgt.plots.infrastructure.ContentResolverStationFileReader
import lat.soulware.sgt.shared.domain.SessionEvents
import lat.soulware.sgt.shared.infrastructure.config.AppConfig
import lat.soulware.sgt.shared.infrastructure.http.BffClient
import lat.soulware.sgt.shared.infrastructure.http.SessionCookieJar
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
    val authRedirects = AuthRedirects(config.authScheme)

    private val cookies = SessionCookieJar(
        file = File(context.noBackupFilesDir, "bff-session.bin"),
        cipher = KeystoreCipher(alias = "sgt-bff-session"),
    )
    private val bff = BffClient(config, cookies, sessionEvents)

    /** The HTTP client the map fetches its tiles with, so they carry the app's user agent. */
    val httpClient get() = bff.http

    private val beneficiaryRegistry = BffBeneficiaryRegistry(bff.create<BeneficiariesApi>())
    private val plotRegistry = BffPlotRegistry(bff.create())

    val identity = IdentityService(BffIdentityProvider(bff.create<BffIdentityApi>(), cookies))
    val recentRegistrations = RecentRegistrations()
    val findBeneficiary = FindBeneficiary(beneficiaryRegistry)
    val loadStationFile = LoadStationFile(ContentResolverStationFileReader(context.contentResolver))
    val checkCrossings = CheckCrossings(plotRegistry)
    val registerPlot = RegisterPlot(plotRegistry, recentRegistrations)
    val plotLookup = PlotLookup(plotRegistry, beneficiaryRegistry)
}
