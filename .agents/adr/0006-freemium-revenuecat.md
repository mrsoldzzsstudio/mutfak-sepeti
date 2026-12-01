# ADR-0006: Freemium via RevenueCat + Play Billing

- **Status:** Accepted (pricing pending — Q2)

## Decision
- RevenueCat SDK on top of Google Play Billing; single entitlement `premium`.
- Products: `premium_monthly`, `premium_yearly` (base plans), yearly with 7-day free trial offer.
- RevenueCat is source of truth; `revenuecat-webhook` mirrors status to `subscription_status` for server-side gating (e.g., push alerts).

| Feature | Free | Premium |
|---|---|---|
| Staples in basket | 10 | 30 |
| Single-store totals (5 chains) | ✅ | ✅ |
| WhatsApp share | ✅ (viral loop) | ✅ |
| Receipt uploads | ✅ unlimited (feeds data) | ✅ |
| **2-store smart split** | Teaser (savings amount blurred) | ✅ |
| Aktüel matches in-app | ✅ | ✅ |
| **Catalog-day push alerts** | — | ✅ |
| Brand lock | — | ✅ |
| **Benim Enflasyonum** history & charts | Last 4 weeks | Full history |

## Play policy guardrails
Paywall shows price, period, renewal, trial end date, and "İstediğin zaman Google Play'den iptal edebilirsin" link. No dark patterns; close button visible immediately.
