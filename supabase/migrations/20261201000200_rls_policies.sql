-- Mutfak Sepeti — Row Level Security
-- Principles:
--   • Reference data: readable by everyone (anon + authenticated); writable only by service_role (bypasses RLS).
--   • User data: a user can only see/modify their own rows (auth.uid()).
--   • Raw price observations are NEVER exposed to clients (they contain submitter ids). Clients read the
--     aggregated resolver output via get_resolved_prices() (0003). Ingestion happens in Edge Functions
--     with the service role.

-- Enable RLS on every table in public.
alter table public.chain               enable row level security;
alter table public.city                enable row level security;
alter table public.district            enable row level security;
alter table public.category            enable row level security;
alter table public.canonical_product   enable row level security;
alter table public.store_product       enable row level security;
alter table public.price_source_config enable row level security;
alter table public.catalog             enable row level security;
alter table public.catalog_item        enable row level security;
alter table public.profile             enable row level security;
alter table public.basket_item         enable row level security;
alter table public.receipt             enable row level security;
alter table public.receipt_line        enable row level security;
alter table public.price_observation   enable row level security;
alter table public.price_report        enable row level security;
alter table public.subscription_status enable row level security;

-- ── Reference data: public read ────────────────────────────────
create policy "public read" on public.chain             for select to anon, authenticated using (true);
create policy "public read" on public.city              for select to anon, authenticated using (true);
create policy "public read" on public.district          for select to anon, authenticated using (true);
create policy "public read" on public.category          for select to anon, authenticated using (true);
create policy "public read" on public.canonical_product for select to anon, authenticated using (true);
create policy "public read" on public.store_product     for select to anon, authenticated using (is_active);
create policy "public read" on public.catalog           for select to anon, authenticated using (true);
create policy "public read" on public.catalog_item      for select to anon, authenticated using (true);
-- price_source_config and price_observation: no client policies → no client access.

-- ── Profile ────────────────────────────────────────────────────
create policy "own profile select" on public.profile for select to authenticated using (user_id = auth.uid());
create policy "own profile insert" on public.profile for insert to authenticated with check (user_id = auth.uid());
create policy "own profile update" on public.profile for update to authenticated
    using (user_id = auth.uid()) with check (user_id = auth.uid());
create policy "own profile delete" on public.profile for delete to authenticated using (user_id = auth.uid());

-- ── Basket ─────────────────────────────────────────────────────
create policy "own basket select" on public.basket_item for select to authenticated using (user_id = auth.uid());
create policy "own basket insert" on public.basket_item for insert to authenticated with check (user_id = auth.uid());
create policy "own basket update" on public.basket_item for update to authenticated
    using (user_id = auth.uid()) with check (user_id = auth.uid());
create policy "own basket delete" on public.basket_item for delete to authenticated using (user_id = auth.uid());

-- ── Receipts (drafts written by the app; promotion to price_observation is server-side) ──
create policy "own receipt select" on public.receipt for select to authenticated using (user_id = auth.uid());
create policy "own receipt insert" on public.receipt for insert to authenticated
    with check (user_id = auth.uid() and status in ('DRAFT', 'SUBMITTED'));
create policy "own receipt delete" on public.receipt for delete to authenticated using (user_id = auth.uid());

create policy "own receipt lines select" on public.receipt_line for select to authenticated
    using (exists (select 1 from public.receipt r where r.id = receipt_id and r.user_id = auth.uid()));
create policy "own receipt lines insert" on public.receipt_line for insert to authenticated
    with check (exists (select 1 from public.receipt r where r.id = receipt_id and r.user_id = auth.uid()
                        and r.status in ('DRAFT', 'SUBMITTED')));
create policy "own receipt lines update" on public.receipt_line for update to authenticated
    using (exists (select 1 from public.receipt r where r.id = receipt_id and r.user_id = auth.uid() and r.status = 'DRAFT'))
    with check (exists (select 1 from public.receipt r where r.id = receipt_id and r.user_id = auth.uid() and r.status = 'DRAFT'));
create policy "own receipt lines delete" on public.receipt_line for delete to authenticated
    using (exists (select 1 from public.receipt r where r.id = receipt_id and r.user_id = auth.uid() and r.status = 'DRAFT'));

-- ── "Fiyat yanlış mı?" reports (Play UGC policy) ──────────────
create policy "own report insert" on public.price_report for insert to authenticated with check (reporter_id = auth.uid());
create policy "own report select" on public.price_report for select to authenticated using (reporter_id = auth.uid());

-- ── Subscription mirror: read own, written only by RevenueCat webhook (service role) ──
create policy "own subscription select" on public.subscription_status for select to authenticated
    using (user_id = auth.uid());

-- Tighten default privileges: anon gets read on reference tables only.
revoke all on public.profile, public.basket_item, public.receipt, public.receipt_line,
              public.price_report, public.subscription_status, public.price_observation,
              public.price_source_config
    from anon;
