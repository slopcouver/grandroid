package android.app.job;

/** Only for the checks: layoutlib leaves this class of Android's out. The app itself uses the real one. */
public abstract class JobService extends android.app.Service {
    public abstract boolean onStartJob(JobParameters p);
    public abstract boolean onStopJob(JobParameters p);
    @Override public android.os.IBinder onBind(android.content.Intent i) { return null; }
}
