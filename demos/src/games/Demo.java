package ca.grandroid.lean;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import ca.grandroid.wii.Pads;
import ca.grandroid.wii.Zero;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.util.*;

/**
 * Plays each game with a pretend player and writes a short piece of it, for draw.mjs to turn into a video.
 * The rules, the 3D art, the shaders and the words are the games' own classes, not changed. The game goes on by 1/60 s at a time, as on
 * the projector; every other step is a picture, so 30 a second at true speed. What Stage and each Activity do on the projector is done here in the same order.
 *   scene.json, points.bin, corners.bin   the shapes that never change, once
 *   frames.bin                            for each picture: what moves, where it is, the light
 *   words-N.png, words.txt                the words, only when they change, and which picture uses which
 *   sound.wav                             what the game plays, in step with the pictures
 * Demo <layoutlib data> <name> <out>      Demo - <name> scan   prints what happens when, to choose a piece
 */
public class Demo {
    static final double DT = 1 / 60.0;

    /** One game being played. */
    static abstract class Play {
        Shapes art; float time; double seconds;            // how long the piece is
        abstract void step();                              // 1/60 s
        abstract boolean starts();                         // true at the moment the piece begins
        abstract String state();                           // changes when the words do
        abstract View[] views(Context c);
        abstract void show();                              // gives the words of now to the views
        short[] sound() { return null; }                   // what was heard in this step, at 24000 a second
        String tell() { return ""; }                       // for scan
    }

    /** Sound's thirteen notes, mixed here as the projector mixes them: a note that comes again starts again. And the Ducks' music under them, see RideActivity.Music. */
    static final class Notes {
        final short[][] note = new short[13][]; final int[] at = new int[13]; short[] tide; int turn; float loud = .55f, v;
        Notes(boolean owls) { for (int i = 0; i < 13; i++) { note[i] = Sound.one(owls, i); at[i] = note[i].length; } }
        void play(int n) { at[n % 12] = 0; } void tick() { at[12] = 0; }
        short[] step() {
            short[] s = new short[Sound.RATE / 60];
            for (int k = 0; k < s.length; k++) {
                float x = 0; for (int i = 0; i < 13; i++) if (at[i] < note[i].length) x += note[i][at[i]++];
                if (tide != null) { if (turn % 1200 == 0) v += (loud - v) * .04f; x += tide[turn] * v; turn = (turn + 1) % tide.length; }
                s[k] = (short) Math.max(-32767, Math.min(32767, x));
            }
            return s;
        }
    }

