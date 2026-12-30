package ca.grandroid.lean;

import java.util.Random;

/**
 * Long Tails' 3D picture: shapes, colours, camera and shaders. No Android in here, so the same picture can be checked in a browser.
 * The game's flat 1280 x 720 world is the upright plane z = 0, and the camera is set so it exactly fills the screen.
 */
final class Art extends Shapes {
    static final int LAND = 0, CLOUD = 1, BOW = 2, WATER = 3, QUAD = 4, KITE = 5, PERSON = 9, MESHES = 13;
    static final float EYE_Y = 1.7f, EYE_Z = 11;

    static float ground(float x, float z) {
        float near = .34f + .11f * sin(.5 * x + 1) + .07f * sin(.8 * x + z * .6), away = Math.abs(x);
        float h = near + (-1.1f - near) * smooth(-6, -10.5f, z);                                    // the meadow slopes into the lake
        h += 2.2f * smooth(9, 26, away) * smooth(-9, -22, z) * (.7f + .3f * sin(x * .5 + z * .3));   // points of land on both sides
        return h + smooth(-37, -66, z) * (6.4f + 2.6f * sin(x * .11 + 1) + 1.7f * sin(x * .27 + 2.2) + .7f * sin(x * .63 + z * .2)) + .9f * smooth(-35, -42, z) * (1 + .5f * sin(x * .4));
    }

    static final int[] KITE_LIGHT = {0xf2694f, 0xf6c445, 0x5fc4e6, 0xb9dd62}, KITE_DARK = {0xb9402e, 0xd08c14, 0x2f86ad, 0x77a02f}, BOW_COLOUR = {0xff7f68, 0xffcf52, 0x8fdcf2, 0xc8ea7e, 0xdf9cf0, 0xffffff};
    private static final float[][] KITE_SHAPE = {{0, .56f, .40f, .10f, 0, -.52f, -.40f, .10f}, {0, .50f, .66f, -.26f, 0, -.40f, -.66f, -.26f},
        {-.26f, .50f, .26f, .50f, .46f, .04f, 0, -.48f, -.46f, .04f}, {-.40f, .40f, 0, .54f, .40f, .40f, .40f, -.24f, 0, -.50f, -.40f, -.24f}};

