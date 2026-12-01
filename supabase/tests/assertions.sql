-- Assertions run after migrations + seed + sample import (see run_local.sh). Any failure raises and stops psql.

-- ── 1. Reference data ────────────────────────────────────────────
do $$
begin
  assert (select count(*) from chain) = 5,                                   'expected 5 chains';
  assert (select count(*) from city where is_pilot) = 3,                     'expected 3 pilot cities';
  assert (select count(*) from canonical_product) = 118,                     'expected 118 canonical products';
  assert (select count(*) from canonical_product where is_core35) = 35,      'expected 35 Çekirdek products';
  assert (select count(*) from canonical_product where is_onboarding_default) = 25, 'expected 25 onboarding defaults';
  assert (select count(*) from price_source_config where source = 'OFFICIAL' and not is_enabled) = 1,
         'OFFICIAL source must stay disabled (ADR-0004)';
end $$;

-- ── 2. Parsing helpers ───────────────────────────────────────────
do $$
begin
  assert parse_try_to_kurus('1.289,90') = 128990,  'tr thousands+decimal';
  assert parse_try_to_kurus('410,50 ₺') = 41050,   'tr decimal with symbol';
  assert parse_try_to_kurus('1289.90') = 128990,   'dot decimal';
  assert parse_try_to_kurus('1.289') = 128900,     'dot thousands';
  assert parse_try_to_kurus('89 TL') = 8900,       'TL suffix';
  assert parse_try_to_kurus('abc') is null,        'garbage → null';
  assert parse_try_to_kurus('') is null,           'empty → null';
  assert parse_seed_date('07.12.2026') = date '2026-12-07', 'tr date';
  assert parse_seed_date('2026-12-07') = date '2026-12-07', 'iso date';
end $$;

-- ── 3. Import results ────────────────────────────────────────────
do $$
declare
  v_obs int := (select count(*) from price_observation);
begin
  assert v_obs > 100, format('expected >100 observations, got %s', v_obs);
  assert (select count(*) from seed_price_import_rejects where batch_label like 'ci-sample%') = 0, 'sample CSV must import cleanly';
  assert (select count(*) from seed_price_import) = 0, 'staging must be empty after import';
  -- Second (committed) import of the same file must not duplicate anything.
  assert v_obs = (select count(*) from (select distinct store_product_id, source, city_id, observed_at, price_kurus
                                        from price_observation) d), 'duplicate observations after re-import';
  assert (select count(*) from catalog) >= 1, 'expected at least one Aktüel catalog';
end $$;

-- Rejects: bad rows are reported, good rows still land.
begin;
insert into seed_price_import (chain_id, canonical_id, label_tr, pack_qty, price_try, source, valid_from, valid_to, catalog_title) values
  ('BIM',     'sunflower_oil', 'Ayçiçek yağı 1 L', '1000', '99,90',  'BASELINE', null, null, null),   -- ok
  ('CARREFOUR','sunflower_oil','Ayçiçek yağı 1 L', '1000', '99,90',  'BASELINE', null, null, null),   -- unknown chain
  ('BIM',     'unicorn_milk',  'Süt 1 L',          '1000', '29,90',  'BASELINE', null, null, null),   -- unknown product
  ('BIM',     'eggs_30',       'Yumurta 30',       '30',   'bedava', 'BASELINE', null, null, null),   -- bad price
  ('A101',    'sunflower_oil', 'Ayçiçek yağı 1 L', '1000', '89,90',  'CATALOG',  null, null, 'X');    -- missing dates
do $$
declare r record;
begin
  select * into r from import_seed_prices('ci-rejects');
  assert r.rejected_rows = 4,         format('expected 4 rejects, got %s', r.rejected_rows);
  assert r.inserted_observations = 1, format('expected 1 insert, got %s', r.inserted_observations);
  assert exists (select 1 from seed_price_import_rejects where batch_label = 'ci-rejects' and reason_tr like 'Bilinmeyen market%'), 'reason text';
end $$;
rollback;

-- ── 4. Resolver ──────────────────────────────────────────────────
do $$
declare r record;
begin
  assert (select count(*) from get_resolved_prices('istanbul-kadikoy')) > 100, 'resolver returned too few rows';

  select * into r from get_resolved_prices('istanbul-kadikoy', array['sunflower_oil']) where chain_id = 'BIM';
  assert r.badge = 'AKTUEL' and r.is_promo,  format('BIM sunflower should be AKTUEL, got %s', r.badge);
  assert r.price_kurus = 41050,              format('BIM promo price, got %s', r.price_kurus);
  assert r.regular_price_kurus = 48250,      'BIM regular price';
  assert r.unit_price_kurus = 8210,          format('unit price per L, got %s', r.unit_price_kurus);

  select * into r from get_resolved_prices('istanbul-kadikoy', array['sunflower_oil']) where chain_id = 'A101';
  assert r.badge = 'VERIFIED_TODAY' and r.scope = 'NATIONAL', format('A101 badge/scope: %s/%s', r.badge, r.scope);
end $$;

