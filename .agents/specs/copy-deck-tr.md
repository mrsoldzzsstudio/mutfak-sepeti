# Spec: Turkish Copy Deck (tr-TR)

Rules
- Use the friendly **"sen"** form, warm and short, like a sensible neighbour, not a bank.
- Use "market", not "süpermarket". Use "aktüel", not "katalog". Use "fiş", not "makbuz".
- Money format: `1.842,50 ₺`. Percent format: `%8,2` (the % sign comes first in Turkish).
- Chain names in plain text only: BİM, A101, ŞOK, Migros, Tarım Kredi. **No logos.** The dotted capital İ in BİM is mandatory.
- String keys are English snake_case and map to `values/strings.xml`.

## 1. Navigation
| key | tr |
|---|---|
| tab_basket | Sepetim |
| tab_compare | Karşılaştır |
| tab_aktuel | Aktüel |
| tab_receipt | Fiş Tara |

## 2. Onboarding
| key | tr |
|---|---|
| onb_welcome_title | Her hafta aynı şeyleri alıyorsun. Neden hep aynı markete? |
| onb_welcome_body | Evinin sabit sepetini bir kez kur, hangi markette daha ucuz olduğunu her hafta biz söyleyelim. |
| onb_welcome_cta | Hadi başlayalım |
| onb_district_title | Nerede alışveriş yapıyorsun? |
| onb_district_body | Fiyatlar semtten semte değişebiliyor. Konum izni istemiyoruz, sadece il ve ilçeni seç. |
| onb_district_city_hint | İl seç |
| onb_district_district_hint | İlçe seç |
| onb_district_not_pilot | Şimdilik İstanbul, Ankara ve Antalya'dayız. Şehrine gelince haber verelim mi? |
| onb_household_title | Evde kaç kişisiniz? |
| onb_household_opt_small | 1–2 kişi |
| onb_household_opt_mid | 3–4 kişi |
| onb_household_opt_large | 5 ve üzeri |
| onb_household_baby | Evde bebek var |
| onb_household_pet | Evcil hayvanımız var |
| onb_staples_title | Evimin Sabit Sepeti |
| onb_staples_body | Her hafta ya da her ay mutlaka aldığın ürünleri seç. Sonra istediğin zaman değiştirebilirsin. |
| onb_staples_counter | %1$d / %2$d ürün seçildi |
| onb_staples_free_limit | Ücretsiz planda 10 ürün takip edebilirsin. 30 ürün için Premium'a geç. |
| onb_staples_cta | Sepetimi hesapla |
| onb_notif_title | Aktüel günlerinde haber verelim mi? |
| onb_notif_body | Sepetindeki bir ürün BİM, A101, ŞOK, Migros ya da Tarım Kredi'de indirime girince sana bildirim gönderelim. Reklam yok, spam yok. |
| onb_notif_allow | Evet, haber ver |
| onb_notif_later | Şimdi değil |

## 3. Sepetim
| key | tr |
|---|---|
| basket_title | Evimin Sabit Sepeti |
| basket_summary | %1$d ürün · en ucuz %2$s |
| basket_add | Ürün ekle |
| basket_search_hint | Ürün ara: peynir, deterjan, çay… |
| basket_qty_label | Miktar |
| basket_brand_lock | Marka sabitle |
| basket_brand_lock_premium | Sevdiğin markayı sabitlemek Premium'da |
| basket_remove | Sepetten çıkar |
| basket_empty_title | Sepetin boş |
| basket_empty_body | Önce sabit ürünlerini ekle, gerisini biz hesaplayalım. |

## 4. Karşılaştır
| key | tr |
|---|---|
| compare_title | Bu hafta nereden almalı? |
| compare_single_header | Tek markette alırsan |
| compare_cheapest_badge | En ucuz |
| compare_coverage | %1$d/%2$d ürünün fiyatı var |
| compare_insufficient | Yetersiz veri |
| compare_estimated | tahmini |
| compare_split_header | Akıllı 2 Market Planı |
| compare_split_body | %1$s + %2$s ile alırsan cebinde **%3$s** kalır. |
| compare_split_not_worth | Tek markete gitmen yeterli 👍 İkinci markete gitmeye değmez. |
| compare_split_locked | 2 markete bölersen ne kadar kazanacağını gör |
| compare_share_cta | WhatsApp'ta paylaş |
| compare_freshness_fresh | Güncel |
| compare_freshness_days | Son %1$d gün içinde doğrulandı |
| compare_freshness_estimated | Tahmini fiyat |
| compare_report_price | Fiyat yanlış mı? |
| compare_disclaimer | Fiyatlar bilgilendirme amaçlıdır, raf fiyatı esastır. Mutfak Sepeti; BİM, A101, ŞOK, Migros ve Tarım Kredi ile bağlantılı değildir. |

