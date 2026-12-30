package ca.grandroid.lean;
import java.util.*;
/** Checks Follow the Goose's rules with pretend players. "numbers" prints how each of them got on. */
public class GooseTest {
    static int n;
    static void ok(boolean b, String s) { n++; if (!b) throw new AssertionError(s); }
    /** Somebody with an arm that turns from hanging down to up, holding something at any angle, whose own zero is off. */
    static final class Person {
        double late, shake, range = 1, drift = .12, hold = 1.3; boolean left = true, right = true, board = true, hands = true, still, swap, up; double cord = 1e9, back = 1e9, off = 1e9; long seed = 3;
        double[][] grip = {{1, 0, 0}, {.2, 1, .1}}; int leftId = Hands.NUNCHUK - 11;
    }
    static final class Result { int landed, moves, honks, cheers, played; double seconds; Goose g; int most, usual; }
    static double[] turn(double a, double[] grip) {       // which way down is, seen from the thing in the hand
        double y = -Math.cos(a), z = Math.sin(a), c = Math.cos(grip[0]), s = Math.sin(grip[0]), x = y * s, y2 = y * c; c = Math.cos(grip[1]); s = Math.sin(grip[1]);
        return new double[] {x * c + z * s, y2, -x * s + z * c};
    }
    static Result play(Person p, boolean sit, int... plan) {
        Goose.PLAN = plan; Random r = new Random(p.seed);
        Goose g = new Goose(new Balance("0.2 -0.1 0.3 0.1")); g.press("a"); g.sit = sit; g.press("a"); Result q = new Result(); q.g = g;
        double[] arm = new double[2]; double lean = 0, t = 0, dt = 1 / 60.0, beat = 0, rate = Song.BPM / 60.0, last = -99; int runs = 0;
        IdentityHashMap<Goose.Move, double[]> seen = new IdentityHashMap<>();
        for (; t < 400 && g.phase != Goose.Phase.REST; t += dt) {
            double[] to = new double[2]; double way = 0;
            if (g.phase == Goose.Phase.RIGHT) to[1] = 1; if (g.phase == Goose.Phase.LEFT) to[0] = 1; if (g.phase == Goose.Phase.BOTH && !p.still) to[0] = to[1] = 1; if (g.phase == Goose.Phase.LEAN_R) way = 1; if (g.phase == Goose.Phase.LEAN_L) way = -1;
            if (g.phase == Goose.Phase.SONG) {
                if (runs != g.runs) { runs = g.runs; beat = g.begin(); }
                beat += dt * rate;
                for (Goose.Move m : g.moves) seen.computeIfAbsent(m, k -> new double[] {m.at / rate + p.late - .25, m.at / rate + p.late + Math.max(p.hold, m.hold / rate + .3)});
                double now = beat / rate;
                int shown = 0; for (Goose.Move m : g.moves) if (!m.over && beat > m.at - Goose.SIGHT) shown++; q.most = Math.max(q.most, shown); if (beat < 11) q.usual = Math.max(q.usual, shown);
                if (!p.still) for (Map.Entry<Goose.Move, double[]> e : seen.entrySet()) if (now > e.getValue()[0] && now < e.getValue()[1]) { Goose.Move m = e.getKey(); if (m.uses(0)) to[p.swap ? 1 : 0] = 1; if (m.uses(3)) to[p.swap ? 0 : 1] = 1; if (m.uses(1)) way = p.swap ? 1 : -1; if (m.uses(2)) way = p.swap ? -1 : 1; }
                if (p.up) to[0] = to[1] = 1;
                if (g.honk > q.honks) { ok(beat - last > 2.5, "honks are never close together"); last = beat; q.honks = g.honk; }
            }
            for (int i = 0; i < 2; i++) arm[i] += (to[i] - arm[i]) * Math.min(1, dt / .35);
            lean += (way * .12 * p.range - lean) * Math.min(1, dt / .4);
            double tremble = p.shake * Math.sin(t * 2 * Math.PI * 5.1);
            List<Hands.Sense> s = new ArrayList<>();
            double played = g.phase == Goose.Phase.SONG ? (beat - g.begin()) / rate : 0;
            for (int i = 0; i < 2; i++) {
                boolean cut = i == 0 && played > p.cord && played < p.back;
                if (!p.hands || !(i == 0 ? p.left : p.right) || cut) continue;
                double[] d = turn(.25 + p.drift * Math.sin(t * .7 + i) + tremble + arm[i] * 2.2 * p.range, p.grip[i]);
                double z = i == 0 ? .16 : -.28;              // each one's own zero is off
                s.add(new Hands.Sense(i == 1 ? 0x1009736 : p.leftId - (played > p.back ? 4 : 0), d[0] + z + r.nextGaussian() * .012, d[1] - z + r.nextGaussian() * .012, d[2] + z * .5 + r.nextGaussian() * .012));
            }
            double l = lean + .010 * Math.sin(t * .9) + tremble * .05, kg = sit ? 14 : 60;
            double[] b = !p.board || played > p.off ? null : new double[] {kg * (1 + l) / 4 + .2, kg * (1 + l) / 4 - .1, kg * (1 - l) / 4 + .3, kg * (1 - l) / 4 + .1};
            if (t < 1.5 && b != null) b = new double[] {.2, -.1, .3, .1};
            g.step(g.phase == Goose.Phase.SONG ? beat : Double.NEGATIVE_INFINITY, dt, s, b);
        }
        ok(g.phase == Goose.Phase.REST, "the song always comes to its end: " + g.phase + " " + g.beat);
        q.landed = g.landed; q.moves = seen.size(); q.honks = g.honk; q.cheers = g.cheer; q.seconds = t;
        return q;
    }
    /** The goose's wings are the player's arms: how late are they, how much do they flutter, and do they ever do something else? */
    static void wings() {
        for (double shake : new double[] {0, .12}) {
            Goose.PLAN = new int[] {Goose.HANDS, Goose.HANDS, Goose.HANDS}; Goose g = new Goose(new Balance(null)); g.press("a"); g.press("a"); g.only = true;
            Random r = new Random(4); double dt = 1 / 60.0, arm = 0, beat = 0, low = 0; int runs = 0; double[] hand = new double[60 * 200], wing = new double[hand.length]; int k = 0;
            for (double t = 0; t < 120 && k < 60 * 30; t += dt) {
                double to = g.phase == Goose.Phase.RIGHT || g.phase == Goose.Phase.BOTH ? 1 : 0, left = g.phase == Goose.Phase.LEFT || g.phase == Goose.Phase.BOTH ? 1 : 0;
                if (g.phase == Goose.Phase.SONG) { if (runs != g.runs) { runs = g.runs; beat = g.begin(); } beat += dt * Song.BPM / 60; to = .5 - .5 * Math.cos(k * dt * 2 * Math.PI / 2.4); left = 0; }      // up and down all the time, whatever is asked
                arm += (to - arm) * (g.phase == Goose.Phase.SONG ? 1 : Math.min(1, dt / .3)); low += (left - low) * Math.min(1, dt / .3);
                double a = arm * 1.6 + shake * Math.sin(t * 2 * Math.PI * 5), b = low * 1.6; List<Hands.Sense> s = new ArrayList<>(); s.add(new Hands.Sense(7, r.nextGaussian() * .012, -Math.cos(a), Math.sin(a))); s.add(new Hands.Sense(Hands.NUNCHUK, 0, -Math.cos(b), Math.sin(b)));
                g.step(g.phase == Goose.Phase.SONG ? beat : Double.NEGATIVE_INFINITY, dt, s, null);
                if (g.phase == Goose.Phase.SONG && beat < 12) { double[] rest = {0, -1, 0}, up = {0, -Math.cos(1.6), Math.sin(1.6)}; hand[k] = ((-Math.cos(a) + 1) * (up[1] + 1) + Math.sin(a) * up[2]) / ((up[1] + 1) * (up[1] + 1) + up[2] * up[2]); wing[k++] = g.again == null ? g.shows(Goose.RH) : Double.NaN; }
            }
            ok(k > 800, "the song was played"); double best = 1e9; int late = 0;
            for (int d = 0; d < 30; d++) { double e = 0; int n = 0; for (int i = 60; i < k; i++) if (!Double.isNaN(wing[i])) { e += Math.abs(wing[i] - hand[i - d]); n++; } if (e / n < best) { best = e / n; late = d; } }
            System.out.printf(Locale.ROOT, "wing behind the hand%s: %.0f ms, off by %.0f%% of the way on average after that%n", shake > 0 ? ", shaking" : "", late * dt * 1000, best * 100); ok(late * dt <= .07, "the wing goes along with the hand: " + late * dt); ok(best < (shake > 0 ? .06 : .04), "and does what the hand does: " + best);
        }
    }
    /** Four plain beats; shapes that rest on each of them; four counts first. */
    static void beat(Song song) {
        for (int b = -8; b < 60; b++) ok(Math.abs(GooseArt.step(b) - b) < 1e-4, "on every beat everything is in its place"); for (double b = 0; b < 4; b += .01) ok(GooseArt.step(b + .01) > GooseArt.step(b), "and never goes back"); ok(GooseArt.step(.1) < .05 && GooseArt.step(-.1) > -.05, "it rests there a little");
        for (int from : new int[] {-Song.IN, 12}) {
            Song.Player p = song.new Player(from, 48); p.band = 3; p.accent = 22; short[] s = new short[480], all = new short[Tune.RATE * 90]; int n = 0; for (int k; (k = p.fill(s)) > 0; n += k) System.arraycopy(s, 0, all, n, k);
            Song.Player q = song.new Player(from, 48); q.band = 3; short[] plain = new short[all.length]; n = 0; for (int k; (k = q.fill(s)) > 0; n += k) System.arraycopy(s, 0, plain, n, k);
            int first = -1, last = -1; for (int i = 0; i < n; i++) if (all[i] != plain[i]) { if (first < 0) first = i; last = i; } double at = (first / (double) Tune.RATE - Mix.LEAD) * Song.BPM / 60 + from; ok(Math.abs(at - 22) < .01 && last - first < Song.BEAT / 2, "the extra drum is on its beat: " + at);
        }
        for (Goose g : new Goose[] {play(person(p -> { }), false, H, H, H).g}) { ok(g.history().contains(g.landed + " close to it") && g.landed == 15, "on the beat: " + g.history()); System.out.println(g.history().split("\n")[0]); }
        System.out.println(play(person(p -> p.late = 1), false, H, H, H).g.history().split("\n")[0]);
        count();
    }
    static void count() { Goose g = new Goose(new Balance(null)); g.pretending = true; g.only = true; List<Hands.Sense> none = new ArrayList<>(); g.step(0, .02, none, null); int[] seen = new int[4]; for (double b = -8; b < 1; b += .02) { g.step(b, .024, none, null); for (Goose.Move m : g.moves) ok(m.at == Math.rint(m.at), "always on a beat"); } ok(g.moves.get(0).at == 0, "the first is on the first Row"); }
    static final int H = Goose.HANDS, F = Goose.FEET, C = Goose.CROSS, A = Goose.ALL;
    static Person person(java.util.function.Consumer<Person> c) { Person p = new Person(); c.accept(p); return p; }
    static Result show(String who, Person p, int... plan) { Result r = play(p, false, plan); System.out.printf("%-34s %2d of %2d landed, %d honks, %.0f s%n", who, r.landed, r.moves, r.honks, r.seconds); return r; }

