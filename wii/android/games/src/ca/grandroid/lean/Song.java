package ca.grandroid.lean;

/**
 * Row, Row, Row Your Boat, in our own arrangement, made here. Words first printed in 1852; this tune in 1881, in The Franklin Square Song Collection,
 * credited to E. O. Lyte, who died in 1913. Once through is 16 slow beats, three small notes to each. No Android in here.
 */
final class Song {
    static final int BPM = 50, BEATS = 16, IN = 8;         // the band plays the last eight beats first
    static final String[][] WORDS = {{"Row,", "row,", "row", "your", "boat,"}, {"gently", "down", "the", "stream."}, {"Merrily,", "merrily,", "merrily,", "merrily,"}, {"life", "is", "but", "a", "dream."}};
    /** When each word begins, in small notes from the start of its line; each line is twelve. */
    static final int[][] WHEN = {{0, 3, 6, 8, 9}, {0, 3, 5, 6}, {0, 3, 6, 9}, {0, 2, 3, 5, 6}};
    private static final String AIR = "C4 3 C4 3 C4 2 D4 1 E4 3 E4 2 D4 1 E4 2 F4 1 G4 6 C5 1 C5 1 C5 1 G4 1 G4 1 G4 1 E4 1 E4 1 E4 1 C4 1 C4 1 C4 1 G4 2 F4 1 E4 2 D4 1 C4 6";
    private static final String CHORD = "CCCCCCCCCCCCCGCC";

    static final int BEAT = Tune.RATE * 60 / BPM, LONG = BEAT * BEATS, RING = 2 * BEAT;
    static final int AIRY = 0, BASS = 1, GUITAR = 2, FIDDLE = 3;
    final short[][] part = new short[4][];                 // once through, and what rings on after it
    private final short[] tap = Tune.tap(), drum = drum(), block = block(1), bell = block(1.5);
    /** A soft low drum. */
    private static short[] drum() { short[] s = new short[Tune.RATE * 2 / 5]; double at = 0; for (int i = 0; i < s.length; i++) { double t = i / (double) Tune.RATE; at += 2 * Math.PI * (105 + 120 * Math.exp(-t * 26)) / Tune.RATE; s[i] = Tune.whole((float) (Math.min(1, i / 60.0) * Math.sin(at) * Math.exp(-t * 11) * .9)); } return s; }
    /** A woodblock. */
    private static short[] block(double high) { short[] s = new short[Tune.RATE / 6]; for (int i = 0; i < s.length; i++) { double t = i / (double) Tune.RATE; s[i] = Tune.whole((float) (Math.min(1, i / 24.0) * (Math.sin(2 * Math.PI * 640 * high * t) * Math.exp(-t * 42) * .6 + Math.sin(2 * Math.PI * 1490 * high * t) * Math.exp(-t * 80) * .25))); } return s; }

    Song() {
        float[][] f = new float[4][LONG + RING];
        String[] w = AIR.split(" ");
        for (int i = 0, at = 0; i < w.length; i += 2) {
            int len = Integer.parseInt(w[i + 1]), from = at * BEAT / 3;
            double hz = Tune.hz(w[i]);
            Tune.pluck(f[AIRY], from, hz, .46f, 1.3, .55); Tune.pluck(f[AIRY], from, hz * 2, .12f, .7, .4);
            Tune.bow(f[FIDDLE], from, len * BEAT / 3 - BEAT / 24, hz * 2, .15f, len > 2);
            at += len;
        }
        for (int b = 0; b < BEATS; b++) {
            char c = CHORD.charAt(b);
            Tune.pluck(f[BASS], b * BEAT, c == 'G' ? 98 : b % 2 == 0 ? 130.8 : 98, .60f, .8, 1);
            double[] h = c == 'G' ? new double[] {196, 246.9, 293.7} : new double[] {196, 261.6, 329.6};
            for (int k = 0; k < 3; k++) for (int n = k == 0 ? 0 : 1; n < 3; n++) Tune.pluck(f[GUITAR], b * BEAT + k * BEAT / 3 + n * Tune.RATE / 140, h[k == 0 ? 0 : n], k == 0 ? .20f : .14f, k == 0 ? .6 : .22, .7);
            if (b == BEATS - 1) for (double q : h) Tune.pluck(f[GUITAR], b * BEAT, q, .12f, 1.6, .7);
        }
        for (int i = 0; i < 4; i++) { part[i] = new short[LONG + RING]; for (int k = 0; k < part[i].length; k++) part[i][k] = Tune.whole(f[i][k]); }
    }

    /** The line and the word being sung at a beat; the word is -1 before the first. */
    static int line(double beat) { return Math.floorMod((int) Math.floor(beat), BEATS) / 4; }
    static int word(double beat) { int l = line(beat), k = -1; double n = (beat - Math.floor(beat / 4) * 4) * 3; for (int i = 0; i < WHEN[l].length; i++) if (n >= WHEN[l][i] - .15) k = i; return k; }

    /** One go at the song as sound, from a beat to a beat, a piece at a time. The band grows: guitar, then fiddle, then a second fiddle that starts the round four beats later. */
    final class Player implements Band.Source {
        private final int from, to, start, quiet = (int) (Mix.LEAD * Tune.RATE);
        volatile int accent = Integer.MIN_VALUE;           // a beat of the song that gets an extra drum
        volatile int band;                                 // how much of it is playing, 0 to 3
        private final float[] loud = new float[3];
        private int n;
        Player(int from, int to) { this.from = from; this.to = to; start = from < 0 ? 0 : from + 4; }
        @Override public int fill(short[] s) {
            int k = 0, last = quiet + (to - from) * BEAT + RING;
            for (; k < s.length && n < last; k++, n++) s[k] = n < quiet ? 0 : one(n - quiet);
            return k;
        }
        private short one(int i) {
            for (int g = 0; g < 3; g++) loud[g] += ((band > g ? 1 : 0) - loud[g]) * .00006f;       // about a second
            int left = (to - from) * BEAT - i, at = Math.floorMod(from * BEAT + i, LONG);
            float v = 0;
            boolean over = left <= 0;
            if (over) at = LONG - left;
            v += at(AIRY, at, over) * .95f + at(BASS, at, over) * .8f + at(GUITAR, at, over) * loud[0] + at(FIDDLE, at, over) * loud[1] * .8f;
            if (!over && from * BEAT + i >= LONG + 4 * BEAT) v += at(FIDDLE, Math.floorMod(at - 4 * BEAT, LONG), false) * loud[2] * .55f;
            v *= .85f;
            // Four plain beats to each line, the first the strongest, whatever the small notes do between them. The last four before the first move are counted.
            int in = i % BEAT, beat = from + i / BEAT, four = Math.floorMod(beat, 4);
            if (!over && beat >= start - 4 && beat < start) v = v * .45f + (in < block.length ? block[in] * .75f : 0);
            if (!over) { if (in < drum.length) v += drum[in] * (four == 0 ? .80f : four == 2 ? .46f : .30f); if (in < tap.length) v += tap[in] * (four == 0 ? .60f : .30f); if (four == 0 && beat >= start && in < block.length) v += block[in] * .60f; }
            if (!over && beat == accent && in < bell.length) v += bell[in] * .55f;
            v *= Math.min(1, i / 2400f);
            return (short) (Math.tanh(v / 26000) * 26000);
        }
        private float at(int p, int at, boolean over) { return part[p][at] + (!over && at < RING ? part[p][LONG + at] : 0); }
    }
}
