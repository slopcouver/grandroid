package ca.grandroid.wii;
import java.util.List;
/** When a forgotten controller goes off. Times in milliseconds. */
public class RestTest {
    static void eq(Object a, Object b, String s) { if (!a.equals(b)) throw new AssertionError(s + ": want " + a + ", got " + b); }
    public static void main(String[] x) {
        long m = 60000; List<String> no = List.of(), a = List.of("A"), ab = List.of("A", "B");
        Rest r = new Rest(10 * m);
        eq(no, r.due(a, false, 5 * m), "just came on"); eq(no, r.due(a, false, 15 * m - 1), "not yet"); eq(a, r.due(a, false, 15 * m), "ten minutes");
        eq(no, r.due(a, false, 15 * m + 2000), "asked once"); eq(a, r.due(a, false, 16 * m), "still on: again after a minute");
        eq(no, r.due(no, false, 17 * m), "gone"); eq(no, r.due(a, false, 18 * m), "back: starts again"); eq(no, r.due(a, false, 27 * m), "its own ten minutes"); eq(a, r.due(a, false, 28 * m), "and off");
        r = new Rest(10 * m); r.due(ab, false, 0); r.touch("A", 9 * m); eq(List.of("B"), r.due(ab, false, 10 * m), "each by itself"); eq(no, r.due(a, false, 18 * m), "used"); eq(a, r.due(a, false, 19 * m), "then not");
        r = new Rest(10 * m); r.due(a, false, 0); for (long t = m; t <= 120 * m; t += m) eq(no, r.due(a, true, t), "a game is open"); eq(no, r.due(a, false, 129 * m), "ten more after it"); eq(a, r.due(a, false, 130 * m), "off after the game"); eq(0L, new Rest(1).left("A", 0) + 1, "unknown");
        r.touch("Z", 0); eq(no, r.due(List.of("Z"), false, 200 * m), "a press before we know it does no harm");
        eq("00:1E:35:AA:0A:01", Nodes.address("HID_ID=0005\nHID_UNIQ=00:1e:35:aa:0A:01\nMODALIAS=x\n"), "address"); eq("none", String.valueOf(Nodes.address("HID_UNIQ=\n")).replace("null", "none"), "no address");
        String l = "N: Name=\"Nintendo Wii Remote%s\"\nS: Sysfs=/devices/x/0005:057E:0306.0001/input/input%d\nH: Handlers=event%d \n\n";
        List<Nodes.Node> n = Nodes.find(String.format(l + l + l + l, " Accelerometer", 7, 7, " IR", 8, 8, "", 9, 9, " Balance Board", 10, 10));
        eq(3, n.size(), "nodes"); eq("true false false", n.get(0).tilt + " " + n.get(1).tilt + " " + n.get(2).tilt, "which is tilt"); eq("event9", n.get(1).event, "buttons"); eq(true, n.get(2).board, "board");
        System.out.println("rest checks pass");
    }
}
