package ca.grandroid.lean;

import ca.grandroid.wii.Pads;
import ca.grandroid.wii.Zero;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Hold A or B to pick up the ball, swing, let go of the button and it rolls. It can't go wrong: hardly any movement is a good ordinary roll,
 * so a plain press works too. Each person's swings are measured against their own, so a small one is worth as much as a big one.
 * A remote that can't feel movement rolls as soon as it is pressed. Runs on the drawing thread. Plain Java, checked in test/SwingTest.java.
 */
final class Hand {
    static final double SLIP = .15, GONE = 1;                      // seconds the button may come up by mistake; seconds a remote may be missing
    final Map<Integer, Zero> zeros = new HashMap<>();
    private final Map<Integer, Swing> swings = new HashMap<>();
    private final Map<Integer, Boolean> was = new HashMap<>();
    private final Map<Integer, List<Double>> tries = new HashMap<>();  // by colour, this game only
    private final Consumer<String> keep;
    private int by;                                                // the remote that has the ball
    private double up, missing, held;
    private Swing.Move end;
    boolean feels;                                                 // a remote here can be swung

    /** keep: one line for each swing. */
    Hand(Consumer<String> keep) { this.keep = keep; }

    void step(Owls g, List<Pads.Pad> pads, float dt) {
        if (g.phase == Owls.Phase.PEOPLE) tries.clear();
        boolean ours = g.phase == Owls.Phase.AIM && !g.theirs(), here = false;
        if (!ours) g.carried = false;
        feels = false;
        for (Pads.Pad p : pads) {
            if (p.board) continue;
            int[] t = p.tilt;
            Swing s = swings.get(p.id);
            if (s == null) swings.put(p.id, s = new Swing(zeros.computeIfAbsent(p.id, i -> new Zero())));
            if (t != null) { feels = true; s.step(t, dt); }
            boolean down = p.down("a") || p.down("b"), before = was.getOrDefault(p.id, true);      // held when it first shows up: that press only woke it
            was.put(p.id, down);
            if (g.carried && p.id == by) { here = true; carry(g, s, t != null, down, dt); }
            else if (ours && !g.carried && down && !before && g.since > .5f) {
                if (t == null) { g.press("a"); ours = false; continue; }
                g.carried = here = true;
                by = p.id; up = missing = held = 0; end = null;
                s.begin();
            }
        }
        // Its batteries ran out, or it went too far: the ball is put down again, and any press rolls it.
        if (g.carried && !here && (missing += dt) > GONE) g.carried = false;
    }
    private void carry(Owls g, Swing s, boolean feels, boolean down, float dt) {
        missing = 0;
        held += dt;
        double[] a = feels ? s.away() : new double[2];
        float k = Math.min(1, dt * 10);
        g.handX += (Math.max(-1, Math.min(1, a[0])) - g.handX) * k;
        g.handY += (Math.max(-1, Math.min(1, a[1])) - g.handY) * k;
        if (down) { up = 0; end = null; return; }
        if (end == null) end = feels ? s.measure() : new Swing.Move();         // as it was when the button came up
        if ((up += dt) < SLIP) return;
        List<Double> mine = tries.computeIfAbsent(g.who, i -> new ArrayList<>());
        double usual = usual(mine);
        boolean hard = end.push > Swing.HARD;
        float speed = hard ? .75f : speed(end.size, usual);
        if (!hard && end.size >= Swing.SOME) mine.add(end.size);
        keep.accept(String.format(Locale.ROOT, "%s turn %d ball %d, held %.1f s, size %.2f g, usual %.2f g, push %.2f g, shaking %s, speed %.2f | %s", Owls.NAME[g.who].toLowerCase(Locale.ROOT), g.turn + 1, g.ball + 1, held, end.size, usual, end.push, end.shaking ? "yes" : "no", speed, end.trace));
        g.swing(speed, hard);
    }
    /** The middle one of someone's own swings so far, 0 before the first. */
    private static double usual(List<Double> l) {
        if (l.isEmpty()) return 0;
        List<Double> s = new ArrayList<>(l.subList(Math.max(0, l.size() - 7), l.size()));
        Collections.sort(s);
        return s.get(s.size() / 2);
    }
    /** 1 is a good roll. Their usual swing gives that, and so does none at all; a bigger or smaller one changes it by at most a twentieth. */
    static float speed(double size, double usual) {
        if (size < Swing.SOME || usual <= 0) return 1;
        return (float) (1 + .05 * Math.max(-1, Math.min(1, (size / usual - 1) / .6)));
    }
}
