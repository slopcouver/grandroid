package ca.grandroid.hy300.dump;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.os.Process;

import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;

/**
 * Read-only access to the whole eMMC, for a backup.
 *
 *   adb exec-out content read --uri 'content://ca.grandroid.hy300.dump/disk?off=0&len=N'
 *   adb shell content call --uri content://ca.grandroid.hy300.dump --method size
 *   adb shell content call --uri content://ca.grandroid.hy300.dump --method sha256 --arg OFF,LEN
 *
 * Only one file is ever opened, /dev/block/mmcblk0, and only for reading.
 * Callers other than the adb shell or root are refused.
 */
public final class DumpProvider extends ContentProvider {
    private static final String DISK = "/dev/block/mmcblk0";
    private static final String SIZE = "/sys/block/mmcblk0/size";
    private static final int CHUNK = 1 << 20;

    @Override public boolean onCreate() { return true; }

    private static void checkCaller() {
        int uid = Binder.getCallingUid();
        if (uid != Process.SHELL_UID && uid != Process.ROOT_UID) {
            throw new SecurityException("caller uid " + uid + " not allowed");
        }
    }

    private static long diskBytes() throws IOException {
        String s = new String(Files.readAllBytes(Paths.get(SIZE))).trim();
        return Long.parseLong(s) * 512L;
    }

    private static long[] range(String offS, String lenS) throws IOException {
        long total = diskBytes();
        long off = offS == null ? 0 : Long.parseLong(offS);
        long len = lenS == null ? total - off : Long.parseLong(lenS);
        if (off < 0 || len < 0 || off > total || len > total - off) {
            throw new IllegalArgumentException("range outside disk (" + total + " bytes)");
        }
        return new long[] { off, len };
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        checkCaller();
        if (!"r".equals(mode)) throw new SecurityException("read-only");
        if (!"/disk".equals(uri.getPath())) throw new FileNotFoundException(uri.getPath());
        final long[] r;
        try {
            r = range(uri.getQueryParameter("off"), uri.getQueryParameter("len"));
        } catch (IOException e) {
            throw new FileNotFoundException(e.toString());
        }
        final ParcelFileDescriptor[] pipe;
        try {
            pipe = ParcelFileDescriptor.createPipe();
        } catch (IOException e) {
            throw new FileNotFoundException(e.toString());
        }
        new Thread(() -> {
            try (FileInputStream in = new FileInputStream(DISK);
                 OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])) {
                FileChannel ch = in.getChannel();
                ch.position(r[0]);
                ByteBuffer buf = ByteBuffer.allocate(CHUNK);
                long left = r[1];
                while (left > 0) {
                    buf.clear();
                    if (left < CHUNK) buf.limit((int) left);
                    int n = ch.read(buf);
                    if (n <= 0) throw new IOException("short read, " + left + " left");
                    out.write(buf.array(), 0, n);
                    left -= n;
                }
            } catch (IOException e) {
                try { pipe[1].closeWithError(e.toString()); } catch (IOException ignored) { }
            }
        }, "dump").start();
        return pipe[0];
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        checkCaller();
        Bundle b = new Bundle();
        try {
            if ("size".equals(method)) {
                b.putLong("bytes", diskBytes());
            } else if ("sha256".equals(method)) {
                String[] a = (arg == null ? "" : arg).split(",");
                long[] r = range(a.length > 0 && !a[0].isEmpty() ? a[0] : null, a.length > 1 ? a[1] : null);
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                try (FileInputStream in = new FileInputStream(DISK)) {
                    FileChannel ch = in.getChannel();
                    ch.position(r[0]);
                    ByteBuffer buf = ByteBuffer.allocate(CHUNK);
                    long left = r[1];
                    while (left > 0) {
                        buf.clear();
                        if (left < CHUNK) buf.limit((int) left);
                        int n = ch.read(buf);
                        if (n <= 0) throw new IOException("short read");
                        md.update(buf.array(), 0, n);
                        left -= n;
                    }
                }
                StringBuilder sb = new StringBuilder();
                for (byte x : md.digest()) sb.append(String.format("%02x", x));
                b.putString("sha256", sb.toString());
                b.putLong("off", r[0]);
                b.putLong("len", r[1]);
            } else {
                throw new IllegalArgumentException("unknown method " + method);
            }
        } catch (Exception e) {
            b.putString("error", e.toString());
        }
        return b;
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return "application/octet-stream"; }
    @Override public Uri insert(Uri u, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri u, String s, String[] a) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { throw new UnsupportedOperationException(); }
}
