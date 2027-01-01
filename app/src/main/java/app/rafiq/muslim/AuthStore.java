package app.rafiq.muslim;

import android.content.Context;
import android.content.SharedPreferences;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Stores the Supabase refresh token encrypted; it is never exposed to JavaScript. */
final class AuthStore {
    static final String PREFS_NAME = "rafiq_auth";
    private static final String REFRESH_TOKEN = "refresh_token";
    private static final int MAX_TOKEN_BYTES = 8 * 1024;
    private final SharedPreferences preferences;
    private final Context appCtx;

    enum ReadStatus { OK, MISSING, KEY_UNAVAILABLE }

    static final class TokenRead {
        final ReadStatus status;
        final String token;
        private TokenRead(ReadStatus status, String token) {
            this.status = status;
            this.token = token;
        }
    }

    AuthStore(Context context) {
        appCtx = context.getApplicationContext();
        preferences = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /** True when a saved sign-in exists. Home-screen widgets are locked without it. Does not decrypt anything. */
    static boolean signedIn(Context c) {
        try { return c.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).contains(REFRESH_TOKEN); }
        catch (RuntimeException e) { return true; } // unreadable: do not lock a signed-in user out
    }

    private void widgetsChanged() { try { WidgetUpdater.updateAll(appCtx); } catch (Throwable ignored) { } }

    synchronized boolean putRefreshToken(String token) {
        if (token == null || token.isEmpty()) return false;
        byte[] plain = token.getBytes(StandardCharsets.UTF_8);
        if (plain.length == 0 || plain.length > MAX_TOKEN_BYTES) {
            Arrays.fill(plain, (byte) 0);
            return false;
        }
        try {
            String encrypted = AuthCrypto.encrypt(REFRESH_TOKEN, plain);
            // commit() is intentional: a rotated refresh token must be durable before it is used again.
            boolean ok = preferences.edit().putString(REFRESH_TOKEN, encrypted).commit();
            if (ok) widgetsChanged();
            return ok;
        } catch (Exception e) {
            return false;
        } finally {
            Arrays.fill(plain, (byte) 0);
        }
    }

    synchronized TokenRead readRefreshToken() {
        final boolean contains;
        try { contains = preferences.contains(REFRESH_TOKEN); }
        catch (RuntimeException e) { return new TokenRead(ReadStatus.KEY_UNAVAILABLE, null); }
        if (!contains) return new TokenRead(ReadStatus.MISSING, null);
        final String encrypted;
        try {
            encrypted = preferences.getString(REFRESH_TOKEN, null);
        } catch (ClassCastException e) {
            removeStoredToken();
            return new TokenRead(ReadStatus.MISSING, null);
        } catch (RuntimeException e) {
            return new TokenRead(ReadStatus.KEY_UNAVAILABLE, null);
        }
        if (encrypted == null || encrypted.length() > 16 * 1024) {
            removeStoredToken();
            return new TokenRead(ReadStatus.MISSING, null);
        }
        AuthCrypto.DecryptResult result = AuthCrypto.decrypt(REFRESH_TOKEN, encrypted);
        if (result.status == AuthCrypto.DecryptStatus.KEY_UNAVAILABLE) {
            // A transient Keystore failure must not destroy a potentially valid session.
            return new TokenRead(ReadStatus.KEY_UNAVAILABLE, null);
        }
        if (result.status == AuthCrypto.DecryptStatus.KEY_MISSING || result.status == AuthCrypto.DecryptStatus.INVALID
                || result.plaintext == null) {
            removeStoredToken();
            return new TokenRead(ReadStatus.MISSING, null);
        }
        try {
            String token = new String(result.plaintext, StandardCharsets.UTF_8);
            if (token.isEmpty() || result.plaintext.length > MAX_TOKEN_BYTES) {
                removeStoredToken();
                return new TokenRead(ReadStatus.MISSING, null);
            }
            return new TokenRead(ReadStatus.OK, token);
        } finally {
            java.util.Arrays.fill(result.plaintext, (byte) 0);
        }
    }

    synchronized boolean hasStoredRefreshToken() {
        return preferences.contains(REFRESH_TOKEN);
    }

    synchronized boolean clear() {
        boolean ok = preferences.edit().remove(REFRESH_TOKEN).commit();
        widgetsChanged();
        return ok;
    }

    private void removeStoredToken() {
        try { preferences.edit().remove(REFRESH_TOKEN).commit(); widgetsChanged(); } catch (RuntimeException ignored) { }
    }
}
