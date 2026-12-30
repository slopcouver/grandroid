package ca.grandroid.lean;
import java.net.*;
import java.util.*;
import javax.crypto.Mac;
/** Two homes playing Woolly Owls on the Mac: a made-up bad network at many times real speed, then nasty messages, then real sockets. */
public class TogetherTest {
    static void ok(boolean b, String s) { if (!b) throw new AssertionError(s); }
    static final String KEY = "00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff";
    static Home home(int i, String key) throws Exception { return Home.parse("me = Home " + "AB".charAt(i) + " | 100.64.0." + (i + 1) + "\nother = Home " + "BA".charAt(i) + " | 100.64.0." + (2 - i) + "\nsecret = " + key); }

    /** Real bytes, really signed, over a network that delays, loses, repeats and reorders. */
    static final class Net {
        final Random r; double now, delay, jitter, lose; boolean cut; long sent;
        final List<List<Object[]>> to = List.of(new ArrayList<>(), new ArrayList<>());
        Net(long seed, double delay, double jitter, double lose) { r = new Random(seed); this.delay = delay; this.jitter = jitter; this.lose = lose; }
        Together.Post end(int i) {
            Mac m = Wire.mac(HexFormat.of().parseHex(KEY)); byte[][] from = {{100, 64, 0, 1}, {100, 64, 0, 2}};
            return new Together.Post() {
                public void send(Wire w) { byte[] d = w.pack(m, from[i]); sent++; for (int k = r.nextInt(20) == 0 ? 2 : 1; k > 0; k--) if (!cut && r.nextDouble() >= lose) to.get(1 - i).add(new Object[] {now + delay + r.nextDouble() * jitter, d}); }
                public Wire next() { for (Iterator<Object[]> it = to.get(i).iterator(); it.hasNext(); ) { Object[] o = it.next(); if ((double) o[0] <= now) { it.remove(); Wire w = Wire.read((byte[]) o[1], Wire.SIZE, m, from[1 - i]); ok(w != null, "our own message reads back"); return w; } } return null; }
                public void close() { }
            };
        }
    }
    static final class Pair {
        final Net net; final Together[] t = new Together[2]; final Random r; double[] next = new double[2]; float waited; final boolean[] off = new boolean[2]; final Set<String> words = new TreeSet<>();
        Pair(long seed, Net n, int a, int b) { net = n; r = new Random(seed); for (int i = 0; i < 2; i++) { t[i] = new Together(new Owls(seed * 7 + i), n.end(i), "Projector " + (i == 0 ? "Birch" : "Maple"), s -> { }); t[i].g.people = i == 0 ? a : b; } }
        /** One of them draws 50 pictures a second and the other 60, with hitches. */
        void run(double seconds, java.util.function.BooleanSupplier until) {
            for (double end = net.now + seconds; net.now < end && !until.getAsBoolean(); net.now += .002) for (int i = 0; i < 2; i++) if (net.now >= next[i] && !off[i]) {
                float dt = (i == 0 ? .02f : .0167f) * (r.nextInt(40) == 0 ? 3 : 1); next[i] = net.now + dt; t[i].step(dt, t[i].pretend(i + 1)); if (t[i].waiting()) waited += dt; words.add(t[i].title()); words.add(t[i].hint());
            }
        }
        boolean both(Owls.Phase p) { return t[0].g.phase == p && t[1].g.phase == p; }
        void same(String s) { Owls a = t[0].g, b = t[1].g; ok(a.total == b.total && Arrays.equals(a.score, b.score) && a.up.size() == b.up.size() && a.total == a.up.size(), s + ": the same owls in both homes"); }
    }
    public static void main(String[] x) throws Exception {
        double[][] nets = {{.005, .003, 0}, {.05, .05, .02}, {.15, .25, .2}, {.4, .6, .4}}; String[] name = {"same Wi-Fi", "between towns", "bad", "awful"};
        for (int k = 0; k < nets.length; k++) {
            double mins = 0; int n = 0, differed = 0; float waited = 0;
            for (int a = 1; a <= 3; a++) for (int b = 1; b <= 3; b++) for (int s = 0; s < 3; s++) {
                Pair p = new Pair(k * 1000 + a * 100 + b * 10 + s, new Net(s + a * 7 + b, nets[k][0], nets[k][1], nets[k][2]), a, b);
                p.run(1500, () -> p.both(Owls.Phase.END)); ok(p.both(Owls.Phase.END), name[k] + ": " + a + " and " + b + " people finish"); p.same(name[k]); ok(!p.t[0].g.gone && !p.t[1].g.gone, "nobody gave up");
                ok(p.t[0].g.order.length == Math.max(a, b) * Owls.ROUNDS[Math.max(a, b)] * 2, "every turn played"); for (int i = 0; i < 6; i++) ok((p.t[0].g.score[i] > 0) == Arrays.stream(p.t[0].g.order).anyMatch(new HashSet<>(Arrays.asList(i))::contains), "colours"); mins += p.net.now / 60; n++; waited += p.waited; differed += p.t[0].differed + p.t[1].differed;
                for (String w : p.words) for (String l : w.split("\n")) ok(l.length() < 41, "short words: " + l);
            }
            ok(differed == 0, "never had to be put right"); System.out.printf("%s: %d games, %.1f minutes each, 'waiting' shown %.1f s a game%n", name[k], n, mins / n, waited / n);
        }
        // If they ever did differ, the home that rolled is right, and the game goes on the same.
        int fixed = 0;
        for (int s = 0; s < 20; s++) { Pair p = new Pair(s, new Net(s, .05, .03, .05), 2, 2); Random r = new Random(s); for (int c = 0; c < 12; c++) { p.run(17, () -> p.both(Owls.Phase.END)); Owls g = p.t[c % 2].g; if (g.phase == Owls.Phase.ROLL && g.theirs()) g.bx += .8f * (r.nextInt(2) * 2 - 1); } p.run(1500, () -> p.both(Owls.Phase.END)); p.same("put right"); fixed += p.t[0].differed + p.t[1].differed; }
        ok(fixed > 3, "the fixing was really tried: " + fixed); System.out.println("made to differ and put right: " + fixed);
        // A cut link, for a short while and for good, at many moments.
        for (int s = 0; s < 60; s++) {
            Pair p = new Pair(s, new Net(s, .05, .03, .02), 1 + s % 3, 1 + s / 3 % 3); p.run(12 + s * 3.7 % 70, () -> false); p.net.cut = true; double at = p.net.now;
            p.run(12, () -> false); ok(!p.t[0].g.gone && !p.t[1].g.gone, "twelve seconds is no reason to give up"); p.net.cut = false; p.run(1500, () -> p.both(Owls.Phase.END)); ok(p.both(Owls.Phase.END) && !p.t[0].g.gone, "carries on after a short cut"); p.same("short cut");
            Pair q = new Pair(s, new Net(s, .05, .03, .02), 1 + s % 3, 1 + s / 3 % 3); q.run(12 + s * 3.7 % 70, () -> false); q.net.cut = true; double at2 = q.net.now; ok(!q.both(Owls.Phase.END), "still playing when it is cut"); q.run(1500, () -> { for (int i = 0; i < 2; i++) q.off[i] |= q.t[i].g.phase == Owls.Phase.END; return q.off[0] && q.off[1]; }); ok(q.both(Owls.Phase.END) && q.t[0].g.gone && q.t[1].g.gone, "both finish alone: " + s + " " + at2 + " " + where(q)); for (Together t : q.t) ok(t.g.total == t.g.up.size(), "adds up alone");
            Pair o = new Pair(s, new Net(s, .05, .03, .02), 2, 1); o.run(12 + s * 3.1 % 70, () -> false); o.off[s % 2] = true; Together left = o.t[1 - s % 2]; o.run(1500, () -> left.g.phase == Owls.Phase.END); ok(left.g.phase == Owls.Phase.END, "the one that is left finishes when the other is switched off");
        }
        // Leaving on purpose is noticed at once, and the first page is right again for both.
        { Pair p = new Pair(5, new Net(5, .05, .02, 0), 2, 1); p.run(60, () -> false); p.t[0].close(); p.off[0] = true; p.run(12, () -> p.t[1].g.gone); ok(p.t[1].g.gone, "a page that closes says so"); }
        { Pair p = new Pair(6, new Net(6, .05, .02, 0), 2, 1); p.run(1500, () -> p.both(Owls.Phase.END)); p.run(30, () -> p.t[0].state == Together.State.PLAYING && p.t[0].g.total == 0 && p.t[0].g.phase != Owls.Phase.END); p.run(30, () -> false); ok(p.t[0].state == Together.State.PLAYING && p.t[1].state == Together.State.PLAYING && p.t[0].g.people == 3, "they can play again"); }
        // Asking: not now, changing one's mind, both at once, and someone already playing.
        { Pair p = new Pair(7, new Net(7, .05, .02, .05), 5, 2); Together a = p.t[0], b = p.t[1]; quiet(p, 3); ok(a.choice() && b.choice(), "each sees the other"); a.press("down"); a.press("a"); ok(a.state == Together.State.ASKING && a.g.people == 3, "asks, three at most"); quiet(p, 1); ok(b.state == Together.State.ASKED && !b.choice(), "is asked"); b.press("a"); quiet(p, .3); ok(b.state == Together.State.ASKED || b.state == Together.State.PLAYING, "-");
          Pair q = new Pair(8, new Net(8, .05, .02, 0), 1, 2); quiet(q, 3); q.t[0].press("down"); q.t[0].press("a"); quiet(q, .4); q.t[1].press("a"); ok(q.t[1].state == Together.State.ASKED, "a press meant for the page before doesn't join"); quiet(q, 1.5); q.t[1].press("down"); quiet(q, 1); ok(q.t[0].state == Together.State.APART && q.t[0].hint().equals("Not just now") && q.t[1].state == Together.State.APART, "not now");
          q.t[0].press("down"); q.t[0].press("a"); quiet(q, 2); ok(q.t[1].state == Together.State.ASKED, "can ask again"); q.t[0].press("a"); quiet(q, 1); ok(q.t[1].state == Together.State.APART && q.t[0].state == Together.State.APART, "changed their mind");
          q.t[0].press("down"); q.t[0].press("a"); q.t[1].press("down"); q.t[1].press("a"); quiet(q, 2); ok(q.t[0].state != q.t[1].state, "both asked: one becomes the answer"); (q.t[0].state == Together.State.ASKED ? q.t[0] : q.t[1]).press("a"); quiet(q, 2); ok(q.t[0].state == Together.State.PLAYING && q.t[1].state == Together.State.PLAYING, "and they play");
          Pair v = new Pair(9, new Net(9, .05, .02, 0), 1, 2); quiet(v, 3); v.t[1].press("a"); quiet(v, 1); ok(v.t[1].g.phase == Owls.Phase.PASS && !v.t[0].choice(), "someone playing is never asked"); }
        // Asked at the very moment they stop asking.
        for (int s = 0; s < 40; s++) { Pair p = new Pair(s, new Net(s, .1, .1, 0), 1, 1); quiet(p, 3); p.t[0].press("down"); p.t[0].press("a"); quiet(p, 1.6); p.t[1].press("a"); quiet(p, s * .01); p.t[0].press("a"); quiet(p, 4); boolean a = p.t[0].state == Together.State.PLAYING, b = p.t[1].state == Together.State.PLAYING; ok(a == b, "never one without the other"); }
        setUp();
        nasty();
        real();
        System.out.println("two homes checks pass");
        System.exit(0);
    }
    static String where(Pair p) { String s = ""; for (Together t : p.t) s += t.state + " " + t.g.phase + " turn " + t.g.at + " of " + t.g.order.length + (t.g.gone ? " alone" : "") + "; "; return s + p.net.now; }
    /** The file put there by hand, in each place, good and bad. */
    static void setUp() throws Exception {
        java.io.File d = java.nio.file.Files.createTempDirectory("homes").toFile(), own = new java.io.File(d, "own.txt"), a = new java.io.File(d, "a.txt"), locked = new java.io.File(d, "locked"), b = new java.io.File(locked, "b.txt"); locked.mkdir();
        String good = "me = Home A | 100.64.0.1\nother = Home B | 100.64.0.2\nsecret = " + KEY; List<String> log = new ArrayList<>();
        ok(Home.find(own, log::add, a, b) == null && log.isEmpty(), "no file: nothing at all");
        java.nio.file.Files.write(a.toPath(), good.getBytes()); Home h = Home.find(own, log::add, a, b); ok(h.other.equals("Home B") && !a.exists() && own.exists() && log.get(0).equals("two homes: copied"), "the first place " + log); log.clear();
        java.nio.file.Files.write(b.toPath(), good.replace("Home B", "Home C").getBytes()); locked.setWritable(false); h = Home.find(own, log::add, a, b); ok(h.other.equals("Home C") && b.exists() && log.get(0).contains("copied, please remove the outer file"), "a place we can't delete from " + log); log.clear(); locked.setWritable(true);
        ok(Home.find(own, log::add, a, b).other.equals("Home C"), "again"); log.clear();
        java.nio.file.Files.write(b.toPath(), good.replace("100.64.0.2", "10.0.0.2").getBytes()); h = Home.find(own, log::add, a, b); ok(h != null && h.other.equals("Home C") && log.get(0).contains("not a Tailscale address"), "a wrong file changes nothing " + log); log.clear();
        b.setReadable(false); h = Home.find(own, log::add, a, b); ok(h != null && log.get(0).contains("AccessDenied"), "one we may not read says why " + log); System.out.println(log.get(0).replace(d.getPath(), "")); ok(!log.toString().contains(KEY), "never the secret");
    }
    /** Nobody touches anything. */
    static void quiet(Pair p, double seconds) { for (double end = p.net.now + seconds; p.net.now < end; p.net.now += .02) for (Together t : p.t) t.step(.02f, 0); }

