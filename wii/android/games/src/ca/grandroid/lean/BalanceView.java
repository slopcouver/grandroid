package ca.grandroid.lean;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Where the balance is: the board from above, two feet, and one dot. The pale line is the middle the game is using. No numbers, and nothing is kept. Its own small view, so only this corner is redrawn. */
final class BalanceView extends Words {
    static final int WIDE = 300, HIGH = 170;               // of 1280 x 720
    private static final int TOP = 0xffe9eef5, PAD = 0xffc3cfdd, MARK = 0xff7d8ea6, DOT = 0xffd8282f;
    private float x, y, mid;                               // -1 to 1 across the board, 1 is right and front
    /** Through your own eyes the left is for what goes by, so it is on the right then. */
    void side(boolean right, int sw) { float x = right ? sw * (1280 - 40 - 20 - WIDE) / 1280f : 0; if (getTranslationX() != x) setTranslationX(x); }
    BalanceView(Context c) { super(c); setVisibility(View.INVISIBLE); }
    /** From the screen's own thread. */
    void show(boolean here, float x, float y, float mid) {
        this.x = x; this.y = y; this.mid = mid;
        int v = here ? View.VISIBLE : View.INVISIBLE;
        if (getVisibility() != v) setVisibility(v);
        if (here) invalidate();
    }
    @Override protected void onDraw(Canvas c) {
        c.save();
        c.scale(getWidth() / (float) WIDE, getHeight() / (float) HIGH);
        box(c, 0, 0, WIDE, HIGH, BAND); box(c, 8, 8, WIDE - 8, HIGH - 8, TOP);
        box(c, 18, 18, 146, HIGH - 18, PAD); box(c, 154, 18, WIDE - 18, HIGH - 18, PAD);
        for (int s = 0; s < 2; s++) {
            float at = s == 0 ? 82 : 218, k = s == 0 ? -1 : 1;
            p.setStyle(Paint.Style.FILL); p.setColor(s == 0 ? LEFT : RIGHT);
            c.drawOval(at - 29, 50, at + 29, 148, p);
            for (int i = 0; i < 4; i++) c.drawCircle(at - k * (21 - i * 14), 40 + i * i * 1.4f, 10 - i, p);
        }
        float m = across(mid); box(c, m - 3, 14, m + 3, HIGH - 14, MARK);
        float px = across(x), py = HIGH / 2f - Math.max(-1, Math.min(1, y)) * 52;
        p.setColor(BAND); c.drawCircle(px, py, 18, p); p.setColor(WHITE); c.drawCircle(px, py, 15, p); p.setColor(DOT); c.drawCircle(px, py, 10.5f, p);      // small, so the foot under it can still be seen
        c.restore();
    }
    private static float across(float v) { return WIDE / 2f + Math.max(-1, Math.min(1, v)) * 118; }
}
