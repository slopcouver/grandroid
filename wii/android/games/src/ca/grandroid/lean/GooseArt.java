package ca.grandroid.lean;

/**
 * Follow the Goose's 3D picture: a big Canada goose in a rowing boat faces you like a mirror, and lanes come down the stream from it to a bright line near you.
 * Left is blue and right is yellow, for wings and feet alike. A wing is a hand and a webbed foot is a foot, so colour is never the only clue.
 * What a hand or foot does now always shows in the shape waiting on its line, whether a move is there or not, and the goose's wings do it too. No Android in here.
 */
final class GooseArt extends Flock {
    static final int LAND = 0, BODY = 1, HEAD = 2, BILL = 3, WING_L = 4, WING_R = 5, TIP_L = 6, TIP_R = 7, FOOT = 8, BOAT = 9, NOTE_L = 10, NOTE_R = 11, NOTE_F = 12, FRIEND = 13, QUAD = 14, ASK_L = 15, ASK_R = 16, RING_L = 17, RING_R = 18, RING_F = 19, MESHES = 20;
    static final int RIGHT = DanceArt.RIGHT, LEFT = DanceArt.LEFT;
    private static final float EY = 8, EZ = 9, DOWN = .46f, TALL = .60f;
    static final float LINE = -.6f, SPEED = 2;              // where a move is on its beat, and how far it comes in one
    private final float[] lane = {-1.5f, -.4f, .4f, 1.5f}, open = {1, 0, 0, 1};      // where each lane is, and how far it is open
    private float broad = 3;                               // how wide an open one is
    private static final float FAR = LINE - (float) Goose.SIGHT * SPEED, GZ = -14, BIG = 3.7f, DECK = .95f;
    private static final float[] BLACK = {.055f, .05f, .06f}, BROWN = {.47f, .36f, .27f}, DARK = {.27f, .20f, .16f}, PALE = {.90f, .84f, .74f}, SNOW = {1, .98f, .94f}, GHOST = {.62f, .78f, .84f};
    /** Everything on the lanes steps with the beat: it rests a little on each one and glides to the next, so the beat can be seen. */
    static float step(double beat) { return (float) (beat - .72 * Math.sin(2 * Math.PI * beat) / (2 * Math.PI)); }
    private static float pulse(double beat) { float f = (float) (beat - Math.floor(beat)); return f > .4f ? 0 : (1 - f / .4f) * (1 - f / .4f) * (Math.floorMod((int) Math.floor(beat), 4) == 0 ? 1 : .6f); }
    private float idle, bx, neck, stretch, bill, flap;
    private final float[] ask = new float[2], wing = new float[2], tread = new float[2];

    @Override float[] view() {
        float n = .5f, f = 90, z = (f + n) / (n - f), w = 2 * f * n / (n - f), sy = 1 / TALL, sx = sy * H / W, c = (float) Math.cos(DOWN), s = (float) Math.sin(DOWN), ty = -(c * EY - s * EZ), tz = -(s * EY + c * EZ);
        return new float[] {sx, 0, 0, 0, 0, sy * c, z * s, -s, 0, -sy * s, z * c, -c, 0, sy * ty, z * tz + w, -tz};
    }
    @Override String[] shaders() { String[] s = super.shaders(); for (int i = 0; i < s.length; i++) s[i] = s[i].replace("vec3(0.0, 1.7, 11.0)", "vec3(0.0, 8.0, 9.0)").replace("(q.y - 1.5) / 5.7", "(q.y - 6.2) / 1.0"); return s; }

