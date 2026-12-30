package ca.grandroid.hy300.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Layout;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.RelativeSizeSpan;
import android.text.style.TypefaceSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;

/**
 * Draws the screens: home and More, the week's weather, what is connected, video list, message, steps, photo, fireplace. Home and More are made
 * of Pieces, the others of plain text views on a light background; a photo is drawn on black. Sizes are for a 1280 wide picture and scale with it.
 */
final class Screens extends FrameLayout {
    static final int W = Logic.W, H = Logic.H, EDGE = Logic.EDGE, ROWS = 5, SHADE = 32;
    static final int BG = 0xFFF3F3EF, CARD = Color.WHITE, INK = 0xFF16181C, GREY = 0xFF50555D,
            LINE = 0xFFA9ADB3, PAPER = 0xFFF5F1E7, ON = 0xFF0B3D91;
    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    private final float k;
    private TextView[] buttons = new TextView[0];
    private int[] row = new int[0];     // what each button stands for
    private IntConsumer onPress = i -> { };
    private TextView clock, corner, words;
    private int selected;
    private final Paint smooth = new Paint(Paint.FILTER_BITMAP_FLAG);
    private Bitmap photo;

    Screens(Context c, int widthPx) {
        super(c);
        k = widthPx / (float) W;
        setBackgroundColor(BG);
    }

    void onPress(IntConsumer f) { onPress = f; }
    int selected() { return selected; }

    // ------------------------------------------------------------ home

    private final Map<String, Bitmap> drawn = new HashMap<>();   // the app's own pictures that are in memory
    private final List<Piece> pieces = new ArrayList<>();
    private Consumer<String> onPiece = x -> { };
    private Function<String, Bitmap> pictures = n -> null;
    private String chosen;
    private Piece.Slide hung;           // the photos in the frame, while another page without photos is up
    private TextView day, date, name;
    private boolean four;               // buttons in the row at the bottom, not three

    /** f: opens a button. p: reads one of the app's own pictures. */
    void onPiece(Consumer<String> f, Function<String, Bitmap> p) { onPiece = f; pictures = p; }

    /** The home screen, or its More page. All its buttons, always in the same places. source: a small line about the weather, or null. */
    void home(boolean more, boolean four, boolean weather, String source) {
        start(0);
        this.four = four;
        setBackgroundColor(PAPER);
        if (more) {
            clock = text("", 84, Piece.INK, Gravity.END | Gravity.CENTER_VERTICAL, W - 32 - 400, 14, 400, 108);
            if (source != null) text(source, 24, GREY, Gravity.START | Gravity.CENTER_VERTICAL, 332, 28, 560, 74);
        } else {
            clock = text("", 108, Piece.INK, Gravity.START | Gravity.CENTER_VERTICAL, 925, 166, 330, 140);
            day = text("", 52, Piece.INK, Gravity.START | Gravity.CENTER_VERTICAL, 928, 290, 326, 70);
            date = text("", 42, Piece.INK, Gravity.START | Gravity.CENTER_VERTICAL, 928, 349, 326, 60);
            day.setTypeface(Piece.BOLD);
            name = text("", 32, Piece.INK, Gravity.START | Gravity.CENTER_VERTICAL, 928, 3, 320, 38);
            name.setTypeface(Piece.BOLD);
        }
        clock.setTypeface(Piece.BOLD);
        clock.setLetterSpacing(-0.037f);
        for (String id : more ? Board.MORE_PAGE : Board.page(four, weather)) {
            Piece p = add(id);
            if (id.equals(Board.PHOTO)) { p.hang(hung, false); hung = null; }
        }
    }

    private Piece add(String id) {
        Piece p = new Piece(getContext(), id, k);
        p.setOnClickListener(v -> { choose(id); onPiece.accept(id); });   // a mouse or touch works too
        pieces.add(p);
        put(p, Board.place(id, id.equals(Board.PHOTO), four));
        return p;
    }

    private void put(View v, int[] at) {
        LayoutParams p = new LayoutParams(px(at[2]), px(at[3]));
        p.leftMargin = px(at[0]); p.topMargin = px(at[1]); p.gravity = Gravity.TOP | Gravity.LEFT;
        if (v.getParent() == null) addView(v, p); else v.setLayoutParams(p);
    }

    Piece piece(String id) {
        for (Piece p : pieces) if (p.id.equals(id)) return p;
        return null;
    }

