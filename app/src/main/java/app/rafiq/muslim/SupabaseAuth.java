package app.rafiq.muslim;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Native-only Supabase Auth client. Refresh tokens and access tokens never cross the WebView bridge. */
final class SupabaseAuth {
    static final String BASE_URL = "https://ckmbfenmlsdsrhttfvdq.supabase.co";
    // Public client key only. Never replace this with a secret or service_role key.
    static final String PUBLISHABLE_KEY = "sb_publishable_MNjXvsL_JWog5Ddb3mogJA_DTzKlibr";
    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 30_000;
    private static final int MAX_RESPONSE_BYTES = 128 * 1024;
    private static final int MIN_PASSWORD_CHARS = 8;
    private static final int MAX_PASSWORD_CHARS = 128;

    private final AuthStore store;
    private String accessToken;
    private long accessExpiresAt;
    private JSONObject currentUser;

    /** Set when the stored session was rejected by the server (expired / revoked), so the UI can say so once instead of silently signing out. */
    private volatile boolean sessionExpired;

    SupabaseAuth(AuthStore store) { this.store = store; }

    synchronized JSONObject execute(JSONObject request) {
        String id = request.optString("id", "");
        String op = request.optString("op", "");
        JSONObject out = response(id);
        try {
            switch (op) {
                case "status": return status(out);
                case "signup": return signUp(out, request);
                case "verify_signup": return verifyOtp(out, request, "signup");
                case "resend_signup": return resend(out, request, "signup");
                case "login": return login(out, request);
                case "google_signin": return googleSignIn(out, request);
                case "logout": return logout(out);
                case "recover": return recover(out, request);
                case "verify_recovery": return verifyOtp(out, request, "recovery");
                case "change_password": return changePassword(out, request);
                case "change_email": return changeEmail(out, request);
                case "verify_email_change": return verifyOtp(out, request, "email_change");
                case "delete_account": return deleteAccount(out, request);
                case "resend_email_change": return resend(out, request, "email_change");
                default: return fail(out, "unsupported_operation");
            }
        } catch (Exception e) {
            return fail(out, "internal_error");
        }
    }

    private JSONObject status(JSONObject out) {
        SessionState state = ensureSession();
        if (state == SessionState.SIGNED_IN) {
            put(out, "ok", true); put(out, "signedIn", true); put(out, "user", safeUser(currentUser));
            return out;
        }
        if (state == SessionState.SIGNED_OUT) {
            put(out, "ok", true); put(out, "signedIn", false);
            if (sessionExpired) { put(out, "expired", true); sessionExpired = false; }
            return out;
        }
        return fail(out, state == SessionState.KEY_UNAVAILABLE ? "keystore_unavailable" : "network_error");
    }

    private JSONObject signUp(JSONObject out, JSONObject request) {
        String email = email(request, "email");
        String password = password(request, "password");
        if (email == null || password == null) return fail(out, "invalid_input");
        if (!NativeAuthUi.isStrongPassword(password)) return fail(out, "weak_password");
        String name = name(request, "name");
        if (name == null) return fail(out, "invalid_name");
        JSONObject signupBody = json("email", email, "password", password);
        put(signupBody, "data", json("name", name));
        HttpResult result = call("POST", "/auth/v1/signup", signupBody, null);
        if (!result.ok) return httpFailure(out, result);
        JSONObject body = result.body;
        if (hasSessionFields(body)) {
            if (!installSession(body)) return fail(out, "secure_storage_failed");
            put(out, "signedIn", true); put(out, "user", safeUser(currentUser)); put(out, "requiresOtp", false);
        } else {
            put(out, "requiresOtp", true);
            put(out, "email", email);
        }
        put(out, "ok", true);
        return out;
    }

    private JSONObject login(JSONObject out, JSONObject request) {
        String email = email(request, "email");
        String password = password(request, "password");
        if (email == null || password == null) return fail(out, "invalid_input");
        HttpResult result = call("POST", "/auth/v1/token?grant_type=password",
                json("email", email, "password", password), null);
        if (!result.ok) return httpFailure(out, result);
        if (!installSession(result.body)) return fail(out, "secure_storage_failed");
        put(out, "ok", true); put(out, "signedIn", true); put(out, "user", safeUser(currentUser));
        return out;
    }

