package com.soulware.sgt.beneficiaries.domain

import com.soulware.sgt.beneficiaries.domain.model.LegalDocument
import com.soulware.sgt.beneficiaries.domain.model.LegalDocumentType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same formats sgt and the beneficiary registry check numbers against. */
class LegalDocumentTest {

    @Test
    fun `a DNI carries exactly eight digits`() {
        assertTrue(LegalDocument(LegalDocumentType.DNI, "87654321").isComplete)
        assertFalse(LegalDocument(LegalDocumentType.DNI, "8765432").isComplete)
        assertFalse(LegalDocument(LegalDocumentType.DNI, "8765432A").isComplete)
    }

    @Test
    fun `a foreigner ID card carries nine to twelve letters or digits`() {
        assertTrue(LegalDocument(LegalDocumentType.FOREIGNER_ID_CARD, "001234567").isComplete)
        assertFalse(LegalDocument(LegalDocumentType.FOREIGNER_ID_CARD, "12345678").isComplete)
    }

    @Test
    fun `a passport carries six to twelve letters or digits`() {
        assertTrue(LegalDocument(LegalDocumentType.PASSPORT, "AB1234").isComplete)
        assertFalse(LegalDocument(LegalDocumentType.PASSPORT, "AB-1234").isComplete)
    }
}
