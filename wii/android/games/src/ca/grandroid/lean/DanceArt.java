package ca.grandroid.lean;

/**
 * Boots and Feathers' 3D picture: owls on a dark wooden floor at dusk, their backs to you, so their right is your right. The right boot is always
 * yellow and the left always blue. Sitting down, one owl on a stool faces you like a mirror: the yellow boot is still on your right. No Android in here.
 */
final class DanceArt extends Flock {
    static final int LAND = 0, OWL = 1, BOOT = 2, HAT = 3, STOOL = 4, QUAD = 5, WING = 6, FLASH = 7, MESHES = 8;
    static final int RIGHT = 0xffc52e, LEFT = 0x3fb4ff;
    private static final float EY = 2.55f, EZ = 7.7f, DOWN = .135f, TALL = .285f, BIG = 1.16f, APART = 1.36f, STEP = .25f, HIP = .50f, FENCE = 1.12f;
    private static final float[][] FEATHER = {{1.12f, .84f, .50f}, {.86f, .97f, 1.14f}, {1.16f, 1.08f, .94f}, {1.16f, .70f, .50f}, {.80f, .92f, .74f}},
        HATS = {{.96f, .90f, .76f}, {.88f, .24f, .20f}, {.20f, .62f, .66f}, {.96f, .90f, .76f}, {.62f, .34f, .74f}};
    private static final float[][] DUSK = {{.07f, .10f, .30f}, {.86f, .40f, .26f}, {.74f, .60f, .50f}, {.52f, .54f, .74f}, {.30f, .24f, .28f}, {.24f, .22f, .36f}, {1, .62f, .30f}};
    private static final int COLS = 60, ROWS = 24;
    private float idle;

    @Override float[] view() {
        float n = .5f, f = 90, z = (f + n) / (n - f), w = 2 * f * n / (n - f), sy = 1 / TALL, sx = sy * H / W, c = (float) Math.cos(DOWN), s = (float) Math.sin(DOWN), ty = -(c * EY - s * EZ), tz = -(s * EY + c * EZ);
        return new float[] {sx, 0, 0, 0, 0, sy * c, z * s, -s, 0, -sy * s, z * c, -c, 0, sy * ty, z * tz + w, -tz};
    }
    @Override String[] shaders() { String[] s = super.shaders(); for (int i = 0; i < s.length; i++) s[i] = s[i].replace("vec3(0.0, 1.7, 11.0)", "vec3(0.0, 2.55, 7.7)").replace("(q.y - 1.5) / 5.7", "(q.y - 4.0) / 3.2"); return s; }

    private static float hill(float x, float z) { return -.35f + smooth(-6, -40, z) * (1.6f + 1.1f * sin(x * .13 + .6) + .5f * sin(x * .31 + z * .1)); }
    private static float sag(float u) { return 4.35f - .55f * 4 * u * (1 - u); }

