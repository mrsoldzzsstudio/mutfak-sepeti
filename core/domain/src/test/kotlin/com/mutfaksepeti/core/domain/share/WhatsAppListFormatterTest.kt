package com.mutfaksepeti.core.domain.share

import com.mutfaksepeti.core.domain.basket.BasketEngine
import com.mutfaksepeti.core.domain.basket.BasketLine
import com.mutfaksepeti.core.model.BaseUnit
import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.FreshnessBadge
import com.mutfaksepeti.core.model.Kurus
import com.mutfaksepeti.core.model.ResolvedPrice
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WhatsAppListFormatterTest {

    private fun product(id: String, name: String) =
        CanonicalProduct(id, name, "cat", BaseUnit.PIECE, 1, 1, 1, isOnboardingDefault = true, isCore35 = true)

    private fun price(id: String, label: String, chain: Chain, lira: Long) =
        ResolvedPrice(id, chain, label, 1, Kurus.ofLira(lira), null, FreshnessBadge.BASELINE, 0.9, 1)

    @Test
    fun splitListIsGroupedByStore() {
        val items = listOf(product("a", "Yumurta"), product("b", "Çay"), product("c", "Kıyma"), product("d", "Peynir"))
        val prices = listOf(
            price("a", "Yumurta 30'lu", Chain.BIM, 100), price("a", "Yumurta 30'lu", Chain.MIGROS, 300),
            price("b", "Çay 1 kg", Chain.BIM, 100), price("b", "Çay 1 kg", Chain.MIGROS, 300),
            price("c", "Kıyma 1 kg", Chain.BIM, 300), price("c", "Kıyma 1 kg", Chain.MIGROS, 100),
            price("d", "Peynir 1 kg", Chain.BIM, 300), price("d", "Peynir 1 kg", Chain.MIGROS, 100),
        )
        val comparison = BasketEngine().compare(items.map { BasketLine(it, 1) }, prices, listOf(Chain.BIM, Chain.MIGROS))
        val text = assertNotNull(WhatsAppListFormatter.format(comparison))

        assertTrue("kârdayız" in text, text)
        assertTrue("*BİM*" in text && "*Migros*" in text, text)
        assertTrue(text.indexOf("Yumurta 30'lu") < text.indexOf("*Migros*"), text)
        assertTrue(text.endsWith(WhatsAppListFormatter.SHARE_URL))
    }

    @Test
    fun singleStoreUsesAblativeSuffix() {
        val items = listOf(product("a", "Yumurta"), product("b", "Çay"))
        val prices = listOf(
            price("a", "Yumurta 30'lu", Chain.SOK, 100), price("a", "Yumurta 30'lu", Chain.MIGROS, 110),
            price("b", "Çay 1 kg", Chain.SOK, 100), price("b", "Çay 1 kg", Chain.MIGROS, 110),
        )
        val comparison = BasketEngine().compare(items.map { BasketLine(it, 1) }, prices, listOf(Chain.SOK, Chain.MIGROS))
        val text = assertNotNull(WhatsAppListFormatter.format(comparison))
        assertTrue("Hepsi *ŞOK'tan*" in text, text)
    }
}
