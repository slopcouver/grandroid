package ca.grandroid.lean;

/** Ducks in a Row's 3D picture: an owl on a long calm wave at dusk, seen from behind, with ducklings behind it. The wave stands still and its pattern runs towards you. No Android in here. */
final class SurfArt extends Coast {
    private static final float HIGH = 2.9f, BACK = 7.0f, DOWN = .145f, TALL = .285f, BIG = 1.24f;
    private float at = -3;                                 // how far from you the owl rides; it glides on a little at the end
    // Top, just above the mountains, side light, light from above, from below, haze, moon.
    private static final float[][] SKY = {{.10f, .16f, .46f}, {1.0f, .60f, .52f}, {.86f, .66f, .58f}, {.52f, .58f, .80f}, {.20f, .26f, .36f}, {.34f, .32f, .50f}, {.98f, .88f, .70f}},
        LATE = {{.03f, .06f, .26f}, {.60f, .36f, .52f}, {.68f, .62f, .70f}, {.48f, .56f, .86f}, {.18f, .22f, .36f}, {.22f, .23f, .42f}, {.98f, .91f, .76f}};
    private float ex, ey = HIGH, ez = BACK;                 // where you look from. Only through your own eyes does it move: sideways with you, and up and down no more than the water does, slowly. It never tips or turns, so the horizon always stays where it is
    private boolean own, sit;
    private static final float STAND = 1.95f, SEAT = 1.15f, FRONT = 6.5f, BOW = 4.4f;      // own eyes: how high above the water, and how far in front the board or the canoe ends
    private float seat;                                    // 0 standing, 1 sitting, and slowly from one to the other
    /** Where the eye is, from the camera itself. */
    private static final String EYE = "vec3(-view[3][0] / view[0][0], view[2][3] * view[3][1] * -view[2][3] / view[1][1] - view[1][3] * view[3][3], view[1][3] * view[3][1] * view[2][3] / view[1][1] - view[2][3] * view[3][3])";
    private static final int COLS = 56, ROWS = 64;

    private float bank;                                    // how far the picture tips, while carving. Never more than one and a half degrees, and slowly: people stand in front of it
    @Override float[] view() {
        float n = .5f, f = 120, z = (f + n) / (n - f), w = 2 * f * n / (n - f), sy = 1 / TALL, sx = sy * H / W, c = (float) Math.cos(DOWN), s = (float) Math.sin(DOWN), ty = -(c * ey - s * ez), tz = -(s * ey + c * ez), a = (float) Math.cos(bank), b = sin(bank);
        return new float[] {sx * a, sy * b, 0, 0, -sx * b * c, sy * a * c, z * s, -s, sx * b * s, -sy * a * s, z * c, -c, -sx * (b * ty + ex), sy * a * ty, z * tz + w, -tz};
    }
    /** Deep blue-green water: brighter and greener up the face of the wave, foam at its top, and long thin lines of foam that run past. */
    private static final String SEA = "#version 300 es\nprecision highp float; uniform mat4 view; in vec3 at; in vec3 nor; in vec4 col; uniform float time; uniform vec3 top; uniform vec3 hor; uniform vec3 key; uniform vec3 skyl; uniform vec3 gnd; uniform vec3 haze; uniform vec3 sunc; uniform vec3 sun; out vec4 o;\n"
        + "void main() { vec3 e = at - " + EYE + "; float far = length(e); vec3 v = e / far; vec2 q = vec2(at.x, at.z - time * 4.2); float calm = 1.0 / (1.0 + far * 0.05);\n"
        + "  float a = sin(q.x * 1.9 + q.y * 0.9) + sin(q.x * -1.3 + q.y * 1.7 + 1.3), b = sin(q.y * 2.6 + q.x * 0.8 + a * 0.5);\n"
        + "  vec3 n = normalize(nor + vec3(a * 0.07, 0.0, b * 0.10) * calm), r = reflect(v, n); float f = 1.0 - max(dot(-v, n), 0.0); f *= f; f *= f;\n"
        + "  vec3 c = col.rgb * (0.70 + 0.20 * a * calm + 0.18 * b * calm); c = mix(c, mix(hor, top, clamp(r.y * 2.2, 0.0, 1.0)), min(f * 0.42, 0.10 + 0.10 * (at.y - e.y)));\n"
        + "  float line = smoothstep(0.90, 1.0, sin(q.x * 2.6 + sin(q.y * 0.21) + 0.2 * a)) * smoothstep(0.1, 0.9, sin(q.y * 0.37 + q.x * 1.7)) * 0.20 * calm;\n"
        + "  if (col.w < 0.0) line = max(line, 0.85 * smoothstep(0.35, 0.75, -col.w * (1.0 + 0.22 * sin(q.y * 2.3 + q.x * 3.1) + 0.18 * sin(q.y * 5.1 - q.x * 4.0)))); c = mix(c, vec3(0.80, 0.90, 0.92), line);\n"
        + "  float path = exp(-abs(e.x - sun.x * far * 0.079) * 14.0 / far) * (0.5 + 0.5 * b) * smoothstep(12.0, 50.0, far); c += sunc * path * 0.55 * sun.z;\n"
        + "  o = vec4(mix(c, haze, 1.0 - exp(-far * 0.012)), 1.0); }\n";
    @Override String[] shaders() { String[] s = super.shaders(); for (int i = 0; i < s.length; i++) s[i] = s[i].replace("vec3(0.0, 1.7, 11.0)", EYE).replace("(q.y - 1.5) / 5.7", "(q.y - 5.1) / 2.1"); s[2] = SEA; s[1] = s[1].replace("uniform vec3 tint;", "uniform highp mat4 view; uniform vec3 tint;");
        s[4] = s[4].replace("uniform vec3 top;", "uniform mat4 view; uniform vec3 top;").replace("- vec2(6.4, 0.0);", "- vec2(6.4, 0.0); float t = view[0][1] * 0.56206 / view[0][0], k = inversesqrt(1.0 + t * t); q.y -= 3.6; q = vec2(q.x + t * q.y, q.y - t * q.x) * k; q.y += 3.6;"); return s; }      // the sky tips with the sea