    // ---- Follow the Goose ----
    /** Somebody with something in each hand and no board: raises them with the lanes, looks away for one move, and then copies the goose. Hands follow softly, as arms do. */
    static final class GoosePlay extends Play {
        static final double MISSED = 40, FROM = 32.2;      // beats of the song
        final Goose g; final GooseArt a = new GooseArt(); final double[] arm = new double[2], v = new double[2];
        final Song song = new Song(); Song.Player player; double beat; int runs, honks, cheers; GooseView view; GooseView.Now now;
        final short[] honk = Honk.one(), happy = Honk.happy(); final List<int[]> playing = new ArrayList<>(); short[] heard;
        GoosePlay() { g = new Goose(new Balance("0 0 0 0")); g.only = true; art = a; seconds = 12.4; g.press("a"); g.press("a"); }
        void step() {
            double[] to = new double[2];
            if (g.phase == Goose.Phase.RIGHT || g.phase == Goose.Phase.BOTH) to[1] = 1; if (g.phase == Goose.Phase.LEFT || g.phase == Goose.Phase.BOTH) to[0] = 1;
            if (g.phase == Goose.Phase.SONG) {
                for (Goose.Move m : g.moves) if (m.at != MISSED && g.beat > m.at - .42 && g.beat < m.at + Math.max(.62, m.hold)) { if (m.uses(Goose.LH)) to[0] = 1; if (m.uses(Goose.RH)) to[1] = 1; }
                if (g.again != null && g.beat > g.again.at - .25 && g.beat < g.again.at + .65) for (int i = 0; i < 2; i++) if (g.again.uses(i == 0 ? Goose.LH : Goose.RH)) to[i] = 1;
            }
            for (int i = 0; i < 2; i++) { v[i] += (81 * (to[i] - arm[i]) - 18 * v[i]) * DT; arm[i] += v[i] * DT; }
            List<Hands.Sense> s = new ArrayList<>();
            for (int i = 0; i < 2; i++) { double q = arm[i] * 2.2; s.add(new Hands.Sense(i == 0 ? Hands.NUNCHUK : 7, .1, Math.sin(q), -Math.cos(q))); }
            // As GooseActivity: the band starts with half a second of quiet, and where the sound has got to is where the song is.
            if (g.phase == Goose.Phase.SONG && runs != g.runs) { runs = g.runs; honks = g.honk; cheers = g.cheer; player = song.new Player(g.begin(), g.end()); beat = g.begin() - Mix.LEAD * Song.BPM / 60; }
            beat += DT * Song.BPM / 60;
            g.step(player == null ? Double.NEGATIVE_INFINITY : beat, DT, s, null);
            heard = new short[Tune.RATE / 60];
            if (player != null) { player.fill(heard); player.band = g.band(); player.accent = g.accent; }
            if (honks != g.honk) { honks = g.honk; playing.add(new int[] {0, 0}); }
            if (cheers != g.cheer) { cheers = g.cheer; if (g.honks) playing.add(new int[] {1, 0}); }
            for (int[] p : playing) { short[] x = p[0] == 0 ? honk : happy; for (int i = 0; i < heard.length && p[1] < x.length; i++, p[1]++) heard[i] = (short) Math.max(-32767, Math.min(32767, heard[i] + x[p[1]])); }
            time += (float) DT; a.picture(g, (float) DT); now = new GooseView.Now(g);
        }
        boolean starts() { return g.phase == Goose.Phase.SONG && g.beat >= FROM; }
        String state() { return now.toString(); }
        View[] views(Context c) { return new View[] {view = new GooseView(c)}; }
        void show() { view.show(now); }
        short[] sound() { return heard; }
        String tell() { StringBuilder s = new StringBuilder(String.format("%s beat %.1f landed %d honk %d", g.phase, g.beat, g.landed, g.honk)); for (Goose.Move m : g.moves) s.append(String.format(" [%.0f %s%s]", m.at, Goose.name(m.lanes), m.landed ? " landed" : m.over ? " missed" : "")); return s.toString(); }
    }

    // ---- Ducks in a Row ----
    static final class DuckPlay extends Play {
        final RideTest.Person p = RideTest.person(.12, .004, .5, .35); final Ride g; final SurfArt a = new SurfArt(); RideView view; BalanceView dot; RideView.Now now; final double from; final Notes notes = new Notes(false); int caught; short[] heard;
        DuckPlay(int seed, double from) { this.from = from; seconds = Double.parseDouble(System.getProperty("long", "12")); art = a; notes.tide = Tide.make(); g = new Ride(new Balance(null), seed); p.on = false; RideTest.run(g, p, 2); g.press("a"); RideTest.run(g, p, 1); p.on = true; }
        void step() { g.step(DT, p.kg(g, DT)); time += (float) (DT * Math.max(.15, g.pace)); if (caught != g.caught) { caught = g.caught; notes.play(caught * 2 % 5 + caught % 3); } notes.loud = g.phase == Ride.Phase.RIDE ? 1 : .55f; heard = notes.step(); a.picture(g, (float) DT); now = new RideView.Now(g); }
        short[] sound() { return heard; }
        boolean starts() { return g.phase == Ride.Phase.RIDE && g.t >= from; }
        String state() { return now + String.format("|%.2f %.2f %.2f %b", g.balance.dot(), g.balance.front(), g.balance.line(), g.balance.on); }
        View[] views(Context c) { dot = new BalanceView(c); return new View[] {view = new RideView(c), dot}; }
        void show() { view.show(now); dot.show(g.phase == Ride.Phase.RIDE && g.balance.on, (float) g.balance.dot(), (float) g.balance.front(), (float) g.balance.line()); }
        String tell() { StringBuilder s = new StringBuilder(String.format("%s t %.1f x %.2f tilt %.2f ducks %d caught %d", g.phase, g.t, g.x, g.tilt, g.ducks, g.caught)); for (Ride.Sight q : g.sights) if (q.from <= g.t && q.to >= g.t) s.append(" ").append(new String[] {"eagle", "orcas", "rock"}[q.what]); for (Ride.Thing q : g.things) if (q.at > g.t && q.at < g.t + 5) s.append(String.format(" [%.1f %s %.1f]", q.at, new String[] {"star", "salmon", "duck"}[q.kind], q.x)); return s.toString(); }
    }

