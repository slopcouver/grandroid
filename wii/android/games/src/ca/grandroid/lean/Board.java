package ca.grandroid.lean;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

/** Woolly Owls' words, over the 3D picture. Everyone has a colour and a shape. Drawn for 1280 x 720 and scaled. */
final class Board extends View {
    private static final int WHITE = 0xffffffff, SHADE = 0xff10202c;

    /** What to say at one moment, copied so the drawing thread and the screen never share anything. */
    static final class Now {
        final Owls.Phase phase; final int who, people, total; final int[] score, colours; final String title, hint, home, choice; final boolean help, waiting, chosen, swing, strap, carried;
        Now(Together t) { this(t, false); }
        /** swing: there is a remote here that can be swung. */
        Now(Together t, boolean swing) {
            this.swing = swing; strap = swing && t.g.strap(); carried = t.g.carried;
            Owls g = t.g;
            phase = g.phase; who = g.who; people = g.people; total = g.total; score = g.score.clone(); title = t.title(); hint = t.hint(); help = g.help(); waiting = t.waiting(); chosen = t.chosen;
            colours = phase == Owls.Phase.PEOPLE ? t.colours() : g.players();
            home = g.theirs() ? t.other : people > 1 ? Owls.NAME[who] : "";
            choice = t.choice() ? "Play with " + t.other : "";
        }
        @Override public String toString() { return phase + "|" + who + "|" + people + "|" + total + "|" + title + "|" + hint + "|" + home + "|" + choice + "|" + chosen + "|" + help + "|" + waiting + "|" + swing + strap + carried + "|" + colours.length + colours[0]; }
    }
    private Now n;
    private String big, small;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    Board(Context c) { super(c); }
    void show(Now now) { n = now; invalidate(); }
    void tell(String a, String b) { big = a; small = b; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        c.save();
        c.scale(getWidth() / 1280f, getHeight() / 720f);
        if (big != null) { text(c, big, 640, 300, 60, WHITE, 0); text(c, small, 640, 360, 28, WHITE, 0); }
        else if (n != null) switch (n.phase) {
            case PEOPLE:
                boolean two = !n.choice.isEmpty();                       // one more line, so everything else moves up a little
                String[] h = n.hint.split("\n");
                text(c, n.title, 640, two || h.length > 1 ? 482 : 508, h.length > 1 ? 52 : 60, WHITE, 0);
                for (int i = 0; i < n.colours.length; i++) shape(c, n.colours[i], 640 + (i - (n.colours.length - 1) / 2f) * 104, two || h.length > 1 ? 544 : 578, i < n.people ? two ? 29 : 34 : 13, i < n.people ? 255 : 130);
                if (two) {
                    p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(34);
                    float half = p.measureText(n.choice) / 2 + (n.chosen ? 26 : 48);
                    p.setStyle(Paint.Style.FILL); p.setColor(SHADE); c.drawRect(640 - half - 4, 592, 640 + half + 4, 650, p);
                    p.setColor(n.chosen ? WHITE : 0xff0c3f9c); c.drawRect(640 - half, 596, 640 + half, 646, p);
                    if (n.chosen) { p.setColor(SHADE); c.drawText(n.choice, 640 - half + 26, 633, p); }
                    else { p.setColor(WHITE); path.rewind(); path.moveTo(640 - half + 16, 612); path.lineTo(640 - half + 44, 612); path.lineTo(640 - half + 30, 632); path.close(); c.drawPath(path, p); c.drawText(n.choice, 640 - half + 66, 633, p); }
                }
                for (int i = 0; i < h.length; i++) text(c, h[i], 640, (two ? 696 : 676) - (h.length - 1 - i) * 46, two ? 32 : 36, WHITE, 0);
                break;
            case PASS:
                p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(76);
                float w = p.measureText(n.title);
                if (n.people > 1) shape(c, n.who, 640 - w / 2 - 20, 535, 42, 255);
                text(c, n.title, 640 + (n.people > 1 ? 44 : 0), 562, 76, WHITE, 0);
                text(c, n.hint, 640, 636, 38, WHITE, 0);
                if (n.strap) strap(c);
                break;
            case END:
                text(c, n.title, 640, 392, 72, WHITE, 0);
                for (int i = 0; n.colours.length > 1 && i < n.colours.length; i++) {      // in the order they played: nobody comes last
                    float x = 640 + (i - (n.colours.length - 1) / 2f) * 164;
                    shape(c, n.colours[i], x, 470, 34, 255);
                    text(c, "" + n.score[n.colours[i]], x, 562, 54, WHITE, 0);
                }
                text(c, n.hint, 640, 648, 38, WHITE, 0);
                break;
            default:
                if (!n.home.isEmpty()) { shape(c, n.who, 74, 664, 26, 255); text(c, n.home, 120, 679, 44, WHITE, -1); }
                text(c, n.total + " awake", 1220, 679, 44, WHITE, 1);
                if (n.waiting) text(c, n.title, 640, 520, 56, WHITE, 0);
                else if (!n.title.isEmpty()) text(c, n.title, 640, 520, 72, WHITE, 0);
                if (n.carried) { if (n.help) { back(c, 838, 506, "let go to roll", 46); text(c, "let go to roll", 838, 566, 46, WHITE, -1); } }
                else if (n.help) {
                    back(c, 268, 506, "aim", 144); arrow(c, 292, 550, -1); arrow(c, 342, 550, 1); text(c, "aim", 378, 566, 46, WHITE, -1);
                    p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(32);
                    float low = n.swing ? p.measureText("or hold, swing, let go") + 36 : 0;
                    p.setStyle(Paint.Style.FILL); p.setColor(SHADE); c.drawRect(806, 506, 806 + Math.max(200, low), n.swing ? 632 : 594, p);
                    p.setColor(WHITE); c.drawCircle(848, 550, 28, p);
                    p.setTextSize(38); p.setColor(SHADE); c.drawText("A", 848 - p.measureText("A") / 2, 564, p);
                    text(c, "roll", 892, 566, 46, WHITE, -1);
                    if (n.swing) text(c, "or hold, swing, let go", 824, 618, 32, WHITE, -1);
                }
        }
        c.restore();
    }
    /** Something solid and dark behind words that have to be read over the grass. */
    private void back(Canvas c, float x, float y, String s, float more) {
        p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(46);
        p.setStyle(Paint.Style.FILL); p.setColor(SHADE); c.drawRect(x - 18, y, x + p.measureText(s) + (more == 46 ? 18 : more - 18), y + 88, p);
    }
    /** Before the first ball: the strap round the wrist. */
    private void strap(Canvas c) {
        final int hand = 0xffe39a62, fold = 0xff9c5628, blue = 0xff0c3f9c, yellow = 0xffffc020;
        p.setStyle(Paint.Style.FILL);
        p.setColor(SHADE); c.drawRect(396, 56, 884, 372, p);
        p.setColor(0xff06204c); c.drawRect(400, 60, 880, 368, p);
        p.setColor(blue); c.drawRect(400, 168, 470, 260, p);                                          // sleeve
        p.setColor(hand); c.drawRect(470, 178, 640, 250, p);                                          // forearm
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(SHADE); p.setStrokeWidth(12); path.rewind(); path.moveTo(690, 330); path.cubicTo(680, 362, 560, 356, 545, 254); c.drawPath(path, p);
        p.setColor(yellow); p.setStrokeWidth(7); c.drawPath(path, p);                                 // the cord, from the remote to the wrist
        p.setStyle(Paint.Style.FILL);
        p.setColor(SHADE); c.drawRect(528, 172, 562, 256, p);
        p.setColor(yellow); c.drawRect(532, 174, 558, 254, p);                                        // the loop
        p.setColor(SHADE); c.drawRect(662, 80, 720, 334, p);
        p.setColor(WHITE); c.drawRect(666, 84, 716, 330, p);                                          // the remote
        p.setColor(blue); c.drawRect(686, 96, 696, 128, p); c.drawRect(675, 107, 707, 117, p); c.drawCircle(691, 148, 9, p);
        p.setColor(hand); path.rewind(); path.addRoundRect(626, 172, 738, 284, 34, 34, Path.Direction.CW); c.drawPath(path, p);      // the hand
        p.setStyle(Paint.Style.STROKE); p.setColor(fold); p.setStrokeWidth(4);
        for (int i = 1; i < 4; i++) c.drawLine(690, 172 + i * 28, 732, 172 + i * 28, p);
        p.setStyle(Paint.Style.FILL); p.setStrokeCap(Paint.Cap.BUTT);
        p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(60);
        float half = p.measureText("Let go of the button, not the remote.") / 2 + 24;
        p.setColor(SHADE); c.drawRect(640 - half, 388, 640 + half, 472, p);
        text(c, "Let go of the button, not the remote.", 640, 450, 60, WHITE, 0);
    }
    private void arrow(Canvas c, float x, float y, int way) {
        path.rewind(); path.moveTo(x + way * 16, y); path.lineTo(x - way * 10, y - 20); path.lineTo(x - way * 10, y + 20); path.close();
        p.setStyle(Paint.Style.FILL); p.setColor(WHITE); p.setShadowLayer(6, 0, 2, SHADE); c.drawPath(path, p); p.clearShadowLayer();
    }
    /** Circle, triangle, square, diamond, star, heart. */
    private void shape(Canvas c, int i, float x, float y, float s, int alpha) {
        path.rewind();
        if (i == 0) path.addCircle(x, y, s, Path.Direction.CW);
        else if (i == 5) { path.moveTo(x, y + s); path.cubicTo(x - s * 2, y - s * .3f, x - s * .9f, y - s * 1.5f, x, y - s * .45f); path.cubicTo(x + s * .9f, y - s * 1.5f, x + s * 2, y - s * .3f, x, y + s); path.close(); }
        else {
            int k = new int[] {0, 3, 4, 4, 10}[i];
            for (int j = 0; j < k; j++) {
                double a = -Math.PI / 2 + (i == 2 ? Math.PI / 4 : 0) + j * 2 * Math.PI / k, d = s * (i == 1 ? 1.2 : i == 2 ? 1.25 : i == 3 ? 1.2 : j % 2 == 0 ? 1.25 : .56);
                float px = x + (float) (Math.cos(a) * d), py = y + (float) (Math.sin(a) * d) + (i == 1 ? s * .2f : 0);
                if (j == 0) path.moveTo(px, py); else path.lineTo(px, py);
            }
            path.close();
        }
        // A white edge and a dark one, because green on moss disappears on a lamp-lit wall.
        p.setStrokeJoin(Paint.Join.MITER); p.setStyle(Paint.Style.STROKE);
        if (alpha == 255) { p.setStrokeWidth(s * .46f); p.setColor(SHADE); c.drawPath(path, p); }
        p.setStrokeWidth(alpha == 255 ? s * .28f : 6); p.setColor(alpha == 255 ? WHITE : SHADE); p.setAlpha(alpha); c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL); p.setColor(0xff000000 | OwlArt.COLOUR[i]); p.setAlpha(alpha); c.drawPath(path, p);
        p.setAlpha(255);
    }
    /** side: -1 starts at x, 0 is centred on it, 1 ends there. */
    private void text(Canvas c, String s, float x, float y, float size, int colour, int side) {
        if (s == null || s.isEmpty()) return;
        p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(size);
        x = side < 0 ? x : side == 0 ? x - p.measureText(s) / 2 : x - p.measureText(s);
        p.setStyle(Paint.Style.STROKE); p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeWidth(size * .2f); p.setColor(SHADE); c.drawText(s, x, y, p);
        p.setStyle(Paint.Style.FILL); p.setColor(colour); c.drawText(s, x, y, p);
    }
}
