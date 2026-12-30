package ca.grandroid.lean;

/**
 * Takes fast shaking, about 3 to 8 times a second, out of a remote's readings. While there is none, readings pass straight through, so
 * nobody else feels a delay. Shaking has a beat: the last 0.8 s looks the same again one beat earlier, and the other way up half a beat
 * earlier. A swing or a quick tilt doesn't. (Until 3.8 any four quick turns counted, and steady hands were called shaking half the time.)
 * Checked in test/SwingTest.java against the tester's recordings and made-up shaking.
 */
final class Steady {
    private static final double SLOW = .12, ENOUGH = 2, SURE = .55, STILL = .25, HOLD = 1.5, TICK = 1 / 60.0;   // seconds; raw size, about 1 degree; how alike two beats must be, first and then on; seconds
    private static final int SPAN = 48, FROM = 4, TO = 20, KEPT = 128;   // ticks: 0.8 s, half a beat at the quickest, one beat at the slowest
    private final double[] one = new double[3], two = new double[3], out = new double[3];
    private final double[][] fast = new double[KEPT][3];
    private int n;
    private double time, tick, until, mix;
    private boolean any;

    boolean shaking() { return time < until; }
    /** The slower average, always. Good for measuring a whole movement. */
    double[] slow() { return two; }
    double[] step(int[] t, double dt) {
        time += dt;
        double k = any ? 1 - Math.exp(-dt / SLOW) : 1;
        for (int i = 0; i < 3; i++) { one[i] += (t[i] - one[i]) * k; two[i] += (one[i] - two[i]) * k; }
        any = true;
        // Always 60 looks a second, however fast the pictures are.
        int looks = 0;
        for (tick += dt; tick >= TICK; tick -= TICK) { if (++looks > 12) { tick = 0; break; } double[] f = fast[n++ % KEPT]; for (int i = 0; i < 3; i++) f[i] = t[i] - one[i]; }
        if (looks > 0 && n >= SPAN + TO && beats(shaking() ? STILL : SURE)) until = time + HOLD;
        mix += ((shaking() ? 1 : 0) - mix) * (1 - Math.exp(-dt / (shaking() ? .08 : .3)));
        for (int i = 0; i < 3; i++) out[i] = t[i] + (two[i] - t[i]) * mix;
        return out;
    }
    private boolean beats(double need) {
        double now = 0;
        boolean turned = false;
        for (int j = n - SPAN; j < n; j++) for (double v : fast[j % KEPT]) now += v * v;
        if (now < ENOUGH * ENOUGH * SPAN) return false;
        for (int back = FROM; back <= TO; back++) {
            double both = 0, then = 0;
            for (int j = n - SPAN; j < n; j++) { double[] a = fast[j % KEPT], b = fast[(j - back) % KEPT]; for (int i = 0; i < 3; i++) { both += a[i] * b[i]; then += b[i] * b[i]; } }
            double like = 2 * both / (now + then);
            if (like < -need * .8) turned = true; else if (turned && like > need) return true;          // the other way up first, then the same again
        }
        return false;
    }
}
