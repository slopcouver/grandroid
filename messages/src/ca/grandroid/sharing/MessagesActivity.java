package ca.grandroid.sharing;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Messages on the projector, with only the arrows, OK and Back. The newest new message opens
 * first; Thumbs up, Play and Next are always in the same places. What a press does is decided here, how it
 * looks in Screens, and which presses count in Hands.
 */
public class MessagesActivity extends Activity {
    static final int NUMBERS = 0, LIST = 1, MESSAGE = 2, SAID = 3, FILM = 4;
    static final long SEEN = 3_000, SAY = 2_600, TURN = 7_000, STRIP = 5_000, TICK = 500, SECOND = 1_000, CLOCK = 20_000;
    /** OK does nothing for so long after Play, and after a song or video is over: a second, slow press must do no harm. */
    static final long BEGUN = 3_000, OVER = 1_500;
    static final String YOUTUBE = "app.smarttube.fdroid";

    /** Something that plays, as this screen sees it. */
    interface Player {
        long at();
        long length();      // 0: not known
        void release();
    }
    interface News {
        void size(int w, int h);
        void ended();
        void failed();
    }

    Screens ui;
    int screen = -1;
    String id;                          // the message that is open
    int on;                             // the chosen button
    private boolean fresh;              // going through the new ones; else through all, to older ones
    private boolean end;                // the new ones are over
    private boolean away;               // the YouTube app is in front, because of us
    private boolean stripOn, started;
    private boolean coming;             // shown again, but not in front yet
    private int row, photo, opened;     // opened: counts the screens, so that a late picture is not shown on another one
    private Set<String> known = new HashSet<>();    // the phones there were when the numbers came up
    private String six;
    private Runnable then;              // after "sent"
    private Player player;
    private final Set<String> shown = new HashSet<>();
    private final Map<String, Long> places = new HashMap<>();   // where a song or video was stopped
    private final Map<String, Bitmap> smalls = new LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) { return size() > 24; }
    };
    private final Hands hands = new Hands();
    private final Runnable changed = () -> back(this::changed), seen = this::seen, over = this::over, turn = this::turn,
            hide = () -> strip(false), tick = this::tick, second = this::numbers, clock = this::clock;
    private Handler handler;
    private ExecutorService reader;

    // ------------------------------------------------------------ links to the rest of the system; the checks replace these

    Store store() { return ((App) getApplication()).store; }
    Phones phones() { return ((App) getApplication()).phones; }
    String address() { return ((App) getApplication()).server.address(); }
    boolean reachable() { return ((App) getApplication()).server.reachable(); }
    void serve() { App.serve(getApplicationContext()); }
    void after(Runnable r, long ms) { handler.removeCallbacks(r); handler.postDelayed(r, ms); }
    void cancel(Runnable r) { handler.removeCallbacks(r); }
    void read(Runnable r) { reader.execute(r); }
    void back(Runnable r) { runOnUiThread(r); }
    long now() { return SystemClock.uptimeMillis(); }

    Player player(File f, SurfaceHolder where, long from, News news) throws IOException {
        MediaPlayer p = new MediaPlayer();
        boolean[] ready = {false};
        try {
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(where == null ? AudioAttributes.CONTENT_TYPE_MUSIC : AudioAttributes.CONTENT_TYPE_MOVIE).build());
            p.setOnPreparedListener(x -> { ready[0] = true; if (from > 0) x.seekTo((int) from); x.start(); });
            p.setOnVideoSizeChangedListener((x, w, h) -> news.size(w, h));
            p.setOnErrorListener((x, what, more) -> { news.failed(); return true; });
            p.setOnCompletionListener(x -> news.ended());
            p.setDataSource(f.getPath());
            if (where != null) p.setDisplay(where);
            p.prepareAsync();
        } catch (IOException | RuntimeException e) { p.release(); throw e; }
        return new Player() {
            @Override public long at() { try { return ready[0] ? p.getCurrentPosition() : from; } catch (IllegalStateException e) { return 0; } }
            @Override public long length() { try { return p.isPlaying() ? Math.max(0, p.getDuration()) : 0; } catch (IllegalStateException e) { return 0; } }
            @Override public void release() { p.release(); }
        };
    }

    /** Only the numbers for a phone, and then this closes. */
    boolean onlyNumbers() { return false; }

    // ------------------------------------------------------------ coming and going

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        handler = new Handler(Looper.getMainLooper());
        reader = Executors.newSingleThreadExecutor(r -> Store.daemon(r, "messages-pictures"));
        ui = new Screens(this, getResources().getDisplayMetrics().widthPixels);
        ui.clock = this::now;
        setContentView(ui);
        if (onlyNumbers()) phones().fresh();
        serve();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        away = false;
        if (onlyNumbers()) phones().fresh();
        // Android calls this before or after onStart. If it was up already nothing jumps, except from the list.
        if (started && (coming || screen == LIST)) first();
    }

    @Override protected void onStart() {
        super.onStart();
        started = coming = true;
        store().watch(changed);
        phones().watch(changed);
        boolean was = away;
        away = false;
        if (was && store().get(id) != null) open(id, fresh, false); else first();
    }

    @Override protected void onResume() {
        super.onResume();
        coming = false;
    }

    @Override protected void onPause() {
        super.onPause();
        if (screen == FILM) open(id, fresh, false); else if (player != null) { silence(); buttons(); }
    }

    @Override protected void onStop() {
        super.onStop();
        started = false;
        store().unwatch(changed);
        phones().unwatch(changed);
        leave();
        ui.clear();
        smalls.clear();
        screen = -1;
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        reader.shutdown();
    }

    /** The numbers if no phone is connected; else the newest new message; else the list. */
    private void first() {
        shown.clear();
        if (onlyNumbers() || phones().all().isEmpty()) {
            known.clear();
            for (Phones.Phone p : phones().all()) known.add(p.id);
            six = null;
            go(NUMBERS);
            numbers();
            return;
        }
        Message m = newest();
        if (m != null) open(m.id, true, true); else list(0, false);
    }

    /** The newest new one that was not on the screen yet. */
    private Message newest() {
        for (Message m : store().all()) if (!m.seen && !shown.contains(m.id)) return m;
        return null;
    }

    private int left() {
        int n = 0;
        for (Message m : store().all()) if (!m.seen && !shown.contains(m.id)) n++;
        return n;
    }

    /** Leaves this screen: nothing plays or waits any more. */
    private void leave() {
        silence();
        for (Runnable r : new Runnable[] {seen, over, turn, hide, tick, second, clock}) cancel(r);
        opened++;
    }

    private void go(int to) {
        leave();
        screen = to;
        hands.fresh(now());
    }

    // ------------------------------------------------------------ something came, or went

    /** Only numbers and the list change. Nothing ever comes to the front by itself, and there is no sound. */
    private void changed() {
        if (!started) return;
        if (screen == NUMBERS) {
            for (Phones.Phone p : phones().all()) if (!known.contains(p.id)) {
                say(false, "Connected", p.name + " can send messages now.", onlyNumbers() ? this::finish : this::first);
                return;
            }
        } else if (screen == LIST) {
            String was = id;
            List<Message> l = store().all();
            for (int i = 0; i < l.size(); i++) if (l.get(i).id.equals(was)) row = i;
            drawList();
        } else if (screen == MESSAGE || screen == FILM) {
            if (store().get(id) == null) list(row, false); else if (screen == MESSAGE) buttons();
        }
    }

    // ------------------------------------------------------------ numbers

    private void numbers() {
        Phones.Code c = phones().code();
        long minutes = (c.left + 59_999) / 60_000;
        boolean can = reachable();
        String now = !can ? "no" : c.digits == null ? "wait " + minutes : c.digits;
        if (!now.equals(six)) ui.numbers(can ? address() : null, c.digits, minutes);
        six = now;
        after(second, SECOND);
    }

    // ------------------------------------------------------------ list

    private void list(int at, boolean end) {
        go(LIST);
        this.end = end;
        row = at;
        drawList();
        after(clock, CLOCK);
    }

    private void clock() { drawList(); after(clock, CLOCK); }

    private void drawList() {
        List<Message> l = store().all();
        row = Math.max(0, Math.min(row, l.size() - 1));
        id = l.isEmpty() ? null : l.get(row).id;
        int from = Math.max(0, Math.min(row - 1, l.size() - Screens.ROWS)), to = Math.min(l.size(), from + Screens.ROWS);
        List<Screens.Row> rows = new ArrayList<>();
        long now = store().now();
        for (Message m : l.subList(from, to)) {
            Screens.Row r = new Screens.Row();
            r.id = m.id;
            r.who = m.from;
            r.when = Words.when(m.sentAt, now);
            r.words = Words.first(m, 80);
            r.fresh = !m.seen;
            r.thumb = m.thumb;
            r.sign = !m.pictures().isEmpty() ? null : m.play == null ? Sign.LETTER : m.play.kind.equals(Message.SONG) ? Sign.NOTE : Sign.PLAY;
            if (r.sign == null) small(m, r);
            rows.add(r);
        }
        int unread = store().unread();
        ui.list(rows, row - from, unread > 0 ? unread + " new" : end ? "No more new messages" : "", l.size() - to);
    }

    private void small(Message m, Screens.Row r) {
        r.small = smalls.get(m.id);
        if (r.small != null) return;
        read(() -> {
            Bitmap b = null;
            try { File f = store().small(m, 0); if (f != null) b = App.picture(f, 240, 240); } catch (IOException e) { }
            Bitmap got = b;
            if (got != null) back(() -> { smalls.put(m.id, got); r.small = got; ui.again(); });
        });
    }

    // ------------------------------------------------------------ message

    /** fresh: one of the new ones. begin: it comes up; else we come back to it from its video.
     *  Chosen first: Play, if it was not played yet; else Thumbs up; once that is sent, Play or Next. */
    private void open(String id, boolean fresh, boolean begin) {
        Message m = store().get(id);
        if (m == null) { list(row, false); return; }
        go(MESSAGE);
        this.id = id;
        this.fresh = fresh;
        shown.add(id);
        List<Message> l = store().all();
        for (int i = 0; i < l.size(); i++) if (l.get(i).id.equals(id)) row = i;
        List<int[]> shapes = new ArrayList<>();
        List<File> files = new ArrayList<>();
        for (File f : m.pictures()) {
            int[] shape = Kinds.shape(f);
            if (shape != null) { shapes.add(shape); files.add(f); }
        }
        int[] most = ui.message(m, Words.when(m.sentAt, store().now()), shapes);
        on = begin && plays(m) && !m.played ? Screens.PLAY : !m.thumb ? Screens.THUMBS : begin && plays(m) ? Screens.PLAY : Screens.NEXT;
        if (!begin) hands.rest(now(), OVER);
        buttons();
        photo = 0;
        photos = files;
        size = most;
        if (!files.isEmpty()) picture(false);
        if (!m.seen) after(seen, SEEN);
    }

    private List<File> photos = new ArrayList<>();
    private int[] size;

    private void picture(boolean fade) {
        int mine = opened, at = photo, n = photos.size();
        File f = photos.get(at);
        read(() -> {
            Bitmap b = App.picture(f, size[0], size[1]);
            back(() -> {
                if (mine != opened || screen != MESSAGE) { if (b != null) b.recycle(); return; }
                if (b != null) ui.picture(b, n > 1 ? (at + 1) + " of " + n : "", fade);
                if (n > 1) after(turn, TURN);
            });
        });
    }

    private void turn() {
        photo = (photo + 1) % photos.size();
        picture(true);
    }

    private void seen() { store().see(id); }

    /** It has something that can play, and it is still there. */
    private static boolean plays(Message m) { return m.play != null && (m.play.video != null || m.play.file != null && m.play.file.isFile()); }

    private void buttons() {
        Message m = store().get(id);
        if (m == null) return;              // removed just now; changed() comes next
        ui.buttons(m.thumb, plays(m), player != null, on, fresh ? left() : 0);
        song(m);
    }

    private void song(Message m) {
        if (m.play == null || !m.play.kind.equals(Message.SONG)) return;
        String name = m.play.name.isEmpty() ? "A song" : m.play.name;
        ui.song((player != null ? "Playing: " : "Song: ") + name, player != null ? part(m) : -1);
    }

    private float part(Message m) {
        long all = player.length() > 0 ? player.length() : m.play.seconds * 1000;
        return all <= 0 ? 0 : player.at() / (float) all;
    }

    /** The next new one; or the next older one, if it was opened from the list. */
    private void next() {
        if (fresh) {
            Message m = newest();
            if (m != null) open(m.id, true, true); else list(0, true);
            return;
        }
        List<Message> l = store().all();
        for (int i = 0; i + 1 < l.size(); i++) if (l.get(i).id.equals(id)) { open(l.get(i + 1).id, false, true); return; }
        list(row, false);
    }

    private void thumb() {
        Message m = store().get(id);
        boolean plays = player != null;
        if (plays) on = Screens.NEXT;       // the song goes on
        store().thumb(id);
        if (plays) { buttons(); return; }
        say(true, "Thumbs up sent", m.from + " will see it.", this::next);
    }

    /** For a moment; then what comes next. Keys do nothing meanwhile. */
    private void say(boolean thumb, String head, String more, Runnable then) {
        go(SAID);
        this.then = then;
        ui.said(thumb, head, more);
        after(over, SAY);
    }

    private void over() { then.run(); }

    // ------------------------------------------------------------ songs and videos

    private void play() {
        Message m = store().get(id);
        if (player != null) {               // Stop
            silence();
            quiet();
            return;
        }
        cancel(seen);
        if (m.play.video != null) {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=" + m.play.video)).setPackage(YOUTUBE)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            try {
                startActivity(i);
                away = true;
                store().played(id);
                hands.rest(now(), BEGUN);   // it takes a moment to come up
            } catch (RuntimeException e) { store().see(id); say(false, "YouTube did not open", "Please try again later.", () -> open(id, fresh, false)); }
            return;
        }
        store().played(id);
        if (m.play.kind.equals(Message.VIDEO)) { film(m); return; }
        try {
            player = player(m.play.file, null, place(m), news(null));
            ui.setKeepScreenOn(true);
            after(tick, TICK);
            hands.rest(now(), BEGUN);       // Play is Stop now
            buttons();
        } catch (IOException | RuntimeException e) { failed(); }
    }

    /** The song is over, or was stopped: now the thumb comes first, but not for a press that was meant for Stop. */
    private void quiet() {
        Message m = store().get(id);
        if (m != null && !m.thumb && on == Screens.PLAY) on = Screens.THUMBS;
        hands.rest(now(), OVER);
        buttons();
    }

    private long place(Message m) { return places.getOrDefault(m.id, 0L); }

    private News news(SurfaceView film) {
        int mine = opened;
        return new News() {
            @Override public void size(int w, int h) { if (mine == opened && film != null) ui.shape(film, w, h); }
            @Override public void ended() {
                if (mine != opened) return;
                silence();
                places.remove(id);
                if (screen == FILM) { open(id, fresh, false); return; }
                quiet();
            }
            @Override public void failed() { if (mine == opened) MessagesActivity.this.failed(); }
        };
    }

    private void failed() {
        silence();
        places.remove(id);
        boolean film = store().get(id) != null && store().get(id).play.kind.equals(Message.VIDEO);
        say(false, film ? "This video did not play" : "This song did not play", "", () -> open(id, fresh, false));
    }

    private void film(Message m) {
        go(FILM);
        SurfaceView v = ui.film();
        v.getHolder().addCallback(new SurfaceHolder.Callback() {
            private final int mine = opened;
            @Override public void surfaceCreated(SurfaceHolder h) { if (mine == opened && player == null) begin(m, v); }
            @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int x) { }
            @Override public void surfaceDestroyed(SurfaceHolder h) { if (mine == opened) silence(); }
        });
        strip(false);           // the first OK shows Stop, the next one stops: a second, slow press on Play does no harm
        after(tick, TICK);
    }

    void begin(Message m, SurfaceView v) {
        try { player = player(m.play.file, v.getHolder(), place(m), news(v)); } catch (IOException | RuntimeException e) { back(this::failed); }
    }

    private void strip(boolean on) {
        stripOn = on;
        ui.strip(on);
        if (on) after(hide, STRIP); else cancel(hide);
    }

    private void tick() {
        Message m = store().get(id);
        if (m != null && player != null) ui.bar(part(m));
        if (screen == FILM || player != null) after(tick, TICK);
    }

    private void silence() {
        if (player == null) return;
        places.put(id, player.at());
        player.release();
        player = null;
        cancel(tick);
        ui.setKeepScreenOn(false);
    }

    // ------------------------------------------------------------ keys

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = key(e.getKeyCode());
        if (k < 0) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            if (hands.down(k, e.getRepeatCount(), e.getEventTime())) arrow(k);
        } else if (e.getAction() == KeyEvent.ACTION_UP && hands.up(k, e.isCanceled(), e.getEventTime())) {
            if (k == Hands.OK) ok(); else backKey();
        }
        return true;
    }

    private static int key(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A: return Hands.OK;
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_BUTTON_B: return Hands.BACK;
            case KeyEvent.KEYCODE_DPAD_LEFT: return Hands.LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return Hands.RIGHT;
            case KeyEvent.KEYCODE_DPAD_UP: return Hands.UP;
            case KeyEvent.KEYCODE_DPAD_DOWN: return Hands.DOWN;
            default: return -1;
        }
    }

    @Override public void onBackPressed() { backKey(); }

    /** The open message was removed from afar, and we have not heard it yet. */
    private boolean gone() {
        if (screen != MESSAGE && screen != FILM || store().get(id) != null) return false;
        list(row, false);
        return true;
    }

    private void backKey() {
        if (screen == MESSAGE) list(row, false);
        else if (screen == FILM) open(id, fresh, false);
        else if (screen == NUMBERS && !onlyNumbers() && !store().all().isEmpty()) list(0, false);     // no phone any more, but messages
        else if (screen != SAID) finish();
    }

    private void ok() {
        if (gone()) return;
        if (screen == LIST) {
            if (id != null) { shown.clear(); open(id, false, true); }
        } else if (screen == MESSAGE) {
            if (on == Screens.THUMBS) thumb(); else if (on == Screens.PLAY) play(); else next();
        } else if (screen == FILM) {
            if (stripOn) open(id, fresh, false); else { strip(true); hands.fresh(now()); }
        }
    }

    private void arrow(int k) {
        if (gone()) return;
        boolean side = k == Hands.LEFT || k == Hands.RIGHT;
        int way = k == Hands.LEFT || k == Hands.UP ? -1 : 1;
        if (screen == LIST && !side) {
            row += way;
            end = false;
            drawList();
        } else if (screen == MESSAGE && side) {
            Message m = store().get(id);
            for (int to = on + way; to >= Screens.THUMBS && to <= Screens.NEXT; to += way) {
                if (to == Screens.THUMBS && m.thumb || to == Screens.PLAY && !plays(m)) continue;
                on = to;
                buttons();
                return;
            }
        } else if (screen == FILM) strip(true);
    }
}
