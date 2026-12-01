-- Mutfak Sepeti — KVKK & Google Play user-data deletion RPC (G5)
--
-- Called when a user taps "Tüm verilerimi sil" in Ayarlar.
-- Deletes all personal rows belonging to auth.uid() (basket, receipts, reports, subscription mirror,
-- profile) and unlinks submitter_id from historical anonymized price_observation rows so community
-- shelf prices remain strictly non-personal per our KVKK Aydınlatma Metni.

create or replace function public.delete_my_user_data()
returns int
language plpgsql security definer set search_path = public, pg_temp as $$
declare
  v_uid     uuid := auth.uid();
  v_deleted int := 0;
  v_step    int := 0;
begin
  if v_uid is null then
    return 0;
  end if;

  -- Preserve anonymized community shelf prices by clearing submitter_id (KVKK anonymization).
  update public.price_observation set submitter_id = null where submitter_id = v_uid;

  delete from public.price_report        where reporter_id = v_uid; get diagnostics v_step = row_count; v_deleted := v_deleted + v_step;
  delete from public.receipt             where user_id = v_uid;     get diagnostics v_step = row_count; v_deleted := v_deleted + v_step;
  delete from public.basket_item         where user_id = v_uid;     get diagnostics v_step = row_count; v_deleted := v_deleted + v_step;
  delete from public.subscription_status where user_id = v_uid;     get diagnostics v_step = row_count; v_deleted := v_deleted + v_step;
  delete from public.profile             where user_id = v_uid;     get diagnostics v_step = row_count; v_deleted := v_deleted + v_step;

  return v_deleted;
end $$;

revoke all on function public.delete_my_user_data() from public;
grant execute on function public.delete_my_user_data() to anon, authenticated, service_role;
