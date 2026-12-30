package ca.grandroid.hy300.home;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntPredicate;

/** Which pictures are shown, how big and in what order. No Android classes, so it is tested on the Mac. */
final class Photos {
    static final Set<String> TYPES = new HashSet<>(Arrays.asList("jpg", "jpeg", "png", "webp", "heic"));
    /** The largest picture kept in memory, and the smallest worth showing (icons and thumbnails are not). */
    static final int MAX_W = 1280, MAX_H = 720, MIN = 200;
    /** How long each picture is shown, in milliseconds. */
    static final long TIME = 8_000;
    /** As Videos.MAX_LETTERS, but less: both lists are handed over together. */
    static final int MAX_LETTERS = 100_000;

    private Photos() { }

    static boolean isPhoto(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 && TYPES.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    static boolean bigEnough(int w, int h) { return Math.min(w, h) >= MIN; }

    /** Size to read a w x h picture at: all of it, same shape, at most MAX_W x MAX_H, never enlarged. */
    static int[] readSize(int w, int h) {
        double s = Math.min(1, Math.min(MAX_W / (double) w, MAX_H / (double) h));
        return new int[] {side(w * s, MAX_W), side(h * s, MAX_H)};
    }

    private static int side(double v, int max) { return Math.max(1, Math.min(max, (int) Math.round(v))); }

    /** Where a w x h picture goes on the screen, as {left, top, right, bottom}: as large as fits, in the middle. */
    static float[] place(int w, int h, int screenW, int screenH) {
        float s = Math.min(screenW / (float) w, screenH / (float) h), x = (screenW - w * s) / 2, y = (screenH - h * s) / 2;
        return new float[] {x, y, x + w * s, y + h * s};
    }

    /** The picture before (-1) or after (1). After the last one comes the first. */
    static int step(int at, int way, int n) { return n == 0 ? 0 : Math.floorMod(at + way, n); }

    /** The first picture that opens, from "from" on in that direction, or -1 if none of them does. */
    static int firstThatOpens(int from, int way, int n, IntPredicate opens) {
        for (int i = 0, at = from; i < n; i++, at = step(at, way, n)) if (opens.test(at)) return at;
        return -1;
    }
}
