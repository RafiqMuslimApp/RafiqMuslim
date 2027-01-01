package app.rafiq.muslim;

import android.net.Uri;
import android.webkit.WebView;

import androidx.webkit.JavaScriptReplyProxy;
import androidx.webkit.WebMessageCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Separate, bounded channel for sync payloads. It never returns auth tokens. */
final class SyncChannel {
    private static final String ORIGIN = "https://appassets.androidplatform.net";
    private static final int MAX_MESSAGE_BYTES = 280 * 1024;
    private final SupabaseSync sync;
    private final ThreadPoolExecutor syncIo = new ThreadPoolExecutor(
            1, 1, 0L, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(4), runnable -> {
                Thread thread = new Thread(runnable, "RafiqSync"); thread.setDaemon(true); return thread;
            }, new ThreadPoolExecutor.AbortPolicy());

    SyncChannel(SupabaseAuth auth) { this.sync = new SupabaseSync(auth); }

    boolean install(WebView webView) {
        if (webView == null || !WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return false;
        Set<String> origins = Collections.singleton(ORIGIN);
        try {
            WebViewCompat.addWebMessageListener(webView, "RafiqSync", origins,
                    (view, message, sourceOrigin, isMainFrame, replyProxy) -> onMessage(message, sourceOrigin, isMainFrame, replyProxy));
            return true;
        } catch (Throwable ignored) { return false; }
    }

    private void onMessage(WebMessageCompat message, Uri sourceOrigin, boolean isMainFrame, JavaScriptReplyProxy reply) {
        if (!isMainFrame || !isTrustedOrigin(sourceOrigin) || message == null) return;
        String data;
        try { data = message.getData(); } catch (Throwable e) { return; }
        if (data == null || data.length() == 0 || data.length() > MAX_MESSAGE_BYTES) return;
        if (data.getBytes(StandardCharsets.UTF_8).length > MAX_MESSAGE_BYTES) return;
        try {
            JSONObject request = new JSONObject(data);
            Object idValue = request.opt("id"), opValue = request.opt("op");
            if (!(idValue instanceof String) || !(opValue instanceof String)) return;
            String id = (String) idValue, op = (String) opValue;
            if (!id.matches("[A-Za-z0-9_-]{1,64}") || !validShape(request, op)) return;
            try {
                syncIo.execute(() -> {
                    try {
                        JSONObject response;
                        if ("pull".equals(op)) response = sync.pull(id);
                        else response = sync.push(id, request.getString("domain"), request.getJSONObject("payload"),
                                request.getLong("baseVersion"), request.getString("deviceId"), request.getInt("schemaVer"));
                        reply.postMessage(response.toString());
                    } catch (Throwable ignored) { }
                });
            } catch (RejectedExecutionException full) {
                JSONObject response = new JSONObject();
                response.put("id", id); response.put("ok", false); response.put("error", "busy");
                reply.postMessage(response.toString());
            }
        } catch (Throwable ignored) { }
    }

    private static boolean validShape(JSONObject request, String op) {
        if ("pull".equals(op)) return request.length() == 2 && hasOnly(request, "id", "op");
        if (!"push".equals(op) || request.length() != 7
                || !hasOnly(request, "id", "op", "domain", "payload", "baseVersion", "deviceId", "schemaVer")) return false;
        Object domain = request.opt("domain"), payload = request.opt("payload"), base = request.opt("baseVersion"), device = request.opt("deviceId"), schema = request.opt("schemaVer");
        if (!(domain instanceof String) || !(payload instanceof JSONObject) || !(base instanceof Number)
                || !(device instanceof String) || !(schema instanceof Number)) return false;
        String d = (String) domain, dev = (String) device;
        return ("profile".equals(d) || "settings".equals(d) || "progress".equals(d) || "dhikr".equals(d) || "favorites".equals(d))
                && dev.length() > 0 && dev.length() <= 64
                && ((Number) base).longValue() >= 0
                && ((Number) schema).intValue() >= 1 && ((Number) schema).intValue() <= 1000;
    }

    private static boolean hasOnly(JSONObject request, String... allowed) {
        java.util.Iterator<String> keys = request.keys();
        while (keys.hasNext()) {
            String key = keys.next(); boolean found = false;
            for (String candidate : allowed) if (candidate.equals(key)) { found = true; break; }
            if (!found) return false;
        }
        return true;
    }

    void close() { syncIo.shutdownNow(); }

    private static boolean isTrustedOrigin(Uri uri) {
        return uri != null && "https".equalsIgnoreCase(uri.getScheme())
                && MainActivity.HOST.equalsIgnoreCase(uri.getHost())
                && (uri.getPort() == -1 || uri.getPort() == 443) && uri.getUserInfo() == null;
    }
}
