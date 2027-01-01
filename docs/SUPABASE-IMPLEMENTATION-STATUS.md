# Rafiq Muslim — Supabase implementation status

## Repository provenance

The uploaded artifact was `RafiqMuslim-backup-20261116-225241.tar.gz`, a source backup snapshot, not the requested Git bundle. It did not contain Claude's Git history or commit `1d76019`. I initialized Git from the uploaded source snapshot (`8b7ae22`) and reconstructed the reported M1 architecture from the supplied M1/M1.1 reports. Therefore the M1 implementation here is a clean reimplementation based on the report, not a byte-for-byte import of Claude's commit. The original uploaded source is preserved on branch `baseline-original`.

This file tracks the staged Supabase Auth and sync work. Each milestone must remain a separate reviewable Git commit. No release APK is produced by this work unless the owner explicitly requests it.

## Source baseline

- Imported source: `RafiqMuslim-backup-20261116-225241.tar.gz`
- This archive did not contain `.git`, the Claude `supabase-auth` branch, or the previously reported Claude commit `1d76019`.
- A new Git baseline was created from the uploaded source as commit `8b7ae22` (`baseline: imported uploaded RafiqMuslim source backup`).
- The uploaded source itself is preserved separately and was not modified.

## Completed in this working copy

### M1 — secure native session foundation

- `AuthCrypto.java`: AES-256-GCM using a non-exportable Android Keystore AES key; random 96-bit IV; 128-bit authentication tag; entry name supplied as GCM AAD.
- `AuthStore.java`: stores only the Supabase refresh token in private `rafiq_auth` SharedPreferences, encrypted at rest. Writes use synchronous `commit()` so a rotated token is persisted before reuse. No token getter is exposed to JavaScript. If the Keystore alias exists but `getKey()` transiently returns null, or SharedPreferences temporarily fails to read, the read is treated as unavailable and does not delete the stored token. A wrong stored value type or authenticated-decryption failure is treated as corrupt data.
- `AuthChannel.java`: origin-restricted `RafiqAuth` WebMessageListener; accepts only the trusted app origin and main frame. At the M1 commit the only operation was `ping`; later M3 restricts the final WebView surface to `open` and `status`.
- `MainActivity.java`: installs the channel before the first page load.
- Android backup rules exclude `rafiq_auth.xml` and its `.bak` file from cloud backup and device transfer.
- `index.html`: excludes `rm_auth*` and `rm_sync*` from backup/export and filters automatic mirror restoration through `bkOk`.

Commit: `d032bbb` (`M1: add encrypted native auth session foundation`).

### M1.1 — channel hardening

- Message size is bounded before queue submission (4 KiB UTF-8).
- Auth processing uses a single-thread executor with a bounded queue of 16; queue overflow returns a fixed `busy` response.
- Only the `ping` operation with exactly `id` and `op` fields is accepted in this foundation stage.
- The executor is shut down when `MainActivity` is destroyed.
- No generic URL fetch, token read, token write, or token-return operation is exposed to JavaScript.

Commit: `405141b` (`M1.1: harden auth message channel and queue`). Follow-up commits `4568349` and `50643e6` preserve a potentially valid refresh token if the Keystore alias exists but `getKey()` returns null, or if SharedPreferences has a transient read failure. A corrupt value type or failed authenticated decryption is still removed.

Static checks completed after M1.1: all 3 XML files parsed; 14 inline JavaScript blocks passed `node --check` (the embedded JSON data block was intentionally excluded); `bkOk` behavior checks passed for auth/sync exclusions and ordinary app keys; new Java classes compiled against local API stubs. These checks do not replace a real Android Gradle build or device test.

## Confirmed project constraints

- Supabase project URL: `https://ckmbfenmlsdsrhttfvdq.supabase.co`
- Use only the public publishable/anon key. Never include `service_role`, secret API keys, or database passwords in the app.
- Authentication remains optional; offline/local app behavior must remain intact when signed out.
- No Firebase or Cloudflare changes are part of this integration.
- No APK build, signing, release, or publication without explicit owner approval.

### M2 — native Supabase Auth transport and session lifecycle

