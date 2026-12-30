package ca.grandroid.lean;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.KeyEvent;
import ca.grandroid.wii.Idle;
import ca.grandroid.wii.Pads;
import java.io.InputStream;
import java.util.List;

/** The front page: pick a game with a Wii Remote, the board's button, or the projector's own remote. Back leads to the home screen. */
public class MainActivity extends Screen {
    private Front front;
    private long asked;
    private boolean known;
    @Override protected boolean batteries() { return true; }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Bitmap[] art = new Bitmap[5];
        for (int k = 0; k < 5; k++) try (InputStream i = getAssets().open(new String[] {"long-tails.jpg", "woolly-owls.jpg", "boots-and-feathers.jpg", "ducks-in-a-row.jpg", "follow-the-goose.jpg"}[k])) { art[k] = BitmapFactory.decodeStream(i); } catch (java.io.IOException e) { /* the page works without its picture */ }
        front = new Front(this, art);
        setContentView(front);
        front.select(getPreferences(MODE_PRIVATE).getInt("last", 0), false);
    }
    @Override protected boolean game() { return false; }
    @Override public void onBackPressed() { home(); }

    @Override protected void look(List<Pads.Pad> all, Idle idle, long now) {
        super.look(all, idle, now);
        int remotes = 0; boolean board = false;
        for (Pads.Pad p : all) if (p.board) board = true; else remotes++;
        String low = "";
        if (remotes() != null) for (ca.grandroid.wii.Remotes.One o : remotes()) if (low.isEmpty() && o.battery >= 0 && o.battery < ConnectView.LOW) low = names().name(o.id);
        if (now - asked > 2000) { asked = now; known = !wii.paired().isEmpty(); }
        List<ca.grandroid.wii.Remotes.One> on = remotes();
        int[] shells = new int[on == null ? 0 : on.size()];
        for (int i = 0; i < shells.length; i++) shells[shells.length - 1 - i] = ConnectView.SHELL[names().colour(on.get(i).id)];      // drawn from the right
        front.controllers(remotes, shells, board, known, low);
    }
    @Override protected void wiiPress(String k) {
        if (k.equals("left") || k.equals("right")) front.move(k.equals("left") ? -1 : 1);
        else if (k.equals("up") || k.equals("down")) front.up(k.equals("up"));
        else if (k.equals("a") || k.equals("two")) open();
        else if (k.equals("b") || k.equals("home")) onBackPressed();
    }
    @Override protected boolean remoteKey(KeyEvent e) {
        int c = e.getKeyCode();
        boolean side = c == KeyEvent.KEYCODE_DPAD_LEFT || c == KeyEvent.KEYCODE_DPAD_RIGHT, ok = c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER || c == KeyEvent.KEYCODE_BUTTON_A;
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && (side || ok) && counts(ok ? "a" : c == KeyEvent.KEYCODE_DPAD_LEFT ? "left" : "right")) { if (side) front.move(c == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1); else if (ok) open(); }
        boolean u = c == KeyEvent.KEYCODE_DPAD_UP, d = c == KeyEvent.KEYCODE_DPAD_DOWN;
        if ((u || d) && e.getAction() == KeyEvent.ACTION_DOWN) front.up(u);
        return side || ok || u || d;
    }
    private boolean opening;
    @Override protected void onResume() { super.onResume(); opening = false; front.up(false); }
    private void open() {
        if (opening) return;
        opening = true;
        if (front.up()) { startActivity(new Intent(this, ConnectActivity.class)); return; }
        getPreferences(MODE_PRIVATE).edit().putInt("last", front.selected()).apply();
        int n = front.selected();
        startActivity(n == 0 ? new Intent(this, KitesActivity.class) : n == 1 ? new Intent(this, OwlsActivity.class) : n == 2 ? new Intent(this, DanceActivity.class) : n == 3 ? new Intent(this, RideActivity.class) : new Intent(this, GooseActivity.class));
    }
}
