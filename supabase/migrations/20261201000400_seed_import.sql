-- Mutfak Sepeti — "Çekirdek 35" founder seed import (decision D7, Tier 1)
--
-- Weekly routine (< 15 min): edit the Google Sheet → File ▸ Download ▸ CSV →
--   supabase/scripts/import_cekirdek35.sh path/to/file.csv [--dry-run]
-- The script \copy's the CSV into seed_price_import (all text, Turkish number formats allowed) and calls
-- import_seed_prices(). Bad rows are written to seed_price_import_rejects with a Turkish reason and never
-- block the good rows. Re-importing the same file is idempotent.

-- ── Parsing helpers ──────────────────────────────────────────────
-- "1.289,90" | "1289,90" | "1289.90" | "1.289" | "410,50 ₺" → kuruş. NULL if unparseable.
create or replace function public.parse_try_to_kurus(p_text text) returns bigint
language plpgsql immutable as $$
declare
  s text := regexp_replace(coalesce(p_text, ''), '[\s₺TLtl\u00a0]', '', 'g');
begin
  if s = '' then
    return null;
  end if;
  if position(',' in s) > 0 then
    s := replace(replace(s, '.', ''), ',', '.');      -- Turkish: dot = thousands, comma = decimal
  elsif s !~ '^\d+\.\d{1,2}$' then
    s := replace(s, '.', '');                         -- "1.289" → thousands separator
  end if;
  if s !~ '^\d+(\.\d+)?$' then
    return null;
  end if;
  return round(s::numeric * 100)::bigint;
exception when others then
  return null;
end $$;

-- "2026-12-07" | "07.12.2026" | "7/12/2026" → date. NULL if empty/unparseable.
create or replace function public.parse_seed_date(p_text text) returns date
language plpgsql immutable as $$
declare
  s text := btrim(coalesce(p_text, ''));
begin
  if s = '' then
    return null;
  elsif s ~ '^\d{4}-\d{1,2}-\d{1,2}$' then
    return to_date(s, 'YYYY-MM-DD');
  elsif s ~ '^\d{1,2}[./]\d{1,2}[./]\d{4}$' then
    return to_date(replace(s, '/', '.'), 'DD.MM.YYYY');
  end if;
  return null;
exception when others then
  return null;
end $$;

-- ── Staging & rejects (service role only) ────────────────────────
create table public.seed_price_import (
  row_no            bigint generated always as identity,
  chain_id          text,
  canonical_id      text,
  label_tr          text,
  brand             text,
  pack_qty          text,
  price_try         text,
  source            text,
  regular_price_try text,
  valid_from        text,
  valid_to          text,
  city_id           text,
  catalog_title     text,
  official_url      text,
  observed_on       text
);

create table public.seed_price_import_rejects (
  id           bigint generated always as identity primary key,
  batch_label  text not null,
  row_no       bigint,
  row_data     jsonb not null,
  reason_tr    text not null,
  created_at   timestamptz not null default now()
);
create index seed_price_import_rejects_batch_idx on public.seed_price_import_rejects (batch_label);

alter table public.seed_price_import         enable row level security;
alter table public.seed_price_import_rejects enable row level security;
revoke all on public.seed_price_import, public.seed_price_import_rejects from anon, authenticated;

-- ── Import ───────────────────────────────────────────────────────
create or replace function public.import_seed_prices(p_batch_label text default null)
returns table (
  batch_label           text,
  staged_rows           int,
  upserted_products     int,
  upserted_catalogs     int,
  upserted_catalog_items int,
  inserted_observations int,
  skipped_duplicates    int,
  rejected_rows         int
)
language plpgsql security definer set search_path = public, pg_temp as $$
#variable_conflict use_column
declare
  v_batch    text := coalesce(nullif(btrim(p_batch_label), ''), 'seed-' || to_char(now() at time zone 'Europe/Istanbul', 'YYYYMMDD-HH24MI'));
  v_staged   int;
  v_products int;
  v_catalogs int;
  v_items    int;
  v_inserted int;
  v_valid    int;
  v_rejected int;