    GooseArt() {
        super(MESHES, 200);
        begin(LAND); land(); end(LAND);
        begin(BODY);                                       // stands on 0 and faces you
        lathe(new float[] {0, .30f, .20f, .32f, .37f, .46f, .43f, .66f, .40f, .88f, .30f, 1.06f, .18f, 1.20f, .10f, 1.30f}, 20, 0, 0, 0, 1, 1, .86f, 0, BROWN, -.12f);
        lathe(ball(9), 16, 0, .74f, .13f, .31f, .42f, .27f, 0, PALE, -.16f);
        lathe(ball(7), 14, 0, .47f, .13f, .27f, .18f, .24f, 0, SNOW, -.22f);
        for (int r = 0; r < 4; r++) for (int s = -1; s <= 1; s += 2) lathe(ball(3), 7, s * (.335f - r * .012f), .56f + r * .125f, .17f - r * .012f, .055f, .030f, .05f, s * -.35f, r % 2 == 0 ? PALE : new float[] {.68f, .56f, .44f}, 0);
        end(BODY);
        begin(HEAD);
        lathe(ball(9), 16, 0, 0, 0, .165f, .175f, .19f, 0, BLACK, 0);
        for (int s = -1; s <= 1; s += 2) {
            lathe(ball(6), 12, s * .088f, -.055f, .035f, .092f, .115f, .125f, s * .25f, SNOW, -.35f);          // the chin strap
            lathe(ball(5), 10, s * .084f, .080f, .122f, .064f, .070f, .050f, 0, SNOW, -.35f);
            lathe(ball(4), 8, s * .078f, .076f, .163f, .034f, .042f, .024f, 0, BLACK, 0);
            lathe(ball(2), 5, s * .078f + .012f, .092f, .184f, .012f, .012f, .007f, 0, SNOW, -.8f);
        }
        lathe(ball(5), 12, 0, -.135f, .05f, .10f, .05f, .10f, 0, SNOW, -.35f);
        lathe(ball(6), 12, 0, -.012f, .235f, .078f, .046f, .15f, 0, new float[] {.13f, .12f, .14f}, -.12f);
        end(HEAD);
        begin(BILL);                                       // the lower half, turning about the head's middle
        lathe(ball(5), 12, 0, -.055f, .215f, .064f, .026f, .135f, 0, new float[] {.13f, .12f, .14f}, -.12f);
        lathe(ball(4), 10, 0, -.038f, .20f, .046f, .020f, .115f, 0, new float[] {.95f, .40f, .38f}, -.35f);
        end(BILL);
        for (int s = -1; s <= 1; s += 2) {                 // hangs from the shoulder at 0, a little outwards
            begin(s < 0 ? WING_L : WING_R);
            lathe(ball(7), 12, s * .02f, -.27f, 0, .15f, .34f, .11f, s * .06f, BROWN, -.14f);
            for (int i = 0; i < 5; i++) feather(s, i, 0, .72f, .092f, i % 2 == 0 ? DARK : new float[] {.35f, .26f, .20f}, .0f);
            for (int i = 0; i < 4; i++) lathe(ball(4), 8, s * (.10f - i * .055f), -.42f - (i == 1 || i == 2 ? .05f : 0), .085f, .055f, .11f, .03f, (float) Math.PI + s * (.3f - i * .16f), new float[] {.66f, .54f, .42f}, -.1f);
            end(s < 0 ? WING_L : WING_R);
            begin(s < 0 ? TIP_L : TIP_R);
            for (int i = 0; i < 5; i++) feather(s, i, .40f, .82f, .112f, new float[] {.74f, .74f, .74f}, -.16f);
            end(s < 0 ? TIP_L : TIP_R);
            begin(s < 0 ? ASK_L : ASK_R);                  // the same wing, plain and pale, a little larger
            lathe(ball(7), 12, s * .02f, -.27f, 0, .20f, .40f, .03f, s * .06f, GHOST, -.25f);
            for (int i = 0; i < 5; i++) feather(s, i, .1f, .90f, .150f, GHOST, -.25f);
            end(s < 0 ? ASK_L : ASK_R);
        }
        begin(FOOT); plate(WEB, 1, 1, -.05f, 0, new float[] {.05f, .05f, .07f}, 0, .07f); plate(WEB, 1, 1, 0, .08f, new float[] {.74f, .74f, .74f}, -.16f, 0); end(FOOT);
        begin(BOAT); boat(); end(BOAT);
        note(NOTE_L, HAND, -1); note(NOTE_R, HAND, 1); note(NOTE_F, WEB, 1);
        ring(RING_L, HAND, -1); ring(RING_R, HAND, 1); ring(RING_F, WEB, 1);
        begin(FRIEND);                                     // swims to the right, sits on 0
        lathe(ball(7), 12, 0, .20f, 0, .52f, .27f, .27f, 0, BROWN, -.14f);
        lathe(ball(5), 10, .28f, .20f, 0, .25f, .23f, .23f, 0, PALE, -.2f);
        lathe(ball(4), 8, -.46f, .30f, 0, .20f, .10f, .13f, .35f, SNOW, -.2f);
        lathe(new float[] {.085f, 0, .075f, .2f, .066f, .45f, .062f, .60f}, 9, .40f, .26f, 0, 1, 1, 1, -.10f, BLACK, 0);
        lathe(ball(5), 10, .48f, .90f, 0, .13f, .10f, .095f, 0, BLACK, 0);
        lathe(ball(4), 8, .45f, .86f, 0, .055f, .085f, .105f, 0, SNOW, -.35f);
        lathe(ball(3), 8, .63f, .88f, 0, .10f, .035f, .045f, 0, BLACK, 0);
        end(FRIEND);
        begin(QUAD);
        int a = nv; for (int i = 0; i < 4; i++) { float x = i % 2 * 2 - 1, y = i / 2 * 2 - 1; int k = point(x, y, 0, 0, 0, 1, 1, 1, 1, 0); v[k * SIZE + 6] = x; v[k * SIZE + 7] = y; } tri(a, a + 1, a + 2); tri(a + 2, a + 1, a + 3);
        end(QUAD);
    }
    /** One long feather of five, fanned; the part from one length to another. */
    private void feather(int s, int i, float from, float to, float w, float[] c, float g) {
        float a = (-.10f + i * .17f), len = to * (1 - Math.abs(i - 1.6f) * .07f), begin = from * (1 - Math.abs(i - 1.6f) * .07f), mid = (begin + len) / 2 + .0f;
        lathe(ball(5), 9, s * (float) Math.sin(a) * mid, -.42f - (float) Math.cos(a) * mid, i * .012f, w * .82f, (len - begin) / 2, .045f + (g < 0 ? .012f : 0), (float) Math.PI + s * a, c, g);
    }

