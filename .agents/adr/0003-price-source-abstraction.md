# ADR-0003: Source-Agnostic Price Pipeline (Launch Without TÜBİTAK)

- **Status:** Accepted (2026-12-01)

## Context
The licensed TÜBİTAK BİLGEM feed is the ideal baseline but requires written permission with unknown timing. Product owner decision D4: **ship immediately** with receipt OCR + curated Aktüel catalogs, pilot in İstanbul, Ankara, Antalya.

## Decision

### Server: ingestion adapters
Every source writes the same normalized record into `price_observation`. The resolver never knows which adapter produced it beyond the `source` enum and its trust weight.

```
PriceSourceAdapter
 ├─ ReceiptAdapter        source = RECEIPT    (launch)
 ├─ CatalogAdapter        source = CATALOG    (launch, editor-entered Aktüel)
 ├─ BaselineAdapter       source = BASELINE   (launch, editor/field-panel shelf prices)
 └─ OfficialFeedAdapter   source = OFFICIAL   (feature-flagged OFF until licensed)
```

Contract (conceptual):
- `adapterId`, `trustWeight`
- `ingest(batch) -> List<PriceObservation>` — must map to `store_product`, set `district_id` or `NULL` (= chain-wide price), `observed_at`, `is_promo`, `valid_from/to`.

### Client: repository interface
- `PriceRepository` (in `:core:domain`) exposes `observeResolvedPrices(districtId, canonicalIds): Flow<List<ResolvedPrice>>`.
- Implementation reads the server's `resolved_price` view and caches in Room. **The app never talks to a price source directly.**
- Turning on the official feed later = enable adapter flag on server. Zero app release needed.

### Trust weights (initial, tunable)
| Source | Weight | Freshness half-life |
|---|---|---|
| OFFICIAL | 1.0 | 2 days |
| BASELINE | 0.8 | 7 days |
| RECEIPT (per independent user) | 0.6, capped at 1.0 combined | 10 days |
| CATALOG | 0.9 within validity window, 0 outside | n/a |

### Cold-start strategy
Hypothesis to validate in G3: discount chains (BİM, A101, ŞOK) largely use **chain-wide shelf prices**, so a `BASELINE` row with `district_id = NULL` covers a whole city. Migros and Tarım Kredi vary more by branch and need receipts or district-level baseline.

## Consequences
- MVP launches without third-party dependency.
- Every price shown carries a confidence label so sparse data is honest, not misleading.
- Requires an editor workflow (open question Q1 in `plan.md`).
