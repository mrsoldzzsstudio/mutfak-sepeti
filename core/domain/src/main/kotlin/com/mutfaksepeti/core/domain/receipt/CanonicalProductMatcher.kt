package com.mutfaksepeti.core.domain.receipt

import com.mutfaksepeti.core.model.BaseUnit
import com.mutfaksepeti.core.model.CanonicalProduct

/**
 * Matches sanitized Turkish receipt item labels to the 118 canonical staples with confidence scores.
 *
 * Combines:
 *  1. Curated Turkish supermarket keyword & abbreviation rules (handles thermal POS truncations like
 *     "AYC.YAGI", "B.PEYNIR", "T.KAGIDI", "K.HAVLU", "D.SALCA", "S.CAY", "YUM.30").
 *  2. Token overlap against [CanonicalProduct.nameTr] folded with `Locale("tr", "TR")`.
 *  3. Pack-size extraction (`5 L`, `1 KG`, `750 GR`, `30'LU`, `60 LI`) and range sanity scoring.
 */
class CanonicalProductMatcher(
    private val products: List<CanonicalProduct>,
) {
    data class Match(
        val canonicalId: String,
        val confidence: Double,
        val inferredPackQty: Long?,
    )

    private data class KeywordRule(
        val canonicalId: String,
        /** Phrases/tokens that strongly identify this product (any match awards high score). */
        val strongPhrases: List<String> = emptyList(),
        /** All tokens in at least one group must appear for a match. */
        val requiredGroups: List<List<String>> = emptyList(),
        /** If any forbidden token/phrase appears, disqualify this rule. */
        val forbidden: List<String> = emptyList(),
    )

    private val productsById = products.associateBy { it.id }
    private val normalizedNames: Map<String, Set<String>> = products.associate { product ->
        product.id to TurkishTextNormalizer.tokenize(product.nameTr)
            .filterNot { it in STOP_WORDS }
            .toSet()
    }

    fun match(label: String, weightOrUnitQty: Double? = null, unitKind: String? = null): Match? {
        val folded = TurkishTextNormalizer.foldForMatching(label)
        val tokens = TurkishTextNormalizer.tokenize(label).toSet()
        if (tokens.isEmpty()) return null

        val extractedPack = extractPackQty(folded, weightOrUnitQty, unitKind)

        var bestId: String? = null
        var bestScore = 0.0

        // 1. Evaluate curated disambiguated rules first (high precision on thermal abbreviations).
        for (rule in RULES) {
            val product = productsById[rule.canonicalId] ?: continue
            if (rule.forbidden.any { it in folded }) continue

            var ruleScore = 0.0
            if (rule.strongPhrases.any { it in folded }) {
                ruleScore = 0.88
            } else if (rule.requiredGroups.any { group -> group.all { term -> term in folded || term in tokens } }) {
                ruleScore = 0.82
            }

            if (ruleScore > 0.0) {
                val packBonus = packCompatibilityBonus(product, extractedPack)
                val total = (ruleScore + packBonus).coerceIn(0.0, 0.99)
                if (total > bestScore) {
                    bestScore = total
                    bestId = product.id
                }
            }
        }

        // 2. Fallback token overlap across all 118 canonical staples (covers long-tail items cleanly).
        for (product in products) {
            val nameTokens = normalizedNames[product.id].orEmpty()
            if (nameTokens.isEmpty()) continue
            val hits = nameTokens.count { nt ->
                nt in tokens || tokens.any { tok -> tok.length >= 4 && (tok.startsWith(nt) || nt.startsWith(tok)) }
            }
            if (hits == 0) continue

            // Avoid matching generic parent words when a specific conflicting word is present.
            if (product.id == "tomato" && ("salca" in folded || "konserve" in folded || "sos" in folded)) continue
            if (product.id == "olives_black" && ("zeytinyag" in folded || "yesil" in folded)) continue
            if (product.id == "olives_green" && ("zeytinyag" in folded || "siyah" in folded)) continue
            if (product.id == "flour_wheat" && ("galeta" in folded || "misir" in folded)) continue
            if (product.id == "bread_loaf" && ("galeta" in folded)) continue
            if (product.id == "salt" && ("biber" in folded && "tuz" !in tokens)) continue

            val coverage = hits.toDouble() / nameTokens.size.toDouble()
            val baseScore = when {
                coverage >= 1.0 && nameTokens.size >= 2 -> 0.80
                coverage >= 1.0 -> 0.72
                coverage >= 0.5 && hits >= 1 -> 0.52
                else -> 0.0
            }
            if (baseScore > 0.0) {
                val packBonus = packCompatibilityBonus(product, extractedPack)
                val total = (baseScore + packBonus).coerceIn(0.0, 0.95)
                if (total > bestScore) {
                    bestScore = total
                    bestId = product.id
                }
            }
        }

        val id = bestId ?: return null
        if (bestScore < 0.45) return null
        val product = productsById[id] ?: return null
        val inferredPack = resolvePackQtyForProduct(product, extractedPack)
        return Match(canonicalId = id, confidence = bestScore, inferredPackQty = inferredPack)
    }

    private fun packCompatibilityBonus(product: CanonicalProduct, extracted: ExtractedPack?): Double {
        if (extracted == null) return 0.0
        if (extracted.unit != product.baseUnit) return -0.08
        return if (extracted.qty in product.packMin..product.packMax) 0.08
        else if (extracted.qty in (product.packMin / 2)..(product.packMax * 2)) 0.02
        else -0.10
    }

    private fun resolvePackQtyForProduct(product: CanonicalProduct, extracted: ExtractedPack?): Long {
        if (extracted != null && extracted.unit == product.baseUnit && extracted.qty > 0) {
            return extracted.qty
        }
        return product.defaultQty
    }

    private data class ExtractedPack(val unit: BaseUnit, val qty: Long)

    private fun extractPackQty(foldedLabel: String, weightOrUnitQty: Double?, unitKind: String?): ExtractedPack? {
        // Explicit weighed line from receipt (e.g. "0,750 KG x 420,00") -> base unit G
        if (weightOrUnitQty != null && unitKind != null) {
            when (unitKind.uppercase()) {
                "KG" -> return ExtractedPack(BaseUnit.G, Math.round(weightOrUnitQty * 1000.0).coerceAtLeast(1L))
                "G", "GR" -> return ExtractedPack(BaseUnit.G, Math.round(weightOrUnitQty).coerceAtLeast(1L))
                "L", "LT" -> return ExtractedPack(BaseUnit.ML, Math.round(weightOrUnitQty * 1000.0).coerceAtLeast(1L))
                "ML" -> return ExtractedPack(BaseUnit.ML, Math.round(weightOrUnitQty).coerceAtLeast(1L))
            }
        }

        // Pack size embedded in product name: "5 L", "1,65 KG", "500 GR", "30'LU", "32 LI", "60LI"
        PACK_LITRE.find(foldedLabel)?.let { m ->
            val v = m.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (v != null && v > 0) return ExtractedPack(BaseUnit.ML, Math.round(v * 1000.0))
        }
        PACK_ML.find(foldedLabel)?.let { m ->
            val v = m.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (v != null && v > 0) return ExtractedPack(BaseUnit.ML, Math.round(v))
        }
        PACK_KG.find(foldedLabel)?.let { m ->
            val v = m.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (v != null && v > 0) return ExtractedPack(BaseUnit.G, Math.round(v * 1000.0))
        }
        PACK_G.find(foldedLabel)?.let { m ->
            val v = m.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (v != null && v > 0) return ExtractedPack(BaseUnit.G, Math.round(v))
        }
        PACK_PIECE.find(foldedLabel)?.let { m ->
            val v = m.groupValues[1].toLongOrNull()
            if (v != null && v > 0) return ExtractedPack(BaseUnit.PIECE, v)
        }
        return null
    }

    companion object {
        private val PACK_LITRE = Regex("""\b(\d+(?:[.,]\d+)?)\s*(?:lt|l)\b""")
        private val PACK_ML = Regex("""\b(\d+(?:[.,]\d+)?)\s*ml\b""")
        private val PACK_KG = Regex("""\b(\d+(?:[.,]\d+)?)\s*kg\b""")
        private val PACK_G = Regex("""\b(\d+(?:[.,]\d+)?)\s*(?:gr|g)\b""")
        private val PACK_PIECE = Regex("""\b(\d+)\s*(?:'?\s*(?:lu|li|adet|ad|rulo|yaprak|tab|tablet|kapsul))\b""")

        private val STOP_WORDS = setOf(
            "tam", "yagli", "yarim", "dogal", "ozel", "yerli", "taze", "boy", "adet", "paket",
            "kg", "gr", "g", "lt", "l", "ml", "lu", "li", "tipi", "ve", "ile", "icin", "uzun", "omurlu",
        )

        private val RULES: List<KeywordRule> = listOf(
            KeywordRule("sunflower_oil", strongPhrases = listOf("aycicek yag", "ayc.yag", "aycicek")),
            KeywordRule("olive_oil", strongPhrases = listOf("zeytinyag", "z.yagi", "riviera", "sizma zeytin")),
            KeywordRule("rice_baldo", strongPhrases = listOf("baldo pirinc", "pirinc baldo"), requiredGroups = listOf(listOf("baldo", "pirinc"))),
            KeywordRule("rice_osmancik", strongPhrases = listOf("osmancik"), requiredGroups = listOf(listOf("osmancik", "pirinc"))),
            KeywordRule("rice_baldo", requiredGroups = listOf(listOf("pirinc")), forbidden = listOf("osmancik", "yasemin", "basmati")),
            KeywordRule("bulgur_koftelik", requiredGroups = listOf(listOf("koftelik", "bulgur"))),
            KeywordRule("bulgur_pilavlik", strongPhrases = listOf("pilavlik bulgur", "bulgur"), forbidden = listOf("koftelik")),
            KeywordRule("pasta_spaghetti", requiredGroups = listOf(listOf("spagetti"), listOf("cubuk", "makarna"))),
            KeywordRule("pasta_short", strongPhrases = listOf("makarna", "burgu", "kalem", "fiyonk", "penne"), forbidden = listOf("spagetti")),
            KeywordRule("flour_wheat", strongPhrases = listOf("bugday un", "cok amacli un", "ekmeklik un"), requiredGroups = listOf(listOf("un")), forbidden = listOf("galeta", "misir", "yumusak", "yuzey")),
            KeywordRule("sugar_cube", strongPhrases = listOf("kup seker")),
            KeywordRule("sugar_granulated", strongPhrases = listOf("toz seker", "kristal seker", "seker"), forbidden = listOf("kup", "pudra", "vanilin", "cikolata")),
            KeywordRule("red_lentil", strongPhrases = listOf("kirmizi mercimek", "k.mercimek", "mercimek"), forbidden = listOf("yesil")),
            KeywordRule("green_lentil", strongPhrases = listOf("yesil mercimek", "y.mercimek")),
            KeywordRule("chickpea_dry", strongPhrases = listOf("nohut")),
            KeywordRule("dry_beans", strongPhrases = listOf("kuru fasulye", "fasulye", "dermason")),
            KeywordRule("tomato_paste", strongPhrases = listOf("domates salca", "d.salca", "salca"), forbidden = listOf("biber")),
            KeywordRule("pepper_paste", strongPhrases = listOf("biber salca", "b.salca")),
            KeywordRule("eggs_30", strongPhrases = listOf("yumurta", "yum.")),
            KeywordRule("kasar_cheese", strongPhrases = listOf("kasar peynir", "taze kasar", "eski kasar", "kasar")),
            KeywordRule("tulum_cheese", strongPhrases = listOf("tulum peynir", "tulum")),
            KeywordRule("lor_cheese", strongPhrases = listOf("lor peynir", "lor")),
            KeywordRule("labne", strongPhrases = listOf("labne")),
            KeywordRule("white_cheese_full_fat", strongPhrases = listOf("beyaz peynir", "b.peynir", "ezine peynir", "suzme peynir", "klasik peynir"), forbidden = listOf("kasar", "tulum", "lor")),
            KeywordRule("olives_green", strongPhrases = listOf("yesil zeytin", "y.zeytin"), forbidden = listOf("zeytinyag")),
            KeywordRule("olives_black", strongPhrases = listOf("siyah zeytin", "s.zeytin", "sele zeytin", "gemlik zeytin"), forbidden = listOf("zeytinyag", "yesil")),
            KeywordRule("butter", strongPhrases = listOf("tereyag", "tereyagi")),
            KeywordRule("margarine", strongPhrases = listOf("margarin", "bitkisel yag")),
            KeywordRule("honey", strongPhrases = listOf("cicek bal", "cam bal", "suzme bal"), requiredGroups = listOf(listOf("bal")), forbidden = listOf("balik", "baldo")),
            KeywordRule("sucuk", strongPhrases = listOf("sucuk")),
            KeywordRule("milk_fresh", strongPhrases = listOf("gunluk sut", "pastorize sut")),
            KeywordRule("milk_uht", strongPhrases = listOf("uht sut", "tam yagli sut", "yarim yagli sut", "dost sut", "birsah sut", "mis sut", "pinar sut", "sutas sut", "icim sut"), requiredGroups = listOf(listOf("sut")), forbidden = listOf("gunluk", "pastorize", "sutlac", "sutlu", "hindistan")),
            KeywordRule("yogurt_plain", strongPhrases = listOf("yogurt", "kaymakli yogurt", "suzme yogurt", "tava yogurt")),
            KeywordRule("ayran", strongPhrases = listOf("ayran")),
            KeywordRule("minced_beef", strongPhrases = listOf("dana kiyma", "kiyma")),
            KeywordRule("beef_cubed", strongPhrases = listOf("kusbasi", "dana kus")),
            KeywordRule("chicken_breast", strongPhrases = listOf("tavuk gogus", "pilic gogus", "fileto", "bonfile")),
            KeywordRule("chicken_drumstick", strongPhrases = listOf("baget")),
            KeywordRule("chicken_whole", strongPhrases = listOf("butun tavuk", "butun pilic")),
            KeywordRule("potato", strongPhrases = listOf("patates"), forbidden = listOf("cips")),
            KeywordRule("onion", strongPhrases = listOf("kuru sogan", "sogan"), forbidden = listOf("taze sogan")),
            KeywordRule("tomato", strongPhrases = listOf("domates", "salkim domates", "ceri domates"), forbidden = listOf("salca", "konserve", "sos", "kurutulmus")),
            KeywordRule("cucumber", strongPhrases = listOf("salatalik", "badem salatalik")),
            KeywordRule("lemon", strongPhrases = listOf("limon"), forbidden = listOf("limonata", "kolonya", "deterjan", "bulasik")),
            KeywordRule("apple", strongPhrases = listOf("elma", "starking", "granny", "amasya elma"), forbidden = listOf("sirke", "suyu")),
            KeywordRule("banana", strongPhrases = listOf("muz", "ithal muz", "yerli muz", "anamur muz"), forbidden = listOf("sut", "puding")),
            KeywordRule("orange", strongPhrases = listOf("portakal"), forbidden = listOf("suyu")),
            KeywordRule("tea_bags", strongPhrases = listOf("poset cay", "demlik poset", "bardak poset")),
            KeywordRule("black_tea", strongPhrases = listOf("rize turist", "tiryaki", "filiz cay", "siyah cay", "caykur", "berk cay", "karadeniz cay", "ofcay", "dogus cay", "lipton yellow"), forbidden = listOf("poset", "yesil", "bitki", "soguk", "buzlu")),
            KeywordRule("turkish_coffee", strongPhrases = listOf("turk kahve", "mehmet efendi", "kurukahveci")),
            KeywordRule("laundry_liquid", strongPhrases = listOf("sivi camasir", "sivi deterjan", "jel deterjan")),
            KeywordRule("laundry_powder", strongPhrases = listOf("camasir deterjan", "toz deterjan", "matikt", "matik"), forbidden = listOf("sivi", "jel", "bulasik")),
            KeywordRule("softener", strongPhrases = listOf("yumusatici", "yumo", "vernel", "abc yumusatici")),
            KeywordRule("dishwasher_tabs", strongPhrases = listOf("bulasik mak", "bulasik tab", "tablet", "kapsul", "finish", "fairy platinum", "pril tablet"), forbidden = listOf("sivi", "elde")),
            KeywordRule("dish_liquid", strongPhrases = listOf("bulasik det", "bulasik sivi", "elde bulasik", "fairy", "pril", "mintax bulasik"), forbidden = listOf("tablet", "kapsul", "makine")),
            KeywordRule("bleach", strongPhrases = listOf("camasir suyu", "domestos", "ace camasir")),
            KeywordRule("toilet_paper", strongPhrases = listOf("tuvalet kag", "t.kagidi", "t.kagit", "tuvalet k")),
            KeywordRule("paper_towel", strongPhrases = listOf("kagit havlu", "k.havlu", "havlu kagit")),
            KeywordRule("shampoo", strongPhrases = listOf("sampuan", "elidor", "head shoulders", "pantene", "clear", "blendax")),
            KeywordRule("toothpaste", strongPhrases = listOf("dis macun", "colgate", "signal", "sensodyne", "ipana")),
            KeywordRule("diapers_size3", strongPhrases = listOf("bebek bezi 3", "bez 3", "3 no", "3 numara"), requiredGroups = listOf(listOf("bez", "3"))),
            KeywordRule("diapers_size4", strongPhrases = listOf("bebek bezi 4", "bez 4", "4 no", "4 numara", "maxi"), requiredGroups = listOf(listOf("bez", "4"))),
            KeywordRule("diapers_size5", strongPhrases = listOf("bebek bezi 5", "bez 5", "5 no", "5 numara", "junior"), requiredGroups = listOf(listOf("bez", "5"))),
            KeywordRule("baby_wipes", strongPhrases = listOf("bebek islak", "bebek mendil", "yenidogan mendil")),
            KeywordRule("wet_wipes", strongPhrases = listOf("islak mendil", "islak havlu"), forbidden = listOf("bebek")),
            KeywordRule("cat_food_dry", strongPhrases = listOf("kedi mama")),
            KeywordRule("cat_litter", strongPhrases = listOf("kedi kumu", "kedi kum")),
            KeywordRule("dog_food_dry", strongPhrases = listOf("kopek mama")),
        )
    }
}