    Art() {
        super(MESHES, 64);
        water = WATER;
        Random r = new Random(5);
        begin(LAND);
        int cols = 110, rows = 84;
        for (int j = 0; j <= rows; j++) for (int i = 0; i <= cols; i++) {
            float z = 5.5f - 80 * (float) Math.pow(j / (double) rows, 1.8), x = (i / (float) cols * 2 - 1) * (7 + (5.5f - z) * .62f), h = ground(x, z), e = .15f;
            float m = .5f + .25f * sin(x * 1.7 + z) + .25f * sin(x * .6 - z * 1.9);
            float[] c = {.34f + .10f * m, .47f + .08f * m, .22f + .05f * m}, far = {.25f, .37f, .30f}, sand = {.72f, .63f, .47f}, rock = {.62f, .62f, .68f};
            mix(c, far, smooth(-20, -40, z)); mix(c, sand, (1 - smooth(.0f, .22f, h)) * .8f); mix(c, rock, smooth(6.2f, 8.6f, h + m));
            point(x, h, z, ground(x - e, z) - ground(x + e, z), 2 * e, ground(x, z - e) - ground(x, z + e), c[0], c[1], c[2], 0);
        }
        for (int j = 0; j < rows; j++) for (int i = 0; i < cols; i++) { int a = first(LAND, j * (cols + 1) + i), b = a + cols + 1; tri(a, a + 1, b); tri(b, a + 1, b + 1); }
        float[] cone = {1, 0, .55f, .30f, 0, 1}, plain = {1, 0, 0, 1}, trunk = {1, 0, .8f, 1};
        for (int i = 0; i < 330; i++) {                                                               // trees: a few close at the sides, most across the lake
            boolean near = i < 24;
            float z = near ? -4.2f - r.nextFloat() * 3.4f : -20 - r.nextFloat() * 36, half = 6.4f * (11 - z) / 11, x = near ? (i % 2 * 2 - 1) * half * (.80f + r.nextFloat() * .30f) : (r.nextFloat() * 2 - 1) * half * 1.05f, h = ground(x, z);
            if (h < .12f || h > 6.5f) continue;
            float s = near ? 1.5f + r.nextFloat() * .9f : 1.5f + r.nextFloat() * 1.3f, g = r.nextFloat() * .08f;
            int sides = near ? 12 : 8;
            lathe(trunk, 6, x, h - .1f, z, s * .05f, s * .3f, s * .05f, 0, new float[] {.36f, .26f, .19f}, 0);
            for (int k = 0; k < 4; k++) lathe(near ? cone : plain, sides, x, h + s * (.16f + k * .19f), z, s * (.27f - k * .05f), s * (.36f - k * .02f), s * (.27f - k * .05f), 0, new float[] {.13f + g + k * .025f, .30f + g + k * .035f, .20f + g * .5f}, near ? .006f + k * .006f : 0);
        }
        for (int i = 0; i < 2600; i++) {                                                              // grass and small flowers
            float z = 2.4f - r.nextFloat() * 8.2f, x = (r.nextFloat() * 2 - 1) * 6.6f * (11 - z) / 11, h = ground(x, z), s = .10f + r.nextFloat() * .13f, d = .02f + r.nextFloat() * .015f, m = r.nextFloat() * .14f, b = (r.nextFloat() - .5f) * .1f;
            if (h < .15f) continue;
            int a = point(x - d, h - .02f, z, 0, 1, .3f, .30f, .44f, .20f, 0), q = point(x + d, h - .02f, z, 0, 1, .3f, .30f, .44f, .20f, 0);
            tri(a, q, point(x + b, h + s, z, 0, 1, .3f, .50f + m, .64f + m, .30f, .03f));
            if (i % 9 == 0) lathe(ball(2), 5, x + b, h + s, z, .032f, .024f, .032f, 0, rgb(BOW_COLOUR[i / 9 % 6]), .03f);
        }
        end(LAND);
        begin(CLOUD);
        float[][] puff = {{0, 0, 1.5f}, {1.5f, -.15f, 1.1f}, {-1.6f, -.2f, 1.0f}, {.7f, .55f, 1.0f}, {-.7f, .45f, .9f}, {2.6f, -.35f, .7f}, {-2.6f, -.4f, .6f}};
        for (float[] p : puff) lathe(ball(8), 14, p[0], p[1], 0, p[2], p[2] * .58f, p[2] * .7f, 0, new float[] {1, .97f, .95f}, -.30f);
        end(CLOUD);
        begin(BOW);
        float[] loop = new float[18];
        for (int i = 0; i < 9; i++) { double u = i / 8.0; loop[i * 2] = (float) (Math.sin(Math.PI * Math.pow(u, 1.5)) * .17 + .012); loop[i * 2 + 1] = (float) (u * .36); }
        float[] white = {1, 1, 1}, pale = {.8f, .8f, .8f};
        for (int s = -1; s <= 1; s += 2) { lathe(loop, 12, 0, 0, 0, 1, 1, .55f, s * 1.40f, white, -.35f); lathe(new float[] {.02f, 0, .055f, .3f}, 8, s * .02f, -.02f, 0, 1, 1, .3f, (float) Math.PI - s * .42f, pale, -.3f); }
        lathe(ball(6), 10, 0, 0, 0, .075f, .085f, .09f, 0, pale, -.35f);
        end(BOW);
        begin(WATER);
        int a = point(-60, -.12f, -4, 0, 1, 0, 1, 1, 1, 0); point(60, -.12f, -4, 0, 1, 0, 1, 1, 1, 0); point(-60, -.12f, -60, 0, 1, 0, 1, 1, 1, 0); point(60, -.12f, -60, 0, 1, 0, 1, 1, 1, 0);
        tri(a, a + 1, a + 2); tri(a + 2, a + 1, a + 3);
        end(WATER);
        begin(QUAD);
        a = nv;
        for (int i = 0; i < 4; i++) { float x = i % 2 * 2 - 1, y = i / 2 * 2 - 1; int k = point(x, y, 0, 0, 0, 1, 1, 1, 1, 0); v[k * SIZE + 6] = x; v[k * SIZE + 7] = y; }
        tri(a, a + 1, a + 2); tri(a + 2, a + 1, a + 3);
        end(QUAD);
        for (int s = 0; s < 4; s++) { kite(s); person(s); }
    }
    private int first(int mesh, int k) { return k; }                       // the land is built first, so its points start at 0

