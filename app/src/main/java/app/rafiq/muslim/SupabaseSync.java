package app.rafiq.muslim;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Native PostgREST access for the user's own sync_docs rows and sync_push RPC. */
final class SupabaseSync {
    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 25000;
    private static final int MAX_PAYLOAD_BYTES = 262144;
    private static final int MAX_PULL_BYTES = 1500 * 1024;
    private static final Set<String> DOMAINS = new HashSet<>(Arrays.asList(
            "profile", "settings", "progress", "dhikr", "favorites"));
    private final SupabaseAuth auth;

    SupabaseSync(SupabaseAuth auth) { this.auth = auth; }

    JSONObject pull(String id) {
        String access = auth.accessTokenForNative();
        if (access == null) return error(id, "signed_out");
        HttpResult result = request("GET",
                "/rest/v1/sync_docs?select=domain%2Cpayload%2Cversion%2Cschema_ver%2Cdevice_id%2Cupdated_at&order=domain.asc",
                null, access, MAX_PULL_BYTES);
        if (!result.ok) return error(id, result.error);
        try {
            JSONArray rows = new JSONArray(result.body);
            JSONObject out = new JSONObject();
            out.put("id", id); out.put("ok", true); out.put("rows", rows);
            return out;
        } catch (Exception e) {
            return error(id, "invalid_server_response");
        }
    }

    JSONObject push(String id, String domain, JSONObject payload, long baseVersion, String deviceId, int schemaVer) {
        if (!DOMAINS.contains(domain) || payload == null || baseVersion < 0 || schemaVer < 1 || schemaVer > 1000
                || deviceId == null || deviceId.length() == 0 || deviceId.length() > 64) {
            return error(id, "invalid_input");
        }
        byte[] payloadBytes = payload.toString().getBytes(StandardCharsets.UTF_8);
        if (payloadBytes.length > MAX_PAYLOAD_BYTES) return error(id, "payload_too_large");
        String access = auth.accessTokenForNative();
        if (access == null) return error(id, "signed_out");
        JSONObject body = new JSONObject();
        try {
            body.put("p_domain", domain);
            body.put("p_payload", payload);
            body.put("p_base_version", baseVersion);
            body.put("p_device", deviceId);
            body.put("p_schema", schemaVer);
        } catch (Exception e) {
            return error(id, "invalid_input");
        }
        HttpResult result = request("POST", "/rest/v1/rpc/sync_push", body, access, 512 * 1024);
        if (!result.ok) return error(id, result.error);
        try {
            JSONArray rows = new JSONArray(result.body);
            JSONObject out = new JSONObject();
            out.put("id", id); out.put("ok", true);
            out.put("result", rows.length() > 0 ? rows.optJSONObject(0) : new JSONObject());
            return out;
        } catch (Exception e) {
            return error(id, "invalid_server_response");
        }
    }

    private HttpResult request(String method, String path, JSONObject body, String access, int maxBytes) {
        HttpURLConnection connection = null;
        try {
            URL url = java.net.URI.create(SupabaseAuth.BASE_URL + path).toURL();
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setRequestProperty("apikey", SupabaseAuth.PUBLISHABLE_KEY);
            connection.setRequestProperty("Authorization", "Bearer " + access);
            connection.setRequestProperty("Accept", "application/json");
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                if (bytes.length > MAX_PAYLOAD_BYTES + 8192) return HttpResult.fail("payload_too_large");
                try (OutputStream out = connection.getOutputStream()) { out.write(bytes); out.flush(); }
            }
            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
            String text = stream == null ? "[]" : readLimited(stream, maxBytes);
            if (code < 200 || code >= 300) return HttpResult.fail(mapHttpError(code, text));
            return HttpResult.ok(text);
        } catch (Exception e) {
            return HttpResult.fail("network_error");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String readLimited(InputStream stream, int maxBytes) throws Exception {
        try (InputStream in = stream; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192]; int n, total = 0;
            while ((n = in.read(buffer)) != -1) {
                total += n;
                if (total > maxBytes) throw new IllegalStateException("response_too_large");
                out.write(buffer, 0, n);
            }
            return out.toString("UTF-8");
        }
    }

    private static String mapHttpError(int code, String body) {
        if (code == 401 || code == 403) return "auth_error";
        if (code == 404) return "sync_schema_unavailable";
        if (code == 413) return "payload_too_large";
        if (code == 429) return "rate_limited";
        if (code >= 500) return "server_error";
        return "sync_request_failed";
    }

    private static JSONObject error(String id, String code) {
        JSONObject out = new JSONObject();
        try { out.put("id", id); out.put("ok", false); out.put("error", code); } catch (Exception ignored) { }
        return out;
    }

    private static final class HttpResult {
        final boolean ok; final String body; final String error;
        private HttpResult(boolean ok, String body, String error) { this.ok = ok; this.body = body; this.error = error; }
        static HttpResult ok(String body) { return new HttpResult(true, body, null); }
        static HttpResult fail(String error) { return new HttpResult(false, null, error); }
    }
}
