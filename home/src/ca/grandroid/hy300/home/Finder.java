package ca.grandroid.hy300.home;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Bundle;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Looks for videos and photos on a USB drive, and opens photos, in a process of
 * its own (see the manifest). When a drive is pulled out, Android closes every
 * process that has a folder or file on it open. This one may be closed; the home
 * screen carries on. It only runs when My photos and videos asks, and no other
 * app can ask it.
 */
public class Finder extends ContentProvider {
    static final String NAME = "ca.grandroid.hy300.home.find";

    @Override public boolean onCreate() { return true; }

    static final String FIND = "find", PHOTO = "photo";
    private static Bitmap last;

    @Override public Bundle call(String method, String arg, Bundle in) {
        return method.equals(PHOTO) ? photo(arg) : find(in);
    }

    /**
     * One photo, turned the right way up, whole, at most 1280x720. out: "photo", or nothing if
     * the file is broken, unfinished or tiny. Android's own reader turns it (EXIF, HEIC) and
     * skips what is not needed while it reads, so the full size is never in memory.
     */
    private static synchronized Bundle photo(String path) {
        // The one before has been handed over by now. Only one photo is asked for at a time.
        if (last != null) last.recycle();
        last = null;
        Bundle out = new Bundle();
        try {
            last = ImageDecoder.decodeBitmap(ImageDecoder.createSource(new File(path)), (d, info, src) -> {
                int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                if (!Photos.bigEnough(w, h)) throw new IllegalArgumentException("tiny");
                int[] to = Photos.readSize(w, h);
                d.setTargetSize(to[0], to[1]);
                d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);   // plain memory: it goes to another process
            });
            out.putParcelable("photo", last);
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            // Left out; the next one is shown.
        }
        return out;
    }

    /** in: "drives". out: "paths" and "times" of videos, "photos" and "photoTimes", all newest first. */
    private static Bundle find(Bundle in) {
        List<File> drives = new ArrayList<>();
        for (String d : in.getStringArray("drives")) drives.add(new File(d));
        List<Videos.Video> all = Videos.find(drives, true, n -> Videos.isVideo(n) || Photos.isPhoto(n));
        Bundle out = new Bundle();
        put(out, "paths", "times", Videos.newest(Videos.only(all, Videos::isVideo)));
        put(out, "photos", "photoTimes", Videos.newest(Videos.only(all, Photos::isPhoto), Photos.MAX_LETTERS));
        return out;
    }

    private static void put(Bundle out, String pathsAs, String timesAs, List<Videos.Video> v) {
        String[] paths = new String[v.size()];
        long[] times = new long[paths.length];
        for (int i = 0; i < paths.length; i++) { paths[i] = v.get(i).file.getPath(); times[i] = v.get(i).time; }
        out.putStringArray(pathsAs, paths);
        out.putLongArray(timesAs, times);
    }

    // Not used, but every provider must have them.
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
