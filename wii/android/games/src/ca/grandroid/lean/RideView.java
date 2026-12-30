package ca.grandroid.lean;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Typeface;

/** Ducks in a Row's words. While riding there are almost none. Drawn for 1280 x 720 and scaled. */
final class RideView extends Words {
    /** While the tester compares three feels: a small letter says which one is on. */
    static final boolean TRIAL = true;
    /** What to say at one moment, copied so the drawing thread and the screen never share anything. */
    static final class Now {
        final Ride.Phase phase; final String title, small, foot, feel; final String[] options; final int side, way, fill; final boolean sit, own;
        Now(Ride g) {
            feel = TRIAL ? g.feel.name : ""; phase = g.phase; options = g.options(); side = g.side; sit = g.sit; own = g.own;
            way = phase == Ride.Phase.LEFT ? -1 : phase == Ride.Phase.RIGHT ? 1 : 0;
            fill = phase == Ride.Phase.STILL ? (int) (g.along * 40) : -1;
            switch (phase) {
                case START: title = "Chair or counter in reach. Flat shoes or none."; small = ""; foot = g.board ? "" : "No Balance Board: left and right steer"; break;
                case STEP: title = sit ? "Sit down. Feet on when you're ready." : "Step on when you're ready."; small = "Or press OK, and steer with left and right."; foot = ""; break;
                case STILL: title = sit ? "Sit as you like." : "Stand as you like."; small = ""; foot = ""; break;
                case LEFT: title = "Lean a little to the left."; small = "Small is fine."; foot = ""; break;
                case RIGHT: title = "Now a little to the right."; small = "Small is fine."; foot = ""; break;
                case PAUSE: title = "Waiting for you."; small = ""; foot = g.board && !g.balance.on ? sit ? "Or put your feet back on" : "Or step back on" : ""; break;
                case REST: title = g.ducks == 0 ? "A good ride." : g.ducks == 1 ? "1 duckling came along." : g.ducks + " ducklings came along."; small = ""; foot = ""; break;
                default: title = small = ""; foot = g.t > 7 ? "" : g.balance.on ? sit ? "Feet off at any time. It waits." : "Step off at any time. It waits." : "Left and right steer. OK waits.";
            }
        }
        @Override public String toString() { return phase + "|" + feel + "|" + title + "|" + foot + "|" + side + "|" + fill + own + "|" + String.join(",", options); }
    }
    private Now n;
    private String big, little;
    RideView(Context c) { super(c); }
    void show(Now now) { n = now; invalidate(); }
    void tell(String a, String b) { big = a; little = b; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        c.save();
        c.scale(getWidth() / 1280f, getHeight() / 720f);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        if (big != null) { box(c, 0, 470, 1280, 720, BAND); middle(c, big, 640, 570, 76, WHITE); middle(c, little, 640, 650, 40, RIGHT); }
        else if (n != null) words(c);
        c.restore();
    }
    private void words(Canvas c) {
        if (!n.title.isEmpty()) {
            boolean low = n.phase == Ride.Phase.REST;      // the lanterns are in the sky
            c.save(); if (low) c.translate(0, 526);
            box(c, 0, 0, 1280, n.options.length > 0 || !n.small.isEmpty() || n.fill >= 0 ? 194 : 110, BAND);
            float size = 64; p.setTextSize(size); size = Math.min(size, size * (1280 - 2 * EDGE) / p.measureText(n.title));
            text(c, n.title, EDGE, 80, size, WHITE);
            for (int i = 0; i < n.options.length; i++) key(c, n.options[i], EDGE + i * 330, 106, n.phase == Ride.Phase.START && i == 2 ? 540 : 300, false, i == n.side);
            if (!n.small.isEmpty()) text(c, n.small, EDGE, 158, 46, WHITE);
            if (n.fill >= 0) { box(c, EDGE, 116, 1240, 164, LINE); box(c, EDGE + 4, 120, 1236, 160, BAND); box(c, EDGE + 4, 120, EDGE + 4 + 1192 * n.fill / 40f, 160, RIGHT); }
            c.restore();
        }
        if (!n.feel.isEmpty()) { box(c, 1180, 212, 1240, 272, BAND); middle(c, n.feel, 1210, 258, 44, WHITE); }
        if (n.phase == Ride.Phase.START) ready(c);
        if (n.way != 0) { c.save(); float x = n.way > 0 ? 1060 : 220; c.scale(2, 2, x, 400); arrow(c, x, 400, n.way, n.way > 0 ? RIGHT : LEFT); c.restore(); }
        if (!n.foot.isEmpty()) { p.setTextSize(40); float w = p.measureText(n.foot), l = n.phase == Ride.Phase.START ? 1240 - w - 40 : EDGE; box(c, l, 636, l + w + 40, 700, BAND); text(c, n.foot, l + 20, 681, 40, WHITE); }
    }
    /** What to have ready: the board on the floor with two bare feet on it, and a sturdy chair beside it. */
    private void ready(Canvas c) {
        box(c, EDGE, 430, 440, 700, BAND);
        box(c, 64, 590, 270, 676, WHITE); box(c, 72, 598, 165, 668, 0xffc9d6e6); box(c, 169, 598, 262, 668, 0xffc9d6e6);
        for (int s = 0; s < 2; s++) {
            float x = s == 0 ? 126 : 208, k = s == 0 ? -1 : 1;
            p.setColor(s == 0 ? LEFT : RIGHT);
            c.drawOval(x - 17, 606, x + 17, 662, p);
            for (int i = 0; i < 4; i++) c.drawCircle(x - k * (13 - i * 9), 600 + i * i * .9f, 6 - i * .7f, p);
        }
        int wood = 0xffd99a56;                             // the chair
        box(c, 312, 462, 326, 676, wood); box(c, 398, 566, 412, 676, wood); box(c, 312, 566, 412, 584, wood);
        for (int i = 0; i < 3; i++) box(c, 326, 474 + i * 26, 340, 488 + i * 26, wood);
        box(c, 326, 462, 340, 566, wood);
    }
}
