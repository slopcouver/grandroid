package ca.grandroid.lean;

import java.util.Random;

/** Woolly Owls' 3D picture: a mossy lane in a forest clearing, from sunset to moonlight. No Android in here. */
final class OwlArt extends Shapes {
    static final int LAND = 0, ASLEEP = 1, AWAKE = 2, WING = 3, WOOL = 4, QUAD = 5, SMALL = 6, MESHES = 7;
    static final int[] COLOUR = {0xf0604a, 0xf8c63e, 0x48a9ec, 0x8fd052, 0xb98cf0, 0xf6f2e8};
    private static final float[][] FEATHER = {{1.10f, .88f, .56f}, {.88f, .97f, 1.12f}, {1.12f, 1.06f, .92f}, {1.14f, .76f, .58f}};
    private static final float EX = 0, EY = 2.6f, EZ = 8.2f, DOWN = .13f, TALL = .26f, START = 2.2f;
    private static final float[][] EVENING = {{.50f, .72f, .95f}, {1.0f, .88f, .70f}, {.80f, .70f, .54f}, {.58f, .64f, .70f}, {.42f, .41f, .34f}, {.52f, .62f, .56f}, {1, .90f, .66f}},
        NIGHT = {{.50f, .62f, .95f}, {.84f, .91f, 1.0f}, {.60f, .74f, 1.0f}, {.60f, .72f, 1.0f}, {.42f, .48f, .66f}, {.38f, .52f, .72f}, {.94f, .97f, 1}};

    @Override String[] shaders() {
        String[] s = super.shaders();
        for (int i = 0; i < s.length; i++) s[i] = s[i].replace("vec3(0.0, 1.7, 11.0)", "vec3(0.0, 2.6, 8.2)").replace("(q.y - 1.5) / 5.7", "(q.y - 4.9) / 2.3")
            .replace("float(far) * 0.011", "max(float(far) - 13.5, 0.0) * 0.05");      // bright mist behind the owls, none in front of them
        return s;
    }
    /** Behind the player, looking a little down the lane. */
    @Override float[] view() {
        float n = .5f, f = 90, z = (f + n) / (n - f), w = 2 * f * n / (n - f), sy = 1 / TALL, sx = sy * H / W, c = (float) Math.cos(DOWN), s = (float) Math.sin(DOWN);
        // Turn the world up by DOWN, after moving the eye to the middle.
        float ty = -(c * EY - s * EZ), tz = -(s * EY + c * EZ);
        return new float[] {sx, 0, 0, 0, 0, sy * c, z * s, -s, 0, -sy * s, z * c, -c, -EX * sx, sy * ty, z * tz + w, -tz};
    }

    static float ground(float x, float z) {
        float a = Math.abs(x), h = smooth(2.25f, 3.3f, a) * (.26f + .10f * sin(z * 1.3 + x) + .07f * sin(z * 2.9 - x * 2));
        return h + rise(START - z) + smooth(4.5f, 12, a) * (1.2f + .4f * sin(z * .5 + x * .3)) + smooth(-9, -26, z) * smooth(5, 12, a) * (2.2f + .8f * sin(x * .35 + 1));
    }
    /** The far end of the lane slopes up like seats in a theatre, so every owl can be seen. */
    static float rise(float y) { float d = Math.max(0, Math.min(y, 9.8f) - 4.6f); return d < 1 ? .13f * d * d : .26f * d - .13f; }

