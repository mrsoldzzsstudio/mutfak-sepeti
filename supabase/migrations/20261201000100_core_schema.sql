-- Mutfak Sepeti — core schema
-- Conventions: money = integer kuruş (bigint), quantities in base units (G / ML / PIECE),
-- timestamps = timestamptz (displayed in Europe/Istanbul). See .agents/specs/data-model.md.

create extension if not exists pgcrypto;

-- ── Enums ────────────────────────────────────────────────────────
create type public.pricing_scope      as enum ('CHAIN_WIDE', 'BRANCH');
create type public.base_unit          as enum ('G', 'ML', 'PIECE');
create type public.price_source       as enum ('RECEIPT', 'CATALOG', 'BASELINE', 'OFFICIAL');
create type public.observation_status as enum ('PENDING', 'ACCEPTED', 'REJECTED');
create type public.receipt_input_type as enum ('SCAN', 'IMAGE', 'EARSIV_PDF');
create type public.receipt_status     as enum ('DRAFT', 'SUBMITTED', 'PROCESSED', 'REJECTED');
create type public.report_reason      as enum ('WRONG_PRICE', 'WRONG_PRODUCT', 'OUT_OF_STOCK', 'OTHER');

-- ── Helpers ──────────────────────────────────────────────────────
create or replace function public.set_updated_at() returns trigger
language plpgsql as $$
begin
  new.updated_at := now();
  return new;
end $$;

-- "Today" in Türkiye — used for badges and promo validity.
create or replace function public.tr_today() returns date
language sql stable as $$ select (now() at time zone 'Europe/Istanbul')::date $$;

-- ── Reference data ───────────────────────────────────────────────
create table public.chain (
  id            text primary key,                       -- BIM, A101, SOK, MIGROS, TARIM_KREDI
  display_name  text not null,
  pricing_scope public.pricing_scope not null default 'CHAIN_WIDE',
  catalog_days  smallint[] not null default '{}',       -- ISO weekday (1 = Monday)
  sort_order    int not null default 0,
  created_at    timestamptz not null default now(),
  updated_at    timestamptz not null default now()
);

create table public.city (
  id       text primary key,                            -- istanbul, ankara, antalya
  name     text not null,
  is_pilot boolean not null default false
);

create table public.district (
  id      text primary key,                             -- istanbul-kadikoy
  city_id text not null references public.city (id),
  name    text not null
);
create index district_city_idx on public.district (city_id);

create table public.category (
  id         text primary key,
  name_tr    text not null,
  icon       text,
  sort_order int not null default 0
);

create table public.canonical_product (
  id                    text primary key,               -- slug, e.g. white_cheese_full_fat
  name_tr               text not null,
  category_id           text not null references public.category (id),
  base_unit             public.base_unit not null,
  default_qty           int not null check (default_qty > 0),
  pack_min              int check (pack_min > 0),
  pack_max              int check (pack_max >= pack_min),
  ocr_keywords          text[] not null default '{}',
  is_onboarding_default boolean not null default false,
  is_core35             boolean not null default false, -- Tier 1 "Çekirdek 35" (decision D7)
  popularity            int not null default 0,
  created_at            timestamptz not null default now(),
  updated_at            timestamptz not null default now()
);
create index canonical_product_category_idx on public.canonical_product (category_id);

create table public.store_product (
  id               bigint generated always as identity primary key,
  chain_id         text not null references public.chain (id),
  canonical_id     text not null references public.canonical_product (id),
  label_tr         text not null,                       -- "Ayçiçek yağı 5 L"
  brand            text,
  is_private_label boolean not null default false,
  pack_qty         int not null check (pack_qty > 0),   -- in canonical base unit
  gtin             text,
  receipt_aliases  text[] not null default '{}',
  is_active        boolean not null default true,
  created_at       timestamptz not null default now(),
  updated_at       timestamptz not null default now(),
  unique (chain_id, canonical_id, label_tr)
);
create index store_product_canonical_idx on public.store_product (canonical_id, chain_id);

