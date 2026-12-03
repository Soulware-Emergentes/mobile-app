package lat.soulware.sgt.beneficiaries.domain.ports

import lat.soulware.sgt.beneficiaries.domain.model.Beneficiary
import lat.soulware.sgt.beneficiaries.domain.model.LegalDocument
import lat.soulware.sgt.shared.domain.Outcome

/** The program's beneficiary registry, which a plot's owner must be found in. */
interface BeneficiaryRegistry {
    /** @return who holds `document`, null when nobody in the registry does */
    suspend fun holderOf(document: LegalDocument): Outcome<Beneficiary?>
}
