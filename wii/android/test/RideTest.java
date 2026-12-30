package ca.grandroid.lean;
import java.util.*;
/** Ducks in a Row's rules, with pretend people on a pretend board: slow, shaky, small leans, sitting, stepping off. */
public class RideTest {
    static void ok(boolean b, String s) { if (!b) throw new AssertionError(s); }
    static final double DT = 1 / 60.0;
    /** Someone who leans to the side the next thing is on, some time after they see it. */
    static class Person {
        double weight = 70, lean = .12, shake, hz = 5, slow = .8, late = 1, middle = .02, seconds, x, want; boolean on = true, half; double drift; Random r = new Random(3); double[] empty = {-2.1, -3.5, -1.6, -1.9}; Deque<Double> wants = new ArrayDeque<>();
        double[] kg(Ride g, double dt) {
            seconds += dt; double to = 0;
            if (g.phase == Ride.Phase.LEFT) to = -1; else if (g.phase == Ride.Phase.RIGHT) to = 1;
            else if (g.phase == Ride.Phase.RIDE) for (Ride.Thing q : g.things) if (q.at > g.t && !Double.isNaN(q.x)) { to = Math.abs(q.x) < .6 ? 0 : Math.signum(q.x); break; }
            wants.addLast(to); while (wants.size() > late / dt) want = wants.pollFirst();
            x += (want * lean * (half && g.phase == Ride.Phase.RIDE ? .5 : 1) - x) * Math.min(1, dt / slow);
            double q = on ? middle + (g.phase == Ride.Phase.RIDE ? drift * g.t / Ride.TIME : 0) + x + shake * Math.sin(2 * Math.PI * hz * seconds) + .004 * r.nextGaussian() : 0, w = on ? weight : 0; q = Math.max(-1, Math.min(1, q));
            return new double[] {w * (1 + q) / 4 + empty[0], w * (1 + q) / 4 + empty[1], w * (1 - q) / 4 + empty[2], w * (1 - q) / 4 + empty[3]};
        }
    }
    static int feel;
    static Ride begin(Person p, boolean sit) {
        Ride g = new Ride(new Balance(null), 5); g.feel(feel); p.on = false; run(g, p, 2); g.press(sit ? "right" : "up"); g.press("a"); ok(g.phase == Ride.Phase.STEP, "waits for somebody"); run(g, p, 30); ok(g.phase == Ride.Phase.STEP, "for as long as it takes"); p.on = true; return g;
    }
    static void run(Ride g, Person p, double s) { for (double t = 0; t < s; t += DT) g.step(DT, p == null ? null : p.kg(g, DT)); }
    /** Rides to the end. Gives the share reached. */
    static double whole(String name, Person p, boolean sit) {
        Ride g = begin(p, sit); double at = 0, fast = 0; for (; g.phase != Ride.Phase.RIDE && at < 90; at += DT) g.step(DT, p.kg(g, DT)); ok(g.phase == Ride.Phase.RIDE && (at < 20 + p.late || p.lean == 0), name + " took too long to measure: " + at);
        double was = g.v, jolt = 0; for (double t = 0; g.phase == Ride.Phase.RIDE && t < 200; t += DT) { g.step(DT, p.kg(g, DT)); fast = Math.max(fast, Math.abs(g.v)); jolt = Math.max(jolt, Math.abs(g.v - was) / DT); was = g.v; ok(Math.abs(g.x) < 2.8, "stays on the wave"); }
        ok(g.phase == Ride.Phase.REST, name + " ended as " + g.phase); int got = 0; for (Ride.Thing q : g.things) if (q.got >= 0) got++;
        System.out.printf("%-34s ready after %4.1f s, reached %2d of %d, %2d ducklings, sideways at most %.2f%n", name, at, got, g.things.size(), g.ducks, fast); ok(jolt < (g.feel.soft ? g.feel.ease * 1.02 : 5.6), name + " no jolts: " + jolt); return got / (double) g.things.size();
    }
    /** The three numbers to compare: how fast it goes sideways at most, the fastest way across, and the shortest time between the last thing on one side and the first on the other. */
    static void numbers() {
        Person p = person(.38, 0, .05, 0); Ride g = begin(p, false); while (g.phase != Ride.Phase.RIDE) g.step(DT, p.kg(g, DT)); g.things.clear();
        double fast = 0, sudden = 0, quick = 99, from = -1, was = g.v; double[] e = p.empty;
        for (int i = 0; i < 60 * 90; i++) { double q = .02 + (i / 60 % 18 < 9 ? .9 : -.9); g.step(DT, new double[] {70 * (1 + q) / 4 + e[0], 70 * (1 + q) / 4 + e[1], 70 * (1 - q) / 4 + e[2], 70 * (1 - q) / 4 + e[3]});
            if (i % (60 * 9) == 0) from = i > 0 && Math.abs(g.x) > .95 * Ride.WIDE ? i * DT : -1; if (from >= 0 && g.x * q > 0 && Math.abs(g.x) > .95 * Ride.WIDE) { quick = Math.min(quick, i * DT - from); from = -1; }
            fast = Math.max(fast, Math.abs(g.v)); sudden = Math.max(sudden, Math.abs(g.v - was) / DT); was = g.v; }
        double gap = 99, need = 99; int changes = 0, minute = 0;
        for (int seed = 0; seed < 50; seed++) { Ride h = new Ride(new Balance(null), seed); h.feel(feel); h.press("a"); Ride.Thing last = null, lean = null; changes = minute = 0; for (Ride.Thing q : h.things) { if (q.side != 0) { if (last != null && last.side != q.side) { gap = Math.min(gap, q.at - last.at); changes++; if (q.at < 60) minute++; } last = q; } if (Math.abs(q.out) * Ride.WIDE > h.feel.reach) { if (lean != null && lean.side != q.side) need = Math.min(need, q.at - lean.at); lean = q; } } }
        System.out.printf("NUMBERS %s: sideways at most %.2f a second, speed changes by at most %.2f a second, all the way across in %.1f s at the fastest, %.1f s between sides at the least, %.1f s between leans that are needed, %d changes of side (%d in the first minute)%n", Feel.ALL[feel].name, fast, sudden, quick, gap, need, changes, minute);
        if (feel > 0) ok(quick >= 4 && quick < 6.5 && gap >= 10 && need >= 8 && changes <= 6 && sudden <= Feel.ALL[feel].ease * 1.02, "gentle");
    }
    static Person person(double lean, double shake, double slow, double late) { Person p = new Person(); p.lean = lean; p.shake = shake; p.slow = slow; p.late = late; return p; }
    /** What a lean feels like: a quick lean to the right, held for three seconds, then straight again; and standing still while shaking. */
    static void answer() {
        for (double shake : new double[] {0, .08}) {
            Person p = person(.15, shake, .15, 0); p.hz = 4; Ride g = begin(p, false); while (g.phase != Ride.Phase.RIDE) g.step(DT, p.kg(g, DT)); g.things.clear(); run(g, p, 5);
            double x0 = g.x, t = 0, body = -1, start = -1, there = -1, most = 0, back = -1, low = 9, rough = 0; int n = 0; double still = 0, was = g.tilt;
            for (int i = 0; i < 180; i++) { g.step(DT, p.kg(g, DT)); still = Math.max(still, Math.abs(g.x - x0)); rough = Math.max(rough, Math.abs(g.tilt)); }
            Balance b = g.balance; double[] e = p.empty; double at = 0;
            for (int i = 0; i < 480; i++) { t += DT; at += ((i < 180 ? .15 : 0) - at) * Math.min(1, DT / .15); double q = .02 + at + shake * Math.sin(8 * Math.PI * t); g.step(DT, new double[] {70 * (1 + q) / 4 + e[0], 70 * (1 + q) / 4 + e[1], 70 * (1 - q) / 4 + e[2], 70 * (1 - q) / 4 + e[3]});
                if (body < 0 && g.tilt > .25) body = t; if (start < 0 && g.x - x0 > .1) start = t; if (there < 0 && g.x > .8 * Ride.WIDE) there = t; most = Math.max(most, g.x); if (i > 180) { if (back < 0 && g.x < .2 * Ride.WIDE) back = t - 3; low = Math.min(low, g.x); } }
            System.out.printf("%-26s owl leans after %.2f s, moves after %.2f, across after %.2f, back after %.2f, goes %.2f too far, body wobbles %.2f when still, smoothing %.2f%n", shake == 0 ? "a quick lean" : "the same, while shaking", body, start, there, back, Math.max(0, -low), rough, g.balance.smoothing());
            if (feel > 0) ok(body < .75, "the body answers soon"); ok(low > -.15, "does not swing past the middle");
        }
    }
    public static void main(String[] a) {
        for (feel = 0; feel < 3; feel++) {
            System.out.println("--- " + Feel.ALL[feel].name); answer();
            ok(whole("easy", person(.15, 0, .5, .5), false) > .9, "easy");
            ok(whole("very small leans", person(.05, 0, .8, 1), false) > .8, "small"); ok(whole("large leans", person(.38, .01, .6, .6), false) > .9, "large");
            ok(whole("shaky, 4 a second", person(.10, .08, .8, 1), false) > .8, "shaky"); Person q = person(.08, .10, 1, 1.2); q.hz = 3; ok(whole("shakier, 3 a second", q, false) > .75, "shakier");
            ok(whole("slow, 2 seconds late", person(.08, .03, 1.2, 2), false) > .8, "slow");
            q = person(.10, .02, .8, 1); q.weight = 9; ok(whole("sitting, feet only", q, true) > .8, "sitting"); q = person(.10, .02, .8, 1); q.middle = -.18; ok(whole("stands to one side", q, false) > .8, "stands to one side");
            q = person(.10, .02, .8, 1); q.drift = .05; ok(whole("slowly shifts to one foot", q, false) > .8, "drifts"); q = person(.10, .02, .8, 1); q.half = true; ok(whole("only half their lean later on", q, false) > .8, "tired");
            ok(whole("late by 3 seconds", person(.08, .03, 1.2, 3), false) > (feel == 0 ? 0 : .85), "3 late"); ok(whole("late by 4 seconds", person(.08, .03, 1.2, 4), false) > (feel == 0 ? 0 : .8), "4 late"); q = person(.05, .06, 1.4, 4); q.hz = 4; ok(whole("late by 4, shaky, tiny leans", q, false) > (feel == 0 ? 0 : .75), "4 late, shaky and small");
            double none = whole("never leans", person(0, .02, .8, 1), false); ok(none > .25 && none < .7, "something for whoever never leans, and leaning matters: " + none); numbers();
        }
        feel = Feel.USUAL;
        // The balance picture: a small lean can be seen, nobody's goes off the edge, it does not jump about, and the middle shows when it drifts.
        for (double[] w : new double[][] {{.05, 0, 0, 0}, {.15, .08, 0, 0}, {.10, .02, -.18, 0}, {.10, .02, 0, .05}, {.38, .01, 0, 0}}) {
            Person p = person(w[0], w[1], .6, .6); p.middle = w[2]; p.drift = w[3]; Ride g = begin(p, false); while (g.phase != Ride.Phase.RIDE) g.step(DT, p.kg(g, DT));
            double lo = 9, hi = -9, jump = 0, was = g.balance.dot(), line = g.balance.line();
            for (double t = 0; g.phase == Ride.Phase.RIDE && t < 118; t += DT) { g.step(DT, p.kg(g, DT)); double d = g.balance.dot(); lo = Math.min(lo, d); hi = Math.max(hi, d); jump = Math.max(jump, Math.abs(d - was)); was = d; }
            System.out.printf("picture: lean %.2f, shake %.2f, off centre %.2f, drift %.2f: dot from %.2f to %.2f, middle %.2f to %.2f, largest step %.3f%n", w[0], w[1], w[2], w[3], lo, hi, line, g.balance.line(), jump);
            ok(hi - lo > .5 && jump < .045, "the picture moves, smoothly");
        }
        // Maple Harbour: every star reached has its own place in the sky, and never more is drawn than there is room for.
        { Person p = person(.12, .01, .6, .6); Ride g = begin(p, false); SurfArt art = new SurfArt(); int most = 0, points = 0; for (int i = 0; i < 60 * 150; i++) { g.step(DT, p.kg(g, DT)); if (i % 3 == 0) { art.picture(g, .05f); most = Math.max(most, art.all); points = Math.max(points, art.movingPoints); for (int k = 0; k < art.all; k++) for (float q : art.model[k]) ok(!Float.isNaN(q) && Math.abs(q) < 400, "drawn somewhere sensible"); } }
          java.util.Set<Integer> s = new java.util.HashSet<>(); for (Ride.Thing q : g.things) if (q.kind == Ride.STAR && q.got >= 0) s.add(q.place); System.out.printf("picture: at most %d things drawn, room for %d; at most %d loose points, room for %d; %d stars in the sky%n", most, art.mesh.length, points, art.moving.length / Shapes.SIZE, s.size()); ok(s.size() >= 9 && most < art.mesh.length && points < art.moving.length / Shapes.SIZE, "room for everything"); }
        // The plan of a ride.
        for (int seed = 0; seed < 200; seed++) { Ride g = new Ride(new Balance(null), seed); g.feel(seed % 3); g.press("a"); Ride.Thing w = null; int d = 0; for (Ride.Thing t : g.things) { if (w != null) ok(t.at - w.at >= (t.side == w.side ? 1.5 : 4), "time to change sides"); w = t; if (t.kind == Ride.DUCK) d++; } ok(w.at < Ride.TIME - 2 && d >= 10 && g.things.get(0).at >= 8, "the plan"); }
        // What goes by: one surprise at a time, none while salmon leap, none between the light in the middle and the next curve, and what is on the left only while the owl is not there.
        for (feel = 1; feel < 3; feel++) for (int seed = 0; seed < 60; seed++) { Ride g = new Ride(new Balance(null), seed); g.feel(feel); g.press("a"); int[] n = new int[3]; for (Ride.Sight s : g.sights) { n[s.what]++; if (s.what == Ride.ROCK) continue;
            for (Ride.Sight o : g.sights) ok(o == s || o.what == Ride.ROCK || o.from >= s.to || o.to <= s.from, "one at a time");
            Ride.Thing last = null; for (Ride.Thing q : g.things) { if (q.kind == Ride.SALMON) ok(q.at + 1.6 < s.from || q.at > s.to, "not while salmon leap"); if (last != null && last.side == 0 && q.side != 0) ok(s.to <= last.at || s.from >= q.at - 1, "nothing before a change of side"); if (s.what == Ride.ORCAS && q.at > s.from && q.at < s.to) ok(q.side > 0, "orcas while the owl is on the right"); last = q; } }
            ok(n[Ride.ORCAS] == 1 && n[Ride.ROCK] == 1 && n[Ride.EAGLE] >= 1, "all three come"); }
        feel = Feel.USUAL; { double orca = 9, rock = 9; for (int seed = 0; seed < 12; seed++) for (double late : new double[] {.6, 2, 4}) { Person p = person(.10, .02, .8, late); Ride g = new Ride(new Balance(null), seed); p.on = false; run(g, p, 2); g.press("a"); p.on = true; for (int i = 0; i < 60 * 170; i++) { g.step(DT, p.kg(g, DT)); if (g.phase == Ride.Phase.RIDE) for (Ride.Sight s : g.sights) { if (s.what == Ride.ORCAS && g.t > s.from + 1 && g.t < s.to) orca = Math.min(orca, g.x); if (s.what == Ride.ROCK && g.t > s.to - 6 && g.t < s.to - 1) rock = Math.min(rock, g.x); } } }
            System.out.printf("picture: furthest left the owl is while the orcas are up %.2f, while the big rock goes by %.2f (the left edge is -2.10)%n", orca, rock); ok(orca > -.8 && rock > -.8, "the owl is not in front of them"); }
        // Stepping off waits at once, and back on goes on from the same place.
        Person p = person(.12, .02, .6, .6); Ride g = begin(p, false); run(g, p, 40); ok(g.phase == Ride.Phase.RIDE, "riding"); double t = g.t; p.on = false; run(g, p, .2); ok(g.phase == Ride.Phase.PAUSE && g.t - t < .25, "waits at once"); run(g, p, 300); ok(g.phase == Ride.Phase.PAUSE && g.t - t < .4 && g.pace < .01, "and waits"); t = g.t; p.on = true; p.middle = -.1; run(g, p, 1.5); ok(g.phase == Ride.Phase.RIDE, "goes on"); ok(g.t - t < .6, "gently"); run(g, p, 5); ok(g.t - t > 3, "riding again");
        // Stepping off slowly is not a lean.
        p = person(0, 0, .6, .6); g = begin(p, false); run(g, p, 60); double x = g.x; for (int i = 0; i < 40; i++) { double w = 70 * (1 - i / 40.0) * .5; g.step(DT, new double[] {70 * .25 * Math.max(0, 1 - i / 20.0) - 2.1, 70 * .25 * Math.max(0, 1 - i / 20.0) - 3.5, w / 2 - 1.6, w / 2 - 1.9}); } ok(g.phase == Ride.Phase.PAUSE && Math.abs(g.x - x) < .5, "stepping off is not steering: " + (g.x - x));
        // One odd reading is nothing. The board going away waits too.
        p = person(.1, 0, .6, .6); g = begin(p, false); run(g, p, 60); g.step(DT, new double[4]); run(g, p, 1); ok(g.phase == Ride.Phase.RIDE, "one odd reading"); run(g, null, .3); ok(g.phase == Ride.Phase.PAUSE, "board gone"); g.press("a"); ok(g.phase == Ride.Phase.RIDE, "goes on with the remote"); run(g, null, 5); ok(g.phase == Ride.Phase.RIDE, "without the board");
        // Only a remote.
        g = new Ride(new Balance(null), 5); g.press("a"); ok(g.phase == Ride.Phase.RIDE, "no board: straight on"); int got = 0, press = 0; double wait = 0;
        for (double s = 0; g.phase == Ride.Phase.RIDE; s += DT) { g.step(DT, null); wait -= DT; for (Ride.Thing n : g.things) if (n.at > g.t && !Double.isNaN(n.x)) { double off = n.x - g.x; if (Math.abs(off) > .8 && Math.abs(g.v) < .1 && wait < 0) { g.press(off < 0 ? "left" : "right"); press++; wait = 1; } break; } }
        for (Ride.Thing n : g.things) if (n.got >= 0) got++; System.out.printf("%-34s reached %2d of %d with %d presses%n", "left and right on a remote", got, g.things.size(), press); ok(got > g.things.size() * .8, "a remote is enough");
        ok(g.phase == Ride.Phase.REST, "rests"); run(g, null, 600); ok(g.phase == Ride.Phase.REST, "for as long as they like"); g.press("right"); g.press("right"); g.press("right"); g.press("a"); ok(g.leave, "done");
        g = new Ride(new Balance(null), 5); g.press("a"); run(g, null, 3); g.press("b"); ok(g.phase == Ride.Phase.PAUSE, "any other button waits"); g.press("right"); g.press("a"); ok(g.sit && g.phase == Ride.Phase.RIDE && g.t > 2, "sits down and goes on"); g.press("up"); g.press("right"); g.press("right"); g.press("a"); ok(g.phase == Ride.Phase.REST, "stop");
        // The empty board is learned, kept, and learned again when it settles differently; feet are never taken for an empty board.
        Balance b = new Balance(null); for (int i = 0; i < 90; i++) b.read(new double[] {-2.1, -3.5, -1.6, -1.9}, DT); ok(!b.on && b.save().equals("-2.10 -3.50 -1.60 -1.90"), "empty: " + b.save()); b = new Balance(b.save()); for (int i = 0; i < 90; i++) b.read(new double[] {-1.1, -2.5, -1, -1.9}, DT); ok(b.save().startsWith("-1.10"), "settled differently");
        b = new Balance("-2.10 -3.50 -1.60 -1.90"); b.sit = true; for (int i = 0; i < 600; i++) b.read(new double[] {-1.3, -2.6, -.7, -1}, DT); ok(b.on && b.save().startsWith("-2.10"), "light feet count: " + b.save()); for (String s : new String[] {"", "1 2", "a b c d", "1 2 3 99", "NaN 1 1 1"}) ok(new Balance(s).save() == null, "a bad saved line is left out: " + s);
        ok(new Balance(null).smoothing() > 0, "smoothing"); g = begin(person(.12, .02, .6, .6), false); p = person(.12, .02, .6, .6); run(g, p, 60); String h = g.history(); ok(h.split("\n").length > 300 && !h.contains("70\n"), "the record"); System.out.println(h.substring(0, h.indexOf('\n', 400)));
        // Anything pressed at any time, on a board that comes and goes: never stuck.
        Random r = new Random(4); String[] k = {"left", "right", "up", "down", "a", "b", "one", "plus"}; g = new Ride(new Balance(null), 9); p = person(.1, .05, .5, .5); for (int i = 0; i < 400000; i++) { if (r.nextInt(200) == 0) g.press(k[r.nextInt(8)]); if (r.nextInt(400) == 0) p.on = !p.on; if (r.nextInt(300) == 0) g.feel(r.nextInt(3)); g.step(DT, i / 5000 % 5 == 4 ? null : p.kg(g, DT)); ok(!Double.isNaN(g.x) && Math.abs(g.x) < 3 && g.side <= Math.max(0, g.options().length - 1) && g.t < 121, "always somewhere sensible"); }
        long s0 = System.nanoTime(); short[] m = Tide.make(); int most = 0; double all = 0, jump = 0, step = 0; for (int i = 0; i < m.length; i++) { most = Math.max(most, Math.abs(m[i])); all += (double) m[i] * m[i]; int d = Math.abs(m[i] - m[(i + 1) % m.length]); if (i == m.length - 1) jump = d; else step = Math.max(step, d); }
        System.out.printf("music: %d s, loudest %d, usual %.0f, made in %d ms here, step at the join %.0f (largest anywhere %.0f)%n", m.length / Tide.RATE, most, Math.sqrt(all / m.length), (System.nanoTime() - s0) / 1000000, jump, step); ok(most > 5000 && most < 26000 && jump < step, "music");
        System.out.println("ride checks pass");
    }
}
