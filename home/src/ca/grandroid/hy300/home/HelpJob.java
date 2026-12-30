package ca.grandroid.hy300.home;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;

import java.util.function.LongSupplier;

/**
 * Looks if Tailscale is still connected and if not asks it to connect, and asks our AirPlay app to
 * keep running, see Help. The home screen does this when it comes to the front, and for Tailscale
 * as long as it is open; this job does it every 15 minutes while another app is there. Each look takes a moment and shows nothing. An app
 * that is not there is not asked.
 */
public class HelpJob extends JobService {
    static final String TAILSCALE = "com.tailscale.ipn", TAG = "hy300-help";
    static final String AIRPLAY = "ca.grandroid.hy300.airplay", KEEP = AIRPLAY + ".KEEP",
            MAY_KEEP = "ca.grandroid.hy300.permission.KEEP";
    static final int ID = 1;
    /** Milliseconds since the projector was started. The checks on the Mac use their own. */
    static LongSupplier clock = SystemClock::elapsedRealtime;

    @Override public boolean onStartJob(JobParameters p) {
        look(this);
        return false;   // done: the projector may sleep again
    }

    @Override public boolean onStopJob(JobParameters p) { return false; }

    /** From the home screen, which Android opens at every start, so the job need not outlast a restart. */
    static void start(Context c) {
        try {
            JobScheduler jobs = c.getSystemService(JobScheduler.class);
            // Any network, a VPN too. Android's own "any" means one that reaches the internet; AirPlay needs none.
            JobInfo job = new JobInfo.Builder(ID, new ComponentName(c.getPackageName(), HelpJob.class.getName()))
                    .setPeriodic(Help.LONG_WAIT)
                    .setRequiredNetwork(new NetworkRequest.Builder()
                            .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build()).build();
            // Setting it again would start its 15 minutes again. One from an older version is replaced.
            JobInfo is = jobs.getPendingJob(ID);
            if (is == null || !job.getRequiredNetwork().equals(is.getRequiredNetwork())) jobs.schedule(job);
        } catch (RuntimeException e) {
            Log.w(TAG, "No job: " + e.getClass().getSimpleName());   // the home screen must open whatever happens here
        }
        look(c);
    }

    static void look(Context c) {
        tailscale(c, false);
        airplay(c);
    }

    /** down: Android has just said that the VPN is gone; its list of networks may still have it for a moment. */
    static void tailscale(Context c, boolean down) {
        try {
            ComponentName to = receiver();
            boolean installed = installed(c, to), network = false, vpn = false;
            if (!installed) return;
            ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
            for (Network n : cm.getAllNetworks()) {
                NetworkCapabilities is = cm.getNetworkCapabilities(n);
                if (is == null) continue;
                if (isVpn(is)) vpn = !down;
                else network |= is.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
            }
            Tries was = new Tries(c);
            if (vpn && was.tries > 0) was.kept.edit().putInt("tries", 0).apply();
            if (!Help.ask(installed, network, vpn, was.last, was.tries, was.now)) return;
            int tries = Help.count(was.last, was.tries, was.now);
            was.kept.edit().putInt("start", was.start).putLong("last", was.now).putInt("tries", tries).apply();
            c.sendBroadcast(new Intent(TAILSCALE + ".CONNECT_VPN").setComponent(to)
                    .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES));
            Log.i(TAG, "Tailscale is not connected: asked it to connect, try " + tries);
        } catch (RuntimeException e) {
            Log.w(TAG, "Did not look: " + e.getClass().getSimpleName());
        }
    }

    /** How long until Tailscale may be asked again, 0 if it may be now, or -1 if it is not installed. */
    static long left(Context c) {
        try {
            if (!installed(c, receiver())) return -1;
            Tries was = new Tries(c);
            return Help.left(was.last, was.tries, was.now);
        } catch (RuntimeException e) {
            return Help.WAIT;
        }
    }

    /** It is connected: the next tries count from one again. */
    static void connected(Context c) {
        try {
            Tries was = new Tries(c);
            if (was.tries > 0) was.kept.edit().putInt("tries", 0).apply();
        } catch (RuntimeException e) {
            // Then the next look does it.
        }
    }

    /** When Tailscale was asked last, and how often in a row. In a file: Android may close this app while another one is in front. */
    private static final class Tries {
        final SharedPreferences kept;
        final int start, tries;
        final long last, now = clock.getAsLong();

        Tries(Context c) {
            kept = c.getSharedPreferences("help", Context.MODE_PRIVATE);
            start = Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
            boolean same = kept.getInt("start", -1) == start;
            last = same ? kept.getLong("last", Help.NEVER) : Help.NEVER;
            tries = same ? kept.getInt("tries", 0) : 0;
        }
    }

    private static ComponentName receiver() { return new ComponentName(TAILSCALE, TAILSCALE + ".IPNReceiver"); }

    /** Tailscale is connected when there is a VPN. The home screen's button says so by the same rule. */
    static boolean isVpn(NetworkCapabilities c) { return c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_VPN); }

    /** Asks our AirPlay app to start its receiver if it does not run. Shows nothing. */
    static void airplay(Context c) {
        try {
            // Found by what it answers to, so its class may have any name.
            ComponentName to = null;
            for (ResolveInfo r : c.getPackageManager().queryBroadcastReceivers(new Intent(KEEP).setPackage(AIRPLAY), 0)) {
                if (r.activityInfo != null) { to = new ComponentName(r.activityInfo.packageName, r.activityInfo.name); break; }
            }
            if (to == null || c.checkSelfPermission(MAY_KEEP) != PackageManager.PERMISSION_GRANTED) return;
            boolean wifi = false;
            ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
            for (Network n : cm.getAllNetworks()) {
                NetworkCapabilities is = cm.getNetworkCapabilities(n);
                wifi |= is != null && is.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                        && !is.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
            }
            SharedPreferences kept = c.getSharedPreferences("help", Context.MODE_PRIVATE);
            int start = Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
            long last = kept.getInt("airplayStart", -1) == start ? kept.getLong("airplayLast", Help.NEVER) : Help.NEVER;
            long now = clock.getAsLong();
            if (!Help.keepAirplay(true, wifi, last, now)) return;
            kept.edit().putInt("airplayStart", start).putLong("airplayLast", now).apply();
            c.sendBroadcast(new Intent(KEEP).setComponent(to).addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES));
            Log.i(TAG, "Asked AirPlay to keep running");
        } catch (RuntimeException e) {
            // Nothing: AirPlay is extra, and the next look comes.
        }
    }

    private static boolean installed(Context c, ComponentName receiver) {
        try {
            c.getPackageManager().getReceiverInfo(receiver, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }
}
