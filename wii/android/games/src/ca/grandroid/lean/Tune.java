package ca.grandroid.lean;

import java.util.Random;

/**
 * Our own two-step for Boots and Feathers: 32 beats in G, made here at the speed asked for, so nothing is stretched. The tune follows the steps:
 * long notes for the slow sways, and the band stops for the clap. Also the boot tap and the clap. No Android in here.
 */
final class Tune {
    static final int RATE = 24000;                         // every speed we use is a whole number of these a beat
    static final int COUNTS = Steps.COUNTS;
    /** Note and length in beats, one string for each four beats. The number is the octave; # is sharp. */
    private static final String[] AIR = {
        "D5 1 B4 .5 A4 .5 G4 1 B4 1", "E5 1 D5 .5 C5 .5 E5 1 G5 1", "D5 .5 E5 .5 D5 1 B4 1 G4 1", "A4 1 B4 .5 A4 .5 F#4 1 D4 1",
        "G4 .5 A4 .5 B4 1 D5 1 B4 1", "C5 1 E5 1 G5 1 E5 1", "D5 2 B4 2", "A4 1 F#4 1 G4 1"};
    /** The chord for each two beats. */
    private static final String CHORD = "GGCCGGDDGGCCGDDG";

    final int beat;                                        // samples
    final short[] band, guitar, fiddle;                    // once through, with what rings over the end put back at the start
    final short[] bandEnd, guitarEnd, fiddleEnd;           // what rings over the end, for the last time through
    final short[] tap, clap;

