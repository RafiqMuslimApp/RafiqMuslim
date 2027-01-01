package app.rafiq.muslim;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.concurrent.TimeUnit;

/** Retries / re-asserts the "all" topic subscription in the background (only runs with a network connection). */
public class FcmSubscribeWorker extends Worker {
    public FcmSubscribeWorker(@NonNull Context c, @NonNull WorkerParameters p) { super(c, p); }

    @NonNull
    @Override
    public Result doWork() {
        Context c = getApplicationContext();
        if (!RafiqFcm.firebaseReady(c)) return Result.success(); // not configured: nothing to retry
        try {
            Tasks.await(FirebaseMessaging.getInstance().subscribeToTopic(RafiqFcm.TOPIC), 45, TimeUnit.SECONDS);
            RafiqFcm.prefs(c).edit().putBoolean("subscribed", true).apply();
            return Result.success();
        } catch (Exception e) {
            Diag.log(c, "FCM", "worker subscribe failed (attempt " + getRunAttemptCount() + "): " + e);
            return Result.retry(); // WorkManager back-off: 30s, 1m, 2m ... up to 5h
        }
    }
}