    /**
     * Exchanges a Google ID token (from Credential Manager, native only) for a Supabase session.
     * Supabase checks the token's signature, audience (the web client ID set in the dashboard) and the nonce.
     * The raw nonce is sent here; Google received its SHA-256 hash. Same session handling as the password login.
     */
    private JSONObject googleSignIn(JSONObject out, JSONObject request) {
        String idToken = idToken(request, "id_token");
        String nonce = nonce(request, "nonce");
        if (idToken == null || nonce == null) return fail(out, "google_failed");
        HttpResult result = call("POST", "/auth/v1/token?grant_type=id_token",
                json("provider", "google", "id_token", idToken, "nonce", nonce), null);
        if (!result.ok) {
            JSONObject failed = httpFailure(out, result);
            if ("request_failed".equals(failed.optString("error"))) put(failed, "error", "google_failed");
            return failed;
        }
        boolean isNew = isFreshAccount(result.body.optJSONObject("user"));
        if (!installSession(result.body)) return fail(out, "secure_storage_failed");
        put(out, "ok", true); put(out, "signedIn", true); put(out, "user", safeUser(currentUser)); put(out, "isNewUser", isNew);
        return out;
    }

    /** A brand-new Supabase user has created_at and last_sign_in_at a moment apart (used only to offer the app lock once). */
    private static boolean isFreshAccount(JSONObject user) {
        if (user == null) return false;
        try {
            long created = java.time.Instant.parse(user.optString("created_at", "")).toEpochMilli();
            long last = java.time.Instant.parse(user.optString("last_sign_in_at", "")).toEpochMilli();
            return Math.abs(last - created) < 15000L;
        } catch (Exception e) { return false; }
    }

    private JSONObject verifyOtp(JSONObject out, JSONObject request, String type) {
        String email = email(request, "email");
        String token = otp(request, "token");
        if (email == null || token == null) return fail(out, "invalid_input");
        HttpResult result = call("POST", "/auth/v1/verify",
                json("type", type, "email", email, "token", token), null);
        if (!result.ok) return httpFailure(out, result);
        if (!installSession(result.body)) return fail(out, "secure_storage_failed");
        put(out, "ok", true); put(out, "signedIn", true); put(out, "user", safeUser(currentUser));
        return out;
    }

    private JSONObject resend(JSONObject out, JSONObject request, String type) {
        String email = email(request, "email");
        if (email == null) return fail(out, "invalid_input");
        HttpResult result = call("POST", "/auth/v1/resend", json("type", type, "email", email), null);
        if (!result.ok) return httpFailure(out, result);
        put(out, "ok", true); put(out, "sent", true); return out;
    }

    private JSONObject recover(JSONObject out, JSONObject request) {
        String email = email(request, "email");
        if (email == null) return fail(out, "invalid_input");
        HttpResult result = call("POST", "/auth/v1/recover", json("email", email), null);
        if (!result.ok) return httpFailure(out, result);
        put(out, "ok", true); put(out, "sent", true); put(out, "email", email); return out;
    }

    private JSONObject changePassword(JSONObject out, JSONObject request) {
        String password = password(request, "password");
        if (password == null) return fail(out, "invalid_input");
        if (!NativeAuthUi.isStrongPassword(password)) return fail(out, "weak_password");
        SessionState state = ensureSession();
        if (state != SessionState.SIGNED_IN) return fail(out, state == SessionState.SIGNED_OUT ? "signed_out" : "session_unavailable");
        HttpResult result = call("PUT", "/auth/v1/user", json("password", password), accessToken);
        if (!result.ok) return httpFailure(out, result);
        if (result.body.optJSONObject("user") != null) currentUser = result.body.optJSONObject("user");
        put(out, "ok", true); put(out, "updated", true); return out;
    }

