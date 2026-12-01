package com.mutfaksepeti.core.domain.receipt

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PiiSanitizerTest {

    @Test
    fun stripsCardNumbersTcknVknIbanPhoneEmailLoyaltyAndCashierLines() {
        val raw = """
            MİGROS TİCARET A.Ş.
            VKN: 6220529513
            MÜŞTERİ: AYŞE YILMAZ
            TCKN: 12345678901
            MONEY CLUB: 9988776655
            TEL: 0532 444 12 34
            E-POSTA: ayse@example.com
            ETTN: 550e8400-e29b-41d4-a716-446655440000
            TARİH: 01.12.2026
            SÜT 1 L %01 *49,90
            TEL ŞEHRİYE 500 GR %01 *24,50
            TOPLAM *74,40
            KREDİ KARTI: 4543 6012 3456 7890
            KART NO: 454360******1234
            ONAY KODU: 882194
            KASİYER: MEHMET K.
            IBAN: TR33 0006 1005 1978 6457 8413 26
        """.trimIndent()

        val result = PiiSanitizer.sanitize(raw)
        val joined = result.lines.joinToString("\n")

        assertTrue(result.redactionsCount >= 11, "Expected >=11 redactions, got ${result.redactionsCount}")
        assertFalse("12345678901" in joined)
        assertFalse("6220529513" in joined)
        assertFalse("4543" in joined)
        assertFalse("AYŞE" in joined)
        assertFalse("0532" in joined)
        assertFalse("ayse@example.com" in joined)
        assertFalse("550e8400" in joined)
        assertFalse("TR33" in joined)
        assertFalse("MEHMET" in joined)
        assertFalse(PiiSanitizer.containsPii(joined), "Sanitized output must not contain PII: $joined")

        // Legitimate receipt lines survive intact
        assertTrue(result.lines.any { "SÜT 1 L" in it })
        assertTrue(result.lines.any { "TEL ŞEHRİYE" in it })
        assertTrue(result.lines.any { "TOPLAM *74,40" in it })
    }

    @Test
    fun preservesTarimKrediHeaderWithoutConfusingWithCreditCard() {
        val raw = """
            TARIM KREDİ KOOPERATİF MARKET
            AYÇİÇEK YAĞI 5 L %01 *479,90
        """.trimIndent()

        val result = PiiSanitizer.sanitize(raw)
        assertEquals(0, result.redactionsCount)
        assertEquals(2, result.lines.size)
    }
}
