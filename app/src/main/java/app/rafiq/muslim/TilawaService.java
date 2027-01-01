package app.rafiq.muslim;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.media.PlaybackParams;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * "روضة التلاوة" player. Plays the chosen surah natively (foreground service + MediaSession), so it keeps going when the app
 * is left, swiped away or the screen is locked, and shows the standard Android media notification (sheikh photo, surah,
 * reciter, previous / play-pause / next, close). The in-app player and the home-screen widget both drive this same service.
 */
public class TilawaService extends Service implements MediaPlayer.OnPreparedListener, MediaPlayer.OnCompletionListener, MediaPlayer.OnErrorListener, AudioManager.OnAudioFocusChangeListener {
    static final String A_PLAY = "app.rafiq.muslim.TL_PLAY", A_TOGGLE = "app.rafiq.muslim.TL_TOGGLE", A_NEXT = "app.rafiq.muslim.TL_NEXT",
            A_PREV = "app.rafiq.muslim.TL_PREV", A_REW = "app.rafiq.muslim.TL_REW", A_FWD = "app.rafiq.muslim.TL_FWD", A_STOP = "app.rafiq.muslim.TL_STOP", A_APP = "app.rafiq.muslim.TL_APP",
            A_SHUF = "app.rafiq.muslim.TL_SHUF", A_REP = "app.rafiq.muslim.TL_REP", A_SPEED = "app.rafiq.muslim.TL_SPEED";
    private static final float[] SPEEDS = {1f, 1.25f, 1.5f, 2f, 0.75f};
    static final String CH = "tilawa_media";
    static final int NID = 7301;
    private static final long IDLE_STOP_MS = 30L * 60 * 1000;

    /** Receives state changes (the page listens while the app is on screen). */
    interface Listener { void onEvent(String json); }
    static volatile Listener listener;
    static volatile boolean alive = false;
    /** Sleep timer: the running service (same process) and "stop when the current surah ends". */
    private static volatile TilawaService inst;
    private static volatile boolean stopAfterSurah = false;
    private static volatile String lastJson = "{\"st\":\"idle\"}";

    static String snapshot() { return alive ? lastJson : "{\"st\":\"idle\"}"; }

    // ----- downloaded clips handed over by the page (they live in the page's IndexedDB, so the page copies them here to play natively) -----
    static File cacheFile(Context c, String key) {
        File d = new File(c.getCacheDir(), "tl");
        if (!d.exists()) d.mkdirs();
        return new File(d, String.valueOf(key).replaceAll("[^A-Za-z0-9_-]", "_") + ".mp3");
    }

