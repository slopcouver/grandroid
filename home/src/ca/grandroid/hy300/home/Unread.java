package ca.grandroid.hy300.home;

import android.content.ContentProviderClient;
import android.content.ContentResolver;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.RemoteException;

/**
 * How many messages are new, asked of our Messages app. Never on the screen's own thread: that app
 * may have to start first, may be slow, and may never answer.
 */
final class Unread {
    static final Uri NEW = Uri.parse("content://" + HomeActivity.SHARING + "/new");
    static final String COUNT = "count";
    /** It crashed or did not start. Nothing is shown, and it is left alone for a while. */
    static final int FAILED = -1;
    /**
     * After PATIENCE without an answer no number is shown. AGAIN is longer than the minute within which
     * Android calls two crashes "keeps stopping" and may say so on the screen.
     */
    static final long PATIENCE = 10_000, AGAIN = 2 * 60_000;

    private Unread() { }

    /** 0 also if that app is too old to know, or is not signed with our key. */
    static int ask(PackageManager apps, ContentResolver from, String us) {
        try {
            ProviderInfo there = apps.resolveContentProvider(HomeActivity.SHARING, 0);
            if (there == null || !HomeActivity.SHARING.equals(there.packageName)
                    || apps.checkSignatures(us, there.packageName) != PackageManager.SIGNATURE_MATCH) return 0;
            // "Unstable": otherwise Android closes the home screen too when that app crashes.
            try (ContentProviderClient c = from.acquireUnstableContentProviderClient(HomeActivity.SHARING)) {
                if (c == null) return FAILED;
                try (Cursor row = c.query(NEW, new String[] {COUNT}, null, null, null)) { return read(row); }
            }
        } catch (RemoteException | RuntimeException e) {
            return FAILED;
        }
    }

    /** The number in the first row; anything else is 0. */
    static int read(Cursor row) {
        if (row == null || !row.moveToFirst()) return 0;
        int at = row.getColumnIndex(COUNT);
        if (at < 0 || row.getType(at) != Cursor.FIELD_TYPE_INTEGER) return 0;
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, row.getLong(at)));
    }
}
