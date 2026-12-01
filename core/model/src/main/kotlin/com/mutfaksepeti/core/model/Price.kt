package com.mutfaksepeti.core.model

/**
 * Freshness badge shown next to every price (decision D7).
 * - [VERIFIED_TODAY] "Bugün doğrulandı" — observed today (founder baseline or receipt)
 * - [AKTUEL] "Aktüel" — active weekly catalog promo
 * - [COMMUNITY] "Topluluk" — mostly backed by user receipts
 * - [BASELINE] "X gün önce" — curated baseline, older than today
 * - [ESTIMATED] "Tahmini" — low confidence or imputed
 */
enum class FreshnessBadge { VERIFIED_TODAY, AKTUEL, COMMUNITY, BASELINE, ESTIMATED }

/**
 * Best known price for a canonical product at a chain, in the user's district.
 * Produced server-side by the price resolver (`get_resolved_prices` RPC); the app never talks to a source directly.
 */
data class ResolvedPrice(
    val canonicalId: String,
    val chain: Chain,
    /** Store-specific product label, e.g. "Dost Ayçiçek Yağı 5 L". */
    val label: String,
    /** Pack size in the canonical product's base unit. */
    val packQty: Long,
    val price: Kurus,
    val regularPrice: Kurus? = null,
    val badge: FreshnessBadge,
    val confidence: Double,
    val ageDays: Int,
)

/** A weekly catalog ("Aktüel") deal matched against the user's basket. */
data class AktuelDeal(
    val chain: Chain,
    val canonicalId: String,
    val label: String,
    val promoPrice: Kurus,
    val regularPrice: Kurus?,
    /** ISO date (yyyy-MM-dd), inclusive. */
    val validUntil: String,
)
