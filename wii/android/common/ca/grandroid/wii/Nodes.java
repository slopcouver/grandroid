package ca.grandroid.wii;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the Wii controllers in the kernel's list of input devices, and reads its events. Plain Java, checked on the Mac. */
public final class Nodes {
    /** Only these three are ever opened: buttons, tilt, and the board. Never a keyboard, the projector's remote, or anything else. */
    private static final String CORE = "Nintendo Wii Remote", TILT = CORE + " Accelerometer", BOARD = CORE + " Balance Board";
    private static final Pattern PARENT = Pattern.compile("^(/devices/.*/[0-9A-F]{4}:057E:[0-9A-F]{4}\\.([0-9A-F]+))/input/", Pattern.CASE_INSENSITIVE), EVENT = Pattern.compile("\\bevent(\\d+)\\b");

    public static final class Node {
        public String event, parent;                       // "event5", and the controller it belongs to
        public int number;                                 // the kernel's running number for that controller
        public boolean board, tilt;
    }

    /** From /proc/bus/input/devices. */
    public static List<Node> find(String list) {
        List<Node> all = new ArrayList<>();
        for (String block : list.split("\n\\s*\n")) {
            String name = "", sys = "", hand = "";
            for (String l : block.split("\n")) {
                if (l.startsWith("N: Name=\"") && l.endsWith("\"")) name = l.substring(9, l.length() - 1);
                else if (l.startsWith("S: Sysfs=")) sys = l.substring(9);
                else if (l.startsWith("H: Handlers=")) hand = l.substring(12);
            }
            Matcher p = PARENT.matcher(sys), e = EVENT.matcher(hand);
            if (!(name.equals(CORE) || name.equals(TILT) || name.equals(BOARD)) || !p.find() || !e.find()) continue;
            Node n = new Node();
            n.event = "event" + e.group(1); n.parent = p.group(1); n.number = Integer.parseInt(p.group(2), 16); n.board = name.equals(BOARD); n.tilt = name.equals(TILT);
            all.add(n);
        }
        return all;
    }

    /** The same controller keeps the same id when it comes back: the end of its own address, from its uevent file. */
    public static int id(String uevent, int number) {
        Matcher m = Pattern.compile("HID_UNIQ=(?:[0-9a-f]{2}:){3}([0-9a-f]{2}):([0-9a-f]{2}):([0-9a-f]{2})", Pattern.CASE_INSENSITIVE).matcher(uevent == null ? "" : uevent);
        return m.find() ? 0x1000000 | Integer.parseInt(m.group(1) + m.group(2) + m.group(3), 16) : number;
    }

    /** Its whole address in capitals, or null. */
    public static String address(String uevent) {
        Matcher m = Pattern.compile("^HID_UNIQ=((?:[0-9a-f]{2}:){5}[0-9a-f]{2})$", Pattern.CASE_INSENSITIVE | Pattern.MULTILINE).matcher(uevent == null ? "" : uevent);
        return m.find() ? m.group(1).toUpperCase(java.util.Locale.ROOT) : null;
    }

    /** struct input_event is 16 bytes for a 32-bit process and 24 for a 64-bit one; type, code and value are always the last 8. */
    public static int[] decode(byte[] b, int off, int size) {
        ByteBuffer x = ByteBuffer.wrap(b, off + size - 8, 8).order(ByteOrder.LITTLE_ENDIAN);
        return new int[] {x.getShort() & 0xffff, x.getShort() & 0xffff, x.getInt()};
    }
}