    /** Exactly one is chosen, always. The frame draws itself smaller when it is not. */
    void choose(String id) {
        chosen = id;
        for (Piece p : pieces) {
            boolean on = p.id.equals(id);
            p.choose(on);
            if (!p.id.equals(Board.PHOTO)) put(p, Board.place(p.id, on, four));
        }
    }

    void picture(String id, String name) {
        Piece p = piece(id);
        if (p != null) p.picture(name == null ? null : drawn(name));
    }

    private Bitmap drawn(String name) { return drawn.computeIfAbsent(name, pictures); }

    /** The photos in the frame, or null. They stay while other pages without photos are up. */
    void hang(Piece.Slide s, boolean fade) {
        Piece p = piece(Board.PHOTO);
        if (p != null) p.hang(s, fade);
        else if (s != null) s.recycle();
    }

    Piece.Slide hanging() {
        Piece p = piece(Board.PHOTO);
        return p != null ? p.hanging() : hung;
    }

    /** Gives back the photos in the frame. */
    private void takeDown() {
        Piece p = piece(Board.PHOTO);
        if (p != null) p.hang(null, false);
        if (hung != null) hung.recycle();
        hung = null;
    }

    /** Another app is in front: only the words are kept in memory. */
    void forget() {
        takeDown();
        for (Piece p : pieces) p.picture(null);
        drawn.clear();
    }

