package ca.grandroid.lean;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Follow the Goose: lanes come towards you, in the order of the body: left hand, left foot, right foot, right hand. Each shape steps along with the beat and fits into its place exactly on a beat of a count of four.
 * The goose's wings are the player's own arms, and it leans the way they lean; only at the start and after a missed move does it show something itself. The song always goes on. Any time in a wide window counts, and trying counts.
 * A honk is only for a move that nobody began. The second in a row brings fewer moves instead. The goose shows a missed move again, and copying it then still counts. No Android in here; checked in test/GooseTest.java.
 */
final class Goose {
    enum Phase { READY, CHOOSE, FIND, DOWN, RIGHT, LEFT, BOTH, LEAN_R, LEAN_L, SONG, PAUSE, REST }
    static final int LH = 0, LF = 1, RF = 2, RH = 3;
    static final double SIGHT = 5.5, WIDE = 1, LATER = .8, MOST = 2.4; // beats: how long before the line a move can be seen, how wide the window is each way, how much longer it waits for somebody on the way, and at most for somebody who always takes longer
    static final int HANDS = 0, FEET = 1, CROSS = 2, ALL = 3;
    /** Which verse each time through the song is. */
    static int[] PLAN = {HANDS, FEET, CROSS, ALL};
    private static final int[] ONLY = {HANDS, HANDS, HANDS};
    int[] plan() { return only ? ONLY : PLAN; }
    static final double NEAR = .35;                         // seconds from the beat, for the nicer sparkle; nobody is ever told they were early or late
    private static final double ENOUGH = .5, TRIED = .25, BEGUN = .10;     // of their own range

    static final class Move {
        final double at, hold; int lanes, got; boolean over, landed, honked, gone, afterwards, tried, dropped, near; double since, begun = Double.NaN, ended = Double.NaN, most, held;
        Move(double at, double hold, int lanes) { this.at = at; this.hold = hold; this.lanes = lanes; }
        boolean uses(int lane) { return (lanes >> lane & 1) == 1; }
        boolean has(int lane) { return (got >> lane & 1) == 1; }
    }
    Phase phase = Phase.READY;
    final Hands hands = new Hands();
    final Balance balance;
    final float[] level = new float[4];                    // what each hand and foot is doing now, 0 to 1
    final boolean[] here = new boolean[4];
    final float[] live = new float[4];                     // the same with hardly any smoothing, for the goose's wings and body
    int accent = Integer.MIN_VALUE;                        // the beat that gets an extra drum, because a move came close to its own
    final List<Move> moves = new ArrayList<>();
    boolean sit, only, honks = true, leave;                // only: just the hands
    int row = LAST, side; static final int LAST = 3;       // the choosing page: how, what, honk, play
    double beat, clock;                                    // where the song is; 0 is the first Row
    int from, runs, landed;                                // where this go at the song began; goes up with each new one; how many moves landed
    int honk, cheer;                                       // go up when the goose honks, or is pleased
    double sinceHonk = 99, sinceCheer = 99;
    Move again;                                            // a move the goose shows once more
    private int ahead, easy, misses, good, asked, close, kind, last;    // ahead: how many times through have been laid out; easy: -1 to 2; kind: the verse being sung, or about to be; last: the one before
    private double slack;                                  // how much longer this person takes, in beats, on top of WIDE
    private final double[] went = {1, 1, 1, 1};            // how each kind of verse went, 0 to 1
    boolean pretending;                                    // plays by itself, for the timed test
    private boolean feet() { for (int k : plan()) if (k != HANDS) return true; return false; }
    private boolean arms() { for (int k : plan()) if (k != FEET) return true; return false; }
    private final double[] low = new double[4], high = new double[4], up = new double[4];
    private final boolean[] ready = new boolean[4];

    Goose(Balance b) { balance = b; }

