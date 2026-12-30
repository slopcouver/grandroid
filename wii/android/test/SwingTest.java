package ca.grandroid.lean;
import ca.grandroid.wii.Pads;
import ca.grandroid.wii.Zero;
import java.util.*;
/** Hold, swing, let go: every case through the real rules, with made-up arms worked out from how an arm moves. java ... SwingTest <test folder> */
public class SwingTest {
    static void ok(boolean b, String s) { if (!b) throw new AssertionError(s); }
    static final double[] TESTER = {-31, -27, -31};
    static double jerk(double a, double b, double x) { x = Math.max(0, Math.min(1, x)); return a + (b - a) * x * x * x * (10 - 15 * x + 6 * x * x); }
    /** What a remote feels in a hand on an arm: r metres from the joint, turned about its length by roll and bent at the wrist. Angles in degrees; 0 hangs down, forward is positive. */
    static List<double[]> arm(Random q, double r, double rest, double back, double front, double tBack, double tFront, double roll, double wrist, double shake, double[] zero) {
        List<double[]> out = new ArrayList<>(); double h = 1 / 400.0, end = 1.6 + tBack + tFront + 1.6; int n = (int) (end / h); double[] th = new double[n + 2]; double p1 = q.nextDouble() * 6, p2 = q.nextDouble() * 6;
        for (int i = 0; i < n + 2; i++) { double t = i * h; th[i] = Math.toRadians(t < 1.6 + tBack ? jerk(rest, -back, (t - 1.6) / tBack) : t < 1.6 + tBack + tFront + .4 ? jerk(-back, front, (t - 1.6 - tBack) / tFront) : jerk(front, rest, (t - 1.6 - tBack - tFront - .4) / 1.1)); }
        for (int i = 1; i <= n; i += 4) {
            double w = (th[i + 1] - th[i - 1]) / (2 * h), al = (th[i + 1] - 2 * th[i] + th[i - 1]) / (h * h), t = th[i], fx = r * (al * Math.cos(t) - w * w * Math.sin(t)) / 9.81, fy = r * (al * Math.sin(t) + w * w * Math.cos(t)) / 9.81 + 1;
            double u = t + Math.toRadians(wrist), y = -fx * Math.sin(u) + fy * Math.cos(u), z = fx * Math.cos(u) + fy * Math.sin(u), k = Math.toRadians(roll), s = i * h;
            double[] v = {z * Math.sin(k), y, z * Math.cos(k)}; for (int c = 0; c < 3; c++) v[c] = Math.max(-500, Math.min(500, Math.round(zero[c] + v[c] * 97 + shake * Math.sin(s * 30 + p1 + c) + q.nextGaussian() * 1.2))); out.add(new double[] {s, v[0], v[1], v[2]});
        }
        return out;
    }
    interface Keys { int at(double t); }                   // 1 A, 2 B, -1 the remote is gone, 4 (added) no movement sensor
    /** One person's game: plays readings with buttons, and says what happened. */
    static final class Play {
        final Owls g = OwlsTest.at(3); final List<String> kept = new ArrayList<>(); final Hand h = new Hand(kept::add); final Pads pads = new Pads(); double carried = -1, rolled = -1, dropped = -1, clock; Random q = new Random(1);
        Play() { h.zeros.put(1, new Zero("-31 -27 -31 97")); for (int i = 0; i < 40; i++) one(new int[] {-31, 66, -31}, 0, .016f); }
        void one(int[] t, int k, float dt) { if (k == -1) pads.remove(1); else { Pads.Pad p = pads.add(1, false); p.keys = ((k & 1) != 0 ? 1 << 8 : 0) | ((k & 2) != 0 ? 1 << 9 : 0); p.tilt = (k & 4) != 0 ? null : t; } h.step(g, pads.all(), dt); if (g.carried && carried < 0) carried = clock; if (carried >= 0 && dropped < 0 && !g.carried) dropped = clock; if (g.phase == Owls.Phase.ROLL && rolled < 0) rolled = clock; g.step(dt, 0); clock += dt; }
        /** Back to aiming, for the same person. */
        void again() { while (g.phase == Owls.Phase.ROLL) g.step(.02f, 0); int w = g.who; while (g.phase != Owls.Phase.AIM) { if (g.phase == Owls.Phase.PASS) g.press("a"); ok(g.phase != Owls.Phase.END, "still playing"); one(new int[] {-31, 66, -31}, 0, .03f); } for (int i = 0; i < 30; i++) one(new int[] {-31, 66, -31}, 0, .02f); carried = rolled = dropped = -1; clock = 0; }
        Play swing(List<double[]> m, Keys k) { clock = 0; int j = 0; for (double end = m.get(m.size() - 1)[0]; clock < end && rolled < 0; ) { while (j + 1 < m.size() && m.get(j + 1)[0] <= clock) j++; double[] v = m.get(j); one(new int[] {(int) v[1], (int) v[2], (int) v[3]}, k.at(clock), .015f + q.nextFloat() * .005f); } return this; }
    }
    /** An ordinary seated swing: size 1 is 75 degrees in all. The hand is at the front at 1.6 + .7 + time. */
    static List<double[]> hand(long seed, double size, double time, double shake, double hz) { List<double[]> m = arm(new Random(seed), .35, 5, 25 * size, 50 * size, .7, time, 0, 0, 0, TESTER); double p = seed; for (double[] v : m) for (int c = 0; c < 3; c++) v[c + 1] = Math.round(v[c + 1] + shake * 97 * Math.sin(v[0] * hz * 2 * Math.PI + p + c)); return m; }
    static Keys hold(double from, double to) { return t -> t > from && t < to ? 1 : 0; }

