package app.rafiq.muslim;

import android.Manifest;
import android.app.Activity;
import android.widget.Button;
import android.widget.TextView;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.media.AudioManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.util.Base64;
import android.view.WindowManager;
import android.content.ClipData;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.content.pm.PackageInfo;
import android.content.pm.Signature;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

import androidx.core.app.NotificationManagerCompat;
import androidx.webkit.WebViewAssetLoader;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import org.json.JSONArray;
import org.json.JSONObject;

/** One app: WebView hosting the bundled web UI (assets/www) + native adhan bridge (window.AndroidNative). */
public class MainActivity extends Activity {
    private volatile boolean tvFsOn; // TV channel is in full-screen (landscape) mode
    private volatile boolean tvOn; // a TV channel is playing: leaving the app shrinks it into picture-in-picture
    void scheduleUpdateCheck() {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                UpdateWorker.class,
                6,
                java.util.concurrent.TimeUnit.HOURS
        ).setConstraints(constraints).build();

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "rafiq_muslim_update_check",
                ExistingPeriodicWorkPolicy.UPDATE,
                request
        );
    }

    static final String HOST = "appassets.androidplatform.net";
    /** True while the main screen is on top: lets the service open the adhan screen straight away (Android allows it for a visible app). */
    static volatile boolean visible = false;
    static final int RQ_NOTIF = 11, RQ_LOC = 12, RQ_BK_OUT = 13, RQ_BK_IN = 14, RQ_WX_IMG = 15, RQ_MEDIA = 16, RQ_FILE = 17, RQ_REC = 18, RQ_AUDIO = 19, RQ_PICK = 21, RQ_PERM = 22, RQ_IMG = 23;
    private String pickId, permId; // pending chat photo/video pick and microphone/camera request from the page
    private static final long PICK_VIDEO_MAX = 12L * 1024 * 1024;
    private static final long PICK_IMAGE_MAX = 19L * 1024 * 1024; // HD photos travel whole; the server takes up to 20 MB
    private android.webkit.ValueCallback<Uri[]> fileCb; // pending <input type=file> request from the page (profile photo)
    private String wxImgId; // pending "choose a photo for the photo-frame widget" request
    private volatile boolean wxBusy; // the picked photo is still being scaled/saved
    private static final String WX_PREFS = "rm_wx_pick"; // survives the app being killed while the gallery is open
    private String pendingMediaId; // pending "allow reading the audio files" request («وسائط غلاف»)
    private Uri cameraUri;
    private boolean pickVideo; // what the chat asked the sheet for: photos only, or photos and clips
    private boolean pickHd;    // HD on in the sheet: the chosen file is copied byte for byte, never re-encoded
    private String bkId, bkOutData; // pending backup export / import (answered from onActivityResult)
    private WebView web;
    private Reciter rec; // «اقرأ بصوتي»: speech recognition for the recitation coach
    private String pendingRecLang; // language to start with once the microphone permission is answered
    private boolean recAsking;
    private AuthChannel authChannel;
    private CommunityChannel communityChannel;

    // ---- Optional app lock (fingerprint / face / screen lock); set up from the account window ----
    private android.widget.FrameLayout rootView;
    private android.view.View lockView;
    private TextView lockMsg;
    private boolean lockPrompting;
    private long leftAtMs;
    private static final long LOCK_GRACE_MS = 30000L; // short trips to a system picker / permission screen don't re-lock

    private boolean lockEnglish() { return !"ar".equals(java.util.Locale.getDefault().getLanguage()); }

    /** Covers the page with the lock screen when the lock is on (always on a cold start, after a short grace otherwise). */
    private void lockIfNeeded(boolean cold) {
        try {
            if (lockView != null || rootView == null || !AppLock.enabled(this)) return;
            if (!AppLock.available(this)) { AppLock.setEnabled(this, false); return; } // screen lock removed: never lock the person out
            if (!cold && android.os.SystemClock.elapsedRealtime() - leftAtMs < LOCK_GRACE_MS) return;
            showLock();
        } catch (Throwable ignored) { }
    }

    private void showLock() {
        final boolean en = lockEnglish();
        android.graphics.Typeface fReg = android.graphics.Typeface.DEFAULT, fBold = android.graphics.Typeface.DEFAULT_BOLD; // the app font (IBM Plex Sans Arabic)
        try {
            fReg = android.graphics.Typeface.createFromAsset(getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf");
            fBold = android.graphics.Typeface.createFromAsset(getAssets(), "www/fonts/IBMPlexSansArabic-SemiBold.ttf");
        } catch (Throwable ignored) { }
        android.widget.FrameLayout v = new android.widget.FrameLayout(this);
        v.setBackgroundColor(0xFF0B3D2A); v.setClickable(true); v.setFocusable(true);
        android.widget.LinearLayout col = new android.widget.LinearLayout(this);
        col.setOrientation(android.widget.LinearLayout.VERTICAL); col.setGravity(android.view.Gravity.CENTER);
        col.setPadding(dpi(32), dpi(32), dpi(32), dpi(32));
        try (java.io.InputStream in = getAssets().open("www/images/app-logo.png")) {
            android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeStream(in);
            if (bmp != null) {
                android.widget.ImageView logo = new android.widget.ImageView(this);
                logo.setImageBitmap(bmp); logo.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP); logo.setClipToOutline(true);
                logo.setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override public void getOutline(android.view.View view, android.graphics.Outline o) { o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dpi(22)); }
                });
                col.addView(logo, new android.widget.LinearLayout.LayoutParams(dpi(88), dpi(88)));
            }
        } catch (Exception ignored) { }
        TextView title = new TextView(this);
        title.setText(en ? "Rafiq Muslim" : "رفيق المسلم"); title.setTextColor(0xFFFFFFFF); title.setTextSize(22);
        title.setTypeface(fBold); title.setGravity(android.view.Gravity.CENTER); title.setPadding(0, dpi(16), 0, dpi(6));
        col.addView(title);
        lockMsg = new TextView(this);
        lockMsg.setText(en ? "The app is locked" : "التطبيق مقفول"); lockMsg.setTextColor(0xFFC8DCD2); lockMsg.setTextSize(14.5f); lockMsg.setTypeface(fReg); lockMsg.setGravity(android.view.Gravity.CENTER);
        col.addView(lockMsg);
        Button open = new Button(this);
        open.setText(en ? "Unlock" : "فتح القفل"); open.setAllCaps(false); open.setTextColor(0xFFFFFFFF); open.setTextSize(16.5f);
        open.setTypeface(fBold); open.setStateListAnimator(null);
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable(); // same solid accent button as the rest of the app
        d.setColor(0xFF2F8F69); d.setCornerRadius(dpi(16)); open.setBackground(d);
        open.setOnClickListener(x -> runUnlockPrompt());
        android.widget.LinearLayout.LayoutParams blp = new android.widget.LinearLayout.LayoutParams(dpi(220), dpi(52));
        blp.topMargin = dpi(26); col.addView(open, blp);
        v.addView(col, new android.widget.FrameLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.Gravity.CENTER));
        rootView.addView(v, new android.widget.FrameLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        lockView = v;
    }

    private void runUnlockPrompt() {
        if (lockView == null || lockPrompting) return;
        lockPrompting = true;
        final boolean en = lockEnglish();
        String lm = AppLock.effectiveMode(this);
        String sub = AppLock.MODE_FINGER.equals(lm) ? (en ? "Use your fingerprint or screen lock" : "استخدم بصمة الإصبع أو قفل الشاشة")
                : AppLock.MODE_FACE.equals(lm) ? (en ? "Use your face or screen lock" : "استخدم بصمة الوجه أو قفل الشاشة")
                : AppLock.MODE_BOTH.equals(lm) ? (en ? "Fingerprint first, then your face" : "البصمة أولًا ثم الوجه")
                : (en ? "Use your fingerprint or screen lock" : "استخدم بصمة الإصبع أو قفل الشاشة");
        AppLock.authenticate(this, en ? "Unlock Rafiq Muslim" : "فتح رفيق المسلم", sub, lm, (ok, msg) -> {
            lockPrompting = false;
            if (ok) {
                if (lockView != null && rootView != null) rootView.removeView(lockView);
                lockView = null; lockMsg = null;
            } else if (lockMsg != null) {
                lockMsg.setText(msg == null || msg.isEmpty() ? (en ? "The app is locked" : "التطبيق مقفول") : msg);
            }
        });
    }

    private int dpi(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private SyncChannel syncChannel;
    /** Reads the page's theme/language, then lets the auth UI show its one-time welcome prompt. */
    private void welcomeCheck() {
        if (web == null || authChannel == null || isFinishing()) return;
        web.evaluateJavascript("(function(){var h=document.documentElement,t=h.hasAttribute('data-cz')?'charcoal':(h.getAttribute('data-theme')||'light');return t+'|'+(h.getAttribute('lang')||'ar');})()", val -> {
            String sv = val == null ? "" : val.replace("\"", "");
            String[] p = sv.split("\\|");
            if (authChannel != null) authChannel.maybeShowWelcome(p.length > 0 ? p[0] : "light", p.length > 1 ? p[1] : "ar");
        });
    }

    /** Explicit sign-out / account deletion: radio and Tilawa are account features, so they stop playing (no leftover sound or shade card). */
    void stopMediaOnSignOut() {
        runOnUiThread(() -> {
            try { if (RadioService.alive) radioCmd("{\"cmd\":\"stop\"}"); } catch (Throwable ignored) { }
            try { if (TilawaService.alive) tilawaCmd("{\"cmd\":\"stop\"}"); } catch (Throwable ignored) { }
            try { if (web != null && pageReady) web.evaluateJavascript("window.__rmApp&&__rmApp.stopMedia&&__rmApp.stopMedia()", null); }
            catch (Throwable ignored) { }
        });
    }

    void authStateChanged() {
        try { if (communityChannel != null) communityChannel.registerDeviceToken(); } catch (Throwable ignored) { }
        runOnUiThread(() -> {
            try { if (web != null && pageReady) web.evaluateJavascript("window.__rmAuthRefresh&&window.__rmAuthRefresh()", null); }
            catch (Throwable ignored) { }
        });
    }
    /** Sleep timer -> page (stop in-page audio, refresh the page). */
    private static volatile MainActivity cur;
    static void sleepPush(final String json) {
        final MainActivity a = cur;
        if (a == null || a.web == null || !a.pageReady) return;
        a.runOnUiThread(new Runnable() { @Override public void run() { try { a.web.evaluateJavascript("window.__slEv&&window.__slEv(" + json + ")", null); } catch (Throwable ignored) { } } });
    }
    private String pendingNotifId;
    private GeolocationPermissions.Callback geoCb;
    private String geoOrigin;
    // Update state (filled only from our own update.json fetch, never from JS input)
    private volatile String pendingApkUrl = "", pendingSha256 = "";
    private volatile long pendingCode = 0;
    private boolean waitingInstallPerm;
    private final java.util.concurrent.atomic.AtomicBoolean downloading = new java.util.concurrent.atomic.AtomicBoolean(false);
    private final java.util.concurrent.atomic.AtomicBoolean checking = new java.util.concurrent.atomic.AtomicBoolean(false);
    // Scheduling work (JSON parse + alarms) runs off the main thread so the UI never stutters.
    private final java.util.concurrent.ExecutorService io = java.util.concurrent.Executors.newSingleThreadExecutor();

    // Notification tap target (e.g. "kahf"): delivered to the page once it has loaded; the page waits for the opening screen.
    private String pendingRoute = null;
    private boolean pageReady = false;

    /** Route from a notification extra ("route") or from an internal deep link: rafiqmuslim://page/weather -> "page:weather", rafiqmuslim://surah/2/255 -> "surah:2:255". */
    private static String routeOf(Intent i) {
        if (i == null) return null;
        String r = i.getStringExtra("route");
        if (r != null && !r.isEmpty()) return r;
        android.net.Uri u = i.getData();
        if (u != null && "https".equals(u.getScheme()) && "github.com".equals(u.getHost())) { // https://github.com/RafiqMuslimApp/RafiqMuslim?go=page/tilawa
            String g = u.getQueryParameter("go");
            if (g == null || !g.matches("(page|surah)/[A-Za-z0-9_/-]{1,40}")) return null;
            return g.replace('/', ':');
        }
        if (u == null || !"rafiqmuslim".equals(u.getScheme())) return null;
        StringBuilder sb = new StringBuilder(u.getHost() == null ? "" : u.getHost());
        for (String s : u.getPathSegments()) sb.append(':').append(s);
        String q = u.getQuery();
        if (q != null && !q.isEmpty()) sb.append('?').append(q);
        return sb.length() == 0 ? null : sb.toString();
    }

    /** رابط github.com بلا معامل go صالح ليس لنا: نمرّره للمتصفح بدل أن نفتح التطبيق بلا سبب. */
    private void forwardIfPlainWebLink(Intent i) {
        try {
            android.net.Uri u = i == null ? null : i.getData();
            if (u == null || !"https".equals(u.getScheme()) || !"github.com".equals(u.getHost()) || routeOf(i) != null) return;
            Intent b = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER);
            b.setData(u);
            startActivity(b);
        } catch (Throwable ignored) { }
    }

    private void deliverRoute() {
        if (web == null || !pageReady || pendingRoute == null || pendingRoute.isEmpty()) return;
        final String r = pendingRoute; pendingRoute = null;
        org.json.JSONObject x = new org.json.JSONObject();
        try {
            Intent i = getIntent();
            if (i != null) {
                for (String k : new String[]{"group", "mid", "kind", "post"}) {
                    String v = i.getStringExtra(k);
                    if (v != null && !v.isEmpty() && v.length() <= 200) x.put(k, v);
                }
            }
        } catch (Throwable ignored) { }
        web.evaluateJavascript("window.rafiqRoute&&window.rafiqRoute(" + JSONObject.quote(r) + "," + x + ")", null);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        RafiqFcm.captureLaunch(this, i);
        forwardIfPlainWebLink(i);
        String r = routeOf(i);
        if (r != null && !r.isEmpty()) { pendingRoute = r; deliverRoute(); }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        cur = this;
        try { androidx.core.content.ContextCompat.registerReceiver(this, pipRcv, new android.content.IntentFilter(ACT_PIP), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED); } catch (Throwable ignored) { }
        forwardIfPlainWebLink(getIntent());
        if (getIntent() != null) pendingRoute = routeOf(getIntent());
        if (b != null && (pendingRoute == null || pendingRoute.isEmpty())) { // recreated by the system (e.g. memory pressure while the gallery was open)
            long pt = getSharedPreferences(WX_PREFS, 0).getLong("t", 0);
            if (pt > 0 && System.currentTimeMillis() - pt < 30L * 60 * 1000) pendingRoute = "wzrestore";
        }
        AdhanService.channels(this);
        RafiqFcm.init(this); // FCM: channel rafiq_news_v1 + topic "all" with retry (no-op if Firebase isn't configured)
        RafiqFcm.captureLaunch(this, getIntent());
        askNotifPermissionOnce();
        scheduleUpdateCheck();
        web = new WebView(this);
        boolean night = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        int bg = night ? 0xFF0C1411 : 0xFFF3F6F4; // same as the app's --bg, avoids a white flash on launch
        final int appBg = bg;
        bg = 0xFF1F6B4D; // launch colour: matches the in-app intro (index.html #rmi), so no white/dark flash while the page loads
        getWindow().getDecorView().setBackgroundColor(bg);
        web.setBackgroundColor(bg);
        final android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.setBackgroundColor(bg);
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() { // after the intro, back to the app's own background
            @Override public void run() {
                try { getWindow().getDecorView().setBackgroundColor(appBg); web.setBackgroundColor(appBg); root.setBackgroundColor(appBg); } catch (Exception ignored) { }
            }
        }, 2600);
        root.addView(web, new android.widget.FrameLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        rootView = root;
        lockIfNeeded(true); // cold start: the lock covers the page from the first frame
        setupBars();
        applyBars();
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        if (android.os.Build.VERSION.SDK_INT >= 23) s.setOffscreenPreRaster(true); // رسم المحتوى مسبقًا: يمنع الفراغات مع السكرول السريع
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(false);
        s.setSupportZoom(false); // the layout always fits the screen: no pinch zoom shifting it
        s.setTextZoom(Math.round(Math.min(getResources().getConfiguration().fontScale, 1.3f) * 100)); // very large system fonts cannot break the layout
        s.setDomStorageEnabled(true);
        s.setGeolocationEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
            .addPathHandler("/adhan-dl/", new WebViewAssetLoader.InternalStoragePathHandler(this, AdhanFiles.dir(this)))
            .addPathHandler("/pick/", new WebViewAssetLoader.InternalStoragePathHandler(this, pickDir()))
            .addPathHandler("/rphoto/", new WebViewAssetLoader.InternalStoragePathHandler(this, RPhotos.dir(this))).build();
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                WebResourceResponse live = liveStream(r); // Radiojar (Cairo Quran Radio): fetched natively, without the fake app Referer/Origin
                if (live != null) return live;
                WebResourceResponse tile = tileStream(r); // map tiles: fetched natively with a proper User-Agent (WebView requests get blocked / fail)
                if (tile != null) return tile;
                WebResourceResponse fl = FlagCache.intercept(MainActivity.this, r.getUrl()); // country flags: stored on the phone, work offline
                if (fl != null) return fl;
                return loader.shouldInterceptRequest(r.getUrl());
            }
            @Override public void onPageFinished(WebView v, String url) {
    super.onPageFinished(v, url);
    // a fresh page owns the screenshot flag: clear anything left over, the page asks for protection itself
    try { getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE); } catch (Throwable ignored) { }
    setAppVersion();
    pageReady = true; deliverRoute(); tlPush(); rdPush();
    v.postDelayed(() -> { try { authStateChanged(); } catch (Throwable ignored) { } }, 1500);
    FlagCache.prefetch(MainActivity.this); // download any missing country flag in the background when online
    v.postDelayed(() -> checkForUpdate(), 1000);
    v.postDelayed(() -> welcomeCheck(), 3500);
}
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                    if (!r.isForMainFrame()) return false; // iframes (YouTube live player) stay inside the page
                    if (HOST.equals(r.getUrl().getHost())) return false;
                    openLink(r.getUrl());
                    return true;
                }
            });
        web.setWebChromeClient(new WebChromeClient() {
            private android.view.View customView;
            private WebChromeClient.CustomViewCallback customCb;
            @Override public void onShowCustomView(android.view.View view, WebChromeClient.CustomViewCallback cb) {
                if (customView != null) { cb.onCustomViewHidden(); return; }
                customView = view; customCb = cb;
                videoFs = true; applyBars();
                view.setBackgroundColor(0xFF000000);
                ((android.view.ViewGroup) getWindow().getDecorView()).addView(view, new android.view.ViewGroup.LayoutParams(-1, -1));
                web.setVisibility(android.view.View.GONE);
                setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            }
            @Override public void onHideCustomView() {
                if (customView == null) return;
                ((android.view.ViewGroup) getWindow().getDecorView()).removeView(customView);
                customView = null;
                if (customCb != null) customCb.onCustomViewHidden();
                customCb = null;
                web.setVisibility(android.view.View.VISIBLE);
                setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                videoFs = false; applyBars();
            }
            @Override public boolean onShowFileChooser(WebView w, android.webkit.ValueCallback<Uri[]> cb, WebChromeClient.FileChooserParams p) {
                if (fileCb != null) { try { fileCb.onReceiveValue(null); } catch (Exception ignored) { } }
                fileCb = cb;
                boolean wantsVideo = false, wantsImage = false, wantsFile = false;
                String[] accepts = p != null ? p.getAcceptTypes() : null;
                if (accepts != null) for (String t : accepts) {
                    if (t == null || t.trim().isEmpty()) continue;
                    if (t.contains("video")) wantsVideo = true;
                    else if (t.contains("image")) wantsImage = true;
                    else wantsFile = true;
                }
                if (wantsFile && !wantsImage && !wantsVideo) {   // fonts and other files: the file manager, not the gallery
                    Intent any = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                    try { startActivityForResult(any, RQ_FILE); return true; } catch (Exception ignored) { }
                    fileCb = null;
                    try { cb.onReceiveValue(null); } catch (Exception ignored) { }
                    return true;
                }
                if (p != null && p.isCaptureEnabled()) {
                    if (checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 7720);
                        android.widget.Toast.makeText(MainActivity.this, "اسمح بالكاميرا ثم اضغط مرة ثانية", android.widget.Toast.LENGTH_LONG).show();
                        fileCb = null; cb.onReceiveValue(null); return true;
                    }
                    if (Build.VERSION.SDK_INT >= 29) try {
                        android.content.ContentValues cv = new android.content.ContentValues();
                        cv.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                        cameraUri = getContentResolver().insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                        startActivityForResult(new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
                                .putExtra(android.provider.MediaStore.EXTRA_OUTPUT, cameraUri), RQ_FILE);
                        return true;
                    } catch (Exception ignored) { cameraUri = null; }
                }
                // Rafiq's own photo sheet: the newest photos of the phone in the app's design, instead of the gallery app
                if (wantsImage && !wantsVideo && !wantsFile) {
                    boolean multi = p != null && p.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE;
                    try { startActivityForResult(ImagePickerActivity.intent(MainActivity.this, multi, wantsVideo), RQ_IMG); return true; } catch (Exception ignored) { }
                }
                launchSystemPicker(wantsVideo);
                return true;
            }
            @Override public void onPermissionRequest(final android.webkit.PermissionRequest request) {
                runOnUiThread(new Runnable() { public void run() {
                    String[] want = request.getResources();
                    boolean audio = false, video = false;
                    for (String r : want) {
                        if (android.webkit.PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)) audio = true;
                        if (android.webkit.PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)) video = true;
                    }
                    // camera and microphone only for our own page
                    if ((!audio && !video) || !HOST.equals(request.getOrigin().getHost())) { try { request.deny(); } catch (Exception ignored) { } return; }
                    java.util.List<String> need = new java.util.ArrayList<String>(), give = new java.util.ArrayList<String>();
                    if (audio) { give.add(android.webkit.PermissionRequest.RESOURCE_AUDIO_CAPTURE);
                        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.RECORD_AUDIO); }
                    if (video) { give.add(android.webkit.PermissionRequest.RESOURCE_VIDEO_CAPTURE);
                        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.CAMERA); }
                    try {
                        if (need.isEmpty()) request.grant(give.toArray(new String[0]));
                        else { request.deny(); requestPermissions(need.toArray(new String[0]), RQ_AUDIO); }
                    } catch (Exception ignored) { }
                } });
            }
            @Override public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) cb.invoke(origin, true, false);
                else { geoCb = cb; geoOrigin = origin; requestPermissions(new String[]{ Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION }, RQ_LOC); }
            }
        });
        web.addJavascriptInterface(new Bridge(), "AndroidNative");
        AuthStore authStore = new AuthStore(this);
        SupabaseAuth supabaseAuth = new SupabaseAuth(authStore);
        authChannel = new AuthChannel(this, supabaseAuth);
        syncChannel = new SyncChannel(supabaseAuth);
        communityChannel = new CommunityChannel(this, supabaseAuth);
        communityChannel.install(web);
        authChannel.install(web); // installed before the first page load; unsupported WebView fails closed
        syncChannel.install(web); // separate bounded channel; no access or refresh token crosses into JavaScript
        web.loadUrl("https://" + HOST + "/assets/www/index.html");
    }

    /** Cairo Quran Radio is hosted on Radiojar, which rejects requests coming from the WebView
     *  (Referer/Origin = appassets.androidplatform.net, "wv" user agent) and redirects to tokenised URLs.
     *  So for *.radiojar.com we open the stream ourselves, follow redirects manually (http<->https), and hand it to the player. */
    private static final String[] TILE_HOSTS = { "basemaps.cartocdn.com", "tile.openstreetmap.org", "tile.openstreetmap.de", "server.arcgisonline.com" };
    static final String NATIVE_UA = "RafiqMuslim/1.5 (Android; +https://rafiqmuslimapp.github.io/)";

    private WebResourceResponse tileStream(WebResourceRequest r) {
        try {
            Uri u0 = r.getUrl();
            String host = u0.getHost();
            if (host == null || !"GET".equalsIgnoreCase(r.getMethod())) return null;
            boolean ok = false;
            for (String h : TILE_HOSTS) if (host.equals(h) || host.endsWith("." + h)) { ok = true; break; }
            if (!ok) return null;
            HttpURLConnection c = (HttpURLConnection) new URL(u0.toString()).openConnection();
            c.setInstanceFollowRedirects(true);
            c.setConnectTimeout(8000);
            c.setReadTimeout(12000);
            c.setRequestProperty("User-Agent", NATIVE_UA);
            c.setRequestProperty("Accept", "image/png,image/*;q=0.8,*/*;q=0.5");
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) { c.disconnect(); return null; }
            String type = c.getContentType();
            String mime = (type == null || type.length() == 0) ? "image/png" : type.split(";")[0].trim();
            java.util.HashMap<String, String> h = new java.util.HashMap<>();
            h.put("Access-Control-Allow-Origin", "*");
            h.put("Cache-Control", "max-age=86400");
            return new WebResourceResponse(mime, null, 200, "OK", h, c.getInputStream());
        } catch (Exception e) { return null; /* fall back to the normal WebView request */ }
    }

    /** Overpass (nearby mosques) is called from the page through here: a native request with a proper User-Agent. */
    private void httpPost(final String id, final String url, final String body) {
        new Thread(() -> {
            JSONObject o = new JSONObject();
            try {
                String host = Uri.parse(url).getHost();
                if (host == null || !host.contains("overpass")) throw new IllegalArgumentException("host");
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setConnectTimeout(10000);
                c.setReadTimeout(25000);
                c.setRequestProperty("User-Agent", NATIVE_UA);
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                c.setRequestProperty("Accept", "application/json");
                byte[] b = body.getBytes("UTF-8");
                c.getOutputStream().write(b);
                int code = c.getResponseCode();
                java.io.InputStream in = code >= 200 && code < 300 ? c.getInputStream() : null;
                String txt = "";
                if (in != null) {
                    java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[16384]; int n;
                    while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                    txt = bo.toString("UTF-8");
                }
                c.disconnect();
                o.put("ok", in != null).put("code", code).put("body", txt);
            } catch (Exception e) {
                try { o.put("ok", false).put("code", 0).put("body", ""); } catch (Exception ignored) { }
            }
            resolve(id, o);
        }).start();
    }

    private WebResourceResponse liveStream(WebResourceRequest r) {
        try {
            Uri u0 = r.getUrl();
            String host = u0.getHost();
            if (host == null || !(host.equals("radiojar.com") || host.endsWith(".radiojar.com"))) return null;
            if (!"GET".equalsIgnoreCase(r.getMethod())) return null;
            String url = u0.toString();
            for (int hop = 0; hop < 6; hop++) {
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(10000);
                c.setReadTimeout(30000);
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36");
                c.setRequestProperty("Accept", "*/*");
                c.setRequestProperty("Icy-MetaData", "0");
                int code = c.getResponseCode();
                if (code >= 300 && code < 400) {
                    String loc = c.getHeaderField("Location");
                    c.disconnect();
                    if (loc == null) return null;
                    url = new URL(new URL(url), loc).toString();
                    continue;
                }
                if (code < 200 || code >= 300) { c.disconnect(); return null; }
                String type = c.getContentType();
                String mime = (type == null || type.length() == 0) ? "audio/mpeg" : type.split(";")[0].trim();
                java.util.HashMap<String, String> h = new java.util.HashMap<>();
                h.put("Access-Control-Allow-Origin", "*");
                h.put("Cache-Control", "no-store");
                return new WebResourceResponse(mime, null, 200, "OK", h, c.getInputStream());
            }
        } catch (Exception e) { /* fall back to the normal WebView request */ }
        return null;
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig); // uiMode is in configChanges: the activity is not recreated, so tell the page the phone theme changed
        if (web != null) web.evaluateJavascript("window.__sysTheme&&window.__sysTheme()", null);
    }
    @Override public void onBackPressed() { if (lockView != null) { moveTaskToBack(true); return; } if (tvFsOn && web != null && web.getVisibility() == android.view.View.VISIBLE) { web.evaluateJavascript("window.__tvExit&&window.__tvExit()", null); return; } if (kbOpen && web != null) { web.evaluateJavascript("window.rkbHide&&window.rkbHide()", null); kbOpen = false; return; } if (web != null && web.getVisibility() != android.view.View.VISIBLE) { web.getWebChromeClient().onHideCustomView(); return; } if (web != null) web.evaluateJavascript("window.__rmBack?window.__rmBack():false", v -> { if ("true".equals(v)) return; if (web.canGoBack()) web.goBack(); else web.evaluateJavascript("window.__exitBack?window.__exitBack():false", v2 -> { if (!"true".equals(v2)) super.onBackPressed(); }); }); else super.onBackPressed(); }

    @Override
    public void onRequestPermissionsResult(int rq, String[] perms, int[] res) {
        super.onRequestPermissionsResult(rq, perms, res);
        boolean ok = false; for (int g : res) if (g == PackageManager.PERMISSION_GRANTED) ok = true; // approximate-only grant (Android 12+) counts
        if (rq == RQ_PERM && permId != null) {
            final String id = permId; permId = null;
            boolean all = res.length > 0; for (int g : res) if (g != PackageManager.PERMISSION_GRANTED) all = false;
            boolean never = false; for (String p : perms) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED && !shouldShowRequestPermissionRationale(p)) never = true;
            try { resolve(id, status().put("perm", all ? "ok" : never ? "blocked" : "denied")); } catch (Exception ignored) { }
            return;
        }
        if (rq == RQ_LOC && geoCb != null) { geoCb.invoke(geoOrigin, ok, false); geoCb = null; }
        if (rq == RQ_REC) {
            recAsking = false;
            if (ok) recStartNow(pendingRecLang);
            else if (web != null) {
                final boolean never = Build.VERSION.SDK_INT >= 23 && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO);
                web.evaluateJavascript("window.__recEv&&window.__recEv({\"t\":\"perm\",\"ok\":false,\"never\":" + never + "})", null);
            }
        }
        if (rq == RQ_NOTIF) notifAsking = false;
        if (rq == RQ_NOTIF && pendingNotifId != null) { resolve(pendingNotifId, status()); pendingNotifId = null; }
        if (rq == RQ_MEDIA && pendingMediaId != null) {
            final String mid = pendingMediaId; pendingMediaId = null;
            io.execute(() -> { WxWidget.pushMedia(MainActivity.this); try { resolve(mid, status().put("mFiles", MediaNow.filesOn(MainActivity.this))); } catch (Exception ignored) { } });
        }
    }

    /** In-app keyboard (keyboard.js) is showing: Back closes it first; the system IME is hidden as a fallback on old WebViews. */
    private volatile boolean kbOpen = false;


    private boolean runOnUiThreadBool(final java.util.concurrent.Callable<Boolean> job) {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            try { return Boolean.TRUE.equals(job.call()); } catch (Throwable t) { return false; }
        }
        final java.util.concurrent.atomic.AtomicBoolean out = new java.util.concurrent.atomic.AtomicBoolean(false);
        runOnUiThread(new Runnable() { @Override public void run() {
            try { out.set(Boolean.TRUE.equals(job.call())); } catch (Throwable t) {}
        }});
        return out.get();
    }
    class Bridge {
        @android.webkit.JavascriptInterface public void setAppIcon(int id, String until) {
            try { AppIcon.choose(MainActivity.this, id, Long.parseLong(until)); } catch (NumberFormatException ignored) {}
        }

        /**
         * The system's own verdict on the active network (Android probes the internet itself): "validated" = real internet,
         * "nointernet" = connected to a network that has no working internet (or sits behind a captive portal),
         * "none" = no usable network at all, "unknown" = could not tell. Used by the page as a backup when its own web probes fail.
         */
        /**
         * Route call audio between the earpiece and the loudspeaker. Used by the in-app voice call:
         * sets the audio mode to MODE_IN_COMMUNICATION and toggles the speakerphone.
         */
        @JavascriptInterface
        public boolean setSpeaker(final boolean on) {
            return runOnUiThreadBool(new java.util.concurrent.Callable<Boolean>() {
                @Override public Boolean call() {
                    try {
                        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                        if (am == null) return false;
                        am.setMode(on ? AudioManager.MODE_NORMAL : AudioManager.MODE_IN_COMMUNICATION);
                        am.setSpeakerphoneOn(on);
                        return am.isSpeakerphoneOn() == on;
                    } catch (Throwable t) { return false; }
                }
            });
        }

        @JavascriptInterface
        public String netState() {
            try {
                ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
                Network n = cm == null ? null : cm.getActiveNetwork();
                if (n == null) return "none";
                NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                if (nc == null || !nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return "none";
                return nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ? "validated" : "nointernet";
            } catch (Throwable t) { return "unknown"; }
        }
        /** Exit button of the in-app exit dialog. */
        @JavascriptInterface
        public void exitApp() { runOnUiThread(() -> finish()); }
        /** The page went online: download any country flag that is not stored on the phone yet. */
        @JavascriptInterface
        public void flagsSync() { FlagCache.prefetch(MainActivity.this); }
        /** Saves a reciter photo inside the app; answers window.__phSaved(id, ok). */
        @JavascriptInterface
        public void phSave(final String id, final String url) {
            io.execute(() -> {
                boolean ok = false;
                try { ok = RPhotos.save(MainActivity.this, id, url); } catch (Throwable ignored) { }
                final boolean f = ok;
                runOnUiThread(() -> { if (web != null) web.evaluateJavascript("window.__phSaved&&window.__phSaved(" + JSONObject.quote(id) + "," + f + ")", null); });
            });
        }
        /** User font-size setting (80-140 %), applied on top of the system font scale. */
        @JavascriptInterface
        public void textZoom(final int pct) {
            runOnUiThread(() -> {
                if (web == null) return;
                int p = Math.max(80, Math.min(140, pct));
                web.getSettings().setTextZoom(Math.round(Math.min(getResources().getConfiguration().fontScale, 1.3f) * p));
            });
        }
        @JavascriptInterface
        public void tvRect(final int l, final int t, final int r, final int b) { // inline video box (WebView pixels) -> PiP source-rect hint
            runOnUiThread(() -> { tvBox.set(l, t, r, b); pipArm(); });
        }
        /** The page reports its theme background so the status and navigation bars match it. */
        @JavascriptInterface
        public void setBars(final String hex) {
            if (hex == null || !hex.matches("#[0-9a-fA-F]{6}")) return;
            final int color = android.graphics.Color.parseColor(hex);
            runOnUiThread(() -> {
                barColor = color; barsReady = true;
                applyBars();
            });
        }

        /** Device e-mail accounts, so the support form can suggest the user's own address. Read-only; no runtime prompt. */
        @JavascriptInterface
        public String emails() {
            try {
                android.accounts.AccountManager am = android.accounts.AccountManager.get(MainActivity.this);
                android.accounts.Account[] as = am.getAccounts();
                org.json.JSONArray out = new org.json.JSONArray();
                java.util.HashSet<String> seen = new java.util.HashSet<>();
                for (android.accounts.Account a : as) {
                    if (a == null || a.name == null) continue;
                    String n = a.name.trim();
                    if (!n.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}")) continue;
                    if (n.length() > 120) continue;
                    if (!seen.add(n.toLowerCase())) continue;
                    out.put(n);
                }
                return out.toString();
            } catch (Throwable t) { return "[]"; }
        }

        @JavascriptInterface
        public void tvFs(final boolean on) { // full-screen channel: lock landscape; leaving it: back to automatic
            tvFsOn = on;
            runOnUiThread(() -> applyBars());
            runOnUiThread(() -> {
                try { setRequestedOrientation(on ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED); } catch (Exception ignored) { }
            });
        }
        /** Is the phone currently in dark mode? (the "auto" theme follows this) */
        @JavascriptInterface
        public boolean isNight() {
            try {
                return (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                        == android.content.res.Configuration.UI_MODE_NIGHT_YES;
            } catch (Exception e) { return false; }
        }
        @JavascriptInterface
        public boolean isTv() {
            try {
                android.app.UiModeManager um = (android.app.UiModeManager) getSystemService(UI_MODE_SERVICE);
                if (um != null && um.getCurrentModeType() == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION) return true;
            } catch (Exception ignored) { }
            return getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK);
        }
        @JavascriptInterface
        public void tvPlaying(final boolean on) {
            tvOn = on;
            if (on) tvPlay = true; // a channel was just opened
            runOnUiThread(() -> {
                pipArm();
                if (on && !pipWarned && !pipAllowed()) { pipWarned = true; pipToast("الصورة المصغرة مقفولة للتطبيق. فعّلها من زر الصورة المصغرة في المشغّل أو من إعدادات الهاتف"); }
            });
        }
        /** The small-window button in the player: enter picture-in-picture now (or explain why it cannot). */
        @JavascriptInterface
        public void pipEnter() {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT < 26) { pipToast("الصورة المصغرة تحتاج أندرويد 8 أو أحدث"); return; }
                if (!pipAllowed()) { pipToast("فعّل «صورة داخل صورة» للتطبيق ثم ارجع"); pipSettings(); return; }
                try { enterPictureInPictureMode(pipParams()); }
                catch (Throwable t) { pipToast("تعذّر فتح الصورة المصغرة: " + t.getClass().getSimpleName()); }
            });
        }
        /** The page reports pause / play of the channel so the PiP button and auto-enter follow it. */
        @JavascriptInterface
        public void tvState(final boolean playing) {
            if (tvPlay == playing) return;
            tvPlay = playing;
            runOnUiThread(() -> pipArm());
        }
        @JavascriptInterface
        public void kbOpen(final boolean open) {
            kbOpen = open;
            if (open) runOnUiThread(() -> {
                try {
                    android.view.inputmethod.InputMethodManager im = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                    if (im != null && web != null) im.hideSoftInputFromWindow(web.getWindowToken(), 0);
                } catch (Exception ignored) { }
            });
        }

        /** "روضة التلاوة": one command for the native player (play / resume / pause / seek / next / prev / stop / snapshot). */
        @JavascriptInterface
        public void tl(final String json) { runOnUiThread(() -> tilawaCmd(json)); }
        /** Radio page -> native radio player (foreground service). */
        @JavascriptInterface
        public void rd(final String json) { runOnUiThread(() -> radioCmd(json)); }

        /** "مؤقّت النوم": start / extend / cancel / read the native timer (system alarms - works with the screen off). */
        @JavascriptInterface
        public String sleepSet(int minutes, int fadeSec, boolean finishSurah) {
            try { return SleepTimer.start(MainActivity.this, minutes, fadeSec, finishSurah).toString(); } catch (Throwable t) { Diag.log(MainActivity.this, "SLEEP_ERR", "set " + t); return "{}"; }
        }
        @JavascriptInterface
        public String sleepExtend(int minutes) {
            try { return SleepTimer.extend(MainActivity.this, minutes).toString(); } catch (Throwable t) { Diag.log(MainActivity.this, "SLEEP_ERR", "extend " + t); return "{}"; }
        }
        @JavascriptInterface
        public String sleepOpts(int fadeSec, boolean finishSurah) {
            try { return SleepTimer.update(MainActivity.this, fadeSec, finishSurah).toString(); } catch (Throwable t) { Diag.log(MainActivity.this, "SLEEP_ERR", "opts " + t); return "{}"; }
        }
        @JavascriptInterface
        public void sleepCancel() {
            try { SleepTimer.cancel(MainActivity.this); } catch (Throwable t) { Diag.log(MainActivity.this, "SLEEP_ERR", "cancel " + t); }
        }
        @JavascriptInterface
        public String sleepGet() {
            try { return SleepTimer.state(MainActivity.this).toString(); } catch (Throwable t) { return "{}"; }
        }

        /** Is this downloaded clip already copied to the native player's cache? */
        @JavascriptInterface
        public boolean tlHas(String key) { File f = TilawaService.cacheFile(MainActivity.this, key); return f.exists() && f.length() > 30000; }

        /** Receives a downloaded clip from the page in base64 chunks (the clips live in the page's storage, the native player needs a file). */
        @JavascriptInterface
        public boolean tlChunk(String key, int idx, int total, String b64) {
            try {
                File f = TilawaService.cacheFile(MainActivity.this, key), part = new File(f.getPath() + ".part");
                byte[] d = Base64.decode(b64, Base64.DEFAULT);
                try (FileOutputStream o = new FileOutputStream(part, idx > 0)) { o.write(d); }
                if (idx >= total - 1) { f.delete(); if (!part.renameTo(f)) return false; TilawaService.trimCache(MainActivity.this); }
                return true;
            } catch (Exception e) { return false; }
        }

        @JavascriptInterface
        public void tlDrop(String key) {
            if ("*".equals(key)) { File[] fs = new File(getCacheDir(), "tl").listFiles(); if (fs != null) for (File f : fs) f.delete(); }
            else TilawaService.cacheFile(MainActivity.this, key).delete();
        }

        /** Silent mirror of the page data (see Backup). bkGet is read synchronously before the page reads its own storage. */
        @JavascriptInterface
        public String bkGet() { return Backup.read(MainActivity.this); }

        @JavascriptInterface
        public void bkPut(final String json) { io.execute(() -> Backup.write(MainActivity.this, json)); }

        /** Pixel size of a photo picked for the photo-frame widget, "w,h" (empty when unknown). */
        @JavascriptInterface
        public String wxImgDims(String name) {
            try {
                String n = name == null ? "" : name.replaceAll("[^A-Za-z0-9_.-]", "");
                File f = new File(WxStore.imgDir(MainActivity.this), n);
                if (n.isEmpty() || !f.exists()) return "";
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                android.graphics.BitmapFactory.decodeFile(f.getPath(), o);
                return o.outWidth + "," + o.outHeight;
            } catch (Throwable t) { return ""; }
        }

        /** The picked photo as a small JPEG data URL (max 1400px on the long side) so the in-app preview can move / zoom it by itself while a finger is down. */
        @JavascriptInterface
        public String wxImgData(String name) {
            try {
                String n = name == null ? "" : name.replaceAll("[^A-Za-z0-9_.-]", "");
                File f = new File(WxStore.imgDir(MainActivity.this), n);
                if (n.isEmpty() || !f.exists()) return "";
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                android.graphics.BitmapFactory.decodeFile(f.getPath(), o);
                int sample = 1;
                while (o.outWidth / (sample * 2) >= 1400 || o.outHeight / (sample * 2) >= 1400) sample *= 2;
                android.graphics.BitmapFactory.Options o2 = new android.graphics.BitmapFactory.Options();
                o2.inSampleSize = sample;
                android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeFile(f.getPath(), o2);
                if (b == null) return "";
                int m = Math.max(b.getWidth(), b.getHeight());
                if (m > 1400) { float k = 1400f / m; android.graphics.Bitmap t = android.graphics.Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true); if (t != b) { b.recycle(); b = t; } }
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 86, bo);
                b.recycle();
                return "data:image/jpeg;base64," + android.util.Base64.encodeToString(bo.toByteArray(), android.util.Base64.NO_WRAP);
            } catch (Throwable t) { return ""; }
        }

        /** Live preview of a styled widget, drawn by the very same renderer the home-screen widget uses (so what you see is what you get). */
        @JavascriptInterface
        public String wxPreview(String cfgJson, int w, int h) {
            try {
                android.graphics.Bitmap b = WxCollect.render(MainActivity.this, new JSONObject(cfgJson), Math.max(40, Math.min(900, w)), Math.max(40, Math.min(900, h)), true);
                java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
                b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o);
                b.recycle();
                return "data:image/png;base64," + android.util.Base64.encodeToString(o.toByteArray(), android.util.Base64.NO_WRAP);
            } catch (Throwable t) { Diag.log(MainActivity.this, "WX_PREVIEW", String.valueOf(t)); return ""; }
        }

        @JavascriptInterface
        public void call(final String id, final String m, final String json) {
            boolean heavy = "schedule".equals(m) || "cancelAll".equals(m) || "notesSchedule".equals(m) || "notesCancel".equals(m) || "testAdhan".equals(m) || "salawatSet".equals(m) || "salawatTest".equals(m) || "diagGet".equals(m) || "widgetSync".equals(m) || "netApps".equals(m) || "netIcons".equals(m) || "wxSave".equals(m) || "inboxGet".equals(m) || "inboxAdd".equals(m) || "inboxRead".equals(m) || "inboxClear".equals(m) || "wxImgTake".equals(m);
            if (heavy) io.execute(() -> handle(id, m, json)); else runOnUiThread(() -> handle(id, m, json));
        }
    }

    private boolean askedNotif = false;
    private volatile boolean notifAsking = false; // our own POST_NOTIFICATIONS dialog is on screen: a page request waits for it instead of colliding

    /** Android 13+: asks for the notification permission once per install (the page's own onboarding request still works afterwards). */
    private void askNotifPermissionOnce() {
        try {
            if (Build.VERSION.SDK_INT < 33 || askedNotif || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return;
            if (!RafiqFcm.shouldAskNotifPermission(this)) return;
            RafiqFcm.markAskedNotifPermission(this);
            askedNotif = true; notifAsking = true;
            requestPermissions(new String[]{ Manifest.permission.POST_NOTIFICATIONS }, RQ_NOTIF);
        } catch (Throwable t) { notifAsking = false; }
    }

    /** Sends a command from the page to the native Tilawa player (starting it as a foreground service when needed). */
    private void tilawaCmd(String json) {
        try {
            String cmd = new JSONObject(json).optString("cmd");
            if (!TilawaService.alive && !"play".equals(cmd)) { if ("snapshot".equals(cmd)) tlPush(); return; }
            Intent i = new Intent(this, TilawaService.class).setAction(TilawaService.A_APP).putExtra("j", json);
            if ("play".equals(cmd)) {
                if (Build.VERSION.SDK_INT >= 33 && !askedNotif && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    askedNotif = true; // without it the playback still works, but the media notification would stay hidden
                    requestPermissions(new String[]{ Manifest.permission.POST_NOTIFICATIONS }, RQ_NOTIF);
                }
                startForegroundService(i);
            } else startService(i);
        } catch (Exception e) { Diag.log(this, "TILAWA_ERR", "bridge " + e); }
    }

    /** Sends a command from the page to the native radio player (starting it as a foreground service when needed). */
    private void radioCmd(String json) {
        try {
            String cmd = new JSONObject(json).optString("cmd");
            if (!RadioService.alive && !"play".equals(cmd)) { if ("snapshot".equals(cmd)) rdPush(); return; }
            Intent i = new Intent(this, RadioService.class).setAction(RadioService.A_APP).putExtra("j", json);
            if ("play".equals(cmd)) {
                if (Build.VERSION.SDK_INT >= 33 && !askedNotif && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    askedNotif = true;
                    requestPermissions(new String[]{ Manifest.permission.POST_NOTIFICATIONS }, RQ_NOTIF);
                }
                startForegroundService(i);
            } else startService(i);
        } catch (Exception e) { Diag.log(this, "RADIO_ERR", "bridge " + e); }
    }

    private void rdPush() {
        if (web == null || !pageReady) return;
        web.evaluateJavascript("window.__rdEv&&window.__rdEv(" + RadioService.snapshot() + ")", null);
    }

    /** Native radio -> page: connecting / playing / paused (also from the notification) / error. */
    private final RadioService.Listener rdListener = new RadioService.Listener() {
        @Override public void onEvent(final String json) {
            runOnUiThread(new Runnable() { @Override public void run() {
                if (web != null && pageReady) web.evaluateJavascript("window.__rdEv&&window.__rdEv(" + json + ")", null);
            } });
        }
    };

    private void tlPush() {
        if (web == null || !pageReady) return;
        web.evaluateJavascript("window.__tlEv&&window.__tlEv(" + TilawaService.snapshot() + ")", null);
    }

    /** Native player -> page: play/pause/track changes and the position while the app is on screen. */
    private final TilawaService.Listener tlListener = new TilawaService.Listener() {
        @Override public void onEvent(final String json) {
            runOnUiThread(new Runnable() { @Override public void run() {
                if (web != null && pageReady) web.evaluateJavascript("window.__tlEv&&window.__tlEv(" + json + ")", null);
            } });
        }
    };

    private SpeakService.Picker ttsProbe;

    /** Does this phone have a text-to-speech engine with an Arabic voice? Answer: tts = "ok" | "no_ar" | "no_engine". */
    void ttsCheck(final String id) {
        if (ttsProbe != null) ttsProbe.cancel();
        ttsProbe = new SpeakService.Picker(this, new SpeakService.Picker.Cb() {
            @Override public void done(android.speech.tts.TextToSpeech t, String reason) {
                ttsProbe = null;
                if (t != null) { try { t.shutdown(); } catch (Exception ignored) { } }
                JSONObject st = status();
                try { st.put("tts", reason == null ? "ok" : reason); } catch (Exception ignored) { }
                resolve(id, st);
            }
        });
        ttsProbe.start();
    }

    /** Opens the screen where the Arabic voice data of the phone's speech engine is installed (falls back to Google's engine in the store). */
    void ttsInstall() {
        try { startActivity(new Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; } catch (Exception ignored) { }
        try { startActivity(new Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; } catch (Exception ignored) { }
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.tts")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; } catch (Exception ignored) { }
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.tts")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception ignored) { }
    }

    /** Tells the page when the voice starts / stops (and why a manual reading failed). */
    private final SpeakService.StateListener speakListener = new SpeakService.StateListener() {
        @Override public void onState(final boolean speaking, final String error) {
            runOnUiThread(new Runnable() { @Override public void run() {
                if (web != null) web.evaluateJavascript("window.__ttsState&&window.__ttsState(" + speaking + "," + JSONObject.quote(error == null ? "" : error) + ")", null);
            } });
        }
    };

    private void bkReply(String id, String result, String data) {
        JSONObject st = status();
        try { st.put("bk", result); if (data != null) st.put("data", data); } catch (Exception ignored) { }
        resolve(id, st);
    }

    /** The photo sheet answered: hand its images to the WebView field, or fall back to the system picker if it was refused. */
    private void imgResult(int res, Intent data) {
        java.util.ArrayList<String> got = null;
        if (res == RESULT_OK && data != null) got = data.getStringArrayListExtra(ImagePickerActivity.EXTRA_URIS);
        if (pickId != null) {                       // the chat / khatma group / story picker asked for a file
            final String id = pickId;
            if (res == ImagePickerActivity.FALLBACK) { startSystemPick(pickVideo); return; }
            pickId = null;
            if (got == null || got.isEmpty()) { pickReply(id, "", "", null); return; }
            pickHd = data != null && data.getBooleanExtra(ImagePickerActivity.EXTRA_HD, false);
            copyPicked(id, Uri.parse(got.get(0)));
            return;
        }
        if (res == ImagePickerActivity.FALLBACK) { launchSystemPicker(false); return; }
        android.webkit.ValueCallback<Uri[]> cb = fileCb; fileCb = null;
        if (cb == null) return;
        Uri[] r = null;
        if (res == RESULT_OK && data != null) {
            java.util.ArrayList<String> list = data.getStringArrayListExtra(ImagePickerActivity.EXTRA_URIS);
            if (list != null && !list.isEmpty()) {
                r = new Uri[list.size()];
                for (int i = 0; i < list.size(); i++) r[i] = Uri.parse(list.get(i));
            }
        }
        try { cb.onReceiveValue(r); } catch (Exception ignored) { }
    }

    /** The system picker: the Android photo picker where the phone has it, then the gallery app, then any file app. */
    private void launchSystemPicker(boolean wantsVideo) {
        android.webkit.ValueCallback<Uri[]> cb0 = fileCb;
        String mime = wantsVideo ? "*/*" : "image/*";
        Intent pick = new Intent(Intent.ACTION_PICK).setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        Intent get = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime);
        if (wantsVideo) {
            pick.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
            get.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
        }
        Intent photos = new Intent("android.provider.action.PICK_IMAGES");
        if (!wantsVideo) photos.setType("image/*");
        // Google Play services' backport of the system photo picker, for phones older than Android 13
        Intent gms = new Intent("com.google.android.gms.provider.action.PICK_IMAGES");
        if (!wantsVideo) gms.setType("image/*");
        Intent[] tries = Build.VERSION.SDK_INT >= 33
                ? new Intent[]{ photos, pick, get }
                : new Intent[]{ gms, pick, get };
        for (Intent it : tries) {
            try { startActivityForResult(it, RQ_FILE); return; } catch (Exception ignored) { }
        }
        fileCb = null;
        try { cb0.onReceiveValue(null); } catch (Exception ignored) { }
    }

    @Override protected void onActivityResult(int rq, int res, Intent data) {
        super.onActivityResult(rq, res, data);
        if (authChannel != null && authChannel.handleActivityResult(rq, res, data)) return;
        if (rq == RQ_WX_IMG) { wxImgResult(res, data); return; }
        if (rq == RQ_PICK) { pickResult(res, data); return; }
        if (rq == RQ_IMG) { imgResult(res, data); return; }
        if (rq == RQ_FILE) {
            android.webkit.ValueCallback<Uri[]> cb = fileCb; fileCb = null;
            if (cb != null) {
                Uri[] r = (res == RESULT_OK && data != null && data.getData() != null) ? new Uri[]{ data.getData() } : null;
                if (cameraUri != null) {
                    if (res == RESULT_OK) r = new Uri[]{ cameraUri };
                    else try { getContentResolver().delete(cameraUri, null, null); } catch (Exception ignored) { }
                    cameraUri = null;
                }
                try { cb.onReceiveValue(r); } catch (Exception ignored) { }
            }
            return;
        }
        if (rq != RQ_BK_OUT && rq != RQ_BK_IN) return;
        final String id = bkId, out = bkOutData; bkId = null; bkOutData = null;
        if (id == null) return;
        if (res != RESULT_OK || data == null || data.getData() == null) { bkReply(id, "cancel", null); return; }
        final Uri u = data.getData();
        final boolean writing = rq == RQ_BK_OUT;
        io.execute(() -> {
            try {
                if (writing) {
                    try (java.io.OutputStream o = getContentResolver().openOutputStream(u, "wt")) {
                        if (o == null) throw new java.io.IOException("no stream");
                        o.write((out == null ? "" : out).getBytes("UTF-8"));
                    }
                    bkReply(id, "ok", null);
                } else {
                    java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
                    try (InputStream in = getContentResolver().openInputStream(u)) {
                        if (in == null) throw new java.io.IOException("no stream");
                        byte[] buf = new byte[16384]; int n;
                        while ((n = in.read(buf)) > 0) { b.write(buf, 0, n); if (b.size() > 8 * 1024 * 1024) throw new java.io.IOException("too big"); }
                    }
                    bkReply(id, "ok", b.toString("UTF-8"));
                }
            } catch (Exception e) { Diag.log(MainActivity.this, "BK_ERR", (writing ? "export " : "import ") + e); bkReply(id, "fail", null); }
        });
    }

    private File pickDir() {
        File d = new File(getCacheDir(), "picked");
        if (!d.isDirectory()) d.mkdirs();
        return d;
    }

    private void startPick(String id, boolean video) {
        if (pickId != null) pickReply(pickId, "", "", null);
        pickId = id;
        pickVideo = video;
        // the app's own sheet, used by the chat, the khatma group and the story as well as the profile photo
        try { startActivityForResult(ImagePickerActivity.intent(this, false, video), RQ_IMG); return; } catch (Exception ignored) { }
        startSystemPick(video);
    }

    /** The system pickers, used only when the app's own sheet cannot open (photo permission refused). */
    private void startSystemPick(boolean video) {
        java.util.List<Intent> tries = new java.util.ArrayList<Intent>();
        if (Build.VERSION.SDK_INT >= 33) { // the system photo picker: without a type it lists photos and videos together
            Intent photos = new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES);
            if (!video) photos.setType("image/*");
            tries.add(photos);
        }
        if (!video) tries.add(new Intent(Intent.ACTION_PICK).setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*"));
        for (String action : new String[]{ Intent.ACTION_GET_CONTENT, Intent.ACTION_OPEN_DOCUMENT }) {
            Intent it = new Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType(video ? "*/*" : "image/*");
            if (video) it.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{ "image/*", "video/*" });
            tries.add(it);
        }
        for (Intent it : tries) {
            try { startActivityForResult(it, RQ_PICK); return; } catch (Exception ignored) { }
        }
        String pid = pickId; pickId = null;
        if (pid != null) pickReply(pid, "", "", "open");
    }

    private void pickReply(String id, String file, String mime, String err) { pickReply(id, file, mime, err, 0); }

    private void pickReply(String id, String file, String mime, String err, int hd) {
        try {
            JSONObject o = status().put("pickFile", file).put("pickMime", mime).put("pickHd", hd);
            if (err != null) o.put("pickErr", err);
            resolve(id, o);
        } catch (Exception ignored) { }
    }

    private void pickResult(int res, Intent data) {
        final String id = pickId; pickId = null;
        if (id == null) return;
        if (res != RESULT_OK || data == null || data.getData() == null) { pickReply(id, "", "", null); return; }
        pickHd = false;
        copyPicked(id, data.getData());
    }

    /** Copies the chosen photo or clip into the pick folder and answers the page with its name and type. */
    private void copyPicked(final String id, final Uri u) {
        io.execute(() -> {
            try {
                File dir = pickDir();
                File[] old = dir.listFiles();
                if (old != null) for (File f : old) f.delete();
                String type = getContentResolver().getType(u);
                String stamp = "p" + System.currentTimeMillis();
                if (pickHd && type != null && type.startsWith("image/")) {
                    // HD: the original bytes, straight across, so nothing re-compresses the photo on the way to the server
                    String ext = type.contains("png") ? ".png" : type.contains("webp") ? ".webp" : type.contains("heic") ? ".heic" : type.contains("heif") ? ".heif" : ".jpg";
                    File out = new File(dir, stamp + ext);
                    long total = 0;
                    try (InputStream in = getContentResolver().openInputStream(u); java.io.FileOutputStream o = new java.io.FileOutputStream(out)) {
                        byte[] buf = new byte[65536]; int n;
                        while ((n = in.read(buf)) > 0) {
                            total += n;
                            if (total > PICK_IMAGE_MAX) { out.delete(); pickReply(id, "", "", "big"); return; }
                            o.write(buf, 0, n);
                        }
                    }
                    pickReply(id, out.getName(), type, null, 1);
                    return;
                }
                if (type != null && type.startsWith("video/")) {
                    String ext = type.contains("webm") ? ".webm" : type.contains("3gp") ? ".3gp" : ".mp4";
                    File out = new File(dir, stamp + ext);
                    long total = 0;
                    try (InputStream in = getContentResolver().openInputStream(u); java.io.FileOutputStream o = new java.io.FileOutputStream(out)) {
                        byte[] buf = new byte[65536]; int n;
                        while ((n = in.read(buf)) > 0) {
                            total += n;
                            if (total > PICK_VIDEO_MAX) { out.delete(); pickReply(id, "", "", "big"); return; }
                            o.write(buf, 0, n);
                        }
                    }
                    pickReply(id, out.getName(), type, null);
                    return;
                }
                android.graphics.Bitmap bm = decodePicked(u);
                File out = new File(dir, stamp + ".jpg");
                try (java.io.FileOutputStream o = new java.io.FileOutputStream(out)) { bm.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, o); }
                bm.recycle();
                pickReply(id, out.getName(), "image/jpeg", null);
            } catch (Throwable t) { Diag.log(MainActivity.this, "PICK", String.valueOf(t)); pickReply(id, "", "", "read"); }
        });
    }

    /** Any photo the phone can show (HEIC included), upright and at most about 2400px, so the page can always display it. */
    private android.graphics.Bitmap decodePicked(Uri u) throws Exception {
        final int max = 2400;
        if (Build.VERSION.SDK_INT >= 28) {
            return android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(getContentResolver(), u), (d, info, src) -> {
                d.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
                int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                float k = Math.min(1f, max / (float) Math.max(w, h));
                if (k < 1f) d.setTargetSize(Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)));
            });
        }
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(u)) { android.graphics.BitmapFactory.decodeStream(in, null, o); }
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > max) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        try (InputStream in = getContentResolver().openInputStream(u)) {
            android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeStream(in, null, o);
            if (bm == null) throw new java.io.IOException("not an image");
            return bm;
        }
    }

    /** Opens the phone's gallery / photo picker directly (not the Files app). */
    private void pickWxImage() {
        getSharedPreferences(WX_PREFS, 0).edit().putLong("t", System.currentTimeMillis()).remove("img").apply();
        Intent[] tries;
        Intent pick = new Intent(Intent.ACTION_PICK).setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        Intent get = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        Intent doc = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        if (Build.VERSION.SDK_INT >= 33) tries = new Intent[]{ new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES), pick, get, doc };
        else tries = new Intent[]{ pick, get, doc };
        for (Intent it : tries) {
            try { startActivityForResult(it, RQ_WX_IMG); return; } catch (Exception ignored) { }
        }
        // nothing could open: answer "no photo" so the page is not left waiting
        final String id = wxImgId; wxImgId = null;
        getSharedPreferences(WX_PREFS, 0).edit().clear().apply();
        if (id != null) { try { resolve(id, status().put("wxImg", "")); } catch (Exception ignored) { } }
    }

    /** Photo-frame widget: copies the picked picture (scaled down) into the app's private folder and answers with its file name.
     *  The file name is also kept in preferences, so if the app was killed while the gallery was open the page can still pick it up. */
    private void wxImgResult(int res, Intent data) {
        final String id = wxImgId; wxImgId = null;
        final android.content.SharedPreferences sp = getSharedPreferences(WX_PREFS, 0);
        if (res != RESULT_OK || data == null || data.getData() == null) {
            sp.edit().remove("t").remove("img").apply();
            if (id != null) { try { resolve(id, status().put("wxImg", "")); } catch (Exception ignored) { } }
            return;
        }
        final Uri u = data.getData();
        wxBusy = true;
        io.execute(() -> {
            String name = "";
            try {
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                try (InputStream in = getContentResolver().openInputStream(u)) { android.graphics.BitmapFactory.decodeStream(in, null, o); }
                int sample = 1;
                while (o.outWidth / (sample * 2) >= 1280 && o.outHeight / (sample * 2) >= 1280) sample *= 2;
                android.graphics.BitmapFactory.Options o2 = new android.graphics.BitmapFactory.Options();
                o2.inSampleSize = sample;
                android.graphics.Bitmap bm;
                try (InputStream in = getContentResolver().openInputStream(u)) { bm = android.graphics.BitmapFactory.decodeStream(in, null, o2); }
                if (bm != null) {
                    String n = "img_" + System.currentTimeMillis() + ".jpg";
                    try (java.io.FileOutputStream f = new java.io.FileOutputStream(new File(WxStore.imgDir(this), n))) { bm.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, f); }
                    name = n;
                }
            } catch (Throwable t) { Diag.log(this, "WX_IMG", String.valueOf(t)); }
            sp.edit().putString("img", name).apply();
            wxBusy = false;
            if (id != null) { try { resolve(id, status().put("wxImg", name)); } catch (Exception ignored) { } }
        });
    }

    /** Starts the recitation coach's recognizer (the microphone permission is already granted). */
    void recStartNow(String lang) {
        if (rec == null) rec = new Reciter(this, js -> runOnUiThread(() -> { if (web != null) web.evaluateJavascript(js, null); }));
        rec.start(lang == null || lang.isEmpty() ? "ar-SA" : lang);
    }

    void resolve(String id, JSONObject o) {
        final String js = "window.__nb(" + JSONObject.quote(id) + "," + o + ")";
        runOnUiThread(() -> { if (web != null) web.evaluateJavascript(js, null); });
    }

    void handle(String id, String m, String json) {
        JSONObject extra = null; // extra fields merged into the reply (diagnostics)
        try {
            JSONObject a = new JSONObject(json == null || json.isEmpty() ? "{}" : json);
            switch (m) {
                case "schedule":
                    AdhanScheduler.saveAdhan(this, a.optJSONArray("items") == null ? new JSONArray() : a.optJSONArray("items"));
                    AdhanScheduler.saveTimes(this, a.optJSONArray("times"));
                    AdhanScheduler.scheduleNext(this); break;
                case "cancelAll":
                    AdhanScheduler.saveAdhan(this, new JSONArray()); AdhanScheduler.scheduleNext(this); break;
                case "notesSchedule":
                    if (a.optJSONArray("items") != null) AdhanScheduler.notesSchedule(this, a.getJSONArray("items"));
                    AdhanScheduler.scheduleNext(this); break;
                case "notesCancel":
                    if (a.optJSONArray("ids") != null) AdhanScheduler.notesCancel(this, a.getJSONArray("ids"));
                    AdhanScheduler.scheduleNext(this); break;
                case "requestNotifPermission":
                    if (notifAsking) { pendingNotifId = id; return; } // answered from onRequestPermissionsResult
                    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        pendingNotifId = id; requestPermissions(new String[]{ Manifest.permission.POST_NOTIFICATIONS }, RQ_NOTIF); return;
                    }
                    break;
                case "openExactAlarmSettings":
                    if (Build.VERSION.SDK_INT >= 31) startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
                    break;
                case "openBatterySettings": {
                    boolean done = false;
                    if (Build.VERSION.SDK_INT >= 23 && !((PowerManager) getSystemService(Context.POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName())) {
                        try { startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))); done = true; } catch (Exception ignored) { }
                    }
                    if (!done) startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                    break;
                }
                case "openAutoRevokeSettings":
                    if (Build.VERSION.SDK_INT >= 30) { // Android 11+: "remove permissions / pause app activity if unused" also cancels the alarms
                        try { startActivity(new Intent(Intent.ACTION_AUTO_REVOKE_PERMISSIONS, Uri.parse("package:" + getPackageName()))); break; } catch (Exception ignored) { }
                    }
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); break;
                case "mediaVolSet": { // user dragged the player's volume slider: set the media volume (0..1) like the phone's own buttons
                    AudioManager am2 = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                    double v = Math.max(0, Math.min(1, a.optDouble("v", 0)));
                    am2.setStreamVolume(AudioManager.STREAM_MUSIC, (int) Math.round(v * am2.getStreamMaxVolume(AudioManager.STREAM_MUSIC)), 0);
                    break;
                }
                case "stopAdhan":
                    AdhanService.stopNow(this); break; // stops the current playback only, never the schedule
                case "diagGet":
                    extra = diagJson(); break;
                case "diagClear":
                    Diag.clear(this); break;
                case "testAdhan":
                    testAdhan(a); break;
                case "salawatSet":
                    AdhanScheduler.setSalawat(this, a.optBoolean("on", true));
                    AdhanScheduler.setSalawatTimes(this, a.optJSONArray("times"));
                    AdhanScheduler.scheduleNext(this); break;
                case "silenceSet": // silence the phone while praying: the quiet windows + mode from the page
                    PrayerSilence.set(this, a.optBoolean("on", false), a.optString("mode", PrayerSilence.MODE_DND), a.optJSONArray("items"));
                    extra = PrayerSilence.status(this); break;
                case "silenceStatus":
                    extra = PrayerSilence.status(this); break;
                case "silenceAccess": // the system screen where "Do not disturb access" is switched on for this app
                    try { startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); } catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
                    extra = PrayerSilence.status(this); break;
                case "salawatTest":
                    salawatTest(); break;
                case "httpPost":
                    httpPost(id, a.optString("url"), a.optString("body")); return;
                case "timeSync":
                    new Thread(() -> { boolean tsOk = TrueTime.sync(this); JSONObject tsSt = status(); try { tsSt.put("syncOk", tsOk); } catch (Exception ignored) { } resolve(id, tsSt); }).start(); return; // own thread: network can be slow; the reply carries the new clockOffset and whether the sync worked
                case "speakSet":
                    SpeakService.setPrefs(this, a.optBoolean("on", true), a.optInt("vol", 80));
                    if (a.optBoolean("on", true)) AdhkarAudio.prefetch(getApplicationContext()); // reciter clips of the morning/evening adhkar notification, downloaded once
                    break;
                case "speak":
                    break; // reading text aloud with the synthetic voice was removed (only the pre-adhan alert is spoken)
                case "speakStop":
                    SpeakService.stopNow(this); break;
                case "adkAudio": { // state of the reciter clips of the adhkar notifications; {get:true} downloads the missing ones first
                    final boolean get = a.optBoolean("get", false);
                    new Thread(() -> {
                        int[] cn = get ? AdhkarAudio.prefetchSync(this) : AdhkarAudio.counts(this);
                        JSONObject st = status();
                        try { st.put("have", cn[0]).put("total", cn[1]).put("err", AdhkarAudio.lastError()); } catch (Exception ignored) { }
                        resolve(id, st);
                    }).start();
                    return;
                }
                case "secure": { // keep the app's private screens (profile photos, image viewer) out of screenshots and screen recordings
                    final boolean on = a.optBoolean("on", false);
                    runOnUiThread(() -> {
                        if (on) getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
                        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
                    });
                    break;
                }
                case "ttsCheck":
                    ttsCheck(id); return; // answered later, when the voice engines were probed
                case "ttsInstall":
                    ttsInstall(); break;
                case "openAppSettings":
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); break;
                case "openOverlaySettings":
                    startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); break;
                case "openFullScreenSettings":
                    if (Build.VERSION.SDK_INT >= 34) startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName())));
                    else startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
                    break;
                case "adDownload": { // extra muezzins: downloaded natively (no CORS), saved in the app's private files, progress goes to the page
                    final String adId = a.optString("id");
                    JSONArray ua = a.optJSONArray("urls");
                    final String[] urls = new String[ua == null ? 0 : ua.length()];
                    for (int i = 0; i < urls.length; i++) urls[i] = ua.optString(i);
                    final String rid = id;
                    new Thread(() -> {
                        boolean ok = AdhanFiles.download(MainActivity.this, adId, urls, pct -> runOnUiThread(() -> {
                            if (web != null) web.evaluateJavascript("window.__adp&&window.__adp(" + JSONObject.quote(adId) + "," + pct + ")", null);
                        }));
                        JSONObject st2 = status();
                        try { st2.put("adOk", ok); st2.put("adId", adId); } catch (Exception ignored) { }
                        resolve(rid, st2);
                    }).start();
                    return;
                }
                case "downloadUpdate":
                    startUpdate(); break;
                case "shareImage": {
                    byte[] png = Base64.decode(a.optString("data"), Base64.DEFAULT);
                    File dir = new File(getCacheDir(), "shared"); dir.mkdirs();
                    File[] old = dir.listFiles(); if (old != null) for (File o : old) { if (System.currentTimeMillis() - o.lastModified() > 3600000L) o.delete(); }
                    File f = new File(dir, "ayah_" + System.currentTimeMillis() + ".png");
                    FileOutputStream fo = new FileOutputStream(f); fo.write(png); fo.close();
                    Uri u = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
                    Intent si = new Intent(Intent.ACTION_SEND);
                    si.setType("image/png");
                    si.putExtra(Intent.EXTRA_STREAM, u);
                    String cap = a.optString("text", "");
                    if (!cap.isEmpty()) si.putExtra(Intent.EXTRA_TEXT, cap);
                    si.setClipData(ClipData.newRawUri("", u));
                    si.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    Intent ch = Intent.createChooser(si, a.optString("title", "مشاركة الآية"));
                    ch.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(ch);
                    break;
                }
                case "saveImage": { // حفظ صورة الآية في معرض الصور (Pictures/Rafiq)
                    if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{ Manifest.permission.WRITE_EXTERNAL_STORAGE }, 4711);
                        android.widget.Toast.makeText(this, "اسمح بالتخزين ثم اضغط «حفظ» مرة تانية", android.widget.Toast.LENGTH_LONG).show();
                        break;
                    }
                    boolean saved = false;
                    try {
                        byte[] img = Base64.decode(a.optString("data"), Base64.DEFAULT);
                        android.content.ContentValues v = new android.content.ContentValues();
                        v.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "rafiq_" + System.currentTimeMillis() + ".png");
                        v.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png");
                        if (Build.VERSION.SDK_INT >= 29) v.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Rafiq");
                        Uri dst = getContentResolver().insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                        try (java.io.OutputStream os = getContentResolver().openOutputStream(dst)) { os.write(img); }
                        saved = true;
                    } catch (Exception e) { Diag.log(this, "SAVEIMG_ERR", String.valueOf(e)); }
                    android.widget.Toast.makeText(this, saved ? "تم حفظ الصورة في المعرض" : "تعذّر حفظ الصورة", android.widget.Toast.LENGTH_SHORT).show();
                    break;
                }
                case "shareText":
                case "shareAudio": {
                    String t = a.optString("text", "");
                    String url = a.optString("url", "");
                    if (!url.isEmpty()) t = t.isEmpty() ? url : (t + "\n" + url);
                    Intent si = new Intent(Intent.ACTION_SEND);
                    si.setType("text/plain");
                    si.putExtra(Intent.EXTRA_TEXT, t);
                    startActivity(Intent.createChooser(si, "مشاركة"));
                    break;
                }
                case "inboxAdd":
                    Inbox.add(this, a.optString("title"), a.optString("body"), a.optString("kind", "info")); extra = Inbox.json(this); break;
                case "inboxGet":
                    extra = Inbox.json(this); break;
                case "inboxRead":
                    Inbox.markAllRead(this); extra = Inbox.json(this); break;
                case "inboxClear":
                    Inbox.clear(this); extra = Inbox.json(this); break;
                case "widgetSync":
                    WidgetData.save(this, a); WidgetUpdater.afterSync(this); WxNotify.arm(this); break;
                case "widgetPull":
                    extra = WidgetData.pull(this); break;
                case "bkExport": { // user-visible backup file: the system file picker (no storage permission needed)
                    bkId = id; bkOutData = a.optString("data");
                    Intent it = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("application/json").putExtra(Intent.EXTRA_TITLE, a.optString("name", "rafiq-backup.json"));
                    startActivityForResult(it, RQ_BK_OUT);
                    return; // answered from onActivityResult
                }
                case "bkDrive": { // «حفظ في Google Drive»: نكتب النسخة كملف مؤقت ونفتح شاشة الحفظ في تطبيق Drive مباشرة
                    String nm = a.optString("name", "rafiq-backup.json").replaceAll("[^A-Za-z0-9._-]", "_");
                    if (nm.isEmpty()) nm = "rafiq-backup.json";
                    File dd = new File(getCacheDir(), "shared"); dd.mkdirs();
                    File bf = new File(dd, nm);
                    try (FileOutputStream bo = new FileOutputStream(bf)) { bo.write(a.optString("data").getBytes("UTF-8")); }
                    Uri bu = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", bf);
                    Intent di = new Intent(Intent.ACTION_SEND).setType("application/json").setPackage("com.google.android.apps.docs");
                    di.putExtra(Intent.EXTRA_STREAM, bu).putExtra(Intent.EXTRA_SUBJECT, nm);
                    di.setClipData(ClipData.newRawUri("", bu));
                    di.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    String dr = "ok";
                    try { startActivity(di); } catch (Exception e) { dr = "nodrive"; }
                    extra = new JSONObject().put("bkDrive", dr); break;
                }
                case "bkImport": {
                    bkId = id;
                    Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                    startActivityForResult(it, RQ_BK_IN);
                    return;
                }
                case "widgetPin":
                    extra = WidgetUpdater.pin(this, a.optString("type")); break;
                case "wxPin": {
                    JSONObject cf = a.optJSONObject("cfg");
                    extra = new JSONObject().put("pin", cf == null ? "error" : WxWidget.pin(this, cf)); break;
                }
                case "wxSave": {
                    int wid = a.optInt("id");
                    JSONObject cf = a.optJSONObject("cfg");
                    if (wid > 0 && cf != null) { WxStore.put(this, wid, cf); WxWidget.push(this, android.appwidget.AppWidgetManager.getInstance(this), wid); WxWidget.scheduleTick(this); }
                    break;
                }
                case "wxList": {
                    org.json.JSONArray arr = new org.json.JSONArray();
                    for (int wid : WxStore.liveIds(this)) { JSONObject cf = WxStore.cfg(this, wid); if (cf != null) arr.put(new JSONObject().put("id", wid).put("cfg", cf)); }
                    extra = new JSONObject().put("wx", arr); break;
                }
                case "mediaStatus":
                    extra = MediaNow.status(this); break;
                case "mediaAccess": // opens the system screen where the user switches the notification access on for this app
                    try { startActivity(MediaNow.accessIntent(this)); } catch (Exception e) { startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
                    extra = MediaNow.status(this); break;
                case "mediaFiles": // asks for the audio + video files permission (covers of songs, thumbnails of videos stored on the phone)
                    if (MediaNow.filesOn(this)) { extra = MediaNow.status(this); break; }
                    pendingMediaId = id;
                    requestPermissions(MediaNow.filesPerms(), RQ_MEDIA);
                    return; // answered from onRequestPermissionsResult
                case "netStatus": // «حارس النت»
                    extra = NetUsage.status(this); break;
                case "netAccess": // the system screen where "Usage access" is switched on for this app
                    try { startActivity(NetUsage.accessIntent(this)); } catch (Exception e) { startActivity(new Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
                    extra = NetUsage.status(this); break;
                case "netVpn": // Android's one-time "connection request" that lets the app block other apps
                    startActivity(new Intent(this, NetConsentActivity.class));
                    extra = NetUsage.status(this); break;
                case "netIcons":
                    extra = NetUsage.iconsJson(this, a.optJSONArray("pk")); break;
                case "netApps":
                    extra = NetUsage.appsJson(this, a.optString("per", "day"), a.optString("net", "all")); break;
                case "netBlock": {
                    String nbPkg = a.optString("pkg");
                    boolean nbOn = a.optBoolean("on");
                    extra = NetUsage.status(this);
                    if (nbOn && !NetBlock.vpnReady(this)) { startActivity(new Intent(this, NetConsentActivity.class).putExtra("pkg", nbPkg)); extra.put("needVpn", true); break; }
                    NetBlock.set(this, nbPkg, nbOn); NetBlock.apply(this); NetUsage.invalidate(); WxWidget.pushAll(this);
                    extra = NetUsage.status(this); break;
                }
                case "voiceRec": {
                    final boolean en = a.optBoolean("en");
                    runOnUiThread(() -> VoiceRecorder.show(this, pickDir(), en, a.optString("sf"), a.optString("tx"), a.optString("gr"), (file, ms, error) -> {
                        try {
                            JSONObject o = status().put("voiceFile", file == null ? "" : file.getName()).put("voiceMs", ms);
                            if (error != null) o.put("voiceErr", error);
                            resolve(id, o);
                        } catch (Exception ignored) { }
                    }));
                    return; // answered when the recorder panel closes
                }
                case "channelPrefs": {
                    android.content.SharedPreferences cp = RafiqFcm.prefs(this);
                    if (a.has("notify")) {
                        boolean on = a.optBoolean("notify");
                        cp.edit().putBoolean("ch_notify", on).apply();
                        if (RafiqFcm.firebaseReady(this)) {
                            com.google.firebase.messaging.FirebaseMessaging fm = com.google.firebase.messaging.FirebaseMessaging.getInstance();
                            if (on) fm.subscribeToTopic("channel"); else fm.unsubscribeFromTopic("channel");
                        }
                    }
                    if (a.has("bubble")) {
                        cp.edit().putBoolean("ch_bubble", a.optBoolean("bubble")).apply();
                        if (a.optBoolean("bubble") && !android.provider.Settings.canDrawOverlays(this))
                            startActivity(new android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    android.net.Uri.parse("package:" + getPackageName())));
                    }
                    extra = new JSONObject().put("chNotify", cp.getBoolean("ch_notify", true))
                            .put("chBubble", cp.getBoolean("ch_bubble", true) && android.provider.Settings.canDrawOverlays(this));
                    break;
                }
                case "voiceStart":
                    extra = new JSONObject().put("started", VoiceRecorder.holdStart(this, pickDir())); break;
                case "voiceStop":
                    VoiceRecorder.holdStop(a.optBoolean("send"), (file, ms, error) -> {
                        try {
                            JSONObject o = status().put("voiceFile", file == null ? "" : file.getName()).put("voiceMs", ms);
                            if (error != null) o.put("voiceErr", error);
                            resolve(id, o);
                        } catch (Exception ignored) { }
                    });
                    return;
                case "pickMedia": // chat / profile photos and videos: copied natively, like the photo widget
                    startPick(id, a.optBoolean("video"));
                    return; // answered from onActivityResult
                case "perm": {
                    String[] need = "camera".equals(a.optString("name"))
                            ? new String[]{ Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO }
                            : new String[]{ Manifest.permission.RECORD_AUDIO };
                    java.util.List<String> missing = new java.util.ArrayList<String>();
                    for (String p : need) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) missing.add(p);
                    if (missing.isEmpty()) { extra = new JSONObject().put("perm", "ok"); break; }
                    permId = id;
                    requestPermissions(missing.toArray(new String[0]), RQ_PERM);
                    return; // answered from onRequestPermissionsResult
                }
                case "wxImg": {
                    wxImgId = id;
                    pickWxImage();
                    return; // answered from onActivityResult
                }
                case "wxImgTake": { // the photo picked before the app was recreated (empty when none); also clears the "picking" mark
                    long end = System.currentTimeMillis() + 8000;
                    while (wxBusy && System.currentTimeMillis() < end) Thread.sleep(100);
                    android.content.SharedPreferences sp = getSharedPreferences(WX_PREFS, 0);
                    String n = sp.getString("img", "");
                    sp.edit().clear().apply();
                    extra = new JSONObject().put("wxImg", n == null ? "" : n); break;
                }
                case "recAvail":
                    extra = new JSONObject().put("recAvail", Reciter.available(this)); break;
                case "recStart":
                    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        if (recAsking) return;
                        recAsking = true; pendingRecLang = a.optString("lang", "ar-SA");
                        requestPermissions(new String[]{ Manifest.permission.RECORD_AUDIO }, RQ_REC);
                        return; // the page hears the answer as a "perm" / "ready" event
                    }
                    recStartNow(a.optString("lang", "ar-SA")); break;
                case "recStop":
                    if (rec != null) rec.stop(); break;
                default: break; // "status"
            }
        } catch (Exception e) { Diag.log(this, "BRIDGE_ERR", m + ": " + e); if ("shareImage".equals(m)) android.widget.Toast.makeText(this, "تعذّرت مشاركة الصورة", android.widget.Toast.LENGTH_LONG).show(); }
        JSONObject st = status();
        if (extra != null) {
            try { java.util.Iterator<String> it = extra.keys(); while (it.hasNext()) { String k = it.next(); st.put(k, extra.get(k)); } }
            catch (Exception ignored) { }
        }
        resolve(id, st);
    }

    /** Schedules a real alarm 60 s from now that travels the exact production path (alarm -> receiver -> service -> sound -> screen). */
    /** One-shot salawat test (10 s) through the real path: alarm -> receiver -> service -> sound. */
    void salawatTest() throws Exception {
        long at = System.currentTimeMillis() + 10000L;
        JSONObject it = new JSONObject();
        it.put("id", 1900000000 + (int) ((at / 1000) % 1000000));
        it.put("key", "test-sal-" + at);
        it.put("at", at);
        it.put("title", "الصلاة على النبي ﷺ");
        it.put("body", "اللهم صلِّ على محمد وعلى آل محمد");
        it.put("sound", "salawat");
        it.put("play", true).put("notif", true).put("ch", "salawat");
        AdhanScheduler.testSchedule(this, it);
        Diag.log(this, "TEST", "salawat test scheduled in 10 s");
        AdhanScheduler.scheduleNext(this);
    }

    void testAdhan(JSONObject a) throws Exception {
        long at = System.currentTimeMillis() + 60000L;
        int pi = a.optInt("pi", 2);
        JSONObject it = new JSONObject();
        it.put("id", 1900000000 + (int) ((at / 1000) % 1000000));
        it.put("key", "test-" + at);
        it.put("at", at);
        it.put("pi", pi);
        it.put("title", a.optString("title", "الأذان"));
        it.put("body", a.optString("body", "تجربة الأذان"));
        it.put("sound", a.optString("sound", pi == 0 ? "adhan_fajr" : "adhan_regular"));
        it.put("play", true).put("notif", true).put("ch", a.optString("ch", "adhan")); // "iqama" = test of the iqama clip
        AdhanScheduler.testSchedule(this, it);
        Diag.log(this, "TEST", "test adhan scheduled in 60 s (pi=" + pi + ")");
        AdhanScheduler.scheduleNext(this);
    }

    JSONObject diagJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("log", Diag.read(this));
            JSONObject ai = AdhanScheduler.armedInfo(this);
            o.put("armedId", ai.optInt("armedId", -1));
            o.put("armedAt", ai.optLong("armedAt", 0));
            o.put("pendingExists", ai.optBoolean("pendingExists", false));
            o.put("items", AdhanScheduler.read(this, AdhanScheduler.K_LIST).length());
            o.put("device", Build.MANUFACTURER + " " + Build.MODEL + " / Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        } catch (Exception ignored) { }
        return o;
    }

    JSONObject status() {
        JSONObject o = new JSONObject();
        try {
            o.put("native", true);
            o.put("clockOffset", TrueTime.offset(this)); // real time - phone clock (ms); the page uses it for the prayer day and countdown
            o.put("clockSynced", TrueTime.hasSync(this));
            // time-status screen: when the last sync was, how far the phone clock is from the network time, and which clock the adhan follows now
            o.put("clockSyncedAt", TrueTime.lastSync(this));
            o.put("clockOnline", TrueTime.isOnline(this));
            o.put("clockUsingNet", TrueTime.usingNetwork(this));
            Long clockDiff = TrueTime.stored(this);
            if (clockDiff != null) o.put("clockDiff", (long) clockDiff);
            o.put("versionName", versionName());
            o.put("notif", NotificationManagerCompat.from(this).areNotificationsEnabled());
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            o.put("exact", Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms());
            o.put("battery", ((PowerManager) getSystemService(Context.POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName()));
            o.put("armed", AdhanScheduler.prefs(this).getInt(AdhanScheduler.K_ARMED, -1) >= 0);
            AudioManager au = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            o.put("mediaVol", au.getStreamVolume(AudioManager.STREAM_MUSIC));
            o.put("mediaVolMax", au.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            o.put("mediaMuted", au.isStreamMute(AudioManager.STREAM_MUSIC));
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            o.put("fullScreen", Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent());
            o.put("overlay", Settings.canDrawOverlays(this));
            o.put("adDl", AdhanFiles.list(this)); // downloaded extra adhans that are really on disk
            o.put("autoRevokeOk", Build.VERSION.SDK_INT < 30 || getPackageManager().isAutoRevokeWhitelisted());
        } catch (Exception ignored) { }
        return o;
    }

    /** The page is laid out between the status bar and the navigation buttons; the system resizes it for the keyboard. */
    private void setupBars() {
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(), true);
    }

    private int barColor = 0xFF0C1411;
    private boolean videoFs; // a video is playing full screen

    /** Status and navigation bars: visible and in the app theme colour; hidden only while a video is full screen. */
    private void applyBars() {
        android.view.Window w = getWindow();
        androidx.core.view.WindowInsetsControllerCompat c = androidx.core.view.WindowCompat.getInsetsController(w, w.getDecorView());
        if (videoFs || tvFsOn) {
            c.setSystemBarsBehavior(androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            c.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars());
            return;
        }
        c.show(androidx.core.view.WindowInsetsCompat.Type.systemBars());
        // the intro screen is green until the page reports its theme colour
        int color = barsReady ? barColor : 0xFF1F6B4D;
        w.setStatusBarColor(color);
        w.setNavigationBarColor(color);
        boolean light = androidx.core.graphics.ColorUtils.calculateLuminance(color) > 0.5;
        c.setAppearanceLightStatusBars(light);
        c.setAppearanceLightNavigationBars(light);
    }
    private boolean barsReady;

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) applyBars();
    }

    String versionName() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return v == null ? "" : v;
        } catch (Exception e) { return ""; }
    }

    /** Calls window.__upd.<call> in the web UI (progress / permission / error states of the update dialog). */
    void upd(final String call) {
        runOnUiThread(() -> { if (web != null) web.evaluateJavascript("window.__upd&&window.__upd." + call, null); });
    }

    /** update.json "releasedAt": ISO-8601 (2026-12-29T21:00:00Z) or epoch seconds/millis. 0 when absent/unparseable. */
    static long releasedAtMillis(String s) {
        if (s == null) return 0L;
        s = s.trim();
        if (s.isEmpty()) return 0L;
        try {
            if (s.matches("\\d{9,}")) {
                long n = Long.parseLong(s);
                return n < 100000000000L ? n * 1000L : n;
            }
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US);
            f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            if (s.length() > 19) s = s.substring(0, 19);
            return f.parse(s).getTime();
        } catch (Exception e) { return 0L; }
    }

    /** Checks update.json once per page load. Shows the dialog only when a newer, installable version exists. */
    void checkForUpdate() {
        if (!checking.compareAndSet(false, true)) return;
        new Thread(() -> {
            try {
                android.content.SharedPreferences up = getSharedPreferences("update_prefs", Context.MODE_PRIVATE);
                JSONObject x = UpdateWorker.fetchUpdateJson();
                if (x == null) {
                    String cached = up.getString("last_json", "");
                    if (cached == null || cached.isEmpty()) return;
                    try { x = new JSONObject(cached); } catch (Exception e) { return; }
                } else {
                    up.edit().putString("last_json", x.toString()).apply();
                }
                long remoteCode = x.optLong("versionCode", 0);
                String remoteName = x.optString("versionName", "");
                String message = x.optString("message", "يتوفر إصدار جديد من رفيق المسلم");
                String apkUrl = x.optString("apkUrl", "");
                if (remoteCode <= UpdateWorker.currentVersionCode(this)) return;   // up to date: show nothing
                if (!UpdateWorker.isTrustedApkUrl(apkUrl)) return;                 // not installable: show nothing
                Inbox.add(this, "تحديث جديد متاح", "الإصدار " + remoteName + " من رفيق المسلم متاح الآن", "update");
                JSONArray notes = x.optJSONArray("notes");
                if (notes == null) notes = x.optJSONArray("whatsNew");
                if (notes == null) notes = new JSONArray();
                pendingApkUrl = apkUrl;
                pendingSha256 = x.optString("sha256", "").trim();
                pendingCode = remoteCode;
                long released = releasedAtMillis(x.optString("releasedAt", ""));
                if (released <= 0L) {
                    String seenKey = "seen_" + remoteCode;
                    released = up.getLong(seenKey, 0L);
                    if (released <= 0L) { released = System.currentTimeMillis(); up.edit().putLong(seenKey, released).apply(); }
                }
                final long ageDays = Math.max(0L, (System.currentTimeMillis() - released) / 86400000L);
                final String js = "window.showUpdateDialog&&window.showUpdateDialog("
                        + JSONObject.quote(remoteName) + "," + JSONObject.quote(message) + ","
                        + JSONObject.quote(apkUrl) + "," + notes + ","
                        + (ageDays >= 7L ? "true" : "false") + ")";
                runOnUiThread(() -> { if (web != null) web.evaluateJavascript(js, null); });
            } catch (Exception ignored) {
            } finally {
                checking.set(false);
            }
        }).start();
    }

    /** "تحديث الآن": make sure installing from this app is allowed, then download. */
    void startUpdate() {
        if (pendingApkUrl.isEmpty()) { upd("error('none')"); return; }
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            waitingInstallPerm = true;
            upd("permission()");
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            } catch (Exception e) { waitingInstallPerm = false; upd("error('perm')"); }
            return;
        }
        downloadAndInstallApk();
    }

    /** Picture-in-picture for the live TV channels: video keeps playing in a small floating window over other apps. */
    private final android.graphics.Rect tvBox = new android.graphics.Rect();
    private static final String ACT_PIP = "app.rafiq.muslim.TV_PIP";
    private volatile String pipErr = null; // why the last automatic attempt to open the small window failed (shown on return)
    private boolean pipWarned = false;
    private volatile boolean tvPlay = true; // false while the channel is paused: no auto-PiP, and the PiP button shows "play"

    /** Pause/play button of the small window: forwards the tap to the page, which owns the video. */
    private final android.content.BroadcastReceiver pipRcv = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (i == null || !ACT_PIP.equals(i.getAction()) || web == null) return;
            web.evaluateJavascript("window.__tvAct&&window.__tvAct('toggle')", null);
        }
    };

    private android.app.PictureInPictureParams pipParams() {
        android.app.PictureInPictureParams.Builder b = new android.app.PictureInPictureParams.Builder()
                .setAspectRatio(new android.util.Rational(16, 9));
        try { // where the video sits inside the window: lets the system shrink/restore the window smoothly instead of zooming
            if (web != null && !tvBox.isEmpty() && !isInPictureInPictureMode()) {
                int[] loc = new int[2]; web.getLocationInWindow(loc);
                android.graphics.Rect h = new android.graphics.Rect(tvBox);
                h.offset(loc[0], loc[1]);
                if (h.width() > 40 && h.height() > 40 && h.intersect(0, 0, web.getRootView().getWidth(), web.getRootView().getHeight())) b.setSourceRectHint(h);
            }
        } catch (Throwable ignored) { }
        try { // pause / play button shown when the small window is touched (the system adds its own close and expand buttons)
            boolean pl = tvPlay;
            android.app.PendingIntent pi = android.app.PendingIntent.getBroadcast(this, 7,
                    new Intent(ACT_PIP).setPackage(getPackageName()),
                    android.app.PendingIntent.FLAG_IMMUTABLE | android.app.PendingIntent.FLAG_UPDATE_CURRENT);
            String lbl = pl ? "إيقاف مؤقت" : "تشغيل";
            b.setActions(java.util.Collections.singletonList(new android.app.RemoteAction(
                    android.graphics.drawable.Icon.createWithResource(this, pl ? R.drawable.ic_tl_pause : R.drawable.ic_tl_play), lbl, lbl, pi)));
        } catch (Throwable ignored) { }
        if (Build.VERSION.SDK_INT >= 31) b.setAutoEnterEnabled(tvOn && tvPlay); // swipe-home / gesture nav enters PiP by itself
        return b.build();
    }

    /** The "Picture-in-picture" switch in the phone's app settings (some makers ship it off). */
    private boolean pipAllowed() {
        try {
            if (Build.VERSION.SDK_INT < 26 || !getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return false;
            android.app.AppOpsManager ops = (android.app.AppOpsManager) getSystemService(APP_OPS_SERVICE);
            if (ops == null) return true;
            return ops.checkOpNoThrow("android:picture_in_picture", android.os.Process.myUid(), getPackageName()) == android.app.AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) { return true; }
    }

    private void pipSettings() {
        try { startActivity(new Intent("android.settings.PICTURE_IN_PICTURE_SETTINGS", Uri.parse("package:" + getPackageName()))); return; } catch (Throwable ignored) { }
        try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); } catch (Throwable ignored) { }
    }

    private void pipToast(String msg) {
        if (web != null) web.evaluateJavascript("window.__rmApp&&__rmApp.toast&&__rmApp.toast(" + JSONObject.quote(msg) + ")", null);
    }

    void pipArm() {
        if (Build.VERSION.SDK_INT < 26) return;
        try { setPictureInPictureParams(pipParams()); } catch (Exception ignored) { }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (tvOn && tvPlay && Build.VERSION.SDK_INT >= 26 && !isInPictureInPictureMode()) {
            try { enterPictureInPictureMode(pipParams()); } catch (Throwable t) { pipErr = t.getClass().getSimpleName() + ": " + t.getMessage(); }
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean inPip, android.content.res.Configuration cfg) {
        super.onPictureInPictureModeChanged(inPip, cfg);
        if (web != null) web.evaluateJavascript("window.__tvPip&&window.__tvPip(" + inPip + ")", null);
    }

    @Override
    protected void onStop() {
        AppIcon.apply(this);
        leftAtMs = android.os.SystemClock.elapsedRealtime();
        // the PiP window was closed with its X: stop the stream instead of letting it run unseen
        if (Build.VERSION.SDK_INT >= 26 && isInPictureInPictureMode() && web != null) {
            tvOn = false;
            web.evaluateJavascript("try{window.tvStop&&tvStop();}catch(e){}", null);
        }
        super.onStop();
    }

    @Override
    protected void onStart() {
        super.onStart();
        lockIfNeeded(false);
    }

    @Override
    protected void onPause() {
        visible = false;
        VoiceRecorder.cancel(); // never keep the microphone open in the background
        if (TilawaService.listener == tlListener) TilawaService.listener = null; // the player keeps going natively
        if (RadioService.listener == rdListener) RadioService.listener = null; // the radio keeps going natively
        WxNotify.watch(this, false);
        if (rec != null) rec.stop(); // never keep listening in the background
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
        if (lockView != null) runUnlockPrompt();
        if (pipErr != null) { final String e = pipErr; pipErr = null; pipToast("تعذّر فتح الصورة المصغرة (" + e + ")"); }
        SpeakService.listener = speakListener;
        TilawaService.listener = tlListener;
        RadioService.listener = rdListener;
        tlPush();
        rdPush();
        TimeSyncWorker.ensurePeriodic(this);
        TrueTime.watch(this); // online -> network clock, offline -> phone clock, alarm re-armed on every change
        AlarmGuardWorker.ensure(this);
        WxNotify.watch(this, true); // weather notification held because there was no internet: posted the moment it is back
        new Thread(() -> WxNotify.flushIfPending(this)).start();
        new Thread(() -> TrueTime.syncIfStale(this, 30L * 60 * 1000)).start(); // real time is refreshed whenever the app opens
        if (waitingInstallPerm) { // returned from the "install unknown apps" settings screen
            waitingInstallPerm = false;
            if (Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls()) downloadAndInstallApk();
            else upd("error('perm')");
        }
    }

    void downloadAndInstallApk() {
        if (pendingApkUrl.isEmpty() || !UpdateWorker.isTrustedApkUrl(pendingApkUrl)) { upd("error('url')"); return; }
        if (!downloading.compareAndSet(false, true)) return;
        final String apkUrl = pendingApkUrl, wantSha = pendingSha256;
        upd("progress(0)");
        new Thread(() -> {
            HttpURLConnection c = null;
            File dir = new File(getCacheDir(), "updates"), part = new File(dir, "update.apk.part"), apk = new File(dir, "rafiq-muslim-update.apk");
            try {
                dir.mkdirs();
                part.delete(); apk.delete();
                c = (HttpURLConnection) new URL(apkUrl).openConnection(); // https redirects (GitHub CDN) are followed
                c.setRequestMethod("GET");
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                c.setUseCaches(false);
                if (c.getResponseCode() != HttpURLConnection.HTTP_OK) { upd("error('http')"); return; }
                long total = c.getContentLengthLong();
                if (total > 300L * 1024 * 1024) { upd("error('size')"); return; }

                java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
                long done = 0; int lastPct = -1;
                try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(part)) {
                    byte[] buf = new byte[32768];
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        out.write(buf, 0, n);
                        md.update(buf, 0, n);
                        done += n;
                        if (done > 300L * 1024 * 1024) { upd("error('size')"); return; }
                        if (total > 0) {
                            int pct = (int) (done * 100 / total);
                            if (pct != lastPct) { lastPct = pct; upd("progress(" + pct + ")"); }
                        }
                    }
                    out.flush();
                }
                if (total > 0 && done != total) { upd("error('incomplete')"); return; }

                if (!wantSha.isEmpty()) { // optional integrity check when update.json provides "sha256"
                    StringBuilder hex = new StringBuilder();
                    for (byte b : md.digest()) hex.append(String.format("%02x", b));
                    if (!hex.toString().equalsIgnoreCase(wantSha)) { upd("error('hash')"); return; }
                }
                if (!part.renameTo(apk)) { upd("error('io')"); return; }
                if (!verifyApk(apk)) { apk.delete(); upd("error('verify')"); return; }

                Uri apkUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", apk);
                final Intent install = new Intent(Intent.ACTION_VIEW)
                        .setDataAndType(apkUri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                upd("installing()");
                runOnUiThread(() -> {
                    try { startActivity(install); }
                    catch (Exception e) { upd("error('install')"); }
                });
            } catch (Exception e) {
                upd("error('net')");
            } finally {
                part.delete();
                if (c != null) c.disconnect();
                downloading.set(false);
            }
        }).start();
    }

    /** Same package, newer versionCode, same signing certificate as the installed app (the OS enforces it again). */
    @SuppressWarnings("deprecation")
    boolean verifyApk(File apk) {
        try {
            PackageManager pm = getPackageManager();
            int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            PackageInfo a = pm.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
            if (a == null || !getPackageName().equals(a.packageName)) return false;
            long code = Build.VERSION.SDK_INT >= 28 ? a.getLongVersionCode() : a.versionCode;
            if (code <= UpdateWorker.currentVersionCode(this)) return false;
            PackageInfo me = pm.getPackageInfo(getPackageName(), flags);
            Signature[] x, y;
            if (Build.VERSION.SDK_INT >= 28) {
                if (a.signingInfo == null || me.signingInfo == null) return true; // unreadable: installer still enforces
                x = a.signingInfo.getApkContentsSigners();
                y = me.signingInfo.getApkContentsSigners();
            } else { x = a.signatures; y = me.signatures; }
            if (x == null || y == null) return true;
            return new java.util.HashSet<>(java.util.Arrays.asList(x)).equals(new java.util.HashSet<>(java.util.Arrays.asList(y)));
        } catch (Exception e) {
            return false;
        }
    }

    /** يفتح الروابط داخل التطبيق في متصفح داخلي، ولا يخرج المستخدم إلى متصفح خارجي. */
    void openLink(Uri u) {
        if (u == null) return;
        String sc = u.getScheme() == null ? "" : u.getScheme().toLowerCase();
        if ("http".equals(sc) || "https".equals(sc)) {
            String q = u.getQueryParameter("go");
            if ("github.com".equals(u.getHost()) && "/RafiqMuslimApp/RafiqMuslim".equals(u.getPath()) && q != null) {
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
                return;
            }
            try {
                startActivity(new Intent(this, InAppBrowserActivity.class).putExtra(InAppBrowserActivity.EXTRA_URL, u.toString()));
            } catch (Exception ignored) { }
            return;
        }
        try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
    }

    void setAppVersion() {
        String js = "window.setAppVersion && window.setAppVersion(" + JSONObject.quote(versionName()) + ")";
        web.evaluateJavascript(js, null);
    }

    @Override
    protected void onDestroy() {
        if (cur == this) cur = null;
        if (rec != null) { rec.destroy(); rec = null; }
        if (SpeakService.listener == speakListener) SpeakService.listener = null;
        if (TilawaService.listener == tlListener) TilawaService.listener = null;
        if (RadioService.listener == rdListener) RadioService.listener = null;
        if (ttsProbe != null) { ttsProbe.cancel(); ttsProbe = null; }
        try { unregisterReceiver(pipRcv); } catch (Throwable ignored) { }
        io.shutdown();
        if (communityChannel != null) { communityChannel.close(); communityChannel = null; }
        if (authChannel != null) { authChannel.close(); authChannel = null; }
        if (syncChannel != null) { syncChannel.close(); syncChannel = null; }
        if (web != null) { web.removeJavascriptInterface("AndroidNative"); web.destroy(); web = null; }
        super.onDestroy();
    }
}
