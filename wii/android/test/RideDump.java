package ca.grandroid.lean;
import java.util.*;
/** Writes Ducks in a Row's real picture at a few moments, for kites-check.cjs to draw in a browser. */
public class RideDump {
    static final int MOMENTS = 42, OWN = 26;      // from OWN on: through your own eyes
    private static final int[] SAME = {0, 6, 18, 15, 8, 11, 9, 20, 13, 7, 21, 0, 18, 15, 8, 13};      // which of the others each is; from 11 on sitting
    static Ride moment(int w, SurfArt art) {
        boolean own = w >= OWN; int which = w - OWN; if (own) w = SAME[which];
        RideTest.Person p = RideTest.person(.12, .01, .6, .6); boolean sit = w == 10 || w == 4 || own && which > 10;
        Ride g = new Ride(new Balance(null), 5); g.own = own; p.on = false; if (w > 13 && w < 16) g.feel(2); if (w == 16 || w == 17) g.feel(0);
        if (w == 0) { if (sit) g.press("right"); RideTest.run(g, null, 1); if (art != null) for (int k = 0; k < 90; k++) art.picture(g, 1 / 30f); return g; }
        RideTest.run(g, p, 2); if (sit) g.press("right"); g.press("a"); RideTest.run(g, p, 1); if (w == 1 || w == 4) return g; p.on = true;
        double[] at = {0, 0, 0, 0, 0, 0, 5.5, 10.4, 22.2, 26.5, 33.2, 58.3, 75, 0, 0, 0, 0, 0, 24.5, 40.2, 58.5, 100.5, 18.75, 35.6, 45.0, 26.5};
        for (int i = 0; i < 60 * 200; i++) {
            g.step(1 / 60.0, p.kg(g, 1 / 60.0)); if (art != null && i % 2 == 0) art.picture(g, 1 / 30f);
            if (w == 2 && g.phase == Ride.Phase.STILL && g.along > .6 || w == 3 && g.phase == Ride.Phase.LEFT && g.tilt < -.6 || w == 5 && g.phase == Ride.Phase.RIGHT && g.tilt > .6) return g;
            if (g.phase == Ride.Phase.RIDE && (w == 7 || w == 8 || w == 9 || w == 11 || w == 21 || w == 23)) {      // the eagle, the orcas, salmon leaping, the big rock, the orcas again, the second of them
                if (w == 9) { for (Ride.Thing q : g.things) if (q.kind == Ride.SALMON && q.got > .62 && q.got < .8 && g.t > 60) return g; continue; }
                for (Ride.Sight q : g.sights) if (q.what == (w == 7 ? Ride.EAGLE : w == 11 ? Ride.ROCK : Ride.ORCAS) && g.t > (w == 7 ? q.from + 5 : w == 11 ? q.to - 5.6 : w == 8 ? q.from + 1.9 : w == 21 ? q.from + 7.4 : q.from + 3.7)) return g;
                continue;
            }
            if (w > 13 && w < 18 && g.phase == Ride.Phase.RIDE && g.t > 20 && (w % 2 == 0 ? g.turn < -.5 : g.turn > .5)) return g;      // hard in a turn, each way
            if ((w > 5 && w < 13 || w > 17) && g.t >= at[w]) { if (w == 12) { p.on = false; RideTest.run(g, p, 1.5); } return g; }
            if (g.phase == Ride.Phase.REST) { for (int k = 0; k < 300; k++) { g.step(1 / 60.0, p.kg(g, 1 / 60.0)); if (art != null) art.picture(g, 1 / 60f); } return g; }
        }
        throw new AssertionError("never came: " + w);
    }
    static String write(SurfArt art, int from, int to) {
        String[] sh = art.shaders(), k = {"ov", "of", "wf", "fv", "sf", "gf", "ef"}; float[] p = art.points(); StringBuilder s = new StringBuilder("{\"shaders\":{");
        for (int i = 0; i < 7; i++) s.append(i == 0 ? "" : ",").append(OwlsDump.q(k[i])).append(":").append(OwlsDump.q(sh[i]));
        s.append("},\"water\":").append(art.water).append(",\"points\":").append(OwlsDump.r(p, p.length)).append(",\"corners\":").append(Arrays.toString(art.corners())).append(",\"first\":").append(Arrays.toString(art.first)).append(",\"count\":").append(Arrays.toString(art.count)).append(",\"camera\":").append(OwlsDump.r(art.view(), 16)).append(",\"frames\":[");
        for (int w = from; w < to; w++) {
            Ride g = moment(w, art); art.picture(g, .02f);
            s.append(w == from ? "" : ",").append("{\"time\":").append(g.t % 1000 + 3).append(",\"camera\":").append(OwlsDump.r(art.view(), 16)).append(",\"phase\":\"X\",\"total\":0,\"counts\":[],\"solid\":").append(art.solid).append(",\"light\":["); for (int i = 0; i < 8; i++) s.append(i == 0 ? "" : ",").append(OwlsDump.r(art.light[i], 3)); s.append("],\"draws\":[");
            for (int j = 0; j < art.all; j++) s.append(j == 0 ? "" : ",").append("[").append(art.mesh[j]).append(",").append(OwlsDump.r(art.model[j], 16)).append(",").append(OwlsDump.r(art.tint[j], 3)).append("]");
            s.append("],\"moving\":").append(OwlsDump.r(art.moving, art.movingPoints * Shapes.SIZE)).append("}");
        }
        return s.append("]}").toString();
    }
    public static void main(String[] a) { System.out.println(write(new SurfArt(), 0, MOMENTS)); }
}
