package app.rafiq.muslim;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

/** صندوق الإشعارات (جرس الشريط العلوي): آخر 60 إشعارًا من التطبيق، محفوظة على الجهاز حتى والتطبيق مغلق. */
final class Inbox {
    private static final String PREFS = "rafiq_inbox", K = "items";
    private static final int MAX = 60;

    private Inbox() { }

    private static SharedPreferences p(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static synchronized JSONArray list(Context c) {
        try { return new JSONArray(p(c).getString(K, "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    static synchronized void add(Context c, String title, String body, String kind) {
        try {
            String t = title == null ? "" : title.trim(), b = body == null ? "" : body.trim(), k = kind == null || kind.isEmpty() ? "info" : kind;
            if (t.isEmpty() && b.isEmpty()) return;
            JSONArray old = list(c);
            long now = System.currentTimeMillis();
            for (int i = 0; i < old.length(); i++) {
                JSONObject o = old.optJSONObject(i);
                if (o == null) continue;
                if (t.equals(o.optString("t")) && b.equals(o.optString("b")) && ("update".equals(k) || now - o.optLong("ts") < 60000L)) return; // no duplicates
            }
            JSONArray out = new JSONArray();
            out.put(new JSONObject().put("id", now + "-" + (int) (Math.random() * 1000)).put("t", t).put("b", b).put("k", k).put("ts", now).put("r", 0));
            for (int i = 0; i < old.length() && out.length() < MAX; i++) out.put(old.get(i));
            p(c).edit().putString(K, out.toString()).apply();
        } catch (Exception ignored) { }
    }

    static synchronized int unread(Context c) {
        JSONArray a = list(c);
        int n = 0;
        for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null && o.optInt("r", 0) == 0) n++; }
        return n;
    }

    static synchronized void markAllRead(Context c) {
        try {
            JSONArray a = list(c);
            for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null) o.put("r", 1); }
            p(c).edit().putString(K, a.toString()).apply();
        } catch (Exception ignored) { }
    }

    static synchronized void clear(Context c) { p(c).edit().remove(K).apply(); }

    static JSONObject json(Context c) {
        JSONObject o = new JSONObject();
        try { o.put("inbox", list(c)); o.put("inboxUnread", unread(c)); } catch (Exception ignored) { }
        return o;
    }
}
