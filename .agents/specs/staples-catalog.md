# Spec: Canonical Staples Catalog (Seed v1)

- `id` = English slug (code). `name_tr` = what the user sees.
- ⭐ = pre-selected in onboarding (`is_onboarding_default`). The default basket has **25 items**, which is a typical 3–4 person Turkish household's weekly/monthly staples.
- `default_qty` is in the base unit (G / ML / PIECE). `pack range` is used to match store products.
- Seed v1 has **118 items** across 12 categories. Editors extend this list; the app never hard-codes it.

## Temel Gıda (Kuru gıda)
| id | name_tr | unit | default_qty | pack range | ⭐ |
|---|---|---|---|---|---|
| sunflower_oil | Ayçiçek yağı | ML | 5000 | 1000–5000 | ⭐ |
| olive_oil | Zeytinyağı | ML | 1000 | 500–5000 | |
| rice_baldo | Pirinç (baldo) | G | 2000 | 1000–5000 | ⭐ |
| rice_osmancik | Pirinç (osmancık) | G | 2000 | 1000–5000 | |
| bulgur_pilavlik | Pilavlık bulgur | G | 2000 | 1000–5000 | ⭐ |
| bulgur_koftelik | Köftelik bulgur | G | 1000 | 500–2500 | |
| pasta_spaghetti | Makarna (spagetti) | G | 2000 | 500–1000 | ⭐ |
| pasta_short | Makarna (burgu/kalem) | G | 1000 | 500–1000 | |
| flour_wheat | Un | G | 5000 | 1000–10000 | ⭐ |
| sugar_granulated | Toz şeker | G | 3000 | 1000–5000 | ⭐ |
| sugar_cube | Küp şeker | G | 1000 | 500–1000 | |
| salt | Tuz | G | 750 | 500–1500 | |
| red_lentil | Kırmızı mercimek | G | 1000 | 500–2500 | ⭐ |
| green_lentil | Yeşil mercimek | G | 1000 | 500–2500 | |
| chickpea_dry | Nohut | G | 1000 | 500–2500 | |
| dry_beans | Kuru fasulye | G | 1000 | 500–2500 | |
| tomato_paste | Domates salçası | G | 1650 | 700–4300 | ⭐ |
| pepper_paste | Biber salçası | G | 1650 | 700–4300 | |
| canned_tomato | Doğranmış domates konservesi | G | 400 | 400–800 | |
| semolina | İrmik | G | 500 | 500–1000 | |
| vermicelli | Şehriye | G | 500 | 250–500 | |
| noodle_eriste | Erişte | G | 500 | 250–1000 | |
| yeast_dry | Kuru maya | G | 30 | 10–100 | |
| baking_powder | Kabartma tozu | G | 30 | 10–100 | |
| breadcrumbs | Galeta unu | G | 200 | 200–500 | |

