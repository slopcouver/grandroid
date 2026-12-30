package ca.grandroid.lean;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Typeface;

/** Boots and Feathers' words, over the 3D picture. The word for now is in a box the colour of the boot that moves. Drawn for 1280 x 720 and scaled. */
final class DanceView extends Words {

    /** What to say at one moment, copied so the drawing thread and the screen never share anything. */
    static final class Now {
        final Dance.Phase phase; final String[] words = new String[4], options; final int lit, foot, way, in, row, side, speed, eight; final String left, right; final boolean sit, help;
        Now(Dance g) {
            phase = g.phase; options = g.options(); row = g.row; side = g.side; speed = g.speed; sit = g.sit; eight = g.eight; in = g.in();
            int c = g.count(), at = Math.max(0, c) % Steps.COUNTS, line = at / 4;
            for (int i = 0; i < 4; i++) words[i] = Steps.SAY[line * 4 + i];
            lit = c < 0 || in > 0 || g.over() ? -1 : at % 4; foot = lit < 0 ? -1 : foot(at); way = lit < 0 ? 0 : Steps.WAY[line];
            int next = line + 1;
            boolean last = g.learning() ? next % 2 == 0 : next == 8 && c / Steps.COUNTS == Dance.TIMES - 1;
            left = in > 0 ? "first: " + Steps.LINE[line] : g.over() || last ? "" : "next: " + Steps.LINE[next % 8];
            right = c < 0 ? "" : g.learning() ? g.together() ? "Now together" : "Watch" : c / Steps.COUNTS + 1 + " of " + Dance.TIMES;
            help = in > 0;
        }
        /** While a sway is held, it is still the same foot's. */
        private static int foot(int at) { while (at > 0 && Steps.SAY[at].isEmpty()) at--; return Steps.FOOT[at]; }
        @Override public String toString() { return phase + "|" + lit + "|" + foot + "|" + way + "|" + in + "|" + row + "|" + side + "|" + speed + "|" + sit + "|" + left + "|" + right + "|" + help + "|" + String.join(",", words) + "|" + String.join(",", options); }
    }
    private Now n;
    private String big, small;
    DanceView(Context c) { super(c); }
    void show(Now now) { n = now; invalidate(); }
    void tell(String a, String b) { big = a; small = b; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        c.save();
        c.scale(getWidth() / 1280f, getHeight() / 720f);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        if (big != null) { box(c, 0, 470, 1280, 720, BAND); middle(c, big, 640, 570, 76, WHITE); middle(c, small, 640, 650, 40, RIGHT); }
        else if (n != null) switch (n.phase) {
            case READY: box(c, 0, 0, 1280, 250, BAND); text(c, "Clear the floor. Shoes on.", EDGE, 92, 60, WHITE); text(c, "A chair or counter in reach.", EDGE, 176, 60, WHITE); options(c, 77, true); break;
            case CHOOSE:
                box(c, 0, 0, 1280, 274, BAND);
                pair(c, "Speed", "Slow", "Medium", n.speed, 14, n.row == 0);
                pair(c, "How", "Standing", "Sitting", n.sit ? 1 : 0, 100, n.row == 1);
                options(c, 186, n.row == 2);
                break;
            case ASK: title(c, n.eight < 3 ? "That's " + new String[] {"one", "two", "three"}[n.eight] + " of four." : "That's all of it."); break;
            case PAUSE: title(c, "Waiting for you."); break;
            case REST: title(c, "Rest, or dance again?"); break;
            default: dance(c);
        }
        c.restore();
    }
    private void title(Canvas c, String s) { box(c, 0, 0, 1280, 194, BAND); text(c, s, EDGE, 80, 64, WHITE); options(c, 106, true); }

    private void dance(Canvas c) {
        box(c, 0, 0, 1280, 206, BAND);
        if (n.in > 0) { for (int i = 1; i <= 4; i++) word(c, "" + (i + 4), 418 + (i - 1) * 128, 112, i == n.in, WHITE); }
        else {
            float size = size(n.words), gap = size * .52f, x = 0;
            for (String w : n.words) x += width(w, size) + gap;
            x = (1280 - x + gap) / 2;
            p.setTextSize(size);
            for (int i = 0; i < 4; i++) { word(c, n.words[i], x, size, i == n.lit, n.foot == 1 ? RIGHT : n.foot == 0 ? LEFT : WHITE); x += width(n.words[i], size) + gap; }
        }
        text(c, n.left, EDGE, 184, 46, WHITE);
        p.setTextSize(46); text(c, n.right, 1280 - EDGE - p.measureText(n.right), 184, 46, WHITE);
        if (n.way != 0) arrow(c, n.way > 0 ? 1190 : 90, 642, n.way, n.way > 0 ? RIGHT : LEFT);
        if (n.help) { p.setTextSize(36); float w = p.measureText("Any button pauses"); box(c, EDGE, 644, EDGE + w + 36, 700, BAND); text(c, "Any button pauses", EDGE + 18, 685, 36, WHITE); }
    }
    /** As large as the four words can be. */
    private float size(String[] w) { float all = 0; for (String s : w) all += width(s, 100); return Math.min(112, (1280 - 2 * EDGE) / (all + 156 + 44) * 100); }
    private float width(String s, float size) { p.setTextSize(size); return s.isEmpty() ? size * .5f : p.measureText(s); }
    private void word(Canvas c, String s, float x, float size, boolean now, int colour) {
        float w = width(s, size), y = 76;                  // the middle of the line
        if (now) box(c, x - size * .22f, 12, x + w + size * .22f, 134, colour);
        if (s.isEmpty()) box(c, x + w / 2 - 12, y - 6, x + w / 2 + 12, y + 18, now ? INK : WHITE);
        else text(c, s, x, y + size * .30f, size, now ? INK : WHITE);
    }
    private void pair(Canvas c, String name, String a, String b, int chosen, float y, boolean here) {
        text(c, name, EDGE, y + 53, 46, WHITE);
        for (int i = 0; i < 2; i++) key(c, i == 0 ? a : b, 330 + i * 330, y, 300, i == chosen, here && i == chosen);
    }
    private void options(Canvas c, float y, boolean here) {
        boolean one = n.options.length == 1;
        for (int i = 0; i < n.options.length; i++) key(c, n.options[i], one ? 940 : n.phase == Dance.Phase.CHOOSE ? 330 + i * 330 : EDGE + i * 330, y, 300, false, here && i == n.side);
    }
}
