package ca.grandroid.lean;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Woolly Owls: the rules, with no drawing and no Android, so they are checked on their own.
 * The ball moves in fixed small steps, with only plain arithmetic and square roots, so the same roll ends the same on any machine.
 * The lane runs along y from the player (0) to the owls (about 6 to 9) and x is across it, in metres. Nothing is timed: it always waits for A.
 */
final class Owls {
    static final float HALF = 2.2f, FAR = 9.6f, AIM = 7, OWL = .36f, BALL = .42f;
    static final int TURNS = 5, MOST = 6;
    static final String[] NAME = {"Red", "Yellow", "Blue", "Green", "Purple", "White"};
    enum Phase { PEOPLE, PASS, AIM, ROLL, LOOK, END }
    enum Owl { ASLEEP, BUMPED, FLYING }

    static final class Bird { float x, y, vx, vy, t, x0, y0; int kind, perch, note, turn; Owl is = Owl.ASLEEP; }

    /** Ten sleeping owls, x then y, never closer than 0.78. Each turn has another arrangement, so there is always something to work out. */
    private static final float[][] SLEEP = {
        {0, 8, -0.48f, 8.8f, 0.48f, 8.8f, -0.96f, 9.6f, 0, 9.6f, 0.96f, 9.6f, -1.44f, 10.4f, -0.48f, 10.4f, 0.48f, 10.4f, 1.44f, 10.4f},      // a triangle
        {-1.35f, 8.2f, -1.75f, 9, -0.95f, 9, -1.75f, 9.85f, -0.95f, 9.85f, 1.35f, 8.2f, 1.75f, 9, 0.95f, 9, 1.75f, 9.85f, 0.95f, 9.85f},      // two families
        {0, 8, -0.51f, 8.71f, 0.51f, 8.71f, -1.2f, 9.4f, -0.4f, 9.5f, 0.4f, 9.5f, 1.2f, 9.4f, -0.51f, 10.29f, 0.51f, 10.29f, 0, 11},                // a diamond
        {-1.75f, 8.1f, -1.3f, 8.8f, -0.85f, 9.5f, -0.4f, 10.2f, 0, 10.9f, 0.4f, 10.2f, 0.85f, 9.5f, 1.3f, 8.8f, 1.75f, 8.1f, 0, 9.3f},       // a V, open towards you, one inside
        {-1.7f, 10.2f, -0.9f, 10, -0.1f, 9.8f, 0.7f, 9.6f, 1.5f, 9.4f, -1.3f, 9.3f, -0.5f, 9.05f, 0.3f, 8.85f, 1.1f, 8.6f, 0.5f, 8.05f},       // leaning rows
        {-1.6f, 8.3f, -0.8f, 8.2f, 0, 8.2f, 0.8f, 8.2f, 1.6f, 8.3f, -1.2f, 9.7f, -0.4f, 9.6f, 0.4f, 9.6f, 1.2f, 9.7f, 0, 10.4f}};              // a long front row

    Phase phase = Phase.PEOPLE;
    int people = 2, who, turn, ball, woke, last;           // who: a colour; woke: this turn; last: with the last ball
    int[] order = {0, 1};                                  // whose turn each one is, by colour, to the end of the game
    int at;                                                // which turn we are at
    // Two homes: which colours sit at the other one. Their balls come from there (Together.java).
    final boolean[] away = new boolean[MOST];
    boolean together, hold, gone;                          // hold: don't move on yet; gone: the other home has left
    private long seed;
    final int[] score = new int[MOST];
    int total;
    final List<Bird> owls = new ArrayList<>();
    final List<Bird> up = new ArrayList<>();               // everyone awake on the branches so far
    final List<Integer> hoots = new ArrayList<>();         // this step's notes
    float aim, speed, bx, by, bvx, bvy, time, since;              // aim is where across the lane the ball will arrive
    final List<float[]> wool = new ArrayList<>();          // where the ball has been
    boolean carried;                                       // someone is holding the ball (Hand.java): it lifts, glows and moves a little with them
    static final float BEAT = 1.2f;                        // seconds; the held ball bounces to it
    float carry;                                           // how long it has been held
    float handX, handY;                                    // how far, -1 to 1
    private boolean first;                                 // nobody here has rolled yet in this game
    private boolean gently;                                // that swing was too hard
    private float held;
    private int shape = -1;
    private final Random rand = new Random();
    Owls(long seed) { this.seed = seed; lay(); }

