package com.mutfaksepeti.core.domain.receipt

import com.mutfaksepeti.core.model.BaseUnit
import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.Kurus
import com.mutfaksepeti.core.model.ReceiptInputType
import com.mutfaksepeti.core.model.ReceiptSyncStatus
import com.mutfaksepeti.core.model.SavedReceipt
import com.mutfaksepeti.core.model.SavedReceiptLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PersonalInflationCalculatorTest {

    private val products = mapOf(
        "sunflower_oil" to CanonicalProduct("sunflower_oil", "Ayçiçek yağı", "dry_goods", BaseUnit.ML, 5000, 1000, 5000, true, true),
        "white_cheese_full_fat" to CanonicalProduct("white_cheese_full_fat", "Beyaz peynir (tam yağlı)", "breakfast", BaseUnit.G, 1000, 500, 1000, true, true),
    )

    @Test
    fun singleReceiptShowsMonthlySpendWithoutInflationPercentage() {
        val r1 = SavedReceipt(
            id = "r1",
            chain = Chain.BIM,
            districtId = "istanbul-kadikoy",
            purchasedDate = "2026-12-01",
            total = Kurus(50_000L),
            inputType = ReceiptInputType.SCAN,
            syncStatus = ReceiptSyncStatus.LOCAL_ONLY,
            contributedCount = 0,
            lines = listOf(
                SavedReceiptLine(1, "r1", "Ayçiçek yağı 5 L", "sunflower_oil", 5000L, Kurus(50_000L), Kurus(50_000L)),
            ),
        )

        val summary = PersonalInflationCalculator.calculate(listOf(r1), products, "2026-12")
        assertEquals(1, summary.receiptCount)
        assertEquals(Kurus(50_000L), summary.thisMonthSpend)
        assertNull(summary.overallChangePercent)
        assertTrue(summary.trackedItemChanges.isEmpty())
    }

    @Test
    fun calculatesWeightedBasketInflationWithPackNormalization() {
        val novReceipt = SavedReceipt(
            id = "r1",
            chain = Chain.BIM,
            districtId = "istanbul-kadikoy",
            purchasedDate = "2026-11-05",
            total = Kurus(65_000L),
            inputType = ReceiptInputType.SCAN,
            syncStatus = ReceiptSyncStatus.SYNCED,
            contributedCount = 2,
            lines = listOf(
                // 5 L oil at 500 TL
                SavedReceiptLine(1, "r1", "Ayçiçek yağı 5 L", "sunflower_oil", 5000L, Kurus(50_000L), Kurus(50_000L)),
                // 500 g white cheese at 150 TL -> normalized to 1 kg = 300 TL
                SavedReceiptLine(2, "r1", "Beyaz peynir 500 g", "white_cheese_full_fat", 500L, Kurus(15_000L), Kurus(15_000L)),
            ),
        )
        val decReceipt = SavedReceipt(
            id = "r2",
            chain = Chain.A101,
            districtId = "istanbul-kadikoy",
            purchasedDate = "2026-12-01",
            total = Kurus(88_000L),
            inputType = ReceiptInputType.EARSIV_PDF,
            syncStatus = ReceiptSyncStatus.SYNCED,
            contributedCount = 2,
            lines = listOf(
                // 5 L oil at 550 TL (+10%)
                SavedReceiptLine(3, "r2", "Ayçiçek yağı 5 L", "sunflower_oil", 5000L, Kurus(55_000L), Kurus(55_000L)),
                // 1 kg white cheese at 330 TL (+10% vs normalized 300 TL)
                SavedReceiptLine(4, "r2", "Beyaz peynir 1 kg", "white_cheese_full_fat", 1000L, Kurus(33_000L), Kurus(33_000L)),
            ),
        )

        val summary = PersonalInflationCalculator.calculate(listOf(novReceipt, decReceipt), products, "2026-12")
        assertEquals(2, summary.receiptCount)
        assertEquals(Kurus(88_000L), summary.thisMonthSpend) // only December receipt counted for 2026-12
        assertNotNull(summary.overallChangePercent)
        assertEquals(10.0, summary.overallChangePercent!!, 0.01)
        assertEquals(2, summary.trackedItemChanges.size)
        assertEquals("%10,0", TurkishTextNormalizer.formatPercentAbs(summary.overallChangePercent!!))
    }
}
