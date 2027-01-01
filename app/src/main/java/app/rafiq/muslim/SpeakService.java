package app.rafiq.muslim;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reads a dhikr / hadith / reminder aloud - with a real reciter recording when one is cached (AdhkarAudio), otherwise with the phone's own Arabic text-to-speech voice, from a foreground (mediaPlayback)
 * service, so it works with the app closed and the screen locked - exactly like the adhan path (alarm -> receiver -> service).
 * Works on Android 8.0 (API 26) and every later version: no API above 26 is required, newer rules (foreground-service types,
 * notification permission, exact alarms) are handled by the manifest and by the fallbacks below.
 * If anything prevents speech (no Arabic voice, muted phone, engine crash, service not allowed to start) the reminder is shown as
 * an ordinary notification with the app chime instead - a reminder is never lost silently.
 */
public class SpeakService extends Service implements AudioManager.OnAudioFocusChangeListener {
    static final String ACT_STOP = "app.rafiq.muslim.SPEAK_STOP";
    static final String PREFS = "speak_prefs";
    static final int NID_MANUAL = 7713;
    private static final long ENGINE_TIMEOUT_MS = 9000L, START_TIMEOUT_MS = 12000L;

    /** Lets the web page know whether the voice is speaking, and why a manual reading failed. */
    interface StateListener { void onState(boolean speaking, String error); }

    static volatile StateListener listener;
    static volatile boolean speaking;
    static volatile SpeakService current;

    // ---------------------------------------------------------------- preferences (synced from the page)

    private static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    /** Master switch of the "read dhikr aloud" setting. On by default (same default as the page). */
    static boolean enabled(Context c) { return sp(c).getBoolean("on", true); }

    static int volume(Context c) { return Math.max(0, Math.min(100, sp(c).getInt("vol", 80))); }

    static void setPrefs(Context c, boolean on, int vol) {
        sp(c).edit().putBoolean("on", on).putInt("vol", Math.max(0, Math.min(100, vol))).apply();
        if (!on) stopNow(c);
    }

    // ---------------------------------------------------------------- public entry points

    /** Starts (or queues) a reading. Returns false when Android refused to start the service - the caller then shows a normal notification. */
    /** {@code did}: id of the dhikr; when a reciter recording of it is cached it is played instead of the text-to-speech voice. */
    static boolean enqueue(Context c, String title, String body, String say, String route, boolean manual, String did, boolean pre) {
        try {
            Intent i = new Intent(c, SpeakService.class)
                .putExtra("title", title).putExtra("body", body).putExtra("say", say)
                .putExtra("route", route).putExtra("manual", manual).putExtra("did", did == null ? "" : did).putExtra("pre", pre);
            ContextCompat.startForegroundService(c, i);
            return true;
        } catch (Exception e) {
            Diag.log(c, "TTS_START_ERR", e.toString());
            return false;
        }
    }

    static void stopNow(final Context c) {
        final SpeakService s = current;
        if (s == null) return;
        new Handler(Looper.getMainLooper()).post(new Runnable() { @Override public void run() { s.userStop(); } });
    }

    // ---------------------------------------------------------------- text preparation

    /** Makes the text pronounceable: spells out the salutation sign, drops tatweel / Quranic annotation marks, collapses spaces. */
    static String clean(String s) {
        if (s == null) return "";
        s = s.replace("ﷺ", " صلى الله عليه وسلم ")
            .replace("﷽", " بسم الله الرحمن الرحيم ")
            .replace("ـ", "")
            .replaceAll("[\\u06D6-\\u06DC\\u06DF-\\u06E8\\u06EA-\\u06ED]", "")
            .replace("…", ".")
            .replaceAll("[\\u200B-\\u200F\\u202A-\\u202E]", "")
            .replaceAll("\\s+", " ");
        return s.trim();
    }

