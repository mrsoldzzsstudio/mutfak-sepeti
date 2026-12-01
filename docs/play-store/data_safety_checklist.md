# Google Play Console — Data Safety Checklist (`com.mutfaksepeti.app`)

Exact answers for the **App content ▸ Data safety** form, matched to our actual merged manifest, SDKs, and KVKK architecture as of G5 (`0.5.0`).

## 1. Audited SDKs & Merged Manifest Permissions
| Component | Purpose | Transmits Personal Data? |
|---|---|---|
| Merged Manifest | `android.permission.INTERNET` + `com.android.vending.BILLING` only (`ACCESS_NETWORK_STATE` removed) | No dangerous permissions |
| Room + DataStore | Local basket, district, receipts, personal inflation | **On-device only** |
| Google Play Services ML Kit Document Scanner + Text Recognition | On-device receipt scan & OCR (`PdfRenderer` for PDFs) | **On-device only** (raw photos/PDFs never uploaded) |
| Supabase PostgREST (`get_resolved_prices`, `submit_anonymized_receipt_prices`, `delete_my_user_data`) | Fetches district prices; submits opt-in **anonymized** `(canonical_id, label, pack_qty, price_kurus)` only after `PiiSanitizer` | Optional anonymous price points (non-personal) |
| RevenueCat (`11.5.0`) + Google Play Billing (`9.1.0`) | `premium` subscription entitlement & purchase verification | Purchase history + anonymous App User ID |

---

## 2. Exact Play Console Form Answers

### Overview
- **Does your app collect or share any of the required user data types?** → **Yes** *(because RevenueCat + Google Play Billing process subscription purchase history and an anonymous app instance/user identifier).*
- **Is all of the user data collected by your app encrypted in transit?** → **Yes** (HTTPS/TLS 1.2+ for Supabase and RevenueCat).
- **Which of the following methods of account creation does your app support?** → **My app does not allow users to create an account** *(until G6/post-MVP Sign in with Google is turned on; update this answer when Google Auth is enabled).*
- **Do you provide a way for users to request that their data is deleted?** → **Yes**
  - **Delete data URL:** `https://mrsoldzzsstudio.github.io/mutfak-sepeti/veri-silme.html`
  - **In-app deletion path:** `Ayarlar > Tüm verilerimi sil` (wipes Room + DataStore + calls `delete_my_user_data()`).

### Data Types Collected
| Play Console Category | Data Type | Collected? | Shared with 3rd parties? | Optional? | Purpose |
|---|---|---|---|---|---|
| **Financial info** | Purchase history | **Yes** (via RevenueCat / Google Play Billing for Premium subscriptions) | No (RevenueCat acts as processor) | Yes (only if user subscribes) | App functionality (subscription entitlement) |
| **App info and performance** | Crash logs / Diagnostics | No (no Crashlytics/Sentry SDK bundled in MVP) | No | — | — |
| **Device or other IDs** | App-scoped anonymous ID (RevenueCat anonymous App User ID) | **Yes** | No | No (when RevenueCat key is active) | App functionality (restoring purchases) |
| **Location** | Precise or Approximate location | **No** *(user picks il/ilçe manually; zero location permission)* | No | — | — |
| **Photos and videos** | Receipt images | **No** *(processed 100% on-device via ML Kit; never leave device)* | No | — | — |
| **Files and docs** | e-Arşiv PDFs | **No** *(rendered & OCR'd 100% on-device via `PdfRenderer` + ML Kit; never leave device)* | No | — | — |
| **Personal info** | Name, Email, Phone, TCKN/VKN | **No** *(stripped on-device by `PiiSanitizer` before save/contribution)* | No | — | — |

### Ads, Families & Special Declarations
- **Contains ads?** → **No**
- **Target audience:** 18+ (household grocery shoppers — do NOT include children under 13 to avoid Families Policy friction)
- **News / Government / Health / Financial features:** **No** (explicitly clarify we are NOT affiliated with TÜBİTAK Market Fiyatı or any government agency)
- **Foreground services / Photo & Video permissions declaration:** **Not required** (no `CAMERA`, `READ_MEDIA_IMAGES`, or foreground service permissions in manifest).

---

## 3. Pre-Submission Sanity Checks
1. Verify `app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml` contains ONLY `INTERNET` and `com.android.vending.BILLING` (plus AndroidX dynamic receiver permission).
2. Confirm `gizlilik-politikasi.html`, `kullanim-kosullari.html`, and `veri-silme.html` return HTTP `200 OK` over HTTPS at `https://mrsoldzzsstudio.github.io/mutfak-sepeti` before clicking **Submit for review**.
3. If you add Firebase Crashlytics or FCM push notifications later (for Aktüel push alerts), update this checklist to declare Crash logs / FCM registration token before shipping that release.