    /** The wave: flat on the left, a long smooth wall on the right. */
    static float sea(float x, float z) {
        float far = smooth(4, -60, z), top = 5.6f + .5f * sin(z * .12) + 2 * far, up = smooth(1.0f, top, x), over = smooth(top, top + 3, x);
        return 2.35f * (float) Math.pow(up, 1.5) * (1 - .8f * over) * (1 - .25f * far) + .05f * sin(z * .5 + x);
    }

    SurfArt() {
        super(240);
        water = WATER;
        begin(LAND); mountains(); end(LAND);
        begin(WATER);
        int base = nv;
        float[] deep = {.04f, .45f, .56f}, green = {.26f, 1.18f, 1.0f};
        for (int j = 0; j <= ROWS; j++) for (int i = 0; i <= COLS; i++) {
            float z = 6.4f - 100 * (float) Math.pow(j / (double) ROWS, 1.9), u = i / (float) COLS * 2 - 1, x = u * (5.8f + (6.4f - z) * .62f) + (z > -10 ? 1.2f : 1.2f), e = .15f;
            float h = sea(x, z), top = 5.6f + .5f * sin(z * .12) + 2 * smooth(4, -60, z), up = smooth(.4f, top, x);
            float[] c = deep.clone(); mix(c, green, up * .9f);
            point(x, h, z, sea(x - e, z) - sea(x + e, z), 2 * e, sea(x, z - e) - sea(x, z + e), c[0], c[1], c[2], -Math.max(0, 1 - Math.abs(x - top + .1f) / 1.05f));
        }
        for (int j = 0; j < ROWS; j++) for (int i = 0; i < COLS; i++) { int a = base + j * (COLS + 1) + i, b = a + COLS + 1; tri(a, a + 1, b); tri(b, a + 1, b + 1); }
        end(WATER);
        begin(OWL); owlShape(); end(OWL);
        begin(WING); wingShape(); end(WING);
        begin(HAT); hatShape(); end(HAT);
        begin(FOOT); for (int i = -1; i <= 1; i++) lathe(ball(4), 6, i * .055f, .03f, -.05f, .035f, .032f, .10f, 0, new float[] {1, .62f, .18f}, -.15f); lathe(new float[] {.035f, .02f, .035f, .30f}, 6, 0, 0, 0, 1, 1, 1, 0, new float[] {1, .62f, .18f}, -.15f); end(FOOT);
        begin(BOARD);                                      // points away, flat on 0
        float[] yellow = {.96f, .70f, .16f}, red = {.86f, .22f, .18f};
        lathe(ball(10), 22, 0, 0, 0, .50f, .055f, 1.20f, 0, yellow, 0);
        slab(-.05f, .05f, .02f, .062f, -1.02f, 1.02f, red, 0);
        end(BOARD);
        begin(SUP); paddleboard(); end(SUP);
        begin(CANOE); canoe(); end(CANOE);
        begin(SHORE); shore(); end(SHORE);
        begin(ROCK); bigRock(); end(ROCK);
        begin(STAR); star(); end(STAR);
        begin(SALMON); salmon(); end(SALMON);
        begin(DUCK); duckling(); end(DUCK);
        begin(EAGLE); eagle(); end(EAGLE);
        begin(SPAN); span(); end(SPAN);
        begin(ORCA); orca(); end(ORCA);
        begin(QUAD);
        int a = nv; for (int i = 0; i < 4; i++) { float x = i % 2 * 2 - 1, y = i / 2 * 2 - 1; int k = point(x, y, 0, 0, 0, 1, 1, 1, 1, 0); v[k * SIZE + 6] = x; v[k * SIZE + 7] = y; } tri(a, a + 1, a + 2); tri(a + 2, a + 1, a + 3);
        end(QUAD);
    }

