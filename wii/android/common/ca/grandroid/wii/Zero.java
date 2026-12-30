package ca.grandroid.wii;

import java.util.ArrayList;
import java.util.List;

/**
 * One remote's own zero. The kernel's tilt numbers leave out the remote's calibration, and the tester's reads about 30 low on every axis,
 * which is 20 degrees or more. The remote's memory can't be read by an app here, so this learns it: whenever the remote is held still, the
 * true reading is 1 g long, whichever way it points. A few different poses are enough to work out the zero. Plain Java, checked on the Mac.
 */
public final class Zero {
    private static final int LAST = 24, POSES = 30;        // readings in the window (0.4 s), and poses remembered
    public final double[] z = new double[3];
    public double g = 100;
    private final double[] from = new double[3];           // where to start: 0, or what was learned last time
    private double trust = 30;                             // how far the zero may well be from there
    private final double[][] last = new double[LAST][];
    private int n;
    private double wait;
    private final List<double[]> poses = new ArrayList<>();

    public Zero() { }
    /** From save(). */
    public Zero(String s) {
        try {
            String[] w = s.split(" ");
            double[] a = new double[4];
            for (int i = 0; i < 4; i++) { a[i] = Double.parseDouble(w[i]); if (!(Math.abs(a[i]) < (i < 3 ? 90 : 130))) return; }
            for (int i = 0; i < 3; i++) z[i] = from[i] = a[i];
            g = a[3];
            trust = 12;
        } catch (RuntimeException e) { /* nothing learned yet */ }
    }
    /** Worth remembering only once it has seen enough different poses. */
    public String save() { return poses.size() < 4 && trust > 20 ? null : String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f %.1f", z[0], z[1], z[2], g); }

    /** The mean of the last 0.4 s, or null until there is one. */
    public double[] mean() {
        if (n < LAST) return null;
        double[] m = new double[3];
        for (double[] r : last) for (int i = 0; i < 3; i++) m[i] += r[i] / LAST;
        return m;
    }
    /** How much the last 0.4 s moved about: under 3 is still, a shaky hold is about 5. */
    public double restless() {
        double[] m = mean();
        if (m == null) return 999;
        double s = 0;
        for (double[] r : last) for (int i = 0; i < 3; i++) s += (r[i] - m[i]) * (r[i] - m[i]);
        return Math.sqrt(s / LAST / 3);
    }

    /** Call about 60 times a second with the newest reading. */
    public void look(int[] t, double dt) {
        last[n++ % LAST] = new double[] {t[0], t[1], t[2]};
        if (n == LAST * 1000) n = LAST;
        wait -= dt;
        if (wait > 0 || restless() > 3) return;
        wait = .2;
        double[] m = mean(), near = null;
        double best = .94;                                 // the same pose if within about 20 degrees
        for (double[] p : poses) { double d = dot(p, m) / Math.sqrt(dot(p, p) * dot(m, m)); if (d > best) { best = d; near = p; } }
        if (near == null) { if (poses.size() == POSES) poses.remove(0); poses.add(near = m); }
        else for (int i = 0; i < 3; i++) near[i] += (m[i] - near[i]) * .15;
        solve();
    }
    private double dot(double[] a, double[] b) { double s = 0; for (int i = 0; i < 3; i++) s += (a[i] - z[i]) * (b[i] - z[i]); return s; }

    /** The zero and the length of 1 g that fit every pose best, without straying needlessly from where it started. */
    private void solve() {
        for (int turn = 0; turn < 6; turn++) {
            double[][] a = new double[4][5];
            for (int i = 0; i < 4; i++) { double w = i < 3 ? 1 / (trust * trust) : 1 / 9.0; a[i][i] = w; a[i][4] = w * (i < 3 ? from[i] - z[i] : 100 - g); }
            for (double[] p : poses) {
                double[] j = {z[0] - p[0], z[1] - p[1], z[2] - p[2], -1};
                double d = Math.sqrt(j[0] * j[0] + j[1] * j[1] + j[2] * j[2]);
                if (d < 1) continue;
                for (int i = 0; i < 3; i++) j[i] /= d;
                double miss = d - g, w = 1 / 4.0 / (1 + miss * miss / 100);      // a pose that fits badly was probably moving
                for (int i = 0; i < 4; i++) { for (int k = 0; k < 4; k++) a[i][k] += w * j[i] * j[k]; a[i][4] -= w * j[i] * miss; }
            }
            for (int i = 0; i < 4; i++) for (int k = i + 1; k < 4; k++) { double f = a[k][i] / a[i][i]; for (int c = i; c < 5; c++) a[k][c] -= f * a[i][c]; }
            for (int i = 3; i >= 0; i--) { for (int k = i + 1; k < 4; k++) a[i][4] -= a[i][k] * a[k][4]; a[i][4] /= a[i][i]; }
            for (int i = 0; i < 3; i++) z[i] = Math.max(-80, Math.min(80, z[i] + a[i][4]));
            g = Math.max(85, Math.min(115, g + a[3][4]));
        }
    }
}
