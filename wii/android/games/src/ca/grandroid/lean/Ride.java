package ca.grandroid.lean;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Ducks in a Row's rules. Ride a long calm wave; lean left or right and it drifts to that side. Things float by that are nice to reach, and ducklings follow you.
 * Missing one costs nothing, and nothing ever speeds up. Also played with left and right on any remote. No Android in here.
 */
final class Ride {
    enum Phase { START, STEP, STILL, LEFT, RIGHT, RIDE, PAUSE, REST }
    static final double TIME = 120, STILL = 3, SPEED = 4.2, WIDE = 2.1;      // seconds, seconds, and the size of things on the wave
    private static final double APART = 1.6, CHANGE = 6;                     // seconds between things on one side, and before the other side
    static final int STAR = 0, SALMON = 1, DUCK = 2;

    static final class Thing { final int kind, side, group; final double at, out; double x = Double.NaN, y; double got = -1; int place; Thing(int kind, int side, int group, double at, double out) { this.kind = kind; this.side = side; this.group = group; this.at = at; this.out = out; } }

    final Balance balance;
    final List<Thing> things = new ArrayList<>();
    Phase phase = Phase.START;
    boolean own;                                           // seen through your own eyes: no owl, only the front of what you ride
    boolean sit, board, leave;                             // board: one is connected
    int side, ducks, caught;                               // which button is chosen; how many follow; how many were just reached, for the sound
    double t, x, v, pace, along, clock;                    // seconds into the ride; where across; how fast it goes, 0 to 1; how long measuring has gone; always runs
    double tilt, turn, carve, goal;                        // for the picture: how far the owl leans and the board points, how hard it turns, all -1 to 1; and where it is heading
    Feel feel;
    private double aim, width = 1, back;
    private boolean aiming, on, half;                      // half: someone changed between standing and sitting in the middle of a ride
    private double push, pull, hold;                       // how its speed is changing; the wave's hold: where, and how firmly
    private int plans, group, miss, holding, stars;                      // holding: the group whose first one was reached
    private final Random r;

    Ride(Balance b, long seed) { balance = b; r = new Random(seed); feel(Feel.USUAL); }
    /** Changes how the board answers, at any moment, even in the middle of a ride. */
    synchronized void feel(int n) {
        boolean was = feel != null && feel.soft;
        feel = balance.feel = Feel.ALL[Math.floorMod(n, Feel.ALL.length)];
        if (things.isEmpty() || was == feel.soft) return;
        plans++;                                           // what is still ahead belongs to the other course
        things.removeIf(q -> q.at > t);
        List<Thing> a = new ArrayList<>(); List<Sight> b = new ArrayList<>(); plan(a, b);
        for (Thing q : a) if (q.at > t + 7) things.add(q);
        sights.removeIf(q -> q.from > t || q.to < t);
        double free = t + 2; for (Sight q : sights) free = Math.max(free, q.to);
        for (Sight q : b) if (q.from > free) sights.add(q);
        push = hold = 0;
    }
    int feel() { for (int i = 0; i < Feel.ALL.length; i++) if (Feel.ALL[i] == feel) return i; return 0; }