    // ---- flat shapes: the webbed foot and the wing, both round the middle ----
    private static final float[] WEB = {-.10f, -.52f, .10f, -.52f, .17f, -.22f, .55f, .36f, .47f, .48f, .27f, .36f, .09f, .62f, -.09f, .62f, -.27f, .36f, -.47f, .48f, -.55f, .36f, -.17f, -.22f},
        HAND = {-.16f, -.56f, .16f, -.54f, .58f, -.16f, .56f, -.02f, .40f, .04f, .62f, .26f, .54f, .38f, .34f, .32f, .40f, .58f, .27f, .64f, .15f, .42f, .08f, .66f, -.07f, .64f, -.16f, .30f, -.30f, .02f};
    /** A flat shape with an edge, facing you. */
    private void plate(float[] q, int side, float grow, float z0, float z1, float[] c, float g, float edge) {
        int n = q.length / 2, mid = point(0, 0, z1, 0, 0, 1, c[0], c[1], c[2], g), a = nv;
        for (int i = 0; i < n; i++) { float x = q[i * 2], y = q[i * 2 + 1], l = (float) Math.sqrt(x * x + y * y), k = grow + edge / l; for (int j = 0; j < 2; j++) point(x * side * k, y * k, j == 0 ? z1 : z0, x * side * j, y * j, j == 0 ? 1 : .2f, c[0], c[1], c[2], g); }
        for (int i = 0; i < n; i++) { int p = a + i * 2, r = a + (i + 1) % n * 2; if (side < 0) { int q0 = p; p = r; r = q0; } tri(mid, p, r); tri(p, p + 1, r); tri(r, p + 1, r + 1); }
    }
    /** The place waiting for a move: only its edge, so what comes can be seen through it and fits inside. */
    private void ring(int m, float[] q, int side) {
        begin(m);
        float[] edge = {.24f, .155f, -.005f}; float[][] c = {{.05f, .07f, .14f}, {1.5f, 1.5f, 1.5f}};
        int n = q.length / 2;
        for (int part = 0; part < 2; part++) {
            int a = nv;
            for (int i = 0; i < n; i++) { float x = q[i * 2], y = q[i * 2 + 1], l = (float) Math.sqrt(x * x + y * y); for (int j = 0; j < 2; j++) { float k = 1 + edge[part + j] / l; point(x * side * k, y * k, part * .02f, 0, 0, 1, c[part][0], c[part][1], c[part][2], part == 0 ? 0 : -.40f); } }
            for (int i = 0; i < n; i++) { int p = a + i * 2, r = a + (i + 1) % n * 2; tri(p, p + 1, r); tri(r, p + 1, r + 1); }
        }
        end(m);
    }
    /** A coming move: its colour with a pale edge, and a dark one outside that. */
    private void note(int m, float[] q, int side) {
        begin(m);
        plate(q, side, 1, -.05f, 0, new float[] {.10f, .12f, .20f}, 0, .20f);
        plate(q, side, 1, 0, .05f, new float[] {2.6f, 2.6f, 2.6f}, -.35f, .11f);
        plate(q, side, 1, .05f, .10f, new float[] {.72f, .72f, .72f}, -.20f, 0);
        end(m);
    }
    private void boat() {                                  // its pointed end towards you; its top is flat, so the feet show
        float[] q = {0, 2.9f, .9f, 2.2f, 1.9f, 1.1f, 2.5f, -.3f, 2.5f, -1.8f, 2.0f, -3, -2.0f, -3, -2.5f, -1.8f, -2.5f, -.3f, -1.9f, 1.1f, -.9f, 2.2f};
        int n = q.length / 2;
        float[] red = {.72f, .22f, .17f}, rim = {.97f, .92f, .82f}, plank = {.66f, .47f, .30f};
        for (int part = 0; part < 3; part++) {             // the side, the rim, the top
            float[] c = part == 0 ? red : part == 1 ? rim : plank;
            float y0 = part == 0 ? -.1f : .74f, y1 = part == 0 ? .76f : part == 1 ? .98f : .95f, k0 = part == 0 ? .80f : 1.0f, k1 = part == 0 ? 1 : 1.03f;
            if (part == 2) { int mid = point(0, y1, 0, 0, 1, 0, c[0], c[1], c[2], -.05f), a = nv; for (int i = 0; i < n; i++) point(q[i * 2] * .95f, y1, q[i * 2 + 1] * .95f, 0, 1, 0, c[0], c[1], c[2], -.05f); for (int i = 0; i < n; i++) tri(mid, a + i, a + (i + 1) % n); break; }
            int a = nv;
            for (int i = 0; i < n; i++) for (int j = 0; j < 2; j++) { float k = j == 0 ? k0 : k1; point(q[i * 2] * k, j == 0 ? y0 : y1, q[i * 2 + 1] * k, q[i * 2], .25f, q[i * 2 + 1], c[0], c[1], c[2], part == 1 ? -.15f : -.05f); }
            for (int i = 0; i < n; i++) { int p = a + i * 2, r = a + (i + 1) % n * 2; tri(p, p + 1, r); tri(r, p + 1, r + 1); }
        }
    }
    private static float edge(float z) { return 8.2f + .8f * sin(z * .21 + .5) - smooth(-14, -60, z) * 2; }
    private void land() {
        float[] deep = {.10f, .36f, .50f}, near = {.13f, .44f, .56f}, away = {.45f, .68f, .76f};
        int cols = 10, rows = 26, a = nv;                  // the stream
        for (int j = 0; j <= rows; j++) for (int i = 0; i <= cols; i++) { float z = 8 - 74 * (float) Math.pow(j / (double) rows, 1.6), x = (i / (float) cols * 2 - 1) * (edge(z) + 1.2f); float[] c = near.clone(); mix(c, deep, .5f + .5f * sin(i * 1.3 + j * .9)); mix(c, away, smooth(-6, -50, z)); point(x, 0, z, 0, 1, 0, c[0], c[1], c[2], 0); }
        net(a, cols, rows);
        for (int s = -1; s <= 1; s += 2) {                 // a bank each side, rising to soft hills
            a = nv; cols = 14;
            for (int j = 0; j <= rows; j++) for (int i = 0; i <= cols; i++) {
                float z = 8 - 74 * (float) Math.pow(j / (double) rows, 1.6), u = i / (float) cols, out = edge(z) + u * u * 46, y = hill(u, z, s), e = .02f, dx = (hill(u + e, z, s) - hill(u, z, s)) / ((u + e) * (u + e) * 46 - u * u * 46);
                float[] c = {.42f, .60f, .24f}; mix(c, new float[] {.30f, .50f, .25f}, .5f + .5f * sin(u * 9 + z * .5)); mix(c, new float[] {.78f, .70f, .48f}, 1 - smooth(0, .11f, u)); mix(c, new float[] {.52f, .66f, .56f}, smooth(-14, -60, z));
                point(s * out, y, z, -s * dx, 1, 0, c[0], c[1], c[2], 0);
            }
            net(a, cols, rows);
        }
        java.util.Random r = new java.util.Random(12);
        for (int i = 0; i < 46; i++) {                     // trees: tall dark ones and round light ones
            int s = i % 2 * 2 - 1; float z = -3 - 48 * r.nextFloat(), u = .22f + .45f * r.nextFloat(), x = s * (edge(z) + u * u * 46), y = hill(u, z, s) - .1f, h = 2.2f + 2.4f * r.nextFloat();
            float[] c = i % 3 == 0 ? new float[] {.52f, .66f, .25f} : new float[] {.13f, .36f, .26f}; mix(c, new float[] {.45f, .62f, .56f}, smooth(-14, -60, z));
            if (i % 3 == 0) { lathe(new float[] {.12f, 0, .09f, 1.2f}, 6, x, y, z, 1, 1, 1, 0, new float[] {.42f, .30f, .20f}, 0); lathe(ball(5), 9, x, y + h * .55f + .5f, z, h * .36f, h * .42f, h * .36f, 0, c, -.08f); }
            else for (int k = 0; k < 3; k++) lathe(new float[] {h * (.30f - k * .07f), 0, h * .02f, h * .46f}, 8, x, y + h * (.12f + k * .24f), z, 1, 1, 1, 0, c, 0);
        }
        for (int i = 0; i < 60; i++) {                     // reeds at the edge
            int s = i % 2 * 2 - 1; float z = 1 - 26 * r.nextFloat(), x = s * (edge(z) + .1f + .5f * r.nextFloat()), h = .7f + .7f * r.nextFloat();
            lathe(new float[] {.035f, 0, .012f, h}, 4, x, 0, z, 1, 1, 1, (r.nextFloat() - .5f) * .3f, new float[] {.42f, .56f, .20f}, .02f);
            if (i % 3 == 0) lathe(ball(3), 6, x, h, z, .06f, .17f, .06f, 0, new float[] {.45f, .27f, .15f}, .02f);
        }
    }
    private static float hill(float u, float z, int s) { return -.12f + 7.5f * smooth(.02f, 1.1f, u) * (.55f + .45f * sin(z * .16 + s * 1.4 + u * 3)) + .5f * smooth(0, .15f, u); }
    private void net(int a, int cols, int rows) { for (int j = 0; j < rows; j++) for (int i = 0; i < cols; i++) { int p = a + j * (cols + 1) + i, q = p + cols + 1; tri(p, p + 1, q); tri(q, p + 1, q + 1); } }

