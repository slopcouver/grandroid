package ca.grandroid.sharing;

import android.app.Activity;
import android.app.Application;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.database.Cursor;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.android.ide.common.rendering.api.RenderSession;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Runs the real MessagesActivity with the real store, the real server and a phone that sends to it, presses the
 * keys of the remote, and takes pictures. Pretended: time, the player for songs and videos, and the YouTube app.
 */
public class ScreenTest {
    static final int L = KeyEvent.KEYCODE_DPAD_LEFT, U = KeyEvent.KEYCODE_DPAD_UP, R = KeyEvent.KEYCODE_DPAD_RIGHT, D = KeyEvent.KEYCODE_DPAD_DOWN,
            OK = KeyEvent.KEYCODE_DPAD_CENTER, BACK = KeyEvent.KEYCODE_BACK;
    static int n;
    static RenderSession s;
    static File out;
    static Tv tv;
    static FrameLayout root;
    static long time = 5_000_000;
    static boolean inside, youtube = true, slow;
    static final Queue<Runnable> posted = new ConcurrentLinkedQueue<>(), reads = new ConcurrentLinkedQueue<>();
    static final List<Intent> opened = new ArrayList<>();
    static final List<Fake> played = new ArrayList<>();

    static class Fake implements MessagesActivity.Player {
        final File file; final long from, since = time; final MessagesActivity.News news; boolean closed;
        Fake(File f, long from, MessagesActivity.News news) { file = f; this.from = from; this.news = news; played.add(this); }
        @Override public long at() { eq(false, closed); return from + time - since; }
        @Override public long length() { eq(false, closed); return 40_000; }
        @Override public void release() { eq(false, closed); closed = true; }
    }

    /** The real activity; only its links to the rest of the system are replaced. */
    static class Tv extends MessagesActivity {
        final Map<Runnable, Long> timers = new LinkedHashMap<>();
        final boolean only;
        boolean finished;
        Tv(boolean only) { this.only = only; }
        @Override boolean onlyNumbers() { return only; }
        @Override public void setContentView(View v) { root.removeAllViews(); root.addView(v); }
        @Override public android.content.res.Resources.Theme getTheme() { return root.getContext().getTheme(); }
        @Override Store store() { return ServerTest.store; }
        @Override Phones phones() { return ServerTest.phones; }
        @Override String address() { return "projector-maple.example.ts.net:8020"; }
        @Override boolean reachable() { return ServerTest.server.reachable(); }
        @Override void serve() { }
        void up() { onResume(); }
        @Override void after(Runnable r, long ms) { timers.remove(r); timers.put(r, time + ms); }
        @Override void cancel(Runnable r) { timers.remove(r); }
        @Override void read(Runnable r) { if (slow) reads.add(r); else r.run(); }
        @Override void back(Runnable r) { if (inside) r.run(); else posted.add(r); }
        @Override long now() { return time; }
        @Override public void finish() { finished = true; }
        @Override Player player(File f, SurfaceHolder where, long from, News news) throws IOException {
            eq(true, f.isFile());
            return new Fake(f, from, news);
        }
        @Override public void startActivity(Intent i) { if (!youtube) throw new ActivityNotFoundException(); opened.add(i); }
    }

    static void eq(Object want, Object got) { n++; if (!Objects.equals(want, got)) throw new AssertionError("want " + want + ", got " + got); }

    interface Step { void run() throws Exception; }
    static void ui(Step r) throws Exception {
        Throwable[] bad = new Throwable[1];
        s.execute(() -> {
            inside = true;
            try { r.run(); for (Runnable p; (p = posted.poll()) != null; ) p.run(); } catch (Throwable t) { bad[0] = t; }
            inside = false;
        });
        if (bad[0] != null) throw new Exception(bad[0]);
    }

    /** Time goes on, and what is due happens. */
    static void pass(long ms) throws Exception {
        ui(() -> {
            for (long end = time + ms; ; ) {
                Runnable next = null;
                for (var t : tv.timers.entrySet()) if (t.getValue() <= end && (next == null || t.getValue() < tv.timers.get(next))) next = t.getKey();
                if (next == null) { time = end; return; }
                time = Math.max(time, tv.timers.remove(next));
                next.run();
            }
        });
    }
    static KeyEvent at(int action, int k, int repeat) { return new KeyEvent(time, time, action, k, repeat); }
    static void quick(int k) throws Exception { ui(() -> { tv.dispatchKeyEvent(at(KeyEvent.ACTION_DOWN, k, 0)); tv.dispatchKeyEvent(at(KeyEvent.ACTION_UP, k, 0)); }); }
    /** Calmly: a second between two presses. */
    static void key(int... ks) throws Exception { for (int k : ks) { pass(1000); quick(k); } }

