package ca.grandroid.lean;

import java.security.SecureRandom;
import java.util.function.Consumer;

/**
 * Woolly Owls in two homes at once. Both run the same game; only who plays, each aim and each roll are sent, because the same roll always
 * ends the same way. After each ball the two compare which owls are awake, and if they ever differ the home that rolled is right.
 * All of this runs on the game's own thread. With no other home set up it only passes things on to the game.
 */
final class Together {
    interface Post { void send(Wire w); Wire next(); void close(); }
    enum State { APART, ASKING, ASKED, PLAYING }
    static final float QUIET = 3, GIVE_UP = 20;            // seconds of silence before we say so, and before we finish alone

    final Owls g;
    final String other;
    private final Post post;
    private final Consumer<String> log;
    private final SecureRandom random = new SecureRandom();
    State state = State.APART;
    boolean chosen;                                        // "Play with ..." is picked on the first page
    String notice = "";                                    // something short to say on the first page
    int differed;                                          // how often the two had to be put right
    long seed;                                             // for pictures that must come out the same: 0 makes up a new game each time
    private final Wire mine = new Wire();
    private Wire theirs;                                   // the newest message
    private long said, no;                                 // the ask we last turned down
    private float silence = 1e9f, sending, asking, shown;
    private int here;

    Together(Owls g, Post post, String other, Consumer<String> log) { this.g = g; this.post = post; this.other = other; this.log = log; do mine.me = random.nextLong(); while (mine.me == 0); }

    private boolean heard() { return theirs != null && silence < QUIET; }
    /** The other projector has Woolly Owls open on its first page. */
    boolean there() { return heard() && (theirs.what == Wire.HERE || theirs.what == Wire.NO); }
    /** We are waiting to hear from them again. */
    boolean waiting() { return state == State.PLAYING && !g.gone && silence > QUIET && g.theirs() && g.phase != Owls.Phase.PASS; }
    boolean choice() { return g.phase == Owls.Phase.PEOPLE && state == State.APART && there(); }
    /** The most people the first page offers just now. */
    int most() { return g.phase == Owls.Phase.PEOPLE && (chosen || state != State.APART) ? 3 : Owls.MOST; }
    /** Which colours the first page shows. */
    int[] colours() { return most() == Owls.MOST ? new int[] {0, 1, 2, 3, 4, 5} : Owls.HOME[state == State.ASKED ? 1 : 0]; }

    void press(String k) {
        if (g.phase != Owls.Phase.PEOPLE) { g.press(k); if (g.phase == Owls.Phase.PEOPLE) { if (state == State.PLAYING) g.people = mine.people; state = State.APART; chosen = false; } return; }
        boolean a = k.equals("a");
        if (k.equals("left") || k.equals("right")) { g.people = Math.min(g.people, most()); if (state != State.ASKING && !(k.equals("right") && g.people >= most())) g.press(k); return; }
        switch (state) {
            case APART:
                if (k.equals("down") && choice()) chosen = true;
                else if (k.equals("up")) chosen = false;
                else if (a && !chosen) { notice = ""; g.press("a"); }
                else if (a && choice()) { g.people = Math.min(g.people, 3); do mine.game = seed != 0 ? seed : random.nextLong(); while (mine.game == 0); fresh(); state = State.ASKING; asking = 0; notice = ""; }
                break;
            case ASKING: if (a) stop(""); break;
            case ASKED:
                if (shown < 1) break;                      // a press meant for the page before
                if (k.equals("down")) { no = theirs.game; stop(""); }
                else if (a) play(theirs.game, theirs.people, g.people, 1);
                break;
            default:
        }
    }
    private void fresh() { mine.ball[0] = new Wire.Ball(); mine.ball[1] = new Wire.Ball(); mine.aiming = -1; }
    private void stop(String why) { state = State.APART; chosen = false; notice = why; asking = 0; }
    private void play(long game, int asked, int joined, int here) {
        this.here = here;
        fresh();
        mine.game = game;
        mine.people = here == 0 ? asked : joined;
        state = State.PLAYING; chosen = false; notice = "";
        g.begin(game, asked, joined, here);
        log.accept("two homes: playing, " + asked + " and " + joined + " people");
    }

    void step(float dt, int side) {
        silence += dt; asking += dt; shown += dt;
        if (post != null) {
            for (Wire w; (w = post.next()) != null; ) take(w);
            if (g.phase == Owls.Phase.PEOPLE) front(); else if (state == State.PLAYING) game(dt);
        }
        Owls.Phase before = g.phase; int n = g.number(), had = mine.ball[1].n;
        g.step(dt, side);
        if (state == State.PLAYING) after();
        if (post == null) return;
        sending += dt;
        boolean news = mine.ball[1].n != had || before != g.phase && g.phase == Owls.Phase.LOOK;
        if (news || sending > (state == State.APART ? .5f : .1f)) { sending = 0; send(); }
    }

