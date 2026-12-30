package ca.grandroid.lean;

import java.util.Random;

/**
 * Maple Harbour, for Ducks in a Row: the water at dusk. All drawn here, from no photo.
 * The outlines are worked out from real heights
 * (MRDEM-30, Natural Resources Canada, Open Government Licence - Canada), then drawn taller, the mountains more than the island.
 * The moon rises there in winter; the sun goes down behind you and lights the snow. No Android in here.
 */
abstract class Coast extends Flock {
    static final int LAND = 0, OWL = 1, WING = 2, WATER = 3, BOARD = 4, STAR = 5, SALMON = 6, DUCK = 7, QUAD = 8, HAT = 9, FOOT = 10, SHORE = 11, ROCK = 12, EAGLE = 13, SPAN = 14, ORCA = 15, SUP = 16, CANOE = 17, MESHES = 18;
    static final float LONG = 36, AWAY = -84;              // one stretch of shore, repeated; how far off the mountains stand
    // Hundredths of a degree above the water, every half degree from 4 to 80 degrees east of north.
    private static final String NEAR = "70 70 70 70 69 69 59 59 62 64 68 72 72 72 78 79 83 83 84 84 84 80 80 77 76 80 80 80 80 80 85 87 90 90 90 91 91 91 92 102 102 101 106 109 109 108 110 110 107 108 111 111 111 110 112 112 114 116 118 120 125 126 125 125 126 131 131 131 131 131 131 132 131 131 129 131 132 132 133 135 135 135 133 135 135 135 134 134 134 132 131 133 136 141 141 141 141 139 141 141 143 143 143 141 139 137 137 139 139 137 132 132 132 133 133 133 131 130 128 128 120 119 119 119 117 115 115 115 115 114 111 98 97 90 70 55 53 33 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0",
        FAR = "118 115 110 106 115 101 105 112 105 101 110 104 103 114 112 100 113 108 108 92 79 73 80 96 121 118 121 127 127 127 136 141 132 146 127 135 132 147 141 145 158 161 141 139 162 168 153 141 169 176 174 168 153 139 120 139 137 158 152 159 155 156 152 153 153 144 146 140 129 128 124 131 143 144 137 126 107 106 125 132 129 119 110 129 139 134 136 130 146 149 149 146 130 131 136 135 124 121 118 133 160 170 148 144 158 150 141 154 165 157 125 113 128 127 135 139 133 131 131 143 126 145 138 131 133 154 145 136 135 134 137 143 115 124 125 124 136 136 124 105 108 104 96 102 140 119 109 106 110 116 124 126 128";
    private static float[] read(String s) { String[] w = s.split(" "); float[] f = new float[w.length]; for (int i = 0; i < f.length; i++) f[i] = Integer.parseInt(w[i]) / 100f; return f; }
    /** Where a direction is on the far line: the whole picture is 70 degrees wide, squeezed a little. */
    static float line(float east) { return (east - 41) / 35 * 45.6f; }
    private static final float[] fir = {.07f, .24f, .22f}, bark = {.34f, .28f, .25f}, white = {.96f, .96f, .94f}, brown = {.34f, .22f, .17f}, black = {.10f, .12f, .19f};

    Coast(int most) { super(MESHES, most); }

