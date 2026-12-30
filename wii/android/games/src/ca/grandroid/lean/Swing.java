package ca.grandroid.lean;

import ca.grandroid.wii.Zero;

/**
 * How big one remote's movement has just been. There is no gyroscope, only its weight and push, so this is not a real speed.
 * Shaking is averaged away first. Plain Java, checked in test/SwingTest.java.
 */
final class Swing {
    static final double LAST = .7, SOME = .25, HARD = 4.5;         // seconds looked at; less than this many g is no swing; more than this is too hard. the tester's ordinary swing is 3.5, and one direction alone stops at about 3.6
    private static final int MOST = 120;
    private final Zero zero;
    private final Steady steady = new Steady();
    private final double[][] slow = new double[MOST][3];
    private final int[][] raw = new int[MOST][];
    private final double[] when = new double[MOST], push = new double[MOST], sharp = new double[3];
    private int n;
    private double time, from;

    Swing(Zero z) { zero = z; }
    void step(int[] t, double dt) {
        zero.look(t, dt);
        steady.step(t, dt);
        time += dt;
        double k = n == 0 ? 1 : 1 - Math.exp(-dt / .03), s = 0;
        int i = n++ % MOST;
        for (int c = 0; c < 3; c++) { sharp[c] += ((t[c] - zero.z[c]) / zero.g - sharp[c]) * k; s += sharp[c] * sharp[c]; slow[i][c] = steady.slow()[c] / zero.g; }
        when[i] = time; push[i] = Math.sqrt(s); raw[i] = t.clone();
    }
    /** The ball has just been picked up: only what comes after this counts. */
    void begin() { from = time; }
    boolean shaking() { return steady.shaking(); }
    /** How far the hand has moved from where it was, for the picture: across and up, in g. */
    double[] away() {
        double[] a = slow[(n - 1) % MOST], b = a;
        for (int i = Math.max(0, n - MOST); i < n; i++) if (when[i % MOST] >= from) { b = slow[i % MOST]; break; }
        return new double[] {a[0] - b[0], b[1] - a[1]};
    }

    static final class Move { double size, push; String trace = ""; boolean shaking; }
    /** The last part of the movement. */
    Move measure() {
        Move m = new Move();
        double[] lo = {9, 9, 9}, hi = {-9, -9, -9};
        StringBuilder b = new StringBuilder();
        double next = 0;
        for (int i = Math.max(0, n - MOST); i < n; i++) {
            int k = i % MOST;
            if (when[k] >= next && when[k] > time - 1.2) { next = when[k] + .038; b.append(b.length() == 0 ? "" : " ").append(raw[k][0]).append(',').append(raw[k][1]).append(',').append(raw[k][2]); }
            if (when[k] < from || when[k] < time - LAST) continue;
            for (int c = 0; c < 3; c++) { lo[c] = Math.min(lo[c], slow[k][c]); hi[c] = Math.max(hi[c], slow[k][c]); }
            m.push = Math.max(m.push, push[k]);
        }
        if (hi[0] >= lo[0]) m.size = Math.sqrt((hi[0] - lo[0]) * (hi[0] - lo[0]) + (hi[1] - lo[1]) * (hi[1] - lo[1]) + (hi[2] - lo[2]) * (hi[2] - lo[2]));
        m.trace = b.toString();
        m.shaking = shaking();
        return m;
    }
}
