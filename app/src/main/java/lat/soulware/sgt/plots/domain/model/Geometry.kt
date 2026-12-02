package lat.soulware.sgt.plots.domain.model

import kotlin.math.abs

/** A corner of a plot's perimeter, in metres on its UTM zone's grid, as a total station measures it. */
data class SurveyPoint(val easting: Double, val northing: Double)

/** A point on WGS 84, as maps draw it. */
data class LngLat(val longitude: Double, val latitude: Double)

/** The southern UTM zones Peru's plots are surveyed in. */
enum class UtmZone(val number: Int) {
    ZONE_17S(17),
    ZONE_18S(18),
    ZONE_19S(19);

    /** How surveyors write it, such as `18S`. */
    val label: String get() = "${number}S"

    companion object {
        /** The design offers no choice of zone yet, as on the web: plots are surveyed in 18S. */
        val DEFAULT = ZONE_18S
    }
}

/**
 * A plot's perimeter: its corners in the order they were surveyed, the ring left open. It closes
 * with three corners at least.
 */
data class Perimeter(val points: List<SurveyPoint>) {

    val closes: Boolean get() = points.size >= MIN_VERTICES

    /**
     * The area the closed perimeter encloses, by the shoelace formula, as the web application
     * works it out; UTM metres make it square metres.
     */
    val areaSquareMetres: Double
        get() {
            if (!closes) return 0.0
            var twiceTheArea = 0.0
            points.forEachIndexed { index, point ->
                val next = points[(index + 1) % points.size]
                twiceTheArea += point.easting * next.northing - next.easting * point.northing
            }
            return abs(twiceTheArea) / 2
        }

    val areaHectares: Double get() = areaSquareMetres / SQUARE_METRES_PER_HECTARE

    companion object {
        const val MIN_VERTICES = 3
        private const val SQUARE_METRES_PER_HECTARE = 10_000.0
    }
}

/** A rectangle on WGS 84, which sgt takes as `west,south,east,north` to answer the plots in it. */
data class BoundingBox(val west: Double, val south: Double, val east: Double, val north: Double) {

    /** As sgt's `bbox` parameter takes it, six decimals being well under a metre. */
    fun asQuery(): String = listOf(west, south, east, north).joinToString(",") { "%.6f".format(java.util.Locale.ROOT, it) }

    companion object {
        fun around(ring: List<LngLat>): BoundingBox = BoundingBox(
            west = ring.minOf { it.longitude },
            south = ring.minOf { it.latitude },
            east = ring.maxOf { it.longitude },
            north = ring.maxOf { it.latitude },
        )
    }
}
