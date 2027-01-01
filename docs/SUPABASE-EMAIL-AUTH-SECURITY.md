# Rafiq Muslim — email/password account security

This source version supports optional Supabase accounts through email and password, plus a native "Continue with Google" option (see below). The old browser-based Google OAuth/PKCE callback flow remains removed.

## Account deletion

- The native UI asks for the account password before deletion.
- The native client reauthenticates through Supabase Auth using the password grant immediately before calling `public.delete_my_account()`.
- The SQL function reads provider metadata from the trusted `auth.users` row.
- The SQL function requires a recent Supabase `auth_time` and a recent `amr[0]` timestamp (no older than five minutes), with the latest authentication method equal to `password`.
- The function deletes only `auth.uid()`. The existing foreign-key cascade is expected to remove that user's `sync_docs` rows.
- Function execution is revoked from `PUBLIC` and `anon`, and granted to `authenticated`.
- The migration is a reviewed source candidate only. It has NOT been executed against the live Supabase project.

## Validation still required

1. Review the migration in `supabase/migrations/20261117000100_secure_account_deletion.sql`.
2. Test signup, email confirmation, password login, password recovery, password change, email change, logout, and account deletion with a disposable email/password account.
3. Verify the `auth_time` and `amr` claim shape in a fresh Supabase password-authenticated JWT before relying on the five-minute server-side check.
4. Confirm that the deployed `delete_my_account()` function matches the migration before enabling account deletion for users.

No live Supabase settings or data are changed by this source archive.

## Continue with Google (native ID-token flow)

- Android Credential Manager (`GetSignInWithGoogleOption`) returns a Google ID token. `SupabaseAuth` exchanges it through `POST /auth/v1/token?grant_type=id_token` (`provider=google`).
- A fresh random nonce is created per attempt: Google receives its SHA-256 hex hash, Supabase receives the raw value, so a stolen token cannot be replayed.
- No browser redirect, no deep link, no client secret in the app. The only identifier added is the public Web client ID in `res/values/google_signin.xml`.
- The token is handled only in native code and is not reachable from the WebView bridge (`RafiqAuth` still accepts only `status`, `open`, `name`). Session storage, refresh rotation, sync and sign-out are the same as for email/password.
- Deleting an account is still password-confirmed on the server, so an account that signs in only with Google cannot delete itself from the app yet; the app says so instead of failing silently.
- Required dashboard/Cloud settings are listed in `GOOGLE-SIGNIN-SETUP.md`. None were changed by this source archive.