### Report-price sheet
| key | tr |
|---|---|
| report_title | Ne yanlış? |
| report_wrong_price | Fiyat farklı |
| report_wrong_product | Ürün yanlış eşleşmiş |
| report_out_of_stock | Markette yok |
| report_other | Başka bir şey |
| report_thanks | Teşekkürler! Kontrol edip düzelteceğiz. |

## 5. WhatsApp Export Template
```
🛒 *Bu haftanın market listesi*
Toplam: *{total}* · Tek markete göre *{savings} kârdayız* 🎉

*{storeA}* ({storeATotal})
• {item} – {packs}
• …

*{storeB}* ({storeBTotal})
• {item} – {packs}
• …

_Mutfak Sepeti ile hesaplandı_ 👉 {deeplink}
```
- When there is no split, use the single-store variant: "Hepsi *{store}*'dan, toplam *{total}*".
- Turkish suffix after store names: "'dan/'den/'tan/'ten" must follow vowel harmony. Use the helper `TurkishSuffix.ablative(storeName)`, for example BİM'den, A101'den, ŞOK'tan, Migros'tan, Tarım Kredi'den.

## 6. Aktüel
| key | tr |
|---|---|
| aktuel_title | Bu hafta sepetinde indirimde |
| aktuel_count | Sepetindeki %1$d ürün indirimde |
| aktuel_valid_until | Son gün: %1$s |
| aktuel_open_official | Aktüeli marketin sitesinde gör |
| aktuel_empty | Bu hafta sepetindeki ürünlerde indirim yok. Aktüel günlerinde tekrar bakarız. |
| aktuel_alerts_premium | Aktüel çıkar çıkmaz bildirim almak için Premium'a geç |

### Push notifications (catalog days are server-driven)
| key | tr |
|---|---|
| push_aktuel_single | %1$s aktüeli çıktı! %2$s %3$s 🔥 |
| push_aktuel_multi | %1$s aktüelinde sepetindeki %2$d ürün indirimde. Bak, kaçırma! |
| push_weekly_summary | Bu haftanın en hesaplı sepeti: %1$s. Cebinde %2$s kalıyor. |
| push_price_drop | %1$s fiyatı düştü: %2$s → %3$s |
| push_channel_aktuel | Aktüel bildirimleri |
| push_channel_weekly | Haftalık özet |

## 7. Fiş Tara
| key | tr |
|---|---|
| receipt_title | Fişini tara, fiyatları birlikte güncelleyelim |
| receipt_body | Market fişin ya da e-Arşiv faturan, semtindeki fiyatları herkes için daha doğru yapar. |
| receipt_scan_cta | Fişi tara |
| receipt_gallery_cta | Galeriden seç |
| receipt_pdf_cta | e-Arşiv PDF yükle |
| receipt_processing | Fişin okunuyor… |
| receipt_review_title | Doğru okumuş muyuz? |
| receipt_review_body | Hatalı satırı düzeltebilir ya da silebilirsin. Sadece ürün ve fiyatlar paylaşılır. |
| receipt_privacy_note | Adın, kart numaran ve fatura bilgilerin telefondan çıkmaz. |
| receipt_store_detected | %1$s fişi · %2$s |
| receipt_confirm_cta | Onayla ve gönder |
| receipt_thanks | Eline sağlık! %1$d fiyat güncellendi. 🙌 |
| receipt_unreadable | Fiş okunamadı. Daha aydınlık bir yerde, fişi düz tutarak tekrar dener misin? |
| receipt_unsupported_store | Bu marketi henüz desteklemiyoruz ama fişini kişisel harcamana ekledik. |

### Benim Enflasyonum
| key | tr |
|---|---|
| inflation_title | Benim Enflasyonum |
| inflation_basket_change | Sabit sepetin başladığından beri %1$s pahalandı |
| inflation_vs_official | Senin sepetin %1$s · Türkiye gıda enflasyonu %2$s |
| inflation_monthly_spend | Bu ay markete %1$s harcadın |
| inflation_premium | Tüm geçmişini görmek için Premium |

