package lat.soulware.sgt.plots.application

import lat.soulware.sgt.beneficiaries.domain.model.LegalDocument
import lat.soulware.sgt.beneficiaries.domain.model.LegalDocumentType
import lat.soulware.sgt.plots.domain.model.BoundingBox
import lat.soulware.sgt.plots.domain.model.NewPlot
import lat.soulware.sgt.plots.domain.model.Perimeter
import lat.soulware.sgt.plots.domain.model.PlotFootprint
import lat.soulware.sgt.plots.domain.model.PlotsInView
import lat.soulware.sgt.plots.domain.model.RegisteredPlot
import lat.soulware.sgt.plots.domain.model.RegistrationResult
import lat.soulware.sgt.plots.domain.model.StationFile
import lat.soulware.sgt.plots.domain.model.SurveyPoint
import lat.soulware.sgt.plots.domain.model.UtmZone
import lat.soulware.sgt.plots.domain.ports.PlotRegistry
import lat.soulware.sgt.plots.domain.ports.StationFileContent
import lat.soulware.sgt.plots.domain.ports.StationFileReader
import lat.soulware.sgt.plots.domain.services.UtmProjection
import lat.soulware.sgt.shared.domain.FailureReason
import lat.soulware.sgt.shared.domain.Outcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlotUseCasesTest {

    private val owner = LegalDocument(LegalDocumentType.DNI, "87654321")
    private val perimeter = Perimeter(
        listOf(
            SurveyPoint(301214.85, 8646512.40),
            SurveyPoint(301318.62, 8646508.17),
            SurveyPoint(301352.40, 8646571.93),
            SurveyPoint(301309.76, 8646640.28),
        ),
    )
    private val newPlot = NewPlot(owner, UtmZone.ZONE_18S, perimeter)
    private val registered = RegisteredPlot("plot-1", owner, "150119", UtmZone.ZONE_18S, perimeter, "2026-12-02T10:00:00")

    /** sgt, answering each registration with what the test sets. */
    private class FakeRegistry(
        var answer: RegistrationResult,
        var around: Outcome<PlotsInView> = Outcome.Success(PlotsInView(emptyList(), false)),
    ) : PlotRegistry {
        override suspend fun register(plot: NewPlot) = answer
        override suspend fun byId(id: String): Outcome<RegisteredPlot> = Outcome.Failure(FailureReason.Unexpected)
        override suspend fun ofOwner(document: LegalDocument): Outcome<RegisteredPlot?> = Outcome.Success(null)
        override suspend fun within(box: BoundingBox) = around
    }

    private class FakeReader(private val content: StationFileContent) : StationFileReader {
        var askedFor: Long? = null
        override suspend fun read(reference: String, maxBytes: Long): StationFileContent {
            askedFor = maxBytes
            return content
        }
    }

    @Test
    fun `a plot sgt registers joins the ones registered this session`() = runTest {
        val recent = RecentRegistrations()

        val result = RegisterPlot(FakeRegistry(RegistrationResult.Registered(registered)), recent)(newPlot)

        assertEquals(RegistrationResult.Registered(registered), result)
        assertEquals(listOf(registered), recent.registered.value)
    }

    @Test
    fun `a plot sgt refuses for overlapping stays a draft, and says which plots it overlaps`() = runTest {
        val recent = RecentRegistrations()

        val result = RegisterPlot(FakeRegistry(RegistrationResult.Overlapping(listOf("other"))), recent)(newPlot)

        assertEquals(RegistrationResult.Overlapping(listOf("other")), result)
        assertTrue(recent.registered.value.isEmpty())
    }

    @Test
    fun `finds the registered plots a draft looks like it crosses`() = runTest {
        val sameGround = PlotFootprint("crossed", "150119", UtmProjection.ringOf(perimeter, UtmZone.ZONE_18S))
        val registry = FakeRegistry(
            answer = RegistrationResult.Failed(FailureReason.Unexpected),
            around = Outcome.Success(PlotsInView(listOf(sameGround), truncated = false)),
        )

        val check = CheckCrossings(registry)(perimeter, UtmZone.ZONE_18S) as CrossingCheck.Done

        assertEquals(setOf("crossed"), check.crossedIds)
    }

    @Test
    fun `still shows the draft when the registered plots around it cannot be read`() = runTest {
        val registry = FakeRegistry(RegistrationResult.Failed(FailureReason.Offline), around = Outcome.Failure(FailureReason.Offline))

        val check = CheckCrossings(registry)(perimeter, UtmZone.ZONE_18S)

        assertTrue(check is CrossingCheck.Failed)
        assertEquals(5, check.ring.size)
    }

    @Test
    fun `makes a perimeter of a total station export`() = runTest {
        val reader = FakeReader(StationFileContent.Read("medicion.csv", 120, "1,8646512.40,301214.85\n2,8646508.17,301318.62\n3,8646571.93,301352.40"))

        val load = LoadStationFile(reader)("content://medicion") as StationFileLoad.Loaded

        assertEquals(3, load.file.perimeter.points.size)
        assertEquals(StationFile.MAX_BYTES, reader.askedFor)
    }

    @Test
    fun `turns down a file with fewer points than a perimeter closes with`() = runTest {
        val load = LoadStationFile(FakeReader(StationFileContent.Read("corto.csv", 40, "1,8646512.40,301214.85\n2,8646508.17,301318.62")))("x")

        assertEquals(StationFileLoad.TooFewPoints("corto.csv", 2), load)
    }

    @Test
    fun `turns down a file that is no total station export`() = runTest {
        val load = LoadStationFile(FakeReader(StationFileContent.Read("foto.jpg", 40, "nada que leer")))("x")

        assertEquals(StationFileLoad.NoPoints("foto.jpg"), load)
    }

    @Test
    fun `turns down a file larger than the limit`() = runTest {
        val load = LoadStationFile(FakeReader(StationFileContent.TooLarge("enorme.csv", 25_000_000)))("x")

        assertEquals(StationFileLoad.TooLarge("enorme.csv", 25_000_000), load)
    }
}
