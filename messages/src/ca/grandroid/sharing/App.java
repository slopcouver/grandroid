package ca.grandroid.sharing;

import android.app.Application;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Environment;
import android.provider.Settings;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** One store and one server for the whole app. Whatever starts the app also starts its service. */
public class App extends Application {
    static final String TAG = "messages", NAME = "ca.grandroid.sharing";
    static final Uri NEW = Uri.parse("content://" + NAME + "/new");

    Store store;
    Phones phones;
    Server server;

    /** Not in onCreate: the home screen may ask our provider before that has run. */
    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        File shared = Environment.getExternalStorageDirectory();
        store = new Store(getFilesDir(), shared, shared::getUsableSpace, System::currentTimeMillis, App::small);
        phones = new Phones(getFilesDir(), System::currentTimeMillis, () -> System.nanoTime() / 1_000_000);
        server = new Server(store, phones, this::asset, Net::tunnel, () -> host(this), Server.PORT, s -> Log.i(TAG, s));
        store.watch(() -> getContentResolver().notifyChange(NEW, null));
    }

    @Override public void onCreate() {
        super.onCreate();
        serve(this);
    }

    /** Keeps the server running. */
    static void serve(Context c) {
        try {
            c.startForegroundService(new Intent().setComponent(new ComponentName(c, ShareService.class)));
        } catch (RuntimeException e) { Log.w(TAG, "service: " + e); }
    }

    /** settings put global sharing_host projector-maple.example.ts.net */
    static String host(Context c) {
        String s = Settings.Global.getString(c.getContentResolver(), "sharing_host");
        return s == null ? null : s.trim();
    }

    private byte[] asset(String name) throws IOException {
        try (InputStream in = getAssets().open("page/" + name)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] c = new byte[16 * 1024];
            for (int n; (n = in.read(c)) > 0; ) b.write(c, 0, n);
            return b.toByteArray();
        }
    }

    /** The whole picture, no larger than this and never enlarged; null if it cannot be read. */
    static Bitmap picture(File f, int w, int h) {
        try {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(f), (d, info, src) -> {
                int pw = info.getSize().getWidth(), ph = info.getSize().getHeight();
                double s = Math.min(1, Math.min(w / (double) pw, h / (double) ph));
                d.setTargetSize(Math.max(1, (int) Math.round(pw * s)), Math.max(1, (int) Math.round(ph * s)));
                d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
        } catch (IOException | RuntimeException | OutOfMemoryError e) { return null; }
    }

    static boolean small(File from, File to, int most) throws IOException {
        Bitmap b = picture(from, most, most);
        if (b == null) return false;
        try (FileOutputStream o = new FileOutputStream(to)) { return b.compress(Bitmap.CompressFormat.JPEG, 82, o); } finally { b.recycle(); }
    }
}
