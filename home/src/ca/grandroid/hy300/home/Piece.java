package ca.grandroid.hy300.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/**
 * One button of the home screen or its More page. It draws itself, chosen or
 * not; sizes are for a 1280 wide screen. Its words are also its description.
 */
final class Piece extends View {
    static final int INK = 0xFF15171C, ON = 0xFF0B3D91, LINE = 0xFF8B8576, GOOD = 0xFF1B7A47, OFF = 0xFFA63A12, RED = 0xFFA31515, NEW = 0xFFFFD23F, CREAM = 0xFFFCE6BB, PALE = 0xFFF2F2F2;
    private static final String FLAME = "\uD83D\uDD25";
    static final Typeface MEDIUM = Screens.MEDIUM, BOLD = Typeface.create("sans-serif", Typeface.BOLD);

    /** One or two photos that hang in the frame together. */
    static final class Slide {
        final Bitmap[] photos;
        Slide(Bitmap... photos) { this.photos = photos; }
        void recycle() { for (Bitmap b : photos) b.recycle(); }
    }

    final String id;
    private final float k;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect from = new Rect();
    private final RectF to = new RectF();
    private String label = "", note = "";
    private Bitmap picture;
    private boolean on, good, red;          // of a row: good is a filled square; red is for no Wi-Fi
    private int fresh;                       // new photos, for the frame; or new messages
    private Slide now, before;               // in the frame, and the one it fades over
    private long since;

    Piece(Context c, String id, float k) {
        super(c);
        this.id = id;
        this.k = k;
        setSoundEffectsEnabled(false);
    }

    void picture(Bitmap b) { picture = b; invalidate(); }

    void say(String label, String note, boolean good, boolean red, int fresh) {
        this.label = label;
        this.note = note;
        this.good = good;
        this.red = red;
        this.fresh = fresh;
        setContentDescription(note.isEmpty() ? label : label + "\n" + note);
        invalidate();
    }

    void choose(boolean on) {
        this.on = on;
        setSelected(on);
        invalidate();
    }

    boolean red() { return red; }

    // ------------------------------------------------------------ the frame's photos

    /** This one from now on, over the one before; null for the drawn picture or a white page. The one before that is given back. */
    void hang(Slide s, boolean fade) {
        if (before != null) before.recycle();
        before = null;
        if (now != null) { if (fade && s != null) before = now; else now.recycle(); }
        now = s;
        since = fade && s != null ? SystemClock.uptimeMillis() : 0;
        invalidate();
    }

    /** The photos stay in memory for whoever asked. */
    Slide release() {
        Slide s = now;
        now = null;
        hang(null, false);
        return s;
    }

    Slide hanging() { return now; }
    /** How many are in memory. */
    int slides() { return (now == null ? 0 : 1) + (before == null ? 0 : 1); }

    // ------------------------------------------------------------ drawing

    @Override protected void onDraw(Canvas c) {
        c.save();
        c.scale(k, k);
        float w = getWidth() / k, h = getHeight() / k;
        switch (id) {
            case Board.PHOTO: frame(c, w, h); break;
            case Board.WIFI:
            case Board.BLUETOOTH:
            case Board.TAILSCALE: row(c, w, h); break;
            case Board.AIR:
            case Board.MORE: small(c, w, h); break;
            case Board.HOME: bar(c, w, h); break;
            case Board.WEATHER: weather(c, w, h); break;
            default: tile(c, w, h);
        }
        c.restore();
    }

