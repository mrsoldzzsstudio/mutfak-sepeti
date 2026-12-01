package com.mutfaksepeti.core.domain.basket

import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.Kurus
import com.mutfaksepeti.core.model.ResolvedPrice

/** Tunables from `.agents/specs/data-model.md` §4. */
data class BasketEngineConfig(
    val minSplitSavings: Kurus = Kurus.ofLira(50),
    val minSplitSavingsRatio: Double = 0.05,
    val minItemsPerStore: Int = 2,
    val minCoverage: Double = 0.7,
)

data class BasketLine(val product: CanonicalProduct, val qty: Long)

/** How one basket line is fulfilled at a given chain. */
data class LineCost(
    val product: CanonicalProduct,
    val chain: Chain,
    val packs: Long,
    val cost: Kurus,
    /** Null when [isImputed]. */
    val price: ResolvedPrice?,
    /** True when the chain has no price and the cross-chain median was used ("tahmini"). */
    val isImputed: Boolean,
)

data class SingleStoreResult(
    val chain: Chain,
    val total: Kurus,
    val pricedCount: Int,
    val consideredCount: Int,
    val lines: List<LineCost>,
    val isEligible: Boolean,
) {
    val coverage: Double get() = if (consideredCount == 0) 0.0 else pricedCount.toDouble() / consideredCount
}

data class StoreAssignment(val chain: Chain, val lines: List<LineCost>) {
    val total: Kurus get() = Kurus(lines.sumOf { it.cost.value })
}

data class SplitResult(
    val first: StoreAssignment,
    val second: StoreAssignment,
    val savings: Kurus,
) {
    val total: Kurus get() = first.total + second.total
}

data class BasketComparison(
    /** Sorted: eligible chains by total ascending, then ineligible ones. */
    val singleStore: List<SingleStoreResult>,
    val cheapest: SingleStoreResult?,
    /** Null when splitting is not worth a second trip. */
    val split: SplitResult?,
    /** Basket items with no price at any chain (Tier 2 long tail, waiting for receipts). */
    val unpriced: List<CanonicalProduct>,
)

/**
 * Pure, deterministic basket engine (single-store totals + smart 2-store split).
 * Brute force over C(5,2)=10 chain pairs is exact and runs in microseconds.
 */
class BasketEngine(private val config: BasketEngineConfig = BasketEngineConfig()) {

    fun compare(
        basket: List<BasketLine>,
        prices: List<ResolvedPrice>,
        chains: List<Chain> = Chain.entries,
    ): BasketComparison {
        val priceIndex: Map<Pair<String, Chain>, ResolvedPrice> = prices.associateBy { it.canonicalId to it.chain }

        val (considered, unpriced) = basket.partition { line -> chains.any { (line.product.id to it) in priceIndex } }

        // Actual (non-imputed) cost of each considered line at each chain that prices it.
        val actual: Map<String, Map<Chain, LineCost>> = considered.associate { line ->
            line.product.id to chains.mapNotNull { chain ->
                priceIndex[line.product.id to chain]?.let { chain to actualCost(line, it) }
            }.toMap()
        }
        val medians: Map<String, Kurus> = actual.mapValues { (_, byChain) -> median(byChain.values.map { it.cost }) }

        fun costAt(line: BasketLine, chain: Chain): LineCost =
            actual.getValue(line.product.id)[chain]
                ?: LineCost(line.product, chain, packs = 0, cost = medians.getValue(line.product.id), price = null, isImputed = true)

        val singles = chains.map { chain ->
            val lines = considered.map { costAt(it, chain) }
            val priced = lines.count { !it.isImputed }
            SingleStoreResult(
                chain = chain,
                total = Kurus(lines.sumOf { it.cost.value }),
                pricedCount = priced,
                consideredCount = considered.size,
                lines = lines,
                isEligible = considered.isNotEmpty() && priced.toDouble() / considered.size >= config.minCoverage,
            )
        }
        val sorted = singles.sortedWith(compareBy<SingleStoreResult>({ !it.isEligible }, { it.total.value }))
        val cheapest = sorted.firstOrNull { it.isEligible }

        val split = cheapest?.let { best -> bestSplit(considered, sorted.filter { it.isEligible }.map { it.chain }, best, ::costAt) }

        return BasketComparison(sorted, cheapest, split, unpriced.map { it.product })
    }

    private fun bestSplit(
        lines: List<BasketLine>,
        eligible: List<Chain>,
        bestSingle: SingleStoreResult,
        costAt: (BasketLine, Chain) -> LineCost,
    ): SplitResult? {
        var best: SplitResult? = null
        for (i in eligible.indices) for (j in i + 1 until eligible.size) {
            val a = eligible[i]
            val b = eligible[j]
            var toA = mutableListOf<LineCost>()
            var toB = mutableListOf<LineCost>()
            for (line in lines) {
                val ca = costAt(line, a)
                val cb = costAt(line, b)
                when {
                    ca.cost < cb.cost -> toA += ca
                    cb.cost < ca.cost -> toB += cb
                    // Tie: prefer the chain that is cheaper overall (fewer reasons to visit the other).
                    a == bestSingle.chain -> toA += ca
                    else -> toB += cb
                }
            }
            // Avoid "go to Migros for one item": merge a store with too few items into the other.
            if (toA.size < config.minItemsPerStore) {
                toB = (toB + toA.map { costAt(BasketLine(it.product, lineQty(lines, it)), b) }).toMutableList(); toA = mutableListOf()
            } else if (toB.size < config.minItemsPerStore) {
                toA = (toA + toB.map { costAt(BasketLine(it.product, lineQty(lines, it)), a) }).toMutableList(); toB = mutableListOf()
            }
            if (toA.isEmpty() || toB.isEmpty()) continue

            val candidate = SplitResult(StoreAssignment(a, toA), StoreAssignment(b, toB), savings = Kurus.ZERO)
            val savings = bestSingle.total - candidate.total
            if (best == null || savings > best.savings) best = candidate.copy(savings = savings)
        }
        val threshold = maxOf(config.minSplitSavings.value, (bestSingle.total.value * config.minSplitSavingsRatio).toLong())
        return best?.takeIf { it.savings.value >= threshold }
    }

    private fun lineQty(lines: List<BasketLine>, cost: LineCost): Long = lines.first { it.product.id == cost.product.id }.qty

    private fun actualCost(line: BasketLine, price: ResolvedPrice): LineCost {
        val packs = ceilDiv(line.qty, price.packQty.coerceAtLeast(1))
        return LineCost(line.product, price.chain, packs, price.price * packs, price, isImputed = false)
    }

    private fun ceilDiv(a: Long, b: Long): Long = if (a <= 0) 1 else (a + b - 1) / b

    private fun median(values: List<Kurus>): Kurus {
        val s = values.map { it.value }.sorted()
        return if (s.size % 2 == 1) Kurus(s[s.size / 2]) else Kurus((s[s.size / 2 - 1] + s[s.size / 2]) / 2)
    }
}
