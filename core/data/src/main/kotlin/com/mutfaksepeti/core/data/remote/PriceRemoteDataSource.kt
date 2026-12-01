package com.mutfaksepeti.core.data.remote

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Wire DTO matching `public.get_resolved_prices(p_district_id, p_canonical_ids)`
 * (see `supabase/migrations/20261201000300_price_resolver.sql`).
 */
@Serializable
data class RemoteResolvedPriceDto(
    @SerialName("canonical_id") val canonicalId: String,
    @SerialName("chain_id") val chainId: String,
    @SerialName("label_tr") val labelTr: String,
    @SerialName("brand") val brand: String? = null,
    @SerialName("pack_qty") val packQty: Long,
    @SerialName("price_kurus") val priceKurus: Long,
    @SerialName("regular_price_kurus") val regularPriceKurus: Long? = null,
    @SerialName("is_promo") val isPromo: Boolean = false,
    @SerialName("promo_valid_to") val promoValidTo: String? = null,
    @SerialName("confidence") val confidence: Double = 0.0,
    @SerialName("age_days") val ageDays: Int = 0,
    @SerialName("badge") val badge: String = "BASELINE",
    @SerialName("scope") val scope: String = "NATIONAL",
)

/** Abstraction over the Supabase RPC so sync logic is unit-testable without network I/O. */
interface PriceRemoteDataSource {
    suspend fun fetchResolvedPrices(
        districtId: String,
        canonicalIds: Set<String>? = null,
    ): List<RemoteResolvedPriceDto>
}

class SupabasePriceRemoteDataSource(
    private val client: SupabaseClient,
) : PriceRemoteDataSource {

    override suspend fun fetchResolvedPrices(
        districtId: String,
        canonicalIds: Set<String>?,
    ): List<RemoteResolvedPriceDto> {
        val params = buildJsonObject {
            put("p_district_id", districtId)
            val ids = canonicalIds?.takeIf { it.isNotEmpty() }
            if (ids == null) {
                put("p_canonical_ids", JsonNull)
            } else {
                put(
                    "p_canonical_ids",
                    buildJsonArray { ids.forEach { add(it) } },
                )
            }
        }
        return client.postgrest
            .rpc(function = "get_resolved_prices", parameters = params)
            .decodeList<RemoteResolvedPriceDto>()
    }
}
