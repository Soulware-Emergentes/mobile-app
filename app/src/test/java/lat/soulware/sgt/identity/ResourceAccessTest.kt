package lat.soulware.sgt.identity

import com.sun.net.httpserver.HttpServer
import lat.soulware.sgt.beneficiaries.domain.model.LegalDocument
import lat.soulware.sgt.beneficiaries.domain.model.LegalDocumentType
import lat.soulware.sgt.beneficiaries.infrastructure.BeneficiariesApi
import lat.soulware.sgt.beneficiaries.infrastructure.LegalDocumentDto
import lat.soulware.sgt.beneficiaries.infrastructure.LookupRequest
import lat.soulware.sgt.identity.application.StaffResource
import lat.soulware.sgt.identity.infrastructure.AccessGrant
import lat.soulware.sgt.identity.infrastructure.SessionPersistence
import lat.soulware.sgt.identity.infrastructure.StaffSession
import lat.soulware.sgt.identity.infrastructure.StaffSessionStore
import lat.soulware.sgt.plots.domain.model.NewPlot
import lat.soulware.sgt.plots.domain.model.Perimeter
import lat.soulware.sgt.plots.domain.model.RegistrationResult
import lat.soulware.sgt.plots.domain.model.SurveyPoint
import lat.soulware.sgt.plots.domain.model.UtmZone
import lat.soulware.sgt.plots.infrastructure.SgtPlotsApi
import lat.soulware.sgt.plots.infrastructure.StaffPlotRegistry
import lat.soulware.sgt.shared.domain.SessionEvents
import lat.soulware.sgt.shared.infrastructure.config.AppConfig
import lat.soulware.sgt.shared.infrastructure.http.publicHttp
import lat.soulware.sgt.shared.infrastructure.http.resourceRetrofit
import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.Closeable
import java.net.InetSocketAddress
import java.util.concurrent.LinkedBlockingQueue

class ResourceAccessTest {
    @Test
    fun `each API gets its own bearer and tiles get none`() = runTest {
        Probe().use { sgt ->
            Probe().use { beneficiaries ->
                Probe().use { tiles ->
                    val config = config(sgt.origin, beneficiaries.origin)
                    val sessions = StaffSessionStore(config, Memory(), now = { 1_000 })
                    sessions.start(session(config))
                    assertTrue(sessions.authorizeBeneficiaries("agent", beneficiariesGrant(config)))
                    val events = SessionEvents()

                    resourceRetrofit(sgt.origin, StaffResource.SGT, sessions, events)
                        .create(SgtPlotsApi::class.java).within("-77.2,-12.2,-76.8,-11.9")
                    resourceRetrofit(beneficiaries.origin, StaffResource.BENEFICIARIES, sessions, events)
                        .create(BeneficiariesApi::class.java)
                        .lookup(LookupRequest(listOf(LegalDocumentDto("DNI", "12345678"))))
                    publicHttp().newCall(Request.Builder().url(tiles.origin).build()).execute().close()

                    assertEquals("/api/v1/plots/within" to "Bearer sgt-example", sgt.requests.remove())
                    assertEquals("/api/v1/beneficiaries/lookup" to "Bearer beneficiaries-example", beneficiaries.requests.remove())
                    assertEquals("/" to null, tiles.requests.remove())
                }
            }
        }
    }

    @Test
    fun `registration uses the direct route and preserves the overlapping plot IDs`() = runTest {
        Probe(
            status = 422,
            response = """{"code":"error.plots.overlapping-plot","details":{"overlappingPlots":["other-plot"]}}""",
        ).use { sgt ->
            val config = config(sgt = sgt.origin)
            val sessions = StaffSessionStore(config, Memory(), now = { 1_000 })
            sessions.start(session(config))
            val api = resourceRetrofit(sgt.origin, StaffResource.SGT, sessions, SessionEvents())
                .create(SgtPlotsApi::class.java)
            val plot = NewPlot(
                LegalDocument(LegalDocumentType.DNI, "12345678"),
                UtmZone.ZONE_18S,
                Perimeter(listOf(SurveyPoint(100.0, 100.0), SurveyPoint(120.0, 100.0), SurveyPoint(120.0, 120.0))),
            )

            assertEquals(RegistrationResult.Overlapping(listOf("other-plot")), StaffPlotRegistry(api).register(plot))
            assertEquals("/api/v1/plots" to "Bearer sgt-example", sgt.requests.remove())
            assertTrue(sgt.requests.isEmpty())
        }
    }

