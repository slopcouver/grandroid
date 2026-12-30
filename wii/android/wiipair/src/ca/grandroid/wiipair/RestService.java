package ca.grandroid.wiipair;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;
import android.os.SystemClock;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructPollfd;
import android.util.Log;
import ca.grandroid.wii.Idle;
import ca.grandroid.wii.Nodes;
import ca.grandroid.wii.Rest;
import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Outside our games nothing switched a Wii controller off, so one left on ran its batteries flat. This runs while one is on, and
 * switches each off after ten minutes without a button pressed on it. It stays paired: a press brings it back.
 * It reads buttons only. A Balance Board has no use outside a game, so there it is only given its ten minutes.
 */
public class RestService extends Service implements Runnable {
    private static final String TAG = "WiiRest";
    private static final int HID_HOST = 4;
    private static final long FIRST = 60000;               // a controller that has just connected takes a moment to show up
    private static final class Open { String event, address; FileDescriptor fd; }

    private final BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
    private volatile BluetoothProfile hid;
    private volatile boolean running;
    private volatile long until;
    private volatile String notes = "";
    private volatile Rest rest;
    private Thread thread;

    static void start(Context c) { c.startForegroundService(new Intent(c, RestService.class)); }

    @Override public void onCreate() {
        super.onCreate();
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("rest", "Wii controllers", NotificationManager.IMPORTANCE_MIN));
        rest = new Rest(Idle.LIMIT);
        if (bt != null) bt.getProfileProxy(this, new BluetoothProfile.ServiceListener() {
            @Override public void onServiceConnected(int p, BluetoothProfile x) { hid = x; }
            @Override public void onServiceDisconnected(int p) { hid = null; }
        }, HID_HOST);
    }
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int flags, int id) {
        startForeground(1, new Notification.Builder(this, "rest").setSmallIcon(android.R.drawable.stat_sys_data_bluetooth).setContentTitle("A Wii controller is on").build());
        // To try it without the wait: adb shell am start-foreground-service -n ca.grandroid.wiipair/.RestService --ei seconds 30
        int s = i == null ? 0 : i.getIntExtra("seconds", 0);
        if (s > 0) rest = new Rest(s * 1000L);
        until = SystemClock.elapsedRealtime() + FIRST;
        if (thread == null) { running = true; thread = new Thread(this, "wii-rest"); thread.start(); }
        return START_STICKY;
    }
    @Override public void onDestroy() {
        running = false;
        if (hid != null) bt.closeProfileProxy(HID_HOST, hid);
        super.onDestroy();
    }
    @Override protected void dump(FileDescriptor fd, PrintWriter w, String[] a) { w.println(notes); }

    @Override public void run() {
        int size = android.os.Process.is64Bit() ? 24 : 16;
        byte[] b = new byte[size * 64];
        List<Open> open = new ArrayList<>();
        while (running) {
            Map<String, String> here = look(open);
            long now = SystemClock.elapsedRealtime();
            if (!here.isEmpty()) until = Math.max(until, now + 5000);
            else if (now > until) break;
            for (String a : rest.due(here.keySet(), PairService.playing, now)) off(a);
            StringBuilder n = new StringBuilder(PairService.playing ? "A game is open." : "No game is open.");
            for (String a : here.keySet()) n.append(" ..").append(a.substring(12)).append(" goes off in ").append(rest.left(a, now)).append(" s.");
            notes = n.toString();
            StructPollfd[] p = new StructPollfd[open.size()];
            for (int i = 0; i < p.length; i++) { p[i] = new StructPollfd(); p[i].fd = open.get(i).fd; p[i].events = (short) OsConstants.POLLIN; }
            try { if (p.length == 0) Thread.sleep(2000); else Os.poll(p, 2000); } catch (InterruptedException | ErrnoException e) { continue; }
            for (int i = p.length - 1; i >= 0; i--) {
                if (p[i].revents == 0) continue;
                int got = -1;
                if ((p[i].revents & OsConstants.POLLIN) != 0) try { got = Os.read(open.get(i).fd, b, 0, b.length); }
                    catch (ErrnoException e) { if (e.errno == OsConstants.EAGAIN || e.errno == OsConstants.EINTR) got = 0; } catch (java.io.IOException e) { got = -1; }
                if (got < 0) { close(open.remove(i)); continue; }
                for (int k = 0; k + size <= got; k += size) if (Nodes.decode(b, k, size)[0] == 1) rest.touch(open.get(i).address, SystemClock.elapsedRealtime());
            }
        }
        for (Open o : open) close(o);
        new android.os.Handler(getMainLooper()).post(() -> {
            thread = null;
            // One may have come on just now
            if (running && SystemClock.elapsedRealtime() < until) { thread = new Thread(this, "wii-rest"); thread.start(); } else stopSelf();
        });
    }

    /** Every controller that is on, by address. Opens the buttons of new ones and closes those that went. */
    private Map<String, String> look(List<Open> open) {
        Map<String, String> here = new TreeMap<>();
        List<Nodes.Node> now;
        try { now = Nodes.find(text("/proc/bus/input/devices")); } catch (Exception e) { Log.w(TAG, "Cannot list the controllers: " + e); return here; }
        List<Open> gone = new ArrayList<>(open);
        for (Nodes.Node n : now) {
            String a = null;
            try { a = Nodes.address(text("/sys" + n.parent + "/uevent")); } catch (Exception e) { /* it has just gone */ }
            if (a == null) continue;
            here.put(a, n.parent);
            if (n.tilt || n.board) continue;
            boolean have = false;
            for (Open o : open) if (o.event.equals(n.event) && o.address.equals(a)) { have = true; gone.remove(o); }
            if (have) continue;
            Open o = new Open();
            o.event = n.event; o.address = a;
            try { o.fd = Os.open("/dev/input/" + n.event, OsConstants.O_RDONLY | OsConstants.O_NONBLOCK | OsConstants.O_CLOEXEC, 0); open.add(o); }
            catch (ErrnoException e) { Log.w(TAG, "Cannot read its buttons: " + e.getMessage()); }
        }
        for (Open o : gone) { open.remove(o); close(o); }
        return here;
    }

    private void off(String address) {
        BluetoothProfile h = hid;
        BluetoothDevice d = bt.getRemoteDevice(address);
        if (h == null || d.getName() == null || !d.getName().startsWith("Nintendo")) { Log.w(TAG, "Cannot switch .." + address.substring(12) + " off yet"); return; }
        try { Log.i(TAG, "Switching .." + address.substring(12) + " off: " + h.getClass().getMethod("disconnect", BluetoothDevice.class).invoke(h, d)); }
        catch (Exception e) { Log.w(TAG, "Could not switch it off: " + (e.getCause() != null ? e.getCause() : e)); }
    }
    private static void close(Open o) { try { Os.close(o.fd); } catch (ErrnoException e) { /* already gone */ } }
    private static String text(String f) throws java.io.IOException { return new String(Files.readAllBytes(Paths.get(f)), StandardCharsets.UTF_8); }
}
