package app.rafiq.muslim;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.os.Bundle;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Firebase Cloud Messaging glue: the "rafiq_news_v1" channel, the "all" topic subscription (with retry), and showing a
 * received message (Notification payload or Data payload) exactly once. It does not touch the adhan / widgets / weather
 * notification channels. Every entry point is a safe no-op when Firebase is not configured (no google-services.json).
 */
final class RafiqFcm {
    static final String CHANNEL_ID = "rafiq_news_v2"; // v2 carries the app's own chime
    static final String TOPIC = "all";
    static final String WORK_RETRY = "rafiq_fcm_topic_all_retry", WORK_DAILY = "rafiq_fcm_topic_all_daily";
    static final String PREFS = "rafiq_fcm";
    private static final String K_SEEN = "seen", K_ASKED = "asked_notif_perm";
    private static final int SEEN_MAX = 40;
    private static final long HASH_WINDOW_MS = 2L * 60 * 1000; // same title+body without a message id: shown once per 2 minutes
    private static final String NOTIF_TAG = "rafiq_fcm";
    private static final Pattern ROUTE_OK = Pattern.compile("^[A-Za-z0-9_:\\-]{1,40}$");

    private RafiqFcm() { }

    static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    /** True when google-services.json was present at build time and Firebase initialised. */
    static boolean firebaseReady(Context c) {
        try { return !FirebaseApp.getApps(c.getApplicationContext()).isEmpty(); } catch (Throwable t) { return false; }
    }

    /** Called from MainActivity.onCreate: channel + subscription. Never throws. */
    static void init(Context c) {
        try {
            ensureChannel(c);
            subscribe(c);
            scheduleDaily(c);
        } catch (Throwable t) { Diag.log(c, "FCM_ERR", "init " + t); }
    }

    // ---------- channel ----------

    private static void putSafe(Intent i, String k, String v) {
        if (v != null && !v.isEmpty() && v.length() <= 200) i.putExtra(k, v);
    }

    /** Small bitmap download for the notification (group photo / message photo). Never throws, never blocks long. */
    private static android.graphics.Bitmap fetch(String url, int timeoutMs) {
        if (url == null || url.length() < 12 || !url.startsWith("https://")) return null;
        try {
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            c.setConnectTimeout(timeoutMs);
            c.setReadTimeout(timeoutMs);
            c.setInstanceFollowRedirects(false);
            try (java.io.InputStream in = c.getInputStream()) {
                android.graphics.Bitmap b = BitmapFactory.decodeStream(in);
                return b != null && b.getWidth() > 0 ? b : null;
            }
        } catch (Throwable t) { return null; }
    }