    // ---- the buttons: left, right, up, down, a (OK), and stop ----
    void press(String k) {
        boolean a = k.equals("a");
        if (phase == Phase.SONG) { if (k.equals("stop")) { from = Math.max(0, (int) Math.floor(beat / Song.BEATS) * Song.BEATS); go(Phase.PAUSE); } return; }      // the other buttons are under somebody's fingers
        if (k.equals("left") || k.equals("right")) {
            int by = k.equals("left") ? -1 : 1;
            if (phase == Phase.CHOOSE && row == 0) sit = by > 0; else if (phase == Phase.CHOOSE && row == 1) only = by < 0; else if (phase == Phase.CHOOSE && row == 2) honks = by < 0; else side = Math.max(0, Math.min(options().length - 1, side + by));
        } else if (phase == Phase.CHOOSE && !a) row = Math.max(0, Math.min(LAST, row + (k.equals("up") ? -1 : k.equals("down") ? 1 : 0)));
        if (!a) return;
        if (phase == Phase.CHOOSE && row < LAST) { row++; return; }
        if (options().length == 0) return;                 // measuring goes on by itself
        switch (options()[Math.max(0, side)]) {
            case "Ready": go(Phase.CHOOSE); break;
            case "Play": case "Play again": landed = 0; from = 0; slack = 0; java.util.Arrays.fill(went, 1); measure(); break;
            case "Keep going": sing(); break;
            case "Change": case "Stop": go(Phase.CHOOSE); break;
            default: leave = true;
        }
    }
    String[] options() {
        switch (phase) {
            case READY: return new String[] {"Ready"};
            case CHOOSE: return new String[] {"Play"};
            case PAUSE: return new String[] {"Keep going", "Stop"};
            case REST: return new String[] {"Play again", "Change", "Done"};
            default: return new String[0];
        }
    }
    private void go(Phase p) { phase = p; side = 0; row = LAST; moves.clear(); again = null; }
    private void measure() { go(Phase.FIND); wait = 0; }
    private double wait;
    void sing() {
        go(Phase.SONG);
        beat = begin(); runs++; misses = good = asked = close = 0; easy = 0; accent = Integer.MIN_VALUE; ahead = from / Song.BEATS; sinceHonk = sinceCheer = 99;
        for (int l = 0; l < 4; l++) { ready[l] = true; low[l] = high[l] = level[l]; up[l] = 0; }
        rows.clear();
    }
    /** The first beat of the sound: the end of the song comes first, so there is time to get ready. */
    int begin() { return from == 0 ? -Song.IN : from - 4; }
    int end() { return plan().length * Song.BEATS; }

