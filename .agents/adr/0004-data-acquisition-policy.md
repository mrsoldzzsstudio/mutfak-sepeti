# ADR-0004: Data Acquisition Policy — No Scraping

- **Status:** Accepted (2026-12-01)

## Decision
**Allowed**
- User-submitted receipts and e-Arşiv PDFs (with explicit consent; price facts only).
- Editor-entered price facts from catalogs that chains publish themselves (item, price, validity dates) + link to the official catalog page.
- Editor / field-panel shelf price collection (prices are public facts).
- Licensed feeds with a signed agreement (TÜBİTAK BİLGEM, retailer or affiliate feeds).

**Forbidden**
- Automated scraping of retailer websites or apps (Migros Sanal Market, A101 Kapıda, ŞOK, BİM, Tarım Kredi).
- Reverse-engineered / undocumented APIs, including `api.marketfiyati.org.tr`.
- Re-hosting catalog images or retailer product photos.
- Chain logos in app icon, feature graphic, or screenshots.

**Required in-app**
- Disclaimer (Settings + first comparison): "Mutfak Sepeti; BİM, A101, ŞOK, Migros ve Tarım Kredi ile bağlantılı değildir. Fiyatlar bilgilendirme amaçlıdır, raf fiyatı esastır."
- "Fiyat yanlış" report button on every price (Play UGC policy).

## Consequences
Slower data growth than scraping, but no ToS/legal exposure and a defensible Play listing.