    static void nasty() throws Exception {
        Mac m = Wire.mac(HexFormat.of().parseHex(KEY)); byte[] a = {100, 64, 0, 1}, b = {100, 64, 0, 2}; Wire w = new Wire(); w.me = 5; w.count = 1; w.people = 1; byte[] d = w.pack(m, a);
        ok(Wire.read(d, Wire.SIZE, m, a) != null, "good"); ok(Wire.read(d, Wire.SIZE, m, b) == null, "sent back to its writer"); ok(Wire.read(d, Wire.SIZE - 1, m, a) == null && Wire.read(d, Wire.SIZE + 1, m, a) == null, "wrong size"); ok(Wire.read(d, Wire.SIZE, Wire.mac(new byte[32]), a) == null, "wrong secret");
        for (int i = 0; i < Wire.SIZE * 8; i++) { byte[] e = d.clone(); e[i / 8] ^= 1 << i % 8; ok(Wire.read(e, Wire.SIZE, m, a) == null, "one changed bit"); }
        Random r = new Random(1); int fine = 0; for (int i = 0; i < 200000; i++) { Wire v = new Wire(); v.me = r.nextLong(); v.count = r.nextInt(); v.what = r.nextInt(9) - 1; v.people = r.nextInt(6); v.aiming = r.nextInt(80) - 5; v.aim = Float.intBitsToFloat(r.nextInt()); for (Wire.Ball q : v.ball) { q.n = r.nextInt(80) - 5; q.mask = r.nextInt(1200) - 5; q.aim = r.nextInt(3) == 0 ? Float.NaN : r.nextFloat() * 4 - 2; q.speed = r.nextFloat() * 2 - .3f; } Wire g = Wire.read(v.pack(m, a), Wire.SIZE, m, a); if (g != null) { fine++; ok(Math.abs(g.aim) <= 1.9f && g.people > 0 && g.people < 4 && g.what >= 0 && g.what <= Wire.BYE && Math.abs(g.ball[1].aim) <= 1.9f, "only sensible numbers get in"); } }
        // Old messages played back, from another evening or this one, never look like the other home.
        Net n = new Net(1, .01, 0, 0); List<Wire> heard = new ArrayList<>(); Together.Post q = n.end(0); Together t = new Together(new Owls(1), new Together.Post() { public void send(Wire v) { } public Wire next() { return heard.isEmpty() ? null : heard.remove(0); } public void close() { } }, "B", s -> { });
        for (int i = 0; i < 500; i++) { Wire v = new Wire(); v.me = 9; v.you = 1234; v.count = i + 1; v.people = 1; v.what = Wire.ASK; v.game = 3; heard.add(v); t.step(.02f, 0); ok(t.state == Together.State.APART && !t.there(), "an old message can't ask"); }
        for (String s : new String[] {"", "me = A | 10.0.0.5\nother = B | 100.64.0.2\nsecret = " + KEY, "me = A | 100.64.0.1\nother = B | 100.64.0.1\nsecret = " + KEY, "me = A | 100.64.0.1\nother = B | example.com\nsecret = " + KEY, "me = A | 100.64.0.1\nother = B | 100.64.0.2\nsecret = 1234", "me = A | 100.64.0.1\nother = B | 100.128.0.2\nsecret = " + KEY}) { boolean bad = false; try { Home.parse(s); } catch (java.io.IOException e) { bad = true; ok(!e.getMessage().contains(KEY), "the secret is never shown"); } ok(bad, "a wrong file is refused"); }
        System.out.println("nasty messages dropped (" + fine + " of 200000 random ones were sensible and signed)");
    }

