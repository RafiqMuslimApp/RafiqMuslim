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
import java.util.concurrent.atomic.AtomicLong;

/** Narrow, origin-bound message channel. No token value is ever returned to JavaScript. */
final class AuthChannel {
    private static final String ORIGIN = "https://appassets.androidplatform.net";
    private static final int MAX_MESSAGE_BYTES = 4096;
    private final MainActivity activity;
    private final SupabaseAuth auth;
    private final NativeAuthUi nativeUi;
    private final AtomicLong lastOpenAt = new AtomicLong(0L);
    private final ThreadPoolExecutor authIo = new ThreadPoolExecutor(
            1, 1, 0L, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(16), runnable -> {
                Thread thread = new Thread(runnable, "RafiqAuth");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.AbortPolicy());

    AuthChannel(MainActivity activity, SupabaseAuth auth) {
        this.activity = activity;
        this.auth = auth;
        this.nativeUi = new NativeAuthUi(activity, auth, activity::authStateChanged);
        this.nativeUi.onSignedOut = activity::stopMediaOnSignOut;
    }

    /** Set to false to also show the welcome prompt to existing users after an update (it still shows only once). */
    private static final boolean WELCOME_ONLY_FRESH_INSTALL = true;

    /** One-time invitation to sign in, shown shortly after the very first launch. */
    void maybeShowWelcome(String theme, String lang) {
        try {
            android.content.SharedPreferences sp = activity.getSharedPreferences("rafiq_welcome", 0);
            if (sp.getBoolean("done", false) || activity.isFinishing()) return;
            if (WELCOME_ONLY_FRESH_INSTALL) {
                android.content.pm.PackageInfo pi = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
                if (pi.firstInstallTime != pi.lastUpdateTime) { sp.edit().putBoolean("done", true).apply(); return; }
            }
            sp.edit().putBoolean("done", true).apply(); // shown once, whatever the user chooses
            nativeUi.showWelcome(theme, lang);
        } catch (Throwable ignored) { }
    }

    boolean handleActivityResult(int rq, int res, android.content.Intent data) {
        return nativeUi.handleActivityResult(rq, res, data);
    }

    boolean install(WebView webView) {
        if (webView == null || !WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return false;
        Set<String> origins = Collections.singleton(ORIGIN);
        try {
            WebViewCompat.addWebMessageListener(webView, "RafiqAuth", origins,
                    (view, message, sourceOrigin, isMainFrame, replyProxy) -> onMessage(message, sourceOrigin, isMainFrame, replyProxy));
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void onMessage(WebMessageCompat message, Uri sourceOrigin, boolean isMainFrame, JavaScriptReplyProxy reply) {
        if (!isMainFrame || !isTrustedOrigin(sourceOrigin) || message == null) return;
        String data;
        try { data = message.getData(); } catch (Throwable e) { return; }
        if (data == null || data.length() == 0 || data.length() > MAX_MESSAGE_BYTES) return;
        byte[] encoded = data.getBytes(StandardCharsets.UTF_8);
        if (encoded.length > MAX_MESSAGE_BYTES) return;
        try {
            JSONObject request = new JSONObject(data);
            Object idValue = request.opt("id");
            Object opValue = request.opt("op");
            if (!(idValue instanceof String) || !(opValue instanceof String)) return;
            String id = (String) idValue;
            String op = (String) opValue;
            if (!id.matches("[A-Za-z0-9_-]{1,64}") || !validShape(request, op)) return;
            if ("open".equals(op) || "name".equals(op)) {
                long now = System.currentTimeMillis(), previous = lastOpenAt.get();
                if (now - previous < 1500L || !lastOpenAt.compareAndSet(previous, now)) return;
            }
            try {
                authIo.execute(() -> {
                    try {
                        if ("open".equals(op)) {
                            String language = request.optString("lang", "ar");
                            String theme = request.optString("theme", "light");
                            String mode = request.optString("mode", "");
                            activity.runOnUiThread(() -> { nativeUi.setTheme(theme); if (mode.isEmpty()) nativeUi.open(language); else nativeUi.openMode(language, mode); });
                            JSONObject response = new JSONObject();
                            response.put("id", id); response.put("ok", true); response.put("opened", true);
                            reply.postMessage(response.toString());
                        } else if ("name".equals(op)) {
                            String language = request.optString("lang", "ar");
                            String current = request.optString("current", "");
                            String theme = request.optString("theme", "light");
                            activity.runOnUiThread(() -> { nativeUi.setTheme(theme); nativeUi.editName(language, current, resp -> {
                                try {
                                    resp.put("id", id);
                                    authIo.execute(() -> { try { reply.postMessage(resp.toString()); } catch (Throwable ignored) { } });
                                } catch (Throwable ignored) { }
                            }); });
                        } else {
                            reply.postMessage(auth.execute(request).toString());
                        }
                    } catch (Throwable ignored) { }
                });
            } catch (RejectedExecutionException full) {
                try {
                    JSONObject response = new JSONObject();
                    response.put("id", id);
                    response.put("ok", false);
                    response.put("error", "busy");
                    reply.postMessage(response.toString());
                } catch (Throwable ignored) { }
            }
        } catch (Throwable ignored) { }
    }

    private static boolean validShape(JSONObject request, String op) {
        if ("status".equals(op)) return request.length() == 2 && hasOnly(request, "id", "op");
        if ("open".equals(op)) {
            if (request.length() == 2) return hasOnly(request, "id", "op");
            if (!hasOnly(request, "id", "op", "lang", "theme", "mode")) return false;
            if (!validTheme(request)) return false;
            if (request.has("mode") && !("email".equals(request.optString("mode", "")) || "login".equals(request.optString("mode", "")) || "google".equals(request.optString("mode", "")))) return false;
            return !request.has("lang") || "ar".equals(request.optString("lang", "")) || "en".equals(request.optString("lang", ""));
        }
        if ("name".equals(op)) {
            if (!hasOnly(request, "id", "op", "lang", "current", "theme")) return false;
            if (!validTheme(request)) return false;
            if (request.has("lang") && !"ar".equals(request.optString("lang", "")) && !"en".equals(request.optString("lang", ""))) return false;
            return !request.has("current") || (request.opt("current") instanceof String && request.optString("current", "").length() <= 60);
        }
        return false;
    }

    private static boolean validTheme(JSONObject request) {
        if (!request.has("theme")) return true;
        String th = request.optString("theme", "");
        return "dark".equals(th) || "light".equals(th) || "midnight".equals(th) || "charcoal".equals(th);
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

    void close() {
        authIo.shutdownNow();
        nativeUi.close();
    }

    private static boolean isTrustedOrigin(Uri uri) {
        return uri != null
                && "https".equalsIgnoreCase(uri.getScheme())
                && MainActivity.HOST.equalsIgnoreCase(uri.getHost())
                && (uri.getPort() == -1 || uri.getPort() == 443)
                && uri.getUserInfo() == null;
    }
}
