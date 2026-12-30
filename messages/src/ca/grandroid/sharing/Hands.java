package ca.grandroid.sharing;

/**
 * Which presses of the remote count: not the ones that come by accident. No Android classes. Times are Android's own for
 * keys, in milliseconds. OK and Back count when they are let go, the arrows when they are pressed.
 */
final class Hands {
    static final long AGAIN = 500, ARROW = 220, FRESH = 700;
    static final int OK = 0, BACK = 1, LEFT = 2, RIGHT = 3, UP = 4, DOWN = 5;

    private final long[] last = new long[6];
    private final boolean[] held = new boolean[6];
    private long screen;            // since when this screen is up

    Hands() { java.util.Arrays.fill(last, Long.MIN_VALUE / 2); }

    /** Another screen, or one that looks different: the next OK must be meant for it. */
    void fresh(long now) {
        screen = now;
        java.util.Arrays.fill(held, false);     // a key that is down was meant for the screen before
    }

    /** The same, but slow hands may press once more what they just pressed: OK rests for so long. */
    void rest(long now, long ms) { fresh(now + ms - FRESH); }

    /** Pressed. True if an arrow counts now. */
    boolean down(int key, int repeat, long at) {
        if (repeat > 0) return false;                       // a held key counts once
        boolean rested = at - last[key] >= (key <= BACK ? AGAIN : ARROW);
        boolean may = rested && (key != OK || at - screen >= FRESH);
        // Each press of OK, also one that did not count, starts the half second again: a row of quick ones counts once.
        if (may || key == OK) last[key] = at;
        held[key] = key <= BACK && may;
        return key > BACK && may;
    }

    /** Let go. True if OK or Back counts now. */
    boolean up(int key, boolean canceled, long at) {
        boolean counts = held[key] && !canceled;
        held[key] = false;
        if (key == OK || counts) last[key] = Math.max(last[key], at);
        return counts;
    }
}