    static String says() { return String.join(" | ", tv.ui.says()); }
    static String lit() {
        List<String> on = new ArrayList<>();
        for (String x : tv.ui.says()) if (x.startsWith("[")) on.add(x.substring(1, x.length() - 1));
        eq(1, on.size());
        return on.get(0);
    }
    static void has(String t) { n++; if (!says().contains(t)) throw new AssertionError("no \"" + t + "\" in " + says()); }

    static void shot(String name) throws Exception {
        eq(false, says().toLowerCase(Locale.ROOT).contains("family"));              // they are just photos
        s.execute(() -> {
            View top = root;
            for (; top.getParent() instanceof View; top = (View) top.getParent()) top.forceLayout();
            again(top);
            top.measure(View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY));
            top.layout(0, 0, 1280, 720);
        });
        Render.save(s, new File(out, "tv-" + name + ".png"));
        whole(tv.ui);
    }
    static void again(View v) { v.forceLayout(); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) again(((ViewGroup) v).getChildAt(i)); }
    /** Every text fits in its box, and is at least 30 high. */
    static void whole(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof SurfaceView) continue;
            if (v instanceof ViewGroup) { whole((ViewGroup) v); continue; }
            if (!(v instanceof TextView) || v.getVisibility() != View.VISIBLE) continue;
            TextView t = (TextView) v;
            n++;
            if (t.getText().length() > 0 && t.getTextSize() < 30) throw new AssertionError("small: " + t.getText());
            if (t.getLayout() == null || t.getMaxLines() < 100 && t.getEllipsize() != null) continue;
            if (t.getLayout().getHeight() > t.getHeight()) throw new AssertionError("does not fit: " + t.getText() + " " + t.getTextSize());
        }
    }
    static View pane() { for (int i = 0; i < tv.ui.getChildCount(); i++) if (tv.ui.getChildAt(i).getClass().getSimpleName().equals("Pane")) return tv.ui.getChildAt(i); return null; }
    static float noteSize(String start) { for (int i = 0; i < tv.ui.getChildCount(); i++) { View v = tv.ui.getChildAt(i); if (v instanceof TextView && ((TextView) v).getText().toString().startsWith(start)) return ((TextView) v).getTextSize(); } return 0; }

    static void set(Object o, String f, Object v) throws Exception { Field x = Activity.class.getDeclaredField(f); x.setAccessible(true); x.set(o, v); }
    static void start(boolean only) throws Exception {
        ui(() -> {
            tv = new Tv(only);
            var attach = android.content.ContextWrapper.class.getDeclaredMethod("attachBaseContext", Context.class);
            attach.setAccessible(true);
            attach.invoke(tv, root.getContext());
            set(tv, "mApplication", new Application());
            set(tv, "mActivityInfo", new ActivityInfo());
            set(tv, "mComponent", new android.content.ComponentName("ca.grandroid.sharing", "ca.grandroid.sharing.MessagesActivity"));
            Field f = Activity.class.getDeclaredField("mFragments");
            f.setAccessible(true);
            ((android.app.FragmentController) f.get(tv)).attachHost(null);
            tv.onCreate(null);
            tv.onStart(); tv.up();
        });
    }
    static void leave() throws Exception { ui(() -> { tv.onPause(); tv.onStop(); }); eq(0, tv.timers.size()); }
    static void come() throws Exception { ui(() -> { tv.onStart(); tv.up(); }); }
    static void home() throws Exception { leave(); ui(() -> tv.onNewIntent(new Intent())); come(); }

    static byte[] scene(int w, int h) throws Exception { return ServerTest.photo(w, h); }
    static byte[] photo(java.awt.image.BufferedImage i) throws Exception { var b = new java.io.ByteArrayOutputStream(); javax.imageio.ImageIO.write(i, "jpg", b); return b.toByteArray(); }
    static final Map<String, Object> SONG = Json.map("kind", "song", "size", 5000L, "seconds", 40, "name", "Evening on the lake"), FILM = Json.map("kind", "video", "size", 5000L, "seconds", 40);
    static byte[] song() { return ServerTest.some(5000, "ID3"); }
    static byte[] film() { return ServerTest.some(5000, "\0\0\0\30ftypisom"); }
    static String send(String note, List<byte[]> photos, Map<String, Object> play, byte[]... files) throws Exception { String id = ServerTest.send(note, photos, play, files); ui(() -> { }); return id; }
    static void remove(String id) throws Exception { eq(204, ServerTest.delete("/api/messages/" + id).status); ui(() -> { }); }
    static void connect(String name) throws Exception {
        String was = ServerTest.key;
        ServerTest.key = null;
        ServerTest.key = (String) ServerTest.post("/api/pair", Json.map("code", ServerTest.phones.code().digits, "name", name, "device", "iPhone")).json().get("key");
        if (was != null) ServerTest.key = was;
        ui(() -> { });
    }

    public static void main(String[] a) {
        try { run(a); } catch (Throwable t) { t.printStackTrace(); System.exit(1); }
        System.out.println("tv: " + n + " checks");
        System.exit(0);
    }

    static void run(String[] a) throws Exception {
        out = new File(a[1]);
        ServerTest.root = new File(a[2]);
        ServerTest.root.mkdirs();
        ServerTest.open();
        s = Render.open(a[0]);
        root = (FrameLayout) s.getRootViews().get(0).getViewObject();

        // ---------------------------------------------------------------- the first time: numbers for a phone
        start(false);
        String code = ServerTest.phones.code().digits;
        has(code.substring(0, 3) + " " + code.substring(3)); has("projector-maple.example.ts.net:8020");
        shot("01-numbers");
        key(OK, L, U); has("Connect a phone");
        ServerTest.ticks.addAndGet(Phones.CODE); pass(1000);                       // new ones by themselves
        eq(false, says().contains(code.substring(0, 3) + " " + code.substring(3)));
        ServerTest.key = null;
        for (int i = 0; i < 5; i++) ServerTest.pair(ServerTest.not(ServerTest.phones.code().digits == null ? "0" : ServerTest.phones.code().digits));
        pass(1000); has("Too many tries. Wait 15 minutes."); shot("02-locked");
        ServerTest.ticks.addAndGet(Phones.LOCK); pass(1000); has("They work once");
        connect("Sam");
        has("Connected | Sam can send messages now."); shot("03-connected");
        pass(3000); has("No messages yet"); shot("04-empty");
        key(OK, U, D); has("No messages yet");
        key(BACK); eq(true, tv.finished);

        // ---------------------------------------------------------------- something comes while the list is up
        tv.finished = false;
        String cake = send("I baked this one myself. It was gone in ten minutes.", List.of(scene(800, 600)), null);
        has("I baked this one"); has(", New]"); eq(LIST(), tv.screen);
        ServerTest.clock.addAndGet(5 * ServerTest.DAY);
        String snow = send("Good morning! It is snowing here, and very quiet. I hope you have a lovely, slow day.", List.of(), null);
        ServerTest.clock.addAndGet(2 * ServerTest.DAY);
        String film = send("He would not give the ball back!", List.of(), Json.map("kind", "video", "size", 5000L, "seconds", 40, "still", (long) scene(960, 540).length), scene(960, 540), film());
        ServerTest.clock.addAndGet(ServerTest.DAY);
        String song = send("Here is the song I was telling you about.", List.of(scene(800, 600)), SONG, song());
        String roses = send("The yellow roses are out at last. These are for you. \uD83C\uDF3C", List.of(scene(1600, 1200), scene(900, 1200), scene(1200, 1200)), null);
        eq(cake, tv.id);                                                            // the chosen one stays the chosen one
        eq(true, lit().contains("I baked this one"));

        // ---------------------------------------------------------------- opened from the home screen: the newest new one
        home();
        eq(roses, tv.id); eq("Thumbs up", lit()); has("From Sam | Today, 10:41 PM | The yellow roses"); has("Next, 4 new");
        shot("05-photos");
        pass(2900); eq(5, ServerTest.store.unread()); pass(200); eq(4, ServerTest.store.unread());     // three seconds: seen
        pass(4000); shot("06-photo-fades"); pass(2000); shot("06-second-photo");
        // Three quick ones on a new screen never answer.
        home(); eq(song, tv.id);
        for (int i = 0; i < 3; i++) { pass(300); quick(OK); }
        pass(100); eq(MESSAGE(), tv.screen); eq(false, ServerTest.store.get(song).thumb); eq(0, played.size()); eq("Play", lit());
        // A held key counts once, and one that began in another app not at all.
        home(); pass(1000);
        ui(() -> tv.dispatchKeyEvent(at(KeyEvent.ACTION_UP, OK, 0))); eq(false, ServerTest.store.get(song).thumb);
        ui(() -> { tv.dispatchKeyEvent(at(KeyEvent.ACTION_DOWN, R, 0)); for (int i = 1; i < 9; i++) tv.dispatchKeyEvent(at(KeyEvent.ACTION_DOWN, R, i)); }); eq(true, lit().startsWith("Next")); key(R); eq(true, lit().startsWith("Next")); key(L, L); eq("Thumbs up", lit()); key(L); eq("Thumbs up", lit()); key(U, D); eq("Thumbs up", lit());

        // ---------------------------------------------------------------- a song
        has("Song: Evening on the lake"); key(R); shot("07-song"); eq("Play", lit());
        key(OK); eq("Stop", lit()); has("Playing: Evening on the lake"); eq(1, played.size());
        pass(10_000); shot("08-song-playing");
        String later = send("Another one", List.of(), null);
        eq(false, played.get(0).closed); eq("Stop", lit()); has("Next, 4 new");      // it only counts
        key(L, OK);                                                                 // thumbs up: the song goes on
        eq(MESSAGE(), tv.screen); eq(false, played.get(0).closed); eq(true, ServerTest.store.get(song).thumb); has("Thumbs up sent"); eq(true, lit().startsWith("Next"));
        key(L); eq("Stop", lit()); key(L); eq("Stop", lit()); key(OK); eq(true, played.get(0).closed); eq("Play", lit()); has("Song: Evening");
        pass(1000); key(OK); eq(true, played.get(1).from > 10_000);                             // it goes on where it was
        ui(() -> played.get(1).news.ended()); eq("Play", lit()); eq(true, played.get(1).closed);
        quick(OK); key(OK); eq(2, played.size()); key(OK); eq(3, played.size()); eq(0L, played.get(2).from);    // Stop turned to Play under the thumb: not counted
        leave(); eq(true, played.get(2).closed); come();                            // another app in front: quiet
        remove(later);

        // ---------------------------------------------------------------- a video
        home(); eq(film, tv.id); eq("Play", lit()); shot("09-video"); eq(false, ServerTest.store.get(film).played);
        key(OK); eq(FILM(), tv.screen); eq(true, ServerTest.store.get(film).seen);
        SurfaceView v = (SurfaceView) tv.ui.getChildAt(0);
        ui(() -> tv.begin(ServerTest.store.get(film), v)); Fake f = played.get(3); eq(ServerTest.store.get(film).play.file, f.file);
        ui(() -> f.news.size(720, 1280)); pass(1000); eq("", says()); key(OK); shot("10-video-plays");
        eq(405, v.getLayoutParams().width); eq(720, v.getLayoutParams().height);
        eq("Stop", lit()); pass(5000); eq("", says());
        String during = send("While it plays", List.of(), null); eq(FILM(), tv.screen); eq("", says());     // nothing happens
        key(OK); eq("Stop", lit()); eq(FILM(), tv.screen); quick(OK); eq(FILM(), tv.screen); pass(5100); key(L); eq("Stop", lit());
        key(OK); eq(MESSAGE(), tv.screen); eq(film, tv.id); eq(true, f.closed); eq("Thumbs up", lit()); shot("09-video-after"); pass(1000); quick(OK); eq(MESSAGE(), tv.screen); eq(false, ServerTest.store.get(film).thumb); pass(1000);
        key(R, OK); ui(() -> tv.begin(ServerTest.store.get(film), (SurfaceView) tv.ui.getChildAt(0))); eq(true, played.get(4).from > 8000); key(BACK); eq(MESSAGE(), tv.screen);
        key(R, OK); ui(() -> { tv.begin(ServerTest.store.get(film), (SurfaceView) tv.ui.getChildAt(0)); played.get(5).news.failed(); }); has("This video did not play"); shot("11-did-not-play"); pass(2700); eq(film, tv.id);
        pass(1000); key(OK); has("Thumbs up sent | Sam will see it."); shot("12-thumb-sent");
        for (int k : new int[] {OK, BACK, R}) { pass(700); quick(k); } eq(SAID(), tv.screen); eq(false, tv.finished); pass(600); eq(during, tv.id);      // then the next new one
        // OK pressed on "sent" and let go on the next message: not an answer.
        key(OK); pass(2500); ui(() -> tv.dispatchKeyEvent(at(KeyEvent.ACTION_DOWN, OK, 0))); pass(200); eq(snow, tv.id); ui(() -> tv.dispatchKeyEvent(at(KeyEvent.ACTION_UP, OK, 0))); eq(MESSAGE(), tv.screen);
        eq(false, ServerTest.store.get(snow).thumb); has(Words.when(ServerTest.store.get(snow).sentAt, ServerTest.clock.get())); pass(3000); shot("13-note-only");
        key(R, OK); eq(cake, tv.id); pass(3100);
        key(R, OK); eq(LIST(), tv.screen); has("No more new messages"); shot("14-list");

        // ---------------------------------------------------------------- the list
        eq(true, lit().startsWith("Sam, Today")); has(" more below");
        key(D, D, D); shot("15-list-lower"); for (int i = 0; i < 9; i++) key(D); eq(true, lit().contains("I baked")); eq(false, says().contains("more below")); shot("16-list-end");
        key(U); eq(true, lit().contains("Good morning")); key(OK); eq(snow, tv.id); key(R, OK); eq(cake, tv.id); key(R, OK); eq(LIST(), tv.screen); eq(true, lit().contains("I baked"));   // older and older
        key(U, U); String on = tv.id; send("New while the list is up", List.of(), null); eq(on, tv.id); has("1 new"); key(U, U, U); has("New while the list is up, New"); key(D, D, D); eq(on, tv.id);
        key(OK); eq(on, tv.id); key(BACK); eq(LIST(), tv.screen); eq(on, tv.id);
        // Removed from afar while it is open.
        key(OK); remove(on); eq(LIST(), tv.screen);
        key(BACK); eq(true, tv.finished);

        // ---------------------------------------------------------------- YouTube
        String tune = send("A fiddle tune for a rainy day.", List.of(), Json.map("kind", "youtube", "url", "https://youtu.be/dQw4w9WgXcQ"));
        home(); eq(tune, tv.id); eq("Play", lit()); shot("17-youtube"); key(OK); key(OK); eq(1, opened.size());      // slowly twice: opened once
        Intent i = opened.get(0);
        eq("https://www.youtube.com/watch?v=dQw4w9WgXcQ", i.getDataString()); eq("app.smarttube.fdroid", i.getPackage()); eq(Intent.ACTION_VIEW, i.getAction());
        leave(); come(); eq(tune, tv.id); eq("Thumbs up", lit());                    // Back from there: the same message
        key(R, OK); home(); eq(false, tune.equals(tv.id));                           // the Home key, and Messages again: afresh
        home(); String top = tv.id; key(BACK); for (int k = 0; k < 9; k++) key(U); eq(tune, tv.id); key(OK); eq(MESSAGE(), tv.screen); key(R, OK); leave();
        ui(() -> { tv.onStart(); tv.onNewIntent(new Intent()); tv.up(); }); eq(top, tv.id);          // the same, when Android calls in the other order
        ui(() -> { tv.onPause(); tv.onNewIntent(new Intent()); tv.up(); }); eq(top, tv.id); eq(MESSAGE(), tv.screen);
        for (String id : ids()) if (!id.equals(tune)) remove(id);
        youtube = false; home(); eq(LIST(), tv.screen); key(OK); eq("Thumbs up", lit()); key(R, OK); has("YouTube did not open"); shot("18-youtube-missing"); pass(2700); eq(tune, tv.id); youtube = true;
        remove(tune); has("No messages yet");

        // ---------------------------------------------------------------- notes and photos of every shape
        String longest = "It snowed all night and the whole street is white. The children made a very large snowman with a carrot, two old buttons and my best scarf. We think of you and we will call on Sunday afternoon. Love!!";
        eq(true, Words.letters(longest) > 190);
        Object[][] shapes = {{"19-long-wide", 1920, 1080, longest}, {"20-long-upright", 1080, 1920, longest}, {"21-long-alone", 0, 0, longest}, {"22-no-note", 1600, 1200, ""}, {"23-panorama", 1920, 500, "The whole bay"},
                {"24-short-alone", 0, 0, "Hello \u2764\uFE0F\uD83D\uDC4B\uD83C\uDFFD"}, {"25-long-word", 1200, 900, "Congratulations Extraordinarily"}, {"26-tiny", 90, 60, "Tiny"}, {"27-many-lines", 1600, 900, "One\nTwo\n\nThree\nFour"}};
        for (Object[] x : shapes) {
            String id = send((String) x[3], (int) x[1] == 0 ? List.of() : List.of(scene((int) x[1], (int) x[2])), null);
            home(); eq(id, tv.id); shot((String) x[0]);
            String note = (String) x[3];
            if (!note.isEmpty()) { float z = noteSize(note.substring(0, Math.min(8, note.length()))); System.out.println("    " + x[0] + ": note " + z + ", photo " + (pane() == null ? "none" : pane().getWidth() + "x" + pane().getHeight())); eq(true, z >= 36); }
            remove(id);
        }
        String w = send("W".repeat(200), List.of(scene(1920, 1080)), null); home(); shot("28-wide-letters"); remove(w);
        // A name of 20 wide letters, a song without a photo, a photo that is gone.
        eq(204, ServerTest.post("/api/me", Json.map("name", "WWWWWWWWWWWWWWWWWWWW")).status);
        String gone = send("", List.of(scene(500, 400)), SONG, song()), bare = send("Only a song", List.of(), SONG, song());
        home(); eq(bare, tv.id); shot("29-song-alone");
        ServerTest.store.get(gone).photos.get(0).delete(); ServerTest.store.get(gone).play.file.delete(); key(R, R, OK); eq(gone, tv.id); eq(false, says().contains("Play")); shot("30-files-gone");
        eq(204, ServerTest.post("/api/me", Json.map("name", "Sam")).status);
        remove(gone); remove(bare);

        // ---------------------------------------------------------------- the clock is wrong; a slow picture; many
        long now = ServerTest.clock.get();
        String clock = send("Hello", List.of(), null); ServerTest.clock.set(1000); home(); eq(clock, tv.id); eq(false, says().contains("19")); shot("31-clock-wrong"); ServerTest.clock.set(now + 5000); remove(clock);
        String one = send("one", List.of(scene(700, 500)), null), two = send("two", List.of(), null);
        slow = true; home(); key(R, OK); eq(one, tv.id); int waiting = reads.size(); key(BACK); eq(true, waiting > 0);
        for (Runnable r; (r = reads.poll()) != null; ) { Runnable q = r; ui(q::run); }                  // it comes too late, and is not shown on another screen
        slow = false; eq(LIST(), tv.screen); remove(one); remove(two);

        hands();
        anything();
        provider();

        // ---------------------------------------------------------------- numbers from afar, while a phone is connected
        leave();
        start(true); has("Connect a phone"); String c = ServerTest.phones.code().digits; has(c.substring(0, 3));
        connect("Alex"); has("Alex can send messages now."); pass(2700); eq(true, tv.finished);
        leave(); start(true); eq(false, c.equals(ServerTest.phones.code().digits)); key(BACK); eq(true, tv.finished); leave();
    }

    /** What slow hands, and bad luck, do. */
    static void hands() throws Exception {
        // OK pressed twice, slowly, on Play: the video goes on. Only an OK that sees Stop stops it.
        String film = send("Look", List.of(), FILM, film());
        home(); eq(film, tv.id); key(OK); eq(FILM(), tv.screen);
        ui(() -> tv.begin(ServerTest.store.get(film), (SurfaceView) tv.ui.getChildAt(0)));
        eq("", says()); key(OK); eq(FILM(), tv.screen); eq("Stop", lit()); key(OK); eq(MESSAGE(), tv.screen);
        remove(film);
        // Play first, until it was played; also when it is opened again. Photos and notes: the thumb.
        for (Map<String, Object> what : List.of(SONG, FILM, Json.map("kind", "youtube", "url", "https://youtu.be/dQw4w9WgXcQ"))) {
            boolean file = !what.get("kind").equals("youtube");
            String id = send("Play me", List.of(), what, !file ? new byte[0][] : new byte[][] {what == SONG ? song() : film()});
            home(); eq("Play", lit()); key(BACK, OK); eq("Play", lit());
            int before = played.size(), links = opened.size();
            pass(1000); quick(OK); pass(1200); quick(OK); pass(1200);               // OK, and once more, slowly
            if (what == SONG) { eq("Stop", lit()); eq(false, played.get(before).closed); }
            else if (what == FILM) { eq(FILM(), tv.screen); has("Stop"); } else { eq(links + 1, opened.size()); leave(); come(); }
            eq(false, ServerTest.store.get(id).thumb);
            if (file) { pass(2000); key(BACK); if (tv.screen == LIST()) key(OK); }
            eq(id, tv.id); eq("Thumbs up", lit());
            home(); if (tv.screen == LIST()) key(OK); eq(id, tv.id); eq("Thumbs up", lit());
            remove(id);
        }
        String sing = send("Stop me", List.of(), SONG, song());
        home(); key(OK); pass(3000); quick(OK); eq("Thumbs up", lit()); pass(1000); quick(OK); eq(false, ServerTest.store.get(sing).thumb);     // Stop, slowly twice: no answer
        pass(2000); quick(OK); eq(true, ServerTest.store.get(sing).thumb);
        pass(3000); remove(sing);
        for (List<byte[]> l : List.of(List.<byte[]>of(), List.of(scene(300, 200)))) { String id = send("Hello", l, null); home(); eq("Thumbs up", lit()); remove(id); }
        // Another app has our port: everything can be read, and the numbers do not pretend.
        String read = send("Read me", List.of(), null);
        ServerTest.server.stop();
        try (java.net.ServerSocket other = new java.net.ServerSocket(ServerTest.port, 5, java.net.InetAddress.getByName("127.0.0.1"))) {
            ServerTest.server.start(); eq(false, ServerTest.server.reachable());
            home(); eq(read, tv.id); key(OK); has("Thumbs up sent"); pass(2700); eq(LIST(), tv.screen); leave();
            start(true); has("No phone can connect just now."); has("It tries again by itself."); eq(false, says().contains("8020")); shot("32-port-taken");
        }
        ServerTest.server.look(); pass(1000); has("8020"); has("They work once"); leave();
        start(false); remove(read);
        // Removed from afar at the very moment a key is pressed: the key comes first, the news after it.
        for (int[] ks : new int[][] {{OK}, {R}, {R, OK}, {BACK}}) {
            String id = send("Gone", List.of(), SONG, song());
            home(); eq(id, tv.id); pass(1000);
            for (int i = 0; i + 1 < ks.length; i++) key(ks[i]);
            pass(1000); ServerTest.store.remove(id); quick(ks[ks.length - 1]);
            eq(LIST(), tv.screen); has("No messages yet");
        }
        String id = send("Gone", List.of(), SONG, song());
        home(); key(OK); eq("Stop", lit()); ServerTest.store.remove(id); leave(); come(); eq(LIST(), tv.screen);
        // The last phone was removed: the messages can still be read, behind the numbers.
        String kept = send("Still here", List.of(), null);
        String phone = ServerTest.phones.all().get(0).id, key = ServerTest.key;
        ServerTest.phones.remove(phone);
        home(); has("Connect a phone"); tv.finished = false; key(BACK); eq(false, tv.finished); eq(LIST(), tv.screen); has("Still here"); key(BACK); eq(true, tv.finished);
        tv.finished = false; ServerTest.key = null; home(); connect("Sam"); pass(2700); eq(kept, tv.id);
        remove(kept);
    }

    /** Any keys at any time, held or not, while messages come and go: it never falls over, and never plays two things. */
    static void anything() throws Exception {
        java.util.Random r = new java.util.Random(7);
        int[] all = {OK, OK, OK, L, R, U, D, BACK};
        tv.finished = false;
        for (int i = 0; i < 6000; i++) {
            int what = r.nextInt(60), k = all[r.nextInt(all.length)];
            if (what < 40) {
                ui(() -> tv.dispatchKeyEvent(at(KeyEvent.ACTION_DOWN, k, 0)));
                if (r.nextInt(4) == 0) for (int j = 1; j < 5; j++) { pass(50); int q = j; ui(() -> tv.dispatchKeyEvent(at(KeyEvent.ACTION_DOWN, k, q))); }
                pass(r.nextInt(3) == 0 ? 900 : 120);
                ui(() -> tv.dispatchKeyEvent(at(KeyEvent.ACTION_UP, k, 0)));
            } else if (what < 48) pass(r.nextInt(8000));
            else if (what < 52) {
                int kind = r.nextInt(5);
                String note = "n" + i;
                if (kind == 0) send(note, List.of(), null); else if (kind == 1) send(note, List.of(scene(200, 150), scene(150, 200)), null); else if (kind == 2) send(note, List.of(), SONG, song());
                else if (kind == 3) send(note, List.of(), FILM, film()); else send(note, List.of(), Json.map("kind", "youtube", "url", "https://youtu.be/dQw4w9WgXcQ"));
            } else if (what < 55) { List<String> l = ids(); if (!l.isEmpty()) { ServerTest.store.remove(l.get(r.nextInt(l.size()))); if (r.nextBoolean()) quick(k); } }
            else if (what == 55) { leave(); come(); } else if (what == 56) home();
            else if (tv.screen == FILM() && tv.id != null && ServerTest.store.get(tv.id) != null) ui(() -> { if (played.isEmpty() || played.get(played.size() - 1).closed) tv.begin(ServerTest.store.get(tv.id), (SurfaceView) tv.ui.getChildAt(0)); });
            else if (!played.isEmpty() && !played.get(played.size() - 1).closed) { Fake f = played.get(played.size() - 1); if (r.nextBoolean()) ui(() -> f.news.ended()); else ui(() -> f.news.failed()); }
            if (tv.finished) { tv.finished = false; home(); }
            int playing = 0;
            for (Fake f : played) if (!f.closed) playing++;
            if (playing > 1 || tv.timers.size() > 8) throw new AssertionError(playing + " play, " + tv.timers.size() + " timers");
            n++;
        }
        for (String id : ids()) remove(id);
        home();
        has("No messages yet");
    }

    static List<String> ids() { List<String> l = new ArrayList<>(); for (Message m : ServerTest.store.all()) l.add(m.id); return l; }
    static int LIST() { return MessagesActivity.LIST; }
    static int MESSAGE() { return MessagesActivity.MESSAGE; }
    static int SAID() { return MessagesActivity.SAID; }
    static int FILM() { return MessagesActivity.FILM; }

    /** What the home screen reads. */
    static void provider() throws Exception {
        boolean[] ours = {true};
        NewProvider p = new NewProvider() { @Override Store store() { return ServerTest.store; } @Override boolean ours() { return ours[0]; } };
        Cursor c = p.query(App.NEW, null, null, null, null);
        eq(1, c.getCount()); c.moveToFirst();
        eq(0, c.getInt(c.getColumnIndexOrThrow("count"))); eq(true, c.isNull(1) && c.isNull(2) && c.isNull(3)); eq(0L, c.getLong(4));
        String old = send("", List.of(scene(800, 600), scene(800, 600)), null);
        c = p.query(App.NEW, null, null, null, null); c.moveToFirst();
        eq(1, c.getInt(0)); eq("Sam", c.getString(1)); eq("2 photos", c.getString(2)); eq("content://ca.grandroid.sharing/picture/" + old, c.getString(3)); eq(ServerTest.store.get(old).sentAt, c.getLong(4));
        for (int i = 0; i < 119; i++) ServerTest.send("n" + i, List.of(), null);
        c = p.query(App.NEW, null, null, null, null); c.moveToFirst();
        eq(120, c.getInt(0)); eq("n118", c.getString(2)); eq(null, c.getString(3));
        eq(null, p.query(android.net.Uri.parse("content://ca.grandroid.sharing/other"), null, null, null, null));
        for (String bad : new String[] {"/picture/x", "/picture/../phones.json", "/new"}) {
            try { p.openFile(android.net.Uri.parse("content://ca.grandroid.sharing" + bad), "r"); throw new AssertionError(bad); } catch (java.io.FileNotFoundException e) { n++; }
        }
        ours[0] = false;
        try { p.query(App.NEW, null, null, null, null); throw new AssertionError(); } catch (SecurityException e) { n++; }
        try { p.openFile(android.net.Uri.parse("content://ca.grandroid.sharing/picture/" + old), "r"); throw new AssertionError(); } catch (SecurityException e) { n++; }
        for (String id : ids()) ServerTest.store.remove(id);
        ui(() -> { });
    }
}
