package ca.grandroid.wii;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Nobody has pressed, tilted or shifted their weight for ten minutes. A controller lying still, or a box on the board, doesn't count as somebody. */
public final class Idle {
    public static final long LIMIT = 600000;
    private long last;
    private final Map<Integer, double[]> was = new HashMap<>();
    public Idle(long now) { last = now; }
    public void touch(long now) { last = now; }
    public boolean over(long now) { return now - last >= LIMIT; }
    public void look(List<Pads.Pad> all, long now) {
        for (Pads.Pad p : all) {
            int[] t = p.tilt == null ? new int[3] : p.tilt;
            one(p.id, new double[] {p.keys, t[0], t[1], t[2], p.kg[0], p.kg[1], p.kg[2], p.kg[3]}, now);
        }
    }
    /** A board read some other way: its four corners in kg. */
    public void corners(double[] kg, long now) { one(-1, new double[] {0, 0, 0, 0, kg[0], kg[1], kg[2], kg[3]}, now); }
    private void one(int id, double[] n, long now) {
        double[] o = was.get(id);
        boolean moved = o == null || n[0] != o[0];
        for (int i = 1; !moved && i < 8; i++) moved = Math.abs(n[i] - o[i]) > (i < 4 ? 15 : 1.5);     // 0.15 g, or 1.5 kg on a corner
        if (moved) { was.put(id, n); last = now; }
    }
}