    // ---- Boots and Feathers ----
    static final class DancePlay extends Play {
        final Dance g = new Dance(); final DanceArt a = new DanceArt(); final Mix mix; DanceView view; DanceView.Now now; double beat; final int from; short[] heard;
        DancePlay(int from) {
            this.from = from; art = a; g.press("a"); g.speed = 1; seconds = 16 * 60.0 / Dance.SPEED[1]; g.press("right"); g.press("a");
            mix = new Mix(g.run, new Tune(g.run.bpm)); beat = -Mix.LEAD * g.run.bpm / 60;
        }
        void step() { heard = new short[Tune.RATE / 60]; mix.fill(heard); beat += DT * g.run.bpm / 60; g.step(beat); time += (float) DT; a.picture(g, (float) DT); now = new DanceView.Now(g); }
        boolean starts() { return beat >= Dance.IN + from - .5; }
        String state() { return now.toString(); }
        View[] views(Context c) { return new View[] {view = new DanceView(c)}; }
        void show() { view.show(now); }
        short[] sound() { return heard; }
        String tell() { return String.format("beat %.1f count %d %s", beat, g.count(), String.join(" ", now.words)); }
    }

    // ---- Woolly Owls ----
    /** Four pretend people. The game's own pretend player aims; then a made-up arm holds the button, swings and lets go, through the real Hand and Swing. */
    static final class OwlPlay extends Play {
        final Owls g; final OwlArt a = new OwlArt(); final Hand hand = new Hand(s -> { }); final Pads pads = new Pads(); final Together together; Board view; Board.Now now; final int turn;
        List<double[]> arm; double swing = -1; final Notes notes = new Notes(true); int beats; short[] heard;
        OwlPlay(int seed, int turn, double seconds) { this.turn = turn; this.seconds = seconds; art = a; g = new Owls(seed); g.pretendPeople = 4; together = new Together(g, null, "", q -> { }); hand.zeros.put(1, new Zero("-31 -27 -31 97")); pads.add(1, false).tilt = new int[] {-31, 66, -31}; }
        void step() {
            Pads.Pad p = pads.all().get(0); int arrow = 0; p.keys = 0; p.tilt = new int[] {-31, 66, -31};
            if (g.phase != Owls.Phase.AIM) { swing = -1; arrow = g.pretend(); }
            else if (swing < 0) { if (g.since < .95) arrow = g.since < .35 ? 0 : g.pretend(); else if ((arrow = aim()) == 0) { swing = 0; arm = SwingTest.hand(g.at * 2 + g.ball, 1, .8, 0, 0); } }
            else {      // the arm starts to move back at 1.6 s and is at the front at 3.1; the button is held from .95 and let go at 2.95
                swing += DT; double t = swing + .85; int j = 0; while (j + 1 < arm.size() && arm.get(j + 1)[0] <= t) j++; double[] v = arm.get(j); p.tilt = new int[] {(int) v[1], (int) v[2], (int) v[3]};
                p.keys = t > .95 && t < 2.95 ? 1 << 8 : 0;
            }
            hand.step(g, pads.all(), (float) DT);
            together.step((float) DT, arrow);
            for (int n : g.hoots) notes.play(n);
            int b = (int) (g.carry / Owls.BEAT); if (b > beats && b <= 12) notes.tick(); beats = b; heard = notes.step();
            a.picture(g, (float) DT); time = g.time; now = new Board.Now(together, hand.feels);
        }
        /** The same choice as Owls.pretend, without its press at the end. */
        private int aim() { float to = 0, best = -1; for (Owls.Bird b : g.owls) { float n = 0; for (Owls.Bird o : g.owls) n += Math.max(0, 1 - Math.abs(o.x - b.x)); n += (b.note + g.who + g.turn) % 5 * .3f; if (n > best) { best = n; to = b.x * Owls.AIM / b.y; } } return Math.abs(to - g.aim) > .05f && g.since < 6 ? to > g.aim ? 1 : -1 : 0; }
        boolean starts() { return g.phase == Owls.Phase.AIM && g.at == turn && g.ball == 0 && g.since > .1; }
        String state() { return now.toString(); }
        short[] sound() { return heard; }
        View[] views(Context c) { return new View[] {view = new Board(c)}; }
        void show() { view.show(now); }
        String tell() { return String.format("%s turn %d ball %d since %.1f aim %.2f carried %b last %d woke %d total %d", g.phase, g.at, g.ball, g.since, g.aim, g.carried, g.last, g.woke, g.total); }
    }

