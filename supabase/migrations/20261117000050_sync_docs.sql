-- Rafiq Muslim: optional cloud sync storage (table + RLS + sync_push RPC).
-- Review this migration before running it in the Supabase SQL Editor. It has NOT been executed against the live project.
--
-- Contract (must match app/src/main/java/app/rafiq/muslim/SupabaseSync.java and assets/www/sync.js):
--   * Pull:  GET /rest/v1/sync_docs?select=domain,payload,version,schema_ver,device_id,updated_at
--   * Push:  POST /rest/v1/rpc/sync_push  { p_domain, p_payload, p_base_version, p_device, p_schema }
--            returns one row: out_status ('ok' | 'conflict' | 'missing'), out_version, out_payload, out_updated_at
--   * p_base_version = 0 means "create"; > 0 means "update if the server is still at this version".
--
-- Safe to re-run: every statement is idempotent. If the sync_docs table already exists in the live project with a
-- different shape, compare it with this definition before running (create table if not exists will not alter it).

create table if not exists public.sync_docs (
    user_id     uuid        not null references auth.users (id) on delete cascade,
    domain      text        not null,
    payload     jsonb       not null default '{}'::jsonb,
    version     bigint      not null default 1,
    schema_ver  integer     not null default 1,
    device_id   text        not null,
    created_at  timestamptz not null default now(),
    updated_at  timestamptz not null default now(),
    constraint sync_docs_pkey primary key (user_id, domain),
    constraint sync_docs_domain_chk check (domain in ('profile', 'settings', 'progress', 'dhikr', 'favorites')),
    constraint sync_docs_payload_obj_chk check (jsonb_typeof(payload) = 'object'),
    constraint sync_docs_payload_size_chk check (octet_length(payload::text) <= 262144),
    constraint sync_docs_version_chk check (version >= 1),
    constraint sync_docs_schema_chk check (schema_ver between 1 and 1000),
    constraint sync_docs_device_chk check (char_length(device_id) between 1 and 64)
);

-- Row Level Security: a signed-in user can only READ their own rows. Clients can never insert/update/delete
-- directly; every write goes through sync_push below (security definer, scoped to auth.uid()).
alter table public.sync_docs enable row level security;
alter table public.sync_docs force row level security;

drop policy if exists sync_docs_select_own on public.sync_docs;
create policy sync_docs_select_own
    on public.sync_docs
    for select
    to authenticated
    using ((select auth.uid()) = user_id);

revoke all on table public.sync_docs from public;
revoke all on table public.sync_docs from anon;
revoke all on table public.sync_docs from authenticated;
grant select on table public.sync_docs to authenticated;

create or replace function public.sync_push(
    p_domain       text,
    p_payload      jsonb,
    p_base_version bigint,
    p_device       text,
    p_schema       integer
)
returns table (
    out_status     text,
    out_version    bigint,
    out_payload    jsonb,
    out_updated_at timestamptz
)
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_uid uuid := auth.uid();
    v_cur public.sync_docs%rowtype;
begin
    if v_uid is null then
        raise exception 'not_authenticated' using errcode = '28000';
    end if;

    if p_domain is null or p_domain not in ('profile', 'settings', 'progress', 'dhikr', 'favorites') then
        raise exception 'invalid_domain' using errcode = '22023';
    end if;
    if p_payload is null or jsonb_typeof(p_payload) <> 'object' then
        raise exception 'invalid_payload' using errcode = '22023';
    end if;
    if octet_length(p_payload::text) > 262144 then
        raise exception 'payload_too_large' using errcode = '22023';
    end if;
    if p_base_version is null or p_base_version < 0 then
        raise exception 'invalid_version' using errcode = '22023';
    end if;
    if p_device is null or char_length(p_device) not between 1 and 64 then
        raise exception 'invalid_device' using errcode = '22023';
    end if;
    if p_schema is null or p_schema not between 1 and 1000 then
        raise exception 'invalid_schema' using errcode = '22023';
    end if;

    if p_base_version = 0 then
        -- Create. If another device created it first, report a conflict with the current server copy.
        insert into public.sync_docs as d (user_id, domain, payload, version, schema_ver, device_id)
        values (v_uid, p_domain, p_payload, 1, p_schema, p_device)
        on conflict (user_id, domain) do nothing
        returning d.* into v_cur;

        if found then
            return query select 'ok'::text, v_cur.version, null::jsonb, v_cur.updated_at;
            return;
        end if;

        select d.* into v_cur from public.sync_docs d where d.user_id = v_uid and d.domain = p_domain;
        return query select 'conflict'::text, v_cur.version, v_cur.payload, v_cur.updated_at;
        return;
    end if;

    -- Update. Lock the row so two concurrent pushes cannot both win the same base version.
    select d.* into v_cur
      from public.sync_docs d
     where d.user_id = v_uid and d.domain = p_domain
       for update;

    if not found then
        return query select 'missing'::text, 0::bigint, null::jsonb, null::timestamptz;
        return;
    end if;

    if v_cur.version <> p_base_version then
        return query select 'conflict'::text, v_cur.version, v_cur.payload, v_cur.updated_at;
        return;
    end if;

    update public.sync_docs d
       set payload    = p_payload,
           version    = d.version + 1,
           schema_ver = p_schema,
           device_id  = p_device,
           updated_at = now()
     where d.user_id = v_uid and d.domain = p_domain
    returning d.* into v_cur;

    return query select 'ok'::text, v_cur.version, null::jsonb, v_cur.updated_at;
end;
$function$;

revoke all on function public.sync_push(text, jsonb, bigint, text, integer) from public;
revoke all on function public.sync_push(text, jsonb, bigint, text, integer) from anon;
grant execute on function public.sync_push(text, jsonb, bigint, text, integer) to authenticated;