    /** One moment. now: where the sound is, in beats of the song; only used while singing. kg: the board, or null. */
    void step(double now, double dt, List<Hands.Sense> s, double[] kg) {
        clock += dt; sinceHonk += dt; sinceCheer += dt; wait += dt;
        if (pretending) { pretend(now, dt); return; }
        hands.step(s, dt);
        balance.sit = sit; balance.read(kg, dt);
        boolean singing = phase == Phase.SONG;             // a song that starts now is heard from the next moment on
        if (balance.on && !was) { balance.begin(); settle = 0; } was = balance.on;
        switch (phase) {
            case FIND: { boolean h = arms() && hands.count() > 0, f = feet() && balance.on; if (!h && !f) { wait = 0; break; } if (wait > (h ? 1 : 6)) { go(Phase.DOWN); hands.begin(); balance.begin(); settle = 0; } break; }      // with only the board it gives the hands a little time
            case DOWN: { boolean set = !balance.on || settle >= 1; if (balance.on && settle < 1 && (settle = balance.middle(dt, 3)) >= 1) balance.middled(); if (hands.down(3.2, dt) && (set || wait > 8)) { if (hands.count() > 0 && arms()) { go(Phase.RIGHT); hands.begin(); } else { hands.skip(); if (feet() && balance.on) lean(Phase.LEAN_R); else sing(); } } break; }
            case RIGHT: if (hands.raise(Hands.RIGHT, dt)) { go(Phase.LEFT); hands.begin(); wait = 0; } break;
            case LEFT: if (wait > 1.2 && hands.raise(Hands.LEFT, dt)) { feel(dt); if (here[LH] && here[RH]) { go(Phase.BOTH); wait = up2 = 0; } else feetOrSing(); } break;
            case BOTH: feel(0); up2 = wait > 1.6 && level[LH] > ENOUGH && level[RH] > ENOUGH ? up2 + dt : 0; if (up2 > .5 || wait > 7.2) feetOrSing(); break;      // the last of the three moves, once before the music; nobody has to
            case LEAN_R: if (!balance.on || wait > 1 && balance.lean(1, dt)) { if (balance.on) lean(Phase.LEAN_L); else sing(); } break;
            case LEAN_L: if (!balance.on || wait > 1 && balance.lean(-1, dt)) sing(); break;
            default:
        }
        feel(dt);
        if (singing) song(now, dt);
    }
    private boolean was; private double settle;
    private double up2;
    private void feetOrSing() { if (feet() && balance.on) lean(Phase.LEAN_R); else sing(); }
    private void lean(Phase p) { go(p); wait = 0; balance.again(); }
    private boolean measuring() { return phase == Phase.DOWN || phase == Phase.RIGHT || phase == Phase.LEFT || phase == Phase.BOTH || phase == Phase.LEAN_R || phase == Phase.LEAN_L; }
    private static int lanes(int kind) { return kind == HANDS ? 9 : kind == FEET ? 6 : 15; }
    /** Only the lanes in use are there: the hands' in a verse for hands. New ones come in with the first move for them. */
    boolean open(int l) {
        int use = phase == Phase.LEAN_R || phase == Phase.LEAN_L ? 6 : phase != Phase.SONG ? 9 : lanes(kind);
        if (phase == Phase.SONG && beat < start) use |= lanes(last);
        if (phase == Phase.DOWN && hands.count() == 0) use = 6;
        if (phase == Phase.SONG) { int now = 0; for (int i = 0; i < 4; i++) if (here[i]) now |= 1 << i; if ((use & now) != 0) use &= now; }      // nothing in that hand: its lane folds away
        return (use >> l & 1) == 1;
    }
    private double start;
    private void feel(double dt) {
        here[LH] = hands.here(Hands.LEFT); here[RH] = hands.here(Hands.RIGHT); here[LF] = here[RF] = balance.on;
        double lean = !balance.on ? 0 : measuring() ? phase == Phase.LEAN_R || phase == Phase.LEAN_L ? balance.now() : 0 : balance.steer(dt);
        level[LH] = (float) hands.level(Hands.LEFT); level[RH] = (float) hands.level(Hands.RIGHT); level[LF] = (float) Math.max(0, -lean); level[RF] = (float) Math.max(0, lean);
        live[LH] = (float) hands.live(Hands.LEFT); live[RH] = (float) hands.live(Hands.RIGHT);
        body += (balance.share() - body) * (1 - Math.exp(-dt / .06));
        double off = body - balance.middle(), l = !balance.on ? 0 : phase == Phase.LEAN_R || phase == Phase.LEAN_L ? balance.now() : phase == Phase.SONG ? off / (.7 * balance.reach(off < 0 ? -1 : 1)) : 0;
        live[LF] = (float) Math.max(0, Math.min(1, -l)); live[RF] = (float) Math.max(0, Math.min(1, l));
        int asked = phase == Phase.RIGHT ? RH : phase == Phase.LEFT && wait > 1.2 ? LH : -1;      // the hand being measured shows at once
        if (asked >= 0) { here[asked] = true; level[asked] = live[asked] = (float) hands.coming(); }
    }
    private double body;

