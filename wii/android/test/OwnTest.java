package ca.grandroid.lean;
import java.util.*;
/** Checks the view through your own eyes in Ducks in a Row: somebody unsteady may be standing in front of a picture as big as a wall. */
public class OwnTest {
    static int n;
    static void ok(boolean b, String s) { n++; if (!b) throw new AssertionError(s); }
    /** Where a place is in the picture: across and up, -1 to 1. */
    static float[] on(float[] m, float x, float y, float z) { float w = m[3] * x + m[7] * y + m[11] * z + m[15]; return new float[] {(m[0] * x + m[4] * y + m[8] * z + m[12]) / w, (m[1] * x + m[5] * y + m[9] * z + m[13]) / w, w}; }
    public static void main(String[] a) {
        SurfArt art = new SurfArt();
        // the eye the shaders work out is the eye the camera has
        for (int feel = 0; feel < 3; feel++) for (int sit = 0; sit < 2; sit++) {
            RideTest.Person p = RideTest.person(.15, .10, .2, .2); Ride g = new Ride(new Balance(null), 7 + feel); g.own = true; g.feel(feel); p.on = false;
            RideTest.run(g, p, 2); if (sit == 1) g.press("right"); g.press("a"); RideTest.run(g, p, 1); p.on = true;
            double dt = 1 / 60.0; float[] was = null, first = null; double slide = 0, jolt = 0, rise = 0, far = 0, last = 0, shake = 0; int ducks = 0, seen = 0, mine = 0;
            for (double t = 0; g.phase != Ride.Phase.REST && t < 260; t += dt) {
                g.step(dt, p.kg(g, dt)); art.picture(g, (float) dt); float[] m = art.view();
                if (first == null) first = m;
                for (int i : new int[] {0, 1, 2, 4, 5, 6, 8, 9, 10}) ok(m[i] == first[i], "the view never tips, turns or zooms");
                if (was != null) {
                    double v = (-m[12] + was[12]) / m[0] / dt, up = (m[15] - was[15]) / -m[7] / dt; slide = Math.max(slide, Math.abs(v)); if (g.phase == Ride.Phase.RIDE && g.t > .2) jolt = Math.max(jolt, Math.abs(v - last) / dt); last = v; rise = Math.max(rise, Math.abs(up));
                    float[] x = on(m, 0, 0, -9000), y = on(was, 0, 0, -9000); shake = Math.max(shake, Math.abs(x[1] - y[1]) * 360);
                }
                was = m;
                boolean owl = false; for (int i = 0; i < art.all; i++) { int k = art.mesh[i]; if (k == Coast.OWL || k == Coast.HAT || k == Coast.WING || k == Coast.BOARD) owl = true; if (k == (sit == 1 ? Coast.CANOE : Coast.SUP)) { mine++; float[] q = on(m, art.model[i][12] - art.model[i][8] * 2, 0, art.model[i][14] - 2); far = Math.max(far, Math.abs(q[0])); } }
                ok(!owl, "no owl in the way");
                for (Ride.Thing q : g.things) if (q.kind == Ride.DUCK && q.got > 1.5 && q.place <= 6) { ducks++; for (int i = 0; i < art.all; i++) if (art.mesh[i] == Coast.DUCK) { float[] at = on(m, art.model[i][12], art.model[i][13], art.model[i][14]); if (Math.abs(at[0]) < .97 && at[1] > -.97 && at[1] < 0) { seen++; break; } } break; }
            }
            ok(g.phase == Ride.Phase.REST, "the ride comes to its end"); ok(mine > 1000, "what you ride is always there"); ok(seen >= ducks * .97, "ducklings stay in view: " + seen + " of " + ducks);
            ok(shake < .02, "the horizon stays level and still: " + shake); ok(slide < 1.6, "slides slowly: " + slide); ok(rise < .75, "no bobbing: " + rise); ok(far < .45, "the front stays near the middle: " + far);
            System.out.printf(Locale.ROOT, "%s %-9s slides at most %.2f a second, change of that %.1f, up or down %.2f, front at most %.0f%% off the middle%n", g.feel.name, sit == 1 ? "sitting" : "standing", slide, jolt, rise, far * 100);
        }
        // standing quite still: the picture stays still but for the water
        RideTest.Person p = RideTest.person(0, .10, .2, .2); Ride g = new Ride(new Balance(null), 3); g.own = true; g.press("a"); g.board = false; art.picture(g, .02f); float[] m = art.view(); for (int i = 0; i < 300; i++) { g.phase = Ride.Phase.START; g.step(1 / 60.0, null); art.picture(g, 1 / 60f); } float[] q = art.view(); for (int i = 0; i < 16; i++) ok(Math.abs(q[i] - m[i]) < .002, "nothing moves by itself");
        // the owl's view is as it was
        g = new Ride(new Balance(null), 3); art.picture(g, .02f); m = art.view(); g.own = true; art.picture(g, .02f); g.own = false; art.picture(g, .02f); ok(Arrays.equals(m, art.view()), "back to the owl, exactly");
        // the choice at the start changes only the view, and OK still begins the ride
        g = new Ride(new Balance(null), 3); g.press("right"); ok(g.sit && g.phase == Ride.Phase.START, "sitting shows at once"); g.press("right"); ok(g.sit, "still sitting"); g.press("a"); ok(g.own && g.sit && g.side == 1 && g.phase == Ride.Phase.START, "own eyes, and back on Sitting"); g.press("a"); ok(g.phase != Ride.Phase.START && g.sit, "begins");
        System.out.println(n + " checks pass");
    }
}
