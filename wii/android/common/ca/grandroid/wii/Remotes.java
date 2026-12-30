package ca.grandroid.wii;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Wii Remotes that are on, from the kernel's own folders: which is which, its battery and its four lights. The lights can be set by any
 * app on these projectors. Only Nintendo's Bluetooth remotes are touched, never another device. Plain Java, checked in test/RemotesTest.java.
 */
public final class Remotes {
    private static final Pattern DEVICE = Pattern.compile("[0-9A-F]{4}:057E:[0-9A-F]{4}\\.([0-9A-F]+)", Pattern.CASE_INSENSITIVE);
    public static final class One {
        public int id;                                     // the same as Pads.Pad.id
        public int battery = -1;                           // 0 to 100, about 75 with fresh ones; -1 = not asked
        public int lights;                                 // which are really on, from the left: 1, 2, 4, 8
        int number;                                        // the kernel's running number: later connections have a higher one
        String name; File dir;
    }

    /** In the order they connected. Asking for the battery waits for the remote's answer, so not during a game. */
    public static List<One> look(File sys, boolean battery) {
        List<One> all = new ArrayList<>();
        File[] dirs = new File(sys, "bus/hid/devices").listFiles();
        if (dirs != null) for (File d : dirs) {
            Matcher m = DEVICE.matcher(d.getName());
            if (!m.matches()) continue;
            try {
                String u = text(new File(d, "uevent"));
                if (!u.contains("HID_NAME=Nintendo RVL-CNT")) continue;          // the board has no number or name
                One o = new One();
                o.dir = d; o.name = d.getName(); o.number = Integer.parseInt(m.group(1), 16); o.id = Nodes.id(u, o.number);
                File[] p = battery ? new File(d, "power_supply").listFiles() : null;
                if (p != null && p.length > 0) try { o.battery = Math.max(0, Math.min(100, Integer.parseInt(text(new File(p[0], "capacity")).trim()))); } catch (IOException | NumberFormatException e) { /* it didn't answer this time */ }
                for (int i = 0; i < 4; i++) if (on(o, i)) o.lights |= 1 << i;
                all.add(o);
            } catch (IOException e) { /* it has just gone */ }
        }
        all.sort((a, b) -> a.number - b.number);
        return all;
    }

    /** Which of its four lights are on, from the left: 1, 2, 4, 8. Written only if different, so it can be asked often. A remote that comes back shows light 1 until then. */
    public static boolean light(One o, int which) throws IOException {
        boolean changed = false;
        for (int i = 0; i < 4; i++) {
            boolean on = on(o, i), want = (which >> i & 1) == 1;
            if (on != want) { Files.write(led(o, i).toPath(), (want ? "255" : "0").getBytes(StandardCharsets.US_ASCII)); changed = true; }
        }
        o.lights = which;
        return changed;
    }
    private static File led(One o, int i) { return new File(o.dir, "leds/" + o.name + ":blue:p" + i + "/brightness"); }
    private static boolean on(One o, int i) throws IOException { return !text(led(o, i)).trim().equals("0"); }
    /** One light for the first projector's remotes, two side by side for the second's. Where they start is the remote's number. */
    public static int lights(int number, boolean second) {
        int at = Math.floorMod(number - 1, 4);
        return 1 << at | (second ? 1 << (at + 1) % 4 : 0);
    }
    private static String text(File f) throws IOException { return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8); }
}
