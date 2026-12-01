#!/usr/bin/env python3
"""
Generates seed artifacts from the single source of truth `.agents/specs/staples-catalog.md`.

Outputs
  core/data/src/main/kotlin/com/mutfaksepeti/core/data/seed/SeedCatalog.kt   (app catalog)
  core/data/src/main/kotlin/com/mutfaksepeti/core/data/seed/DemoPrices.kt    (app demo prices, Çekirdek 35)
  supabase/seed.sql                                                          (reference data)
  supabase/seed/cekirdek35_ornek.csv                                         (sample weekly import file)

Demo/sample prices are FICTIONAL placeholders for development only. Never ship them as real prices.

Usage:  python3 tools/gen_seed.py
"""
from __future__ import annotations

import csv
import hashlib
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CATALOG_MD = ROOT / ".agents/specs/staples-catalog.md"
KT_DIR = ROOT / "core/data/src/main/kotlin/com/mutfaksepeti/core/data/seed"
SEED_SQL = ROOT / "supabase/seed.sql"
SAMPLE_CSV = ROOT / "supabase/seed/cekirdek35_ornek.csv"

CATEGORIES = {  # markdown header -> (id, display name)
    "Temel Gıda (Kuru gıda)": ("dry_goods", "Temel Gıda"),
    "Kahvaltılık": ("breakfast", "Kahvaltılık"),
    "Süt Ürünleri": ("dairy", "Süt Ürünleri"),
    "Et, Tavuk, Balık": ("meat_fish", "Et, Tavuk, Balık"),
    "Meyve & Sebze": ("produce", "Meyve & Sebze"),
    "İçecek": ("beverages", "İçecek"),
    "Atıştırmalık": ("snacks", "Atıştırmalık"),
    "Ekmek & Fırın": ("bakery", "Ekmek & Fırın"),
    "Temizlik": ("cleaning", "Temizlik"),
    "Kişisel Bakım": ("personal_care", "Kişisel Bakım"),
    "Bebek": ("baby", "Bebek"),
    "Evcil Hayvan": ("pet", "Evcil Hayvan"),
}

# Tier 1 "Çekirdek 35" (decision D7) = onboarding defaults + these high-velocity extras.
CORE35_EXTRAS = [
    "olive_oil", "chickpea_dry", "dry_beans", "cucumber",
    "lemon", "apple", "banana", "dish_liquid", "softener", "diapers_size4",
]

# FICTIONAL demo prices: canonical_id -> (pack_qty in base unit, price in TRY)
DEMO_BASE = {
    "sunflower_oil": (5000, 529.90), "rice_baldo": (2000, 189.90), "bulgur_pilavlik": (2000, 99.90),
    "pasta_spaghetti": (500, 24.90), "flour_wheat": (5000, 179.90), "sugar_granulated": (3000, 149.90),
    "red_lentil": (1000, 84.90), "tomato_paste": (1650, 159.90), "eggs_30": (30, 189.90),
    "white_cheese_full_fat": (1000, 349.90), "kasar_cheese": (500, 279.90), "olives_black": (1000, 299.90),
    "butter": (500, 339.90), "milk_uht": (1000, 49.90), "yogurt_plain": (2000, 119.90),
    "minced_beef": (1000, 899.90), "chicken_breast": (1000, 289.90), "potato": (1000, 24.90),
    "onion": (1000, 19.90), "tomato": (1000, 44.90), "black_tea": (1000, 349.90),
    "laundry_powder": (6000, 449.90), "dishwasher_tabs": (60, 399.90), "toilet_paper": (32, 289.90),
    "paper_towel": (12, 219.90), "olive_oil": (1000, 449.90), "chickpea_dry": (1000, 89.90),
    "dry_beans": (1000, 109.90), "cucumber": (1000, 39.90),
    "lemon": (1000, 49.90), "apple": (1000, 44.90), "banana": (1000, 89.90),
    "dish_liquid": (1500, 99.90), "softener": (3000, 159.90), "diapers_size4": (60, 549.90),
}
CHAINS = [  # id, display, demo price factor
    ("BIM", "BİM", 0.96), ("A101", "A101", 0.97), ("SOK", "ŞOK", 0.98),
    ("MIGROS", "Migros", 1.07), ("TARIM_KREDI", "Tarım Kredi", 0.95),
]
CHAIN_CATALOG_DAYS = {"BIM": "{2,5}", "A101": "{4}", "SOK": "{3}", "MIGROS": "{}", "TARIM_KREDI": "{}"}
CHAIN_SCOPE = {"BIM": "CHAIN_WIDE", "A101": "CHAIN_WIDE", "SOK": "CHAIN_WIDE", "MIGROS": "BRANCH", "TARIM_KREDI": "BRANCH"}
DEMO_GAPS = {("TARIM_KREDI", x) for x in ["diapers_size4", "dishwasher_tabs", "banana", "lemon", "minced_beef"]}