    /** The day is "Sunday". The date is "27 December", or "27 Dec" on the same line if the weather needs the place below. All may be empty. */
    void time(String s, String day, String date, String dateShort) {
        if (clock == null) return;
        clock.setText(small(s, 1 / 3f));
        fit(clock, this.day == null ? 84 : 108);
        if (this.day == null) return;
        boolean one = piece(Board.WEATHER) != null;
        SpannableStringBuilder b = new SpannableStringBuilder(day);
        if (one && !day.isEmpty()) {
            b.append(" ").append(dateShort);
            b.setSpan(new TypefaceSpan(MEDIUM), day.length(), b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        this.day.setText(b);
        fit(this.day, one ? 44 : 52);
        this.date.setText(one ? "" : date);
        fit(this.date, 42);
        put(clock, new int[] {925, one ? 157 : 175, 330, 140});
        put(this.day, new int[] {928, one ? 268 : 290, 326, 70});
    }

    /** What this projector is called, above the rows on the home screen; empty if it has no name. */
    void name(String s) {
        if (name == null || s.contentEquals(name.getText())) return;
        name.setText(s);
        fit(name, 32);
    }

    /** On the weather button, if it is there. w: null if it is not known. */
    void sky(Weather w) {
        Piece p = piece(Board.WEATHER);
        if (p == null) return;
        boolean now = w != null && w.degrees != null;
        p.picture(!now || w.icon == null ? null : drawn("weather-" + w.icon));
        p.say(now ? w.degrees : "Weather", !now || w.words == null ? "" : w.words, false, false, 0);
    }

    // ------------------------------------------------------------ the week's weather

    /** All the days on one screen, and one button: Home. w: null if it is not known. */
    void week(Weather w) {
        start(0);
        setBackgroundColor(PAPER);
        TextView title = text(w == null || w.place == null ? "Weather" : w.place, 54, Piece.INK, Gravity.START | Gravity.CENTER_VERTICAL, 340, 28, 500, 74);
        title.setTypeface(Piece.BOLD);
        fit(title, 54);
        clock = text("", 84, Piece.INK, Gravity.END | Gravity.CENTER_VERTICAL, W - 32 - 400, 14, 400, 108);
        clock.setTypeface(Piece.BOLD);
        clock.setLetterSpacing(-0.037f);
        List<Weather.Day> days = w == null ? new ArrayList<>() : w.days;
        int n = days.size(), gap = 8, all = W - 64, top = 132, high = 506;
        if (n == 0) text("The forecast is not here yet.\nIt will come by itself.", 52, INK, Gravity.CENTER, 32, top, all, high);
        else text("Environment and Climate Change Canada", 24, GREY, Gravity.START | Gravity.CENTER_VERTICAL, 32, 650, all, 42);
        int wide = n == 0 ? 0 : Math.min(240, (all - (n - 1) * gap) / n);
        for (int i = 0; i < n; i++) {
            Weather.Day d = days.get(i);
            int x = 32 + i * (wide + gap), in = wide - 16;
            put(box(Color.WHITE, i == 0 ? 6 : 3, i == 0 ? Piece.INK : Piece.LINE), new int[] {x, top, wide, high});
            line(d.name, 48, Piece.BOLD, INK, x + 8, top + 12, in, 64);
            Bitmap b = d.icon == null ? null : drawn("weather-" + d.icon);
            if (b != null) {
                ImageView v = new ImageView(getContext());
                v.setImageBitmap(b);
                put(v, new int[] {x + (wide - 130) / 2, top + 84, 130, 113});
            }
            if (d.words != null) text(d.words, 34, INK, Gravity.CENTER, x + 8, top + 206, in, 88);
            if (d.degrees != null) line(d.degrees, 80, Piece.BOLD, INK, x + 8, top + 296, in, 100);
            if (d.night != null) {
                line("Night", 32, MEDIUM, GREY, x + 8, top + 398, in, 40);
                line(d.night, 48, MEDIUM, GREY, x + 8, top + 434, in, 60);
            }
        }
        add(Board.HOME).say("Home", "", false, false, 0);
        choose(Board.HOME);
    }

    // ------------------------------------------------------------ what is connected

    /** What is paired, to read, and two buttons below: 0 is Home, 1 is Android's own Bluetooth page. */
    void devices(boolean bluetooth, List<Devices.One> all, int sel) {
        start(2);
        setBackgroundColor(PAPER);
        TextView title = text("Bluetooth", 54, Piece.INK, Gravity.START | Gravity.CENTER_VERTICAL, 32, 20, 500, 74);
        title.setTypeface(Piece.BOLD);
        clock = text("", 84, Piece.INK, Gravity.END | Gravity.CENTER_VERTICAL, W - 32 - 400, 6, 400, 100);
        clock.setTypeface(Piece.BOLD);
        clock.setLetterSpacing(-0.037f);
        int top = 116, high = 84, step = 92, n = Math.min(Devices.ROOM, all.size());
        if (n == 0) text(bluetooth ? "Nothing is paired yet." : "Bluetooth is off.", 52, INK, Gravity.CENTER, 32, top, W - 64, 5 * step);
        for (int i = 0; i < n; i++) {
            Devices.One d = all.get(i);
            int y = top + i * step;
            put(box(Color.WHITE, 3, Piece.LINE), new int[] {32, y, W - 64, high});
            put(d.on ? box(Piece.GOOD, 0, 0) : box(Color.WHITE, 5, Piece.OFF), new int[] {56, y + 28, 28, 28});
            TextView name = text(d.name, 42, INK, Gravity.START | Gravity.CENTER_VERTICAL, 108, y, 600, high);
            if (d.on) name.setTypeface(Piece.BOLD);
            fit(name, 42);
            TextView says = text(d.says(), 36, d.on ? d.battery >= 0 && d.battery <= Devices.LOW ? Piece.RED : INK : GREY,
                    Gravity.END | Gravity.CENTER_VERTICAL, 720, y, W - 32 - 24 - 720, high);
            fit(says, 36);
        }
        if (all.size() > n) text("and " + (all.size() - n) + " more", 30, GREY, Gravity.END | Gravity.CENTER_VERTICAL, 720, 590, W - 32 - 720, 96);
        button(0, 0, "Home", 42, Gravity.CENTER, 32, 596, 260, 92);
        button(1, 1, bluetooth ? "Add a device" : "Turn it on", 42, Gravity.CENTER, 308, 596, 380, 92);
        select(sel);
    }

    private View box(int colour, int thick, int line) {
        View v = new View(getContext());
        GradientDrawable g = new GradientDrawable();   // no corner radius: square
        g.setColor(colour);
        if (thick > 0) g.setStroke(px(thick), line);
        v.setBackground(g);
        return v;
    }

    /** One line in the middle of this place; smaller if it would be too wide. */
    private void line(String s, int size, Typeface f, int colour, int x, int y, int w, int h) {
        TextView t = text(s, size, colour, Gravity.CENTER, x, y, w, h);
        t.setTypeface(f);
        fit(t, size);
    }

    /** This size, or the largest at which the line fits. */
    private void fit(TextView t, int size) {
        t.setSingleLine(true);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * k);
        float w = Layout.getDesiredWidth(t.getText(), t.getPaint()), most = t.getLayoutParams().width - px(4);
        if (w > most) t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * k * most / w);
    }

    // ------------------------------------------------------------ list

