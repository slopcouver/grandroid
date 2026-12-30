package ca.grandroid.lean;
import java.util.*;
/** Writes Woolly Owls' real picture at a few moments, for kites-check.cjs to draw in a browser. */
public class OwlsDump {
    static String q(String s) { return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""; }
    static String r(float[] f, int n) { StringBuilder s = new StringBuilder("["); for (int i = 0; i < n; i++) s.append(i == 0 ? "" : ",").append(Math.round(f[i] * 1e4) / 1e4); return s.append("]").toString(); }
    static final int MOMENTS = 8;
    /** The moments worth a look, in order. */
    static boolean now(int w, Owls g) {
        switch (w) {
            case 0: return g.phase == Owls.Phase.PEOPLE && g.people == 4;
            case 1: return g.phase == Owls.Phase.PASS && g.who == 1 && g.since > 1;
            case 2: return g.phase == Owls.Phase.AIM && g.turn == 0 && g.since > .9;
            case 3: return g.phase == Owls.Phase.ROLL && g.last > 2;
            case 4: return g.phase == Owls.Phase.LOOK && g.since > .6;
            case 5: return g.turn == 2 && g.phase == Owls.Phase.ROLL && g.last > 3;
            case 6: return g.turn == 4 && g.phase == Owls.Phase.AIM && g.since > .9;
            default: return g.phase == Owls.Phase.END && g.since > 4;
        }
    }
    static final int SWINGS = 4;
    /** Four more: the strap, the first turn's help, a ball being held, and one that was too hard. */
    static Owls swing(int w) {
        Owls g = new Owls(7); g.press("a"); g.step(.05f, 0); for (int i = 0; i < 40; i++) g.step(.02f, 0); if (w == 0) return g; g.press("a"); for (int i = 0; i < 60; i++) g.step(.02f, 0);
        if (w == 2) { g.carried = true; g.handX = .3f; g.handY = .5f; for (int i = 0; i < 30; i++) g.step(.02f, 0); } else if (w == 3) { g.swing(.75f, true); for (int i = 0; i < 40; i++) g.step(.02f, 0); }
        return g;
    }
    static String start(OwlArt art) {
        String[] sh = art.shaders(); float[] p = art.points();
        StringBuilder s = new StringBuilder("{\"shaders\":{");
        String[][] k = {{"ov", sh[0]}, {"of", sh[1]}, {"wf", sh[2]}, {"fv", sh[3]}, {"sf", sh[4]}, {"gf", sh[5]}, {"ef", sh[6]}};
        for (int i = 0; i < k.length; i++) s.append(i == 0 ? "" : ",").append(q(k[i][0])).append(":").append(q(k[i][1]));
        s.append("},\"water\":-1,\"grade\":").append(r(Grade.of(Grade.USUAL), 3)).append(",\"points\":").append(r(p, p.length)).append(",\"corners\":").append(Arrays.toString(art.corners())).append(",\"first\":").append(Arrays.toString(art.first)).append(",\"count\":").append(Arrays.toString(art.count)).append(",\"camera\":").append(r(art.view(), 16)).append(",\"frames\":[");
        return s.toString();
    }
    static void frame(StringBuilder s, boolean first, Owls g, OwlArt art) {
        s.append(first ? "" : ",").append("{\"time\":").append(g.time).append(",\"phase\":\"").append(g.phase).append("\",\"total\":").append(g.total).append(",\"counts\":["); for (int y = 0; y < g.people; y++) s.append(y == 0 ? "" : ",").append(g.score[y]); s.append("],\"light\":["); for (int j = 0; j < 8; j++) s.append(j == 0 ? "" : ",").append(r(art.light[j], 3));
        s.append("],\"solid\":").append(art.solid).append(",\"draws\":["); for (int j = 0; j < art.all; j++) s.append(j == 0 ? "" : ",").append("[").append(art.mesh[j]).append(",").append(r(art.model[j], 16)).append(",").append(r(art.tint[j], 3)).append("]");
        s.append("],\"moving\":").append(r(art.moving, art.movingPoints * Shapes.SIZE)).append("}");
    }
    public static void main(String[] a) {
        OwlArt art = new OwlArt(); Owls g = new Owls(7); g.pretendPeople = 4;
        StringBuilder s = new StringBuilder(start(art));
        System.err.println("triangles: land, asleep, awake, wing, wool, glow, small " + Arrays.toString(Arrays.stream(art.count).map(n -> n / 3).toArray()));
        int w = 0;
        for (int i = 0; w < MOMENTS; i++) {
            g.step(1 / 60f, g.pretend()); art.picture(g, 1 / 60f);
            if (now(w, g)) frame(s, w++ == 0, g, art);
        }
        for (int i = 0; i < SWINGS; i++) { OwlArt b = new OwlArt(); Owls h = swing(i); for (int k = 0; k < 60; k++) b.picture(h, 1 / 60f); frame(s, false, h, b); }
        System.out.println(s.append("]}"));
    }
}