    private static float clamp(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }
    private void to(Phase p) { phase = p; since = left = 0; }
    private static float length(double x, double y) { return (float) Math.sqrt(x * x + y * y); }
    boolean theirs() { return away[who] && phase != Phase.PEOPLE && phase != Phase.END; }
    /** Every ball of a game has a number: two for each turn. */
    int number() { return at * 2 + ball; }
    /** Which owls are awake this turn, one bit each. */
    int awake() { int m = 1023; for (Bird b : owls) if (b.is == Owl.ASLEEP) m &= ~(1 << b.note); return m; }
    /** 0 to 1 through the game. */
    float progress() { return phase == Phase.PEOPLE ? 0 : phase == Phase.END ? 1 : (at + ball * .5f) / order.length; }
    /** The colours taking part, in the order they first play. */
    int[] players() { return java.util.Arrays.stream(order).distinct().toArray(); }

    /** A button has just gone down. */
    void press(String k) {
        boolean a = k.equals("a");
        int side = k.equals("left") ? -1 : k.equals("right") ? 1 : 0;
        switch (phase) {
            case PEOPLE: if (side != 0) people = Math.max(1, Math.min(MOST, people + side)); else if (a) begin(); break;
            case PASS: if (away[who]) break; if (a && since > .5f) { ready(); to(Phase.AIM); } break;
            case AIM: if (away[who]) break; if (side != 0) aim = clamp(aim + side * .15f, -1.9f, 1.9f); else if (a && since > .5f && !carried) roll(1); break;
            case END: if (a && since > 3) people(); break;
            default:
        }
    }
    /** Back to the first question. */
    void people() { together = gone = hold = false; java.util.Arrays.fill(away, false); who = turn = 0; people = Math.min(people, MOST); lay(); to(Phase.PEOPLE); }
    private void begin() {
        int[] o = new int[people * TURNS];
        for (int i = 0; i < o.length; i++) o[i] = i % people;
        start(o);
    }
    /** The colours for each home: warm at the one that asked, cool at the other. Up to three people each. */
    static final int[][] HOME = {{0, 1, 4}, {2, 3, 5}};
    static final int[] ROUNDS = {0, 5, 5, 4};              // turns each, by the most people in one home, so a game stays under about ten minutes
    /** A game for two homes, taking turns. here: 0 if we asked, 1 if we joined. */
    void begin(long seed, int asked, int joined, int here) {
        this.seed = seed;
        together = true; gone = hold = false;
        int[] n = {asked, joined};
        int each = Math.max(asked, joined), o[] = new int[each * ROUNDS[each] * 2];
        for (int i = 0; i < o.length; i++) o[i] = HOME[i % 2][i / 2 % n[i % 2]];
        for (int i = 0; i < MOST; i++) away[i] = i == HOME[1 - here][0] || i == HOME[1 - here][1] || i == HOME[1 - here][2];
        people = asked + joined;
        start(o);
    }
    private void start(int[] o) {
        order = o;
        shape = -1;                                        // what the first page showed must not matter
        at = turn = total = 0;
        first = true;
        who = o[0];
        java.util.Arrays.fill(score, 0);
        up.clear();
        lay();
        ask();
    }
    private void ask() { to(away[who] || people == 1 && at > 0 ? Phase.AIM : Phase.PASS); }
    /** The other home has left: finish with only our own turns. A ball of theirs that is rolling is allowed to stop. */
    void alone() {
        if (!together || gone || phase == Phase.END) return;
        gone = true;
        hold = false;
        boolean rolling = phase == Phase.ROLL || phase == Phase.LOOK, now = !away[who] || rolling;
        List<Integer> o = new ArrayList<>();
        for (int i = 0; i < order.length; i++) if (i < at || i == at && now || i > at && !away[order[i]]) o.add(order[i]);
        order = o.stream().mapToInt(i -> i).toArray();
        if (!now) { at--; next(); }
    }
    /** What the home that rolled says: which owls are awake, and everyone's owls so far. */
    void correct(int mask, int[] scores) {
        for (int i = owls.size() - 1; i >= 0; i--) { Bird b = owls.get(i); if ((mask >> b.note & 1) == 1) { owls.remove(i); b.is = Owl.FLYING; b.t = 0; b.perch = up.size(); up.add(b); } }
        for (int i = up.size() - 1; i >= 0 && up.get(i).turn == at; i--) { Bird b = up.get(i); if ((mask >> b.note & 1) == 0) { up.remove(i); b.is = Owl.ASLEEP; b.x = b.x0; b.y = b.y0; b.vx = b.vy = 0; owls.add(b); } }
        for (int i = 0; i < up.size(); i++) up.get(i).perch = i;
        last += Integer.bitCount(mask) - woke; woke = Integer.bitCount(mask);
        System.arraycopy(scores, 0, score, 0, MOST);
        total = 0;
        for (int s : score) total += s;
    }
    /** Ten owls settle down for the next person. */
    private void lay() {
        rand.setSeed(seed + at * 1000003L);                // each turn can be worked out by itself
        int s;
        do s = rand.nextInt(SLEEP.length); while (s == shape);
        shape = s;
        int flip = rand.nextBoolean() ? 1 : -1;
        owls.clear();
        for (int i = 0; i < 10; i++) { Bird b = new Bird(); b.x = SLEEP[s][i * 2] * flip; b.y = SLEEP[s][i * 2 + 1] - 2; b.kind = rand.nextInt(4); b.note = i; b.t = rand.nextFloat() * 6; b.turn = at; b.x0 = b.x; b.y0 = b.y; owls.add(b); }
        ball = woke = last = 0;
        ready();
    }
    private void ready() { bx = by = bvx = bvy = aim = held = handX = handY = 0; wool.clear(); }

