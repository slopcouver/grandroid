package ca.grandroid.lean;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import ca.grandroid.wii.Idle;
import ca.grandroid.wii.Names;
import ca.grandroid.wii.Once;
import ca.grandroid.wii.Pads;
import ca.grandroid.wii.Press;
import ca.grandroid.wii.Remotes;
import ca.grandroid.wii.Wii;
import java.util.List;

/**
 * What the front page and every game share: the controllers, the way back, and going home after ten minutes with nobody there.
 * Back, on the projector's remote or Home on a Wii Remote: game -> front page -> the projector's home screen.
 */
abstract class Screen extends Activity {
    protected Wii wii;
    private Press press;
    private Idle idle;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::tick;
    private static final Once once = new Once();           // shared by every page, so a second press can't land on the next one
    static boolean counts(String key) { return once.counts(key, SystemClock.elapsedRealtime()); }

    /** The page of games stays behind a game; a game closes as soon as it is covered, so none is ever left running. */
    protected boolean game() { return true; }
    /** A timed test run: nobody is there on purpose. */
    protected boolean testing() { return false; }
    protected void wiiPress(String key) { if (key.equals("home")) onBackPressed(); }
    /** The projector's own remote, or any other keys. True if used. */
    protected boolean remoteKey(KeyEvent e) { return false; }
    protected void look(List<Pads.Pad> all, Idle idle, long now) { idle.look(all, now); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        wii = new Wii(this, s -> Log.i("Games", s));
        colours(getIntent());
    }
    /** --ef grade 5 (1 to 6) on any page sets how strong the colours are, and it stays set on this projector. --ef grade 0 goes back to the usual. */
    private void colours(Intent i) {
        android.content.SharedPreferences p = getSharedPreferences("curve", MODE_PRIVATE);
        Object o = i == null || i.getExtras() == null ? null : i.getExtras().get("grade");
        if (o instanceof Number) { float n = ((Number) o).floatValue(); if (n > 0) p.edit().putFloat("grade", Grade.limit(n)).apply(); else p.edit().remove("grade").apply(); }
        Grade.number = Grade.limit(p.getFloat("grade", Grade.USUAL));
        if (o != null) Log.i("Games", "colours: grade " + Grade.number);
    }
    /** The front page is kept, so a new number arrives here. */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); float was = Grade.number; colours(i); if (was != Grade.number) recreate(); }
    @Override protected void onResume() {
        super.onResume();
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        press = new Press();
        idle = new Idle(SystemClock.elapsedRealtime());
        wii.start();
        watch = new Watch();
        watch.start();
        main.post(tick);
    }
    @Override protected void onPause() { main.removeCallbacks(tick); watch.interrupt(); wii.stop(); super.onPause(); }
    @Override protected void onStop() { super.onStop(); if (game()) finish(); }

    // ---- which remote is which ----
    private static Names names;                            // one for the whole app
    private static boolean second;                         // the other projector's remotes show one light, ours two
    private volatile List<Remotes.One> remotes;
    private Watch watch;
    /** The front page and the Connect page show batteries. A game never asks: the answer can take a moment. */
    protected boolean batteries() { return false; }
    /** The remotes that are on, in the order they connected; null until the first look. */
    protected List<Remotes.One> remotes() { return remotes; }
    /** Look at once: a remote has just come. */
    protected void lookAgain() { if (watch != null) synchronized (watch) { watch.notify(); } }
    protected Names names() {
        synchronized (Screen.class) {
            if (names == null) {
                Home h = Home.find(new java.io.File(getFilesDir(), "two-homes.txt"), s -> Log.i("Games", s), new java.io.File(getExternalFilesDir(null), "two-homes.txt"), new java.io.File("/data/local/tmp/two-homes.txt"));
                second = h != null && h.name.compareToIgnoreCase(h.other) < 0;           // Maple comes after Birch, so Maple's show one light
                names = new Names(h != null, getSharedPreferences("remotes", MODE_PRIVATE).getString("colours", ""));
            }
            return names;
        }
    }
    protected int lights(int id) { return Remotes.lights(names().number(id), second); }
    protected void keepNames() { getSharedPreferences("remotes", MODE_PRIVATE).edit().putString("colours", names().save()).apply(); }
    /** Numbers each remote as it comes and sets its lights, which start at light 1 every time it connects. Off the drawing thread. */
    private final class Watch extends Thread {
        Watch() { super("remotes"); setDaemon(true); }
        @Override public void run() {
            java.util.Map<Integer, Integer> full = new java.util.HashMap<>();
            long asked = 0;
            String trouble = "";
            while (!isInterrupted()) {
                try {
                    java.io.File sys = new java.io.File("/sys");
                    long now = SystemClock.elapsedRealtime();
                    List<Remotes.One> l = Remotes.look(sys, false);
                    boolean all = true;
                    for (Remotes.One o : l) { if (names().number(o.id) == 0 && names().see(o.id, wii.paired())) { keepNames(); Log.i("Games", names().name(o.id) + " is new here"); } all &= full.containsKey(o.id); }
                    if (batteries() && (!all || now - asked > 60000)) { remotes = remotes == null ? l : remotes; l = Remotes.look(sys, true); asked = now; for (Remotes.One o : l) full.put(o.id, o.battery); }
                    for (Remotes.One o : l) if (full.containsKey(o.id)) o.battery = full.get(o.id);
                    remotes = l;
                    for (Remotes.One o : l) try { Remotes.light(o, lights(o.id)); } catch (java.io.IOException e) { if (!trouble.equals(e.toString())) Log.w("Games", "lights: " + (trouble = e.toString())); }
                } catch (RuntimeException e) { Log.w("Games", "remotes: " + e); }
                try { synchronized (this) { wait(1000); } } catch (InterruptedException e) { return; }
            }
        }
    }

    private void tick() {
        main.postDelayed(tick, 40);
        List<Pads.Pad> all = wii.pads().all();
        long now = SystemClock.elapsedRealtime();
        look(all, idle, now);
        for (String k : press.look(all)) { if (isFinishing()) return; if (counts(k)) wiiPress(k); }
        if (testing()) idle.touch(now);
        if (!idle.over(now) || isFinishing()) return;
        Log.i("Games", "Nobody here for ten minutes: going home");
        wii.rest();
        home();
    }
    protected void home() {
        try { startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (android.content.ActivityNotFoundException e) { Log.w("Games", "no home screen: " + e); }
        finishAffinity();
    }
    @Override public void onBackPressed() {
        if (isFinishing()) return;
        if (isTaskRoot()) startActivity(new Intent(this, MainActivity.class));      // the game was opened directly
        finish();
    }

    /** For adb: the last 20 swings. */
    @Override public void dump(String prefix, java.io.FileDescriptor fd, java.io.PrintWriter to, String[] args) { super.dump(prefix, fd, to, args); Swings.print(new java.io.File(getFilesDir(), "swings.txt"), to); }
    private boolean back = true;
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (idle != null) idle.touch(SystemClock.elapsedRealtime());
        if (e.getKeyCode() == KeyEvent.KEYCODE_BACK && e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) back = counts("back");
        if (e.getKeyCode() == KeyEvent.KEYCODE_BACK && !back) return true;
        return wii.key(e) || remoteKey(e) || super.dispatchKeyEvent(e);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { return wii.motion(e) || super.dispatchGenericMotionEvent(e); }
}
