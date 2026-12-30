package ca.grandroid.lean;
import java.util.*;
/** Writes Follow the Goose's real picture at a few moments, for kites-check.cjs to draw in a browser. */
public class GooseDump {
    static final int MOMENTS = 16;
    /** Somebody who does what is asked, a little late. */
    static final class Player {
        final Goose g; final Balance b; double[] arm = new double[2]; double lean, late = .3; boolean board = true, hands = true, still; double t, beat; int runs;
        Player(Goose g, Balance b) { this.g = g; this.b = b; }
        void step(double dt) {
            t += dt; double[] to = new double[2]; double way = 0;
            if (g.phase == Goose.Phase.RIGHT) to[1] = 1; if (g.phase == Goose.Phase.LEFT) to[0] = 1; if (g.phase == Goose.Phase.BOTH) to[0] = to[1] = 1; if (g.phase == Goose.Phase.LEAN_R) way = 1; if (g.phase == Goose.Phase.LEAN_L) way = -1;
            if (g.phase == Goose.Phase.SONG && !still) for (Goose.Move m : g.moves) if (g.beat > m.at - .5 + late && g.beat < m.at + Math.max(.9, m.hold) + late) { if (m.uses(0)) to[0] = 1; if (m.uses(3)) to[1] = 1; if (m.uses(1)) way = -1; if (m.uses(2)) way = 1; }
            for (int i = 0; i < 2; i++) arm[i] += (to[i] - arm[i]) * Math.min(1, dt / .25);
            lean += (way * .14 - lean) * Math.min(1, dt / .3);
            List<Hands.Sense> s = new ArrayList<>();
            if (hands) for (int i = 0; i < 2; i++) { double a = arm[i] * 2.2; s.add(new Hands.Sense(i == 0 ? Hands.NUNCHUK : 7, .1, Math.sin(a), -Math.cos(a))); }
            double[] kg = board ? new double[] {30 * (1 + lean) / 2, 30 * (1 + lean) / 2, 30 * (1 - lean) / 2, 30 * (1 - lean) / 2} : null;
            if (runs != g.runs) { runs = g.runs; beat = g.begin(); } beat += dt * Song.BPM / 60; g.step(beat, dt, s, kg);
        }
    }
    static Goose moment(int w, GooseArt art) {
        Balance b = new Balance("0 0 0 0"); Goose g = new Goose(b); Player p = new Player(g, b);
        Goose.PLAN = new int[] {Goose.HANDS, Goose.FEET, Goose.CROSS, Goose.ALL};
        if (w == 0) { run(p, 1, art); return g; }
        g.press("a"); if (w == 1) { run(p, 1, art); return g; }
        g.press("a"); double[] at = {0, 0, 0, 0, 3.72, 13.6, 18.2, 34.3, 36.1, 4.0, 62.2, 0, 0, 0, 12.0, 1.4};
        for (int i = 0; i < 60 * 200; i++) {
            if (w == 9) p.still = true;
            p.step(1 / 60.0); if (art != null && i % 2 == 0) art.picture(g, 1 / 30f);
            if (w == 2 && g.phase == Goose.Phase.RIGHT && g.shows(Goose.RH) > .98 && g.hands.coming() > .5) return g;
            if (w == 12 && g.phase == Goose.Phase.LEAN_R && g.level[Goose.RF] > .9 && g.shows(Goose.RF) > .95 || w == 13 && g.phase == Goose.Phase.LEAN_L && g.level[Goose.LF] > .9 && g.shows(Goose.LF) > .95) return g;
            if (w == 3 && g.phase == Goose.Phase.SONG && g.beat > -1.7) return g;
            if (w == 9 && g.phase == Goose.Phase.SONG && g.honk > 0 && g.sinceHonk > .45) return g;
            if (w > 3 && w != 9 && (w < 11 || w > 13) && g.phase == Goose.Phase.SONG && g.beat > at[w]) return g;
            if (g.phase == Goose.Phase.REST) { run(p, 6, art); return g; }
        }
        throw new AssertionError("never came: " + w);
    }
    private static void run(Player p, double s, GooseArt art) { for (int i = 0; i < s * 60; i++) { p.step(1 / 60.0); if (art != null) art.picture(p.g, 1 / 60f); } }
    static String write(GooseArt art, int from, int to) {
        String[] sh = art.shaders(), k = {"ov", "of", "wf", "fv", "sf", "gf", "ef"}; float[] p = art.points(); StringBuilder s = new StringBuilder("{\"shaders\":{");
        for (int i = 0; i < 7; i++) s.append(i == 0 ? "" : ",").append(OwlsDump.q(k[i])).append(":").append(OwlsDump.q(sh[i]));
        s.append("},\"water\":-1,\"points\":").append(OwlsDump.r(p, p.length)).append(",\"corners\":").append(Arrays.toString(art.corners())).append(",\"first\":").append(Arrays.toString(art.first)).append(",\"count\":").append(Arrays.toString(art.count)).append(",\"camera\":").append(OwlsDump.r(art.view(), 16)).append(",\"frames\":[");
        for (int w = from; w < to; w++) {
            Goose g = moment(w, art); art.picture(g, .001f);
            s.append(w == from ? "" : ",").append("{\"time\":").append(w).append(",\"phase\":\"X\",\"total\":0,\"counts\":[],\"solid\":").append(art.solid).append(",\"light\":["); for (int i = 0; i < 8; i++) s.append(i == 0 ? "" : ",").append(OwlsDump.r(art.light[i], 3)); s.append("],\"draws\":[");
            for (int j = 0; j < art.all; j++) s.append(j == 0 ? "" : ",").append("[").append(art.mesh[j]).append(",").append(OwlsDump.r(art.model[j], 16)).append(",").append(OwlsDump.r(art.tint[j], 3)).append("]");
            s.append("],\"moving\":").append(OwlsDump.r(art.moving, art.movingPoints * Shapes.SIZE)).append("}");
        }
        return s.append("]}").toString();
    }
    public static void main(String[] a) { System.out.println(write(new GooseArt(), 0, MOMENTS)); }
}
