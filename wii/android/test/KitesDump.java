package ca.grandroid.lean;
import java.util.*;
/** Writes the game's real picture at a few moments, for kites-check.cjs to draw in a browser. */
public class KitesDump {
    static String q(String s) { return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""; }
    static String r(float[] f, int n) { StringBuilder s = new StringBuilder("["); for (int i = 0; i < n; i++) s.append(i == 0 ? "" : ",").append(Math.round(f[i] * 1e4) / 1e4); return s.append("]").toString(); }
    public static void main(String[] a) {
        Art art = new Art(); Kites g = new Kites(7); float[] p = art.points();
        StringBuilder s = new StringBuilder("{\"shaders\":{");
        String[][] k = {{"ov", Art.OBJECT_V}, {"of", Art.OBJECT_F}, {"wf", Art.WATER_F}, {"fv", Art.FULL_V}, {"sf", Art.SKY_F}, {"gf", Art.GLOW_F}, {"ef", Art.EFFECT_F}};
        for (int i = 0; i < k.length; i++) s.append(i == 0 ? "" : ",").append(q(k[i][0])).append(":").append(q(k[i][1]));
        s.append("},\"grade\":").append(r(Grade.of(Grade.USUAL), 3)).append(",\"points\":").append(r(p, p.length)).append(",\"corners\":").append(Arrays.toString(art.corners())).append(",\"first\":").append(Arrays.toString(art.first)).append(",\"count\":").append(Arrays.toString(art.count)).append(",\"camera\":").append(r(Art.camera(), 16)).append(",\"frames\":[");
        double[] when = {1.9, 16, 55, 92, 98}; int w = 0;
        for (int i = 0; w < when.length; i++) {
            g.step(1 / 60f, g.pretend(4)); art.picture(g, 1 / 60f);
            if (i / 60.0 < when[w]) continue;
            s.append(w++ == 0 ? "" : ",").append("{\"time\":").append(g.time).append(",\"phase\":\"").append(g.phase).append("\",\"total\":").append(g.total).append(",\"counts\":["); for (Kites.Player y : g.players) s.append(y.slot == 0 ? "" : ",").append(y.count); s.append("],\"light\":["); for (int j = 0; j < 8; j++) s.append(j == 0 ? "" : ",").append(r(art.light[j], 3));
            s.append("],\"solid\":").append(art.solid).append(",\"draws\":["); for (int j = 0; j < art.all; j++) s.append(j == 0 ? "" : ",").append("[").append(art.mesh[j]).append(",").append(r(art.model[j], 16)).append(",").append(r(art.tint[j], 3)).append("]");
            s.append("],\"moving\":").append(r(art.moving, art.movingPoints * Art.SIZE)).append("}");
        }
        System.out.println(s.append("]}"));
    }
}