    /** names[i] and notes[i] describe row i; five rows are shown, starting at "first". */
    void list(String title, String count, String[] names, String[] notes, int first, int sel) {
        int n = Math.min(ROWS, names.length - first);
        start(n);
        text(title, 64, INK, Gravity.START | Gravity.CENTER_VERTICAL, EDGE, 24, 700, 96);
        text(count, 40, GREY, Gravity.END | Gravity.CENTER_VERTICAL,
                760, 24, W - EDGE - 760, 96);
        int top = 136, h = 96, gap = 12;
        for (int i = 0; i < n; i++) {
            int y = top + i * (h + gap);
            TextView b = button(i, first + i, names[first + i], 46, Gravity.START | Gravity.CENTER_VERTICAL,
                    EDGE, y, W - 2 * EDGE, h);
            b.setSingleLine(true);
            b.setEllipsize(TextUtils.TruncateAt.END);
            b.setPadding(px(28), 0, px(330), 0);
            TextView note = text(notes[first + i], 34, GREY, Gravity.END | Gravity.CENTER_VERTICAL,
                    W - EDGE - 320, y, 292, h);
            b.setTag(note);
        }
        select(sel - first);
    }

    // ------------------------------------------------------------ message

    void message(String head, String more, String press) {
        start(1);
        text(head, 72, INK, Gravity.CENTER, EDGE, 120, W - 2 * EDGE, 200);
        text(more, 44, GREY, Gravity.CENTER | Gravity.TOP, 140, 330, W - 280, 170);
        button(0, 0, press, 56, Gravity.CENTER, (W - 420) / 2, 520, 420, 128);
        select(0);
    }

    /** Its logo above the message. */
    void youtube() { put(new YouTubeMark(getContext()), new int[] {(W - 156) / 2, 52, 156, 110}); }

    // ------------------------------------------------------------ steps

    /** Numbered steps to read, and a small line below. No buttons: only Back leads away. */
    void steps(String title, String[] steps, String last) {
        start(0);
        text(title, 64, INK, Gravity.START | Gravity.CENTER_VERTICAL, EDGE + 112, 24, W - 2 * EDGE - 112, 96);
        put(new AirPlayMark(getContext()), new int[] {EDGE, 24, 84, 96});
        int top = 144, h = 144;
        for (int i = 0; i < steps.length; i++) {
            text(String.valueOf(i + 1), 72, ON, Gravity.START | Gravity.CENTER_VERTICAL, EDGE, top + i * h, 80, h);
            text(steps[i], 56, INK, Gravity.START | Gravity.CENTER_VERTICAL, EDGE + 88, top + i * h, W - 2 * EDGE - 88, h);
        }
        text(last, 40, GREY, Gravity.START | Gravity.CENTER_VERTICAL, EDGE + 88, 600, W - 2 * EDGE - 88, 72);
    }

    // ------------------------------------------------------------ photo

    /**
     * The whole picture on black, with a few words in the corner or null. It stays here until
     * the next screen or photo and is then given back. awake: the projector must not go to sleep.
     */
    void photo(Bitmap b, String say, boolean awake) {
        Bitmap before = photo;
        takeDown();
        photo = null;                   // start() must not give it back if it is the same one
        start(0);
        photo = b;
        if (before != null && before != b) before.recycle();
        setBackgroundColor(Color.BLACK);
        setKeepScreenOn(awake);
        words(say);
    }

    Bitmap photo() { return photo; }

    /**
     * The time at a photo: in the black to the left of it, or on it with a soft shadow.
     * widest: the longest times there are. right, up: how far it has moved from its corner.
     */
    void corner(String time, String[] widest, int right, int up) {
        if (corner != null) removeView(corner);
        corner = null;
        if (time.isEmpty() || photo == null) return;
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(MEDIUM);
        p.setTextSize(Frame.BESIDE);
        float most = 0;
        for (String w : widest) most = Math.max(most, Layout.getDesiredWidth(small(w, 0.5f), p));
        int margin = (int) Photos.place(photo.getWidth(), photo.getHeight(), W, H)[0];
        int[] at = Frame.clock(margin, (int) Math.ceil(most), right);
        int wide = (int) Math.ceil(most * at[0] / Frame.BESIDE), high = at[0] * 5 / 4;
        // The view is larger than the words, so that the shadow is not cut off.
        corner = text(small(time, 0.5f), at[0], Color.WHITE, Gravity.START | Gravity.CENTER_VERTICAL,
                at[1] - SHADE, H - Frame.ROOM - high - up - SHADE, wide + 2 * SHADE, high + 2 * SHADE);
        corner.setPadding(px(SHADE), px(SHADE), 0, px(SHADE));
        corner.setSingleLine(true);
        if (at[2] == 1) corner.setShadowLayer(px(14), 0, px(2), 0xFF000000);
    }

