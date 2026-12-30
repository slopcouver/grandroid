package ca.grandroid.lean;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Typeface;

/** Follow the Goose's words, over the 3D picture: the song along the bottom, with the word for now lit. Drawn for 1280 x 720 and scaled. */
final class GooseView extends Words {
    /** What to say at one moment, copied so the drawing thread and the screen never share anything. */
    static final class Now {
        final Goose.Phase phase; final String[] options; final int row, side, line, word, count; final boolean sit, only, honks, honk, empty;
        Now(Goose g) {
            phase = g.phase; options = g.options(); row = g.row; side = g.side; sit = g.sit; only = g.only; honks = g.honks;
            boolean song = phase == Goose.Phase.SONG;
            line = !song ? 0 : g.beat >= g.end() ? 3 : g.beat < g.from - 1 ? g.from / 4 % 4 : Song.line(Math.max(g.beat, g.from)); word = !song || g.beat < g.from - .05 || g.beat >= g.end() ? -1 : Song.word(g.beat);
            count = !song || g.beat >= g.from || g.beat < g.from - 4 ? -1 : (int) Math.floor(g.beat - g.from) + 4;
            honk = song && g.sinceHonk < .8; empty = phase == Goose.Phase.FIND && g.hands.count() == 0;
        }
        @Override public String toString() { return phase + "|" + row + "|" + side + "|" + line + "|" + word + "|" + count + "|" + sit + only + honks + honk + empty + "|" + String.join(",", options); }
    }
    private Now n;
    private String big, small;
    GooseView(Context c) { super(c); }
    void show(Now now) { n = now; invalidate(); }
    void tell(String a, String b) { big = a; small = b; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        c.save();
        c.scale(getWidth() / 1280f, getHeight() / 720f);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        if (big != null) { box(c, 0, 470, 1280, 720, BAND); middle(c, big, 640, 570, 76, WHITE); middle(c, small, 640, 650, 40, RIGHT); }
        else if (n != null) switch (n.phase) {
            case READY: box(c, 0, 470, 1280, 720, BAND); text(c, n.only ? "Something in each hand." : "Something in each hand, feet on the board.", EDGE, 556, 60, WHITE); text(c, "A chair or counter in reach.", EDGE, 662, 60, WHITE); options(c, 606); break;
            case CHOOSE:
                box(c, 0, 354, 1280, 720, BAND);
                pair(c, "How", "Standing", "Sitting", n.sit ? 1 : 0, 370, n.row == 0);
                pair(c, "Moves", "Hands", "Hands, feet", n.only ? 0 : 1, 456, n.row == 1);
                pair(c, "Honk", "On", "Off", n.honks ? 0 : 1, 542, n.row == 2);
                options(c, 628);
                break;
            case FIND: say(c, n.empty ? "Press a button on the remote" : "Hands down", WHITE); break;
            case DOWN: say(c, "Hands down", WHITE); break;
            case RIGHT: say(c, "Right hand up, as far as is easy", RIGHT); break;
            case LEFT: say(c, "Left hand up, as far as is easy", LEFT); break;
            case BOTH: say(c, "Both hands up", WHITE); break;
            case LEAN_R: say(c, "Weight to the right, as far as is easy", RIGHT); break;
            case LEAN_L: say(c, "Weight to the left, as far as is easy", LEFT); break;
            case PAUSE: title(c, "Waiting for you."); break;
            case REST: title(c, "Lovely. Rest, or play again?"); break;
            default: sing(c);
        }
        c.restore();
    }
    private void say(Canvas c, String s, int colour) { box(c, 0, 604, 1280, 720, BAND); p.setTextSize(72); middle(c, s, 640, 688, Math.min(72, 72 * 1180 / p.measureText(s)), colour); }
    private void title(Canvas c, String s) { box(c, 0, 526, 1280, 720, BAND); text(c, s, EDGE, 606, 64, WHITE); options(c, 632); }
    private static final String[] COUNT = {"1", "2", "3", "4"};
    private void sing(Canvas c) {
        box(c, 0, 604, 1280, 720, BAND);
        String[] w = n.count >= 0 ? COUNT : Song.WORDS[n.line];
        p.setTextSize(100);
        float sum = 0; for (String s : w) sum += p.measureText(s);
        float size = Math.min(84, (1280 - 2 * EDGE) / (sum + 34 * (w.length - 1) + 40) * 100), gap = size * (n.count >= 0 ? 1.4f : .34f), x = 0;
        p.setTextSize(size);
        for (String s : w) x += p.measureText(s) + gap;
        x = (1280 - x + gap) / 2;
        for (int i = 0; i < w.length; i++) {
            p.setTextSize(size); float l = p.measureText(w[i]);
            boolean lit = i == (n.count >= 0 ? n.count : n.word);
            if (lit) box(c, x - size * .14f, 614, x + l + size * .14f, 710, WHITE);
            text(c, w[i], x, 662 + size * .33f, size, lit ? INK : WHITE);
            x += l + gap;
        }
        if (n.honk) { p.setTextSize(110); float l = p.measureText("Honk!"); box(c, 860, 60, 860 + l + 48, 200, BAND); text(c, "Honk!", 884, 168, 110, WHITE); }
    }
    private void pair(Canvas c, String name, String a, String b, int chosen, float y, boolean here) {
        text(c, name, EDGE, y + 53, 46, WHITE);
        for (int i = 0; i < 2; i++) key(c, i == 0 ? a : b, 330 + i * 330, y, 300, i == chosen, here && i == chosen);
    }
    private void options(Canvas c, float y) {
        boolean one = n.options.length == 1, choose = n.phase == Goose.Phase.CHOOSE;
        for (int i = 0; i < n.options.length; i++) key(c, n.options[i], choose ? 330 : one ? 940 : EDGE + i * 330, y, 300, false, i == n.side && (!choose || n.row == Goose.LAST));
    }
}
