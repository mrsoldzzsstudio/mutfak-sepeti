# Supabase backend

| Path | What |
|---|---|
| `migrations/20261201000100_core_schema.sql` | Enums, reference data, catalogs, user data, price observations |
| `migrations/20261201000200_rls_policies.sql` | RLS: public read for reference data, owner-only user data, raw prices hidden |
| `migrations/20261201000300_price_resolver.sql` | `resolved_price_mv` + `get_resolved_prices()` RPC (the only client read path) + optional pg_cron refresh |
| `migrations/20261201000400_seed_import.sql` | Çekirdek 35 import: staging table, Turkish number/date parsing, `import_seed_prices()`, rejects table |
| `migrations/20261201000500_receipt_contribution.sql` | Anonymized receipt price contribution RPC (`submit_anonymized_receipt_prices`) with ±35% outlier gate |
| `migrations/20261201000600_user_data_deletion.sql` | KVKK & Play user-data deletion RPC (`delete_my_user_data`) |
| `seed.sql` | Chains, pilot cities/districts, categories, 118 canonical staples. **Generated** by `tools/gen_seed.py` |
| `seed/cekirdek35_ornek.csv` | Sample price sheet. **Prices are fictional (ÖRNEK)** and exist for demos/CI only |
| `scripts/import_cekirdek35.sh` | Founder's weekly import |
| `tests/` | CI validation on plain Postgres 17 (auth stub, assertions, Docker wrapper) |

## Setup (one-time)
1. Create the project in an **EU region** (Frankfurt) — KVKK rationale in ADR-0002.
2. `supabase link --project-ref <ref>` → `supabase db push` (applies `migrations/`).
3. `psql "$SUPABASE_DB_URL" -f supabase/seed.sql`
4. Optional: Dashboard ▸ Database ▸ Extensions ▸ enable **pg_cron**, then re-run the `do $$ … cron.schedule …` block at the end of migration 0003. Without pg_cron, the resolver still refreshes after every import.

## Weekly founder routine — "Çekirdek 35" (< 15 min)
1. **Tuesday–Friday (catalog days):** open the "Mutfak Sepeti – Fiyatlar" Google Sheet, which uses the same columns as `seed/cekirdek35_ornek.csv`.
   - New Aktüel items: add rows with `source = CATALOG`, `valid_from` / `valid_to`, `catalog_title`, `regular_price_try` if printed, and the chain's official catalog page in `official_url`.
   - Shelf price changes: update `price_try` and `observed_on` for `BASELINE` rows.
2. **File ▸ Download ▸ CSV** (Turkish formats like `1.289,90` and `07.12.2026` are fine).
3. Dry run, then import for real:
   ```bash
   export SUPABASE_DB_URL="postgresql://postgres:<pw>@db.<ref>.supabase.co:5432/postgres"
   supabase/scripts/import_cekirdek35.sh ~/Downloads/fiyatlar.csv --dry-run
   supabase/scripts/import_cekirdek35.sh ~/Downloads/fiyatlar.csv --batch 2026-W49
   ```
4. Fix any rows listed under *Rejected rows* (reasons are in Turkish, e.g. "Bilinmeyen ürün kodu") and re-run. Re-importing is idempotent, so unchanged rows are skipped.

Column reference:

| Column | Example | Notes |
|---|---|---|
| `chain_id` | `BIM` | `BIM`, `A101`, `SOK`, `MIGROS`, `TARIM_KREDI` |
| `canonical_id` | `sunflower_oil` | See `.agents/specs/staples-catalog.md` |
| `label_tr` | `Ayçiçek yağı 5 L` | Store product label; (chain, canonical, label) identifies a store product |
| `brand` | `Yudum` | Empty = private label |
| `pack_qty` | `5000` | In base unit (g / ml / adet) |
| `price_try` | `410,50` | Shelf or promo price |
| `source` | `BASELINE` | or `CATALOG` |
| `regular_price_try` | `482,50` | CATALOG only, optional |
| `valid_from`, `valid_to` | `2026-12-01` | CATALOG only, required |
| `city_id` | `istanbul` | Empty = national (chain-wide) |
| `catalog_title` | `Haftanın Aktüel Ürünleri` | CATALOG only, required |
| `official_url` | | Link to the chain's own published catalog page |
| `observed_on` | `2026-12-01` | Empty = today |

> Data rules (ADR-0004): only prices the founder sees on shelves or in the chain's **officially published** catalogs, plus user receipts. No scraping, and no use of Market Fiyatı / any third-party API without written permission (`price_source_config.OFFICIAL` stays disabled).

## Validate locally
```bash
supabase/tests/docker_test.sh          # throwaway Postgres 17 + full suite
```
