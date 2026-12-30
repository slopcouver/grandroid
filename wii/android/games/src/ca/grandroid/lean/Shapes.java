package ca.grandroid.lean;

import java.util.Arrays;

/**
 * What every game's 3D picture is made with: shaders, light, turned shapes and the list of things to draw. No Android in here.
 * Every point is 10 numbers: place, normal, colour, and one more: above 0 it sways in the wind, below 0 it glows by itself.
 * Mesh 0 is the land.
 */
abstract class Shapes {
    static final int SIZE = 10, W = 854, H = 480;
    int water = -1;                                        // which mesh is water, if any
    abstract float[] view();
    /** Object, water, sky, glow and full-screen effect, in that order; the vertex half of the first and of the last two. */
    String[] shaders() { return new String[] {OBJECT_V, OBJECT_F, WATER_F, FULL_V, SKY_F, GLOW_F, EFFECT_F}; }

    // ---- shaders ----
    private static final String V3 = "#version 300 es\n", LIGHTS = "uniform vec3 top; uniform vec3 hor; uniform vec3 key; uniform vec3 skyl; uniform vec3 gnd; uniform vec3 haze; uniform vec3 sunc; uniform vec3 sun;\n";
    static final String OBJECT_V = V3 + "precision highp float; layout(location=0) in vec3 p; layout(location=1) in vec3 n; layout(location=2) in vec4 c;\n"
        + "uniform mat4 view; uniform mat4 model; uniform float time; out vec3 at; out vec3 nor; out vec4 col;\n"
        + "void main() { vec4 w = model * vec4(p, 1.0); w.x += sin(time * 1.4 + w.x * 1.3 + w.z * 0.7) * max(c.w, 0.0); at = w.xyz; nor = mat3(model) * n; col = c; gl_Position = view * w; }\n";
    static final String OBJECT_F = V3 + "precision mediump float; in highp vec3 at; in vec3 nor; in vec4 col; uniform vec3 tint; " + LIGHTS + "out vec4 o;\n"
        + "void main() { vec3 n = normalize(nor); if (!gl_FrontFacing) n = -n; highp vec3 e = vec3(0.0, 1.7, 11.0) - at; highp float far = length(e); vec3 v = vec3(e / far), base = col.rgb * tint;\n"
        + "  vec3 side = normalize(vec3(sun.x * 0.12, 0.65, 0.62)); float rim = pow(1.0 - max(dot(n, v), 0.0), 3.0);\n"
        + "  vec3 c = base * (mix(gnd, skyl, n.y * 0.5 + 0.5) + key * max(dot(n, side), 0.0) + vec3(max(-col.w, 0.0))) + sunc * base * rim * 0.7;\n"
        + "  o = vec4(mix(c, haze, 1.0 - exp(-float(far) * 0.011)), 1.0); }\n";
    /** The lake: sky colour by angle, small moving ripples, and the sun's path of light. */
    static final String WATER_F = V3 + "precision highp float; in vec3 at; in vec3 nor; in vec4 col; uniform float time; " + LIGHTS + "out vec4 o;\n"
        + "void main() { vec3 e = at - vec3(0.0, 1.7, 11.0), v = normalize(e); vec2 q = at.xz; float a = sin(q.x * 2.1 + q.y * 1.3 + time * 0.9) + sin(q.x * -1.3 + q.y * 2.7 - time * 1.2), b = sin(q.y * 4.3 + q.x * 0.7 + time * 1.7);\n"
        + "  vec3 n = normalize(vec3(a * 0.02, 1.0, b * 0.035)), r = reflect(v, n), s = normalize(vec3(sun.x, max(sun.y - 1.7, 0.25), -11.0));\n"
        + "  vec3 c = mix(top, hor, pow(1.0 - clamp(r.y, 0.0, 1.0), 5.0)) * 0.82; c += sunc * pow(max(dot(r, s), 0.0), 260.0) * 1.3 * sun.z;\n"
        + "  o = vec4(mix(c, haze, 1.0 - exp(-length(e) * 0.011)), 1.0); }\n";
    static final String FULL_V = V3 + "out highp vec2 uv; void main() { vec2 q = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2)); uv = q; gl_Position = vec4(q * 2.0 - 1.0, 1.0, 1.0); }\n";
    static final String SKY_F = V3 + "precision highp float; in vec2 uv; " + LIGHTS + "out vec4 o;\n"
        + "void main() { vec2 q = uv * vec2(12.8, 7.2) - vec2(6.4, 0.0); float h = clamp((q.y - 1.5) / 5.7, 0.0, 1.0), d = distance(q, sun.xy);\n"
        + "  vec3 c = mix(hor, top, pow(h, 0.62)); c += sunc * (exp(-d * 0.75) * 0.42 * sun.z); c = mix(c, min(sunc * 1.25, 1.0), 1.0 - smoothstep(0.46, 0.5, d)); o = vec4(c, 1.0); }\n";
    /** Soft round light around things to catch. The colour holds the place within the square. */
    static final String GLOW_F = V3 + "precision mediump float; in vec3 nor; in vec4 col; uniform vec3 tint; out vec4 o; void main() { float a = max(1.0 - dot(col.xy, col.xy), 0.0); o = vec4(tint * a * a, 0.0); }\n";
    static final String EFFECT_F = V3 + "precision mediump float; in highp vec2 uv; uniform sampler2D tex; uniform highp vec2 px; uniform vec3 grade; out vec4 o;\n"
        + "void main() { vec3 c = texture(tex, uv).rgb, g = vec3(0.0); for (int i = 0; i < 8; i++) { float a = float(i) * 0.7854; g += max(texture(tex, uv + px * vec2(cos(a), sin(a)) * 4.0).rgb - 0.86, 0.0); }\n"
        + "  c += g * 0.16; vec2 q = vec2(uv) - 0.5; c = pow(clamp((c * (1.0 - dot(q, q) * 0.45) - grade.x) / (1.0 - grade.x), 0.0, 1.0), vec3(grade.y));\n"
        + "  o = vec4(mix(vec3(dot(c, vec3(0.2126, 0.7152, 0.0722))), c, grade.z), 1.0); }\n";

