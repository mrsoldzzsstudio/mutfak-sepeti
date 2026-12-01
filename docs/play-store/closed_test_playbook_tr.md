# 12-Tester / 14-Day Closed Test Playbook (Personal Play Account — D8)

Google Play requires new Personal developer accounts to run a **closed test with at least 12 testers who stay continuously opted in for 14 days** before applying for Production access. Our testers also double as our **Kurucu Testçiler** cohort, seeding real receipt prices across **İstanbul, Ankara, and Antalya** (decision D8).

---

## 1. Recruiting Targets (Build a Safe Buffer!)
Recruit **20–24 testers** so that even if 5–8 people drop out or forget to opt in, your continuous opted-in count never dips below 12 (dipping below 12 resets the 14-day clock).

| Pilot City | Target Testers | Weekly Goal per Tester |
|---|---|---|
| **İstanbul** | 8 testers (Anadolu & Avrupa yakası) | 1 basket setup + ≥3 receipts/week (BİM, A101, ŞOK, Migros, Tarım Kredi) |
| **Ankara** | 7 testers (Çankaya, Yenimahalle, Keçiören, Etimesgut) | 1 basket setup + ≥3 receipts/week |
| **Antalya** | 6 testers (Muratpaşa, Konyaaltı, Kepez, Alanya) | 1 basket setup + ≥3 receipts/week |

---

## 2. Step-by-Step Timeline

### Day 0 — Setup & First Upload
1. **Upload the first AAB manually in Play Console** (*Testing ▸ Internal testing*): Google Play API uploads (`release.yml`) work only after the very first AAB is uploaded by hand.
2. Host `docs/legal/*.html` over HTTPS and fill out **App content** (Privacy Policy, Data Safety using `data_safety_checklist.md`, Content Rating, Target Audience).
3. Create a **Closed testing** track (*Kurucu Testçiler*) and add your testers' **Google Play email addresses** (or a Google Group).
4. Promote the verified build to the Closed testing track and wait for Google's initial review (typically 1–3 days).
5. Create a small **WhatsApp tester group** ("Mutfak Sepeti Kurucu Testçiler") for fast feedback and weekly nudges.

### Days 1–14 — Active Testing & Weekly Iteration
- **Day 1:** Send the opt-in link (see WhatsApp template below). Verify in Play Console that **≥18 testers** have both accepted the web opt-in link AND installed the app from Google Play.
- **Days 3–4 (Catalog days):** Refresh **Çekirdek 35** prices via `supabase/scripts/import_cekirdek35.sh` (<15 min) so testers see live Aktüel badges (`Aktüel`, `Bugün doğrulandı`).
- **Day 7 (Midpoint build):** Push at least **1 new build (`versionCode + 1`)** incorporating real tester feedback (e.g. missing store abbreviations in `CanonicalProductMatcher`, UI tweaks). Google Play's production review specifically looks for active iteration during the 14-day window!
- **Day 10:** Check receipt OCR accuracy logs / tester screenshots; verify testers across all 3 cities have scanned both thermal receipts and at least 2–3 e-Arşiv PDFs.
- **Day 14:** Confirm **14 consecutive days with ≥12 opted-in testers** in Play Console Dashboard.

### Day 15 — Apply for Production Access
When answering Play Console's Production Access questionnaire, keep answers concrete and evidence-based:
1. **How did you recruit testers?** → Friends, family, and neighborhood household shoppers in İstanbul, Ankara, and Antalya via a dedicated WhatsApp feedback group.
2. **How did testers engage with the app?** → Set up 20–30 item weekly staple baskets, compared 5 chains + 2-store splits, exported lists to WhatsApp, and scanned thermal/e-Arşiv receipts to verify neighborhood prices and `Benim Enflasyonum`.
3. **What changes did you make based on feedback?** → List the concrete fixes shipped in your Day 7 and Day 12 builds (receipt line matching improvements, Turkish formatting tweaks, paywall clarity).

---

## 3. Hazır WhatsApp Davet Mesajı (Kopyala & Gönder)

```text
Selam 👋 Yeni geliştirdiğim *Mutfak Sepeti* uygulamasını Google Play'de yayına almadan önce küçük bir kurucu test ekibiyle deniyoruz, seni de aramızda görmek çok isterim!

🧺 *Ne yapıyor?*
Evde her hafta aldığın temel ürünleri (yağ, peynir, yumurta, çay, deterjan…) bir kez seçiyorsun; BİM, A101, ŞOK, Migros ve Tarım Kredi'de tek market mi yoksa 2 markete bölmek mi daha ucuz, lira lira gösteriyor. Fiş tarayıp kendi mutfak enflasyonunu da görebiliyorsun. (Konum, kamera veya galeri izni istemiyor.)

📌 *Senden ricamız (14 gün boyunca):*
1. Google Play'de kullandığın Gmail adresini bana yaz.
2. Paylaşacağım test linkinden "Test kullanıcısı ol" deyip uygulamayı indir (14 gün boyunca telefondan silmemen önemli, Google Play kuralı 🙂).
3. Haftada birkaç kez market fişini tarayıp gördüğün eksikleri gruba yaz.

🎁 Katkı veren tüm kurucu testçilere uygulama yayına çıkınca *1 yıllık Mutfak Sepeti Premium* hediye edeceğiz.

Katılmak istersen Gmail adresini ve bulunduğun ilçeyi yazman yeterli! 🙌
```
