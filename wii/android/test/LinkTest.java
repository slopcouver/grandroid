package ca.grandroid.wii;
/** Plays the two real evenings back: times are from first-pairing and first-connection-2026-12-27.log. */
public class LinkTest {
    static void ok(boolean b, String s) { if (!b) throw new AssertionError(s); }
    /** A pretend remote: paired at a time, hangs up 800 ms later unless a link asked for at least 350 ms before then comes up. */
    static class Fake implements Link.Radio {
        long now, pairedAt, lostAt = Long.MAX_VALUE, askedAt = -1, page = 350; long lastAsk; int asks; boolean answers = true, on;
        Fake(long p) { pairedAt = p; }
        public boolean paired() { return now >= pairedAt && now < lostAt; }
        public int state() { if (on) return 2; if (askedAt < 0) return 0; if (now - askedAt < page) return 1; if (answers && now <= Math.max(0, pairedAt) + 800) { on = true; return 2; } askedAt = -1; return 0; }
        public void ask() { ok(paired(), "asked before pairing"); ok(state() == 0, "asked twice"); askedAt = lastAsk = now; asks++; }
    }
    static Link.Step run(Fake f) { Link l = new Link(f, 0); for (f.now = 0; f.now < 30000; f.now += Link.EVERY) { Link.Step s = l.step(f.now); if (s != Link.Step.WAIT && s != Link.Step.ASKED) return s; } throw new AssertionError("never ends"); }
    public static void main(String[] a) {
        for (long p = 700; p < 1300; p += 7) { Fake f = new Fake(p); ok(run(f) == Link.Step.ON && f.asks == 1, "fresh pairing"); ok(f.askedAt - p < Link.EVERY, "asked late"); ok(f.now - p < 450, "slow"); }
        { Fake f = new Fake(-1); f.lostAt = 900; f.answers = false; ok(run(f) == Link.Step.KNOWN && f.asks == 0, "a remembered device is never called"); }
        { Fake f = new Fake(500); f.lostAt = 900; f.answers = false; ok(run(f) == Link.Step.LOST, "pairing dropped"); }
        { Fake f = new Fake(-1); f.on = true; ok(run(f) == Link.Step.ON && f.asks == 0, "already on"); }
        { Fake f = new Fake(500); f.answers = false; f.page = 400; ok(run(f) == Link.Step.GAVE_UP && f.asks <= 3 && f.lastAsk <= 1500 + Link.EVERY, "no answer: " + f.asks); ok(f.now < 500 + Link.AFTER + 100, "stops 3 s after pairing"); }
        { Fake f = new Fake(Long.MAX_VALUE); ok(run(f) == Link.Step.GAVE_UP && f.asks == 0, "never paired"); }
        { Fake f = new Fake(1000); f.askedAt = -1; Link l = new Link(f, 0); l.step(0); boolean on = false; for (f.now = 1600; f.now < 6000; f.now += 40) on |= l.step(f.now) == Link.Step.ON; ok(!on && f.asks > 0, "the pretend remote does hang up when asked 0.6 s late"); }
        { Pads p = new Pads(); Pads.Pad r = p.add(1, false); p.linux(1, 1, 407, 1); p.linux(1, 1, 412, 1); ok(r.down("plus") && r.down("minus"), "plus and minus by scan code"); p.linux(1, 1, 407, 0); ok(!r.down("plus") && r.down("minus"), "plus let go"); }
        System.out.println("link checks pass");
    }
}
