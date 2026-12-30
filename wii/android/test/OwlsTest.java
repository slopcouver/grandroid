package ca.grandroid.lean;
import java.util.*;
/** Woolly Owls' rules, played through on the Mac. */
public class OwlsTest {
    static void ok(boolean b, String s) { if (!b) throw new AssertionError(s); }
    static Owls at(long seed) { Owls g = new Owls(seed); g.press("left"); g.press("a"); g.step(.05f, 0); for (int i = 0; i < 40; i++) g.step(.02f, 0); g.press("a"); ok(g.phase == Owls.Phase.AIM, "aiming"); for (int i = 0; i < 30; i++) g.step(.02f, 0); return g; }
    static int roll(Owls g, float aim) { g.aim = aim; g.press("a"); ok(g.phase == Owls.Phase.ROLL, "rolling"); int n = 0; while (g.phase == Owls.Phase.ROLL) { g.step(1 / 60f, 0); ok(++n < 700, "the ball stops"); } return g.last; }
    public static void main(String[] a) {
        int none = 0, n = 0, sum = 0, all = 0; double bestSum = 0; int[] how = new int[11];
        for (long seed = 0; seed < 40; seed++) {
            int best = 0;
            for (float x = -1.9f; x < 1.95f; x += .1f) { Owls g = at(seed); for (Owls.Bird p : g.owls) for (Owls.Bird q : g.owls) ok(p == q || Math.hypot(p.x - q.x, p.y - q.y) > .76, "too close"); int k = roll(g, x); how[k]++; n++; sum += k; if (k == 0) none++; if (k == 10) all++; best = Math.max(best, k); ok(g.woke == k && g.total == k && g.score[0] == k && g.up.size() == k && g.owls.size() == 10 - k, "adds up"); }
            bestSum += best;
        }
        System.out.printf("any aim: %.1f owls, nothing %d%%, all ten %d%%, best aim %.1f; spread %s%n", sum / (double) n, 100 * none / n, 100 * all / n, bestSum / 40, Arrays.toString(how));
        for (long seed = 0; seed < 60; seed++) for (float x = -1.8f; x < 1.9f; x += .31f) {              // drawn at any speed, steady or not
            Owls g = at(seed), h = at(seed); int k = roll(g, x); h.aim = x; h.press("a"); Random r = new Random(seed); while (h.phase == Owls.Phase.ROLL) h.step(r.nextInt(9) == 0 ? .05f : .005f + r.nextFloat() * .02f, 0);
            ok(k == h.last && g.awake() == h.awake() && Float.floatToIntBits(g.bx) == Float.floatToIntBits(h.bx) && Arrays.equals(g.up.stream().mapToInt(b -> b.note).toArray(), h.up.stream().mapToInt(b -> b.note).toArray()), "the same roll ends the same"); }
        { Owls g = at(1); for (int i = 0; i < 60 * 600; i++) g.step(1 / 60f, 0); ok(g.phase == Owls.Phase.AIM && g.aim == 0, "ten minutes of thinking is fine"); }
        { Owls g = at(1); g.press("right"); ok(Math.abs(g.aim - .15) < .001, "one press, a small step"); for (int i = 0; i < 500; i++) g.step(.02f, 1); ok(g.aim == 1.9f, "stays on the lane"); }
        { Owls g = new Owls(1); for (int i = 0; i < 9; i++) g.press("right"); ok(g.people == 6, "six at most"); for (int i = 0; i < 9; i++) g.press("left"); ok(g.people == 1, "one at least"); }
        for (int people = 1; people <= 6; people++) {
            Owls g = new Owls(people); g.pretendPeople = people; Set<String> said = new TreeSet<>(); int most = 0; boolean done = false;
            for (int i = 0; i < 60 * 1500 && !done; i++) { g.step(1 / 60f, g.pretend()); said.add(g.title()); said.add(g.hint()); most = Math.max(most, g.up.size()); done = g.phase == Owls.Phase.END && g.since > 4; }
            ok(done, people + " people reach the end"); int s = 0; for (int i = 0; i < people; i++) { s += g.score[i]; ok(g.score[i] > 15, "everyone wakes some"); } ok(s == g.total, "total");
            System.out.printf("%d people: %d owls %s in %.1f minutes%n", people, g.total, Arrays.toString(Arrays.copyOf(g.score, people)), g.time / 60);
            for (String w : said) ok(w.length() < 36, "short words: " + w);
            g.press("a"); ok(g.phase == Owls.Phase.PEOPLE, "again");
        }
        System.out.println("owls checks pass");
    }
}