    // ---- one picture ----
    /** Flat on the water, from one z to another. */
    private void lay(float x, float w, float z0, float z1, float y, int c, float glow) { put(x - w, y, z0, 0, 1, c, glow); put(x + w, y, z0, 0, 1, c, glow); put(x - w, y, z1, 0, 1, c, glow); put(x + w, y, z0, 0, 1, c, glow); put(x + w, y, z1, 0, 1, c, glow); put(x - w, y, z1, 0, 1, c, glow); }
    private static int blend(int a, int b, float t) { int c = 0; for (int k = 0; k < 24; k += 8) c |= Math.round((a >> k & 255) + ((b >> k & 255) - (a >> k & 255)) * Math.max(0, Math.min(1, t))) << k; return c; }
    private static float r(int c) { return (c >> 16 & 255) / 255f; }
    private static float gr(int c) { return (c >> 8 & 255) / 255f; }
    private static float b(int c) { return (c & 255) / 255f; }

    void picture(Goose g, float dt) {
        all = solid = movingPoints = 0;
        idle += dt;
        light(.12f);
        light[7][0] = 4.6f; light[7][1] = 6.7f; light[7][2] = 1;
        boolean song = g.phase == Goose.Phase.SONG, lanes = song || g.phase == Goose.Phase.DOWN || g.phase == Goose.Phase.RIGHT || g.phase == Goose.Phase.LEFT || g.phase == Goose.Phase.BOTH || g.phase == Goose.Phase.LEAN_R || g.phase == Goose.Phase.LEAN_L;
        double beat = song ? step(g.beat) : idle * .8;
        for (int i = 0; i < 26; i++) {                     // light on the water, coming with the song
            float z = FAR - 14 + (float) (((i * 5.7 + beat * SPEED) % 32 + 32) % 32), x = (i * 37 % 29 / 29f * 2 - 1) * 7.4f;
            if (Math.abs(x) < 4.1f && lanes && z > FAR - 1) continue;
            lay(x, .35f + i % 3 * .2f, z, z - .10f, .03f, 0xbfe6ee, .25f);
        }
        if (lanes) { spread(g, dt); lanes(g); }
        goose(g, dt);
        int friends = Math.min(6, g.landed / 2);
        for (int i = 0; i < friends; i++) { int s = i % 2 * 2 - 1; float z = -2.5f - i * 2.1f, x = s * (5.9f + i % 3 * .45f); add(FRIEND, x, .03f * sin(idle * 1.7 + i) - .04f, z, 1.35f, .03f * sin(idle * 1.3 + i * 2), s > 0 ? (float) Math.PI + .5f : -.5f, 0, 1, 1, 1); }
        if (g.phase == Goose.Phase.REST) flock();
        solid = all;
        if (lanes) for (int l = 0; l < 4; l++) if (g.here[l] && open[l] > .5f && g.level[l] > .25f) glow(lane[l], .6f, LINE, .70f * broad, l < 2 ? LEFT : RIGHT, Math.min(1, g.level[l]) * .34f);
        for (Goose.Move m : g.moves) if (m.landed && m.since < (m.near ? 1.6 : 1.1)) for (int l = 0; l < 4; l++) if (m.uses(l)) {      // it opens into light
            float u = (float) (m.since / (m.near ? 1.6 : 1.1)); glow(lane[l], .6f + u * .8f, LINE, 1.2f + u * 2.2f, l < 2 ? LEFT : RIGHT, .85f * (1 - u));
            for (int k = 0; k < (m.near ? 14 : 7); k++) { float a = k * (m.near ? .45f : .9f) + l, d = .5f + 2.1f * u; glow(lane[l] + d * sin(a + 1.57), .7f + Math.abs(d * sin(a)) + u * .6f, LINE, m.near ? .34f : .22f, m.near && k % 2 == 0 ? 0xffd45a : 0xfff2c0, 1 - u); }
        }
    }
    private void glow(float x, float y, float z, float s, int c, float a) { add(QUAD, x, y, z, s, 0, 0, -DOWN, r(c) * a, gr(c) * a, b(c) * a); }

