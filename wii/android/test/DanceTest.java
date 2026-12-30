package ca.grandroid.lean;
import java.util.*;
/** Boots and Feathers: can the steps in Steps.java be danced, does every button do what it says, and does the sound keep to the beat. java ... DanceTest [file.wav] */
public class DanceTest {
    static void ok(boolean b, String s) { if (!b) throw new AssertionError(s); }
    /** Runs the clock from where the run is now up to this beat. */
    static void to(Dance g, double beat) { for (double b = Math.max(-1, g.beat); g.run != null && b < beat; b += .02) g.step(b); if (g.run != null) g.step(beat); }

    static void steps() {
        int free = 1; Steps.Pose was = Steps.START;
        for (int i = 0; i < Steps.COUNTS; i++) {
            Steps.Pose p = Steps.AFTER[i]; int f = Steps.FOOT[i]; String at = "count " + (i + 1) + ": ";
            boolean sway = Steps.SAY[i].equals("sway");
            if (f >= 0) ok(f == free, at + "that foot has the weight"); if (f >= 0 && p.on == f) free = 1 - f;
            ok(p.x[0] <= p.x[1], at + "the feet cross"); ok(p.z[0] >= 0 && p.z[1] >= 0, at + "behind the starting spot"); ok(p.x[1] - p.x[0] <= 1 && Math.abs(p.z[1] - p.z[0]) <= 1, at + "too far apart");
            for (int k = 0; k < 2; k++) { ok(Math.abs(p.x[k]) <= 2 && p.z[k] <= 2, at + "too far from the start"); ok(k == f || p.x[k] == was.x[k] && p.z[k] == was.z[k], at + "the other foot moved"); }
            ok(f >= 0 || Steps.SAY[i].isEmpty() || Steps.CLAP[i], at + "a word with nothing to do"); ok(!sway || p.on == f, at + "a sway takes the weight"); was = p;
        }
        ok(was.x[0] == 0 && was.x[1] == 0 && was.z[0] == 0 && was.z[1] == 0 && free == 1 && was.on == Steps.START.on, "ends where it began, right foot free"); ok(Steps.LINE.length == 8 && Steps.WAY[0] == 1 && Steps.WAY[1] == -1, "the arrows"); for (int i = 2; i < 8; i++) ok(Steps.WAY[i] == 0, "no arrow for line " + i);
    }
    static void flow() {
        Dance g = new Dance(); ok(g.count() == -1 && g.in() == 0, "quiet"); for (String k : "left right up down b".split(" ")) g.press(k); ok(g.phase == Dance.Phase.READY, "only OK goes on"); g.press("a"); ok(g.phase == Dance.Phase.CHOOSE && g.row == 2 && g.side == 0, "choose, on Learn it");
        g.press("up"); ok(g.row == 1 && !g.sit, "how"); g.press("right"); ok(g.sit, "sitting"); g.press("up"); g.press("right"); ok(g.speed == 1, "medium"); g.press("right"); ok(g.speed == 1, "stops there"); g.press("a"); g.press("a"); ok(g.row == 2 && g.run == null, "OK walks down to the last row");
        // Learn all four eights with OK only.
        g.press("a"); ok(g.phase == Dance.Phase.LEARN && g.run.bpm == Dance.LEARN && !g.run.tune, "learning, slowly");
        for (int e = 0; e < 4; e++) {
            to(g, 1); ok(g.in() == 2 && !g.together() && g.count() == e * 8, "counting in to eight " + e); to(g, 4); ok(g.in() == 0 && g.count() == e * 8 && g.move == 1, "the boot is down on the beat"); to(g, 11.4); ok(g.count() == e * 8 + 7 && !g.together(), "watch"); to(g, 12); ok(g.together() && g.in() == 1, "now together"); to(g, 16); ok(g.count() == e * 8, "again from the start"); to(g, 26); ok(g.phase == Dance.Phase.ASK && g.run == null, "it waits");
            if (e == 1) { g.press("right"); g.press("a"); ok(g.eight == 1 && g.run != null, "Again"); to(g, 14); g.press("down"); ok(g.phase == Dance.Phase.PAUSE, "paused while learning"); g.press("a"); ok(g.phase == Dance.Phase.LEARN && g.together() && g.run.beats.length == 13, "carries on together"); to(g, 30); }
            ok(g.side == 0 && g.options()[0].equals(e < 3 ? "Next" : "Dance"), "OK goes on"); g.press("a");
        }
        ok(g.phase == Dance.Phase.DANCE && g.run.bpm == 80 && g.run.tune && g.sit, "dancing"); ok(g.run.beats.length == 4 + 192 + 2, "six times");
        for (String k : "left right up down a b".split(" ")) for (double at : new double[] {0, 3.2, 4, 40.7, 195.3}) {
            Dance q = new Dance(); q.press("a"); q.press("right"); q.press("a"); to(q, at); q.press(k); ok(q.phase == Dance.Phase.PAUSE && q.run == null, k + " pauses at " + at); int c = Math.max(0, (int) Math.floor(at + .5) - 4) / 8 * 8;
            q.press("a"); ok(q.phase == Dance.Phase.DANCE && q.run.beats[0] == -4 && q.run.beats[4] == c && q.run.beats.length == 4 + 192 - c + 2, k + " then OK: that eight again, after four counts, from " + at); to(q, 2); q.press("b"); q.press("a"); ok(q.run.beats[4] == c, "paused while counting in: the same place"); }
        to(g, 50); g.press("up"); g.press("right"); g.press("a"); ok(!g.sit && g.phase == Dance.Phase.PAUSE && g.side == 0, "stand up, still waiting, back on Keep going"); g.press("a"); to(g, 1000); ok(g.phase == Dance.Phase.REST && !g.leave, "rest, and it waits"); g.press("a"); ok(g.phase == Dance.Phase.DANCE && g.run.beats[4] == 0, "again"); to(g, 196.8); g.press("a"); ok(g.phase == Dance.Phase.REST, "a press as it ends"); g.press("right"); g.press("a"); ok(g.phase == Dance.Phase.CHOOSE && g.side == 1, "Change"); g.press("a"); to(g, 999); g.press("right"); g.press("right"); g.press("a"); ok(g.leave, "Done");
        Random r = new Random(3); String[] keys = {"left", "right", "up", "down", "a", "b"}; for (int t = 0; t < 3000; t++) { Dance q = new Dance(); for (int i = 0; i < 80; i++) { q.press(keys[r.nextInt(6)]); if (q.run != null) to(q, q.beat + r.nextInt(q.run.beats.length)); int n = q.options().length; ok(q.run != null ? n == 0 && q.count() >= 0 && q.count() < 192 : q.side < n && q.row >= 0 && q.row < 3, "never lost"); q.in(); q.together(); } }
        Dance p = new Dance(); p.pretend(); ok(p.phase == Dance.Phase.DANCE, "plays by itself");
    }
    static void clock() {
        Random r = new Random(1); Clock c = new Clock(5_000_000_000L); double last = -1, worst = 0;
        for (int i = 0; i < 6000; i++) { long now = 5_000_000_000L + i * 16_666_667L; double real = i / 60.0 * 1.0003 - .12; if (i < 6) c.hold(now); if (i % 15 == 0 && i > 5) c.hear(real + (r.nextDouble() - .5) * .01, now); double at = c.at(now); if (i > 100) { worst = Math.max(worst, Math.abs(at - real)); ok(at >= last, "never goes back"); } last = at; }
        ok(worst < .008, "stays with the sound: " + worst); System.out.printf("clock: at most %.1f ms off with reports that jump by 5%n", worst * 1000);
    }
    static short[] all(Mix m) { short[] s = new short[m.length()], b = new short[480]; int n = 0; for (int k; (k = m.fill(b)) > 0; n += k) System.arraycopy(b, 0, s, n, k); ok(n == s.length, "all of it"); return s; }
    static void sound(String wav) throws Exception {
        for (int bpm : new int[] {Dance.LEARN, 60, 80}) {
            long t0 = System.nanoTime(); Tune t = new Tune(bpm); double took = (System.nanoTime() - t0) / 1e6; Dance g = new Dance(); g.press("a"); if (bpm == 80) { g.speed = 1; } if (bpm != Dance.LEARN) g.press("right"); g.press("a"); ok(g.run.bpm == bpm, "speed " + g.run.bpm);
            Mix m = new Mix(g.run, t); short[] s = all(m); int most = 0; double sum = 0; for (short v : s) { most = Math.max(most, Math.abs(v)); sum += (double) v * v; }
            ok(most > 9000 && most < 26001, "loudness " + most); int lead = (int) (Mix.LEAD * Tune.RATE); for (int i = 0; i < lead; i++) ok(s[i] == 0, "quiet first");
            for (int k = 0; k < g.run.beats.length; k++) if (g.run.beats[k] < 0 && g.run.beats[k] != Dance.END) { int a = lead + k * t.beat, p = 0; for (int i = a; i < a + 300; i++) p = Math.max(p, Math.abs(s[i])); ok(p > 5000, "a tap on beat " + k); }
            int jump = 0; for (int k = 1; k < g.run.beats.length; k++) { int a = lead + k * t.beat; jump = Math.max(jump, Math.abs(s[a] - s[a - 1])); } ok(jump < 3500, "a click between beats: " + jump); ok(Math.abs(s[s.length - 1]) < 900, "ends quietly " + s[s.length - 1]);
            System.out.printf("%d beats a minute: %.0f s long, loudest %d, usual %.0f, made in %.0f ms here%n", bpm, s.length / (double) Tune.RATE, most, Math.sqrt(sum / s.length), took);
            if (wav != null && bpm == 60) try (var o = new java.io.FileOutputStream(wav)) { javax.sound.sampled.AudioSystem.write(new javax.sound.sampled.AudioInputStream(new java.io.ByteArrayInputStream(bytes(s)), new javax.sound.sampled.AudioFormat(Tune.RATE, 16, 1, true, false), s.length), javax.sound.sampled.AudioFileFormat.Type.WAVE, o); }
        }
        // Every note of the tune, as it really comes out: within 6 cents (a sixteenth of a half step) of where it should be.
        Tune q = new Tune(60); double far = 0; String[] note = {"D5", "G4", "B4", "A4", "D5", "D5", "B4"}; double[] at = {0, 2, 3, 12, 16 + 2, 24, 26};
        for (short[] s : new short[][] {q.guitar, q.fiddle}) for (int i = 0; i < note.length; i++) far = Math.max(far, Math.abs(cents(s, (int) ((at[i] + .25) * q.beat), Tune.hz(note[i]))));
        double off = cents(q.guitar, q.beat / 4, Tune.hz("D5") * Math.pow(2, 20 / 1200.0)); ok(Math.abs(off + 20) < 3, "this check can hear a wrong note: " + off);
        ok(far < 6, "out of tune by " + far + " cents"); System.out.printf("the tune is within %.1f cents%n", far);
        ok(Math.abs(Tune.hz("A4") - 440) < 1e-9 && Math.abs(Tune.hz("G4") - 392) < .1 && Math.abs(Tune.hz("F#4") - 370) < .1 && Math.abs(Tune.hz("D5") - 587.3) < .1 && Math.abs(Tune.hz("B4") - 493.9) < .1 && Math.abs(Tune.hz("E5") - 659.3) < .1 && Math.abs(Tune.hz("C5") - 523.3) < .1, "in tune");
    }
    /** How far the strongest tone near hz is from it, in hundredths of a half step. */
    static double cents(short[] s, int from, double hz) { double best = 0, at = 0; int n = Tune.RATE * 6 / 10; for (double c = -60; c <= 60; c += .5) { double f = hz * Math.pow(2, c / 1200), x = 0, y = 0; for (int i = 0; i < n; i++) { double w = .5 - .5 * Math.cos(2 * Math.PI * i / n), a = 2 * Math.PI * f * i / Tune.RATE; x += s[from + i] * w * Math.cos(a); y += s[from + i] * w * Math.sin(a); } double p = x * x + y * y; if (p > best) { best = p; at = c; } } return at; }
    static byte[] bytes(short[] s) { byte[] b = new byte[s.length * 2]; for (int i = 0; i < s.length; i++) { b[i * 2] = (byte) s[i]; b[i * 2 + 1] = (byte) (s[i] >> 8); } return b; }
    static void picture() {
        DanceArt art = new DanceArt(); int land = art.count[0] / 3, most = 0; for (int sit = 0; sit < 2; sit++) { Dance g = new Dance(); g.sit = sit == 1; g.press("a"); g.press("right"); g.press("a"); for (double b = -1; g.run != null; b += .02) { g.step(b); art.picture(g, .02f); int n = land + art.movingPoints / 3; for (int j = 0; j < art.all; j++) { n += art.count[art.mesh[j]] / 3; for (float f : art.model[j]) ok(!Float.isNaN(f), "lost its place"); } most = Math.max(most, n); } for (int i = 0; i < 50; i++) art.picture(g, .02f); }
        ok(most < 75000, "too many triangles: " + most); System.out.println("at most " + most + " triangles");
    }
    public static void main(String[] a) throws Exception { steps(); flow(); clock(); sound(a.length > 0 && a[0].endsWith(".wav") ? a[0] : null); picture(); System.out.println("dance checks pass"); }
}
