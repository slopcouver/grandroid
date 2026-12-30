package ca.grandroid.wii;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.hardware.input.InputManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.ParcelUuid;
import android.os.RemoteException;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Wii Remotes and the Balance Board with no Mac: pairs them, then reads them.
 * Android's Bluetooth service makes the connection and the kernel's hid-wiimote driver talks to the device;
 * an app only has to answer the PIN and read ordinary controller input. Right after pairing, our small wiipair service
 * asks for the controller link, because ordinary apps may not. Later, a press on the device brings it back by itself.
 * The same service reads tilt, which Android throws away.
 */
public final class Wii implements InputManager.InputDeviceListener {
    public interface Log { void line(String s); }

    private final Context ctx;
    private final Log log;
    private final Pads own = new Pads(), helped = new Pads();
    private final BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
    private final InputManager input;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final java.util.Map<Integer, double[]> nunchuks = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile boolean helper, running;
    private boolean onePlusTwo;
    private String host;
    private BluetoothDevice target;
    private long until, searched, met;                     // keep looking until then; when the last search began; when we found the one we are pairing
    public enum Find { NO, LOOKING, ON, NOTHING }
    private volatile Find find = Find.NO;
    private boolean starting;
    private static final long STUCK = 12000, QUIET = 3000;  // milliseconds: pairing takes about two seconds; a search restarts at once
    private Messenger pairer;
    private boolean bound;
    private volatile long came;                            // when Android last showed us a new controller

    public Wii(Context c, Log l) { ctx = c; log = l; input = (InputManager) c.getSystemService(Context.INPUT_SERVICE); }

    /** The projector's own address. Android hides it from ordinary apps; the pairing service hands it over. */
    public void host(String h) { if (Pads.pin(h) != null) { host = h.toUpperCase(); ctx.getSharedPreferences("wii", 0).edit().putString("host", host).apply(); } }

    public void start() {
        if (host == null) host = ctx.getSharedPreferences("wii", 0).getString("host", null);
        IntentFilter f = new IntentFilter();
        for (String a : new String[] {BluetoothDevice.ACTION_FOUND, BluetoothDevice.ACTION_BOND_STATE_CHANGED, BluetoothDevice.ACTION_PAIRING_REQUEST,
            BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED, BluetoothDevice.ACTION_UUID, BluetoothAdapter.ACTION_DISCOVERY_FINISHED,
            "android.bluetooth.input.profile.action.CONNECTION_STATE_CHANGED"}) f.addAction(a);
        f.setPriority(IntentFilter.SYSTEM_HIGH_PRIORITY - 1);       // answer the PIN before Android's own dialog asks for it
        ctx.registerReceiver(radio, f);
        input.registerInputDeviceListener(this, main);
        starting = true;
        for (int id : input.getInputDeviceIds()) onInputDeviceAdded(id);
        starting = false;
        running = true;
        Intent s = new Intent().setComponent(new ComponentName(Link.PACKAGE, Link.SERVICE));
        try { bound = ctx.bindService(s, service, Context.BIND_AUTO_CREATE); } catch (SecurityException e) { bound = false; }
        if (!bound) { try { ctx.unbindService(service); } catch (IllegalArgumentException e) { /* it was never there */ } log.line("No pairing service here: devices already paired still work"); }
    }

    public void stop() {
        running = false;
        enough();
        if (bound) { tell(Link.BYE, null); ctx.unbindService(service); bound = false; pairer = null; helper = false; }
        ctx.unregisterReceiver(radio);
        input.unregisterInputDeviceListener(this);
        own.clear();
        helped.clear();
        nunchuks.clear();
    }

    /** The service's readings include tilt, so they win whenever it sees something. It needs up to half a second to find a new controller; until then we wait for it, or a player would join twice. */
    public Pads pads() { return helper && (!helped.all().isEmpty() || SystemClock.elapsedRealtime() - came < 1500) ? helped : own; }
    /** The tilt of each Nunchuk that is plugged in, in g, by Android's number for it. Android passes this on by itself. Its buttons and stick do nothing. */
    public java.util.Map<Integer, double[]> nunchuks() { return new java.util.HashMap<>(nunchuks); }
    private static boolean nunchuk(InputDevice d) { return d.getName().endsWith("Nunchuk"); }
    /** Is the pairing service there and reading? */
    public boolean helper() { return helper; }
    /** Switch the controllers off to save their batteries. A press brings them back. */
    public void rest() { tell(Link.REST, null); }

    // ---- pairing ----

