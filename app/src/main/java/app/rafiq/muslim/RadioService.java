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
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.widget.RemoteViews;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONObject;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/**
 * "الراديو" player. Plays the live Quran radio natively (foreground service + MediaSession), so the stream keeps going when
 * the user leaves the radio page, leaves the app, swipes it away or locks the screen, and shows a standard Android media
 * notification (play / pause / close). The page drives it through AndroidNative.rd(json) and listens through window.__rdEv.
 */
public class RadioService extends Service implements MediaPlayer.OnPreparedListener, MediaPlayer.OnCompletionListener,
        MediaPlayer.OnErrorListener, MediaPlayer.OnInfoListener, AudioManager.OnAudioFocusChangeListener {
    static final String A_APP = "app.rafiq.muslim.RD_APP", A_TOGGLE = "app.rafiq.muslim.RD_TOGGLE", A_STOP = "app.rafiq.muslim.RD_STOP";
    static final String CH = "radio_media";
    static final int NID = 7311;
    private static final long IDLE_STOP_MS = 30L * 60 * 1000;
    private static final int MAX_RETRY = 5;
    private static final String UA = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36";

    interface Listener { void onEvent(String json); }
    static volatile Listener listener;
    static volatile boolean alive = false;
    private static volatile RadioService inst; // sleep timer
    private static volatile String lastJson = "{\"st\":\"idle\"}";

    static String snapshot() { return alive ? lastJson : "{\"st\":\"idle\"}"; }

    private MediaPlayer mp;
    private boolean prepared, resumeOnGain, ducked;
    private volatile float gain = 1f; // sleep-timer fade (1 = full volume)
    private long fadeT0, fadeMs;
    private AudioManager am;
    private AudioFocusRequest focusReq;
    private MediaSession session;
    private WifiManager.WifiLock wifiLock;
    private final Handler main = new Handler(Looper.getMainLooper());
    private String state = "idle"; // load | play | pause
    private String url = "", name = "";
    private boolean triedOriginal = false, usedResolved = false, everPlayed = false;
    private int gen = 0, retry = 0;
    private Bitmap cover, nbBig, nbSmall, nbArt;
    private long bgSeed = System.nanoTime();

    private final Runnable idleStop = new Runnable() { @Override public void run() { stopAll(); } };
    private final Runnable retryRun = new Runnable() { @Override public void run() { if (!url.isEmpty() && !"pause".equals(state)) begin(false); } };
    private final BroadcastReceiver noisy = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { if ("play".equals(state) || "load".equals(state)) pauseStream(false); } // headphones unplugged
    };

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        alive = true;
        inst = this;
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        session = new MediaSession(this, "RafiqRadio");
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { resumeStream(); }
            @Override public void onPause() { pauseStream(false); }
            @Override public void onStop() { stopAll(); }
        });
        session.setSessionActivity(WidgetUpdater.open(this, 109, "radio"));
        session.setActive(true);
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) { wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "rafiq:radio"); wifiLock.setReferenceCounted(false); }
        } catch (Throwable ignored) { }
        IntentFilter f = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(noisy, f, Context.RECEIVER_NOT_EXPORTED); else registerReceiver(noisy, f);
    }

    @Override public int onStartCommand(Intent in, int flags, int startId) {
        String a = in == null ? A_STOP : in.getAction();
        startFg(); // must be called right after startForegroundService
        if (A_APP.equals(a)) app(in.getStringExtra("j"));
        else if (A_TOGGLE.equals(a)) { if ("play".equals(state) || "load".equals(state)) pauseStream(false); else resumeStream(); }
        else stopAll();
        return START_NOT_STICKY;
    }

    // ---------- commands from the page ----------
    private void app(String json) {
        try {
            JSONObject o = new JSONObject(json == null ? "{}" : json);
            String cmd = o.optString("cmd");
            if ("play".equals(cmd)) {
                url = o.optString("url"); name = o.optString("name");
                retry = 0; triedOriginal = false; resumeOnGain = false; everPlayed = false; bgSeed = System.nanoTime(); nbBig = null;
                if (url.isEmpty()) { stopAll(); return; }
                begin(true);
            } else if ("stop".equals(cmd)) stopAll();
            else if ("pause".equals(cmd)) pauseStream(false);
            else if ("resume".equals(cmd)) resumeStream();
            else if ("snapshot".equals(cmd)) emit(state);
        } catch (Exception e) { Diag.log(this, "RADIO_ERR", "cmd " + e); }
    }

    // ---------- playback ----------
    private boolean online() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Exception e) { return true; }
    }

    private void resumeStream() {
        if (url.isEmpty()) return;
        retry = 0; triedOriginal = false; everPlayed = false;
        begin(true);
    }

    /** Starts (or restarts) the live stream. A live stream has no position to keep, so every start is a fresh connection. */
    private void begin(boolean fresh) {
        main.removeCallbacks(idleStop);
        main.removeCallbacks(retryRun);
        release();
        final int my = ++gen;
        if (fresh && !requestFocus()) { setState("pause"); return; }
        setState("load");
        try { if (wifiLock != null && !wifiLock.isHeld()) wifiLock.acquire(); } catch (Throwable ignored) { }
        final String u0 = url;
        final boolean useOriginal = triedOriginal;
        new Thread(new Runnable() { @Override public void run() {
            final String u = useOriginal ? u0 : resolve(u0);
            main.post(new Runnable() { @Override public void run() { if (my == gen && alive) open(u, my); } });
        } }).start();
    }

    private void open(String u, int my) {
        usedResolved = !u.equals(url);
        try {
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setWakeMode(this, android.os.PowerManager.PARTIAL_WAKE_LOCK);
            Map<String, String> h = new HashMap<>();
            h.put("User-Agent", UA);
            mp.setDataSource(this, Uri.parse(u), h);
            mp.setOnPreparedListener(this);
            mp.setOnCompletionListener(this);
            mp.setOnErrorListener(this);
            mp.setOnInfoListener(this);
            prepared = false;
            mp.prepareAsync();
        } catch (Exception e) {
            Diag.log(this, "RADIO_ERR", "open " + e);
            failed();
        }
    }

    @Override public void onPrepared(MediaPlayer p) {
        if (p != mp) return;
        prepared = true; retry = 0; everPlayed = true;
        try { p.setVolume(vol(), vol()); p.start(); } catch (Exception e) { failed(); return; }
        setState("play");
    }

    @Override public void onCompletion(MediaPlayer p) { if (p == mp) failed(); } // a live stream should never end: reconnect

    @Override public boolean onError(MediaPlayer p, int what, int extra) {
        if (p != mp) return true;
        Diag.log(this, "RADIO_ERR", "mp " + what + "/" + extra);
        failed();
        return true;
    }

    @Override public boolean onInfo(MediaPlayer p, int what, int extra) {
        if (p != mp) return false;
        if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) { if ("play".equals(state)) setState("load"); }
        else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END) { if ("load".equals(state) && prepared) setState("play"); }
        return false;
    }

    /** Connection lost or refused: try again (tokenised URL first, then the original one), then report the error to the page. */
    private void failed() {
        release();
        if (usedResolved && !triedOriginal) { triedOriginal = true; usedResolved = false; begin(false); return; }
        if (everPlayed && retry < MAX_RETRY) { // the stream dropped while listening: reconnect; a first connect that fails is reported at once so the page can try its alternative URLs
            retry++; triedOriginal = false;
            setState("load");
            main.postDelayed(retryRun, online() ? 2500L : 6000L);
            return;
        }
        // give up: the page decides what to do next (alternative stream URLs)
        main.removeCallbacks(retryRun);
        state = "err";
        emit("err");
        state = "pause";
        publish();
        try { lastJson = new JSONObject().put("st", "pause").put("url", url).put("name", name).toString(); } catch (Exception ignored) { }
        main.postDelayed(idleStop, IDLE_STOP_MS);
    }

    private void pauseStream(boolean transientLoss) {
        gen++;
        main.removeCallbacks(retryRun);
        release();
        resumeOnGain = transientLoss;
        if (!transientLoss) abandonFocus();
        setState("pause");
    }

    private void release() {
        prepared = false;
        if (mp != null) {
            MediaPlayer p = mp; mp = null;
            try { p.setOnPreparedListener(null); p.setOnCompletionListener(null); p.setOnErrorListener(null); p.setOnInfoListener(null); } catch (Exception ignored) { }
            try { p.reset(); } catch (Exception ignored) { }
            try { p.release(); } catch (Exception ignored) { }
        }
        try { if (wifiLock != null && wifiLock.isHeld() && !"load".equals(state) && !"play".equals(state)) wifiLock.release(); } catch (Throwable ignored) { }
    }

    private void stopAll() {
        main.removeCallbacks(fadeStep);
        gain = 1f;
        gen++;
        main.removeCallbacks(retryRun);
        main.removeCallbacks(idleStop);
        state = "idle";
        release();
        try { if (wifiLock != null && wifiLock.isHeld()) wifiLock.release(); } catch (Throwable ignored) { }
        abandonFocus();
        url = ""; name = "";
        emit("idle");
        try { session.setActive(false); } catch (Exception ignored) { }
        stopForeground(true);
        stopSelf();
    }

    // ---------- audio focus ----------
    private boolean requestFocus() {
        if (am == null) return true;
        if (focusReq == null) {
            focusReq = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setOnAudioFocusChangeListener(this, main).build();
        }
        return am.requestAudioFocus(focusReq) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    private void abandonFocus() {
        if (am != null && focusReq != null) am.abandonAudioFocusRequest(focusReq);
    }

    @Override public void onAudioFocusChange(int change) {
        try {
            if (change == AudioManager.AUDIOFOCUS_LOSS) pauseStream(false);
            else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) { if ("play".equals(state) || "load".equals(state)) pauseStream(true); } // the adhan or a call: reconnect afterwards
            else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) { ducked = true; applyVol(); }
            else if (change == AudioManager.AUDIOFOCUS_GAIN) {
                if (ducked) { ducked = false; applyVol(); }
                if (resumeOnGain) { resumeOnGain = false; resumeStream(); }
            }
        } catch (Exception ignored) { }
    }

    // ---------- Radiojar & co: the server redirects (sometimes http<->https) to a tokenised URL that MediaPlayer cannot follow itself ----------
    private String resolve(String u0) {
        try {
            String host = Uri.parse(u0).getHost();
            if (host == null || !(host.equals("radiojar.com") || host.endsWith(".radiojar.com"))) return u0;
            String u = u0;
            for (int hop = 0; hop < 6; hop++) {
                HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(10000);
                c.setReadTimeout(15000);
                c.setRequestProperty("User-Agent", UA);
                c.setRequestProperty("Accept", "*/*");
                c.setRequestProperty("Icy-MetaData", "0");
                int code = c.getResponseCode();
                if (code >= 300 && code < 400) {
                    String loc = c.getHeaderField("Location");
                    c.disconnect();
                    if (loc == null) return u0;
                    u = new URL(new URL(u), loc).toString();
                    continue;
                }
                c.disconnect();
                return (code >= 200 && code < 300) ? u : u0;
            }
        } catch (Exception ignored) { }
        return u0;
    }

    // ---------- state, notification, session ----------
    private void setState(String s) {
        state = s;
        publish();
        emit(s);
        main.removeCallbacks(idleStop);
        if ("pause".equals(s)) main.postDelayed(idleStop, IDLE_STOP_MS);
    }

    private void emit(String st) {
        try {
            JSONObject o = new JSONObject();
            o.put("st", st).put("url", url).put("name", name);
            lastJson = o.toString();
            Listener l = listener;
            if (l != null) l.onEvent(lastJson);
        } catch (Exception ignored) { }
    }

    private void startFg() {
        Notification n0 = notif();
        if (Build.VERSION.SDK_INT >= 29) startForeground(NID, n0, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(NID, n0);
    }

    private void publish() {
        try {
            boolean playing = "play".equals(state), loading = "load".equals(state);
            String title = name.isEmpty() ? "الراديو" : name;
            session.setMetadata(new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, "بث مباشر")
                    .putString(MediaMetadata.METADATA_KEY_ALBUM, "الراديو · رفيق المسلم")
                    .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, title)
                    .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, "بث مباشر").build());
            int ps = playing ? PlaybackState.STATE_PLAYING : loading ? PlaybackState.STATE_BUFFERING : PlaybackState.STATE_PAUSED;
            session.setPlaybackState(new PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP)
                    .setState(ps, 0, playing ? 1f : 0f, SystemClock.elapsedRealtime()).build());
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NID, notif());
        } catch (Exception e) { Diag.log(this, "RADIO_ERR", "publish " + e); }
    }

    private Notification notif() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CH) == null) {
            NotificationChannel ch = new NotificationChannel(CH, "تشغيل الراديو", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false); ch.setSound(null, null);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }
        boolean playing = "play".equals(state) || "load".equals(state);
        String st = state;
        String title = name.isEmpty() ? "الراديو" : name;
        String sub = "load".equals(st) ? "جارٍ الاتصال بالبث…" : playing ? "بث مباشر" : "متوقف مؤقتًا";
        Notification.Builder b = new Notification.Builder(this, CH)
                .setSmallIcon(R.drawable.ic_tl_status)
                .setContentTitle(title)
                .setContentText(sub)
                .setSubText("الراديو")
                .setColor(0xFF0E3F2E)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setShowWhen(false)
                .setOngoing(playing).setOnlyAlertOnce(true)
                .setContentIntent(WidgetUpdater.open(this, 109, "radio"));
        // custom player card, same frosted look as the Tilawa one (blurred cover colors, rounded cover, play/pause, close)
        try {
            ensureNb();
            b.setCustomContentView(rdViews(R.layout.rd_notif_small, false, title, sub, playing))
             .setCustomBigContentView(rdViews(R.layout.rd_notif_big, true, title, sub, playing))
             .setCustomHeadsUpContentView(rdViews(R.layout.rd_notif_small, false, title, sub, playing));
        } catch (Throwable e) {
            Diag.log(this, "RADIO_ERR", "card " + e);
            b.addAction(playing ? action(R.drawable.ic_tl_pause, "إيقاف مؤقت", act(21, A_TOGGLE)) : action(R.drawable.ic_tl_play, "تشغيل", act(21, A_TOGGLE)));
            b.addAction(action(R.drawable.ic_tl_close, "إغلاق", act(22, A_STOP)));
            b.setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0, 1));
        }
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b.build();
    }

    private void ensureNb() {
        if (cover == null) cover = NotifArt.radioCover();
        if (nbBig != null) return;
        nbBig = NotifArt.blurBg(this, cover, 720, 250, bgSeed);
        nbSmall = NotifArt.blurBg(this, cover, 720, 130, bgSeed);
        nbArt = NotifArt.roundArt(cover, 300, 26);
    }

    private RemoteViews rdViews(int layout, boolean big, String title, String sub, boolean playing) {
        RemoteViews rv = new RemoteViews(getPackageName(), layout);
        Bitmap bg = big ? nbBig : nbSmall;
        if (bg != null) rv.setImageViewBitmap(R.id.tn_bg, bg);
        if (nbArt != null) rv.setImageViewBitmap(R.id.tn_art, nbArt);
        rv.setTextViewText(R.id.tn_title, title);
        rv.setTextViewText(R.id.tn_sub, sub);
        rv.setImageViewResource(R.id.tn_play, playing ? R.drawable.tl_ic_pause : R.drawable.tl_ic_play);
        rv.setOnClickPendingIntent(R.id.tn_play, act(21, A_TOGGLE));
        if (big) {
            rv.setTextViewText(R.id.tn_count, "الراديو — بث مباشر");
            rv.setOnClickPendingIntent(R.id.tn_close, act(22, A_STOP));
        }
        return rv;
    }

    private PendingIntent act(int rc, String action) {
        return PendingIntent.getService(this, rc, new Intent(this, RadioService.class).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification.Action action(int icon, String title, PendingIntent pi) {
        return new Notification.Action.Builder(Icon.createWithResource(this, icon), title, pi).build();
    }

    @Override public void onTaskRemoved(Intent rootIntent) { /* keep playing after the app is swiped away, like the Tilawa player */ }

    // ---------- sleep timer ----------
    private float vol() { return gain * (ducked ? 0.25f : 1f); }

    private void applyVol() { try { if (mp != null && prepared) mp.setVolume(vol(), vol()); } catch (Exception ignored) { } }

    private final Runnable fadeStep = new Runnable() {
        @Override public void run() {
            float t = Math.min(1f, (SystemClock.uptimeMillis() - fadeT0) / (float) Math.max(1L, fadeMs));
            gain = 1f - t;
            applyVol();
            if (t < 1f) main.postDelayed(this, 200); else stopAll();
        }
    };

    /** Lowers the volume to zero over {@code ms}, then stops. */
    static void sleepFade(final long ms) {
        final RadioService s = inst;
        if (s == null) return;
        s.main.post(new Runnable() { @Override public void run() {
            if (!"play".equals(s.state)) return;
            s.fadeMs = Math.max(1000L, ms); s.fadeT0 = SystemClock.uptimeMillis();
            s.main.removeCallbacks(s.fadeStep); s.main.post(s.fadeStep);
        } });
    }

    /** Timer cancelled / restarted: full volume again. */
    static void sleepReset() {
        final RadioService s = inst;
        if (s == null) return;
        s.main.post(new Runnable() { @Override public void run() { s.main.removeCallbacks(s.fadeStep); s.gain = 1f; s.applyVol(); } });
    }

    /** The timer ended: the radio stops. */
    static void sleepStop() {
        final RadioService s = inst;
        if (s == null) return;
        s.main.post(new Runnable() { @Override public void run() { s.stopAll(); } });
    }

    @Override public void onDestroy() {
        gen++;
        main.removeCallbacksAndMessages(null);
        release();
        try { if (wifiLock != null && wifiLock.isHeld()) wifiLock.release(); } catch (Throwable ignored) { }
        abandonFocus();
        alive = false;
        if (inst == this) inst = null;
        lastJson = "{\"st\":\"idle\"}";
        try { unregisterReceiver(noisy); } catch (Exception ignored) { }
        if (session != null) { try { session.setActive(false); session.release(); } catch (Exception ignored) { } session = null; }
        super.onDestroy();
    }
}
