package app.rafiq.muslim;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Message;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JsResult;
import android.webkit.URLUtil;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

/**
 * متصفح داخلي: أي رابط خارجي يُفتح داخل التطبيق نفسه (شريط عنوان + رجوع + إعادة تحميل)،
 * ولا يخرج المستخدم إلى متصفح خارجي.
 */
public class InAppBrowserActivity extends Activity {

    public static final String EXTRA_URL = "url";
    private static final int BAR = 0xFF1F6B4D;      // أخضر التطبيق
    private static final int BG_DARK = 0xFF0C1411;
    private static final int BG_LIGHT = 0xFFF3F6F4;

    private WebView web;
    private TextView addr;
    private ProgressBar bar;

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        boolean night = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        int bg = night ? BG_DARK : BG_LIGHT;
        Window w = getWindow();
        w.setStatusBarColor(BAR);
        w.setNavigationBarColor(bg);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(bg);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        // ---- شريط العنوان ----
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(BAR);
        top.setPadding(dp(4), dp(6), dp(4), dp(6));
        col.addView(top, new LinearLayout.LayoutParams(-1, dp(52)));

        ImageButton close = barBtn(R.drawable.ic_web_close, "إغلاق");
        close.setOnClickListener(v -> finish());
        top.addView(close, new LinearLayout.LayoutParams(dp(42), dp(42)));

        addr = new TextView(this); addr.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
        addr.setTextColor(Color.WHITE);
        addr.setTextSize(13f);
        addr.setSingleLine(true);
        addr.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        addr.setGravity(Gravity.CENTER);
        addr.setPadding(dp(6), 0, dp(6), 0);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, -2, 1f);
        top.addView(addr, alp);

        ImageButton reload = barBtn(R.drawable.ic_web_reload, "إعادة التحميل");
        reload.setOnClickListener(v -> { if (web != null) web.reload(); });
        top.addView(reload, new LinearLayout.LayoutParams(dp(42), dp(42)));

        ImageButton back = barBtn(R.drawable.ic_web_back, "رجوع");
        back.setOnClickListener(v -> goBack());
        top.addView(back, new LinearLayout.LayoutParams(dp(42), dp(42)));

        // ---- شريط التحميل ----
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgressDrawable(tintProgress());
        bar.setVisibility(View.GONE);
        col.addView(bar, new LinearLayout.LayoutParams(-1, dp(3)));

        // ---- الويب ----
        web = new WebView(this);
        web.setBackgroundColor(bg);
        col.addView(web, new LinearLayout.LayoutParams(-1, 0, 1f));

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setSupportMultipleWindows(false);       // نوافذ الروابط الجديدة تُفتح هنا نفسها
        s.setSupportZoom(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) s.setSafeBrowsingEnabled(true);
        s.setUserAgentString(s.getUserAgentString());
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                String sc = u.getScheme() == null ? "" : u.getScheme().toLowerCase();
                if ("http".equals(sc) || "https".equals(sc)) return false;   // يفضل جوّه المتصفح الداخلي
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
                return true;
            }
            @Override public void onPageStarted(WebView v, String url, android.graphics.Bitmap f) {
                setAddr(url);
            }
            @Override public void onPageFinished(WebView v, String url) {
                setAddr(url);
                bar.setVisibility(View.GONE);
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, android.webkit.WebResourceError e) {
                if (r != null && !r.isForMainFrame()) return;
                bar.setVisibility(View.GONE);
                showOffline();
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int p) {
                bar.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
                bar.setProgress(p);
            }
            @Override public boolean onJsAlert(WebView v, String url, String msg, final JsResult res) {
                new AlertDialog.Builder(InAppBrowserActivity.this).setMessage(msg)
                        .setPositiveButton("حسنًا", (d, x) -> res.confirm())
                        .setOnCancelListener(d -> res.cancel()).show();
                return true;
            }
            @Override public boolean onJsConfirm(WebView v, String url, String msg, final JsResult res) {
                new AlertDialog.Builder(InAppBrowserActivity.this).setMessage(msg)
                        .setPositiveButton("موافق", (d, x) -> res.confirm())
                        .setNegativeButton("إلغاء", (d, x) -> res.cancel())
                        .setOnCancelListener(d -> res.cancel()).show();
                return true;
            }
        });

        web.setDownloadListener((url, ua, cd, mime, len) -> {
            try {
                String name = URLUtil.guessFileName(url, cd, mime);
                DownloadManager.Request rq = new DownloadManager.Request(Uri.parse(url));
                rq.setMimeType(mime);
                rq.addRequestHeader("User-Agent", ua);
                rq.setTitle(name);
                rq.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                rq.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
                ((DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(rq);
                Toast.makeText(this, "جارٍ التحميل…", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "تعذّر بدء التحميل", Toast.LENGTH_SHORT).show();
            }
        });

        String url = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_URL);
        if (url == null && getIntent() != null && getIntent().getData() != null) url = getIntent().getData().toString();
        if (TextUtils.isEmpty(url)) { finish(); return; }
        setContentView(root);
        setAddr(url);
        web.loadUrl(url);
    }

    private ImageButton barBtn(int res, String label) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(res);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        b.setPadding(dp(9), dp(9), dp(9), dp(9));
        b.setContentDescription(label);
        return b;
    }

    private android.graphics.drawable.Drawable tintProgress() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(0xFF7FD1B0);
        d.setCornerRadius(dp(2));
        return d;
    }

    private void setAddr(String url) {
        try {
            Uri u = Uri.parse(url);
            String host = u.getHost();
            String path = u.getPath();
            String show = host == null ? url : host.replaceFirst("^www\\.", "");
            if (!TextUtils.isEmpty(path) && !"/".equals(path)) show += path;
            if (u.getQuery() != null) show += "?" + u.getQuery();
            addr.setText(show);
        } catch (Exception e) {
            addr.setText(url);
        }
    }

    /** شاشة بسيطة عند تعذّر الاتصال، مع إعادة المحاولة. */
    private void showOffline() {
        String html = "<!doctype html><html dir=rtl lang=ar><meta charset=utf-8>"
                + "<meta name=viewport content='width=device-width,initial-scale=1'>"
                + "<body style='margin:0;height:100vh;display:flex;align-items:center;justify-content:center;"
                + "font-family:sans-serif;background:" + (isNight() ? "#0c1411" : "#f3f6f4") + ";color:"
                + (isNight() ? "#eef3ef" : "#14211b") + "'>"
                + "<div style='text-align:center;padding:24px'><div style='font-size:40px'>⚠️</div>"
                + "<h2 style='font-weight:600;font-size:18px'>تعذّر فتح الصفحة</h2>"
                + "<p style='opacity:.7;font-size:14px'>تأكد من اتصالك بالإنترنت ثم أعد المحاولة.</p>"
                + "<button onclick='location.reload()' style='margin-top:8px;padding:12px 22px;border:0;border-radius:14px;"
                + "background:#1f7a55;color:#fff;font-size:15px'>إعادة المحاولة</button></div></body></html>";
        web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null);
    }

    private boolean isNight() {
        return (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private void goBack() {
        if (web != null && web.canGoBack()) web.goBack();
        else finish();
    }

    @Override public void onBackPressed() {
        goBack();
    }

    @Override protected void onDestroy() {
        try {
            if (web != null) {
                web.stopLoading();
                ViewGroup p = (ViewGroup) web.getParent();
                if (p != null) p.removeView(web);
                web.destroy();
                web = null;
            }
        } catch (Throwable ignored) { }
        super.onDestroy();
    }
}
