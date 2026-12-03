package lat.soulware.sgt.beneficiaries.domain.model

/**
 * The documents a beneficiary is known by, as sgt and the beneficiary registry name them, and the
 * numbers each carries, checked the same way they check them.
 */
enum class LegalDocumentType(private val format: Regex, val maxLength: Int, val numeric: Boolean) {
    DNI(Regex("^\\d{8}$"), maxLength = 8, numeric = true),
    FOREIGNER_ID_CARD(Regex("^[A-Za-z0-9]{9,12}$"), maxLength = 12, numeric = false),
    PASSPORT(Regex("^[A-Za-z0-9]{6,12}$"), maxLength = 12, numeric = false);

    fun accepts(number: String): Boolean = format.matches(number)
}

/** A beneficiary's legal document. */
data class LegalDocument(val type: LegalDocumentType, val number: String) {
    /** Whether the number is a whole one for its kind of document, so worth asking the registry about. */
    val isComplete: Boolean get() = type.accepts(number)
}

/** Someone the beneficiary registry holds, named as it names them. */
data class Beneficiary(val document: LegalDocument, val fullName: String)
