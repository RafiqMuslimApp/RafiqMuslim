package app.rafiq.muslim;

import java.io.File;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.graphics.PixelFormat;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.View;
import android.view.WindowManager;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

/**
 * Foreground (mediaPlayback) service: plays the local adhan MP3 from res/raw with proper audio focus, on the MEDIA stream
 * (side volume buttons control it while it plays; the app never changes the phone volume).
 * While it plays, the notification carries a "stop" action and (when Android allows it) a full-screen intent that opens
 * {@link AdhanActivity}. Stopping only ends THIS playback - it never touches the prayer schedule.
 */
public class AdhanService extends Service implements MediaPlayer.OnCompletionListener, AudioManager.OnAudioFocusChangeListener {
    static final String CH = "adhan", CH_QUIET = "adhan_quiet", CH_REM = "reminders_v2", CH_ALERT = "adhan_alert", CH_DUA = "dua_wasila", CH_SAL = "salawat_v1", CH_SPEAK = "speak_v1", CH_IQ = "iqama_v1";
    /** Old channel ids: Android freezes a channel's sound after creation, so the chime needs NEW ids and the old ones are deleted. */
    static final String OLD_CH_REM = "reminders";
    static final String ACT_STOP = "app.rafiq.muslim.ADHAN_STOP";
    static final String ACT_PRELOAD = "app.rafiq.muslim.ADHAN_PRELOAD";
    static final int NID = 7711, NID_DUA = 7712;
    /** دعاء الوسيلة: يُقال بعد الأذان، فيبدأ تلقائيًا بعد انتهاء صوت الأذان داخل نفس الخدمة الأمامية. */
    static final String DUA_SOUND = "dua_wasila", DUA_TITLE = "دعاء الوسيلة";
    static final String DUA_BODY = "اللهم رب هذه الدعوة التامة، والصلاة القائمة، آتِ سيدنا محمدًا الوسيلة والفضيلة، وابعثه مقامًا محمودًا الذي وعدته";
    private static final int PH_ADHAN = 0, PH_DUA = 1;

    /** Lets the adhan screen close itself when playback ends (completion, stop button, notification action, error). */
    interface EndListener { void onEnded(); }

    static volatile AdhanService current;
    static volatile EndListener endListener;

    private MediaPlayer mp;
    private AudioManager am;
    private AudioFocusRequest focusReq;
    private boolean hasFocus;
    private volatile boolean playing;
    private String title, body, chan;
    private Bundle sx;
    private int phase = PH_ADHAN;
    private boolean sal; // salawat reminder: short audio, no adhan screen, no dua
    /* تحميل مسبق: مشغّل مجهّز قبل الوقت بعشر ثوانٍ، عشان الصوت يبدأ في ثانية الصلاة بالظبط */
    private static volatile MediaPlayer warmMp;
    private static volatile String warmSound;
    private static volatile long warmAt;
    private static final long PRELOAD_FRESH_MS = 120000L;
    private boolean iq;  // iqama clip: plays at (adhan time + interval), no adhan screen, no dua

    static boolean isPlaying() { AdhanService s = current; return s != null && s.playing; }

    /** Stops the current adhan only. Safe to call when nothing plays. Never cancels future alarms. */
    static void stopNow(final Context c) {
        final AdhanService s = current;
        if (s == null) { Diag.log(c, "STOP", "no active adhan"); return; }
        if (Looper.myLooper() == Looper.getMainLooper()) s.userStop();
        else new Handler(Looper.getMainLooper()).post(new Runnable() { @Override public void run() { s.userStop(); } });
    }

    /** The app's own notification sound (res/raw/rafiq_chime.ogg) instead of the Android default. */
    static Uri chimeUri(Context c) { return Uri.parse("android.resource://" + c.getPackageName() + "/" + R.raw.rafiq_chime); }

    static AudioAttributes chimeAttrs() {
        return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    }