## Kahvaltılık
| id | name_tr | unit | default_qty | pack range | ⭐ |
|---|---|---|---|---|---|
| eggs_30 | Yumurta (30'lu) | PIECE | 30 | 10–30 | ⭐ |
| white_cheese_full_fat | Beyaz peynir (tam yağlı) | G | 1000 | 500–2000 | ⭐ |
| kasar_cheese | Kaşar peyniri | G | 500 | 200–1000 | ⭐ |
| olives_black | Siyah zeytin | G | 1000 | 400–2000 | ⭐ |
| olives_green | Yeşil zeytin | G | 500 | 400–1000 | |
| butter | Tereyağı | G | 500 | 250–1000 | ⭐ |
| margarine | Margarin | G | 250 | 250–500 | |
| honey | Bal | G | 850 | 450–1000 | |
| jam | Reçel | G | 380 | 290–800 | |
| tahini | Tahin | G | 300 | 300–950 | |
| pekmez | Pekmez | G | 800 | 400–1000 | |
| cocoa_spread | Kakaolu fındık kreması | G | 400 | 200–750 | |
| sucuk | Sucuk | G | 250 | 150–500 | |
| labne | Labne | G | 200 | 150–400 | |
| tulum_cheese | Tulum peyniri | G | 500 | 250–1000 | |
| simit_frozen | Dondurulmuş poğaça/simit | G | 500 | 400–1000 | |

## Süt Ürünleri
| id | name_tr | unit | default_qty | pack range | ⭐ |
|---|---|---|---|---|---|
| milk_uht | Süt (uzun ömürlü) | ML | 4000 | 500–1000 | ⭐ |
| milk_fresh | Süt (günlük) | ML | 2000 | 500–2000 | |
| yogurt_plain | Yoğurt | G | 2000 | 1000–3000 | ⭐ |
| ayran | Ayran | ML | 1000 | 200–2000 | |
| kefir | Kefir | ML | 1000 | 250–1000 | |
| cream_kaymak | Kaymak | G | 200 | 100–250 | |
| cooking_cream | Krema | ML | 200 | 200–1000 | |
| lor_cheese | Lor peyniri | G | 500 | 250–1000 | |

## Et, Tavuk, Balık
| id | name_tr | unit | default_qty | pack range | ⭐ |
|---|---|---|---|---|---|
| minced_beef | Dana kıyma | G | 1000 | 250–1000 | ⭐ |
| beef_cubed | Kuşbaşı dana eti | G | 500 | 250–1000 | |
| chicken_whole | Bütün tavuk | G | 1500 | 1000–2500 | |
| chicken_breast | Tavuk göğsü | G | 1000 | 500–1500 | ⭐ |
| chicken_drumstick | Tavuk baget | G | 1000 | 500–1500 | |
| chicken_thigh | Tavuk but/pirzola | G | 1000 | 500–1500 | |
| canned_tuna | Ton balığı konservesi | G | 240 | 80–480 | |
| frozen_fish | Dondurulmuş balık | G | 500 | 400–1000 | |
| salami | Salam | G | 200 | 100–500 | |
| sausage_hotdog | Sosis | G | 400 | 200–1000 | |

## Meyve & Sebze
| id | name_tr | unit | default_qty | pack range | ⭐ |
|---|---|---|---|---|---|
| potato | Patates | G | 3000 | 1000–5000 | ⭐ |
| onion | Kuru soğan | G | 3000 | 1000–5000 | ⭐ |
| tomato | Domates | G | 2000 | 500–3000 | ⭐ |
| cucumber | Salatalık | G | 1000 | 500–2000 | |
| pepper_green | Sivri biber | G | 500 | 250–1000 | |
| garlic | Sarımsak | G | 250 | 100–500 | |
| lemon | Limon | G | 1000 | 500–1000 | |
| apple | Elma | G | 2000 | 1000–3000 | |
| banana | Muz | G | 1000 | 500–2000 | |
| orange | Portakal | G | 2000 | 1000–3000 | |
| carrot | Havuç | G | 1000 | 500–1000 | |
| frozen_vegetables | Dondurulmuş garnitür | G | 450 | 450–1000 | |

## İçecek
| id | name_tr | unit | default_qty | pack range | ⭐ |
|---|---|---|---|---|---|
| black_tea | Siyah çay (dökme) | G | 1000 | 500–2000 | ⭐ |
| tea_bags | Bardak poşet çay | PIECE | 100 | 25–100 | |
| turkish_coffee | Türk kahvesi | G | 100 | 100–500 | |
| instant_coffee | Hazır kahve | G | 200 | 50–200 | |
| water_large | Su (5 L / damacana) | ML | 5000 | 5000–19000 | |
| mineral_water | Maden suyu (6'lı) | PIECE | 6 | 6–24 | |
| fruit_juice | Meyve suyu | ML | 1000 | 200–1000 | |
| cola | Kola | ML | 2500 | 1000–2500 | |

## Atıştırmalık
| id | name_tr | unit | default_qty | pack range | ⭐ |
|---|---|---|---|---|---|
| biscuits | Bisküvi | G | 500 | 100–1000 | |
| chocolate | Çikolata | G | 80 | 30–200 | |
| chips | Cips | G | 150 | 50–300 | |
| nuts_mixed | Karışık kuruyemiş | G | 300 | 150–500 | |
| sunflower_seeds | Çekirdek | G | 300 | 100–500 | |

## Ekmek & Fırın
| id | name_tr | unit | default_qty | pack range | ⭐ |
|---|---|---|---|---|---|
| bread_loaf | Ekmek | PIECE | 7 | 1–2 | |
| lavash | Lavaş/tortilla | PIECE | 6 | 6–12 | |
| yufka | Yufka | G | 500 | 400–1000 | |
| phyllo_frozen | Milföy hamuru | G | 1000 | 500–1000 | |

## Temizlik
| id | name_tr | unit | default_qty | pack range | ⭐ |
|---|---|---|---|---|---|
| laundry_powder | Toz çamaşır deterjanı | G | 6000 | 1500–10000 | ⭐ |
| laundry_liquid | Sıvı çamaşır deterjanı | ML | 3000 | 1000–5000 | |
| softener | Yumuşatıcı | ML | 3000 | 1000–5000 | |
| dishwasher_tabs | Bulaşık makinesi tableti | PIECE | 60 | 20–120 | ⭐ |
| dish_liquid | Elde bulaşık deterjanı | ML | 1500 | 500–4000 | |
| bleach | Çamaşır suyu | ML | 3000 | 750–4000 | |
| surface_cleaner | Yüzey temizleyici | ML | 2500 | 750–2500 | |
| cream_cleaner | Krem temizleyici (Cif tipi) | ML | 750 | 500–1500 | |
| toilet_paper | Tuvalet kâğıdı | PIECE | 32 | 8–40 | ⭐ |
| paper_towel | Kâğıt havlu | PIECE | 12 | 4–12 | ⭐ |
| napkins | Peçete | PIECE | 150 | 100–500 | |
| garbage_bags | Çöp poşeti | PIECE | 20 | 10–50 | |
| sponge | Bulaşık süngeri | PIECE | 5 | 2–10 | |

## Kişisel Bakım
| id | name_tr | unit | default_qty | pack range | ⭐ |
|---|---|---|---|---|---|
| shampoo | Şampuan | ML | 600 | 300–1000 | |
| bar_soap | Kalıp sabun | PIECE | 4 | 1–6 | |
| liquid_soap | Sıvı sabun | ML | 1500 | 300–3000 | |
| toothpaste | Diş macunu | ML | 100 | 50–150 | |
| shower_gel | Duş jeli | ML | 500 | 250–1000 | |
| deodorant | Deodorant | ML | 150 | 50–200 | |
| wet_wipes | Islak mendil | PIECE | 90 | 50–120 | |
| feminine_pads | Hijyenik ped | PIECE | 20 | 8–40 | |
| cologne | Kolonya | ML | 400 | 200–1000 | |

## Bebek
| id | name_tr | unit | default_qty | pack range | ⭐ |
|---|---|---|---|---|---|
| diapers_size3 | Bebek bezi (3 numara) | PIECE | 100 | 30–150 | |
| diapers_size4 | Bebek bezi (4 numara) | PIECE | 90 | 30–150 | |
| diapers_size5 | Bebek bezi (5 numara) | PIECE | 80 | 30–150 | |
| baby_wipes | Bebek ıslak mendili | PIECE | 180 | 50–240 | |
| baby_formula | Devam sütü / mama | G | 800 | 400–1200 | |

## Evcil Hayvan
| id | name_tr | unit | default_qty | pack range | ⭐ |
|---|---|---|---|---|---|
| cat_food_dry | Kuru kedi maması | G | 1500 | 500–15000 | |
| cat_litter | Kedi kumu | G | 10000 | 5000–20000 | |
| dog_food_dry | Kuru köpek maması | G | 3000 | 1000–15000 | |

## Onboarding behaviour
- The household-size question changes default quantities: 1–2 kişi ×0.6, 3–4 kişi ×1.0, 5+ ×1.5, rounded to sensible pack sizes.
- A "Bebek var mı?" toggle pre-selects `diapers_size4` and `baby_wipes`.
- A "Evcil hayvan var mı?" toggle shows the pet category.
- Free tier allows 10 items, so onboarding asks the user to pick a **Top 10 first**, then shows an upsell: "30 ürüne kadar takip etmek için Premium".
