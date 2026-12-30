package ca.grandroid.wii;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** What every Wii Remote and Balance Board is doing right now. Plain Java, so it is checked on the Mac without Android. */
public final class Pads {
    public static final String[] KEYS = {"left", "right", "up", "down", "plus", "minus", "one", "two", "a", "b", "home"};
    /** Linux key codes from the kernel's hid-wiimote driver, in KEYS order. */
    static final int[] LINUX = {105, 106, 103, 108, 407, 412, 0x101, 0x102, 0x130, 0x131, 0x13c};
    /** Android key codes Generic.kl gives them (0 = no Android key: plus and minus are commented out there). */
    static final int[] ANDROID = {21, 22, 19, 20, 0, 0, 189, 190, 96, 97, 110};

    public static final class Pad {
        public final int id;
        public final boolean board;
        public int keys;
        public int[] tilt;                                 // x, y, z; about 100 = 1 g; null until a reading comes
        public final double[] kg = new double[4];          // tr, br, tl, bl, already calibrated by the kernel driver
        public long events;
        Pad(int id, boolean board) { this.id = id; this.board = board; }
        public boolean down(String k) { for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(k)) return (keys >> i & 1) == 1; return false; }
    }

    private final Map<Integer, Pad> pads = new TreeMap<>();

    public synchronized Pad add(int id, boolean board) {
        Pad p = pads.get(id);
        if (p == null || p.board != board) pads.put(id, p = new Pad(id, board));
        return p;
    }
    public synchronized void remove(int id) { pads.remove(id); }
    public synchronized void clear() { pads.clear(); }
    public synchronized List<Pad> all() { return new ArrayList<>(pads.values()); }
    public synchronized Pad get(int id) { return pads.get(id); }

    private static int index(int[] codes, int code) { for (int i = 0; i < codes.length; i++) if (code != 0 && codes[i] == code) return i; return -1; }
    private void key(Pad p, int i, boolean down) { if (i >= 0) { if (down) p.keys |= 1 << i; else p.keys &= ~(1 << i); p.events++; } }

    /** A key event from Android's own input. True if it was a Wii button. */
    public synchronized boolean androidKey(int id, int code, boolean down) {
        Pad p = pads.get(id);
        int i = index(ANDROID, code);
        if (p == null || i < 0) return false;
        key(p, i, down);
        return true;
    }

    /**
     * One corner from Android's own input. The driver sends hundredths of a kilogram, 0 to 65535;
     * Android squeezes that into min..max, so stretch it back out.
     */
    public static double kg(float value, float min, float max) { return max <= min ? 0 : (value - min) / (max - min) * 65535 / 100; }

    /** A Linux input event, read by the pairing service: type 1 is a button, type 3 an axis. */
    public synchronized void linux(int id, int type, int code, int value) {
        Pad p = pads.get(id);
        if (p == null) return;
        if (type == 1) key(p, index(LINUX, code), value != 0);
        else if (type == 3 && p.board && code >= 0x10 && code <= 0x13) { p.kg[code - 0x10] = value / 100.0; p.events++; }
        else if (type == 3 && !p.board && code >= 3 && code <= 5) { if (p.tilt == null) p.tilt = new int[3]; p.tilt[code - 3] = value; p.events++; }
    }

    // ---- the whole state as numbers, 10 for each controller, from the pairing service to a game ----
    private static final int N = 10;
    public synchronized int[] pack() {
        int[] a = new int[pads.size() * N];
        int i = 0;
        for (Pad p : pads.values()) {
            a[i] = p.id; a[i + 1] = p.board ? 1 : 0; a[i + 2] = p.keys;
            if (p.board) for (int k = 0; k < 4; k++) a[i + 3 + k] = (int) Math.round(p.kg[k] * 100);
            else if (p.tilt != null) { a[i + 3] = 1; System.arraycopy(p.tilt, 0, a, i + 4, 3); }
            a[i + 9] = (int) p.events;
            i += N;
        }
        return a;
    }
    public synchronized void unpack(int[] a) {
        java.util.Set<Integer> now = new java.util.HashSet<>();
        for (int i = 0; a != null && i + N <= a.length; i += N) {
            Pad p = add(a[i], a[i + 1] == 1);
            now.add(p.id);
            p.keys = a[i + 2];
            if (p.board) for (int k = 0; k < 4; k++) p.kg[k] = a[i + 3 + k] / 100.0;
            else p.tilt = a[i + 3] == 1 ? new int[] {a[i + 4], a[i + 5], a[i + 6]} : null;
            p.events = a[i + 9];
        }
        pads.keySet().retainAll(now);
    }

    /** What the game pages read: {"pads":[{id,keys:[..],tilt:[x,y,z]|null}],"board":{tr,br,tl,bl}|null}. */
    public synchronized String json() {
        StringBuilder s = new StringBuilder("{\"pads\":[");
        String board = "null";
        boolean any = false;
        for (Pad p : pads.values()) {
            if (p.board) { board = String.format(Locale.ROOT, "{\"tr\":%.2f,\"br\":%.2f,\"tl\":%.2f,\"bl\":%.2f}", p.kg[0], p.kg[1], p.kg[2], p.kg[3]); continue; }
            s.append(any ? "," : "").append("{\"id\":").append(p.id).append(",\"keys\":[");
            any = true;
            boolean k = false;
            for (int i = 0; i < KEYS.length; i++) if ((p.keys >> i & 1) == 1) { s.append(k ? "," : "").append('"').append(KEYS[i]).append('"'); k = true; }
            s.append("],\"tilt\":").append(p.tilt == null ? "null" : "[" + p.tilt[0] + "," + p.tilt[1] + "," + p.tilt[2] + "]").append('}');
        }
        return s.append("],\"board\":").append(board).append('}').toString();
    }

    /** The PIN is a Bluetooth address backwards: the projector's own after red SYNC, the remote's after 1+2. Null if it isn't an address. */
    public static byte[] pin(String address) {
        if (address == null || !address.matches("([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}") || address.equals("02:00:00:00:00:00")) return null;
        String[] a = address.split(":");
        byte[] b = new byte[6];
        for (int i = 0; i < 6; i++) b[i] = (byte) Integer.parseInt(a[5 - i], 16);
        return b;
    }
}
