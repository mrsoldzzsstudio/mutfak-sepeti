# Mutfak Sepeti

Android app that shows Turkish households which supermarket (BİM, A101, ŞOK, Migros, Tarım Kredi) is cheapest for their recurring weekly basket. It also shows when splitting the basket across two stores actually saves money.

- Package: `com.mutfaksepeti.app` · Kotlin + Jetpack Compose · Hilt · Supabase · RevenueCat (G4)
- Planning, decisions and specs: [`.agents/`](.agents/README.md). Work proceeds gate by gate (`plan.md`).
- UI copy is Turkish and comes from [`copy-deck-tr.md`](.agents/specs/copy-deck-tr.md). Code and docs are in English.

## Modules
| Module | Purpose |
|---|---|
| `:app` | Application, `MainActivity`, 4-tab navigation shell (Sepetim · Karşılaştır · Aktüel · Fiş Tara) |
| `:core:model` | Pure Kotlin models: `Chain`, `Kurus` (tr-TR money), products, prices, badges |
| `:core:domain` | Repository interfaces, `BasketEngine` (single-store + smart 2-store split), WhatsApp list formatter, Turkish suffix helper |
| `:core:data` | Hilt bindings. G2 ships **demo** repositories with fictional prices; Supabase/Room implementations arrive in G3 |
| `:core:designsystem` | Theme, shared components, formatters, generated `strings.xml` |
| `:feature:basket` / `compare` / `aktuel` / `receipt` | One module per tab |

## Requirements
JDK 21 · Android SDK with `platforms;android-37.2` and `build-tools;37.0.0` · Python 3.10+ (generators) · Docker (optional, for SQL tests).

## Common commands
```bash
./gradlew assembleDebug                 # app/build/outputs/apk/debug/app-debug.apk
./gradlew test                          # unit tests (BasketEngine, Kurus, Turkish suffix, WhatsApp formatter)
./gradlew lintDebug
python3 tools/gen_seed.py               # staples-catalog.md → SeedCatalog.kt, DemoPrices.kt, supabase/seed.sql, sample CSV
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
