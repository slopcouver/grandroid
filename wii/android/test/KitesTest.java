package ca.grandroid.lean;
import ca.grandroid.wii.Zero;
import java.util.*;
/** The same checks as lab/games/kites.test.mjs, on the rules the projector uses. */
public class KitesTest {
    static void ok(boolean b, String s) { if (!b) throw new AssertionError(s); }
    static List<Kites.In> one(int id, boolean a, boolean right, int[] tilt) { Kites.In i = new Kites.In(id); i.a = a; i.right = right; i.tilt = tilt; return new ArrayList<>(List.of(i)); }
    static List<Kites.In> many(int from, int to, boolean a) { List<Kites.In> l = new ArrayList<>(); for (int i = from; i < to; i++) l.addAll(one(i, a, false, null)); return l; }
    /** A reading with the tip up so many degrees, then leaned to the right. */
    static int[] tip(double up, double right) { double u = Math.toRadians(up), r = Math.toRadians(right); return new int[] {(int) Math.round(100 * Math.sin(r)), (int) Math.round(-100 * Math.cos(r) * Math.sin(u)), (int) Math.round(100 * Math.cos(r) * Math.cos(u))}; }
    static Kites flying(Steer.How how, double hold) { Kites g = new Kites(1); g.how = how; g.step(.02f, one(1, true, false, tip(hold, 0))); for (int i = 0; i < 300; i++) g.step(.02f, one(1, false, false, tip(hold, 0))); ok(g.phase == Kites.Phase.JOIN, "nobody is hurried"); for (int i = 0; i < 100; i++) g.step(.02f, one(1, i < 5, false, tip(hold, 0))); ok(g.phase == Kites.Phase.FLY, "flying"); return g; }
    public static void main(String[] x) {
        Art art = new Art();
        for (int n : new int[] {1, 2, 4}) {
            Kites g = new Kites(7); int most = 0, draws = 0, ends = 0; Kites.Phase was = g.phase;
            for (int i = 0; i < 60 * 330; i++) {                                   // several rounds, one after another
                g.step(1 / 60f, g.pretend(n)); art.picture(g, 1 / 60f); most = Math.max(most, art.movingPoints); draws = Math.max(draws, art.all);
                if (g.phase == Kites.Phase.END && was != g.phase) { ends++; ok(g.players.size() == n, "all stay"); int sum = 0; StringBuilder s = new StringBuilder(); for (Kites.Player p : g.players) { sum += p.count; ok(p.count > 5, "everyone catches some"); s.append(p.count).append(' '); } ok(sum == g.total, "total"); System.out.println(n + " players: " + s + "bows"); }
                was = g.phase;
                for (Kites.Player p : g.players) ok(p.x >= 60 && p.x <= 1220 && p.y >= 80 && p.y <= 470 && p.nodes <= 40 && !Float.isNaN(p.tx[p.nodes - 1]), "inside");
            }
            ok(ends >= 3, "rounds repeat"); ok(most < 9000 && draws < art.mesh.length, "room " + most + " " + draws); System.out.println("  most moving points " + most + ", draws " + draws);
        }
        { Kites g = new Kites(1); g.step(.02f, one(3, true, false, null)); float s = g.players.get(0).x; for (int i = 0; i < 60; i++) g.step(.02f, one(3, false, true, null)); ok(g.players.get(0).x > s + 90, "buttons alone"); }
        for (Steer.How how : Steer.How.values()) {
            // Fast shaking of a whole 8 degrees, 3 to 8 times a second: the kite hardly moves once it is noticed, and still goes where the hand goes.
            for (double hz : new double[] {3, 4, 5, 6.5, 8}) { Kites g = flying(how, 0); float lo = 9999, hi = 0; for (int i = 0; i < 400; i++) { double q = 8 * Math.sin(i * .0167 * hz * 2 * Math.PI); g.step(.0167f, one(1, false, false, Kites.grav(q, 10 + q * .6))); if (i > 120) { lo = Math.min(lo, g.players.get(0).x); hi = Math.max(hi, g.players.get(0).x); } } float mid = (lo + hi) / 2; for (int i = 0; i < 120; i++) { double q = 8 * Math.sin(i * .0167 * hz * 2 * Math.PI); g.step(.0167f, one(1, false, false, Kites.grav(25 + q, 10 + q * .6))); } System.out.printf("%s, shaking %.1f a second: the kite wanders %.0f of 1280%n", how, hz, hi - lo); ok(hi - lo < (hz < 4 ? 90 : 60), "shaking"); ok(g.players.get(0).x > mid + 120, "still steers while shaking"); }
            { Kites g = flying(how, 0); float far = 0, s = g.players.get(0).x; for (int i = 0; i < 1500; i++) { double q = i * .02 * 31; g.step(.02f, one(1, false, false, Kites.grav(3 * Math.sin(q), 10 + 3 * Math.cos(q)))); far = Math.max(far, Math.abs(g.players.get(0).x - s)); } ok(far < 60, how + " shaking " + far); System.out.println(how + ": 3 degrees of shaking moves the kite " + Math.round(far)); }
            { Kites g = flying(how, 0); float far = 0, s = g.players.get(0).x; for (int i = 0; i < 200; i++) { g.step(.02f, one(1, false, false, new int[] {i % 2 == 1 ? 300 : -300, -10, 100})); far = Math.max(far, Math.abs(g.players.get(0).x - s)); } ok(far < 330, how + " shaking " + far); }
            // Up is up and right is right, from any hold: flat, tip steeply up, tip steeply down.
            for (int hold : new int[] {0, 70, -70, 85}) for (int way : new int[] {-1, 1}) {
                Kites g = flying(how, hold); Kites.Player p = g.players.get(0); float y = p.y, x0 = p.x;
                for (int i = 0; i < 40; i++) g.step(.02f, one(1, false, false, tip(hold + way * 35, 0))); ok((y - p.y) * way > 90, how + " hold " + hold + " way " + way + " moved " + (y - p.y));
                g = flying(how, hold); p = g.players.get(0); for (int i = 0; i < 40; i++) g.step(.02f, one(1, false, false, tip(hold, way * 35))); ok((p.x - x0) * way > 120, how + " side, hold " + hold + " moved " + (p.x - x0));
            }
        }
        { Kites g = flying(Steer.How.PLACE, 10); Kites.Player p = g.players.get(0); for (int i = 0; i < 50; i++) g.step(.02f, one(1, false, true, tip(10, 0))); float x1 = p.x; ok(x1 > 800, "arrows win " + x1); for (int i = 0; i < 100; i++) g.step(.02f, one(1, false, false, tip(12, 2))); ok(p.x > 780, "and stay " + p.x); for (int i = 0; i < 100; i++) g.step(.02f, one(1, false, false, tip(10, -30))); ok(p.x < 300, "until the hand moves " + p.x); }
        { Kites g = new Kites(1); g.step(.02f, many(0, 5, true)); ok(g.players.size() == 4, "four at most"); for (int i = 0; i < 3000; i++) g.step(.02f, many(0, 5, false)); ok(g.phase == Kites.Phase.JOIN, "waits a whole minute"); for (int i = 0; i < 50; i++) g.step(.02f, many(0, 5, i < 5)); ok(g.phase == Kites.Phase.FLY, "flying"); for (int i = 0; i < 250; i++) g.step(.02f, many(1, 5, false)); ok(g.players.size() == 4, "kept"); for (int i = 0; i < 1000; i++) g.step(.02f, new ArrayList<>()); ok(g.phase == Kites.Phase.JOIN, "empty"); }
        int tris = 0; for (int i = 0; i < Art.MESHES; i++) { ok(art.count[i] > 0, "mesh " + i); tris += i == Art.LAND ? art.count[i] / 3 : 0; }
        System.out.println("land " + tris + ", cloud " + art.count[1] / 3 + ", bow " + art.count[2] / 3 + ", kite " + art.count[5] / 3 + ", person " + art.count[9] / 3 + " triangles; points " + art.points().length / 10);
        for (float f : art.points()) ok(!Float.isNaN(f), "NaN"); System.out.println("kites checks pass");
    }
}
