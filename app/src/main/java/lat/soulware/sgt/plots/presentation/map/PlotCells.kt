package lat.soulware.sgt.plots.presentation.map

import lat.soulware.sgt.plots.domain.model.BoundingBox
import lat.soulware.sgt.plots.domain.model.PlotFootprint
import lat.soulware.sgt.plots.domain.model.PlotsInView
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sinh
import kotlin.math.tan

internal const val PLOT_OUTLINE_ZOOM = 12
private const val CELL_ZOOM_OFFSET = 2
private const val CELL_MARGIN = 0.42
private const val MAX_LATITUDE = 85.0511
private const val MAX_VIEW_CELLS = 48

/** The same Web Mercator cells and margin used by the web map. */
internal data class PlotCell(val zoom: Int, val x: Int, val y: Int) {
    fun parent(): PlotCell? = if (zoom == 0) null else PlotCell(zoom - 1, x shr 1, y shr 1)

    fun bounds(): BoundingBox {
        val side = 1 shl zoom
        fun longitude(index: Int) = index.toDouble() / side * 360 - 180
        fun latitude(index: Int) = Math.toDegrees(atan(sinh(PI - 2 * PI * index / side)))
        return BoundingBox(longitude(x), latitude(y + 1), longitude(x + 1), latitude(y))
    }
}

internal fun cellsAround(view: BoundingBox, mapZoom: Double): List<PlotCell> {
    val width = (view.east - view.west).coerceAtLeast(0.0)
    val height = (view.north - view.south).coerceAtLeast(0.0)
    val preferredZoom = (floor(mapZoom).toInt() - CELL_ZOOM_OFFSET).coerceIn(0, PLOT_OUTLINE_ZOOM - CELL_ZOOM_OFFSET)
    for (zoom in preferredZoom downTo 0) {
        val side = 1 shl zoom
        val west = longitudeIndex(view.west - width * CELL_MARGIN, side)
        val east = longitudeIndex(view.east + width * CELL_MARGIN, side)
        val north = latitudeIndex(view.north + height * CELL_MARGIN, side)
        val south = latitudeIndex(view.south - height * CELL_MARGIN, side)
        if ((east - west + 1) * (south - north + 1) <= MAX_VIEW_CELLS) {
            return (west..east).flatMap { x -> (north..south).map { y -> PlotCell(zoom, x, y) } }
        }
    }
    return emptyList()
}

private fun longitudeIndex(longitude: Double, side: Int): Int =
    floor((longitude.coerceIn(-180.0, 180.0) + 180) / 360 * side).toInt().coerceIn(0, side - 1)

private fun latitudeIndex(latitude: Double, side: Int): Int {
    val radians = Math.toRadians(latitude.coerceIn(-MAX_LATITUDE, MAX_LATITUDE))
    val fraction = (1 - ln(tan(radians) + 1 / cos(radians)) / PI) / 2
    return floor(fraction * side).toInt().coerceIn(0, side - 1)
}

/** A complete parent can supply its children, so a zoom or a small pan rarely reloads the same plots. */
internal class LoadedPlotCells(private val now: () -> Long = System::currentTimeMillis) {
    private data class Entry(val result: PlotsInView, val loadedAt: Long)

    private val loaded = linkedMapOf<PlotCell, Entry>()

    fun missing(cells: List<PlotCell>): List<PlotCell> = cells.filter { covering(it, fresh = true) == null }

    fun store(cell: PlotCell, result: PlotsInView) {
        loaded.remove(cell)
        loaded[cell] = Entry(result, now())
        if (loaded.size > MAX_CACHED_CELLS) loaded.remove(loaded.keys.first())
    }

    fun snapshot(cells: List<PlotCell>): PlotsInView {
        val covering = cells.mapNotNull { covering(it, fresh = false) }
        val plots = linkedMapOf<String, PlotFootprint>()
        covering.forEach { entry -> entry.result.plots.forEach { plots[it.id] = it } }
        return PlotsInView(plots.values.toList(), covering.any { it.result.truncated })
    }

    fun clear() = loaded.clear()

    private fun covering(cell: PlotCell, fresh: Boolean): Entry? {
        val at = now()
        fun usable(entry: Entry) = !fresh || at - entry.loadedAt < FRESH_MS
        loaded[cell]?.takeIf(::usable)?.let { return it }
        var parent = cell.parent()
        while (parent != null) {
            loaded[parent]?.takeIf { usable(it) && !it.result.truncated }?.let { return it }
            parent = parent.parent()
        }
        return null
    }

    private companion object {
        const val FRESH_MS = 60_000L
        const val MAX_CACHED_CELLS = 96
    }
}
