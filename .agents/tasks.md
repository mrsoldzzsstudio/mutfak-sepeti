# Task Board

Status: `TODO` · `IN_PROGRESS` · `BLOCKED` · `DONE`. Owner: `agent` or `PO` (product owner).

## G1 — Specs
| ID | Task | Owner | Status |
|---|---|---|---|
| G1-01 | Create `.agents/` structure, plan, decision log | agent | DONE |
| G1-02 | ADRs 0001–0006 | agent | DONE |
| G1-03 | Data model, resolver, basket engine spec | agent | DONE |
| G1-04 | Canonical staples catalog seed v1 (118 items, 25 onboarding defaults) | agent | DONE |
| G1-05 | Turkish copy deck + Play listing draft | agent | DONE |
| G1-06 | Review & approve G1 | PO | DONE |
| G1-07 | Answer open questions Q1–Q4 in `plan.md` | PO | DONE (→ D7–D10) |

## G2 — Scaffolding
| ID | Task | Owner | Status | Notes |
|---|---|---|---|---|
| G2-00 | TÜBİTAK BİLGEM data-access letter (`docs/tubitak_data_request_tr.md`) | agent | DONE | Non-blocking (D10). PO to sign & send |
| G2-01 | Gradle multi-module skeleton with version catalog | agent | DONE | 9 modules, `gradle/libs.versions.toml`. Convention plugins deferred: per-module blocks are short, revisit at G3 |
| G2-02 | `:core:designsystem`: M3 theme, `Kurus` tr-TR formatting (kuruş→₺) | agent | DONE | Turkish casing/glyph check on device is part of G3 QA |
| G2-03 | Navigation shell: 4 bottom tabs (Sepetim · Karşılaştır · Aktüel · Fiş Tara) | agent | DONE | Onboarding graph + paywall/settings sheets → G3/G4 |
| G2-04 | `values/strings.xml` generated from copy deck | agent | DONE | `tools/gen_strings.py`, 136 strings |
| G2-05 | Supabase migrations for data-model tables + RLS + price resolver | agent | DONE | 0001–0003; validated on Postgres 17 |
| G2-06 | Seed: chains, pilot cities/districts, categories, 118 canonical staples | agent | DONE | `tools/gen_seed.py` → `supabase/seed.sql` |
| G2-06b | "Çekirdek 35" CSV import (`import_seed_prices`, `scripts/import_cekirdek35.sh`) | agent | DONE | Migration 0004; Turkish formats, dry-run, idempotent, Turkish reject reasons |
| G2-07 | Repository interfaces + demo implementations (fictional prices, banner) | agent | DONE | Supabase/Room implementations → G3 |
| G2-08 | CI: build, unit tests, lint, SQL suite; signed AAB → Play Internal | agent | DONE | Not run on GitHub yet (no remote); needs secrets listed in `release.yml` |
| G2-09 | Register domain `mutfaksepeti.com(.tr)`, Play developer account (Personal, D8) | PO | TODO | |
| G2-10 | TÜRKPATENT trademark search "Mutfak Sepeti" (class 9, 35) | PO | TODO | |

## G3 — Core Loop & Offline-First Data
| ID | Task | Owner | Status | Notes |
|---|---|---|---|---|
| G3-01 | `SUPABASE_URL` / `SUPABASE_ANON_KEY` via `local.properties` / env → `BuildConfig`, automatic demo fallback | agent | DONE | `local.properties.example` added; `release.yml` forwards optional secrets |
| G3-02 | Room database (`basket_item`, `resolved_price`), DataStore user profile, Supabase PostgREST RPC (`get_resolved_prices`) | agent | DONE | `OfflineFirstPriceRepository`, `OfflineFirstAktuelRepository`, `RoomBasketRepository` |
| G3-03 | Location seed generator (`SeedLocations.kt`: 3 pilot cities, 83 districts) + non-pilot fallback | agent | DONE | Shared source with `supabase/seed.sql` |
| G3-04 | `:feature:onboarding` (Welcome, pilot city/district + non-pilot Aktüel fallback, household toggles, 25 pre-selected staples) | agent | DONE | Routes to `Karşılaştır` on completion; district switcher in TopAppBar |
| G3-05 | Interactive `Sepetim` (Room persistence, tap-to-edit quantity stepper, category-filtered add sheet) | agent | DONE | `QuantityStepper` domain helper |
| G3-06 | Interactive `Karşılaştır` (single-store vs. smart 2-store split ≥50 ₺/5%, expandable per-store breakdown, `ACTION_SEND` WhatsApp export) | agent | DONE | Non-pilot notice + empty state |
| G3-07 | Interactive `Aktüel` (basket/all toggle, chain filter, discount % badge, one-tap `Sepete ekle`) + clean `Fiş Tara` (permission-minimal) | agent | DONE | `INTERNET` permission only in merged manifest |
| G3-08 | Unit tests (Room/sync/DataStore, Onboarding, QuantityStepper) + `assembleDebug test lintDebug` | agent | DONE | 22 unit tests passing, 0 lint errors |

