package ca.grandroid.lean;

import java.util.Random;

/** The goose's voice, made here: a reedy buzz that breaks upwards, through a long hollow neck. No Android in here. */
final class Honk {
    static final int RATE = 24000;
    /** One short honk. */
    static short[] one() { float[] f = new float[(int) (RATE * .50)]; honk(f, 0, .34, 1, 1); return whole(f, 9000); }
    /** Two quick ones, the second higher: pleased. */
    static short[] happy() { float[] f = new float[(int) (RATE * .62)]; honk(f, 0, .17, 1.12, .85f); honk(f, (int) (RATE * .235), .25, 1.30, 1); return whole(f, 8000); }

    /** Low at first, then it breaks to nearly twice as high, stays, and falls off at the end. */
    private static void honk(float[] to, int at, double len, double high, float loud) {
        Random r = new Random(7);
        double turn = 0, shake = 0;
        int n = (int) (len * RATE);
        double[][] tube = {{640, 150, .55}, {1150, 170, 1.35}, {1900, 240, 1.7}, {3000, 380, 1.5}}, keep = new double[4][2];      // where the neck and the open bill ring: place, width, how much
        for (int i = 0; i < n + RATE / 12 && at + i < to.length; i++) {
            double t = i / (double) RATE, u = t / len, up = 1 / (1 + Math.exp(-(u - .22) * 38)), hz = (265 + 205 * up + 26 * Math.sin(Math.PI * Math.min(1, u)) - 95 * Math.max(0, u - .80) / .2) * high;
            shake += (r.nextDouble() * 2 - 1 - shake) * .02;
            turn += hz * (1 + .10 * shake + .012 * Math.sin(2 * Math.PI * 27 * t)) / RATE; turn -= Math.floor(turn);
            double reed = turn < .20 ? Math.sin(Math.PI * turn / .20) : -.25 * Math.sin(Math.PI * (turn - .20) / .80), breath = (r.nextDouble() * 2 - 1) * .10;      // a reed that slaps shut: many overtones
            double in = Math.tanh((reed * 2.1 + breath) * (.6 + .6 * up)), out = 0;
            for (int k = 0; k < 4; k++) {
                double w = Math.exp(-Math.PI * tube[k][1] / RATE), v = in * (1 - w) + 2 * w * Math.cos(2 * Math.PI * tube[k][0] * (.93 + .07 * up) / RATE) * keep[k][0] - w * w * keep[k][1];
                keep[k][1] = keep[k][0]; keep[k][0] = v; out += v * tube[k][2] * (k % 2 == 0 ? 1 : -1);
            }
            double a = Math.min(1, t / .012) * (.55 + .45 * up) * (u < .82 ? 1 : Math.max(0, 1 - (u - .82) / .30));
            to[at + i] += (float) (out * a * a) * loud;
        }
    }
    private static short[] whole(float[] f, float most) {
        float m = 0; for (float q : f) m = Math.max(m, Math.abs(q));
        short[] s = new short[f.length];
        for (int i = 0; i < s.length; i++) s[i] = (short) (Math.tanh(f[i] / m * 1.6) / Math.tanh(1.6) * most);
        return s;
    }
    private Honk() { }
}
