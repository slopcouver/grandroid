package ca.grandroid.lean;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;
import ca.grandroid.wii.Names;

/** The picture of Connect.java. Drawn for 1280 x 720 and scaled. Deep blue with white words, so it reads on a lit wall. */
final class ConnectView extends View {
    private static final int DEEP = 0xff0b2346, BOX = 0xff173a6b, WHITE = 0xffffffff, YELLOW = 0xffffd257, RED = 0xffe8402c, INK = 0xff10202c;
    /** In the order of Names.COLOURS. */
    static final int[] SHELL = {0xfff6f6f4, 0xff2f9fe6, 0xfff58db8, 0xff14181e, 0xffd8322b};
    static final int LOW = 25;                             // of 100; fresh batteries read about 75
    private final Connect now;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    float time;
    ConnectView(Context c, Connect now) { super(c); this.now = now; }

    @Override protected void onDraw(Canvas c) {
        c.drawColor(DEEP);
        float u = Math.min(getWidth() / 1280f, getHeight() / 720f);
        c.save();
        c.translate((getWidth() - 1280 * u) / 2, (getHeight() - 720 * u) / 2);
        c.scale(u, u);
        switch (now.at) {
            case LIST: list(c); break;
            case FOUND: remote(c, false, SHELL[now.foundColour]); big(c, "Found it", now.found.isEmpty() ? "" : now.found); break;
            case NOTHING: remote(c, true, WHITE); big(c, "Nothing found yet", ""); button(c, "Look again", 560, 500, 400, true); break;
            case ASK: big(c, "Android asks first", "Please choose Allow"); button(c, "Ask again", 560, 500, 400, true); break;
            case PLACE: big(c, "Location is off", "Turn it on in Settings"); button(c, "Look again", 560, 500, 400, true); break;
            default:
                remote(c, true, WHITE);
                text(c, "Press the small", 560, 200, 72, WHITE); text(c, "red button once", 560, 286, 72, WHITE);
                text(c, "Looking" + "...".substring(0, 1 + (int) (time * .8f) % 3), 560, 400, 52, YELLOW);
                button(c, "Stop", 560, 500, 400, true);
        }
        c.restore();
    }
    private void big(Canvas c, String one, String two) { text(c, one, 560, 260, 76, WHITE); text(c, two, 560, 350, 56, YELLOW); }

    /** The back of a remote with its battery cover off, and where the red button is: just below the batteries. */
    private void remote(Canvas c, boolean point, int shell) {
        box(c, 176, 46, 384, 674, 0xff8fb2dc); box(c, 180, 50, 380, 670, shell);
        box(c, 204, 250, 356, 640, 0xff56616e);
        for (int i = 0; i < 2; i++) { float x = 214 + i * 70; box(c, x, 266, x + 62, 560, i == 0 ? 0xffd9a441 : 0xffc58f2e); box(c, x, i == 0 ? 266 : 514, x + 62, i == 0 ? 312 : 560, INK); }
        p.setColor(RED); c.drawCircle(280, 602, 19, p);
        if (!point) return;
        float g = 34 + 5 * (float) Math.sin(time * 2.2f);   // a slow, small pulse; nothing flashes
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(8); p.setColor(YELLOW); c.drawCircle(280, 602, g, p); p.setStyle(Paint.Style.FILL);
        box(c, 382, 592, 480, 612, YELLOW);
        path.reset(); path.moveTo(336, 602); path.lineTo(392, 566); path.lineTo(392, 638); path.close(); c.drawPath(path, p);
    }

