# Google Play Store Listing — Mutfak Sepeti (tr-TR)

## Core Metadata (Play Console Fields)
- **Package ID:** `com.mutfaksepeti.app`
- **Default Language:** `Turkish – tr-TR`
- **Category:** `Shopping` (Alışveriş)
- **Tags:** Market, Alışveriş listesi, Fiyat karşılaştırma, Tasarruf
- **Content Rating (IARC):** `3+ / Everyone` (no UGC chat, no ads, no gambling)
- **Privacy Policy URL:** `https://mrsoldzzsstudio.github.io/mutfak-sepeti/gizlilik-politikasi.html` (host `docs/legal/gizlilik-politikasi.html`)
- **Account / Data Deletion URL:** `https://mrsoldzzsstudio.github.io/mutfak-sepeti/veri-silme.html` (host `docs/legal/veri-silme.html`)

### App Name (29 / 30 chars)
```text
Mutfak Sepeti: Market Fiyatı
```
*(Exact length: 28 characters including spaces — strictly ≤ 30.)*

### Short Description (79 / 80 chars)
```text
Haftalık sepetin hangi markette en ucuz? Kur, 2 markete böl, cebinde kalsın.
```
*(Exact length: 76 characters — strictly ≤ 80.)*

### Full Description (tr-TR, trademark-safe)
```text
Her hafta aynı temel ürünleri alıyorsun: ayçiçek yağı, beyaz peynir, yumurta, kıyma, çay, deterjan… Peki hepsi gerçekten tek bir markette mi en ucuz?

Mutfak Sepeti ile evinin sabit sepetini bir kez kur; BİM, A101, ŞOK, Migros ve Tarım Kredi'de toplam sepet tutarını tek ekranda gör, gerçek tasarrufu lira lira hesapla.

🧺 EVİMİN SABİT SEPETİ
• 118 temel market ürünü arasından evinin düzenli ihtiyaçlarını seç.
• Miktarları hanene göre ayarla, ürün başına en uygun marketi ve fiyat tazelik rozetini ("Bugün doğrulandı", "Aktüel", "Topluluk") gör.

🏪 TEK MARKET Mİ, AKILLI 2 MARKET PLANI MI?
• Tüm sepetinin tek marketteki toplam maliyetini yan yana karşılaştır.
• İkinci markete gitmek gerçekten en az 50 ₺ (veya %5) tasarruf sağlıyorsa Akıllı 2 Market Planı sana hangi ürünü nereden alacağını çıkarır; değmiyorsa "Tek markete gitmen yeterli" der.

💬 TEK DOKUNUŞLA WHATSAPP'TA PAYLAŞ
• Market market ayrılmış alışveriş listesini eşine, annene ya da ev arkadaşına doğal Türkçe formatta tek dokunuşla gönder.

🔥 AKTÜEL TAKİBİ
• Salı, Çarşamba, Perşembe ve Cuma aktüellerinde sepetindeki ürünler indirime girdiğinde indirim oranı ve son gün bilgisiyle tek yerde gör.

🧾 FİŞ TARA & BENİM ENFLASYONUM
• Market fişini ya da e-Arşiv PDF faturanı telefonunun içinde tara; kişisel bilgilerin (kart numarası, TCKN/VKN, telefon, kasiyer) cihazından çıkmadan temizlensin.
• Kendi mutfak enflasyonunu ve aylık market harcamanı takip et.

🔒 İZİN İSTEMEYEN GİZLİLİK
• Konum izni yok. Kamera izni yok. Galeri izni yok.
• Ham fiş fotoğrafı veya PDF sunuculara yüklenmez.
• Tüm verilerini istediğin zaman Ayarlar'dan tek dokunuşla silebilirsin.

Not: Fiyatlar bilgilendirme amaçlıdır, mağaza raf fiyatı esastır. Mutfak Sepeti bağımsız bir uygulamadır; adı geçen market zincirleriyle herhangi bir bağlantısı yoktur.
```

---

## Visual Asset Spec (Play Console)

> **Trademark Rule (ADR-0004):** NEVER include BİM, A101, ŞOK, Migros, or Tarım Kredi logos or brand colors in the app icon, feature graphic, or screenshots. Use neutral text chips only.

| Asset | Dimensions | Content & Copy Spec |
|---|---|---|
| **App Icon** | 512 × 512 px PNG (32-bit, no alpha) | Forest green (`#1B6B3A`) rounded background with crisp white shopping basket vector (`ic_launcher_foreground.xml`). No text. |
| **Feature Graphic** | 1024 × 500 px PNG/JPG | Left: bold headline *"Tek markete bağlı kalma"*, subhead *"Sabit sepetini kur, 5 marketi karşılaştır"*. Right: clean phone mockup showing `Karşılaştır` savings card in TRY (₺). |
| **Screenshot 1 (Hero)** | 1080 × 1920 px (9:16) | **Karşılaştır** — Headline: *"Bu hafta nereden almalı?"* showing Single-Store totals + Smart 2-Store Split savings card in ₺. |
| **Screenshot 2** | 1080 × 1920 px | **Sepetim** — Headline: *"Evimin Sabit Sepeti"* with category groups, freshness badges (`Bugün doğrulandı`, `Aktüel`), and TRY totals. |
| **Screenshot 3** | 1080 × 1920 px | **WhatsApp Paylaşım** — Headline: *"Listeyi tek dokunuşla eve gönder"* showing market-grouped Turkish list preview. |
| **Screenshot 4** | 1080 × 1920 px | **Aktüel** — Headline: *"Sepetindeki indirimleri kaçırma"* showing `-%15` badge and `Son gün` dates. |
| **Screenshot 5** | 1080 × 1920 px | **Fiş Tara** — Headline: *"Fişini tara, kendi enflasyonunu gör"* showing PII-stripped line review + `Benim Enflasyonum`. |
| **Screenshot 6** | 1080 × 1920 px | **Gizlilik** — Headline: *"Konum ve kamera izni istemez"* highlighting zero-permission onboarding district picker. |
