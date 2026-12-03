package lat.soulware.sgt.plots.domain.services

import lat.soulware.sgt.plots.domain.model.LngLat
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

/**
 * Whether two plots look like they share ground, as a first hint before sgt, which measures the
 * area they share and has the final say. It finds a plot crossing another, lying inside it, or being
 * the same, and lets plots that only meet along an edge or at a corner through, as sgt does. It does
 * not measure how much they share, so a sliver sgt would tolerate still shows up here. The web
 * application's own check, ported.
 *
 * Rings are closed: their first point again at the end.
 */
object OverlapDetector {

    /** Below this, in degrees (about a tenth of a millimetre), two points or a point and an edge meet. */
    private const val MEETING_DISTANCE = 1e-9

    fun overlaps(first: List<LngLat>, second: List<LngLat>): Boolean {
        if (first.size < 4 || second.size < 4 || !boundsMeet(first, second)) {
            return false
        }
        return edgesCross(first, second) ||
            pointsOf(first).any { strictlyInside(it, second) } ||
            pointsOf(second).any { strictlyInside(it, first) }
    }

    /** The corners and one point well inside, which tells a plot lying exactly on another. */
    private fun pointsOf(ring: List<LngLat>): List<LngLat> = interiorPoint(ring)?.let { ring + it } ?: ring

    private fun boundsMeet(a: List<LngLat>, b: List<LngLat>): Boolean =
        a.minOf { it.longitude } < b.maxOf { it.longitude } &&
            b.minOf { it.longitude } < a.maxOf { it.longitude } &&
            a.minOf { it.latitude } < b.maxOf { it.latitude } &&
            b.minOf { it.latitude } < a.maxOf { it.latitude }

    /** Whether an edge of one ring crosses an edge of the other through both, not just touching. */
    private fun edgesCross(a: List<LngLat>, b: List<LngLat>): Boolean {
        for (i in 0 until a.size - 1) {
            for (j in 0 until b.size - 1) {
                if (crossThrough(a[i], a[i + 1], b[j], b[j + 1])) return true
            }
        }
        return false
    }

    private fun crossThrough(p: LngLat, q: LngLat, r: LngLat, s: LngLat): Boolean =
        side(r, s, p) * side(r, s, q) < 0 && side(p, q, r) * side(p, q, s) < 0

    /** Which side of the line from a to b the point lies on: positive, negative, or zero when on it. */
    private fun side(a: LngLat, b: LngLat, point: LngLat): Double {
        val cross = (b.longitude - a.longitude) * (point.latitude - a.latitude) -
            (b.latitude - a.latitude) * (point.longitude - a.longitude)
        return if (abs(cross) < MEETING_DISTANCE * MEETING_DISTANCE) 0.0 else sign(cross)
    }

    /** Inside the ring and not on its edge, by casting a ray east and counting the edges it crosses. */
    private fun strictlyInside(point: LngLat, ring: List<LngLat>): Boolean {
        var inside = false
        var j = ring.size - 2
        for (i in 0 until ring.size - 1) {
            val pi = ring[i]
            val pj = ring[j]
            if (onEdge(point, pj, pi)) return false
            val crosses = (pi.latitude > point.latitude) != (pj.latitude > point.latitude) &&
                point.longitude < (pj.longitude - pi.longitude) * (point.latitude - pi.latitude) /
                (pj.latitude - pi.latitude) + pi.longitude
            if (crosses) inside = !inside
            j = i
        }
        return inside
    }

    private fun onEdge(point: LngLat, a: LngLat, b: LngLat): Boolean {
        if (side(a, b, point) != 0.0) return false
        return min(a.longitude, b.longitude) - MEETING_DISTANCE <= point.longitude &&
            point.longitude <= max(a.longitude, b.longitude) + MEETING_DISTANCE &&
            min(a.latitude, b.latitude) - MEETING_DISTANCE <= point.latitude &&
            point.latitude <= max(a.latitude, b.latitude) + MEETING_DISTANCE
    }

    /**
     * A point inside the ring: its centroid when that falls inside, as it does for most plots, or
     * else the middle of the first stretch inside along the horizontal line through the centroid.
     */
    private fun interiorPoint(ring: List<LngLat>): LngLat? {
        val centroid = centroidOf(ring) ?: return null
        if (strictlyInside(centroid, ring)) return centroid

        val y = centroid.latitude
        val crossings = (0 until ring.size - 1).mapNotNull { i ->
            val (x1, y1) = ring[i]
            val (x2, y2) = ring[i + 1]
            if ((y1 > y) != (y2 > y)) x1 + (y - y1) * (x2 - x1) / (y2 - y1) else null
        }.sorted()
        return if (crossings.size >= 2) LngLat((crossings[0] + crossings[1]) / 2, y) else null
    }

    private fun centroidOf(ring: List<LngLat>): LngLat? {
        var twiceTheArea = 0.0
        var x = 0.0
        var y = 0.0
        for (i in 0 until ring.size - 1) {
            val (x1, y1) = ring[i]
            val (x2, y2) = ring[i + 1]
            val cross = x1 * y2 - x2 * y1
            twiceTheArea += cross
            x += (x1 + x2) * cross
            y += (y1 + y2) * cross
        }
        return if (twiceTheArea == 0.0) null else LngLat(x / (3 * twiceTheArea), y / (3 * twiceTheArea))
    }
}