## G4 — Fiş Tara (On-Device OCR, Turkish Parsers, PII Stripping) & Benim Enflasyonum
| ID | Task | Owner | Status | Notes |
|---|---|---|---|---|
| G4-01 | Pure-Kotlin `PiiSanitizer` (KVKK redaction of PANs, TCKN/VKN, IBAN, phone, email, loyalty IDs, ETTN, POS/cashier) | agent | DONE | 2 unit tests passing |
| G4-02 | Pure-Kotlin `TurkishTextNormalizer`, `TurkishReceiptParser` (all 5 chains + e-Arşiv), `CanonicalProductMatcher` (118 staples + confidence) | agent | DONE | 6 unit tests covering BİM, A101, ŞOK, Migros, Tarım Kredi + e-Arşiv |
| G4-03 | `PersonalInflationCalculator` (`Benim Enflasyonum` monthly spend + pack-normalized multi-date price index) | agent | DONE | 2 unit tests passing |
| G4-04 | Room v2 (`receipt`, `receipt_line`) + Supabase migration `0005` (`submit_anonymized_receipt_prices` RPC with ±35% outlier gate) | agent | DONE | Validated on Postgres 17 + Robolectric Room test |
| G4-05 | Zero-permission capture (ML Kit Document Scanner, Photo Picker, SAF `OpenDocument` PDF) + 100% on-device OCR (`MlKitReceiptOcrEngine` + `PdfRenderer` + 2-column row reconstruction) | agent | DONE | Transitive `ACCESS_NETWORK_STATE` removed via `tools:node="remove"` |
| G4-06 | Confirm-before-save review UI (line edit sheet, KVKK PII banner & consent checkbox, demo fallback) + `Benim Enflasyonum` dashboard + receipt history | agent | DONE | 2 unit tests in `ReceiptViewModelTest` |
| G4-07 | Full verification (`assembleDebug test lintDebug`, merged manifest audit) | agent | DONE | 35 unit tests passing, 0 lint errors, strictly `INTERNET`-only manifest |

## G5 — Monetization (RevenueCat), Settings & KVKK Deletion, Play Store Pack
| ID | Task | Owner | Status | Notes |
|---|---|---|---|---|
| G5-01 | RevenueCat Android SDK `11.5.0` behind `SubscriptionRepository` + `REVENUECAT_ANDROID_API_KEY` from `local.properties`/`BuildConfig` + local Mock fallback | agent | DONE | Includes Debug-only Free/Premium override persisted in DataStore |
| G5-02 | Enforce ADR-0006 Free/Premium gates (`EntitlementGate`: 10/30 basket limit, 2-store split teaser, 4-week inflation window, Aktüel push CTA) | agent | DONE | Unit-tested in `EntitlementGateTest` |
| G5-03 | Play-compliant Turkish Paywall (`PaywallScreen`, dynamic Offerings + D9 79 ₺/ay & 599 ₺/yıl 7-day trial fallback, restore, legal links) | agent | DONE | Unit-tested in `PaywallAndSettingsViewModelTest` |
| G5-04 | `Ayarlar` screen (district switcher, subscription + Play deep-link, community share toggle, KVKK notice, Debug toggle, working "Tüm verilerimi sil") + Supabase migration `0006` | agent | DONE | Wipes Room + DataStore + remote RPC; validated on Postgres 17 + Robolectric |
| G5-05 | Host-ready Turkish legal HTML pages (`docs/legal/gizlilik-politikasi.html`, `kullanim-kosullari.html`, `veri-silme.html`) | agent | DONE | |
| G5-06 | Play Store release & 12-tester closed test pack (`docs/play-store/store_listing_tr.md`, `data_safety_checklist.md`, `closed_test_playbook_tr.md`) | agent | DONE | |
| G5-07 | Verification (`assembleDebug test lintDebug` + `assembleRelease` R8 check + merged manifest audit) | agent | DONE | 40 unit tests, 0 lint errors, 3.8 MB R8 release APK, strictly `INTERNET` + `BILLING` manifest |

## G6
Closed test (≥12 testers × 14 days) → Production pilot in İstanbul, Ankara, Antalya (see `docs/play-store/closed_test_playbook_tr.md`).