    static void trimCache(Context c) {
        File[] fs = new File(c.getCacheDir(), "tl").listFiles();
        if (fs == null) return;
        long tot = 0; for (File f : fs) tot += f.length();
        java.util.Arrays.sort(fs, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        for (int i = 0; i < fs.length && tot > 400L * 1024 * 1024; i++) { tot -= fs[i].length(); fs[i].delete(); }
    }

    private MediaPlayer mp;
    private boolean prepared, resumeOnGain, ducked;
    private volatile float gain = 1f; // sleep-timer fade (1 = full volume)
    private long fadeT0, fadeMs;
    private AudioManager am;
    private AudioFocusRequest focusReq;
    private MediaSession session;
    private final Handler main = new Handler(Looper.getMainLooper());
    private int pendingNext = 0, tickN = 0;
    private Bitmap nbBig, nbSmall, nbArt;
    private long bgSeed = System.nanoTime();
    private String nbKey = "";

    // playback context (sent by the page; the widget fills it from its own snapshot)
    private String rid = "", mid = "", rname = "", server = "", photoUrl = "", mono = "", c1 = "#1f7a55", c2 = "#0b3d2a", cacheKey = "";
    private JSONArray list, names;
    private int n = 114, cur = 1;
    private Bitmap art;
    private String artKey = "";
    private Bitmap cover;
    private String coverKey = "";
    private boolean artPhoto = false, announced = false;
    static final String CH_ANN = "tilawa_announce";
    static final int NID_ANN = 7302;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (mp != null && prepared) {
                try { if (mp.isPlaying()) { emit("play"); if ((++tickN & 1) == 0) refreshNotif(); main.postDelayed(this, 500); } } catch (Exception ignored) { }
            }
        }
    };
    private final Runnable idleStop = new Runnable() { @Override public void run() { stopAll("idle"); } };
    private final BroadcastReceiver noisy = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { if (isPlaying()) pausePlayer(false); } // headphones unplugged
    };

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        alive = true;
        inst = this;
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        session = new MediaSession(this, "RafiqTilawa");
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { resumePlayer(); }
            @Override public void onPause() { pausePlayer(false); }
            @Override public void onSkipToNext() { step(1); }
            @Override public void onSkipToPrevious() { step(-1); }
            @Override public void onSeekTo(long pos) { seek((int) pos); }
            @Override public void onStop() { stopAll("idle"); }
            @Override public void onFastForward() { skipBy(10000); }
            @Override public void onRewind() { skipBy(-10000); }
            @Override public void onCustomAction(String action, android.os.Bundle extras) {
                if (A_FWD.equals(action)) skipBy(10000); else if (A_REW.equals(action)) skipBy(-10000);
            }
        });
        session.setSessionActivity(WidgetUpdater.open(this, 108, "tilawa"));
        session.setActive(true);
        IntentFilter f = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(noisy, f, Context.RECEIVER_NOT_EXPORTED); else registerReceiver(noisy, f);
    }

    @Override public int onStartCommand(Intent in, int flags, int startId) {
        String a = in == null ? A_STOP : in.getAction();
        startFg(); // must be called right after startForegroundService
        if (A_APP.equals(a)) app(in.getStringExtra("j"));
        else if (A_PLAY.equals(a)) { fromWidget(); startPlay(WidgetData.tlCur(this)); }
        else if (A_TOGGLE.equals(a)) toggle();
        else if (A_NEXT.equals(a)) step(1);
        else if (A_PREV.equals(a)) step(-1);
        else if (A_SHUF.equals(a)) { WidgetData.prefs(this).edit().putBoolean("tl_shuf", !WidgetData.prefs(this).getBoolean("tl_shuf", false)).apply(); publish(); }
        else if (A_REP.equals(a)) { WidgetData.prefs(this).edit().putBoolean("tl_rep", !WidgetData.prefs(this).getBoolean("tl_rep", false)).apply(); publish(); }
        else if (A_SPEED.equals(a)) { cycleSpeed(); publish(); }
        else stopAll("idle");
        return START_NOT_STICKY;
    }

    // ---------- commands from the page ----------
    private void app(String json) {
        try {
            JSONObject o = new JSONObject(json == null ? "{}" : json);
            String cmd = o.optString("cmd");
            if ("play".equals(cmd)) {
                stopAfterSurah = false;
                rid = o.optString("rid"); mid = o.optString("mid"); rname = o.optString("rname"); server = o.optString("server");
                photoUrl = o.optString("photo"); mono = o.optString("mono"); c1 = o.optString("c1", "#1f7a55"); c2 = o.optString("c2", "#0b3d2a");
                list = o.optJSONArray("list"); names = o.optJSONArray("names"); n = Math.max(1, o.optInt("n", 114));
                cacheKey = o.optString("file");
                SharedPreferences.Editor e = WidgetData.prefs(this).edit();
                e.putString("tl_ctx_r", rname).putString("tl_ctx_photo", photoUrl).putString("tl_ctx_mono", mono).putString("tl_ctx_c1", c1).putString("tl_ctx_c2", c2).apply();
                startPlay(o.optInt("sid", 1));
            } else if ("art".equals(cmd)) { photoUrl = o.optString("photo", photoUrl); WidgetData.prefs(this).edit().putString("tl_ctx_photo", photoUrl).apply(); loadArt();
            } else if ("resume".equals(cmd)) resumePlayer();
            else if ("pause".equals(cmd)) pausePlayer(false);
            else if ("toggle".equals(cmd)) toggle();
            else if ("seek".equals(cmd)) seek(o.optInt("ms", 0));
            else if ("next".equals(cmd)) step(1);
            else if ("prev".equals(cmd)) step(-1);
            else if ("snapshot".equals(cmd)) emit(WidgetData.prefs(this).getString("tl_state", "idle"));
            else if ("stop".equals(cmd)) stopAll("idle");
        } catch (Exception e) { Diag.log(this, "TILAWA_ERR", "cmd " + e); }
    }

    /** Widget started the playback: take everything from the widget snapshot (+ the last photo the app gave for the same reciter). */
    private void fromWidget() {
        JSONObject tl = WidgetData.snap(this).optJSONObject("tl");
        server = tl == null ? "" : tl.optString("server", "");
        rname = tl == null ? "" : tl.optString("r", "");
        list = tl == null ? null : tl.optJSONArray("list");
        names = tl == null ? null : tl.optJSONArray("names");
        n = 114; rid = ""; mid = ""; cacheKey = "";
        SharedPreferences p = WidgetData.prefs(this);
        if (!rname.isEmpty() && rname.equals(p.getString("tl_ctx_r", ""))) {
            photoUrl = p.getString("tl_ctx_photo", ""); mono = p.getString("tl_ctx_mono", "");
            c1 = p.getString("tl_ctx_c1", "#1f7a55"); c2 = p.getString("tl_ctx_c2", "#0b3d2a");
        } else { photoUrl = ""; mono = ""; }
    }

    // ---------- helpers on the context ----------
    private String nameOf(int id) {
        String s = names != null ? names.optString(id - 1, "") : WidgetData.tlSurahName(this, id);
        return s == null ? "" : s;
    }

    private int stepId(int from, int dir) {
        if (names == null && list == null) return WidgetData.tlStep(this, from, dir);
        for (int s = from + dir; s >= 1 && s <= n; s += dir) {
            if (list == null || list.length() == 0) return s;
            for (int i = 0; i < list.length(); i++) if (list.optInt(i) == s) return s;
        }
        return from;
    }

    private String urlFor(int id) {
        if (server.isEmpty()) return WidgetData.tlUrl(this, id);
        String s = server.endsWith("/") ? server : server + "/";
        return s + String.format(Locale.US, "%03d", id) + ".mp3";
    }

    private File localFor(int id) {
        if (rid.isEmpty()) return null;
        File f = cacheFile(this, rid + ":" + mid + ":" + id);
        return f.exists() && f.length() > 30000 ? f : null;
    }

    private boolean online() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Exception e) { return true; }
    }

    private boolean isPlaying() { try { return mp != null && prepared && mp.isPlaying(); } catch (Exception e) { return false; } }

    private String state() { return WidgetData.prefs(this).getString("tl_state", "idle"); }

    // ---------- notification + media session ----------
    private PendingIntent act(int rc, String action) {
        return PendingIntent.getService(this, rc, new Intent(this, TilawaService.class).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification.Action action(int icon, String title, PendingIntent pi) {
        return new Notification.Action.Builder(Icon.createWithResource(this, icon), title, pi).build();
    }

    private Notification notif() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CH) == null) {
            NotificationChannel ch = new NotificationChannel(CH, "تشغيل التلاوة", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false); ch.setSound(null, null);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }
        String st = state();
        boolean playing = "play".equals(st) || "load".equals(st);
        String nm1 = nameOf(cur);
        Notification.Builder b = new Notification.Builder(this, CH)
                .setSmallIcon(R.drawable.ic_tl_status)
                .setContentTitle(nm1.isEmpty() ? "روضة التلاوة" : "سورة " + nm1)
                .setContentText(rname.isEmpty() ? (playing ? "جارٍ التشغيل" : "متوقف مؤقتًا") : rname)
                .setSubText("روضة التلاوة")
                .setColor(0xFF0E3F2E)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setShowWhen(false)
                .setOngoing(playing).setOnlyAlertOnce(true)
                .setContentIntent(WidgetUpdater.open(this, 108, "tilawa"));
        // custom player card (blurred cover background, rounded artwork, transport buttons, progress bar, shuffle / speed / repeat)
        Bitmap src = coverArt(nm1);
        if (src == null) src = art;
        RemoteViews big = tnViews(R.layout.tl_notif_big, src, true, nm1, playing);
        RemoteViews small = tnViews(R.layout.tl_notif_small, src, false, nm1, playing);
        b.setCustomContentView(small).setCustomBigContentView(big).setCustomHeadsUpContentView(small);
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b.build();
    }



    private void refreshNotif() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NID, notif());
        } catch (Exception ignored) { }
    }

    private static String clock(int ms) {
        int t = Math.max(0, ms) / 1000;
        int h = t / 3600, m = (t % 3600) / 60, sec = t % 60;
        return h > 0 ? String.format(Locale.US, "%d:%02d:%02d", h, m, sec) : String.format(Locale.US, "%d:%02d", m, sec);
    }

    private float speed() {
        float v = WidgetData.prefs(this).getFloat("tl_speed", 1f);
        for (float f : SPEEDS) if (Math.abs(f - v) < 0.01f) return f;
        return 1f;
    }

    private static String speedLabel(float v) {
        String s = (v == Math.floor(v)) ? String.valueOf((int) v) : String.valueOf(v);
        return s + "\u00D7";
    }

    private void cycleSpeed() {
        float v = speed();
        int i = 0;
        for (int k = 0; k < SPEEDS.length; k++) if (SPEEDS[k] == v) i = k;
        float nx = SPEEDS[(i + 1) % SPEEDS.length];
        WidgetData.prefs(this).edit().putFloat("tl_speed", nx).apply();
        applySpeed();
    }

    /** Applied only while playing: on some Android versions changing the speed of a paused MediaPlayer starts it. */
    private void applySpeed() {
        try { if (mp != null && prepared && mp.isPlaying()) mp.setPlaybackParams(new PlaybackParams().setSpeed(speed())); } catch (Exception ignored) { }
    }

    private int pickShuffle() {
        java.util.ArrayList<Integer> c = new java.util.ArrayList<>();
        if (list != null && list.length() > 0) { for (int i = 0; i < list.length(); i++) if (list.optInt(i) != cur) c.add(list.optInt(i)); }
        else for (int i = 1; i <= n; i++) if (i != cur) c.add(i);
        if (c.isEmpty()) return cur;
        return c.get((int) (Math.random() * c.size()));
    }

    private RemoteViews tnViews(int layout, Bitmap src, boolean big, String surah, boolean playing) {
        RemoteViews rv = new RemoteViews(getPackageName(), layout);
        ensureNb(src);
        Bitmap bg = big ? nbBig : nbSmall;
        if (bg != null) rv.setImageViewBitmap(R.id.tn_bg, bg);
        if (nbArt != null) rv.setImageViewBitmap(R.id.tn_art, nbArt);
        rv.setTextViewText(R.id.tn_title, surah.isEmpty() ? "روضة التلاوة" : "سورة " + surah);
        rv.setTextViewText(R.id.tn_sub, rname.isEmpty() ? (playing ? "جارٍ التشغيل" : "متوقف مؤقتًا") : rname);
        rv.setImageViewResource(R.id.tn_play, playing ? R.drawable.tl_ic_pause : R.drawable.tl_ic_play);
        rv.setOnClickPendingIntent(R.id.tn_play, act(12, A_TOGGLE));
        rv.setOnClickPendingIntent(R.id.tn_prev, act(13, A_PREV));
        rv.setOnClickPendingIntent(R.id.tn_next, act(15, A_NEXT));
        if (!big) {
            // collapsed card: thin translucent progress bar for the elapsed time
            int pos0 = 0, dur0 = 0;
            try { if (mp != null && prepared) { pos0 = mp.getCurrentPosition(); dur0 = mp.getDuration(); } } catch (Exception ignored) { }
            rv.setProgressBar(R.id.tn_bar, 1000, dur0 > 0 ? (int) (1000L * pos0 / dur0) : 0, false);
            return rv;
        }
        // "٧ من ١١٤": position inside the chosen list (or the 114 surahs)
        int idx = cur, tot = n;
        if (list != null && list.length() > 0) {
            tot = list.length(); idx = 1;
            for (int i = 0; i < list.length(); i++) if (list.optInt(i) == cur) { idx = i + 1; break; }
        }
        rv.setTextViewText(R.id.tn_count, "روضة التلاوة — " + arDigits(idx) + " من " + arDigits(tot));
        rv.setTextViewText(R.id.tn_app, "رفيق المسلم");
        int pos = 0, dur = 0;
        try { if (mp != null && prepared) { pos = mp.getCurrentPosition(); dur = mp.getDuration(); } } catch (Exception ignored) { }
        rv.setTextViewText(R.id.tn_pos, clock(pos));
        rv.setTextViewText(R.id.tn_rem, "-" + clock(Math.max(0, dur - pos)));
        rv.setProgressBar(R.id.tn_bar, 1000, dur > 0 ? (int) (1000L * pos / dur) : 0, false);
        SharedPreferences p = WidgetData.prefs(this);
        boolean shuf = p.getBoolean("tl_shuf", false), rep = p.getBoolean("tl_rep", false);
        rv.setInt(R.id.tn_shuf, "setBackgroundResource", shuf ? R.drawable.tl_btn_on : R.drawable.tl_btn_off);
        rv.setInt(R.id.tn_shuf, "setColorFilter", shuf ? 0xFF1C1B24 : 0xFFEDEBF7);
        rv.setInt(R.id.tn_rep, "setBackgroundResource", rep ? R.drawable.tl_btn_on : R.drawable.tl_btn_off);
        rv.setInt(R.id.tn_rep, "setColorFilter", rep ? 0xFF1C1B24 : 0xFFEDEBF7);
        rv.setTextViewText(R.id.tn_speed, speedLabel(speed()));
        rv.setOnClickPendingIntent(R.id.tn_shuf, act(16, A_SHUF));
        rv.setOnClickPendingIntent(R.id.tn_rep, act(17, A_REP));
        rv.setOnClickPendingIntent(R.id.tn_speed, act(18, A_SPEED));
        rv.setOnClickPendingIntent(R.id.tn_close, act(14, A_STOP));
        return rv;
    }

    /** Builds (and caches) the blurred backgrounds + the rounded artwork; recomputed only when the picture changes, not on every progress tick. */
    private void ensureNb(Bitmap src) {
        if (src == null) return;
        String key = System.identityHashCode(src) + "|" + src.getWidth() + "|" + cur + "|" + bgSeed;
        if (key.equals(nbKey) && nbBig != null) return;
        nbKey = key;
        nbBig = blurBg(src, 720, 330);
        nbSmall = blurBg(src, 720, 130);
        nbArt = roundArt(src, 300, 26);
    }

    /** Frosted background like the iOS player: the main colors are taken from the sheikh's picture and painted as big soft blobs at random
     *  spots (a new random layout for every surah), then blurred heavily and tinted dark so the white text stays readable. */
    private Bitmap blurBg(Bitmap src, int w, int h) {
        try {
            int[] pal = palette(src);
            java.util.Random rnd = new java.util.Random(bgSeed);
            int tw = 64, th = Math.max(8, Math.round(64f * h / w));
            Bitmap tiny = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888);
            Canvas tc = new Canvas(tiny);
            tc.drawColor(pal[0]);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            for (int i = 0; i < 6; i++) {
                int col = pal[1 + (i % 4)] & 0x00FFFFFF;
                float cx = tw * (-0.1f + 1.2f * rnd.nextFloat());
                float cy = th * (-0.2f + 1.4f * rnd.nextFloat());
                float r = tw * (0.35f + 0.45f * rnd.nextFloat());
                p.setShader(new android.graphics.RadialGradient(cx, cy, r, col | 0xD9000000, col, Shader.TileMode.CLAMP));
                tc.drawCircle(cx, cy, r, p);
            }
            p.setShader(null);
            int[] px = new int[tw * th];
            tiny.getPixels(px, 0, tw, 0, 0, tw, th);
            for (int i = 0; i < 3; i++) boxBlur(px, tw, th, 5);
            tiny.setPixels(px, 0, tw, 0, 0, tw, th);
            Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bm);
            cv.drawBitmap(tiny, new Rect(0, 0, tw, th), new Rect(0, 0, w, h), p);
            p.setColor(0x4D0C0A16); cv.drawRect(0, 0, w, h, p);                         // dark tint (light enough to keep the colors visible)
            p.setShader(new LinearGradient(0, 0, 0, h, 0x10FFFFFF, 0x33000000, Shader.TileMode.CLAMP));
            cv.drawRect(0, 0, w, h, p);                                                 // slightly lighter top -> darker bottom
            p.setShader(null);
            return bm;
        } catch (Throwable e) { Diag.log(this, "TILAWA_ERR", "nbg " + e); return null; }
    }

    /** [0] = dark base (from the picture's average color), [1..4] = the most vivid, clearly different colors found in the picture. */
    private static int[] palette(Bitmap src) {
        int n = 24;
        Bitmap sm = Bitmap.createScaledBitmap(src, n, n, true);
        int[] px = new int[n * n];
        sm.getPixels(px, 0, n, 0, 0, n, n);
        float[] hsv = new float[3];
        long ar = 0, ag = 0, ab = 0;
        java.util.ArrayList<float[]> cand = new java.util.ArrayList<>();
        for (int v : px) {
            ar += Color.red(v); ag += Color.green(v); ab += Color.blue(v);
            Color.colorToHSV(v, hsv);
            if (hsv[1] > 0.22f && hsv[2] > 0.22f) cand.add(new float[]{hsv[0], hsv[1], hsv[2], hsv[1] * hsv[2]});
        }
        float[] ah = new float[3];
        Color.colorToHSV(Color.rgb((int) (ar / px.length), (int) (ag / px.length), (int) (ab / px.length)), ah);
        java.util.Collections.sort(cand, (a, b) -> Float.compare(b[3], a[3]));
        int[] out = new int[5];
        float[] hues = new float[4];
        int got = 0;
        for (float[] c : cand) {
            boolean ok = true;
            for (int i = 0; i < got; i++) { float d = Math.abs(c[0] - hues[i]); if (Math.min(d, 360f - d) < 28f) { ok = false; break; } }
            if (!ok) continue;
            hues[got] = c[0];
            out[1 + got] = Color.HSVToColor(new float[]{c[0], Math.max(0.55f, Math.min(1f, c[1] * 1.1f)), Math.max(0.6f, Math.min(0.95f, c[2] + 0.15f))});
            if (++got == 4) break;
        }
        // grey / single-color photo: fill the rest with shifted variants of the average hue
        float bs = Math.max(ah[1], 0.45f);
        for (int i = got; i < 4; i++) out[1 + i] = Color.HSVToColor(new float[]{(ah[0] + (i - got) * 24f + 360f) % 360f, bs, 0.55f + 0.1f * i});
        out[0] = Color.HSVToColor(new float[]{ah[0], Math.min(1f, ah[1] + 0.1f), 0.22f});
        return out;
    }

    private static void boxBlur(int[] a, int w, int h, int r) {
        int[] t = new int[a.length];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int sa = 0, sr = 0, sg = 0, sb = 0, c = 0;
            for (int k = -r; k <= r; k++) { int xx = Math.max(0, Math.min(w - 1, x + k)); int v = a[y * w + xx]; sa += v >>> 24; sr += (v >> 16) & 255; sg += (v >> 8) & 255; sb += v & 255; c++; }
            t[y * w + x] = ((sa / c) << 24) | ((sr / c) << 16) | ((sg / c) << 8) | (sb / c);
        }
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int sa = 0, sr = 0, sg = 0, sb = 0, c = 0;
            for (int k = -r; k <= r; k++) { int yy = Math.max(0, Math.min(h - 1, y + k)); int v = t[yy * w + x]; sa += v >>> 24; sr += (v >> 16) & 255; sg += (v >> 8) & 255; sb += v & 255; c++; }
            a[y * w + x] = ((sa / c) << 24) | ((sr / c) << 16) | ((sg / c) << 8) | (sb / c);
        }
    }

    /** Square artwork with rounded corners (cropped from the top: faces sit near the top). */
    private Bitmap roundArt(Bitmap src, int size, float radius) {
        try {
            Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bm);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            cv.drawRoundRect(new RectF(0, 0, size, size), radius, radius, p);
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
            int s = Math.min(src.getWidth(), src.getHeight());
            cv.drawBitmap(src, new Rect((src.getWidth() - s) / 2, 0, (src.getWidth() - s) / 2 + s, s), new Rect(0, 0, size, size), p);
            return bm;
        } catch (Throwable e) { return null; }
    }

    /** Short heads-up banner + status-bar icon when a session starts, so it is clear that the audio comes from "روضة التلاوة" inside رفيق المسلم. Shown once per session, not on every surah change. */
    private void announce() {
        if (announced) return;
        announced = true;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CH_ANN) == null) {
                NotificationChannel ch = new NotificationChannel(CH_ANN, "تنبيه بدء التلاوة", NotificationManager.IMPORTANCE_HIGH);
                ch.setShowBadge(false); ch.setSound(null, null); ch.enableVibration(false);
                ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                nm.createNotificationChannel(ch);
            }
            String nm1 = nameOf(cur);
            String what = nm1.isEmpty() ? "جارٍ تشغيل التلاوة" : "جارٍ تشغيل سورة " + nm1;
            if (!rname.isEmpty()) what += " · " + rname;
            Notification.Builder b = new Notification.Builder(this, CH_ANN)
                    .setSmallIcon(R.drawable.ic_tl_status)
                    .setContentTitle("روضة التلاوة · رفيق المسلم")
                    .setContentText(what)
                    .setColor(0xFF0E3F2E)
                    .setCategory(Notification.CATEGORY_STATUS)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setShowWhen(false).setAutoCancel(true).setOnlyAlertOnce(true)
                    .setTimeoutAfter(6000)
                    .setContentIntent(WidgetUpdater.open(this, 108, "tilawa"));
            Bitmap big = coverArt(nm1);
            if (big != null) b.setLargeIcon(big);
            nm.notify(NID_ANN, b.build());
        } catch (Exception e) { Diag.log(this, "TILAWA_ERR", "announce " + e); }
    }

    private void startFg() {
        Notification n0 = notif();
        if (Build.VERSION.SDK_INT >= 29) startForeground(NID, n0, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(NID, n0);
    }

    private void publish() {
        try {
            String st = state();
            boolean playing = "play".equals(st), loading = "load".equals(st);
            int pos = 0, dur = 0;
            try { if (mp != null && prepared) { pos = mp.getCurrentPosition(); dur = mp.getDuration(); } } catch (Exception ignored) { }
            String nm1 = nameOf(cur);
            MediaMetadata.Builder md = new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, nm1.isEmpty() ? "روضة التلاوة" : "سورة " + nm1)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, rname)
                    .putString(MediaMetadata.METADATA_KEY_ALBUM, "روضة التلاوة · رفيق المسلم")
                    .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, nm1.isEmpty() ? "روضة التلاوة" : "سورة " + nm1)
                    .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, rname);
            if (dur > 0) md.putLong(MediaMetadata.METADATA_KEY_DURATION, dur);
            Bitmap cv = coverArt(nm1);
            if (cv != null) { md.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, cv); md.putBitmap(MediaMetadata.METADATA_KEY_ART, cv); }
            else if (art != null) { md.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art); md.putBitmap(MediaMetadata.METADATA_KEY_ART, art); }
            session.setMetadata(md.build());
            long acts = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP | PlaybackState.ACTION_SEEK_TO;
            if (stepId(cur, 1) != cur) acts |= PlaybackState.ACTION_SKIP_TO_NEXT;
            if (stepId(cur, -1) != cur) acts |= PlaybackState.ACTION_SKIP_TO_PREVIOUS;
            int ps = playing ? PlaybackState.STATE_PLAYING : loading ? PlaybackState.STATE_BUFFERING : PlaybackState.STATE_PAUSED;
            session.setPlaybackState(new PlaybackState.Builder().setActions(acts | PlaybackState.ACTION_FAST_FORWARD | PlaybackState.ACTION_REWIND)
                    .addCustomAction(new PlaybackState.CustomAction.Builder(A_REW, "رجوع ١٠ ثوانٍ", R.drawable.ic_w_rew).build())
                    .addCustomAction(new PlaybackState.CustomAction.Builder(A_FWD, "تقديم ١٠ ثوانٍ", R.drawable.ic_w_fwd).build())
                    .setState(ps, pos, playing ? 1f : 0f, SystemClock.elapsedRealtime()).build());
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NID, notif());
        } catch (Exception e) { Diag.log(this, "TILAWA_ERR", "publish " + e); }
    }

    private void emit(String st) {
        try {
            JSONObject o = new JSONObject();
            o.put("st", st).put("sid", cur).put("rid", rid).put("mid", mid);
            int pos = 0, dur = 0;
            try { if (mp != null && prepared) { pos = mp.getCurrentPosition(); dur = mp.getDuration(); } } catch (Exception ignored) { }
            o.put("pos", pos).put("dur", dur);
            if ("need".equals(st) && pendingNext > 0) o.put("sid", pendingNext);
            lastJson = o.toString();
            Listener l = listener;
            if (l != null) l.onEvent(lastJson);
        } catch (Exception ignored) { }
    }

    private void setState(String s) {
        WidgetData.prefs(this).edit().putString("tl_state", s).apply();
        try { new TilawaWidget().pushAll(this); } catch (Exception ignored) { }
        try { WxWidget.pushAll(this); } catch (Exception ignored) { }
        emit(s);
        main.removeCallbacks(idleStop);
        if ("pause".equals(s)) main.postDelayed(idleStop, IDLE_STOP_MS);
    }

    // ---------- artwork: the sheikh's photo, or a monogram in the app's colors ----------
    private void loadArt() {
        final String key = photoUrl + "|" + mono + "|" + c1;
        if (key.equals(artKey)) return;
        artKey = key;
        artPhoto = false;
        art = monogram();
        final boolean isAsset = photoUrl.startsWith("asset:");
        final boolean isFile = photoUrl.startsWith("rphoto:");
        if (!isAsset && !isFile && !photoUrl.startsWith("https://")) return;
        final String url = photoUrl;
        new Thread(new Runnable() { @Override public void run() {
            final Bitmap b = isAsset ? assetSquare(url.substring(6), 800) : isFile ? fileSquare(RPhotos.file(TilawaService.this, url.substring(7)), 800) : fetchSquare(url, 800);
            if (b != null) main.post(new Runnable() { @Override public void run() { if (key.equals(artKey) && alive) { art = b; artPhoto = true; publish(); } } });
        } }).start();
    }

    private Bitmap monogram() {
        int sz = 512;
        Bitmap bm = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        int a, z;
        try { a = Color.parseColor(c1); z = Color.parseColor(c2); } catch (Exception e) { a = 0xFF1F7A55; z = 0xFF0B3D2A; }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, sz, sz, a, z, Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, sz, sz, p);
        p.setShader(null);
        p.setColor(0x22FFFFFF); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(6);
        cv.drawCircle(sz / 2f, sz / 2f, sz * 0.40f, p);
        String t = mono.isEmpty() ? "۞" : mono;
        p.setStyle(Paint.Style.FILL); p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(t.length() > 2 ? 150 : 210); p.setFakeBoldText(true);
        Rect r = new Rect(); p.getTextBounds(t, 0, t.length(), r);
        cv.drawText(t, sz / 2f, sz / 2f - r.exactCenterY(), p);
        return bm;
    }

    /** Sheikh photo bundled inside the app (assets), e.g. "asset:www/images/reciters/x.jpg". */
    private Bitmap assetSquare(String path, int out) {
        InputStream in = null;
        try {
            in = getAssets().open(path);
            Bitmap src = BitmapFactory.decodeStream(in);
            if (src == null) return null;
            int s = Math.min(src.getWidth(), src.getHeight());
            Bitmap sq = Bitmap.createBitmap(src, (src.getWidth() - s) / 2, 0, s, s);
            return Bitmap.createScaledBitmap(sq, out, out, true);
        } catch (Exception e) { return null; } finally { if (in != null) { try { in.close(); } catch (Exception ignored) { } } }
    }

    /** Reciter photo saved inside the app (works offline). */
    private static Bitmap fileSquare(File f, int out) {
        try {
            if (!f.exists()) return null;
            Bitmap src = BitmapFactory.decodeFile(f.getPath());
            if (src == null) return null;
            int s = Math.min(src.getWidth(), src.getHeight());
            Bitmap sq = Bitmap.createBitmap(src, (src.getWidth() - s) / 2, 0, s, s);
            return Bitmap.createScaledBitmap(sq, out, out, true);
        } catch (Throwable e) { return null; }
    }

    private static Bitmap fetchSquare(String u, int out) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(u).openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", "RafiqMuslim/1.3 (Android; app.rafiq.muslim)");
            if (c.getResponseCode() != 200) return null;
            InputStream in = c.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384]; int k, tot = 0;
            while ((k = in.read(buf)) > 0) { tot += k; if (tot > 3 * 1024 * 1024) return null; bo.write(buf, 0, k); }
            byte[] d = bo.toByteArray();
            Bitmap src = BitmapFactory.decodeByteArray(d, 0, d.length);
            if (src == null) return null;
            int s = Math.min(src.getWidth(), src.getHeight());
            Bitmap sq = Bitmap.createBitmap(src, (src.getWidth() - s) / 2, 0, s, s); // faces sit near the top: crop from the top edge
            return Bitmap.createScaledBitmap(sq, out, out, true);
        } catch (Exception e) { return null; } finally { if (c != null) c.disconnect(); }
    }

    // ---------- playback ----------
    private void release() {
        main.removeCallbacks(tick);
        if (mp != null) { try { mp.release(); } catch (Exception ignored) { } mp = null; }
        prepared = false; ducked = false; resumeOnGain = false;
    }

    private void startPlay(int id) {
        release();
        cur = id; pendingNext = 0; bgSeed = System.nanoTime();
        WidgetData.prefs(this).edit().putInt("tl_cur", id).apply();
        loadArt();
        File f = localFor(id);
        if (f == null && !cacheKey.isEmpty()) { File k = cacheFile(this, cacheKey); if (k.exists()) f = k; }
        String url = f == null ? urlFor(id) : "";
        if (f == null && url.isEmpty()) { stopAll("err"); return; }
        setState("load"); publish();
        try {
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            mp.setDataSource(f != null ? f.getAbsolutePath() : url);
            mp.setOnPreparedListener(this); mp.setOnCompletionListener(this); mp.setOnErrorListener(this);
            mp.prepareAsync();
        } catch (Exception e) { Diag.log(this, "TILAWA_ERR", String.valueOf(e)); stopAll("err"); }
        cacheKey = ""; // only the first track after a hand-over uses the copied file; the next ones look it up by reciter/surah
    }

    @Override public void onPrepared(MediaPlayer m) {
        prepared = true;
        if (!requestFocus()) { setState("pause"); publish(); return; }
        m.start(); applyVol(); applySpeed(); setState("play"); publish(); announce();
        main.removeCallbacks(tick); main.postDelayed(tick, 500);
    }

    @Override public void onCompletion(MediaPlayer m) {
        if (stopAfterSurah) { stopAfterSurah = false; stopAll("idle"); return; } // sleep timer: the surah that was allowed to finish has ended
        if (WidgetData.prefs(this).getBoolean("tl_rep", false)) { startPlay(cur); return; }
        int nx = WidgetData.prefs(this).getBoolean("tl_shuf", false) ? pickShuffle() : stepId(cur, 1);
        if (nx == cur) { stopAll("idle"); return; }
        if (online() || localFor(nx) != null) { startPlay(nx); return; }
        pendingNext = nx; // offline and not copied here: the page (if alive) hands the downloaded clip over, otherwise play resumes online later
        setState("pause"); publish(); emit("need");
    }

    @Override public boolean onError(MediaPlayer m, int what, int extra) {
        Diag.log(this, "TILAWA_ERR", "mp " + what + "/" + extra);
        stopAll("err");
        return true;
    }

    private void toggle() {
        if (mp == null) { startPlay(pendingNext > 0 ? pendingNext : cur); return; }
        if (!prepared) return;
        if (pendingNext > 0) { startPlay(pendingNext); return; }
        if (isPlaying()) pausePlayer(false); else resumePlayer();
    }

    private void pausePlayer(boolean transientLoss) {
        try { if (mp != null && prepared && mp.isPlaying()) mp.pause(); else return; } catch (Exception e) { stopAll("err"); return; }
        resumeOnGain = transientLoss;
        main.removeCallbacks(tick);
        setState("pause"); publish();
    }

    private void resumePlayer() {
        if (mp == null) { startPlay(pendingNext > 0 ? pendingNext : cur); return; }
        if (!prepared) return;
        if (pendingNext > 0) { startPlay(pendingNext); return; }
        try {
            if (mp.isPlaying() || !requestFocus()) return;
            mp.start(); applySpeed();
        } catch (Exception e) { stopAll("err"); return; }
        setState("play"); publish();
        main.removeCallbacks(tick); main.postDelayed(tick, 500);
    }

    private void skipBy(int deltaMs) {
        try { if (mp != null && prepared) seek(mp.getCurrentPosition() + deltaMs); } catch (Exception ignored) { }
    }

    private static void fitText(Paint p, String t, float maxW, float startSize, float minSize) {
        float sz = startSize;
        p.setTextSize(sz);
        while (sz > minSize && p.measureText(t) > maxW) { sz -= 2; p.setTextSize(sz); }
    }

    /** Clean square cover (no baked-in text, the system already shows title/artist): the sheikh's portrait full-bleed under a soft emerald fade, a fine gold frame,
     *  a crescent badge for رفيق المسلم and the surah number in an eight-pointed star. Without a photo: emerald gradient + geometric pattern + monogram in a gold ring. */
    private Bitmap coverArt(String surah) {
        // sheikh photo available: use the clean, full photo (no frame, badges or fade) so the system media card and the
        // lock-screen / Samsung One UI player can fill their whole background with it
        if (artPhoto && art != null) return art;
        try {
            String key = cur + "|" + surah + "|" + rname + "|" + artKey + "|" + artPhoto + "|" + System.identityHashCode(art);
            if (cover != null && key.equals(coverKey)) return cover;
            final int S = 512;
            Bitmap bm = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bm);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setFilterBitmap(true);
            final int GOLD = 0xFFF3D683;
            p.setShader(new LinearGradient(0, 0, S, S, 0xFF1B7A5A, 0xFF06241A, Shader.TileMode.CLAMP));
            cv.drawRect(0, 0, S, S, p);
            p.setShader(null);
            if (artPhoto && art != null) {
                cv.drawBitmap(art, null, new Rect(0, 0, S, S), p);
                p.setShader(new LinearGradient(0, S * 0.42f, 0, S, 0x0004180F, 0xE604180F, Shader.TileMode.CLAMP));
                cv.drawRect(0, 0, S, S, p);
                p.setShader(new LinearGradient(0, 0, 0, S * 0.25f, 0x5504180F, 0x0004180F, Shader.TileMode.CLAMP));
                cv.drawRect(0, 0, S, S, p);
                p.setShader(null);
            } else {
                p.setShader(new android.graphics.RadialGradient(S / 2f, S * 0.40f, 300, 0x40F3D683, 0x00F3D683, Shader.TileMode.CLAMP));
                cv.drawRect(0, 0, S, S, p);
                p.setShader(null);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f); p.setColor(0x16F3D683);
                for (int gx = 0; gx <= S; gx += 128) for (int gy = 0; gy <= S; gy += 128) {
                    cv.save(); cv.translate(gx, gy);
                    cv.drawRect(-38, -38, 38, 38, p);
                    cv.rotate(45); cv.drawRect(-38, -38, 38, 38, p);
                    cv.restore();
                }
                float cx = S / 2f, cy = S * 0.44f, r = 128;
                if (art != null) {
                    android.graphics.Path clip = new android.graphics.Path();
                    clip.addCircle(cx, cy, r, android.graphics.Path.Direction.CW);
                    cv.save(); cv.clipPath(clip);
                    cv.drawBitmap(art, null, new Rect((int) (cx - r), (int) (cy - r), (int) (cx + r), (int) (cy + r)), p);
                    cv.restore();
                }
                p.setStyle(Paint.Style.STROKE); p.setColor(GOLD); p.setStrokeWidth(6f);
                cv.drawCircle(cx, cy, r + 8, p);
                p.setStrokeWidth(2f); p.setColor(0x66F3D683);
                cv.drawCircle(cx, cy, r + 22, p);
            }
            // fine gold frame
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3f); p.setColor(0x66F3D683);
            cv.drawRoundRect(new android.graphics.RectF(14, 14, S - 14, S - 14), 40, 40, p);
            // crescent badge (bottom-left)
            float bx = 74, by = S - 74;
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF0B3D2A); cv.drawCircle(bx, by, 40, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3f); p.setColor(GOLD); cv.drawCircle(bx, by, 40, p);
            android.graphics.Path cres = new android.graphics.Path(), cut = new android.graphics.Path();
            cres.addCircle(bx, by, 19, android.graphics.Path.Direction.CW);
            cut.addCircle(bx + 8, by - 4, 16, android.graphics.Path.Direction.CW);
            cres.op(cut, android.graphics.Path.Op.DIFFERENCE);
            p.setStyle(Paint.Style.FILL); p.setColor(GOLD); cv.drawPath(cres, p);
            // surah number in an eight-pointed star (bottom-right)
            float sx = S - 74, sy = S - 74;
            cv.save(); cv.translate(sx, sy);
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF0B3D2A);
            cv.drawRect(-30, -30, 30, 30, p); cv.rotate(45); cv.drawRect(-30, -30, 30, 30, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3f); p.setColor(GOLD);
            cv.drawRect(-30, -30, 30, 30, p); cv.rotate(-45); cv.drawRect(-30, -30, 30, 30, p);
            cv.restore();
            android.graphics.Typeface bold;
            try { bold = android.graphics.Typeface.createFromAsset(getAssets(), "www/fonts/IBMPlexSansArabic-Bold.ttf"); }
            catch (Exception e) { bold = android.graphics.Typeface.DEFAULT_BOLD; }
            p.setStyle(Paint.Style.FILL); p.setTypeface(bold); p.setColor(GOLD); p.setTextAlign(Paint.Align.CENTER);
            String num = arDigits(cur);
            p.setTextSize(num.length() > 2 ? 26 : 32);
            Rect r2 = new Rect(); p.getTextBounds(num, 0, num.length(), r2);
            cv.drawText(num, sx, sy - r2.exactCenterY(), p);
            cover = bm; coverKey = key;
            return bm;
        } catch (Throwable e) { Diag.log(this, "TILAWA_ERR", "cover " + e); return null; }
    }

    private static String arDigits(int v) {
        String s = String.valueOf(v);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) b.append((char) ('\u0660' + (s.charAt(i) - '0')));
        return b.toString();
    }

    private void seek(int ms) {
        if (mp == null || !prepared) return;
        try { mp.seekTo(Math.max(0, Math.min(ms, mp.getDuration()))); } catch (Exception ignored) { }
        publish(); emit(state());
    }

    private void step(int dir) {
        int nx = (dir > 0 && WidgetData.prefs(this).getBoolean("tl_shuf", false)) ? pickShuffle() : stepId(cur, dir);
        if (nx == cur) return;
        startPlay(nx);
    }

    private boolean requestFocus() {
        if (am == null) return true;
        if (Build.VERSION.SDK_INT >= 26) {
            if (focusReq == null) focusReq = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setOnAudioFocusChangeListener(this).build();
            return am.requestAudioFocus(focusReq) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        }
        return true;
    }

    private void abandonFocus() {
        if (am != null && focusReq != null && Build.VERSION.SDK_INT >= 26) am.abandonAudioFocusRequest(focusReq);
    }

    @Override public void onAudioFocusChange(int change) {
        if (mp == null || !prepared) return;
        try {
            if (change == AudioManager.AUDIOFOCUS_LOSS) pausePlayer(false);
            else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) pausePlayer(true); // e.g. the adhan or a call: resume afterwards
            else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) { ducked = true; applyVol(); }
            else if (change == AudioManager.AUDIOFOCUS_GAIN) {
                if (ducked) { ducked = false; applyVol(); }
                if (resumeOnGain) { resumeOnGain = false; resumePlayer(); }
            }
        } catch (Exception ignored) { }
    }

    private void stopAll(String state) {
        main.removeCallbacks(fadeStep);
        gain = 1f;
        stopAfterSurah = false;
        release();
        abandonFocus();
        main.removeCallbacks(idleStop);
        setState(state);
        announced = false;
        try { ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).cancel(NID_ANN); } catch (Exception ignored) { }
        try { session.setActive(false); } catch (Exception ignored) { }
        stopForeground(true);
        stopSelf();
    }

    // ---------- sleep timer ----------
    private float vol() { return gain * (ducked ? 0.25f : 1f); }

    private void applyVol() { try { if (mp != null && prepared) mp.setVolume(vol(), vol()); } catch (Exception ignored) { } }

    private final Runnable fadeStep = new Runnable() {
        @Override public void run() {
            float t = Math.min(1f, (SystemClock.uptimeMillis() - fadeT0) / (float) Math.max(1L, fadeMs));
            gain = 1f - t;
            applyVol();
            if (t < 1f) main.postDelayed(this, 200); else stopAll("idle");
        }
    };

    /** Lowers the volume to zero over {@code ms}, then stops. */
    static void sleepFade(final long ms) {
        final TilawaService s = inst;
        if (s == null) return;
        s.main.post(new Runnable() { @Override public void run() {
            if (!s.isPlaying()) return;
            s.fadeMs = Math.max(1000L, ms); s.fadeT0 = SystemClock.uptimeMillis();
            s.main.removeCallbacks(s.fadeStep); s.main.post(s.fadeStep);
        } });
    }

    /** Timer cancelled / restarted: full volume again, no pending stop. */
    static void sleepReset() {
        stopAfterSurah = false;
        final TilawaService s = inst;
        if (s == null) return;
        s.main.post(new Runnable() { @Override public void run() { s.main.removeCallbacks(s.fadeStep); s.gain = 1f; s.applyVol(); } });
    }

    /** The timer ended. Returns true when the recitation keeps going until its surah ends. */
    static boolean sleepStop(final boolean finishSurah) {
        final TilawaService s = inst;
        if (s == null) return false;
        if (finishSurah && s.isPlaying()) { stopAfterSurah = true; return true; }
        s.main.post(new Runnable() { @Override public void run() { s.stopAll("idle"); } });
        return false;
    }

    @Override public void onDestroy() {
        release();
        abandonFocus();
        alive = false;
        if (inst == this) inst = null;
        lastJson = "{\"st\":\"idle\"}";
        try { unregisterReceiver(noisy); } catch (Exception ignored) { }
        if (session != null) { try { session.setActive(false); session.release(); } catch (Exception ignored) { } session = null; }
        super.onDestroy();
    }
}