    OwlArt() {
        super(MESHES, 160);
        Random r = new Random(11);
        begin(LAND);                                       // the ground last and far trees after near ones, so hidden dots are not worked out twice
        float[] cone = {1, 0, .55f, .30f, 0, 1}, trunk = {1, 0, .86f, .12f, .78f, 1};
        float[][] bark = {{.42f, .26f, .16f}, {.34f, .23f, .16f}};
        // Great old trunks on both sides, then firs all round.
        float[][] big = {{-5.9f, -9.2f, .62f}, {6.1f, -9.4f, .66f}, {-4.9f, -2.6f, .42f}, {5.0f, -3.6f, .46f}, {-8.2f, -6, .55f}, {8.3f, -6.6f, .5f}};
        for (float[] t : big) lathe(new float[] {1.7f, -.2f, 1.18f, .06f, 1, .16f, .92f, .5f, .86f, 1}, 14, t[0], ground(t[0], t[1]), t[1], t[2], 9, t[2], 0, bark[0], 0);
        for (int i = 0; i < 175; i++) {
            float z = -9.8f - (i - 34) / 141f * 20, half = (EZ - z) * TALL * W / H, x = (r.nextFloat() * 2 - 1) * half * 1.06f;
            if (i < 34) { z = 1.5f - r.nextFloat() * 10; x = (i % 2 * 2 - 1) * (4.4f + r.nextFloat() * 3.2f); }
            float h = ground(x, z), s = i < 34 ? 1.1f + r.nextFloat() * 1.7f : 1.3f + r.nextFloat() * .9f + smooth(3.2f, 7, Math.abs(x)) * (2 + r.nextFloat() * 2.4f), g = r.nextFloat() * .07f, d = i < 34 ? 0 : .35f * smooth(-12, -28, z);
            if (i < 34 && Math.abs(x) < 4.4f + s * .2f) x = Math.signum(x) * (4.4f + s * .25f);
            lathe(trunk, 6, x, h - .1f, z, s * .05f, s * .3f, s * .05f, 0, bark[1], 0);
            for (int k = 0; k < 4; k++) { float[] c = {.17f + g + k * .03f, .39f + g + k * .04f, .25f + g * .5f}; mix(c, new float[] {.18f, .36f, .32f}, d); lathe(cone, i < 34 ? 10 : 7, x, h + s * (.14f + k * .19f), z, s * (.27f - k * .05f), s * (.36f - k * .02f), s * (.27f - k * .05f), 0, c, .004f + k * .004f); }
        }
        // Tall dark firs close behind the branches, so an owl up there is always against something dark.
        for (int i = 0; i < 21; i++) {
            float x = (i - 10) * .68f + (r.nextFloat() - .5f) * .2f, z = -10.0f - i % 3 * .7f, h = ground(x, z), s = 6.6f + r.nextFloat() * 1.3f, g = r.nextFloat() * .025f;
            for (int k = 0; k < 4; k++) lathe(cone, 8, x, h + s * (.05f + k * .21f), z, s * (.20f - k * .035f), s * (.37f - k * .02f), s * (.15f - k * .03f), 0, new float[] {.07f + g, .21f + g + k * .014f, .16f + g}, 0);
        }
        // Two long branches where the woken owls sit.
        lathe(new float[] {1, 0, .75f, .5f, .3f, 1}, 9, -6.2f, BRANCH[0] - .10f, -9.1f, .17f, 12.0f, .17f, (float) -Math.PI / 2, bark[0], 0);
        lathe(new float[] {1, 0, .75f, .5f, .3f, 1}, 9, 6.4f, BRANCH[1] - .10f, -8.9f, .17f, 12.0f, .17f, (float) Math.PI / 2, bark[0], 0);
        for (int i = 0; i < 26; i++) { float x = -5.6f + i * .45f; for (int k = -1; k < 2; k++) { int c = point(x + .2f + k * .02f, BRANCH[i % 2] - .1f, -8.8f, 0, .5f, 1, .22f, .38f, .18f, 0), d = point(x + .28f + k * .02f, BRANCH[i % 2] - .1f, -8.8f, 0, .5f, 1, .22f, .38f, .18f, 0); tri(c, d, point(x + .24f + k * .13f, BRANCH[i % 2] - .36f - i * 7 % 5 * .03f, -8.75f, 0, .5f, 1, .36f, .56f, .26f, .02f)); } lathe(ball(3), 6, x, BRANCH[i % 2] - .12f - .05f * sin(i * 2.1), -8.86f, .16f, .07f, .1f, 0, new float[] {.33f, .52f, .24f}, .004f); }     // moss on them
        for (int i = 0; i < 1500; i++) {                                                              // ferns and grass off the lane
            float z = 4.6f - r.nextFloat() * 13, a = 2.35f + (float) Math.pow(r.nextFloat(), 1.6) * 3.4f, x = (i % 2 * 2 - 1) * a, h = ground(x, z), s = .10f + r.nextFloat() * .20f, d = .025f, m = r.nextFloat() * .12f, b = (r.nextFloat() - .5f) * .22f;
            int p = point(x - d, h - .02f, z, 0, 1, .3f, .30f, .42f, .22f, 0), q = point(x + d, h - .02f, z, 0, 1, .3f, .30f, .42f, .22f, 0);
            tri(p, q, point(x + b, h + s, z, 0, 1, .3f, .44f + m, .60f + m, .32f, .03f));
        }
        for (int i = 0; i < 30; i++) {                                                                // pale mushrooms that shine a little, along both edges
            float z = 1.7f - i / 2 * .72f + r.nextFloat() * .3f, x = (i % 2 * 2 - 1) * (2.5f + r.nextFloat() * .35f), h = ground(x, z), s = .8f + r.nextFloat() * .7f;
            lathe(new float[] {.035f, 0, .028f, .12f, .03f, .16f}, 7, x, h - .02f, z, s, s, s, 0, new float[] {.88f, .84f, .74f}, -.2f);
            lathe(new float[] {.10f, .13f, .115f, .15f, .09f, .20f, .045f, .235f, 0, .245f}, 10, x, h - .02f, z, s, s, s, 0, i % 3 == 0 ? new float[] {.98f, .60f, .42f} : new float[] {.97f, .86f, .62f}, -.42f);
        }
        int cols = 72, rows = 52, base = nv;
        for (int j = 0; j <= rows; j++) for (int i = 0; i <= cols; i++) {
            float z = 6 - 40 * (float) Math.pow(j / (double) rows, 1.35), u = i / (float) cols * 2 - 1, x = Math.signum(u) * (float) Math.pow(Math.abs(u), 1.5) * (9 + (6 - z) * .7f), h = ground(x, z), e = .1f, a = Math.abs(x);
            float m = .5f + .25f * sin(x * 3.1 + z * 1.7) + .25f * sin(x * 1.3 - z * 3.3);
            float[] c = {.33f + .06f * m, .49f + .06f * m, .29f + .04f * m}, floor = {.37f + .07f * m, .47f + .05f * m, .28f}, far = {.32f, .46f, .36f};
            mix(c, new float[] {.62f, .70f, .46f}, smooth(1.75f, 2.1f, a) * (1 - smooth(2.15f, 2.45f, a)) * .7f);      // a paler edge shows where the lane ends
            mix(c, floor, smooth(2.2f, 2.7f, a)); mix(c, floor, smooth(-7.4f, -8.2f, z) * .8f); mix(c, far, smooth(-12, -26, z));
            point(x, h, z, ground(x - e, z) - ground(x + e, z), 2 * e, ground(x, z - e) - ground(x, z + e), c[0], c[1], c[2], 0);
        }
        for (int j = 0; j < rows; j++) for (int i = 0; i < cols; i++) { int a = base + j * (cols + 1) + i, b = a + cols + 1; tri(a, a + 1, b); tri(b, a + 1, b + 1); }
        end(LAND);
        owl(ASLEEP, false);
        owl(AWAKE, true);
        small();
        begin(WING);                                       // hangs from the shoulder at 0,0,0 and points along +x
        lathe(new float[] {0, 0, .11f, .10f, .16f, .28f, .13f, .46f, 0, .62f}, 10, 0, 0, 0, 1, 1, .30f, (float) -Math.PI / 2, new float[] {.72f, .66f, .59f}, -.16f);
        end(WING);
        begin(WOOL);
        int n = 18, q = 32, first = nv;
        for (int i = 0; i <= n; i++) for (int s = 0; s <= q; s++) {                                    // strands wound three ways
            double a = Math.PI * i / n, b = s * 2 * Math.PI / q, x = Math.sin(a) * Math.cos(b), y = -Math.cos(a), z = Math.sin(a) * Math.sin(b);
            double way = x > .25 ? y * 1.0 + z * .5 : z > 0 ? x * .8 - y * .7 : y * .3 + x * .9;
            float k = .80f + .20f * sin(way * 26), out = Owls.BALL * (1 + .018f * sin(way * 26));
            point((float) x * out, (float) y * out, (float) z * out, (float) x, (float) y, (float) z, k, k, k, -.20f);
        }
        for (int i = 0; i < n; i++) for (int s = 0; s < q; s++) { int a = first + i * (q + 1) + s, b = a + q + 1; tri(a, b, a + 1); tri(a + 1, b, b + 1); }
        end(WOOL);
        begin(QUAD);
        int a = nv;
        for (int i = 0; i < 4; i++) { float x = i % 2 * 2 - 1, y = i / 2 * 2 - 1; int k = point(x, y, 0, 0, 0, 1, 1, 1, 1, 0); v[k * SIZE + 6] = x; v[k * SIZE + 7] = y; }
        tri(a, a + 1, a + 2); tri(a + 2, a + 1, a + 3);
        end(QUAD);
    }