    public static void main(String[] a) {
        // the song
        for (int l = 0; l < 4; l++) ok(Song.WORDS[l].length == Song.WHEN[l].length, "every word has its time");
        ok(Song.word(0) == 0 && Song.word(3) == 4 && Song.line(4) == 1 && Song.word(8 + 2) == 2 && Song.line(15.9) == 3 && Song.line(16) == 0, "words follow the beat");
        Song song = new Song(); Song.Player sp = song.new Player(-Song.IN, 48); short[] s = new short[480]; long all = 0; int most = 0; for (int k; (k = sp.fill(s)) > 0; all += k) { sp.band = (int) (all / 400000); for (int i = 0; i < k; i++) most = Math.max(most, Math.abs(s[i])); }
        ok(all == (int) (Mix.LEAD * Tune.RATE) + 56 * Song.BEAT + Song.RING, "as long as it should be"); ok(most < 26001 && most > 8000, "never too loud: " + most);
        for (short[] h : new short[][] {Honk.one(), Honk.happy()}) { int m = 0; for (short v : h) m = Math.max(m, Math.abs(v)); ok(m <= 9000 && m > 6000 && h.length < Honk.RATE, "a short honk, no louder than the band: " + m); ok(Math.abs(h[0]) < 400 && Math.abs(h[h.length - 1]) < 400, "no click"); }

        boolean both = a.length > 0;
        System.out.printf(Locale.ROOT, "a move can be seen %.1f s before its beat, full size %.1f s before%n", Goose.SIGHT * 60 / Song.BPM, (Goose.SIGHT - .5) * 60 / Song.BPM);
        ok((Goose.SIGHT - .5) * 60 / Song.BPM >= 4, "at least four seconds to see it coming");
        int[] hands = {H, H, H}, full = {H, F, C, A};
        for (int part = 0; part < 2; part++) {
            int[] plan = part == 0 ? hands : full; System.out.println(part == 0 ? "-- hands only" : "-- hands, feet, crossed, everything");
            Result r = show("on time", person(p -> { }), plan); ok(r.landed == r.moves && r.honks == 0, "everything lands: " + r.g.history()); ok(r.most <= 3, "at most three on the screen, and only once a verse went well: " + r.most); ok(r.usual <= 2, "otherwise two: " + r.usual);
            r = show("1 second late", person(p -> p.late = 1), plan); ok(r.landed >= r.moves - 1 && r.honks <= 1, "1 s late lands: " + r.g.history());
            r = show("2 seconds late", person(p -> p.late = 2), plan); ok(r.landed >= r.moves * .75 && r.honks <= 1, "2 s late lands: " + r.g.history());
            r = show("3 seconds late", person(p -> p.late = 3), plan); ok(r.landed >= r.moves * .5 && r.honks <= 2, "3 s late: " + r.g.history());
            r = show("4 seconds late", person(p -> p.late = 4), plan); ok(r.honks <= 2, "4 s late: " + r.g.history());
            r = show("shaking", person(p -> p.shake = .25), plan); ok(r.landed >= r.moves * .9 && r.honks == 0, "shaking: " + r.g.history());
            r = show("a quarter of the range", person(p -> p.range = .28), plan); ok(r.landed >= r.moves * .9 && r.honks == 0, "small moves count: " + r.g.history());
            r = show("small, shaking, 1.5 s late", person(p -> { p.range = .4; p.shake = .12; p.late = 1.5; }), plan); ok(r.landed >= r.moves * .8, "all of that: " + r.g.history());
            r = show("moves less than when measured", person(p -> { p.range = 1; p.hold = .5; }), plan); ok(r.landed >= r.moves * .9, "short moves: " + r.g.history());
            r = show("only the right hand", person(p -> { p.left = false; p.board = false; }), plan); ok(r.landed == r.moves && r.honks == 0, "one hand: " + r.g.history());
            r = show("only the Nunchuk", person(p -> { p.right = false; p.board = false; }), plan); ok(r.landed == r.moves && r.honks == 0, "one hand: " + r.g.history());
            r = show("upside down and sideways", person(p -> p.grip = new double[][] {{Math.PI, .4}, {Math.PI / 2, 2}}), plan); ok(r.landed == r.moves && r.honks == 0, "any way up: " + r.g.history());
            r = show("two remotes", person(p -> p.leftId = 0x123fc), plan); ok(r.landed == r.moves, "two remotes: " + r.g.history());
            r = show("always the wrong side", person(p -> p.swap = true), plan); ok(r.honks <= 1, "trying is never honked at: " + r.g.history());
            r = show("hands kept up", person(p -> p.up = true), H, H, H); ok(r.honks == 0, "tired of holding, not missing: " + r.g.history());
            r = show("only watching", person(p -> p.still = true), plan); ok(r.landed == 0 && r.honks == 1 && r.moves <= 10, "one honk, then fewer moves: " + r.g.history());
            r = show("watching and shaking", person(p -> { p.still = true; p.shake = .25; }), plan); ok(r.landed == 0, "shaking alone is not a move: " + r.g.history());
            r = show("cord out after 25 s", person(p -> p.cord = 25), plan); ok(r.landed >= r.moves - 2 && r.honks == 0, "goes on with one hand: " + r.g.history());
            r = show("cord out and in again", person(p -> { p.cord = 25; p.back = 35; }), plan); ok(r.landed >= r.moves - 2 && r.honks <= 1, "and with two again: " + r.g.history());
            r = show("board off after 35 s", person(p -> p.off = 35), plan); ok(r.landed >= r.moves - 2 && r.honks == 0, "goes on with the hands: " + r.g.history());
            if (part == 1) { r = show("only the board", person(p -> p.hands = false), plan); ok(r.landed == r.moves && r.honks == 0, "only feet: " + r.g.history()); ok(r.g.history().indexOf("hand") < 0, "and nothing asked of the hands"); }
            r = play(person(p -> { }), true, plan); ok(r.landed == r.moves, "sitting: " + r.g.history());
            for (int seed = 0; seed < 8; seed++) { int k = seed; r = play(person(p -> { p.seed = k; p.late = k * .2; p.shake = k * .02; p.range = 1 - k * .08; }), false, plan); ok(r.landed >= r.moves - 1, "someone or other: " + r.g.history()); }
        }
        wings();
        beat(song);
        // the honk can be switched off
        Goose q = new Goose(new Balance(null)); q.press("a"); q.press("up"); q.press("right"); ok(!q.honks && q.row == 2, "honk off"); q.press("a"); ok(q.row == 3 && q.phase == Goose.Phase.CHOOSE, "down to Play"); q.press("up"); q.press("up"); q.press("left"); ok(q.only && q.plan().length == 3, "just the hands"); q.press("a"); q.press("a"); q.press("a"); ok(q.phase == Goose.Phase.FIND, "play");
        // buttons under the fingers do nothing in the song; only stop does
        Goose.PLAN = hands; q.pretending = true; q.step(Double.NEGATIVE_INFINITY, .02, new ArrayList<>(), null); ok(q.phase == Goose.Phase.SONG && q.beat == -Song.IN, "begins at the beginning: " + q.beat);
        for (double b = -Song.IN; b < 20; b += .02) q.step(b, .024, new ArrayList<>(), null); for (String k : new String[] {"a", "b", "left", "up", "one"}) q.press(k); ok(q.phase == Goose.Phase.SONG, "still singing"); ok(q.landed >= 5, "the goose can follow itself: " + q.landed);
        q.press("stop"); ok(q.phase == Goose.Phase.PAUSE && q.from == 16, "waits, and goes on from this verse"); q.pretending = false; q.press("a"); ok(q.phase == Goose.Phase.SONG && q.begin() == 12, "with four beats first"); q.press("stop"); q.press("right"); q.press("a"); ok(q.phase == Goose.Phase.CHOOSE, "or stops");
        String h = play(person(p -> { }), false, full).g.history(); System.out.println(h); ok(!h.contains("kg") && h.contains("right-hand"), "what is kept in memory is shares only");
        System.out.println(n + " checks pass");
    }
}