    /** A time with a small PM. */
    private static CharSequence small(String s, float part) {
        SpannableString b = new SpannableString(s);
        int[] pm = Logic.pm(s);
        if (pm[0] < pm[1]) b.setSpan(new RelativeSizeSpan(part), pm[0], pm[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return b;
    }

    @Override protected void dispatchDraw(Canvas c) {
        if (photo != null) {
            float[] p = Photos.place(photo.getWidth(), photo.getHeight(), getWidth(), getHeight());
            c.drawBitmap(photo, null, new RectF(p[0], p[1], p[2], p[3]), smooth);
        }
        super.dispatchDraw(c);
    }

    // ------------------------------------------------------------ fireplace

    /** A video of any kind, full screen. */
    void fire(View v) {
        takeDown();
        start(0);
        setBackgroundColor(Color.BLACK);
        setKeepScreenOn(true);
        addView(v, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    /** A few words low on the video, or none. */
    void words(String s) {
        if (words != null) removeView(words);
        words = s == null ? null : text(s, 40, Color.WHITE, Gravity.CENTER, EDGE, H - 40 - 80, 560, 80);
        if (words != null) words.setBackgroundColor(Color.BLACK);
    }

    // ------------------------------------------------------------ parts

    private void start(int n) {
        Piece frame = piece(Board.PHOTO);
        if (frame != null) hung = frame.release();
        pieces.clear();
        chosen = null;
        day = date = name = null;
        removeAllViews();
        if (photo != null) photo.recycle();
        photo = null;
        setBackgroundColor(BG);
        setKeepScreenOn(false);
        clock = corner = words = null;
        buttons = new TextView[n];
        row = new int[n];
        selected = 0;
    }

    /** Exactly one button is highlighted, always. */
    void select(int at) {
        if (buttons.length == 0) return;
        selected = Logic.clamp(at, buttons.length);
        for (int i = 0; i < buttons.length; i++) paint(buttons[i], i == selected);
        if (!buttons[selected].isFocused()) buttons[selected].requestFocus();
    }

    private void paint(TextView b, boolean on) {
        GradientDrawable d = (GradientDrawable) b.getBackground();  // no corner radius: square
        d.setColor(on ? ON : CARD);
        d.setStroke(px(on ? 8 : 3), on ? INK : LINE);
        b.setTextColor(on ? Color.WHITE : INK);
        if (b.getTag() instanceof TextView) ((TextView) b.getTag()).setTextColor(on ? Color.WHITE : GREY);
    }

    private TextView button(int i, int stands, CharSequence s, int size, int gravity, int x, int y, int w, int h) {
        TextView b = text(s, size, INK, gravity, x, y, w, h);
        b.setBackground(new GradientDrawable());
        b.setPadding(px(16), 0, px(16), 0);
        b.setFocusable(true);
        b.setFocusableInTouchMode(true);
        b.setDefaultFocusHighlightEnabled(false);
        b.setSoundEffectsEnabled(false);
        // A mouse or touch works too: it moves the same highlight.
        b.setOnFocusChangeListener((v, has) -> { if (has && selected != i && i < buttons.length && buttons[i] == v) select(i); });
        b.setOnClickListener(v -> onPress.accept(row[i]));
        buttons[i] = b;
        row[i] = stands;
        return b;
    }

    void press() {
        if (chosen != null) onPiece.accept(chosen);
        else if (buttons.length > 0) onPress.accept(row[selected]);
    }

    private TextView text(CharSequence s, int size, int color, int gravity, int x, int y, int w, int h) {
        TextView t = new TextView(getContext());
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * k);
        t.setTypeface(MEDIUM);  // all of it: thin letters do not carry across a room
        t.setIncludeFontPadding(false);
        t.setTextColor(color);
        t.setGravity(gravity);
        t.setText(s);
        LayoutParams p = new LayoutParams(px(w), px(h));
        p.leftMargin = px(x); p.topMargin = px(y); p.gravity = Gravity.TOP | Gravity.LEFT;
        addView(t, p);
        return t;
    }

    private int px(int v) { return Math.round(v * k); }

    @Override public View focusSearch(View from, int direction) { return from; }  // the arrows are handled in HomeActivity
}