    // ---- what you ride, seen from on it. Points away from you; the end in front is at -FRONT or -BOW from the eye, and 0 is under the eye ----
    /** One hull: a line across it from left to right for every step along it, each part of the line with its own colour. */
    private void hull(float[][] line, float[] z, float[][] c, float[] shade) {
        int parts = c.length;
        for (int k = 0; k < parts; k++) {
            int a = nv;
            for (int j = 0; j < z.length; j++) { float[] q = line[j]; float x0 = q[k * 2], y0 = q[k * 2 + 1], x1 = q[k * 2 + 2], y1 = q[k * 2 + 3], d = shade == null ? 1 : shade[k] * (j % 2) + 1 - shade[k]; for (int i = 0; i < 2; i++) point(i == 0 ? x0 : x1, i == 0 ? y0 : y1, z[j], -(y1 - y0), x1 - x0 + 1e-4f, 0, c[k][0] * d, c[k][1] * d, c[k][2] * d, -.05f); }
            for (int j = 0; j < z.length - 1; j++) { int p = a + j * 2, q = p + 2; tri(p, p + 1, q); tri(q, p + 1, q + 1); }
        }
    }
    private static float supHalf(float u) { return .78f * (float) Math.pow(Math.max(0, 1 - Math.pow(1 - Math.min(1, u / 2.9f), 2)), .62); }
    private void paddleboard() {
        float[] yellow = {.98f, .73f, .20f}, red = {.88f, .25f, .20f}, pale = {.98f, .94f, .84f}, side = {.80f, .50f, .16f};
        int n = 26; float[] z = new float[n + 1]; float[][] q = new float[n + 1][];
        for (int j = 0; j <= n; j++) {
            float u = 5.2f * (float) Math.pow(1 - j / (float) n, 1.7), w = supHalf(u) + .004f, y = .13f + .20f * (float) Math.pow(Math.max(0, 1 - u / 1.7f), 2); z[j] = -FRONT + u;
            q[j] = new float[] {-w * .93f, y - .15f, -w, y - .05f, -w * .94f, y, -w * .82f, y + .012f, -w * .09f, y + .03f, w * .09f, y + .03f, w * .82f, y + .012f, w * .94f, y, w, y - .05f, w * .93f, y - .15f};
        }
        hull(q, z, new float[][] {side, side, pale, yellow, red, yellow, pale, side, side}, null);
        for (int i = 0; i < 3; i++) slab(-.40f, .40f, .150f, .166f, -FRONT + 2.10f + i * .16f, -FRONT + 2.16f + i * .16f, red, -.05f);      // three bars across, so a turn of it shows
    }
    private static float canoeHalf(float u) { return .60f * (float) Math.pow(Math.max(0, 1 - Math.pow(1 - Math.min(1, u / 3.4f), 2)), .85); }
    private void canoe() {
        float[] red = {.80f, .24f, .18f}, wood = {.84f, .60f, .34f}, in = {.74f, .52f, .32f}, floor = {.62f, .42f, .26f};
        int n = 30; float[] z = new float[n + 1]; float[][] q = new float[n + 1][];
        for (int j = 0; j <= n; j++) {
            float u = 4.0f * (1 - j / (float) n), w = canoeHalf(u) + .03f, y = .34f + .13f * (float) Math.pow(Math.max(0, 1 - u / 1.5f), 2), r = Math.min(.055f, w * .8f), f = Math.max(0, w - r) * .72f, b = Math.max(.04f, y - .34f * smooth(0, .9f, u)); z[j] = -BOW + u;
            q[j] = new float[] {-w * .72f, -.06f, -w, y - .03f, -w, y, -(w - r), y, -f, b, f, b, w - r, y, w, y, w, y - .03f, w * .72f, -.06f};
        }
        hull(q, z, new float[][] {red, wood, wood, in, floor, in, wood, wood, red}, new float[] {0, 0, 0, .22f, .22f, .22f, 0, 0, 0});
        int a = nv; float w = canoeHalf(.95f) - .01f; for (int s = -1; s <= 1; s += 2) point(s * w, .375f, -BOW + .95f, 0, 1, 0, wood[0], wood[1], wood[2], -.05f); point(0, .478f, -BOW + .02f, 0, 1, 0, wood[0], wood[1], wood[2], -.05f); tri(a, a + 1, a + 2);      // the small deck at the front
        slab(-canoeHalf(2.1f), canoeHalf(2.1f), .31f, .36f, -BOW + 2.05f, -BOW + 2.20f, wood, -.05f);                                          // the bar across
    }

