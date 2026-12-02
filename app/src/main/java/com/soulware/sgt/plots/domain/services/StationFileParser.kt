package com.soulware.sgt.plots.domain.services

import com.soulware.sgt.plots.domain.model.SurveyPoint

/**
 * Reads a total station export in PNEZD order (point, northing, easting, elevation, description),
 * one point per line, its values separated by commas, semicolons, tabs or spaces, as the web
 * application does. Lines whose northing and easting are not numbers, such as a header, are skipped.
 */
object StationFileParser {

    private val separators = Regex("[,;\\t ]+")

    fun parse(text: String): List<SurveyPoint> = text.lineSequence()
        .map { line -> line.trim().split(separators) }
        .mapNotNull { values ->
            val northing = values.getOrNull(1)?.toDoubleOrNull()
            val easting = values.getOrNull(2)?.toDoubleOrNull()
            if (northing != null && easting != null && northing.isFinite() && easting.isFinite()) {
                SurveyPoint(easting = easting, northing = northing)
            } else {
                null
            }
        }
        .toList()
}
