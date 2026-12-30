package ca.grandroid.wiilink;
import android.app.Activity;
import android.bluetooth.*;
import android.os.*;
import android.util.Log;
import android.view.*;
import android.widget.*;
import ca.grandroid.wii.Wii;
import java.util.ArrayDeque;

/** Pairs if needed, then asks for the controller link again and again until it is there. */
public class Main extends Activity {
    private static final int HID_HOST = 4;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayDeque<String> lines = new ArrayDeque<>();
    private final BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
    private BluetoothProfile hid;
    private Wii wii;
    private TextView big, log;
    private long lastSearch;
    private int last = -1;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout all = new LinearLayout(this); all.setOrientation(LinearLayout.VERTICAL); all.setBackgroundColor(0xfff6f4ee); all.setPadding(40, 40, 40, 20);
        big = text(all, 40); log = text(all, 16); setContentView(all);
        big.setText("Press the red SYNC button\ninside the battery cover");
        wii = new Wii(this, this::say); wii.host(getIntent().getStringExtra("host"));
        String k = getIntent().getStringExtra("known"); if (k != null) getSharedPreferences("known", 0).edit().putBoolean(k, true).commit();
        bt.getProfileProxy(this, new BluetoothProfile.ServiceListener() {
            @Override public void onServiceConnected(int p, BluetoothProfile x) { hid = x; say("Ready"); }
            @Override public void onServiceDisconnected(int p) { hid = null; }
        }, HID_HOST);
    }
    private TextView text(LinearLayout to, int size) { TextView t = new TextView(this); t.setTextSize(size); t.setTextColor(0xff1b2a38); to.addView(t); return t; }
    @Override protected void onStart() { super.onStart(); wii.start(); main.post(tick); }
    @Override protected void onStop() { main.removeCallbacks(tick); wii.stop(); super.onStop(); }

    private final Runnable tick = new Runnable() { @Override public void run() {
        main.postDelayed(this, 300);
        if (hid == null) return;
        BluetoothDevice d = null;
        for (BluetoothDevice x : bt.getBondedDevices()) if (x.getName() != null && x.getName().startsWith("Nintendo")) d = x;
        if (d == null) {
            getSharedPreferences("known", 0).edit().clear().apply();
            if (!bt.isDiscovering() && SystemClock.elapsedRealtime() - lastSearch > 4000) { lastSearch = SystemClock.elapsedRealtime(); wii.pair(null, false); }
            return;
        }
        int s = hid.getConnectionState(d);
        if (s != last) { last = s; if (s == 2) big.setText("Connected! Press buttons"); else if (s == 0) big.setText(known(d) ? "Press A on the remote" : "Paired. Press red SYNC again"); }
        // Once it has connected, the remote does the calling. Asking too makes both busy, and Android refuses the remote.
        if (s == 2 && !known(d)) getSharedPreferences("known", 0).edit().putBoolean(d.getAddress(), true).apply();
        if (s != 0 || known(d)) return;
        try { Object ok = hid.getClass().getMethod("connect", BluetoothDevice.class).invoke(hid, d); Log.i("WiiTest", "asked for link: " + ok); }
        catch (Exception e) { say("connect: " + (e.getCause() != null ? e.getCause() : e)); main.removeCallbacks(this); }
    } };

    private boolean known(BluetoothDevice d) { return getSharedPreferences("known", 0).getBoolean(d.getAddress(), false); }

    private void say(String s) {
        Log.i("WiiTest", s);
        runOnUiThread(() -> { lines.addLast(s); while (lines.size() > 12) lines.removeFirst(); log.setText(String.join("\n", lines)); });
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (wii.key(e)) { if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) say("BUTTON " + KeyEvent.keyCodeToString(e.getKeyCode())); return true; }
        return super.dispatchKeyEvent(e);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { return wii.motion(e) || super.dispatchGenericMotionEvent(e); }
}