    // ---- Long Tails ----
    static final class KitePlay extends Play {
        final Kites g; final Art a = new Art(); final double from; double flown; final TextView[] number = new TextView[4]; TextView big, small; final Notes notes = new Notes(false); short[] heard;
        KitePlay(int seed, double from) { g = new Kites(seed); this.from = from; art = a; seconds = Double.parseDouble(System.getProperty("long", "11")); }
/** Four people who each go for a bow of their own; with none left over, back to their own part of the sky. The readings are made as in Kites.pretend: tilt, each remote with its own zero, and a hand that shakes a little and takes its time. */
        final double[] hx = new double[4], hy = new double[4], vx = new double[4], vy = new double[4]; final Kites.Bow[] mine = new Kites.Bow[4];
        private List<Kites.In> people() {
            if (g.phase != Kites.Phase.FLY) return g.pretend(4);
            for (int i = 0; i < 4; i++) if (mine[i] != null && !g.bows.contains(mine[i])) mine[i] = null;
            for (;;) {                                     // the nearest pair of a free bow and somebody without one, until there are none
                Kites.Player who = null; Kites.Bow what = null; double best = 1e9;
                for (Kites.Player y : g.players) if (mine[y.slot] == null) for (Kites.Bow b : g.bows) { if (b.age < .5 || Arrays.asList(mine).contains(b)) continue; double d = Math.hypot(b.x - y.x, b.y - y.y); if (d < best) { best = d; who = y; what = b; } }
                if (who == null) break; mine[who.slot] = what;
            }
            List<Kites.In> all = new ArrayList<>();
            for (int id = 0; id < 4; id++) {
                Kites.In in = new Kites.In(1000 + id); Kites.Player y = null; for (Kites.Player q : g.players) if (q.id == in.id) y = q; if (y == null) { all.add(in); continue; }
                int k = y.slot; Kites.Bow b = mine[k]; double t = g.time, home = 640 + (g.players.indexOf(y) - 1.5) * 150, x = b == null ? 230 + k * 273 + 60 * Math.sin(t * .8 + k * 2) : b.x, z = b == null ? 250 + 50 * Math.sin(t * .6 + k) : b.y;
                double tx = (x - home) / (x > home ? 1220 - home : home - 60), ty = (275 - z) / 195, w = 1.2 * Math.sin(t * 31 + id), f = 2.6 + .25 * k;
                vx[k] += (f * f * (tx - hx[k]) - 2 * f * vx[k]) * DT; hx[k] += vx[k] * DT; vy[k] += (f * f * (ty - hy[k]) - 2 * f * vy[k]) * DT; hy[k] += vy[k] * DT;
                in.tilt = Kites.grav(3 + hx[k] * 40 + w, 12 + hy[k] * 32 + w); for (int i = 0; i < 3; i++) in.tilt[i] += (id * 13 + i * 7) % 40 - 32;
                all.add(in);
            }
            return all;
        }
        short[] sound() { return heard; }
        void step() { g.step((float) DT, people()); for (Kites.Catch c : g.caught) notes.play(c.hue + c.slot % 2 * 6); heard = notes.step(); a.picture(g, (float) DT); time = g.time; if (g.phase == Kites.Phase.FLY) flown += DT; }
        boolean starts() { return g.phase == Kites.Phase.FLY && flown >= from; }
        /** KitesActivity.words, while flying: the first five seconds say how, and each kite's number of bows is under it. */
        String top() { return g.left > Kites.ROUND - 5 ? "Tilt gently to fly" : ""; }
        String state() { StringBuilder s = new StringBuilder(top()); for (Kites.Player p : g.players) s.append("|").append(p.slot).append(" ").append(p.count); return s.toString(); }
        /** Where KitesActivity.over and Stage.words put them. */
        private TextView words(Context c, FrameLayout f, float size, int x, int y, int width) {
            TextView t = new TextView(c); t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size); t.setTypeface(Typeface.DEFAULT_BOLD); t.setTextColor(0xffffffff); t.setShadowLayer(size * .16f, 0, 0, 0xff0a1826);
            t.setGravity(Gravity.CENTER_HORIZONTAL); t.setIncludeFontPadding(false); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(width, -2); p.leftMargin = x; p.topMargin = y; f.addView(t, p); return t;
        }
        View[] views(Context c) {
            FrameLayout f = new FrameLayout(c); int sw = 1280, sh = 720; big = words(c, f, sh * .075f, 0, (int) (sh * .07f), sw); small = words(c, f, sh * .046f, 0, (int) (sh * .17f), sw);
            for (int i = 0; i < 4; i++) number[i] = words(c, f, sh * .07f, (int) (sw * (260 + i * 253) / 1280f - sw * .1f), (int) (sh * .895f), (int) (sw * .2f)); return new View[] {f};
        }
        void show() { big.setText(top()); for (Kites.Player p : g.players) number[p.slot].setText("" + p.count); }
        String tell() { StringBuilder s = new StringBuilder(String.format("%s %.1f total %d", g.phase, flown, g.total)); for (Kites.Player p : g.players) s.append(" ").append(p.count); return s.toString(); }
    }

    static Play play(String n) {
        switch (n) {
            case "goose": return new GoosePlay();
            case "ducks": return new DuckPlay(Integer.getInteger("seed", 5), Double.parseDouble(System.getProperty("from", "49.3")));
            case "salmon": return new DuckPlay(5, 69.6);      // later in the same ride, for the reel
            case "dance": return new DancePlay(Integer.getInteger("from", 72));
            case "owls": return new OwlPlay(Integer.getInteger("seed", 7), Integer.getInteger("from", 2), Double.parseDouble(System.getProperty("long", "10.2")));
            case "kites": return new KitePlay(Integer.getInteger("seed", 7), Double.parseDouble(System.getProperty("from", "44")));
            default: throw new IllegalArgumentException(n);
        }
    }
    static void scan(String n) {
        Play p = play(n); double every = Double.parseDouble(System.getProperty("every", "1"));
        for (int i = 0; i < 60 * Double.parseDouble(System.getProperty("until", "130")); i++) { p.step(); if (i % Math.round(every * 60) == 0) System.out.printf("%.1f %s%s%n", i / 60.0, p.starts() ? "* " : "", p.tell()); }
    }

    // ---- writing ----
    static com.android.ide.common.rendering.api.RenderSession s;
    static ViewGroup root;
    static void ui(Runnable r) { FrontTest.run(s, r); }
    static void fit(View v) { v.forceLayout(); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) fit(((ViewGroup) v).getChildAt(i)); }
    static void lay(View v, int x, int y, int w, int h) { fit(v); v.measure(View.MeasureSpec.makeMeasureSpec(w, 1 << 30), View.MeasureSpec.makeMeasureSpec(h, 1 << 30)); v.layout(x, y, x + w, y + h); }
    /** Draws views on nothing, so the 3D picture shows through. */
    static void png(View[] v, File f) throws IOException {
        int[] d = new int[1280 * 720];
        ui(() -> {
            Bitmap b = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b);
            for (View q : v) { if (q.getVisibility() != View.VISIBLE) continue; c.save(); c.translate(q.getLeft(), q.getTop()); q.draw(c); c.restore(); }
            b.getPixels(d, 0, 1280, 0, 0, 1280, 720); b.recycle();
        });
        BufferedImage i = new BufferedImage(1280, 720, BufferedImage.TYPE_INT_ARGB); i.setRGB(0, 0, 1280, 720, d, 0, 1280);
        javax.imageio.ImageIO.write(i, "png", f);
    }
    static String q(String s) { return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""; }
    static void whole(FileChannel c, ByteBuffer b) throws IOException { while (b.hasRemaining()) c.write(b); }
    static void still(File out, Shapes art) throws IOException {
        String[] sh = art.shaders(), k = {"ov", "of", "wf", "fv", "sf", "gf", "ef"}; StringBuilder s = new StringBuilder("{\"shaders\":{");
        for (int i = 0; i < 7; i++) s.append(i == 0 ? "" : ",").append(q(k[i])).append(":").append(q(sh[i]));
        s.append("},\"water\":").append(art.water).append(",\"grade\":").append(Arrays.toString(Grade.of(Grade.USUAL))).append(",\"first\":").append(Arrays.toString(art.first)).append(",\"count\":").append(Arrays.toString(art.count)).append("}");
        java.nio.file.Files.writeString(new File(out, "scene.json").toPath(), s);
        float[] p = art.points(); int[] c = art.corners(); ByteBuffer b = ByteBuffer.allocate(p.length * 4).order(ByteOrder.LITTLE_ENDIAN); b.asFloatBuffer().put(p);
        java.nio.file.Files.write(new File(out, "points.bin").toPath(), b.array()); b = ByteBuffer.allocate(c.length * 4).order(ByteOrder.LITTLE_ENDIAN); b.asIntBuffer().put(c); java.nio.file.Files.write(new File(out, "corners.bin").toPath(), b.array());
    }
    /** size in bytes, time, solid, all, moving points; camera 16, light 24; then mesh 1, model 16, tint 3 for each thing; then the moving points. */
    static ByteBuffer frame(Play p) {
        Shapes a = p.art; int n = a.movingPoints * Shapes.SIZE; ByteBuffer b = ByteBuffer.allocate(4 * (5 + 16 + 24 + a.all * 20 + n)).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(b.capacity()); b.putFloat(p.time % 1000); b.putInt(a.solid); b.putInt(a.all); b.putInt(a.movingPoints);
        for (float f : a.view()) b.putFloat(f); for (float[] l : a.light) for (float f : l) b.putFloat(f);
        for (int i = 0; i < a.all; i++) { b.putFloat(a.mesh[i]); for (float f : a.model[i]) b.putFloat(f); for (float f : a.tint[i]) b.putFloat(f); }
        for (int i = 0; i < n; i++) b.putFloat(a.moving[i]);
        b.flip(); return b;
    }

    static void game(String name, File out) throws Exception {
        Play p = play(name); View[][] v = new View[1][];
        for (int i = 0; ; i++) { p.step(); if (p.starts()) break; if (i > 60 * 600) throw new AssertionError("never came"); }
        still(out, p.art);
        ui(() -> { root.removeAllViews(); v[0] = p.views(root.getContext()); for (View q : v[0]) root.addView(q, new ViewGroup.LayoutParams(-1, -1)); });
        int pictures = (int) Math.round(p.seconds * 30), words = 0, heard = 0; String was = null; StringBuilder list = new StringBuilder(); short[] all = new short[(int) (Tune.RATE * (p.seconds + 1))];
        String only = System.getProperty("only"); int step = only == null ? 1 : Integer.parseInt(only);        // a quick look: every so many pictures
        try (FileChannel c = new RandomAccessFile(new File(out, "frames.bin"), "rw").getChannel()) {
            c.truncate(0);
            for (int i = 0; i < pictures * 2; i++) {
                if (i > 0) p.step();
                short[] h = p.sound(); if (h != null) { System.arraycopy(h, 0, all, heard, h.length); heard += h.length; }
                if (i % (2 * step) != 0) continue;
                String now = p.state();
                if (!now.equals(was)) {
                    was = now; words++;
                    ui(() -> { p.show(); for (View q : v[0]) if (q instanceof BalanceView) lay(q, 40, 40, BalanceView.WIDE, BalanceView.HIGH); else lay(q, 0, 0, 1280, 720); });
                    png(v[0], new File(out, "words-" + (words - 1) + ".png"));
                }
                list.append(words - 1).append('\n'); whole(c, frame(p));
            }
        }
        java.nio.file.Files.writeString(new File(out, "words.txt").toPath(), list);
        if (heard > 0) GooseSound.wav(new File(out, "sound.wav"), all, heard);
        System.out.println(name + ": " + pictures / step + " pictures, words drawn " + words + " times, ended with " + p.tell());
    }

    public static void main(String[] a) throws Exception {
        if (a[2].equals("scan")) { scan(a[1]); return; }
        File out = new File(a[2]); out.mkdirs();
        s = Render.open(a[0]); root = (ViewGroup) s.getRootViews().get(0).getViewObject();
        game(a[1], out); s.dispose(); System.exit(0);
    }
}
