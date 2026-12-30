package ca.grandroid.wiisound;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.Intent;
import android.os.IBinder;
import android.util.Log;
import java.lang.reflect.Method;

/** adb shell am start-foreground-service -n ca.grandroid.wiisound/.SoundService --es who 0A:01 --es what buzz|honk|ding [--ei loud 0..127] */
public class SoundService extends Service {
    private static final String TAG = "WiiSound";
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int flags, int id) {
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("s", "Trial", NotificationManager.IMPORTANCE_MIN));
        startForeground(1, new Notification.Builder(this, "s").setSmallIcon(android.R.drawable.stat_sys_data_bluetooth).build());
        String who = i.getStringExtra("who"), what = i.getStringExtra("what");
        int loud = Math.max(0, Math.min(255, i.getIntExtra("loud", 80))), rate = Math.max(1000, Math.min(6000, i.getIntExtra("rate", 3000))), ahead = Math.max(0, Math.min(6, i.getIntExtra("ahead", 0))), times = Math.max(1, Math.min(5, i.getIntExtra("times", 1))), size = Math.max(1000, Math.min(32000, i.getIntExtra("size", 26000)));
        boolean pcm = i.getBooleanExtra("pcm", false);
        BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
        bt.getProfileProxy(this, new BluetoothProfile.ServiceListener() {
            @Override public void onServiceConnected(int p, BluetoothProfile hid) {
                new Thread(() -> {
                    try {
                        for (BluetoothDevice d : hid.getConnectedDevices())
                            if ("Nintendo RVL-CNT-01".equals(d.getName()) && d.getAddress().endsWith(who)) play(hid, d, what, loud, rate, ahead, times, size, pcm);
                    } catch (Exception e) { Log.w(TAG, "Failed: " + (e.getCause() != null ? e.getCause() : e)); }
                    bt.closeProfileProxy(p, hid);
                    Log.i(TAG, "finished");
                    stopSelf(id);
                }, "wii-sound").start();
            }
            @Override public void onServiceDisconnected(int p) { }
        }, 4);
        return START_NOT_STICKY;
    }
    private static void play(BluetoothProfile hid, BluetoothDevice d, String what, int loud, int rate, int ahead, int times, int size, boolean pcm) throws Exception {
        Method m = hid.getClass().getMethod("sendData", BluetoothDevice.class, String.class);
        if (what.equals("buzz")) {
            for (int k = 0; k < times; k++) {
                Log.i(TAG, d + " buzz on: " + m.invoke(hid, d, "1001")); Thread.sleep(times > 1 ? 180 : 700);
                m.invoke(hid, d, "1000"); Thread.sleep(220);
            }
            return;
        }
        short[] raw = Adpcm.make(what, rate, size);
        byte[] a = pcm ? Adpcm.plain(raw) : Adpcm.pack(raw);
        int r = (pcm ? 12000000 : 6000000) / rate, each = pcm ? 20 : 40;
        String[] start = {"1404", "1904", write(0xa20009, 1), write(0xa20001, 8), write(0xa20001, 0, pcm ? 0x40 : 0, r & 255, r >> 8, loud, 0, 0), write(0xa20008, 1), "1900"};
        for (String s : start) { Log.i(TAG, d + " " + s + " " + m.invoke(hid, d, s)); Thread.sleep(40); }
        long t = System.nanoTime(), worst = 0;
        int sent = 0, refused = 0;
        for (int k = 0; k + 20 <= a.length; k += 20, sent++) {
            StringBuilder b = new StringBuilder("18a0");
            for (int j = 0; j < 20; j++) b.append(String.format("%02x", a[k + j]));
            long due = t + Math.max(0, sent - ahead) * (long) each * 1000000000L / rate, wait = due - System.nanoTime();
            if (wait > 0) Thread.sleep(wait / 1000000, (int) (wait % 1000000)); else worst = Math.max(worst, -wait);
            if (!(Boolean) m.invoke(hid, d, b.toString())) refused++;
        }
        Thread.sleep(150);
        m.invoke(hid, d, "1904"); Thread.sleep(30); m.invoke(hid, d, "1400");
        Log.i(TAG, d + " " + what + (pcm ? " plain " : " packed ") + rate + " ahead " + ahead + ": " + sent + " pieces, " + refused + " refused, latest by " + worst / 1000000 + " ms");
    }
    private static String write(int at, int... v) {
        StringBuilder b = new StringBuilder(String.format("1604%06x%02x", at, v.length));
        for (int i = 0; i < 16; i++) b.append(String.format("%02x", i < v.length ? v[i] : 0));
        return b.toString();
    }
}
