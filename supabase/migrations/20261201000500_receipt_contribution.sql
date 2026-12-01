-- Mutfak Sepeti — anonymized receipt price contribution (ADR-0005, data-model.md §3, decision D7)
--
-- Clients NEVER upload raw receipt photos, PDFs, or PII. After on-device OCR + PII stripping + explicit
-- user confirmation, the app sends only anonymized (canonical_id, label_tr, pack_qty, price_kurus) rows
-- for (chain_id, district_id, observed_on).
--
-- Outlier gate (data-model.md §3):
--   • If a current resolved price exists for (canonical_id, chain_id) and the new unit price deviates by
--     more than ±35%, the observation is stored as PENDING for review.
--   • Otherwise (including Tier 2 long-tail products with no existing price), it is ACCEPTED immediately
--     and refreshes resolved_price_mv so the user and their neighborhood see fresh prices right away.

create or replace function public.submit_anonymized_receipt_prices(
  p_chain_id    text,
  p_district_id text,
  p_observed_on date,
  p_items       jsonb
)
returns table (
  accepted_count int,
  pending_count  int,
  rejected_count int
)
language plpgsql security definer set search_path = public, pg_temp as $$
#variable_conflict use_column
declare
  v_today       date := public.tr_today();
  v_district_id text;
  v_city_id     text;
  v_item        jsonb;
  v_canonical   text;
  v_label       text;
  v_pack_qty    int;
  v_price_kurus bigint;
  v_prod        record;
  v_sp_id       bigint;
  v_ref_unit    numeric;
  v_new_unit    numeric;
  v_status      public.observation_status;
  v_accepted    int := 0;
  v_pending     int := 0;
  v_rejected    int := 0;
begin
  if not exists (select 1 from public.chain c where c.id = p_chain_id) then
    raise exception 'Unknown chain_id: %', p_chain_id;
  end if;
  if p_observed_on is null or p_observed_on > v_today or p_observed_on < (v_today - 30) then
    raise exception 'observed_on must be within the last 30 days (got %)', p_observed_on;
  end if;
  if p_items is null or jsonb_typeof(p_items) <> 'array' then
    return query select 0, 0, 0;
    return;
  end if;

  -- Non-pilot districts resolve to NULL (national/chain-wide) without failing.
  select d.id, d.city_id into v_district_id, v_city_id
  from public.district d
  where d.id = p_district_id;

  for v_item in select * from jsonb_array_elements(p_items) loop
    v_canonical   := btrim(coalesce(v_item ->> 'canonical_id', ''));
    v_label       := left(btrim(coalesce(v_item ->> 'label_tr', '')), 120);
    v_pack_qty    := nullif(btrim(coalesce(v_item ->> 'pack_qty', '')), '')::int;
    v_price_kurus := nullif(btrim(coalesce(v_item ->> 'price_kurus', '')), '')::bigint;

    select p.id, p.name_tr, p.pack_min, p.pack_max
      into v_prod
      from public.canonical_product p
     where p.id = v_canonical;

    if v_prod.id is null or v_pack_qty is null or v_pack_qty <= 0 or v_price_kurus is null or v_price_kurus <= 0 then
      v_rejected := v_rejected + 1;
      continue;
    end if;

    if v_label = '' then
      v_label := v_prod.name_tr;
    end if;

    insert into public.store_product (chain_id, canonical_id, label_tr, pack_qty, is_private_label, is_active)
    values (p_chain_id, v_canonical, v_label, v_pack_qty, false, true)
    on conflict (chain_id, canonical_id, label_tr) do update
      set pack_qty = excluded.pack_qty, is_active = true
    returning id into v_sp_id;

    -- Compare against current resolved unit price (price_kurus / pack_qty) for this chain & canonical.
    select (m.price_kurus::numeric / m.pack_qty)
      into v_ref_unit
      from public.resolved_price_mv m
     where m.canonical_id = v_canonical
       and m.chain_id = p_chain_id
       and (m.scope_key = 'N' or m.scope_key = 'C:' || v_city_id or m.scope_key = 'D:' || v_district_id)
     order by case when m.scope_key like 'D:%' then 0 when m.scope_key like 'C:%' then 1 else 2 end
     limit 1;

    v_new_unit := v_price_kurus::numeric / v_pack_qty;
    if v_ref_unit is not null and abs(v_new_unit - v_ref_unit) > (v_ref_unit * 0.35) then
      v_status := 'PENDING';
      v_pending := v_pending + 1;
    else
      v_status := 'ACCEPTED';
      v_accepted := v_accepted + 1;
    end if;

    insert into public.price_observation (
      store_product_id, chain_id, city_id, district_id,
      price_kurus, source, is_promo, observed_at, submitter_id, status
    ) values (
      v_sp_id, p_chain_id, v_city_id, v_district_id,
      v_price_kurus, 'RECEIPT', false,
      (p_observed_on + time '12:00') at time zone 'Europe/Istanbul',
      auth.uid(), v_status
    );
  end loop;

  if v_accepted > 0 then
    perform public.refresh_resolved_prices();
  end if;

  return query select v_accepted, v_pending, v_rejected;
end $$;

revoke all on function public.submit_anonymized_receipt_prices(text, text, date, jsonb) from public;
grant execute on function public.submit_anonymized_receipt_prices(text, text, date, jsonb) to anon, authenticated, service_role;