    // ---- the song ----
    private void song(double now, double dt) {
        beat = Math.max(beat, now);
        if (beat > end() + 1.5) { go(Phase.REST); return; }
        while (ahead < plan().length && beat > ahead * Song.BEATS - SIGHT - .5) lay(ahead++);
        for (int l = 0; l < 4; l++) {                      // a hand must come down a little before it can go up again
            high[l] = Math.max(high[l], level[l]);
            if (!ready[l] && level[l] < high[l] - .2) { ready[l] = true; low[l] = level[l]; }
            low[l] = Math.min(low[l], level[l]);
            up[l] = ready[l] && (level[l] >= ENOUGH || level[l] - low[l] >= TRIED) ? up[l] + dt : 0;
        }
        for (Move m : moves) {
            m.since += dt;
            if (m.over) { if (m.landed && beat < m.at + m.hold + WIDE) enjoy(m, dt); else if (!m.landed && !m.gone) afterwards(m); continue; }
            if (beat < m.at - WIDE) continue;
            int need = 0; boolean coming = false;
            for (int l = 0; l < 4; l++) {
                if (!m.uses(l) || !here[l]) continue;
                need |= 1 << l;
                if (m.has(l)) continue;
                double rise = level[l] - low[l];
                if (ready[l] && rise > BEGUN) { coming = true; if (Double.isNaN(m.begun)) m.begun = beat - m.at; }
                if (!ready[l]) m.tried = true;             // still up from before
                int twin = 3 - l;                          // the other hand or foot is trying too: that is no reason to honk
                if (here[twin] && !m.uses(twin) && (level[twin] - low[twin] > TRIED || !ready[twin] && level[twin] > ENOUGH)) m.tried = true;
                if (up[l] >= .12) { m.got |= 1 << l; ready[l] = false; high[l] = level[l]; up[l] = 0; if (Double.isNaN(m.begun)) m.begun = beat - m.at; }
            }
            if (need == 0) { if (beat > m.at) { m.over = m.gone = true; m.since = 0; note(m); } continue; }      // nothing in that hand any more
            if ((m.got & need) == need) { land(m); continue; }
            if (beat < m.at + WIDE + slack || (coming || m.got != 0) && beat < m.at + WIDE + LATER + slack) continue;
            m.over = true; m.since = 0; note(m); asked++;
            miss(m, m.got != 0 || coming || m.tried);
        }
        moves.removeIf(m -> m.dropped || beat > m.at + m.hold + 4);
        if (again != null && beat > again.at + 1.6) again = null;
    }
    /** Too late for the beat, or copying the goose when it shows the move again: it lands all the same, and from now on it waits that much longer. */
    private void afterwards(Move m) {
        for (Move q : moves) if (q != m && !q.over && (q.lanes & m.lanes) != 0 && beat > q.at - WIDE) return;
        if (beat > m.at + 4) return;
        for (int l = 0; l < 4; l++) if (m.uses(l) && here[l] && !m.has(l)) { if (up[l] < .12) continue; m.got |= 1 << l; ready[l] = false; high[l] = level[l]; up[l] = 0; if (Double.isNaN(m.begun)) m.begun = beat - m.at; }
        for (int l = 0; l < 4; l++) if (m.uses(l) && here[l] && !m.has(l)) return;
        if (m.got == 0) return;
        slack = Math.min(MOST, Math.max(slack, beat - m.at - WIDE + .3));
        m.landed = m.afterwards = true; m.since = 0; m.ended = beat - m.at; landed++; good++; misses = 0; again = null;
    }
    private void enjoy(Move m, double dt) { boolean on = true; for (int l = 0; l < 4; l++) if (m.has(l)) { m.most = Math.max(m.most, level[l]); on &= level[l] > .35; } if (on && beat < m.at + m.hold) m.held += dt; }
    private void land(Move m) {
        m.over = m.landed = true; m.since = 0; m.ended = beat - m.at; landed++;
        m.near = Math.min(Math.abs(m.begun), Math.abs(m.ended)) * 60 / Song.BPM <= NEAR; if (m.near) { close++; accent = (int) Math.ceil(beat + .3); } good++; asked++; misses = 0;
        note(m);
        boolean hand = (m.lanes & 9) != 0, foot = (m.lanes & 6) != 0;
        if (hand && foot || m.hold > 0) { cheer++; sinceCheer = 0; }
    }
    /** tried: they did part of it, or the other side, or were still up from before. That is never honked at. */
    private void miss(Move m, boolean tried) {
        if (++misses == 1) { if (honks && !tried) { honk++; sinceHonk = 0; m.honked = true; } }
        else {                                             // fewer for a while: the next one that can't be seen yet goes
            easy = Math.max(-1, Math.min(0, easy - 1)); good = asked = close = 0;
            for (Move q : moves) if (q.at > beat + SIGHT) { q.dropped = true; break; }
        }
        again = new Move(Math.ceil(beat + .8), 0, m.lanes);      // on a beat too
        for (Move q : moves) if (!q.over && Math.abs(q.at - again.at) < 1.5) { again = null; break; }      // the next one is already coming
    }
    /** How much of the band plays. */
    int band() { return landed >= 9 ? 3 : landed >= 5 ? 2 : landed >= 2 ? 1 : 0; }

