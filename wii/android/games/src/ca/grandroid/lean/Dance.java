package ca.grandroid.lean;

/**
 * Boots and Feathers: what is on the screen and what each button does. The steps are in Steps.java. A run is what the band plays without stopping,
 * one beat after another; how far it has got always comes from the sound (Clock.java). No Android in here; checked in test/DanceTest.java.
 */
final class Dance {
    enum Phase { READY, CHOOSE, LEARN, ASK, DANCE, PAUSE, REST }
    static final int TIMES = 6, IN = 4, END = -9;
    static final int[] SPEED = {60, 80};                   // beats a minute: slow and medium
    static final int LEARN = 50;

    static final class Run {
        final int[] beats;                                 // -4 to -1: counting in; END: ringing out; otherwise the count, from 0, all six times through
        final int bpm; final boolean tune;
        Run(int[] beats, int bpm, boolean tune) { this.beats = beats; this.bpm = bpm; this.tune = tune; }
    }
    Phase phase = Phase.READY;
    boolean sit, leave;
    int speed, eight, row = 2, side;                       // eight: which one is being learned. row and side: where the choice is
    volatile Run run;                                      // null when it is quiet
    int runs;                                              // goes up with each new run
    int at;                                                // the beat of the run whose step is happening now
    float move;                                            // how far that step has got: 1 when the foot lands, on the beat
    double beat;                                           // since the run began
    private int from;                                      // where Keep dancing starts again
    private boolean together, learning;

    // ---- the buttons: left, right, up, down, a (OK) and b ----
    void press(String k) {
        if (run != null) { pause(); return; }              // any button at all
        boolean a = k.equals("a");
        int n = options().length;
        if (k.equals("left") || k.equals("right")) {
            int by = k.equals("left") ? -1 : 1;
            if (phase == Phase.CHOOSE && row == 0) speed = Math.max(0, Math.min(1, speed + by));
            else if (phase == Phase.CHOOSE && row == 1) sit = by > 0;
            else side = Math.max(0, Math.min(n - 1, side + by));
        } else if (phase == Phase.CHOOSE && !a) row = Math.max(0, Math.min(2, row + (k.equals("up") ? -1 : k.equals("down") ? 1 : 0)));
        if (!a) return;
        if (phase == Phase.CHOOSE && row < 2) { row++; return; }
        switch (options()[side]) {
            case "Ready": go(Phase.CHOOSE); break;
            case "Learn it": eight = 0; learn(false); break;
            case "Next": eight++; learn(false); break;
            case "Again": learn(false); break;
            case "Dance": case "Dance again": dance(0); break;
            case "Keep going": if (learning) learn(together); else dance(from); break;
            case "Sit down": case "Stand up": sit = !sit; side = 0; break;
            case "Stop": case "Change": go(Phase.CHOOSE); side = learning ? 0 : 1; break;
            default: leave = true;                         // Done
        }
    }
    private void go(Phase p) { phase = p; run = null; side = 0; row = 2; }
    /** The last row of buttons, or the only one. */
    String[] options() {
        switch (phase) {
            case READY: return new String[] {"Ready"};
            case CHOOSE: return new String[] {"Learn it", "Dance"};
            case ASK: return eight < 3 ? new String[] {"Next", "Again", "Stop"} : new String[] {"Dance", "Again", "Stop"};
            case PAUSE: return new String[] {"Keep going", sit ? "Stand up" : "Sit down", "Stop"};
            case REST: return new String[] {"Dance again", "Change", "Done"};
            default: return new String[0];
        }
    }

    // ---- what the band plays ----
    /** Four counts in, then from this count to the end of the sixth time through. */
    private void dance(int count) {
        int n = TIMES * Steps.COUNTS - count;
        int[] b = new int[IN + n + 2];
        for (int i = 0; i < b.length; i++) b[i] = i < IN ? i - IN : i < IN + n ? count + i - IN : END;
        from = count; learning = false;
        start(Phase.DANCE, new Run(b, SPEED[speed], true));
    }
    /** Eight counts: watch, then together. */
    private void learn(boolean second) {
        int[] b = new int[(second ? 1 : 2) * (IN + 8) + 1];
        for (int i = 0; i < b.length; i++) { int k = i % (IN + 8); b[i] = k < IN ? k - IN : eight * 8 + k - IN; }
        b[b.length - 1] = END;
        together = second; learning = true;
        start(Phase.LEARN, new Run(b, LEARN, false));
    }
    private void start(Phase p, Run r) { phase = p; side = 0; beat = -1; at = 0; move = 0; run = r; runs++; }
    private void pause() {
        int c = run.beats[at];
        if (learning) together = together(); else if (c >= 0) from = c / 8 * 8;
        go(c == END ? learning ? Phase.ASK : Phase.REST : Phase.PAUSE);
    }
    /** beat: how far the sound has got, in beats. Each step starts half a beat early, so the boot lands with the tap. */
    void step(double beat) {
        if (run == null) return;
        this.beat = beat;
        int k = (int) Math.floor(beat + .5);
        if (k >= run.beats.length) { go(learning ? Phase.ASK : Phase.REST); return; }
        at = Math.max(0, k);
        move = k < 0 ? 0 : (float) Math.min(1, (beat + .5 - k) * 2);
    }

    // ---- what is being danced ----
    /** The count now, or the one coming when counting in; -1 when nobody is dancing. */
    int count() { if (run == null) return -1; for (int i = at; i < run.beats.length; i++) if (run.beats[i] >= 0) return run.beats[i]; return run.beats[last()]; }
    private int last() { int i = run.beats.length - 1; while (run.beats[i] < 0) i--; return i; }
    /** 1 to 4 while counting in, otherwise 0. */
    int in() { int c = run == null ? 0 : run.beats[at]; return c < 0 && c != END ? c + IN + 1 : 0; }
    boolean over() { return run != null && run.beats[at] == END; }
    /** Learning: is this the time to join in? */
    boolean together() { return learning && (together || at >= IN + 8); }
    boolean learning() { return learning; }
    /** Plays by itself, for a timed test: goes straight to the dance, again and again. */
    void pretend() { if (run == null) dance(0); }
}