## 8. Paywall (Play-compliant)
| key | tr |
|---|---|
| paywall_title | Mutfak Sepeti Premium |
| paywall_benefit_split | Akıllı 2 Market Planı ile her hafta daha fazla tasarruf |
| paywall_benefit_alerts | Aktüel günlerinde anında bildirim |
| paywall_benefit_30 | 30 ürüne kadar sabit sepet + marka sabitleme |
| paywall_benefit_inflation | Benim Enflasyonum: tüm geçmiş ve grafikler |
| paywall_yearly | Yıllık · %1$s (ayda yalnızca %2$s) |
| paywall_monthly | Aylık · %1$s |
| paywall_trial | İlk 7 gün ücretsiz, sonra %1$s/yıl. Deneme bitmeden iptal edersen ücret alınmaz. |
| paywall_cta_trial | 7 gün ücretsiz dene |
| paywall_cta | Premium'a geç |
| paywall_renewal_terms | Abonelik, iptal edilmediği sürece dönem sonunda otomatik yenilenir. İstediğin zaman Google Play > Abonelikler'den iptal edebilirsin. |
| paywall_restore | Satın alımları geri yükle |
| paywall_close | Şimdi değil |

## 9. Privacy & Consent (KVKK)
| key | tr |
|---|---|
| kvkk_title | Verilerin sende güvende |
| kvkk_body | Sepetini ve ilçeni, sana en ucuz marketi gösterebilmek için saklıyoruz. Fişlerinden sadece ürün adı, fiyat, market ve tarih bilgisini, isimsiz olarak paylaşıyoruz. |
| kvkk_link | KVKK Aydınlatma Metni |
| kvkk_consent_receipt | Fişlerimdeki fiyatların isimsiz olarak diğer kullanıcılarla paylaşılmasına açık rıza veriyorum. |
| settings_delete_account | Hesabımı ve verilerimi sil |
| settings_delete_confirm | Sepetin, fişlerin ve tüm verilerin kalıcı olarak silinecek. Emin misin? |

## 10. Errors & Generic
| key | tr |
|---|---|
| error_offline | İnternet yok gibi görünüyor. Son kaydedilen fiyatları gösteriyoruz. |
| error_generic | Bir şeyler ters gitti. Tekrar dener misin? |
| action_retry | Tekrar dene |
| action_ok | Tamam |
| action_cancel | Vazgeç |
| action_save | Kaydet |

## 11. Play Store Listing
- **Title (≤30):** Mutfak Sepeti: Market Fiyatları
- **Short description (≤80):** Haftalık sepetin hangi markette daha ucuz? Kur, karşılaştır, tasarruf et.
- **Full description (draft):**

> Her hafta aynı ürünleri alıyorsun: yağ, peynir, yumurta, çay, deterjan… Peki hepsi gerçekten aynı markette mi en ucuz?
>
> **Mutfak Sepeti** ile evinin sabit sepetini bir kez kur; BİM, A101, ŞOK, Migros ve Tarım Kredi'de toplam tutarı tek ekranda gör.
>
> 🧺 **Evimin Sabit Sepeti:** 30 ürüne kadar düzenli aldıklarını kaydet.
> 🏪 **Tek market mi, iki market mi?** Akıllı 2 Market Planı ile ne kadar tasarruf edeceğini lira lira gör.
> 🔥 **Aktüel Takibi:** Salı, Çarşamba, Perşembe ve Cuma aktüellerinde sepetindeki ürün indirime girince haber al.
> 🧾 **Fiş Tara:** Market fişini ya da e-Arşiv faturanı tara, semtindeki fiyatları güncelle, kendi mutfak enflasyonunu takip et.
> 💬 **WhatsApp'ta Paylaş:** Market market ayrılmış listeyi tek dokunuşla eşine, annene, ev arkadaşına gönder.
>
> Konum izni istemiyoruz. Kişisel bilgilerin fişten çıkarılır, telefonundan çıkmaz.
>
> _Mutfak Sepeti bağımsız bir uygulamadır; adı geçen marketlerle bağlantılı değildir. Fiyatlar bilgilendirme amaçlıdır._