    private void list(Canvas c) {
        text(c, "Wii Remotes", 72, 104, 64, WHITE);
        int n = now.rows.size(), from = Math.max(0, Math.min(now.row, n - 1) - 2);
        for (int i = from; i < Math.min(n, from + 3); i++) row(c, now.rows.get(i), 150 + (i - from) * 134, i == now.row);
        if (n == 0) text(c, "None is on", 72, 250, 52, YELLOW);
        button(c, "Connect another", 72, 584, 480, now.row >= n && now.side == 0);
        button(c, "Done", 900, 584, 308, now.row >= n && now.side == 1);
    }
    private void row(Canvas c, Connect.Row r, float y, boolean here) {
        box(c, 72, y, 1208, y + 112, BOX);
        boolean choosing = here && now.choosing;
        lying(c, 92, y + 24, SHELL[choosing ? now.choice : r.colour], r.lights);
        if (choosing) {
            String name = Names.COLOURS[now.choice];
            box(c, 326, y + 10, 690, y + 102, DEEP);
            triangle(c, 354, y + 56, -1); triangle(c, 662, y + 56, 1);
            p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(52);
            text(c, name, 508 - p.measureText(name) / 2, y + 74, 52, YELLOW);
            text(c, "A or OK keeps it", 724, y + 72, 40, WHITE);
            return;
        }
        text(c, r.name, 326, y + 74, 52, WHITE);
        battery(c, 562, y + 34, r.battery);
        small(c, "Colour", 712, y, 210, here && now.side == 0);
        small(c, "Buzz it", 962, y, 218, here && now.side == 1);
    }
    /** A small remote in its own colour, on its side, with its four lights as they really are. */
    private void lying(Canvas c, float x, float y, int shell, int lights) {
        box(c, x - 3, y - 3, x + 209, y + 67, 0xff8fb2dc); box(c, x, y, x + 206, y + 64, shell);
        int key = shell == SHELL[3] ? 0xff8d99a8 : 0xff39434f;
        box(c, x + 12, y + 26, x + 48, y + 38, key); box(c, x + 24, y + 14, x + 36, y + 50, key);
        p.setColor(key); c.drawCircle(x + 66, y + 32, 9, p);
        box(c, x + 86, y + 14, x + 198, y + 50, 0xff0a1420);
        for (int k = 0; k < 4; k++) box(c, x + 92 + k * 26, y + 21, x + 114 + k * 26, y + 43, (lights >> k & 1) == 1 ? 0xff6fd0ff : 0xff2b3a4c);
    }
    /** Full is about 75 of 100, which is what fresh batteries read. */
    private void battery(Canvas c, float x, float y, int full) {
        if (full < 0) return;
        box(c, x, y, x + 96, y + 44, WHITE); box(c, x + 96, y + 13, x + 104, y + 31, WHITE); box(c, x + 5, y + 5, x + 91, y + 39, DEEP);
        box(c, x + 9, y + 9, x + 9 + 78 * Math.max(.08f, Math.min(1, full / 75f)), y + 35, full < LOW ? YELLOW : 0xff69c94f);
    }
    private void small(Canvas c, String s, float x, float y, float w, boolean here) { key(c, s, x, y + 20, w, 72, 38, here); }
    private void button(Canvas c, String s, float x, float y, float w, boolean here) { key(c, s, x, y, w, 96, 50, here); }
    private void key(Canvas c, String s, float x, float y, float w, float h, float size, boolean here) {
        box(c, x, y, x + w, y + h, here ? YELLOW : DEEP);
        if (!here) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(0xff8fb2dc); c.drawRect(x + 2, y + 2, x + w - 2, y + h - 2, p); p.setStyle(Paint.Style.FILL); }
        p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(size);
        text(c, s, x + (w - p.measureText(s)) / 2, y + h / 2 + size * .36f, size, here ? INK : WHITE);
    }
    private void triangle(Canvas c, float x, float y, int way) { p.setColor(YELLOW); path.reset(); path.moveTo(x + way * 18, y); path.lineTo(x - way * 12, y - 24); path.lineTo(x - way * 12, y + 24); path.close(); c.drawPath(path, p); }
    private void box(Canvas c, float l, float t, float r, float b, int colour) { p.setColor(colour); c.drawRect(l, t, r, b, p); }
    private void text(Canvas c, String s, float x, float y, float size, int colour) { p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(size); p.setColor(colour); c.drawText(s, x, y, p); }
}
