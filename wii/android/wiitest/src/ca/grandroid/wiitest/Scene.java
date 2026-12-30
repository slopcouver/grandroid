package ca.grandroid.wiitest;

/** The graphics test's picture: shapes, positions and shaders. No Android in here, so the same picture can be checked in a browser. */
public final class Scene {
    static final int RINGS = 25, SIDES = 20, PER_OBJECT = RINGS * SIDES * 2;      // 1000 triangles each

    static final String HEAD = "#version 300 es\nprecision highp float;\n";
    static final String OBJECT_V = HEAD + "layout(location=0) in vec3 p; layout(location=1) in vec3 n; layout(location=2) in vec2 t;\n"
        + "uniform mat4 view; uniform mat4 model; out vec3 at; out vec3 nor; out vec2 uv;\n"
        + "void main() { vec4 w = model * vec4(p, 1.0); at = w.xyz; nor = mat3(model) * n; uv = t; gl_Position = view * w; }\n";
    /** Lit at every pixel: sky and ground light, one sun, a highlight, a texture and distance haze. More than the Wii's fixed hardware did. */
    static final String OBJECT_F = "#version 300 es\nprecision mediump float;\n"
        + "in highp vec3 at; in vec3 nor; in vec2 uv; uniform highp vec3 eye; uniform vec3 colour; uniform sampler2D tex; out vec4 o;\n"
        + "void main() { vec3 n = normalize(nor), sun = vec3(0.48, 0.72, 0.5); highp vec3 e = eye - at; highp float far = length(e);\n"
        + "  vec3 v = vec3(e / far), base = colour * texture(tex, uv).rgb;\n"
        + "  float d = max(dot(n, sun), 0.0), s = pow(max(dot(n, normalize(sun + v)), 0.0), 40.0);\n"
        + "  vec3 c = base * (mix(vec3(0.24, 0.2, 0.18), vec3(0.42, 0.5, 0.62), n.y * 0.5 + 0.5) + vec3(1.0, 0.88, 0.7) * d) + vec3(0.5) * s;\n"
        + "  o = vec4(mix(c, vec3(0.75, 0.8, 0.84), clamp((float(far) - 9.0) / 22.0, 0.0, 0.8)), 1.0); }\n";
    static final String FULL_V = "#version 300 es\nout vec2 uv; void main() { vec2 q = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2)); uv = q; gl_Position = vec4(q * 2.0 - 1.0, 0.0, 1.0); }\n";
    /** The full-screen effect: a soft glow from eight neighbours, a colour shift and darker corners. */
    static final String FULL_F = "#version 300 es\nprecision mediump float;\nin highp vec2 uv; uniform sampler2D tex; uniform highp vec2 px; out vec4 o;\n"
        + "void main() { vec3 c = texture(tex, uv).rgb, g = vec3(0.0);\n"
        + "  for (int i = 0; i < 8; i++) { float a = float(i) * 0.7854; g += max(texture(tex, uv + px * vec2(cos(a), sin(a)) * 5.0).rgb - 0.6, 0.0); }\n"
        + "  c += g * 0.16; c = mix(c, c * c * (3.0 - 2.0 * c), 0.35); vec2 q = vec2(uv) - 0.5; o = vec4(c * (1.0 - dot(q, q) * 0.7), 1.0); }\n";