    public static void main(String[] a) throws Exception {
        // Each case: held from 1.0 s, let go as the hand comes to the front.
        double go = 2.95; String[] name = {"ordinary", "soft", "slow", "hard", "shaking 4 a second", "shaking 7 a second", "B instead of A", "A slips for 0.1 s", "no movement", "sensor lost while holding", "sensor never there"};
        for (int k = 0; k < name.length; k++) {
            List<double[]> m = k == 1 ? hand(k, .35, .8, 0, 0) : k == 2 ? hand(k, 1, 1.8, 0, 0) : k == 3 ? arm(new Random(k), .7, 5, 50, 90, .6, .34, 0, 0, 1, TESTER) : k == 4 ? hand(k, 1, .8, .35, 4) : k == 5 ? hand(k, 1, .8, .35, 7) : k == 8 ? hand(k, 0, .8, .02, 5) : hand(k, 1, .8, 0, 0); double end = k == 2 ? 3.9 : k == 3 ? 2.5 : go; int kk = k;
            Play p = new Play().swing(m, t -> { int d = t > 1 && t < end ? 1 : 0; if (kk == 6) d *= 2; if (kk == 7 && t > 2.5 && t < 2.6) d = 0; if (kk == 9 && t > 2 || kk == 10) d |= 4; return d; });
            System.out.printf("%-26s rolls %.2f s after letting go, speed %.2f%s%n", name[k], p.rolled - (k == 10 ? 1 : end), p.g.speed, p.kept.isEmpty() ? "" : "   " + p.kept.get(0).replaceAll(" \\|.*", ""));
            ok(p.rolled > 0 && (k == 10 ? p.rolled < 1.05 : p.rolled > end + .13 && p.rolled < end + .2), name[k] + ": rolls when let go"); ok(k == 3 ? p.g.speed == .75f && p.g.title().equals("Gently does it") : p.g.speed == 1 && p.g.title().isEmpty(), name[k] + ": a good roll");
            ok(k == 10 || p.kept.size() == 1 && p.kept.get(0).split("\\|")[1].trim().split(" ").length < 34, "kept in short"); ok(k == 8 || k == 10 || p.kept.get(0).contains(k == 4 || k == 5 ? "shaking yes" : "shaking no"), name[k] + ": knows whether it is shaking"); ok(k == 10 || p.kept.get(0).contains(" turn 1 ball 1, "), "says whose");
        }
        // A plain press, and a hold that lasts for minutes.
        { Play p = new Play().swing(hand(1, 0, .8, 0, 0), hold(1, 1.1)); ok(p.rolled > 1.2 && p.rolled < 1.3 && p.g.speed == 1, "a plain press rolls"); }
        { Play p = new Play(); for (int i = 0; i < 60 * 180; i++) p.one(new int[] {-31, 66, -31}, 1, 1 / 60f); ok(p.g.phase == Owls.Phase.AIM && p.g.carried, "held for three minutes, nothing happens"); p.one(new int[] {-31, 66, -31}, 0, .1f); p.one(new int[] {-31, 66, -31}, 0, .1f); ok(p.g.phase == Owls.Phase.ROLL && p.g.speed == 1, "then it rolls"); }
        // The remote goes: a hiccup is forgiven, and otherwise the ball is put down and any press rolls.
        { Play p = new Play().swing(hand(1, 1, .8, 0, 0), t -> t > 1.8 && t < 2.3 ? -1 : t > 1 && t < 2.95 ? 1 : 0); ok(p.rolled > 3 && p.rolled < 3.2, "half a second away"); }
        { Play p = new Play().swing(hand(1, 1, .8, 0, 0), t -> t > 1.8 ? -1 : t > 1 ? 1 : 0); ok(p.g.phase == Owls.Phase.AIM && p.dropped > 2.7 && p.dropped < 2.9, "gone: put down, not rolled " + p.dropped); p.g.press("a"); ok(p.g.phase == Owls.Phase.ROLL, "any remote rolls it then"); }
        // A or B already down when the turn starts, and the other home's turn.
        { Play p = new Play(); p.g.since = 0; p.one(new int[] {0, 0, 97}, 1, .02f); for (int i = 0; i < 99; i++) p.one(new int[] {0, 0, 97}, 1, .02f); ok(!p.g.carried, "the press that said ready doesn't pick it up"); }
        { Play p = new Play(); p.g.away[p.g.who] = true; p.swing(hand(1, 1, .8, 0, 0), hold(1, 2.95)); ok(p.carried < 0 && p.rolled < 0, "never on the other home's turn"); }
        // Small and big, slow and quick: everyone is measured against themselves, so nobody's ball is slower.
        double[] mean = new double[4], own = {.4, 1, 1.5, .5}; for (int w = 0; w < 4; w++) { int n = 0; double lo = 9, hi = 0; for (int s = 0; s < 30; s++) { Play p = new Play(); Random q = new Random(s * 9 + w); for (int b = 0; b < 5; b++) { double time = w == 3 ? 1.4 : .8; p.swing(hand(q.nextInt(999), own[w] * (.85 + .3 * q.nextDouble()), time, w == 3 ? .25 : 0, 5), hold(1, 2.3 + time)); ok(p.rolled > 0, "every one rolls"); mean[w] += p.g.speed; n++; lo = Math.min(lo, p.g.speed); hi = Math.max(hi, p.g.speed); if (b < 4) p.again(); } } mean[w] /= n; System.out.printf("%s swings: speed %.3f on average, %.2f to %.2f%n", new String[] {"small", "ordinary", "big", "small, slow and shaky"}[w], mean[w], lo, hi); ok(Math.abs(mean[w] - 1) < .012, "the same for everyone"); }
        // Swings by steady hands, slow to brisk, are never called shaking; and the tester's strongest so far, 3.5 g, is not too hard.
        { int wrong = 0, n = 0; double top = 0; for (int s = 0; s < 200; s++) { Random q = new Random(s); double time = .35 + q.nextDouble() * 1.2; List<double[]> m = arm(q, .3 + q.nextDouble() * .35, 5, 15 + q.nextInt(35), 25 + q.nextInt(60), .5 + q.nextDouble() * .5, time, q.nextInt(60) - 30, q.nextInt(70), 1, TESTER); Swing w = new Swing(new Zero("-31 -27 -31 97")); boolean y = false; for (int i = 0; i + 1 < m.size(); i += 2) { w.step(new int[] {(int) m.get(i)[1], (int) m.get(i)[2], (int) m.get(i)[3]}, .02); y |= w.shaking(); top = Math.max(top, w.measure().push); } n++; if (y) wrong++; } System.out.printf("%d made-up swings by steady hands: %d called shaking, strongest %.1f g%n", n, wrong, top); ok(wrong <= n / 50, "a swing is not shaking"); ok(Swing.HARD > 3.5 * 1.25, "well clear of an ordinary swing"); }
        // Real shaking wanders in size and speed. Found within a second, at any picture rate, and kept.
        for (double fps : new double[] {30, 50, 60}) { double late = 0, on = 0, all = 0; for (int s = 0; s < 60; s++) { Random q = new Random(s); double hz = 3 + q.nextDouble() * 5, amp = 97 * (.08 + q.nextDouble() * .3), ph = 0, f = 1, z = 1, found = -1; Steady y = new Steady(); for (int i = 0; i < fps * 9; i++) { double t = i / fps; f += ((1 + .12 * q.nextGaussian()) - f) * .1; z += ((1 + .6 * q.nextGaussian()) - z) * .06; ph += f * hz * 2 * Math.PI / fps; double v = t < 3 ? 0 : amp * Math.max(.3, z); y.step(new int[] {(int) Math.round(-31 + v * Math.sin(ph) + q.nextGaussian()), (int) Math.round(66 + .5 * v * Math.sin(ph + .4) + q.nextGaussian()), (int) Math.round(-31 + q.nextGaussian())}, 1 / fps); if (t < 3) ok(!y.shaking(), "still is not shaking"); else { if (y.shaking() && found < 0) found = t - 3; if (t > 4) { all++; if (y.shaking()) on++; } } } late = Math.max(late, found < 0 ? 9 : found); } System.out.printf("wandering shaking at %.0f pictures a second: found after %.2f s at most, then %.0f%% of the time%n", fps, late, 100 * on / all); ok(late < 1.1 && on / all > .97, "finds real shaking"); }
        // Fast shaking is taken out, and ordinary movement is passed on untouched.
        for (double hz : new double[] {.5, 1, 3, 4, 5, 6, 8}) { Steady s = new Steady(); double in = 0, out = 0; for (int i = 0; i < 600; i++) { double v = 17 * Math.sin(i / 60.0 * hz * 2 * Math.PI); double o = s.step(new int[] {(int) Math.round(v), 0, 0}, 1 / 60.0)[0]; if (i > 200) { in = Math.max(in, Math.abs(v)); out = Math.max(out, Math.abs(o)); } } System.out.printf("back and forth %.1f times a second, 10 degrees: %.0f%% gets through%n", hz, 100 * out / in); ok(hz < 2 ? out / in > .97 : out / in < .22, "shaking"); }
        // Hard is never a reward.
        double[] owls = new double[3]; float[] sp = {.95f, 1.05f, .75f}; for (int k = 0; k < 3; k++) { int n = 0; for (long seed = 0; seed < 150; seed++) for (float x = -1.6f; x < 1.7f; x += .2f) { Owls o = OwlsTest.at(seed); o.aim = x; o.roll(sp[k]); while (o.phase == Owls.Phase.ROLL) o.step(1 / 60f, 0); owls[k] += o.last; n++; } owls[k] /= n; } System.out.printf("owls on average: gentlest %.1f, biggest %.1f, too hard %.1f%n", owls[0], owls[1], owls[2]); ok(owls[2] < owls[0] && owls[2] < owls[1] && Math.abs(owls[0] - owls[1]) < .5, "too hard is never better");
        System.out.println("swing checks pass");
    }
}
