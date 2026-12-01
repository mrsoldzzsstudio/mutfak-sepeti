package com.mutfaksepeti.core.model

/**
 * Supermarket chains supported in the MVP.
 * [displayName] is the user-facing Turkish brand spelling (note the dotted capital İ in BİM).
 * Never render chain logos (ADR-0004).
 */
enum class Chain(val id: String, val displayName: String) {
    BIM("BIM", "BİM"),
    A101("A101", "A101"),
    SOK("SOK", "ŞOK"),
    MIGROS("MIGROS", "Migros"),
    TARIM_KREDI("TARIM_KREDI", "Tarım Kredi");

    companion object {
        fun fromId(id: String): Chain? = entries.firstOrNull { it.id == id }
    }
}