    /** The real Link, over real sockets on this Mac, through something in the middle that delays, loses and cuts. Ten times real speed. */
    static void real() throws Exception {
        InetAddress me = InetAddress.getLoopbackAddress(); int[] port = new int[4]; DatagramSocket[] mid = new DatagramSocket[2];
        for (int i = 0; i < 4; i++) try (DatagramSocket s = new DatagramSocket(0, me)) { port[i] = s.getLocalPort(); }
        boolean[] cut = new boolean[1]; Timer clock = new Timer(true); Random r = new Random(3);
        for (int i = 0; i < 2; i++) mid[i] = new DatagramSocket(port[2 + i], me);           // mid[i] is what home i thinks is the other home
        for (int i = 0; i < 2; i++) { int k = i; Thread th = new Thread(() -> { byte[] d = new byte[500]; while (true) try { DatagramPacket p = new DatagramPacket(d, d.length); mid[k].receive(p); if (cut[0] || r.nextInt(10) == 0) continue; byte[] c = Arrays.copyOf(d, p.getLength()); clock.schedule(new TimerTask() { public void run() { try { mid[1 - k].send(new DatagramPacket(c, c.length, me, port[1 - k])); } catch (java.io.IOException e) { } } }, 3 + r.nextInt(8)); } catch (java.io.IOException e) { return; } }); th.setDaemon(true); th.start(); }
        List<String> log = Collections.synchronizedList(new ArrayList<>()); Together[] t = new Together[2]; boolean[] stop = new boolean[2];
        for (int i = 0; i < 2; i++) { t[i] = new Together(new Owls(i), new Link(home(i, KEY), new InetSocketAddress(me, port[i]), new InetSocketAddress(me, port[2 + i]), log::add), "Home", log::add); t[i].g.people = 1 + i; }
        DatagramSocket stranger = new DatagramSocket(0, me); long begin = System.nanoTime();
        Runnable turn = () -> { for (int i = 0; i < 2; i++) if (!stop[i] && t[i].g.phase != Owls.Phase.END) t[i].step(.02f, t[i].pretend(i + 1)); };
        Wire good = new Wire(); good.me = 77; good.count = 1; good.people = 1; good.what = Wire.ASK; byte[] bad = good.pack(Wire.mac(HexFormat.of().parseHex(KEY)), new byte[] {100, 64, 0, 2});
        while (System.nanoTime() - begin < 100e9 && !(t[0].g.phase == Owls.Phase.END && t[1].g.phase == Owls.Phase.END)) { turn.run(); stranger.send(new DatagramPacket(bad, bad.length, me, port[0])); Thread.sleep(2); }
        ok(t[0].g.phase == Owls.Phase.END && t[1].g.phase == Owls.Phase.END, "real sockets: finished"); ok(t[0].g.total == t[1].g.total && Arrays.equals(t[0].g.score, t[1].g.score) && !t[0].g.gone, "real sockets: the same owls"); System.out.printf("real sockets: %d owls in both homes, %.0f s, %s%n", t[0].g.total, (System.nanoTime() - begin) / 1e9, log);
        for (Together q : t) q.close(); Thread.sleep(600);
        for (int i = 0; i < 2; i++) new DatagramSocket(port[i], me).close();                  // the port is free again: nothing is left listening
    }
}
