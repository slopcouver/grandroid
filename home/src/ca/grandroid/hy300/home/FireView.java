package ca.grandroid.hy300.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.FrameLayout;

import java.io.File;
import java.io.IOException;

/**
 * Plays videos full screen, one at a time, and changes from one to another through black. A fire is
 * played over and over and fills the screen; a family video is played once, whole, in its own shape.
 *
 * For a fire: one player with setLooping, not two with setNextMediaPlayer: at the end Android goes back to the
 * start with the same decoder and the same surface, so the last picture stays until the first one
 * is there and nothing goes black. Two players need two surfaces, two decoders and twice the memory.
 * To change, the old player is closed before the next is opened, see Fade.
 *
 * A picture is handled as a video that stands still. It is read on a thread of its own, and lies over the surface.
 */
class FireView extends FrameLayout implements SurfaceHolder.Callback {
    /** Not playing after this long: it does not work. */
    private static final long PATIENCE = 10_000;
    /** Played for this long without word of a first picture: some projectors never tell. */
    private static final long SURELY = 500;

    /** What FireView needs of a player. The checks on the Mac use their own. */
    interface Player {
        void volume(float level);
        /** Milliseconds into the video, or 0 if it does not play or has no picture. */
        long position();
        void go(boolean on);
        void release();
    }

    /** Told later, never from inside a call. */
    interface Watcher {
        /** It cannot be played; then play another or stop. */
        void failed(File f);
        /** Its first picture is there. */
        default void shown(File f) { }
        default void ended(File f) { }
        /** Reads a picture, no larger than the screen; null if that fails. Not on the main thread. */
        default Bitmap read(File f) { return null; }
    }

    /** What a player tells. */
    interface News {
        void shown();
        void failed();
        void ended();
        void size(int w, int h);
    }

    private final boolean once;
    private final Watcher watcher;
    private final View picture;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable step = this::step, check = this::check, hide = this::hide;
    private final Fade fade = new Fade();
    private final View shade;
    private final Still still;
    private boolean whole;                   // the one that is wanted keeps its shape
    private final FireHint hint;
    private SurfaceHolder surface;
    private Player player;
    private volatile int opened;                      // goes up with each player; word of an older one is ignored
    private float level = 1;                 // for the end of the evening, on top of the change from one to the next
    private boolean over, playing;

