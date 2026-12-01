-- Mutfak Sepeti — price resolver (spec: .agents/specs/data-model.md §3)
--
-- resolved_price_mv holds one row per (canonical_id, chain_id, scope_key), where
--   scope_key = 'D:<district_id>' | 'C:<city_id>' | 'N' (national / chain-wide).
-- Clients never read the MV or raw observations directly. They call get_resolved_prices(), which picks the
-- most specific scope for the user's district and computes the time-dependent fields (badge, age) live.
--
-- Pipeline:
--   1. obs        ACCEPTED observations from enabled sources. Expired or future promos are dropped.
--                 score = trust_weight × 0.5^(age_days / half_life_days)
--   2. latest     one representative observation per store product & scope (active promo first, then newest)
--   3. agg        agreement within ±5 % of the representative price → confidence, confirmations, receipt share
--   4. pick       per canonical/chain/scope: active promo first, then lowest unit price, then confidence
--                 (candidates need agree_score ≥ 0.25 unless they are an active promo)

create materialized view public.resolved_price_mv as
with obs as (
  select
    o.id, o.store_product_id, o.chain_id, o.city_id, o.district_id, o.price_kurus, o.regular_price_kurus,
    o.source, o.is_promo, o.valid_to, o.observed_at,
    sp.canonical_id, sp.label_tr, sp.brand, sp.pack_qty,
    case when o.district_id is not null then 'D:' || o.district_id
         when o.city_id     is not null then 'C:' || o.city_id
         else 'N' end                                                     as scope_key,
    (o.is_promo and public.tr_today() between o.valid_from and o.valid_to) as promo_active,
    c.trust_weight * power(0.5::numeric,
        greatest(0, extract(epoch from (now() - o.observed_at)) / 86400.0)::numeric / c.half_life_days) as score
  from public.price_observation o
  join public.store_product sp       on sp.id = o.store_product_id and sp.is_active
  join public.price_source_config c  on c.source = o.source and c.is_enabled
  where o.status = 'ACCEPTED'
    and (not o.is_promo or public.tr_today() between o.valid_from and o.valid_to)
),
latest as (
  select distinct on (store_product_id, scope_key) *
  from obs
  order by store_product_id, scope_key, promo_active desc, observed_at desc, id desc
),
agg as (
  select
    l.store_product_id, l.scope_key,
    sum(o.score)          filter (where abs(o.price_kurus - l.price_kurus) <= l.price_kurus * 0.05)                         as agree_score,
    count(*)              filter (where abs(o.price_kurus - l.price_kurus) <= l.price_kurus * 0.05)                         as confirmations,
    sum(o.score)          filter (where abs(o.price_kurus - l.price_kurus) <= l.price_kurus * 0.05 and o.source = 'RECEIPT') as receipt_score,
    max(o.observed_at)    filter (where abs(o.price_kurus - l.price_kurus) <= l.price_kurus * 0.05)                         as last_observed_at
  from latest l
  join obs o on o.store_product_id = l.store_product_id and o.scope_key = l.scope_key
  group by l.store_product_id, l.scope_key
),
candidates as (
  select l.*, a.agree_score, a.confirmations, coalesce(a.receipt_score, 0) as receipt_score, a.last_observed_at
  from latest l
  join agg a using (store_product_id, scope_key)
  where l.promo_active or a.agree_score >= 0.25
)
select distinct on (c.canonical_id, c.chain_id, c.scope_key)
  c.canonical_id,
  c.chain_id,
  c.scope_key,
  c.city_id,
  c.district_id,
  c.store_product_id,
  c.label_tr,
  c.brand,
  c.pack_qty,
  cp.base_unit,
  c.price_kurus,
  case when c.promo_active then c.regular_price_kurus end              as regular_price_kurus,
  c.promo_active                                                        as is_promo,
  case when c.promo_active then c.valid_to end                          as promo_valid_to,
  round(least(1, c.agree_score), 3)::numeric(4, 3)                      as confidence,
  c.confirmations::int                                                  as confirmations,
  round(c.receipt_score / nullif(c.agree_score, 0), 3)::numeric(4, 3)   as receipt_share,
  c.last_observed_at,
  now()                                                                 as refreshed_at
from candidates c
join public.canonical_product cp on cp.id = c.canonical_id
order by c.canonical_id, c.chain_id, c.scope_key,
         c.promo_active desc,
         (c.price_kurus::numeric / c.pack_qty) asc,
         c.agree_score desc;

-- REFRESH ... CONCURRENTLY needs a unique index on plain columns.
create unique index resolved_price_mv_key on public.resolved_price_mv (canonical_id, chain_id, scope_key);
create index resolved_price_mv_scope_idx on public.resolved_price_mv (scope_key);

