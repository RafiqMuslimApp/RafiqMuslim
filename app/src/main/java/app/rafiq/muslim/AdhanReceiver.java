package app.rafiq.muslim;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import androidx.core.content.ContextCompat;

import org.json.JSONObject;

/** Fires at prayer time - works with the app closed, screen locked and in Doze (unless the OEM blocks it - see Diag log). */
public class AdhanReceiver extends BroadcastReceiver {
    static final long STALE_MS = 10 * 60 * 1000L, EARLY_MS = 2500L;
    /** What a handled item started: nothing, an audio file (adhan / salawat) or the spoken reading of a dhikr / hadith. */
    private static final int NONE = 0, AUDIO = 1, VOICE = 2;

    @Override
    public void onReceive(Context ctx, Intent in) {
        /* تحميل مسبق قبل الوقت: بيجهّز المشغّل بس، ومش بيبدأ أي صوت ومش بيحجز المفتاح */
        if (in.getBooleanExtra("preload", false)) {
            try {
                Intent svc = new Intent(ctx, AdhanService.class).setAction(AdhanService.ACT_PRELOAD);
                Bundle ex = in.getExtras();
                if (ex != null) svc.putExtras(ex);
                ContextCompat.startForegroundService(ctx, svc);
                Diag.log(ctx, "PRELOAD_REQ", "key=" + in.getStringExtra("key"));
            } catch (Exception e) { Diag.log(ctx, "PRELOAD_ERR", "service: " + e); }
            return;
        }
        try {
            long at = in.getLongExtra("at", 0);
            boolean real = in.getBooleanExtra("clk", false); // prayer: `at` is a real instant; reminder: `at` is phone-clock time
            long off = real ? TrueTime.offset(ctx) : 0;
            if (at > 0 && System.currentTimeMillis() + off < at - EARLY_MS) {
                // the phone clock was corrected / the offset was refined after this alarm was armed: it went off too early - arm it again, do not fire
                Diag.log(ctx, "EARLY", "alarm came " + ((at - System.currentTimeMillis() - off) / 1000) + "s before the real time key=" + in.getStringExtra("key") + " - re-armed");
                return;
            }
            int state = handle(ctx, in, NONE);
            // other reminders due in the very same moment (e.g. the hourly dhikr and the nightly hadith): all of them are delivered
            if (at > 0) {
                for (JSONObject o : AdhanScheduler.dueTogether(ctx, real ? at - off : at, in.getStringExtra("key"))) {
                    try { state = Math.max(state, handle(ctx, AdhanScheduler.intentFor(ctx, o), state)); }
                    catch (Exception e) { Diag.log(ctx, "RECEIVER_ERR", "sibling: " + e); }
                }
            }
        } catch (Exception e) {
            Diag.log(ctx, "RECEIVER_ERR", e.toString());
        } finally {
            AdhanScheduler.scheduleNext(ctx); // arm the following item
        }
    }

    /** Handles one due item. {@code prior}: what an item handled just before it (same moment) already started. Returns what this one started. */
    private int handle(Context ctx, Intent in, int prior) {
        String key = in.getStringExtra("key");
        long at = in.getLongExtra("at", 0);
        long late = at > 0 ? System.currentTimeMillis() + (in.getBooleanExtra("clk", false) ? TrueTime.offset(ctx) : 0) - at : 0; // against the clock `at` is written in
        boolean reminder = "reminders".equals(in.getStringExtra("ch")), sal = "salawat".equals(in.getStringExtra("ch"));
        Diag.log(ctx, reminder ? "REMINDER_FIRED" : "FIRED", "key=" + key + " late=" + (late / 1000) + "s");
        if (at > 0 && late > STALE_MS) {
            Diag.log(ctx, "STALE", "skipped, delivered more than 10 min late key=" + key);
            return NONE;
        }
        if (sal && (AdhanService.isPlaying() || prior == AUDIO)) {
            Diag.log(ctx, "SALAWAT_SKIP", "adhan/audio is playing, skipped key=" + key);
            return NONE;
        }
        if (AdhanScheduler.isClaimed(ctx, key)) {
            if (!reminder) Diag.log(ctx, "DUPLICATE", "already handled key=" + key);
            return NONE;
        }
        int started = NONE;
        boolean play = in.getBooleanExtra("play", true), notif = in.getBooleanExtra("notif", true), tts = in.getBooleanExtra("tts", false);
        String title = in.getStringExtra("title"), body = in.getStringExtra("body"), route = in.getStringExtra("route"), say = in.getStringExtra("say"), did = in.getStringExtra("did");
        if (prior != NONE && play) play = false; // two sounds in one moment: the first wins, the other is shown as a notification
        if (key == null || !key.startsWith("test")) Inbox.add(ctx, title, body, sal ? "salawat" : (reminder ? "reminder" : "adhan"));
        if (play) {
            try {
                Intent svc = new Intent(ctx, AdhanService.class);
                Bundle ex = in.getExtras();
                if (ex != null) svc.putExtras(ex);
                ContextCompat.startForegroundService(ctx, svc);
                started = AUDIO;
                Diag.log(ctx, "SERVICE", "start requested key=" + key);
            } catch (Exception e) {
                Diag.log(ctx, "SERVICE_ERR", "could not start service (" + e + ") - notification only");
                AdhanService.notifyOnly(ctx, title, body, sal);
            }
        } else {
            // the synthetic (text-to-speech) voice is only for the pre-adhan alert; every other reminder is read only when a real reciter recording of it is saved
            int nid0 = in.getIntExtra("id", 0);
            boolean pre = in.getBooleanExtra("pre", false) || AdhanScheduler.isPreAdhanId(nid0) || nid0 == 9560; // by id too: alerts scheduled before the update carry no flag
            boolean clip = did != null && !did.isEmpty() && AdhkarAudio.files(ctx, did) != null;
            if (!pre && !clip && did != null && !did.isEmpty()) AdhkarAudio.prefetch(ctx); // not downloaded yet: recording next time, voice now
            // the pre-adhan alert has its own switch in the settings ("تنبيه صوتي قبل الأذان"): the general "read reminders aloud" switch only governs the recorded dhikr clips
            boolean adhanNow = AdhanService.isPlaying() && !pre; // the early notice comes minutes before the adhan: a leftover "playing" state of an earlier prayer must never mute it
            // every adhkar notification carries tts=true: a dhikr with a saved reciter recording plays it, otherwise the phone's Arabic voice
            // reads the text, so no dhikr is silent (before this, only dhikrs with a downloaded recording had sound)
            boolean voice = tts && prior != AUDIO && !adhanNow && (pre || SpeakService.enabled(ctx));
            if (pre && !voice) Diag.log(ctx, "PRE_NOVOICE", "no spoken alert: tts=" + tts + " prior=" + prior + " adhanPlaying=" + AdhanService.isPlaying() + " id=" + nid0 + " key=" + key);
            if (pre && voice) Diag.log(ctx, "PRE_VOICE", "id=" + nid0 + " adhanPlayingFlag=" + AdhanService.isPlaying());
            if (voice && SpeakService.enqueue(ctx, title, body, say, route, false, did, pre)) {
                started = VOICE;
                Diag.log(ctx, "TTS_REQUEST", "reading requested key=" + key);
            } else if (notif) {
                if (voice) Diag.log(ctx, "TTS_REQUEST_ERR", "service could not start - notification only key=" + key);
                AdhanService.notifyOnly(ctx, title, body, reminder || sal, route);
            }
        }
        AdhanScheduler.markClaimed(ctx, key); // only now: a failed start above no longer burns the key silently
        return started;
    }
}