    static void channels(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        try { nm.deleteNotificationChannel(OLD_CH_REM); } catch (Exception ignored) { }
        NotificationChannel a = new NotificationChannel(CH, "الأذان", NotificationManager.IMPORTANCE_HIGH);
        a.setDescription("إشعار وقت الصلاة وتشغيل الأذان");
        a.setSound(null, null); // audio is played by the service itself
        a.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(a);
        NotificationChannel q = new NotificationChannel(CH_QUIET, "الأذان (بدون إشعار ظاهر)", NotificationManager.IMPORTANCE_MIN);
        q.setSound(null, null);
        nm.createNotificationChannel(q);
        NotificationChannel r = new NotificationChannel(CH_REM, "التذكيرات", NotificationManager.IMPORTANCE_DEFAULT);
        r.setDescription("تذكيرات الأذكار");
        r.setSound(chimeUri(c), chimeAttrs());
        nm.createNotificationChannel(r);
        // adhan notification WITHOUT the adhan audio (sound turned off, or playback failed): the app's chime announces it
        NotificationChannel al = new NotificationChannel(CH_ALERT, "تنبيه وقت الصلاة", NotificationManager.IMPORTANCE_HIGH);
        al.setDescription("إشعار وقت الصلاة عند إيقاف صوت الأذان");
        al.setSound(chimeUri(c), chimeAttrs());
        al.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(al);
        NotificationChannel sl = new NotificationChannel(CH_SAL, "الصلاة على النبي ﷺ", NotificationManager.IMPORTANCE_LOW);
        sl.setDescription("تنبيه صوتي: اللهم صلِّ على محمد وعلى آل محمد");
        sl.setSound(null, null); // audio is played by the service itself
        nm.createNotificationChannel(sl);
        NotificationChannel iqc = new NotificationChannel(CH_IQ, "الإقامة", NotificationManager.IMPORTANCE_HIGH);
        iqc.setDescription("تنبيه إقامة الصلاة وتشغيل مقطع الإقامة");
        iqc.setSound(null, null); // audio is played by the service itself
        iqc.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(iqc);
        NotificationChannel d = new NotificationChannel(CH_DUA, "دعاء الوسيلة", NotificationManager.IMPORTANCE_HIGH);
        d.setDescription("تنبيه دعاء الوسيلة بعد الأذان");
        d.setSound(null, null); // audio is played by the service itself
        d.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(d);
        // dhikr / hadith notification that is read aloud by SpeakService: silent channel, the voice is the sound
        NotificationChannel sp = new NotificationChannel(CH_SPEAK, "الأذكار والأحاديث بصوت", NotificationManager.IMPORTANCE_HIGH);
        sp.setSound(null, null);
        sp.enableVibration(false);
        sp.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(sp);
    }

    static PendingIntent openApp(Context c) { return openApp(c, null); }

