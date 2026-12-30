package ca.grandroid.lean;
import java.util.*;
/** Writes Boots and Feathers' real picture at a few moments, for kites-check.cjs to draw in a browser. */
public class DanceDump {
    static final int MOMENTS = 16;
    private static Dance go(boolean sit, int speed) { Dance g = new Dance(); g.press("a"); g.sit = sit; g.speed = speed; return g; }
    private static Dance at(boolean sit, double count) { Dance g = go(sit, 0); g.press("right"); g.press("a"); for (double b = -1; b < 3 + count; b += .02) g.step(b); return g; }
    static Dance moment(int w) {
        switch (w) {
            case 0: return new Dance();
            case 1: { Dance g = go(false, 0); return g; }
            case 2: return at(false, -1);                  // counting in
            case 3: return at(false, 33);                  // count 1, the second time
            case 4: return at(false, 4);                   // touch
            case 5: return at(false, 6.7);                 // to the left, on the way to 7
            case 6: return at(false, 9);                   // heel
            case 7: return at(false, 15);                  // left toe
            case 8: return at(false, 18);                  // touch and clap
            case 9: return at(false, 26);                  // a held sway
            case 10: return at(true, 1);
            case 11: return at(true, 9);
            case 12: return at(true, 18);
            case 13: { Dance g = at(false, 50); g.press("a"); return g; }
            case 14: { Dance g = go(true, 0); g.press("a"); for (double b = -1; b < 17; b += .02) g.step(b); return g; }
            default: { Dance g = at(false, 1); for (double b = 0; g.run != null; b += .02) g.step(b); return g; }
        }
    }
    static String write(DanceArt art, int from, int to) {
        String[] sh = art.shaders(), k = {"ov", "of", "wf", "fv", "sf", "gf", "ef"}; float[] p = art.points(); StringBuilder s = new StringBuilder("{\"shaders\":{");
        for (int i = 0; i < 7; i++) s.append(i == 0 ? "" : ",").append(OwlsDump.q(k[i])).append(":").append(OwlsDump.q(sh[i]));
        s.append("},\"water\":-1,\"points\":").append(OwlsDump.r(p, p.length)).append(",\"corners\":").append(Arrays.toString(art.corners())).append(",\"first\":").append(Arrays.toString(art.first)).append(",\"count\":").append(Arrays.toString(art.count)).append(",\"camera\":").append(OwlsDump.r(art.view(), 16)).append(",\"frames\":[");
        for (int w = from; w < to; w++) {
            Dance g = moment(w); for (int i = 0; i < 40; i++) art.picture(g, .02f);
            s.append(w == from ? "" : ",").append("{\"time\":0,\"phase\":\"X\",\"total\":0,\"counts\":[],\"solid\":").append(art.solid).append(",\"light\":["); for (int i = 0; i < 8; i++) s.append(i == 0 ? "" : ",").append(OwlsDump.r(art.light[i], 3)); s.append("],\"draws\":[");
            for (int j = 0; j < art.all; j++) s.append(j == 0 ? "" : ",").append("[").append(art.mesh[j]).append(",").append(OwlsDump.r(art.model[j], 16)).append(",").append(OwlsDump.r(art.tint[j], 3)).append("]");
            s.append("],\"moving\":").append(OwlsDump.r(art.moving, art.movingPoints * Shapes.SIZE)).append("}");
        }
        return s.append("]}").toString();
    }
    public static void main(String[] a) { System.out.println(write(new DanceArt(), 0, MOMENTS)); }
}
