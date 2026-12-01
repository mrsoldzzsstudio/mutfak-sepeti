# Mutfak Sepeti

Android app that shows Turkish households which supermarket (BİM, A101, ŞOK, Migros, Tarım Kredi) is cheapest for their recurring weekly basket. It also shows when splitting the basket across two stores actually saves money.

- Package: `com.mutfaksepeti.app` · Kotlin + Jetpack Compose · Hilt · Supabase · RevenueCat (G4)
- Planning, decisions and specs: [`.agents/`](.agents/README.md). Work proceeds gate by gate (`plan.md`).
- UI copy is Turkish and comes from [`copy-deck-tr.md`](.agents/specs/copy-deck-tr.md). Code and docs are in English.

## Modules
| Module | Purpose |
|---|---|
| `:app` | Application, `MainActivity`, Onboarding gate, 4-tab navigation shell + district switcher |
| `:core:model` | Pure Kotlin models: `Chain`, `Kurus` (tr-TR money), products, prices, badges, locations |
| `:core:domain` | Repository interfaces, `BasketEngine` (single-store + smart 2-store split), `QuantityStepper`, WhatsApp list formatter, Turkish suffix helper |
| `:core:data` | Room offline-first cache, DataStore user settings, Supabase PostgREST RPC client (`get_resolved_prices`), plus automatic fallback to demo prices when `SUPABASE_URL`/`SUPABASE_ANON_KEY` are blank |
| `:core:designsystem` | Theme, shared components, formatters, generated `strings.xml` |
| `:feature:onboarding` | First-launch onboarding (pilot city/district picker + non-pilot fallback + 25 pre-selected staples) |
| `:feature:basket` / `compare` / `aktuel` / `receipt` | One module per tab (including on-device ML Kit OCR, Turkish chain parsers, PII sanitizer, `Benim Enflasyonum`) |
| `:feature:settings` | `Ayarlar`, KVKK data deletion ("Tüm verilerimi sil"), and Play-compliant RevenueCat Paywall |

## Requirements
JDK 21 · Android SDK with `platforms;android-37.2` and `build-tools;37.0.0` · Python 3.10+ (generators) · Docker (optional, for SQL tests).

## Backend & billing config (optional for local dev)
Copy `local.properties.example` to `local.properties` (git-ignored) and set `SUPABASE_URL`, `SUPABASE_ANON_KEY`, and `REVENUECAT_ANDROID_API_KEY` (or export them as env vars). When left blank, the app gracefully runs on bundled demo prices + mock entitlements (with a Debug-only Free/Premium switch in `Ayarlar`).

## Play Store & Legal Pack
- Host-ready Turkish legal pages: `docs/legal/` (`gizlilik-politikasi.html`, `kullanim-kosullari.html`, `veri-silme.html`).
- Play Console release & 12-tester closed test pack: `docs/play-store/` (`store_listing_tr.md`, `data_safety_checklist.md`, `closed_test_playbook_tr.md`).

## Common commands
```bash
./gradlew assembleDebug                 # app/build/outputs/apk/debug/app-debug.apk
./gradlew test                          # unit tests (BasketEngine, Room/sync, Onboarding, Kurus, Turkish suffix, WhatsApp)
./gradlew lintDebug
python3 tools/gen_seed.py               # staples-catalog.md → SeedCatalog.kt, DemoPrices.kt, SeedLocations.kt, seed.sql, sample CSV
python3 tools/gen_strings.py            # copy-deck-tr.md → core/designsystem/.../values/strings.xml
supabase/tests/docker_test.sh           # migrations + seed import + resolver + RLS on Postgres 17
```
Generated files must not be edited by hand. CI fails if they drift from their sources.

## Release
- `.github/workflows/android.yml`: debug APK, unit tests, lint, SQL suite on every push/PR.
- `.github/workflows/release.yml`: signed AAB → Play **Internal testing** (manual or `v*` tag). Secrets are listed in the workflow header. Local release signing reads the same `MS_*` env vars or a git-ignored `keystore.properties`.
- Personal developer account: a closed test with **12 testers for 14 days** is required before production (decision D8).

## Data policy
Prices come only from founder-entered shelf/catalog data (Çekirdek 35), users' own receipts, and (if permission is granted) official feeds. No scraping (ADR-0004). Demo prices in the app and the sample CSV are fictional and labelled as such.