    /** After red SYNC (onePlusTwo false) or 1+2. Address may be null: then look for anything called Nintendo. */
    public void pair(String address, boolean onePlusTwo) { pair(address, onePlusTwo, 40000); }
    /** Looks for this long, again and again, until a controller is on. find() says how it goes. */
    public void pair(String address, boolean onePlusTwo, long time) {
        this.onePlusTwo = onePlusTwo;
        if (bt == null || !bt.isEnabled()) { log.line("Bluetooth is off"); return; }
        if (!onePlusTwo && Pads.pin(host) == null) { log.line("Needs this projector's Bluetooth address (host)"); return; }
        if (address != null) { bond(bt.getRemoteDevice(address)); return; }
        until = SystemClock.elapsedRealtime() + time;
        find = Find.LOOKING;
        search();
        main.removeCallbacks(guard);
        main.postDelayed(guard, 500);
    }
    public Find find() { return find; }
    /** Stop looking. */
    public void enough() {
        until = 0;
        find = Find.NO;
        main.removeCallbacks(guard);
        if (bt != null && bt.isDiscovering()) bt.cancelDiscovery();
    }
    /** Nobody has to press anything twice: a search or a pairing that gets stuck is started again. */
    private final Runnable guard = new Runnable() { @Override public void run() {
        long now = SystemClock.elapsedRealtime();
        if (find != Find.LOOKING) return;
        boolean busy = target != null && now - met < STUCK;
        if (now >= until && !busy) { enough(); find = Find.NOTHING; log.line("Stopped looking"); return; }
        if (target != null && !busy) {
            log.line("That took too long, starting again");
            if (target.getBondState() == BluetoothDevice.BOND_BONDED) tell(Link.FORGET, target.getAddress());
            search();
        } else if (target == null && !bt.isDiscovering() && now - searched > QUIET) search();
        main.postDelayed(this, 500);
    } };

    private void search() {
        target = null;
        searched = SystemClock.elapsedRealtime();
        if (bt.isDiscovering()) return;                     // already looking; stopping it to start again would go round for ever
        log.line(bt.startDiscovery() ? "Looking for Nintendo devices" : "Android refused to search");
    }
    public boolean looking() { return running && SystemClock.elapsedRealtime() < until; }

    private void bond(BluetoothDevice d) {
        target = d;
        met = SystemClock.elapsedRealtime();
        if (bt.isDiscovering()) bt.cancelDiscovery();
        if (d.getBondState() == BluetoothDevice.BOND_BONDED) {
            // It is asking to be found, so it has forgotten us. Drop the old pairing; the search then starts again by itself.
            if (pairer == null) log.line(d + " is already paired. Forget it in Bluetooth settings, then pair again"); else tell(Link.FORGET, d.getAddress());
            return;
        }
        tell(Link.WATCH, d.getAddress());                  // before pairing starts, so the service sees it happen
        log.line("Pairing with " + d + (d.createBond() ? "" : " was refused"));
    }

