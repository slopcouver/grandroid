package ca.grandroid.lean;

import ca.grandroid.wii.Zero;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Long Tails: the rules, with no drawing and no Android, so they are checked on their own. The world is 1280 x 720, y down. */
final class Kites {
    static final int W = 1280, H = 720, FLOOR = 560, MOST_TAIL = 40;
    static final float ROUND = 90;
    enum Phase { JOIN, FLY, END }

    /** One controller this moment. Tilt is x, y, z with about 100 = 1 g, or null if there is none. */
    static final class In {
        int id; boolean a, left, right, up, down; int[] tilt;
        In(int id) { this.id = id; }
    }
    static final class Player {
        int id, slot, count, nodes = 7;
        float x, y, vx, vy, gone;
        boolean down;                                      // A was held a moment ago
        final float[] tx = new float[MOST_TAIL], ty = new float[MOST_TAIL];
        final int[] bows = new int[400];
        Steer steer = new Steer(new Zero()); private boolean byArrow; private double r0, p0, handX, handY;
        void clear() { count = 0; nodes = 7; byArrow = false; }
    }
    static final class Bow { float x, y, t, age; int hue, dir; }
    static final class Catch { float x, y, t; int hue, slot; }

    Phase phase = Phase.JOIN;
    volatile Steer.How how = Steer.How.PLACE;
    final Map<Integer, Zero> zeros = new HashMap<>();        // each remote's own zero, by its id; the screen keeps them between games
    float left, wait, time, next;
    int total;
    final List<Player> players = new ArrayList<>();
    final List<Bow> bows = new ArrayList<>();
    final List<Catch> caught = new ArrayList<>();            // this step's catches
    private final Random rand;
    Kites(long seed) { rand = new Random(seed); }

    private static double clamp(double v, double a, double b) { return Math.max(a, Math.min(b, v)); }
    /** A pretend reading: tipped up is negative y, as on a real remote. */
    static int[] grav(double roll, double pitch) {
        double a = Math.sin(Math.toRadians(roll)), b = Math.sin(Math.toRadians(pitch)), c = Math.sqrt(Math.max(0, 1 - a * a - b * b));
        return new int[] {(int) Math.round(a * 100), (int) Math.round(-b * 100), (int) Math.round(c * 100)};
    }

    private Player player(int id) { for (Player p : players) if (p.id == id) return p; return null; }
    private static In pad(List<In> pads, int id) { for (In p : pads) if (p.id == id) return p; return null; }

    private void join(int id) {
        int s = 0;
        while (s < 4) { boolean used = false; for (Player p : players) used |= p.slot == s; if (!used) break; s++; }
        if (s == 4) return;
        Player p = new Player();
        Zero z = zeros.get(id);
        if (z == null) zeros.put(id, z = new Zero());
        p.steer = new Steer(z);
        p.id = id; p.slot = s; p.x = 260 + s * 253; p.y = 330;
        for (int i = 0; i < MOST_TAIL; i++) { p.tx[i] = p.x; p.ty[i] = p.y + 46 + i * 15; }
        players.add(p);
        players.sort((a, b) -> a.slot - b.slot);
        wait = 1;
        p.down = true;                                     // the press that joined doesn't also start
    }

    /** The next bow is offered near whoever has the shortest tail, but never on top of anyone. */
    private void spawn() {
        Player low = players.get(0);
        for (Player p : players) if (p.count < low.count) low = p;
        Bow best = new Bow();
        double score = 1e9;
        for (int i = 0; i < 8; i++) {
            float x = 110 + rand.nextFloat() * (W - 220), y = 100 + rand.nextFloat() * 330;
            double near = 1e9;
            for (Player p : players) near = Math.min(near, Math.hypot(p.x - x, p.y - y));
            for (Bow b : bows) if (Math.hypot(b.x - x, b.y - y) < 130) near = 0;
            double v = Math.hypot(low.x - x, low.y - y) + (near < 220 ? 2000 - near : 0) + rand.nextFloat() * 200;
            if (v < score) { score = v; best.x = x; best.y = y; }
        }
        best.hue = rand.nextInt(6); best.t = rand.nextFloat() * 7; best.dir = rand.nextBoolean() ? 1 : -1;
        bows.add(best);
    }