    /** A round owl a metre tall, facing the player. */
    private void owl(int mesh, boolean awake) {
        float[] body = {.80f, .76f, .70f}, belly = {.96f, .90f, .80f}, face = {.90f, .84f, .74f}, dark = {.09f, .07f, .09f}, beak = {.98f, .62f, .16f};
        begin(mesh);
        lathe(new float[] {0, 0, .24f, .02f, .33f, .14f, .37f, .32f, .355f, .52f, .335f, .68f, .29f, .84f, .17f, .95f, 0, .98f}, 14, 0, 0, 0, 1, 1, .92f, 0, body, -.14f);
        lathe(ball(6), 10, 0, .34f, .13f, .265f, .29f, .235f, 0, belly, -.16f);
        for (int i = 0; i < 7; i++) lathe(ball(2), 5, (i < 3 ? i - 1 : i < 5 ? i - 3.5f : (i - 5.5f)) * .13f, i < 3 ? .42f : i < 5 ? .33f : .24f, .355f - (i < 3 ? .012f : 0), .035f, .022f, .015f, 0, body, -.05f);     // speckles
        for (int s = -1; s <= 1; s += 2) {
            lathe(new float[] {.075f, 0, .05f, .09f, 0, .19f}, 8, s * .185f, .86f, .02f, 1, 1, .7f, s * -.42f, body, -.14f);                // ear tufts
            if (!awake) lathe(new float[] {0, 0, .10f, .10f, .125f, .26f, .09f, .44f, 0, .54f}, 10, s * .325f, .68f, .04f, .75f, 1, 1.15f, (float) Math.PI + s * .12f, new float[] {.64f, .58f, .52f}, -.12f);     // folded wings
            lathe(ball(4), 12, s * .135f, .70f, .235f, .150f, .155f, .085f, 0, face, -.18f);
            if (awake) {
                lathe(ball(4), 12, s * .135f, .70f, .290f, .105f, .110f, .050f, 0, new float[] {1.15f, .92f, .34f}, -.55f);
                lathe(ball(4), 10, s * .130f, .70f, .325f, .062f, .066f, .030f, 0, dark, 0);
                lathe(ball(2), 6, s * .130f + .022f, .73f, .352f, .017f, .017f, .008f, 0, new float[] {1, 1, 1}, -.9f);
            } else for (int k = -2; k <= 2; k++) lathe(ball(2), 5, s * .135f + k * .038f, .672f + k * k * .0085f, .317f - k * k * .004f, .026f, .013f, .012f, 0, dark, 0);     // a closed eye, curved like a smile
            lathe(ball(3), 6, s * .11f, .02f, .27f, .07f, .035f, .09f, 0, beak, -.1f);
        }
        lathe(new float[] {.045f, 0, .032f, .05f, 0, .11f}, 8, 0, .665f, .325f, 1, 1, .9f, (float) Math.PI, beak, -.2f);
        end(mesh);
    }

