-- Rafiq Muslim: require fresh password reauthentication before account deletion.
-- Review this migration before running it in the Supabase SQL Editor.
-- This function intentionally supports email/password accounts only.

create or replace function public.delete_my_account()
returns void
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_uid uuid := auth.uid();
    v_claims jsonb := auth.jwt();
    v_app_meta jsonb;
    v_providers jsonb;
    v_auth_time_text text;
    v_auth_time bigint;
    v_amr_first jsonb;
    v_amr_method text;
    v_amr_time_text text;
    v_amr_time bigint;
    v_now bigint := floor(extract(epoch from pg_catalog.clock_timestamp()))::bigint;
begin
    if v_uid is null then
        raise exception 'not_authenticated' using errcode = '42501';
    end if;

    -- Provider metadata is read from the trusted auth.users row, never from client input.
    select u.raw_app_meta_data
      into v_app_meta
      from auth.users as u
     where u.id = v_uid;

    if not found then
        raise exception 'not_authenticated' using errcode = '42501';
    end if;

    v_providers := coalesce(v_app_meta -> 'providers', '[]'::jsonb);
    if not (v_providers ? 'email') and (v_app_meta ->> 'provider') is distinct from 'email' then
        raise exception 'unsupported_account_provider' using errcode = '42501';
    end if;

    -- Require a recently issued Supabase session after password reauthentication.
    v_auth_time_text := v_claims ->> 'auth_time';
    if v_auth_time_text is null or v_auth_time_text !~ '^[0-9]{1,12}$' then
        raise exception 'reauthentication_required' using errcode = '42501';
    end if;
    v_auth_time := v_auth_time_text::bigint;
    if v_auth_time > v_now + 30 or v_now - v_auth_time > 300 then
        raise exception 'reauthentication_required' using errcode = '42501';
    end if;

    -- Supabase places the most recent authentication method first in amr.
    v_amr_first := coalesce(v_claims -> 'amr' -> 0, '{}'::jsonb);
    v_amr_method := v_amr_first ->> 'method';
    v_amr_time_text := v_amr_first ->> 'timestamp';
    if v_amr_time_text is null or v_amr_time_text !~ '^[0-9]{1,12}$' then
        raise exception 'reauthentication_required' using errcode = '42501';
    end if;
    v_amr_time := v_amr_time_text::bigint;
    if v_amr_time > v_now + 30 or v_now - v_amr_time > 300 then
        raise exception 'reauthentication_required' using errcode = '42501';
    end if;

    if v_amr_method is distinct from 'password' then
        raise exception 'password_reauthentication_required' using errcode = '42501';
    end if;

    -- Delete only the currently authenticated account. FK cascade handles its sync rows.
    delete from auth.users as u where u.id = v_uid;
    if not found then
        raise exception 'not_authenticated' using errcode = '42501';
    end if;
end;
$function$;

revoke all on function public.delete_my_account() from public;
revoke all on function public.delete_my_account() from anon;
grant execute on function public.delete_my_account() to authenticated;
