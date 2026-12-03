package lat.soulware.sgt.plots.infrastructure

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import lat.soulware.sgt.plots.domain.ports.StationFileContent
import lat.soulware.sgt.plots.domain.ports.StationFileReader
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Reads a file the person picked with the system's file picker, wherever it lives: the phone's
 * storage, a USB drive the total station's export was copied to, or a cloud drive.
 */
class ContentResolverStationFileReader(
    private val resolver: ContentResolver,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : StationFileReader {

    override suspend fun read(reference: String, maxBytes: Long): StationFileContent = withContext(io) {
        val uri = Uri.parse(reference)
        try {
            val (name, declaredSize) = describe(uri)
            if (declaredSize != null && declaredSize > maxBytes) {
                return@withContext StationFileContent.TooLarge(name, declaredSize)
            }
            val bytes = resolver.openInputStream(uri)?.use { input ->
                // Read one byte past the limit, so a file that declared no size is still caught.
                input.readNBytesCompat(maxBytes + 1)
            } ?: return@withContext StationFileContent.Unreadable
            if (bytes.size > maxBytes) {
                return@withContext StationFileContent.TooLarge(name, bytes.size.toLong())
            }
            StationFileContent.Read(name, bytes.size.toLong(), bytes.decodeToString())
        } catch (_: IOException) {
            StationFileContent.Unreadable
        } catch (_: SecurityException) {
            StationFileContent.Unreadable
        }
    }

    private fun describe(uri: Uri): Pair<String, Long?> =
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE)
                val name = if (nameColumn >= 0) cursor.getString(nameColumn) else null
                val size = if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) cursor.getLong(sizeColumn) else null
                (name ?: uri.lastPathSegment.orEmpty()) to size
            }
            ?: (uri.lastPathSegment.orEmpty() to null)

    /** `InputStream.readNBytes` only exists from API 33; this reads up to `limit` bytes on any. */
    private fun java.io.InputStream.readNBytesCompat(limit: Long): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (total < limit) {
            val read = read(buffer, 0, minOf(buffer.size.toLong(), limit - total).toInt())
            if (read < 0) break
            output.write(buffer, 0, read)
            total += read
        }
        return output.toByteArray()
    }
}
