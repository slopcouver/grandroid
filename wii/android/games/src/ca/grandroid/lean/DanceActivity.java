package ca.grandroid.lean;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.KeyEvent;
import android.widget.FrameLayout;
import ca.grandroid.wii.Idle;
import ca.grandroid.wii.Pads;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Boots and Feathers: a line dance to follow. Any remote chooses and pauses; nobody has to hold one while dancing.
 * Sound check, not shown anywhere in the app: --es check sound   A white square and a tap together, once a second. Left and right move the picture by 10
 * milliseconds, up and down by 50. It is kept on this projector, apart for each way the sound goes out (speaker, bluetooth, hdmi, wire).
 * --ei late 120 sets it straight away, for the way the sound goes out now. --ei pretend 1 dances by itself, for the timed test in Stage.
 */
public class DanceActivity extends Stage {
    private static final int FAR = 600;
    private final Dance game = new Dance();
    private final ConcurrentLinkedQueue<String> pressed = new ConcurrentLinkedQueue<>();      // from the screen to the drawing thread
    private final ExecutorService maker = Executors.newSingleThreadExecutor();
    private final Future<Tune>[] tunes = tunes();
    private DanceView board;
    private Band band;
    private int runs, late, set = Integer.MIN_VALUE;
    private String out = "", shown = "";
    private boolean check, left;
    private SharedPreferences kept;

    @SuppressWarnings("unchecked") private Future<Tune>[] tunes() { return new Future[3]; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        check = "sound".equals(getIntent().getStringExtra("check"));
        set = getIntent().getIntExtra("late", set);
        kept = getSharedPreferences("sound", MODE_PRIVATE);
        SharedPreferences p = getPreferences(MODE_PRIVATE);
        game.speed = p.getInt("speed", 0) == 1 ? 1 : 0;
        game.sit = p.getBoolean("sit", false);
        int[] bpm = {Dance.SPEED[game.speed], Dance.LEARN, Dance.SPEED[1 - game.speed]};         // the likeliest first
        for (int i = 0; i < 3; i++) { int n = bpm[i]; tunes[place(n)] = maker.submit(() -> new Tune(n)); }
        maker.shutdown();
    }
    private static int place(int bpm) { return bpm == Dance.LEARN ? 2 : bpm == Dance.SPEED[1] ? 1 : 0; }
    @Override protected void onPause() {
        super.onPause();                                   // the drawing thread has stopped after this
        quiet();
        getPreferences(MODE_PRIVATE).edit().putInt("speed", game.speed).putBoolean("sit", game.sit).apply();
        pressed.clear();
        if (game.run != null && !check) game.press("b");   // covered while dancing: it waits
    }
    @Override protected void onDestroy() { maker.shutdownNow(); super.onDestroy(); }
    private void quiet() { if (band != null) { band.close(); band = null; } }
    @Override protected String name() { return "dance"; }
    @Override protected Shapes shapes() { return new DanceArt(); }
    @Override protected void over(FrameLayout f, int sw, int sh) { board = new DanceView(this); f.addView(board); }
    @Override protected void tell(String a, String b) { board.tell(a, b); }
    /** Nobody presses anything while dancing, so dancing counts as being here. */
    @Override protected void look(List<Pads.Pad> all, Idle idle, long now) { super.look(all, idle, now); if (game.run != null && !check) idle.touch(now); }

    /** The band for this run. Waits if the tune is still being made, which only happens right after opening. */
    private Band play(Dance.Run r) {
        try { return new Band(r, tunes[place(r.bpm)].get()); } catch (InterruptedException | java.util.concurrent.ExecutionException e) { say("the tune: " + e); game.press("b"); return null; }
    }
    /** How late the sound is on this projector, the way it goes out now. */
    private void listen() {
        if (band == null || !out.isEmpty() || (out = band.out()).isEmpty()) return;
        if (set != Integer.MIN_VALUE) { keep(set); set = Integer.MIN_VALUE; } else late = kept.getInt(out, 0);
        say("sound goes out by " + out + ", " + late + " ms late" + (band.exact() ? "" : ", no exact times yet"));
    }
    private void keep(int ms) { late = Math.max(-FAR, Math.min(FAR, ms)); if (!out.isEmpty()) kept.edit().putInt(out, late).apply(); }

    @Override protected void frame(float dt) {
        time += dt;
        if (check) { check(); return; }
        for (String k; (k = pressed.poll()) != null; ) if (pretend == 0) game.press(k);
        if (pretend > 0) game.pretend();
        if (game.leave) { if (!left) { left = true; runOnUiThread(this::onBackPressed); } game.leave = false; }
        if (runs != game.runs || game.run == null) { if (band != null) { quiet(); out = ""; } }
        if (game.run != null && band == null) { runs = game.runs; band = play(game.run); }
        listen();
        if (band != null) game.step(band.beats(late));
        ((DanceArt) art).picture(game, Math.min(dt, .05f));
        DanceView.Now now = new DanceView.Now(game);
        String s = now.toString();
        if (s.equals(shown)) return;
        shown = s;
        runOnUiThread(() -> board.show(now));
    }

    // ---- the sound check: the same sound, clock and picture as the dance ----
    private void check() {
        for (String k; (k = pressed.poll()) != null; ) { int by = k.equals("left") ? -10 : k.equals("right") ? 10 : k.equals("up") ? 50 : k.equals("down") ? -50 : 0; if (by != 0) keep(late + by); }
        if (band == null) { int[] beats = new int[600]; java.util.Arrays.fill(beats, -Dance.IN); band = play(new Dance.Run(beats, 60, false)); out = ""; }
        listen();
        double b = band == null ? -1 : band.beats(late);
        ((DanceArt) art).check(b >= 0 && b - Math.floor(b) < .1);
        if (b > 599.5) quiet();
        String s = out.isEmpty() ? "" : out + " " + late;
        if (s.equals(shown)) return;
        shown = s;
        String big = late == 0 ? "Sound: 0" : "Sound: " + Math.abs(late) + (late > 0 ? " ms late" : " ms early"), small = out + "     left, right: 10     up, down: 50";
        runOnUiThread(() -> board.tell(big, small));
    }

    @Override protected void wiiPress(String k) { if (k.equals("home")) super.wiiPress(k); else pressed.add(k.equals("two") ? "a" : k); }      // any other button only pauses
    @Override protected boolean remoteKey(KeyEvent e) {
        int c = e.getKeyCode();
        String k = c == KeyEvent.KEYCODE_DPAD_LEFT ? "left" : c == KeyEvent.KEYCODE_DPAD_RIGHT ? "right" : c == KeyEvent.KEYCODE_DPAD_UP ? "up" : c == KeyEvent.KEYCODE_DPAD_DOWN ? "down"
            : c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER || c == KeyEvent.KEYCODE_BUTTON_A ? "a" : null;
        if (k != null && e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && counts(k)) pressed.add(k);
        return k != null;
    }
}
