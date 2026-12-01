# Spec: Data Model, Price Resolver & Basket Engine

Conventions
- Money is stored as **integer kuruş** (`bigint price_kurus`). Never float.
- Display format: `1.842,50 ₺` (tr-TR grouping/decimal, symbol after the amount with a non-breaking space). Whole amounts in headlines may drop decimals: `1.842 ₺`.
- Quantities normalized to base units: `G` (grams), `ML`, `PIECE`.
- All timestamps `timestamptz`, displayed in `Europe/Istanbul`.

## 1. Entity Relationship

```mermaid
erDiagram
  CHAIN ||--o{ STORE_PRODUCT : sells
  CANONICAL_PRODUCT ||--o{ STORE_PRODUCT : "maps to"
  CATEGORY ||--o{ CANONICAL_PRODUCT : groups
  STORE_PRODUCT ||--o{ PRICE_OBSERVATION : has
  DISTRICT ||--o{ PRICE_OBSERVATION : "scoped to (nullable = chain-wide)"
  CITY ||--o{ DISTRICT : contains
  PROFILE ||--o{ BASKET_ITEM : owns
  CANONICAL_PRODUCT ||--o{ BASKET_ITEM : references
  PROFILE ||--o{ RECEIPT : uploads
  RECEIPT ||--o{ RECEIPT_LINE : contains
  RECEIPT_LINE }o--|| STORE_PRODUCT : "matched to"
  CATALOG ||--o{ CATALOG_ITEM : lists
  CATALOG_ITEM }o--|| STORE_PRODUCT : promotes
  PRICE_OBSERVATION ||--o{ PRICE_REPORT : "flagged by"
```

## 2. Tables (Postgres)

### Reference data
| Table | Key columns |
|---|---|
| `chain` | `id` (`BIM`,`A101`,`SOK`,`MIGROS`,`TARIM_KREDI`), `display_name`, `pricing_scope` (`CHAIN_WIDE` \| `BRANCH`), `catalog_days int[]` (ISO weekday, server-configurable), `sort_order` |
| `city` | `id`, `name`, `is_pilot` (İstanbul, Ankara, Antalya = true) |
| `district` | `id`, `city_id`, `name` |
| `category` | `id`, `name_tr`, `icon`, `sort_order` |
| `canonical_product` | `id` (slug, e.g. `white_cheese_full_fat`), `name_tr`, `category_id`, `base_unit` (`G`/`ML`/`PIECE`), `default_qty`, `pack_min`, `pack_max`, `ocr_keywords text[]`, `is_onboarding_default bool`, `popularity int` |
| `store_product` | `id`, `chain_id`, `canonical_id`, `label_tr`, `brand`, `is_private_label`, `pack_qty` (in base unit), `gtin` (nullable), `receipt_aliases text[]`, `is_active` |

### Price data
| Table | Key columns |
|---|---|
| `price_observation` | `id`, `store_product_id`, `chain_id`, `city_id` (NULL = national), `district_id` (NULL = city-wide/national; city auto-filled from district), `price_kurus`, `regular_price_kurus` (promo rows), `source` (`RECEIPT`/`CATALOG`/`BASELINE`/`OFFICIAL`), `is_promo`, `valid_from`, `valid_to`, `observed_at`, `submitter_id` (nullable), `receipt_line_id` (nullable), `catalog_item_id` (nullable), `status` (`PENDING`/`ACCEPTED`/`REJECTED`), `reject_reason`. Unit price is **computed**, not stored |
| `price_source_config` | `source`, `trust_weight`, `half_life_days`, `is_enabled` (RECEIPT 1.0/14 d, CATALOG 0.9/7 d, BASELINE 0.7/21 d, OFFICIAL 0.95/3 d **disabled** until written permission) |
| `resolved_price_mv` (materialized view; refreshed after every import + hourly + 00:05 TR via pg_cron) | one row per (`canonical_id`, `chain_id`, `scope_key` = `D:<district>` \| `C:<city>` \| `N`): `store_product_id`, `label_tr`, `brand`, `pack_qty`, `base_unit`, `price_kurus`, `regular_price_kurus`, `is_promo`, `promo_valid_to`, `confidence` (0–1), `confirmations`, `receipt_share`, `last_observed_at`. Not readable by clients |
| `get_resolved_prices(p_district_id, p_canonical_ids)` (RPC, anon + authenticated) | Per canonical × chain: active promo → most specific scope (district > city > national) → cheapest. Adds `unit_price_kurus` (per kg / L / adet), `age_days`, `badge`, `scope` |
| `seed_price_import` / `seed_price_import_rejects` + `import_seed_prices(batch)` | Çekirdek 35 founder import (service role only), see `supabase/README.md` |
| `catalog` | `id`, `chain_id`, `title_tr`, `valid_from`, `valid_to`, `official_url`, `published_at`, `entered_by` |
| `catalog_item` | `catalog_id`, `store_product_id`, `canonical_id`, `promo_price_kurus`, `regular_price_kurus` (nullable), `note_tr` |
| `price_report` | `id`, `observation_id`, `reporter_id`, `reason` (`WRONG_PRICE`/`WRONG_PRODUCT`/`OUT_OF_STOCK`/`OTHER`), `created_at` |

