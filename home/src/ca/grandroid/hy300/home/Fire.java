package ca.grandroid.hy300.home;

import java.io.File;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The fireplace: which files, and when it ends. No Android classes, so it is tested on the Mac. */
final class Fire {
    /** Without a key until it goes out, so that it does not burn all night; and how it fades. */
    static final long LENGTH = 4 * 60 * 60_000, STEP = 100;
    static final int STEPS = 60;

    /** What AudioManager calls ADJUST_RAISE, ADJUST_LOWER, ADJUST_TOGGLE_MUTE and STREAM_MUSIC. The Mac's copy has no names for them. */
    static final int LOUDER = 1, QUIETER = -1, MUTE = 101, MUSIC = 3;

    private Fire() { }

    /** The fires that can be played, by name; "Fireplace 10" comes after "Fireplace 9". */
    static List<File> all(File movies) {
        List<File> l = new ArrayList<>();
        File[] files = movies.listFiles();
        if (files != null) for (File f : files) if (is(f, movies) && canPlay(f)) l.add(f);
        l.sort((a, b) -> byName(a.getName(), b.getName()));
        return l;
    }

    /** Letters by their order without capitals, and a number in the name by its size. */
    static int byName(String a, String b) {
        String x = a.toLowerCase(Locale.ROOT), y = b.toLowerCase(Locale.ROOT);
        int i = 0, j = 0;
        while (i < x.length() && j < y.length()) {
            if (digit(x, i) && digit(y, j)) {
                int m = i, n = j;
                while (digit(x, i)) i++;
                while (digit(y, j)) j++;
                int c = new BigInteger(x.substring(m, i)).compareTo(new BigInteger(y.substring(n, j)));
                if (c != 0) return c;
            } else {
                // The dot before "mp4" comes first, so that "Fireplace" stands before "Fireplace 1".
                char p = x.charAt(i++), q = y.charAt(j++);
                if (p != q) return p == '.' ? -1 : q == '.' ? 1 : p - q;
            }
        }
        int c = (x.length() - i) - (y.length() - j);
        return c != 0 ? c : a.compareTo(b);
    }

    private static boolean digit(String s, int i) { return i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9'; }

    static boolean canPlay(File f) { return f.isFile() && f.canRead() && f.length() > 0; }

    /** They have their own button, so they are not in the list of videos. The projector's storage ignores capitals. */
    static boolean is(File f, File movies) {
        String n = f.getName().toLowerCase(Locale.ROOT);
        return n.startsWith("fireplace") && n.endsWith(".mp4") && movies.equals(f.getParentFile());
    }

    /** How long it still burns. Times count from the projector's start. */
    static long left(long lastKey, long now) { return Math.max(0, LENGTH - (now - lastKey)); }

    /** Picture and sound while it fades, from 1 to 0. */
    static float level(int step) { return Math.max(0, 1 - step / (float) STEPS); }
}