    private void fill(Canvas c, int colour, float l, float t, float r, float b) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(colour);
        c.drawRect(l, t, r, b, p);
    }

    /** The line lies inside these edges. */
    private void edge(Canvas c, int colour, float thick, float l, float t, float r, float b) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(thick);
        p.setColor(colour);
        c.drawRect(l + thick / 2, t + thick / 2, r - thick / 2, b - thick / 2, p);
        p.setStyle(Paint.Style.FILL);
    }

    /** One line around this height; smaller if it would be wider than most. align: how much of it is left of x. Returns its width. */
    private float text(Canvas c, String s, float size, Typeface face, int colour, float x, float y, float align, float most) {
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(face);
        p.setTextSize(size);
        float w = p.measureText(s);
        if (w > most) { p.setTextSize(size * most / w); w = p.measureText(s); }
        p.setColor(colour);
        c.drawText(s, x - w * align, y - (p.ascent() + p.descent()) / 2, p);
        return w;
    }

    private void ok(Canvas c, int box, int ink, float size, float l, float t, float r, float b) {
        fill(c, box, l, t, r, b);
        text(c, "OK", size, BOLD, ink, (l + r) / 2, (t + b) / 2, 0.5f, r - l);
    }

    private void cover(Canvas c, Bitmap b, float l, float t, float r, float bottom, float down) {
        int[] f = Mount.cut(b.getWidth(), b.getHeight(), r - l, bottom - t, down);
        from.set(f[0], f[1], f[2], f[3]);
        to.set(l, t, r, bottom);
        p.setColor(Color.BLACK);
        c.drawBitmap(b, from, to, p);
    }

    private void tile(Canvas c, float w, float h) {
        String[] lines = label.split("\n");
        boolean big = Board.more(id);
        float low = lines.length > 1 ? on ? 110 : 106 : big ? on ? 70 : 66 : 58;
        float size = big ? on ? lines.length > 1 ? 44 : 46 : 42 : on ? 42 : 40, step = on ? 48 : 46;
        float e = on ? 12 : 3;
        fill(c, on ? ON : Color.WHITE, 0, 0, w, h);
        if (!on) edge(c, LINE, 3, 0, 0, w, h);
        float bottom = h - e - low;
        if (on) fill(c, Color.WHITE, e, e, w - e, bottom);
        float in = on ? 4 : 0;
        if (id.equals(Board.AIRPLAY)) {
            if (on) fill(c, ON, e, e, w - e, bottom);
            float wide = 170;
            AirPlayMark.draw(c, p, on ? Color.WHITE : INK, (w - wide) / 2, e + (bottom - e - wide * AirPlayMark.SHAPE) / 2, wide);
        } else if (id.equals(Board.YOUTUBE)) {
            // Three quarters of the picture; not larger when chosen, to stay clear of the OK.
            fill(c, PALE, e + in, e + in, w - e - in, bottom);
            float high = 78, wide = high / YouTubeMark.SHAPE;
            YouTubeMark.draw(c, p, (w - wide) / 2, (e + in + bottom - high) / 2, wide);
        } else if (id.equals(Board.FIREPLACE)) {
            fill(c, CREAM, e + in, e + in, w - e - in, bottom);
            emoji(c, FLAME, w / 2, (e + in + bottom) / 2, (bottom - e - in) * 0.8f);
        } else if (picture != null) cover(c, picture, e + in, e + in, w - e - in, bottom, 0.5f);
        float y = h - e - low / 2 + (on ? 2 : 0) - step * (lines.length - 1) / 2;
        for (int i = 0; i < lines.length; i++)
            text(c, lines[i], size, on ? BOLD : MEDIUM, on ? Color.WHITE : INK, w / 2, y + i * step, 0.5f, w - 2 * e - 14);
        if (on) ok(c, ON, Color.WHITE, 34, w - e - 72, e, w - e, e + 52);
        if (fresh > 0) {
            p.setTypeface(BOLD);
            p.setTextSize(38);
            float wide = p.measureText(note) + 28;
            fill(c, NEW, e, e, e + wide, e + 54);
            text(c, note, 38, BOLD, INK, e + wide / 2, e + 27, 0.5f, wide);
        }
    }

    /** From the projector's own font, this high and with its middle there. */
    private void emoji(Canvas c, String s, float x, float y, float high) {
        p.setTypeface(Typeface.DEFAULT);
        p.setColor(Color.BLACK);
        p.setTextSize(100);
        p.getTextBounds(s, 0, s.length(), from);
        if (from.isEmpty()) return;
        p.setTextSize(100 * high / from.height());
        p.getTextBounds(s, 0, s.length(), from);
        c.drawText(s, x - from.exactCenterX(), y - from.exactCenterY(), p);
    }

    private void row(Canvas c, float w, float h) {
        int back = red ? RED : ON, ink = on ? Color.WHITE : red ? RED : INK;
        fill(c, on ? back : Color.WHITE, 0, 0, w, h);
        if (!on) edge(c, red ? RED : LINE, red ? 5 : 3, 0, 0, w, h);
        float x = on ? 21 : 17, y = h / 2;
        if (good) fill(c, on ? Color.WHITE : GOOD, x, y - 9, x + 18, y + 9);
        else edge(c, on ? Color.WHITE : red ? RED : OFF, 4, x, y - 9, x + 18, y + 9);
        x += 30;
        x += text(c, label, on ? 30 : 26, on || red ? BOLD : MEDIUM, ink, x, y, 0, w);
        float right = w - 17;
        if (on) {
            ok(c, Color.WHITE, back, 28, w - 13 - 56, y - 19, w - 13, y + 19);
            right = w - 13 - 56 - 16;
        }
        String says = on && note.matches("[0-9]+ .*") ? note.substring(0, note.indexOf(' ')) : note;   // "2 connected": beside the OK there is only room for the 2
        text(c, says, on ? 30 : 26, BOLD, ink, right, y, 1, right - x - 12);
    }

    private void bar(Canvas c, float w, float h) {
        fill(c, on ? ON : Color.WHITE, 0, 0, w, h);
        if (!on) edge(c, LINE, 3, 0, 0, w, h);
        float size = on ? 42 : 40, y = h / 2;
        p.setTypeface(on ? BOLD : MEDIUM);
        p.setTextSize(size);
        float x = on ? 23 : (w - 54 - p.measureText(label)) / 2;
        p.setColor(on ? Color.WHITE : INK);
        float[] at = {20, 1, 39, 18, 34, 18, 34, 37, 24, 37, 24, 25, 16, 25, 16, 37, 6, 37, 6, 18, 1, 18};
        Path house = new Path();
        for (int i = 0; i < at.length; i += 2) if (i == 0) house.moveTo(x + at[0], y - 19 + at[1]); else house.lineTo(x + at[i], y - 19 + at[i + 1]);
        house.close();
        c.drawPath(house, p);
        text(c, label, size, on ? BOLD : MEDIUM, on ? Color.WHITE : INK, x + 54, y, 0, w);
        if (on) ok(c, Color.WHITE, ON, 34, w - 17 - 72, y - 26, w - 17, y + 26);
    }

    /** AirPlay and More: a sign with the word below it. */
    private void small(Canvas c, float w, float h) {
        int ink = on ? Color.WHITE : INK;
        fill(c, on ? ON : Color.WHITE, 0, 0, w, h);
        if (!on) edge(c, LINE, 3, 0, 0, w, h);
        float wide = on ? 42 : 36, x = on ? 18 : (w - wide) / 2, y = on ? 7 : 6;
        if (id.equals(Board.AIR)) AirPlayMark.draw(c, p, ink, x, y, wide);
        else {
            p.setColor(ink);
            float s = wide / 49;
            for (int i = 0; i < 6; i++) c.drawRect(x + i % 3 * 18 * s, y + 3 + i / 3 * 18 * s, x + (i % 3 * 18 + 13) * s, y + 3 + (i / 3 * 18 + 13) * s, p);
        }
        text(c, label, on ? 38 : 34, on ? BOLD : MEDIUM, ink, w / 2, h - (on ? 25 : 22), 0.5f, w - 16);
        if (on) ok(c, Color.WHITE, ON, 30, w - 8 - 62, 8, w - 8, 8 + 42);
    }

    // ------------------------------------------------------------ the frame

    private static final int[] WOOD = {0xFFCD9A62, 0xFFA8743F, 0xFF966332, 0xFFBD8850};

    /** The view is as large as the chosen frame; otherwise the frame is a little smaller inside it. */
    private void frame(Canvas c, float w, float h) {
        if (!on) {
            c.translate(12, 12);
            w -= 20; h -= 24;
            fill(c, 0xFFDDD4C0, -2, 6, w + 2, h + 10);
            fill(c, 0xFF75491F, -2, -2, w + 2, h + 2);
            float[][] side = {{0, 0, w, 0, w - 14, 14, 14, 14}, {w, 0, w, h, w - 14, h - 14, w - 14, 14}, {0, h, w, h, w - 14, h - 14, 14, h - 14}, {0, 0, 0, h, 14, h - 14, 14, 14}};
            for (int i = 0; i < 4; i++) {
                Path s = new Path();
                s.moveTo(side[i][0], side[i][1]);
                for (int j = 2; j < 8; j += 2) s.lineTo(side[i][j], side[i][j + 1]);
                s.close();
                p.setStyle(Paint.Style.FILL);
                p.setColor(WOOD[i]);
                c.drawPath(s, p);
            }
            fill(c, 0xFF75491F, 14, 14, w - 14, h - 14);
        } else {
            fill(c, ON, 0, 0, w, h);
        }
        float e = on ? 14 : 16;
        fill(c, Color.WHITE, e, e, w - e, h - e - (on ? 92 : 0));
        float part = before == null ? 1 : Math.min(1, (SystemClock.uptimeMillis() - since) / (float) Mount.FADE);
        if (part < 1) {
            inside(c, before, w, h, e);
            c.saveLayerAlpha(e, e, w - e, h - e, Math.round(255 * part));
            fill(c, Color.WHITE, e, e, w - e, h - e - (on ? 92 : 0));
            inside(c, now, w, h, e);
            c.restore();
            postInvalidateOnAnimation();
        } else {
            if (before != null) { before.recycle(); before = null; }
            inside(c, now, w, h, e);
        }
        words(c, w, h, e, now == null || fills(now, w, h, e));
    }

    private float[] window(float w, float h, float e) { return on ? new float[] {e + 12, e + 12, w - e - 12, h - e - 92} : new float[] {e + 12, e + 12, w - e - 12, h - e - 12}; }

    private boolean fills(Slide s, float w, float h, float e) {
        float[] o = window(w, h, e);
        return s.photos.length == 1 && Mount.fills(s.photos[0].getWidth(), s.photos[0].getHeight(), o[2] - o[0], o[3] - o[1]);
    }

    private void inside(Canvas c, Slide s, float w, float h, float e) {
        float[] o = window(w, h, e);
        if (s == null) {
            if (picture == null) return;
            line(c, o[0], o[1], o[2], o[3]);
            cover(c, picture, o[0], o[1], o[2], o[3], 0.62f);
        } else if (fills(s, w, h, e)) {
            line(c, o[0], o[1], o[2], o[3]);
            cover(c, s.photos[0], o[0], o[1], o[2], o[3], 0.5f);
        } else {
            int[][] sizes = new int[s.photos.length][];
            for (int i = 0; i < sizes.length; i++) sizes[i] = new int[] {s.photos[i].getWidth(), s.photos[i].getHeight()};
            float[][] at = Mount.whole(sizes, e + 20, e + (on ? 20 : 22), w - 2 * e - 40, on ? 340 : 334);
            for (int i = 0; i < at.length; i++) {
                line(c, at[i][0], at[i][1], at[i][2], at[i][3]);
                from.set(0, 0, sizes[i][0], sizes[i][1]);
                to.set(at[i][0], at[i][1], at[i][2], at[i][3]);
                p.setColor(Color.BLACK);
                c.drawBitmap(s.photos[i], from, to, p);
            }
        }
    }

    private void line(Canvas c, float l, float t, float r, float b) { edge(c, 0xFFCFC8B8, 2, l - 2, t - 2, r + 2, b + 2); }

    /** full: the picture goes to the edges, so the words stand in its corner. Otherwise they stand below it. */
    private void words(Canvas c, float w, float h, float e, boolean full) {
        if (on) {
            float y = h - e - 40, x = e + 14, most = w - e - 6 - 112 - 20;
            fill(c, ON, e, h - e - 92, w - e, h - e);
            String s = label;
            if (fresh > 0) {
                String n = String.valueOf(fresh);
                p.setTypeface(BOLD);
                p.setTextSize(58);
                float box = Math.max(70, p.measureText(n) + 24);
                fill(c, NEW, x, y - 35, x + box, y + 35);
                text(c, n, 58, BOLD, INK, x + box / 2, y, 0.5f, box);
                x += box + 18;
                s = label.substring(n.length()).trim();
            }
            text(c, s, 58, BOLD, Color.WHITE, x, y, 0, most - x);
            ok(c, Color.WHITE, ON, 48, w - e - 6 - 112, y - 35, w - e - 6, y + 35);
            return;
        }
        Typeface f = fresh > 0 ? BOLD : MEDIUM;
        p.setTypeface(f);
        p.setTextSize(42);
        float wide = p.measureText(label) + 50, b = h - e, high = full ? 70 : 62, l = full ? e : (w - wide) / 2;
        fill(c, fresh > 0 ? NEW : Color.WHITE, l, b - high, l + wide, b);
        text(c, label, 42, f, INK, l + wide / 2, b - high / 2, 0.5f, wide);
    }

    // ------------------------------------------------------------ the weather

    /** label: the degrees, or "Weather" if they are not known. note: a word or two, or nothing. When it is chosen it says what OK shows. */
    private void weather(Canvas c, float w, float h) {
        int ink = on ? Color.WHITE : INK;
        fill(c, on ? ON : Color.WHITE, 0, 0, w, h);
        if (!on) edge(c, LINE, 3, 0, 0, w, h);
        float x = on ? 16 : 12, y = h / 2, right = w - 12;
        if (picture != null) {
            if (on) fill(c, Color.WHITE, x - 4, y - 32, x + 72, y + 32);
            to.set(x, y - 29, x + 68, y + 30);
            p.setColor(Color.BLACK);
            c.drawBitmap(picture, null, to, p);
            x += 80;
        }
        if (on) {
            ok(c, Color.WHITE, ON, 28, w - 13 - 56, y - 19, w - 13, y + 19);
            right = w - 13 - 56 - 10;
        }
        x += text(c, label, picture == null ? 42 : 56, BOLD, ink, x, y, 0, picture == null ? right - x : 110) + 12;
        String s = on ? "This week" : note;
        if (on && picture == null) return;
        int cut = s.lastIndexOf(' ');
        p.setTypeface(MEDIUM);
        p.setTextSize(30);
        if (cut > 0 && p.measureText(s) > right - x) {      // two words with no room beside each other
            text(c, s.substring(0, cut), 30, MEDIUM, ink, x, y - 15, 0, right - x);
            text(c, s.substring(cut + 1), 30, MEDIUM, ink, x, y + 15, 0, right - x);
        } else text(c, s, 38, MEDIUM, ink, x, y, 0, right - x);
    }
}
