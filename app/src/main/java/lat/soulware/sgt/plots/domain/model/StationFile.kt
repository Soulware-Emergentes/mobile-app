package lat.soulware.sgt.plots.domain.model

/**
 * A total station's export, read: its points, which make up the plot's perimeter.
 *
 * @property name      the file's name, as the person sees it
 * @property sizeBytes its size
 */
data class StationFile(val name: String, val sizeBytes: Long, val perimeter: Perimeter) {
    companion object {
        /** The largest file the app takes, as the design sets: a total station's export is a few KB. */
        const val MAX_BYTES: Long = 20L * 1024 * 1024
    }
}
