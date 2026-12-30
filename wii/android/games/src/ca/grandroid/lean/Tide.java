package ca.grandroid.lean;

import java.util.Random;

/** Our own music for Ducks in a Row: 32 seconds of slow soft chords, a few plucked notes and the sea, made here so that the end runs into the beginning. No Android in here. */
final class Tide {
    static final int RATE = 24000, LONG = 32 * RATE;
    /** One chord for each eight seconds, and eight notes over it, one a second. 0 is a rest. All fit the notes Sound plays when something is reached. */
    private static final double C = 130.81, D = 146.83, E = 164.81, F = 174.61, G = 196, A = 220;
    private static final double[][] CHORD = {{C, G, 2 * E}, {A, 2 * C, 2 * E}, {F, 2 * C, 2 * A}, {G, 2 * D, 2 * G}},
        NOTE = {{2 * G, 0, 4 * C, 2 * A, 0, 2 * G, 2 * E, 0}, {2 * E, 0, 2 * A, 4 * C, 0, 2 * A, 2 * G, 0}, {2 * A, 0, 4 * C, 4 * D, 0, 4 * C, 2 * A, 0}, {2 * G, 0, 2 * A, 4 * D, 0, 2 * G, 2 * D, 0}};
    private static final float[] SINE = new float[4097];
    static { for (int i = 0; i < SINE.length; i++) SINE[i] = (float) Math.sin(2 * Math.PI * i / 4096); }
    private static float sine(double turns) { return SINE[(int) ((turns - Math.floor(turns)) * 4096)]; }

    static short[] make() {
        float[] f = new float[LONG];
        for (int c = 0; c < 4; c++) {
            for (double hz : CHORD[c]) for (int i = 0; i < 11 * RATE; i++) {                          // each chord comes in slowly and is still there when the next begins
                double t = i / (double) RATE, a = Math.min(1, t / 3) * Math.min(1, (11 - t) / 3);
                f[(c * 8 * RATE + i) % LONG] += (float) (a * a * (3 - 2 * a) * .045 * (1 + .12 * sine(t * .31 + hz))) * (sine(hz * t) + .30f * sine(hz * 2.003 * t) + .5f * sine(hz * 1.0025 * t));
            }
            for (int n = 0; n < 8; n++) {
                double hz = NOTE[c][n];
                for (int i = 0; hz > 0 && i < 3 * RATE; i++) {
                    double t = i / (double) RATE;
                    f[(((c * 8 + n) * RATE) + i) % LONG] += (float) (.10 * Math.min(1, t / .008) * Math.exp(-t * 2.1) * Math.min(1, (3 - t) * 4)) * (sine(hz * t) + .30f * (float) Math.exp(-t * 4) * sine(2 * hz * t) + .10f * (float) Math.exp(-t * 9) * sine(3 * hz * t));
                }
            }
        }
        Random r = new Random(8);
        float low = 0, soft = 0;
        for (int i = 0; i < LONG; i++) {                   // a wave every eight seconds, silent where the loop joins
            double u = i / (double) RATE / 8 % 1, a = Math.pow(Math.sin(Math.PI * u), 2);
            low += (r.nextFloat() * 2 - 1 - low) * (.035f + .10f * (float) a); soft += (low - soft) * .3f;
            f[i] += soft * (float) a * .30f;
        }
        short[] s = new short[LONG];
        for (int i = 0; i < LONG; i++) s[i] = (short) Math.max(-32767, Math.min(32767, Math.round(f[i] * 26000)));
        return s;
    }
}
