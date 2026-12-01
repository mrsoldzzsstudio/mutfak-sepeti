# ADR-0001: Native Android with Kotlin + Jetpack Compose

- **Status:** Accepted (2026-12-01)

## Context
Android-first MVP, fast first-try Play approval, heavy use of Google Play services (ML Kit Document Scanner, Text Recognition, FCM, Play Billing). iOS is not in MVP scope.

## Decision
- Kotlin 2.x, Jetpack Compose, Material 3, single-activity, type-safe Navigation Compose.
- MVVM + unidirectional data flow; Hilt DI; Coroutines/Flow.
- Modules:
  - `:app` — entry, navigation graph, DI wiring
  - `:core:model` — pure Kotlin domain models
  - `:core:domain` — use cases, repository interfaces, basket engine
  - `:core:data` — repository implementations (Supabase + Room)
  - `:core:database` — Room
  - `:core:network` — supabase-kt client
  - `:core:designsystem` — theme, components, ₺ formatting
  - `:core:billing` — RevenueCat wrapper
  - `:feature:onboarding`, `:feature:basket`, `:feature:compare`, `:feature:aktuel`, `:feature:receipt`, `:feature:paywall`, `:feature:settings`
- minSdk 26; targetSdk = current Play requirement at G2 time; R8 + Baseline Profiles.
- Locale: app ships **Turkish only** (`tr`) for MVP; strings in `values/strings.xml` are Turkish. Use `Locale("tr", "TR")` explicitly for case conversion (dotted/dotless İ/ı bug).

## Consequences
- Best ML Kit / Play integration; no bridge layer.
- iOS later via Kotlin Multiplatform sharing `:core:model` and `:core:domain`.