    String[] options() {
        switch (phase) {
            case START: return new String[] {"Standing", "Sitting", own ? "See the owl" : "Through your own eyes"};
            case PAUSE: return new String[] {"Keep going", sit ? "Stand up" : "Sit down", "Stop"};
            case REST: return new String[] {"Ride again", sit ? "Stand up" : "Sit down", "Done"};
            default: return new String[0];
        }
    }
    void press(String k) {
        String[] o = options();
        boolean yes = k.equals("a");
        if (o.length > 0) {
            if (k.equals("left") || k.equals("right")) pick(Math.max(0, Math.min(o.length - 1, side + (k.equals("left") ? -1 : 1))));
            else if (yes) choose();
        }
        else if (phase == Phase.STEP) { if (yes) go(); }   // no board, or they would rather use the remote
        else if (phase == Phase.LEFT || phase == Phase.RIGHT) { if (yes) { balance.usual(phase == Phase.LEFT ? -1 : 1); next(); } }
        else if (phase == Phase.RIDE) {
            if (k.equals("left") || k.equals("right")) { aim = Math.max(-WIDE, Math.min(WIDE, (aiming ? aim : x) + (k.equals("left") ? -1 : 1) * WIDE / 2)); aiming = true; }
            else { phase = Phase.PAUSE; side = 0; }
        }
    }
    private void pick(int n) { side = n; if (phase == Phase.START && n < 2) sit = n == 1; }      // the picture behind shows it at once
    private void choose() {
        if (phase == Phase.START) { if (side == 2) { own = !own; side = sit ? 1 : 0; } else { sit = side == 1; start(); } }
        else if (phase == Phase.PAUSE) { if (side == 2) rest(); else if (side == 1) { sit = !sit; half = true; step(); } else if (board && !balance.on) step(); else go(); }
        else if (side == 2) leave = true;
        else { if (side == 1) sit = !sit; start(); }
    }
    private synchronized void start() {
        t = v = x = pace = push = pull = hold = 0; width = 1; ducks = stars = group = miss = 0; holding = -1; rows = 0; half = aiming = false;
        things.clear();
        sights.clear(); plan(things, sights);
        step();
    }
    private void step() { balance.sit = sit; pace = 0; phase = Phase.STEP; side = 0; if (!board) go(); }
    private void go() { phase = Phase.RIDE; side = 0; back = 0; aim = x; balance.begin(); half = false; }
    private void next() {
        balance.begin(); along = 0;
        phase = phase == Phase.STEP ? Phase.STILL : phase == Phase.STILL ? Phase.LEFT : phase == Phase.LEFT ? Phase.RIGHT : phase;
    }
    private void rest() { phase = Phase.REST; side = 0; }

    /** One moment. kg: the board's four corners, or null without one. */
    void step(double dt, double[] kg) {
        clock += dt;
        board = kg != null;
        balance.read(kg, dt);
        boolean was = on; on = balance.on;
        double lean = 0;
        switch (phase) {
            case STEP: if (on) next(); break;
            case STILL: if (!on) phase = Phase.STEP; else if ((along = balance.middle(dt, STILL)) >= 1) { balance.middled(); next(); } break;
            case LEFT: case RIGHT:
                if (!on) { phase = Phase.STEP; break; }
                lean = balance.now();
                if (balance.lean(phase == Phase.LEFT ? -1 : 1, dt)) { if (phase == Phase.LEFT) next(); else { go(); back = 1.5; } }
                break;
            case RIDE: if (was && !on) { phase = Phase.PAUSE; side = 0; } break;                          // stepped off: it waits
            case PAUSE: if (!was && on) go(); break;       // stepped back on: it goes on
            default:
        }
        boolean riding = phase == Phase.RIDE;
        if (riding && on && back < 1.5) { back += dt; balance.middle(dt, 1.5); }                          // people come back a little differently
        else if (riding && on) lean = balance.steer(dt);
        boolean ready = riding && (!on || back >= 1.5);
        pace += ((ready ? 1 : 0) - pace) * Math.min(1, dt / (ready ? .8 : .35));
        if (!riding) { v *= Math.max(0, 1 - dt * 5); push = 0; }
        else move(dt, lean);
        if (!riding) carve *= Math.max(0, 1 - dt * 5);
        // In A the owl leans when it moves. In B and C it begins to lean when you do, and only its travel is slow.
        boolean measuring = phase == Phase.LEFT || phase == Phase.RIGHT;
        double body = ((measuring ? lean : !feel.soft || aiming || !on ? v / feel.across : lean) - tilt) * Math.min(1, dt * 4), most = feel.soft ? 1.1 * dt : 9;
        tilt += Math.max(-most, Math.min(most, body));
        turn += ((measuring ? 0 : v / feel.across) - turn) * Math.min(1, dt * (feel.soft ? 3 : 4));
        record(dt);
        x += v * dt * pace;
        if (riding) { t += dt * pace; reach(); if (t >= TIME) rest(); }
        for (Thing q : things) if (q.got >= 0) q.got += dt;
    }
    /**
     * Lean a little and it goes over to that side; stand up straight and it comes back to the middle. (When leaning set the speed instead, slow
     * people went too far every time: test/RideTest.java.) How it goes there is up to the feel.
     */
    private void move(double dt, double lean) {
        if (Math.abs(lean) > .3) aiming = false;
        double p = aiming || !on ? aim : lean * WIDE;
        if (feel.soft) glide(dt, p); else quick(dt, p);
    }
    /** Never faster than the feel allows, and never a sudden change of speed, however hard or fast someone leans. */
    private void glide(double dt, double p) {
        Thing n = null;
        for (Thing q : things) if (q.y == 0 && !Double.isNaN(q.x) && q.at < t + 4.5) { n = q; break; }
        // Leaning towards the next thing is enough: the wave takes you the rest of the way. It takes hold and lets go over a second or two, and never against a lean.
        // In the open stretches it eases you back towards the middle, so nobody has to hurry to stand straight again.
        boolean fit = n != null && (Math.abs(p) > .2 && p * n.x > 0 || Math.abs(n.x) < .5 && Math.abs(p) < .7);
        if (n != null) pull = hold < .02 ? n.x : pull + (n.x - pull) * Math.min(1, dt);
        hold += ((fit ? .8 : n != null && n.side == 0 ? .66 : 0) - hold) * Math.min(1, dt / 1.2);
        goal = p + (pull - p) * hold;
        double d = goal - x, far = Math.abs(d), want = Math.signum(d) * Math.min(feel.across, Math.min(Math.sqrt(feel.ease * far), far * 1.2));
        push += (Math.max(-feel.ease, Math.min(feel.ease, (want - v) / .3)) - push) * Math.min(1, dt / .2);
        v = Math.max(-feel.across, Math.min(feel.across, v + push * dt));
        carve += (push / feel.ease - carve) * Math.min(1, dt * 3);
    }
    /** As in 4.3. */
    private void quick(double dt, double p) {
        goal = p;
        for (Thing q : things) {                           // once the first of three is reached, the wave holds it there for the others
            if (q.y != 0 || Double.isNaN(q.x) || q.at > t + 3) continue;
            boolean against = goal * q.x < 0 && Math.abs(goal) > .5;           // never against where they lean
            if (!against && (q.group == holding || Math.abs(q.x - goal) < 1.1)) goal = q.x;
            break;
        }
        v += (Math.max(-feel.across, Math.min(feel.across, goal - x)) - v) * Math.min(1, dt * 2.2);
    }

