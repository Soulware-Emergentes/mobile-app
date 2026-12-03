package lat.soulware.sgt.plots.domain.ports

/** Reads the file a person picked on their phone, wherever it lives. */
interface StationFileReader {

    /**
     * @param reference what the phone names the picked file by
     * @param maxBytes  the largest file to read; a larger one is answered without its text
     */
    suspend fun read(reference: String, maxBytes: Long): StationFileContent
}

/** A picked file, read or not. */
sealed interface StationFileContent {
    data class Read(val name: String, val sizeBytes: Long, val text: String) : StationFileContent

    data class TooLarge(val name: String, val sizeBytes: Long) : StationFileContent

    data object Unreadable : StationFileContent
}
