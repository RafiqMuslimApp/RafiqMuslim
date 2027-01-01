package app.rafiq.muslim;

import android.Manifest;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.app.PendingIntent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.media.browse.MediaBrowser;
import android.os.Handler;
import android.os.Looper;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaMetadataRetriever;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Size;
import android.view.KeyEvent;

import androidx.core.app.NotificationManagerCompat;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.List;

/**
 * "وسائط غلاف": what is playing on the phone right now (any player app: songs, videos, YouTube, Reels, podcasts...), its cover, and the transport controls.
 * Data comes from the system media sessions (needs the notification-listener switch, the standard Android way); when a player
 * gives no cover, the cover is looked up in the audio files of the phone (needs the audio-files permission).
 * The last track is kept on disk so the widget can keep showing it after the player is closed.
 */
final class MediaNow {
    static final class Snap {
        String title = "", artist = "", album = "", pkg = "";
        String uri = "";                 // the media uri the player reports (a local file / a web link), "" when unknown
        String voiceId = "";             // set for a received voice note (see VoiceInbox)
        long pos, dur;                   // position / length in ms at the moment of reading
        Bitmap art;
        boolean playing, live, video, voice, fresh; // video: a local video file whose frames the widget can draw; fresh: a voice note not played yet ("جديد")
        boolean has() { return !title.isEmpty() || art != null; }
    }

    private static final String LAST_JSON = "media_last.json", LAST_ART = "media_last.jpg";
    private static final int MAX_ART = 1280, SMALL_ART = 700; // HD covers: kept up to 1280 px (was 640); anything under SMALL_ART is treated as a low-res stand-in
    /** Press animation state, read by WxRender while it draws the media buttons (-1 = none; 0 equaliser, 1 previous, 2 play / pause, 3 next). */
    static volatile int pressBtn = -1;
    static volatile float pressScale = 1f, pressGlow = 0f;
    private static volatile Snap last;
    static final String VOICE_TAG = "voice-note:"; // VoiceService marks its session with this in the album field
    private static String vidKey = "", vidUri = "", curVideoUri = "", curVideoPkg = "";
    private static boolean vidIs;
    private static volatile PendingIntent sessionPi;
    private static volatile String sessionPkg = "";
    private static volatile Bitmap frame;
    private static volatile String frameUri = "";
    private static volatile long frameAt;
    private static MediaMetadataRetriever frameSrc;
    private static String frameSrcUri = "";
    private static int frameW, frameH;
    private static String savedArtKey = "";