- Added `SupabaseAuth.java` with fixed HTTPS endpoints for signup, password login, signup OTP verification/resend, recovery OTP verification/resend, password update, email update/verification, session status, refresh, and local logout.
- Uses the project's public publishable key only; no service-role or secret key is present.
- All HTTP requests are native Java requests to a fixed Supabase origin; WebView input cannot provide a URL. Redirects are disabled and response/request sizes are bounded.
- Access tokens stay in Java memory. Refresh tokens stay encrypted in Android Keystore-backed `AuthStore`. Neither token is returned to JavaScript.
- Refresh-token rotation is persisted with synchronous `commit()` before the refreshed session is accepted. Auth calls run on the bounded single-thread channel queue.
- Input checks enforce email syntax, six-digit OTP, and an 8–128 character password range.

M2 commit: `295b4a3` (`M2: add native Supabase authentication client`).

M2 has only been syntax-checked against local Android/WebKit/JSON stubs, not built or tested against the live Supabase project.

### M3 — native account interface

- Added `auth.js` to show an optional account card in Settings and invoke only `open` / `status` through the WebView channel.
- Added `NativeAuthUi.java` for signup, login, signup OTP, recovery OTP, password update, email change/OTP, resend, and logout. Passwords and OTPs are entered in native Android dialogs, not in the WebView DOM.
- Restricted the WebView Auth bridge to `open` and `status` only. It cannot call login, change credentials, logout, read tokens, or make arbitrary HTTP requests directly. Native UI performs those operations internally.
- Added a native-to-page status refresh callback so the Settings card updates after account state changes.

M3 commit: `f9c268a` (`M3: add native optional account interface`). It passed Java stub compilation and JavaScript syntax checks; it has not yet been built or tested on an Android device.

## Completed milestones (continued)

### M4 — native sync transport and cross-device merge engine

- Added `SupabaseSync.java` for fixed native PostgREST calls: pull the signed-in user's `sync_docs` rows and call the `sync_push` RPC. It never accepts a URL from JavaScript and never returns access/refresh tokens.
- Added a separate `RafiqSync` WebMessageListener, restricted to the trusted origin and main frame, with a 280 KiB message cap, bounded queue, domain allowlist, payload-size validation, and only `pull` / `push` operations.
- Added `sync.js` for the five approved domains: `profile`, `settings`, `progress`, `dhikr`, `favorites`. It excludes location, downloaded adhan files, images, chat, `hlog`, live counters, and unknown fields.
- Merge rules: profile progress/day and completion counts use max plus date union; settings use last-change stamps; progress maps merge key-by-key with boolean OR and numeric max; favorites use add timestamps and tombstones; dhikr counters use per-device monotonic contributions, with aggregate baselines so a restored backup does not re-add already-synced totals. Dhikr target and selected category use change stamps, so a user can lower the target as well as raise it.
- Sync triggers: after login, debounced local changes, manual Sync Now, network return, and app resume (5-minute minimum). Stale versions are merged and retried up to three times.
- A local pre-sync snapshot is retained on failed sync and removed after success. `rm_sync*` remains excluded from manual backup/export. A non-secret `rafiq_sync_state` continuity record (hashed account fingerprint, counter baselines, favorite tombstones) is included in backup so restored data can calculate only post-backup increments.
- Switching to a different account prompts before merging; canceling stops sync. The current UI offers merge or cancel, not destructive replace/upload modes.
- Added `tools/test-sync-merge.js`, a mock-server test covering two-device counter additions, restored-backup deduplication, post-backup increments, favorites tombstones, prayer OR, progress max, and profile day max.

M4 commit: `8da2d77` (`M4: add native sync transport and conflict-aware merge engine`). M4.1 commit: `64cb88a` (`M4.1: merge dhikr preferences by change time`) adds last-change stamps for the dhikr target/selection and tests that a target can be reduced. Java stub compilation, JavaScript syntax checks, and the mock-server merge harness pass. No authenticated request has been made to the live Supabase project from this environment.

### M5 — account deletion and in-app privacy wording

