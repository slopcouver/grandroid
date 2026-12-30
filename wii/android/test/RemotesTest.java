package ca.grandroid.lean;
import ca.grandroid.wii.Names;
import ca.grandroid.wii.Remotes;
import java.io.File;
import java.nio.file.*;
import java.util.*;
/** Numbers, names, lights, batteries and the Connect page, with made-up kernel folders laid out like the ones on both projectors. java ... RemotesTest */
public class RemotesTest {
    static void ok(boolean b, String s) { if (!b) throw new AssertionError(s); }
    static Connect.Do none() { return new Connect.Do() { public void look() { } public void stop() { } public void leave() { } public void ask() { } public void buzz(int r) { } public void paint(int i, int c) { } }; }
    static void put(Path p, String s) throws Exception { Files.createDirectories(p.getParent()); Files.write(p, s.getBytes()); }
    static void device(Path sys, String n, String name, String uniq, String battery) throws Exception {
        Path d = sys.resolve("bus/hid/devices/" + n); put(d.resolve("uevent"), "DRIVER=wiimote\nHID_NAME=" + name + "\nHID_UNIQ=" + uniq + "\n");
        for (int i = 0; i < 4; i++) put(d.resolve("leds/" + n + ":blue:p" + i + "/brightness"), i == 0 ? "255\n" : "0\n");
        if (battery != null) put(d.resolve("power_supply/wiimote_battery_" + uniq + "/capacity"), battery);
    }
    static int lit(Path sys, String n) throws Exception { int m = 0; for (int i = 0; i < 4; i++) if (!new String(Files.readAllBytes(sys.resolve("bus/hid/devices/" + n + "/leds/" + n + ":blue:p" + i + "/brightness"))).trim().equals("0")) m |= 1 << i; return m; }

