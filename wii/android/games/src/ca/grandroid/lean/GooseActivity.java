package ca.grandroid.lean;

import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Bundle;
import android.util.Log;
import android.view.KeyEvent;
import android.widget.FrameLayout;
import ca.grandroid.wii.Idle;
import ca.grandroid.wii.Pads;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Follow the Goose: copy a goose's wings and feet to a song. A Wii Remote in one hand and its Nunchuk or a second remote in the other, and the Balance Board if it is there.
 * While the song plays, the buttons under somebody's fingers do nothing: plus, minus, and anything on the projector's own remote pause it.
 * How late the sound is comes from the dance's sound check. --ei pretend 1 plays by itself, for the timed test in Stage.
 * dumpsys activity ca.grandroid.lean tells the last song, until the game closes. Nothing about it is kept.
 */
public class GooseActivity extends Stage {
    private final ConcurrentLinkedQueue<String> pressed = new ConcurrentLinkedQueue<>();      // from the screen to the drawing thread
    private final ExecutorService maker = Executors.newSingleThreadExecutor();
    private Future<Song> song;
    private Song.Player player;
    private Goose game;
    private GooseView board;
    private Band band;
    private AudioTrack honk, happy;
    private int runs, honks, cheers, late;
    private String out = "", shown = "", heardBy = "-";
    private boolean exact;
    private boolean left;
    private SharedPreferences kept;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        kept = getSharedPreferences("board", MODE_PRIVATE);      // what the empty board reads, and standing or sitting. Nothing about anybody's weight
        game = new Goose(new Balance(kept.getString("empty", "")));
        game.sit = kept.getBoolean("sit", false);
        game.honks = getPreferences(MODE_PRIVATE).getBoolean("honks", true); game.only = getPreferences(MODE_PRIVATE).getBoolean("only", true);
        game.pretending = pretend > 0;
        song = maker.submit(Song::new);
        maker.shutdown();
        honk = track(Honk.one()); happy = track(Honk.happy());
    }
    private static AudioTrack track(short[] s) {
        try {
            AudioTrack t = new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(Honk.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(s.length * 2).build();
            t.write(s, 0, s.length);
            return t;
        } catch (RuntimeException e) { Log.w("Games", "no honk: " + e); return null; }
    }
    private static void play(AudioTrack t) { if (t != null) try { t.stop(); t.reloadStaticData(); t.play(); } catch (IllegalStateException e) { Log.w("Games", "honk: " + e); } }

    @Override protected void onPause() {
        super.onPause();                                   // the drawing thread has stopped after this
        quiet();
        String empty = game.balance.save();
        SharedPreferences.Editor e = kept.edit().putBoolean("sit", game.sit);
        if (empty != null) e.putString("empty", empty);
        e.apply();
        getPreferences(MODE_PRIVATE).edit().putBoolean("honks", game.honks).putBoolean("only", game.only).apply();
        pressed.clear();
        if (game.phase == Goose.Phase.SONG) game.press("stop");      // covered while playing: it waits
    }
    @Override protected void onDestroy() { maker.shutdownNow(); if (honk != null) honk.release(); if (happy != null) happy.release(); super.onDestroy(); }
    private void quiet() { if (band != null) { band.close(); band = null; } player = null; }
    @Override protected String name() { return "goose"; }
    @Override protected Shapes shapes() { return new GooseArt(); }
    @Override protected void over(FrameLayout f, int sw, int sh) { board = new GooseView(this); f.addView(board); }
    @Override protected void tell(String a, String b) { board.tell(a, b); }
    @Override public void dump(String prefix, java.io.FileDescriptor fd, java.io.PrintWriter to, String[] args) { super.dump(prefix, fd, to, args); if (game != null) { to.print(game.history()); to.println("sound by " + (out.isEmpty() ? heardBy : out) + ", set to " + late + " ms, exact times " + (exact ? "yes" : "no")); } }
    /** Nobody presses anything while playing, so playing counts as being here. */
    @Override protected void look(List<Pads.Pad> all, Idle idle, long now) { super.look(all, idle, now); if (game.phase == Goose.Phase.SONG) idle.touch(now); }

    /** Everything that can be in a hand. */
    private List<Hands.Sense> hands() {
        List<Hands.Sense> s = new ArrayList<>();
        for (Pads.Pad p : wii.pads().all()) { int[] t = p.tilt; if (!p.board && t != null) s.add(new Hands.Sense(p.id, t[0] / 100.0, t[1] / 100.0, t[2] / 100.0)); }
        for (Map.Entry<Integer, double[]> n : wii.nunchuks().entrySet()) { double[] t = n.getValue(); s.add(new Hands.Sense(Hands.NUNCHUK - n.getKey(), t[0], t[1], t[2])); }
        return s;
    }
    /** The board's corners, or null: no board, or it hasn't said anything yet. */
    private double[] corners() { for (Pads.Pad p : wii.pads().all()) if (p.board && p.events > 0) return p.kg.clone(); return null; }

    private void listen() {
        if (band == null || !out.isEmpty() || (out = band.out()).isEmpty()) return;
        heardBy = out; late = getSharedPreferences("sound", MODE_PRIVATE).getInt(out, 0);
        say("sound goes out by " + out + ", " + late + " ms late" + (band.exact() ? "" : ", no exact times yet"));
    }

    @Override protected void frame(float dt) {
        time += dt;
        for (String k; (k = pressed.poll()) != null; ) if (pretend == 0) game.press(k);
        if (game.leave) { if (!left) { left = true; runOnUiThread(this::onBackPressed); } game.leave = false; }
        if (game.phase != Goose.Phase.SONG || runs != game.runs) if (band != null) { quiet(); out = ""; }
        if (game.phase == Goose.Phase.SONG && band == null) {
            runs = game.runs; honks = game.honk; cheers = game.cheer;
            try { player = song.get().new Player(game.begin(), game.end()); band = new Band(player, Song.BPM); }
            catch (InterruptedException | java.util.concurrent.ExecutionException e) { say("the song: " + e); game.press("stop"); }
        }
        listen();
        if (band != null && band.exact()) exact = true;
        game.step(band == null ? Double.NEGATIVE_INFINITY : band.beats(late) + game.begin(), Math.min(dt, .05f), hands(), corners());
        if (player != null) { player.band = game.band(); player.accent = game.accent; }
        if (honks != game.honk) { honks = game.honk; play(honk); }
        if (cheers != game.cheer) { cheers = game.cheer; if (game.honks) play(happy); }
        ((GooseArt) art).picture(game, Math.min(dt, .05f));
        GooseView.Now now = new GooseView.Now(game);
        String s = now.toString();
        if (s.equals(shown)) return;
        shown = s;
        runOnUiThread(() -> board.show(now));
    }

    @Override protected void wiiPress(String k) {
        if (k.equals("home")) { super.wiiPress(k); return; }
        pressed.add(k.equals("plus") || k.equals("minus") ? "stop" : k.equals("two") ? "a" : k);
    }
    @Override protected boolean remoteKey(KeyEvent e) {
        int c = e.getKeyCode();
        String k = c == KeyEvent.KEYCODE_DPAD_LEFT ? "left" : c == KeyEvent.KEYCODE_DPAD_RIGHT ? "right" : c == KeyEvent.KEYCODE_DPAD_UP ? "up" : c == KeyEvent.KEYCODE_DPAD_DOWN ? "down"
            : c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER || c == KeyEvent.KEYCODE_BUTTON_A ? "a" : null;
        if (k != null && e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && counts(k)) pressed.add(game.phase == Goose.Phase.SONG ? "stop" : k);
        return k != null;
    }
}