-- Per-source trust & decay (ADR-0004). OFFICIAL stays disabled until written permission exists.
create table public.price_source_config (
  source         public.price_source primary key,
  trust_weight   numeric(4, 3) not null check (trust_weight between 0 and 1),
  half_life_days numeric(6, 2) not null check (half_life_days > 0),
  is_enabled     boolean not null default true,
  note           text
);
insert into public.price_source_config (source, trust_weight, half_life_days, is_enabled, note) values
  ('RECEIPT',  1.000, 14, true,  'Kullanıcı fişi / e-Arşiv'),
  ('CATALOG',  0.900,  7, true,  'Haftalık aktüel katalog (resmi, elle girilir)'),
  ('BASELINE', 0.700, 21, true,  'Kurucu tarafından girilen raf fiyatı (Çekirdek 35)'),
  ('OFFICIAL', 0.950,  3, false, 'Resmi fiyat beslemesi — yazılı izin gelene kadar kapalı');

-- ── Weekly catalogs ("Aktüel") ───────────────────────────────────
create table public.catalog (
  id           bigint generated always as identity primary key,
  chain_id     text not null references public.chain (id),
  title_tr     text not null,
  valid_from   date not null,
  valid_to     date not null,
  official_url text,
  published_at timestamptz,
  entered_by   uuid references auth.users (id) on delete set null,
  created_at   timestamptz not null default now(),
  updated_at   timestamptz not null default now(),
  check (valid_to >= valid_from),
  unique (chain_id, title_tr, valid_from)
);
create index catalog_validity_idx on public.catalog (valid_from, valid_to);

create table public.catalog_item (
  id                  bigint generated always as identity primary key,
  catalog_id          bigint not null references public.catalog (id) on delete cascade,
  store_product_id    bigint not null references public.store_product (id),
  canonical_id        text not null references public.canonical_product (id),
  promo_price_kurus   bigint not null check (promo_price_kurus > 0),
  regular_price_kurus bigint check (regular_price_kurus > 0),
  note_tr             text,
  unique (catalog_id, store_product_id)
);
create index catalog_item_canonical_idx on public.catalog_item (canonical_id);

-- ── User data (RLS: user_id = auth.uid(), see 0002) ──────────────
create table public.profile (
  user_id                  uuid primary key references auth.users (id) on delete cascade,
  district_id              text references public.district (id),
  household_size           smallint check (household_size between 1 and 20),
  notify_aktuel            boolean not null default true,
  notify_weekly_summary    boolean not null default true,
  fcm_token                text,
  kvkk_consent_at          timestamptz,
  receipt_share_consent_at timestamptz,
  created_at               timestamptz not null default now(),
  updated_at               timestamptz not null default now()
);

create table public.basket_item (
  user_id                 uuid not null default auth.uid() references auth.users (id) on delete cascade,
  canonical_id            text not null references public.canonical_product (id),
  qty                     int not null check (qty > 0),           -- base unit
  locked_store_product_id bigint references public.store_product (id) on delete set null, -- premium
  sort_order              int not null default 0,
  created_at              timestamptz not null default now(),
  updated_at              timestamptz not null default now(),
  primary key (user_id, canonical_id)
);

create table public.receipt (
  id             uuid primary key default gen_random_uuid(),
  user_id        uuid not null default auth.uid() references auth.users (id) on delete cascade,
  chain_id       text references public.chain (id),
  district_id    text references public.district (id),
  purchased_at   timestamptz,
  total_kurus    bigint check (total_kurus >= 0),
  parser_version text,
  input_type     public.receipt_input_type not null,
  status         public.receipt_status not null default 'DRAFT',
  created_at     timestamptz not null default now(),
  updated_at     timestamptz not null default now()
);
create index receipt_user_idx on public.receipt (user_id, purchased_at desc);