-- Not part of the client API: the RPC below is the only read path.
revoke all on public.resolved_price_mv from public, anon, authenticated;

-- ── Refresh ──────────────────────────────────────────────────────
create or replace function public.refresh_resolved_prices() returns void
language plpgsql security definer set search_path = public, pg_temp as $$
begin
  if exists (select 1 from pg_matviews where schemaname = 'public' and matviewname = 'resolved_price_mv' and ispopulated) then
    refresh materialized view concurrently public.resolved_price_mv;
  else
    refresh materialized view public.resolved_price_mv;
  end if;
end $$;
revoke all on function public.refresh_resolved_prices() from public, anon, authenticated;
grant execute on function public.refresh_resolved_prices() to service_role;

-- ── Client read path ─────────────────────────────────────────────
-- Picks, per canonical & chain, an active promo first, then the most specific scope
-- (district > city > national), then the cheapest. Badges follow decision D7 / FreshnessBadge.
create or replace function public.get_resolved_prices(p_district_id text, p_canonical_ids text[] default null)
returns table (
  canonical_id        text,
  chain_id            text,
  store_product_id    bigint,
  label_tr            text,
  brand               text,
  pack_qty            int,
  base_unit           public.base_unit,
  price_kurus         bigint,
  regular_price_kurus bigint,
  unit_price_kurus    bigint,   -- per kg / L / adet
  is_promo            boolean,
  promo_valid_to      date,
  confidence          numeric,
  confirmations       int,
  age_days            int,
  badge               text,     -- VERIFIED_TODAY | AKTUEL | COMMUNITY | BASELINE | ESTIMATED
  scope               text      -- DISTRICT | CITY | NATIONAL
)
language sql stable security definer set search_path = public, pg_temp as $$
  with ctx as (
    select p_district_id as district_id,
           (select d.city_id from public.district d where d.id = p_district_id) as city_id,
           public.tr_today() as today
  )
  select distinct on (m.canonical_id, m.chain_id)
    m.canonical_id,
    m.chain_id,
    m.store_product_id,
    m.label_tr,
    m.brand,
    m.pack_qty,
    m.base_unit,
    m.price_kurus,
    m.regular_price_kurus,
    case when m.base_unit = 'PIECE' then round(m.price_kurus::numeric / m.pack_qty)
         else round(m.price_kurus::numeric * 1000 / m.pack_qty) end::bigint,
    m.is_promo,
    m.promo_valid_to,
    m.confidence,
    m.confirmations,
    (ctx.today - (m.last_observed_at at time zone 'Europe/Istanbul')::date)::int,
    case
      when m.is_promo                                                            then 'AKTUEL'
      when (m.last_observed_at at time zone 'Europe/Istanbul')::date = ctx.today then 'VERIFIED_TODAY'
      when m.confidence < 0.4                                                    then 'ESTIMATED'
      when coalesce(m.receipt_share, 0) > 0.5                                    then 'COMMUNITY'
      else 'BASELINE'
    end,
    case when m.scope_key = 'N' then 'NATIONAL' when m.scope_key like 'C:%' then 'CITY' else 'DISTRICT' end
  from public.resolved_price_mv m
  cross join ctx
  where (p_canonical_ids is null or m.canonical_id = any (p_canonical_ids))
    and (m.scope_key = 'N'
         or m.scope_key = 'C:' || ctx.city_id
         or m.scope_key = 'D:' || ctx.district_id)
    -- A promo may have expired since the last refresh.
    and (not m.is_promo or m.promo_valid_to >= ctx.today)
  order by m.canonical_id, m.chain_id,
           m.is_promo desc,
           case when m.scope_key like 'D:%' then 0 when m.scope_key like 'C:%' then 1 else 2 end,
           m.price_kurus
$$;
revoke all on function public.get_resolved_prices(text, text[]) from public;
grant execute on function public.get_resolved_prices(text, text[]) to anon, authenticated, service_role;

-- ── Scheduling ───────────────────────────────────────────────────
-- Hourly refresh, plus 00:05 Istanbul (21:05 UTC) so expired promos and "Bugün doğrulandı" badges roll over.
-- Needs pg_cron enabled in the Supabase dashboard. If it is missing, the seed import and ingest functions
-- still refresh after each write.
do $$
begin
  if exists (select 1 from pg_extension where extname = 'pg_cron') then
    execute $q$select cron.schedule('refresh-resolved-prices-hourly', '7 * * * *', 'select public.refresh_resolved_prices()')$q$;
    execute $q$select cron.schedule('refresh-resolved-prices-midnight-tr', '5 21 * * *', 'select public.refresh_resolved_prices()')$q$;
  else
    raise notice 'pg_cron not installed; skipping resolved_price_mv schedule';
  end if;
end $$;