CITIES = {
    "istanbul": ("İstanbul", "Adalar Arnavutköy Ataşehir Avcılar Bağcılar Bahçelievler Bakırköy Başakşehir Bayrampaşa "
                 "Beşiktaş Beykoz Beylikdüzü Beyoğlu Büyükçekmece Çatalca Çekmeköy Esenler Esenyurt Eyüpsultan Fatih "
                 "Gaziosmanpaşa Güngören Kadıköy Kağıthane Kartal Küçükçekmece Maltepe Pendik Sancaktepe Sarıyer "
                 "Silivri Sultanbeyli Sultangazi Şile Şişli Tuzla Ümraniye Üsküdar Zeytinburnu"),
    "ankara": ("Ankara", "Akyurt Altındağ Ayaş Bala Beypazarı Çamlıdere Çankaya Çubuk Elmadağ Etimesgut Evren Gölbaşı "
               "Güdül Haymana Kahramankazan Kalecik Keçiören Kızılcahamam Mamak Nallıhan Polatlı Pursaklar Sincan "
               "Şereflikoçhisar Yenimahalle"),
    "antalya": ("Antalya", "Akseki Aksu Alanya Demre Döşemealtı Elmalı Finike Gazipaşa Gündoğmuş İbradı Kaş Kemer "
                "Kepez Konyaaltı Korkuteli Kumluca Manavgat Muratpaşa Serik"),
}
EXPECTED_DISTRICTS = {"istanbul": 39, "ankara": 25, "antalya": 19}

TR_FOLD = str.maketrans("çğıöşüÇĞİÖŞÜ", "cgiosuCGIOSU")