    /** Splits into sentence-sized pieces so one very long text can never exceed the engine limit and a pause is natural. */
    static List<String> chunks(String t) {
        ArrayList<String> out = new ArrayList<>();
        if (t == null || t.isEmpty()) return out;
        int max = 3500;
        try { max = Math.min(max, TextToSpeech.getMaxSpeechInputLength() - 100); } catch (Throwable ignored) { }
        if (max < 200) max = 200;
        StringBuilder b = new StringBuilder();
        for (String sentence : t.split("(?<=[.،؛؟!?:\\n])\\s+")) {
            while (sentence.length() > max) { // no punctuation at all: cut at a space
                int cut = sentence.lastIndexOf(' ', max);
                if (cut < max / 2) cut = max;
                if (b.length() > 0) { out.add(b.toString().trim()); b.setLength(0); }
                out.add(sentence.substring(0, cut).trim());
                sentence = sentence.substring(cut).trim();
            }
            if (b.length() + sentence.length() + 1 > 240 && b.length() > 0) { out.add(b.toString().trim()); b.setLength(0); }
            b.append(sentence).append(' ');
        }
        if (b.toString().trim().length() > 0) out.add(b.toString().trim());
        return out;
    }

    // ---------------------------------------------------------------- engine selection (shared with the settings check)

    /**
     * Finds a text-to-speech engine that really has an Arabic voice. The phone's default engine is tried first, then Google's and every
     * other installed engine (many phones default to an engine without Arabic while Google's engine, which has it, is installed).
     */
    static final class Picker {
        interface Cb { void done(TextToSpeech tts, String reason); } // reason == null: tts is ready and speaks Arabic

        private final Context ctx;
        private final Cb cb;
        private final Handler ui = new Handler(Looper.getMainLooper());
        private final List<String> engines = new ArrayList<>();
        private final Set<String> tried = new HashSet<>();
        private int idx = 0, gen = 0;
        private boolean finished, anyEngine;
        private TextToSpeech cur;
        private Runnable timeout;

        Picker(Context c, Cb cb) { this.ctx = c.getApplicationContext(); this.cb = cb; }

        void start() {
            engines.add(null); // the phone's default engine
            try {
                List<ResolveInfo> l = ctx.getPackageManager().queryIntentServices(new Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0);
                List<String> others = new ArrayList<>();
                for (ResolveInfo ri : l) {
                    if (ri.serviceInfo == null) continue;
                    String p = ri.serviceInfo.packageName;
                    if ("com.google.android.tts".equals(p)) engines.add(p); else others.add(p);
                }
                engines.addAll(others);
            } catch (Exception ignored) { }
            next();
        }

        void cancel() { finished = true; ui.removeCallbacksAndMessages(null); shutdown(cur); cur = null; }

        private void next() {
            if (finished) return;
            if (idx >= engines.size()) { done(null, anyEngine ? "no_ar" : "no_engine"); return; }
            final String eng = engines.get(idx++);
            if (eng != null && tried.contains(eng)) { next(); return; }
            final int myGen = ++gen;
            final TextToSpeech[] h = new TextToSpeech[1];
            TextToSpeech.OnInitListener l = new TextToSpeech.OnInitListener() {
                @Override public void onInit(final int status) {
                    ui.post(new Runnable() { @Override public void run() { onInitDone(h[0], status, myGen); } }); // posted: h[0] is assigned by then
                }
            };
            try { h[0] = eng == null ? new TextToSpeech(ctx, l) : new TextToSpeech(ctx, l, eng); }
            catch (Exception e) { Diag.log(ctx, "TTS_ENGINE_ERR", String.valueOf(eng) + ": " + e); next(); return; }
            cur = h[0];
            timeout = new Runnable() {
                @Override public void run() {
                    if (finished || myGen != gen) return;
                    Diag.log(ctx, "TTS_ENGINE_TIMEOUT", "engine did not start in time: " + (h[0] == null ? "?" : h[0].getDefaultEngine()));
                    shutdown(h[0]); cur = null; next();
                }
            };
            ui.postDelayed(timeout, ENGINE_TIMEOUT_MS);
        }

        private void onInitDone(TextToSpeech t, int status, int myGen) {
            if (finished || myGen != gen) { if (t != null && myGen != gen) shutdown(t); return; }
            if (timeout != null) ui.removeCallbacks(timeout);
            if (t == null || status != TextToSpeech.SUCCESS) { shutdown(t); cur = null; next(); return; }
            anyEngine = true;
            String name = engines.get(idx - 1);
            try { if (name == null) name = t.getDefaultEngine(); if (name != null) tried.add(name); } catch (Throwable ignored) { }
            Locale loc = arabic(t);
            if (loc == null) { Diag.log(ctx, "TTS_NO_ARABIC", "engine " + name + " has no Arabic voice"); shutdown(t); cur = null; next(); return; }
            configure(t);
            Diag.log(ctx, "TTS_READY", "engine=" + name + " locale=" + loc);
            done(t, null);
        }