### User data (RLS: `user_id = auth.uid()`)
| Table | Key columns |
|---|---|
| `profile` | `user_id`, `district_id`, `household_size`, `notify_aktuel`, `notify_weekly_summary`, `fcm_token`, `kvkk_consent_at`, `receipt_share_consent_at` |
| `basket_item` | `user_id`, `canonical_id`, `qty` (base unit), `locked_store_product_id` (nullable, premium), `sort_order` |
| `receipt` | `id`, `user_id`, `chain_id`, `district_id`, `purchased_at`, `total_kurus`, `parser_version`, `input_type` (`SCAN`/`IMAGE`/`EARSIV_PDF`), `status` |
| `receipt_line` | `id`, `receipt_id`, `normalized_text`, `qty`, `unit_price_kurus`, `line_total_kurus`, `matched_store_product_id`, `match_score`, `user_confirmed` |
| `subscription_status` | `user_id`, `entitlement`, `expires_at`, `updated_at` (written by RevenueCat webhook only) |

## 3. Price Resolver

For each (`canonical_id`, `chain_id`, `district_id`):

1. **Candidates** = `ACCEPTED` observations for any `store_product` mapped to the canonical in that chain, where `district_id` matches **or** is NULL (chain-wide). If `chain.pricing_scope = CHAIN_WIDE`, city-level observations also count.
2. **Active promo wins**: a `CATALOG` observation whose validity window includes today overrides the others, and `is_promo` is set to true.
3. Otherwise **score** = `trustWeight(source) × 0.5^(age_days / halfLife(source))`. Pick the `store_product` with the lowest unit price among candidates whose score is ≥ 0.25.
4. **Confidence** = min(1, Σ scores of observations agreeing within ±5%).
5. **Outlier gate at ingest**: a new observation deviating more than ±35% from the current resolved price → `PENDING`, sent to the editor queue. Two independent receipts agreeing → auto-accept.

Confidence labels (UI):
| Confidence | Label |
|---|---|
| ≥ 0.8 | "Güncel" |
| 0.4–0.8 | "Son X gün içinde doğrulandı" |
| < 0.4 | "Tahmini" (greyed out) |

Freshness badges (decision D7, `FreshnessBadge`), evaluated in this order by `get_resolved_prices`:
1. `AKTUEL`: active catalog promo
2. `VERIFIED_TODAY` ("Bugün doğrulandı"): newest agreeing observation is from today (Europe/Istanbul)
3. `ESTIMATED` ("Tahmini"): confidence < 0.4
4. `COMMUNITY` ("Topluluk"): > 50 % of the agreeing score comes from receipts
5. `BASELINE` ("X gün önce"): otherwise

## 4. Basket Engine (`:core:domain`, pure Kotlin, unit-tested)

**Inputs:** basket items `(canonicalId, qty)`, resolved prices per chain, optional brand locks, config (`minSplitSavingsKurus = 5000`, `minSplitSavingsRatio = 0.05`, `minItemsPerStore = 2`, `minCoverage = 0.7`).

**Item cost at a chain** = `ceil(qty / pack_qty)` packs × `price_kurus` for the chosen store product. The shopping list shows actual packs, e.g. "2 × 1 L".

**Single-store totals**
- For each chain: sum the item costs; `coverage` = priced items / basket items.
- Missing items are imputed at the cross-chain median and flagged as "tahmini".
- Chains with coverage below `minCoverage` are shown with "Yetersiz veri" and are excluded from "En ucuz" ranking.

**Smart 2-store split** (brute force: C(5,2) = 10 pairs)
- For pair (A, B): each item goes to the cheaper store. Ties go to the cheapest single store.
- Discard pairs where one store gets fewer than `minItemsPerStore` items. In that case, merge those items into the other store.
- `savings` = bestSingleTotal − pairTotal.
- Show the best pair only if `savings ≥ max(minSplitSavingsKurus, bestSingleTotal × minSplitSavingsRatio)`. Otherwise show "Tek markete gitmen yeterli 👍".

**Outputs:** `SingleStoreResult[]`, `SplitResult?` (stores, per-store item lists, totals, savings), and coverage warnings.

## 5. Benim Enflasyonum (Personal Inflation)

- **Basket index:** cost of the user's fixed basket at the user's best-store prices each week, divided by the cost in the user's first week × 100. Shown as "%X" change since start.
- **Receipt spend:** monthly sum of `receipt.total_kurus`, plus a per-item price history from the user's own `receipt_line` rows.
- **Comparison line:** official TÜİK food CPI (entered manually by an editor each month) as context: "Senin sepetin %8,2 · Türkiye gıda enflasyonu %X".

## 6. Room (client cache)
Mirrors `basket_item`, `resolved_price` (user's district + basket canonicals only), `canonical_product`, `category`, `chain`, receipts drafts (pre-upload). Sync via WorkManager (periodic 12 h + on app open + on push).