    // ---- one picture ----
    private final float[] path = new float[400];           // where the owl has been across, one for each 1/40 of a second of riding
    private int head;
    private double drawn = -1;
    private float past(double ago) { return path[Math.floorMod(head - Math.max(0, Math.min(path.length - 2, (int) Math.round(ago * 40))), path.length)]; }
    private void ribbon(float x, float z, float x2, float z2, float w, float w2, int c) {
        float y = sea(x, z) + .02f, y2 = sea(x2, z2) + .02f;
        put(x - w, y, z, 0, 0, c, .15f); put(x2 - w2, y2, z2, 0, 0, c, .15f); put(x + w, y, z, 0, 0, c, .15f); put(x + w, y, z, 0, 0, c, .15f); put(x2 - w2, y2, z2, 0, 0, c, .15f); put(x2 + w2, y2, z2, 0, 0, c, .15f);
    }
    private static float across(float x) { return x * 1.28f; }

    void picture(Ride g, float dt) {
        solid = all = movingPoints = 0;
        own = g.own; sit = g.sit;
        at += ((g.phase == Ride.Phase.REST && !own ? -6.4f : -3) - at) * Math.min(1, dt * .9f);
        float late = (float) Math.min(1, g.t / Ride.TIME), clock = (float) g.clock;
        light(late, SKY, LATE);
        light[7][0] = own ? 2.3f : 2.6f; light[7][1] = 6.05f + .45f * late; light[7][2] = 1;
        boolean fresh = g.t < drawn || drawn < 0; if (fresh) { java.util.Arrays.fill(path, (float) g.x); drawn = g.t; }
        for (; drawn + .025 <= g.t; drawn += .025) { head = (head + 1) % path.length; path[head] = (float) g.x; }
        float x = across((float) g.x), bob = .05f * sin(clock * 1.7), y = sea(x, at) + .06f + bob, slope = (float) Math.atan2(sea(x + .4f, at) - sea(x - .4f, at), .8);
        float turn = (float) g.tilt, roll;
        float point = g.feel.carve ? (float) g.turn * .50f : g.feel.soft ? (float) g.turn * .24f : turn * .16f, dig = g.feel.carve ? .40f : .20f;      // how far the board points and tips
        roll = slope * .35f - (g.feel.soft ? (float) (g.turn * .6 + g.carve * .4) : turn) * dig;
        eye(x, dt, fresh);
        bank = own ? 0 : bank; if (!own) bank += ((g.feel.carve ? .026f * (float) g.turn : 0) - bank) * Math.min(1, dt * 1.2f);
        place(g, clock);
        lastPoint = Math.max(-.28f, Math.min(.28f, point * 1.15f)); if (own) mine(x, roll, lastPoint, clock); else owl(g, x, y, roll, turn, point, clock);
        if (g.feel.carve) spray(own ? x + sin(lastPoint) * 2.2f : x, y, own ? lastPoint : point, (float) g.carve, clock);
        if (g.feel.soft && (g.phase == Ride.Phase.RIDE || g.phase == Ride.Phase.PAUSE)) way(g);
        // The wake: two lines that spread behind the board.
        if (!own) for (int i = 0; i < 12; i++) for (int s = -1; s <= 1; s += 2) {
            float z = at + .9f + i * .32f, z2 = z + .32f, a = across(past((z - at) / Ride.SPEED)), b = across(past((z2 - at) / Ride.SPEED)), o = .30f + i * .085f;
            ribbon(a + s * o, z, b + s * (o + .085f), z2, .055f * (1 - i / 13f), .055f * (1 - (i + 1) / 13f), 0xbfe4e6);
        }
        for (Ride.Thing q : g.things) if (q.got < 0 && !Double.isNaN(q.x)) thing(g, q, clock);
        for (Ride.Thing q : g.things) if (q.got >= 0) reached(g, q, clock);
        solid = all;
        if (own) for (Ride.Thing q : g.things) if (q.got >= 0 && q.got < 1.2) { float k = (float) (1 - q.got / 1.2) * smooth(0, .15f, (float) q.got); add(QUAD, x, sea(x, at) + .35f, at, 1.7f, 0, 0, 0, .55f * k, .46f * k, .26f * k); }      // the front lights up as it reaches something
        soft(g, clock);
        for (Ride.Thing q : g.things) if (q.kind == Ride.STAR && !Double.isNaN(q.x)) { float[] p = star(g, q, clock); if (p != null) add(QUAD, p[0], p[1], p[2] + .1f, (q.got < 0 ? .72f : .80f) * p[3], 0, 0, 0, .46f, .30f, .10f); }
    }
    private boolean before; private float lastPoint;
    /** Follows you across a little late and softly. */
    private void eye(float x, float dt, boolean fresh) {
        seat += ((sit ? 1 : 0) - seat) * Math.min(1, dt * 1.6f);
        if (!own) { ex = 0; ey = HIGH; ez = BACK; before = false; return; }
        if (!before || fresh) { seat = sit ? 1 : 0; ex = x; }
        float high = sea(x, at + 4) + STAND + (SEAT - STAND) * seat;
        if (!before || fresh) ey = high;
        ex += (x - ex) * Math.min(1, dt / .30f); ey += (high - ey) * Math.min(1, dt / .9f); ez = at + FRONT + (BOW - FRONT) * seat;
        before = true;
    }
    /** The front of the board or canoe. It tips and points the way the owl's board does; it turns about a place near its front, so the front stays where things are reached. */
    private void mine(float x, float roll, float point, float clock) {
        float far = sit ? BOW : FRONT, pivot = far - 2.2f, p = point, tip = Math.max(-.34f, Math.min(.34f, roll * 1.2f)) * (sit ? .75f : 1), w = sit ? .55f : .75f, y = -9;
        // it lies on top of the water everywhere under it, also on the side of the wave
        for (int i = 0; i < 4; i++) for (int k = -1; k <= 1; k++) { float u = .5f + i * .9f; y = Math.max(y, sea(x + sin(p) * (2.2f - u) + k * w, at + u) - k * w * sin(tip) * (sit ? .8f : 1)); }
        y += (sit ? .02f : -.05f) + .012f * sin(clock * 1.7);
        float s = (float) Math.sin(p), c = (float) Math.cos(p);
        add(sit ? CANOE : SUP, x - s * pivot, y, at + 2.2f + c * pivot, 1, tip, -p, .01f * sin(clock * 1.3), 1, 1, 1);
        for (int k = -1; k <= 1; k += 2) for (int i = 0; i < 5; i++) {      // two lines of foam from its front, spreading
            float u = i * .42f, u2 = u + .42f, h = sit ? canoeHalf(u) : supHalf(u), h2 = sit ? canoeHalf(u2) : supHalf(u2), f = .05f + .025f * sin(clock * 5 - i * 1.4 + k), o = x + s * (2.2f - u) + k * (h + .05f + u * .10f), o2 = x + s * (2.2f - u2) + k * (h2 + .05f + u2 * .10f);
            ribbon(o, at + u, o2, at + u2, f * (1 - i / 5f), f * (1 - (i + 1) / 5f), 0xcfeaec);
        }
    }
    private void owl(Ride g, float x, float y, float roll, float turn, float point, float clock) {
        float s = BIG, cr = (float) Math.cos(roll), sr = sin(roll), body = (g.sit ? .06f : .30f) * s, lean = -turn * .34f;       // it leans the way you lean, whatever the wave does
        add(BOARD, x, y, at, s, roll, -point, .03f + .02f * sin(clock * 1.3), 1, 1, 1);
        float bx = x - sr * .06f, by = y + cr * .05f;
        for (int k = -1; k <= 1; k += 2) {
            if (g.sit) add(FOOT, x + k * .42f * s * cr, y + k * .42f * s * sr - .10f, at - .25f, s * .8f, roll, 0, -.5f, 1, 1, 1);
            else add(FOOT, bx + k * .19f * s * cr, by + k * .19f * s * sr, at, s * 1.15f, roll, 0, 0, 1, 1, 1);
        }
        float ox = x - sin(lean) * body, oy = y + (float) Math.cos(lean) * body;
        add(OWL, ox, oy, at, s, lean, turn * -.12f, 0, 1.16f, .80f, .52f);
        for (int k = -1; k <= 1; k += 2) {
            float up = k * .33f * s, h = .70f * s, flap = 1.18f + .10f * sin(clock * 2.1 + k) - k * turn * .35f;      // wings out, like a tightrope walker
            add(WING, ox + (float) Math.cos(lean) * up - sin(lean) * h, oy + sin(lean) * up + (float) Math.cos(lean) * h, at, s, lean + k * flap, 0, 0, 1.16f, .80f, .52f);
        }
        add(HAT, ox - sin(lean) * .865f * s, oy + (float) Math.cos(lean) * .865f * s, at, s, lean, 0, .06f, .97f, .90f, .74f);
    }
    /** Soft lights on the water, along the easiest way through what comes next, so the next curve can be seen ten seconds ahead. */
    private void way(Ride g) {
        for (int k = (int) Math.ceil((g.t + (own ? 0 : 1.2)) / .5); k * .5 < g.t + 10.5 && k * .5 < Ride.TIME - 3; k++) {
            float far = (float) (k * .5 - g.t), z = at - far * (float) Ride.SPEED, x = across((float) g.way(k * .5)), show = (own ? smooth(-.1f, .5f, far) : smooth(1.2f, 2.6f, far)) * smooth(10.5f, 8.5f, far), w = (.10f + .003f * far * far + .022f * far) * show, l = w * 2.6f + .05f * show, y = sea(x, z) + .03f;
            int c = 0xc8f4ea; float glow = .55f;
            put(x - w, y, z, 0, 0, c, glow); put(x, y, z - l, 0, 0, c, glow); put(x + w, y, z, 0, 0, c, glow); put(x - w, y, z, 0, 0, c, glow); put(x + w, y, z, 0, 0, c, glow); put(x, y, z + l, 0, 0, c, glow);
        }
    }
    /** Water thrown up from the inside edge while the board turns hard. */
    private void spray(float x, float y, float point, float carve, float clock) {
        float hard = Math.min(.55f, (Math.abs(carve) - .15f) * .8f), side = Math.signum(carve);
        if (hard <= 0) return;
        for (int i = 0; i < 26; i++) {
            float u = (clock * 1.9f + i * .381f) % 1, a = i * 47 % 100 / 100f, z = at + .2f + a * .9f, out = side * ((own ? .72f : .42f) + u * (.5f + .9f * a) * hard), px = x + out * (float) Math.cos(point) - (z - at) * sin(point), py = y + (1.9f * u - 2.1f * u * u) * (.45f + .6f * a) * hard, w = (.05f + .05f * a) * (1 - u) * hard + .012f;
            strip(px, py - w, z + u * .6f, px, py, z + u * .6f, .001f, w * 1.5f, 0, 0xe6f8f8, .45f); strip(px, py, z + u * .6f, px, py + w, z + u * .6f, w * 1.5f, .001f, 0, 0xe6f8f8, .45f);
        }
    }
    /** A place in the sky: across and up from -1 to 1, at a distance. */
    private float[] sky(float a, float b, float far) { float c = (float) Math.cos(DOWN), s = (float) Math.sin(DOWN), u = b * TALL; return new float[] {ex + a * TALL * W / H * far, ey + (u * c - s) * far, ez - (c + u * s) * far}; }
    // The Big Dipper, handle first. It hangs low in the north on winter evenings. Then five more, by the moon.
    private static final float[][] STARS = {{-.36f, .81f}, {-.25f, .90f}, {-.15f, .88f}, {-.05f, .83f}, {-.03f, .69f}, {.12f, .68f}, {.15f, .85f}, {.64f, .90f}, {.78f, .76f}, {.90f, .89f}, {.27f, .90f}, {.56f, .74f}};
    private float[] star(Ride g, Ride.Thing q, float clock) {
        float x = across((float) q.x), z = at - (float) g.ahead(q);
        if (q.got < 0) return z > ez - .8f || z < -46 ? null : new float[] {x, sea(x, z) + .64f + .05f * sin(clock * 1.5 + q.at), z, 1.2f * smooth(-46, -38, z)};
        float u = (float) q.got, up = u * u / (u + 1.6f), k = smooth(0, 6, u);      // set free: it rises to its place in the sky, and stays there with the others
        float left = STARS[(q.place - 1) % 12][0]; if (own && left > .4f) left = .02f - left;      // the balance picture is on the right then
        float[] s = sky(left, STARS[(q.place - 1) % 12][1], 30);
        return new float[] {x + (s[0] - x) * k, sea(x, at) + .64f + Math.min(4, up * 1.3f) * (1 - k) + k * (s[1] - .5f), at - 1 + (s[2] - at + 1) * k, 1.2f + (1.0f + .10f * sin(clock * 1.1 + q.place * 2) - 1.2f) * k};
    }