## 12. Freshness Badges (D7)
| key | tr |
|---|---|
| badge_verified_today | Bugün doğrulandı |
| badge_aktuel | Aktüel |
| badge_community | Topluluk |
| badge_baseline_days | %1$d gün önce |
| badge_estimated | Tahmini |

## 13. G2 Shell Additions
| key | tr |
|---|---|
| app_name | Mutfak Sepeti |
| demo_banner | Örnek fiyatlar gösteriliyor. Gerçek fiyatlar yakında. |
| district_label | 📍 %1$s |
| basket_item_qty_packs | %1$s · %2$s |
| basket_waiting_price | Fiyat bekleniyor · fişini tara, ilk sen güncelle |
| basket_cheapest_at | En ucuz: %1$s · %2$s |
| basket_limit_counter | %1$d / %2$d ürün |
| compare_cheapest_summary | Tek markette en ucuzu **%1$s**: %2$s |
| compare_unpriced_note | %1$d ürünün henüz fiyatı yok. Fişini tarayarak eklenmesine yardım edebilirsin. |
| compare_split_store_items | %1$d ürün · %2$s |
| compare_share_chooser | Listeyi gönder |
| aktuel_regular_price | Normalde %1$s |
| receipt_coming_soon | Yakında |
| receipt_inflation_placeholder | Fişlerini taradıkça kendi mutfak enflasyonunu burada göreceksin. |
| action_add | Ekle |
| action_remove | Çıkar |

## 14. G3 Onboarding & Core Loop Additions
| key | tr |
|---|---|
| onb_next | Devam et |
| onb_back | Geri |
| onb_district_search_hint | İlçe ara… |
| onb_district_other_city | Başka bir şehirdeyim |
| onb_district_other_city_label | Türkiye geneli (Aktüel) |
| onb_district_non_pilot_body | Şimdilik İstanbul, Ankara ve Antalya'da ilçe bazlı fiyat takibi yapıyoruz. Diğer şehirlerde ulusal aktüel indirimlerini ve fiş takibini hemen kullanabilirsin. |
| onb_district_non_pilot_cta | Aktüel moduyla devam et |
| onb_household_subtitle | Evine göre sepet önerisini hemen ayarlayalım. |
| onb_staples_search_hint | Ürün ara… |
| onb_staples_all_categories | Tümü |
| onb_staples_min_hint | Devam etmek için en az 1 ürün seç. |
| onb_staples_limit_reached | En fazla %1$d ürün seçebilirsin. |
| basket_qty_edit_title | Miktarı ayarla |
| basket_qty_decrease | Azalt |
| basket_qty_increase | Artır |
| compare_split_show_items | Alışveriş listesini göster |
| compare_split_hide_items | Listeyi gizle |
| compare_non_pilot_note | Aktüel modundasın: ulusal aktüel ve genel raf fiyatları gösteriliyor. |
| compare_empty_title | Karşılaştırılacak ürün yok |
| compare_empty_body | Sepetim sekmesinden sabit ürünlerini ekle, en ucuz marketi hemen hesaplayalım. |
| aktuel_filter_basket | Sepetimdekiler |
| aktuel_filter_all | Tüm aktüeller |
| aktuel_all_chains | Tüm marketler |
| aktuel_add_to_basket | Sepete ekle |
| aktuel_in_basket | Sepetinde |
| aktuel_empty_all | Bu hafta aktif aktüel indirimi bulunamadı. |
| aktuel_discount_badge | -%%%1$d |
| district_change_title | İlçeni değiştir |
| sync_refreshing | Fiyatlar güncelleniyor… |
| sync_refresh_cta | Yenile |

