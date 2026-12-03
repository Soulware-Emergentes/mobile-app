package lat.soulware.sgt.shared.presentation

import lat.soulware.sgt.beneficiaries.domain.model.LegalDocumentType
import lat.soulware.sgt.R
import java.text.NumberFormat
import java.util.Locale

/** Numbers in English, with a decimal point, and dates as day/month/year, as the app's screens show them. */
object Formats {
    private val english: Locale = Locale.US

    fun hectares(value: Double): String = NumberFormat.getNumberInstance(english).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 4
    }.format(value)

    fun metres(value: Double): String = NumberFormat.getNumberInstance(english).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }.format(value)

    fun fileSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${(bytes + 1023) / 1024} KB"
        else -> NumberFormat.getNumberInstance(english).apply { maximumFractionDigits = 1 }.format(bytes / (1024.0 * 1024.0)) + " MB"
    }

    /** sgt's ISO 8601 local date and time, such as `2026-12-02T10:15:30.12`, as `02/12/2026 10:15`. */
    fun dateTime(iso: String?): String? {
        if (iso == null || iso.length < 16) return iso
        val (date, time) = iso.split('T', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        val (year, month, day) = date.split('-').takeIf { it.size == 3 } ?: return iso
        return "$day/$month/$year ${time.take(5)}".trim()
    }

    /** The resource naming a kind of document. */
    fun documentTypeName(type: LegalDocumentType): Int = when (type) {
        LegalDocumentType.DNI -> R.string.document_type_dni
        LegalDocumentType.FOREIGNER_ID_CARD -> R.string.document_type_foreigner
        LegalDocumentType.PASSPORT -> R.string.document_type_passport
    }
}