    /** Lanes open and fold slowly, always in the middle: two wide ones for two hands, four when the feet come in. */
    private void spread(Goose g, float dt) {
        float sum = 0, want = 0;
        for (int l = 0; l < 4; l++) { float to = g.open(l) ? 1 : 0; want += to; open[l] += (to - open[l]) * (1 - (float) Math.exp(-dt / .45f)); if (Math.abs(to - open[l]) < .004f) open[l] = to; sum += open[l]; }
        broad += ((want > 2 ? 2 : 3) - broad) * (1 - (float) Math.exp(-dt / .45f));
        float x = -sum * broad / 2;
        for (int l = 0; l < 4; l++) { lane[l] = x + open[l] * broad / 2; x += open[l] * broad; }
    }
    private float size() { return .55f + .225f * broad; }
    private void lanes(Goose g) {
        boolean song = g.phase == Goose.Phase.SONG;
        float now = song ? step(g.beat) : 0, beat = song ? pulse(g.beat) : 0, near = LINE + 2.1f;
        for (int l = 0; l < 4; l++) {
            int c = l < 2 ? LEFT : RIGHT, dull = g.here[l] ? blend(0x0c2138, c, .30f) : 0x33485a;
            if (open[l] < .04f) continue;
            float x = lane[l], HALF = .46f * broad * open[l], big = size() * open[l], on = g.here[l] ? Math.min(1, g.level[l]) : 0;
            lay(x, HALF, FAR - .3f, near, .05f, dull, .50f);
            for (int s = -1; s <= 1; s += 2) lay(x + s * (HALF - .03f), .035f, FAR - .3f, near, .09f, g.here[l] ? blend(0x4c6880, c, .55f) : 0x44545f, .5f);
            if (song) for (int b = (int) Math.ceil(g.beat - 1); b <= g.beat + Goose.SIGHT; b++) {      // a line for each beat comes down with the shapes, the first of four the strongest
                float z = LINE - (b - now) * SPEED; if (z > near || z < FAR) continue;
                boolean one = Math.floorMod(b, 4) == 0; float w = (one ? .075f : .035f) * smooth(FAR, FAR + 1.5f, z);
                lay(x, HALF - .06f, z - w, z + w, .11f, blend(dull, 0xe9f3f7, one ? .62f : .34f), .45f);
            }
            float w = .07f + .07f * beat + .05f * on;                                                       // the line to reach: thin and bright, and it beats
            lay(x, HALF, LINE - w, LINE + w, .13f, blend(0xf4fbff, c, .55f * on), .75f);
            if (g.here[l]) {
                float s = FIT * (1 + .09f * beat) * big, fill = smooth(.04f, .9f, on); int rest = blend(c, 0xf4fbff, .55f);
                add(mark(l) + RING_L - NOTE_L, x, .62f, LINE, s, 0, 0, -.80f, r(rest), gr(rest), b(rest));
                if (fill > 0) add(mark(l), x, .60f, LINE - .02f, s * (.35f + .65f * fill), 0, 0, -.80f, r(c), gr(c), b(c));
            }       // yours: it lights with you, and beats
        }
        for (Goose.Move m : g.moves) coming(g, m, m.at, m.hold);
    }
    private static final float FIT = 1.16f;                // a coming shape and the one waiting for it are the same size, so one fits onto the other
    private static int mark(int l) { return l == Goose.LH ? NOTE_L : l == Goose.RH ? NOTE_R : NOTE_F; }
    private void coming(Goose g, Goose.Move m, double at, double hold) {
        float ahead = (float) (at - g.beat), z = LINE - ((float) at - step(g.beat)) * SPEED, in = smooth((float) Goose.SIGHT, (float) Goose.SIGHT - .5f, ahead);
        if (in <= 0 || m.gone) return;
        boolean held = m.landed && hold > 0 && ahead <= 0 && -ahead < hold;
        float beat = pulse(g.beat);
        for (int l = 0, first = -1; l < 4; l++) if (m.uses(l) && open[l] > .04f) {
            int c = l < 2 ? LEFT : RIGHT;
            if (m.over && !m.landed) c = blend(c, 0x5d7484, .6f);
            if (hold > 0 && !(m.over && !m.landed)) {
                float tail = Math.max(FAR - .2f, z - (float) hold * SPEED), head = Math.min(z, LINE), w = .16f * broad;
                if (tail < head) { lay(lane[l], w + .10f, tail, head, .15f, 0xf4fbff, .4f); lay(lane[l], w, tail + .06f, head, .18f, c, held ? 1f : .55f); }
            }
            float y = .62f, zz = Math.min(z, LINE + .02f), s = FIT * in * size();      // on its beat it fits, and waits there for you
            if (first >= 0 && !m.over) { float x0 = lane[first], x1 = lane[l]; strip(x0, .55f, zz - .30f, x1, .55f, zz - .30f, .46f, .46f, 0, 0xffffff, .5f); strip(x0, .55f, zz - .28f, x1, .55f, zz - .28f, .24f, .24f, 0, 0x16304a, .1f); }      // joined: both at once
            first = l;
            if (m.landed) {                                // it slips into place, wherever it was, and opens into light
                float u = (float) m.since / .16f; if (u >= 1) continue;
                add(mark(l), lane[l], y, zz + (LINE - zz) * u, s * open[l] * (1 + .10f * u), 0, 0, -.80f, r(c), gr(c), b(c)); continue;
            }
            if (!m.over && ahead <= 0) s *= 1 + .09f * beat;
            float u = m.over ? (float) m.since : 0, out = l == Goose.LH ? -1 : l == Goose.RH ? 1 : 0, shrink = 1 - .35f * Math.min(1, u);
            if (u > 1.5f) continue;
            // missed: it slides off to its own side, or for a foot on towards you, and goes down in the water
            add(mark(l), lane[l] + out * broad * .95f * smooth(0, .9f, u), y + .08f * smooth(0, .3f, u) - 1.9f * smooth(.35f, 1.4f, u), zz + (out == 0 ? 3.2f * smooth(0, .8f, u) : 1.6f * smooth(0, .9f, u)), s * open[l] * shrink, 0, 0, -.80f, r(c), gr(c), b(c));
        }
    }

