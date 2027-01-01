package app.rafiq.muslim;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.*;
import android.content.pm.PackageManager;

/** أيقونة التطبيق: 0 = الأصلية، 1..8 = البديلة. كل بديلة لها وقت انتهاء ثم ترجع الأصلية. */
final class AppIcon {
    private static SharedPreferences p(Context c) { return c.getSharedPreferences("app_icon", Context.MODE_PRIVATE); }

    /** يحفظ الاختيار فقط؛ التطبيق الفعلي عند خروج المستخدم حتى لا يُغلق التطبيق أمامه. */
    static void choose(Context c, int id, long until) {
        if (id < 0 || id > 8) return;
        p(c).edit().putInt("id", id).putLong("until", until).apply();
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(c, 7710, new Intent(c, Receiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        if (id > 0) am.set(AlarmManager.RTC, until, pi);
    }

    static void apply(Context c) {
        int id = p(c).getInt("id", 0);
        if (id > 0 && System.currentTimeMillis() >= p(c).getLong("until", 0)) { id = 0; p(c).edit().putInt("id", 0).apply(); }
        PackageManager pm = c.getPackageManager();
        set(c, pm, id, true); // فعّل الجديدة أولًا حتى لا يبقى التطبيق بلا أيقونة
        for (int i = 0; i <= 8; i++) if (i != id) set(c, pm, i, false);
    }

    private static void set(Context c, PackageManager pm, int i, boolean on) {
        ComponentName n = new ComponentName(c.getPackageName(), "app.rafiq.muslim.Icon" + i);
        int want = on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
        int now = pm.getComponentEnabledSetting(n);
        if (now == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            now = i == 0 ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
        if (now != want) pm.setComponentEnabledSetting(n, want, PackageManager.DONT_KILL_APP);
    }

    public static class Receiver extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent in) { apply(c); }
    }
}