    /** The same owl with far fewer points, for the thirty along the branches. */
    private void small() {
        float[] body = {.80f, .76f, .70f}, beak = {.98f, .62f, .16f};
        begin(SMALL);
        lathe(new float[] {.24f, 0, .37f, .30f, .335f, .68f, .17f, .95f, 0, .98f}, 10, 0, 0, 0, 1, 1, .92f, 0, body, -.14f);
        lathe(ball(4), 8, 0, .34f, .13f, .265f, .29f, .235f, 0, new float[] {.96f, .90f, .80f}, -.16f);
        for (int s = -1; s <= 1; s += 2) {
            lathe(new float[] {.075f, 0, 0, .19f}, 5, s * .185f, .86f, .02f, 1, 1, .7f, s * -.42f, body, -.14f);
            lathe(ball(3), 9, s * .135f, .70f, .245f, .150f, .155f, .085f, 0, new float[] {1.15f, .92f, .34f}, -.45f);
            lathe(ball(3), 8, s * .130f, .70f, .315f, .07f, .074f, .035f, 0, new float[] {.09f, .07f, .09f}, 0);
        }
        lathe(new float[] {.045f, 0, 0, .11f}, 5, 0, .665f, .325f, 1, 1, .9f, (float) Math.PI, beak, -.2f);
        end(SMALL);
    }

