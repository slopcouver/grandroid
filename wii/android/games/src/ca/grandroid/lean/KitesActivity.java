package ca.grandroid.lean;

import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import ca.grandroid.wii.Pads;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Long Tails in 3D. Played with Wii Remotes, and the projector's own remote can fly one kite too.
 * Steering: --es steer place | wide | speed   and then + and - on the remote switch between the three while playing.
 * The timed test and the look are in Stage.
 */
public class KitesActivity extends Stage {
    private final TextView[] number = new TextView[4];
    private TextView big, small;
    private Hold hold;
    private boolean trying;                                // someone is comparing the kinds of steering
    private volatile int remotes;
    private final Kites game = new Kites(System.nanoTime());
    private Sound sound;
    private volatile int keys;                             // the projector's own remote: left 1, right 2, up 4, down 8, OK 16
    private volatile boolean used;
    private String shown = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String s = getIntent().getStringExtra("steer");
        trying = s != null;
        if (trying) try { game.how = Steer.How.valueOf(s.toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException e) { say("no steering called " + s); }
        // Each remote's own zero, learned in earlier games.
        Zeros.load(this, game.zeros);
    }
    @Override protected String name() { return "kites"; }
    @Override protected Shapes shapes() { return new Art(); }
    @Override protected void tell(String a, String b) { big.setText(a); small.setText(b); }
    @Override protected void frame(float dt) {
        game.step(dt, input());
        for (Kites.Catch c : game.caught) sound.play(c.hue + c.slot % 2 * 6);
        ((Art) art).picture(game, dt);
        time = game.time;
        words();
    }
    @Override protected void over(FrameLayout f, int sw, int sh) {
        big = words(f, sh * .075f, 0xffffffff, 0, (int) (sh * .07f), sw);
        small = words(f, sh * .046f, 0xffffffff, 0, (int) (sh * .17f), sw);
        hold = new Hold(this);
        hold.setVisibility(View.GONE);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams((int) (sh * .5f), (int) (sh * .5f * 150 / 400));
        p.leftMargin = (int) (sw / 2f - sh * .25f); p.topMargin = (int) (sh * .5f);
        f.addView(hold, p);
        for (int i = 0; i < 4; i++) number[i] = words(f, sh * .07f, 0xffffffff, (int) (sw * (260 + i * 253) / 1280f - sw * .1f), (int) (sh * .895f), (int) (sw * .2f));
    }
    @Override protected void onResume() { sound = new Sound(false); super.onResume(); }
    @Override protected void onPause() {
        super.onPause();                                   // the drawing thread has stopped after this
        Zeros.save(this, game.zeros);
        sound.close();
        keys = 0;
    }

    @Override protected void wiiPress(String k) {
        if (trying && (k.equals("plus") || k.equals("minus"))) { Steer.How[] h = Steer.How.values(); game.how = h[(game.how.ordinal() + (k.equals("plus") ? 1 : 2)) % 3]; say("steering " + game.how); }
        else super.wiiPress(k);
    }
    @Override protected boolean remoteKey(KeyEvent e) {
        int c = e.getKeyCode(), k = c == KeyEvent.KEYCODE_DPAD_LEFT ? 1 : c == KeyEvent.KEYCODE_DPAD_RIGHT ? 2 : c == KeyEvent.KEYCODE_DPAD_UP ? 4 : c == KeyEvent.KEYCODE_DPAD_DOWN ? 8
            : c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER ? 16 : 0;
        if (k == 0) return false;
        if (e.getAction() == KeyEvent.ACTION_DOWN) { keys |= k; used = true; } else keys &= ~k;
        return true;
    }

    private List<Kites.In> input() {
        if (pretend > 0) return game.pretend(Math.min(4, pretend));
        List<Kites.In> all = new ArrayList<>();
        for (Pads.Pad p : wii.pads().all()) {
            if (p.board) continue;
            Kites.In i = new Kites.In(p.id);
            i.a = p.down("a"); i.left = p.down("left"); i.right = p.down("right"); i.up = p.down("up"); i.down = p.down("down");
            i.tilt = p.tilt == null ? null : p.tilt.clone();
            all.add(i);
        }
        remotes = all.size();
        if (used) { int k = keys; Kites.In i = new Kites.In(-1); i.left = (k & 1) > 0; i.right = (k & 2) > 0; i.up = (k & 4) > 0; i.down = (k & 8) > 0; i.a = (k & 16) > 0; all.add(i); }
        return all;
    }

    private void words() {
        String a = "", b = "";
        StringBuilder n = new StringBuilder();
        boolean none = game.players.isEmpty();
        if (game.phase == Kites.Phase.JOIN) { a = none ? "Long Tails" : "Hold it like this"; b = none ? "Press A on your remote" : remotes > game.players.size() ? "Press A to join, or when everyone is in" : "Press A when everyone is in"; }
        else if (game.phase == Kites.Phase.FLY) a = game.left > Kites.ROUND - 5 ? "Tilt gently to fly" : "";
        else { a = "Together: " + game.total + " bows"; b = game.wait <= 0 ? "Press A to fly again" : ""; }
        if (trying && a.isEmpty()) b = new String[] {"Steering 1: the kite follows your hand", "Steering 2: the same, bigger movements", "Steering 3: your hand sets the speed"}[game.how.ordinal()];
        String[] of = {"", "", "", ""};
        final boolean show = game.phase == Kites.Phase.JOIN && !none;
        for (Kites.Player p : game.players) of[p.slot] = "" + (game.phase == Kites.Phase.JOIN ? p.slot + 1 : p.count);
        String all = n.append(a).append('|').append(b).append('|').append(String.join("|", of)).toString();
        if (all.equals(shown)) return;
        shown = all;
        final String fa = a, fb = b;
        runOnUiThread(() -> { if (tested && minutes > 0) return; set(big, fa); set(small, fb); hold.setVisibility(show ? View.VISIBLE : View.GONE); for (int i = 0; i < 4; i++) set(number[i], of[i]); });
    }
    private static void set(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }
}