    /** Mountains with evening light on the snow, then the island, low and dark, with firs along its top. */
    void mountains() {
        float[] far = read(FAR), near = read(NEAR);
        Random r = new Random(11);
        // One range, made as land with depth: the crest follows the real outline, drawn stronger, and ridges come down from it towards you, so neighbours share their shoulders.
        // Snow lies only on the upper part; under it are dark slopes. The last light comes from the left.
        int cols = 230, rows = 20, base = nv, n;
        float wide = 124, front = AWAY - 1, deep = 22;
        for (int i = 0; i <= cols; i++) for (int j = 0; j <= rows; j++) {
            float x = (i / (float) cols - .5f) * wide, z = front - deep * j / rows, e = .45f, y = land(x, z, far), dx = (land(x + e, z, far) - land(x - e, z, far)) / (2 * e), dz = (land(x, z - e, far) - land(x, z + e, far)) / (2 * e);
            float len = (float) Math.sqrt(1 + dx * dx + dz * dz), sun = smooth(-.10f, .78f, (.66f * dx + .42f + .30f * dz) / len);
            float edge = 4.3f + 1.5f * (noise(x * .33f, z * .3f + 20) - .5f) + 1.1f * (noise(x * 1.1f, z * .9f + 40) - .5f), snow = smooth(edge - .45f, edge + .45f, y);
            float[] q = {.10f + .07f * sun, .125f + .07f * sun, .25f + .10f * sun}, c = {.37f, .44f, .68f}; mix(c, new float[] {1.0f, .82f, .77f}, sun); mix(q, c, snow);
            point(x, y, z, 0, .3f, 1, q[0], q[1], q[2], -.15f - (.50f + .60f * sun) * snow);
        }
        for (int i = 0; i < cols; i++) for (int j = 0; j < rows; j++) { int a = base + i * (rows + 1) + j, b = a + rows + 1; if ((i + j) % 2 == 0) { tri(a, b, a + 1); tri(a + 1, b, b + 1); } else { tri(a, b, b + 1); tri(a, b + 1, a + 1); } }
        n = far.length;
        float[] dark = {.03f, .10f, .13f};
        for (int k = 0; k < (n - 1) * 3; k++) {            // three firs to a half degree
            float i = k / 3f, a = height(near, i), b = height(near, i + 1 / 3f), m = height(near, i + 1 / 6f);
            if (m < .05f) continue;
            float x = line(4 + i * .5f), x2 = line(4 + (i + 1 / 3f) * .5f), top = (.12f + .34f * r.nextFloat()) * Math.min(1, m * 2);
            int q = point(x, 0, AWAY + 2, 0, .2f, 1, dark[0], dark[1], dark[2], 0);
            point(x2, 0, AWAY + 2, 0, .2f, 1, dark[0], dark[1], dark[2], 0); point(x, a * 1.75f, AWAY + 2, 0, .2f, 1, dark[0], dark[1], dark[2], 0); point(x2, b * 1.75f, AWAY + 2, 0, .2f, 1, dark[0], dark[1], dark[2], 0); point((x + x2) / 2, m * 1.75f + top, AWAY + 2, 0, .2f, 1, dark[0], dark[1], dark[2], 0);
            tri(q, q + 1, q + 2); tri(q + 2, q + 1, q + 3); tri(q + 2, q + 3, q + 4);
        }
        slab(CAPE - .11f, CAPE + .11f, 0, 1.0f, AWAY + 2, AWAY + 2.3f, white, -.7f); slab(CAPE - .16f, CAPE + .16f, .86f, 1.12f, AWAY + 2, AWAY + 2.4f, new float[] {.9f, .25f, .2f}, -.7f);      // the cape lighthouse
    }
    /** How high the land is out there. */
    private static float land(float x, float z, float[] far) {
        float u = (AWAY - 1 - z) / 22, way = x * 91 / (7 - z) / 45.6f * 35 + 41, i = Math.max(1.5f, Math.min(far.length - 2.6f, (way - 4) * 2)), crest = 0;
        for (int k = -3; k <= 3; k++) crest += height(far, Math.max(0, Math.min(far.length - 1, i + k * .5f))) / 7;
        crest = 3.6f + (crest - .95f) * 8.5f + 1.6f * (noise(x * .16f, 70) - .5f);
        float wx = x + 2.2f * (noise(x * .22f, z * .22f + 5) - .5f) * 2, wz = z + 2.2f * (noise(x * .22f + 9, z * .22f) - .5f) * 2, a = 1 - Math.abs(2 * noise(wx * .24f, wz * .13f) - 1), b = 1 - Math.abs(2 * noise(wx * .55f + 7, wz * .32f) - 1), c = 1 - Math.abs(2 * noise(wx * 1.25f, wz * .8f + 3) - 1);
        float rise = smooth(0, .80f, u), rough = .56f * a + .29f * b * (.4f + .6f * a) + .15f * c;
        return -.6f + (crest + .8f) * rise * (.52f + .62f * rough) * smooth(1.25f, .95f, u) + .9f * rough * smooth(0, .12f, u) * (1 - rise);
    }
    private static float noise(float x, float y) { int i = (int) Math.floor(x), j = (int) Math.floor(y); float u = x - i, v = y - j; u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v); return (hash(i, j) * (1 - u) + hash(i + 1, j) * u) * (1 - v) + (hash(i, j + 1) * (1 - u) + hash(i + 1, j + 1) * u) * v; }
    private static float hash(int i, int j) { int k = i * 374761393 + j * 668265263; k = (k ^ k >>> 13) * 1274126177; return ((k ^ k >>> 16) & 0xffff) / 65535f; }
    static final float CAPE = line(71.5f);
    private static float height(float[] h, float i) { int a = Math.min(h.length - 1, (int) i), b = Math.min(h.length - 1, a + 1); return h[a] + (h[b] - h[a]) * (i - a); }

    /** One stretch of the near shore, from z 0 to -LONG: a stony beach, logs, and firs. */
    void shore() {
        Random r = new Random(4);
        float[][] land = {{-11.6f, -.12f, .30f, .32f, .36f}, {-12.6f, .18f, .56f, .52f, .52f}, {-15.5f, .75f, .60f, .55f, .52f}, {-17, 1.25f, .16f, .30f, .24f}, {-34, 2.2f, .10f, .22f, .20f}};
        int base = nv, n = 12;
        for (int j = 0; j <= n; j++) for (float[] q : land) point(q[0] + (q == land[4] ? 0 : .7f * sin(j * 2 * Math.PI / n * 2) + .4f * sin(j * 2 * Math.PI / n * 5)), q[1], -LONG * j / n, .35f, 1, 0, q[2], q[3], q[4], 0);
        for (int j = 0; j < n; j++) for (int i = 0; i < 4; i++) { int a = base + j * 5 + i, b = a + 5; tri(a, b, a + 1); tri(a + 1, b, b + 1); }
        for (int i = 0; i < 26; i++) firTree(-17.8f - r.nextFloat() * 9 - (i % 3) * 1.5f, 1.2f, -LONG * (i + .5f) / 26, .55f + r.nextFloat() * .5f);
        for (int i = 0; i < 6; i++) lathe(new float[] {.16f, 0, .13f, 2.4f + r.nextFloat() * 2, 0, 4.4f}, 6, -13.4f - r.nextFloat(), .55f, -LONG * (i + .4f) / 6, 1, 1, 1, 1.35f + r.nextFloat() * .3f, new float[] {.72f, .66f, .60f}, 0);      // logs
    }
    private void firTree(float x, float y, float z, float s) {
        lathe(new float[] {.16f, 0, .12f, 1.2f}, 5, x, y, z, s, s, s, 0, bark, 0);
        lathe(new float[] {1.25f, .9f, .50f, 2.5f, .98f, 2.3f, .34f, 3.9f, .70f, 3.7f, .20f, 5.2f, .40f, 5.0f, 0, 6.6f}, 7, x, y, z, s, s, s, 0, fir, 0);
    }
    /** The Big Rock: a boulder ten metres high, left plain, on a point of the beach, with a bare tree beside it. */
    void bigRock() {
        lathe(new float[] {5.4f, -.15f, 4.7f, .16f, 2.5f, .34f, 0, .4f}, 22, -3.1f, 0, 0, 1, 1, 1.25f, 0, new float[] {.56f, .52f, .51f}, 0);
        Random r = new Random(8);
        int rows = 12, sides = 20, base = nv;
        float[] lump = new float[10];
        for (int i = 0; i < 10; i++) lump[i] = r.nextFloat() * 6.28f;
        for (int j = 0; j <= rows; j++) for (int s = 0; s <= sides; s++) {
            double a = (s % sides) * 2 * Math.PI / sides, b = j * Math.PI / rows;
            float ny = -(float) Math.cos(b), ring = (float) Math.sin(b), nx = ring * (float) Math.cos(a), nz = ring * sin(a);
            float k = 1 + .085f * sin(nx * 3.1 + lump[0]) * sin(ny * 2.7 + lump[1]) + .06f * sin(nz * 4.3 + lump[2] + ny * 2) + .035f * sin(nx * 8 + ny * 5 + lump[3]) + .02f * sin(ny * 13 + nz * 9);
            float square = (float) Math.pow(ring, .86) / Math.max(.001f, ring), g = .74f + .16f * sin(nx * 5 + ny * 7 + lump[4]) * sin(nz * 6 + lump[5]) + .06f * (r.nextFloat() - .5f), y = 2.0f + 2.5f * ny * k;
            float[] c = {g, g * .97f, g * .96f}; mix(c, new float[] {.30f, .40f, .24f}, smooth(.80f, .97f, ny + .1f * sin(nx * 9))); mix(c, new float[] {.24f, .25f, .27f}, smooth(1.0f, .35f, y));      // a little moss on top, dark at the foot
            point(nx * 2.75f * k * square, y, nz * 2.7f * k * square, nx, ny * .8f, nz, c[0], c[1], c[2], -.05f);
        }
        for (int j = 0; j < rows; j++) for (int s = 0; s < sides; s++) { int a = base + j * (sides + 1) + s, b = a + sides + 1; tri(a, b, a + 1); tri(a + 1, b, b + 1); }
        lathe(new float[] {.24f, 0, .15f, 3.4f, .07f, 5.6f, 0, 5.7f}, 7, -4.2f, .2f, -1.5f, 1, 1, 1, .05f, bark, -.15f);      // the bare tree
        lathe(new float[] {.08f, 0, .03f, 1.5f, 0, 1.55f}, 5, -4.35f, 3.4f, -1.5f, 1, 1, 1, 1.0f, bark, -.15f); lathe(new float[] {.07f, 0, .03f, 1.2f, 0, 1.25f}, 5, -4.4f, 4.3f, -1.5f, 1, 1, 1, -1.05f, bark, -.15f);
    }
    /** A star that has come down to float on the water, facing you. */
    void star() {
        for (int f = -1; f <= 1; f += 2) {
            int mid = point(0, 0, f * .14f, 0, 0, f, 1, .90f, .52f, -.85f);
            for (int i = 0; i <= 10; i++) { double a = Math.PI / 2 + i * Math.PI / 5; float d = i % 2 == 0 ? .46f : .21f; point(d * (float) Math.cos(a), d * sin(a), 0, .4f * (float) Math.cos(a), .4f * sin(a), f, 1, .74f, .24f, -.6f); }
            for (int i = 1; i <= 10; i++) if (f > 0) tri(mid, mid + i, mid + i + 1); else tri(mid, mid + i + 1, mid + i);
        }
    }
    /** Silver, with a pink stripe and a green back. Swims away from you, head at -z. */
    void salmon() {
        float[] silver = {.84f, .90f, .95f}, back = {.22f, .50f, .48f}, pink = {1, .48f, .52f};
        lathe(ball(8), 12, 0, 0, 0, .13f, .19f, .56f, 0, silver, -.35f);
        lathe(ball(6), 10, 0, .06f, .01f, .115f, .15f, .53f, 0, back, -.2f);
        for (int s = -1; s <= 1; s += 2) { lathe(ball(5), 8, s * .055f, .0f, .02f, .09f, .055f, .44f, 0, pink, -.4f); lathe(new float[] {.02f, 0, .11f, .24f, 0, .28f}, 6, 0, 0, .50f, .45f, 1, 1, s * .8f, back, -.3f); lathe(ball(3), 6, s * .10f, .05f, -.38f, .03f, .035f, .035f, 0, new float[] {.06f, .06f, .08f}, 0); }
        lathe(new float[] {.12f, 0, .07f, .12f, 0, .15f}, 6, 0, .16f, .02f, .22f, 1, 1.2f, 0, back, -.3f);
    }
    /** A young merganser, the river's own duck: long and low in the water, with a small brown-red head and a pointed crest. Swims away from you, on 0. */
    void duckling() {
        float[] cream = {.97f, .90f, .72f}, back = {.68f, .52f, .38f}, head = {.74f, .31f, .17f}, bill = {.95f, .42f, .20f};
        lathe(ball(8), 14, 0, .09f, .02f, .165f, .115f, .43f, 0, cream, -.14f);
        lathe(ball(7), 12, 0, .125f, .05f, .125f, .10f, .39f, 0, back, -.10f);
        lathe(ball(5), 8, 0, .18f, -.30f, .066f, .11f, .075f, 0, cream, -.14f);                                      // neck
        lathe(ball(7), 10, 0, .290f, -.35f, .094f, .088f, .120f, 0, head, -.22f);
        lathe(ball(4), 8, 0, .270f, -.50f, .024f, .020f, .11f, 0, bill, -.2f);
        for (int i = 0; i < 3; i++) thorn(0, .345f - i * .035f, -.30f + i * .02f, .034f, 0, .440f - i * .080f, -.105f + i * .02f, head, -.26f);      // the crest, blown back
        thorn(0, .12f, .38f, .075f, 0, .175f, .60f, back, -.10f);                                                    // tail
        for (int s = -1; s <= 1; s += 2) { lathe(ball(4), 8, s * .125f, .135f, .08f, .045f, .06f, .25f, 0, back, -.06f); lathe(ball(3), 6, s * .072f, .258f, -.38f, .032f, .026f, .055f, 0, white, -.15f); lathe(ball(3), 6, s * .080f, .308f, -.40f, .017f, .02f, .017f, 0, new float[] {.08f, .07f, .09f}, 0); }
    }
    /** A flat-sided spike from a foot to a point. */
    private void thorn(float x, float y, float z, float w, float px, float py, float pz, float[] c, float glow) {
        int a = nv; point(x - w, y, z, -1, .3f, .2f, c[0], c[1], c[2], glow); point(x + w, y, z, 1, .3f, .2f, c[0], c[1], c[2], glow); point(x, y + w * 1.2f, z, 0, 1, .2f, c[0], c[1], c[2], glow); point(x, y - w, z, 0, -.4f, 1, c[0], c[1], c[2], glow); point(px, py, pz, 0, .5f, .8f, c[0], c[1], c[2], glow);
        tri(a, a + 2, a + 4); tri(a + 2, a + 1, a + 4); tri(a + 1, a + 3, a + 4); tri(a + 3, a, a + 4);
        tri(a, a + 4, a + 2); tri(a + 2, a + 4, a + 1);
    }
    /** A bald eagle's body, flying to the left. Its wings are drawn apart, so they can move. */
    void eagle() {
        lathe(ball(7), 10, 0, 0, 0, .56f, .17f, .17f, 0, brown, -.25f);
        lathe(ball(6), 10, -.60f, .06f, 0, .17f, .13f, .13f, 0, white, -.6f);
        lathe(ball(4), 8, -.79f, .03f, 0, .09f, .045f, .045f, 0, new float[] {1, .74f, .16f}, -.5f);
        int a = point(.42f, .02f, .10f, 0, 1, .4f, .96f, .96f, .94f, -.6f); point(.42f, .02f, -.10f, 0, 1, .4f, .96f, .96f, .94f, -.6f); point(.95f, .0f, .26f, 0, 1, .4f, .96f, .96f, .94f, -.6f); point(.95f, .0f, -.26f, 0, 1, .4f, .96f, .96f, .94f, -.6f); tri(a, a + 2, a + 1); tri(a + 1, a + 2, a + 3);
    }
    /** One wing, out along z, with open feathers at its end. */
    void span() {
        float[][] edge = {{0, -.30f, .34f}, {.8f, -.36f, .34f}, {1.5f, -.28f, .30f}, {1.9f, -.18f, .24f}};
        int base = nv; float g = -.22f;
        for (float[] e : edge) { point(e[1], 0, e[0], 0, 1, .3f, brown[0], brown[1], brown[2], g); point(e[2], 0, e[0], 0, 1, .3f, brown[0] * .8f, brown[1] * .8f, brown[2] * .8f, g); }
        for (int i = 0; i < 3; i++) { int a = base + i * 2; tri(a, a + 2, a + 1); tri(a + 1, a + 2, a + 3); }
        for (int i = 0; i < 5; i++) { float x = -.18f + i * .085f; int a = point(x, 0, 1.88f, 0, 1, .3f, brown[0], brown[1], brown[2], g); point(x + .07f, 0, 1.88f, 0, 1, .3f, brown[0], brown[1], brown[2], g); point(x - .06f + i * .04f, .05f, 2.45f - Math.abs(i - 1.5f) * .09f, 0, 1, .3f, brown[0], brown[1], brown[2], g); tri(a, a + 1, a + 2); }
    }
    /** Head at -z, its back at 0: a tall fin, a white patch behind the eye, white below, a grey saddle. */
    void orca() {
        float[] skin = {.13f, .16f, .25f}, pale = {.60f, .66f, .76f};
        lathe(ball(14), 18, 0, -.62f, 0, .62f, .64f, 2.3f, 0, skin, -.10f);
        lathe(ball(8), 12, 0, -.60f, 1.75f, .26f, .32f, 1.45f, 0, skin, -.10f);
        for (int s = -1; s <= 1; s += 2) {
            lathe(ball(6), 12, s * .43f, -.36f, -1.25f, .10f, .15f, .42f, 0, white, -.75f);                          // eye patch
            lathe(ball(6), 12, s * .30f, -1.00f, -1.15f, .30f, .24f, .95f, 0, white, -.45f);                         // chin
            lathe(ball(5), 10, s * .22f, -.13f, .82f, .22f, .13f, .42f, 0, pale, -.25f);                             // saddle
            float[][] tail = {{0, -.55f, 2.85f}, {s * .95f, -.50f, 3.45f}, {0, -.55f, 3.25f}}; int a = nv; for (float[] p : tail) point(p[0], p[1], p[2], 0, 1, .2f, skin[0], skin[1], skin[2], -.10f); tri(a, a + 1, a + 2); tri(a, a + 2, a + 1);
        }
        float[][] fin = {{.10f, -.06f, -.55f}, {-.10f, -.06f, -.55f}, {0, -.06f, .62f}, {0, 1.95f, .62f}, {0, 1.1f, .40f}, {.07f, .95f, .0f}, {-.07f, .95f, .0f}};
        for (int s = 0; s < 2; s++) { int b = nv; for (float[] p : fin) point(p[0], p[1], p[2], s == 0 ? 1 : -1, .25f, 0, skin[0], skin[1], skin[2], -.10f); if (s == 0) { tri(b, b + 2, b + 4); tri(b, b + 4, b + 5); tri(b + 5, b + 4, b + 3); } else { tri(b + 1, b + 4, b + 2); tri(b + 1, b + 6, b + 4); tri(b + 6, b + 3, b + 4); } }
    }
}