    // ---- the place going by. When each comes is in the course (Ride.plan): on the left only while the owl is on the right, and never before a change of side ----
    private void place(Ride g, float clock) {
        add(LAND, ex * .92f, 0, 0, 1, 0, 0, 0, 1, 1, 1);
        float gone = (float) (g.t * Ride.SPEED % LONG);
        for (int i = 0; i < 4; i++) { float z = gone - i * LONG + LONG / 2; if (z - LONG < -6) add(SHORE, -1.4f, 0, z, 1, 0, 0, 0, 1, 1, 1); }
        for (Ride.Sight q : g.sights) {
            float rock = at - (float) ((q.to - g.t) * Ride.SPEED);
            float ROCK_X = own ? -8.2f : SurfArt.ROCK_X;
            if (q.what == Ride.ROCK && rock > -90 && rock < 4) { add(ROCK, ROCK_X, 0, rock, smooth(-90, -80, rock), 0, .5f, 0, 1, 1, 1); if (rock > -80) perched(ROCK_X - 4.45f, 5.95f, rock + .75f, clock); }
            double u = (g.t - q.from) / (q.to - q.from);
            if (q.what == Ride.EAGLE && u > 0 && u < 1) flying(u, clock);
            if (q.what == Ride.ORCAS) for (int k = 0; k < 2; k++) { float[] o = whale(g.t - q.from, k); if (o != null) { add(ORCA, o[0], o[1], o[2], ORCA_SIZE[k], 0, -1.45f, o[3], 1.1f, 1.1f, 1.1f); splash(o, ORCA_SIZE[k]); } }
        }
    }
    private static final float ROCK_X = -6.3f;             // near enough to be seen beside the balance picture, not behind it
    private void perched(float x, float y, float z, float clock) { add(EAGLE, x, y, z, .95f, -1.0f, -.35f, 0, 1.15f, 1.15f, 1.15f); }
    /** Glides across in front of the moon, from right to left, with a slow beat now and then. */
    private void flying(double u, float clock) {
        float[] s = sky(1.25f - 2.6f * (float) u, .62f + .08f * sin(u * 3.0), 27);
        float beat = .16f + .34f * smooth(.2f, .9f, sin(clock * .8)) * sin(clock * 4.2), tip = .10f * sin(clock * .7);
        add(EAGLE, s[0], s[1], s[2], 1.5f, tip * .4f, -.30f, .55f, 1, 1, 1);
        add(SPAN, s[0], s[1] + .08f, s[2], 1.5f, tip * .4f, -.30f, .55f - beat, 1, 1, 1);
        add(SPAN, s[0], s[1] + .08f, s[2], 1.5f, tip * .4f + (float) Math.PI, (float) Math.PI - .30f, -.55f - beat, .8f, .8f, .8f);
    }
    /** Two of them, side on, a big one and a smaller one nearer, keep well to the left of everything there is to reach and below the balance picture. Each comes up twice: place, height, tip, how much of it is out of the water, how far through. Null while under. */
    private static final float[] ORCA_SIZE = {1.15f, .80f};
    private static float[] orca(double t, int k) {
        t -= k * .7; double each = 5.4; int n = (int) Math.floor(t / each); double u = (t - n * each) / 4.0;
        if (t < 0 || n > 1 || u >= 1) return null;
        float up = sin(u * Math.PI);
        return new float[] {(k == 0 ? -4.4f : -7.1f) + (float) t * .03f, ORCA_SIZE[k] * (-1.25f + 2.05f * (float) Math.pow(up, .8)), k == 0 ? -15 : -10, .30f * (float) Math.cos(u * Math.PI), smooth(.15f, .6f, up), (float) u};
    }
    /** Through your own eyes they pass a little nearer, one behind the other, well to the left of you. */
    private float[] whale(double t, int k) { float[] o = orca(t, k); if (o != null && own) { o[0] += ex * .7f + (k == 0 ? -.4f : 4.4f); o[2] -= k == 0 ? 0 : 11; } return o; }
    /** Foam along its side where it breaks the water. */
    private void splash(float[] o, float size) {
        if (o[4] <= 0) return;
        float px = 0, py = 0, pz = 0, ph = 0;
        for (int i = 0; i <= 16; i++) {
            float a = i / 8f - 1, x = o[0] + a * 2.45f * size, z = o[2] + .72f * size * (float) Math.sqrt(Math.max(0, 1 - a * a)) + .1f, y = sea(x, z) - .02f, h = (.05f + .13f * (1 - a * a) * (.7f + .3f * sin(i * 1.3 + o[5] * 14))) * o[4] * size; int c = 0xb9dde4;
            if (i > 0) { put(px, py, pz, 0, 0, c, .2f); put(x, y, z, 0, 0, c, .2f); put(px, py + ph, pz, 0, 0, c, .2f); put(px, py + ph, pz, 0, 0, c, .2f); put(x, y, z, 0, 0, c, .2f); put(x, y + h, z, 0, 0, c, .2f); }
            px = x; py = y; pz = z; ph = h;
        }
    }
    /** Mist from the orcas' breath, and the light at the cape, slow and soft. */
    private void soft(Ride g, float clock) {
        for (Ride.Sight q : g.sights) if (q.what == Ride.ORCAS) for (int k = 0; k < 2; k++) { float[] o = whale(g.t - q.from, k); if (o == null) continue;
            float u = (o[5] - .22f) / .72f, s = ORCA_SIZE[k]; if (u <= 0 || u >= 1) continue;
            for (int i = 0; i < 6; i++) { float h = (.5f + i * .42f) * smooth(0, .35f, u) * s, a = (k == 0 ? .40f : .26f) * (1 - u) * (1 - u * .4f) * smooth(0, .40f, u); add(QUAD, o[0] + 1.0f * s + (i % 2 * 2 - 1) * .07f * i - .3f * u, o[1] + .2f + h, o[2] + .3f, (.34f + i * .11f + u * .5f) * s, 0, 0, 0, a, a * 1.05f, a * 1.12f); } }
        float b = smooth(.72f, 1, sin(clock * 1.25)); if (b > 0) add(QUAD, CAPE, 1.25f, AWAY + 3, 1.7f, 0, 0, 0, .9f * b, .82f * b, .6f * b);
    }
    private void thing(Ride g, Ride.Thing q, float clock) {
        float x = across((float) q.x), z = at - (float) g.ahead(q), in = smooth(-46, -38, z), b = .04f * sin(clock * 1.6 + q.at * 2);
        if (z > ez - .8f || in <= 0) return;
        if (q.kind == Ride.STAR) { float[] p = star(g, q, clock); if (p != null) add(STAR, p[0], p[1], p[2], p[3], .10f * sin(clock * 1.2 + q.at), .5f * sin(clock * .9 + q.at), 0, 1, 1, 1); }
        else if (q.kind == Ride.DUCK) add(DUCK, x, sea(x, z) + b, z, 1.45f * in, b, .5f * sin(clock * .8 + q.at), 0, 1, 1, 1);
        else { double u = (clock * .42 + q.at * .37) % 1; float w = (float) (u * 2 - 1); if (u < .62) { w = (float) (u / .62 * 2 - 1); add(SALMON, x, sea(x, z) + 1.15f * (1 - w * w) - .1f, z - .5f * w, 1.55f * in, .25f, .9f, .9f * -w, 1, 1, 1); } ring(x, z, (float) u); }
    }
    /** A ring on the water where a fish went in, so its place can always be seen. */
    private void ring(float x, float z, float u) {
        float r = .28f + .5f * u;
        for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6, b = a + Math.PI / 6; float w = .035f, ax = x + r * (float) Math.cos(a), az = z + r * sin(a), bx = x + r * (float) Math.cos(b), bz = z + r * sin(b), k = (r + w * 2.4f) / r; float ya = sea(ax, az) + .02f, yb = sea(bx, bz) + .02f; int c = 0xcfeef0;
            put(ax, ya, az, 0, 0, c, .2f); put(bx, yb, bz, 0, 0, c, .2f); put(x + (ax - x) * k, ya, z + (az - z) * k, 0, 0, c, .2f); put(x + (ax - x) * k, ya, z + (az - z) * k, 0, 0, c, .2f); put(bx, yb, bz, 0, 0, c, .2f); put(x + (bx - x) * k, yb, z + (bz - z) * k, 0, 0, c, .2f); }
    }
    private void reached(Ride g, Ride.Thing q, float clock) {
        float u = (float) q.got, x = across((float) q.x), z = at;
        if (u < 1.1f) for (int k = 0; k < 12; k++) { float a = k * .5236f, d = .3f + u * 1.1f, px = x + (float) Math.cos(a) * d, py = sea(x, z) + .8f + sin(a) * d * .8f - u * u * .6f, w = .07f * (1 - u / 1.1f); int c = q.kind == Ride.DUCK ? 0xffe27a : q.kind == Ride.SALMON ? 0xd8f4ff : 0xffe08a; strip(px, py - w, z, px, py, z, .001f, w * 1.4f, 0, c, .8f); strip(px, py, z, px, py + w, z, w * 1.4f, .001f, 0, c, .8f); }
        if (q.kind == Ride.STAR) { float[] p = star(g, q, clock); add(STAR, p[0], p[1], p[2], p[3], .06f * sin(clock + q.at), 0, 0, 1, 1, 1); }
        else if (q.kind == Ride.SALMON) for (int k = 0; k < 3; k++) {      // three leap, one after another, beside you
            float w = (u - k * .26f) / .75f - 1, side = (k - 1) * 1.25f; if (w < -1 || w > 1) continue;
            add(SALMON, x + side + .25f * w * (k - 1), sea(x, z) + (2.3f + .35f * (k & 1)) * (1 - w * w) - .1f, z - 1.5f - .7f * k - .6f * (w + 1), 1.4f, .25f, .75f, -.95f * w, 1.05f, 1.05f, 1.05f);
        }
        else {
            if (own) {                                     // they come alongside, left and right of the front, where you can see them
                int n = q.place - 1, s = n % 2 * 2 - 1, k = n / 2 % 6; float dz = at + (sit ? .05f + k % 3 * .50f : .30f + k % 3 * .66f), row = across(past(.25 + k * .06)) + s * ((sit ? .98f : 1.22f) + k % 3 * .10f + k / 3 * .56f) + sin(lastPoint) * (2.2f - (dz - at)), h = smooth(0, 1.4f, u), xx = x + (row - x) * h, zz = z + (dz - z) * h;
                add(DUCK, xx, sea(xx, zz) + .02f * sin(clock * 3 + n) + (u < 1.4f ? .5f * sin(Math.PI * h) : 0), zz, .92f - .10f * seat, .05f * sin(clock * 3.3 + n), .18f * sin(clock * 1.1 + n), 0, 1, 1, 1);
                return;
            }
            // Ducklings follow three by three, each where the owl was a moment ago.
            int n = q.place - 1; float back = 1.30f + n / 3 * .60f + (n % 3 == 1 ? .30f : 0), dz = at + back, row = across(past(back / Ride.SPEED)) + (n % 3 - 1) * (.56f + n / 3 * .07f), k = smooth(0, 1.2f, u);
            float hop = u < 1.2f ? .9f * sin(Math.PI * k) : 0, zz = z + (dz - z) * k, xx = x + (row - x) * k;
            add(DUCK, xx, sea(xx, zz) + .03f * sin(clock * 3 + n) + hop, zz, 1.0f - n * .012f, .06f * sin(clock * 3.3 + n), .25f * sin(clock * 1.1 + n), 0, 1, 1, 1);
        }
    }
}