## 15. G4 Receipt OCR & Benim Enflasyonum Additions
| key | tr |
|---|---|
| receipt_demo_sample_cta | Örnek fişle dene |
| receipt_pii_stripped | Kişisel bilgiler telefonunda temizlendi (%1$d alan gizlendi). |
| receipt_pii_clean | Kişisel bilgi tespit edilmedi. Sadece ürün ve fiyatlar okundu. |
| receipt_chain_select | Market seç |
| receipt_chain_unknown | Market seçilmedi |
| receipt_line_check_needed | Kontrol et |
| receipt_line_unmatched | Ürün eşleştir |
| receipt_line_edit_title | Satırı düzenle |
| receipt_line_price_label | Fiyat (₺) |
| receipt_line_product_label | Eşleşen ürün |
| receipt_line_no_product | Eşleştirme yok (sadece harcamaya ekle) |
| receipt_save_local_cta | Kişisel harcamama kaydet |
| receipt_saved_local_thanks | Fişin kişisel harcamana kaydedildi (%1$d ürün). |
| receipt_saved_offline_thanks | Fişin kaydedildi. İnternet gelince isimsiz fiyatlar güncellenecek. |
| receipt_history_header | Son fişlerin |
| receipt_history_item_count | %1$d ürün |
| receipt_delete | Fişi sil |
| receipt_scanner_unavailable | Belge tarayıcı bu cihazda kullanılamıyor. Galeriden seçerek devam edebilirsin. |
| inflation_need_more_data | Aynı ürünleri farklı günlerde taradıkça kişisel enflasyonun burada hesaplanacak. |
| inflation_basket_down | Sabit sepetin başladığından beri %1$s ucuzladı |
| inflation_basket_flat | Sabit sepetin başladığından beri aynı kaldı |
| inflation_items_header | Fiyatı en çok değişenler |
| inflation_price_transition | %1$s → %2$s |
| inflation_receipt_count | %1$d fiş kaydedildi |

## 16. G5 Settings, Paywall & KVKK Additions
| key | tr |
|---|---|
| settings_title | Ayarlar |
| settings_section_location | Konum |
| settings_location_subtitle | İlçe değiştir |
| settings_section_subscription | Abonelik |
| settings_plan_free | Ücretsiz plan |
| settings_plan_premium | Mutfak Sepeti Premium |
| settings_upgrade_cta | Premium'a geç |
| settings_manage_play | Google Play'de aboneliği yönet |
| settings_section_privacy | Gizlilik ve KVKK |
| settings_community_share_title | İsimsiz fiyat paylaşımı |
| settings_community_share_subtitle | Fiş tararken sadece ürün adı ve fiyat bilgisinin isimsiz olarak paylaşılmasını varsayılan yap. |
| settings_privacy_policy | Gizlilik Politikası |
| settings_terms | Kullanım Koşulları |
| settings_kvkk_notice_title | KVKK Aydınlatma Metni |
| settings_kvkk_notice_body | Mutfak Sepeti; konum izni, kamera izni veya galeri izni istemez. Sabit sepetin ve fiş geçmişin telefonunda saklanır. Açık rızanla paylaştığın fiş fiyatlarından kart numarası, TCKN/VKN, telefon, IBAN ve kasiyer bilgileri telefonundan çıkmadan önce temizlenir; yalnızca ürün, fiyat, market ve tarih bilgisi isimsiz olarak iletilir. KVKK md. 11 kapsamındaki hakların için tüm verilerini istediğin zaman bu ekrandan tek dokunuşla silebilirsin. |
| settings_section_danger | Veri yönetimi |
| settings_delete_all_cta | Tüm verilerimi sil |
| settings_delete_done | Tüm verilerin silindi. |
| settings_section_debug | Geliştirici araçları (Debug) |
| settings_debug_premium_title | Premium modu simüle et |
| settings_debug_premium_subtitle | Canlı RevenueCat anahtarı olmadan Ücretsiz/Premium kilitlerini test et. |
| paywall_badge_best_value | En avantajlı |
| paywall_trial_badge | 7 gün ücretsiz dene |
| paywall_restore_success | Satın alımların geri yüklendi. |
| paywall_restore_empty | Aktif bir Premium abonelik bulunamadı. |
| paywall_purchase_error | Satın alma tamamlanamadı. Tekrar dener misin? |
| paywall_active_notice | Premium aboneliğin aktif. Tüm özellikler açık. |
| paywall_legal_links | Gizlilik Politikası · Kullanım Koşulları |
| compare_split_teaser_cta | Premium ile aç |
| compare_split_teaser_badge | Tasarruf hazır |
| inflation_free_window_note | Ücretsiz planda son 4 haftanın verisi gösterilir. |

> **Suffix rule:** never put a Turkish case suffix right after a `%s` placeholder in a resource string (e.g. `%1$s'te`). The right form depends on the word (BİM'de / ŞOK'ta). Either reword the string, or build the word in code with `TurkishSuffix` (`:core:domain`).
