package com.mutfaksepeti.core.domain.share

import com.mutfaksepeti.core.domain.basket.BasketComparison
import com.mutfaksepeti.core.domain.basket.LineCost
import com.mutfaksepeti.core.domain.text.TurkishSuffix

/**
 * Builds the WhatsApp shopping list (copy deck §5) in natural Turkish, grouped by store.
 * Uses WhatsApp markdown (*bold*, _italic_).
 */
object WhatsAppListFormatter {

    const val SHARE_URL = "https://play.google.com/store/apps/details?id=com.mutfaksepeti.app"

    fun format(comparison: BasketComparison): String? {
        val cheapest = comparison.cheapest ?: return null
        val sb = StringBuilder()
        sb.appendLine("🛒 *Bu haftanın market listesi*")

        val split = comparison.split
        if (split != null) {
            sb.appendLine("Toplam: *${split.total.format(false)}* · Tek markete göre *${split.savings.format(false)} kârdayız* 🎉")
            listOf(split.first, split.second).forEach { store ->
                sb.appendLine()
                sb.appendLine("*${store.chain.displayName}* (${store.total.format(false)})")
                store.lines.forEach { sb.appendLine(bullet(it)) }
            }
        } else {
            sb.appendLine("Hepsi *${TurkishSuffix.ablative(cheapest.chain.displayName)}*, toplam *${cheapest.total.format(false)}*")
            sb.appendLine()
            cheapest.lines.forEach { sb.appendLine(bullet(it)) }
        }

        if (comparison.unpriced.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("_Ayrıca:_ " + comparison.unpriced.joinToString(", ") { it.nameTr })
        }
        sb.appendLine()
        sb.append("_Mutfak Sepeti ile hesaplandı_ 👉 $SHARE_URL")
        return sb.toString()
    }

    private fun bullet(line: LineCost): String {
        val price = line.price ?: return "• ${line.product.nameTr} _(fiyat tahmini)_"
        return if (line.packs > 1) "• ${price.label} × ${line.packs}" else "• ${price.label}"
    }
}
