# G6 Release & Launch Checklist — GitHub Push, Secrets & Signed `.aab`

## 1. Replace Placeholder URLs & Email (Required Before Hosting)
Before pushing to GitHub Pages or submitting to Google Play Console, replace `mutfaksepeti.com` and `destek@mutfaksepeti.com` in one command:

```bash
python3 tools/configure_release_urls.py \
  --base-url "https://<github-username>.github.io/<repo-name>" \
  --email "<your-real-support-email>" \
  --controller "<Your Name or Company>"
```

Verify zero placeholders remain:
```bash
rg -n 'mutfaksepeti\.com|destek@|yayın öncesinde' docs/legal/ core/ docs/play-store/ supabase/config.toml
./gradlew test
```

---

## 2. Push Local Repo to GitHub & Enable GitHub Pages
1. Create a new repository on GitHub (e.g. `mutfak-sepeti`).
2. Push your local `main` branch:
   ```bash
   git remote add origin https://github.com/<github-username>/<repo-name>.git
   git push -u origin main
   ```
3. In GitHub **Settings ▸ Pages ▸ Build and deployment**, set **Source** to **GitHub Actions**.
4. Trigger `.github/workflows/pages.yml` (runs automatically on `docs/legal/**` changes or via *Actions ▸ Deploy Legal Pages ▸ Run workflow*).
5. Confirm all 3 URLs return HTTP `200 OK`:
   - `https://<github-username>.github.io/<repo-name>/gizlilik-politikasi.html`
   - `https://<github-username>.github.io/<repo-name>/kullanim-kosullari.html`
   - `https://<github-username>.github.io/<repo-name>/veri-silme.html`

---

## 3. Generate Android Upload Keystore (One-Time, Keep Offline Backup!)
```bash
keytool -genkeypair -v \
  -keystore mutfaksepeti-upload.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias upload \
  -dname "CN=Mutfak Sepeti, O=Mutfak Sepeti, C=TR"
```
> **Never commit `*.jks` or `keystore.properties`.** Store `mutfaksepeti-upload.jks` + passwords in a password manager (1Password / Bitwarden). Play App Signing manages the app signing key; this is your upload key.

Base64-encode the keystore for GitHub Actions:
```bash
base64 -w0 mutfaksepeti-upload.jks   # macOS: base64 -i mutfaksepeti-upload.jks | tr -d '\n'
```

---

## 4. GitHub Actions Secrets Checklist
Add these secrets under **GitHub Repo ▸ Settings ▸ Secrets and variables ▸ Actions** (create the `play-internal` environment first if using environment-scoped secrets, since `release.yml` targets `environment: play-internal`):

| Secret Name | Source | Required For |
|---|---|---|
| `MS_KEYSTORE_BASE64` | Output of `base64 -w0 mutfaksepeti-upload.jks` | Signing `.aab` |
| `MS_KEYSTORE_PASSWORD` | Password set in `keytool` | Signing `.aab` |
| `MS_KEY_ALIAS` | `upload` | Signing `.aab` |
| `MS_KEY_PASSWORD` | Key password set in `keytool` | Signing `.aab` |
| `PLAY_SERVICE_ACCOUNT_JSON` | Google Cloud / Play Console service account JSON (grant *Release manager* on `com.mutfaksepeti.app` only) | Automated Play Internal upload |
| `SUPABASE_URL` | Supabase Dashboard ▸ Project Settings ▸ API (`https://<ref>.supabase.co`) | Live price sync + anonymized receipts |
| `SUPABASE_ANON_KEY` | Supabase Dashboard ▸ Project Settings ▸ API (`anon` public key) | Live price sync + anonymized receipts |
| `REVENUECAT_ANDROID_API_KEY` | RevenueCat Dashboard ▸ Project Settings ▸ API Keys (`goog_...`) | Live Play Billing & Offerings |

---

## 5. Build the Signed Release `.aab`

### Option A — Local Signed `.aab` (Recommended for the Very First Play Console Upload)
> Google Play API uploads (`release.yml`) only work **after** the very first `.aab` for `com.mutfaksepeti.app` is uploaded manually in Play Console.

1. Create git-ignored `local.properties` (with live Supabase & RevenueCat keys) and `keystore.properties`:
   ```properties
   # keystore.properties (git-ignored)
   storeFile=/absolute/path/to/mutfaksepeti-upload.jks
   storePassword=<your-store-password>
   keyAlias=upload
   keyPassword=<your-key-password>
   ```
2. Build and verify the signed App Bundle:
   ```bash
   VERSION_CODE=1 ./gradlew test :app:bundleRelease --no-daemon --max-workers=1 -Dorg.gradle.jvmargs="-Xmx2g"
   ```
3. Outputs:
   - Signed bundle: `app/build/outputs/bundle/release/app-release.aab`
   - R8 mapping (upload to Play Console for deobfuscated crash traces): `app/build/outputs/mapping/release/mapping.txt`
4. Verify the signature before uploading:
   ```bash
   jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab | tail -10
   ```

### Option B — Automated CI Release (Every Subsequent Build)
Tag a release or trigger **Actions ▸ Release → Play Internal testing ▸ Run workflow**:
```bash
git tag v0.5.0 && git push origin v0.5.0
```
The workflow runs unit tests, builds the signed `.aab` with `VERSION_CODE = github.run_number`, uploads `app-release.aab` + `mapping.txt` as workflow artifacts, and publishes a draft release to the Play **Internal testing** track.

---

## 6. Play Console Internal Testing → 12-Tester Closed Testing
1. **Create app** in Play Console (`com.mutfaksepeti.app`, Default language: Turkish, App, Free).
2. **Complete App content**:
   - Privacy Policy URL & Delete Data URL (from Step 2).
   - Data Safety form using `docs/play-store/data_safety_checklist.md`.
   - Store Listing using `docs/play-store/store_listing_tr.md` (no chain logos!).
3. **Configure Monetization (Play Console + RevenueCat)**:
   - Play Console ▸ Subscriptions: create base plans `premium_monthly` (`79 ₺/ay`) and `premium_yearly` (`599 ₺/yıl` + 7-day free trial offer).
   - RevenueCat: link Google Play service account, attach both products to entitlement `premium`, add both to the default Offering (`$rc_annual`, `$rc_monthly`).
4. **Internal testing**:
   - Upload `app-release.aab` + `mapping.txt` manually on *Testing ▸ Internal testing*.
   - Install via the Internal opt-in link on your own Android device and test: onboarding, live Çekirdek 35 prices, 2-store split, WhatsApp share, receipt scan + e-Arşiv PDF, license-tester Play Billing sandbox purchase, and *"Tüm verilerimi sil"*.
5. **Promote to 12-tester Closed Testing**:
   - Follow `docs/play-store/closed_test_playbook_tr.md` to recruit 20–24 testers across İstanbul, Ankara, and Antalya and run the continuous 14-day window (with weekly builds + Çekirdek 35 price refreshes).
