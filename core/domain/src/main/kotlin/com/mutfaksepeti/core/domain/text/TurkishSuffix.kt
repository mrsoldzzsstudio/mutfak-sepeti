package com.mutfaksepeti.core.domain.text

/**
 * Turkish case suffixes after proper nouns, following vowel harmony and consonant hardening.
 * Proper nouns take an apostrophe: BİM'den, ŞOK'tan, Migros'tan, A101'den, Tarım Kredi'den.
 *
 * Digits are resolved by how the number is spoken ("101" → "yüz bir" → ends with "bir").
 */
object TurkishSuffix {

    private const val BACK_VOWELS = "aıouAIOU"
    private const val FRONT_VOWELS = "eiöüEİÖÜ"
    private const val VOICELESS = "fstkçşhpFSTKÇŞHP"

    /** Spoken ending for the last non-zero digit group: (last vowel, ends with voiceless consonant). */
    private val digitWords = mapOf(
        '1' to "bir", '2' to "iki", '3' to "üç", '4' to "dört", '5' to "beş",
        '6' to "altı", '7' to "yedi", '8' to "sekiz", '9' to "dokuz",
    )
    private val tensWords = mapOf(
        '1' to "on", '2' to "yirmi", '3' to "otuz", '4' to "kırk", '5' to "elli",
        '6' to "altmış", '7' to "yetmiş", '8' to "seksen", '9' to "doksan",
    )

    /** Ablative ("-den/-dan/-ten/-tan"): "BİM'den", "ŞOK'tan". */
    fun ablative(noun: String): String {
        val spoken = spokenEnding(noun.trim())
        val back = lastVowel(spoken)?.let { it in BACK_VOWELS } ?: false
        val hard = spoken.lastOrNull()?.let { it in VOICELESS } ?: false
        val suffix = (if (hard) "t" else "d") + (if (back) "an" else "en")
        return "${noun.trim()}'$suffix"
    }

    private fun spokenEnding(noun: String): String {
        if (noun.isEmpty() || !noun.last().isDigit()) return noun
        val digits = noun.takeLastWhile { it.isDigit() }
        val last = digits.last()
        if (last != '0') return digitWords.getValue(last)
        val tens = digits.getOrNull(digits.length - 2)
        return when {
            tens != null && tens != '0' -> tensWords.getValue(tens)
            digits.length >= 4 && digits.takeLast(3) == "000" -> "bin"
            digits.length >= 3 -> "yüz"
            else -> "sıfır"
        }
    }

    private fun lastVowel(s: String): Char? = s.lastOrNull { it in BACK_VOWELS || it in FRONT_VOWELS }
}
