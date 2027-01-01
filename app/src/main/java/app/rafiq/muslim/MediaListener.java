package app.rafiq.muslim;

import android.content.ComponentName;
import android.app.Notification;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.List;

/**
 * The standard Android way to follow the media that is playing: once the user switches "رفيق المسلم" on in the notification-access
 * screen, the phone lets this service see the media sessions of every player. Notifications are read only for two things: received voice messages
 * (VoiceInbox) and the picture of a player's own media notification, used as the cover when the player gives none.
 * Every change of track / cover / play state redraws the "وسائط غلاف" widgets.
 */
public class MediaListener extends NotificationListenerService {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<MediaController> watching = new ArrayList<>();
    private MediaSessionManager msm;
    private volatile String lastKey = "";
    private static volatile MediaListener inst;
    private HandlerThread bgT;
    private Handler bg;
    private boolean ticking;
    private int tickN;

    /** While something plays: every second a real frame of a local video is drawn (when a widget wants it), every fifth second the position of the track is saved. */
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            ticking = false;
            try {
                final MediaController mc = MediaNow.pick(MediaNow.sessions(MediaListener.this));
                if (mc == null || !MediaNow.isPlaying(mc)) return; // the next play-state change starts the ticker again
                tickN++;
                if (MediaNow.wantFrames(MediaListener.this, mc) && bg != null) bg.post(() -> { if (MediaNow.grabFrame(MediaListener.this, mc)) push.run(); });
                if (tickN % 5 == 0 && bg != null) bg.post(() -> MediaNow.savePos(MediaListener.this, mc));
                ensureTicker();
            } catch (Throwable t) { Diag.log(MediaListener.this, "MEDIA_TICK", String.valueOf(t)); }
        }
    };

    private void ensureTicker() { if (!ticking) { ticking = true; ui.postDelayed(tick, 1000); } }

    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = new MediaSessionManager.OnActiveSessionsChangedListener() {
        @Override public void onActiveSessionsChanged(List<MediaController> l) { attach(l); schedule(); }
    };

    private final MediaController.Callback cb = new MediaController.Callback() {
        @Override public void onMetadataChanged(android.media.MediaMetadata m) { schedule(); }
        @Override public void onPlaybackStateChanged(PlaybackState s) { schedule(); ensureTicker(); }
        @Override public void onSessionDestroyed() { schedule(); }
    };

    /** Runs on the background thread (never the main thread): a first instant pass without any file lookups so the widget switches to the new track at once, then the full pass with the real cover. */
    private final Runnable push = new Runnable() {
        @Override public void run() {
            try {
                MediaNow.Snap q;
                MediaNow.quick = true;
                try { q = MediaNow.snap(MediaListener.this, true); } finally { MediaNow.quick = false; }
                String qk = keyOf(q);
                if (!qk.equals(lastKey)) {
                    lastKey = qk;
                    MediaNow.quick = true;
                    try { WxWidget.pushMedia(MediaListener.this); } finally { MediaNow.quick = false; }
                }
                MediaNow.Snap s = MediaNow.snap(MediaListener.this, true);
                String key = keyOf(s);
                if (!key.equals(lastKey)) { lastKey = key; WxWidget.pushMedia(MediaListener.this); }
            } catch (Throwable t) { MediaNow.quick = false; Diag.log(MediaListener.this, "MEDIA_PUSH", String.valueOf(t)); }
        }
    };

    private static String keyOf(MediaNow.Snap s) {
        return s == null ? "-" : s.title + "|" + s.artist + "|" + s.playing + "|" + MediaNow.artSig(s.art) + "|" + s.live + "|" + s.fresh + "|" + s.voiceId;
    }

    private final Runnable pushOnBg = new Runnable() {
        @Override public void run() { Handler h = bg; if (h != null) h.post(push); else push.run(); }
    };

    private void schedule() { ui.removeCallbacks(pushOnBg); ui.postDelayed(pushOnBg, 80); } // players fire several callbacks per track change

    /** The picture of the player's own media notification (a channel / account / site picture, a video thumbnail...), or null. */
    static Bitmap notifArt(String pkg) {
        MediaListener l = inst;
        if (l == null || pkg == null || pkg.isEmpty()) return null;
        try {
            StatusBarNotification[] a = l.getActiveNotifications();
            if (a == null) return null;
            for (StatusBarNotification sb : a) {
                if (!pkg.equals(sb.getPackageName())) continue;
                Notification n = sb.getNotification();
                if (n == null || n.extras == null) continue;
                if (!n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION) && !Notification.CATEGORY_TRANSPORT.equals(n.category)) continue;
                Bitmap b = null;
                Icon ic = n.getLargeIcon();
                if (ic != null) b = toBitmap(ic.loadDrawable(l));
                if (b == null) { try { b = (Bitmap) n.extras.getParcelable(Notification.EXTRA_LARGE_ICON); } catch (Throwable ignored) { } }
                if (b != null) return b;
            }
        } catch (Throwable ignored) { }
        return null;
    }

    private static Bitmap toBitmap(Drawable d) {
        if (d == null) return null;
        if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null) return ((BitmapDrawable) d).getBitmap();
        int w = Math.max(1, d.getIntrinsicWidth()), h = Math.max(1, d.getIntrinsicHeight());
        Bitmap b = Bitmap.createBitmap(Math.min(w, 512), Math.min(h, 512), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        d.setBounds(0, 0, cv.getWidth(), cv.getHeight());
        d.draw(cv);
        return b;
    }

    private void attach(List<MediaController> l) {
        for (MediaController mc : watching) { try { mc.unregisterCallback(cb); } catch (Throwable ignored) { } }
        watching.clear();
        if (l == null) return;
        for (MediaController mc : l) { try { mc.registerCallback(cb, ui); watching.add(mc); } catch (Throwable ignored) { } }
    }

    @Override public void onListenerConnected() {
        inst = this;
        try {
            msm = (MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
            ComponentName me = new ComponentName(this, MediaListener.class);
            if (bgT == null) { bgT = new HandlerThread("media-frames"); bgT.start(); bg = new Handler(bgT.getLooper()); }
            msm.addOnActiveSessionsChangedListener(sessions, me, ui);
            attach(msm.getActiveSessions(me));
            EqEngine.restore(this); // this service lives as long as the media access is on, so it keeps the saved equaliser alive
            lastKey = "";
            schedule();
            ensureTicker();
        } catch (Throwable t) { Diag.log(this, "MEDIA_LISTEN", String.valueOf(t)); }
    }

    /** Every posted notification goes to VoiceInbox, which keeps only the ones that are a received voice message. */
    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        VoiceInbox.onPosted(this, sbn);
        try { // a player's media notification appeared / changed: its picture may replace the app logo on the widget
            Notification n = sbn == null ? null : sbn.getNotification();
            if (n != null && n.extras != null && n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) { MediaNow.dropFallback(); schedule(); }
        } catch (Throwable ignored) { }
    }

    @Override public void onListenerDisconnected() {
        if (inst == this) inst = null;
        try { if (msm != null) msm.removeOnActiveSessionsChangedListener(sessions); } catch (Throwable ignored) { }
        attach(null);
        try { requestRebind(new ComponentName(this, MediaListener.class)); } catch (Throwable ignored) { }
    }

    @Override public void onDestroy() {
        if (inst == this) inst = null;
        ui.removeCallbacks(pushOnBg);
        ui.removeCallbacks(tick);
        MediaNow.releaseFrames();
        if (bgT != null) { bgT.quitSafely(); bgT = null; bg = null; }
        try { if (msm != null) msm.removeOnActiveSessionsChangedListener(sessions); } catch (Throwable ignored) { }
        attach(null);
        super.onDestroy();
    }
}
