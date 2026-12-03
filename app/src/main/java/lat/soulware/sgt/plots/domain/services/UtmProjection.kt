package lat.soulware.sgt.plots.domain.services

import lat.soulware.sgt.plots.domain.model.LngLat
import lat.soulware.sgt.plots.domain.model.Perimeter
import lat.soulware.sgt.plots.domain.model.SurveyPoint
import lat.soulware.sgt.plots.domain.model.UtmZone
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Turns points of a southern UTM zone into longitude and latitude, by the inverse transverse
 * Mercator series (Snyder, Map Projections: A Working Manual, 1987), the same the web application
 * uses: accurate to well under a metre within a zone, enough to show a plot where it lies.
 */
object UtmProjection {

    /** WGS 84, the ellipsoid UTM zones are drawn on. */
    private const val SEMI_MAJOR_AXIS = 6_378_137.0
    private const val FLATTENING = 1 / 298.257_223_563
    private const val SCALE_ON_CENTRAL_MERIDIAN = 0.9996
    private const val FALSE_EASTING = 500_000.0

    /** Southern zones count northing up from 10 000 km south of the equator, so it never goes negative. */
    private const val FALSE_NORTHING_SOUTH = 10_000_000.0

    private const val ECCENTRICITY_SQUARED = FLATTENING * (2 - FLATTENING)
    private const val SECOND_ECCENTRICITY_SQUARED = ECCENTRICITY_SQUARED / (1 - ECCENTRICITY_SQUARED)

    fun toLngLat(point: SurveyPoint, zone: UtmZone): LngLat {
        val e2 = ECCENTRICITY_SQUARED
        val ep2 = SECOND_ECCENTRICITY_SQUARED
        val x = point.easting - FALSE_EASTING
        val meridionalArc = (point.northing - FALSE_NORTHING_SOUTH) / SCALE_ON_CENTRAL_MERIDIAN

        val mu = meridionalArc / (SEMI_MAJOR_AXIS * (1 - e2 / 4 - 3 * e2.pow(2) / 64 - 5 * e2.pow(3) / 256))
        val e1 = (1 - sqrt(1 - e2)) / (1 + sqrt(1 - e2))
        val footprintLatitude = mu +
            (3 * e1 / 2 - 27 * e1.pow(3) / 32) * sin(2 * mu) +
            (21 * e1.pow(2) / 16 - 55 * e1.pow(4) / 32) * sin(4 * mu) +
            (151 * e1.pow(3) / 96) * sin(6 * mu) +
            (1097 * e1.pow(4) / 512) * sin(8 * mu)

        val sinLatitude = sin(footprintLatitude)
        val cosLatitude = cos(footprintLatitude)
        val tanLatitude = tan(footprintLatitude)
        val radiusInPrimeVertical = SEMI_MAJOR_AXIS / sqrt(1 - e2 * sinLatitude.pow(2))
        val radiusInMeridian = SEMI_MAJOR_AXIS * (1 - e2) / (1 - e2 * sinLatitude.pow(2)).pow(1.5)
        val t = tanLatitude.pow(2)
        val c = ep2 * cosLatitude.pow(2)
        val d = x / (radiusInPrimeVertical * SCALE_ON_CENTRAL_MERIDIAN)

        val latitude = footprintLatitude -
            (radiusInPrimeVertical * tanLatitude / radiusInMeridian) *
            (
                d.pow(2) / 2 -
                    (5 + 3 * t + 10 * c - 4 * c.pow(2) - 9 * ep2) * d.pow(4) / 24 +
                    (61 + 90 * t + 298 * c + 45 * t.pow(2) - 252 * ep2 - 3 * c.pow(2)) * d.pow(6) / 720
                )
        val longitudeFromCentralMeridian = (
            d -
                (1 + 2 * t + c) * d.pow(3) / 6 +
                (5 - 2 * c + 28 * t - 3 * c.pow(2) + 8 * ep2 + 24 * t.pow(2)) * d.pow(5) / 120
            ) / cosLatitude
        val centralMeridian = zone.number * 6 - 183

        return LngLat(
            longitude = centralMeridian + Math.toDegrees(longitudeFromCentralMeridian),
            latitude = Math.toDegrees(latitude),
        )
    }

    /** The perimeter on WGS 84, as a closed ring: its first point again at the end. */
    fun ringOf(perimeter: Perimeter, zone: UtmZone): List<LngLat> {
        val ring = perimeter.points.map { toLngLat(it, zone) }
        return if (ring.isEmpty()) ring else ring + ring.first()
    }
}
