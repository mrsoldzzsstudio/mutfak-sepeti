package com.mutfaksepeti.core.domain.receipt

import com.mutfaksepeti.core.model.BaseUnit
import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.Kurus
import com.mutfaksepeti.core.model.ReceiptInputType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TurkishReceiptParserTest {

    private val testProducts = listOf(
        CanonicalProduct("sunflower_oil", "Ayçiçek yağı", "dry_goods", BaseUnit.ML, 5000, 1000, 5000, true, true),
        CanonicalProduct("olive_oil", "Zeytinyağı", "dry_goods", BaseUnit.ML, 1000, 500, 5000, false, true),
        CanonicalProduct("rice_baldo", "Pirinç (baldo)", "dry_goods", BaseUnit.G, 2000, 1000, 5000, true, true),
        CanonicalProduct("bulgur_pilavlik", "Pilavlık bulgur", "dry_goods", BaseUnit.G, 2000, 1000, 5000, true, true),
        CanonicalProduct("tomato_paste", "Domates salçası", "dry_goods", BaseUnit.G, 1650, 700, 1650, true, true),
        CanonicalProduct("eggs_30", "Yumurta (30'lu)", "breakfast", BaseUnit.PIECE, 30, 15, 30, true, true),
        CanonicalProduct("white_cheese_full_fat", "Beyaz peynir (tam yağlı)", "breakfast", BaseUnit.G, 1000, 500, 1000, true, true),
        CanonicalProduct("kasar_cheese", "Kaşar peyniri", "breakfast", BaseUnit.G, 500, 400, 1000, true, true),
        CanonicalProduct("butter", "Tereyağı", "breakfast", BaseUnit.G, 500, 250, 1000, true, true),
        CanonicalProduct("milk_uht", "Süt (uzun ömürlü)", "dairy", BaseUnit.ML, 1000, 1000, 1000, true, true),
        CanonicalProduct("yogurt_plain", "Yoğurt", "dairy", BaseUnit.G, 2000, 1000, 2500, true, true),
        CanonicalProduct("minced_beef", "Dana kıyma", "meat_fish", BaseUnit.G, 1000, 500, 1000, true, true),
        CanonicalProduct("chicken_breast", "Tavuk göğsü", "meat_fish", BaseUnit.G, 1000, 500, 1000, true, true),
        CanonicalProduct("tomato", "Domates", "produce", BaseUnit.G, 1000, 500, 2000, true, true),
        CanonicalProduct("potato", "Patates", "produce", BaseUnit.G, 1000, 1000, 5000, true, true),
        CanonicalProduct("black_tea", "Siyah çay (dökme)", "beverages", BaseUnit.G, 1000, 500, 1000, true, true),
        CanonicalProduct("laundry_powder", "Toz çamaşır deterjanı", "cleaning", BaseUnit.G, 6000, 3000, 9000, true, true),
        CanonicalProduct("dishwasher_tabs", "Bulaşık makinesi tableti", "cleaning", BaseUnit.PIECE, 60, 30, 100, true, true),
        CanonicalProduct("toilet_paper", "Tuvalet kâğıdı", "cleaning", BaseUnit.PIECE, 32, 16, 40, true, true),
        CanonicalProduct("paper_towel", "Kâğıt havlu", "cleaning", BaseUnit.PIECE, 12, 6, 16, true, true),
    )

    private val parser = TurkishReceiptParser(testProducts)

    @Test
    fun parsesBimThermalReceiptWithMultiplierAndTurkishDecimals() {
        val raw = """
            BİM BİRLEŞİK MAĞAZALAR A.Ş.
            KADIKÖY ŞUBESİ İSTANBUL
            VKN: 1750051846
            TARİH: 01.12.2026 SAAT: 14:22
            FİŞ NO: 0148
            SOLE AYCICEK YAGI 5L %01 *489,90
            2 AD x 34,50
            DOST TAM YAGLI SUT 1L %01 *69,00
            EFSANE BALDO PIRINC 2 KG %01 *179,50
            BLUME TUVALET KAGIDI 32 LI %10 *269,00
            TOPKDV *29,50
            TOPLAM *1.007,40
            KREDİ KARTI: 454360******9876
            KASİYER: ZEYNEP
        """.trimIndent()

        val parsed = parser.parse(raw, ReceiptInputType.SCAN)
        assertEquals(Chain.BIM, parsed.chain)
        assertEquals("2026-12-01", parsed.purchasedDate)
        assertEquals(Kurus(100_740L), parsed.total)
        assertTrue(parsed.piiRedactionsCount >= 4)
        assertEquals(4, parsed.lines.size)

        val oil = parsed.lines[0]
        assertEquals("sunflower_oil", oil.matchedProductId)
        assertEquals(Kurus(48_990L), oil.lineTotal)
        assertEquals(5000L, oil.inferredPackQty)
        assertEquals(1, oil.vatRate)

        val milk = parsed.lines[1]
        assertEquals("milk_uht", milk.matchedProductId)
        assertEquals(2.0, milk.quantity)
        assertEquals(Kurus(3_450L), milk.effectiveUnitPrice)
        assertEquals(Kurus(6_900L), milk.lineTotal)

        val rice = parsed.lines[2]
        assertEquals("rice_baldo", rice.matchedProductId)
        assertEquals(2000L, rice.inferredPackQty)

        val tp = parsed.lines[3]
        assertEquals("toilet_paper", tp.matchedProductId)
        assertEquals(32L, tp.inferredPackQty)
        assertEquals(10, tp.vatRate)
    }

    @Test
    fun parsesA101ReceiptWithProductFirstMultiplierFormat() {
        val raw = """
            YENİ MAĞAZACILIK A.Ş. (A101)
            TARİH: 29/11/2026
            BİRŞAH YOĞURT 2 KG
            1 AD x 114,50 %01 *114,50
            OVADAN PİLAVLIK BULGUR 2 KG %01 *92,90
            YUMURTA 30 LU M BOY %01 *174,90
            ALIŞVERİŞ POŞETİ %20 *0,25
            TOPLAM *382,55
        """.trimIndent()

        val parsed = parser.parse(raw, ReceiptInputType.IMAGE)
        assertEquals(Chain.A101, parsed.chain)
        assertEquals("2026-11-29", parsed.purchasedDate)
        assertEquals(Kurus(38_255L), parsed.total)
        // Shopping bag is filtered out
        assertEquals(3, parsed.lines.size)
        assertEquals("yogurt_plain", parsed.lines[0].matchedProductId)
        assertEquals("bulgur_pilavlik", parsed.lines[1].matchedProductId)
        assertEquals("eggs_30", parsed.lines[2].matchedProductId)
    }

    @Test
    fun parsesSokReceiptWithWeighedProduceAndDisambiguation() {
        val raw = """
            ŞOK MARKETLER TİCARET A.Ş.
            01.12.2026 18:10
            0,750 KG x 420,00
            DANA KIYMA %01 *315,00
            1,500 KG x 39,90
            SALKIM DOMATES %01 *59,85
            DOMATES SALCASI 1650 GR %01 *149,90
            MİNTEX KAGIT HAVLU 12 LI %10 *199,90
            TOPLAM *724,65
        """.trimIndent()

        val parsed = parser.parse(raw, ReceiptInputType.SCAN)
        assertEquals(Chain.SOK, parsed.chain)
        assertEquals(4, parsed.lines.size)

        val beef = parsed.lines[0]
        assertEquals("minced_beef", beef.matchedProductId)
        assertEquals(0.75, beef.quantity)
        assertEquals("KG", beef.unitKind)
        assertEquals(Kurus(42_000L), beef.effectiveUnitPrice) // per 1 kg
        assertEquals(1000L, beef.inferredPackQty)
        assertEquals(Kurus(31_500L), beef.lineTotal)

        // Tomato vs tomato paste cleanly disambiguated
        assertEquals("tomato", parsed.lines[1].matchedProductId)
        assertEquals("tomato_paste", parsed.lines[2].matchedProductId)
        assertEquals("paper_towel", parsed.lines[3].matchedProductId)
    }

    @Test
    fun parsesMigrosReceiptWithUnknownItemFlaggedForReview() {
        val raw = """
            MİGROS TİCARET A.Ş.
            MONEY CLUB: 5512345678
            TARİH: 30.11.2026
            PINAR TAM YAGLI BEYAZ PEYNIR 1 KG %01 *329,90
            SÜTAŞ TAZE KAŞAR PEYNİRİ 500 GR %01 *269,50
            ÇAYKUR RİZE TURİST 1 KG %01 *339,90
            ÖZEL İTHAL TRÜFLÜ SOS 150 ML %10 *189,00
            GENEL TOPLAM *1.128,30
        """.trimIndent()

        val parsed = parser.parse(raw, ReceiptInputType.SCAN)
        assertEquals(Chain.MIGROS, parsed.chain)
        assertEquals(Kurus(112_830L), parsed.total)
        assertEquals(4, parsed.lines.size)

        assertEquals("white_cheese_full_fat", parsed.lines[0].matchedProductId)
        assertEquals("kasar_cheese", parsed.lines[1].matchedProductId)
        assertEquals("black_tea", parsed.lines[2].matchedProductId)

        // Non-staple specialty sauce should not falsely match and must be flagged for review
        val unknown = parsed.lines[3]
        assertNull(unknown.matchedProductId)
        assertTrue(unknown.needsReview)
        assertFalse(unknown.selectedForSave)
    }

    @Test
    fun parsesTarimKrediReceipt() {
        val raw = """
            TARIM KREDİ KOOPERATİF MARKET
            01.12.2026
            TK TEREYAGI 500 GR %01 *319,00
            TK RIVIERA ZEYTINYAGI 1 L %01 *419,90
            PILIC GOGUS FILETO 1 KG %01 *274,50
            TOPLAM *1.013,40
        """.trimIndent()

        val parsed = parser.parse(raw, ReceiptInputType.SCAN)
        assertEquals(Chain.TARIM_KREDI, parsed.chain)
        assertEquals(3, parsed.lines.size)
        assertEquals("butter", parsed.lines[0].matchedProductId)
        assertEquals("olive_oil", parsed.lines[1].matchedProductId)
        assertEquals("chicken_breast", parsed.lines[2].matchedProductId)
    }

    @Test
    fun parsesEArsivPdfInvoiceTableAndStripsEttnAndCustomerPii() {
        val raw = """
            E-ARŞİV FATURA
            MİGROS TİCARET A.Ş.
            ETTN: 9a8b7c6d-1234-4321-abcd-1234567890ef
            ALICI: SAYIN ALİ DEMİR
            TCKN: 33445566778
            Fatura Tarihi: 2026-12-01
            Sıra No | Mal Hizmet | Miktar | Birim Fiyat | KDV | Mal Hizmet Tutarı
            1 | Yudum Ayçiçek Yağı 5 L | 1 Adet | 499,90 TL | %1 | 499,90 TL
            2 | Finish Bulaşık Makinesi Tableti 60'lı | 1 Adet | 389,00 TL | %20 | 389,00 TL
            3 | Omo Toz Çamaşır Deterjanı 6 KG | 2 Adet | 400,50 TL | %20 | 801,00 TL
            Ödenecek Tutar: 1.689,90 TL
        """.trimIndent()

        val parsed = parser.parse(raw, ReceiptInputType.EARSIV_PDF)
        assertEquals(Chain.MIGROS, parsed.chain)
        assertEquals("2026-12-01", parsed.purchasedDate)
        assertEquals(Kurus(168_990L), parsed.total)
        assertTrue(parsed.piiRedactionsCount >= 3)
        assertEquals(3, parsed.lines.size)

        assertEquals("sunflower_oil", parsed.lines[0].matchedProductId)
        assertEquals("dishwasher_tabs", parsed.lines[1].matchedProductId)
        assertEquals(60L, parsed.lines[1].inferredPackQty)
        assertEquals("laundry_powder", parsed.lines[2].matchedProductId)
        assertEquals(2.0, parsed.lines[2].quantity)
        assertEquals(Kurus(40_050L), parsed.lines[2].effectiveUnitPrice)
        assertEquals(Kurus(80_100L), parsed.lines[2].lineTotal)

        // Verify Turkish İ/ı normalization works consistently
        assertEquals("bim pirinç kıyma", TurkishTextNormalizer.lowercaseTr("BİM PİRİNÇ KIYMA"))
        assertNotNull(TurkishTextNormalizer.parseTryToKurus("1.289,90"))
        assertEquals(Kurus(128_990L), TurkishTextNormalizer.parseTryToKurus("1.289,90"))
    }
}