    // ---- the goose ----
    private void goose(Goose g, float dt) {
        float left = g.shows(Goose.LH), right = g.shows(Goose.RH), lf = g.shows(Goose.LF), rf = g.shows(Goose.RF), k = 1 - (float) Math.exp(-dt / .012f), beat = g.phase == Goose.Phase.SONG ? pulse(g.beat) : 0;
        boolean honk = g.sinceHonk < .75, glad = g.sinceCheer < 1.0;
        wing[0] += (left - wing[0]) * k; wing[1] += (right - wing[1]) * k; tread[0] += (lf - tread[0]) * k; tread[1] += (rf - tread[1]) * k;
        flap = glad ? sin(g.sinceCheer * Math.PI * 6) * (1 - (float) g.sinceCheer) : flap * .8f;
        float to = tread[1] - tread[0];
        bx += (to - bx) * k; neck += (to - neck) * k;
        for (int i = 0; i < 2; i++) { int l = i == 0 ? Goose.LH : Goose.RH; ask[i] = g.phase == Goose.Phase.SONG && g.here[l] ? g.asks(l) : 0; }
        stretch += ((honk ? 1 : 0) - stretch) * (1 - (float) Math.exp(-dt / .07f));
        bill += ((honk || glad && g.sinceCheer < .55 ? 1 : 0) - bill) * (1 - (float) Math.exp(-dt / .04f));
        float s = BIG, bob = .015f * sin(idle * 2.1), roll = .012f * sin(idle * .9), hop = Math.abs(flap) * .06f, deck = DECK + .05f * sin(idle * 1.1);
        add(BOAT, 0, deck - DECK, GZ, 1.22f, roll, 0, 0, 1, 1, 1);
        float x = bx * .20f * s, y = deck + (bob + hop) * s, lean = -bx * .10f;      // leaning to the side it stands on
        add(BODY, x, y, GZ, s, lean, 0, stretch * .10f, 1, 1, 1);
        for (int i = 0; i < 2; i++) {
            int side = i * 2 - 1, c = i == 0 ? LEFT : RIGHT;
            float up = tread[1 - i], fx = side * .33f * s, fy = deck + .10f + up * .17f * s, fz = GZ + .30f * s;        // the other foot lifts when the weight goes over here
            strip(x + side * .17f * s, y + .42f * s, GZ + .10f * s, fx, fy + .05f, fz - .1f, .115f * s, .085f * s, 0, 0x17151a, .05f);
            add(FOOT, fx, fy + .04f * s, fz, s * (.56f + .10f * tread[i]), 0, side * .16f, -.72f, r(c), gr(c), b(c));
            float a = .20f + 2.42f * wing[i] + (flap < 0 ? 0 : flap * 1.0f) + .03f * sin(idle * 1.8 + i), sx = x + side * .36f * s - sin(lean) * .98f * s, sy = y + .98f * s;
            if (ask[i] > .04f) add(i == 0 ? ASK_L : ASK_R, sx, sy + .02f * s, GZ - .16f * s, s * 1.10f, side * (.20f + 2.42f * ask[i]), 0, 0, 1, 1, 1);
            add(i == 0 ? WING_L : WING_R, sx, sy, GZ + .16f * s, s * 1.08f, side * a, 0, 0, 1, 1, 1);
            add(i == 0 ? TIP_L : TIP_R, sx, sy, GZ + .16f * s, s * 1.08f, side * a, 0, 0, r(c), gr(c), b(c));
        }
        // the neck: from between the shoulders, up and over to where the head is. It leans well out to the side the weight goes, and comes at you for a honk
        float ax = x - sin(lean) * 1.18f * s, ay = y + 1.16f * s, az = GZ + .08f * s, hx = ax + (neck * .46f + .03f * sin(idle * .8)) * s, hy = y + (1.98f - Math.abs(neck) * .10f - stretch * .30f) * s, hz = GZ + (.16f + stretch * .75f) * s;
        float mx = ax + neck * .04f * s, my = hy - .16f * s, mz = GZ + (.02f - stretch * .05f) * s, px = ax, py = ay, pz = az;
        for (int i = 1; i <= 12; i++) {
            float u = i / 12f, q = 1 - u, nx = q * q * ax + 2 * q * u * mx + u * u * hx, ny = q * q * ay + 2 * q * u * my + u * u * hy, nz = q * q * az + 2 * q * u * mz + u * u * hz, w0 = (.25f - .10f * Math.min(1, (i - 1) / 8f)) * s, w1 = (.25f - .10f * Math.min(1, i / 8f)) * s;
            strip(px, py - .02f * s, pz, nx, ny, nz, w0, w1, 0, 0x100f13, 0);
            strip(px - w0 * .16f, py - .02f * s, pz + .02f, nx - w1 * .16f, ny, nz + .02f, w0 * .22f, w1 * .22f, 0, 0x34323c, .1f);
            px = nx; py = ny; pz = nz;
        }
        float yaw = neck * .75f + (1 - stretch) * (.30f * sin(idle * .5)) * (1 - Math.abs(neck)), tilt = stretch * .38f - neck * .12f, nod = .10f + .05f * beat + stretch * .05f - (glad ? .25f : 0);
        add(HEAD, hx, hy, hz, s * 1.18f, tilt, yaw, nod, 1, 1, 1);
        add(BILL, hx, hy, hz, s * 1.18f, tilt, yaw, nod + bill * .55f, 1, 1, 1);
    }
    /** A small flat round thing. */
    private void disc(float x, float y, float z, float r, int c) { for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4, e = a + Math.PI / 4; put(x, y, z, 0, 1, c, .1f); put(x + r * (float) Math.cos(a), y + r * sin(a), z, 0, 1, c, .1f); put(x + r * (float) Math.cos(e), y + r * sin(e), z, 0, 1, c, .1f); } }
    /** At the end a few fly over in a V. */
    private void flock() {
        float at = idle * .9f % 16 - 8;
        for (int i = 0; i < 7; i++) {
            int s = i % 2 * 2 - 1, k = (i + 1) / 2; float b = 1.7f, x = at * 2.1f - k * 2.5f, y = 7.0f + s * k * .62f, z = -18, up = sin(idle * 6 + k) * .45f;
            for (int w = -1; w <= 1; w += 2) {                // two bent wings, up and down together
                float mx = x + w * .62f * b, my = y + (.30f + up * .5f) * b, ex = x + w * 1.35f * b, ey = y + (.12f + up * 1.1f) * b;
                strip(x, y, z, mx, my, z, .30f * b, .24f * b, 0, 0x4b392e, 0); strip(mx, my, z, ex, ey, z, .24f * b, .03f * b, 0, 0x2d221c, 0);
            }
            disc(x, y - .02f * b, z + .05f, .17f * b, 0x5a4536); disc(x + .10f * b, y - .20f * b, z + .1f, .09f * b, 0x100f13); disc(x + .10f * b, y - .235f * b, z + .12f, .05f * b, 0xfff6ea);      // body, head, white chin: they come towards you
        }
    }
}