    DanceArt() {
        super(MESHES, 160);
        begin(LAND);
        for (int i = -13; i < 13; i++) { float k = (i * 37 & 7) * .008f; slab(i * .6f + .012f, i * .6f + .588f, -.2f, 0, -3.4f, 6, new float[] {.25f + k, .155f + k * .7f, .12f + k * .5f}, 0); }      // the dance floor
        slab(-9, 9, -.3f, -.03f, -3.5f, 6, new float[] {.12f, .08f, .07f}, 0);
        float[] rail = {.40f, .27f, .19f};
        for (int i = -4; i <= 4; i++) slab(i * 1.9f - .08f, i * 1.9f + .08f, 0, FENCE, -3.5f, -3.34f, rail, 0);
        for (int i = 0; i < 2; i++) slab(-9, 9, .42f + i * .56f, .56f + i * .56f, -3.46f, -3.32f, rail, 0);
        for (int s = -1; s <= 1; s += 2) lathe(new float[] {1, 0, 1, 1}, 9, s * 4.9f, 0, -3.3f, .13f, 5.4f, .13f, 0, new float[] {.34f, .22f, .16f}, 0);
        int base = nv;
        for (int j = 0; j <= ROWS; j++) for (int i = 0; i <= COLS; i++) {
            float z = -3.6f - 50 * (float) Math.pow(j / (double) ROWS, 1.7), x = (i / (float) COLS * 2 - 1) * (9 - z * .9f), e = .3f;
            float[] c = {.10f, .22f, .17f}; mix(c, new float[] {.17f, .27f, .17f}, .5f + .5f * sin(x * .5 + z * .35)); mix(c, new float[] {.13f, .20f, .30f}, smooth(-14, -45, z));
            point(x, hill(x, z), z, hill(x - e, z) - hill(x + e, z), 2 * e, hill(x, z - e) - hill(x, z + e), c[0], c[1], c[2], 0);
        }
        for (int j = 0; j < ROWS; j++) for (int i = 0; i < COLS; i++) { int a = base + j * (COLS + 1) + i, b = a + COLS + 1; tri(a, a + 1, b); tri(b, a + 1, b + 1); }
        end(LAND);
        begin(OWL); owlShape(); end(OWL);                  // its back to you, its face away; it sits or stands on 0
        begin(WING); wingShape(); end(WING);               // hangs from the shoulder at 0
        begin(BOOT);                                       // stands on 0, toe pointing away; white, so the tint is its colour
        float[] white = {.92f, .92f, .92f}, sole = {.16f, .12f, .12f};
        lathe(new float[] {.092f, .06f, .095f, .18f, .118f, .36f, .132f, .40f, .11f, .40f}, 12, 0, 0, .02f, 1.08f, 1, 1.08f, 0, white, -.22f);
        lathe(ball(6), 12, 0, .095f, -.10f, .105f, .085f, .22f, 0, white, -.22f);
        slab(-.095f, .095f, 0, .075f, .0f, .12f, sole, 0); slab(-.095f, .095f, 0, .03f, -.28f, 0, sole, 0);
        end(BOOT);
        begin(HAT); hatShape(); end(HAT);
        begin(STOOL);
        slab(-.42f, .42f, .40f, .48f, -.32f, .32f, new float[] {.62f, .44f, .30f}, 0);
        for (int s = -1; s <= 1; s += 2) for (int k = -1; k <= 1; k += 2) slab(s * .35f - .045f, s * .35f + .045f, 0, .42f, k * .25f - .045f, k * .25f + .045f, new float[] {.46f, .31f, .21f}, 0);
        end(STOOL);
        begin(QUAD);
        int a = nv; for (int i = 0; i < 4; i++) { float x = i % 2 * 2 - 1, y = i / 2 * 2 - 1; int k = point(x, y, 0, 0, 0, 1, 1, 1, 1, 0); v[k * SIZE + 6] = x; v[k * SIZE + 7] = y; } tri(a, a + 1, a + 2); tri(a + 2, a + 1, a + 3);
        end(QUAD);
        begin(FLASH);                                      // for the sound check: a plain white square, bright by itself
        slab(-.9f, .9f, -.9f, .9f, -.01f, .01f, new float[] {1, 1, 1}, -1.5f);
        end(FLASH);
    }

    // ---- one picture ----
    /** Where everyone's feet are now: between two lines of Steps. */
    private final float[] fx = new float[2], fz = new float[2], up = new float[2], tip = new float[2];
    private float bx, bz, sway, hands, dip;
    private void pose(Dance g) {
        int c = g.count(), in = g.in();
        boolean still = c < 0 || in > 0 || g.over();
        Steps.Pose was = c < 0 ? Steps.START : g.over() ? Steps.AFTER[c % Steps.COUNTS] : Steps.before(c), now = still ? was : Steps.AFTER[c % Steps.COUNTS];
        float u = still ? 1 : g.move * g.move * (3 - 2 * g.move);
        int foot = still ? -1 : Steps.FOOT[c % Steps.COUNTS];
        for (int f = 0; f < 2; f++) {
            fx[f] = was.x[f] + (now.x[f] - was.x[f]) * u; fz[f] = was.z[f] + (now.z[f] - was.z[f]) * u;
            up[f] = f == foot ? sin(Math.PI * u) * .13f : 0;
            tip[f] = tip(was.how[f]) + (tip(now.how[f]) - tip(was.how[f])) * u;
        }
        bx = side(was) + (side(now) - side(was)) * u; bz = deep(was) + (deep(now) - deep(was)) * u;
        boolean swaying = foot >= 0 && c % Steps.COUNTS >= 0 && Steps.SAY[c % Steps.COUNTS].equals("sway") || !still && Steps.SAY[c % Steps.COUNTS].isEmpty();
        float to = swaying ? now.on == 1 ? 1 : -1 : 0;
        sway += (to - sway) * .12f;
        dip = still ? 0 : .035f * sin(Math.PI * Math.min(1, Math.max(0, (g.beat - Math.floor(g.beat)) * 2.2)));
        hands = !still && Steps.CLAP[c % Steps.COUNTS] ? u : hands * .86f;
        if (c < 0) { tip[1] = .34f * Math.max(0, sin(idle * 3.4)); }                               // waiting: one toe goes up and down, slowly
    }
    private static float tip(int how) { return how == Steps.HEEL ? .62f : how == Steps.TOE ? -.55f : how == Steps.TOUCH ? -.32f : 0; }
    private static float side(Steps.Pose p) { return p.x[p.on] * .68f + p.x[1 - p.on] * .32f; }
    private static float deep(Steps.Pose p) { return p.z[p.on] * .68f + p.z[1 - p.on] * .32f; }