    void step(float dt, List<In> pads) {
        dt = Math.min(dt, .05f);
        time += dt;
        caught.clear();
        if (phase != Phase.END) for (In p : pads) if (p.a && player(p.id) == null) join(p.id);
        for (Player p : players) move(p, pad(pads, p.id), dt);
        float stay = phase == Phase.JOIN ? 3 : 15;
        players.removeIf(p -> p.gone >= stay);
        if (players.isEmpty()) { phase = Phase.JOIN; bows.clear(); return; }
        wait -= dt;
        if (phase == Phase.JOIN) {
            // When everyone is in, someone who has joined presses A again. Nobody is hurried.
            boolean go = false;
            for (Player p : players) { In in = pad(pads, p.id); boolean a = in != null && in.a; go |= a && !p.down; p.down = a; }
            if (go && wait <= 0) { phase = Phase.FLY; left = ROUND; total = 0; next = 0; bows.clear(); for (Player p : players) p.clear(); }
        } else if (phase == Phase.FLY) {
            left -= dt;
            next -= dt;
            if (bows.size() < players.size() + 2 && next <= 0) { spawn(); next = 1.1f / players.size() + .3f; }
            int least = Integer.MAX_VALUE, most = 0;
            for (Player p : players) { least = Math.min(least, p.count); most = Math.max(most, p.count); }
            for (int i = bows.size() - 1; i >= 0; i--) {
                Bow b = bows.get(i);
                b.t += dt; b.age += dt; b.x += b.dir * 16 * dt; b.y += Math.sin(b.t) * 8 * dt;
                if (b.x < 80) b.dir = 1; else if (b.x > W - 80) b.dir = -1;
                for (Player p : players) {
                    int reach = p.count == least && most - least > 2 ? 95 : 70;                // a little quiet help
                    if (p.gone >= .5f || Math.hypot(p.x - b.x, p.y - b.y) >= reach) continue;
                    if (p.count < p.bows.length) p.bows[p.count] = b.hue;
                    p.count++; total++;
                    for (int k = 0; k < 2 && p.nodes < MOST_TAIL; k++, p.nodes++) { p.tx[p.nodes] = p.tx[p.nodes - 1]; p.ty[p.nodes] = p.ty[p.nodes - 1] + 15; }
                    Catch c = new Catch();
                    c.x = b.x; c.y = b.y; c.hue = b.hue; c.slot = p.slot;
                    caught.add(c);
                    bows.remove(i);
                    break;
                }
            }
            if (left <= 0) { phase = Phase.END; wait = 5; bows.clear(); }
        } else if (wait <= 0) for (In p : pads) if (p.a) { phase = Phase.JOIN; wait = 1; for (Player q : players) { q.clear(); q.steer.clear(); q.down = true; } break; }
    }

    /** Level brings each kite here: the middle, side by side when there are several. */
    private double home(Player p) { return W / 2.0 + (players.indexOf(p) - (players.size() - 1) / 2.0) * 150; }

