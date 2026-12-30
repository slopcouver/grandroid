package ca.grandroid.wii;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Each remote's own colour and number, by its Bluetooth address: "White 1", "Blue". The first three have the same name on either projector.
 * White always says its number. Another colour says it only when two here have that colour. Plain Java, checked in test/RemotesTest.java.
 */
public final class Names {
    public static final String[] COLOURS = {"White", "Blue", "Pink", "Black", "Red"};
    /** The first three, by the last two parts of the address, whichever projector they are on. In order: numbers 1, 2 and 3. */
    private static final int[] OURS = {0x0A01, 0x0A02, 0x0A03};
    private static final int[] OUR_COLOUR = {0, 1, 0};
    private static final class One { int number, colour; }
    private final Map<Integer, One> all = new LinkedHashMap<>();
    private final int first;                               // new remotes are numbered from here

    /** two: there is a second projector. Then 1 to 3 are kept for the three we have, and a new remote starts at 4. */
    public Names(boolean two, String saved) {
        first = two ? 4 : 1;
        for (String l : (saved == null ? "" : saved).split("\n")) {
            String[] w = l.split(" ");
            int c = w.length < 3 ? -1 : Arrays.asList(COLOURS).indexOf(w[2]);
            if (c >= 0) try { One o = new One(); o.number = Integer.parseInt(w[1]); o.colour = c; all.put(Integer.parseInt(w[0]), o); } catch (NumberFormatException e) { /* skip a bad line */ }
        }
    }
    public synchronized String save() { StringBuilder s = new StringBuilder(); for (Map.Entry<Integer, One> e : all.entrySet()) s.append(e.getKey()).append(' ').append(e.getValue().number).append(' ').append(COLOURS[e.getValue().colour]).append('\n'); return s.toString(); }
    private static int ours(int id) { for (int i = 0; i < OURS.length; i++) if ((id & 0xffff) == OURS[i]) return i; return -1; }

    /** A remote is on. True if that is news. A number is free again when its remote is no longer paired here; its colour is kept. */
    public synchronized boolean see(int id, Collection<Integer> paired) {
        One o = all.get(id);
        if (o != null && o.number > 0) return false;
        int k = ours(id);
        if (o == null) { all.put(id, o = new One()); if (k >= 0) o.colour = OUR_COLOUR[k]; }
        if (paired.contains(id)) for (Map.Entry<Integer, One> e : all.entrySet()) if (!paired.contains(e.getKey())) e.getValue().number = 0;       // if this one is missing too, Bluetooth isn't ready and the list means nothing
        int n = k >= 0 ? k + 1 : first;
        for (boolean taken = k < 0; taken; ) { taken = false; for (One x : all.values()) if (x.number == n || x.number > 0 && n < first + 4 && (x.number - n) % 4 == 0) { taken = true; n++; break; } }
        o.number = n;                                      // four or fewer show different lights (Remotes.lights), unless one of The first three comes after a new one
        return true;
    }
    public synchronized int number(int id) { One o = all.get(id); return o == null ? 0 : o.number; }
    /** Its place in COLOURS. */
    public synchronized int colour(int id) { One o = all.get(id); return o == null ? 0 : o.colour; }
    public synchronized String name(int id) {
        One o = all.get(id);
        if (o == null) return "Wii Remote";
        int same = 0;
        for (One x : all.values()) if (x.number > 0 && x.colour == o.colour) same++;
        return COLOURS[o.colour] + (o.colour == 0 || same > 1 ? " " + o.number : "");
    }
    public synchronized void paint(int id, int colour) { One o = all.get(id); if (o != null && colour >= 0 && colour < COLOURS.length) o.colour = colour; }

    /** The number Android's Bluetooth address gives, the same as Nodes.id. */
    public static int id(String address) { return 0x1000000 | Integer.parseInt(address.replace(":", "").substring(6), 16); }
}