def slug(s: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", s.translate(TR_FOLD).lower()).strip("-")


def h(*parts: str) -> float:
    """Deterministic pseudo-random in [0,1)."""
    return int(hashlib.md5("|".join(parts).encode()).hexdigest()[:8], 16) / 0xFFFFFFFF


def parse_catalog():
    products, cat_order, current = [], [], None
    for line in CATALOG_MD.read_text(encoding="utf-8").splitlines():
        if line.startswith("## "):
            title = line[3:].strip()
            current = CATEGORIES.get(title)
            if current:
                cat_order.append(current)
            continue
        if current and re.match(r"^\| [a-z0-9_]+ \|", line) and not line.startswith("| id |"):
            cols = [c.strip() for c in line.strip("|").split("|")]
            pid, name, unit, qty, pack, star = cols
            pmin, pmax = (int(x) for x in pack.split("–"))
            products.append(dict(id=pid, name=name, cat=current[0], unit=unit, qty=int(qty),
                                 pmin=pmin, pmax=pmax, default=star == "⭐"))
    return cat_order, products


def lu_suffix(n: int) -> str:
    """'li/lı/lu/lü after a number, by the vowel of its spoken last word."""
    last = {"1": "i", "2": "i", "3": "ü", "4": "ö", "5": "e", "6": "ı", "7": "i", "8": "i", "9": "u"}
    tens = {"1": "o", "2": "i", "3": "u", "4": "ı", "5": "i", "6": "ı", "7": "i", "8": "e", "9": "a"}
    s = str(n)
    v = last[s[-1]] if s[-1] != "0" else (tens[s[-2]] if len(s) > 1 and s[-2] != "0" else "ü")
    return {"a": "lı", "ı": "lı", "e": "li", "i": "li", "o": "lu", "u": "lu", "ö": "lü", "ü": "lü"}[v]


def pack_label(unit: str, qty: int) -> str:
    def dec(x: float) -> str:
        return (f"{x:.2f}".rstrip("0").rstrip(".")).replace(".", ",")
    if unit == "G":
        return f"{dec(qty / 1000)} kg" if qty >= 1000 else f"{qty} g"
    if unit == "ML":
        return f"{dec(qty / 1000)} L" if qty >= 1000 else f"{qty} ml"
    return f"{qty}'{lu_suffix(qty)}"


def to_x90(lira: float) -> int:
    """Round to a shelf-style price ending in ,90 or ,50 (returns kuruş)."""
    whole = int(lira)
    return whole * 100 + (90 if lira - whole >= 0.3 else 50)


def build_demo_prices(products):
    by_id = {p["id"]: p for p in products}
    rows = []
    for pid, (pack, base) in DEMO_BASE.items():
        p = by_id[pid]
        for cid, cname, factor in CHAINS:
            if (cid, pid) in DEMO_GAPS:
                continue
            variance = (h(pid, cid) - 0.5) * 0.18  # ±9%
            price = to_x90(base * factor * (1 + variance))
            r = h("badge", pid, cid)
            badge, age, regular = "BASELINE", 1 + int(h("age", pid, cid) * 6), None
            if r < 0.12:
                badge, age, regular = "AKTUEL", 0, price
                price = to_x90(price / 100 * 0.85)
            elif r < 0.42:
                badge, age = "VERIFIED_TODAY", 0
            elif r < 0.60:
                badge = "COMMUNITY"
            rows.append(dict(canonical_id=pid, chain_id=cid, label=f"{p['name']} {pack_label(p['unit'], pack)}",
                             pack=pack, price=price, regular=regular, badge=badge, age=age))
    return rows


def kt_str(s: str) -> str:
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'


def write_kotlin(cat_order, products, core35, demo_rows):
    KT_DIR.mkdir(parents=True, exist_ok=True)
    header = "// GENERATED by tools/gen_seed.py from .agents/specs/staples-catalog.md — do not edit by hand.\n"
    cats = ",\n".join(f"        Category({kt_str(cid)}, {kt_str(name)}, {i + 1})" for i, (cid, name) in enumerate(cat_order))
    prods = ",\n".join(
        f"        CanonicalProduct({kt_str(p['id'])}, {kt_str(p['name'])}, {kt_str(p['cat'])}, BaseUnit.{p['unit']}, "
        f"{p['qty']}L, {p['pmin']}L, {p['pmax']}L, isOnboardingDefault = {str(p['default']).lower()}, "
        f"isCore35 = {str(p['id'] in core35).lower()})"
        for p in products)
    (KT_DIR / "SeedCatalog.kt").write_text(
        header + "package com.mutfaksepeti.core.data.seed\n\n"
        "import com.mutfaksepeti.core.model.BaseUnit\n"
        "import com.mutfaksepeti.core.model.CanonicalProduct\n"
        "import com.mutfaksepeti.core.model.Category\n\n"
        "object SeedCatalog {\n"
        f"    val categories: List<Category> = listOf(\n{cats},\n    )\n\n"
        f"    val products: List<CanonicalProduct> = listOf(\n{prods},\n    )\n"
        "}\n", encoding="utf-8")

    rows = ",\n".join(
        f"        DemoPriceRow({kt_str(r['canonical_id'])}, {kt_str(r['chain_id'])}, {kt_str(r['label'])}, {r['pack']}L, "
        f"{r['price']}L, {str(r['regular']) + 'L' if r['regular'] else 'null'}, {kt_str(r['badge'])}, {r['age']})"
        for r in demo_rows)
    (KT_DIR / "DemoPrices.kt").write_text(
        header + "// FICTIONAL demo prices for development only. Never present these as real shelf prices.\n"
        "package com.mutfaksepeti.core.data.seed\n\n"
        "data class DemoPriceRow(\n"
        "    val canonicalId: String,\n    val chainId: String,\n    val label: String,\n    val packQty: Long,\n"
        "    val priceKurus: Long,\n    val regularPriceKurus: Long?,\n    val badge: String,\n    val ageDays: Int,\n)\n\n"
        "object DemoPrices {\n"
        f"    val rows: List<DemoPriceRow> = listOf(\n{rows},\n    )\n"
        "}\n", encoding="utf-8")

    city_lines = ",\n".join(
        f"        City({kt_str(cid)}, {kt_str(name)}, isPilot = true)"
        for cid, (name, _) in CITIES.items())
    district_lines = []
    for cid, (_, names) in CITIES.items():
        ds = names.split()
        assert len(ds) == EXPECTED_DISTRICTS[cid], (cid, len(ds))
        for d in ds:
            district_lines.append(f"        District({kt_str(cid + '-' + slug(d))}, {kt_str(cid)}, {kt_str(d)})")
    (KT_DIR / "SeedLocations.kt").write_text(
        header + "package com.mutfaksepeti.core.data.seed\n\n"
        "import com.mutfaksepeti.core.model.City\n"
        "import com.mutfaksepeti.core.model.District\n\n"
        "object SeedLocations {\n"
        f"    val cities: List<City> = listOf(\n{city_lines},\n    )\n\n"
        f"    val districts: List<District> = listOf(\n" + ",\n".join(district_lines) + ",\n    )\n"
        "}\n", encoding="utf-8")


def sql_str(s: str | None) -> str:
    return "null" if s is None else "'" + s.replace("'", "''") + "'"


def write_seed_sql(cat_order, products, core35):
    out = ["-- GENERATED by tools/gen_seed.py — reference data only (no prices). Idempotent.", "begin;", ""]
    out.append("insert into public.chain (id, display_name, pricing_scope, catalog_days, sort_order) values")
    out.append(",\n".join(
        f"  ({sql_str(cid)}, {sql_str(name)}, '{CHAIN_SCOPE[cid]}', '{CHAIN_CATALOG_DAYS[cid]}', {i + 1})"
        for i, (cid, name, _) in enumerate(CHAINS)))
    out.append("on conflict (id) do update set display_name = excluded.display_name, pricing_scope = excluded.pricing_scope,"
               " catalog_days = excluded.catalog_days, sort_order = excluded.sort_order;\n")

    out.append("insert into public.city (id, name, is_pilot) values")
    out.append(",\n".join(f"  ({sql_str(cid)}, {sql_str(name)}, true)" for cid, (name, _) in CITIES.items()))
    out.append("on conflict (id) do update set name = excluded.name, is_pilot = excluded.is_pilot;\n")

    drows = []
    for cid, (_, names) in CITIES.items():
        ds = names.split()
        assert len(ds) == EXPECTED_DISTRICTS[cid], (cid, len(ds))
        drows += [f"  ({sql_str(cid + '-' + slug(d))}, {sql_str(cid)}, {sql_str(d)})" for d in ds]
    out.append("insert into public.district (id, city_id, name) values")
    out.append(",\n".join(drows))
    out.append("on conflict (id) do update set city_id = excluded.city_id, name = excluded.name;\n")

    out.append("insert into public.category (id, name_tr, sort_order) values")
    out.append(",\n".join(f"  ({sql_str(cid)}, {sql_str(name)}, {i + 1})" for i, (cid, name) in enumerate(cat_order)))
    out.append("on conflict (id) do update set name_tr = excluded.name_tr, sort_order = excluded.sort_order;\n")

    out.append("insert into public.canonical_product (id, name_tr, category_id, base_unit, default_qty, pack_min, pack_max,"
               " is_onboarding_default, is_core35, popularity) values")
    out.append(",\n".join(
        f"  ({sql_str(p['id'])}, {sql_str(p['name'])}, {sql_str(p['cat'])}, '{p['unit']}', {p['qty']}, {p['pmin']}, "
        f"{p['pmax']}, {str(p['default']).lower()}, {str(p['id'] in core35).lower()}, {len(products) - i})"
        for i, p in enumerate(products)))
    out.append("on conflict (id) do update set name_tr = excluded.name_tr, category_id = excluded.category_id,"
               " base_unit = excluded.base_unit, default_qty = excluded.default_qty, pack_min = excluded.pack_min,"
               " pack_max = excluded.pack_max, is_onboarding_default = excluded.is_onboarding_default,"
               " is_core35 = excluded.is_core35, popularity = excluded.popularity;\n")
    out.append("commit;\n")
    SEED_SQL.parent.mkdir(parents=True, exist_ok=True)
    SEED_SQL.write_text("\n".join(out), encoding="utf-8")


def write_sample_csv(demo_rows):
    SAMPLE_CSV.parent.mkdir(parents=True, exist_ok=True)
    cols = ["chain_id", "canonical_id", "label_tr", "brand", "pack_qty", "price_try", "source", "regular_price_try",
            "valid_from", "valid_to", "city_id", "catalog_title", "official_url", "observed_on"]
    with SAMPLE_CSV.open("w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(cols)
        for r in demo_rows:
            tr = lambda k: f"{k // 100},{k % 100:02d}"  # Turkish decimal comma, as typed in Google Sheets (tr-TR)
            if r["badge"] == "AKTUEL":
                w.writerow([r["chain_id"], r["canonical_id"], r["label"], "", r["pack"], tr(r["price"]), "CATALOG",
                            tr(r["regular"]), "2026-12-01", "2026-12-07", "", "Haftanın Aktüel Ürünleri (ÖRNEK)",
                            "", "2026-12-01"])
            else:
                w.writerow([r["chain_id"], r["canonical_id"], r["label"], "", r["pack"], tr(r["price"]), "BASELINE",
                            "", "", "", "", "", "", "2026-12-01"])


def main():
    cat_order, products = parse_catalog()
    ids = [p["id"] for p in products]
    assert len(ids) == len(set(ids)), "duplicate ids"
    defaults = [p["id"] for p in products if p["default"]]
    core35 = set(defaults) | set(CORE35_EXTRAS)
    assert set(CORE35_EXTRAS) <= set(ids)
    assert len(core35) == 35, f"Çekirdek 35 has {len(core35)} items (defaults={len(defaults)})"
    assert core35 == set(DEMO_BASE), sorted(core35 ^ set(DEMO_BASE))
    demo_rows = build_demo_prices(products)
    write_kotlin(cat_order, products, core35, demo_rows)
    write_seed_sql(cat_order, products, core35)
    write_sample_csv(demo_rows)
    print(f"categories={len(cat_order)} products={len(products)} onboarding_defaults={len(defaults)} "
          f"core35={len(core35)} demo_price_rows={len(demo_rows)}")


if __name__ == "__main__":
    main()
