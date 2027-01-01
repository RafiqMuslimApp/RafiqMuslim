package app.rafiq.muslim;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Re-arms the next alarm after reboot / app update / time, timezone or exact-alarm-permission change. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context ctx, Intent in) {
        Diag.log(ctx, "REARM", String.valueOf(in == null ? null : in.getAction()));
        AdhanScheduler.scheduleNext(ctx);
        { android.content.SharedPreferences ip = ctx.getSharedPreferences("app_icon", 0); AppIcon.choose(ctx, ip.getInt("id", 0), ip.getLong("until", 0)); }
        WxNotify.arm(ctx);
        if (WxNotify.hasPending(ctx)) WxNotify.schedulePendingWork(ctx); // a weather notification that was waiting for the internet survives the reboot
        NetBlock.restoreSoon(ctx); // «حارس النت»: the blocked apps stay blocked after a reboot / update
        TimeSyncWorker.ensurePeriodic(ctx);
        AlarmGuardWorker.ensure(ctx);
        PrayerSilence.tick(ctx); // silence-while-praying: re-check the window after a reboot / clock change
        TimeSyncWorker.syncSoon(ctx); // reboot / clock change: ask the time servers again as soon as the phone is online
    }
}
