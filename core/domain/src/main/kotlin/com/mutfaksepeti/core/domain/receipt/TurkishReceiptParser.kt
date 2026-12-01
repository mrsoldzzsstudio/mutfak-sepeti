package com.mutfaksepeti.core.domain.receipt

import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.Kurus
import com.mutfaksepeti.core.model.ParsedReceipt
import com.mutfaksepeti.core.model.ParsedReceiptLine
import com.mutfaksepeti.core.model.ReceiptInputType

/**
 * Pure-Kotlin parser for Turkish supermarket thermal receipts (BİM, A101, ŞOK, Migros, Tarım Kredi)
 * and GİB e-Arşiv PDF invoice text.
 *
 * Always runs [PiiSanitizer] first so personal data never enters parsed output.
 */
class TurkishReceiptParser(
    products: List<CanonicalProduct>,
) {
    private val matcher = CanonicalProductMatcher(products)

    fun parse(rawText: String, inputType: ReceiptInputType): ParsedReceipt {
        val sanitized = PiiSanitizer.sanitize(rawText)
        val lines = sanitized.lines

        val chain = detectChain(lines)
        val date = lines.firstNotNullOfOrNull { TurkishTextNormalizer.extractIsoDate(it) }
        val total = extractTotal(lines)

        val parsedLines = mutableListOf<ParsedReceiptLine>()
        var pendingMultiplier: Multiplier? = null
        var pendingLabel: String? = null
        var lineIndex = 0

        for (line in lines) {
            val folded = TurkishTextNormalizer.foldForMatching(line)
            if (isHeaderOrFooter(folded)) {
                pendingMultiplier = null
                pendingLabel = null
                continue
            }

            // 1. Pure multiplier line before product: "2 AD x 34,50" or "0,750 KG x 420,00"
            val multOnly = parseStandaloneMultiplier(line)
            if (multOnly != null) {
                if (pendingLabel != null && multOnly.lineTotal != null) {
                    // Product-first 2-line format (A101 / Migros):
                    //   DOST TAM YAGLI SUT 1L
                    //   2 AD x 34,50 %01 *69,00
                    addItemLine(
                        target = parsedLines,
                        index = lineIndex++,
                        label = pendingLabel,
                        qty = multOnly.qty,
                        unitKind = multOnly.unitKind,
                        unitPrice = multOnly.unitPrice,
                        lineTotal = multOnly.lineTotal,
                        vatRate = multOnly.vatRate,
                    )
                    pendingLabel = null
                    pendingMultiplier = null
                } else {
                    pendingMultiplier = multOnly
                }
                continue
            }

            // 2. e-Arşiv tabular line: "1 | Yudum Ayçiçek Yağı 5 L | 1 Adet | 499,90 TL | %1 | 499,90 TL"
            val eArsivRow = parseEArsivTableRow(line)
            if (eArsivRow != null) {
                addItemLine(
                    target = parsedLines,
                    index = lineIndex++,
                    label = eArsivRow.label,
                    qty = eArsivRow.qty,
                    unitKind = eArsivRow.unitKind,
                    unitPrice = eArsivRow.unitPrice,
                    lineTotal = eArsivRow.lineTotal,
                    vatRate = eArsivRow.vatRate,
                )
                pendingMultiplier = null
                pendingLabel = null
                continue
            }

            // 3. Standard single-line thermal item: "SOLE AYCICEK YAGI 5L %01 *489,90"
            val thermalItem = parseThermalItemLine(line)
            if (thermalItem != null) {
                val mult = pendingMultiplier
                val qty = mult?.qty ?: thermalItem.inlineQty ?: 1.0
                val unitKind = mult?.unitKind ?: thermalItem.inlineUnitKind
                val unitPrice = mult?.unitPrice ?: thermalItem.inlineUnitPrice
                    ?: if (qty > 1.0 && unitKind in setOf("AD", "ADET", null)) {
                        Kurus(Math.round(thermalItem.lineTotal.value / qty))
                    } else null
                addItemLine(
                    target = parsedLines,
                    index = lineIndex++,
                    label = thermalItem.label,
                    qty = qty,
                    unitKind = unitKind,
                    unitPrice = unitPrice,
                    lineTotal = thermalItem.lineTotal,
                    vatRate = thermalItem.vatRate,
                )
                pendingMultiplier = null
                pendingLabel = null
                continue
            }

            // 4. Plain product title line waiting for a multiplier+price line right below it
            if (looksLikeProductTitle(line, folded)) {
                pendingLabel = cleanLabel(line)
            } else {
                pendingLabel = null
            }
        }

        val resolvedTotal = total ?: parsedLines
            .takeIf { it.isNotEmpty() }
            ?.let { Kurus(it.sumOf { l -> l.lineTotal.value }) }

        return ParsedReceipt(
            chain = chain,
            purchasedDate = date,
            total = resolvedTotal,
            lines = parsedLines,
            inputType = inputType,
            parserVersion = PARSER_VERSION,
            piiRedactionsCount = sanitized.redactionsCount,
        )
    }

    private fun addItemLine(
        target: MutableList<ParsedReceiptLine>,
        index: Int,
        label: String,
        qty: Double,
        unitKind: String?,
        unitPrice: Kurus?,
        lineTotal: Kurus,
        vatRate: Int?,
    ) {
        val cleaned = cleanLabel(label)
        if (cleaned.length < 2) return
        val match = matcher.match(cleaned, weightOrUnitQty = qty, unitKind = unitKind)
        val effectiveUnitPrice = when {
            unitKind in setOf("KG", "L", "LT") && unitPrice != null -> unitPrice
            unitPrice != null -> unitPrice
            else -> lineTotal
        }
        val packQty = when {
            unitKind == "KG" && unitPrice != null -> 1000L // unitPrice is per 1 kg = 1000 g
            unitKind in setOf("L", "LT") && unitPrice != null -> 1000L
            else -> match?.inferredPackQty
        }
        target += ParsedReceiptLine(
            id = "line_$index",
            label = cleaned,
            quantity = qty,
            unitKind = unitKind,
            unitPrice = unitPrice,
            lineTotal = lineTotal,
            vatRate = vatRate,
            matchedProductId = match?.canonicalId,
            matchConfidence = match?.confidence ?: 0.0,
            inferredPackQty = packQty,
            effectiveUnitPrice = effectiveUnitPrice,
            selectedForSave = match != null && match.confidence >= 0.45,
        )
    }

    private fun detectChain(lines: List<String>): Chain? {
        val joined = lines.joinToString("\n") { TurkishTextNormalizer.foldForMatching(it) }
        return when {
            "bim birlesik" in joined || "bim.com.tr" in joined || Regex("""\bbim\b""").containsMatchIn(joined) -> Chain.BIM
            "a101" in joined || "a.101" in joined || "yeni magazacilik" in joined -> Chain.A101
            "sok market" in joined || "sokmarket" in joined || "cepte sok" in joined || Regex("""\bsok\s+a\.?s""").containsMatchIn(joined) -> Chain.SOK
            "migros" in joined || "mjet" in joined -> Chain.MIGROS
            "tarim kredi" in joined || "kooperatif market" in joined || "tk kooperatif" in joined -> Chain.TARIM_KREDI
            else -> null
        }
    }

    private fun extractTotal(lines: List<String>): Kurus? {
        var fallback: Kurus? = null
        for (line in lines) {
            val folded = TurkishTextNormalizer.foldForMatching(line)
            if ("topkdv" in folded || "kdv" in folded && "toplam" !in folded) continue
            if ("genel toplam" in folded || "odenecek tutar" in folded || "odenecek toplam" in folded) {
                PRICE_AT_END.find(line)?.let { m ->
                    TurkishTextNormalizer.parseTryToKurus(m.groupValues[1])?.let { return it }
                }
            }
            if (Regex("""\btoplam\b""").containsMatchIn(folded) && "ara toplam" !in folded && "kdv" !in folded) {
                PRICE_AT_END.find(line)?.let { m ->
                    TurkishTextNormalizer.parseTryToKurus(m.groupValues[1])?.let { fallback = it }
                }
            }
        }
        return fallback
    }

    private data class Multiplier(
        val qty: Double,
        val unitKind: String?,
        val unitPrice: Kurus,
        val vatRate: Int?,
        val lineTotal: Kurus?,
    )

    private fun parseStandaloneMultiplier(line: String): Multiplier? {
        val m = STANDALONE_MULTIPLIER.matchEntire(line.trim()) ?: return null
        val qty = TurkishTextNormalizer.parseDecimal(m.groupValues[1]) ?: return null
        val unitKind = m.groupValues[2].uppercase().takeIf { it.isNotBlank() }
        val unitPrice = TurkishTextNormalizer.parseTryToKurus(m.groupValues[3]) ?: return null
        val vat = m.groupValues[4].toIntOrNull()
        val lineTotal = m.groupValues[5].takeIf { it.isNotBlank() }?.let(TurkishTextNormalizer::parseTryToKurus)
        return Multiplier(qty, unitKind, unitPrice, vat, lineTotal)
    }

    private data class EArsivRow(
        val label: String,
        val qty: Double,
        val unitKind: String?,
        val unitPrice: Kurus?,
        val vatRate: Int?,
        val lineTotal: Kurus,
    )

    private fun parseEArsivTableRow(line: String): EArsivRow? {
        // Pipe-delimited or tab-delimited e-Arşiv lines:
        //   "1 | Yudum Ayçiçek Yağı 5 L | 1 Adet | 499,90 TL | %1 | 499,90 TL"
        val cols = when {
            '|' in line -> line.split('|').map { it.trim() }.filter { it.isNotEmpty() }
            '\t' in line -> line.split('\t').map { it.trim() }.filter { it.isNotEmpty() }
            else -> return null
        }
        if (cols.size < 4) return null
        // Drop leading row index ("1", "2")
        val trimmedCols = if (cols.first().all { it.isDigit() }) cols.drop(1) else cols
        if (trimmedCols.size < 3) return null

        val label = trimmedCols[0]
        val foldedLabel = TurkishTextNormalizer.foldForMatching(label)
        if ("mal hizmet" in foldedLabel || "urun adi" in foldedLabel || "aciklama" in foldedLabel) return null

        val lineTotal = TurkishTextNormalizer.parseTryToKurus(trimmedCols.last()) ?: return null
        var qty = 1.0
        var unitKind: String? = null
        var unitPrice: Kurus? = null
        var vatRate: Int? = null

        for (col in trimmedCols.drop(1).dropLast(1)) {
            val vatMatch = VAT_TOKEN.find(col)
            if (vatMatch != null) {
                vatRate = vatMatch.groupValues[1].toIntOrNull()
                continue
            }
            val qtyMatch = QTY_WITH_UNIT.matchEntire(col)
            if (qtyMatch != null) {
                TurkishTextNormalizer.parseDecimal(qtyMatch.groupValues[1])?.let { qty = it }
                unitKind = normalizeUnitKind(qtyMatch.groupValues[2])
                continue
            }
            if (unitPrice == null) {
                TurkishTextNormalizer.parseTryToKurus(col)?.let { unitPrice = it }
            }
        }
        return EArsivRow(label, qty, unitKind, unitPrice, vatRate, lineTotal)
    }

    private data class ThermalItem(
        val label: String,
        val vatRate: Int?,
        val lineTotal: Kurus,
        val inlineQty: Double? = null,
        val inlineUnitKind: String? = null,
        val inlineUnitPrice: Kurus? = null,
    )

    private fun parseThermalItemLine(line: String): ThermalItem? {
        val priceMatch = PRICE_AT_END.find(line.trim()) ?: return null
        val lineTotal = TurkishTextNormalizer.parseTryToKurus(priceMatch.groupValues[1]) ?: return null

        var prefix = line.trim().substring(0, priceMatch.range.first).trim()
        var vatRate: Int? = null
        VAT_TOKEN.findAll(prefix).lastOrNull()?.let { m ->
            vatRate = m.groupValues[1].toIntOrNull()
            prefix = (prefix.substring(0, m.range.first) + " " + prefix.substring(m.range.last + 1)).trim()
        }

        // Check for inline e-Arşiv / receipt pattern: "Yudum Ayçiçek Yağı 5 L 2 ADET 249,95"
        var inlineQty: Double? = null
        var inlineUnitKind: String? = null
        var inlineUnitPrice: Kurus? = null
        INLINE_QTY_PRICE.find(prefix)?.let { m ->
            inlineQty = TurkishTextNormalizer.parseDecimal(m.groupValues[1])
            inlineUnitKind = normalizeUnitKind(m.groupValues[2])
            inlineUnitPrice = TurkishTextNormalizer.parseTryToKurus(m.groupValues[3])
            prefix = prefix.substring(0, m.range.first).trim()
        }

        if (prefix.length < 2 || prefix.none { it.isLetter() }) return null
        val foldedPrefix = TurkishTextNormalizer.foldForMatching(prefix)
        if (isHeaderOrFooter(foldedPrefix)) return null

        return ThermalItem(
            label = prefix,
            vatRate = vatRate,
            lineTotal = lineTotal,
            inlineQty = inlineQty,
            inlineUnitKind = inlineUnitKind,
            inlineUnitPrice = inlineUnitPrice,
        )
    }

    private fun isHeaderOrFooter(folded: String): Boolean {
        if (folded.isBlank()) return true
        return NON_ITEM_MARKERS.any { marker -> marker in folded }
    }

    private fun looksLikeProductTitle(line: String, folded: String): Boolean {
        if (line.length < 3 || line.none { it.isLetter() }) return false
        if (isHeaderOrFooter(folded)) return false
        if (TurkishTextNormalizer.extractIsoDate(line) != null) return false
        if (line.all { it.isDigit() || it == '-' || it == ':' || it == '/' || it == '.' || it == ' ' }) return false
        return true
    }

    private fun cleanLabel(raw: String): String =
        raw.replace(Regex("""^\d+\s*[.)-]\s*"""), "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()

    private fun normalizeUnitKind(raw: String): String? = when (raw.uppercase()) {
        "AD", "ADET", "PK", "PAKET" -> "AD"
        "KG" -> "KG"
        "G", "GR" -> "G"
        "L", "LT" -> "L"
        "ML" -> "ML"
        else -> null
    }

    companion object {
        const val PARSER_VERSION = "tr-v1"

        private val PRICE_AT_END = Regex("""[*₺]?\s*(\d{1,3}(?:\.\d{3})*,\d{2}|\d+[.,]\d{2})\s*(?:TL|₺)?$""", RegexOption.IGNORE_CASE)
        private val VAT_TOKEN = Regex("""%\s*0?(\d{1,2})\b""")
        private val QTY_WITH_UNIT = Regex("""^(\d+(?:[.,]\d+)?)\s*(ADET|AD|KG|GR|G|LT|L|ML|PK|PAKET)$""", RegexOption.IGNORE_CASE)

        // Matches: "2 AD x 34,50", "0,750 KG x 420,00", "2 AD x 34,50 %01 *69,00"
        private val STANDALONE_MULTIPLIER = Regex(
            """^(\d+(?:[.,]\d+)?)\s*(ADET|AD|KG|GR|G|LT|L|ML)?\s*[xX×*]\s*[*₺]?(\d{1,3}(?:\.\d{3})*,\d{2}|\d+[.,]\d{2})(?:\s*(?:TL|₺))?(?:\s*%\s*0?(\d{1,2}))?(?:\s*[*₺]?(\d{1,3}(?:\.\d{3})*,\d{2}|\d+[.,]\d{2})\s*(?:TL|₺)?)?$""",
            RegexOption.IGNORE_CASE,
        )

        private val INLINE_QTY_PRICE = Regex(
            """\s+(\d+(?:[.,]\d+)?)\s*(ADET|AD|KG|GR|G|LT|L|ML)\s+[xX×*]?\s*(\d{1,3}(?:\.\d{3})*,\d{2}|\d+[.,]\d{2})\s*(?:TL|₺)?$""",
            RegexOption.IGNORE_CASE,
        )

        private val NON_ITEM_MARKERS = listOf(
            "bim birlesik", "yeni magazacilik", "a101", "sok market", "migros ticaret", "tarim kredi",
            "kooperatif market", "magaza", "sube", "cad.", "cadde", "mah.", "mahalle", "sokak", "sk.",
            "istanbul", "ankara", "antalya", "turkiye", "www.", "http",
            "tarih", "saat", "topkdv", "top kdv", "toplam", "ara toplam", "genel toplam",
            "odenecek", "nakit", "para ustu", "kdv tutar", "kdv matrah", "indirim toplam",
            "tesekkur", "iyi gunler", "hosgeldiniz", "mali degeri", "e-arsiv fatura", "bilgi fisi",
            "alisveris poseti", "plastik poset", "poset", "mal hizmet", "sira no", "birim fiyat",
        )
    }
}