create table public.receipt_line (
  id                       bigint generated always as identity primary key,
  receipt_id               uuid not null references public.receipt (id) on delete cascade,
  normalized_text          text not null,
  qty                      numeric(10, 3) not null default 1 check (qty > 0),
  unit_price_kurus         bigint check (unit_price_kurus > 0),
  line_total_kurus         bigint check (line_total_kurus >= 0),
  matched_store_product_id bigint references public.store_product (id) on delete set null,
  match_score              numeric(4, 3),
  user_confirmed           boolean not null default false
);
create index receipt_line_receipt_idx on public.receipt_line (receipt_id);

-- ── Price observations (server-side only; never exposed raw to clients) ──
create table public.price_observation (
  id                  bigint generated always as identity primary key,
  store_product_id    bigint not null references public.store_product (id),
  chain_id            text not null references public.chain (id),
  city_id             text references public.city (id),      -- NULL = national / chain-wide
  district_id         text references public.district (id),  -- NULL = city-wide or national
  price_kurus         bigint not null check (price_kurus > 0),
  regular_price_kurus bigint check (regular_price_kurus > 0), -- pre-promo price for CATALOG rows
  source              public.price_source not null,
  is_promo            boolean not null default false,
  valid_from          date,
  valid_to            date,
  observed_at         timestamptz not null default now(),
  submitter_id        uuid references auth.users (id) on delete set null,
  receipt_line_id     bigint references public.receipt_line (id) on delete set null,
  catalog_item_id     bigint references public.catalog_item (id) on delete set null,
  status              public.observation_status not null default 'PENDING',
  reject_reason       text,
  created_at          timestamptz not null default now(),
  check (valid_to is null or valid_from is null or valid_to >= valid_from),
  check (not is_promo or (valid_from is not null and valid_to is not null))
);
create index price_observation_resolve_idx
  on public.price_observation (store_product_id, observed_at desc) where status = 'ACCEPTED';
create index price_observation_chain_idx on public.price_observation (chain_id, observed_at desc);

-- Keep city_id consistent with district_id.
create or replace function public.price_observation_fill_city() returns trigger
language plpgsql as $$
begin
  if new.district_id is not null then
    select d.city_id into new.city_id from public.district d where d.id = new.district_id;
  end if;
  return new;
end $$;
create trigger price_observation_fill_city
  before insert or update of district_id on public.price_observation
  for each row execute function public.price_observation_fill_city();

-- "Fiyat yanlış mı?" — user reports (Play UGC policy).
create table public.price_report (
  id             bigint generated always as identity primary key,
  observation_id bigint not null references public.price_observation (id) on delete cascade,
  reporter_id    uuid not null default auth.uid() references auth.users (id) on delete cascade,
  reason         public.report_reason not null,
  note           text check (char_length(note) <= 500),
  created_at     timestamptz not null default now(),
  unique (observation_id, reporter_id)
);

-- Subscription mirror — written only by the RevenueCat webhook (service role).
create table public.subscription_status (
  user_id     uuid primary key references auth.users (id) on delete cascade,
  entitlement text not null default 'premium',
  expires_at  timestamptz,
  updated_at  timestamptz not null default now()
);

-- ── updated_at triggers ──────────────────────────────────────────
create trigger touch_chain             before update on public.chain             for each row execute function public.set_updated_at();
create trigger touch_canonical_product before update on public.canonical_product for each row execute function public.set_updated_at();
create trigger touch_store_product     before update on public.store_product     for each row execute function public.set_updated_at();
create trigger touch_catalog           before update on public.catalog           for each row execute function public.set_updated_at();
create trigger touch_profile           before update on public.profile           for each row execute function public.set_updated_at();
create trigger touch_basket_item       before update on public.basket_item       for each row execute function public.set_updated_at();
create trigger touch_receipt           before update on public.receipt           for each row execute function public.set_updated_at();
create trigger touch_subscription      before update on public.subscription_status for each row execute function public.set_updated_at();
