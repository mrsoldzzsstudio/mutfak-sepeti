# Mutfak Sepeti — Delivery Plan

## Product in One Line
Set your household's recurring staples once; every week see which single store — or which **2-store split** — is cheapest in your district, get alerted on catalog days, and send the list to your family on WhatsApp.

## Gates

| Gate | Scope | Exit criteria | Status |
|---|---|---|---|
| **G0** | Product & architecture brief | Brief approved | ✅ APPROVED (2026-12-01) |
| **G1** | Specs: ADRs, data model, staples catalog, Turkish copy deck, task board | Product owner approves this folder | ✅ APPROVED (2026-12-01) |
| **G2** | Scaffolding: Gradle multi-module project, design system, navigation shell (4 tabs, mock data), Supabase migrations + RLS + "Çekirdek 35" seed import, CI skeleton, TÜBİTAK letter draft | App builds and shows 4 tabs in Turkish; unit tests green; migrations apply cleanly; seed import works | ✅ APPROVED (2026-12-01) |
| **G3** | Core loop: onboarding (district + staples), Sepetim, Karşılaştır (single-store + 2-store split), WhatsApp export, live Supabase + Room offline-first cache | Basket of 25 items resolves prices from Room/Supabase (graceful demo fallback when keys blank); split math, Room/sync, and onboarding unit-tested; 0 lint errors | ✅ APPROVED (2026-12-01) |
| **G4** | Data loops: Fiş Tara (zero-permission Doc Scanner + Photo Picker + e-Arşiv PDF on-device OCR + KVKK PII stripping + 5 Turkish chain parsers + confirm-before-save + anonymized Supabase contribution) & Benim Enflasyonum | All 5 chain fixtures + e-Arşiv + PII + Benim Enflasyonum unit-tested; 0 lint errors; strictly INTERNET-only merged manifest | ✅ APPROVED (2026-12-01) |
| **G5** | Monetization & compliance: RevenueCat paywall (Offerings + D9 fallback), ADR-0006 entitlement gates, Ayarlar + KVKK data deletion, host-ready legal HTML pages, Play Store listing/Data Safety/12-tester closed test pack | Entitlement, paywall, and deletion unit-tested; R8 release minification + debug tests + lint green; strictly INTERNET + BILLING manifest | ✅ APPROVED (2026-12-01) |
| **G6** | Closed test (≥12 testers × 14 days) → production in İstanbul, Ankara, Antalya | Legal pages hosted with real URLs/email; GitHub Actions secrets configured; first signed AAB uploaded to Play Internal → 12-tester Closed Test | 🔄 IN PROGRESS |

## Release Milestones (Personal Play account — D8)

Google Play requires new personal developer accounts to run a **closed test with at least 12 testers who stay opted in for 14 consecutive days** before they can apply for production access.

| Milestone | What happens | Duration |
|---|---|---|
| M1 — Internal testing | Founder + 2–3 friends; G3 build on Play *Internal testing* track via CI | from end of G3 |
| M2 — Closed test cohort ("Kurucu Testçiler") | Recruit **20+ testers** (buffer over 12): ~7 İstanbul, ~7 Ankara, ~6 Antalya. Each tester's mission: build a basket + upload **≥3 receipts/week** from different chains. Feeds Tier 2 long-tail prices. | ≥14 days continuous (plan 21) |
| M3 — Production access application | Answer Play's questionnaire with tester engagement evidence; ship G5 build | ~7 days review |
| M4 — Production pilot | Staged rollout 20% → 100% in pilot cities | — |

> Testers must remain opted in for the whole window; anyone leaving resets the count below 12. Keep a WhatsApp group for testers, and push a new build at least weekly to show active iteration.

## Decision Log

| # | Date | Decision | Ref |
|---|---|---|---|
| D1 | 2026-12-01 | Name **Mutfak Sepeti**, package `com.mutfaksepeti.app` | — |
| D2 | 2026-12-01 | Stack: Kotlin + Jetpack Compose + Supabase + RevenueCat | ADR-0001, 0002, 0006 |
| D3 | 2026-12-01 | Pilot cities: **İstanbul, Ankara, Antalya** | — |
| D4 | 2026-12-01 | **Do not block launch on TÜBİTAK.** Price sources hidden behind adapter/repository interfaces; ship with receipt OCR + curated Aktüel + curated baseline | ADR-0003 |
| D5 | 2026-12-01 | No scraping of any retailer or government site/API | ADR-0004 |
| D6 | 2026-12-01 | Permission-minimal capture (no camera/media/location permissions) | ADR-0005 |
| D7 | 2026-12-01 | **Q1 → Two-tier seeding.** Tier 1 "Çekirdek 35": founder refreshes the 35 highest-velocity staples weekly (chain-wide baseline + Aktüel) via CSV import script, target <15 min/week. Tier 2 (long-tail ~83 items = 118 − 35): organic via receipt/e-Arşiv OCR from closed-test cohort and early users. Freshness badges: "Bugün doğrulandı", "Aktüel", "Topluluk". | ADR-0003, `supabase/scripts/` |
| D8 | 2026-12-01 | **Q3 → Personal Play developer account.** Release plan built around the 12-tester / 14-day closed test (see Release Milestones); testers double as receipt seeders across the 3 pilot cities. | — |
| D9 | 2026-12-01 | **Q2 → Pricing confirmed:** 79 ₺/ay, 599 ₺/yıl, 7-day free trial; served via **RevenueCat Offerings** so prices/packages change without an app release. | ADR-0006 |
| D10 | 2026-12-01 | **Q4 → TÜBİTAK BİLGEM data-access inquiry drafted** (`docs/tubitak_data_request_tr.md`), non-blocking. | ADR-0003 |
| D11 | 2026-12-01 | Toolchain baseline: AGP 9.5, Gradle 9.x, Kotlin 2.3, compileSdk 37.2, targetSdk 36, minSdk 26. | ADR-0001 |

## Open Questions

All G1 questions (Q1–Q4) resolved → D7–D10. New questions will be appended here.

## Key Risks

| Risk | Impact | Mitigation |
|---|---|---|
| Sparse prices in week 1 | Comparison looks empty → churn | Çekirdek 35 weekly refresh (D7), show confidence labels, launch city by city |
| Product matching errors (private labels) | Wrong savings claims | Canonical staples + pack-size ranges + human verification queue |
| Trademark / impersonation flags | Play rejection | No chain logos in icon/screenshots; neutral store chips; disclaimer |
| Receipt layout changes | Parser breaks | Versioned per-chain parsers, fallback "manual line edit" UI |
| Government app (Market Fiyatı) is free | Positioning | Differentiate on habit loop: fixed basket, Aktüel radar, family sharing, personal inflation |
