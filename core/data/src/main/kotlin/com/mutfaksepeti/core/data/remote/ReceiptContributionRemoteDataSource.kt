package com.mutfaksepeti.core.data.remote

import com.mutfaksepeti.core.domain.receipt.PiiSanitizer
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** One strictly anonymized price observation sent after explicit user confirmation. */
data class AnonymizedPriceItem(
    val canonicalId: String,
    val labelTr: String,
    val packQty: Long,
    val priceKurus: Long,
)

@Serializable
data class ReceiptContributionResultDto(
    @SerialName("accepted_count") val acceptedCount: Int = 0,
    @SerialName("pending_count") val pendingCount: Int = 0,
    @SerialName("rejected_count") val rejectedCount: Int = 0,
)

/** Abstraction over Supabase `submit_anonymized_receipt_prices` RPC for unit testing. */
interface ReceiptContributionRemoteDataSource {
    suspend fun submitPrices(
        chainId: String,
        districtId: String,
        observedOn: String,
        items: List<AnonymizedPriceItem>,
    ): ReceiptContributionResultDto
}

class SupabaseReceiptContributionRemoteDataSource(
    private val client: SupabaseClient,
) : ReceiptContributionRemoteDataSource {

    override suspend fun submitPrices(
        chainId: String,
        districtId: String,
        observedOn: String,
        items: List<AnonymizedPriceItem>,
    ): ReceiptContributionResultDto {
        // Defensive KVKK guard: never transmit any label containing PII patterns.
        val safeItems = items.map { item ->
            val safeLabel = if (PiiSanitizer.containsPii(item.labelTr)) "" else item.labelTr.take(120)
            item.copy(labelTr = safeLabel)
        }
        val params = buildJsonObject {
            put("p_chain_id", chainId)
            put("p_district_id", districtId)
            put("p_observed_on", observedOn)
            put(
                "p_items",
                buildJsonArray {
                    safeItems.forEach { item ->
                        add(
                            buildJsonObject {
                                put("canonical_id", item.canonicalId)
                                put("label_tr", item.labelTr)
                                put("pack_qty", item.packQty)
                                put("price_kurus", item.priceKurus)
                            },
                        )
                    }
                },
            )
        }
        val rows = client.postgrest
            .rpc(function = "submit_anonymized_receipt_prices", parameters = params)
            .decodeList<ReceiptContributionResultDto>()
        return rows.firstOrNull() ?: ReceiptContributionResultDto()
    }
}