        private void done(TextToSpeech t, String reason) {
            if (finished) return;
            finished = true;
            if (timeout != null) ui.removeCallbacks(timeout);
            cur = null;
            cb.done(t, reason);
        }

        private static Locale arabic(TextToSpeech t) {
            String[] tags = { "ar", "ar-SA", "ar-EG", "ar-AE", "ar-JO", "ar-MA", "ar-XA" };
            for (String tag : tags) {
                try {
                    Locale l = Locale.forLanguageTag(tag);
                    if (t.isLanguageAvailable(l) >= TextToSpeech.LANG_AVAILABLE && t.setLanguage(l) >= TextToSpeech.LANG_AVAILABLE) return l;
                } catch (Exception ignored) { }
            }
            return null;
        }

        /** Guesses whether a voice is male from its name / features (Android has no gender API). 1 = male, -1 = female, 0 = unknown. */
        private static int maleScore(Voice v) {
            String n = (v.getName() == null ? "" : v.getName()).toLowerCase(Locale.ROOT);
            if (v.getFeatures() != null) for (String f : v.getFeatures()) if (f != null) n += " " + f.toLowerCase(Locale.ROOT);
            if (n.contains("female") || n.contains("woman")) return -1;
            if (n.contains("male") || n.contains("man")) return 1;
            // Google's Arabic voice codes (ar-xa-x-<code>-local / -network): male voices
            if (n.contains("-arc-") || n.contains("-ard-") || n.contains("-arb-")) return 1;
            return 0;
        }

        /** Prefers an installed MALE Arabic voice that does not need the internet (so it also speaks offline), and a slightly calmer pace. */
        private static void configure(TextToSpeech t) {
            boolean male = false;
            try {
                Voice best = null;
                java.util.Set<Voice> all = t.getVoices();
                if (all != null) for (Voice v : all) {
                    if (v == null || v.getLocale() == null || !"ar".equals(v.getLocale().getLanguage())) continue;
                    if (v.getFeatures() != null && v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
                    if (v.isNetworkConnectionRequired()) continue;
                    if (best == null) { best = v; continue; }
                    int a = maleScore(v), b = maleScore(best);
                    if (a > b || (a == b && v.getQuality() > best.getQuality())) best = v;
                }
                if (best != null) { t.setVoice(best); male = maleScore(best) > 0; }
            } catch (Throwable ignored) { }
            // when no voice is known to be male, a lower pitch gives a deeper, masculine tone
            try { t.setSpeechRate(0.9f); t.setPitch(male ? 1.0f : 0.8f); } catch (Throwable ignored) { }
        }

        private static void shutdown(TextToSpeech t) { if (t != null) { try { t.stop(); } catch (Throwable ignored) { } try { t.shutdown(); } catch (Throwable ignored) { } } }
    }

    // ---------------------------------------------------------------- service

    private static final class Job {
        String title, body, say, route, did;
        List<File> clips;
        boolean manual, done, audio, pre; // pre: the pre-adhan alert - the only job allowed to use the text-to-speech voice
        int nid, seq;
        List<String> parts;
        int idx;
    }

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ArrayDeque<Job> queue = new ArrayDeque<>();
    private Job cur, fgJob;
    private int seqCounter;
    private TextToSpeech tts;
    private Picker picker;
    private boolean ready, failedEngine;
    private String engineReason;
    private AudioManager am;
    private AudioFocusRequest focusReq;
    private PowerManager.WakeLock wl;
    private Runnable startTimeout, maxTimeout;
    private MediaPlayer mp;

    @Override public void onCreate() { super.onCreate(); current = this; }