    /** A ring with a wavy surface: position, normal and texture place for every point, 8 numbers each. */
    static float[] points() {
        float[] f = new float[(RINGS + 1) * (SIDES + 1) * 8];
        int k = 0;
        for (int i = 0; i <= RINGS; i++) for (int j = 0; j <= SIDES; j++) {
            double a = i * 2 * Math.PI / RINGS, b = j * 2 * Math.PI / SIDES, r = .34, x = Math.cos(b), y = Math.sin(b);
            float[] v = {(float) ((.66 + r * x) * Math.cos(a)), (float) (r * y), (float) ((.66 + r * x) * Math.sin(a)), (float) (x * Math.cos(a)), (float) y, (float) (x * Math.sin(a)), i * 4f / RINGS, j * 2f / SIDES};
            System.arraycopy(v, 0, f, k, 8);
            k += 8;
        }
        return f;
    }
    /** Three corners per triangle, anticlockwise from outside. */
    static short[] corners() {
        short[] s = new short[PER_OBJECT * 3];
        int k = 0;
        for (int i = 0; i < RINGS; i++) for (int j = 0; j < SIDES; j++) {
            int a = i * (SIDES + 1) + j, b = a + SIDES + 1;
            for (int c : new int[] {a, a + 1, b, b, a + 1, b + 1}) s[k++] = (short) c;
        }
        return s;
    }
    static final float[] GROUND = {-30, 0, 8, 0, 1, 0, 0, 0, 30, 0, 8, 0, 1, 0, 30, 0, -30, 0, -40, 0, 1, 0, 0, 24, 30, 0, -40, 0, 1, 0, 30, 24};

    static final float[] EYE = {0, 5.2f, 7.5f};
    /** Camera and perspective in one, column by column as OpenGL wants it: looking down 24 degrees, 50 degrees tall. */
    static float[] camera(float shape) {
        double t = Math.toRadians(24), c = Math.cos(t), s = Math.sin(t), f = 1 / Math.tan(Math.toRadians(25)), near = .5, far = 60;
        double[][] v = {{1, 0, 0, 0}, {0, c, -s, 0}, {0, s, c, 0}, {0, 0, 0, 1}};
        for (int r = 0; r < 3; r++) v[r][3] = -(v[r][0] * EYE[0] + v[r][1] * EYE[1] + v[r][2] * EYE[2]);
        double[][] p = {{f / shape, 0, 0, 0}, {0, f, 0, 0}, {0, 0, (far + near) / (near - far), 2 * far * near / (near - far)}, {0, 0, -1, 0}};
        float[] m = new float[16];
        for (int r = 0; r < 4; r++) for (int q = 0; q < 4; q++) { double x = 0; for (int k = 0; k < 4; k++) x += p[r][k] * v[k][q]; m[q * 4 + r] = (float) x; }
        return m;
    }

    /** Object i of n, spinning. The objects shrink as they multiply, so more triangles does not also mean more pixels. */
    static void place(int i, int n, double time, float[] m, float[] colour) {
        int across = (int) Math.ceil(Math.sqrt(n * 1.6)), deep = (n + across - 1) / across, x = i % across, z = i / across;
        double gap = 14.0 / across, size = Math.min(1.5, gap * .48), a = time * .7 + i * .9, tip = .6 + .4 * Math.sin(time + i);
        double ca = Math.cos(a) * size, sa = Math.sin(a) * size, ct = Math.cos(tip), st = Math.sin(tip);
        double[] d = {ca, 0, -sa, 0, sa * st, ct * size, ca * st, 0, sa * ct, -st * size, ca * ct, 0,
            (x - (across - 1) / 2.0) * gap, size * 1.05, 1.5 - (z + .5) * 13.0 / deep, 1};
        for (int k = 0; k < 16; k++) m[k] = (float) d[k];
        float h = (i * .618f) % 1f * 6;
        for (int k = 0; k < 3; k++) colour[k] = .35f + .6f * Math.max(0, Math.min(1, Math.abs((h + k * 2) % 6 - 3) - 1));
    }

    /** A 128 x 128 woven pattern, red green blue. */
    static byte[] texture() {
        byte[] b = new byte[128 * 128 * 3];
        for (int y = 0, k = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
            int v = 200 + ((x / 16 + y / 16) % 2) * 40 - ((x * 7 + y * 13) % 11) * 2;
            for (int c = 0; c < 3; c++) b[k++] = (byte) Math.min(255, v);
        }
        return b;
    }
}