    /** Someone let go of the button (Hand.java). */
    void swing(float speed, boolean hard) { if (phase != Phase.AIM || away[who]) return; roll(speed); gently = hard; }
    /** Speed 1 is a good roll. A swing may give less, never much more. */
    void roll(float speed) {
        this.speed = speed = clamp(speed, .55f, 1.1f);
        float v = 4.6f * speed, d = length(aim, AIM);
        bvx = v * aim / d; bvy = v * AIM / d;
        last = 0;
        gently = carried = false;
        first &= away[who];
        rolled = 0;
        to(Phase.ROLL);
    }

    /** side is the arrow being held: -1, 0 or 1. */
    void step(float dt, int side) {
        dt = Math.min(dt, .05f);
        time += dt;
        since += dt;
        hoots.clear();
        carry = carried ? carry + dt : 0;
        for (Bird b : up) b.t += dt;
        if (phase != Phase.ROLL) for (Bird b : owls) b.t += dt;
        if (phase == Phase.AIM) {
            if (away[who]) side = 0;
            held = side == 0 ? 0 : held + dt;
            if (held > .25f) aim = clamp(aim + side * dt * Math.min(1.1f, .3f + held * .5f), -1.9f, 1.9f);
        } else if (phase == Phase.ROLL) {
            for (left += dt; left >= STEP && phase == Phase.ROLL; left -= STEP) rolling();
        } else if (phase == Phase.LOOK && since > 2.4f && !hold) next();
    }
    private static final float STEP = 1 / 240f;
    private float left, rolled;
    /** One fixed step of a ball. Nothing in here may depend on how fast pictures are drawn. */
    private void rolling() {
        rolled += STEP;
        for (Bird b : owls) b.t += STEP;
        move(STEP);
        if (wool.isEmpty() || length(bx - wool.get(wool.size() - 1)[0], by - wool.get(wool.size() - 1)[1]) > .12f) wool.add(new float[] {bx, by});
        // Awake owls leave for the branch.
        boolean busy = false;
        for (int i = owls.size() - 1; i >= 0; i--) {
            Bird b = owls.get(i);
            if (b.is != Owl.BUMPED) continue;
            if (b.t > .42f) { b.is = Owl.FLYING; b.t = 0; b.perch = up.size(); up.add(b); owls.remove(i); } else busy = true;
        }
        if (!busy && (by > FAR || length(bvx, bvy) < .5f || rolled > 9)) to(Phase.LOOK);
    }
    private void next() {
        if (ball == 0 && !owls.isEmpty() && !(gone && away[who])) { ball = 1; ready(); to(Phase.AIM); return; }
        if (++at >= order.length) { at = order.length - 1; owls.clear(); wool.clear(); to(Phase.END); return; }
        who = order[at];
        turn = 0;
        for (int i = 0; i < at; i++) if (order[i] == who) turn++;
        lay();
        ask();
    }