- Added `delete_account` to the native-only Supabase auth client. It requires the current account password, reauthenticates with Supabase Auth, then calls only `POST /rest/v1/rpc/delete_my_account` with the new authenticated access token.
- Added a two-step native confirmation flow in `NativeAuthUi.java`. The warning states that the Supabase account and cloud sync rows are permanently deleted, while local data on the phone remains.
- The delete RPC uses the existing database function that deletes only `auth.uid()`; the existing FK cascade removes that user's `sync_docs` rows. No `service_role` key is used.
- Updated the in-app privacy text to explain optional accounts, the five synced domains, what is not synced, Supabase Auth processing, account deletion, and local-data retention. Added English labels for the native account dialogs.
- The separate public website privacy-policy page is not present in the uploaded app archive, so it has not been changed here.

M5 commit: `051f53d` (`M5: add safe account deletion and privacy disclosures`). M5.1 commit: `15926fe` (`M5.1: localize and rate-limit native account UI`). Code has passed Java stub compilation and JavaScript syntax checks. The destructive account-delete flow has not been called against the live project.

### Sync database migration (table, RLS, `sync_push`)

- Added `supabase/migrations/20261117000050_sync_docs.sql`: the `public.sync_docs` table (primary key `user_id, domain`, `on delete cascade` to `auth.users`, checks on domain/payload/size/version/schema/device), Row Level Security (authenticated users can only SELECT their own rows; no direct insert/update/delete), and the `public.sync_push(p_domain, p_payload, p_base_version, p_device, p_schema)` RPC returning `out_status` (`ok` / `conflict` / `missing`), `out_version`, `out_payload`, `out_updated_at`, exactly as `SupabaseSync.java` and `sync.js` expect.
- The function is `security definer` with `search_path = ''`, scoped to `auth.uid()`, locks the row on update, and execution is revoked from `PUBLIC`/`anon` and granted to `authenticated`.
- Tested on a throwaway local PostgreSQL 16 with stubbed `auth` schema and roles: re-run safety, create/conflict/update/stale/missing paths, cross-user isolation, blocked direct writes, input validation, unauthenticated and anon rejection, and cascade on user deletion. It has NOT been run on the live Supabase project; if `sync_docs` already exists there, compare its definition first (`create table if not exists` will not alter it).

## Not yet completed

- M6: actual Android build, Keystore/WebView/backup tests on the phone, live Auth and two-device sync tests, and final release preparation. A detailed phone checklist is in `SUPABASE-M6-DEVICE-TESTS.md`; it is not marked complete until the owner runs it in Termux and on real devices.

## Validation limitations

The current execution environment has no Android SDK or Android Gradle build environment. XML and web-script static checks can be run here, but Android compilation, actual Android Keystore behavior, WebView feature availability, backup/restore behavior, and on-device flows must be tested on the owner's Android device in Termux. No claim of successful Android build or device testing is made.


### Email/password-only account flow

- Removed Google OAuth/PKCE sign-in, its native callback handling, and the Google sign-in buttons from the welcome and Settings account interfaces.
- Kept email/password signup, email OTP verification, password login, recovery, password change, email change/verification, logout, and account sync.
- Account deletion remains password-only: the native client reauthenticates with the account password immediately before calling `public.delete_my_account()`.
- Updated `supabase/migrations/20261117000100_secure_account_deletion.sql` to accept email-provider accounts only, require a recent Supabase `auth_time`, and require the latest `amr` method to be `password` with a timestamp no older than five minutes. The function deletes only `auth.uid()`, revokes execution from `PUBLIC` and `anon`, and grants it to `authenticated`.
- Added `SUPABASE-EMAIL-AUTH-SECURITY.md` with the remaining backend validation checklist.

The migration has NOT been executed. No live Supabase settings or data were changed. The email/password account flows have only received static source checks in this workspace; live Auth, deletion, Android build, and device tests remain outstanding. Google integrations unrelated to account authentication (Firebase push notifications, Google Drive backup, Google TTS fallback, maps, and font hosting) were deliberately preserved.


### Continue with Google (native, ID token)

Added a Google button to the welcome, create-account and sign-in dialogs. `GoogleSignIn.java` (Credential Manager + nonce) hands the Google ID token to the native-only `google_signin` operation in `SupabaseAuth.java`; session storage, sync and sign-out are unchanged and email/password flows were not modified. The Web client ID is read from `res/values/google_signin.xml` (empty until configured). Not built or run against live Google/Supabase from this environment; see `GOOGLE-SIGNIN-SETUP.md` and `SUPABASE-EMAIL-AUTH-SECURITY.md`.