    public static void main(String[] a) throws Exception {
        Path sys = Files.createTempDirectory("sys"); File f = sys.toFile();
        ok(Remotes.look(f, true).isEmpty(), "nothing on");
        device(sys, "0005:057E:0306.000A", "Nintendo RVL-CNT-01", "aa:bb:cc:00:00:02", "61\n"); device(sys, "0005:057E:0306.0002", "Nintendo RVL-CNT-01", "aa:bb:cc:00:00:01", "68\n");
        device(sys, "0005:057E:0306.0003", "Nintendo RVL-WBC-01", "aa:bb:cc:00:00:03", "50\n"); device(sys, "0005:046D:C52B.0001", "A keyboard", "aa:bb:cc:00:00:04", null);
        List<Remotes.One> l = Remotes.look(f, true);
        ok(l.size() == 2 && l.get(0).id == 0x1000001 && l.get(1).id == 0x1000002, "two remotes, in the order they connected; no board, no keyboard"); ok(l.get(0).battery == 68 && l.get(1).battery == 61 && Remotes.look(f, false).get(0).battery == -1, "batteries only when asked");
        ok(Names.id("AA:BB:CC:00:00:02") == l.get(1).id, "Android's address and the kernel's give the same number");
        ok(Remotes.light(l.get(1), 2) && lit(sys, "0005:057E:0306.000A") == 2 && !Remotes.light(l.get(1), 2) && lit(sys, "0005:057E:0306.0002") == 1, "one remote's lights, written once"); ok(lit(sys, "0005:046D:C52B.0001") == 1, "the keyboard's lights are left alone");
        ok(Remotes.look(f, false).get(1).lights == 2 && Remotes.look(f, false).get(0).lights == 1 && l.get(1).lights == 2, "says which lights are really on");
        Set<Integer> seen = new HashSet<>(); for (int n = 1; n <= 4; n++) for (boolean b : new boolean[] {false, true}) ok(seen.add(Remotes.lights(n, b)) && Integer.bitCount(Remotes.lights(n, b)) == (b ? 2 : 1), "eight remotes in one room all look different"); ok(Remotes.lights(1, false) == 1 && Remotes.lights(2, true) == 6 && Remotes.lights(3, true) == 12, "White 1 on Maple: light 1. Blue on Birch: 2 and 3. White 3 on Birch: 3 and 4");

        // The first three, with made-up beginnings to their addresses: the same names whichever projector they are on.
        int w1 = Names.id("00:00:00:00:0A:01"), blue = Names.id("00:00:00:00:0A:02"), w3 = Names.id("00:00:00:00:0A:03"), x = Names.id("00:00:00:00:00:07"), y = Names.id("00:00:00:00:00:08");
        Names n = new Names(true, null); Set<Integer> p = new HashSet<>(List.of(w3, blue, w1, x, y)); ok(n.see(w3, p) && n.see(blue, p) && n.see(w1, p) && !n.see(w1, p), "each is new once"); ok(n.name(w1).equals("White 1") && n.name(blue).equals("Blue") && n.name(w3).equals("White 3"), "their names: " + n.name(w1) + n.name(blue) + n.name(w3)); ok(n.number(w1) == 1 && n.number(blue) == 2 && n.number(w3) == 3, "their numbers");
        n.see(x, p); n.see(y, p); ok(n.number(x) == 4 && n.number(y) > 4 && n.name(x).equals("White 4"), "new ones come after");
        n.paint(x, 1); ok(n.name(x).equals("Blue 4") && n.name(blue).equals("Blue 2"), "two blue ones say their numbers"); n.paint(x, 3); ok(n.name(x).equals("Black") && n.name(blue).equals("Blue"), "one black, one blue"); n.paint(x, 9); ok(n.colour(x) == 3, "only colours there are");
        Names again = new Names(true, n.save() + "rubbish\n5\n7 1 Green\n"); ok(again.save().equals(n.save()) && again.name(x).equals("Black"), "kept after a restart");
        p = new HashSet<>(List.of(y, 99)); ok(again.see(99, p) && again.number(99) > 3 && again.number(99) < 8 && Remotes.lights(again.number(99), true) != Remotes.lights(again.number(y), true) && again.number(blue) == 0 && again.number(x) == 0, "a number is free when its remote now belongs elsewhere"); p.add(blue); p.add(x); again.see(blue, p); again.see(x, p); ok(again.number(blue) == 2 && again.colour(blue) == 1 && again.name(x).equals("Black") && again.number(x) > 4, "back again: same colour");
        for (boolean two : new boolean[] {false, true}) for (int[] on : new int[][] {{w1, x, y, 99}, {blue, w3, x, y}, {x, y, 98, 99}}) { Names q = new Names(two, ""); Set<Integer> all = new HashSet<>(), look = new HashSet<>(); for (int id : on) all.add(id); for (int id : on) { q.see(id, all); ok(look.add(Remotes.lights(q.number(id), two)), "four remotes, four different lights: " + q.save()); } }
        Names z = new Names(false, ""); z.see(5, List.of(5)); z.see(6, List.of()); ok(z.name(5).equals("White 1") && z.name(6).equals("White 2"), "one projector: from 1, and an empty list from Android frees nothing");

        // The page, one press at a time.
        List<String> did = new ArrayList<>(); Connect[] c = new Connect[1];
        Connect.Do d = new Connect.Do() { public void look() { did.add("look"); } public void stop() { did.add("stop"); } public void leave() { did.add("leave"); } public void ask() { did.add("ask"); } public void buzz(int r) { did.add("buzz " + r); } public void paint(int i, int s) { did.add("paint " + i + " " + s); } };
        List<Connect.Row> one = List.of(new Connect.Row(12, "Blue", 1, 2, 60)), two = List.of(one.get(0), new Connect.Row(13, "White 1", 0, 1, 60));
        c[0] = new Connect(d); c[0].open(false); ok(did.toString().equals("[look]") && c[0].at == Connect.At.LOOKING, "none on: looks at once"); for (String k : "left right up down".split(" ")) c[0].press(k); ok(did.size() == 1, "other buttons do nothing while it looks");
        c[0].step(170); c[0].on(); ok(c[0].at == Connect.At.FOUND, "found"); c[0].show(one); ok(c[0].found.equals("Blue") && c[0].foundColour == 1, "says which"); c[0].press("a"); c[0].step(1); ok(did.size() == 1, "a press then can't skip into a game"); c[0].step(2); ok(did.toString().equals("[look, leave]"), "back to the games by itself");
        did.clear(); c[0] = new Connect(d); c[0].open(false); c[0].press("a"); ok(did.toString().equals("[look, stop, leave]"), "Stop"); did.clear(); c[0] = new Connect(d); c[0].open(false); c[0].press("b"); ok(did.toString().equals("[look, stop, leave]"), "Back stops too");
        did.clear(); c[0] = new Connect(d); c[0].open(false); c[0].nothing(); c[0].press("a"); ok(did.toString().equals("[look, look]") && c[0].at == Connect.At.LOOKING, "Look again"); c[0].refused(false); c[0].press("a"); ok(did.get(2).equals("ask"), "Ask again"); c[0].again(); c[0].refused(true); c[0].press("a"); ok(c[0].at == Connect.At.LOOKING, "after turning Location on"); c[0].refused(false); c[0].press("b"); ok(did.get(did.size() - 1).equals("leave"), "Back from there");
        did.clear(); c[0] = new Connect(d); c[0].show(two); c[0].open(true); ok(c[0].at == Connect.At.LIST && did.isEmpty(), "with some on, it lists them and doesn't look"); c[0].press("down"); c[0].press("right"); c[0].press("a"); ok(did.toString().equals("[buzz 1]"), "Buzz the second " + did);
        c[0].press("left"); c[0].press("a"); ok(c[0].choosing && c[0].choice == 0, "starts at the colour it has"); c[0].press("right"); c[0].press("a"); ok(did.get(1).equals("paint 13 1") && !c[0].choosing, "painted " + did); c[0].press("a"); c[0].press("right"); c[0].press("b"); ok(did.size() == 2 && !c[0].choosing, "Back keeps the old colour"); c[0].press("a"); c[0].press("left"); ok(c[0].choice == 4, "round to the last"); c[0].press("b");
        c[0].press("a"); c[0].show(one); ok(!c[0].choosing && c[0].row == 1, "the one being painted goes: nothing breaks"); c[0].press("a"); ok(did.get(2).equals("look"), "Connect another " + did); c[0].press("a"); ok(c[0].at == Connect.At.LIST && did.get(3).equals("stop") && did.size() == 4, "Stop goes back to the list"); c[0].press("a"); ok(did.get(4).equals("leave"), "then Done");
        c[0] = new Connect(d); c[0].show(two); c[0].open(true); for (int i = 0; i < 9; i++) c[0].press("down"); c[0].press("left"); c[0].press("a"); c[0].on(); c[0].show(List.of(two.get(1), two.get(0), new Connect.Row(14, "Pink", 2, 4, 70))); ok(c[0].found.equals("Pink"), "names the new one, not an old one");
        Random q = new Random(1); String[] keys = {"left", "right", "up", "down", "a", "b"}; for (int g = 0; g < 2000; g++) { Connect r = new Connect(d); r.show(q.nextBoolean() ? two : List.of()); r.open(!r.rows.isEmpty()); for (int i = 0; i < 60; i++) { int w = q.nextInt(12); if (w < 8) r.press(keys[q.nextInt(6)]); else if (w == 8) r.show(q.nextBoolean() ? two : q.nextBoolean() ? one : List.of()); else if (w == 9) r.on(); else if (w == 10) r.nothing(); else r.step(.5); ok(r.row >= 0 && r.row <= r.rows.size() && (!r.choosing || r.row < r.rows.size() && r.choice >= 0 && r.choice < 5), "never lost"); } did.clear(); }
        System.out.println("remotes checks pass");
    }
}