    // ---- what is on the way ----
    private static final double[] PEAK = {.60, .66, .72, .78, .86, .86}, SHAPE = {.6, 1, 1, .6}, OPEN = {12.4, 12.2, 11.8, 11.4, 11.4};
    private static final double STEP = 2.6;                // seconds between things on one curve
    /**
     * Soft: six long curves, each from the middle out to one side and back, the first ones smaller. Between them are over eleven seconds, with one thing
     * early in the middle, where standing straight is right, so there are over six seconds left before the next curve. Otherwise as in 4.3: three on one side, time to come back, three on the other.
     */
    private void plan(List<Thing> a, List<Sight> b) {
        double at = feel.soft ? 10 : 9;
        int s = r.nextBoolean() ? 1 : -1;
        if (feel.soft) {
            // What passes on the left passes while the owl is on the right. One surprise at a time: salmon never leap while the orcas or the eagle are there,
            // and everything is over before the light in the middle, so nothing calls the eye away before a change of side.
            String kinds = s > 0 ? "FSSFFS" : "FSSFSF", sights = s > 0 ? " EO R " : " OERE ";
            for (int g = 0; g < PEAK.length; g++, s = -s) {
                for (int i = 0; i < SHAPE.length; i++) a.add(new Thing(i % 2 == 1 ? DUCK : kinds.charAt(g) == 'S' ? STAR : SALMON, s, plans * 100 + g * 2, at + i * STEP, s * PEAK[g] * SHAPE[i]));
                char c = sights.charAt(g);
                double last = at + (SHAPE.length - 1) * STEP;
                if (c == 'E') b.add(new Sight(EAGLE, at - .5, at + 12)); else if (c == 'O') b.add(new Sight(ORCAS, at + .5, at + 11.5));
                if (g < OPEN.length) { double mid = last + OPEN[g] * .43; a.add(new Thing(STAR, 0, plans * 100 + g * 2 + 1, mid, 0)); if (c == 'R') b.add(new Sight(ROCK, mid - 21, mid - .5)); at = last + OPEN[g]; }
            }
            return;
        }
        for (int g = 0; at + 2 * APART < TIME - 4; g++, s = g % 5 == 4 ? 0 : s == 0 ? (r.nextBoolean() ? 1 : -1) : -s) {
            for (int i = 0; i < 3; i++) a.add(new Thing(i == 2 ? DUCK : g % 2 == 0 ? STAR : SALMON, s, plans * 100 + g, at + i * APART, s * .86));
            at += 2 * APART + CHANGE;
        }
        for (double k : new double[] {17, 82}) b.add(new Sight(EAGLE, k, k + 12.5));
        for (double k : new double[] {33, 97}) b.add(new Sight(ORCAS, k, k + 11));
        b.add(new Sight(ROCK, 45, 66));
    }
    /** Something that goes by, from when to when. The Big Rock is beside you at the end; it can be seen coming all that time. */
    static final int EAGLE = 0, ORCAS = 1, ROCK = 2;
    static final class Sight { final int what; final double from, to; Sight(int what, double from, double to) { this.what = what; this.from = from; this.to = to; } }
    final List<Sight> sights = new ArrayList<>();
    /** The easiest way through everything: where to be across at a time. For the soft light on the water. */
    double way(double time) {
        double at = 0, w = 0;
        for (Thing q : things) {
            double x = Double.isNaN(q.x) ? q.out * WIDE * width : q.x;
            if (q.at >= time) { double u = Math.max(0, Math.min(1, (time - Math.max(at, q.at - 6)) / Math.max(.01, q.at - Math.max(at, q.at - 6)))); return w + (x - w) * u * u * (3 - 2 * u); }
            at = q.at; w = x;
        }
        return w;
    }
    /** Things get their place across when they come into sight, a little nearer for whoever missed the last ones. */
    private void reach() {
        for (Thing q : things) {
            if (Double.isNaN(q.x) && q.at < t + 11) {
                if (q.group != group && !(feel.soft && q.side == 0)) { width = miss >= 2 ? Math.max(.5, width * .75) : Math.min(1, width * 1.12); miss = 0; group = q.group; }
                q.x = q.out * WIDE * width;
            }
            if (q.y == 0 && q.at <= t) {
                q.y = 1;                                   // it has been by
                if (Math.abs(q.x - x) > feel.reach) { miss++; continue; }
                q.got = 0; caught++; holding = q.group;
                if (q.kind == DUCK) q.place = ++ducks; else if (q.kind == STAR) q.place = ++stars;
            }
        }
    }
    /** Plays by itself, for the timed test. */
    void pretend() {
        if (options().length > 0) { side = 0; choose(); }
        if (phase == Phase.STEP) go();
        for (Thing q : things) if (q.y == 0) { if (!Double.isNaN(q.x)) { aim = q.x; aiming = true; } break; }
    }
    // ---- the last ride, for whoever tunes this: ten lines a second, in memory only. Shares and places, never weight ----
    private final float[][] row = new float[3000][];
    private int rows;
    private double due;
    private synchronized void record(double dt) {
        if (phase != Phase.RIDE || (due -= dt) > 0 || rows == row.length) return;
        due = .1;
        row[rows++] = new float[] {(float) t, feel(), on ? 1 : 0, (float) balance.share(), (float) balance.middle(), (float) goal, (float) x, (float) v, caught};
    }
    /** Lean and middle are thousandths of the whole: 1000 would be all on the right. Goal and owl go from -210, the left edge, to 210. */
    synchronized String history() {
        StringBuilder s = new StringBuilder(String.format(java.util.Locale.ROOT, "last ride: %s, easy lean left %.0f right %.0f, smoothing %.2f s twice, %d lines%nseconds feel lean middle goal owl speed reached%n", sit ? "sitting" : "standing", balance.reach(-1) * 1000, balance.reach(1) * 1000, balance.smoothing(), rows));
        for (int i = 0; i < rows; i++) { float[] q = row[i]; s.append(String.format(java.util.Locale.ROOT, "%.1f %s %s %.0f %.0f %.0f %.0f %.0f%n", q[0], Feel.ALL[(int) q[1]].name, q[2] == 1 ? String.format(java.util.Locale.ROOT, "%.0f", q[3] * 1000) : "-", q[4] * 1000, q[5] * 100, q[6] * 100, q[7] * 100, q[8])); }
        s.append("things: seconds place reached\n");
        for (Thing q : things) if (q.y != 0) s.append(String.format(java.util.Locale.ROOT, "%.1f %.0f %s%n", q.at, q.x * 100, q.got >= 0 ? "yes" : "no"));
        return s.toString();
    }
    /** How far ahead something is now, in the same size as across. */
    double ahead(Thing q) { return (q.at - t) * SPEED; }
}