    @Test
    fun `an expired beneficiaries grant leaves the SGT session active`() {
        val config = config()
        var time = 1_000L
        val persistence = Memory()
        val sessions = StaffSessionStore(config, persistence, now = { time })
        sessions.start(session(config))
        sessions.authorizeBeneficiaries("agent", beneficiariesGrant(config))
        time = 3_000

        val expired = sessions.authorization(StaffResource.BENEFICIARIES)
        assertNull(expired.grant)
        assertFalse(sessions.invalidate(expired.resource, expired.session))
        assertNotNull(sessions.authorization(StaffResource.SGT).grant)
        assertNull(persistence.read()?.beneficiaries)

        time = 6_000
        val ended = sessions.authorization(StaffResource.SGT)
        assertNull(ended.grant)
        assertTrue(sessions.invalidate(ended.resource, ended.session))
        assertNull(persistence.read())
    }

    @Test
    fun `rejects a different beneficiary user and ignores a stale SGT refusal`() {
        val config = config()
        val sessions = StaffSessionStore(config, Memory(), now = { 1_000 })
        sessions.start(session(config))
        assertFalse(sessions.authorizeBeneficiaries("another-agent", beneficiariesGrant(config)))
        assertNull(sessions.authorization(StaffResource.BENEFICIARIES).grant)

        val request = sessions.authorization(StaffResource.SGT)
        sessions.start(session(config))
        assertFalse(sessions.invalidate(StaffResource.SGT, request.session))
        assertNotNull(sessions.authorization(StaffResource.SGT).grant)
    }

    private class Probe(status: Int = 200, response: String = "{}") : Closeable {
        val requests = LinkedBlockingQueue<Pair<String, String?>>()
        private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { exchange ->
                exchange.requestBody.use { it.readBytes() }
                requests.add(exchange.requestURI.path to exchange.requestHeaders.getFirst("Authorization"))
                val body = response.toByteArray()
                exchange.responseHeaders.set("Content-Type", "application/json")
                exchange.sendResponseHeaders(status, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            start()
        }
        val origin = "http://127.0.0.1:${server.address.port}/".toHttpUrl()
        override fun close() = server.stop(0)
    }

    private class Memory : SessionPersistence {
        private var session: StaffSession? = null
        override fun read() = session
        override fun write(session: StaffSession) { this.session = session }
        override fun clear() { session = null }
    }

    private fun config(
        sgt: HttpUrl = "https://sgt.test/".toHttpUrl(),
        beneficiaries: HttpUrl = "https://beneficiaries.test/".toHttpUrl(),
    ) = AppConfig(
        issuer = "https://staff.test/".toHttpUrl(),
        clientId = "mobile-test",
        authRedirectUri = "lat.soulware.sgt:/callback",
        logoutRedirectUri = "lat.soulware.sgt:/logout",
        sgtApi = sgt,
        sgtAudience = "sgt-test",
        beneficiariesApi = beneficiaries,
        beneficiariesAudience = "beneficiaries-test",
        mapTilesUrl = "https://tiles.test/{z}/{x}/{y}.png",
    )

    private fun session(config: AppConfig) = StaffSession(
        config.issuer.toString(), config.clientId, "agent", "Agent", null, setOf("field-agent"), "id-example",
        AccessGrant("sgt-example", config.sgtAudience, 5_000),
    )

    private fun beneficiariesGrant(config: AppConfig) =
        AccessGrant("beneficiaries-example", config.beneficiariesAudience, 2_000)
}