    private JSONObject changeEmail(JSONObject out, JSONObject request) {
        String email = email(request, "email");
        if (email == null) return fail(out, "invalid_input");
        SessionState state = ensureSession();
        if (state != SessionState.SIGNED_IN) return fail(out, state == SessionState.SIGNED_OUT ? "signed_out" : "session_unavailable");
        HttpResult result = call("PUT", "/auth/v1/user", json("email", email), accessToken);
        if (!result.ok) return httpFailure(out, result);
        put(out, "ok", true); put(out, "verificationRequired", true); put(out, "email", email); return out;
    }

    private JSONObject deleteAccount(JSONObject out, JSONObject request) {
        String password = password(request, "password");
        if (password == null) return fail(out, "reauthentication_required");
        SessionState state = ensureSession();
        if (state != SessionState.SIGNED_IN) return fail(out, state == SessionState.SIGNED_OUT ? "signed_out" : "session_unavailable");

        HttpResult userResult = call("GET", "/auth/v1/user", null, accessToken);
        if (!userResult.ok) return httpFailure(out, userResult);
        currentUser = userResult.body;
        String email = currentUser.optString("email", "");
        if (email.isEmpty()) return fail(out, "user_email_unavailable");

        // Password grant creates a fresh Supabase auth event. The server-side RPC
        // independently checks auth_time before deleting the authenticated user.
        HttpResult reauth = call("POST", "/auth/v1/token?grant_type=password",
                json("email", email, "password", password), null);
        if (!reauth.ok) return httpFailure(out, reauth);
        if (!installSession(reauth.body)) return fail(out, "secure_storage_failed");

        HttpResult deletion = call("POST", "/rest/v1/rpc/delete_my_account", new JSONObject(), accessToken);
        if (!deletion.ok) return httpFailure(out, deletion);
        store.clear();
        clearMemory();
        put(out, "ok", true); put(out, "deleted", true); put(out, "localDataPreserved", true);
        return out;
    }

    private JSONObject logout(JSONObject out) {
        SessionState state = ensureSession();
        boolean remote = false;
        if (state == SessionState.SIGNED_IN && accessToken != null) {
            HttpResult result = call("POST", "/auth/v1/logout?scope=local", new JSONObject(), accessToken);
            remote = result.ok;
        }
        store.clear();
        clearMemory();
        put(out, "ok", true); put(out, "signedOut", true); put(out, "remoteRevoked", remote);
        return out;
    }

    synchronized String accessTokenForNative() {
        return ensureSession() == SessionState.SIGNED_IN ? accessToken : null;
    }

    private SessionState ensureSession() {
        if (accessToken != null && accessExpiresAt > System.currentTimeMillis() + 60000L) return SessionState.SIGNED_IN;
        AuthStore.TokenRead stored = store.readRefreshToken();
        if (stored.status == AuthStore.ReadStatus.MISSING) { clearMemory(); return SessionState.SIGNED_OUT; }
        if (stored.status == AuthStore.ReadStatus.KEY_UNAVAILABLE) return SessionState.KEY_UNAVAILABLE;
        HttpResult result = call("POST", "/auth/v1/token?grant_type=refresh_token",
                json("refresh_token", stored.token), null);
        if (!result.ok) {
            if (result.httpCode == 400 || result.httpCode == 401) {
                store.clear(); clearMemory(); sessionExpired = true; return SessionState.SIGNED_OUT;
            }
            return SessionState.NETWORK_ERROR;
        }
        return installSession(result.body) ? SessionState.SIGNED_IN : SessionState.NETWORK_ERROR;
    }

    private boolean installSession(JSONObject body) {
        String access = body.optString("access_token", "");
        String refresh = body.optString("refresh_token", "");
        if (access.isEmpty() || refresh.isEmpty()) return false;
        // Persist the rotated refresh token before the new session is made available to callers.
        if (!store.putRefreshToken(refresh)) return false;
        sessionExpired = false;
        accessToken = access;
        long expiresIn = Math.max(60L, body.optLong("expires_in", 3600L));
        accessExpiresAt = System.currentTimeMillis() + Math.min(expiresIn, 86400L) * 1000L;
        JSONObject user = body.optJSONObject("user");
        if (user != null) currentUser = user;
        return true;
    }