    private void move(float dt) {
        float v = length(bvx, bvy);
        if (v > .01f) { float w = Math.max(0, v - .22f * dt); bvx *= w / v; bvy *= w / v; }
        // A quiet helping hand: the lane bends a little towards the nearest sleeper, more for whoever has fewest.
        Bird near = null;
        for (Bird b : owls) if (b.is == Owl.ASLEEP && b.y > by && (near == null || Math.abs(b.x - bx) < Math.abs(near.x - bx))) near = b;
        if (near != null && by > 2) { boolean fewest = people > 1; for (int i : order) fewest &= score[who] <= score[i]; bvx += clamp(near.x - bx, -.5f, .5f) * (fewest ? 1.1f : .5f) * dt; }
        bx += bvx * dt; by += bvy * dt;
        if (Math.abs(bx) > HALF - BALL) { bx = clamp(bx, BALL - HALF, HALF - BALL); bvx *= -.5f; }           // a soft bank, no gutter
        for (Bird b : owls) {
            if (b.is == Owl.BUMPED) {
                float s = length(b.vx, b.vy), w = Math.max(0, s - 5 * dt);
                if (s > .001f) { b.vx *= w / s; b.vy *= w / s; }
                b.x += b.vx * dt; b.y += b.vy * dt;
                if (Math.abs(b.x) > HALF) { b.x = clamp(b.x, -HALF, HALF); b.vx *= -.4f; }
                for (Bird o : owls) if (o.is == Owl.ASLEEP && length(o.x - b.x, o.y - b.y) < OWL * 2) {
                    float d = Math.max(.01f, length(o.x - b.x, o.y - b.y)), nx = (o.x - b.x) / d, ny = (o.y - b.y) / d, p = Math.max(.5f, b.vx * nx + b.vy * ny) * .85f;
                    wake(o, nx * p, ny * p);
                    b.vx -= nx * p; b.vy -= ny * p;
                }
            } else if (b.is == Owl.ASLEEP) {
                float dx = b.x - bx, dy = b.y - by, d = length(dx, dy);
                if (d >= OWL + BALL) continue;
                d = Math.max(.01f, d);
                float nx = dx / d, ny = dy / d, p = Math.max(.3f, bvx * nx + bvy * ny);
                wake(b, nx * p * 1.05f, ny * p * 1.05f);
                bvx -= nx * p * .28f; bvy -= ny * p * .28f;
            }
        }
    }
    private void wake(Bird b, float vx, float vy) {
        b.is = Owl.BUMPED; b.vx = vx; b.vy = vy; b.t = 0;
        woke++; last++; total++; score[who]++;
        hoots.add(b.note);
    }

    // ---- words ----
    /** Time to show the wrist strap: before the first ball here. */
    boolean strap() { return first && phase == Phase.PASS && !away[who]; }
    /** Show which buttons to use: on everyone's first turn, and whenever someone seems unsure. */
    boolean help() { return phase == Phase.AIM && !away[who] && (turn == 0 || since > 12); }
    /** Is this the only person at this home, in a game for two? */
    private boolean alone(int who) { if (!together) return false; for (int i : order) if (!away[i] && i != who) return false; return true; }
    String title() {
        switch (phase) {
            case PEOPLE: return "How many people?";
            case PASS: return people == 1 ? "Woolly Owls" : alone(who) ? "Your turn" : at == 0 ? NAME[who] + " starts" : "Pass to " + NAME[who];
            case ROLL: return gently ? "Gently does it" : "";
            case LOOK: return woke == 10 ? "All ten!" : last == 0 ? "Still asleep" : last == 1 ? "1 owl awake" : last + " owls awake";
            case END: return total + " owls awake";
            default: return "";
        }
    }
    String hint() {
        switch (phase) {
            case PEOPLE: return "Left and right to choose, then A";
            case PASS: return "Press A when you are ready";
            case END: return since > 3 ? "Press A to play again" : people == 1 ? "" : "You did that together";
            default: return "";
        }
    }

    /** Someone made up, for testing: picks a line that looks good and takes a moment about it. The arrow being held. */
    int pretend() {
        if (phase == Phase.PEOPLE && since > 1.5f) { if (people < pretendPeople) press("right"); else if (people > pretendPeople) press("left"); else press("a"); }
        else if (phase == Phase.PASS && since > 1.5f || phase == Phase.END && since > 6) press("a");
        else if (phase == Phase.AIM && !away[who]) {
            float to = 0, best = -1;
            for (Bird b : owls) { float n = 0; for (Bird o : owls) n += Math.max(0, 1 - Math.abs(o.x - b.x)); n += (b.note + who + turn) % 5 * .3f; if (n > best) { best = n; to = b.x * AIM / b.y; } }
            if (Math.abs(to - aim) > .05f && since < 6) return to > aim ? 1 : -1;
            if (since > 1) press("a");
        }
        return 0;
    }
    int pretendPeople = 4;
}