    @Override
    public int onStartCommand(Intent in, int flags, int startId) {
        if (in == null) { finishAll(); return START_NOT_STICKY; }
        if (ACT_STOP.equals(in.getAction())) { Diag.log(this, "TTS_STOP", "stop action"); userStop(); return START_NOT_STICKY; }
        if (in.getBooleanExtra("manual", false)) { finishAll(); return START_NOT_STICKY; } // reading text aloud on request was removed
        Job j = new Job();
        j.title = in.getStringExtra("title");
        j.body = in.getStringExtra("body");
        j.say = in.getStringExtra("say");
        j.route = in.getStringExtra("route");
        j.manual = in.getBooleanExtra("manual", false);
        j.did = in.getStringExtra("did");
        j.pre = in.getBooleanExtra("pre", false);
        if (!j.manual && j.did != null && !j.did.isEmpty()) {
            List<File> f = AdhkarAudio.files(this, j.did);
            if (f != null) { j.clips = f; j.audio = true; } else AdhkarAudio.prefetch(this); // not downloaded yet: voice now, recording next time
        }
        j.seq = ++seqCounter;
        j.nid = j.manual ? NID_MANUAL : 200000 + (int) (System.currentTimeMillis() % 100000L);
        if (j.title == null || j.title.isEmpty()) j.title = j.manual ? "رفيق المسلم" : "الأذكار";
        if (j.body == null || j.body.isEmpty()) j.body = j.say == null ? "" : j.say;
        if (j.manual && j.body.length() > 140) j.body = j.body.substring(0, 140) + " …";
        try {
            if (fgJob == null) { fgJob = j; goForeground(j, note(j, true, false)); }
            else { goForeground(fgJob, note(fgJob, true, true)); if (!j.manual) postFinal(j, false); }
        } catch (Exception e) {
            Diag.log(this, "TTS_FGS_ERR", e.toString());
            if (!j.manual) AdhanService.notifyOnly(this, j.title, j.body, true, j.route);
            if (fgJob == null || fgJob == j) { fgJob = null; stopSelf(); }
            return START_NOT_STICKY;
        }
        acquireWake();
        queue.add(j);
        if (failedEngine && !j.audio) { failAll(engineReason); return START_NOT_STICKY; }
        if (!ready && !j.audio) ensureEngine();
        pump();
        return START_NOT_STICKY;
    }

    private void goForeground(Job j, Notification n) {
        if (Build.VERSION.SDK_INT >= 29) startForeground(j.nid, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(j.nid, n);
    }

    private void ensureEngine() {
        if (picker != null) return;
        picker = new Picker(this, new Picker.Cb() {
            @Override public void done(TextToSpeech t, String reason) {
                picker = null;
                if (reason != null || t == null) {
                    failedEngine = true; engineReason = reason == null ? "no_engine" : reason;
                    Diag.log(SpeakService.this, "TTS_UNAVAILABLE", engineReason);
                    failAll(engineReason);
                    return;
                }
                tts = t;
                t.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(final String id) { ui.post(new Runnable() { @Override public void run() { onUttStart(id); } }); }
                    @Override public void onDone(final String id) { ui.post(new Runnable() { @Override public void run() { onUttDone(id); } }); }
                    @Override public void onError(String id) { onError(id, -1); }
                    @Override public void onError(final String id, final int code) { ui.post(new Runnable() { @Override public void run() { onUttError(id, code); } }); }
                });
                ready = true;
                pump();
            }
        });
        picker.start();
    }

    /** Takes the next job when idle. */
    private void pump() {
        if (cur != null) return;
        Job n = queue.peek();
        if (n == null) { if (fgJob == null) finishAll(); return; }
        if (!ready && !n.audio) return; // a recorded dhikr does not need the text-to-speech engine
        Job j = queue.poll();
        cur = j;
        speakCurrent();
    }

    private AudioAttributes pickAttrs(boolean pre) {
        try {
            if (am == null) am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            boolean mediaOk = am.getStreamVolume(AudioManager.STREAM_MUSIC) > 0 && !am.isStreamMute(AudioManager.STREAM_MUSIC);
            if (mediaOk) return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
            boolean notifOk = am.getStreamVolume(AudioManager.STREAM_NOTIFICATION) > 0 && !am.isStreamMute(AudioManager.STREAM_NOTIFICATION)
                && am.getRingerMode() == AudioManager.RINGER_MODE_NORMAL;
            if (notifOk) return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
            if (pre && am.getStreamVolume(AudioManager.STREAM_ALARM) > 0 && !am.isStreamMute(AudioManager.STREAM_ALARM))
                return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(); // the early notice is meant to be heard even when media is muted
            return null; // phone is silent: nothing would be heard, show the normal notification instead
        } catch (Exception e) {
            return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        }
    }