    /** One time through. Slow and sparse; more only when the time before went well. */
    private void lay(int time) {
        if (time * Song.BEATS > from) { if (asked >= 3 && good >= asked - 1) easy = easy < 1 ? easy + 1 : asked >= 4 && good == asked && close >= asked * .75 ? 2 : 1; }
        if (time * Song.BEATS > from && asked > 0) went[kind] = good / (double) asked;
        good = asked = close = 0;
        int before = last = kind; start = time * Song.BEATS; boolean first = start <= from;
        kind = plan()[time];
        if (kind == CROSS || kind == ALL) { double h = went[HANDS], f = went[FEET]; if (Math.min(h, f) < .5) kind = h <= f ? HANDS : FEET; }      // together only once each alone went well
        boolean anyHand = here[LH] || here[RH], anyFoot = here[LF];
        if (anyHand && !anyFoot) kind = HANDS; else if (anyFoot && !anyHand && feet()) kind = FEET;
        if (kind != before) easy = Math.min(easy, 0);      // something new always begins gently
        if (first) last = kind;
        if (kind == HANDS && here[LH] != here[RH]) easy = Math.min(easy, 0);      // one hand does everything: never more than one move in four beats
        int R = 1 << RH, L = 1 << LH, r = 1 << RF, l = 1 << LF, both = R | L;
        // Always on a beat of a count of four: on 1 to begin with, on 1 and 3 after a verse that went well, on 1 and 2 only when hands are doing very well.
        int[][] a;                                         // beat, lanes, beats held
        switch (kind) {
            case FEET: a = easy < 0 ? new int[][] {{4, r}, {12, l}} : easy == 0 ? new int[][] {{0, r}, {4, l}, {8, r}, {12, l, 2}} : new int[][] {{0, r}, {4, l}, {6, r}, {8, l}, {10, r}, {12, l, 2}}; break;
            case CROSS: a = easy < 0 ? new int[][] {{4, R | l}, {12, L | r}} : new int[][] {{0, R | l}, {4, L | r}, {8, R | l}, {12, L | r, 2}}; break;
            case ALL: a = easy < 0 ? new int[][] {{4, R}, {12, both, 2}} : new int[][] {{0, both}, {4, r}, {8, R | l}, {12, both, 2}}; break;
            default: a = easy > 1 ? new int[][] {{0, both}, {4, R}, {5, L}, {8, both}, {12, both, 2}} : easy < 0 ? new int[][] {{4, R}, {12, both, 2}} : easy == 0 ? new int[][] {{0, both}, {4, R}, {8, L}, {12, both, 2}} : new int[][] {{0, both}, {4, R}, {6, L}, {8, R}, {10, L}, {12, both, 2}};
        }
        for (int[] q : a) moves.add(new Move(time * Song.BEATS + q[0], q.length > 2 ? q[2] : 0, fit(q[1])));
    }
    /** With something in only one hand, that hand does what the other would have. */
    private int fit(int lanes) {
        boolean l = here[LH], r = here[RH];
        if (l == r || (lanes & 9) == 0) return lanes;
        return lanes & 6 | 1 << (r ? RH : LH);
    }

