package lat.soulware.sgt.beneficiaries.application

import lat.soulware.sgt.beneficiaries.domain.model.Beneficiary
import lat.soulware.sgt.beneficiaries.domain.model.LegalDocument
import lat.soulware.sgt.beneficiaries.domain.ports.BeneficiaryRegistry
import lat.soulware.sgt.shared.domain.Outcome

/** Checks a plot's owner is in the beneficiary registry before the plot is registered to them. */
class FindBeneficiary(private val registry: BeneficiaryRegistry) {
    /** @return who holds `document`, null when nobody does; an incomplete number is never asked about */
    suspend operator fun invoke(document: LegalDocument): Outcome<Beneficiary?> =
        if (document.isComplete) registry.holderOf(document) else Outcome.Success(null)
}
