package app.rafiq.muslim;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/**
 * "اقرأ بصوتي": continuous Arabic speech recognition for the recitation coach. The phone's own recognizer (usually Google's) turns the
 * recitation into text; the page compares it word by word with the verse. A recognizer session ends after a short silence, so this
 * class restarts it as long as the coach is on, and reports everything to the page as small JSON events (window.__recEv).
 * The app never records or stores audio; the audio goes only to the recognizer service the phone itself uses.
 */
final class Reciter {
    interface Out { void js(String code); }

    private final Activity act;
    private final Out out;
    private final Handler h = new Handler(Looper.getMainLooper());
    private SpeechRecognizer sr;
    private boolean on, muted;
    private String lang = "ar-SA";
    private int hard;      // consecutive real failures (not "nothing heard")
    private long lastLvl;  // throttle for the level meter

    Reciter(Activity a, Out o) { act = a; out = o; }

    static boolean available(Context c) {
        try { return SpeechRecognizer.isRecognitionAvailable(c); } catch (Throwable t) { return false; }
    }

    /** Safe to call from any thread. */
    void start(final String l) {
        h.post(new Runnable() { @Override public void run() {
            if (l != null && !l.isEmpty()) lang = l;
            on = true; hard = 0;
            if (!available(act)) { fail(-2); return; }
            mute();
            begin();
        } });
    }

    /** Safe to call from any thread. */
    void stop() {
        h.post(new Runnable() { @Override public void run() { stopNow(true); } });
    }

    void destroy() {
        h.post(new Runnable() { @Override public void run() {
            stopNow(false);
            killRecognizer();
        } });
    }

    // ------------------------------------------------------------------ internals (main thread only)
    private void stopNow(boolean tell) {
        boolean was = on;
        on = false;
        h.removeCallbacksAndMessages(null);
        try { if (sr != null) sr.cancel(); } catch (Throwable ignored) { }
        unmute();
        if (was && tell) emit("{\"t\":\"end\"}");
    }

    private void killRecognizer() {
        try { if (sr != null) { sr.cancel(); sr.destroy(); } } catch (Throwable ignored) { }
        sr = null;
    }

    private void begin() {
        if (!on) return;
        try {
            if (sr == null) { sr = SpeechRecognizer.createSpeechRecognizer(act); sr.setRecognitionListener(new L()); }
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang);
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
            i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, act.getPackageName());
            // a reciter pauses between words and verses: do not cut the session at the first breath (honoured by some recognizers)
            i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3500L);
            i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L);
            sr.startListening(i);
        } catch (Throwable t) { retryOrFail(5); }
    }

    private void again(long delay) {
        h.postDelayed(new Runnable() { @Override public void run() { begin(); } }, delay);
    }

    private void retryOrFail(int code) {
        if (!on) return;
        hard++;
        if (hard >= 3) { fail(code); return; }
        killRecognizer();
        again(500);
    }

    private void fail(int code) {
        on = false;
        h.removeCallbacksAndMessages(null);
        unmute();
        killRecognizer();
        emit("{\"t\":\"err\",\"code\":" + code + "}");
    }

    private void emit(String json) {
        try { out.js("window.__recEv&&window.__recEv(" + json + ")"); } catch (Throwable ignored) { }
    }

    /** The recognizer plays a beep every time a session starts; with automatic restarts that would be constant, so the notification and system streams are muted while listening (media volume is left alone so the reference recitation stays audible). */
    private void mute() {
        if (muted) return;
        try {
            AudioManager am = (AudioManager) act.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            int[] st = { AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_SYSTEM };
            for (int s : st) {
                try {
                    if (Build.VERSION.SDK_INT >= 23) am.adjustStreamVolume(s, AudioManager.ADJUST_MUTE, 0);
                    else am.setStreamMute(s, true);
                } catch (Throwable ignored) { }
            }
            muted = true;
        } catch (Throwable ignored) { }
    }

    private void unmute() {
        if (!muted) return;
        muted = false;
        try {
            AudioManager am = (AudioManager) act.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            int[] st = { AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_SYSTEM };
            for (int s : st) {
                try {
                    if (Build.VERSION.SDK_INT >= 23) am.adjustStreamVolume(s, AudioManager.ADJUST_UNMUTE, 0);
                    else am.setStreamMute(s, false);
                } catch (Throwable ignored) { }
            }
        } catch (Throwable ignored) { }
    }

    private final class L implements RecognitionListener {
        @Override public void onReadyForSpeech(Bundle p) { hard = 0; emit("{\"t\":\"ready\"}"); }
        @Override public void onBeginningOfSpeech() { emit("{\"t\":\"speech\"}"); }
        @Override public void onRmsChanged(float rms) {
            long now = System.currentTimeMillis();
            if (now - lastLvl < 90) return;
            lastLvl = now;
            double v = Math.max(0, Math.min(1, (rms + 2) / 12.0));
            emit("{\"t\":\"lvl\",\"v\":" + String.format(java.util.Locale.US, "%.2f", v) + "}");
        }
        @Override public void onBufferReceived(byte[] b) { }
        @Override public void onEndOfSpeech() { }
        @Override public void onEvent(int t, Bundle p) { }

        @Override public void onPartialResults(Bundle b) {
            ArrayList<String> l = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (l == null || l.isEmpty()) return;
            emit("{\"t\":\"partial\",\"text\":" + JSONObject.quote(l.get(0)) + "}");
        }

        @Override public void onResults(Bundle b) {
            ArrayList<String> l = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (l != null && !l.isEmpty()) {
                JSONArray a = new JSONArray();
                for (String s : l) a.put(s);
                emit("{\"t\":\"final\",\"alts\":" + a + "}");
            } else emit("{\"t\":\"idle\"}");
            hard = 0;
            if (on) again(120);
        }

        @Override public void onError(int e) {
            if (!on) return;
            switch (e) {
                case SpeechRecognizer.ERROR_NO_MATCH:
                case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                    emit("{\"t\":\"idle\"}");
                    again(150);
                    return;
                case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                    fail(e); return;
                case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                case SpeechRecognizer.ERROR_CLIENT:
                    killRecognizer(); hard++;
                    if (hard >= 3) { fail(e); return; }
                    again(600);
                    return;
                default:
                    if (e == 12 || e == 13) { fail(e); return; } // language not supported / unavailable (API 31+)
                    retryOrFail(e);
            }
        }
    }
}
