package ca.grandroid.wiipair;

import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;
import android.os.SystemClock;
import android.util.Log;
import ca.grandroid.wii.Link;
import java.util.ArrayList;
import java.util.List;

/**
 * The one step ordinary apps are not allowed: BluetoothHidHost.connect, once, right after a new pairing. After that it only
 * listens. It also reads tilt (see Inputs). It runs only while one of our apps is open.
 * It answers only our own two apps, hands them only Wii controllers, and connects only devices called Nintendo that are already paired.
 */
public class PairService extends Service {
    private static final String TAG = "WiiPair";
    private static final int HID_HOST = 4;
    private static final String[] OURS = {"ca.grandroid.lean", "ca.grandroid.wiitest"};
    /** The certificate our apps are signed with, so another app can't borrow their name. */
    private static final String OUR_KEY = "3785883be73d622e2cfd4de14dd7dcd33dc638f955f98d72fcf2745a05d46a9b";

    private final BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
    private final Handler main = new Handler(Looper.getMainLooper()) { @Override public void handleMessage(Message m) { take(m); } };
    private final Messenger door = new Messenger(main);
    private BluetoothProfile hid;
    private BluetoothDevice device;
    private Link link;
    private final List<Messenger> callers = new ArrayList<>();
    private Inputs inputs;
    private long since;

    /** True while one of our apps is open. Then that app decides when nobody is there; see RestService for the rest of the time. */
    static volatile boolean playing;

    @Override public void onCreate() {
        super.onCreate();
        playing = true;
        if (bt != null) bt.getProfileProxy(this, new BluetoothProfile.ServiceListener() {
            @Override public void onServiceConnected(int p, BluetoothProfile x) { hid = x; }
            @Override public void onServiceDisconnected(int p) { hid = null; }
        }, HID_HOST);
    }
    @Override public IBinder onBind(Intent i) { return door.getBinder(); }
    @Override public void onDestroy() {
        playing = false;
        main.removeCallbacks(tick);
        if (inputs != null) inputs.stop();
        inputs = null;
        if (hid != null) bt.closeProfileProxy(HID_HOST, hid);
        super.onDestroy();
    }

    private boolean ours(int uid) {
        byte[] key = new byte[32];
        for (int i = 0; i < 32; i++) key[i] = (byte) Integer.parseInt(OUR_KEY.substring(i * 2, i * 2 + 2), 16);
        String[] names = getPackageManager().getPackagesForUid(uid);
        if (names != null) for (String n : names) for (String o : OURS)
            if (n.equals(o) && getPackageManager().hasSigningCertificate(n, key, PackageManager.CERT_INPUT_SHA256)) return true;
        return false;
    }

    private void take(Message m) {
        if (!ours(m.sendingUid)) { Log.w(TAG, "Refused app " + m.sendingUid); return; }
        if (m.what == Link.BYE) { callers.remove(m.replyTo); if (callers.isEmpty() && inputs != null) { inputs.stop(); inputs = null; } return; }
        if (m.replyTo == null) return;
        if (!callers.contains(m.replyTo)) callers.add(m.replyTo);
        if (m.what == Link.HELLO) {
            if (inputs == null) inputs = new Inputs(new Inputs.Out() {
                @Override public void state(int[] all) { main.post(() -> send(Link.STATE, "state", all)); }
                @Override public void say(String s) { main.post(() -> PairService.this.said(s)); }
            }); else inputs.again();
        }
        if (bt == null) return;
        if (m.what == Link.HELLO) tell(Link.HOST, bt.getAddress());
        else if (m.what == Link.REST) rest();
        else if (m.what == Link.FORGET) forget(m.getData().getString("text"));
        else if (m.what == Link.WATCH) {
            String a = m.getData().getString("text");
            if (!BluetoothAdapter.checkBluetoothAddress(a)) return;
            if (link != null && a.equals(device.getAddress())) return;        // already on it
            device = bt.getRemoteDevice(a);
            since = SystemClock.elapsedRealtime();
            link = new Link(radio, since);
            main.removeCallbacks(tick);
            main.post(tick);
        }
    }
    /** Someone chose Pair and pressed red SYNC on a device we remember. It has forgotten us, so the old pairing is no use. */
    private void forget(String a) {
        if (!BluetoothAdapter.checkBluetoothAddress(a)) return;
        BluetoothDevice d = bt.getRemoteDevice(a);
        since = SystemClock.elapsedRealtime();
        if (hid == null || d.getName() == null || !d.getName().startsWith("Nintendo") || hid.getConnectionState(d) != BluetoothProfile.STATE_DISCONNECTED) { say("Kept the old pairing"); return; }
        try { say("Dropping the old pairing: " + BluetoothDevice.class.getMethod("removeBond").invoke(d)); }
        catch (Exception e) { say("Could not drop the old pairing: " + (e.getCause() != null ? e.getCause() : e)); }
    }
    /** Nobody has played for a while: switch the controllers off, or they run their batteries flat. They stay paired. */
    private void rest() {
        if (hid != null) for (BluetoothDevice d : hid.getConnectedDevices()) if (d.getName() != null && d.getName().startsWith("Nintendo"))
            try { said("Switching a controller off: " + hid.getClass().getMethod("disconnect", BluetoothDevice.class).invoke(hid, d)); }
            catch (Exception e) { said("Could not switch it off: " + (e.getCause() != null ? e.getCause() : e)); }
    }
    private void tell(int what, String text) { send(what, "text", text); }
    private void send(int what, String name, Object value) {
        for (int i = callers.size() - 1; i >= 0; i--) {
            Message m = Message.obtain(null, what);
            Bundle b = new Bundle();
            if (value instanceof int[]) b.putIntArray(name, (int[]) value); else b.putString(name, (String) value);
            m.setData(b);
            try { callers.get(i).send(m); } catch (RemoteException e) { callers.remove(i); }
        }
    }
    private void said(String s) { Log.i(TAG, s); tell(Link.SAID, s); }
    private void say(String s) { said(s + " (" + (SystemClock.elapsedRealtime() - since) + " ms)"); }

    private final Link.Radio radio = new Link.Radio() {
        // getBondedDevices knows as soon as the radio does, well before Android announces it.
        @Override public boolean paired() { return bt.getBondedDevices().contains(device); }
        @Override public int state() { return hid == null || device.getName() == null || !device.getName().startsWith("Nintendo") ? 1 : hid.getConnectionState(device); }
        @Override public void ask() {
            try { say("Asked for the controller link: " + hid.getClass().getMethod("connect", BluetoothDevice.class).invoke(hid, device)); }
            catch (Exception e) { say("Could not ask: " + (e.getCause() != null ? e.getCause() : e)); }
        }
    };
    private final Runnable tick = new Runnable() { @Override public void run() {
        if (link == null) return;
        Link.Step s = link.step(SystemClock.elapsedRealtime());
        if (s == Link.Step.WAIT || s == Link.Step.ASKED) { main.postDelayed(this, Link.EVERY); return; }
        say(s == Link.Step.ON ? "Controller link is on" : s == Link.Step.KNOWN ? "Already paired: press a button on it" : s == Link.Step.LOST ? "The pairing was dropped" : "No controller link, stopped asking");
        link = null;
    } };
}
