package ca.grandroid.lean;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How far up each hand is, from 0 (hanging, at rest) to 1 (as far up as was easy for this person), from the tilt of whatever is in it:
 * a Wii Remote, a Nunchuk, or a second remote. Only tilt is known, never a place in the room.
 * Each hand is measured at the start: hands down, right hand up, left hand up. The way from one to the other is all that is used, so it does not
 * matter how the thing is held, or that every one of them has its own zero. Whatever moves when the right hand is asked for is the right hand.
 * Nothing is kept. No Android in here; checked in test/GooseTest.java.
 */
final class Hands {
    static final int LEFT = 0, RIGHT = 1, NUNCHUK = -2;
    private static final double LEAST = .35, USUAL = .9, GONE = .5;     // in g: the smallest raise that counts as one (about 20 degrees), the usual one, and seconds
    /** One reading, in g. */
    static final class Sense { final int id; final double[] t; Sense(int id, double x, double y, double z) { this.id = id; t = new double[] {x, y, z}; } }
    private static final class One { final double[] a = new double[3], b = new double[3], c = new double[3]; double[] rest, up; double away; boolean any; }
    private final Map<Integer, One> all = new HashMap<>();
    private final One[] hand = new One[2];

    void step(List<Sense> now, double dt) {
        for (One o : all.values()) o.away += dt;
        double k = 1 - Math.exp(-dt / .10), quick = 1 - Math.exp(-dt / .04);
        for (Sense s : now) {
            One o = all.computeIfAbsent(s.id, i -> new One());
            boolean fresh = !o.any || o.away > GONE;
            o.away = 0; o.any = true;
            double size = Math.sqrt(s.t[0] * s.t[0] + s.t[1] * s.t[1] + s.t[2] * s.t[2]), cut = size > 1.7 ? 1.7 / size : 1;      // a knock is not a raise
            for (int i = 0; i < 3; i++) { double v = s.t[i] * cut; if (fresh) o.a[i] = o.b[i] = o.c[i] = v; o.c[i] += (v - o.c[i]) * quick; o.a[i] += (v - o.a[i]) * k; o.b[i] += (o.a[i] - o.b[i]) * k; }
        }
        // Something new was picked up in the middle: it is whichever hand is empty, and rests where it is now.
        if (!measuring && measured) for (Map.Entry<Integer, One> e : all.entrySet()) { One o = e.getValue(); if (o.away > 0 || o == hand[0] || o == hand[1]) continue; int h = !here(RIGHT) ? RIGHT : !here(LEFT) ? LEFT : -1; if (h >= 0) { if (o.rest == null) o.rest = o.b.clone(); hand[h] = o; } }
    }
    int count() { int n = 0; for (One o : all.values()) if (o.away < GONE) n++; return n; }
    boolean here(int h) { return hand[h] != null && hand[h].away < GONE; }
    /** 0 at rest, 1 as far up as was easy; a little more is possible. */
    double level(int h) { return level(h, false); }
    /** The same with almost no smoothing: for the goose's wings, which go along with the hands. A shaking hand makes them flutter a little. */
    double live(int h) { return level(h, true); }
    private double level(int h, boolean live) {
        One o = hand[h];
        if (!here(h) || o.rest == null) return 0;
        if (o.up == null) return Math.min(1.3, far(live ? o.c : o.b, o.rest) / USUAL);
        double[] at = live ? o.c : o.b;
        double d = 0, n = 0;
        for (int i = 0; i < 3; i++) { double w = o.up[i] - o.rest[i]; d += w * (at[i] - o.rest[i]); n += w * w; }
        return Math.max(0, Math.min(1.3, d / n));
    }
    private static double far(double[] a, double[] b) { double s = 0; for (int i = 0; i < 3; i++) s += (a[i] - b[i]) * (a[i] - b[i]); return Math.sqrt(s); }

    // ---- measuring ----
    private boolean measuring, measured;
    private double t, best, calm;
    private One found;
    void begin() { measuring = true; t = best = calm = 0; found = null; }
    /** Hands down for this long. Where they rest is where they were at the end of it. */
    boolean down(double seconds, double dt) {
        if (t == 0) { hand[0] = hand[1] = null; for (One o : all.values()) { o.rest = null; o.up = null; } }
        t += dt;
        for (One o : all.values()) if (o.away < GONE) { if (o.rest == null) o.rest = o.b.clone(); double k = Math.min(1, dt / .6); for (int i = 0; i < 3; i++) o.rest[i] += (o.b[i] - o.rest[i]) * k; }
        return t >= seconds;
    }
    /** Waits for one hand to go up and stop. True when it has, or after 15 seconds, or when nothing is left to be that hand. */
    boolean raise(int h, double dt) {
        t += dt;
        One most = null; double d = 0;
        for (One o : all.values()) { if (o.away >= GONE || o == hand[1 - h] || o.rest == null) continue; double f = far(o.b, o.rest); if (most == null || f > d) { most = o; d = f; } }
        if (most == null) return finish(h, null);
        if (d > best * 1.03 + .01) { best = d; found = most; found.up = most.b.clone(); calm = 0; } else calm += dt;
        if (best >= LEAST && calm > .6) return finish(h, found);
        if (t < 15) return false;
        return finish(h, best < LEAST ? null : found);     // nobody raised it: perhaps there is nothing in that hand
    }
    /** After the left, whatever is still nobody's goes to an empty hand, with a usual raise. */
    private boolean finish(int h, One o) {
        hand[h] = o;
        if (h != LEFT) return true;
        for (One q : all.values()) if (q.away < GONE && q != hand[0] && q != hand[1] && q.rest != null) { int e = hand[RIGHT] == null ? RIGHT : hand[LEFT] == null ? LEFT : -1; if (e >= 0) { q.up = null; hand[e] = q; } }
        skip();
        return true;
    }
    /** How far the hand being asked for has come, for the picture. */
    double coming() { return Math.min(1, best / USUAL); }
    /** Without measuring: whoever only pressed OK. */
    void skip() { measuring = false; measured = true; }
}
