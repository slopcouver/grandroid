package ca.grandroid.lean;
import ca.grandroid.wii.Zero;
import java.util.*;
/** Learns the zero from made-up remotes, and checks the three poses. java ... ZeroTest <test folder> */
public class ZeroTest {
    static void ok(boolean b, String s) { if (!b) throw new AssertionError(s); }
    static void feed(Zero z, List<double[]> r, double from, double to) { int j = 0; for (double t = r.get(0)[0]; t < r.get(r.size() - 1)[0]; t += 1 / 60.0) { while (j + 1 < r.size() && r.get(j + 1)[0] <= t) j++; double[] v = r.get(j); if (t >= from && t <= to) z.look(new int[] {(int) v[1], (int) v[2], (int) v[3]}, 1 / 60.0); } }
    static double off(Zero z, double... w) { double s = 0; for (int i = 0; i < 3; i++) s += (z.z[i] - w[i]) * (z.z[i] - w[i]); return Math.sqrt(s); }
    static String say(Zero z) { return String.format("%.0f %.0f %.0f, 1 g = %.0f", z.z[0], z.z[1], z.z[2], z.g); }
    public static void main(String[] a) throws Exception {
        Zero y = new Zero("-31 -27 -31 97");
        // The three poses with the learned zero: flat, then tip up, then tip down, starting from the flat hold.
        for (Steer.How how : new Steer.How[] {Steer.How.PLACE, Steer.How.WIDE}) for (Zero use : new Zero[] {new Zero(), y}) {
            Steer s = new Steer(use); int[] flat = {-31, -21, 66}, up = {-31, -125, -43}, down = {-30, 70, -19};
            for (int i = 0; i < 60; i++) s.settle(flat, 1 / 60.0); s.step(flat, how, 1 / 60.0); double fx = s.x, fy = s.y;
            for (int i = 0; i < 40; i++) s.step(up, how, 1 / 60.0); double u = s.y, ux = s.x; for (int i = 0; i < 40; i++) s.step(down, how, 1 / 60.0);
            System.out.printf("%s flat %.2f %.2f, tip up %.2f %.2f, tip down %.2f %.2f%n", how, fx, fy, ux, u, s.x, s.y);
            ok(Math.abs(fx) < .1 && Math.abs(fy) < .1 && u > .95 && s.y < -.95 && Math.abs(ux) < .45, "three poses");
        }
        Random r = new Random(4); double worst = 0;
        for (int n = 0; n < 200; n++) {                    // other remotes, with small ordinary movements around one hold
            double[] w = {r.nextGaussian() * 20, r.nextGaussian() * 20, r.nextGaussian() * 20}; double g = 96 + r.nextDouble() * 10, hold = r.nextInt(90) - 30; Zero m = new Zero();
            for (int k = 0; k < 14; k++) { double u = Math.toRadians(hold + r.nextInt(80) - 40), s = Math.toRadians(r.nextInt(90) - 45); for (int i = 0; i < 30; i++) m.look(new int[] {(int) Math.round(w[0] + g * Math.sin(s) + r.nextGaussian()), (int) Math.round(w[1] - g * Math.cos(s) * Math.sin(u) + r.nextGaussian()), (int) Math.round(w[2] + g * Math.cos(s) * Math.cos(u) + r.nextGaussian())}, 1 / 60.0); }
            worst = Math.max(worst, off(m, w));
        }
        System.out.printf("200 made-up remotes: worst miss %.1f%n", worst); ok(worst < 14, "made-up remotes");
        System.out.println("zero checks pass");
    }
}