    private HttpResult call(String method, String path, JSONObject body, String bearer) {
        HttpURLConnection connection = null;
        try {
            // All paths are fixed constants in this class; no URL is accepted from WebView input.
            URL url = java.net.URI.create(BASE_URL + path).toURL();
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setRequestProperty("apikey", PUBLISHABLE_KEY);
            connection.setRequestProperty("Authorization", "Bearer " + (bearer == null || bearer.isEmpty() ? PUBLISHABLE_KEY : bearer));
            connection.setRequestProperty("Accept", "application/json");
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                if (bytes.length > 8192) return HttpResult.localFailure("invalid_input");
                try (OutputStream out = connection.getOutputStream()) { out.write(bytes); out.flush(); }
            }
            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
            String response = stream == null ? "{}" : readLimited(stream);
            JSONObject parsed;
            try { parsed = new JSONObject(response); } catch (Exception e) { parsed = new JSONObject(); }
            return new HttpResult(code >= 200 && code < 300, code, parsed, null);
        } catch (Exception e) {
            return HttpResult.localFailure("network_error");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String readLimited(InputStream in) throws Exception {
        try (InputStream input = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096]; int n, total = 0;
            while ((n = input.read(buffer)) != -1) {
                total += n;
                if (total > MAX_RESPONSE_BYTES) throw new IllegalStateException("response_too_large");
                out.write(buffer, 0, n);
            }
            return out.toString("UTF-8");
        }
    }

    private JSONObject httpFailure(JSONObject out, HttpResult result) {
        String code = result.localError != null ? result.localError : errorCode(result.body);
        if (code == null || code.isEmpty()) code = result.httpCode == 429 ? "rate_limited" : "request_failed";
        return fail(out, mapError(code, result.httpCode));
    }

    private static String errorCode(JSONObject body) {
        if (body == null) return "";
        String[] keys = {"error_code", "msg", "message", "error", "code"};
        for (String key : keys) {
            Object value = body.opt(key);
            if (value instanceof String && !((String) value).isEmpty()) return ((String) value).toLowerCase(java.util.Locale.ROOT);
        }
        return "";
    }

    private static String mapError(String code, int httpCode) {
        if (code.contains("email_not_confirmed")) return "email_not_confirmed";
        if (code.contains("invalid_credentials") || code.contains("invalid_grant")) return "invalid_credentials";
        if (code.contains("user_already_exists") || code.contains("already_registered")) return "already_registered";
        if (code.contains("weak_password") || code.contains("password should")) return "weak_password";
        if (code.contains("otp_expired") || code.contains("token has expired")) return "otp_expired";
        if (code.contains("otp") && (code.contains("invalid") || code.contains("not found"))) return "invalid_otp";
        if (code.contains("provider is not enabled") || code.contains("unsupported provider") || code.contains("provider_disabled")) return "google_not_enabled";
        if (code.contains("nonce") || code.contains("bad_id_token") || code.contains("bad id token") || code.contains("id token")) return "google_failed";
        if (code.contains("rate") || httpCode == 429) return "rate_limited";
        if (code.contains("reauthentication")) return "reauthentication_required";
        if (code.contains("not authenticated") || code.contains("session_not_found")) return "signed_out";
        if (httpCode >= 500) return "server_error";
        return "request_failed";
    }

    private static boolean hasSessionFields(JSONObject body) {
        return body != null && !body.optString("access_token", "").isEmpty()
                && !body.optString("refresh_token", "").isEmpty();
    }

