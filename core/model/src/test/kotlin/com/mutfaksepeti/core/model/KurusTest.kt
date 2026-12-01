package com.mutfaksepeti.core.model

import kotlin.test.Test
import kotlin.test.assertEquals

class KurusTest {
    private val nbsp = '\u00A0'

    @Test
    fun formatsWithTurkishSeparators() {
        assertEquals("1.842,50${nbsp}₺", Kurus(184_250).format())
        assertEquals("0,05${nbsp}₺", Kurus(5).format())
        assertEquals("1.234.567,00${nbsp}₺", Kurus(123_456_700).format())
    }

    @Test
    fun formatsWholeLiraRounded() {
        assertEquals("1.843${nbsp}₺", Kurus(184_250).format(withDecimals = false))
        assertEquals("214${nbsp}₺", Kurus(21_449).format(withDecimals = false))
    }

    @Test
    fun formatsNegative() {
        assertEquals("-12,30${nbsp}₺", Kurus(-1_230).format())
    }
}