    /** Opens the app; a non-empty route (e.g. "kahf") is handed to the web UI by MainActivity. One PendingIntent per route so extras never get mixed. */
    static PendingIntent openApp(Context c, String route) {
        Intent li = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        int rc = 0;
        if (route != null && !route.isEmpty()) { li.putExtra("route", route); rc = 1000 + (route.hashCode() & 0x3FF); }
        return PendingIntent.getActivity(c, rc, li, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Opens the adhan screen (tap on the notification, or full-screen intent when the phone is locked / screen off). */
    static PendingIntent openScreen(Context c, Bundle screenExtras) {
        Intent i = new Intent(c, AdhanActivity.class).putExtras(screenExtras)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 2, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static Notification build(Context c, String title, String body, String chan, boolean stopBtn, Bundle screenExtras) {
        return build(c, title, body, chan, stopBtn, screenExtras, null);
    }

    static Notification build(Context c, String title, String body, String chan, boolean stopBtn, Bundle screenExtras, String route) {
        channels(c);
        int pr = CH.equals(chan) || CH_ALERT.equals(chan) || CH_IQ.equals(chan) ? NotificationCompat.PRIORITY_HIGH : (CH_REM.equals(chan) ? NotificationCompat.PRIORITY_DEFAULT : CH_SAL.equals(chan) ? NotificationCompat.PRIORITY_LOW : NotificationCompat.PRIORITY_MIN);
        boolean screen = stopBtn && screenExtras != null && CH.equals(chan);
        PendingIntent content = screen ? openScreen(c, screenExtras) : openApp(c, route);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, chan)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(title == null || title.isEmpty() ? "الأذان" : title)
            .setContentText(body)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(CH_REM.equals(chan) ? NotificationCompat.CATEGORY_REMINDER : NotificationCompat.CATEGORY_ALARM)
            .setPriority(pr)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(content)
            .setAutoCancel(!stopBtn)
            .setOngoing(stopBtn);
        if (screen) b.setFullScreenIntent(content, true); // honoured by Android only when the device is locked / screen off and the permission is allowed
        if (stopBtn) {
            Intent st = new Intent(c, AdhanService.class).setAction(ACT_STOP);
            b.addAction(0, CH_SAL.equals(chan) ? "إيقاف" : CH_IQ.equals(chan) ? "إيقاف الإقامة" : "إيقاف الأذان", PendingIntent.getService(c, 1, st, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        return b.build();
    }

    /** تنبيه دعاء الوسيلة. ongoing = أثناء تشغيل الصوت (مع زر إيقاف) ؛ quiet = تحديث بلا تنبيه مزعج مرة ثانية. */
    static Notification duaNote(Context c, boolean ongoing, boolean quiet) {
        channels(c);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH_DUA)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(DUA_TITLE)
            .setContentText(DUA_BODY)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(DUA_BODY))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openApp(c))
            .setOnlyAlertOnce(quiet)
            .setAutoCancel(!ongoing)
            .setOngoing(ongoing);
        if (ongoing) {
            Intent st = new Intent(c, AdhanService.class).setAction(ACT_STOP);
            b.addAction(0, "إيقاف الدعاء", PendingIntent.getService(c, 1, st, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        return b.build();
    }

    /** Dismissible dua notification without audio (adhan stopped by the user, or the dua audio could not play). */
    static void duaNotice(Context c, int id, boolean quiet) {
        try { NotificationManagerCompat.from(c).notify(id, duaNote(c, false, quiet)); }
        catch (Exception e) { Diag.log(c, "NOTIFY_ERR", "dua: " + e); }
    }

    /** Notification without audio (sound disabled, a reminder, or the service could not start / play). */
    static void notifyOnly(Context c, String title, String body, boolean reminder) { notifyOnly(c, title, body, reminder, null); }

    static void notifyOnly(Context c, String title, String body, boolean reminder, String route) {
        try { NotificationManagerCompat.from(c).notify((int) (System.currentTimeMillis() % 100000) + 100, build(c, title, body, reminder ? CH_REM : CH_ALERT, false, null, route)); Diag.log(c, "NOTIFY_POSTED", (reminder ? "reminder: " : "alert: ") + title + (NotificationManagerCompat.from(c).areNotificationsEnabled() ? "" : " (BLOCKED in phone settings)")); }
        catch (Exception e) { Diag.log(c, "NOTIFY_ERR", e.toString()); }
    }

    /** The adhan screen opens by itself (the app is in front, or "display over other apps" is allowed): a heads-up notification would only cover it, so the notification goes to the quiet channel (the screen has its own stop button). */
    private boolean screenWillOpen() {
        try { return MainActivity.visible || Settings.canDrawOverlays(this); } catch (Exception e) { return false; }
    }

    @Override public void onCreate() { super.onCreate(); current = this; }

    @Override
    public int onStartCommand(Intent in, int flags, int startId) {
        if (in == null) { Diag.log(this, "STOP", "null intent"); finish(); return START_NOT_STICKY; }
        if (ACT_STOP.equals(in.getAction())) { Diag.log(this, "STOP", "stop action (phase=" + (phase == PH_DUA ? "dua" : "adhan") + ")"); userStop(); return START_NOT_STICKY; }
        if (ACT_PRELOAD.equals(in.getAction())) { preloadOnly(in); return START_NOT_STICKY; }
        phase = PH_ADHAN;
        title = in.getStringExtra("title");
        body = in.getStringExtra("body");
        sal = "salawat".equals(in.getStringExtra("ch"));
        iq = "iqama".equals(in.getStringExtra("ch"));
        if (!iq) PrayerSilence.hold(this, false);
        chan = sal ? CH_SAL : iq ? (in.getBooleanExtra("notif", true) ? CH_IQ : CH_QUIET) : (in.getBooleanExtra("notif", true) ? (screenWillOpen() ? CH_QUIET : CH) : CH_QUIET);
        sx = new Bundle();
        sx.putString("key", in.getStringExtra("key"));
        sx.putInt("pi", in.getIntExtra("pi", -1));
        sx.putLong("at", in.getLongExtra("at", 0)); // the prayer's own time: lets the screen show its exact time
        try {
            Notification n = build(this, title, body, chan, true, sx);
            if (Build.VERSION.SDK_INT >= 29) startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(NID, n);
        } catch (Exception e) {
            Diag.log(this, "FGS_ERR", e.toString());
            notifyOnly(this, title, body, sal);
            stopSelf();
            return START_NOT_STICKY;
        }
        final String snd = in.getStringExtra("sound");
        final Runnable go = new Runnable() { @Override public void run() { play(snd); if (playing && !sal && !iq) showScreen(); } };
        go.run(); // no synthetic voice here: the adhan starts directly (only the pre-adhan alert is spoken)
        return START_NOT_STICKY;
    }

    private View anchor;
    private final Handler ui = new Handler(Looper.getMainLooper());

    /**
     * Opens the adhan screen straight away whenever Android allows it: the app itself is open, or the user allowed
     * "display over other apps" (a 1-px invisible overlay is added for a few seconds because Android 15 requires a visible
     * overlay for that exemption). Locked / screen off is covered by the full-screen intent of the notification; if neither
     * is allowed the heads-up notification (with its stop button) is the fallback. The screen never starts audio itself.
     */
    private void showScreen() {
        try {
            boolean overlay = Settings.canDrawOverlays(this);
            if (!MainActivity.visible && !overlay) { Diag.log(this, "SCREEN_SKIP", "overlay permission off: notification / full-screen intent only"); return; }
            if (overlay && !MainActivity.visible) addAnchor();
            Intent i = new Intent(this, AdhanActivity.class).putExtras(sx)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
            Diag.log(this, "SCREEN_OPEN", "adhan screen opened by the service (overlay=" + overlay + " appVisible=" + MainActivity.visible + ")");
        } catch (Exception e) {
            Diag.log(this, "SCREEN_ERR", e.toString());
            if (CH_QUIET.equals(chan)) { // the screen did not open: bring back the visible heads-up notification with its stop button
                try { chan = CH; NotificationManagerCompat.from(this).notify(NID, build(this, title, body, CH, true, sx)); } catch (Exception ignored) { }
            }
        }
    }

    private void addAnchor() {
        try {
            removeAnchor();
            WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
            View v = new View(this);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(1, 1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT);
            wm.addView(v, lp);
            anchor = v;
            ui.postDelayed(new Runnable() { @Override public void run() { removeAnchor(); } }, 6000);
        } catch (Exception e) { Diag.log(this, "ANCHOR_ERR", e.toString()); }
    }

    private void removeAnchor() {
        try {
            if (anchor != null) { ((WindowManager) getSystemService(Context.WINDOW_SERVICE)).removeView(anchor); }
        } catch (Exception ignored) { }
        anchor = null;
    }

    /** يجهّز المشغّل قبل الوقت من غير أي صوت — أي فشل هنا مالوش أي تأثير: الوقت بيشتغل بالطريقة القديمة. */
    private void preloadOnly(Intent in) {
        long t0 = System.currentTimeMillis();
        try {
            /* الخدمة لازم تبقى foreground فورًا (شرط أندرويد) — الإشعار بيظهر في التجهيز بس وبعدين بيتشال */
            title = in.getStringExtra("title");
            body = in.getStringExtra("body");
            sal = "salawat".equals(in.getStringExtra("ch"));
            iq = "iqama".equals(in.getStringExtra("ch"));
            chan = in.getBooleanExtra("notif", true) ? CH : CH_QUIET;
            sx = new Bundle();
            sx.putString("key", in.getStringExtra("key"));
            sx.putInt("pi", in.getIntExtra("pi", -1));
            sx.putLong("at", in.getLongExtra("at", 0));
            try {
                Notification n = build(this, title, body, chan, false, sx);
                if (Build.VERSION.SDK_INT >= 29) startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
                else startForeground(NID, n);
            } catch (Exception e) { Diag.log(this, "PRELOAD_FGS_ERR", e.toString()); stopSelf(); return; }
            if (playing) { Diag.log(this, "PRELOAD_SKIP", "already playing"); stopForeground(true); stopSelf(); return; }
            String snd = in.getStringExtra("sound");
            if (snd == null) { stopForeground(true); stopSelf(); return; }
            if (warmMp != null && snd.equals(warmSound) && t0 - warmAt < PRELOAD_FRESH_MS) { Diag.log(this, "PRELOAD_SKIP", "already warm " + snd); stopForeground(true); stopSelf(); return; }
            releaseWarm();
            MediaPlayer p = buildPlayer(snd);
            if (p == null) { Diag.log(this, "PRELOAD_ERR", "could not prepare " + snd); stopForeground(true); stopSelf(); return; }
            p.setVolume(0f, 0f);
            warmMp = p; warmSound = snd; warmAt = System.currentTimeMillis();
            Diag.log(this, "PRELOAD", "ready in " + (warmAt - t0) + "ms sound=" + snd);
            ui.postDelayed(new Runnable() { @Override public void run() { if (!playing) { Diag.log(AdhanService.this, "PRELOAD_DROP", "not used within 90s, released"); releaseWarm(); } } }, 90000L);
            stopForeground(true); stopSelf(); // المشغّل بيفضل حيّ في الحقل الساكن
        } catch (Exception e) { Diag.log(this, "PRELOAD_ERR", e.toString()); releaseWarm(); try { stopForeground(true); } catch (Exception ignored) { } try { stopSelf(); } catch (Exception ignored) { } }
    }

    static void releaseWarm() {
        MediaPlayer p = warmMp; warmMp = null; warmSound = null; warmAt = 0;
        if (p != null) { try { p.reset(); } catch (Exception ignored) { } try { p.release(); } catch (Exception ignored) { } }
    }

    /** يفتح ملف الأذان (مدمج أو مُنزَّل) ويجهّزه — نفس منطق play() بالحرف. */
    private MediaPlayer buildPlayer(String sound) {
        try {
            File dlf = null;
            if (sound != null && sound.startsWith("dl:")) {
                if (AdhanFiles.has(this, sound.substring(3))) dlf = AdhanFiles.file(this, sound.substring(3));
                else { boolean fajrPrayer = sx != null && sx.getInt("pi", -1) == 0; sound = fajrPrayer ? "adhan_fajr" : "adhan_regular"; }
            }
            int res = dlf != null ? -1 : getResources().getIdentifier(sound == null ? "" : sound, "raw", getPackageName());
            if (res == 0) {
                String alt = "adhan_fajr".equals(sound) ? "adhan_alafasy_fajr" : "adhan_regular".equals(sound) ? "adhan_qatami" : "";
                if (!alt.isEmpty()) res = getResources().getIdentifier(alt, "raw", getPackageName());
            }
            if (res == 0 && dlf == null) return null;
            AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
            MediaPlayer p = new MediaPlayer();
            p.setAudioAttributes(attrs);
            p.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            if (dlf != null) {
                java.io.FileInputStream fis = new java.io.FileInputStream(dlf);
                try { p.setDataSource(fis.getFD()); } finally { fis.close(); }
            } else {
                AssetFileDescriptor fd = getResources().openRawResourceFd(res);
                p.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
                fd.close();
            }
            p.prepare();
            return p;
        } catch (Exception e) { Diag.log(this, "PRELOAD_BUILD_ERR", e.toString()); return null; }
    }

    private void play(String sound) {
        /* قياس التأخير: من لحظة وصول الأمر ومن وقت الصلاة الحقيقي — يظهر في «سجل التشخيص» */
        final long tPlay = System.currentTimeMillis();
        final long atPlay = sx != null ? sx.getLong("at", 0) : 0;
        try {
            release();
            File dlf = null; // an adhan the user downloaded (sound = "dl:<id>"); the two bundled adhans are never touched
            if (sound != null && sound.startsWith("dl:")) {
                File f = AdhanFiles.file(this, sound.substring(3));
                if (AdhanFiles.has(this, sound.substring(3))) dlf = f;
                else { // file gone: never stay silent - fall back to the bundled adhan of this prayer
                    boolean fajrPrayer = sx != null && sx.getInt("pi", -1) == 0;
                    Diag.log(this, "DL_MISSING", sound + " not on disk, using the bundled adhan");
                    sound = fajrPrayer ? "adhan_fajr" : "adhan_regular";
                }
            }
            int res = dlf != null ? -1 : getResources().getIdentifier(sound == null ? "" : sound, "raw", getPackageName());
            if (res == 0) { // اسم قديم للملف (كما كان في README القديم)
                String alt = "adhan_fajr".equals(sound) ? "adhan_alafasy_fajr" : "adhan_regular".equals(sound) ? "adhan_qatami" : "";
                if (!alt.isEmpty()) res = getResources().getIdentifier(alt, "raw", getPackageName());
            }
            if (res == 0) { fail("SOUND_MISSING", "raw resource not found: " + sound); return; }
            AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA) // media stream: the side volume buttons control it; the phone volume is never changed by the app
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
            if (iq) { PrayerSilence.hold(this, true); releaseWarm(); } // the silence window usually covers the iqama time
            am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            int vol = am.getStreamVolume(AudioManager.STREAM_MUSIC), max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            boolean muted = am.isStreamMute(AudioManager.STREAM_MUSIC);
            focusReq = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(attrs).setOnAudioFocusChangeListener(this).build();
            hasFocus = am.requestAudioFocus(focusReq) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
            MediaPlayer reuse = null;
            if (warmMp != null && warmSound != null && warmSound.equals(sound) && System.currentTimeMillis() - warmAt < PRELOAD_FRESH_MS) reuse = warmMp;
            warmMp = null; warmSound = null; warmAt = 0; // ملكية المشغّل تنتقل للخدمة
            if (reuse != null) {
                mp = reuse;
                Diag.log(this, "PRELOAD_USED", "starting from the warm player (" + (System.currentTimeMillis() - tPlay) + "ms after the alarm)");
            } else {
            mp = new MediaPlayer();
            mp.setAudioAttributes(attrs);
            mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            if (dlf != null) {
                java.io.FileInputStream fis = new java.io.FileInputStream(dlf);
                try { mp.setDataSource(fis.getFD()); } finally { fis.close(); }
            } else {
                AssetFileDescriptor fd = getResources().openRawResourceFd(res);
                mp.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
                fd.close();
            }
            }
            mp.setVolume(1f, 1f); // المشغّل المجهّز مسبقًا بيتعمل بصوت 0: لازم يرجع كامل قبل التشغيل، وإلا الأذان يطلع ساكت
            mp.setOnCompletionListener(this);
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer m, int what, int extra) { fail("PLAYER_ERR", "what=" + what + " extra=" + extra); return true; }
            });
            long tPrep = System.currentTimeMillis();
            if (reuse == null) mp.prepare();
            mp.start();
            playing = true;
            long tNow = System.currentTimeMillis();
            Diag.log(this, "READY", "prepare+start=" + (tNow - tPrep) + "ms serviceToSound=" + (tNow - tPlay) + "ms"
                + (atPlay > 0 ? " lateVsPrayer=" + ((tNow + TrueTime.offset(this)) - atPlay) + "ms" : ""));
            Diag.log(this, "PLAY", "started " + sound + " stream=MEDIA mediaVolume=" + vol + "/" + max + " muted=" + muted + " focus=" + hasFocus);
            if (vol == 0 || muted) { // never forced - the phone volume is the user's; but they must know why nothing is audible
                Diag.log(this, vol == 0 ? "MEDIA_VOLUME_ZERO" : "MEDIA_MUTED", "media volume is " + (vol == 0 ? "0" : "muted") + ": the adhan plays silently - raise it with the side volume buttons");
                if (phase == PH_ADHAN) { // the dua follows right after the adhan: the warning was already shown
                    try { NotificationManagerCompat.from(this).notify(NID, build(this, title, body + "\n(صوت الوسائط في الهاتف مغلق - ارفعه بأزرار الصوت)", chan, true, sx)); }
                    catch (Exception ignored) { }
                }
            }
        } catch (Exception e) { fail("PLAY_ERR", e.toString()); }
    }

    /** Playback could not start: never fail silently - say so in the log and show a normal notification instead. */
    private void fail(String tag, String msg) {
        Diag.log(this, tag, msg);
        if (phase == PH_DUA) { duaNotice(this, NID_DUA, false); finishDua(false); return; } // dua audio failed: still show the text
        notifyOnly(this, title, body, sal);
        finish();
    }

    @Override public void onCompletion(MediaPlayer m) {
        if (phase == PH_ADHAN) {
            Diag.log(this, "DONE", "adhan finished");
            if (!iq && sx != null && sx.getInt("pi", -1) >= 0) { startDua(); return; } // a prayer adhan: the dua follows (never after the iqama)
            finish();
        } else {
            Diag.log(this, "DUA_DONE", "dua finished");
            finishDua(true);
        }
    }

    @Override public void onAudioFocusChange(int change) {
        if (change == AudioManager.AUDIOFOCUS_LOSS) {
            Diag.log(this, "FOCUS_LOST", "another app took audio focus permanently");
            if (phase == PH_DUA) finishDua(true); else finish();
        }
    }

    /**
     * Adhan finished -> dua al-wasila starts right away in this SAME foreground service: it does not depend on the adhan screen
     * (closing / swiping it away changes nothing), the app being open or the phone being locked. A dua notification with the
     * text replaces the adhan notification and the dua audio plays on the media stream.
     */
    private void startDua() {
        phase = PH_DUA;
        title = DUA_TITLE;
        body = DUA_BODY;
        chan = CH_DUA;
        release(); // adhan player + its audio focus
        try {
            Notification n = duaNote(this, true, false);
            if (Build.VERSION.SDK_INT >= 29) startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(NID, n);
        } catch (Exception e) {
            Diag.log(this, "DUA_FGS_ERR", e.toString());
            duaNotice(this, NID_DUA, false);
            finish();
            return;
        }
        EndListener l = endListener; // the adhan screen is not needed during the dua
        if (l != null) l.onEnded();
        play(DUA_SOUND);
        if (!playing) return; // play() already showed the dua text and finished the service
        Diag.log(this, "DUA_START", "dua al-wasila playing");
    }

    /** End of the dua: the text stays in the shade as a normal dismissible notification; the user stop button removes it. */
    private void finishDua(boolean keepText) {
        boolean was = playing;
        playing = false;
        release();
        if (keepText) {
            try { stopForeground(Service.STOP_FOREGROUND_DETACH); } catch (Exception ignored) { }
            duaNotice(this, NID, true); // same id as the playing notification: it becomes a normal dismissible one without a second pop-up
        } else {
            try { stopForeground(true); } catch (Exception ignored) { }
        }
        stopSelf();
        EndListener l = endListener;
        if (was && l != null) l.onEnded();
    }

    /** The user pressed a stop button (screen, notification, bridge). Adhan phase: adhan stops, the dua text is still shown (no audio). Dua phase: everything stops. */
    private void userStop() {
        if (sal || iq) { finish(); return; }
        if (phase == PH_ADHAN && playing) {
            finish();
            duaNotice(this, NID_DUA, false);
        } else if (phase == PH_DUA) finishDua(false);
        else finish();
    }

    private void release() {
        if (mp != null) { try { mp.stop(); } catch (Exception ignored) { } mp.release(); mp = null; }
        if (am != null && hasFocus && focusReq != null) { am.abandonAudioFocusRequest(focusReq); hasFocus = false; }
    }

    private void finish() {
        boolean was = playing;
        playing = false;
        release();
        PrayerSilence.hold(this, false);
        try { stopForeground(true); } catch (Exception ignored) { }
        stopSelf();
        EndListener l = endListener;
        if (was && l != null) l.onEnded();
    }

    @Override public void onDestroy() {
        removeAnchor();
        release();
        PrayerSilence.hold(this, false);
        if (current == this) current = null;
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
