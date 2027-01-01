package app.rafiq.muslim;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

/**
 * Plays one received voice note (see VoiceInbox) as a normal track: foreground service + MediaSession, so the "وسائط غلاف" widget,
 * the lock screen and headset buttons control it exactly like any other player. Next / previous move between the saved notes.
 */
public class VoiceService extends Service implements MediaPlayer.OnPreparedListener, MediaPlayer.OnCompletionListener, MediaPlayer.OnErrorListener, AudioManager.OnAudioFocusChangeListener {
    static final String A_PLAY = "app.rafiq.muslim.VN_PLAY", A_TOGGLE = "app.rafiq.muslim.VN_TOGGLE", A_STOP = "app.rafiq.muslim.VN_STOP";
    private static final String CH = "voice_media";
    private static final int NID = 7311;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private MediaPlayer mp;
    private MediaSession session;
    private AudioManager am;
    private AudioFocusRequest focus;
    private VoiceInbox.Item cur;
    private boolean prepared, wantPlay;
    private int gen; // a newer request makes the older one's background file search stop

    static volatile boolean alive = false;

    /** Starts (or switches) the service on the given note. Safe from the widget's tap: a user tap on a widget may start a foreground service. */
    static void play(Context c, String id) {
        Intent i = new Intent(c, VoiceService.class).setAction(A_PLAY).putExtra("id", id);
        try { if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i); }
        catch (Throwable t) { Diag.log(c, "VOICE_START", String.valueOf(t)); }
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        alive = true;
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        session = new MediaSession(this, "RafiqVoice");
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { resume(); }
            @Override public void onPause() { pause(); }
            @Override public void onStop() { finish(); }
            @Override public void onSeekTo(long pos) { try { if (mp != null && prepared) mp.seekTo((int) pos); } catch (Throwable ignored) { } publish(); }
            @Override public void onSkipToNext() { step(true); }
            @Override public void onSkipToPrevious() { step(false); }
        });
        session.setActive(true);
    }

    @Override public int onStartCommand(Intent in, int flags, int startId) {
        startFg();
        String a = in == null ? A_STOP : in.getAction();
        if (A_PLAY.equals(a)) load(in.getStringExtra("id"));
        else if (A_TOGGLE.equals(a)) { if (mp != null && mp.isPlaying()) pause(); else resume(); }
        else finish();
        return START_NOT_STICKY;
    }

    // ------------------------------------------------------------------ loading
    private void load(final String id) {
        final int my = ++gen;
        final VoiceInbox.Item it = VoiceInbox.byId(this, id);
        if (it == null) { finish(); return; }
        cur = it;
        wantPlay = true;
        releasePlayer();
        publish();
        new Thread(() -> { // the file may still be arriving (the app downloads it right after the notification): look for a few seconds
            Uri u = null;
            for (int i = 0; i < 12 && u == null && my == gen; i++) {
                u = VoiceInbox.findFile(this, it);
                if (u == null) { try { Thread.sleep(400); } catch (InterruptedException e) { return; } }
            }
            if (my != gen) return;
            final Uri fu = u;
            ui.post(() -> { if (my == gen) start(fu); });
        }, "voice-find").start();
    }

    private void start(Uri u) {
        if (u == null) { // this app keeps its voice notes private: open its chat so the note can be played there
            VoiceInbox.openChat(this, cur);
            finish();
            return;
        }
        try {
            releasePlayer();
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            mp.setDataSource(this, u);
            mp.setOnPreparedListener(this);
            mp.setOnCompletionListener(this);
            mp.setOnErrorListener(this);
            prepared = false;
            mp.prepareAsync();
        } catch (Throwable t) {
            Diag.log(this, "VOICE_ERR", "start " + t);
            VoiceInbox.openChat(this, cur);
            finish();
        }
    }

    @Override public void onPrepared(MediaPlayer m) {
        prepared = true;
        if (!wantPlay) { publish(); return; }
        if (!grabFocus()) { publish(); return; }
        try { m.start(); } catch (Throwable ignored) { }
        if (cur != null) VoiceInbox.markPlayed(this, cur.id); // the "جديد" badge goes as soon as the note is played
        publish();
        try { WxWidget.pushMedia(this); } catch (Throwable ignored) { }
    }

    @Override public void onCompletion(MediaPlayer m) {
        wantPlay = false;
        VoiceInbox.Item nx = cur == null ? null : VoiceInbox.neighbour(this, cur.id, true);
        if (nx != null && nx.isNew) { load(nx.id); return; } // the next unplayed note of the same inbox plays by itself
        finish();
    }

    @Override public boolean onError(MediaPlayer m, int what, int extra) {
        Diag.log(this, "VOICE_ERR", "player " + what + "/" + extra);
        VoiceInbox.openChat(this, cur);
        finish();
        return true;
    }

    // ------------------------------------------------------------------ controls
    private void resume() {
        wantPlay = true;
        if (mp == null) { if (cur != null) load(cur.id); return; }
        if (!prepared) return;
        if (!grabFocus()) return;
        try { mp.start(); } catch (Throwable ignored) { }
        publish();
    }

    private void pause() {
        wantPlay = false;
        try { if (mp != null && prepared && mp.isPlaying()) mp.pause(); } catch (Throwable ignored) { }
        publish();
    }

    private void step(boolean newer) {
        VoiceInbox.Item n = cur == null ? null : VoiceInbox.neighbour(this, cur.id, newer);
        if (n != null) load(n.id);
    }

    private boolean grabFocus() {
        if (am == null) return true;
        if (Build.VERSION.SDK_INT >= 26) {
            if (focus == null) focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setOnAudioFocusChangeListener(this).build();
            return am.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        }
        return am.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    @Override public void onAudioFocusChange(int change) {
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) pause();
    }

    // ------------------------------------------------------------------ session + notification
    private void publish() {
        try {
            if (session == null) return;
            boolean playing = false;
            int pos = 0, dur = 0;
            try { if (mp != null && prepared) { playing = mp.isPlaying(); pos = mp.getCurrentPosition(); dur = mp.getDuration(); } } catch (Throwable ignored) { }
            String who = cur == null ? "" : cur.who, app = cur == null ? "" : (cur.group.isEmpty() ? cur.app : cur.app + " · " + cur.group);
            MediaMetadata.Builder md = new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, who).putString(MediaMetadata.METADATA_KEY_ARTIST, app)
                    .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, who).putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, app)
                    .putString(MediaMetadata.METADATA_KEY_ALBUM, cur == null ? "" : MediaNow.VOICE_TAG + cur.id);
            if (dur > 0) md.putLong(MediaMetadata.METADATA_KEY_DURATION, dur);
            Bitmap av = cur == null ? null : VoiceInbox.avatar(this, cur);
            if (av == null && cur != null) av = MediaNow.appIcon(this, cur.pkg);
            if (av != null) { md.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, av); md.putBitmap(MediaMetadata.METADATA_KEY_ART, av); }
            session.setMetadata(md.build());
            long acts = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP | PlaybackState.ACTION_SEEK_TO;
            if (cur != null && VoiceInbox.neighbour(this, cur.id, true) != null) acts |= PlaybackState.ACTION_SKIP_TO_NEXT;
            if (cur != null && VoiceInbox.neighbour(this, cur.id, false) != null) acts |= PlaybackState.ACTION_SKIP_TO_PREVIOUS;
            int st = playing ? PlaybackState.STATE_PLAYING : (wantPlay && !prepared ? PlaybackState.STATE_BUFFERING : PlaybackState.STATE_PAUSED);
            session.setPlaybackState(new PlaybackState.Builder().setActions(acts).setState(st, pos, playing ? 1f : 0f, SystemClock.elapsedRealtime()).build());
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NID, notif());
        } catch (Throwable t) { Diag.log(this, "VOICE_ERR", "publish " + t); }
    }

    private Notification notif() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CH) == null) {
            NotificationChannel ch = new NotificationChannel(CH, "الرسائل الصوتية", NotificationManager.IMPORTANCE_LOW);
            ch.setSound(null, null);
            nm.createNotificationChannel(ch);
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_notify).setContentTitle(cur == null ? "رسالة صوتية" : cur.who).setContentText(cur == null ? "" : cur.app)
                .setOngoing(true).setShowWhen(false).setVisibility(Notification.VISIBILITY_PUBLIC)
                .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()));
        return b.build();
    }

    private void startFg() {
        Notification n = notif();
        if (Build.VERSION.SDK_INT >= 29) startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(NID, n);
    }

    // ------------------------------------------------------------------ end
    private void releasePlayer() {
        prepared = false;
        if (mp != null) { try { mp.reset(); mp.release(); } catch (Throwable ignored) { } mp = null; }
    }

    private void finish() {
        gen++;
        releasePlayer();
        if (am != null) {
            try { if (Build.VERSION.SDK_INT >= 26 && focus != null) am.abandonAudioFocusRequest(focus); else am.abandonAudioFocus(this); } catch (Throwable ignored) { }
        }
        try { if (session != null) session.setActive(false); } catch (Throwable ignored) { }
        try { stopForeground(true); } catch (Throwable ignored) { }
        stopSelf();
        ui.postDelayed(() -> { try { WxWidget.pushMedia(getApplicationContext()); } catch (Throwable ignored) { } }, 400);
    }

    @Override public void onDestroy() {
        alive = false;
        gen++;
        releasePlayer();
        if (session != null) { try { session.setActive(false); session.release(); } catch (Throwable ignored) { } session = null; }
        super.onDestroy();
    }
}
