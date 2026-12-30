package ca.grandroid.hy300.home;

import java.io.File;

/**
 * From one fire to the next: the old one goes down to black, only then the next is opened, and it
 * comes up when it has a picture. However often another one is wanted meanwhile, only the last one
 * wanted is opened. No Android classes, so it is tested on the Mac.
 */
final class Fade {
    /** In milliseconds. After a key 0.3 seconds down and the same up; four times as slow from picture to picture. */
    static final long STEP = 30;
    static final int STEPS = 40, QUICK = 4, SLOW = 1;

    private File wanted, open;
    private boolean picture;
    private int pace = QUICK;
    private int up;                 // 0 is black and silent, STEPS is all of it

    void want(File f) { want(f, false); }

    void want(File f, boolean slowly) {
        wanted = f;
        pace = slowly ? SLOW : QUICK;
    }

    File wanted() { return wanted; }

    /** The one that is open or being opened, or null. */
    File open() { return open; }

    /** One step. True: close what is open, if anything, and open open(). */
    boolean step() {
        if (!wanted.equals(open)) {
            up = Math.max(0, up - pace);
            if (up > 0) return false;
            open = wanted;
            picture = false;
            return true;
        }
        if (picture) up = Math.min(STEPS, up + pace);
        return false;
    }

    /** What is open has a picture. */
    void picture() { picture = true; }
    boolean hasPicture() { return picture; }

    /** What was open is closed, without fading. */
    void closed() {
        open = null;
        picture = false;
        up = 0;
    }

    boolean done() { return wanted.equals(open) && picture && up == STEPS; }

    float level() { return up / (float) STEPS; }
}