begin
  select count(*) into v_staged from seed_price_import;

  -- 1. Parse + validate.
  if to_regclass('pg_temp._seed') is not null then drop table pg_temp._seed; end if;
  create temporary table _seed on commit drop as
  select
    s.row_no,
    to_jsonb(s) - 'row_no'                                    as row_data,
    upper(btrim(s.chain_id))                                  as chain_id,
    btrim(s.canonical_id)                                     as canonical_id,
    btrim(s.label_tr)                                         as label_tr,
    nullif(btrim(s.brand), '')                                as brand,
    case when btrim(s.pack_qty) ~ '^\d+$' then btrim(s.pack_qty)::int end as pack_qty,
    parse_try_to_kurus(s.price_try)                           as price_kurus,
    upper(btrim(s.source))                                    as source,
    parse_try_to_kurus(s.regular_price_try)                   as regular_price_kurus,
    parse_seed_date(s.valid_from)                             as valid_from,
    parse_seed_date(s.valid_to)                               as valid_to,
    nullif(lower(btrim(s.city_id)), '')                       as city_id,
    nullif(btrim(s.catalog_title), '')                        as catalog_title,
    nullif(btrim(s.official_url), '')                         as official_url,
    coalesce(parse_seed_date(s.observed_on), tr_today())      as observed_on,
    null::text                                                as reason_tr
  from seed_price_import s
  -- Skip fully blank lines that spreadsheets like to append.
  where coalesce(btrim(s.chain_id), '') <> '' or coalesce(btrim(s.canonical_id), '') <> '';

  update _seed t set reason_tr = case
      when not exists (select 1 from chain c where c.id = t.chain_id)                 then 'Bilinmeyen market: ' || coalesce(t.chain_id, '—')
      when not exists (select 1 from canonical_product p where p.id = t.canonical_id) then 'Bilinmeyen ürün kodu: ' || coalesce(t.canonical_id, '—')
      when coalesce(t.label_tr, '') = ''                                              then 'Ürün etiketi boş'
      when t.pack_qty is null or t.pack_qty <= 0                                      then 'Paket miktarı geçersiz (tam sayı, temel birimde)'
      when t.price_kurus is null or t.price_kurus <= 0                                then 'Fiyat okunamadı: ' || coalesce(t.row_data ->> 'price_try', '—')
      when t.source not in ('BASELINE', 'CATALOG')                                    then 'Kaynak BASELINE veya CATALOG olmalı'
      when t.source = 'CATALOG' and (t.valid_from is null or t.valid_to is null)      then 'Aktüel satırında başlangıç/bitiş tarihi zorunlu'
      when t.source = 'CATALOG' and t.valid_to < t.valid_from                         then 'Bitiş tarihi başlangıçtan önce'
      when t.source = 'CATALOG' and t.catalog_title is null                           then 'Aktüel satırında katalog başlığı zorunlu'
      when t.regular_price_kurus is not null and t.regular_price_kurus < t.price_kurus then 'Normal fiyat, aktüel fiyattan düşük olamaz'
      when t.city_id is not null and not exists (select 1 from city c where c.id = t.city_id) then 'Bilinmeyen şehir: ' || t.city_id
      when t.observed_on > tr_today()                                                 then 'Gözlem tarihi gelecekte olamaz'
    end;

  -- Same product listed twice in one file → keep the first, reject the rest.
  update _seed t set reason_tr = 'Dosyada tekrar eden satır'
  where t.reason_tr is null
    and exists (select 1 from _seed o
                where o.reason_tr is null and o.row_no < t.row_no
                  and o.chain_id = t.chain_id and o.canonical_id = t.canonical_id and o.label_tr = t.label_tr
                  and o.source = t.source and o.city_id is not distinct from t.city_id
                  and o.observed_on = t.observed_on);

  insert into seed_price_import_rejects (batch_label, row_no, row_data, reason_tr)
  select v_batch, t.row_no, t.row_data, t.reason_tr from _seed t where t.reason_tr is not null;
  get diagnostics v_rejected = row_count;

  delete from _seed where reason_tr is not null;
  select count(*) into v_valid from _seed;

  -- 2. Store products.
  insert into store_product (chain_id, canonical_id, label_tr, brand, pack_qty, is_private_label, is_active)
  select distinct on (chain_id, canonical_id, label_tr)
         chain_id, canonical_id, label_tr, brand, pack_qty, brand is null, true
  from _seed
  order by chain_id, canonical_id, label_tr, row_no
  on conflict (chain_id, canonical_id, label_tr) do update
    set brand = excluded.brand, pack_qty = excluded.pack_qty, is_active = true;
  get diagnostics v_products = row_count;

  alter table _seed add column store_product_id bigint, add column catalog_id bigint, add column catalog_item_id bigint;
  update _seed t set store_product_id = sp.id
  from store_product sp
  where sp.chain_id = t.chain_id and sp.canonical_id = t.canonical_id and sp.label_tr = t.label_tr;

  -- 3. Catalogs ("Aktüel") + items.
  insert into catalog (chain_id, title_tr, valid_from, valid_to, official_url, published_at)
  select distinct on (chain_id, catalog_title, valid_from)
         chain_id, catalog_title, valid_from, valid_to, official_url, now()
  from _seed
  where source = 'CATALOG'
  order by chain_id, catalog_title, valid_from, row_no
  on conflict (chain_id, title_tr, valid_from) do update
    set valid_to = excluded.valid_to,
        official_url = coalesce(excluded.official_url, catalog.official_url);
  get diagnostics v_catalogs = row_count;

  update _seed t set catalog_id = c.id
  from catalog c
  where t.source = 'CATALOG' and c.chain_id = t.chain_id and c.title_tr = t.catalog_title and c.valid_from = t.valid_from;

  insert into catalog_item (catalog_id, store_product_id, canonical_id, promo_price_kurus, regular_price_kurus)
  select distinct on (catalog_id, store_product_id)
         catalog_id, store_product_id, canonical_id, price_kurus, regular_price_kurus
  from _seed
  where source = 'CATALOG'
  order by catalog_id, store_product_id, row_no
  on conflict (catalog_id, store_product_id) do update
    set promo_price_kurus = excluded.promo_price_kurus, regular_price_kurus = excluded.regular_price_kurus;
  get diagnostics v_items = row_count;

  update _seed t set catalog_item_id = ci.id
  from catalog_item ci
  where ci.catalog_id = t.catalog_id and ci.store_product_id = t.store_product_id;

  -- 4. Observations (idempotent: identical product/source/scope/day/price is skipped).
  insert into price_observation (store_product_id, chain_id, city_id, district_id, price_kurus, regular_price_kurus,
                                 source, is_promo, valid_from, valid_to, observed_at, catalog_item_id, status)
  select t.store_product_id, t.chain_id, t.city_id, null, t.price_kurus,
         case when t.source = 'CATALOG' then t.regular_price_kurus end,
         t.source::price_source, t.source = 'CATALOG',
         case when t.source = 'CATALOG' then t.valid_from end,
         case when t.source = 'CATALOG' then t.valid_to end,
         (t.observed_on + time '12:00') at time zone 'Europe/Istanbul',
         t.catalog_item_id, 'ACCEPTED'
  from _seed t
  where not exists (
    select 1 from price_observation o
    where o.store_product_id = t.store_product_id
      and o.source = t.source::price_source
      and o.city_id is not distinct from t.city_id
      and o.district_id is null
      and o.submitter_id is null
      and o.price_kurus = t.price_kurus
      and (o.observed_at at time zone 'Europe/Istanbul')::date = t.observed_on
  );
  get diagnostics v_inserted = row_count;

  -- 5. Clean up + refresh the resolver.
  delete from seed_price_import;
  perform refresh_resolved_prices();

  return query select v_batch, v_staged, v_products, v_catalogs, v_items, v_inserted, v_valid - v_inserted, v_rejected;
end $$;

revoke all on function public.import_seed_prices(text)  from public, anon, authenticated;
revoke all on function public.parse_try_to_kurus(text)  from public, anon, authenticated;
revoke all on function public.parse_seed_date(text)     from public, anon, authenticated;
grant execute on function public.import_seed_prices(text) to service_role;