    private void move(Player p, In in, float dt) {
        p.gone = in != null ? 0 : p.gone + dt;
        double ax = 0, ay = 0;
        boolean arrow = in != null && (in.left || in.right || in.up || in.down), hand = in != null && in.tilt != null;
        double hx = home(p), hy = 275;
        if (hand && phase == Phase.JOIN) p.steer.settle(in.tilt, dt);
        else if (hand) {
            p.steer.step(in.tilt, how, dt);
            // After an arrow, tilt waits until the hand really moves, so people who like arrows are left in peace.
            if (arrow) { p.byArrow = true; p.r0 = p.steer.roll; p.p0 = p.steer.pitch; }
            else if (p.byArrow && Math.hypot(p.steer.roll - p.r0, p.steer.pitch - p.p0) > 15) p.byArrow = false;
        }
        if (arrow) { ax = (in.right ? 1 : 0) - (in.left ? 1 : 0); ay = (in.down ? 1 : 0) - (in.up ? 1 : 0); }
        boolean place = hand && how != Steer.How.SPEED && phase == Phase.FLY && !p.byArrow && p.steer.ready();
        if (place || phase == Phase.JOIN && !arrow && !p.byArrow) {
            // Straight to where the hand points, or gently to the middle while waiting.
            double x = place ? p.steer.x : 0, y = place ? p.steer.y : 0, soon = place ? .06 : .5, k = 1 - Math.exp(-dt / soon);
            double wx = hx + x * (x > 0 ? W - 60 - hx : hx - 60) + Math.sin(time * .9 + p.slot * 2) * 5, wy = hy - y * 195 + Math.cos(time * 1.3 + p.slot) * 4;
            double mx = clamp((wx - p.x) * k, -4000 * dt, 4000 * dt), my = clamp((wy - p.y) * k, -3000 * dt, 3000 * dt);
            p.x = (float) clamp(p.x + mx, 60, W - 60);
            p.y = (float) clamp(p.y + my, 80, FLOOR - 90);
            double e = Math.min(1, dt / .08);              // only for the picture: how the kite leans and its tail streams
            if (dt > 0) { p.vx += (clamp(mx / dt, -500, 500) - p.vx) * e; p.vy += (clamp(my / dt, -400, 400) - p.vy) * e; }
        } else {
            boolean speed = hand && !arrow && !p.byArrow && phase == Phase.FLY && p.steer.ready();
            if (speed) { ax = p.steer.x * 1.6; ay = -p.steer.y * 1.6; }
            double e = Math.min(1, dt * (speed ? 9 : 3));
            p.vx += (ax * 280 + Math.sin(time * .9 + p.slot * 2) * 14 - p.vx) * e;
            p.vy += (ay * 230 + Math.cos(time * 1.3 + p.slot) * 10 - p.vy) * e;
            p.x = (float) clamp(p.x + p.vx * dt, 60, W - 60);
            p.y = (float) clamp(p.y + p.vy * dt, 80, FLOOR - 90);
        }
        double qx = p.x, qy = p.y + 40;
        for (int i = 0; i < p.nodes; i++) {
            double x = p.tx[i] + (Math.sin(time * 2.2 - i * .45 + p.slot) * 16 - p.vx * .12) * dt * 2, y = p.ty[i] + 70 * dt, dx = x - qx, dy = y - qy, d = Math.hypot(dx, dy);
            if (d < .001) { dy = d = 1; }
            p.tx[i] = (float) (qx += dx * 15 / d); p.ty[i] = (float) (qy += dy * 15 / d);
        }
    }

    /** Pretend remotes for testing: the same readings a real one gives, each with its own zero and a hand that shakes a little and takes time to move. */
    List<In> pretend(int n) {
        List<In> all = new ArrayList<>();
        double dt = Math.max(0, Math.min(.05, time - pretended));
        pretended = time;
        for (int id = 0; id < n; id++) {
            In in = new In(1000 + id);
            Player p = player(in.id);
            all.add(in);
            double w = 2.5 * Math.sin(time * 31 + id);
            if (p == null || phase != Phase.FLY) { in.a = Math.sin(time * 3 + id) > .8; if (p != null) p.handX = p.handY = 0; }
            else {
                Bow b = null;
                double best = 1e9;
                for (Bow c : bows) { double d = Math.hypot(c.x - p.x, c.y - p.y) + (c.hue + id) % 3 * 120; if (d < best) { best = d; b = c; } }
                double hx = home(p), x = b == null ? 0 : (b.x - hx) / (b.x > hx ? W - 60 - hx : hx - 60), y = b == null ? 0 : (275 - b.y) / 195, most = dt * (1.2 + id * .05);
                p.handX += clamp(x - p.handX, -most, most); p.handY += clamp(y - p.handY, -most, most);
            }
            double x = p == null ? 0 : p.handX, y = p == null ? 0 : p.handY;
            in.tilt = grav(3 + x * 40 + w, 12 + y * 32 + w);
            for (int i = 0; i < 3; i++) in.tilt[i] += (id * 13 + i * 7) % 40 - 32;
        }
        return all;
    }
    private float pretended;
}