    // ---- light through the evening: d is 0 at the start of a round and 1 at dusk ----
    static final String[] LIGHT = {"top", "hor", "key", "skyl", "gnd", "haze", "sunc", "sun"};
    private static final float[][] DAY = {{.34f, .62f, .92f}, {1.0f, .88f, .70f}, {.98f, .86f, .68f}, {.62f, .72f, .84f}, {.44f, .42f, .34f}, {.76f, .77f, .74f}, {1, .90f, .66f}},
        DUSK = {{.42f, .46f, .84f}, {1.0f, .70f, .62f}, {.86f, .72f, .74f}, {.62f, .64f, .86f}, {.36f, .32f, .39f}, {.80f, .64f, .72f}, {1, .74f, .46f}};
    final float[][] light = new float[8][3];
    void light(float d) { light(d, DAY, DUSK); }
    void light(float d, float[][] DAY, float[][] DUSK) {
        float e = d * d * (3 - 2 * d);
        for (int i = 0; i < 7; i++) for (int k = 0; k < 3; k++) light[i][k] = DAY[i][k] + (DUSK[i][k] - DAY[i][k]) * e;
        light[7][0] = 3.4f; light[7][1] = 3.9f - d * 3; light[7][2] = Math.max(0, Math.min(1, (light[7][1] - .9f) / 1.4f));     // where the sun is, and how much still shows
    }

    // ---- building shapes ----
    Shapes(int meshes, int most) { first = new int[meshes]; count = new int[meshes]; mesh = new int[most]; model = new float[most][16]; tint = new float[most][3]; }
    float[] v = new float[1 << 20];
    private int[] ix = new int[1 << 18];
    int nv, ni;
    final int[] first, count;
    float[] points() { return Arrays.copyOf(v, nv * SIZE); }
    int[] corners() { return Arrays.copyOf(ix, ni); }

    int point(float x, float y, float z, float a, float b, float c, float r, float g, float bl, float w) {
        if ((nv + 1) * SIZE > v.length) v = Arrays.copyOf(v, v.length * 2);
        float l = (float) Math.sqrt(a * a + b * b + c * c);
        if (l == 0) l = 1;
        float[] q = {x, y, z, a / l, b / l, c / l, r, g, bl, w};
        System.arraycopy(q, 0, v, nv * SIZE, SIZE);
        return nv++;
    }
    void tri(int a, int b, int c) { if (ni + 3 > ix.length) ix = Arrays.copyOf(ix, ix.length * 2); ix[ni++] = a; ix[ni++] = b; ix[ni++] = c; }
    void begin(int mesh) { first[mesh] = ni; }
    void end(int mesh) { count[mesh] = ni - first[mesh]; }