    private void take(Wire w) {
        if (theirs == null || w.me != theirs.me) {
            if (state == State.PLAYING && silence < GIVE_UP && theirs != null) return;       // their page was opened again: this game is over for them, and the silence will end it
            if (w.you != mine.me) { mine.you = w.me; return; }                               // answer first, so an old message played back can't pretend to be them
        } else if (w.you != mine.me || w.count <= theirs.count) return;                      // late or repeated
        theirs = w; mine.you = w.me; silence = 0;
    }
    /** The first page: who is there, and who is asking. */
    private void front() {
        if (!heard()) { if (state != State.APART) stop(state == State.ASKING ? other + " is not answering" : ""); chosen = false; return; }
        switch (state) {
            case APART:
                if (!there()) chosen = false;
                if (theirs.what == Wire.ASK && theirs.game != no) { state = State.ASKED; shown = 0; chosen = false; notice = ""; g.people = Math.min(g.people, 3); }
                break;
            case ASKED: if (theirs.what != Wire.ASK) stop(""); break;
            case ASKING:
                if (theirs.what == Wire.PLAY && theirs.game == mine.game) play(mine.game, g.people, theirs.people, 0);
                else if (theirs.what == Wire.NO && theirs.game == mine.game) stop("Not just now");
                else if (theirs.what == Wire.BUSY || theirs.what == Wire.BYE) stop(other + " is not answering");
                else if (theirs.what == Wire.ASK && Long.compare(theirs.me, mine.me) > 0) { stop(""); state = State.ASKED; shown = 0; }     // both asked at once: one of them becomes the answer
                else if (asking > 60) stop("Nobody answered");
                break;
            default:
        }
    }
    /** What the other home did, before our own next step. */
    private void game(float dt) {
        if (g.gone || g.phase == Owls.Phase.END) return;
        boolean same = theirs != null && theirs.game == mine.game;
        int n = g.number();
        Wire.Ball b = null;
        if (same) for (Wire.Ball x : theirs.ball) if (x.n == n) b = x;
        if (g.theirs()) {
            if (g.phase == Owls.Phase.AIM) {
                if (b != null && g.since > .6f) { g.aim = b.aim; g.roll(b.speed); return; }
                if (same && theirs.aiming == n) g.aim += (theirs.aim - g.aim) * Math.min(1, dt * 12);
            } else if (g.phase == Owls.Phase.LOOK) {
                g.hold = b == null || b.mask < 0;          // wait to hear how it ended there
                if (!g.hold && (b.mask != g.awake() || !java.util.Arrays.equals(b.score, g.score))) { differed++; log.accept("two homes: ball " + n + " ended differently, put right"); g.correct(b.mask, b.score); }
            } else return;
        }
        // They have gone if they say so, or have been silent too long. A ball of theirs we already have was used above.
        boolean left = silence > GIVE_UP || heard() && theirs.what != Wire.ASK && !(same && theirs.what == Wire.PLAY);
        if (!left || b != null && g.theirs() && silence <= GIVE_UP) return;
        if (here == 1 && g.at == 0 && g.phase == Owls.Phase.AIM && heard()) { g.people(); g.people = Math.min(mine.people, 3); stop(other + " has stopped"); return; }     // they changed their mind as we joined
        log.accept("two homes: " + other + " has gone, finishing alone");
        g.alone();
    }
    /** What we did ourselves, to be sent. */
    private void after() {
        if (g.theirs() || g.gone) { mine.aiming = -1; return; }
        int n = g.number();
        mine.aiming = g.phase == Owls.Phase.AIM ? n : -1;
        mine.aim = g.aim;
        Wire.Ball b = mine.ball[1];
        if (g.phase == Owls.Phase.ROLL && b.n != n) { mine.ball[0] = b; b = mine.ball[1] = new Wire.Ball(); b.n = n; b.aim = g.aim; b.speed = g.speed; }
        if (g.phase == Owls.Phase.LOOK && b.n == n && b.mask < 0) { b.mask = g.awake(); System.arraycopy(g.score, 0, b.score, 0, b.score.length); }
    }
    private void send() {
        boolean front = g.phase == Owls.Phase.PEOPLE;
        mine.what = state == State.PLAYING && !g.gone ? Wire.PLAY : !front ? Wire.BUSY : state == State.ASKING ? Wire.ASK : no != 0 && theirs != null && theirs.game == no && theirs.what == Wire.ASK ? Wire.NO : Wire.HERE;
        if (front && state != State.PLAYING) mine.people = Math.min(3, g.people);
        long game = mine.game;
        if (mine.what == Wire.NO) mine.game = no;
        mine.count++;
        post.send(mine);
        mine.game = game;
    }
    /** The page is closing. */
    void close() {
        if (post == null) return;
        mine.what = Wire.BYE;
        for (int i = 0; i < 3; i++) { mine.count++; post.send(mine); }
        post.close();
    }

    /** Someone made up, for testing: asks (1) or joins (2), then plays. The arrow being held. */
    int pretend(int part) {
        if (g.phase == Owls.Phase.PEOPLE) {
            if (part == 1 && state == State.APART && g.since > 2 && choice()) press(chosen ? "a" : "down");
            if (part == 2 && state == State.ASKED && shown > 2) press("a");
            return 0;
        }
        if (g.phase == Owls.Phase.END) { if (g.since > 6) press("a"); return 0; }
        return g.pretend();
    }

    // ---- words ----
    String title() {
        if (waiting()) return "Waiting for " + other;
        if (g.phase == Owls.Phase.PEOPLE) { if (state == State.ASKING) return "Asking " + other; if (state == State.ASKED) return other + " wants to play"; }
        return g.title();
    }
    String hint() {
        if (g.phase != Owls.Phase.PEOPLE) return g.hint();
        switch (state) {
            case ASKING: return "Press A to stop asking";
            case ASKED: return "Left and right: how many of you\nA to join, down for not now";
            default: return chosen ? "Left and right: how many of you, then A" : !notice.isEmpty() && asking < 8 ? notice : g.hint();
        }
    }
}
