package ca.grandroid.hy300.home;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The photo frame: photos when nobody has touched the home screen for a while. No Android
 * classes, so it is tested on the Mac. Times are milliseconds since the projector's start.
 */
final class Frame {
    /** Without a key before it starts; each photo; until it goes black; until the clock moves. */
    static final long IDLE = 10 * 60_000, TIME = 20_000, LENGTH = 2 * 60 * 60_000, MOVE = 3 * 60_000;
    /** Where the clock stands, to the right and up from its corner. */
    private static final int[][] SPOTS = {{0, 0}, {60, 24}, {24, 64}, {90, 80}, {40, 12}, {72, 56}, {8, 40}};

    /** Only over the home screen itself (home), and only when nothing at all is in front of it (front). */
    static boolean due(boolean home, boolean front, long quietSince, long now) {
        return home && front && now - quietSince >= IDLE;
    }

    static boolean black(long since, long now) { return now - since >= LENGTH; }

    /** Without a battery the projector starts in the past. A wrong clock is worse than none. */
    static boolean clockIsSet(long time) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(time);
        return c.get(Calendar.YEAR) >= 2026;
    }

    /** Size of the clock beside a photo, the smallest it may be there, and its size on a photo. */
    static final int BESIDE = 96, LEAST = 64, ON = 64;
    /** From the edge of the screen and from the photo, at least. */
    static final int ROOM = 40;

    /**
     * Where the clock goes, for a 1280 wide screen, as {size, left, on the photo: 1 or 0}.
     * margin: black to the left of the photo. widest: the longest time there is, at size BESIDE.
     * It stands in the margin if it fits there, a little smaller if need be, else on the photo.
     */
    static int[] clock(int margin, int widest, int right) {
        int free = margin - 2 * ROOM;
        int size = free >= widest ? BESIDE : (int) Math.floor(BESIDE * (double) free / widest);
        if (size < LEAST) return new int[] {ON, ROOM + right, 1};
        int slack = free - (int) Math.ceil(widest * (double) size / BESIDE);
        return new int[] {size, ROOM + Math.max(0, Math.min(right, slack)), 0};
    }

    static int[] spot(long since, long now) {
        return SPOTS[(int) Math.floorMod((now - since) / MOVE, (long) SPOTS.length)];
    }

    static <T> List<T> shuffled(List<T> all, Random r) {
        List<T> l = new ArrayList<>(all);
        Collections.shuffle(l, r);
        return l;
    }

    // The key that ends the photo frame does nothing else, until it is let go.
    private int eaten = -1;

    /** showing: the photo frame is up. repeat: 0 for a new press, more while a key is held. */
    boolean eat(boolean showing, int key, boolean down, int repeat) {
        if (showing) {
            if (down) eaten = key;
            return true;
        }
        if (key != eaten) return false;
        if (down && repeat == 0) { eaten = -1; return false; }   // a new press: its release was never seen
        if (!down) eaten = -1;
        return true;
    }
}
