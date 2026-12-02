package lat.soulware.sgt.plots.domain

import lat.soulware.sgt.plots.domain.model.Perimeter
import lat.soulware.sgt.plots.domain.model.SurveyPoint
import lat.soulware.sgt.plots.domain.model.UtmZone
import lat.soulware.sgt.plots.domain.services.StationFileParser
import lat.soulware.sgt.plots.domain.services.UtmProjection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The expected values are what the web application's own functions answer for the same file. */
class PerimeterTest {

    /** terreno-lurin.csv, a total station export with a header, as the team's samples are. */
    private val lurin = """
        PUNTO,NORTE,ESTE,COTA,DESCRIPCION
        1,8646512.40,301214.85,62.31,V1
        2,8646508.17,301318.62,63.05,V2
        3,8646571.93,301352.40,64.12,V3
        4,8646640.28,301309.76,64.88,V4
        5,8646632.55,301228.04,63.70,V5
    """.trimIndent()

    @Test
    fun `reads the points of a PNEZD export, skipping its header`() {
        val points = StationFileParser.parse(lurin)

        assertEquals(5, points.size)
        assertEquals(SurveyPoint(easting = 301214.85, northing = 8646512.40), points.first())
    }

    @Test
    fun `reads points separated by semicolons, tabs or spaces`() {
        val points = StationFileParser.parse("1;8736330.20;424130.55;3052.16;V1\n2\t8736342.85\t424238.10\n3 8736420.65 424251.40")

        assertEquals(listOf(424130.55, 424238.10, 424251.40), points.map { it.easting })
    }

    @Test
    fun `reads nothing from a file that is no total station export`() {
        assertTrue(StationFileParser.parse("hola\nesto no es un levantamiento").isEmpty())
    }

    @Test
    fun `works the area out by the shoelace formula, as the web application does`() {
        val perimeter = Perimeter(StationFileParser.parse(lurin))

        assertEquals(1.42079326171875, perimeter.areaHectares, 1e-9)
    }

    @Test
    fun `closes only with three points or more`() {
        assertFalse(Perimeter(listOf(SurveyPoint(0.0, 0.0), SurveyPoint(1.0, 1.0))).closes)
        assertEquals(0.0, Perimeter(listOf(SurveyPoint(0.0, 0.0), SurveyPoint(1.0, 1.0))).areaHectares, 0.0)
    }

    @Test
    fun `places a point of zone 18S where the web application does`() {
        val corner = UtmProjection.toLngLat(SurveyPoint(easting = 301214.85, northing = 8646512.40), UtmZone.ZONE_18S)

        assertEquals(-76.82740928886369, corner.longitude, 1e-9)
        assertEquals(-12.237494104807775, corner.latitude, 1e-9)
    }

    @Test
    fun `closes the ring it draws`() {
        val ring = UtmProjection.ringOf(Perimeter(StationFileParser.parse(lurin)), UtmZone.ZONE_18S)

        assertEquals(6, ring.size)
        assertEquals(ring.first(), ring.last())
    }
}
