package com.mutfaksepeti.core.domain.receipt

/**
 * Pure-Kotlin on-device KVKK PII sanitizer (ADR-0005).
 *
 * Strips payment card numbers, TCKN/VKN tax & identity numbers, IBANs, phone numbers, email addresses,
 * loyalty/Money Club IDs, customer names, e-Arşiv ETTN UUIDs, and cashier/POS terminal metadata
 * BEFORE receipt lines are persisted locally or shown for anonymous price contribution.
 */
object PiiSanitizer {

    data class Result(
        val lines: List<String>,
        val redactionsCount: Int,
    )

    // Entire lines containing these markers are dropped because they carry personal/payment/POS metadata.
    private val DROP_LINE_MARKERS = listOf(
        "kart no", "kredi kart", "banka kart", "pan:", "masked", "onay kodu", "auth code",
        "ref no", "referans", "stan:", "batch:", "aid:", "terminal", "isyeri no", "pos no",
        "kasiyer", "kasa no", "musteri", "sayin ", "alici", "ad soyad", "unvan",
        "tckn", "tc no", "t.c.", "vkn", "vergi no", "vergi dairesi", "v.d.", "mersis",
        "money club", "money kart", "sadakat", "puan", "bonus", "worldpuan", "maximum",
        "axess", "paraf", "troy", "visa", "mastercard", "contactless", "temassiz",
        "garanti", "yapi kredi", "is bankasi", "akbank", "ziraat", "qnb", "denizbank", "vakifbank", "halkbank",
        "ettn", "e-arsiv no", "fatura no", "fis no", "z no", "eku no", "sicil no", "telefon", "tel:", "fax",
        "iban", "e-posta", "eposta", "mail:",
    )

    // Inline patterns scrubbed if they appear on an otherwise valid line.
    private val INLINE_PII_PATTERNS: List<Regex> = listOf(
        // 16-digit PAN or masked PAN (e.g. 4543 6012 3456 7890, 454360******1234, **** **** **** 1234)
        Regex("""(?:\d{4}[\s-]?){3}\d{4}"""),
        Regex("""(?:\d{4,6}[*xX]{4,8}\d{4})"""),
        Regex("""(?:[*xX]{4}[\s-]?){3}\d{4}"""),
        // Turkish IBAN
        Regex("""\bTR\d{2}(?:[\s-]?\d{4}){5}[\s-]?\d{2}\b""", RegexOption.IGNORE_CASE),
        // ETTN UUID (e-Arşiv unique invoice identifier)
        Regex("""\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\b"""),
        // Email address
        Regex("""\b[\w.+-]+@[\w.-]+\.[a-zA-Z]{2,}\b"""),
        // Turkish phone numbers (+90 5xx..., 05xx..., 0(212)...)
        Regex("""(?:\+?90[\s-]?)?0?\s*\(?\s*[2-5]\d{2}\s*\)?[\s.-]?\d{3}[\s.-]?\d{2}[\s.-]?\d{2}"""),
        // Standalone 10- or 11-digit numeric IDs (VKN / TCKN / loyalty ID) — excludes 8- or 13-digit EAN barcodes
        Regex("""(?<!\d)\d{10,11}(?!\d)"""),
    )

    fun sanitize(rawText: String): Result {
        val rawLines = rawText.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val out = mutableListOf<String>()
        var redactions = 0

        for (rawLine in rawLines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue

            val folded = TurkishTextNormalizer.foldForMatching(trimmed)
            if (shouldDropLine(folded)) {
                redactions++
                continue
            }

            var cleaned = trimmed
            for (pattern in INLINE_PII_PATTERNS) {
                val matches = pattern.findAll(cleaned).count()
                if (matches > 0) {
                    redactions += matches
                    cleaned = pattern.replace(cleaned, "").replace(Regex("\\s{2,}"), " ").trim()
                }
            }
            if (cleaned.isNotEmpty()) {
                out += cleaned
            }
        }
        return Result(lines = out, redactionsCount = redactions)
    }

    /** Defensive check used by tests and repository boundaries to prove no PII leaks out. */
    fun containsPii(text: String): Boolean {
        val folded = TurkishTextNormalizer.foldForMatching(text)
        if (DROP_LINE_MARKERS.any { it in folded }) return true
        return INLINE_PII_PATTERNS.any { it.containsMatchIn(text) }
    }

    private fun shouldDropLine(foldedLine: String): Boolean {
        // Keep genuine total lines even if they mention payment method only as a separate label
        // (e.g. "TOPLAM *412,50" does not match any drop marker).
        return DROP_LINE_MARKERS.any { marker -> marker in foldedLine }
    }
}
