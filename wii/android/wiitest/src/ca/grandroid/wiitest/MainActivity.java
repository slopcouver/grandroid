package ca.grandroid.wiitest;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import ca.grandroid.wii.Pads;
import ca.grandroid.wii.Wii;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Locale;

/**
 * Shows raw input from Wii Remotes and the Balance Board. Everything in the log also goes to logcat as WiiTest.
 * Start options: --es host (this projector's Bluetooth address, needed once), --es pair (address of the thing to pair, optional).
 */
public class MainActivity extends Activity {
    private Wii wii;
    private TextView log;
    private final ArrayDeque<String> lines = new ArrayDeque<>();
    private String address;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        wii = new Wii(this, this::say);
        LinearLayout all = new LinearLayout(this), row = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);
        all.setBackgroundColor(0xfff6f4ee);
        all.setPadding(24, 16, 24, 16);
        Button first = button(row, "Pair: red SYNC", () -> wii.pair(address, false));
        button(row, "Pair: 1+2", () -> wii.pair(address, true));
        button(row, "Try raw channel", this::raw);
        button(row, "Graphics test", () -> startActivity(new Intent(this, GfxActivity.class)));
        all.addView(row);
        all.addView(new Live(), new LinearLayout.LayoutParams(-1, 0, 1));
        log = new TextView(this);
        log.setTextColor(0xff1b2a38);
        log.setTextSize(14);
        log.setLines(7);
        all.addView(log);
        setContentView(all);
        first.requestFocus();
        options(getIntent());
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION}, 1);   // Android ties Bluetooth searching to this
    }

    private Button button(LinearLayout row, String name, Runnable r) {
        Button b = new Button(this);
        b.setText(name);
        b.setAllCaps(false);
        b.setTextSize(18);
        b.setOnClickListener(v -> r.run());
        row.addView(b);
        return b;
    }

    private void options(Intent i) { wii.host(i.getStringExtra("host")); address = i.getStringExtra("pair"); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); options(i); }
    @Override protected void onStart() { super.onStart(); wii.start(); }
    @Override protected void onStop() { wii.stop(); super.onStop(); }
    @Override public boolean dispatchKeyEvent(KeyEvent e) { return wii.key(e) || super.dispatchKeyEvent(e); }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { return wii.motion(e) || super.dispatchGenericMotionEvent(e); }

    private void say(String s) {
        Log.i("WiiTest", s);
        runOnUiThread(() -> { lines.add(s); while (lines.size() > 7) lines.remove(); log.setText(String.join("\n", lines)); });
    }

    /**
     * Not the route the games use. It settles one question: Android 11's source says this must fail, because its raw
     * channels insist on a mode Wii devices don't have. Hidden functions also need: settings put global hidden_api_policy 1
     */
    private void raw() {
        if (address == null) { say("Raw channel needs --es pair ADDRESS"); return; }
        new Thread(() -> {
            BluetoothDevice d = BluetoothAdapter.getDefaultAdapter().getRemoteDevice(address);
            for (int channel : new int[] {0x11, 0x13}) {
                try (BluetoothSocket s = (BluetoothSocket) BluetoothDevice.class.getMethod("createInsecureL2capSocket", int.class).invoke(d, channel)) {
                    s.connect();
                    say("Raw channel " + channel + " opened");
                } catch (Exception e) { say("Raw channel " + channel + " failed: " + (e.getCause() != null ? e.getCause() : e)); return; }
            }
        }).start();
    }

    /** One box per device: buttons down, tilt bars, or the four corners with a dot for the balance point. */
    private final class Live extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private long since = System.nanoTime(), before;
        private int rate;
        Live() { super(MainActivity.this); }

        @Override protected void onDraw(Canvas c) {
            long total = 0;
            int n = 0, w = getWidth(), h = getHeight();
            List<Pads.Pad> all = wii.pads().all();
            for (Pads.Pad a : all) {
                total += a.events;
                float x = w * (n++ % 4) / 4f, bw = w / 4f - 16;
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(0xff1b2a38);
                c.drawRect(x + 2, 8, x + bw, h - 40, p);
                p.setStyle(Paint.Style.FILL); p.setTextSize(24);
                c.drawText(a.board ? "Balance Board" : "Remote " + n, x + 12, 40, p);
                StringBuilder k = new StringBuilder();
                for (String s : Pads.KEYS) if (a.down(s)) k.append(s).append(' ');
                p.setColor(0xff1f6fb2);
                c.drawText(k.toString(), x + 12, 72, p);
                p.setColor(0xff1b2a38);
                if (a.board) board(c, a, x + 12, 88, bw - 24, h - 140); else tilt(c, a, x + 12, 96, bw - 24);
            }
            long now = System.nanoTime();
            if (now - since > 1000000000L) { rate = (int) Math.max(0, total - before); before = total; since = now; }
            p.setTextSize(20); p.setColor(0xff1b2a38);
            c.drawText(all.isEmpty() ? "Nothing connected yet" : rate + " readings a second" + (wii.helper() ? ", controller service on" : ", no controller service, so no tilt"), 0, h - 10, p);
            postInvalidateOnAnimation();
        }

        private void tilt(Canvas c, Pads.Pad a, float x, float y, float w) {
            if (a.tilt == null) { c.drawText("No tilt", x, y + 24, p); return; }
            for (int i = 0; i < 3; i++) {
                float v = Math.max(-1, Math.min(1, a.tilt[i] / 200f)), t = y + i * 34, mid = x + w * .65f, end = mid + v * w * .33f;
                c.drawText("xyz".charAt(i) + " " + a.tilt[i], x, t + 22, p);
                p.setColor(0xffe0a526);
                c.drawRect(Math.min(mid, end), t + 4, Math.max(mid, end), t + 24, p);
                p.setColor(0xff1b2a38);
            }
        }

        private void board(Canvas c, Pads.Pad a, float x, float y, float w, float h) {
            double tr = a.kg[0], br = a.kg[1], tl = a.kg[2], bl = a.kg[3], t = tr + br + tl + bl;
            String[] s = {f(tl), f(tr), f(bl), f(br)};
            for (int i = 0; i < 4; i++) c.drawText(s[i], x + (i % 2) * w * .7f, y + 24 + (i / 2) * h * .7f, p);
            c.drawText(f(t) + " kg", x + w * .3f, y + 12 + h * .85f, p);
            if (t < 2) return;
            p.setColor(0xffe0a526);
            c.drawCircle(x + w / 2 + (float) ((tr + br - tl - bl) / t) * w * .4f, y + h * .42f - (float) ((tl + tr - bl - br) / t) * h * .35f, 14, p);
            p.setColor(0xff1b2a38);
        }
        private String f(double v) { return String.format(Locale.ROOT, "%.1f", v); }
    }
}
