package ca.grandroid.lean;

import android.os.Bundle;
import android.view.KeyEvent;
import android.widget.FrameLayout;
import ca.grandroid.wii.Pads;
import java.io.File;
import java.util.Collections;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Woolly Owls: roll a ball of wool and wake the owls. Hold A, swing and let go (Hand.java), or just press. One remote, passed round; any Wii Remote or the projector's own remote works.
 * The timed test and the look are in Stage. --ei pretend 4 plays by itself with four people.
 * For two homes, on one projector --ei pretend 2 --es with ask, and on the other --ei pretend 2 --es with join.
 * The link between homes exists only while this page is in front (Link.java). Home.java says what to put on each projector.
 */
public class OwlsActivity extends Stage {
    private final Owls game = new Owls(System.nanoTime());
    private final ConcurrentLinkedQueue<String> pressed = new ConcurrentLinkedQueue<>();      // from the screen to the drawing thread
    private volatile int held;                             // the projector's own remote: -1 left, 1 right
    private final Hand hand = new Hand(this::keep);
    private int beats;
    private Board board;
    private Home home;                                     // null when no other home is set up
    private Together together;
    private int part;                                      // for the pretend players: 1 asks, 2 joins
    private Sound sound;
    private String shown = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        game.pretendPeople = Math.max(1, pretend);
        String w = getIntent().getStringExtra("with");
        part = pretend == 0 ? 0 : "ask".equals(w) ? 1 : "join".equals(w) ? 2 : 0;
        if (part > 0) game.people = Math.min(3, pretend);
        // Put on this projector by hand: in the app's shared folder, or where adb can write on projectors that keep adb out of it.
        home = Home.find(new File(getFilesDir(), "two-homes.txt"), this::say, new File(getExternalFilesDir(null), "two-homes.txt"), new File("/data/local/tmp/two-homes.txt"));
        Zeros.load(this, hand.zeros);
    }
    @Override protected void onResume() {
        sound = new Sound(true);
        Link link = null;
        if (home != null) try { link = new Link(home, this::say); } catch (java.io.IOException e) { say("two homes: " + e.getMessage()); }
        game.alone();                                      // if this page was covered during a game for two, the other home has gone on
        together = new Together(game, link, home == null ? "" : home.other, this::say);
        super.onResume();
    }
    @Override protected void onPause() { super.onPause(); Zeros.save(this, hand.zeros); together.close(); sound.close(); held = 0; pressed.clear(); }
    @Override protected String name() { return "owls"; }
    @Override protected Shapes shapes() { return new OwlArt(); }
    @Override protected void over(FrameLayout f, int sw, int sh) { board = new Board(this); f.addView(board); }
    @Override protected void tell(String a, String b) { board.tell(a, b); }

    @Override protected void frame(float dt) {
        int side = held;
        for (Pads.Pad p : wii.pads().all()) if (!p.board) side += (p.down("right") ? 1 : 0) - (p.down("left") ? 1 : 0);
        for (String k; (k = pressed.poll()) != null; ) {
            if (k.startsWith("wii ")) { k = k.substring(4); if (k.equals("b")) k = "a"; if (k.equals("a") && game.phase == Owls.Phase.AIM) continue; }      // the hand sees to those
            if (pretend == 0) together.press(k);
        }
        hand.step(game, pretend == 0 ? wii.pads().all() : Collections.emptyList(), dt);
        together.step(dt, part > 0 ? together.pretend(part) : pretend > 0 ? game.pretend() : Integer.signum(side));
        for (int n : game.hoots) sound.play(n);
        // A soft beat to swing along with, for a while. Nobody has to keep to it.
        int b = (int) (game.carry / Owls.BEAT);
        if (b > beats && b <= 12) sound.tick();
        beats = b;
        ((OwlArt) art).picture(game, dt);
        time = game.time;
        Board.Now now = new Board.Now(together, hand.feels);
        String s = now.toString();
        if (s.equals(shown)) return;
        shown = s;
        runOnUiThread(() -> board.show(now));
    }

    /** Written away from the drawing thread, so no picture waits for it. */
    private void keep(String s) {
        say("swing: " + s.replaceAll(" \\|.*", ""));
        File f = new File(getFilesDir(), "swings.txt");
        new Thread(() -> { try { Swings.keep(f, s); } catch (java.io.IOException e) { say("swings: " + e); } }, "swings").start();
    }
    @Override protected void wiiPress(String k) { if (k.equals("home")) super.wiiPress(k); else pressed.add("wii " + k); }
    @Override protected boolean remoteKey(KeyEvent e) {
        int c = e.getKeyCode(), side = c == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : c == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
        boolean ok = c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER || c == KeyEvent.KEYCODE_BUTTON_A, down = e.getAction() == KeyEvent.ACTION_DOWN;
        int turn = c == KeyEvent.KEYCODE_DPAD_UP ? -1 : c == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
        if (side == 0 && turn == 0 && !ok) return false;
        String k = ok ? "a" : turn < 0 ? "up" : turn > 0 ? "down" : side < 0 ? "left" : "right";
        if (down && e.getRepeatCount() == 0 && counts(k)) pressed.add(k);
        if (side != 0) { if (down) held = side; else if (held == side) held = 0; }
        return true;
    }
}
