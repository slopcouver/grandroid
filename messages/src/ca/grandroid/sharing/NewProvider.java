package ca.grandroid.sharing;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Binder;
import android.os.ParcelFileDescriptor;
import android.os.Process;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/** Tells the home screen how many messages are new. Read only, and only for apps signed with our key. See SPEC.md. */
public class NewProvider extends ContentProvider {
    static final String[] COLUMNS = {"count", "sender", "words", "picture", "at"};

    @Override public boolean onCreate() { return true; }

    Store store() { return ((App) getContext().getApplicationContext()).store; }

    /** Compares certificates, so it does not matter which app was installed first. */
    boolean ours() {
        return getContext().getPackageManager().checkSignatures(Binder.getCallingUid(), Process.myUid()) == PackageManager.SIGNATURE_MATCH;
    }

    private void check() { if (!ours()) throw new SecurityException("only for apps with the same key"); }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) {
        check();
        if (!"/new".equals(u.getPath())) return null;
        Message m = null;
        for (Message x : store().all()) if (!x.seen) { m = x; break; }
        MatrixCursor c = new MatrixCursor(COLUMNS, 1);
        c.addRow(m == null ? new Object[] {0, null, null, null, 0L} : new Object[] {store().unread(), m.from, Words.first(m, 60),
                m.pictures().isEmpty() ? null : "content://" + App.NAME + "/picture/" + m.id, m.sentAt});
        if (getContext() != null && getContext().getContentResolver() != null) c.setNotificationUri(getContext().getContentResolver(), App.NEW);
        return c;
    }

    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
        check();
        String path = u.getPath() == null ? "" : u.getPath();
        Message m = mode.equals("r") && path.startsWith("/picture/") ? store().get(path.substring(9)) : null;
        try {
            File f = m == null ? null : store().small(m, 0);
            if (f != null) return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        } catch (IOException e) { }
        throw new FileNotFoundException();
    }

    @Override public String getType(Uri u) { return u.getPath() != null && u.getPath().startsWith("/picture/") ? "image/jpeg" : null; }
    @Override public Uri insert(Uri u, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri u, String s, String[] a) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { throw new UnsupportedOperationException(); }
}