    private void speakCurrent() {
        final Job j = cur;
        if (j == null) return;
        int vol = volume(this);
        AudioAttributes attrs = pickAttrs(j.pre);
        if (j.pre) { try { Diag.log(this, "PRE_AUDIO", "usage=" + (attrs == null ? "none" : attrs.getUsage()) + " music=" + am.getStreamVolume(AudioManager.STREAM_MUSIC) + " alarm=" + am.getStreamVolume(AudioManager.STREAM_ALARM) + " notif=" + am.getStreamVolume(AudioManager.STREAM_NOTIFICATION) + " ringer=" + am.getRingerMode() + " vol=" + vol); } catch (Exception ignored) { } }
        if (vol == 0 || attrs == null) { failJob(j, vol == 0 ? "volume" : "muted"); return; }
        if (j.audio) { playClips(j, attrs); return; }
        j.parts = chunks(clean(j.say != null && !j.say.isEmpty() ? j.say : j.body));
        j.idx = 0;
        if (j.parts.isEmpty()) { completeJob(j); return; }
        try {
            tts.setAudioAttributes(attrs);
            requestFocus(attrs);
        } catch (Exception e) { failJob(j, "audio:" + e); return; }
        int total = 0;
        for (String p : j.parts) total += p.length();
        cancelTimers();
        maxTimeout = new Runnable() { @Override public void run() { Diag.log(SpeakService.this, "TTS_TIMEOUT", "reading took too long"); try { tts.stop(); } catch (Exception ignored) { } if (cur == j) completeJob(j); } };
        ui.postDelayed(maxTimeout, 20000L + total * 160L);
        speakPart(j);
    }

