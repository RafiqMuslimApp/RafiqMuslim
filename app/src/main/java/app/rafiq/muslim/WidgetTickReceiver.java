package app.rafiq.muslim;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Refreshes every widget on the hourly/prayer tick, boot, app update, and time / timezone / date / locale changes. */
public class WidgetTickReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context ctx, Intent in) {
        try {
            WidgetUpdater.updateAll(ctx);
            WidgetUpdater.scheduleTick(ctx);
            WeatherWorker.refreshIfStale(ctx);
        } catch (Exception e) { Diag.log(ctx, "WIDGET_TICK_RX", String.valueOf(e)); }
    }
}