    private static JSONObject safeUser(JSONObject user) {
        JSONObject safe = new JSONObject();
        if (user == null) return safe;
        put(safe, "id", user.optString("id", ""));
        put(safe, "email", user.optString("email", ""));
        put(safe, "emailConfirmedAt", user.optString("email_confirmed_at", ""));
        JSONObject meta = user.optJSONObject("user_metadata");
        String name = meta == null ? "" : meta.optString("name", "");
        if (name.isEmpty() && meta != null) name = meta.optString("full_name", ""); // Google accounts carry full_name too
        put(safe, "name", name);
        // Sign-in methods linked to this account (e.g. ["email","google"]); the app uses it to adapt the account window.
        JSONArray providers = new JSONArray();
        JSONObject app = user.optJSONObject("app_metadata");
        if (app != null) {
            JSONArray list = app.optJSONArray("providers");
            if (list != null) { for (int i = 0; i < list.length() && i < 8; i++) { String p = list.optString(i, ""); if (p.matches("[a-z_]{1,32}")) providers.put(p); } }
            else { String p = app.optString("provider", ""); if (p.matches("[a-z_]{1,32}")) providers.put(p); }
        }
        put(safe, "providers", providers);
        return safe;
    }

    private static String email(JSONObject request, String key) {
        Object value = request.opt(key);
        if (!(value instanceof String)) return null;
        String email = ((String) value).trim();
        if (email.length() < 5 || email.length() > 254 || !email.matches("(?i)^[A-Z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?(?:\\.[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?)+$")) return null;
        return email;
    }

    private static String password(JSONObject request, String key) {
        Object value = request.opt(key);
        if (!(value instanceof String)) return null;
        String password = (String) value;
        return password.length() >= MIN_PASSWORD_CHARS && password.length() <= MAX_PASSWORD_CHARS ? password : null;
    }

    private static String name(JSONObject request, String key) {
        Object value = request.opt(key);
        if (!(value instanceof String)) return null;
        String name = ((String) value).trim().replaceAll("\\s+", " ");
        if (name.length() < 2 || name.length() > 60 || name.matches(".*[\\p{Cntrl}<>].*")) return null;
        return name;
    }

    private static String idToken(JSONObject request, String key) {
        Object value = request.opt(key);
        if (!(value instanceof String)) return null;
        String token = (String) value;
        return token.length() <= 4096 && token.matches("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+") ? token : null;
    }

    /** Opaque token strings from the OAuth redirect (Supabase access tokens are JWTs, refresh tokens are not). */
    private static String token(JSONObject request, String key) {
        Object value = request == null ? null : request.opt(key);
        if (!(value instanceof String)) return null;
        String t = (String) value;
        return t.length() >= 8 && t.length() <= 4096 ? t : null;
    }

    private static String nonce(JSONObject request, String key) {
        Object value = request.opt(key);
        if (!(value instanceof String)) return null;
        String n = (String) value;
        return n.matches("[A-Za-z0-9_-]{16,128}") ? n : null;
    }

    private static String otp(JSONObject request, String key) {
        Object value = request.opt(key);
        if (!(value instanceof String)) return null;
        String token = ((String) value).trim();
        return token.matches("[0-9]{6}") ? token : null;
    }

    private static JSONObject json(String... pairs) {
        JSONObject result = new JSONObject();
        try { for (int i = 0; i + 1 < pairs.length; i += 2) result.put(pairs[i], pairs[i + 1]); }
        catch (Exception ignored) { }
        return result;
    }

    private static JSONObject response(String id) { JSONObject o = new JSONObject(); put(o, "id", id); return o; }
    private static JSONObject fail(JSONObject o, String code) { put(o, "ok", false); put(o, "error", code); return o; }
    private static void put(JSONObject o, String k, Object v) { try { o.put(k, v); } catch (Exception ignored) { } }
    private void clearMemory() { accessToken = null; accessExpiresAt = 0; currentUser = null; }

    private enum SessionState { SIGNED_IN, SIGNED_OUT, KEY_UNAVAILABLE, NETWORK_ERROR }

    private static final class HttpResult {
        final boolean ok; final int httpCode; final JSONObject body; final String localError;
        HttpResult(boolean ok, int httpCode, JSONObject body, String localError) {
            this.ok = ok; this.httpCode = httpCode; this.body = body; this.localError = localError;
        }
        static HttpResult localFailure(String error) { return new HttpResult(false, 0, new JSONObject(), error); }
    }
}
