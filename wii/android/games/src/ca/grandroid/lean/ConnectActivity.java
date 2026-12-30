package ca.grandroid.lean;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.KeyEvent;
import ca.grandroid.wii.Idle;
import ca.grandroid.wii.Pads;
import ca.grandroid.wii.Remotes;
import ca.grandroid.wii.Wii;
import java.util.ArrayList;
import java.util.List;

/** Connect a Wii Remote, say what colour it is, see its battery, or buzz it. It looks for remotes only while it is in front, so of two projectors in a room only this one does. */
public class ConnectActivity extends Screen implements Connect.Do {
    private static final long LOOK = 180000;               // three minutes
    private final Connect page = new Connect(this);
    private ConnectView view;
    private boolean opened, asking, gone;
    private long last, began, tried;

    @Override protected void onCreate(Bundle b) { super.onCreate(b); view = new ConnectView(this, page); setContentView(view); }
    @Override protected boolean batteries() { return true; }
    @Override protected void onResume() {
        super.onResume();
        if (page.at == Connect.At.LOOKING && !asking) look();                          // back from something that covered it for a moment
    }
    @Override protected void look(List<Pads.Pad> all, Idle idle, long now) {
        super.look(all, idle, now);
        if (gone) return;
        List<Remotes.One> on = remotes();
        if (on != null) {
            List<Connect.Row> rows = new ArrayList<>();
            for (Remotes.One o : on) rows.add(new Connect.Row(o.id, names().name(o.id), names().colour(o.id), o.lights, o.battery));
            page.show(rows);
            if (!opened) { opened = true; page.open(!rows.isEmpty()); }
        }
        if (page.at == Connect.At.LOOKING) {
            idle.touch(now);
            Wii.Find f = wii.find();
            if (f != Wii.Find.NO || began == 0) began = now;
            if (f == Wii.Find.ON) { page.on(); lookAgain(); }
            else if (f == Wii.Find.NOTHING || now - began > 6000) page.nothing();        // Bluetooth is off, or our pairing service isn't here
            else if (f == Wii.Find.NO && now - tried > 500) { tried = now; wii.pair(null, false, LOOK); }       // the service was still starting
        } else began = now;
        page.step(last == 0 ? 0 : (now - last) / 1000.0);
        last = now;
        view.time = SystemClock.uptimeMillis() % 1000000 / 1000f;
        view.invalidate();
    }
    @Override protected void wiiPress(String k) { page.press(k.equals("home") ? "b" : k.equals("two") ? "a" : k); }
    @Override protected boolean remoteKey(KeyEvent e) {
        int c = e.getKeyCode();
        String k = c == KeyEvent.KEYCODE_DPAD_LEFT ? "left" : c == KeyEvent.KEYCODE_DPAD_RIGHT ? "right" : c == KeyEvent.KEYCODE_DPAD_UP ? "up" : c == KeyEvent.KEYCODE_DPAD_DOWN ? "down"
            : c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER || c == KeyEvent.KEYCODE_BUTTON_A ? "a" : null;
        if (k != null && e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && counts(k)) page.press(k);
        return k != null;
    }
    @Override public void onBackPressed() { page.press("b"); }

    // ---- what the page asks for ----
    @Override public void look() {
        began = 0;
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) { ask(); return; }
        LocationManager l = getSystemService(LocationManager.class);
        if (l != null && !l.isLocationEnabled()) { page.refused(true); return; }       // Android finds nothing then, and doesn't say so
        wii.pair(null, false, LOOK);
    }
    @Override public void ask() { if (asking) return; asking = true; requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION}, 1); }
    @Override public void onRequestPermissionsResult(int code, String[] what, int[] said) {
        asking = false;
        if (said.length > 0 && said[0] == PackageManager.PERMISSION_GRANTED) page.again(); else page.refused(false);
    }
    @Override public void stop() { wii.enough(); }
    @Override public void leave() { if (gone) return; gone = true; wii.enough(); super.onBackPressed(); }
    @Override public void buzz(int row) { wii.buzz(row); }
    @Override public void paint(int id, int colour) { names().paint(id, colour); keepNames(); }
}
