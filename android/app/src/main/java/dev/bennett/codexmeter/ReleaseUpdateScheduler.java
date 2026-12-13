package dev.bennett.codexmeter;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import java.util.concurrent.TimeUnit;

/** Schedules low-frequency GitHub checks under Android's battery and network policy. */
public final class ReleaseUpdateScheduler {
    private static final int PERIODIC_JOB_ID = 73400;
    private static final int INITIAL_JOB_ID = 73401;

    private ReleaseUpdateScheduler() {
    }

    public static boolean ensureScheduled(Context context) {
        // Cancel jobs left by prior versions as well as preventing new checks.
        cancel(context);
        return true;
    }

    public static void cancel(Context context) {
        Context app = application(context);
        try {
            JobScheduler scheduler = (JobScheduler) app.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (scheduler != null) {
                scheduler.cancel(PERIODIC_JOB_ID);
                scheduler.cancel(INITIAL_JOB_ID);
            }
        } catch (RuntimeException ignored) {
        }
    }

    private static JobInfo.Builder base(Context context, int jobId) {
        return new JobInfo.Builder(jobId,
                new ComponentName(context, ReleaseUpdateJobService.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY);
    }

    private static Context application(Context context) {
        Context app = context.getApplicationContext();
        return app == null ? context : app;
    }
}
