package ca.grandroid.lean;

/**
 * One colour curve over every game's picture and the front page, for a projector that makes dark colours too light and can't be set right.
 * 1 is no curve and the usual. 4 is about the strongest of the four the tester was shown on 27 Dec 2026, and 6 goes further. No Android in here.
 */
final class Grade {
    static final float USUAL = 1, MOST = 6;
    static volatile float number = USUAL;
    static float limit(float n) { return Math.max(1, Math.min(MOST, n)); }
    /** What is taken off the bottom, the power, and how much stronger colours get. */
    static float[] of(float n) { float k = limit(n) - 1; return new float[] {.033f * k, 1 + .63f * k, 1 + .33f * k}; }
    /** The same as the end of Shapes.EFFECT_F, for a picture that is already finished. */
    static void apply(int[] dots, float n) {
        float[] g = of(n), to = new float[256];
        for (int i = 0; i < 256; i++) to[i] = (float) Math.pow(Math.max(0, (i / 255f - g[0]) / (1 - g[0])), g[1]) * 255;
        for (int i = 0; i < dots.length; i++) {
            int d = dots[i];
            float r = to[d >> 16 & 255], q = to[d >> 8 & 255], b = to[d & 255], l = (.2126f * r + .7152f * q + .0722f * b) * (1 - g[2]);
            dots[i] = d & 0xff000000 | whole(l + r * g[2]) << 16 | whole(l + q * g[2]) << 8 | whole(l + b * g[2]);
        }
    }
    private static int whole(float f) { return f <= 0 ? 0 : f >= 255 ? 255 : (int) (f + .5f); }
}