    /** Curved cloth with a white hem. */
    private void kite(int slot) {
        begin(KITE + slot);
        float[] o = KITE_SHAPE[slot], white = {1, 1, 1}, lightc = rgb(KITE_LIGHT[slot]), dark = rgb(KITE_DARK[slot]);
        int n = o.length / 2;
        float[] rings = {0, .25f, .5f, .7f, .88f, 1.02f, 1.1f};
        for (int e = 0; e < n; e++) for (int k = 0; k < 6; k++) for (int q = 0; q < 6; q++) {
            float ax = o[e * 2], ay = o[e * 2 + 1], bx = o[(e + 1) % n * 2], by = o[(e + 1) % n * 2 + 1];
            float[] c = q >= 5 ? white : ax + bx > .01f ? lightc : ax + bx < -.01f ? dark : (k < 3) == (ax > 0) ? lightc : dark;
            int[] id = new int[4];
            for (int i = 0; i < 4; i++) { float t = rings[q + i / 2], u = (k + i % 2) / 6f, x = (ax + (bx - ax) * u) * t, y = (ay + (by - ay) * u) * t; id[i] = point(x, y, .17f * (1 - t * t), x * 1.1f, y * .7f, 1, c[0], c[1], c[2], -.38f); }
            tri(id[0], id[2], id[1]); tri(id[1], id[2], id[3]);
        }
        end(KITE + slot);
    }

    /** Someone in a warm coat and hat, seen from behind, one arm up holding the string. */
    private void person(int slot) {
        begin(PERSON + slot);
        float[] coat = rgb(KITE_DARK[slot]), hat = rgb(KITE_LIGHT[slot]), trousers = {.22f, .25f, .33f}, skin = rgb(new int[] {0xc98d68, 0xf0c7a4, 0x8d5a3c, 0xe0ab83}[slot]), hair = rgb(new int[] {0x3a2a20, 0xd9d4cc, 0x1e1a18, 0x7a4a2a}[slot]);
        lathe(new float[] {0, 0, .24f, .001f}, 14, 0, .015f, .02f, 1.2f, 1, .7f, 0, new float[] {.16f, .22f, .13f}, 0);
        for (int s = -1; s <= 1; s += 2) lathe(new float[] {.075f, 0, .06f, .1f, .065f, .42f}, 9, s * .085f, 0, 0, 1, 1, 1, 0, trousers, 0);
        lathe(new float[] {0, .34f, .20f, .34f, .195f, .5f, .165f, .68f, .15f, .82f, .07f, .9f, 0, .91f}, 14, 0, 0, 0, 1, 1, .78f, 0, coat, -.1f);
        lathe(ball(8), 12, 0, 1.02f, 0, .125f, .14f, .125f, 0, hair, 0);
        lathe(new float[] {.145f, 1.03f, .15f, 1.07f, .13f, 1.14f, .07f, 1.19f, .0f, 1.2f}, 14, 0, 0, 0, 1, 1, 1, 0, hat, -.15f);
        lathe(ball(5), 8, 0, 1.22f, 0, .04f, .04f, .04f, 0, new float[] {1, 1, 1}, -.2f);
        lathe(new float[] {.055f, 0, .05f, .2f, .04f, .38f}, 8, .14f, .78f, 0, 1, 1, 1, -.42f, coat, -.1f);
        lathe(ball(5), 8, .305f, 1.145f, 0, .042f, .045f, .042f, 0, skin, 0);
        lathe(new float[] {.055f, 0, .05f, .2f, .04f, .36f}, 8, -.14f, .79f, 0, 1, 1, 1, 2.80f, coat, -.1f);
        lathe(ball(5), 8, -.265f, .44f, 0, .042f, .045f, .042f, 0, skin, 0);
        end(PERSON + slot);
    }

    // ---- one picture ----
    private final Kites.Catch[] spark = new Kites.Catch[24];
    private int sparks;

    /** The camera sits at the middle, eye height 1.7, and looks level; the picture is shifted up so there is mostly sky. */
    static float[] camera() {
        float n = 1, f = 140, l = -6.4f / EYE_Z, r = -l, b = -EYE_Y / EYE_Z, t = (7.2f - EYE_Y) / EYE_Z, z = (f + n) / (n - f), w = 2 * f * n / (n - f);
        float sx = 2 * n / (r - l), sy = 2 * n / (t - b), oy = (t + b) / (t - b);
        return new float[] {sx, 0, 0, 0, 0, sy, 0, 0, 0, oy, z, -1, 0, -EYE_Y * sy - EYE_Z * oy, -EYE_Z * z + w, EYE_Z};
    }
    @Override float[] view() { return camera(); }
    static float wx(float x) { return (x - 640) / 100; }
    static float wy(float y) { return (720 - y) / 100; }

