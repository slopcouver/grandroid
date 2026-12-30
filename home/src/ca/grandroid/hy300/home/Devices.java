package ca.grandroid.hy300.home;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What is paired over Bluetooth: its name for a person, if it is connected, and its battery. Android says what is
 * paired and connected; the kernel's folders say how full a battery is. No Android classes, so it is tested on the Mac.
 */
final class Devices {
    static final class One {
        final String name, address;
        final boolean on;
        /** 0 to 100, or -1 if it does not say. */
        final int battery;
        One(String name, String address, boolean on, int battery) { this.name = name; this.address = address; this.on = on; this.battery = battery; }

        /** The words beside its name. */
        String says() {
            return on ? battery < 0 ? "Connected" : battery <= LOW ? "Low battery, " + battery + "%" : "Battery " + battery + "%"
                    : name.startsWith(REMOTE) ? "Off. Press A on it" : name.equals(BOARD) ? "Off. Press its front button" : "Not connected";
        }
    }

    /** As many as fit on the page. */
    static final int ROOM = 5, LOW = 15;
    static final String REMOTE = "Wii Remote", BOARD = "Balance board";
    /** The owner's three, by the end of their addresses. The same names as in our Games (Names.java there). */
    private static final String[][] OURS = {{"0A:01", "White 1"}, {"0A:02", "Blue"}, {"0A:03", "White 3"}};
    private static final Pattern UNIQ = Pattern.compile("^HID_UNIQ=(.+)$", Pattern.MULTILINE);

    private Devices() { }

    static String name(String given, String address) {
        String g = given == null ? "" : given.trim();
        if (g.startsWith("Nintendo RVL-WBC")) return BOARD;
        if (g.startsWith("Nintendo RVL-CNT")) {
            for (String[] o : OURS) if (address.toUpperCase(Locale.ROOT).endsWith(o[0])) return REMOTE + " " + o[1];
            return REMOTE;
        }
        return g.isEmpty() ? "Bluetooth device" : g;
    }

    /** Those that are connected first, then by name. */
    static List<One> sorted(List<One> l) {
        List<One> all = new ArrayList<>(l);
        all.sort((a, b) -> a.on != b.on ? a.on ? -1 : 1 : a.name.compareToIgnoreCase(b.name));
        return Collections.unmodifiableList(all);
    }

    static int connected(List<One> l) {
        int n = 0;
        for (One o : l) if (o.on) n++;
        return n;
    }

    /** The battery of the one with this address, or -1. hid: /sys/bus/hid/devices. A remote is asked for it, so this can take a moment. */
    static int battery(File hid, String address) {
        File[] all = hid.listFiles();
        if (all != null) for (File d : all) {
            try {
                Matcher m = UNIQ.matcher(text(new File(d, "uevent")));
                if (!m.find() || !m.group(1).trim().equalsIgnoreCase(address)) continue;
                File[] p = new File(d, "power_supply").listFiles();
                if (p == null || p.length == 0) continue;
                int n = Integer.parseInt(text(new File(p[0], "capacity")).trim());
                return Math.max(0, Math.min(100, n));
            } catch (IOException | NumberFormatException e) { /* it has just gone, or did not answer */ }
        }
        return -1;
    }

    private static String text(File f) throws IOException { return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8); }
}