    FireView(Context c, boolean once, Watcher watcher) {
        super(c);
        this.once = once;
        this.watcher = watcher;
        SurfaceView picture = new SurfaceView(c);
        this.picture = picture;
        addView(picture, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        still = new Still(c);
        still.setVisibility(GONE);
        addView(still, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        shade = new View(c);
        shade.setBackgroundColor(Color.BLACK);
        addView(shade, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        hint = new FireHint(c);
        hint.setVisibility(GONE);
        addView(hint, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        picture.getHolder().addCallback(this);
    }

    /** This one, as soon as the one before is out. */
    void play(File f) { play(f, once, false); }

    /** whole: a video keeps its shape. slowly: with a slower change. */
    void play(File f, boolean whole, boolean slowly) {
        if (over) return;
        this.whole = whole;
        fade.want(f, slowly);
        if (surface == null) after(check, PATIENCE); else after(step, 0);
    }

    @Override public void surfaceCreated(SurfaceHolder h) {
        if (over) return;
        surface = h;
        if (fade.wanted() != null) after(step, 0);
    }

    @Override public void surfaceChanged(SurfaceHolder h, int format, int w, int hh) { }

    @Override public void surfaceDestroyed(SurfaceHolder h) {
        surface = null;
        cancel(step);
        close();
        if (!over) after(check, PATIENCE);
    }

    private void step() {
        if (over || surface == null) return;
        if (fade.step()) open();
        else if (player != null && !fade.hasPicture() && player.position() >= SURELY) shown();
        apply();
        if (!fade.done()) after(step, Fade.STEP);
    }

    private void open() {
        release();
        playing = true;
        after(check, PATIENCE);
        int mine = opened;
        if (!whole) shape(0, 0);
        News news = new News() {
            @Override public void shown() { if (mine == opened) FireView.this.shown(); }
            @Override public void failed() { later(mine); }
            @Override public void ended() { if (mine == opened) FireView.this.ended(); }
            @Override public void size(int w, int h) { if (mine == opened && whole) shape(w, h); }
        };
        try {
            player = Photos.isPhoto(fade.open().getName()) ? picture(fade.open(), news) : player(fade.open(), surface, news);
        } catch (IOException | RuntimeException e) {
            later(mine);
        }
    }

    private void shown() {
        if (fade.hasPicture()) return;
        fade.picture();
        watcher.shown(fade.open());
    }

    private void ended() {
        shown();                       // a very short one
        playing = false;
        watcher.ended(fade.open());
    }

    /** A family video or a scene keeps its shape: as large as fits, in the middle. A fire (0, 0) fills the screen. */
    private void shape(int w, int h) {
        int wide = LayoutParams.MATCH_PARENT, high = wide;
        if (w > 0 && h > 0) {
            if (getWidth() == 0) return;
            float[] p = Photos.place(w, h, getWidth(), getHeight());
            wide = Math.round(p[2] - p[0]);
            high = Math.round(p[3] - p[1]);
        }
        LayoutParams is = (LayoutParams) picture.getLayoutParams();
        if (is.width != wide || is.height != high) picture.setLayoutParams(new LayoutParams(wide, high, Gravity.CENTER));
    }

    /** One picture. It is given back when the next one, or a video, has its turn. */
    private Player picture(File f, News news) {
        boolean[] gone = {false};            // only used on the main thread
        int mine = opened;
        away(() -> {
            Bitmap b = mine == opened ? watcher.read(f) : null;
            back(() -> {
                if (gone[0]) { if (b != null) b.recycle(); return; }
                if (b == null) { news.failed(); return; }
                still.show(b);
                news.shown();
            });
        });
        return new Player() {
            @Override public void volume(float level) { }
            @Override public long position() { return still.has() ? 1 : 0; }
            @Override public void go(boolean on) { }
            @Override public void release() { gone[0] = true; still.show(null); }
        };
    }

    void away(Runnable r) { new Thread(r, "scene").start(); }
    void back(Runnable r) { main.post(r); }

    /** This one is open and has a picture. */
    boolean shows(File f) { return f.equals(fade.open()) && fade.hasPicture(); }

    /** On black: all of the screen if it is nearly of that shape, else the whole picture. */
    private static final class Still extends View {
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private Bitmap b;

        Still(Context c) { super(c); setBackgroundColor(Color.BLACK); }

        boolean has() { return b != null; }

        void show(Bitmap to) {
            if (b != null) b.recycle();
            b = to;
            setVisibility(b == null ? GONE : VISIBLE);
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            if (b == null) return;
            int w = b.getWidth(), h = b.getHeight();
            if (Mount.fills(w, h, getWidth(), getHeight())) {
                int[] f = Mount.cut(w, h, getWidth(), getHeight(), 0.5f);
                c.drawBitmap(b, new Rect(f[0], f[1], f[2], f[3]), new Rect(0, 0, getWidth(), getHeight()), paint);
            } else {
                float[] p = Photos.place(w, h, getWidth(), getHeight());
                c.drawBitmap(b, null, new RectF(p[0], p[1], p[2], p[3]), paint);
            }
        }
    }

    /** Stops for a moment, goes on, or begins again after the end. True if it plays now. */
    boolean toggle() {
        if (player == null || !fade.hasPicture() || !fade.wanted().equals(fade.open())) return true;
        playing = !playing;
        player.go(playing);
        return playing;
    }

    /** Not now: Android may be in the middle of laying out the screen, or of telling us. */
    private void later(int mine) { after(() -> { if (mine == opened) fail(); }, 0); }

    Player player(File f, SurfaceHolder on, News news) throws IOException {
        MediaPlayer p = new MediaPlayer();
        try {
            p.setOnPreparedListener(MediaPlayer::start);
            p.setOnInfoListener((x, what, more) -> {
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) news.shown();
                return false;
            });
            p.setOnErrorListener((x, what, more) -> { news.failed(); return true; });
            // Android does not call this while it loops.
            p.setOnCompletionListener(x -> { if (once) news.ended(); else x.start(); });
            p.setOnVideoSizeChangedListener((x, w, h) -> news.size(w, h));
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build());
            p.setDataSource(f.getPath());
            p.setDisplay(on);
            p.setLooping(!once);
            p.setVolume(0, 0);
            p.prepareAsync();
        } catch (IOException | RuntimeException e) {
            p.release();
            throw e;
        }
        return new Player() {
            @Override public void volume(float level) { p.setVolume(level, level); }
            @Override public long position() {
                try { return p.isPlaying() && p.getVideoWidth() > 0 ? p.getCurrentPosition() : 0; } catch (IllegalStateException e) { return 0; }
            }
            @Override public void go(boolean on) {
                try { if (on) p.start(); else p.pause(); } catch (IllegalStateException e) { news.failed(); }
            }
            @Override public void release() { p.release(); }
        };
    }

    /** Picture and sound, 1 is all, 0 is black and silent. */
    void level(float to) {
        level = to;
        apply();
    }

    private void apply() {
        float to = level * fade.level();
        shade.setVisibility(to < 1 ? VISIBLE : INVISIBLE);
        shade.setAlpha(1 - to);
        if (player != null) player.volume(to);
    }

    /** Which of how many is on, for a short while: its name, or without one squares; nothing if that is all there is to say. */
    void hint(int at, int count, String name) {
        if (count < 2 && name == null) { hide(); return; }
        hint.show(at, count, name);
        after(hide, FireHint.TIME);
    }

    private void hide() {
        cancel(hide);
        hint.setVisibility(GONE);
    }

    /** For good. Nothing is called after this. */
    void stop() {
        over = true;
        cancel(step);
        cancel(check);
        hide();
        release();
    }

    /** After a while it must be moving and have a picture, or it is a black page. */
    private void check() {
        if (once && fade.hasPicture()) return;   // it may be over by now
        if (player == null || player.position() <= 0) fail();
    }

    private void fail() {
        if (over) return;
        File f = fade.open() != null ? fade.open() : fade.wanted();
        cancel(step);
        cancel(check);
        close();
        watcher.failed(f);
    }

    private void close() {
        release();
        fade.closed();
        apply();
    }

    private void release() {
        opened++;
        Player p = player;
        player = null;
        if (p != null) p.release();
    }

    /** One of each at most is waiting. */
    void after(Runnable r, long ms) {
        main.removeCallbacks(r);
        main.postDelayed(r, ms);
    }

    void cancel(Runnable r) { main.removeCallbacks(r); }
}
