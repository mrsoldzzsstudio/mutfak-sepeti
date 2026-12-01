# ADR-0005: Permission-Minimal Capture & Privacy

- **Status:** Accepted (2026-12-01)

## Decision
| Need | Solution | Permission |
|---|---|---|
| Receipt photo | ML Kit **Document Scanner** (Play services UI, auto-crop) | none |
| Receipt from gallery | Android **Photo Picker** | none |
| e-Arşiv PDF | Storage Access Framework (`OpenDocument`, `application/pdf`) + Share-to-app intent filter | none |
| OCR | ML Kit Text Recognition v2, bundled Latin model, on-device | none |
| PDF text | PdfBox-Android text layer; fall back to render + OCR | none |
| Location | User picks il/ilçe in onboarding | none |
| Alerts | FCM push sent by server | `POST_NOTIFICATIONS` (runtime, asked after first value moment, not at launch) |
| Network | — | `INTERNET` |

### On-device PII stripping (before any upload)
Drop lines matching: customer name / "SAYIN", VKN/TCKN (10–11 digits), masked card numbers, phone, address lines, e-Arşiv ETTN/UUID, cashier name. Upload only: chain, branch district, purchase date, line items (normalized text, qty, unit price, total), receipt total.

## Consequences
- Data Safety form stays small: "Purchase history (optional, user-provided)", "App activity", "Device IDs (crash/analytics)".
- No sensitive-permission declarations needed in Play Console.
