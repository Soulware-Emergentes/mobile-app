package lat.soulware.sgt.plots.presentation.map

import lat.soulware.sgt.plots.domain.model.BoundingBox
import lat.soulware.sgt.plots.domain.model.LngLat
import lat.soulware.sgt.plots.domain.model.PlotFootprint
import lat.soulware.sgt.plots.domain.model.PlotsInView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlotCellsTest {
    @Test
    fun `the country view asks for plots before outlines are visible`() {
        val peru = BoundingBox(-81.3, -18.4, -68.6, -0.04)
        val cells = cellsAround(peru, 5.0)

        assertTrue(cells.isNotEmpty())
        assertTrue(cells.all { it.zoom == 3 })
        assertTrue(cells.any { cell ->
            val bounds = cell.bounds()
            -75.0 in bounds.west..bounds.east && -9.2 in bounds.south..bounds.north
        })
    }

    @Test
    fun `zooming further than the outline threshold keeps the same cells`() {
        val view = BoundingBox(-75.01, -9.21, -74.99, -9.19)
        val cells = cellsAround(view, 12.0)

        assertTrue(cells.isNotEmpty())
        assertEquals(cells, cellsAround(view, 17.0))
    }

    @Test
    fun `child cells reuse a complete fresh parent and display each plot once`() {
        var time = 0L
        val loaded = LoadedPlotCells { time }
        val parent = PlotCell(3, 2, 4)
        val children = listOf(PlotCell(4, 4, 8), PlotCell(4, 5, 8))
        val response = PlotsInView(listOf(footprint), truncated = false)
        loaded.store(parent, response)

        assertTrue(loaded.missing(children).isEmpty())
        assertEquals(response, loaded.snapshot(children))
        time += 60_001L
        assertEquals(children, loaded.missing(children))
        assertEquals(response, loaded.snapshot(children))
    }

    @Test
    fun `a partial parent can be displayed but cannot cover a child request`() {
        val loaded = LoadedPlotCells()
        val parent = PlotCell(3, 2, 4)
        val child = PlotCell(4, 4, 8)
        val partial = PlotsInView(listOf(footprint), truncated = true)
        loaded.store(parent, partial)

        assertEquals(partial, loaded.snapshot(listOf(parent)))
        assertEquals(listOf(child), loaded.missing(listOf(child)))
    }

    private val footprint = PlotFootprint(
        "plot",
        null,
        listOf(LngLat(-75.01, -9.2), LngLat(-75.0, -9.2), LngLat(-75.0, -9.21), LngLat(-75.01, -9.2)),
    )
}
