package ca.grandroid.lean;

import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Bundle;
import android.util.Log;
import android.view.KeyEvent;
import android.widget.FrameLayout;
import ca.grandroid.wii.Pads;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Ducks in a Row: ride a long calm wave by leaning on the Balance Board, or with left and right on any remote. --ei pretend 1 rides by itself, for the timed test in Stage.
 * While three feels are compared (RideView.TRIAL): 1, 2 and minus on a Wii Remote are A, B and C; up and down on the projector's remote go through them. --ei feel 2 starts with C.
 * Plus on a Wii Remote, or the third choice at the start, changes between seeing the owl and seeing through your own eyes; --ei own 1 starts with your own eyes.
 * dumpsys activity ca.grandroid.lean tells the last ride, until the game closes. */
public class RideActivity extends Stage {
    private final ConcurrentLinkedQueue<String> pressed = new ConcurrentLinkedQueue<>();      // from the screen to the drawing thread
    private Ride game;
    private RideView board;
    private BalanceView balance;
    private float dot = 9, line, front, wait;
    private boolean seen;
    private Sound notes;
    private Music music;
    private int caught;
    private String shown = "";
    private boolean left;
    private SharedPreferences kept;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        kept = getSharedPreferences("board", MODE_PRIVATE);      // what the empty board reads, and standing or sitting. Nothing about anybody's weight
        game = new Ride(new Balance(kept.getString("empty", "")), System.nanoTime());
        game.sit = kept.getBoolean("sit", false);
        game.side = game.sit ? 1 : 0;
        game.own = getIntent().getIntExtra("own", kept.getBoolean("own", false) ? 1 : 0) > 0;
        if (RideView.TRIAL) game.feel(getIntent().getIntExtra("feel", kept.getInt("gentle", Feel.USUAL)));
        notes = new Sound(false);
    }
    @Override protected void onResume() { super.onResume(); music = new Music(); music.start(); }
    @Override protected void onPause() {
        super.onPause();                                   // the drawing thread has stopped after this
        music.end();
        String empty = game.balance.save();
        SharedPreferences.Editor e = kept.edit().putBoolean("sit", game.sit).putInt("gentle", game.feel()).putBoolean("own", game.own);
        if (empty != null) e.putString("empty", empty);
        e.apply();
        pressed.clear();
        if (game.phase == Ride.Phase.RIDE) game.press("b");      // covered while riding: it waits
    }
    @Override protected void onDestroy() { notes.close(); super.onDestroy(); }
    @Override protected String name() { return "ride"; }
    @Override protected Shapes shapes() { return new SurfArt(); }
    @Override protected void over(FrameLayout f, int sw, int sh) { board = new RideView(this); f.addView(board);
        balance = new BalanceView(this);
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(sw * BalanceView.WIDE / 1280, sh * BalanceView.HIGH / 720); l.leftMargin = l.topMargin = sw * 40 / 1280;
        f.addView(balance, l); }
    @Override protected void tell(String a, String b) { board.tell(a, b); }

    private boolean feel(String k) {
        if (!RideView.TRIAL) return false;
        int n = k.equals("one") ? 0 : k.equals("two") ? 1 : k.equals("minus") ? 2 : k.equals("up") ? game.feel() + 1 : k.equals("down") ? game.feel() - 1 : -9;
        if (n == -9) return false;
        game.feel(n);
        return true;
    }
    @Override public void dump(String prefix, java.io.FileDescriptor fd, java.io.PrintWriter to, String[] args) { super.dump(prefix, fd, to, args); to.print(game.history()); }

    /** The board's corners, or null: no board, or it hasn't said anything yet. */
    private double[] corners() { if (pretend == 0) for (Pads.Pad p : wii.pads().all()) if (p.board && p.events > 0) return p.kg.clone(); return null; }

    @Override protected void frame(float dt) {
        float d = Math.min(dt, .05f);
        for (String k; (k = pressed.poll()) != null; ) if (k.equals("plus")) game.own = !game.own; else if (!feel(k) && pretend == 0) game.press(k);
        if (pretend > 0) game.pretend();
        game.step(d, corners());
        time += d * Math.max(.15, game.pace);              // the water runs with the ride, and idles while it waits
        if (caught != game.caught) { caught = game.caught; notes.play(caught * 2 % 5 + caught % 3); }
        music.loud = game.phase == Ride.Phase.RIDE ? 1 : .55f;
        if (game.leave) { if (!left) { left = true; runOnUiThread(this::onBackPressed); } game.leave = false; }
        ((SurfArt) art).picture(game, d);
        picture(dt);
        RideView.Now now = new RideView.Now(game);
        String s = now.toString();
        if (s.equals(shown)) return;
        shown = s;
        runOnUiThread(() -> board.show(now));
    }

    /** The balance picture, while riding on the board. At most thirty times a second, and only when something has moved. */
    private void picture(float dt) {
        boolean here = game.phase == Ride.Phase.RIDE && game.balance.on;
        wait -= dt;
        float x = (float) game.balance.dot(), y = (float) game.balance.front(), m = (float) game.balance.line();
        if (here == seen && (!here || wait > 0 || Math.abs(x - dot) + Math.abs(y - front) + Math.abs(m - line) < .006f)) return;
        seen = here; dot = x; front = y; line = m; wait = .03f;
        boolean own = game.own;
        runOnUiThread(() -> { balance.side(own, board.getWidth()); balance.show(here, x, y, m); });
    }

    /** Plays Tide round and round, softer while waiting. */
    private static final class Music extends Thread {
        private static short[] tide;                       // made once
        volatile float loud = .55f;
        private volatile boolean open = true;
        Music() { super("music"); }
        void end() { open = false; try { join(700); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
        @Override public void run() {
            synchronized (Music.class) { if (tide == null) tide = Tide.make(); }
            AudioTrack t = null;
            try {
                t = new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(Tide.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(Tide.RATE / 2).build();
                t.setVolume(0);
                t.play();
                float v = 0;
                for (int at = 0; open; at = (at + 1200) % Tide.LONG) {
                    v += (loud - v) * .04f;                // about a second
                    t.setVolume(v);
                    if (t.write(tide, at, 1200) < 0) break;
                }
                for (int i = 0; i < 10 && v > 0; i++) { t.setVolume(v *= .6f); sleep(12); }      // no click
            } catch (RuntimeException | InterruptedException e) { Log.w("Games", "music: " + e); }
            finally { if (t != null) t.release(); }
        }
    }

    @Override protected void wiiPress(String k) { if (k.equals("home")) super.wiiPress(k); else pressed.add(k.equals("two") && !RideView.TRIAL ? "a" : k); }
    @Override protected boolean remoteKey(KeyEvent e) {
        int c = e.getKeyCode();
        String k = c == KeyEvent.KEYCODE_DPAD_LEFT ? "left" : c == KeyEvent.KEYCODE_DPAD_RIGHT ? "right" : c == KeyEvent.KEYCODE_DPAD_UP ? "up" : c == KeyEvent.KEYCODE_DPAD_DOWN ? "down"
            : c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER || c == KeyEvent.KEYCODE_BUTTON_A ? "a" : null;
        if (k != null && e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && counts(k)) pressed.add(k);
        return k != null;
    }
}
