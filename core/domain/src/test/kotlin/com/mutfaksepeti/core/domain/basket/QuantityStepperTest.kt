package com.mutfaksepeti.core.domain.basket

import com.mutfaksepeti.core.model.BaseUnit
import com.mutfaksepeti.core.model.CanonicalProduct
import kotlin.test.Test
import kotlin.test.assertEquals

class QuantityStepperTest {

    private fun product(unit: BaseUnit, defaultQty: Long, packMin: Long, packMax: Long) = CanonicalProduct(
        id = "test",
        nameTr = "Test",
        categoryId = "dry_goods",
        baseUnit = unit,
        defaultQty = defaultQty,
        packMin = packMin,
        packMax = packMax,
        isOnboardingDefault = true,
        isCore35 = true,
    )

    @Test
    fun gramsAndMillilitersStepByPackRange() {
        val oil = product(BaseUnit.ML, defaultQty = 5000, packMin = 1000, packMax = 5000)
        assertEquals(1000L, QuantityStepper.stepFor(oil))
        assertEquals(6000L, QuantityStepper.increment(oil, 5000L))
        assertEquals(4000L, QuantityStepper.decrement(oil, 5000L))

        val butter = product(BaseUnit.G, defaultQty = 500, packMin = 250, packMax = 1000)
        assertEquals(250L, QuantityStepper.stepFor(butter))
        assertEquals(250L, QuantityStepper.decrement(butter, 250L)) // clamped at min
    }

    @Test
    fun eggsStepBy15AndClampAtMin() {
        val eggs = product(BaseUnit.PIECE, defaultQty = 30, packMin = 15, packMax = 30)
        assertEquals(15L, QuantityStepper.stepFor(eggs))
        assertEquals(45L, QuantityStepper.increment(eggs, 30L))
        assertEquals(15L, QuantityStepper.decrement(eggs, 30L))
        assertEquals(15L, QuantityStepper.decrement(eggs, 15L))
    }
}