    // ---- what the goose does ----
    /** 0 to 1: how far the goose has this wing up, or its weight over this foot. It goes along with the player, and shows a move itself only at the start, after a missed one, and for a hand that has nothing in it. */
    float shows(int lane) {
        if (pretending) return asks(lane);
        if (phase != Phase.SONG) return Math.max(asks(lane), measuring() ? Math.min(1.1f, live[lane]) : 0);
        float mine = Math.min(1.1f, live[lane]);
        if (!here[lane]) { mine = asks(lane); if ((lane == LH || lane == RH) && (here[LH] || here[RH])) mine = Math.max(mine, asks(3 - lane)); }
        if (again == null) return mine;
        float w = Shapes.smooth((float) again.at - 1.1f, (float) again.at - .7f, (float) beat) * Shapes.smooth((float) again.at + 1.5f, (float) again.at + 1.0f, (float) beat);      // it borrows the wings, and hands them back
        return mine + ((again.uses(lane) ? one(again.at, 0) : 0) - mine) * w;
    }
    /** 0 to 1: what is asked now, up by the beat, a moment there, and down again. Behind the goose it is a pale shape for the wings to fill. */
    float asks(int lane) {
        float most = 0;
        if (phase == Phase.BOTH && (lane == LH || lane == RH) || phase == Phase.RIGHT && lane == RH || phase == Phase.LEFT && lane == LH && wait > .6 || phase == Phase.LEAN_R && lane == RF || phase == Phase.LEAN_L && lane == LF) most = (float) (.5 - .5 * Math.cos(Math.min(1, clock % 3.6 / 1.0) * Math.PI)) * (clock % 3.6 > 2.6 ? (float) (3.6 - clock % 3.6) : 1);
        if (phase != Phase.SONG) return most;
        for (Move m : moves) if (m.uses(lane)) most = Math.max(most, one(m.at, m.hold));
        return most;
    }
    private float one(double at, double hold) { return Shapes.smooth((float) at - 1.0f, (float) at - .1f, (float) beat) * Shapes.smooth((float) (at + Math.max(.6, hold)) + .8f, (float) (at + Math.max(.6, hold)), (float) beat); }

    private void pretend(double now, double dt) {
        for (int l = 0; l < 4; l++) here[l] = true;
        if (phase != Phase.SONG) { from = 0; if (phase == Phase.REST && wait < 4) return; wait = 0; landed = 0; sing(); return; }
        { for (int l = 0; l < 4; l++) level[l] = live[l] = asks(l); wait = 0; song(now, dt); }
    }

    // ---- the last song, for whoever tunes this: in memory only, shares of their own range ----
    private final List<Move> rows = new ArrayList<>();
    private synchronized void note(Move m) { if (rows.size() < 400) rows.add(m); }
    synchronized String history() {
        StringBuilder s = new StringBuilder(String.format(Locale.ROOT, "last song: %s, %d moves, %d landed, middle of the beginnings %s, of the landings %s from the beat, %d close to it%nbeat move began landed reached held result%n", sit ? "sitting" : "standing", rows.size(), landed, middle(false), middle(true), rows.stream().filter(m -> m.near).count()));
        for (Move m : rows) s.append(String.format(Locale.ROOT, "%.0f %s %s %s %.0f%% %.1fs %s%n", m.at, name(m.lanes), seconds(m.begun), seconds(m.ended), m.most * 100, m.held, m.landed ? m.afterwards ? "landed afterwards" : "landed" : m.gone ? "nothing in that hand" : m.got != 0 ? "part" : m.honked ? "honk" : "not reached"));
        return s.toString();
    }
    private static String seconds(double beats) { return Double.isNaN(beats) ? "-" : String.format(Locale.ROOT, "%+.2fs", beats * 60 / Song.BPM); }
    private String middle(boolean ends) { double[] a = rows.stream().mapToDouble(m -> ends ? m.ended : m.begun).filter(v -> !Double.isNaN(v)).sorted().toArray(); return seconds(a.length == 0 ? Double.NaN : (a[(a.length - 1) / 2] + a[a.length / 2]) / 2); }
    static String name(int lanes) { StringBuilder s = new StringBuilder(); String[] n = {"left-hand", "left-foot", "right-foot", "right-hand"}; for (int i = 0; i < 4; i++) if ((lanes >> i & 1) == 1) s.append(s.length() > 0 ? "+" : "").append(n[i]); return s.toString(); }
}
