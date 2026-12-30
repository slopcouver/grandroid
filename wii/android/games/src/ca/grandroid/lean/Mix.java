package ca.grandroid.lean;

/** One run of Boots and Feathers as sound, a piece at a time: a boot tap on every beat, claps, and the band. Starts with half a second of quiet. No Android in here. */
final class Mix implements Band.Source {
    static final double LEAD = .5;
    private static final int QUIET = (int) (LEAD * Tune.RATE);
    /** How loud the guitar and the fiddle are, each time through. */
    private static final float[] GUITAR = {1, 1, .35f, .35f, .85f, .85f}, FIDDLE = {0, .0f, 1, 1, .8f, .8f};
    private final Dance.Run run; private final Tune t; private final int beat;
    private int n;                                         // the next sample
    Mix(Dance.Run run, Tune t) { this.run = run; this.t = t; beat = t == null ? 0 : t.beat; if (beat * run.bpm != Tune.RATE * 60) throw new IllegalArgumentException("the tune is for another speed"); }
    int length() { return QUIET + run.beats.length * beat; }
    /** Fills s and says how much; 0 at the end. */
    @Override public int fill(short[] s) {
        int k = 0;
        for (; k < s.length && n < length(); k++, n++) s[k] = n < QUIET ? 0 : one(n - QUIET);
        return k;
    }
    private short one(int i) {
        int slot = i / beat, in = i - slot * beat, c = run.beats[slot];
        float v = 0;
        if (run.tune && c != Dance.END && c >= 0) {
            int time = c / Steps.COUNTS, at = c % Steps.COUNTS * beat + in, was = slot == 0 ? -1 : run.beats[slot - 1];
            v = t.band[at] * .8f + t.guitar[at] * GUITAR[time] + t.fiddle[at] * FIDDLE[time];
            int start = c - slot + first();                 // began here, not carried over from the time before: take off what would still be ringing
            if (at < 2 * beat && start == c - c % Steps.COUNTS) v -= t.bandEnd[at] * .8f + t.guitarEnd[at] * GUITAR[time] + t.fiddleEnd[at] * FIDDLE[time];
            if (was != c - 1) v *= Math.min(1, in / 200f);
        } else if (run.tune && c == Dance.END) {
            int at = (slot - run.beats.length + 2) * beat + in;
            v = t.bandEnd[at] * .8f + t.guitarEnd[at] * GUITAR[5] + t.fiddleEnd[at] * FIDDLE[5];
        }
        if (c != Dance.END) {
            boolean strong = c < 0 ? c == -Dance.IN : c % 4 == 0;
            if (in < t.tap.length) v += t.tap[in] * (strong ? .95f : .62f);
            if (c >= 0 && Steps.CLAP[c % Steps.COUNTS] && in < t.clap.length) v += t.clap[in] * 1.1f;
        }
        return (short) (Math.tanh(v / 26000) * 26000);     // never harsh, however much plays at once
    }
    private int first() { int i = 0; while (run.beats[i] < 0) i++; return i; }
}
