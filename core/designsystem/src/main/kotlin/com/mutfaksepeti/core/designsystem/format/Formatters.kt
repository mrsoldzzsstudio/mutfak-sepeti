package com.mutfaksepeti.core.designsystem.format

import com.mutfaksepeti.core.model.BaseUnit

/** Human-friendly Turkish quantity: "5 L", "1,65 kg", "500 g", "30 adet". */
fun formatQuantity(unit: BaseUnit, qty: Long): String {
    fun dec(x: Double): String {
        val s = "%.2f".format(java.util.Locale.ROOT, x).trimEnd('0').trimEnd('.')
        return s.replace('.', ',')
    }
    return when (unit) {
        BaseUnit.G -> if (qty >= 1000) "${dec(qty / 1000.0)} kg" else "$qty g"
        BaseUnit.ML -> if (qty >= 1000) "${dec(qty / 1000.0)} L" else "$qty ml"
        BaseUnit.PIECE -> "$qty adet"
    }
}

private val TR_MONTHS = listOf(
    "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
    "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık",
)

/** ISO date (yyyy-MM-dd) → "7 Aralık". */
fun formatDayMonth(isoDate: String): String {
    val parts = isoDate.split("-")
    if (parts.size != 3) return isoDate
    val month = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return isoDate
    return "${parts[2].trimStart('0')} ${TR_MONTHS[month - 1]}"
}
