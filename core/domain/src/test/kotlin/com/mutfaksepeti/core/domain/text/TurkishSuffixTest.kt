package com.mutfaksepeti.core.domain.text

import com.mutfaksepeti.core.model.Chain
import kotlin.test.Test
import kotlin.test.assertEquals

class TurkishSuffixTest {

    @Test
    fun chainNamesTakeCorrectAblative() {
        val expected = mapOf(
            Chain.BIM to "BİM'den",
            Chain.A101 to "A101'den",
            Chain.SOK to "ŞOK'tan",
            Chain.MIGROS to "Migros'tan",
            Chain.TARIM_KREDI to "Tarım Kredi'den",
        )
        expected.forEach { (chain, text) -> assertEquals(text, TurkishSuffix.ablative(chain.displayName)) }
    }

    @Test
    fun numbersFollowSpokenForm() {
        assertEquals("A100'den", TurkishSuffix.ablative("A100")) // yüz
        assertEquals("Market 40'tan", TurkishSuffix.ablative("Market 40")) // kırk
        assertEquals("Şube 6'dan", TurkishSuffix.ablative("Şube 6")) // altı
        assertEquals("Şube 3'ten", TurkishSuffix.ablative("Şube 3")) // üç
    }

    @Test
    fun commonWords() {
        assertEquals("Hakmar'dan", TurkishSuffix.ablative("Hakmar"))
        assertEquals("CarrefourSA'dan", TurkishSuffix.ablative("CarrefourSA"))
    }
}
