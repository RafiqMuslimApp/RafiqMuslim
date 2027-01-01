package app.rafiq.muslim;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/** Native account forms keep passwords and OTPs outside the WebView DOM. */
final class NativeAuthUi {
    private final Activity activity;
    private final SupabaseAuth auth;
    private final Runnable onStateChanged;
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private final ExecutorService authIo = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "RafiqAuthUI"); t.setDaemon(true); return t;
    });
    private final AtomicInteger ids = new AtomicInteger();
    private volatile boolean closed;
    private volatile boolean english;
    private int pPanel, pText, pMuted, pInput, pGold, pLabel, pBtnA, pBtnB, pLine, pAcc;
    private Typeface tfR, tfB; // the app font (IBM Plex Sans Arabic), regular / semi-bold
    private boolean charcoalTheme;
    private boolean darkPanel;      // dark | midnight | charcoal: the Google button switches to Google's dark neutral style
    private volatile boolean googleBusy;
    /** Called after an explicit sign-out / account deletion so the activity can stop radio, Tilawa and in-page media. */
    Runnable onSignedOut;
    /** Minimum gap between two verification e-mails for the same address (matches the server-side limit). */
    private static final int RESEND_COOLDOWN_SEC = 60;
    private final Map<String, Long> sentAt = new HashMap<>();
    private void markSent(String key) { sentAt.put(key, android.os.SystemClock.elapsedRealtime()); }
    private int cooldownLeft(String key) {
        Long at = sentAt.get(key);
        if (at == null) return 0;
        int left = RESEND_COOLDOWN_SEC - (int) ((android.os.SystemClock.elapsedRealtime() - at) / 1000L);
        return Math.max(0, left);
    }
    // ---- Failed-login lockout (a UX guard on this phone; the server still enforces its own limits) ----
    private static final int LOCK_AFTER_FAILS = 5, LOCK_BASE_SEC = 30, LOCK_MAX_SEC = 900;
    private int lockSecs;
    private android.content.SharedPreferences uiPrefs() { return activity.getSharedPreferences("rafiq_auth_ui", 0); }
    private static String mailHash(String email) {
        try {
            byte[] d = java.security.MessageDigest.getInstance("SHA-256").digest((email == null ? "" : email.trim().toLowerCase(Locale.ROOT)).getBytes("UTF-8"));
            StringBuilder b = new StringBuilder(); for (int i = 0; i < 8; i++) b.append(String.format(Locale.ROOT, "%02x", d[i]));
            return b.toString();
        } catch (Exception e) { return "x"; }
    }
    /** Seconds left before this e-mail may try again (0 = free). */
    private int loginLockLeft(String email) {
        long until = uiPrefs().getLong("lk_" + mailHash(email), 0L), now = System.currentTimeMillis();
        if (until <= now) return 0;
        if (until - now > LOCK_MAX_SEC * 1000L + 5000L) { uiPrefs().edit().remove("lk_" + mailHash(email)).apply(); return 0; } // clock was moved back
        return (int) ((until - now + 999L) / 1000L);
    }
    private void loginFailed(String email) {
        String h = mailHash(email);
        int fails = uiPrefs().getInt("fc_" + h, 0) + 1;
        android.content.SharedPreferences.Editor e = uiPrefs().edit().putInt("fc_" + h, fails);
        if (fails >= LOCK_AFTER_FAILS) {
            int secs = Math.min(LOCK_MAX_SEC, LOCK_BASE_SEC << Math.min(5, fails - LOCK_AFTER_FAILS));
            e.putLong("lk_" + h, System.currentTimeMillis() + secs * 1000L);
        }
        e.apply();
    }
    private void loginOk(String email) { String h = mailHash(email); uiPrefs().edit().remove("fc_" + h).remove("lk_" + h).apply(); }
    private String waitText(int secs) {
        return secs < 60 ? t(secs + " ثانية", secs + " s") : t(((secs + 59) / 60) + " دقيقة", ((secs + 59) / 60) + " min");
    }

    private static String sentKey(String type, String email) { return type + ":" + (email == null ? "" : email.trim().toLowerCase(Locale.ROOT)); }

    /** Matches the web app theme: dark | light | midnight | charcoal (anything else = light). */
    void setTheme(String th) {
        charcoalTheme = "charcoal".equals(th);
        darkPanel = "dark".equals(th) || "midnight".equals(th) || "charcoal".equals(th);
        if ("dark".equals(th)) { pPanel = Color.rgb(21, 33, 28); pText = Color.rgb(238, 243, 239); pMuted = Color.rgb(143, 163, 152); pInput = Color.rgb(29, 45, 38); pGold = Color.rgb(214, 181, 109); pLabel = Color.rgb(90, 190, 148); pBtnA = Color.rgb(33, 144, 106); pBtnB = Color.rgb(20, 86, 61); }
        else if ("midnight".equals(th)) { pPanel = Color.rgb(14, 31, 41); pText = Color.rgb(233, 242, 244); pMuted = Color.rgb(138, 166, 176); pInput = Color.rgb(22, 48, 61); pGold = Color.rgb(227, 192, 122); pLabel = Color.rgb(84, 200, 168); pBtnA = Color.rgb(33, 144, 106); pBtnB = Color.rgb(20, 86, 61); }
        else if ("charcoal".equals(th)) { pPanel = Color.rgb(24, 24, 27); pText = Color.rgb(236, 236, 238); pMuted = Color.rgb(155, 155, 162); pInput = Color.rgb(34, 34, 38); pGold = Color.rgb(214, 181, 109); pLabel = Color.rgb(190, 190, 196); pBtnA = Color.rgb(106, 106, 106); pBtnB = Color.rgb(63, 63, 63); }
        else { pPanel = Color.rgb(255, 255, 255); pText = Color.rgb(20, 33, 27); pMuted = Color.rgb(93, 114, 103); pInput = Color.rgb(243, 246, 244); pGold = Color.rgb(168, 134, 47); pLabel = Color.rgb(31, 122, 85); pBtnA = Color.rgb(33, 144, 106); pBtnB = Color.rgb(20, 86, 61); }
        // one accent for every button (no gradients, no gold / red variants) and a soft hairline for borders
        int accent = "charcoal".equals(th) ? Color.rgb(112, 112, 120) : "dark".equals(th) ? Color.rgb(47, 143, 105) : "midnight".equals(th) ? Color.rgb(38, 150, 122) : Color.rgb(31, 122, 85);
        pAcc = accent; pBtnA = accent; pBtnB = accent; pGold = Color.argb(46, Color.red(pText), Color.green(pText), Color.blue(pText));
        pLine = pGold;
    }

    NativeAuthUi(Activity activity, SupabaseAuth auth, Runnable onStateChanged) {
        this.activity = activity; this.auth = auth; this.onStateChanged = onStateChanged;
        setTheme("light");
    }
    void open(String language) {
        english = "en".equals(language);
        if (closed || activity.isFinishing()) return;
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastOpen < 1500) return;
        lastOpen = now;
        execute("status", null, this::showHome);
    }
    private long lastOpen;
    /** Opens one step of the account flow directly (used by the welcome screen): "email" = create account, "login" = sign in, "google" = Google sheet. */
    void openMode(String language, String mode) {
        english = "en".equals(language);
        if (closed || activity.isFinishing()) return;
        if ("google".equals(mode)) {
            if (googleBusy) return;
            runGoogle(result -> main.post(() -> {
                if (closed || activity.isFinishing()) return;
                if (result.optBoolean("ok", false)) {
                    if (result.optBoolean("isNewUser", false)) offerAppLock(() -> showHome(result)); else showHome(result);
                } else {
                    String code = result.optString("error");
                    if (!"google_cancelled".equals(code)) toast(errorText(code)); // closing the Google sheet is not an error
                }
            }));
        } else if ("login".equals(mode)) showLoginForm();
        else showNameForm();
    }
    private String t(String ar, String en) { return english ? en : ar; }

    private void loadFonts() {
        if (tfR != null) return;
        try {
            tfR = Typeface.createFromAsset(activity.getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf");
            tfB = Typeface.createFromAsset(activity.getAssets(), "www/fonts/IBMPlexSansArabic-SemiBold.ttf");
        } catch (Throwable e) { tfR = Typeface.DEFAULT; tfB = Typeface.DEFAULT_BOLD; }
    }
    /** Gives every text in the dialog the same font as the rest of the app. */
    private void applyFont(View v) {
        loadFonts();
        if (v instanceof TextView) {
            TextView tv = (TextView) v;
            Typeface cur = tv.getTypeface();
            boolean bold = v instanceof Button || (cur != null && cur.isBold());
            tv.setTypeface(bold ? tfB : tfR);
        }
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) applyFont(g.getChildAt(i)); }
    }
    void close() { closed = true; authIo.shutdownNow(); }


    // ---- Email suggestions: the last accounts used on this phone (private, never leaves the device, not backed up) ----
    private static final int MAX_RECENT_EMAILS = 3;

    private List<String> recentEmails() {
        List<String> out = new ArrayList<>();
        for (String e : uiPrefs().getString("recent", "").split("\n")) if (e.contains("@") && !out.contains(e)) out.add(e);
        return out;
    }
    private void saveRecent(List<String> list) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < list.size() && i < MAX_RECENT_EMAILS; i++) { if (i > 0) b.append('\n'); b.append(list.get(i)); }
        uiPrefs().edit().putString("recent", b.toString()).apply();
    }
    private void rememberEmail(String email) {
        if (email == null) return;
        String e = email.trim().toLowerCase(Locale.ROOT);
        if (!e.contains("@") || e.indexOf('\n') >= 0) return;
        List<String> list = recentEmails(); list.remove(e); list.add(0, e); saveRecent(list);
    }
    private void forgetEmail(String email) { List<String> list = recentEmails(); list.remove(email); saveRecent(list); }

    /** Tap-to-fill rows under an empty e-mail box (long-press a row to forget it). Replaces the old Google account picker. */
    private void addEmailSuggestions(LinearLayout box, final EditText input, int side) {
        final List<String> recent = recentEmails();
        if (recent.isEmpty()) return;
        final LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL); list.setPadding(0, dp(6), 0, 0);
        TextView cap = new TextView(activity);
        cap.setText(t("حسابات استخدمتها (اضغط للاختيار، اضغط مطوّلًا للحذف)", "Accounts you used (tap to pick, long-press to remove)"));
        cap.setTextSize(11.5f); cap.setTextColor(pMuted); cap.setGravity(side); cap.setPadding(0, 0, 0, dp(4));
        list.addView(cap);
        for (final String mail : recent) {
            final TextView chip = new TextView(activity);
            chip.setText(mail); chip.setTextSize(13.5f); chip.setTextColor(pText); chip.setGravity(side | Gravity.CENTER_VERTICAL);
            chip.setSingleLine(true); chip.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            chip.setTextDirection(View.TEXT_DIRECTION_LTR);
            chip.setPadding(dp(14), 0, dp(14), 0); chip.setBackground(roundInput());
            chip.setOnClickListener(v -> { input.setText(mail); input.setSelection(input.getText().length()); View next = input.focusSearch(View.FOCUS_DOWN); if (next != null) next.requestFocus(); });
            chip.setOnLongClickListener(v -> { forgetEmail(mail); list.removeView(chip); toast(t("تم حذف الإيميل من الاقتراحات.", "Removed from suggestions.")); return true; });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
            lp.bottomMargin = dp(5); list.addView(chip, lp);
        }
        box.addView(list);
    }

    /** Kept so MainActivity's onActivityResult wiring still compiles; the picker is gone, nothing here belongs to us any more. */
    boolean handleActivityResult(int requestCode, int resultCode, android.content.Intent data) { return false; }


    // ---- Continue with Google (Credential Manager -> Supabase Auth). Only the native layer ever sees the Google token. ----
    /** Google's four-colour "G" (official sign-in artwork, 48x48 grid), drawn in code so it needs no extra asset. */
    private static final class GoogleG extends android.graphics.drawable.Drawable {
        private static final String[] D = {
            "M45.12 24.5c0-1.56-.14-3.06-.4-4.5H24v8.51h11.84c-.51 2.75-2.06 5.08-4.39 6.64v5.52h7.11c4.16-3.83 6.56-9.47 6.56-16.17z",
            "M24 46c5.94 0 10.92-1.97 14.56-5.33l-7.11-5.52c-1.97 1.32-4.49 2.1-7.45 2.1-5.73 0-10.58-3.87-12.31-9.07H4.34v5.7C7.96 41.07 15.4 46 24 46z",
            "M11.69 28.18C11.25 26.86 11 25.45 11 24s.25-2.86.69-4.18v-5.7H4.34A21.991 21.991 0 0 0 2 24c0 3.55.85 6.91 2.34 9.88l7.35-5.7z",
            "M24 10.75c3.23 0 6.13 1.11 8.41 3.29l6.31-6.31C34.91 4.18 29.93 2 24 2 15.4 2 7.96 6.93 4.34 14.12l7.35 5.7c1.73-5.2 6.58-9.07 12.31-9.07z"};
        private static final int[] COLORS = {0xFF4285F4, 0xFF34A853, 0xFFFBBC05, 0xFFEA4335};
        private final List<android.graphics.Path> paths = new ArrayList<>();
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        GoogleG() {
            for (String d : D) {
                android.graphics.Path p = null;
                try { p = androidx.core.graphics.PathParser.createPathFromPathData(d); } catch (Throwable ignored) { }
                paths.add(p);
            }
            paint.setStyle(android.graphics.Paint.Style.FILL);
        }
        @Override public void draw(android.graphics.Canvas c) {
            android.graphics.Rect b = getBounds(); if (b.isEmpty()) return;
            c.save(); c.translate(b.left, b.top); c.scale(b.width() / 48f, b.height() / 48f);
            for (int i = 0; i < paths.size(); i++) if (paths.get(i) != null) { paint.setColor(COLORS[i]); c.drawPath(paths.get(i), paint); }
            c.restore();
        }
        @Override public void setAlpha(int a) { paint.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { paint.setColorFilter(f); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** Neutral Google button (light or dark by theme), same 52dp height and 16dp corners as the app's other buttons. */
    private LinearLayout googleButton() {
        LinearLayout b = new LinearLayout(activity);
        b.setOrientation(LinearLayout.HORIZONTAL); b.setGravity(Gravity.CENTER_VERTICAL | Gravity.CENTER_HORIZONTAL);
        b.setLayoutDirection(english ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        b.setClickable(true); b.setFocusable(true);
        b.setPadding(dp(16), 0, dp(16), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(darkPanel ? Color.rgb(19, 19, 20) : Color.WHITE); bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), darkPanel ? Color.rgb(142, 145, 143) : Color.rgb(116, 119, 117));
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Color.argb(40, 128, 128, 128)), bg, null));
        ImageView g = new ImageView(activity);
        g.setImageDrawable(new GoogleG());
        b.addView(g, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView tv = new TextView(activity);
        tv.setText(t("المتابعة باستخدام Google", "Continue with Google"));
        tv.setTextSize(15.5f); tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(darkPanel ? Color.rgb(227, 227, 227) : Color.rgb(31, 31, 31));
        tv.setSingleLine(true); tv.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.setMarginStart(dp(11)); b.addView(tv, tlp);
        b.setContentDescription(t("المتابعة باستخدام Google", "Continue with Google"));
        return b;
    }

    /** An empty message line is hidden, so it never leaves a blank gap between the buttons. */
    private static void hideWhenEmpty(final TextView tv) {
        tv.setVisibility(View.GONE);
        tv.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable e) { tv.setVisibility(e.length() == 0 ? View.GONE : View.VISIBLE); }
        });
    }

    /** Thin "or" separator between the e-mail button and the Google button. */
    private void addOrDivider(LinearLayout box) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutDirection(english ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        View l1 = new View(activity), l2 = new View(activity);
        l1.setBackgroundColor(pLine); l2.setBackgroundColor(pLine);
        TextView or = new TextView(activity);
        or.setText(t("أو", "or")); or.setTextSize(12.5f); or.setTextColor(pMuted); or.setPadding(dp(12), 0, dp(12), 0);
        row.addView(l1, new LinearLayout.LayoutParams(0, dp(1), 1f));
        row.addView(or);
        row.addView(l2, new LinearLayout.LayoutParams(0, dp(1), 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14); box.addView(row, lp);
    }

    /**
     * Adds the Google button to a dialog. On success the dialog closes and the person lands in the account window
     * (new accounts are first offered the fingerprint lock, like after an e-mail signup); on failure the message shows in {@code error}.
     */
    private void addGoogleButton(LinearLayout box, final TextView error, final AlertDialog[] dlg, boolean withDivider) {
        if (withDivider) addOrDivider(box);
        final LinearLayout button = googleButton();
        button.setOnClickListener(v -> {
            if (googleBusy) return;
            error.setText("");
            button.setEnabled(false); button.setAlpha(0.6f);
            runGoogle(result -> main.post(() -> {
                button.setEnabled(true); button.setAlpha(1f);
                if (closed) return;
                if (result.optBoolean("ok", false)) {
                    if (dlg[0] != null) dlg[0].dismiss();
                    if (result.optBoolean("isNewUser", false)) offerAppLock(() -> showHome(result)); else showHome(result);
                } else {
                    String code = result.optString("error");
                    if (!"google_cancelled".equals(code)) error.setText(errorText(code)); // closing the Google sheet is not an error
                }
            }));
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        lp.topMargin = dp(withDivider ? 14 : 10); box.addView(button, lp);
    }

    /** Google sheet -> ID token -> Supabase session. Reports {ok, ...} or {ok:false, error}. */
    private void runGoogle(final Consumer<JSONObject> done) {
        googleBusy = true;
        GoogleSignIn.start(activity, (idToken, nonce, error) -> {
            if (closed) { googleBusy = false; return; }
            if (idToken == null) {
                googleBusy = false;
                JSONObject failed = new JSONObject(); put(failed, "ok", false); put(failed, "error", error == null ? "google_failed" : error);
                done.accept(failed);
                return;
            }
            execute("google_signin", json("id_token", idToken, "nonce", nonce), result -> { googleBusy = false; done.accept(result); });
        });
    }

    private static boolean hasProvider(JSONObject user, String name) {
        JSONArray list = user == null ? null : user.optJSONArray("providers");
        if (list == null) return false;
        for (int i = 0; i < list.length(); i++) if (name.equals(list.optString(i, ""))) return true;
        return false;
    }

    // ---- First-launch welcome prompt: invites a new user to sign in with email (shown once) ----
    void showWelcome(String theme, String language) {
        english = "en".equals(language);
        setTheme(theme == null ? "light" : theme);
        if (closed || activity.isFinishing()) return;
        execute("status", null, status -> {
            if (status != null && status.optBoolean("signedIn", false)) return; // already signed in: nothing to offer
            buildWelcome();
        });
    }

    // ---- Line icons (24x24 stroke paths) drawn in code: same gold-on-green look as the rest of the app, no emoji ----
    private static final String[] ICON_CLOUD = {"M17.5 19H9a7 7 0 1 1 6.71-9h1.79a4.5 4.5 0 1 1 0 9Z"};
    private static final String[] ICON_RESTORE = {"M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8", "M21 3v5h-5",
            "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16", "M8 16H3v5"};
    private static final String[] ICON_PUZZLE = {"M15.39 4.39a1 1 0 0 0 1.68-.474 2.5 2.5 0 1 1 3.014 3.015 1 1 0 0 0-.474 1.68l1.683 1.682a2.414 2.414 0 0 1 0 3.414L19.61 15.39a1 1 0 0 1-1.68-.474 2.5 2.5 0 1 0-3.014 3.015 1 1 0 0 1 .474 1.68l-1.683 1.682a2.414 2.414 0 0 1-3.414 0L8.61 19.61a1 1 0 0 0-1.68.474 2.5 2.5 0 1 1-3.014-3.015 1 1 0 0 0 .474-1.68l-1.683-1.682a2.414 2.414 0 0 1 0-3.414L4.39 8.61a1 1 0 0 1 1.68.474 2.5 2.5 0 1 0 3.014-3.015 1 1 0 0 1-.474-1.68l1.683-1.682a2.414 2.414 0 0 1 3.414 0z"};
    private static final String[] ICON_EYE = {"M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0", "M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0"};
    private static final String[] ICON_EYE_OFF = {"M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.747 10.747 0 0 1-1.444 2.49", "M14.084 14.158a3 3 0 0 1-4.242-4.242", "M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143", "m2 2 20 20"};
    private static final String[] ICON_SHIELD = {"M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z",
            "m9 12 2 2 4-4"};

    private static final class LineIcon extends android.graphics.drawable.Drawable {
        private final List<android.graphics.Path> paths = new ArrayList<>();
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        LineIcon(String[] data, int color) {
            for (String d : data) {
                try { android.graphics.Path p = androidx.core.graphics.PathParser.createPathFromPathData(d); if (p != null) paths.add(p); }
                catch (Throwable ignored) { }
            }
            paint.setStyle(android.graphics.Paint.Style.STROKE); paint.setStrokeWidth(1.9f); paint.setColor(color);
            paint.setStrokeCap(android.graphics.Paint.Cap.ROUND); paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
        }
        @Override public void draw(android.graphics.Canvas c) {
            android.graphics.Rect b = getBounds(); if (b.isEmpty()) return;
            c.save(); c.translate(b.left, b.top); c.scale(b.width() / 24f, b.height() / 24f);
            for (android.graphics.Path p : paths) c.drawPath(p, paint);
            c.restore();
        }
        @Override public void setAlpha(int a) { paint.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { paint.setColorFilter(f); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** Round green badge with a gold line icon (same treatment as the app's sign-in button). */
    private View perkBadge(String name) {
        String[] data = "cloud".equals(name) ? ICON_CLOUD : "restore".equals(name) ? ICON_RESTORE : "puzzle".equals(name) ? ICON_PUZZLE : ICON_SHIELD;
        android.widget.FrameLayout badge = new android.widget.FrameLayout(activity);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL); bg.setColor(Color.argb(38, Color.red(pAcc), Color.green(pAcc), Color.blue(pAcc)));
        badge.setBackground(bg);
        ImageView iv = new ImageView(activity);
        iv.setImageDrawable(new LineIcon(data, pLabel));
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER);
        badge.addView(iv, lp);
        return badge;
    }

    private void buildWelcome() {
        if (closed || activity.isFinishing()) return;
        final AlertDialog[] holder = new AlertDialog[1];
        final int side = english ? Gravity.LEFT : Gravity.RIGHT;
        LinearLayout box = vbox();
        addSignedOutBody(box, holder, true);
        addBtn(box, cancelBtn(t("ليس الآن", "Not now"), () -> holder[0].dismiss()), 46, 10);
        android.widget.ScrollView sv = new android.widget.ScrollView(activity); sv.addView(box);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setCustomTitle(titleView(t("مرحبًا بك في رفيق المسلم", "Welcome to Rafiq Muslim"))).setView(sv).create();
        holder[0] = dialog;
        styleAndShow(dialog);
    }


    // ---- Signed-in account window: profile card + grouped settings rows (replaces the plain list of identical buttons) ----
    private static final String[] ICON_LOCK = {"M7 11V7a5 5 0 0 1 10 0v4", "M6 11h12a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2z", "M12 15v2"};
    private static final String[] ICON_MAILBOX = {"M5 5h14a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", "M3.5 7.5l8.5 6 8.5-6"};
    private static final String[] ICON_FINGER = {"M12 10a2 2 0 0 0-2 2c0 1.02-.1 2.51-.26 4", "M14 13.12c0 2.38 0 6.38-1 8.88", "M17.29 21.02c.12-.6.43-2.3.5-3.02", "M2 12a10 10 0 0 1 18-6", "M21.8 16c.2-2 .131-5.354 0-6", "M5 19.5C5.5 18 6 15 6 12a6 6 0 0 1 .34-2", "M8.65 22c.21-.66.45-1.32.57-2", "M9 6.8a6 6 0 0 1 9 5.2v2"};
    private static final String[] ICON_LOGOUT = {"M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4", "M16 17l5-5-5-5", "M21 12H9"};
    private static final String[] ICON_TRASH = {"M3 6h18", "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6", "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"};
    private static final String[] ICON_CHEV_L = {"M15 6l-6 6 6 6"};
    private static final String[] ICON_CHEV_R = {"M9 6l6 6-6 6"};

    private static final String[] ICON_USER = {"M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2", "M12 3a4 4 0 1 1 0 8 4 4 0 0 1 0-8z"};
    private static final String[] ICON_USERPLUS = {"M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2", "M9 3a4 4 0 1 1 0 8 4 4 0 0 1 0-8z", "M19 8v6", "M22 11h-6"};
    private static final String[] ICON_KEY = {"M21 2l-2 2", "M15.5 7.5l3 3L22 7l-3-3", "M11.4 11.6a5.5 5.5 0 1 1-7.8 7.8 5.5 5.5 0 0 1 7.8-7.8z", "M15.5 7.5l-4.1 4.1"};

    /** Hero icon for a form, chosen from the fields it asks for. */
    private String[] inferIcon(List<Field> fields) {
        boolean email = false, pw = false, tok = false, nm = false, strong = false;
        for (Field f : fields) {
            if ("email".equals(f.name)) email = true; else if ("password".equals(f.name)) { pw = true; strong = f.strong; }
            else if ("token".equals(f.name)) tok = true; else if ("name".equals(f.name)) nm = true;
        }
        if (tok) return ICON_MAILBOX;
        if (nm) return ICON_USERPLUS;
        if (email && pw) return strong ? ICON_USERPLUS : ICON_USER;
        if (pw) return ICON_LOCK;
        if (email) return ICON_MAILBOX;
        return ICON_USER;
    }

    /** One non-tappable benefit line: round icon badge + text. */
    private View perkRow(String[] icon, String text) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutDirection(english ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        row.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(36), dp(36)); bl.setMarginEnd(dp(13));
        row.addView(iconBadge(icon, pLabel, 36, 19), bl);
        TextView tv = new TextView(activity); tv.setText(text); tv.setTextSize(14); tv.setTextColor(pText); tv.setLineSpacing(0, 1.1f);
        tv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL); tv.setTextDirection(View.TEXT_DIRECTION_LOCALE);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    /** Shared by the first-run prompt and the signed-out account window: benefits, then email / Google / sign-in actions. */
    private void addSignedOutBody(LinearLayout box, final AlertDialog[] holder, boolean welcome) {
        final int side = english ? Gravity.LEFT : Gravity.RIGHT;
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(64), dp(64)); hp.gravity = Gravity.CENTER_HORIZONTAL; hp.bottomMargin = dp(10);
        box.addView(iconBadge(ICON_CLOUD, pLabel, 64, 30), hp);
        TextView head = new TextView(activity);
        head.setText(t("احفظ بياناتك وزامنها بين أجهزتك", "Save your data and sync it across your devices"));
        head.setTextSize(16.5f); head.setTypeface(Typeface.DEFAULT_BOLD); head.setTextColor(pText); head.setGravity(Gravity.CENTER_HORIZONTAL); head.setLineSpacing(0, 1.1f);
        box.addView(head);
        TextView sub = new TextView(activity);
        sub.setText(t("الحساب اختياري، ويمكنك استخدام التطبيق بدونه.", "An account is optional. You can use the app without one."));
        sub.setTextSize(13); sub.setTextColor(pMuted); sub.setGravity(Gravity.CENTER_HORIZONTAL); sub.setPadding(0, dp(4), 0, dp(14));
        box.addView(sub);
        LinearLayout g = settingGroup();
        g.addView(perkRow(ICON_CLOUD, t("مزامنة بياناتك بين جميع أجهزتك", "Sync your data across all your devices")));
        groupDivider(g);
        g.addView(perkRow(ICON_RESTORE, t("استرجاع بياناتك إذا غيّرت هاتفك", "Restore your data if you change phones")));
        groupDivider(g);
        g.addView(perkRow(ICON_PUZZLE, t("استخدام جميع الإضافات", "Use all the extras")));
        groupDivider(g);
        g.addView(perkRow(ICON_SHIELD, t("حسابك محمي، وكلمة المرور لا تظهر لأحد", "Your account is protected and your password stays private")));
        box.addView(g, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button signUp = new Button(activity); signUp.setText(t("التسجيل بالبريد الإلكتروني", "Sign up with email")); prominent(signUp);
        signUp.setOnClickListener(v -> { holder[0].dismiss(); showNameForm(); });
        addBtn(box, signUp, 54, 18);
        final TextView err = new TextView(activity);
        err.setTextColor(Color.rgb(224, 92, 92)); err.setTextSize(12.5f); err.setGravity(side); err.setPadding(dp(12), dp(9), dp(12), dp(9));
        GradientDrawable ebg = new GradientDrawable(); ebg.setCornerRadius(dp(12)); ebg.setColor(Color.argb(30, 224, 92, 92)); ebg.setStroke(dp(1), Color.argb(80, 224, 92, 92)); err.setBackground(ebg);
        hideWhenEmpty(err);
        addGoogleButton(box, err, holder, false);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); elp.topMargin = dp(10);
        box.addView(err, elp);
        addBtn(box, flatBtn(t("لديك حساب؟ تسجيل الدخول", "Already have an account? Sign in"), pLabel, () -> { holder[0].dismiss(); showLoginForm(); }), 44, 6);
        if (!welcome) addBtn(box, flatBtn(t("نسيت كلمة المرور؟", "Forgot password?"), pMuted, () -> { holder[0].dismiss(); showRecoveryForm(null); }), 40, 0);
    }

    private View iconBadge(String[] data, int color, int boxDp, int iconDp) {
        android.widget.FrameLayout badge = new android.widget.FrameLayout(activity);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL); bg.setColor(Color.argb(color == Color.rgb(224, 92, 92) ? 34 : 38, Color.red(color), Color.green(color), Color.blue(color)));
        badge.setBackground(bg);
        ImageView iv = new ImageView(activity);
        iv.setImageDrawable(new LineIcon(data, color));
        badge.addView(iv, new android.widget.FrameLayout.LayoutParams(dp(iconDp), dp(iconDp), Gravity.CENTER));
        badge.setLayoutParams(new LinearLayout.LayoutParams(dp(boxDp), dp(boxDp)));
        return badge;
    }

    /** Small rounded label: optional leading icon drawable, text, tinted with {@code tint}. */
    /** Chips side by side; a chip that does not fit moves to the next row whole, so no text is ever cut. Respects RTL/LTR. */
    private static final class ChipFlow extends ViewGroup {
        private final int hGap, vGap;
        ChipFlow(android.content.Context c, int hGap, int vGap) { super(c); this.hGap = hGap; this.vGap = vGap; }
        @Override protected void onMeasure(int wSpec, int hSpec) {
            int maxW = MeasureSpec.getSize(wSpec) - getPaddingLeft() - getPaddingRight();
            int x = 0, rowH = 0, total = 0, used = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i); if (c.getVisibility() == GONE) continue;
                ViewGroup.LayoutParams lp = c.getLayoutParams();
                c.measure(MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(lp.height, MeasureSpec.EXACTLY));
                int cw = c.getMeasuredWidth(), ch = c.getMeasuredHeight();
                if (x > 0 && x + cw > maxW) { total += rowH + vGap; x = 0; rowH = 0; }
                x += cw + hGap; rowH = Math.max(rowH, ch); used = Math.max(used, x - hGap);
            }
            total += rowH;
            setMeasuredDimension(MeasureSpec.getMode(wSpec) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(wSpec) : used + getPaddingLeft() + getPaddingRight(), total + getPaddingTop() + getPaddingBottom());
        }
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            int w = r - l - getPaddingLeft() - getPaddingRight();
            int x = 0, y = getPaddingTop(), rowH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i); if (c.getVisibility() == GONE) continue;
                int cw = c.getMeasuredWidth(), ch = c.getMeasuredHeight();
                if (x > 0 && x + cw > w) { y += rowH + vGap; x = 0; rowH = 0; }
                int left = rtl ? getPaddingLeft() + w - x - cw : getPaddingLeft() + x;
                c.layout(left, y, left + cw, y + ch);
                x += cw + hGap; rowH = Math.max(rowH, ch);
            }
        }
    }

    private View chip(String text, android.graphics.drawable.Drawable icon, int tint, boolean dot) {
        LinearLayout c = new LinearLayout(activity);
        c.setOrientation(LinearLayout.HORIZONTAL); c.setGravity(Gravity.CENTER_VERTICAL);
        c.setLayoutDirection(english ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        c.setPadding(dp(10), 0, dp(11), 0);
        GradientDrawable bg = new GradientDrawable(); bg.setCornerRadius(dp(14));
        bg.setColor(Color.argb(30, Color.red(tint), Color.green(tint), Color.blue(tint)));
        bg.setStroke(dp(1), Color.argb(70, Color.red(tint), Color.green(tint), Color.blue(tint)));
        c.setBackground(bg);
        if (dot) {
            View d = new View(activity); GradientDrawable dd = new GradientDrawable(); dd.setShape(GradientDrawable.OVAL); dd.setColor(tint); d.setBackground(dd);
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(7), dp(7)); dl.setMarginEnd(dp(6)); c.addView(d, dl);
        }
        if (icon != null) {
            ImageView iv = new ImageView(activity); iv.setImageDrawable(icon);
            LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(dp(14), dp(14)); il.setMarginEnd(dp(6)); c.addView(iv, il);
        }
        TextView tv = new TextView(activity); tv.setText(text); tv.setTextSize(12); tv.setTypeface(Typeface.DEFAULT_BOLD); tv.setTextColor(tint);
        tv.setSingleLine(true); c.addView(tv);
        c.setMinimumHeight(dp(28));
        return c;
    }

    private TextView sectionLabel(String text) {
        TextView tv = new TextView(activity);
        tv.setText(text); tv.setTextSize(12.5f); tv.setTypeface(Typeface.DEFAULT_BOLD); tv.setTextColor(pMuted);
        tv.setGravity(Gravity.START); tv.setTextDirection(View.TEXT_DIRECTION_LOCALE);
        tv.setPadding(dp(4), dp(16), dp(4), dp(7));
        return tv;
    }

    /** One tappable row: round icon badge, title (+ optional subtitle), optional trailing text, chevron. */
    private View settingRow(String[] icon, int iconColor, String title, String subtitle, String trailing, final Runnable action) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutDirection(english ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        row.setPadding(dp(14), dp(11), dp(12), dp(11)); row.setMinimumHeight(dp(64));
        row.setClickable(true); row.setFocusable(true);
        row.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Color.argb(36, 128, 128, 128)), null, new android.graphics.drawable.ColorDrawable(Color.WHITE)));
        View badge = iconBadge(icon, iconColor, 40, 21);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(40), dp(40)); bl.setMarginEnd(dp(13)); row.addView(badge, bl);
        LinearLayout col = new LinearLayout(activity); col.setOrientation(LinearLayout.VERTICAL);
        TextView tt = new TextView(activity); tt.setText(title); tt.setTextSize(15.5f); tt.setTypeface(Typeface.DEFAULT_BOLD); tt.setTextColor(pText);
        tt.setGravity(Gravity.START); tt.setTextDirection(View.TEXT_DIRECTION_LOCALE); col.addView(tt);
        if (subtitle != null && subtitle.length() > 0) {
            TextView st = new TextView(activity); st.setText(subtitle); st.setTextSize(12.5f); st.setTextColor(pMuted);
            st.setGravity(Gravity.START); st.setTextDirection(View.TEXT_DIRECTION_LTR);
            col.addView(st);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (trailing != null) {
            TextView tr = new TextView(activity); tr.setTextSize(12.5f); tr.setTypeface(Typeface.DEFAULT_BOLD);
            boolean on = "on".equals(trailing);
            tr.setText(on ? t("مفعّل", "On") : t("متوقف", "Off"));
            int tint = on ? Color.rgb(46, 160, 110) : pMuted;
            tr.setTextColor(tint); tr.setPadding(dp(10), dp(4), dp(10), dp(4));
            GradientDrawable pb = new GradientDrawable(); pb.setCornerRadius(dp(12)); pb.setColor(Color.argb(on ? 32 : 24, Color.red(tint), Color.green(tint), Color.blue(tint)));
            tr.setBackground(pb);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT); tl.setMarginStart(dp(8)); tl.setMarginEnd(dp(6));
            row.addView(tr, tl);
        }
        ImageView chev = new ImageView(activity); chev.setImageDrawable(new LineIcon(english ? ICON_CHEV_R : ICON_CHEV_L, pMuted));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(dp(18), dp(18)); cl.setMarginStart(dp(6)); row.addView(chev, cl);
        if (action != null) row.setOnClickListener(v -> action.run());
        return row;
    }

    private LinearLayout settingGroup() {
        LinearLayout g = new LinearLayout(activity);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setBackground(roundInput());
        g.setClipToOutline(true);
        g.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(16)); }
        });
        return g;
    }
    private void groupDivider(LinearLayout g) {
        View d = new View(activity); d.setBackgroundColor(pLine);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        lp.setMarginStart(dp(66)); lp.setMarginEnd(dp(14)); g.addView(d, lp);
    }

    private void buildAccountBody(LinearLayout box, final AlertDialog[] holder, JSONObject user, String email, boolean hasGoogle, boolean googleOnly) {
        // --- profile card ---
        String name = user == null ? "" : user.optString("name", "").replaceAll("\\s+", " ").trim();
        int at = email.indexOf('@');
        if (name.length() == 0) name = at > 0 ? email.substring(0, at) : t("حسابي", "My account");
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL); card.setPadding(dp(16), dp(16), dp(16), dp(14));
        GradientDrawable cbg = new GradientDrawable(); cbg.setCornerRadius(dp(20));
        cbg.setColor(Color.argb(darkPanel ? 40 : 22, Color.red(pAcc), Color.green(pAcc), Color.blue(pAcc)));
        cbg.setStroke(dp(1), Color.argb(80, Color.red(pAcc), Color.green(pAcc), Color.blue(pAcc)));
        card.setBackground(cbg);
        LinearLayout top = new LinearLayout(activity);
        top.setOrientation(LinearLayout.HORIZONTAL); top.setGravity(Gravity.CENTER_VERTICAL);
        top.setLayoutDirection(english ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        TextView av = new TextView(activity);
        int cp = name.length() > 0 ? name.codePointAt(0) : '؟';
        av.setText(new String(Character.toChars(cp)).toUpperCase(Locale.ROOT)); av.setTextSize(24); av.setTypeface(Typeface.DEFAULT_BOLD); av.setTextColor(Color.WHITE); av.setGravity(Gravity.CENTER);
        GradientDrawable abg = new GradientDrawable(); abg.setShape(GradientDrawable.OVAL); abg.setColor(pAcc);
        abg.setStroke(dp(2), Color.argb(150, 214, 181, 109)); av.setBackground(abg);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(58), dp(58)); alp.setMarginEnd(dp(14)); top.addView(av, alp);
        LinearLayout info = new LinearLayout(activity); info.setOrientation(LinearLayout.VERTICAL);
        TextView hi = new TextView(activity); hi.setText(t("أهلًا بك", "Welcome")); hi.setTextSize(12); hi.setTypeface(Typeface.DEFAULT_BOLD); hi.setTextColor(pLabel);
        hi.setGravity(Gravity.START); hi.setTextDirection(View.TEXT_DIRECTION_LOCALE); info.addView(hi);
        TextView nm = new TextView(activity); nm.setText(name); nm.setTextSize(18); nm.setTypeface(Typeface.DEFAULT_BOLD); nm.setTextColor(pText);
        nm.setGravity(Gravity.START); nm.setTextDirection(View.TEXT_DIRECTION_LOCALE); info.addView(nm);
        TextView em = new TextView(activity); em.setText(email); em.setTextSize(13); em.setTextColor(pMuted);
        em.setGravity(Gravity.START); em.setTextDirection(View.TEXT_DIRECTION_LTR); info.addView(em);
        top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(top);
        ChipFlow chips = new ChipFlow(activity, dp(8), dp(8));
        chips.setLayoutDirection(english ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        chips.addView(chip(t("متصل", "Connected"), null, Color.rgb(46, 160, 110), true), new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28)));
        if (hasGoogle) chips.addView(chip("Google", new GoogleG(), pText, false), new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28)));
        if (!googleOnly) chips.addView(chip(t("البريد الإلكتروني", "Email"), new LineIcon(ICON_MAILBOX, pText), pText, false), new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28)));
        LinearLayout.LayoutParams chp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); chp.topMargin = dp(14);
        card.addView(chips, chp);
        TextView offline = new TextView(activity);
        offline.setText(t("بياناتك تُزامن بأمان، ويعمل التطبيق حتى دون اتصال.", "Your data syncs securely, and the app works offline."));
        offline.setTextSize(12.5f); offline.setTextColor(pMuted); offline.setGravity(Gravity.START); offline.setTextDirection(View.TEXT_DIRECTION_LOCALE); offline.setLineSpacing(0, 1.15f);
        LinearLayout.LayoutParams ofl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); ofl.topMargin = dp(10); card.addView(offline, ofl);
        box.addView(card, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- security group ---
        box.addView(sectionLabel(t("الأمان والحماية", "Security")));
        LinearLayout g = settingGroup();
        final String pwTitle = googleOnly ? t("تعيين كلمة مرور", "Set a password") : t("تغيير كلمة المرور", "Change password");
        g.addView(settingRow(ICON_LOCK, pLabel, pwTitle, googleOnly ? t("لتسجيل الدخول أيضًا بالبريد", "Also sign in with email") : null, null, () -> { holder[0].dismiss(); showPasswordForm(pwTitle); }));
        if (!googleOnly) { // a Google account's e-mail is Google's
            groupDivider(g);
            g.addView(settingRow(ICON_MAILBOX, pLabel, t("تغيير البريد الإلكتروني", "Change email"), email, null, () -> { holder[0].dismiss(); showEmailForm(); }));
        }
        groupDivider(g);
        g.addView(settingRow(ICON_FINGER, pLabel, t("قفل التطبيق (بصمة الإصبع)", "App lock (fingerprint)"),
                null, AppLock.enabled(activity) ? "on" : "off",
                () -> { holder[0].dismiss(); toggleAppLock(() -> open(english ? "en" : "ar")); }));
        box.addView(g, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- sign out + delete ---
        LinearLayout g2 = settingGroup();
        g2.addView(settingRow(ICON_LOGOUT, pLabel, t("تسجيل الخروج", "Sign out"), t("تبقى بياناتك محفوظة على الحساب", "Your data stays saved on the account"), null, () -> { holder[0].dismiss(); logout(); }));
        groupDivider(g2);
        final int danger = Color.rgb(224, 92, 92);
        View del = settingRow(ICON_TRASH, danger, t("حذف الحساب نهائيًا", "Delete account permanently"), null, null, () -> { holder[0].dismiss(); if (googleOnly) showGoogleDeleteInfo(); else confirmDeleteAccount(); });
        g2.addView(del);
        LinearLayout.LayoutParams g2p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); g2p.topMargin = dp(12);
        box.addView(g2, g2p);
        // the delete row's title is red
        ((TextView) ((LinearLayout) ((LinearLayout) del).getChildAt(1)).getChildAt(0)).setTextColor(danger);
    }

    private void showHome(JSONObject status) {
        if (closed || activity.isFinishing()) return;
        try { if (onStateChanged != null) onStateChanged.run(); } catch (Throwable ignored) { }
        boolean signedIn = status != null && status.optBoolean("signedIn", false);
        if (!signedIn && status != null && status.optBoolean("expired", false)) toast(t("انتهت جلسة الدخول. سجّل الدخول من جديد.", "Your session expired. Please sign in again."));
        JSONObject user = status == null ? null : status.optJSONObject("user");
        String email = user == null ? "" : user.optString("email", "");
        final boolean hasGoogle = hasProvider(user, "google"), googleOnly = hasGoogle && !hasProvider(user, "email");
        String message = signedIn
                ? t("الحساب متصل:\n" + email + (hasGoogle ? "\nتم الدخول باستخدام Google" : "") + "\n\nيمكنك استخدام التطبيق حتى دون اتصال.", "Account connected:\n" + email + (hasGoogle ? "\nSigned in with Google" : "") + "\n\nYou can keep using the app offline.")
                : t("الحساب اختياري. يمكنك استخدام رفيق المسلم دون تسجيل دخول، أو إنشاء حساب لمزامنة بياناتك بين أجهزتك.", "An account is optional. Use Rafiq Muslim without signing in, or create an account to sync supported data across your devices.");
        final AlertDialog[] holder = new AlertDialog[1];
        final int side = english ? Gravity.LEFT : Gravity.RIGHT;
        LinearLayout box = vbox();
        if (signedIn) {
            buildAccountBody(box, holder, user, email, hasGoogle, googleOnly);
        } else {
            addSignedOutBody(box, holder, false);
        }
        addBtn(box, cancelBtn(t("إغلاق", "Close"), () -> holder[0].dismiss()), 46, 8);
        android.widget.ScrollView sv = new android.widget.ScrollView(activity); sv.addView(box);
        AlertDialog dialog = new AlertDialog.Builder(activity).setCustomTitle(titleView(t("رفيق المسلم · الحساب والمزامنة", "Rafiq Muslim · Account & Sync"), false)).setView(sv).create();
        holder[0] = dialog;
        styleAndShow(dialog);
    }

    /** Turns the app lock on / off after the person proves who they are with the system prompt. */
    private void toggleAppLock(final Runnable then) {
        if (!AppLock.available(activity)) {
            toast(android.os.Build.VERSION.SDK_INT < 29
                    ? t("قفل التطبيق يحتاج Android 10 أو أحدث.", "App lock needs Android 10 or newer.")
                    : t("فعّل قفل الشاشة (بصمة أو PIN) من إعدادات الهاتف أولًا.", "Set up a screen lock (fingerprint or PIN) in your phone settings first."));
            if (then != null) then.run();
            return;
        }
        final boolean turnOn = !AppLock.enabled(activity);
        AppLock.authenticate(activity, turnOn ? t("تفعيل قفل التطبيق", "Turn on app lock") : t("إيقاف قفل التطبيق", "Turn off app lock"),
                t("أكّد بالبصمة أو قفل الهاتف", "Confirm with your fingerprint or screen lock"), (ok, msg) -> {
                    if (closed) return;
                    if (ok) {
                        AppLock.setEnabled(activity, turnOn);
                        toast(turnOn ? t("تم تفعيل قفل التطبيق.", "App lock is on.") : t("تم إيقاف قفل التطبيق.", "App lock is off."));
                    }
                    if (then != null) then.run();
                });
    }

    /** Shown once after a new account is created: a one-tap way to protect it. */
    private void offerAppLock(final Runnable next) {
        if (closed || activity.isFinishing() || !AppLock.available(activity) || AppLock.enabled(activity)) { if (next != null) next.run(); return; }
        final boolean[] done = {false};
        final Runnable once = () -> { if (!done[0]) { done[0] = true; if (next != null) next.run(); } };
        final AlertDialog[] h = new AlertDialog[1];
        LinearLayout box = vbox();
        TextView msg = new TextView(activity);
        msg.setText(t("هل تريد فتح التطبيق ببصمة الإصبع أو قفل الهاتف؟ يمكنك تغيير هذا لاحقًا من نافذة الحساب.", "Unlock the app with your fingerprint or screen lock? You can change this later from the account window."));
        msg.setTextColor(pMuted); msg.setTextSize(14.5f); msg.setLineSpacing(0, 1.2f);
        msg.setGravity(Gravity.START); msg.setTextDirection(View.TEXT_DIRECTION_LOCALE);
        box.addView(msg, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        Button on = new Button(activity); on.setText(t("تفعيل", "Turn on")); prominent(on);
        on.setOnClickListener(v -> { done[0] = true; h[0].dismiss(); toggleAppLock(next); });
        addBtn(box, on, 46, 16);
        addBtn(box, cancelBtn(t("ليس الآن", "Not now"), () -> { h[0].dismiss(); once.run(); }), 46, 8);
        android.widget.ScrollView sv = new android.widget.ScrollView(activity); sv.addView(box);
        AlertDialog dialog = new AlertDialog.Builder(activity).setCustomTitle(titleView(t("حماية حسابك", "Protect your account"))).setView(sv).create();
        h[0] = dialog;
        dialog.setOnCancelListener(d -> once.run());
        styleAndShow(dialog);
    }

    private void showNameForm() {
        List<Field> fields = new ArrayList<>();
        fields.add(new Field("name", t("الاسم", "Your name"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 20));
        Opts o = new Opts(); o.google = true;
        showForm(t("إنشاء حساب", "Create account"), t("اكتب اسمك لنبدأ.", "Enter your name to get started."), fields, t("التالي", "Next"), null,
                (values, done) -> { JSONObject next = new JSONObject(); put(next, "ok", true); put(next, "name", values.get("name")); done.accept(next); },
                result -> showSignupForm(result.optString("name", "")), null, o);
    }

    /** Same name window, opened from the top-bar name. Replies once: {ok,name} | {ok:false,error:"cancelled"|"avatar"}. */
    void editName(String language, String current, Consumer<JSONObject> reply) {
        english = "en".equals(language);
        if (closed || activity.isFinishing()) { replyName(reply, null, "unsupported"); return; }
        final String[] picked = {null};
        final boolean[] avatar = {false};
        List<Field> fields = new ArrayList<>();
        fields.add(new Field("name", t("الاسم", "Your name"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 20));
        showForm(t("تعديل الاسم", "Edit name"), t("اكتب الاسم الذي تريد أن يظهر في التطبيق.", "Type the name you want shown in the app."), fields, t("حفظ", "Save"), t("تغيير الصورة", "Change photo"),
                (values, done) -> { picked[0] = values.get("name"); JSONObject ok = new JSONObject(); put(ok, "ok", true); done.accept(ok); },
                null, () -> avatar[0] = true, current, true,
                d -> replyName(reply, picked[0], avatar[0] ? "avatar" : "cancelled"));
    }

    private void replyName(Consumer<JSONObject> reply, String name, String error) {
        JSONObject r = new JSONObject();
        if (name != null) { put(r, "ok", true); put(r, "name", name); } else { put(r, "ok", false); put(r, "error", error); }
        reply.accept(r);
    }

    private void showSignupForm(String name) {
        List<Field> fields = new ArrayList<>();
        fields.add(new Field("email", t("البريد الإلكتروني", "Email address"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 254));
        fields.add(new Field("password", t("كلمة المرور", "Password"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, 128, true));
        Opts o = new Opts(); o.google = true;
        showForm(t("إنشاء حساب", "Create account"), t("سنرسل كود تأكيد إلى بريدك الإلكتروني.\n\n", "We will send a verification code to your email.\n\n") + passwordRulesText(), fields, t("إرسال الكود", "Send code"), null,
                (values, done) -> execute("signup", json("email", values.get("email"), "password", values.get("password"), "name", name), r -> {
                    if (r.optBoolean("ok", false) && r.optBoolean("requiresOtp", false)) markSent(sentKey("signup", values.get("email")));
                    done.accept(r);
                }),
                result -> {
                    if (result.optBoolean("requiresOtp", false)) showOtpForm("signup", result.optString("email", ""));
                    else offerAppLock(() -> showHome(result));
                }, null, o);
    }

    private void showLoginForm() {
        List<Field> fields = new ArrayList<>();
        fields.add(new Field("email", t("البريد الإلكتروني", "Email address"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 254));
        fields.add(new Field("password", t("كلمة المرور", "Password"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, 128));
        showForm(t("تسجيل الدخول", "Sign in"), t("أدخل بيانات حسابك.", "Enter your account details."), fields, t("دخول", "Sign in"), null,
                (values, done) -> {
                    final String em = values.get("email");
                    int left = loginLockLeft(em);
                    if (left > 0) { lockSecs = left; JSONObject f = new JSONObject(); put(f, "ok", false); put(f, "error", "login_locked"); done.accept(f); return; }
                    execute("login", json("email", em, "password", values.get("password")), result -> {
                        String err = result.optString("error");
                        if ("email_not_confirmed".equals(err)) {
                            loginOk(em); // the password was right, the e-mail just isn't confirmed yet
                            JSONObject next = new JSONObject(); put(next, "ok", true); put(next, "needsOtp", true); put(next, "email", em); done.accept(next);
                            return;
                        }
                        if (result.optBoolean("ok", false)) { loginOk(em); rememberEmail(em); }
                        else if ("invalid_credentials".equals(err)) {
                            loginFailed(em);
                            int l2 = loginLockLeft(em);
                            if (l2 > 0) { lockSecs = l2; put(result, "error", "login_locked"); }
                        }
                        done.accept(result);
                    });
                },
                result -> {
                    if (result.optBoolean("needsOtp", false)) showOtpForm("signup", result.optString("email", ""));
                    else showHome(result);
                }, null,
                forgotOpts());
    }

    /** "Forgot password?" link under the password box of the sign-in form; carries the typed e-mail to the recovery form. */
    private Opts forgotOpts() {
        Opts o = new Opts();
        o.forgotText = t("نسيت كلمة المرور؟", "Forgot password?");
        o.forgotAction = typedEmail -> showRecoveryForm(typedEmail);
        o.suggestEmails = true;
        o.google = true; // the sign-in screen also offers Google
        return o;
    }

    private void showRecoveryForm(String prefillEmail) {
        List<Field> fields = new ArrayList<>();
        fields.add(new Field("email", t("البريد الإلكتروني", "Email address"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 254));
        Opts o = new Opts();
        o.suggestEmails = true; o.icon = ICON_KEY;
        if (prefillEmail != null && !prefillEmail.isEmpty()) { o.prefills = new HashMap<>(); o.prefills.put("email", prefillEmail); }
        showForm(t("استعادة كلمة المرور", "Recover password"), t("سنرسل كود استعادة إلى بريدك الإلكتروني.", "We will send a recovery code to your email."), fields, t("إرسال كود الاستعادة", "Send recovery code"), null,
                (values, done) -> {
                    final String em = values.get("email");
                    final String key = sentKey("recovery", em);
                    if (cooldownLeft(key) > 0) { // a code was sent a moment ago: go straight to the code screen instead of sending another e-mail
                        JSONObject again = new JSONObject(); put(again, "ok", true); put(again, "email", em); done.accept(again);
                        return;
                    }
                    execute("recover", json("email", em), r -> {
                        if (r.optBoolean("ok", false)) { markSent(key); if (!r.has("email")) put(r, "email", em); }
                        done.accept(r);
                    });
                },
                result -> showOtpForm("recovery", result.optString("email", "")), null, o);
    }

    private void showOtpForm(String type, String email) {
        List<Field> fields = new ArrayList<>();
        fields.add(new Field("token", t("كود التحقق المكوّن من 6 أرقام", "6-digit verification code"), InputType.TYPE_CLASS_NUMBER, 6));
        String title = "signup".equals(type) ? t("تأكيد البريد الإلكتروني", "Confirm email") : "recovery".equals(type) ? t("تأكيد استعادة الحساب", "Confirm account recovery") : t("تأكيد البريد الجديد", "Confirm new email");
        String op = "signup".equals(type) ? "verify_signup" : "recovery".equals(type) ? "verify_recovery" : "verify_email_change";
        String resend = "signup".equals(type) ? "resend_signup" : "recovery".equals(type) ? "recover" : "resend_email_change";
        final String key = sentKey(type, email);
        Opts o = new Opts();
        o.resendKey = key;
        o.resend = cb -> execute(resend, json("email", email), cb);
        showForm(title, t("أدخل الكود الذي وصلك على:\n", "Enter the code sent to:\n") + email, fields, t("تأكيد", "Verify"), t("إعادة إرسال الكود", "Resend code"),
                (values, done) -> execute(op, json("email", email, "token", values.get("token")), done),
                result -> {
                    if ("recovery".equals(type)) showPasswordForm(t("اختيار كلمة مرور جديدة", "Choose a new password"));
                    else if ("signup".equals(type)) { rememberEmail(email); offerAppLock(() -> showHome(result)); } // new account: offer the fingerprint lock
                    else showHome(result);
                },
                null, o);
    }

    private void showPasswordForm(String title) {
        List<Field> fields = new ArrayList<>();
        fields.add(new Field("password", t("كلمة المرور الجديدة", "New password"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, 128, true));
        showForm(title, t("اختر كلمة مرور جديدة.\n\n", "Choose a new password.\n\n") + passwordRulesText(), fields, t("حفظ", "Save"), null,
                (values, done) -> execute("change_password", json("password", values.get("password")), done),
                result -> { toast(t("تم تحديث كلمة المرور.", "Password updated.")); open(english ? "en" : "ar"); }, null);
    }

    private void showEmailForm() {
        List<Field> fields = new ArrayList<>();
        fields.add(new Field("email", t("البريد الإلكتروني الجديد", "New email address"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 254));
        showForm(t("تغيير البريد الإلكتروني", "Change email"), t("سنرسل كود تأكيد إلى البريد الجديد.", "We will send a verification code to the new email."), fields, t("إرسال كود التأكيد", "Send verification code"), null,
                (values, done) -> execute("change_email", json("email", values.get("email")), result -> {
                    // The server can send the code and still answer late or with an error: open the code screen in that case too.
                    String code = result.optString("error");
                    if (!result.optBoolean("ok", false) && ("network_error".equals(code) || "server_error".equals(code) || "rate_limited".equals(code))) {
                        put(result, "ok", true);
                        toast(t("لو وصلك الكود على البريد الجديد أدخله هنا.", "If the code reached the new email, enter it here."));
                    }
                    if (result.optBoolean("ok", false)) { put(result, "emailForOtp", values.get("email")); markSent(sentKey("email_change", values.get("email"))); }
                    done.accept(result);
                }),
                result -> showOtpForm("email_change", result.optString("emailForOtp", "")), null);
    }

    /** Account deletion is password-confirmed on the server; an account that only signs in with Google has no password to confirm with. */
    private void showGoogleDeleteInfo() {
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setCustomTitle(titleView(t("حذف الحساب", "Delete account")))
                .setMessage(t("هذا الحساب يدخل بـ Google فقط، وحذف الحساب من داخل التطبيق يتطلب حاليًا كلمة مرور الحساب. تواصل مع المطوّر لحذف حسابك وبياناتك السحابية. بيانات هذا الهاتف لا تتأثر.",
                        "This account signs in with Google only, and deleting an account inside the app currently requires an account password. Contact the developer to delete your account and cloud data. Data on this phone is not affected."))
                .setPositiveButton(t("حسنًا", "OK"), null)
                .create();
        styleAndShow(dialog);
    }

    private void confirmDeleteAccount() {
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setCustomTitle(titleView(t("حذف الحساب نهائيًا", "Delete account permanently")))
                .setMessage(t("سيُحذف حساب Supabase وجميع بيانات المزامنة السحابية المرتبطة به نهائيًا. ستبقى بيانات التطبيق المحلية على هذا الهاتف. لا يمكن التراجع عن حذف الحساب.\n\nأدخل كلمة مرور الحساب في الخطوة التالية لتأكيد هويتك.",
                        "Your Supabase account and its cloud sync data will be permanently deleted. Local data on this phone will remain. This cannot be undone.\n\nEnter your account password on the next screen to confirm your identity."))
                .setPositiveButton(t("متابعة", "Continue"), (d, which) -> showDeletePasswordForm())
                .setNegativeButton(t("إلغاء", "Cancel"), null)
                .create();
        styleAndShow(dialog);
    }

    private void showDeletePasswordForm() {
        List<Field> fields = new ArrayList<>();
        fields.add(new Field("password", t("كلمة مرور الحساب للتأكيد", "Account password to confirm"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, 128));
        showForm(t("تأكيد حذف الحساب", "Confirm account deletion"), t("أدخل كلمة مرور حسابك. لن تُحذف البيانات المحلية من هذا الهاتف.", "Enter your account password. Local data on this phone will not be deleted."), fields, t("حذف الحساب نهائيًا", "Delete account permanently"), null,
                (values, done) -> execute("delete_account", json("password", values.get("password")), done),
                result -> { toast(t("تم حذف الحساب والبيانات السحابية. بيانات هذا الهاتف ما زالت محفوظة.", "Account and cloud data deleted. Local data on this phone is still saved.")); AppLock.setEnabled(activity, false); GoogleSignIn.clearState(activity); uiPrefs().edit().remove("recent").apply(); if (onSignedOut != null) { try { onSignedOut.run(); } catch (Throwable ignored) { } } showHome(null); }, null);
    }

    private void logout() {
        execute("logout", new JSONObject(), result -> {
            if (result.optBoolean("ok", false)) {
                toast(t("تم تسجيل الخروج.", "You have signed out."));
                AppLock.setEnabled(activity, false); // the lock belongs to the account
                GoogleSignIn.clearState(activity);
                if (onSignedOut != null) { try { onSignedOut.run(); } catch (Throwable ignored) { } } // stop radio / Tilawa / TV that kept playing
            }
            showHome(null);
        });
    }

    private void showForm(String title, String description, List<Field> fields, String positive,
                          String neutral, Submit submit, Consumer<JSONObject> success, Runnable neutralAction) {
        showForm(title, description, fields, positive, neutral, submit, success, neutralAction, new Opts());
    }

    private void showForm(String title, String description, List<Field> fields, String positive,
                          String neutral, Submit submit, Consumer<JSONObject> success, Runnable neutralAction,
                          String prefill, boolean neutralCloses, DialogInterface.OnDismissListener onDismiss) {
        Opts o = new Opts();
        o.prefill = prefill; o.neutralCloses = neutralCloses; o.onDismiss = onDismiss;
        showForm(title, description, fields, positive, neutral, submit, success, neutralAction, o);
    }

    /** Extra options for a form: prefilled values, forgot-password link, resend-with-cooldown, dismiss callback. */
    private static final class Opts {
        String prefill;                       // pre-typed name (name window)
        Map<String, String> prefills;         // pre-typed values by field name (e.g. the e-mail carried to recovery)
        boolean neutralCloses;
        DialogInterface.OnDismissListener onDismiss;
        String forgotText; Consumer<String> forgotAction;   // small link under the password box
        String[] icon;                        // hero icon above the description (null = chosen from the fields)
        boolean google;                       // show "Continue with Google" under the main button (create account / sign in)
        boolean suggestEmails;                // tap-to-fill list of accounts used before (sign-in / recovery only)
        String resendKey; Resend resend;      // neutral button = "resend code" with a 60 s cooldown
    }
    private interface Resend { void resend(Consumer<JSONObject> callback); }

    /** How many of the 5 password rules are met (length, upper, lower, digit, symbol). */
    private static int passwordScore(String p) {
        if (p == null) return 0;
        int n = 0;
        if (p.length() >= 8) n++;
        if (p.matches(".*\\p{Lu}.*")) n++;
        if (p.matches(".*\\p{Ll}.*")) n++;
        if (p.matches(".*\\p{Nd}.*")) n++;
        if (p.matches(".*[^\\p{L}\\p{N}\\s].*")) n++;
        return n;
    }

    /** Four-segment strength bar + label under a new-password box; hidden until the person starts typing. */
    private void addStrengthMeter(LinearLayout box, final EditText input, int side) {
        final LinearLayout wrap = new LinearLayout(activity);
        wrap.setOrientation(LinearLayout.VERTICAL); wrap.setVisibility(View.GONE); wrap.setPadding(0, dp(8), 0, 0);
        final LinearLayout bars = new LinearLayout(activity);
        bars.setOrientation(LinearLayout.HORIZONTAL); bars.setLayoutDirection(english ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        final View[] seg = new View[4];
        for (int i = 0; i < 4; i++) {
            seg[i] = new View(activity);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(4), 1f);
            if (i > 0) lp.setMarginStart(dp(4));
            bars.addView(seg[i], lp);
        }
        wrap.addView(bars, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final TextView label = new TextView(activity);
        label.setTextSize(12.5f); label.setTypeface(Typeface.DEFAULT, Typeface.BOLD); label.setGravity(side); label.setPadding(0, dp(5), 0, 0);
        wrap.addView(label);
        box.addView(wrap);
        final int off = Color.argb(70, Color.red(pMuted), Color.green(pMuted), Color.blue(pMuted));
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable e) {
                String p = e.toString();
                if (p.isEmpty()) { wrap.setVisibility(View.GONE); return; }
                wrap.setVisibility(View.VISIBLE);
                int score = passwordScore(p);
                int filled = score >= 5 ? 4 : score == 4 ? 3 : score == 3 ? 2 : 1;
                int color = score >= 5 ? Color.rgb(46, 160, 110) : score >= 3 ? Color.rgb(224, 160, 60) : Color.rgb(224, 92, 92);
                for (int i = 0; i < 4; i++) {
                    GradientDrawable d = new GradientDrawable(); d.setCornerRadius(dp(2)); d.setColor(i < filled ? color : off);
                    seg[i].setBackground(d);
                }
                label.setTextColor(color);
                label.setText(score >= 5 ? t("كلمة المرور قوية", "Strong password") : score >= 3 ? t("كلمة المرور متوسطة، أضف ما ينقصها", "Fair password, add what is missing") : t("كلمة المرور ضعيفة", "Weak password"));
            }
        });
    }

    /** Eye button that shows / hides what is typed in a password box. */
    private View eyeToggle(final EditText input) {
        final ImageView eye = new ImageView(activity);
        final boolean[] shown = {false};
        eye.setPadding(dp(11), dp(13), dp(11), dp(13));
        eye.setImageDrawable(new LineIcon(ICON_EYE, pMuted));
        eye.setContentDescription(t("إظهار كلمة المرور", "Show password"));
        eye.setOnClickListener(v -> {
            shown[0] = !shown[0];
            int sel = input.getSelectionStart();
            input.setTransformationMethod(shown[0]
                    ? android.text.method.HideReturnsTransformationMethod.getInstance()
                    : android.text.method.PasswordTransformationMethod.getInstance());
            try { if (sel >= 0) input.setSelection(Math.min(sel, input.getText().length())); } catch (Throwable ignored) { }
            eye.setImageDrawable(new LineIcon(shown[0] ? ICON_EYE_OFF : ICON_EYE, shown[0] ? pLabel : pMuted));
            eye.setContentDescription(shown[0] ? t("إخفاء كلمة المرور", "Hide password") : t("إظهار كلمة المرور", "Show password"));
        });
        return eye;
    }

    private void showForm(String title, String description, List<Field> fields, String positive,
                          String neutral, Submit submit, Consumer<JSONObject> success, Runnable neutralAction,
                          final Opts opts) {
        if (closed || activity.isFinishing()) return;
        final int side = english ? Gravity.LEFT : Gravity.RIGHT;
        LinearLayout box = vbox();
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(dp(60), dp(60));
        heroLp.gravity = Gravity.CENTER_HORIZONTAL; heroLp.topMargin = dp(4); heroLp.bottomMargin = dp(12);
        box.addView(iconBadge(opts.icon != null ? opts.icon : inferIcon(fields), pLabel, 60, 28), heroLp);
        TextView desc = new TextView(activity);
        desc.setText(description); desc.setTextSize(14); desc.setTextColor(pMuted); desc.setLineSpacing(0, 1.15f);
        desc.setGravity(description.contains("\n\n") ? side : Gravity.CENTER_HORIZONTAL); desc.setPadding(0, 0, 0, dp(8)); box.addView(desc);
        List<EditText> inputs = new ArrayList<>();
        for (Field field : fields) {
            TextView label = new TextView(activity);
            label.setText(field.label); label.setTextSize(13); label.setTypeface(Typeface.DEFAULT, Typeface.BOLD); label.setGravity(side);
            label.setTextColor(pText); label.setPadding(dp(2), dp(12), dp(2), dp(6)); box.addView(label);
            EditText input = new EditText(activity);
            input.setSingleLine(true); input.setTextSize(16); input.setTextColor(pText); input.setGravity(side | Gravity.CENTER_VERTICAL);
            input.setHintTextColor(pMuted); input.setHint(field.label); input.setInputType(field.inputType);
            input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(field.maxLength)});
            input.setPadding(dp(16), 0, dp(16), 0); input.setBackground(inputBg());
            if ("token".equals(field.name)) { // verification code: big, centred, spaced digits
                input.setHint("000000"); input.setGravity(Gravity.CENTER); input.setTextSize(24); input.setTypeface(Typeface.DEFAULT_BOLD); input.setLetterSpacing(0.35f);
            } else {
                String[] li = "email".equals(field.name) ? ICON_MAILBOX : "password".equals(field.name) ? ICON_LOCK : "name".equals(field.name) ? ICON_USER : null;
                if (li != null) {
                    android.graphics.drawable.Drawable d = new LineIcon(li, pMuted); d.setBounds(0, 0, dp(20), dp(20));
                    input.setCompoundDrawablesRelative(d, null, null, null); input.setCompoundDrawablePadding(dp(10));
                }
            }
            if (opts.prefill != null && "name".equals(field.name)) { input.setText(opts.prefill); input.setSelection(input.getText().length()); }
            if (opts.prefills != null && opts.prefills.get(field.name) != null) { input.setText(opts.prefills.get(field.name)); input.setSelection(input.getText().length()); }
            if ("email".equals(field.name)) {
                input.setAutofillHints("emailAddress");
            }
            if ("password".equals(field.name)) {
                input.setAutofillHints("password");
                // Show / hide eye on the side opposite to the text start, so typing never runs under it.
                if (english) input.setPadding(dp(16), 0, dp(48), 0); else input.setPadding(dp(48), 0, dp(16), 0);
                android.widget.FrameLayout wrap = new android.widget.FrameLayout(activity);
                wrap.addView(input, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                wrap.addView(eyeToggle(input), new android.widget.FrameLayout.LayoutParams(dp(48), dp(52), (english ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL));
                box.addView(wrap, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
                if (field.strong) addStrengthMeter(box, input, side);
            } else {
                box.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
            }
            inputs.add(input);
            if ("email".equals(field.name) && opts.suggestEmails && input.getText().length() == 0) addEmailSuggestions(box, input, side);
        }
        final AlertDialog[] dlg = new AlertDialog[1];
        if (opts.forgotText != null && opts.forgotAction != null) {
            TextView forgot = new TextView(activity);
            forgot.setText(opts.forgotText); forgot.setTextSize(13.5f); forgot.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            forgot.setTextColor(pLabel); forgot.setGravity(side | Gravity.CENTER_VERTICAL); forgot.setMinHeight(dp(36));
            forgot.setPaintFlags(forgot.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            forgot.setOnClickListener(v -> {
                String typed = "";
                for (int i = 0; i < fields.size(); i++) if ("email".equals(fields.get(i).name)) typed = inputs.get(i).getText().toString().trim();
                if (dlg[0] != null) dlg[0].dismiss();
                opts.forgotAction.accept(typed);
            });
            box.addView(forgot, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        TextView error = new TextView(activity);
        error.setTextColor(Color.rgb(224, 92, 92)); error.setTextSize(12.5f); error.setGravity(side); error.setPadding(dp(12), dp(9), dp(12), dp(9)); error.setLineSpacing(0, 1.1f);
        GradientDrawable ebg = new GradientDrawable(); ebg.setCornerRadius(dp(12)); ebg.setColor(Color.argb(30, 224, 92, 92)); ebg.setStroke(dp(1), Color.argb(80, 224, 92, 92)); error.setBackground(ebg);
        LinearLayout.LayoutParams errLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); errLp.topMargin = dp(10);
        box.addView(error, errLp);
        hideWhenEmpty(error);
        Button go = new Button(activity); go.setText(positive); prominent(go);
        addBtn(box, go, 54, 18);
        if (opts.google) { addGoogleButton(box, error, dlg, true); }
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER);
        Button cancelButton = cancelBtn(t("إلغاء", "Cancel"), null);
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(0, dp(52), 1f);
        if (neutral != null) cancelLp.setMarginEnd(dp(10)); // gap only when a second button sits beside it
        row.addView(cancelButton, cancelLp);
        final Button neutralButton = neutral == null ? null : goldBtn(neutral, null);
        if (neutralButton != null) row.addView(neutralButton, new LinearLayout.LayoutParams(0, dp(52), 1f));
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(10); box.addView(row, rowLp);
        android.widget.ScrollView sv = new android.widget.ScrollView(activity); sv.addView(box);
        AlertDialog dialog = new AlertDialog.Builder(activity).setCustomTitle(titleView(title)).setView(sv).create();
        dlg[0] = dialog;

        // ---- "Resend code": one tap at a time, then a 60 s countdown (also kept if the dialog is reopened) ----
        final Runnable[] tick = {null};
        final String resendLabel = neutral;
        final java.util.function.IntConsumer startCountdown = secs -> {
            if (neutralButton == null) return;
            if (tick[0] != null) main.removeCallbacks(tick[0]);
            final long endAt = android.os.SystemClock.elapsedRealtime() + secs * 1000L;
            tick[0] = new Runnable() {
                @Override public void run() {
                    long leftMs = endAt - android.os.SystemClock.elapsedRealtime();
                    if (leftMs <= 0) { neutralButton.setEnabled(true); neutralButton.setAlpha(1f); neutralButton.setText(resendLabel); return; }
                    int left = (int) ((leftMs + 999L) / 1000L);
                    neutralButton.setEnabled(false); neutralButton.setAlpha(0.6f);
                    neutralButton.setText(t("إعادة الإرسال (" + left + ")", "Resend (" + left + "s)"));
                    main.postDelayed(this, 250);
                }
            };
            tick[0].run();
        };
        dialog.setOnDismissListener(d -> {
            if (tick[0] != null) main.removeCallbacks(tick[0]);
            if (opts.onDismiss != null) opts.onDismiss.onDismiss(d);
        });
        cancelButton.setOnClickListener(v -> dialog.dismiss());
        if (neutralButton != null) {
            if (opts.resend != null && opts.resendKey != null) {
                int left = cooldownLeft(opts.resendKey);
                if (left > 0) startCountdown.accept(left);
                neutralButton.setOnClickListener(v -> {
                    if (!neutralButton.isEnabled()) return;
                    neutralButton.setEnabled(false); neutralButton.setAlpha(0.6f); // no double taps while the request is in flight
                    error.setText("");
                    opts.resend.resend(result -> main.post(() -> {
                        if (closed || !dialog.isShowing()) return;
                        if (result.optBoolean("ok", false)) {
                            markSent(opts.resendKey);
                            toast(t("تم إرسال كود جديد إلى بريدك.", "A new code has been sent to your email."));
                            startCountdown.accept(RESEND_COOLDOWN_SEC);
                        } else if ("rate_limited".equals(result.optString("error"))) {
                            markSent(opts.resendKey);
                            error.setText(errorText("rate_limited"));
                            startCountdown.accept(RESEND_COOLDOWN_SEC);
                        } else {
                            error.setText(errorText(result.optString("error")));
                            neutralButton.setEnabled(true); neutralButton.setAlpha(1f);
                        }
                    }));
                });
            } else {
                neutralButton.setOnClickListener(v -> { if (neutralAction != null) neutralAction.run(); if (opts.neutralCloses) dialog.dismiss(); });
            }
        }
        go.setOnClickListener(v -> {
            Map<String, String> values = new HashMap<>();
            for (int i = 0; i < fields.size(); i++) {
                String raw = inputs.get(i).getText().toString();
                values.put(fields.get(i).name, "password".equals(fields.get(i).name) ? raw : raw.trim());
            }
            for (int i = 0; i < fields.size(); i++) {
                String value = values.get(fields.get(i).name);
                if (fields.get(i).strong && !value.isEmpty() && !isStrongPassword(value)) {
                    error.setText(passwordRulesText());
                    inputs.get(i).requestFocus(); return;
                }
                if ("name".equals(fields.get(i).name) && !value.isEmpty() && value.length() < 2) {
                    error.setText(t("اكتب اسمك (حرفان على الأقل).", "Enter your name (at least 2 characters)."));
                    inputs.get(i).requestFocus(); return;
                }
                if (value.isEmpty() || ("token".equals(fields.get(i).name) && !value.matches("[0-9]{6}"))
                        || ("password".equals(fields.get(i).name) && value.length() < 8)) {
                    error.setText(t("راجع الحقل المطلوب. كلمة المرور 8 أحرف على الأقل والكود 6 أرقام.", "Check the required field. Passwords need at least 8 characters and codes need 6 digits."));
                    inputs.get(i).requestFocus(); return;
                }
            }
            go.setEnabled(false); go.setAlpha(0.6f);
            submit.submit(values, result -> main.post(() -> {
                if (result.optBoolean("ok", false)) {
                    dialog.dismiss(); if (success != null) success.accept(result);
                } else {
                    error.setText(errorText(result.optString("error")));
                    go.setEnabled(true); go.setAlpha(1f);
                }
            }));
        });
        styleAndShow(dialog);
    }

    private void execute(String op, JSONObject args, Consumer<JSONObject> callback) {
        if (closed) return;
        authIo.execute(() -> {
            JSONObject request = new JSONObject();
            try {
                request.put("id", "native" + ids.incrementAndGet()); request.put("op", op);
                if (args != null) {
                    java.util.Iterator<String> it = args.keys();
                    while (it.hasNext()) { String key = it.next(); request.put(key, args.opt(key)); }
                }
            } catch (Exception ignored) { }
            JSONObject result = auth.execute(request);
            main.post(() -> { if (!closed && callback != null) callback.accept(result); });
        });
    }

    private void styleAndShow(AlertDialog dialog) {
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(roundPanel(), dp(6)));
            dialog.getWindow().setDimAmount(0.55f);
        }
        TextView message = dialog.findViewById(android.R.id.message);
        android.view.Window w = dialog.getWindow();
        if (message == null && w != null) {
            android.graphics.drawable.Drawable bg = roundPanel();
            if (bg instanceof android.graphics.drawable.GradientDrawable) ((android.graphics.drawable.GradientDrawable) bg).setCornerRadius(0);
            w.setBackgroundDrawable(bg);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        if (message != null) { message.setTextColor(pMuted); message.setTextSize(14.5f); message.setLineSpacing(0, 1.2f); message.setGravity(english ? Gravity.LEFT : Gravity.RIGHT); }
        // built-in buttons (confirm dialogs): the same two button styles as everywhere else
        Button pos = dialog.getButton(DialogInterface.BUTTON_POSITIVE), neg = dialog.getButton(DialogInterface.BUTTON_NEGATIVE), neu = dialog.getButton(DialogInterface.BUTTON_NEUTRAL);
        if (pos != null) prominent(pos);
        if (neg != null) secondary(neg, pText);
        if (neu != null) secondary(neu, pText);
        for (Button bt : new Button[]{pos, neg, neu}) {
            if (bt == null) continue;
            ViewGroup.LayoutParams lp = bt.getLayoutParams();
            if (lp instanceof ViewGroup.MarginLayoutParams) { ((ViewGroup.MarginLayoutParams) lp).setMargins(dp(4), dp(4), dp(4), dp(8)); bt.setLayoutParams(lp); }
            bt.setMinHeight(dp(48));
        }
        if (dialog.getWindow() != null) applyFont(dialog.getWindow().getDecorView());
    }
    private LinearLayout vbox() {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(6), dp(22), dp(14));
        return box;
    }
    /** Dialog title row: app logo + title. */
    private View titleView(String title) { return titleView(title, false); }
    /** oneLine: the whole title stays on a single line; the text shrinks (down to 11sp) instead of wrapping. */
    private View titleView(String title, boolean oneLine) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutDirection(english ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        row.setPadding(dp(24), dp(24), dp(24), dp(8));
        android.graphics.Bitmap bmp = null;
        try (java.io.InputStream in = activity.getAssets().open(charcoalTheme ? "www/images/app-logo-charcoal.png" : "www/images/app-logo.png")) {
            bmp = android.graphics.BitmapFactory.decodeStream(in);
        } catch (Exception ignored) { }
        if (bmp != null) {
            ImageView logo = new ImageView(activity);
            logo.setImageBitmap(bmp); logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            logo.setClipToOutline(true);
            logo.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(13)); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(42), dp(42));
            lp.setMarginEnd(dp(14)); row.addView(logo, lp);
        }
        TextView tv = new TextView(activity);
        tv.setText(title); tv.setTextSize(19); tv.setTypeface(Typeface.DEFAULT_BOLD); tv.setTextColor(pText);
        tv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL); tv.setTextDirection(View.TEXT_DIRECTION_LOCALE);
        if (oneLine) {
            tv.setSingleLine(true); tv.setMaxLines(1);
            if (android.os.Build.VERSION.SDK_INT >= 26) tv.setAutoSizeTextTypeUniformWithConfiguration(11, 19, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            else tv.setTextSize(15);
        }
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }
    private void addBtn(LinearLayout box, Button b, int heightDp, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp >= 46 ? 52 : heightDp));
        lp.topMargin = dp(topDp >= 8 ? 10 : topDp); box.addView(b, lp);
    }
    private void flat(Button b) { b.setStateListAnimator(null); b.setElevation(0); b.setAllCaps(false); b.setStateListAnimator(null); }
    /** The main action: solid accent colour, white text. */
    private void prominent(Button b) {
        GradientDrawable d = new GradientDrawable(); d.setColor(pAcc); d.setCornerRadius(dp(16));
        flat(b); b.setBackground(d); b.setTextColor(Color.WHITE); b.setTextSize(16);
    }
    /** Every other button (cancel, close, resend, delete, options...): the same quiet filled shape with a hairline. */
    private void secondary(Button b, int textColor) {
        GradientDrawable d = new GradientDrawable(); d.setColor(pInput); d.setCornerRadius(dp(16)); d.setStroke(dp(1), pLine);
        flat(b); b.setBackground(d); b.setTextColor(textColor); b.setTextSize(15);
    }
    private Button outlineBtn(String text, int color, Runnable action) {
        Button b = new Button(activity); b.setText(text); secondary(b, pText);
        if (action != null) b.setOnClickListener(v -> action.run());
        return b;
    }
    private Button cancelBtn(String text, Runnable action) { return outlineBtn(text, pText, action); }
    private Button goldBtn(String text, Runnable action) { return outlineBtn(text, pText, action); }
    private Button flatBtn(String text, int color, Runnable action) {
        Button b = new Button(activity);
        b.setText(text); flat(b); b.setBackgroundColor(Color.TRANSPARENT); b.setTextColor(color); b.setTextSize(14.5f);
        if (action != null) b.setOnClickListener(v -> action.run());
        return b;
    }
    private GradientDrawable roundInput() { GradientDrawable d = new GradientDrawable(); d.setColor(pInput); d.setCornerRadius(dp(16)); d.setStroke(dp(1), pLine); return d; }
    /** Text field: hairline normally, accent border while typing. */
    private android.graphics.drawable.Drawable inputBg() {
        GradientDrawable on = new GradientDrawable(); on.setColor(pInput); on.setCornerRadius(dp(16)); on.setStroke(dp(2), pAcc);
        android.graphics.drawable.StateListDrawable sl = new android.graphics.drawable.StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_focused}, on);
        sl.addState(new int[]{}, roundInput());
        return sl;
    }
    private GradientDrawable roundPanel() { GradientDrawable d = new GradientDrawable(); d.setColor(pPanel); d.setCornerRadius(dp(28)); d.setStroke(dp(1), pLine); return d; }
    private int dp(int value) { return Math.round(value * activity.getResources().getDisplayMetrics().density); }
    private void toast(String text) { if (!closed) Toast.makeText(activity, text, Toast.LENGTH_LONG).show(); }
    private static JSONObject json(String... values) { JSONObject o = new JSONObject(); try { for (int i = 0; i + 1 < values.length; i += 2) o.put(values[i], values[i + 1]); } catch (Exception ignored) { } return o; }
    private static void put(JSONObject o, String key, Object value) { try { o.put(key, value); } catch (Exception ignored) { } }
    private String errorText(String code) {
        if ("login_locked".equals(code)) return t("محاولات خاطئة كثيرة. حاول مرة أخرى بعد " + waitText(lockSecs) + ".", "Too many wrong attempts. Try again in " + waitText(lockSecs) + ".");
        if ("google_not_configured".equals(code)) return t("الدخول بـ Google لم يُجهَّز بعد في هذه النسخة. استخدم البريد الإلكتروني حاليًا.", "Google sign-in is not set up in this version yet. Please use your email for now.");
        if ("google_unavailable".equals(code)) return t("لا يوجد حساب Google على هذا الهاتف، أو خدمات Google Play غير متاحة. أضف حسابك من إعدادات الهاتف ثم أعد المحاولة.", "No Google account was found on this phone, or Google Play services are unavailable. Add your account in phone settings and try again.");
        if ("google_not_enabled".equals(code)) return t("الدخول بـ Google غير مفعّل على الخادم بعد.", "Google sign-in is not enabled on the server yet.");
        if ("google_failed".equals(code)) return t("تعذّر الدخول باستخدام Google. حاول مرة أخرى.", "Google sign-in could not be completed. Please try again.");
        if ("network_error".equals(code)) return t("تعذّر الاتصال بالخادم. تحقق من الإنترنت.", "Could not reach the server. Check your internet connection.");
        if ("invalid_credentials".equals(code)) return t("البريد الإلكتروني أو كلمة المرور غير صحيحة.", "The email or password is incorrect.");
        if ("email_not_confirmed".equals(code)) return t("البريد لم يتم تأكيده بعد.", "Your email is not confirmed yet.");
        if ("already_registered".equals(code)) return t("هذا البريد مسجل بالفعل.", "This email is already registered.");
        if ("invalid_otp".equals(code)) return t("كود التحقق غير صحيح.", "The verification code is incorrect.");
        if ("otp_expired".equals(code)) return t("انتهت صلاحية الكود. اطلب كودًا جديدًا.", "The code expired. Request a new one.");
        if ("rate_limited".equals(code)) return t("طلبات كثيرة. انتظر قليلًا ثم حاول.", "Too many requests. Wait a little and try again.");
        if ("reauthentication_required".equals(code)) return t("يلزم إعادة تأكيد هويتك قبل حذف الحساب. حاول مرة أخرى.", "Reauthentication is required before deleting this account. Please try again.");
        if ("keystore_unavailable".equals(code)) return t("التخزين الآمن غير متاح مؤقتًا.", "Secure storage is temporarily unavailable.");
        if ("secure_storage_failed".equals(code)) return t("تعذّر حفظ الجلسة بأمان على هذا الجهاز.", "The session could not be saved securely on this device.");
        if ("weak_password".equals(code)) return passwordRulesText();
        if ("invalid_name".equals(code)) return t("اكتب اسمك (من حرفين إلى 60 حرفًا).", "Enter your name (2 to 60 characters).");
        if ("invalid_input".equals(code)) return t("راجع البيانات. كلمة المرور لا تقل عن 8 أحرف.", "Check the details. Passwords must be at least 8 characters.");
        if ("user_email_unavailable".equals(code)) return t("تعذّر قراءة بريد الحساب لتأكيد الحذف.", "Could not read the account email to confirm deletion.");
        return t("تعذّر إكمال الطلب. حاول مرة أخرى.", "The request could not be completed. Please try again.");
    }
    private String passwordRulesText() {
        return t("كلمة المرور: 8 أحرف على الأقل، وتحتوي على حرف كبير (A-Z) وحرف صغير (a-z) ورقم (0-9) ورمز مثل # أو @ أو !",
                "Password: at least 8 characters with an uppercase letter (A-Z), a lowercase letter (a-z), a number (0-9) and a symbol such as # @ !");
    }
    static boolean isStrongPassword(String p) {
        return p != null && p.length() >= 8 && p.length() <= 128
                && p.matches(".*\\p{Lu}.*") && p.matches(".*\\p{Ll}.*") && p.matches(".*\\p{Nd}.*")
                && p.matches(".*[^\\p{L}\\p{N}\\s].*");
    }
    private interface Submit { void submit(Map<String, String> values, Consumer<JSONObject> callback); }
    private static final class Field {
        final String name, label; final int inputType, maxLength; final boolean strong;
        Field(String name, String label, int inputType, int maxLength) { this(name, label, inputType, maxLength, false); }
        Field(String name, String label, int inputType, int maxLength, boolean strong) { this.name = name; this.label = label; this.inputType = inputType; this.maxLength = maxLength; this.strong = strong; }
    }
}
