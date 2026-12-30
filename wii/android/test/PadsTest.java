import ca.grandroid.wii.Idle;
import ca.grandroid.wii.Nodes;
import ca.grandroid.wii.Once;
import ca.grandroid.wii.Pads;
import ca.grandroid.wii.Press;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/** Runs on the Mac: javac -d /tmp/x common/ca/grandroid/wii/{Pads,Nodes,Idle,Press,Once}.java test/PadsTest.java && java -cp /tmp/x PadsTest */
public class PadsTest {
    static void ok(boolean b, String s) { if (!b) throw new AssertionError(s); }
    static String block(String name, int no, String in, String hand) {
        return "I: Bus=0005 Vendor=057e Product=0306 Version=8600\nN: Name=\"" + name + "\"\nP: Phys=\nS: Sysfs=/devices/virtual/misc/uhid/0005:057E:0306." + String.format("%04X", no) + "/input/input" + in + "\nU: Uniq=\nH: Handlers=" + hand + "\nB: PROP=0\n\n";
    }
    public static void main(String[] a) throws Exception {
        ok(Arrays.equals(Pads.pin("11:22:33:44:55:66"), new byte[] {0x66, 0x55, 0x44, 0x33, 0x22, 0x11}), "WiiBrew's own PIN example");
        ok(Pads.pin("AB:00:FF:01:02:03")[4] == 0 && Pads.pin("AB:00:FF:01:02:03")[3] == (byte) 0xff, "zero and high bytes survive");
        ok(Pads.pin(null) == null && Pads.pin("02:00:00:00:00:00") == null && Pads.pin("nope") == null, "hidden or bad address is refused");
        // Android's scaling, written out as JoystickInputMapper does it: hats to -1..1, spare axes to 0..1.
        for (int raw : new int[] {0, 1, 850, 1700, 4321, 13000, 65535}) {
            float s = 2f / 65535, hat = raw * s + 32767 * -s, plain = raw * (1f / 65535);
            ok(Math.abs(Pads.kg(hat, -1, 1) - raw / 100.0) < .011, "hat " + raw + " " + Pads.kg(hat, -1, 1));
            ok(Math.abs(Pads.kg(plain, 0, 1) - raw / 100.0) < .011, "plain " + raw);
        }
        for (int size : new int[] {16, 24}) {
            ByteBuffer b = ByteBuffer.allocate(size * 2).order(ByteOrder.LITTLE_ENDIAN);
            b.position(size * 2 - 8); b.putShort((short) 3).putShort((short) 4).putInt(-103);
            ok(Arrays.equals(Nodes.decode(b.array(), size, size), new int[] {3, 4, -103}), "event of " + size);
        }
        String dump = "I: Bus=0019 Vendor=0001 Product=0001 Version=0100\nN: Name=\"sunxi-ir\"\nS: Sysfs=/devices/platform/ir/input/input0\nH: Handlers=event0 \n\n"
            + block("Nintendo Wii Remote", 0x7, "11", "kbd event3 ") + block("Nintendo Wii Remote Accelerometer", 0x7, "12", "event5 ") + block("Nintendo Wii Remote IR", 0x7, "13", "event6 ") + block("Nintendo Wii Remote Nunchuk", 0x7, "15", "js1 event11 ")
            + block("Nintendo Wii Remote Balance Board", 0x1A, "14", "js0 event12 ")
            + "N: Name=\"Nintendo Wii Remote\"\nS: Sysfs=/devices/virtual/misc/uhid/0005:046D:0306.0009/input/input20\nH: Handlers=event7 \n\n"      // wrong maker
            + "N: Name=\"Nintendo Wii Remote keyboard\"\nS: Sysfs=/devices/virtual/misc/uhid/0005:057E:0306.000B/input/input21\nH: Handlers=event8 \n";
        StringBuilder got = new StringBuilder();
        for (Nodes.Node n : Nodes.find(dump)) got.append(n.event).append(' ').append(n.number).append(' ').append(n.board).append(' ').append(n.parent.substring(n.parent.length() - 4)).append("; ");
        ok(got.toString().equals("event3 7 false 0007; event5 7 false 0007; event12 26 true 001A; "), "device list: " + got);
        ok(Nodes.id("DRIVER=wiimote\nHID_UNIQ=00:1f:c5:a1:b2:c3\n", 7) == 0x1a1b2c3 && Nodes.id("HID_UNIQ=\n", 7) == 7 && Nodes.id(null, 7) == 7, "same id when it comes back");
        Pads p = new Pads();
        p.add(7, false); p.add(8, true);
        for (int[] e : new int[][] {{7, 1, 304, 1}, {7, 1, 105, 1}, {7, 1, 105, 0}, {7, 3, 3, -20}, {7, 3, 5, 101}, {8, 3, 16, 1250}, {8, 3, 19, 900}, {8, 1, 304, 1}}) p.linux(e[0], e[1], e[2], e[3]);
        ok(p.json().equals("{\"pads\":[{\"id\":7,\"keys\":[\"a\"],\"tilt\":[-20,0,101]}],\"board\":{\"tr\":12.50,\"br\":0.00,\"tl\":0.00,\"bl\":9.00}}"), p.json());
        ok(p.get(8).down("a"), "board button");
        ok(p.androidKey(7, 189, true) && p.get(7).down("two") == false && !p.androidKey(7, 66, true) && !p.androidKey(99, 96, true), "Android keys");
        // A Nunchuk plugged into a remote: C, Z, its stick and its own tilt press nothing and are not a hand.
        Pads c = new Pads(); c.add(9, false); for (int[] e : new int[][] {{1, 0x132, 1}, {1, 0x135, 1}, {3, 16, 120}, {3, 17, -120}, {3, 18, 300}, {3, 19, 300}}) c.linux(9, e[0], e[1], e[2]); ok(!c.androidKey(9, 98, true) && !c.androidKey(9, 101, true) && c.get(9).keys == 0 && c.get(9).tilt == null && c.get(9).events == 0, "a Nunchuk changes nothing: " + c.json());
        Pads q = new Pads();
        q.add(99, false); q.unpack(p.pack());
        ok(q.json().equals(p.json()) && q.get(99) == null, "crosses to the game whole: " + q.json());
        q.unpack(new int[0]); ok(q.json().equals("{\"pads\":[],\"board\":null}"), "all gone: " + q.json());
        Idle i = new Idle(0);
        i.look(p.all(), 1000); ok(!i.over(1000 + Idle.LIMIT - 1) && i.over(1000 + Idle.LIMIT), "ten minutes");
        p.linux(7, 3, 5, 106); p.linux(8, 3, 16, 1300); i.look(p.all(), 200000); ok(i.over(1000 + Idle.LIMIT), "a still remote is nobody");
        p.linux(7, 3, 5, 130); i.look(p.all(), 300000); ok(!i.over(1000 + Idle.LIMIT), "tilting counts");
        p.linux(8, 3, 16, 2300); i.look(p.all(), 400000); ok(!i.over(399999 + Idle.LIMIT), "shifting weight counts");
        p.linux(7, 1, 304, 0); i.look(p.all(), 500000); ok(!i.over(499999 + Idle.LIMIT), "a button counts");
        p.remove(8); p.linux(8, 3, 16, 5);
        ok(p.json().endsWith("\"board\":null}"), "board gone");
        Once u = new Once(); int n = 0; for (long t = 5000; t < 5480; t += 60) if (u.counts("a", t)) n++; ok(n == 1 && u.counts("left", 5100) && !u.counts("a", 5499) && u.counts("a", 5500), "one press counts once in half a second, each button by itself");
        Pads m = new Pads(); Press s = new Press();
        m.add(1, false).keys = 1 << 8; ok(s.look(m.all()).isEmpty(), "the press that woke it");
        m.get(1).keys = 0; ok(s.look(m.all()).isEmpty(), "let go");
        m.get(1).keys = 1 << 8 | 1; ok(s.look(m.all()).equals(Arrays.asList("left", "a")), "two at once");
        ok(s.look(m.all()).isEmpty(), "still held");
        m.get(1).keys = 1 << 10; ok(s.look(m.all()).equals(Arrays.asList("home")), "home");
        m.remove(1); s.look(m.all()); m.add(1, false).keys = 1 << 8; ok(s.look(m.all()).isEmpty(), "came back held");
        System.out.println("pads checks pass");
    }
}
