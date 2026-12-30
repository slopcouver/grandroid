package ca.grandroid.lean;

import ca.grandroid.wii.Names;
import java.util.ArrayList;
import java.util.List;

/**
 * The page for connecting and telling Wii Remotes apart: what is on it and what each button does. With none on, it starts looking at once.
 * It never asks for a hold or a quick press, and looking can always be stopped. Plain Java, checked in test/RemotesTest.java.
 */
final class Connect {
    enum At { LIST, LOOKING, FOUND, NOTHING, ASK, PLACE }
    interface Do {
        void look(); void stop(); void leave();
        /** Android wants a yes before an app may look for Bluetooth devices. */
        void ask();
        void buzz(int row);
        /** colour: its place in Names.COLOURS. */
        void paint(int id, int colour);
    }
    static final class Row {
        final int id, colour, lights, battery; final String name;
        Row(int id, String name, int colour, int lights, int battery) { this.id = id; this.name = name; this.colour = colour; this.lights = lights; this.battery = battery; }
    }
    static final double SHOW = 2.5;                        // seconds "Found it" stays

    private final Do d;
    At at = At.LIST;
    List<Row> rows = new ArrayList<>();
    int row, side;                                         // rows.size() is the bottom row; side: 0 left, 1 right
    boolean choosing;                                      // its colour
    int choice;
    String found = "";                                     // the new one's name
    int foundColour;
    private List<Integer> before = new ArrayList<>();
    private double since;
    Connect(Do d) { this.d = d; }

    void open(boolean any) { if (any) { at = At.LIST; row = side = 0; } else look(); }
    private void look() { before = ids(); at = At.LOOKING; since = 0; d.look(); }
    private List<Integer> ids() { List<Integer> l = new ArrayList<>(); for (Row r : rows) l.add(r.id); return l; }
    /** Android said yes. */
    void again() { look(); }
    /** Android said no, or its Location switch is off: without that it finds nothing. */
    void refused(boolean place) { at = place ? At.PLACE : At.ASK; }
    void nothing() { if (at == At.LOOKING) at = At.NOTHING; }
    void on() { if (at == At.LOOKING) { at = At.FOUND; since = 0; found = ""; foundColour = 0; } }

    /** The remotes that are on now. */
    void show(List<Row> now) {
        int id = row < rows.size() ? rows.get(row).id : 0;
        boolean bottom = row >= rows.size();
        rows = now;
        row = bottom ? rows.size() : -1;
        for (int i = 0; !bottom && i < rows.size(); i++) if (rows.get(i).id == id) row = i;
        if (row < 0) { row = rows.size(); choosing = false; }              // that one has gone
        if (at == At.FOUND && found.isEmpty()) for (Row r : rows) if (!before.contains(r.id)) { found = r.name; foundColour = r.colour; }
    }
    void step(double dt) {
        since += dt;
        if (at == At.FOUND && since > SHOW) d.leave();
    }

    /** left, right, up, down, a (OK) or b (Back). */
    void press(String k) {
        if (at == At.FOUND) return;
        if (at != At.LIST) {
            boolean a = k.equals("a");
            if (!a && !k.equals("b")) return;
            if (at == At.LOOKING) d.stop();
            else if (a) { if (at == At.ASK) d.ask(); else look(); return; }
            if (rows.isEmpty()) d.leave(); else { at = At.LIST; row = rows.size(); side = 1; }
            return;
        }
        if (choosing) {
            if (k.equals("left") || k.equals("right")) choice = Math.floorMod(choice + (k.equals("left") ? -1 : 1), Names.COLOURS.length);
            else if (k.equals("a")) { d.paint(rows.get(row).id, choice); choosing = false; }
            else if (k.equals("b")) choosing = false;
            return;
        }
        switch (k) {
            case "up": row = Math.max(0, row - 1); break;
            case "down": row = Math.min(rows.size(), row + 1); break;
            case "left": side = 0; break;
            case "right": side = 1; break;
            case "b": d.leave(); break;
            case "a":
                if (row >= rows.size()) { if (side == 0) look(); else d.leave(); }
                else if (side == 1) d.buzz(row);
                else { choosing = true; choice = rows.get(row).colour; }
                break;
            default:
        }
    }
}
