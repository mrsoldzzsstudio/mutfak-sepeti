package com.mutfaksepeti.core.domain.receipt

import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.ItemInflationChange
import com.mutfaksepeti.core.model.Kurus
import com.mutfaksepeti.core.model.PersonalInflationSummary
import com.mutfaksepeti.core.model.SavedReceipt

/**
 * Pure-Kotlin "Benim Enflasyonum" calculator (spec: `.agents/specs/data-model.md` §5).
 *
 * Computes monthly grocery spend and personal price change strictly from the user's own saved receipts.
 * Prices for each canonical item are normalized to the product's [CanonicalProduct.defaultQty] so buying
 * different pack sizes across trips (e.g. 500 g vs 1 kg) compares accurately.
 */
object PersonalInflationCalculator {

    fun calculate(
        receipts: List<SavedReceipt>,
        productsById: Map<String, CanonicalProduct>,
        currentYearMonth: String,
    ): PersonalInflationSummary {
        if (receipts.isEmpty()) return PersonalInflationSummary()

        val thisMonthSpend = Kurus(
            receipts
                .filter { it.purchasedDate.startsWith(currentYearMonth) }
                .sumOf { it.total.value },
        )

        data class Obs(val date: String, val normalizedPrice: Kurus)

        val byCanonical = mutableMapOf<String, MutableList<Obs>>()
        for (receipt in receipts) {
            for (line in receipt.lines) {
                val canonicalId = line.canonicalId ?: continue
                val product = productsById[canonicalId] ?: continue
                if (line.price.value <= 0L || line.packQty <= 0L) continue

                val normalizedKurus = Math.round(
                    line.price.value.toDouble() * product.defaultQty.toDouble() / line.packQty.toDouble(),
                ).coerceAtLeast(1L)
                byCanonical.getOrPut(canonicalId) { mutableListOf() } += Obs(receipt.purchasedDate, Kurus(normalizedKurus))
            }
        }

        val itemChanges = mutableListOf<ItemInflationChange>()
        var sumFirst = 0L
        var sumLatest = 0L

        for ((canonicalId, observations) in byCanonical) {
            val product = productsById[canonicalId] ?: continue
            // Group by date (average if bought twice on same day) so distinct dates are required.
            val byDate = observations
                .groupBy { it.date }
                .mapValues { (_, list) -> Kurus(list.map { it.normalizedPrice.value }.average().toLong()) }
                .toSortedMap()

            if (byDate.size < 2) continue

            val firstDate = byDate.firstKey()
            val latestDate = byDate.lastKey()
            val firstPrice = byDate.getValue(firstDate)
            val latestPrice = byDate.getValue(latestDate)
            if (firstPrice.value <= 0L) continue

            val pct = ((latestPrice.value - firstPrice.value).toDouble() / firstPrice.value.toDouble()) * 100.0
            sumFirst += firstPrice.value
            sumLatest += latestPrice.value

            itemChanges += ItemInflationChange(
                canonicalId = canonicalId,
                productNameTr = product.nameTr,
                firstPrice = firstPrice,
                latestPrice = latestPrice,
                changePercent = pct,
                firstDate = firstDate,
                latestDate = latestDate,
                observationCount = observations.size,
            )
        }

        val overallChange = if (sumFirst > 0L) {
            ((sumLatest - sumFirst).toDouble() / sumFirst.toDouble()) * 100.0
        } else null

        return PersonalInflationSummary(
            receiptCount = receipts.size,
            thisMonthSpend = thisMonthSpend,
            overallChangePercent = overallChange,
            trackedItemChanges = itemChanges.sortedByDescending { kotlin.math.abs(it.changePercent) },
        )
    }
}
