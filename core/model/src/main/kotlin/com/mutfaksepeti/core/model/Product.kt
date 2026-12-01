package com.mutfaksepeti.core.model

/** Base unit for quantities: grams, millilitres or pieces. */
enum class BaseUnit { G, ML, PIECE }

data class Category(
    val id: String,
    val nameTr: String,
    val sortOrder: Int,
)

/**
 * A generic staple (e.g. "Beyaz peynir (tam yağlı)") that each chain maps to its own store products.
 * See `.agents/specs/staples-catalog.md`.
 */
data class CanonicalProduct(
    val id: String,
    val nameTr: String,
    val categoryId: String,
    val baseUnit: BaseUnit,
    /** Default household quantity in [baseUnit]. */
    val defaultQty: Long,
    val packMin: Long,
    val packMax: Long,
    val isOnboardingDefault: Boolean,
    /** Tier 1 "Çekirdek 35": founder-refreshed weekly (decision D7). */
    val isCore35: Boolean,
)

/** One line in "Evimin Sabit Sepeti". */
data class BasketItem(
    val canonicalId: String,
    /** Quantity in the product's base unit. */
    val qty: Long,
)