    // ---- one picture ----
    static final float[] BRANCH = {3.84f, 2.98f};
    static final int PERCHES = 30;
    static float px(int perch) { int k = perch / 2 % 15; return (k + 1) / 2 * (k % 2 == 0 ? 1 : -1) * .64f + (perch % 2 == 0 ? .1f : -.22f); }
    static float wz(float y) { return START - y; }
    private float dusk, ready;

    void picture(Owls g, float dt) {
        float t = g.time;
        solid = all = movingPoints = 0;
        float to = g.progress();
        dusk += (to - dusk) * Math.min(1, dt * .8f);
        light(dusk, EVENING, NIGHT);
        // The sun goes down on the left and the moon comes up on the right.
        boolean moon = dusk > .5f;
        light[7][0] = moon ? 2.9f : -2.7f; light[7][1] = moon ? 4.9f + (dusk - .5f) * 3.3f : 6.3f - dusk * 2.8f; light[7][2] = Math.min(1, Math.abs(dusk - .5f) * 4);
        if (moon) for (int k = 0; k < 3; k++) light[6][k] = NIGHT[6][k];
        int colour = COLOUR[g.who];

        for (Owls.Bird b : g.owls) {
            float[] f = FEATHER[b.kind];
            if (b.is == Owls.Owl.ASLEEP) {
                float s = 1 + .014f * sin(b.t * 1.6);      // breathing
                add(ASLEEP, b.x, rise(b.y), wz(b.y), s, .03f * sin(b.t * .8), -b.x * .07f, 0, f[0], f[1], f[2]);
                if (g.phase == Owls.Phase.AIM && b.note % 3 == 0) doze(b);
            } else {
                float hop = Math.max(0, sin(Math.min(1, b.t / .42f) * Math.PI)) * .35f;
                bird(b.x, rise(b.y) + hop, wz(b.y), 1, .25f * sin(b.t * 24), b.vx * .15f, .9f + .4f * sin(b.t * 30), f);
            }
        }
        for (Owls.Bird b : g.up) {
            float[] f = FEATHER[b.kind];
            boolean room = b.perch < PERCHES;
            float ex = room ? px(b.perch) : (b.note % 2 * 2 - 1) * 7, ey = room ? BRANCH[b.perch % 2] : 6.5f, ez = room ? -9.0f + b.perch % 2 * .2f + .05f : -9, k = Math.min(1, b.t / 1.7f);
            if (k >= 1) { if (room) add(SMALL, ex, ey, ez, .74f, .05f * sin(b.t * 1.1 + b.perch), .35f * sin(b.t * .45 + b.perch * 1.7), 0, f[0], f[1], f[2]); continue; }
            float e = k * k * (3 - 2 * k), x = b.x + (ex - b.x) * e, y = rise(b.y) * (1 - e) + ey * e + .7f * sin(k * Math.PI), z = wz(b.y) + (ez - wz(b.y)) * e;
            bird(x, y, z, 1 - .26f * e, (ex - b.x) * -.06f * sin(k * Math.PI), (ex - b.x) * .1f, .35f + .75f * sin(b.t * 17), f);
            for (int i = 0; i < 4; i++) { float a = i * 1.57f + b.note, d = .3f + k * .9f, s = .05f * (1 - k); feather(b.x + (float) Math.cos(a) * d, rise(b.y) + .7f + .3f * sin(a) + k * .3f - k * k * .8f, wz(b.y) + .3f, s, f); }
        }

        boolean ball = g.phase == Owls.Phase.AIM || g.phase == Owls.Phase.ROLL;
        float cr = (colour >> 16) / 255f * 1.15f, cg = (colour >> 8 & 255) / 255f * 1.15f, cb = (colour & 255) / 255f * 1.15f;
        ready += ((g.carried ? 1 : 0) - ready) * Math.min(1, dt * 7);
        // Held, it lifts, bounces slowly and goes a little way with the hand.
        float hx = ready * g.handX * .3f, hy = ready * (.14f + .1f * g.handY + .08f * Math.abs(sin(g.carry / Owls.BEAT * Math.PI)));
        if (ball && g.by < Owls.FAR) add(WOOL, g.bx + hx, rise(g.by) + Owls.BALL + .01f + hy, wz(g.by), 1, g.phase == Owls.Phase.AIM ? .05f * sin(t * 1.5) : -g.bx * .8f, -g.aim * .1f, -g.by / Owls.BALL, cr, cg, cb);
        // The wool it leaves behind.
        float lx = 0, ly = 0;
        for (int i = 0; i < g.wool.size(); i++) { float[] w = g.wool.get(i); float x = w[0] + .05f * sin(i * .9), y = w[1]; if (i > 0) lane(lx, ly, x, y, .12f, .12f, .02f, colour, .35f); lx = x; ly = y; }
        if (g.phase == Owls.Phase.AIM) {
            // Dashes that creep along the line, ending in an arrow just before the owls.
            float go = t * .8f % .7f;
            for (float y = .75f + go; y < 5; y += .7f) lane(g.aim * y / Owls.AIM, y, g.aim * (y + .38f) / Owls.AIM, y + .38f, .15f, .15f, .03f, colour, .75f);
            lane(g.aim * 5.1f / Owls.AIM, 5.1f, g.aim * 5.7f / Owls.AIM, 5.7f, .62f, .01f, .03f, colour, .75f);
        }
        solid = all;
        // Someone has the ball: light around it.
        if (g.phase == Owls.Phase.AIM && ready > .02f) { float k = ready * .42f; add(QUAD, g.bx + hx, rise(g.by) + Owls.BALL + hy, wz(g.by) - .1f, .98f, 0, 0, 0, .4f * k + cr * k, .4f * k + cg * k, .4f * k + cb * k); }
        for (int i = 0; i < 16; i++) {                      // fireflies, more as it gets dark
            float a = i * 2.4f, on = Math.max(0, sin(t * .7 + i * 1.9)) * Math.min(1, .25f + dusk * 1.3f), s = .13f;
            add(QUAD, (i % 2 * 2 - 1) * (2.7f + i * 37 % 10 * .32f) + .4f * sin(t * .3 + a), .7f + i * 53 % 7 * .26f + .2f * sin(t * .5 + a), 1.5f - i * .62f, s, 0, 0, 0, .95f * on, .85f * on, .35f * on);
        }
    }
    private void bird(float x, float y, float z, float s, float roll, float yaw, float flap, float[] f) {
        add(AWAKE, x, y, z, s, roll, yaw, 0, f[0], f[1], f[2]);
        add(WING, x + .28f * s, y + .62f * s, z - .02f, s * 1.15f, flap, 0, 0, f[0], f[1], f[2]);
        add(WING, x - .28f * s, y + .62f * s, z - .02f, s * 1.15f, (float) Math.PI - flap, 0, 0, f[0], f[1], f[2]);
    }
    private void feather(float x, float y, float z, float s, float[] f) { int c = Math.min(255, (int) (f[0] * 225)) << 16 | Math.min(255, (int) (f[1] * 215)) << 8 | Math.min(255, (int) (f[2] * 200)); strip(x, y - s, z, x + s * .6f, y, z, .001f, s, 0, c, .4f); strip(x + s * .6f, y, z, x, y + s, z, s, .001f, 0, c, .4f); }
    /** A small z floating up from a sleeper. */
    private void doze(Owls.Bird b) {
        float k = (b.t * .32f + b.note * .21f) % 1, s = .10f + .10f * k, x = b.x + .28f + .18f * k + .04f * sin(k * 9), y = rise(b.y) + .92f + .5f * k, z = wz(b.y) + .5f, w = .042f * (1 - k * k);
        strip(x, y + s, z, x + s, y + s, z, w, w, 0, 0xe4edff, .3f); strip(x + s, y + s, z, x, y, z, w, w, 0, 0xe4edff, .3f); strip(x, y, z, x + s, y, z, w, w, 0, 0xe4edff, .3f);
    }
    /** A strip lying on the lane. */
    private void lane(float x, float y, float x2, float y2, float w, float w2, float up, int c, float glow) {
        float dx = x2 - x, dy = y2 - y, d = (float) Math.sqrt(dx * dx + dy * dy);
        if (d < 1e-5f) return;
        float a = dy / d / 2, b = -dx / d / 2;
        float[][] p = {{x - a * w, y - b * w}, {x2 - a * w2, y2 - b * w2}, {x + a * w, y + b * w}, {x2 + a * w2, y2 + b * w2}};
        for (int i : new int[] {0, 2, 1, 2, 3, 1}) put(p[i][0], up + rise(p[i][1]), wz(p[i][1]), 0, .1f, c, glow);
    }
}