    /** A turned shape, like a vase: radius and height pairs from the bottom up, moved, stretched and tipped sideways by lean. */
    void lathe(float[] rh, int sides, float x, float y, float z, float sx, float sy, float sz, float lean, float[] c, float w) {
        int n = rh.length / 2, base = nv;
        float cl = (float) Math.cos(lean), sl = (float) Math.sin(lean);
        for (int i = 0; i < n; i++) {
            int p = Math.max(0, i - 1), q = Math.min(n - 1, i + 1);
            float dr = rh[q * 2] - rh[p * 2], dh = rh[q * 2 + 1] - rh[p * 2 + 1];
            for (int s = 0; s <= sides; s++) {
                double a = s * 2 * Math.PI / sides;
                float ca = (float) Math.cos(a), sa = (float) Math.sin(a), px = rh[i * 2] * ca * sx, py = rh[i * 2 + 1] * sy, pz = rh[i * 2] * sa * sz;
                float nx = dh * ca / sx, ny = -dr / sy, nz = dh * sa / sz;
                point(x + px * cl - py * sl, y + px * sl + py * cl, z + pz, nx * cl - ny * sl, nx * sl + ny * cl, nz, c[0], c[1], c[2], w);
            }
        }
        for (int i = 0; i < n - 1; i++) for (int s = 0; s < sides; s++) {
            int a = base + i * (sides + 1) + s, b = a + sides + 1;
            if (rh[i * 2] > 0) tri(a, b, a + 1);
            if (rh[i * 2 + 2] > 0) tri(a + 1, b, b + 1);
        }
    }
    static float[] ball(int rows) { float[] f = new float[(rows + 1) * 2]; for (int i = 0; i <= rows; i++) { double a = Math.PI * i / rows; f[i * 2] = (float) Math.sin(a); f[i * 2 + 1] = (float) -Math.cos(a); } return f; }
    static float[] rgb(int h) { return new float[] {(h >> 16) / 255f, (h >> 8 & 255) / 255f, (h & 255) / 255f}; }
    static float smooth(float a, float b, float x) { float t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t); }
    static float sin(double a) { return (float) Math.sin(a); }

    static void mix(float[] a, float[] b, float t) { for (int i = 0; i < 3; i++) a[i] += (b[i] - a[i]) * t; }

    // ---- one picture ----
    final int[] mesh;
    final float[][] model, tint;
    int solid, all;                                        // draws 0..solid are ordinary; solid..all are soft light, drawn last
    final float[] moving = new float[SIZE * 9000];         // tails, strings and sparkles: rebuilt for each picture, three points per triangle
    int movingPoints;
    void add(int m, float x, float y, float z, float s, float roll, float yaw, float pitch, float r, float g, float b) {
        if (all == mesh.length) return;
        float cr = (float) Math.cos(roll) * s, sr = (float) Math.sin(roll) * s, cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw), cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        float[] q = model[all];                            // yaw * pitch * roll
        q[0] = cy * cr + sy * sp * sr; q[1] = cp * sr; q[2] = -sy * cr + cy * sp * sr; q[3] = 0;
        q[4] = -cy * sr + sy * sp * cr; q[5] = cp * cr; q[6] = sy * sr + cy * sp * cr; q[7] = 0;
        q[8] = sy * cp * s; q[9] = -sp * s; q[10] = cy * cp * s; q[11] = 0;
        q[12] = x; q[13] = y; q[14] = z; q[15] = 1;
        tint[all][0] = r; tint[all][1] = g; tint[all][2] = b;
        mesh[all++] = m;
    }
    void put(float x, float y, float z, float nx, float nz, int c, float glow) {
        if (movingPoints * SIZE >= moving.length) return;
        int k = movingPoints++ * SIZE;
        moving[k] = x; moving[k + 1] = y; moving[k + 2] = z; moving[k + 3] = nx; moving[k + 4] = .2f; moving[k + 5] = nz;
        moving[k + 6] = (c >> 16 & 255) / 255f; moving[k + 7] = (c >> 8 & 255) / 255f; moving[k + 8] = (c & 255) / 255f; moving[k + 9] = -glow;
    }
    /** A flat strip from one point to the next, facing the camera. */
    void strip(float x, float y, float z, float x2, float y2, float z2, float w, float w2, float nx, int c, float glow) {
        float dx = x2 - x, dy = y2 - y, d = (float) Math.sqrt(dx * dx + dy * dy);
        if (d < 1e-5f) return;
        float a = -dy / d / 2, b = dx / d / 2;
        put(x - a * w, y - b * w, z, nx, 1, c, glow); put(x2 - a * w2, y2 - b * w2, z2, nx, 1, c, glow); put(x + a * w, y + b * w, z, nx, 1, c, glow);
        put(x + a * w, y + b * w, z, nx, 1, c, glow); put(x2 - a * w2, y2 - b * w2, z2, nx, 1, c, glow); put(x2 + a * w2, y2 + b * w2, z2, nx, 1, c, glow);
    }

}