    void picture(Dance g, float dt) {
        all = solid = movingPoints = 0;
        idle += dt;
        light(1, DUSK, DUSK);
        light[7][0] = 2.9f; light[7][1] = 4.35f; light[7][2] = 1;
        pose(g);
        boolean rest = g.phase == Dance.Phase.REST;
        for (int i = 0; i < 5; i++) {
            if (rest) owl(i, (i - 2) * 1.35f, FENCE - .10f, -3.2f, true, true);
            else if (g.sit && i == 2) { add(STOOL, 0, 0, .75f, BIG, 0, 0, 0, 1, 1, 1); owl(i, 0, .48f * BIG, .75f, true, false); }
            else owl(i, (i - 2) * APART - .8f * STEP * BIG, 0, 0, false, false);      // the dance goes two steps to the right and comes back, so they start a little to the left
        }
        for (int i = 0; i < 24; i++) { float u = i / 24f, w = (i + 1) / 24f; strip(-4.9f + 9.8f * u, sag(u), -3.2f, -4.9f + 9.8f * w, sag(w), -3.2f, .03f, .03f, 0, 0x2a2028, 0); }
        solid = all;
        for (int i = 1; i < 16; i++) { float u = i / 16f; for (int k = 0; k < 2; k++) add(QUAD, -4.9f + 9.8f * u, sag(u) - .07f, -3.1f, k == 0 ? .10f : .30f, 0, 0, 0, k == 0 ? 1.2f : .20f, k == 0 ? .95f : .13f, k == 0 ? .5f : .05f); }
    }
    /** seat: how high it sits; 0 is standing. faces: turned to you, like a mirror, so its boots stay on the same side of the screen as yours. */
    private void owl(int i, float x, float seat, float z, boolean faces, boolean rests) {
        float yaw = faces ? (float) Math.PI : 0, way = faces ? 1 : -1, s = BIG, step = STEP * s * (faces ? .72f : 1);
        float sx = rests ? 0 : bx * step, body = seat > 0 ? seat : (HIP - dip) * s, b = x + (seat > 0 ? 0 : sx + sway * .10f), bz = z + (seat > 0 ? 0 : way * this.bz * step * 1.3f);
        float lean = rests ? .05f * sin(idle * 1.1 + i) : sway * .14f + (seat > 0 ? this.bx * .04f : 0), roll = faces ? lean : -lean;      // turned round, the same tip looks the other way
        float[] f = FEATHER[i], h = HATS[i];
        float top = .865f * s;
        add(OWL, b, body, bz, s, roll, yaw, 0, f[0], f[1], f[2]);
        add(HAT, b + sin(lean) * top, body + (float) Math.cos(lean) * top, bz, s, roll, yaw, .10f, h[0], h[1], h[2]);
        float clap = rests ? 0 : hands;
        for (int k = -1; k <= 1; k += 2) {
            float shoulder = k * .325f * s;
            boolean pat = seat > 0;                         // hands up when standing, down to the knees when sitting
            add(WING, b + shoulder + sin(lean) * .68f * s, body + .70f * s, bz + (pat ? way * .10f * clap : 0), s, (faces ? -k : k) * (pat ? .30f - .55f * clap : .30f + 2.35f * clap), yaw, pat ? .55f * clap : 0, f[0], f[1], f[2]);
        }
        for (int k = 0; k < 2; k++) {
            float out = (k * 2 - 1) * .185f * s, bootX, bootY, bootZ, pitch;
            if (rests) { bootX = x + out; bootY = seat - .62f * s + .03f * sin(idle * 1.6 + i + k * 2); bootZ = z + .30f; pitch = 0; }
            else { bootX = x + out + fx[k] * step; bootY = up[k] * s + (tip[k] < 0 ? -tip[k] * .10f * s : 0); bootZ = z + way * fz[k] * step * (seat > 0 ? .8f : 1.3f) + (seat > 0 ? .46f * s : 0); pitch = tip[k]; }
            int c = k == 1 ? RIGHT : LEFT;
            float shaft = .34f * s;                          // the leg goes into the top of the boot, however it is tipped
            strip(b + out * .8f, body + .08f, seat > 0 ? bz + .40f : bz, bootX, bootY + shaft * (float) Math.cos(pitch), bootZ + (float) Math.cos(yaw) * shaft * sin(pitch), .15f * s, .13f * s, 0, 0xd9a94e, .12f);
            add(BOOT, bootX, bootY, bootZ, s, 0, yaw, pitch, (c >> 16) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f);
        }
    }
    /** The sound check: nothing but a white square, on or off. */
    void check(boolean on) {
        all = solid = movingPoints = 0;
        light(1, DUSK, DUSK); light[7][0] = 2.9f; light[7][1] = 4.35f; light[7][2] = 1;
        if (on) add(FLASH, 0, 1.5f, 1.5f, 1, 0, 0, 0, 1, 1, 1);
        solid = all;
    }
}
