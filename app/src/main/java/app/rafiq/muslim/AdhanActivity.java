package app.rafiq.muslim;

import android.app.Activity;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewAssetLoader;

/**
 * The adhan screen: a WebView showing assets/www/adhan.html (same glass design, colours and fonts as the app).
 * It only DISPLAYS state and sends "stop" to the service - it never starts audio, so recreating it, re-opening it from the
 * notification or rotating can never make the sound come back. Android decides whether it may appear over other apps:
 * with the phone locked / screen off the full-screen intent opens it; while the phone is in use the heads-up notification
 * (with its stop button) is shown instead.
 */
public class AdhanActivity extends Activity {
    private WebView web;
    private String shownKey = null;
    private boolean stopping;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AdhanService.EndListener ended = new AdhanService.EndListener() {
        @Override public void onEnded() {
            runOnUiThread(new Runnable() { @Override public void run() {
                handler.postDelayed(new Runnable() { @Override public void run() { finish(); } }, stopping ? 0 : 1500);
            } });
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC); // side volume buttons change the adhan (media) volume while this screen is open

        web = new WebView(this);
        boolean night = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        int bg = night ? 0xFF0C1411 : 0xFFF3F6F4; // the app's --bg, no flash before the page paints
        getWindow().getDecorView().setBackgroundColor(bg);
        web.setBackgroundColor(bg);
        setContentView(web);
        applyImmersive();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true); // same origin as the app => reads the app's theme / glass intensity
        s.setAllowFileAccess(false);
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this)).build();
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return loader.shouldInterceptRequest(r.getUrl()); }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return !MainActivity.HOST.equals(r.getUrl().getHost()); }
        });
        web.addJavascriptInterface(new Bridge(), "AdhanNative");
        AdhanService.endListener = ended;
        show(getIntent());
    }

    @Override
    protected void onNewIntent(Intent in) {
        super.onNewIntent(in);
        setIntent(in);
        show(in);
    }

    /** One screen per prayer: the same prayer key never reloads or opens a second screen. */
    private void show(Intent in) {
        String key = in == null ? null : in.getStringExtra("key");
        int pi = in == null ? -1 : in.getIntExtra("pi", -1);
        if (shownKey != null && shownKey.equals(String.valueOf(key))) return;
        shownKey = String.valueOf(key);
        Diag.log(this, "SCREEN", "adhan screen for pi=" + pi + " key=" + key); // proves which prayer (and so which photo) was shown
        long now = TrueTime.now(this), at = in == null ? 0 : in.getLongExtra("at", 0);
        // all values come from the app's own computed schedule (formatted by the app); nothing is guessed - unknown => not shown
        String url = "https://" + MainActivity.HOST + "/assets/www/adhan.html?p=" + pi
            + "&t=" + android.net.Uri.encode(AdhanScheduler.labelFor(this, pi, at > 0 ? at : now));
        org.json.JSONObject nx = AdhanScheduler.nextPrayer(this, Math.max(now, at)); // first prayer (muted ones included) after this one
        if (nx != null) url += "&n=" + nx.optInt("pi", -1) + "&nt=" + android.net.Uri.encode(nx.optString("l"));
        web.loadUrl(url);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Opened (e.g. by a full-screen intent) but nothing is playing any more: do not leave a useless screen behind.
        if (!AdhanService.isPlaying() && !stopping) handler.postDelayed(new Runnable() { @Override public void run() {
            if (!AdhanService.isPlaying()) finish();
        } }, 1200);
    }

    class Bridge {
        /** Qibla / tasbeeh buttons: opens the app on that page. The adhan keeps playing (its notification still has the stop button). */
        @JavascriptInterface
        public void open(final String route) {
            if (!"qibla".equals(route) && !"beads".equals(route)) return; // only these two pages can be requested from this screen
            runOnUiThread(new Runnable() { @Override public void run() {
                final Intent go = new Intent(AdhanActivity.this, MainActivity.class).putExtra("route", route)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                android.app.KeyguardManager km = (android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE);
                if (km != null && km.isKeyguardLocked() && Build.VERSION.SDK_INT >= 26) { // phone locked: ask to unlock, then open the page
                    km.requestDismissKeyguard(AdhanActivity.this, new android.app.KeyguardManager.KeyguardDismissCallback() {
                        @Override public void onDismissSucceeded() { startActivity(go); finish(); }
                    });
                } else { startActivity(go); finish(); }
            } });
        }

        /** Stops THIS playback only. The prayer schedule is not touched. */
        @JavascriptInterface
        public void stop() {
            runOnUiThread(new Runnable() { @Override public void run() {
                if (stopping) return;
                stopping = true;
                Diag.log(AdhanActivity.this, "STOP", "stop button on adhan screen");
                AdhanService.stopNow(AdhanActivity.this);
                finish();
            } });
        }
    }

    private void applyImmersive() {
        android.view.Window w = getWindow();
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(w, false); // edge-to-edge, like the main screen
        w.setStatusBarColor(android.graphics.Color.TRANSPARENT);
        w.setNavigationBarColor(android.graphics.Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 28) { // draw behind the camera cut-out too, like the main screen
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30
                ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            w.setAttributes(lp);
        }
        androidx.core.view.WindowInsetsControllerCompat c = androidx.core.view.WindowCompat.getInsetsController(w, w.getDecorView());
        if (c == null) return;
        c.setSystemBarsBehavior(androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        c.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars());
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) applyImmersive();
    }

    @Override
    protected void onDestroy() {
        if (AdhanService.endListener == ended) AdhanService.endListener = null;
        handler.removeCallbacksAndMessages(null);
        if (web != null) { web.removeJavascriptInterface("AdhanNative"); web.destroy(); web = null; }
        super.onDestroy();
    }
}
