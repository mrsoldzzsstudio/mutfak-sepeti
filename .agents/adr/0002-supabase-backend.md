# ADR-0002: Supabase as Backend

- **Status:** Accepted (2026-12-01)

## Context
Needs relational price analytics, auth, scheduled jobs, serverless ingestion, and an admin surface for editors — with minimal ops.

## Decision
- **Supabase** (Postgres + RLS, Auth, Edge Functions, `pg_cron`, Storage), **EU (Frankfurt) region**.
- Auth: anonymous sign-in on first launch (zero friction), upgradable to Google Sign-In or phone OTP to sync across devices / family.
- Edge Functions: `ingest-receipt`, `ingest-catalog`, `ingest-baseline`, `resolve-prices`, `aktuel-dispatch`, `revenuecat-webhook`, `delete-account`.
- Admin console for editors: Supabase Studio + a minimal internal web form (G4) for Aktüel and baseline entry.
- Migrations version-controlled under `supabase/migrations`.

## KVKK
- Hosting abroad = cross-border transfer → sign **standard contract** with provider, notify KVKK Authority within 5 business days.
- Store no raw receipt images server-side by default; only PII-stripped price facts.
- User data export & deletion endpoints from day one.

## Consequences
- Fast to ship; SQL-native analytics for inflation charts.
- Vendor lock-in is moderate (Postgres is portable).