    private final BroadcastReceiver radio = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String a = String.valueOf(i.getAction());
            BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            if (a.equals(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)) { if (bt.isDiscovering()) return; if (target == null && looking()) search(); else if (target == null) log.line("Search finished, nothing from Nintendo found"); return; }
            if (d == null) return;
            String n = d.getName();
            if (a.equals(BluetoothDevice.ACTION_FOUND)) {
                String seen = i.getStringExtra(BluetoothDevice.EXTRA_NAME);
                if (target == null && seen != null && seen.startsWith("Nintendo")) { log.line("Found " + seen + " " + d); bond(d); }
                return;
            }
            boolean ours = d.equals(target) || (n != null && n.startsWith("Nintendo"));
            if (!ours) return;
            if (a.equals(BluetoothDevice.ACTION_PAIRING_REQUEST)) {
                int kind = i.getIntExtra(BluetoothDevice.EXTRA_PAIRING_VARIANT, -1);
                byte[] pin = Pads.pin(onePlusTwo ? d.getAddress() : host);
                if (kind != BluetoothDevice.PAIRING_VARIANT_PIN || pin == null) { log.line("Pairing question of kind " + kind + " left to Android"); return; }
                log.line("PIN asked for, answered: " + d.setPin(pin));
                if (isOrderedBroadcast()) abortBroadcast();
            } else if (a.equals(BluetoothDevice.ACTION_BOND_STATE_CHANGED)) {
                int s = i.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1);
                if (s == BluetoothDevice.BOND_NONE && looking()) main.post(Wii.this::search);
                log.line(s == BluetoothDevice.BOND_BONDED ? "Paired. If nothing connects, press a button on it"
                    : s == BluetoothDevice.BOND_BONDING ? "Pairing..." : "Not paired, reason " + i.getIntExtra("android.bluetooth.device.extra.REASON", -1));
            } else if (a.equals(BluetoothDevice.ACTION_ACL_CONNECTED)) log.line("Radio link up");
            else if (a.equals(BluetoothDevice.ACTION_ACL_DISCONNECTED)) log.line("Radio link down");
            else if (a.equals(BluetoothDevice.ACTION_UUID)) log.line("Services: " + Arrays.toString(uuids(i)));
            else log.line("Controller link: " + new String[] {"off", "connecting", "ON", "closing"}[i.getIntExtra("android.bluetooth.profile.extra.STATE", 0) & 3]);
        }
    };

    /** Shakes one remote for half a second: the nth to connect, as in Remotes.look. Android doesn't say whose address is whose, but both lists are in order. */
    public void buzz(int nth) {
        int i = 0;
        for (Pads.Pad p : own.all()) if (!p.board && i++ == nth) { InputDevice d = input.getInputDevice(p.id); if (d != null && d.getVibrator().hasVibrator()) d.getVibrator().vibrate(500); else log.line("This one can't buzz"); return; }
        log.line("Nothing to buzz");
    }
    /** The remotes this projector knows, on or off, numbered as in Pads. */
    public java.util.Set<Integer> paired() {
        java.util.Set<Integer> s = new java.util.HashSet<>();
        if (bt != null) for (BluetoothDevice d : bt.getBondedDevices()) if (d.getName() != null && d.getName().startsWith("Nintendo RVL-CNT")) s.add(Names.id(d.getAddress()));
        return s;
    }

    // ---- the pairing service ----

    private final Messenger answers = new Messenger(new Handler(Looper.getMainLooper()) { @Override public void handleMessage(Message m) {
        String t = m.getData().getString("text");
        if (!running) return;
        if (m.what == Link.STATE) { helped.unpack(m.getData().getIntArray("state")); helper = true; }
        else if (m.what == Link.HOST) host(t); else if (m.what == Link.SAID) log.line(t);
    } });
    private final ServiceConnection service = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) { pairer = new Messenger(b); tell(Link.HELLO, null); }
        @Override public void onServiceDisconnected(ComponentName n) { pairer = null; helper = false; helped.clear(); }
    };
    private void tell(int what, String text) {
        if (pairer == null) return;
        Message m = Message.obtain(null, what);
        Bundle b = new Bundle();
        b.putString("text", text);
        m.setData(b);
        m.replyTo = answers;
        try { pairer.send(m); } catch (RemoteException e) { pairer = null; }
    }

    private static String[] uuids(Intent i) {
        List<String> s = new ArrayList<>();
        Object[] u = i.getParcelableArrayExtra(BluetoothDevice.EXTRA_UUID);
        if (u != null) for (Object x : u) { String t = ((ParcelUuid) x).toString(); s.add(t.startsWith("00001124") ? "controller" : t.substring(4, 8)); }
        return s.toArray(new String[0]);
    }

    // ---- ordinary Android input: buttons and the board's four corners ----

    private static boolean wii(InputDevice d) { return d != null && d.getName().startsWith("Nintendo Wii Remote"); }

    @Override public void onInputDeviceAdded(int id) {
        InputDevice d = input.getInputDevice(id);
        if (!wii(d) || nunchuk(d)) return;                 // a Nunchuk is part of its remote, not another one
        own.add(id, d.getName().endsWith("Balance Board"));
        came = SystemClock.elapsedRealtime();
        log.line("Android sees " + d.getName());
        if (!starting && find == Find.LOOKING) { enough(); find = Find.ON; }
    }
    @Override public void onInputDeviceChanged(int id) { if (own.get(id) == null) onInputDeviceAdded(id); }
    @Override public void onInputDeviceRemoved(int id) { nunchuks.remove(id); if (own.get(id) != null) { own.remove(id); log.line("Controller gone"); } }

    public static boolean from(KeyEvent e) { return wii(e.getDevice()); }

    /** Call from Activity.dispatchKeyEvent. True means it was a Wii button, so it must not also move Android's own focus. */
    public boolean key(KeyEvent e) {
        if (!wii(e.getDevice())) return false;
        if (e.getRepeatCount() > 0) return true;           // still held, perhaps from the screen before
        boolean down = e.getAction() != KeyEvent.ACTION_UP;
        // The kernel's own code also covers plus and minus, which Android calls unknown.
        if (e.getScanCode() != 0) own.linux(e.getDeviceId(), 1, e.getScanCode(), down ? 1 : 0); else own.androidKey(e.getDeviceId(), e.getKeyCode(), down);
        return true;
    }

    /** Call from Activity.dispatchGenericMotionEvent. The corners arrive as hat x, hat y, then the first two spare axes. */
    public boolean motion(MotionEvent e) {
        InputDevice d = e.getDevice();
        if (!wii(d)) return false;
        if (nunchuk(d)) { nunchuks.put(e.getDeviceId(), new double[] {e.getAxisValue(MotionEvent.AXIS_RX) * 2.5, e.getAxisValue(MotionEvent.AXIS_RY) * 2.5, e.getAxisValue(MotionEvent.AXIS_RZ) * 2.5}); return true; }      // 1 there is 500, and 200 is 1 g
        Pads.Pad p = own.get(e.getDeviceId());
        if (p == null || !p.board) return true;
        int[] axes = {MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_HAT_Y, MotionEvent.AXIS_GENERIC_1, MotionEvent.AXIS_GENERIC_2};
        for (int i = 0; i < 4; i++) {
            InputDevice.MotionRange r = d.getMotionRange(axes[i], InputDevice.SOURCE_JOYSTICK);
            if (r != null) p.kg[i] = Pads.kg(e.getAxisValue(axes[i]), r.getMin(), r.getMax());
        }
        p.events++;
        return true;
    }
}
