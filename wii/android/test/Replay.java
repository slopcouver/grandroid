package ca.grandroid.lean;
import java.nio.file.*;
import java.util.*;
/** Plays a recorded hand through the rules, whichever version is on the class path, and says how they behaved. The hand's own angles are worked out separately here. */
public class Replay {
    /** Rows of time, x, y, z from "getevent -lt" or "getevent -t". */
    static List<double[]> read(String f) throws Exception {
        List<double[]> a = new ArrayList<>(); double[] c = {0, 0, 0}; int seen = 0;
        for (String s : Files.readAllLines(Path.of(f))) {
            String[] w = s.replaceAll("[\\[\\]]", " ").trim().split("\\s+"); double t; try { t = Double.parseDouble(w[0]); } catch (RuntimeException e) { continue; }
            for (int i = 1; i < w.length - 1; i++) { int v = List.of("ABS_RX", "ABS_RY", "ABS_RZ").indexOf(w[i]); if (v >= 0) { c[v] = (int) Long.parseLong(w[i + 1], 16); seen |= 1 << v; } }
            boolean end = s.contains("SYN_REPORT");
            if (w.length == 4 && w[1].matches("[0-9a-f]{4}")) { int k = Integer.parseInt(w[1], 16), v = Integer.parseInt(w[2], 16) - 3; end = k == 0; if (k == 3 && v >= 0 && v < 3) { c[v] = (int) Long.parseLong(w[3], 16); seen |= 1 << v; } }      // "getevent -t" without -l
            if (end && seen == 7) a.add(new double[] {t, c[0], c[1], c[2]});
        }
        return a;
    }
    /** The best shift between hand and kite, in milliseconds, and how well they then match. */
    static double[] delay(double[] hand, double[] kite) {
        double best = -1; int at = 0;
        for (int d = 0; d < 60; d++) { double sx = 0, sy = 0, xx = 0, yy = 0, xy = 0; int n = hand.length - 60; for (int i = 0; i < n; i++) { double x = hand[i], y = kite[i + d]; sx += x; sy += y; xx += x * x; yy += y * y; xy += x * y; } double r = (n * xy - sx * sy) / Math.sqrt((n * xx - sx * sx) * (n * yy - sy * sy)); if (r > best) { best = r; at = d; } }
        return new double[] {at * 1000 / 120.0, best};
    }
    public static void main(String[] a) throws Exception {
        List<double[]> rec = read(a[0]); int[] hold = {-31, -21, 66}; double z[] = {-31, -27, -31};
        Kites k = new Kites(1); if (a.length > 1) k.getClass().getDeclaredField("how").set(k, Enum.valueOf((Class) Class.forName("ca.grandroid.lean.Steer$How"), a[1]));
        Kites.In in = new Kites.In(1); in.tilt = hold; in.a = true; List<Kites.In> l = List.of(in); float dt = 1 / 120f; k.step(dt, l); for (int i = 0; k.phase != Kites.Phase.FLY; i++) { in.a = i % 120 > 100; k.step(dt, l); } in.a = false;
        Kites.Player p = k.players.get(0); int n = (int) ((rec.get(rec.size() - 1)[0] - rec.get(0)[0]) * 120), j = 0, edge = 0, ex = 0, ey = 0; double[] hx = new double[n], hy = new double[n], kx = new double[n], ky = new double[n];
        for (int i = 0; i < n; i++) {
            while (j + 1 < rec.size() && rec.get(j + 1)[0] <= rec.get(0)[0] + i * dt) j++;
            double[] r = rec.get(j); in.tilt = new int[] {(int) r[1], (int) r[2], (int) r[3]}; k.step(dt, l);
            double x = r[1] - z[0], y = r[2] - z[1], v = r[3] - z[2];
            hx[i] = Math.max(-45, Math.min(45, Math.toDegrees(Math.atan2(x, Math.hypot(y, v))))); hy[i] = Math.max(-45, Math.min(45, Math.toDegrees(Math.atan2(-y, v)))); kx[i] = p.x; ky[i] = -p.y;
            boolean u = p.x < 63 || p.x > 1217, w = p.y < 83 || p.y > 467; if (u) ex++; if (w) ey++; if (u || w) edge++;
        }
        double[] dx = delay(hx, kx), dy = delay(hy, ky);
        System.out.printf("at an edge %2.0f%% (sides %2.0f%%, top or bottom %2.0f%%)   left/right: %3.0f ms, match %.2f   up/down: %3.0f ms, match %.2f%n", 100.0 * edge / n, 100.0 * ex / n, 100.0 * ey / n, dx[0], dx[1], dy[0], dy[1]);
    }
}