    static void ensureChannel(Context c) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null || nm.getNotificationChannel(CHANNEL_ID) != null) return;
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, c.getString(R.string.rafiq_fcm_channel_name), NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription(c.getString(R.string.rafiq_fcm_channel_desc));
            ch.enableLights(true);
            ch.setLightColor(ContextCompat.getColor(c, R.color.rafiq_fcm_green));
            ch.setSound(android.net.Uri.parse("android.resource://" + c.getPackageName() + "/" + R.raw.rafiq_chime),
                    new android.media.AudioAttributes.Builder()
                            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build());
            nm.createNotificationChannel(ch);
            try { nm.deleteNotificationChannel("rafiq_news_v1"); } catch (Throwable ignored) { }
        } catch (Throwable t) { Diag.log(c, "FCM_ERR", "channel " + t); }
    }

    // ---------- topic "all" ----------

    /** Subscribes to the "all" topic; on failure a WorkManager job retries (network required, exponential back-off). */
    static void subscribe(Context c) {
        final Context app = c.getApplicationContext();
        if (!firebaseReady(app)) { Diag.log(app, "FCM", "Firebase not configured (google-services.json missing): subscription skipped"); return; }
        try {
            if (prefs(app).getBoolean("ch_notify", true)) FirebaseMessaging.getInstance().subscribeToTopic("channel");
            FirebaseMessaging.getInstance().subscribeToTopic(TOPIC).addOnCompleteListener(t -> {
                if (t.isSuccessful()) {
                    prefs(app).edit().putBoolean("subscribed", true).apply();
                    try { WorkManager.getInstance(app).cancelUniqueWork(WORK_RETRY); } catch (Throwable ignored) { }
                } else {
                    Diag.log(app, "FCM", "subscribe failed, retry scheduled: " + t.getException());
                    scheduleRetry(app);
                }
            });
        } catch (Throwable e) {
            Diag.log(app, "FCM_ERR", "subscribe " + e);
            scheduleRetry(app);
        }
    }

    private static Constraints online() { return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(); }

    static void scheduleRetry(Context c) {
        try {
            OneTimeWorkRequest w = new OneTimeWorkRequest.Builder(FcmSubscribeWorker.class)
                    .setConstraints(online()).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build();
            WorkManager.getInstance(c.getApplicationContext()).enqueueUniqueWork(WORK_RETRY, ExistingWorkPolicy.KEEP, w);
        } catch (Throwable t) { Diag.log(c, "FCM_ERR", "retry " + t); }
    }

    /** Safety net: re-asserts the subscription once a day even if the app is never opened (e.g. after a token change). */
    private static void scheduleDaily(Context c) {
        if (!firebaseReady(c)) return;
        try {
            PeriodicWorkRequest w = new PeriodicWorkRequest.Builder(FcmSubscribeWorker.class, 24, TimeUnit.HOURS)
                    .setConstraints(online()).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES).build();
            WorkManager.getInstance(c.getApplicationContext()).enqueueUniquePeriodicWork(WORK_DAILY, ExistingPeriodicWorkPolicy.KEEP, w);
        } catch (Throwable t) { Diag.log(c, "FCM_ERR", "daily " + t); }
    }

    // ---------- de-duplication ----------

    /** Returns true if this key was already handled (and records it otherwise). Message ids are remembered for the last 40 messages. */
    private static synchronized boolean seen(Context c, String key, boolean expires) {
        try {
            SharedPreferences p = prefs(c);
            long now = System.currentTimeMillis();
            String[] old = p.getString(K_SEEN, "").isEmpty() ? new String[0] : p.getString(K_SEEN, "").split("\n");
            StringBuilder sb = new StringBuilder(key + "\t" + now);
            int kept = 1;
            boolean dup = false;
            for (String line : old) {
                int tab = line.lastIndexOf('\t');
                if (tab <= 0) continue;
                String k = line.substring(0, tab);
                long ts; try { ts = Long.parseLong(line.substring(tab + 1)); } catch (NumberFormatException e) { continue; }
                if (k.equals(key)) { if (!expires || now - ts < HASH_WINDOW_MS) dup = true; continue; }
                if (kept < SEEN_MAX) { sb.append('\n').append(line); kept++; }
            }
            if (dup) return true;
            p.edit().putString(K_SEEN, sb.toString()).apply();
            return false;
        } catch (Throwable t) { return false; }
    }

    // ---------- showing a message ----------

    private static String first(String... v) {
        for (String s : v) if (s != null && !s.trim().isEmpty()) return s.trim();
        return "";
    }

    /** Foreground, or a Data-only message while backgrounded/closed. (A Notification payload while backgrounded is drawn by the system with the manifest defaults.) */
    static void handle(Context c, RemoteMessage m) {
        try {
            Map<String, String> d = m.getData();
            RemoteMessage.Notification n = m.getNotification();
            String title = first(n != null ? n.getTitle() : null, d.get("title"));
            String body = first(n != null ? n.getBody() : null, d.get("body"), d.get("message"), d.get("text"));
            if (title.isEmpty() && body.isEmpty()) return; // silent data message: nothing to show
            if (title.isEmpty()) title = c.getString(R.string.rafiq_fcm_default_title);

            String id = m.getMessageId();
            boolean hasId = id != null && !id.isEmpty();
            String key = hasId ? "m:" + id : "h:" + (title + "|" + body).hashCode();
            if (seen(c, key, !hasId)) { Diag.log(c, "FCM", "duplicate ignored " + key); return; }

            ensureChannel(c);
            Inbox.add(c, title, body, "info"); // the bell inbox keeps it even if notifications are switched off

            String route = d.get("route");
            Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            if (route != null && ROUTE_OK.matcher(route).matches()) open.putExtra("route", route);
            putSafe(open, "group", d.get("group"));
            putSafe(open, "mid", d.get("mid"));
            putSafe(open, "kind", d.get("kind"));
            putSafe(open, "post", d.get("post"));
            android.graphics.Bitmap gIcon = fetch(d.get("icon"), 2500);
            android.graphics.Bitmap pic = fetch(d.get("image"), 4000);
            int nid = key.hashCode();
            if ("channel".equals(d.get("kind"))) {
                if (!prefs(c).getBoolean("ch_notify", true)) return;
                ChannelBubble.show(c, title, body, new Intent(open));
            }
            PendingIntent pi = PendingIntent.getActivity(c, nid, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            NotificationCompat.Builder b = new NotificationCompat.Builder(c, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_channel_small)
                    .setLargeIcon(gIcon != null ? gIcon : BitmapFactory.decodeResource(c.getResources(), R.drawable.ic_channel_large))
                    .setColor(ContextCompat.getColor(c, R.color.rafiq_fcm_green))
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(pic != null ? new NotificationCompat.BigPictureStyle().bigPicture(pic).bigLargeIcon(gIcon).setSummaryText(body) : new NotificationCompat.BigTextStyle().bigText(body))
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT);
            if (m.getSentTime() > 0) b.setWhen(m.getSentTime());

            NotificationManagerCompat nm = NotificationManagerCompat.from(c);
            if (!nm.areNotificationsEnabled()) { Diag.log(c, "FCM", "notifications disabled by the user: kept in the inbox only"); return; }
            try { nm.notify(NOTIF_TAG, nid, b.build()); } // same tag+id for the same message: a repeat replaces, never doubles
            catch (SecurityException se) { Diag.log(c, "FCM", "notify denied " + se); }
        } catch (Throwable t) { Diag.log(c, "FCM_ERR", "handle " + t); }
    }

    /**
     * App opened by tapping a notification the SYSTEM drew (Notification payload while backgrounded/closed): FCM puts the Data
     * payload into the launch intent, so a title/body sent in Data lands in the bell inbox too. Once per message id.
     */
    static void captureLaunch(Context c, Intent i) {
        try {
            Bundle x = i == null ? null : i.getExtras();
            if (x == null) return;
            String id = x.getString("google.message_id");
            if (id == null || id.isEmpty()) return;
            String title = first(x.getString("title")), body = first(x.getString("body"), x.getString("message"), x.getString("text"));
            if (title.isEmpty() && body.isEmpty()) return;
            if (seen(c, "m:" + id, false)) return;
            Inbox.add(c, title.isEmpty() ? c.getString(R.string.rafiq_fcm_default_title) : title, body, "info");
        } catch (Throwable t) { Diag.log(c, "FCM_ERR", "launch " + t); }
    }

    // ---------- Android 13+ permission bookkeeping (the request itself is made by MainActivity) ----------

    static boolean shouldAskNotifPermission(Context c) { return !prefs(c).getBoolean(K_ASKED, false); }

    static void markAskedNotifPermission(Context c) { prefs(c).edit().putBoolean(K_ASKED, true).apply(); }
}
