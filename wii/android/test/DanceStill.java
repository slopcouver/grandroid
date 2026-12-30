package ca.grandroid.lean;
import java.util.Arrays;
/** One still picture for lab/games/LINE-DANCE.md: owls in boots, their backs to you. Prints what kites-check.cjs draws. Not a game. */
public class DanceStill extends Shapes {
    static final int LAND = 0, OWL = 1, LEG = 2, HAT = 3, STOOL = 4, QUAD = 5;
    static final float EY = 2.35f, EZ = 7.6f, DOWN = .11f, TALL = .30f;
    static final float[][] FEATHER = {{1.10f, .88f, .56f}, {.88f, .97f, 1.12f}, {1.12f, 1.06f, .92f}, {1.14f, .76f, .58f}, {1.0f, .84f, .70f}};
    @Override float[] view() {
        float n = .5f, f = 90, z = (f + n) / (n - f), w = 2 * f * n / (n - f), sy = 1 / TALL, sx = sy * H / W, c = (float) Math.cos(DOWN), s = (float) Math.sin(DOWN), ty = -(c * EY - s * EZ), tz = -(s * EY + c * EZ);
        return new float[] {sx, 0, 0, 0, 0, sy * c, z * s, -s, 0, -sy * s, z * c, -c, 0, sy * ty, z * tz + w, -tz};
    }
    @Override String[] shaders() { String[] s = super.shaders(); for (int i = 0; i < s.length; i++) s[i] = s[i].replace("vec3(0.0, 1.7, 11.0)", "vec3(0.0, 2.35, 7.6)").replace("(q.y - 1.5) / 5.7", "(q.y - 4.2) / 3.0"); return s; }
    void slab(float x0, float x1, float y0, float y1, float z0, float z1, float[] c, float g) {
        float[][] n = {{0, 0, 1}, {0, 1, 0}, {1, 0, 0}, {-1, 0, 0}};
        float[][][] q = {{{x0, y0, z1}, {x1, y0, z1}, {x0, y1, z1}, {x1, y1, z1}}, {{x0, y1, z1}, {x1, y1, z1}, {x0, y1, z0}, {x1, y1, z0}}, {{x1, y0, z1}, {x1, y0, z0}, {x1, y1, z1}, {x1, y1, z0}}, {{x0, y0, z0}, {x0, y0, z1}, {x0, y1, z0}, {x0, y1, z1}}};
        for (int i = 0; i < 4; i++) { int a = nv; for (float[] p : q[i]) point(p[0], p[1], p[2], n[i][0], n[i][1], n[i][2], c[0], c[1], c[2], g); tri(a, a + 1, a + 2); tri(a + 2, a + 1, a + 3); }
    }
    DanceStill() {
        super(6, 200);
        begin(LAND);
        for (int i = -13; i < 13; i++) { float k = (i * 37 & 7) * .012f; slab(i * .6f + .012f, i * .6f + .588f, -.2f, 0, -3.4f, 6, new float[] {.60f + k, .43f + k, .29f + k}, 0); }      // the dance floor
        slab(-9, 9, -.3f, -.03f, -3.5f, 6, new float[] {.36f, .24f, .17f}, 0);
        for (int i = -4; i <= 4; i++) slab(i * 1.9f - .08f, i * 1.9f + .08f, 0, 1.15f, -3.5f, -3.34f, new float[] {.93f, .87f, .76f}, 0);
        for (int i = 0; i < 2; i++) slab(-9, 9, .42f + i * .48f, .56f + i * .48f, -3.46f, -3.36f, new float[] {.93f, .87f, .76f}, 0);
        for (int s = -1; s <= 1; s += 2) lathe(new float[] {1, 0, 1, 1}, 9, s * 4.75f, 0, -3.3f, .13f, 5.2f, .13f, 0, new float[] {.62f, .44f, .32f}, 0);
        int cols = 60, rows = 26, base = nv;
        for (int j = 0; j <= rows; j++) for (int i = 0; i <= cols; i++) {
            float z = -3.6f - 50 * (float) Math.pow(j / (double) rows, 1.7), x = (i / (float) cols * 2 - 1) * (9 - z * .9f), e = .3f; float[] c = {.30f, .50f, .24f}; mix(c, new float[] {.62f, .56f, .28f}, .5f + .5f * sin(x * .5 + z * .35)); mix(c, new float[] {.42f, .56f, .50f}, smooth(-14, -45, z));
            point(x, hill(x, z), z, hill(x - e, z) - hill(x + e, z), 2 * e, hill(x, z - e) - hill(x, z + e), c[0], c[1], c[2], 0);
        }
        for (int j = 0; j < rows; j++) for (int i = 0; i < cols; i++) { int a = base + j * (cols + 1) + i, b = a + cols + 1; tri(a, a + 1, b); tri(b, a + 1, b + 1); }
        end(LAND);
        float[] body = {.80f, .76f, .70f}, wing = {.64f, .58f, .52f}, boot = {.62f, .30f, .20f}, trim = {.98f, .82f, .44f};
        begin(OWL);                                        // from behind; its feet are at 0
        lathe(new float[] {0, 0, .24f, .02f, .33f, .14f, .37f, .32f, .355f, .52f, .335f, .68f, .29f, .84f, .17f, .95f, 0, .98f}, 16, 0, 0, 0, 1, 1, .92f, 0, body, -.14f);
        for (int s = -1; s <= 1; s += 2) lathe(new float[] {0, 0, .10f, .10f, .125f, .26f, .09f, .44f, 0, .54f}, 10, s * .335f, .70f, .06f, .8f, 1, 1.25f, (float) Math.PI + s * .30f, wing, -.12f);
        for (int i = -1; i <= 1; i++) lathe(new float[] {0, 0, .07f, .10f, .06f, .26f, 0, .32f}, 8, i * .10f, .24f, .33f, 1, 1, .5f, (float) Math.PI + i * -.25f, wing, -.1f);     // tail
        for (int r = 0; r < 3; r++) for (int i = 0; i < 4 - r % 2; i++) lathe(ball(2), 5, (i - (3 - r % 2) / 2f) * .13f, .40f + r * .12f, .335f - Math.abs(i - (3 - r % 2) / 2f) * .022f - r * .006f, .035f, .022f, .014f, 0, wing, 0);
        lathe(new float[] {.325f, .60f, .345f, .64f, .325f, .69f}, 16, 0, 0, 0, 1, 1, .94f, 0, new float[] {.90f, .32f, .26f}, -.12f);      // neckerchief
        end(OWL);
        begin(LEG);                                        // hangs from the hip at 0
        lathe(new float[] {.062f, -.42f, .07f, .05f}, 8, 0, 0, 0, 1, 1, 1, 0, trim, -.1f);
        lathe(new float[] {.085f, -.46f, .088f, -.36f, .105f, -.20f, .118f, -.17f, .10f, -.17f}, 12, 0, 0, 0, 1, 1, 1, 0, boot, -.1f);
        lathe(new float[] {.119f, -.195f, .122f, -.17f, .10f, -.165f}, 12, 0, 0, 0, 1, 1, 1, 0, trim, -.2f);
        lathe(ball(5), 10, 0, -.44f, -.12f, .085f, .07f, .19f, 0, boot, -.1f);
        slab(-.07f, .07f, -.52f, -.44f, -.02f, .09f, new float[] {.34f, .20f, .16f}, 0);
        end(LEG);
        begin(HAT);
        lathe(new float[] {.10f, .02f, .46f, 0, .47f, .02f, .24f, .05f, .235f, .12f, .20f, .27f, .10f, .30f, 0, .27f}, 20, 0, 0, 0, 1.08f, 1, .92f, 0, new float[] {1, 1, 1}, -.12f);
        lathe(new float[] {.245f, .055f, .243f, .11f}, 20, 0, 0, 0, 1.09f, 1, .94f, 0, new float[] {.45f, .28f, .22f}, 0);
        end(HAT);
        begin(STOOL);
        slab(-.40f, .40f, .40f, .48f, -.32f, .32f, new float[] {.96f, .90f, .80f}, 0);
        for (int s = -1; s <= 1; s += 2) for (int k = -1; k <= 1; k += 2) slab(s * .33f - .045f, s * .33f + .045f, 0, .42f, k * .25f - .045f, k * .25f + .045f, new float[] {.86f, .76f, .62f}, 0);
        end(STOOL);
        begin(QUAD);
        int a = nv; for (int i = 0; i < 4; i++) { float x = i % 2 * 2 - 1, y = i / 2 * 2 - 1; int k = point(x, y, 0, 0, 0, 1, 1, 1, 1, 0); v[k * SIZE + 6] = x; v[k * SIZE + 7] = y; } tri(a, a + 1, a + 2); tri(a + 2, a + 1, a + 3);
        end(QUAD);
    }
    static float hill(float x, float z) { return -.35f + smooth(-6, -40, z) * (1.6f + 1.1f * sin(x * .13 + .6) + .5f * sin(x * .31 + z * .1)); }
    void picture() {
        light(.45f); light[7][0] = 2.6f; light[7][1] = 5.0f; light[7][2] = 1;
        float[][] hat = {{.98f, .88f, .66f}, {.62f, .80f, .96f}, {.97f, .62f, .48f}, {.78f, .90f, .58f}, {.98f, .88f, .66f}};
        for (int i = 0; i < 5; i++) {
            float x = (i - 2) * 1.32f, h = .50f, z = 0; float[] f = FEATHER[i]; boolean sits = i == 4;
            float b = x + (sits ? 0 : .04f), roll = sits ? 0 : -.03f;                                    // count 1: the right foot goes out, the weight follows
            if (sits) add(STOOL, x, 0, .05f, 1, 0, 0, 0, 1, 1, 1);
            add(OWL, b, h, z, 1, roll, 0, 0, f[0], f[1], f[2]);
            add(HAT, b + roll * .9f * -1, h + .83f, z, 1, roll, 0, 0, hat[i][0], hat[i][1], hat[i][2]);
            add(LEG, b - .15f, h + .02f, z - (sits ? .36f : 0), 1, sits ? 0 : -.04f, 0, 0, 1, 1, 1);
            add(LEG, b + .15f, h + .02f, z - (sits ? .36f : 0), 1, sits ? .30f : .46f, 0, 0, 1, 1, 1);
        }
        for (int i = 0; i < 24; i++) { float u = i / 24f, w = (i + 1) / 24f; strip(-4.75f + 9.5f * u, sag(u), -3.2f, -4.75f + 9.5f * w, sag(w), -3.2f, .03f, .03f, 0, 0x5a4638, 0); }
        solid = all;
        for (int i = 1; i < 16; i++) { float u = i / 16f; for (int k = 0; k < 2; k++) add(QUAD, -4.75f + 9.5f * u, sag(u) - .07f, -3.1f, k == 0 ? .12f : .34f, 0, 0, 0, k == 0 ? 1.2f : .22f, k == 0 ? 1.0f : .16f, k == 0 ? .6f : .06f); }
    }
    static float sag(float u) { return 4.05f - .62f * 4 * u * (1 - u); }
    static String r(float[] f, int n) { return OwlsDump.r(f, n); }
    public static void main(String[] z) {
        DanceStill a = new DanceStill(); a.picture(); String[] sh = a.shaders(), k = {"ov", "of", "wf", "fv", "sf", "gf", "ef"}; float[] p = a.points(); StringBuilder s = new StringBuilder("{\"shaders\":{");
        for (int i = 0; i < 7; i++) s.append(i == 0 ? "" : ",").append(OwlsDump.q(k[i])).append(":").append(OwlsDump.q(sh[i]));
        s.append("},\"water\":-1,\"points\":").append(r(p, p.length)).append(",\"corners\":").append(Arrays.toString(a.corners())).append(",\"first\":").append(Arrays.toString(a.first)).append(",\"count\":").append(Arrays.toString(a.count)).append(",\"camera\":").append(r(a.view(), 16)).append(",\"frames\":[{\"time\":0,\"phase\":\"\",\"total\":0,\"counts\":[],\"solid\":").append(a.solid).append(",\"light\":[");
        for (int i = 0; i < 8; i++) s.append(i == 0 ? "" : ",").append(r(a.light[i], 3)); s.append("],\"draws\":[");
        for (int j = 0; j < a.all; j++) s.append(j == 0 ? "" : ",").append("[").append(a.mesh[j]).append(",").append(r(a.model[j], 16)).append(",").append(r(a.tint[j], 3)).append("]");
        System.out.println(s.append("],\"moving\":").append(r(a.moving, a.movingPoints * SIZE)).append("}]}"));
    }
}