-- Scope precedence: a city-level price beats national inside that city only.
begin;
insert into price_observation (store_product_id, chain_id, city_id, price_kurus, source, status)
select sp.id, 'A101', 'istanbul', 489000 / 10, 'BASELINE', 'ACCEPTED'
from store_product sp where sp.chain_id = 'A101' and sp.canonical_id = 'sunflower_oil' limit 1;
do $$ begin perform refresh_resolved_prices(); end $$;
do $$
begin
  assert (select scope from get_resolved_prices('istanbul-kadikoy', array['sunflower_oil']) where chain_id = 'A101') = 'CITY', 'İstanbul → CITY';
  assert (select scope from get_resolved_prices('ankara-cankaya',   array['sunflower_oil']) where chain_id = 'A101') = 'NATIONAL', 'Ankara → NATIONAL';
end $$;
rollback;
do $$ begin perform refresh_resolved_prices(); end $$;

-- ── 5. RLS & privileges ──────────────────────────────────────────
insert into auth.users (id, email) values
  ('00000000-0000-0000-0000-00000000000a', 'ayse@example.com'),
  ('00000000-0000-0000-0000-00000000000b', 'mehmet@example.com');

begin;
set local role authenticated;
set local request.jwt.claim.sub = '00000000-0000-0000-0000-00000000000a';
insert into basket_item (canonical_id, qty) values ('sunflower_oil', 5000);            -- own row via default auth.uid()
do $$
begin
  begin
    insert into basket_item (user_id, canonical_id, qty)
    values ('00000000-0000-0000-0000-00000000000b', 'eggs_30', 30);
    raise exception 'RLS FAILED: inserted into another user''s basket';
  exception when insufficient_privilege then
    null; -- expected: new row violates row-level security policy
  end;
  assert (select count(*) from basket_item) = 1, 'user sees only own basket';
  begin
    perform 1 from price_observation limit 1;
    assert (select count(*) from price_observation) = 0, 'authenticated must not read raw observations';
  exception when insufficient_privilege then null;
  end;
  begin
    perform 1 from resolved_price_mv limit 1;
    raise exception 'authenticated must not read resolved_price_mv directly';
  exception when insufficient_privilege then null;
  end;
  begin
    perform refresh_resolved_prices();
    raise exception 'authenticated must not refresh the resolver';
  exception when insufficient_privilege then null;
  end;
end $$;
rollback;

begin;
set local role anon;
do $$
begin
  assert (select count(*) from get_resolved_prices('ankara-cankaya')) > 0, 'anon can call get_resolved_prices';
  assert (select count(*) from canonical_product) = 118, 'anon can read reference data';
  begin
    perform 1 from basket_item limit 1;
    raise exception 'anon must not read basket_item';
  exception when insufficient_privilege then null;
  end;
  begin
    perform import_seed_prices('anon');
    raise exception 'anon must not run the seed import';
  exception when insufficient_privilege then null;
  end;
end $$;
rollback;

-- ── 6. Anonymized receipt contribution (0005) ────────────────────
begin;
set local role anon;
do $$
declare
  r record;
  v_today date := public.tr_today();
begin
  -- Item 1: Tier 2 long-tail (honey, no baseline yet) -> ACCEPTED
  -- Item 2: Sunflower oil at 2x baseline (>35% outlier) -> PENDING
  -- Item 3: Unknown canonical -> REJECTED
  select * into r from public.submit_anonymized_receipt_prices(
    'BIM',
    'istanbul-kadikoy',
    v_today,
    jsonb_build_array(
      jsonb_build_object('canonical_id', 'honey', 'label_tr', 'Çiçek Balı 850 g', 'pack_qty', 850, 'price_kurus', 24990),
      jsonb_build_object('canonical_id', 'sunflower_oil', 'label_tr', 'Ayçiçek yağı 5 L', 'pack_qty', 5000, 'price_kurus', 99990),
      jsonb_build_object('canonical_id', 'does_not_exist', 'label_tr', 'Bilinmeyen', 'pack_qty', 1000, 'price_kurus', 5000)
    )
  );
  assert r.accepted_count = 1, format('expected 1 accepted, got %s', r.accepted_count);
  assert r.pending_count  = 1, format('expected 1 pending, got %s', r.pending_count);
  assert r.rejected_count = 1, format('expected 1 rejected, got %s', r.rejected_count);

  assert exists (
    select 1 from public.get_resolved_prices('istanbul-kadikoy', array['honey'])
    where chain_id = 'BIM' and price_kurus = 24990 and badge = 'VERIFIED_TODAY'
  ), 'Tier 2 honey price should immediately resolve as VERIFIED_TODAY';
end $$;
rollback;

-- ── 7. User data deletion RPC (0006, KVKK & Play compliance) ─────
begin;
set local role authenticated;
set local request.jwt.claim.sub = '00000000-0000-0000-0000-00000000000a';
insert into basket_item (canonical_id, qty) values ('sunflower_oil', 5000);
do $$
declare v_count int;
begin
  v_count := public.delete_my_user_data();
  assert v_count >= 1, format('expected >=1 deleted row, got %s', v_count);
  assert (select count(*) from basket_item) = 0, 'caller basket must be wiped';
end $$;
rollback;

\echo 'All assertions passed.'