    /** Works out everything to draw for this moment. dt is the time since the last picture. */
    void picture(Kites g, float dt) {
        float t = g.time;
        solid = all = movingPoints = 0;
        light(g.phase == Kites.Phase.FLY ? 1 - Math.max(0, g.left) / Kites.ROUND : g.phase == Kites.Phase.END ? 1 : 0);
        for (Kites.Player p : g.players) {
            float x = wx(p.x), y = wy(p.y), roll = Math.max(-.5f, Math.min(.5f, -p.vx / 500)), hx = wx(260 + p.slot * 253) * 12.4f / 11, gy = ground(hx, -1.4f);
            add(KITE + p.slot, x, y, 0, 1.08f, roll, p.vx / 420 + .12f * sin(t * 1.7 + p.slot), -.18f - p.vy / 600 + .08f * sin(t * 2.3 + p.slot), 1, 1, 1);
            float turn = Math.max(-.5f, Math.min(.5f, (hx - x) * .09f));
            add(PERSON + p.slot, hx, gy, -1.4f, 1.12f, .02f * sin(t * 1.1 + p.slot), turn, 0, 1, 1, 1);
            float px = hx + .305f * 1.12f * (float) Math.cos(turn), py = gy + 1.17f * 1.12f, pz = -1.4f, sx = px, sy = py, sz = pz;
            for (int i = 1; i <= 14; i++) {                                    // the string hangs in a slight curve
                float s = i / 14f, nx = sx + (x - sx) * s, ny = sy + (y - sy) * s - .32f * sin(s * Math.PI), nz = sz * (1 - s) - .02f;
                strip(px, py, pz, nx, ny, nz, .016f, .016f, 0, 0xf4efe4, .35f);
                px = nx; py = ny; pz = nz;
            }
            px = x; py = wy(p.y + 40); pz = -.03f;
            for (int i = 0; i < p.nodes; i++) {
                float nx = wx(p.tx[i]), ny = wy(p.ty[i]), ph = t * 3 - i * .55f, nz = -.03f + .08f * sin(ph) * Math.min(1, i / 6f), end = i == p.nodes - 1 ? .02f : .075f;
                strip(px, py, pz, nx, ny, nz, i == 0 ? .04f : .075f, end, sin(ph) * .9f, KITE_LIGHT[p.slot], .3f);
                int j = p.count - 1 - i / 2;
                if (i % 2 == 1 && j >= 0) tailBow(nx, ny, nz + .03f, sin(t * 2 + i) * .5f, BOW_COLOUR[p.bows[Math.min(j, p.bows.length - 1)]]);
                px = nx; py = ny; pz = nz;
            }
        }
        for (Kites.Bow b : g.bows) {
            float s = Math.min(1, b.age * 2) * (1 + .06f * sin(b.t * 2));
            int c = BOW_COLOUR[b.hue];
            add(BOW, wx(b.x), wy(b.y), 0, 1.12f * s, .22f * sin(b.t), .55f * sin(b.t * 1.3), .1f, (c >> 16) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f);
        }
        for (int i = 0; i < 7; i++) {
            float x = ((i * 23.7f + t * .35f) % 128) - 64, s = 1.5f + i * 37 % 5 * .35f;
            add(CLOUD, x, 15.5f + i * 29 % 7 * 1.7f, -52 - i % 3 * 4, s, 0, 0, 0, light[1][0] * .55f + .40f * light[2][0], light[1][1] * .55f + .42f * light[2][1], light[1][2] * .55f + .5f * light[2][2]);
        }
        for (Kites.Catch c : g.caught) { if (sparks == spark.length) sparks--; spark[sparks++] = c; }
        for (int i = sparks - 1; i >= 0; i--) {
            Kites.Catch c = spark[i];
            c.t += dt * 1.3f;
            if (c.t >= 1) { spark[i] = spark[--sparks]; continue; }
            for (int k = 0; k < 10; k++) {
                float a = k * .628f + c.x, d = .2f + c.t * 1.0f, x = wx(c.x) + (float) Math.cos(a) * d, y = wy(c.y) + sin(a) * d - c.t * c.t * .7f, s = .075f * (1 - c.t);
                strip(x, y - s, .1f, x, y, .1f, .001f, s * 1.4f, 0, BOW_COLOUR[c.hue], .9f); strip(x, y, .1f, x, y + s, .1f, s * 1.4f, .001f, 0, BOW_COLOUR[c.hue], .9f);
            }
        }
        solid = all;
        for (Kites.Bow b : g.bows) { float s = Math.min(1, b.age * 2); add(QUAD, wx(b.x), wy(b.y), -.1f, .75f * s + .04f * sin(b.t * 2), 0, 0, 0, .26f, .24f, .19f); }
    }
    private void tailBow(float x, float y, float z, float r, int c) {
        float a = (float) Math.cos(r) * .15f, b = sin(r) * .15f;
        for (int s = -1; s <= 1; s += 2) { strip(x, y, z, x + a * s, y + b * s, z, .02f, .17f, s * .7f, c, .3f); }
    }
}
