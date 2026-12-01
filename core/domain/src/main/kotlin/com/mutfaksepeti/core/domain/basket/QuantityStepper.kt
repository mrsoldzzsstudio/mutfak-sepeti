package com.mutfaksepeti.core.domain.basket

import com.mutfaksepeti.core.model.BaseUnit
import com.mutfaksepeti.core.model.CanonicalProduct

/**
 * Sensible step increments for adjusting household staple quantities in "Sepetim".
 * Keeps quantities realistic for Turkish supermarket pack sizes (e.g. 500 g / 1 kg / 1 L / 15-30 eggs).
 */
object QuantityStepper {

    fun stepFor(product: CanonicalProduct): Long = when (product.baseUnit) {
        BaseUnit.G -> when {
            product.packMin >= 1000L -> 1000L
            product.packMin >= 500L -> 500L
            else -> 250L
        }
        BaseUnit.ML -> when {
            product.packMin >= 1000L -> 1000L
            else -> 500L
        }
        BaseUnit.PIECE -> when {
            product.packMin >= 15L -> 15L
            product.packMin >= 6L -> product.packMin
            else -> 1L
        }
    }

    fun minFor(product: CanonicalProduct): Long = product.packMin.coerceAtLeast(1L)

    fun maxFor(product: CanonicalProduct): Long = (product.packMax * 4L).coerceAtLeast(product.defaultQty * 4L)

    fun increment(product: CanonicalProduct, currentQty: Long): Long =
        (currentQty + stepFor(product)).coerceAtMost(maxFor(product))

    fun decrement(product: CanonicalProduct, currentQty: Long): Long =
        (currentQty - stepFor(product)).coerceAtLeast(minFor(product))
}