    private void speakPart(Job j) {
        try {
            Bundle p = new Bundle();
            p.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, Math.max(0.05f, volume(this) / 100f));
            int r = tts.speak(j.parts.get(j.idx), TextToSpeech.QUEUE_FLUSH, p, "s" + j.seq + "_" + j.idx);
            if (r != TextToSpeech.SUCCESS) { failJob(j, "speak=" + r); return; }
            if (startTimeout != null) ui.removeCallbacks(startTimeout);
            final Job jj = j;
            startTimeout = new Runnable() { @Override public void run() { if (cur == jj && !speaking) { Diag.log(SpeakService.this, "TTS_NO_START", "engine never started speaking"); failJob(jj, "no_start"); } } };
            ui.postDelayed(startTimeout, START_TIMEOUT_MS);
        } catch (Exception e) { failJob(j, e.toString()); }
    }

    // ---------------------------------------------------------------- recorded reciter audio

    private void playClips(final Job j, final AudioAttributes attrs) {
        try { requestFocus(attrs); } catch (Exception e) { audioFallback(j, "audio:" + e); return; }
        j.idx = 0;
        cancelTimers();
        maxTimeout = new Runnable() { @Override public void run() { Diag.log(SpeakService.this, "TTS_TIMEOUT", "recording took too long"); releasePlayer(); if (cur == j) completeJob(j); } };
        ui.postDelayed(maxTimeout, 4 * 60 * 1000L);
        playClip(j, attrs);
    }

    private void playClip(final Job j, final AudioAttributes attrs) {
        releasePlayer();
        try {
            MediaPlayer p = new MediaPlayer();
            mp = p;
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(attrs.getUsage()).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            p.setDataSource(j.clips.get(j.idx).getAbsolutePath());
            float v = Math.max(0.05f, volume(this) / 100f);
            p.setVolume(v, v);
            p.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer m) {
                    if (cur != j || mp != m) return;
                    m.start();
                    setSpeaking(true, null);
                    if (j.idx == 0) Diag.log(SpeakService.this, "ADHKAR_AUDIO_PLAY", "key=" + j.nid + " dhikr=" + j.did);
                }
            });
            p.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer m) {
                    if (cur != j || mp != m) return;
                    j.idx++;
                    if (j.idx < j.clips.size()) playClip(j, attrs); else { releasePlayer(); completeJob(j); }
                }
            });
            p.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer m, int what, int extra) {
                    if (cur == j && mp == m) audioFallback(j, "player=" + what + "/" + extra);
                    return true;
                }
            });
            p.prepareAsync();
        } catch (Exception e) { audioFallback(j, e.toString()); }
    }

    /** The recording would not play: forget it (it is downloaded again later) and read the dhikr with the text-to-speech voice instead. */
    private void audioFallback(Job j, String reason) {
        Diag.log(this, "ADHKAR_AUDIO_FAIL", "dhikr=" + j.did + " " + reason);
        cancelTimers();
        releasePlayer();
        AdhkarAudio.discard(this, j.did);
        AdhkarAudio.prefetch(this);
        if (!j.pre) { failJob(j, "recording:" + reason); return; } // no synthetic voice for anything but the pre-adhan alert: plain notification instead
        j.audio = false; j.clips = null;
        if (cur == j) cur = null;
        queue.addFirst(j);
        if (failedEngine) { failAll(engineReason); return; }
        if (!ready) ensureEngine();
        pump();
    }

    private void releasePlayer() {
        MediaPlayer p = mp;
        mp = null;
        if (p == null) return;
        try { p.setOnPreparedListener(null); p.setOnCompletionListener(null); p.setOnErrorListener(null); } catch (Exception ignored) { }
        try { p.stop(); } catch (Exception ignored) { }
        try { p.release(); } catch (Exception ignored) { }
    }

    private boolean mine(String id) { return id != null && cur != null && id.startsWith("s" + cur.seq + "_"); }

    private void onUttStart(String id) {
        if (!mine(id)) return;
        if (startTimeout != null) ui.removeCallbacks(startTimeout);
        setSpeaking(true, null);
        if (cur.idx == 0) Diag.log(this, "TTS_SPEAK", "started key=" + cur.nid + " chars=" + (cur.say == null ? cur.body.length() : cur.say.length()));
    }

    private void onUttDone(String id) {
        if (!mine(id)) return;
        Job j = cur;
        j.idx++;
        if (j.idx < j.parts.size()) speakPart(j); else completeJob(j);
    }

    private void onUttError(String id, int code) {
        if (!mine(id)) return;
        failJob(cur, "engine_error=" + code);
    }

    private void completeJob(Job j) {
        cancelTimers();
        releasePlayer();
        if (cur != j || j.done) return;
        j.done = true;
        cur = null;
        Diag.log(this, "TTS_DONE", "finished key=" + j.nid);
        retire(j, true);
    }

    /** Reading could not happen: a reminder still reaches the user as a normal notification with the app chime. */
    private void failJob(Job j, String reason) {
        cancelTimers();
        releasePlayer();
        Diag.log(this, "TTS_FAIL", "key=" + (j == null ? 0 : j.nid) + " " + reason);
        try { if (tts != null) tts.stop(); } catch (Exception ignored) { }
        if (j == null || j.done) return;
        j.done = true;
        if (cur == j) cur = null;
        retire(j, false);
        if (j.manual) setSpeaking(false, reason);
        else AdhanService.notifyOnly(this, j.title, j.body, true, j.route);
    }

    private void failAll(String reason) {
        Job j = cur; cur = null;
        ArrayList<Job> all = new ArrayList<>();
        if (j != null) all.add(j);
        all.addAll(queue); queue.clear();
        for (Job x : all) {
            if (x.done) continue;
            x.done = true;
            retire(x, false);
            if (x.manual) setSpeaking(false, reason);
            else AdhanService.notifyOnly(this, x.title, x.body, true, x.route);
        }
        finishAll();
    }

    /**
     * A job is over. Spoken reminder: its notification stays as a normal dismissible one (like the dua after the adhan).
     * Failed one: its silent notification is removed (the caller shows the chime notification). Manual reading: no notification at all.
     */
    private void retire(Job j, boolean keep) {
        boolean wasFg = fgJob == j;
        Job next = queue.peek();
        if (wasFg) {
            if (next != null) {
                try { fgJob = next; goForeground(next, note(next, true, true)); } catch (Exception e) { fgJob = null; }
            } else {
                fgJob = null;
                try { stopForeground(j.manual || !keep ? Service.STOP_FOREGROUND_REMOVE : Service.STOP_FOREGROUND_DETACH); } catch (Exception ignored) { }
            }
        }
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (j.manual || !keep) nm.cancel(j.nid);
            else postFinal(j, true);
        } catch (Exception ignored) { }
        if (queue.isEmpty() && cur == null) { setSpeaking(false, null); finishAll(); }
        else { setSpeaking(false, null); pump(); }
    }

    private void postFinal(Job j, boolean quiet) {
        try { ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).notify(j.nid, note(j, false, quiet)); }
        catch (Exception e) { Diag.log(this, "NOTIFY_ERR", "speak: " + e); }
    }

    /** Stop button / switch turned off / focus lost: stops the voice now; spoken reminders keep their text in the shade. */
    private void userStop() {
        cancelTimers();
        releasePlayer();
        queue.clear();
        try { if (tts != null) tts.stop(); } catch (Exception ignored) { }
        Job j = cur; cur = null;
        if (j == null && fgJob != null) j = fgJob;
        if (j != null) retire(j, true);
        else finishAll();
    }

    private void finishAll() {
        cancelTimers();
        releasePlayer();
        queue.clear(); cur = null;
        abandonFocus();
        releaseWake();
        setSpeaking(false, null);
        if (fgJob != null) { try { stopForeground(Service.STOP_FOREGROUND_REMOVE); } catch (Exception ignored) { } fgJob = null; }
        stopSelf();
    }

    private void cancelTimers() {
        if (startTimeout != null) { ui.removeCallbacks(startTimeout); startTimeout = null; }
        if (maxTimeout != null) { ui.removeCallbacks(maxTimeout); maxTimeout = null; }
    }

    private void setSpeaking(boolean on, String err) {
        boolean changed = speaking != on;
        speaking = on;
        StateListener l = listener;
        if (l != null && (changed || err != null)) { try { l.onState(on, err); } catch (Exception ignored) { } }
    }

    // ---------------------------------------------------------------- audio focus / wake lock

    private void requestFocus(AudioAttributes attrs) {
        try {
            if (am == null) am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (focusReq == null) focusReq = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(attrs).setOnAudioFocusChangeListener(this, ui).build();
            am.requestAudioFocus(focusReq); // speech is played even when focus is refused (e.g. during a call the system keeps it quiet itself)
        } catch (Exception e) { Diag.log(this, "TTS_FOCUS_ERR", e.toString()); }
    }

    private void abandonFocus() {
        try { if (am != null && focusReq != null) am.abandonAudioFocusRequest(focusReq); } catch (Exception ignored) { }
        focusReq = null;
    }

    @Override public void onAudioFocusChange(int change) {
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            if (speaking || cur != null) { Diag.log(this, "TTS_FOCUS_LOST", "another app took audio focus"); userStop(); }
        }
    }

    private void acquireWake() {
        try {
            if (wl == null) { wl = ((PowerManager) getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "rafiq:speak"); wl.setReferenceCounted(false); }
            wl.acquire(3 * 60 * 1000L);
        } catch (Exception ignored) { }
    }

    private void releaseWake() { try { if (wl != null && wl.isHeld()) wl.release(); } catch (Exception ignored) { } }

    // ---------------------------------------------------------------- notification

    private Notification note(Job j, boolean ongoing, boolean quiet) {
        AdhanService.channels(this);
        NotificationCompat.Builder b = new NotificationCompat.Builder(this, AdhanService.CH_SPEAK)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(j.title)
            .setContentText(j.body)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(j.body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(AdhanService.openApp(this, j.route))
            .setOnlyAlertOnce(quiet)
            .setAutoCancel(!ongoing)
            .setOngoing(ongoing);
        if (ongoing) {
            Intent st = new Intent(this, SpeakService.class).setAction(ACT_STOP);
            b.addAction(0, "إيقاف", PendingIntent.getService(this, 3, st, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        return b.build();
    }

    @Override public void onDestroy() {
        cancelTimers();
        releasePlayer();
        if (picker != null) { picker.cancel(); picker = null; }
        if (tts != null) { try { tts.stop(); } catch (Exception ignored) { } try { tts.shutdown(); } catch (Exception ignored) { } tts = null; }
        abandonFocus();
        releaseWake();
        setSpeaking(false, null);
        if (current == this) current = null;
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
