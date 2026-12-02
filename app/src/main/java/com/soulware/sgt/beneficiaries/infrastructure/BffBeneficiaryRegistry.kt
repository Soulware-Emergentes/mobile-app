package com.soulware.sgt.beneficiaries.infrastructure

import com.soulware.sgt.beneficiaries.domain.model.Beneficiary
import com.soulware.sgt.beneficiaries.domain.model.LegalDocument
import com.soulware.sgt.beneficiaries.domain.ports.BeneficiaryRegistry
import com.soulware.sgt.shared.domain.Outcome
import com.soulware.sgt.shared.domain.map
import com.soulware.sgt.shared.infrastructure.http.remoteCall
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.POST

/** The beneficiary registry's lookup, through the BFF with the person's own token for it. */
interface BeneficiariesApi {
    @POST("api/beneficiarios/beneficiaries/lookup")
    suspend fun lookup(@Body request: LookupRequest): LookupResponse
}

@Serializable
data class LegalDocumentDto(val type: String, val number: String)

@Serializable
data class LookupRequest(val legalDocuments: List<LegalDocumentDto>)

@Serializable
data class BeneficiaryDto(
    val legalDocument: LegalDocumentDto,
    val names: String,
    val paternalSurname: String,
    val maternalSurname: String? = null,
)

@Serializable
data class LookupResponse(val found: List<BeneficiaryDto> = emptyList(), val notFound: List<LegalDocumentDto> = emptyList())

class BffBeneficiaryRegistry(private val api: BeneficiariesApi) : BeneficiaryRegistry {

    override suspend fun holderOf(document: LegalDocument): Outcome<Beneficiary?> =
        remoteCall { api.lookup(LookupRequest(listOf(LegalDocumentDto(document.type.name, document.number)))) }
            .map { response ->
                response.found.firstOrNull()?.let { holder ->
                    Beneficiary(
                        document = document,
                        fullName = listOfNotNull(holder.names, holder.paternalSurname, holder.maternalSurname)
                            .filter { it.isNotBlank() }
                            .joinToString(" "),
                    )
                }
            }
}
