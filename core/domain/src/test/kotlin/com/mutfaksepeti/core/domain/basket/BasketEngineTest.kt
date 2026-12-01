package com.mutfaksepeti.core.domain.basket

import com.mutfaksepeti.core.model.BaseUnit
import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.FreshnessBadge
import com.mutfaksepeti.core.model.Kurus
import com.mutfaksepeti.core.model.ResolvedPrice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BasketEngineTest {

    private fun product(id: String, unit: BaseUnit = BaseUnit.PIECE) =
        CanonicalProduct(id, id, "cat", unit, 1, 1, 1, isOnboardingDefault = true, isCore35 = true)

    private fun price(id: String, chain: Chain, lira: Long, pack: Long = 1) =
        ResolvedPrice(id, chain, "$id@${chain.id}", pack, Kurus.ofLira(lira), null, FreshnessBadge.BASELINE, 0.9, 1)

    private val engine = BasketEngine()
    private val twoChains = listOf(Chain.BIM, Chain.MIGROS)

    @Test
    fun singleStoreTotalsRoundUpToWholePacks() {
        val oil = product("oil", BaseUnit.ML)
        val result = engine.compare(
            basket = listOf(BasketLine(oil, 5000)),
            prices = listOf(price("oil", Chain.BIM, 100, pack = 2000), price("oil", Chain.MIGROS, 260, pack = 5000)),
            chains = twoChains,
        )
        val bim = result.singleStore.first { it.chain == Chain.BIM }
        assertEquals(3, bim.lines.single().packs) // 5 L needs 3 × 2 L
        assertEquals(Kurus.ofLira(300), bim.total)
        assertEquals(Chain.MIGROS, result.cheapest?.chain) // 260 < 300
    }

    @Test
    fun suggestsSplitWhenSavingsAreMeaningful() {
        val items = (1..6).map { product("p$it") }
        // BİM is much cheaper on p1–p3, Migros on p4–p6.
        val prices = items.flatMapIndexed { i, p ->
            val bimCheap = i < 3
            listOf(price(p.id, Chain.BIM, if (bimCheap) 100 else 200), price(p.id, Chain.MIGROS, if (bimCheap) 200 else 100))
        }
        val result = engine.compare(items.map { BasketLine(it, 1) }, prices, twoChains)

        val split = assertNotNull(result.split)
        assertEquals(Kurus.ofLira(600), split.total)
        assertEquals(Kurus.ofLira(300), split.savings) // best single = 900
        assertEquals(3, split.first.lines.size)
        assertEquals(3, split.second.lines.size)
    }

    @Test
    fun noSplitWhenSavingsBelowThreshold() {
        val items = (1..4).map { product("p$it") }
        val prices = items.flatMapIndexed { i, p ->
            listOf(price(p.id, Chain.BIM, if (i < 2) 100 else 110), price(p.id, Chain.MIGROS, if (i < 2) 110 else 100))
        }
        // Single best = 420, split = 400 → saves 20 ₺ < max(50 ₺, 5%)
        val result = engine.compare(items.map { BasketLine(it, 1) }, prices, twoChains)
        assertNull(result.split)
    }

    @Test
    fun storeWithTooFewItemsIsMergedAway() {
        val items = (1..5).map { product("p$it") }
        // Migros cheaper only on p1 (by a lot) → a 1-item Migros trip is not allowed (minItemsPerStore = 2).
        val prices = items.flatMapIndexed { i, p ->
            listOf(price(p.id, Chain.BIM, if (i == 0) 500 else 100), price(p.id, Chain.MIGROS, if (i == 0) 100 else 200))
        }
        val result = engine.compare(items.map { BasketLine(it, 1) }, prices, twoChains)
        assertNull(result.split)
        assertEquals(Chain.BIM, result.cheapest?.chain)
    }

    @Test
    fun lowCoverageChainIsIneligibleAndMissingItemsAreImputed() {
        val items = (1..4).map { product("p$it") }
        val prices = items.map { price(it.id, Chain.BIM, 100) } +
            price("p1", Chain.TARIM_KREDI, 10) // only 1/4 priced
        val result = engine.compare(items.map { BasketLine(it, 1) }, prices, listOf(Chain.BIM, Chain.TARIM_KREDI))

        val tk = result.singleStore.first { it.chain == Chain.TARIM_KREDI }
        assertFalse(tk.isEligible)
        assertEquals(3, tk.lines.count { it.isImputed })
        assertEquals(Chain.BIM, result.cheapest?.chain)
        assertTrue(result.singleStore.last().chain == Chain.TARIM_KREDI)
    }

    @Test
    fun itemsWithoutAnyPriceAreReportedAsUnpriced() {
        val known = product("known")
        val longTail = product("long_tail")
        val result = engine.compare(
            listOf(BasketLine(known, 1), BasketLine(longTail, 1)),
            listOf(price("known", Chain.BIM, 10), price("known", Chain.MIGROS, 12)),
            twoChains,
        )
        assertEquals(listOf(longTail), result.unpriced)
        assertEquals(1, result.cheapest?.consideredCount)
    }
}
