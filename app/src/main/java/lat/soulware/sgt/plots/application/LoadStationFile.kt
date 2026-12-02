package lat.soulware.sgt.plots.application

import lat.soulware.sgt.plots.domain.model.Perimeter
import lat.soulware.sgt.plots.domain.model.StationFile
import lat.soulware.sgt.plots.domain.ports.StationFileContent
import lat.soulware.sgt.plots.domain.ports.StationFileReader
import lat.soulware.sgt.plots.domain.services.StationFileParser

/** Reads the total station's export a person picked and makes the plot's perimeter of it. */
class LoadStationFile(private val reader: StationFileReader) {

    suspend operator fun invoke(reference: String): StationFileLoad =
        when (val content = reader.read(reference, StationFile.MAX_BYTES)) {
            is StationFileContent.TooLarge -> StationFileLoad.TooLarge(content.name, content.sizeBytes)
            StationFileContent.Unreadable -> StationFileLoad.Unreadable
            is StationFileContent.Read -> {
                val points = StationFileParser.parse(content.text)
                when {
                    points.isEmpty() -> StationFileLoad.NoPoints(content.name)
                    points.size < Perimeter.MIN_VERTICES -> StationFileLoad.TooFewPoints(content.name, points.size)
                    else -> StationFileLoad.Loaded(StationFile(content.name, content.sizeBytes, Perimeter(points)))
                }
            }
        }
}

/** What reading a picked file came to. */
sealed interface StationFileLoad {
    data class Loaded(val file: StationFile) : StationFileLoad

    /** Larger than [StationFile.MAX_BYTES]. */
    data class TooLarge(val name: String, val sizeBytes: Long) : StationFileLoad

    /** No line of it reads as a point, as with a file that is not a total station's export. */
    data class NoPoints(val name: String) : StationFileLoad

    /** Fewer points than a perimeter closes with. */
    data class TooFewPoints(val name: String, val count: Int) : StationFileLoad

    data object Unreadable : StationFileLoad
}
