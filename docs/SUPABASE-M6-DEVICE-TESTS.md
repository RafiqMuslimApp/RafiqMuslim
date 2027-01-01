# Rafiq Muslim — M6 Android/Termux validation

This checklist is intentionally not marked complete. No APK has been built or installed in the current environment. Run these checks on the Android phone after importing the Git bundle.

## 1. Import the repository in Termux

```bash
termux-setup-storage
cd ~
git clone ~/storage/downloads/RafiqMuslim-Supabase.bundle RafiqMuslim-Supabase
cd ~/RafiqMuslim-Supabase
git status --short
git branch --show-current
```

Expected branch: `supabase-auth`. The working tree should be clean.

## 2. Configure the local Android SDK path

The SDK is not committed because its path is device-specific.

```bash
printf 'sdk.dir=%s/android-sdk\n' "$HOME" > local.properties
ls "$HOME/android-sdk/platforms/android-34"
ls "$HOME/android-sdk/build-tools/34.0.0"
```

If either directory is missing, stop and repair the SDK installation before building.

## 3. Build a DEBUG APK only

```bash
chmod +x gradlew
./gradlew --version
./gradlew assembleDebug
ls -lh app/build/outputs/apk/debug/app-debug.apk
cp app/build/outputs/apk/debug/app-debug.apk ~/storage/downloads/RafiqMuslim-Supabase-debug.apk
```

Install the debug APK manually from Downloads. Do not build/sign a release APK or publish anything during this test stage.

## 4. Verify the existing app still works without an account

- Open the app without registering.
- Check prayer times, Quran, adhkar, tasbeeh, favourites, widgets, and local backup/export.
- Confirm no login is forced and existing local data remains.
- Confirm no new network request is made for account/sync while signed out (apart from the app's existing services).

## 5. Auth tests with a disposable test account

Use a test email account, not the owner's primary account.

- Open Settings → Account.
- Create account with a password of at least 8 characters.
- Receive the six-digit email OTP and verify it.
- Close and reopen the app; check that the session restores.
- Sign out and sign back in.
- Request password recovery, verify the recovery OTP, and set a new password.
- Change email only if the project's Secure email change setting matches the configured flow.
- Test wrong password, wrong OTP, expired OTP, and offline behavior.
- Never paste passwords, OTPs, access tokens, or refresh tokens into chat or logs.

## 6. Sync tests with two devices

Use the same disposable account on both devices. Start with a backup of local test data.

- Device A: change a setting, mark a prayer/progress item, add a favourite, and add tasbeeh counts; wait for debounce or tap Sync now.
- Device B: sign in and verify the server data is merged into the local app.
- Device B: add more tasbeeh counts and another favourite; sync.
- Device A: sync again. Confirm the two devices' counter contributions are added once, not duplicated.
- Delete a favourite on Device B, sync, then sync Device A; confirm the tombstone removes it there too.
- Make changes offline, restore internet, and verify they sync.
- Force a stale-version conflict by making changes on both devices before either syncs; confirm merge and retry complete without losing either side.
- Confirm location, downloaded Adhan files, photos, chats, `hlog`, and live counters are not synced.

## 7. Backup and restore checks

- Export a manual app backup and inspect that `rm_auth*` and `rm_sync*` keys are absent.
- Confirm `rafiq_sync_state` may be present; it contains non-secret continuity metadata only (hashed account fingerprint, counter baselines, favourite tombstones), not tokens.
- Restore a backup to a second test installation and sync. Confirm previously synced tasbeeh totals are not added a second time.
- Verify Android cloud/device backup excludes `rafiq_auth.xml` and `rafiq_auth.xml.bak`.

## 8. Account deletion — disposable test account only

- Do not use the owner's real account for this test.
- Confirm the native warning explains cloud deletion and local retention.
- Enter the disposable account password and confirm deletion.
- Verify the test account disappears from Supabase Auth and its `sync_docs` rows cascade away.
- Verify local app data on the phone remains.

## 9. Device compatibility

- Confirm Android Keystore creates and uses the AES-GCM key on the real device.
- Confirm app relaunch restores the refresh token without exposing it to JavaScript.
- Confirm the `RafiqAuth` and `RafiqSync` channels work on the installed Android System WebView.
- If WebMessageListener is unsupported, the account UI should fail closed and must not fall back to localStorage for tokens.
- Repeat on the oldest supported Android/WebView device available.

## 10. Report back

Send only build errors, test outcomes, and screenshots with email addresses/tokens obscured. Do not send passwords, OTPs, or any secret key.
