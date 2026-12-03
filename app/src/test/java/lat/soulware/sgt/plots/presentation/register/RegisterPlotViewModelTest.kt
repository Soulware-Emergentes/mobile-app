package lat.soulware.sgt.plots.presentation.register

import lat.soulware.sgt.beneficiaries.application.FindBeneficiary
import lat.soulware.sgt.beneficiaries.domain.model.Beneficiary
import lat.soulware.sgt.beneficiaries.domain.model.LegalDocument
import lat.soulware.sgt.beneficiaries.domain.model.LegalDocumentType
import lat.soulware.sgt.beneficiaries.domain.ports.BeneficiaryRegistry
import lat.soulware.sgt.plots.application.CheckCrossings
import lat.soulware.sgt.plots.application.LoadStationFile
import lat.soulware.sgt.plots.application.PlotLookup
import lat.soulware.sgt.plots.application.RecentRegistrations
import lat.soulware.sgt.plots.application.RegisterPlot
import lat.soulware.sgt.plots.domain.ports.StationFileContent
import lat.soulware.sgt.plots.domain.ports.StationFileReader
import lat.soulware.sgt.plots.infrastructure.PlotFeatureCollection
import lat.soulware.sgt.plots.infrastructure.PlotResponse
import lat.soulware.sgt.plots.infrastructure.RegisterPlotRequest
import lat.soulware.sgt.plots.infrastructure.SgtPlotsApi
import lat.soulware.sgt.plots.infrastructure.StaffPlotRegistry
import lat.soulware.sgt.shared.domain.Outcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class RegisterPlotViewModelTest {
    private val document = LegalDocument(LegalDocumentType.DNI, "87654321")
    private val beneficiary = Beneficiary(document, "Beneficiario de prueba")

    @Before
    fun replaceMainDispatcher() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun restoreMainDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a beneficiary can continue after SGT confirms they have no plot`() = runTest {
        val wizard = wizard()
        wizard.validateBeneficiary()
        runCurrent()

        assertEquals(BeneficiaryCheck.Eligible(beneficiary), wizard.uiState.value.beneficiary)
        assertTrue(wizard.uiState.value.canContinue)
        wizard.next()
        assertEquals(WizardStep.SURVEY, wizard.uiState.value.step)
    }

    @Test
    fun `a beneficiary already holding a plot stays at the document step`() = runTest {
        val wizard = wizard(api = FakePlotsApi {
            PlotResponse(id = "registered-plot", utmZone = "ZONE_18S")
        })
        wizard.validateBeneficiary()
        runCurrent()
        wizard.next()

        assertEquals(BeneficiaryCheck.AlreadyRegistered, wizard.uiState.value.beneficiary)
        assertFalse(wizard.uiState.value.canContinue)
        assertEquals(WizardStep.BENEFICIARY, wizard.uiState.value.step)
    }

    @Test
    fun `a document absent from the beneficiary registry never checks for ownership`() = runTest {
        val api = FakePlotsApi()
        val wizard = wizard(api, person = null)
        wizard.validateBeneficiary()
        runCurrent()

        assertEquals(BeneficiaryCheck.NotFound, wizard.uiState.value.beneficiary)
        assertFalse(wizard.uiState.value.canContinue)
        assertEquals(0, api.ownerLookups)
    }

    @Test
    fun `an unrelated 404 fails validation instead of marking the beneficiary eligible`() = runTest {
        val wizard = wizard(api = FakePlotsApi { throw refusal(404, "route-not-found") })
        wizard.validateBeneficiary()
        runCurrent()

        assertEquals(BeneficiaryCheck.PlotRegistryUnavailable, wizard.uiState.value.beneficiary)
        assertFalse(wizard.uiState.value.canContinue)
    }

    @Test
    fun `a duplicate at submission returns to the document step and keeps the survey file`() = runTest {
        val wizard = wizard()
        wizard.validateBeneficiary()
        runCurrent()
        wizard.next()
        wizard.onFilePicked("survey.txt")
        runCurrent()
        wizard.next()
        runCurrent()
        wizard.next()
        assertEquals(WizardStep.REVIEW, wizard.uiState.value.step)

        wizard.next()
        runCurrent()

        assertEquals(WizardStep.BENEFICIARY, wizard.uiState.value.step)
        assertEquals(BeneficiaryCheck.AlreadyRegistered, wizard.uiState.value.beneficiary)
        assertFalse(wizard.uiState.value.canContinue)
        assertNotNull(wizard.uiState.value.stationFile)
    }

    private fun wizard(api: FakePlotsApi = FakePlotsApi(), person: Beneficiary? = beneficiary): RegisterPlotViewModel {
        val padron = object : BeneficiaryRegistry {
            override suspend fun holderOf(document: LegalDocument) = Outcome.Success(person)
        }
        val plots = StaffPlotRegistry(api)
        val reader = object : StationFileReader {
            override suspend fun read(reference: String, maxBytes: Long): StationFileContent {
                val text = "1,8636637.433,490940.873,0,P1\n2,8636637.433,490984.873,0,P2\n3,8636673.433,490984.873,0,P3"
                return StationFileContent.Read(reference, text.length.toLong(), text)
            }
        }
        return RegisterPlotViewModel(
            FindBeneficiary(padron), PlotLookup(plots, padron), LoadStationFile(reader),
            CheckCrossings(plots), RegisterPlot(plots, RecentRegistrations()),
        ).apply { onDocumentNumberChange(document.number) }
    }

    private class FakePlotsApi(
        private val lookup: () -> PlotResponse = { throw refusal(404, "error.plots.beneficiary-holds-no-plot") },
    ) : SgtPlotsApi {
        var ownerLookups = 0
            private set

        override suspend fun ofOwner(documentType: String, documentNumber: String): PlotResponse {
            ownerLookups++
            return lookup()
        }

        override suspend fun within(bbox: String) = PlotFeatureCollection()

        override suspend fun byId(plotId: String): PlotResponse = error("No detail lookup expected")

        override suspend fun register(request: RegisterPlotRequest): PlotResponse =
            throw refusal(422, "error.plots.beneficiary-already-holds-plot")
    }

    private companion object {
        fun refusal(status: Int, code: String) =
            HttpException(Response.error<PlotResponse>(status, """{"code":"$code"}""".toResponseBody()))
    }
}
