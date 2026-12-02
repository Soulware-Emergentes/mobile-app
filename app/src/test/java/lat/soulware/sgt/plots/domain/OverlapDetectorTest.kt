package lat.soulware.sgt.plots.domain

import lat.soulware.sgt.plots.domain.model.LngLat
import lat.soulware.sgt.plots.domain.services.OverlapDetector
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlapDetectorTest {

    private fun square(west: Double, south: Double, side: Double): List<LngLat> = listOf(
        LngLat(west, south),
        LngLat(west + side, south),
        LngLat(west + side, south + side),
        LngLat(west, south + side),
        LngLat(west, south),
    )

    private val plot = square(-77.0, -12.0, 0.001)

    @Test
    fun `finds a plot crossing another`() {
        assertTrue(OverlapDetector.overlaps(plot, square(-76.9995, -11.9995, 0.001)))
    }

    @Test
    fun `finds a plot lying inside another`() {
        assertTrue(OverlapDetector.overlaps(plot, square(-76.9998, -11.9998, 0.0002)))
    }

    @Test
    fun `finds a plot lying exactly on another`() {
        assertTrue(OverlapDetector.overlaps(plot, square(-77.0, -12.0, 0.001)))
    }

    @Test
    fun `lets plots that only share an edge through, as sgt does`() {
        assertFalse(OverlapDetector.overlaps(plot, square(-76.999, -12.0, 0.001)))
    }

    @Test
    fun `lets plots that only meet at a corner through`() {
        assertFalse(OverlapDetector.overlaps(plot, square(-76.999, -11.999, 0.001)))
    }

    @Test
    fun `lets plots far apart through`() {
        assertFalse(OverlapDetector.overlaps(plot, square(-76.0, -11.0, 0.001)))
    }
}