    // ------------------------------------------------------------------ permissions
    static boolean listenerOn(Context c) {
        try { return NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.getPackageName()); } catch (Throwable t) { return false; }
    }

    /** Audio files (song covers) and video files (video thumbnails). Android 12 and below: one storage permission covers both. */
    static String[] filesPerms() {
        return Build.VERSION.SDK_INT >= 33 ? new String[]{Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO} : new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
    }

    static boolean filesOn(Context c) {
        for (String p : filesPerms()) if (c.checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false;
        return true;
    }

    private static boolean audioOn(Context c) { return Build.VERSION.SDK_INT >= 33 ? c.checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED : filesOn(c); }

    private static boolean videoOn(Context c) { return Build.VERSION.SDK_INT >= 33 ? c.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED : filesOn(c); }

    /** The system screen where the user switches the access on for this app (the detail page where Android has one). */
    static Intent accessIntent(Context c) {
        Intent i;
        if (Build.VERSION.SDK_INT >= 30) {
            i = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(c, MediaListener.class).flattenToString());
            if (i.resolveActivity(c.getPackageManager()) != null) return i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        return new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    // ------------------------------------------------------------------ sessions
    static List<MediaController> sessions(Context c) {
        try {
            MediaSessionManager m = (MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE);
            if (m == null || !listenerOn(c)) return null;
            return m.getActiveSessions(new ComponentName(c, MediaListener.class));
        } catch (Throwable t) { return null; }
    }

    static boolean isPlaying(MediaController mc) {
        PlaybackState s = mc == null ? null : mc.getPlaybackState();
        if (s == null) return false;
        int st = s.getState();
        return st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING || st == PlaybackState.STATE_FAST_FORWARDING
                || st == PlaybackState.STATE_REWINDING || st == PlaybackState.STATE_SKIPPING_TO_NEXT || st == PlaybackState.STATE_SKIPPING_TO_PREVIOUS;
    }

    /** The session to show: the first one that is playing, otherwise the first one that has a title. */
    static MediaController pick(List<MediaController> l) {
        if (l == null) return null;
        for (MediaController mc : l) if (isPlaying(mc)) return mc;
        for (MediaController mc : l) { MediaMetadata m = mc.getMetadata(); if (m != null && text(m, MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE).length() > 0) return mc; }
        for (MediaController mc : l) { PlaybackState ps = mc.getPlaybackState(); if (ps != null && ps.getState() == PlaybackState.STATE_PAUSED) return mc; } // a paused video with no metadata still shows (app name + icon)
        return null;
    }

    static String text(MediaMetadata m, String... keys) {
        for (String k : keys) { CharSequence v = m.getText(k); if (v != null && v.toString().trim().length() > 0) return v.toString().trim(); }
        return "";
    }

    private static String cacheKey = "";
    private static Bitmap cacheArt;
    private static boolean cacheIcon;      // the cached cover is only a stand-in (the player's notification picture / the app icon): look again soon
    private static long cacheAt;
    /** True while MediaListener draws the first, instant pass of a track change: no file / database lookups, so the widget switches at once; a full pass follows. */
    static volatile boolean quick;

    /** A media notification of the player just appeared: its picture may be the better cover, so a stand-in cover is looked up again. */
    static synchronized void dropFallback() { if (cacheIcon) cacheKey = ""; }

    /** Cheap fingerprint of a cover (size + a few pixels): lets the listener tell "same cover" from "new cover". */
    static int artSig(Bitmap b) {
        if (b == null) return 0;
        try {
            int w = b.getWidth(), h = b.getHeight(), r = w * 31 + h;
            int[][] pts = {{w / 2, h / 2}, {w / 4, h / 4}, {3 * w / 4, h / 4}, {w / 4, 3 * h / 4}, {3 * w / 4, 3 * h / 4}};
            for (int[] q : pts) r = r * 31 + b.getPixel(Math.max(0, Math.min(w - 1, q[0])), Math.max(0, Math.min(h - 1, q[1])));
            return r;
        } catch (Throwable t) { return 1; }
    }

    /** Reads the picked session into a Snap (the cover is found here, with every fallback). The cover is cached per track. */
    static synchronized Snap read(Context c, MediaController mc) {
        Snap s = readBase(c, mc);
        if (s.video && s.playing && frame != null && s.uri.equals(frameUri) && System.currentTimeMillis() - frameAt < 5000) s.art = frame; // a real frame of the video being played
        return s;
    }

    private static synchronized Snap readBase(Context c, MediaController mc) {
        Snap s = new Snap();
        if (mc == null) return s;
        s.pkg = String.valueOf(mc.getPackageName());
        s.playing = isPlaying(mc);
        s.live = true;
        try { PlaybackState ps0 = mc.getPlaybackState(); if (ps0 != null) s.pos = position(ps0); } catch (Throwable ignored) { }
        try { PendingIntent sa = mc.getSessionActivity(); if (sa != null) { sessionPi = sa; sessionPkg = s.pkg; } } catch (Throwable ignored) { } // the player's own screen, for bringing a closed player back
        MediaMetadata m = mc.getMetadata(); // null for players that publish only a playback state (many video apps): the app's name and icon are shown
        String app = appLabel(c, s.pkg);
        if (m != null) {
            s.title = text(m, MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
            s.artist = text(m, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, MediaMetadata.METADATA_KEY_AUTHOR);
            s.album = text(m, MediaMetadata.METADATA_KEY_ALBUM);
            s.dur = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
            String mu0 = m.getString(MediaMetadata.METADATA_KEY_MEDIA_URI);
            if (mu0 != null) s.uri = mu0;
            if (s.album.startsWith(VOICE_TAG)) { s.voice = true; s.voiceId = s.album.substring(VOICE_TAG.length()); s.album = ""; } // our own voice-note player
        }
        if (s.title.isEmpty()) s.title = app.isEmpty() ? s.pkg : app; // a video / story that plays without any title: show the app that plays it
        if (s.artist.isEmpty() && !app.isEmpty() && !app.equals(s.title)) s.artist = app; // videos have no artist: the app's name is the sub-line
        String key = s.pkg + "|" + s.title + "|" + s.artist + "|" + s.album + "|" + filesOn(c);
        if (key.equals(vidKey)) { if (!vidUri.isEmpty()) s.uri = vidUri; s.video = vidIs; }
        else if (!quick) { vidKey = key; resolveVideo(c, s); vidUri = s.video ? s.uri : ""; vidIs = s.video; }
        curVideoUri = s.video ? s.uri : ""; curVideoPkg = s.pkg;
        if (key.equals(cacheKey) && cacheArt != null && !(cacheIcon && System.currentTimeMillis() - cacheAt > 4000)) { s.art = cacheArt; return s; }
        Bitmap b = null, small = null;
        boolean waiting = false; // a cover is being downloaded: do not cache the stand-in
        if (m != null) {
            String[] bk = {MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON};
            for (String k : bk) { try { b = m.getBitmap(k); } catch (Throwable ignored) { } if (b != null) break; }
            if (b != null && Math.max(b.getWidth(), b.getHeight()) < SMALL_ART) { small = b; b = null; } // many players hand over a tiny bitmap: look for the real cover first
            if (b == null) {
                String[] uk = {MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI};
                for (String k : uk) {
                    String u = m.getString(k);
                    if (u == null || u.isEmpty()) continue;
                    if (isWeb(u)) { // web players, browsers, social apps: the cover is a link
                        b = remoteGet(u);
                        if (b == null && !remoteFailed(u)) { remoteStart(c, u); waiting = true; }
                    } else if (!quick) b = fromUri(c, uriOf(u));
                    if (b != null) break;
                }
            }
            if (b == null) { String mu = m.getString(MediaMetadata.METADATA_KEY_MEDIA_URI); if (!quick && mu != null && !mu.isEmpty() && !isWeb(mu)) { Uri u = uriOf(mu); b = embedded(c, u); if (b == null) b = videoFrame(c, u); } }
        }
        if (b == null && !quick) b = lookup(c, s.title, s.artist, s.album); // the cover embedded in the audio file is usually full size
        if (b == null && small == null && !quick) b = lookupVideo(c, s.title);
        if (b == null) b = small; // nothing better found (or the HD one is still downloading): the small one stands in
        boolean standIn = false;
        if (b == null) { b = MediaListener.notifArt(s.pkg); standIn = b != null; } // the picture the player itself shows in its notification (channel / account / site picture), before the app's logo
        if (b == null) { b = appIcon(c, s.pkg); standIn = true; } // last resort so the widget is never blank: the icon of the app that is playing
        s.art = b == null ? null : shrink(b);
        if (!waiting && !quick) { cacheKey = key; cacheArt = s.art; cacheIcon = standIn; cacheAt = System.currentTimeMillis(); } // a track without any cover is searched again next time (the player may add it a moment later)
        return s;
    }

    // ------------------------------------------------------------------ video: is it a local video, and live frames of it
    static boolean isLocal(String u) {
        if (u == null || u.isEmpty()) return false;
        if (u.startsWith("/")) return true;
        String l = u.toLowerCase(java.util.Locale.ROOT);
        return l.startsWith("content://") || l.startsWith("file://");
    }

    private static boolean videoName(String n) {
        return n != null && n.toLowerCase(java.util.Locale.ROOT).matches(".*\\.(mp4|mkv|webm|avi|mov|3gp|m4v|flv|ts|wmv)(\\?.*)?$");
    }

    /** Decides whether the current track is a local video (then its frames can be drawn) and finds its uri when the player did not report one. */
    private static void resolveVideo(Context c, Snap s) {
        try {
            if (isLocal(s.uri)) {
                Uri u = uriOf(s.uri);
                String mt = null;
                try { mt = c.getContentResolver().getType(u); } catch (Throwable ignored) { }
                if ((mt != null && mt.startsWith("video/")) || videoName(s.uri)) { s.video = true; return; }
                if (mt != null && mt.startsWith("audio/")) return;
            }
            if (!s.uri.isEmpty() && !isLocal(s.uri)) return; // a web link: no frames, only the player's cover
            Uri v = videoUri(c, s.title);
            if (v != null) { s.uri = v.toString(); s.video = true; }
        } catch (Throwable ignored) { }
    }

    /** True when the playing track is a local video and a widget that wants frames is on screen (MediaListener's ticker asks). */
    static boolean wantFrames(Context c, MediaController mc) {
        try {
            if (mc == null || !isPlaying(mc) || curVideoUri.isEmpty() || !isLocal(curVideoUri) || !curVideoPkg.equals(mc.getPackageName())) return false;
            android.os.PowerManager pm = (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isInteractive()) return false;
            for (int id : WxStore.liveIds(c)) {
                JSONObject j = WxStore.cfg(c, id);
                if (j != null && "media_cover".equals(j.optString("style")) && WxCfg.flag(String.valueOf(j.opt("mLive")), true)) return true;
            }
        } catch (Throwable ignored) { }
        return false;
    }

    /** Takes the frame of the playing video at its current position (called off the main thread, about once a second). True when a new frame is ready. */
    static synchronized boolean grabFrame(Context c, MediaController mc) {
        try {
            PlaybackState ps = mc.getPlaybackState();
            if (ps == null || curVideoUri.isEmpty()) return false;
            if (frameSrc == null || !curVideoUri.equals(frameSrcUri)) {
                releaseFrames();
                MediaMetadataRetriever r = new MediaMetadataRetriever();
                r.setDataSource(c, uriOf(curVideoUri));
                int w = 0, h = 0;
                try { w = Integer.parseInt(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)); h = Integer.parseInt(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)); } catch (Throwable ignored) { }
                int rot = 0;
                try { rot = Integer.parseInt(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)); } catch (Throwable ignored) { }
                if (rot == 90 || rot == 270) { int t = w; w = h; h = t; }
                float k = w > 0 && h > 0 ? Math.min(1f, 720f / Math.max(w, h)) : 1f;
                frameW = Math.max(2, Math.round(w * k)); frameH = Math.max(2, Math.round(h * k));
                frameSrc = r; frameSrcUri = curVideoUri;
            }
            long us = position(ps) * 1000L;
            Bitmap b = null;
            if (Build.VERSION.SDK_INT >= 27 && frameW > 2 && frameH > 2) b = frameSrc.getScaledFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST, frameW, frameH);
            if (b == null) b = frameSrc.getFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST);
            if (b == null) return false;
            frame = b; frameUri = curVideoUri; frameAt = System.currentTimeMillis();
            return true;
        } catch (Throwable t) { releaseFrames(); return false; }
    }

    static synchronized void releaseFrames() {
        if (frameSrc != null) { try { frameSrc.release(); } catch (Throwable ignored) { } }
        frameSrc = null; frameSrcUri = "";
    }

    // ------------------------------------------------------------------ covers
    static String appLabel(Context c, String pkg) {
        try { PackageManager pm = c.getPackageManager(); return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString().trim(); } catch (Throwable t) { return ""; }
    }

    static Bitmap appIcon(Context c, String pkg) {
        try {
            Drawable d = c.getPackageManager().getApplicationIcon(pkg);
            if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null) return ((BitmapDrawable) d).getBitmap();
            int w = Math.max(1, d.getIntrinsicWidth()), h = Math.max(1, d.getIntrinsicHeight());
            Bitmap b = Bitmap.createBitmap(Math.min(w, 512), Math.min(h, 512), Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(b);
            d.setBounds(0, 0, cv.getWidth(), cv.getHeight());
            d.draw(cv);
            return b;
        } catch (Throwable t) { return null; }
    }

    /** Asks the cover host for a bigger picture when the link carries a size (YouTube Music / Google "=w60-h60", Spotify 300 px, Deezer, Apple). Falls back to the original link. */
    static String hdUrl(String u) {
        try {
            String r = u.replaceAll("=w\\d+-h\\d+(-[a-z0-9-]+)?$", "=w1280-h1280-l95-rj")
                    .replaceAll("=s\\d+(-[a-z0-9-]+)?$", "=s1280")
                    .replace("ab67616d00001e02", "ab67616d0000b273").replace("ab67616d00004851", "ab67616d0000b273")
                    .replaceAll("/(\\d{2,4})x\\1(-\\d+-\\d+-\\d+-\\d+)?\\.(jpg|png)(\\?.*)?$", "/1000x1000.$3")
                    .replaceAll("/\\d{2,4}x\\d{2,4}bb\\.(jpg|png)$", "/1000x1000bb.$1");
            return r;
        } catch (Throwable t) { return u; }
    }

    static boolean isWeb(String u) { String l = u.toLowerCase(java.util.Locale.ROOT); return l.startsWith("http://") || l.startsWith("https://"); }

    /** A plain path ("/storage/emulated/0/...") that some players report is turned into a file: uri. */
    static Uri uriOf(String s) { return s.startsWith("/") ? Uri.fromFile(new File(s)) : Uri.parse(s); }

    // ------------------------------------------------------------------ web covers (downloaded in the background, then the widget redraws)
    private static final java.util.LinkedHashMap<String, Bitmap> webArt = new java.util.LinkedHashMap<String, Bitmap>(8, 0.75f, true) {
        @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, Bitmap> e) { return size() > 3; }
    };
    private static final java.util.Set<String> webBusy = new java.util.HashSet<>(), webFail = new java.util.HashSet<>();

    static Bitmap remoteGet(String u) { synchronized (webArt) { return webArt.get(u); } }

    static boolean remoteFailed(String u) { synchronized (webArt) { return webFail.contains(u) || webBusy.contains(u); } }

    static void remoteStart(final Context ctx, final String u) {
        final Context c = ctx.getApplicationContext();
        synchronized (webArt) { if (webBusy.contains(u) || webFail.contains(u)) return; webBusy.add(u); }
        new Thread(() -> {
            Bitmap b = null;
            java.net.HttpURLConnection h = null;
            try {
                String[] tries = {hdUrl(u), u};
                for (int ti = 0; ti < (tries[0].equals(u) ? 1 : 2) && b == null; ti++) {
                String https = tries[ti].startsWith("http://") ? "https://" + tries[ti].substring(7) : tries[ti]; // cleartext is off in this app
                if (h != null) { try { h.disconnect(); } catch (Throwable ignored) { } }
                h = (java.net.HttpURLConnection) new java.net.URL(https).openConnection();
                h.setConnectTimeout(6000); h.setReadTimeout(8000); h.setInstanceFollowRedirects(true);
                h.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) RafiqMuslim");
                if (h.getResponseCode() == 200 && h.getContentLengthLong() < 12_000_000L) {
                    java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                    try (InputStream in = h.getInputStream()) { byte[] buf = new byte[16384]; int n; while ((n = in.read(buf)) > 0 && bo.size() < 12_000_000) bo.write(buf, 0, n); }
                    byte[] d = bo.toByteArray();
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(d, 0, d.length, o);
                    int sample = 1;
                    while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= MAX_ART) sample *= 2;
                    BitmapFactory.Options o2 = new BitmapFactory.Options();
                    o2.inSampleSize = sample;
                    b = BitmapFactory.decodeByteArray(d, 0, d.length, o2);
                }
                }
            } catch (Throwable t) { /* offline or blocked: the app icon stays */ } finally { if (h != null) try { h.disconnect(); } catch (Throwable ignored) { } }
            synchronized (webArt) { webBusy.remove(u); if (b != null) webArt.put(u, b); else webFail.add(u); }
            if (b != null) { try { WxWidget.pushMedia(c); } catch (Throwable ignored) { } }
        }, "media-cover").start();
    }

    /** A frame of a local video (content / file only: never the network, the widget works offline). */
    static Bitmap videoFrame(Context c, Uri u) {
        String sc = u.getScheme();
        if (sc == null || !(sc.equals("content") || sc.equals("file"))) return null;
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(c, u);
            Bitmap f = r.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            return f != null ? f : r.getFrameAtTime();
        } catch (Throwable t) { return null; } finally { try { r.release(); } catch (Throwable ignored) { } }
    }

    /** Finds the video among the video files of the phone (by its title or file name) and takes its thumbnail. */
    static Bitmap lookupVideo(Context c, String title) {
        Uri u = videoUri(c, title);
        if (u == null) return null;
        try {
            if (Build.VERSION.SDK_INT >= 29) { try { return c.getContentResolver().loadThumbnail(u, new Size(MAX_ART, MAX_ART), null); } catch (Throwable ignored) { } }
            else { Bitmap b = MediaStore.Video.Thumbnails.getThumbnail(c.getContentResolver(), ContentUris.parseId(u), MediaStore.Video.Thumbnails.MINI_KIND, null); if (b != null) return b; }
        } catch (Throwable ignored) { }
        return videoFrame(c, u);
    }

    /** The uri of the video among the video files of the phone that has this title (or file name), or null. */
    static Uri videoUri(Context c, String title) {
        if (title == null || title.isEmpty() || !videoOn(c)) return null;
        Cursor q = null;
        try {
            Uri col = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
            String bare = title.replaceFirst("(?i)\\.(mp4|mkv|webm|avi|mov|3gp|m4v|flv|ts|wmv)$", "");
            q = c.getContentResolver().query(col, new String[]{MediaStore.Video.Media._ID},
                    MediaStore.Video.Media.TITLE + "=? OR " + MediaStore.Video.Media.DISPLAY_NAME + "=? OR " + MediaStore.Video.Media.TITLE + "=? OR " + MediaStore.Video.Media.DISPLAY_NAME + " LIKE ?",
                    new String[]{title, title, bare, bare + ".%"}, MediaStore.Video.Media.DATE_ADDED + " DESC");
            if (q == null || !q.moveToFirst()) { // some players show a cleaned-up name: a loose match on the file name
                if (q != null) q.close();
                if (bare.length() < 4) return null;
                q = c.getContentResolver().query(col, new String[]{MediaStore.Video.Media._ID}, MediaStore.Video.Media.DISPLAY_NAME + " LIKE ?", new String[]{"%" + bare.replace("%", "").replace("_", "") + "%"}, MediaStore.Video.Media.DATE_ADDED + " DESC");
            }
            if (q == null || !q.moveToFirst()) return null;
            return ContentUris.withAppendedId(col, q.getLong(0));
        } catch (Throwable t) { /* no permission or no such video */ } finally { if (q != null) try { q.close(); } catch (Throwable ignored) { } }
        return null;
    }

    static Bitmap shrink(Bitmap b) {
        try {
            int m = Math.max(b.getWidth(), b.getHeight());
            if (m <= MAX_ART) return b;
            float k = MAX_ART / (float) m;
            return Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true);
        } catch (Throwable t) { return b; }
    }

    static Bitmap fromUri(Context c, Uri u) {
        String sc = u.getScheme();
        if (sc == null || !(sc.equals("content") || sc.equals("file") || sc.equals("android.resource"))) return null; // never the network: the widget works offline
        try (InputStream in = c.getContentResolver().openInputStream(u)) {
            if (in == null) return null;
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384]; int n;
            while ((n = in.read(buf)) > 0 && bo.size() < 24_000_000) bo.write(buf, 0, n);
            return sampled(bo.toByteArray());
        } catch (Throwable t) { return null; }
    }

    static Bitmap embedded(Context c, Uri u) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(c, u);
            byte[] d = r.getEmbeddedPicture();
            return d == null ? null : sampled(d);
        } catch (Throwable t) { return null; } finally { try { r.release(); } catch (Throwable ignored) { } }
    }

    /** Decodes a cover at no more than MAX_ART px (embedded covers are often 3000 px: decoding them in full is slow and heavy on memory). */
    static Bitmap sampled(byte[] d) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(d, 0, d.length, o);
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= MAX_ART) sample *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = sample;
        return BitmapFactory.decodeByteArray(d, 0, d.length, o2);
    }

    /** Finds the track among the audio files of the phone and takes the cover embedded in the file (or the system thumbnail). */
    static Bitmap lookup(Context c, String title, String artist, String album) {
        if (title == null || title.isEmpty() || !audioOn(c)) return null;
        Cursor q = null;
        try {
            Uri col = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
            String sel = MediaStore.Audio.Media.TITLE + "=?";
            String[] args = artist == null || artist.isEmpty() ? new String[]{title} : new String[]{title, artist};
            if (args.length == 2) sel += " AND " + MediaStore.Audio.Media.ARTIST + "=?";
            q = c.getContentResolver().query(col, new String[]{MediaStore.Audio.Media._ID, MediaStore.Audio.Media.ALBUM_ID}, sel, args, null);
            if ((q == null || !q.moveToFirst()) && args.length == 2) { // some players write a different artist text: the title alone
                if (q != null) q.close();
                q = c.getContentResolver().query(col, new String[]{MediaStore.Audio.Media._ID, MediaStore.Audio.Media.ALBUM_ID}, MediaStore.Audio.Media.TITLE + "=?", new String[]{title}, null);
            }
            if (q == null || !q.moveToFirst()) return null;
            long id = q.getLong(0), albumId = q.getLong(1);
            Uri u = ContentUris.withAppendedId(col, id);
            Bitmap b = embedded(c, u);
            if (b != null) return b;
            if (Build.VERSION.SDK_INT >= 29) { try { return c.getContentResolver().loadThumbnail(u, new Size(MAX_ART, MAX_ART), null); } catch (Throwable ignored) { } }
            else { b = fromUri(c, ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)); if (b != null) return b; }
        } catch (Throwable t) { /* no permission or no such track */ } finally { if (q != null) try { q.close(); } catch (Throwable ignored) { } }
        return null;
    }

    // ------------------------------------------------------------------ last track on disk
    static synchronized void remember(Context c, Snap s) {
        if (s == null || !s.has()) return;
        last = s;
        try {
            File d = WxStore.imgDir(c);
            writeJson(d, s);
            String ak = s.pkg + "|" + s.title + "|" + s.artist + "|" + artSig(s.art);
            if (!ak.equals(savedArtKey)) { // the cover is written only when the track (or its cover) changed
                File img = new File(d, LAST_ART);
                if (s.art != null && !s.video) { try (FileOutputStream f = new FileOutputStream(img)) { s.art.compress(Bitmap.CompressFormat.JPEG, 95, f); } }
                else if (s.art == null) img.delete();
                if (!(s.video && s.playing)) savedArtKey = ak; // a live video frame changes every second: not worth saving each time
            }
        } catch (Throwable t) { Diag.log(c, "MEDIA_SAVE", String.valueOf(t)); }
    }

    private static void writeJson(File d, Snap s) throws Exception {
        JSONObject o = new JSONObject().put("t", s.title).put("a", s.artist).put("al", s.album).put("p", s.pkg)
                .put("u", s.uri).put("pos", s.pos).put("dur", s.dur).put("vid", s.video).put("vo", s.voice).put("vi", s.voiceId);
        try (FileOutputStream f = new FileOutputStream(new File(d, LAST_JSON))) { f.write(o.toString().getBytes("UTF-8")); }
    }

    /** Called every few seconds while something plays: keeps the position of the track on disk, so a closed player can be resumed from where it was. */
    static synchronized void savePos(Context c, MediaController mc) {
        try {
            if (mc == null || last == null || !String.valueOf(mc.getPackageName()).equals(last.pkg)) return;
            PlaybackState ps = mc.getPlaybackState();
            if (ps == null) return;
            last.pos = position(ps);
            writeJson(WxStore.imgDir(c), last);
        } catch (Throwable ignored) { }
    }

    static synchronized Snap loadLast(Context c) {
        if (last != null) { Snap k = copy(last); k.live = false; k.playing = false; return refreshVoice(c, k); }
        try {
            File d = WxStore.imgDir(c), jf = new File(d, LAST_JSON);
            if (!jf.exists()) return null;
            byte[] b = new byte[(int) jf.length()];
            try (java.io.FileInputStream in = new java.io.FileInputStream(jf)) { int n = 0, r; while (n < b.length && (r = in.read(b, n, b.length - n)) > 0) n += r; }
            JSONObject o = new JSONObject(new String(b, "UTF-8"));
            Snap s = new Snap();
            s.title = o.optString("t"); s.artist = o.optString("a"); s.album = o.optString("al"); s.pkg = o.optString("p");
            s.uri = o.optString("u"); s.pos = o.optLong("pos"); s.dur = o.optLong("dur"); s.video = o.optBoolean("vid"); s.voice = o.optBoolean("vo"); s.voiceId = o.optString("vi");
            File img = new File(d, LAST_ART);
            if (img.exists()) s.art = BitmapFactory.decodeFile(img.getPath());
            last = s;
            Snap k = copy(s); k.live = false; k.playing = false;
            return refreshVoice(c, k);
        } catch (Throwable t) { return null; }
    }

    /** A remembered voice note shows its current state: still "new" or already played, with the sender's picture. */
    private static Snap refreshVoice(Context c, Snap k) {
        if (!k.voice || k.voiceId.isEmpty()) return k;
        VoiceInbox.Item it = VoiceInbox.byId(c, k.voiceId);
        return it == null ? k : VoiceInbox.toSnap(c, it);
    }

    private static Snap copy(Snap s) {
        Snap k = new Snap();
        k.title = s.title; k.artist = s.artist; k.album = s.album; k.pkg = s.pkg; k.art = s.art; k.playing = s.playing; k.live = s.live;
        k.uri = s.uri; k.pos = s.pos; k.dur = s.dur; k.video = s.video; k.voice = s.voice; k.voiceId = s.voiceId; k.fresh = s.fresh;
        return k;
    }

    /** What the widget shows: the live session, or (when asked to keep it) the last track played. */
    static Snap snap(Context c, boolean keepLast) {
        MediaController mc = pick(sessions(c));
        Snap live = null;
        if (mc != null) { Snap r = read(c, mc); if (r.has()) live = r; }
        if (live != null && live.playing) { remember(c, live); return live; } // something is playing right now: it is what the widget shows
        VoiceInbox.Item v = keepLast || live != null ? VoiceInbox.newest(c) : null; // a new voice note takes the widget while nothing plays
        if (v != null && voiceOn(c)) { Snap vs = VoiceInbox.toSnap(c, v); remember(c, vs); return vs; }
        if (live != null) { remember(c, live); return live; }
        return keepLast ? loadLast(c) : null;
    }

    /** The "show new voice notes" switch of the widgets (on unless every media widget turned it off). */
    static boolean voiceOn(Context c) {
        try {
            boolean any = false;
            for (int id : WxStore.liveIds(c)) {
                JSONObject j = WxStore.cfg(c, id);
                if (j != null && "media_cover".equals(j.optString("style"))) { any = true; if (WxCfg.flag(String.valueOf(j.opt("mVoice")), true)) return true; }
            }
            return !any;
        } catch (Throwable t) { return true; }
    }

    // ------------------------------------------------------------------ controls
    static final String CMD_TOGGLE = "toggle", CMD_NEXT = "next", CMD_PREV = "prev", CMD_OPEN = "open";

    /** Sends a transport command to the player. Without the notification-listener switch it falls back to the phone's media keys. */
    static void send(Context c, String cmd) {
        try {
            if (CMD_TOGGLE.equals(cmd)) { toggle(c); return; }
            MediaController mc = pick(sessions(c));
            if (mc != null) {
                MediaController.TransportControls t = mc.getTransportControls();
                if (CMD_NEXT.equals(cmd)) step(mc, t, true);
                else if (CMD_PREV.equals(cmd)) step(mc, t, false);
                return;
            }
            Snap shown = snap(c, true);
            if (shown != null && shown.voice) return; // a note that has not started yet: next / previous have nothing to move between
            dispatchKey(c, CMD_NEXT.equals(cmd) ? KeyEvent.KEYCODE_MEDIA_NEXT : CMD_PREV.equals(cmd) ? KeyEvent.KEYCODE_MEDIA_PREVIOUS : KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        } catch (Throwable t) { Diag.log(c, "MEDIA_CMD", cmd + ": " + t); }
    }

    static void dispatchKey(Context c, int code) {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
    }

    // ------------------------------------------------------------------ play / pause, and the forced resume of a closed player
    private static volatile boolean forcing;

    private static boolean isVoiceSession(MediaController mc) {
        try { MediaMetadata m = mc.getMetadata(); return m != null && text(m, MediaMetadata.METADATA_KEY_ALBUM).startsWith(VOICE_TAG); } catch (Throwable t) { return false; }
    }

    /** Pause when it plays. Otherwise play: a live paused player simply plays; a player that was closed (its session is gone) is brought back by force. */
    private static void toggle(Context ctx) {
        final Context c = ctx.getApplicationContext();
        final MediaController mc = pick(sessions(c));
        final Snap shown = snap(c, true);
        boolean liveVoice = mc != null && isVoiceSession(mc);
        if (shown != null && shown.voice && !liveVoice && !shown.voiceId.isEmpty()) { VoiceService.play(c, shown.voiceId); return; } // a received voice note: our own player
        if (mc != null && isPlaying(mc)) { mc.getTransportControls().pause(); return; }
        if (mc != null) mc.getTransportControls().play();
        if (forcing) return;
        forcing = true;
        final String pkg = mc != null ? mc.getPackageName() : (shown != null ? shown.pkg : "");
        new Thread(() -> {
            try { forceResume(c, pkg, shown, mc != null); }
            catch (Throwable t) { Diag.log(c, "MEDIA_FORCE", String.valueOf(t)); }
            finally { forcing = false; }
        }, "media-force").start();
    }

    /** Polls the sessions: is the given player (any player when pkg is empty) playing? */
    private static boolean waitPlaying(Context c, String pkg, long ms) {
        long end = SystemClock.elapsedRealtime() + ms;
        while (true) {
            List<MediaController> l = sessions(c);
            if (l != null) for (MediaController m : l) if (isPlaying(m) && (pkg.isEmpty() || pkg.equals(m.getPackageName()))) return true;
            if (SystemClock.elapsedRealtime() >= end) return false;
            try { Thread.sleep(150); } catch (InterruptedException e) { return false; }
        }
    }

    /** The cascade. Each step is tried only if the one before did not make the player play: (1) the live session (already pressed),
     *  (2) the player's media-browser service (the standard way a closed player is revived), (3) its media-button receiver,
     *  (4) the phone's own media key, (5) opening the player with the same file / link and pressing play. */
    private static void forceResume(Context c, String pkg, Snap target, boolean hadSession) throws Exception {
        boolean verify = listenerOn(c);
        if (hadSession && verify && waitPlaying(c, pkg, 900)) return;
        if (!pkg.isEmpty()) {
            if (viaBrowser(c, pkg) && verify && waitPlaying(c, pkg, 3500)) { restorePos(c, pkg, target); return; }
            if (viaButton(c, pkg, KeyEvent.KEYCODE_MEDIA_PLAY) && verify && waitPlaying(c, pkg, 2000)) { restorePos(c, pkg, target); return; }
        }
        dispatchKey(c, KeyEvent.KEYCODE_MEDIA_PLAY);
        if (!verify) return; // nothing can be checked without the access switch: one press only, never a second one that would pause it again
        if (waitPlaying(c, "", 1500)) { restorePos(c, pkg, target); return; }
        if (!pkg.isEmpty() && launch(c, pkg, target)) {
            long end = SystemClock.elapsedRealtime() + 7000;
            boolean pressed = false;
            while (SystemClock.elapsedRealtime() < end) { // the player starts: when its session shows up, press play on it
                List<MediaController> l = sessions(c);
                if (l != null) for (MediaController m : l) if (pkg.equals(m.getPackageName())) {
                    if (isPlaying(m)) { restorePos(c, pkg, target); return; }
                    if (!pressed) { m.getTransportControls().play(); pressed = true; end = Math.max(end, SystemClock.elapsedRealtime() + 2500); }
                }
                Thread.sleep(250);
            }
        }
        dispatchKey(c, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); // last try
    }

    /** Connects to the player's MediaBrowserService (it re-creates its session) and presses play on the session it hands back. */
    private static boolean viaBrowser(final Context c, String pkg) {
        try {
            Intent q = new Intent("android.media.browse.MediaBrowserService").setPackage(pkg);
            List<ResolveInfo> rs = c.getPackageManager().queryIntentServices(q, 0);
            if (rs == null || rs.isEmpty() || rs.get(0).serviceInfo == null) return false;
            final ComponentName cn = new ComponentName(rs.get(0).serviceInfo.packageName, rs.get(0).serviceInfo.name);
            final Handler h = new Handler(Looper.getMainLooper());
            h.post(() -> {
                try {
                    final MediaBrowser[] br = new MediaBrowser[1];
                    br[0] = new MediaBrowser(c, cn, new MediaBrowser.ConnectionCallback() {
                        @Override public void onConnected() {
                            try { new MediaController(c, br[0].getSessionToken()).getTransportControls().play(); } catch (Throwable ignored) { }
                            h.postDelayed(() -> { try { br[0].disconnect(); } catch (Throwable ignored) { } }, 7000);
                        }
                        @Override public void onConnectionFailed() { try { br[0].disconnect(); } catch (Throwable ignored) { } }
                    }, null);
                    br[0].connect();
                } catch (Throwable t) { Diag.log(c, "MEDIA_BROWSER", String.valueOf(t)); }
            });
            return true;
        } catch (Throwable t) { return false; }
    }

    /** Sends the media key straight to the player's own media-button receiver. */
    private static boolean viaButton(Context c, String pkg, int code) {
        try {
            List<ResolveInfo> rs = c.getPackageManager().queryBroadcastReceivers(new Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(pkg), 0);
            if (rs == null || rs.isEmpty() || rs.get(0).activityInfo == null) return false;
            ComponentName cn = new ComponentName(rs.get(0).activityInfo.packageName, rs.get(0).activityInfo.name);
            for (int act : new int[]{KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP})
                c.sendBroadcast(new Intent(Intent.ACTION_MEDIA_BUTTON).setComponent(cn).putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(act, code)));
            return true;
        } catch (Throwable t) { return false; }
    }

    /** Opens the player: with the same file / link when it is known, else its own screen, else its launcher activity. */
    private static boolean launch(Context c, String pkg, Snap t) {
        try {
            if (t != null && !t.uri.isEmpty()) {
                Uri u = uriOf(t.uri);
                Intent v = new Intent(Intent.ACTION_VIEW).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                String mt = null;
                try { mt = isLocal(t.uri) ? c.getContentResolver().getType(u) : null; } catch (Throwable ignored) { }
                if (mt != null) v.setDataAndType(u, mt); else v.setData(u);
                if (v.resolveActivity(c.getPackageManager()) != null) { c.startActivity(v); return true; }
            }
            PendingIntent pi = pkg.equals(sessionPkg) ? sessionPi : null;
            if (pi != null) { pi.send(); return true; }
            Intent li = c.getPackageManager().getLaunchIntentForPackage(pkg);
            if (li != null) { c.startActivity(li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; }
        } catch (Throwable t2) { Diag.log(c, "MEDIA_LAUNCH", String.valueOf(t2)); }
        return false;
    }

    /** After a closed player was brought back it usually starts from zero: go back to where the track was (only when it is the same track and the player can seek). */
    private static void restorePos(Context c, String pkg, Snap t) {
        try {
            if (t == null || t.pos < 3000) return;
            long end = SystemClock.elapsedRealtime() + 3500;
            while (SystemClock.elapsedRealtime() < end) {
                List<MediaController> l = sessions(c);
                if (l != null) for (MediaController m : l) {
                    if (!pkg.isEmpty() && !pkg.equals(m.getPackageName())) continue;
                    PlaybackState ps = m.getPlaybackState();
                    MediaMetadata md = m.getMetadata();
                    String ti = md == null ? "" : text(md, MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
                    if (ps == null || !isPlaying(m) || (!ti.isEmpty() && !t.title.isEmpty() && !ti.equals(t.title))) continue;
                    if ((ps.getActions() & PlaybackState.ACTION_SEEK_TO) != 0 && position(ps) < 3000) m.getTransportControls().seekTo(t.pos);
                    return;
                }
                Thread.sleep(250);
            }
        } catch (Throwable ignored) { }
    }

    /** Live position of the player (the state stores the position at its last update). */
    static long position(PlaybackState ps) {
        long p = ps.getPosition();
        if (ps.getState() == PlaybackState.STATE_PLAYING && ps.getLastPositionUpdateTime() > 0) p += (long) ((SystemClock.elapsedRealtime() - ps.getLastPositionUpdateTime()) * ps.getPlaybackSpeed());
        return Math.max(0, p);
    }

    /** Next / previous for every kind of player: a song or playlist skips; a video (or anything that cannot skip) jumps 10 seconds. */
    static void step(MediaController mc, MediaController.TransportControls t, boolean fwd) {
        PlaybackState ps = mc.getPlaybackState();
        long a = ps == null ? 0 : ps.getActions();
        long skip = fwd ? PlaybackState.ACTION_SKIP_TO_NEXT : PlaybackState.ACTION_SKIP_TO_PREVIOUS;
        if ((a & skip) != 0) { if (fwd) t.skipToNext(); else t.skipToPrevious(); return; }
        if (ps != null && (a & PlaybackState.ACTION_SEEK_TO) != 0) {
            long to = position(ps) + (fwd ? 10_000L : -10_000L);
            MediaMetadata m = mc.getMetadata();
            long dur = m == null ? 0 : m.getLong(MediaMetadata.METADATA_KEY_DURATION);
            if (dur > 0) to = Math.min(to, dur - 500);
            t.seekTo(Math.max(0, to));
            return;
        }
        long jump = fwd ? PlaybackState.ACTION_FAST_FORWARD : PlaybackState.ACTION_REWIND;
        if ((a & jump) != 0) { if (fwd) t.fastForward(); else t.rewind(); return; }
        if (fwd) t.skipToNext(); else t.skipToPrevious(); // the player may still accept it
    }

    /** Opens the player that owns the current track (its own screen when it offers one, else its launcher activity). */
    static boolean openPlayer(Context c) {
        try {
            MediaController mc = pick(sessions(c));
            String pkg = mc != null ? mc.getPackageName() : (last != null ? last.pkg : "");
            if (mc != null && mc.getSessionActivity() != null) { mc.getSessionActivity().send(); return true; }
            if (pkg != null && !pkg.isEmpty()) {
                Intent li = c.getPackageManager().getLaunchIntentForPackage(pkg);
                if (li != null) { c.startActivity(li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; }
            }
        } catch (Throwable t) { Diag.log(c, "MEDIA_OPEN", String.valueOf(t)); }
        return false;
    }

    static JSONObject status(Context c) {
        JSONObject o = new JSONObject();
        try {
            o.put("mAccess", listenerOn(c)).put("mFiles", filesOn(c));
            Snap s = snap(c, false);
            o.put("mTitle", s == null ? "" : s.title).put("mPlaying", s != null && s.playing);
        } catch (Throwable ignored) { }
        return o;
    }
}