    Tune(int bpm) {
        beat = RATE * 60 / bpm;
        int n = beat * COUNTS;
        float[] b = new float[n + 2 * beat], g = new float[b.length], f = new float[b.length];
        for (int i = 0; i < COUNTS - 1; i++) {
            char c = CHORD.charAt(i / 2);
            double root = c == 'G' ? 98 : c == 'C' ? 130.8 : 146.8;
            pluck(b, i * beat, i % 2 == 0 ? root : c == 'G' ? 146.8 : root * .75, .62f, .55, 1.0);          // the bass: root, then fifth
            if (i == COUNTS - 2) { strum(b, i * beat, c, .20f, 1.6); break; }
            strum(b, i * beat + beat / 2, c, .17f, .12);                                                   // boom, chick
        }
        for (int bar = 0; bar < AIR.length; bar++) {
            String[] w = AIR[bar].split(" ");
            double at = bar * 4;
            for (int i = 0; i < w.length; i += 2) {
                double long_ = Double.parseDouble(w[i + 1]), hz = hz(w[i]);
                int from = (int) Math.round(at * beat);
                pluck(g, from, hz, .50f, .9, .5);
                bow(f, from, (int) (long_ * beat), hz, .20f, i == 0);
                at += long_;
            }
        }
        band = loop(b, n); guitar = loop(g, n); fiddle = loop(f, n);
        bandEnd = end(b, n); guitarEnd = end(g, n); fiddleEnd = end(f, n);
        tap = tap(); clap = clap();
    }
    static double hz(String s) {
        int k = "C D EF G A B".indexOf(s.charAt(0)) + (s.contains("#") ? 1 : 0);
        return 440 * Math.pow(2, (k - 9) / 12.0 + s.charAt(s.length() - 1) - '4');
    }
    private void strum(float[] to, int at, char c, float loud, double ring) {
        double[] h = c == 'G' ? new double[] {196, 246.9, 293.7, 392} : c == 'C' ? new double[] {196, 261.6, 329.6, 392} : new double[] {185, 220, 293.7, 370};
        for (int i = 0; i < h.length; i++) pluck(to, at + i * RATE / 125, h[i], loud, ring, .7);
    }
    /** A plucked string: a burst of noise going round and round, getting duller. ring: seconds until it is quiet. */
    static void pluck(float[] to, int at, double hz, float loud, double ring, double soft) {
        double p = RATE / hz - .5;
        int n = (int) p, len = (int) (Math.min(ring * 2.2, 2.4) * RATE);
        float part = (float) (p - n), keep = (float) Math.pow(.001, 1 / (hz * ring * 1.6));
        float[] s = new float[n + 1];
        Random r = new Random(n * 31L);
        float was = 0;
        for (int i = 0; i <= n; i++) { was += (r.nextFloat() * 2 - 1 - was) * (1 - .55f * (float) soft); s[i] = was; }
        float mean = 0; for (float q : s) mean += q / s.length;
        float most = 0; for (int i = 0; i < s.length; i++) { s[i] -= mean; most = Math.max(most, Math.abs(s[i])); }
        float prev = 0;
        for (int i = 0, k = 0; i < len && at + i < to.length; i++) {
            int a = k, b = k == n ? 0 : k + 1;
            float v = s[b] + (s[a] - s[b]) * part, out = (v + prev) * .5f * keep;
            prev = v; s[k] = out; k = b;
            to[at + i] += out / most * loud * Math.min(1, i / 40f) * Math.min(1, (len - i) / 600f);
        }
    }
    /** A bowed string: many overtones, a gentle wobble once it has settled, and now and then a small slide up into the note. */
    static void bow(float[] to, int at, int len, double hz, float loud, boolean slide) {
        final int size = 1024;
        float[] wave = new float[size + 1];
        for (int i = 0; i <= size; i++) for (int k = 1; k <= 9 && k * hz < 9000; k++) wave[i] += Math.sin(2 * Math.PI * k * i / size) * (k == 1 ? .8 : k == 2 ? .75 : k == 3 ? .5 : 1.1 / k);
        double turn = 0;
        int out = RATE / 14;
        for (int i = 0; i < len + out && at + i < to.length; i++) {
            double t = i / (double) RATE, up = slide ? 1 - .028 * Math.exp(-t * 22) : 1, wobble = 1 + .0045 * Math.min(1, Math.max(0, t - .16) * 5) * Math.sin(2 * Math.PI * 5.4 * t);
            turn += hz * up * wobble / RATE; turn -= (int) turn;
            float a = (float) (Math.min(1, t / .055) * (i < len ? 1 : 1 - (i - len) / (double) out) * (.82 + .18 * Math.sin(Math.PI * Math.min(1, i / (double) len))));
            to[at + i] += wave[(int) (turn * size)] * a * loud;
        }
    }
    static short[] tap() {
        short[] s = new short[RATE / 7];
        Random r = new Random(5);
        float n = 0;
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE;
            n += (r.nextFloat() * 2 - 1 - n) * .5f;
            s[i] = whole((float) (Math.min(1, i / 12.0) * (Math.sin(2 * Math.PI * 210 * t) * Math.exp(-t * 48) * .55 + Math.sin(2 * Math.PI * 690 * t) * Math.exp(-t * 85) * .35 + n * Math.exp(-t * 190) * .5)));
        }
        return s;
    }
    private static short[] clap() {
        short[] s = new short[RATE / 6];
        Random r = new Random(9);
        float a = 0, b = 0;
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE;
            float q = r.nextFloat() * 2 - 1;
            a += (q - a) * .55f; b += (a - b) * .16f;      // the middle of the noise only
            s[i] = whole((float) ((a - b) * Math.min(1, i / 10.0) * (Math.exp(-t * 34) + .5 * (t > .011 ? Math.exp(-(t - .011) * 60) : 0)) * .7));
        }
        return s;
    }
    static short whole(float f) { return (short) Math.max(-32767, Math.min(32767, Math.round(f * 32767))); }
    private short[] loop(float[] f, int n) { short[] s = new short[n]; for (int i = 0; i < n; i++) s[i] = whole(f[i] + (i < 2 * beat ? f[n + i] : 0)); return s; }
    private short[] end(float[] f, int n) { short[] s = new short[2 * beat]; for (int i = 0; i < s.length; i++) s[i] = whole(f[n + i]); return s; }
}
