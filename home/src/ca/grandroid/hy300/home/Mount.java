package ca.grandroid.hy300.home;

/** How photos sit in the picture frame. No Android classes, so it is tested on the Mac. */
final class Mount {
    /** Each picture, and how long one fades into the next, in milliseconds. */
    static final long TIME = 20_000, FADE = 700;
    /** A photo may lose this much of itself to fill the frame; a TV-shaped one just does. */
    static final double LOSS = 0.12;
    static final int GAP = 26;
    /** The largest a photo is drawn: no more than this is kept in memory. */
    static final int WIDE = 868, HIGH = 472;

    private Mount() { }

    static boolean upright(int w, int h) { return h > w; }

    /** Does a photo of this size fill a window of that size? */
    static boolean fills(int w, int h, float wide, float high) {
        double a = w / (double) h, b = wide / high;
        return 1 - Math.min(a / b, b / a) <= LOSS;
    }

    /** The part of the picture that fills a window of this shape, as {left, top, right, bottom}. down: which part of the rest is cut above, 0 to 1. */
    static int[] cut(int w, int h, float wide, float high, float down) {
        float s = Math.max(wide / w, high / h);
        int cw = Math.min(w, Math.round(wide / s)), ch = Math.min(h, Math.round(high / s));
        int x = (w - cw) / 2, y = Math.round((h - ch) * down);
        return new int[] {x, y, x + cw, y + ch};
    }

    /** One photo or two side by side, whole, as large as they can be, in the middle of this space: {left, top, right, bottom} of each. */
    static float[][] whole(int[][] sizes, float x, float y, float wide, float high) {
        int n = sizes.length;
        float all = 0, space = wide - GAP * (n - 1);
        for (int[] s : sizes) all += s[0] / (float) s[1];
        float h = Math.min(high, space / all), left = x + (wide - h * all - GAP * (n - 1)) / 2, top = y + (high - h) / 2;
        float[][] at = new float[n][];
        for (int i = 0; i < n; i++) {
            float w = h * sizes[i][0] / sizes[i][1];
            at[i] = new float[] {left, top, left + w, top + h};
            left += w + GAP;
        }
        return at;
    }

    /** The size to keep a photo at. */
    static int[] keep(int w, int h) {
        double s = Math.min(1, Math.min(WIDE / (double) w, HIGH / (double) h));
        return new int[] {Math.max(1, (int) Math.round(w * s)), Math.max(1, (int) Math.round(h * s))};
    }
}
