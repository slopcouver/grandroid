package ca.grandroid.sharing;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.SurfaceView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the screens: the numbers for a phone, a message, "sent", a video, the list. It decides nothing.
 * Sizes are for a 1280 wide picture and scale with it. Square corners, light, large.
 */
final class Screens extends FrameLayout {
    static final int W = 1280, H = 720, EDGE = 32, TALL = 528, ROWS = 4, LEAST = 36, GOOD_SIZE = 46;
    static final int PAPER = 0xFFF5F1E7, INK = 0xFF15171C, ON = 0xFF0B3D91, LINE = 0xFF8B8576, GOOD = 0xFF1B7A47,
            NEW = 0xFFFFD23F, GREY = 0xFF50555D, SKY = 0xFFDCE6EE, SAND = 0xFFE4DFD1, DARK = 0xD915171C;
    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL), BOLD = Typeface.create("sans-serif", Typeface.BOLD);
    static final int THUMBS = 0, PLAY = 1, NEXT = 2;

    private final float k;
    private Button[] buttons = new Button[3];
    private Pane pane;
    private Bar bar;
    private TextView song, address, digits, hint;
    private View strip;

    Screens(Context c, int widthPx) {
        super(c);
        k = widthPx / (float) W;
        setBackgroundColor(PAPER);
    }

    // ------------------------------------------------------------ parts

    /** Something that draws itself in the measures of a 1280 wide screen. */
    private abstract class Part extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        Part() { super(Screens.this.getContext()); }
        abstract void paint(Canvas c, float w, float h);

        @Override protected void onDraw(Canvas c) {
            c.save();
            c.scale(k, k);
            paint(c, getWidth() / k, getHeight() / k);
            c.restore();
        }

        void fill(Canvas c, int colour, float l, float top, float r, float b) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(colour);
            c.drawRect(l, top, r, b, p);
        }

        void frame(Canvas c, int colour, float w, float h) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3);
            p.setColor(colour);
            c.drawRect(1.5f, 1.5f, w - 1.5f, h - 1.5f, p);
        }

        /** Its middle line at y. Returns where it ends. */
        float words(Canvas c, CharSequence s, Typeface f, float size, int colour, float x, float y) {
            t.setTypeface(f);
            t.setTextSize(size);
            t.setColor(colour);
            c.drawText(s, 0, s.length(), x, y + size * 0.355f, t);
            return x + t.measureText(s, 0, s.length());
        }

        float wide(CharSequence s, Typeface f, float size) { t.setTypeface(f); t.setTextSize(size); return t.measureText(s, 0, s.length()); }

        void ok(Canvas c, float x, float y) {
            fill(c, Color.WHITE, x, y - 26, x + 72, y + 26);
            words(c, "OK", BOLD, 32, ON, x + (72 - wide("OK", BOLD, 32)) / 2, y);
        }

        void tag(Canvas c, String s, float size, float x, float y) {
            fill(c, NEW, x, y - 24, x + wide(s, BOLD, size) + 28, y + 24);
            words(c, s, BOLD, size, INK, x + 14, y);
        }
    }

    private final class Button extends Part {
        Sign sign;
        String label = "", tag = "";
        boolean on, done;

        void say(Sign sign, String label, String tag, boolean on, boolean done) {
            this.sign = sign; this.label = label; this.tag = tag; this.on = on; this.done = done;
            setContentDescription(tag.isEmpty() ? label : label + ", " + tag);
            setSelected(on);
            invalidate();
        }

        @Override void paint(Canvas c, float w, float h) {
            if (!done) {
                fill(c, on ? ON : Color.WHITE, 0, 0, w, h);
                if (!on) frame(c, LINE, w, h);
            }
            float size = on ? 46 : 42, y = h / 2, icon = sign == Sign.THUMB ? 56 : 46;
            Typeface f = on || done ? BOLD : MEDIUM;
            float all = wide(label, f, size) + (sign == null ? 0 : icon + 20) + (tag.isEmpty() ? 0 : wide(tag, BOLD, 30) + 28 + 18) + (on ? 92 : 0);
            float x = done ? 0 : (w - all) / 2;
            int colour = done ? GOOD : on ? Color.WHITE : INK;
            if (sign != null) {
                p.setColor(colour);
                sign.draw(c, p, x, y - icon / 2, icon);
                x += icon + 20;
            }
            x = words(c, label, f, size, colour, x, y);
            if (!tag.isEmpty()) { tag(c, tag, 30, x + 18, y); x += 18 + wide(tag, BOLD, 30) + 28; }
            if (on) ok(c, x + 20, y);
        }
    }

    /** The time the fade between two photos goes by. */
    java.util.function.LongSupplier clock = SystemClock::uptimeMillis;

    /** The photo beside the note: whole, one fading over the other. */
    private final class Pane extends Part {
        Bitmap now, before;
        long since;
        String count = "";
        Sign sign;          // over the photo, or alone
        boolean alone;

        void hang(Bitmap b, String count, boolean fade) {
            if (before != null) before.recycle();
            before = null;
            if (now != null) { if (fade) before = now; else now.recycle(); }
            now = b;
            this.count = count;
            since = fade ? clock.getAsLong() : 0;
            invalidate();
        }

        private void whole(Canvas c, Bitmap b, float w, float h, int alpha) {
            float s = Math.min(w / b.getWidth(), h / b.getHeight()), bw = b.getWidth() * s, bh = b.getHeight() * s;
            p.setAlpha(alpha);
            c.drawBitmap(b, null, new RectF((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2), p);
            p.setAlpha(255);
        }

        @Override void paint(Canvas c, float w, float h) {
            fill(c, alone ? SKY : SAND, 0, 0, w, h);
            float part = since == 0 ? 1 : Math.min(1, (clock.getAsLong() - since) / 900f);
            if (before != null && part < 1) whole(c, before, w, h, 255);
            if (now != null) {
                if (before != null && part < 1) { p.setColor(SAND); p.setAlpha((int) (255 * part)); p.setStyle(Paint.Style.FILL); c.drawRect(0, 0, w, h, p); }
                whole(c, now, w, h, (int) (255 * part));
            }
            if (alone) {
                p.setColor(ON);
                sign.draw(c, p, w / 2 - 85, h / 2 - 85, 170);
            } else if (sign != null) {
                fill(c, DARK, w / 2 - 70, h / 2 - 70, w / 2 + 70, h / 2 + 70);
                p.setColor(Color.WHITE);
                sign.draw(c, p, w / 2 - 42, h / 2 - 42, 84);
            }
            if (!count.isEmpty()) {
                float n = wide(count, MEDIUM, 30) + 32;
                fill(c, DARK, w - n, h - 52, w, h);
                words(c, count, MEDIUM, 30, Color.WHITE, w - n + 16, h - 26);
            }
            if (part < 1) postInvalidateOnAnimation();
            else if (before != null) { before.recycle(); before = null; }
        }
    }

    private final class Bar extends Part {
        float part;
        @Override void paint(Canvas c, float w, float h) {
            fill(c, 0xFFD3CDBD, 0, 0, w, h);
            fill(c, ON, 0, 0, w * part, h);
        }
    }

    /** One line of the list. */
    static final class Row {
        String id, who, when, words;
        boolean fresh, thumb;
        Sign sign;
        Bitmap small;
    }

    private final class Line extends Part {
        final Row r;
        final boolean on;
        Line(Row r, boolean on) {
            this.r = r;
            this.on = on;
            setSelected(on);
            setContentDescription(r.who + ", " + r.when + ": " + r.words + (r.fresh ? ", New" : r.thumb ? ", Thumbs up" : ""));
        }

        @Override void paint(Canvas c, float w, float h) {
            fill(c, on ? ON : Color.WHITE, 0, 0, w, h);
            float in = on ? 7 : 3, right = in + 168, x = right + 26, end = w - 24;
            fill(c, SKY, in, in, right, h - in);
            if (r.small != null) {
                float s = Math.max((right - in) / r.small.getWidth(), (h - 2 * in) / r.small.getHeight());
                float cx = (in + right) / 2, cy = h / 2, bw = r.small.getWidth() * s / 2, bh = r.small.getHeight() * s / 2;
                c.save();
                c.clipRect(in, in, right, h - in);
                c.drawBitmap(r.small, null, new RectF(cx - bw, cy - bh, cx + bw, cy + bh), p);
                c.restore();
            } else if (r.sign != null) {
                p.setColor(ON);
                r.sign.draw(c, p, (in + right) / 2 - 32, h / 2 - 32, 64);
            }
            if (!on) frame(c, LINE, w, h);
            if (on) { end -= 72; ok(c, end, h / 2); end -= 20; }
            if (r.fresh) {
                end -= wide("New", BOLD, 34) + 28;
                tag(c, "New", 34, end, h / 2);
            } else if (r.thumb) {
                end -= 48;
                p.setColor(on ? Color.WHITE : GOOD);
                Sign.THUMB.draw(c, p, end, h / 2 - 24, 48);
            }
            end -= 22;
            float y = words(c, r.who, BOLD, 34, on ? Color.WHITE : INK, x, h / 2 - 25);
            words(c, r.when, MEDIUM, 30, on ? Color.WHITE : GREY, y + 16, h / 2 - 25);
            t.setTypeface(MEDIUM);
            t.setTextSize(38);
            words(c, TextUtils.ellipsize(r.words, t, end - x, TextUtils.TruncateAt.END), MEDIUM, 38, on ? Color.WHITE : INK, x, h / 2 + 24);
        }
    }

    private void put(View v, int x, int y, int w, int h) {
        LayoutParams p = new LayoutParams(px(w), px(h));
        p.leftMargin = px(x); p.topMargin = px(y); p.gravity = Gravity.TOP | Gravity.LEFT;
        if (v.getParent() == null) addView(v, p); else v.setLayoutParams(p);
    }

    private TextView text(CharSequence s, Typeface f, float size, int colour, int gravity, int x, int y, int w, int h) {
        TextView t = new TextView(getContext());
        t.setTypeface(f);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * k);
        t.setIncludeFontPadding(false);
        t.setTextColor(colour);
        t.setGravity(gravity);
        t.setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
        t.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
        t.setText(s);
        put(t, x, y, w, h);
        return t;
    }

    private int px(float v) { return Math.round(v * k); }

    private void start(boolean awake) {
        if (pane != null) pane.hang(null, "", false);
        pane = null;
        bar = null;
        song = address = digits = hint = null;
        strip = null;
        buttons = new Button[3];
        removeAllViews();
        setBackgroundColor(PAPER);
        setKeepScreenOn(awake);
    }

    /** Another app is in front. */
    void clear() { start(false); }

    // ------------------------------------------------------------ numbers

    /** where: null while no phone can connect. six: null while it is locked for so many minutes. */
    void numbers(String where, String six, long minutes) {
        int mid = Gravity.CENTER;
        if (digits == null) {
            start(true);
            text("Connect a phone", BOLD, 52, INK, mid, EDGE, 96, W - 2 * EDGE, 68);
            address = text("", MEDIUM, 36, INK, mid, EDGE, 186, W - 2 * EDGE, 96);
            address.setLineSpacing(0, 1.15f);
            digits = text("", BOLD, 210, INK, mid, EDGE, 290, W - 2 * EDGE, 250);
            hint = text("", MEDIUM, 36, GREY, mid, EDGE, 560, W - 2 * EDGE, 52);
        }
        if (where == null) {
            address.setText("");
            digits.setTextSize(TypedValue.COMPLEX_UNIT_PX, 64 * k);
            digits.setText("No phone can connect just now.");
            hint.setText("It tries again by itself. Back closes this.");
            return;
        }
        address.setText(six == null ? "" : "On the phone, open " + where + "\nand type these numbers:");
        digits.setTextSize(TypedValue.COMPLEX_UNIT_PX, (six == null ? 64 : 210) * k);
        digits.setText(six == null ? "Too many tries. Wait " + minutes + (minutes == 1 ? " minute." : " minutes.") : six.substring(0, 3) + " " + six.substring(3));
        hint.setText(six == null ? "Back closes this." : "They work once, for 5 minutes. Back closes this.");
    }

    // ------------------------------------------------------------ list

    /** count: messages below these rows. */
    void list(List<Row> rows, int on, String right, int below) {
        start(false);
        text("Messages", BOLD, 60, INK, Gravity.START | Gravity.CENTER_VERTICAL, EDGE, 26, 500, 76);
        text(right, MEDIUM, 38, INK, Gravity.END | Gravity.CENTER_VERTICAL, 540, 32, W - EDGE - 540, 64);
        if (rows.isEmpty()) {
            text("No messages yet", BOLD, 64, INK, Gravity.CENTER, EDGE, 250, W - 2 * EDGE, 84);
            text("New ones will show here.", MEDIUM, 42, GREY, Gravity.CENTER, EDGE, 344, W - 2 * EDGE, 60);
        }
        for (int i = 0; i < rows.size(); i++) {
            int y = 120 + i * 140;
            if (i == on) put(new Line(rows.get(i), true), 22, y - 4, W - 44, 134);
            else put(new Line(rows.get(i), false), EDGE, y, W - 2 * EDGE, 126);
        }
        if (below > 0) text(below + " more below", MEDIUM, 30, GREY, Gravity.START | Gravity.CENTER_VERTICAL, EDGE, 672, 500, 42);
        text("Back goes home", MEDIUM, 30, GREY, Gravity.END | Gravity.CENTER_VERTICAL, 740, 672, W - EDGE - 740, 42);
    }

    /** A small picture was read: draws the rows again. */
    void again() { for (int i = 0; i < getChildCount(); i++) if (getChildAt(i) instanceof Line) getChildAt(i).invalidate(); }

    // ------------------------------------------------------------ message

    /** shapes: width and height of each picture. Returns how large the pictures may be: {width, height}. */
    int[] message(Message m, String when, List<int[]> shapes) {
        start(false);
        boolean sings = m.play != null && m.play.kind.equals(Message.SONG);
        int below = sings ? 84 : 0, wide = 0, tall = TALL, room = TALL - 114 - below;
        float size;
        if (shapes.isEmpty()) {
            wide = m.play == null ? 0 : 300;
            size = fit(m.note, wide == 0 ? 104 : 72, column(wide), room);
        } else {
            // As large as it can be, but a long note must not become small: then the photo gives way.
            int best = 0, was = -1;
            size = 0;
            for (int most : new int[] {800, 720, 640, 560, 480, 400}) {
                int w = 0;
                for (int[] s : shapes) w = Math.max(w, Math.min(most, Math.round(s[0] * (float) TALL / s[1])));
                if (w == was) continue;
                was = w;
                float f = m.note.isEmpty() ? GOOD_SIZE : fit(m.note, 72, column(w), room);
                if (f > size || f < LEAST) { size = f; best = w; }
                if (f >= GOOD_SIZE) break;
            }
            wide = Math.max(160, best);
            tall = 0;
            for (int[] s : shapes) tall = Math.max(tall, Math.min(TALL, Math.round(wide * (float) s[1] / s[0])));
        }
        int left = EDGE + (wide == 0 ? 0 : wide + 36), w = W - EDGE - left;
        if (wide > 0) {
            pane = new Pane();
            pane.alone = shapes.isEmpty();
            pane.sign = m.play == null || sings && !pane.alone ? null : sings ? Sign.NOTE : Sign.PLAY;
            put(pane, EDGE, EDGE, wide, tall);
        }
        TextView who = text("From " + m.from, BOLD, 44, INK, Gravity.START | Gravity.CENTER_VERTICAL, left, 32, w, 54);
        who.setSingleLine(true);
        who.setEllipsize(TextUtils.TruncateAt.END);
        text(when, MEDIUM, 32, GREY, Gravity.START | Gravity.CENTER_VERTICAL, left, 86, w, 42).setSingleLine(true);
        TextView note = text(m.note, MEDIUM, Math.max(LEAST, size), INK, Gravity.START | Gravity.TOP, left, 146, w, room);
        note.setLineSpacing(0, 1.05f);
        if (size < LEAST && !m.note.isEmpty()) {        // only with 200 very wide letters
            note.setMaxLines(px(room) / note.getLineHeight());
            note.setEllipsize(TextUtils.TruncateAt.END);
        }
        if (sings) {
            song = text("", MEDIUM, 32, INK, Gravity.START | Gravity.CENTER_VERTICAL, left, 146 + room + 12, w, 44);
            song.setSingleLine(true);
            song.setEllipsize(TextUtils.TruncateAt.END);
            bar = new Bar();
            put(bar, left, 146 + room + 72, w, 12);
        }
        return new int[] {px(wide), px(tall)};
    }

    private static int column(int wide) { return W - 2 * EDGE - (wide == 0 ? 0 : wide + 36); }

    /** The largest size at which the note fits without cutting a word in two; below LEAST if it does not fit at all. */
    private float fit(String s, int most, int w, int h) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(MEDIUM);
        for (int size = most; size >= LEAST; size -= 2) {
            p.setTextSize(size * k);
            boolean cut = false;
            if (size > LEAST) for (String x : s.split("\\s+")) cut |= p.measureText(x) > w * k;
            if (cut) continue;
            StaticLayout l = StaticLayout.Builder.obtain(s, 0, s.length(), p, px(w)).setIncludePad(false).setLineSpacing(0, 1.05f)
                    .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE).setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
                    .setUseLineSpacingFromFallbacks(true).build();
            if (l.getHeight() <= px(h)) return size;
        }
        return LEAST - 1;
    }

    /** The photo in its place. count: "1 of 3", or nothing. */
    void picture(Bitmap b, String count, boolean fade) {
        if (pane != null) pane.hang(b, count, fade); else if (b != null) b.recycle();
    }

    /** The row of buttons, always in the same places. on: the chosen one. more: how many new ones are left. */
    void buttons(boolean sent, boolean plays, boolean playing, int on, int more) {
        int[][] at = plays ? new int[][] {{32, 560}, {612, 300}, {932, 316}} : new int[][] {{32, 800}, null, {852, 396}};
        for (int i = 0; i < 3; i++) {
            if (at[i] == null) continue;
            if (buttons[i] == null) buttons[i] = new Button();
            Button b = buttons[i];
            boolean o = i == on;
            if (i == THUMBS) b.say(Sign.THUMB, sent ? "Thumbs up sent" : "Thumbs up", "", o, sent);
            else if (i == PLAY) b.say(playing ? Sign.STOP : Sign.PLAY, playing ? "Stop" : "Play", "", o, false);
            else b.say(null, "Next", more > 0 ? Math.min(99, more) + " new" : "", o, false);
            put(b, at[i][0] - (o ? 8 : 0), 588 - (o ? 8 : 0), at[i][1] + (o ? 16 : 0), o ? 116 : 100);
        }
    }

    /** The line about the song. part: how far it is, or less than 0 for no bar. */
    void song(String s, float part) {
        if (song != null) song.setText(s);
        bar(part);
        if (bar != null) bar.setVisibility(part < 0 ? INVISIBLE : VISIBLE);
    }

    void bar(float part) {
        if (bar == null) return;
        bar.part = Math.max(0, Math.min(1, part));
        bar.invalidate();
    }

    // ------------------------------------------------------------ said, film

    void said(boolean thumb, String head, String more) {
        start(false);
        if (thumb) {
            Part p = new Part() { @Override void paint(Canvas c, float w, float h) { this.p.setColor(GOOD); Sign.THUMB.draw(c, this.p, 0, 0, w); } };
            put(p, (W - 250) / 2, 122, 250, 250);
        }
        text(head, BOLD, 92, INK, Gravity.CENTER, EDGE, thumb ? 402 : 230, W - 2 * EDGE, 116);
        text(more, MEDIUM, 46, GREY, Gravity.CENTER, EDGE, thumb ? 524 : 360, W - 2 * EDGE, 64);
    }

    /** A video on the whole screen. Its Stop button lies below, and comes and goes. */
    SurfaceView film() {
        start(true);
        setBackgroundColor(Color.BLACK);
        SurfaceView v = new SurfaceView(getContext());
        put(v, 0, 0, W, H);
        FrameLayout s = new FrameLayout(getContext());
        s.setBackgroundColor(PAPER);
        put(s, 0, H - 140, W, 140);
        strip = s;
        buttons[PLAY] = new Button();
        buttons[PLAY].say(Sign.STOP, "Stop", "", true, false);
        LayoutParams p = new LayoutParams(px(380), px(108));
        p.leftMargin = px(32); p.topMargin = px(16); p.gravity = Gravity.TOP | Gravity.LEFT;
        s.addView(buttons[PLAY], p);
        bar = new Bar();
        p = new LayoutParams(px(W - 450 - 32), px(16));
        p.leftMargin = px(450); p.topMargin = px(62); p.gravity = Gravity.TOP | Gravity.LEFT;
        s.addView(bar, p);
        return v;
    }

    /** The whole video in the middle, never stretched. */
    void shape(View film, int w, int h) {
        if (w <= 0 || h <= 0) return;
        float s = Math.min(W / (float) w, H / (float) h);
        int fw = Math.round(w * s), fh = Math.round(h * s);
        put(film, (W - fw) / 2, (H - fh) / 2, fw, fh);
    }

    void strip(boolean on) { if (strip != null) strip.setVisibility(on ? VISIBLE : INVISIBLE); }

    // ------------------------------------------------------------ for the checks

    /** What a person can read now, in order. */
    List<String> says() {
        List<String> l = new ArrayList<>();
        says(this, l);
        return l;
    }

    private static void says(android.view.ViewGroup g, List<String> l) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v.getVisibility() != VISIBLE || v instanceof SurfaceView) continue;
            if (v instanceof android.view.ViewGroup) says((android.view.ViewGroup) v, l);
            else if (v instanceof TextView) { if (((TextView) v).length() > 0) l.add(((TextView) v).getText().toString()); }
            else if (v.getContentDescription() != null) l.add((v.isSelected() ? "[" : "") + v.getContentDescription() + (v.isSelected() ? "]" : ""));
        }
    }
}
