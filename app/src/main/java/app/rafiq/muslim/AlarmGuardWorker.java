package app.rafiq.muslim;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.concurrent.TimeUnit;

/**
 * Safety net for the prayer alarm: every ~15 minutes (the minimum WorkManager allows) it checks that the next adhan / iqama alarm is
 * really armed and arms it again if the system or a battery "cleaner" dropped it while the app was closed. It needs no network.
 */
public class AlarmGuardWorker extends Worker {
    private static final String PERIODIC = "rafiq_alarm_guard";

    public AlarmGuardWorker(@NonNull Context c, @NonNull WorkerParameters p) { super(c, p); }

    /** Registers the periodic check (idempotent). */
    static void ensure(Context c) {
        try {
            WorkManager.getInstance(c).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP,
                new PeriodicWorkRequest.Builder(AlarmGuardWorker.class, 15, TimeUnit.MINUTES).build());
        } catch (Exception e) { Diag.log(c, "GUARD_WORK_ERR", e.toString()); }
    }

    @NonNull @Override public Result doWork() {
        try { if (TrueTime.onlineChanged(getApplicationContext())) AdhanScheduler.scheduleNext(getApplicationContext()); AdhanScheduler.ensureArmed(getApplicationContext()); WxNotify.ensureArmed(getApplicationContext()); WxNotify.flushIfPending(getApplicationContext()); if (SpeakService.enabled(getApplicationContext())) AdhkarAudio.prefetchIfDue(getApplicationContext()); return Result.success(); }
        catch (Exception e) { Diag.log(getApplicationContext(), "GUARD_ERR", e.toString()); return Result.success(); }
    }
}
