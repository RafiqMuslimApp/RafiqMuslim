package app.rafiq.muslim;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.concurrent.TimeUnit;

/** Keeps the real-time offset (see {@link TrueTime}) fresh in the background: every 6 hours, and right after boot / a clock change. */
public class TimeSyncWorker extends Worker {
    private static final String PERIODIC = "rafiq_time_sync", ONCE = "rafiq_time_sync_now";

    public TimeSyncWorker(@NonNull Context c, @NonNull WorkerParameters p) { super(c, p); }

    private static Constraints net() { return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(); }

    /** Registers the 6-hourly sync (idempotent). */
    static void ensurePeriodic(Context c) {
        try {
            WorkManager.getInstance(c).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP,
                new PeriodicWorkRequest.Builder(TimeSyncWorker.class, 6, TimeUnit.HOURS).setConstraints(net()).build());
        } catch (Exception e) { Diag.log(c, "TIMESYNC_WORK_ERR", e.toString()); }
    }

    /** One sync as soon as the phone is online (boot, clock change, app start). */
    static void syncSoon(Context c) {
        try {
            WorkManager.getInstance(c).enqueueUniqueWork(ONCE, ExistingWorkPolicy.REPLACE,
                new OneTimeWorkRequest.Builder(TimeSyncWorker.class).setConstraints(net()).build());
        } catch (Exception e) { Diag.log(c, "TIMESYNC_WORK_ERR", e.toString()); }
    }

    @NonNull @Override public Result doWork() {
        try { return TrueTime.sync(getApplicationContext()) ? Result.success() : Result.retry(); }
        catch (Exception e) { Diag.log(getApplicationContext(), "TIMESYNC_ERR", e.toString()); return Result.retry(); }
    }
}
