package com.mutfaksepeti.core.domain.receipt

import com.mutfaksepeti.core.model.Kurus
import java.util.Locale

/**
 * Turkish-aware casing, ASCII-folding, and numeric/date parsing for thermal receipts and e-Arşiv PDFs.
 *
 * Thermal POS printers in Türkiye frequently emit ALL-CAPS ASCII without diacritics ("AYCICEK YAGI",
 * "SUT 1L", "BEYAZ PEYNIR"), whereas e-Arşiv PDFs use full Unicode Turkish ("Ayçiçek Yağı", "Beyaz Peynir").
 * Using [TR_LOCALE] ensures `İ -> i` and `I -> ı` never corrupt words like `BİM`, `PİRİNÇ`, or `KIYMA`.
 */
object TurkishTextNormalizer {

    val TR_LOCALE: Locale = Locale.forLanguageTag("tr-TR")

    fun lowercaseTr(text: String): String = text.lowercase(TR_LOCALE)

    /**
     * Produces a diacritic-free lowercase ASCII form for resilient keyword/product matching:
     * `"BİM Ayçiçek Yağı İRMİK"` -> `"bim aycicek yagi irmik"`.
     */
    fun foldForMatching(text: String): String {
        val lowered = text.lowercase(TR_LOCALE)
        val sb = StringBuilder(lowered.length)
        for (ch in lowered) {
            when (ch) {
                'ç' -> sb.append('c')
                'ğ' -> sb.append('g')
                'ı', 'i', '\u0307' -> if (ch != '\u0307') sb.append('i')
                'ö' -> sb.append('o')
                'ş' -> sb.append('s')
                'ü' -> sb.append('u')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /** Tokenizes text into normalized alphanumeric words for matching. */
    fun tokenize(text: String): List<String> =
        foldForMatching(text)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .split(' ')
            .filter { it.isNotEmpty() }

    /**
     * Parses Turkish shelf/receipt prices into [Kurus]:
     * `"*49,90"`, `"1.289,90"`, `"49,90 TL"`, `"49.90"`, `"120,00 ₺"` -> `Kurus`.
     */
    fun parseTryToKurus(raw: String): Kurus? {
        val cleaned = raw
            .replace("*", "")
            .replace("₺", "")
            .replace("TL", "", ignoreCase = true)
            .replace("TRY", "", ignoreCase = true)
            .replace("\u00A0", "")
            .replace(" ", "")
            .trim()
        if (cleaned.isEmpty()) return null

        val normalized = when {
            ',' in cleaned -> cleaned.replace(".", "").replace(',', '.')
            Regex("^\\d+\\.\\d{1,2}$").matches(cleaned) -> cleaned
            Regex("^\\d{1,3}(\\.\\d{3})+$").matches(cleaned) -> cleaned.replace(".", "")
            Regex("^\\d+$").matches(cleaned) -> cleaned
            else -> return null
        }

        val value = normalized.toDoubleOrNull() ?: return null
        if (value <= 0.0 || value > 100_000.0) return null
        return Kurus(Math.round(value * 100.0))
    }

    /** Parses Turkish decimal quantities like `"0,750"`, `"1.5"`, `"2"` into [Double]. */
    fun parseDecimal(raw: String): Double? {
        val cleaned = raw.trim().replace(',', '.')
        return cleaned.toDoubleOrNull()?.takeIf { it > 0.0 }
    }

    private val DATE_DMY = Regex("""\b(\d{1,2})[./-](\d{1,2})[./-](20\d{2})\b""")
    private val DATE_YMD = Regex("""\b(20\d{2})[./-](\d{1,2})[./-](\d{1,2})\b""")

    /** Extracts the first plausible date as ISO `yyyy-MM-dd`. */
    fun extractIsoDate(text: String): String? {
        DATE_DMY.find(text)?.let { m ->
            val day = m.groupValues[1].toIntOrNull() ?: return@let
            val month = m.groupValues[2].toIntOrNull() ?: return@let
            val year = m.groupValues[3].toIntOrNull() ?: return@let
            if (month in 1..12 && day in 1..31) {
                return "%04d-%02d-%02d".format(Locale.ROOT, year, month, day)
            }
        }
        DATE_YMD.find(text)?.let { m ->
            val year = m.groupValues[1].toIntOrNull() ?: return@let
            val month = m.groupValues[2].toIntOrNull() ?: return@let
            val day = m.groupValues[3].toIntOrNull() ?: return@let
            if (month in 1..12 && day in 1..31) {
                return "%04d-%02d-%02d".format(Locale.ROOT, year, month, day)
            }
        }
        return null
    }

    /** Formats percentage in natural Turkish: `8.2` -> `"%8,2"`, `-4.5` -> `"%4,5"`. */
    fun formatPercentAbs(percent: Double): String {
        val absVal = kotlin.math.abs(percent)
        val formatted = "%.1f".format(Locale.ROOT, absVal).replace('.', ',')
        return "%$formatted"
    }
}
