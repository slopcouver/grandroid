package ca.grandroid.lean;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** The small picture before the start: a remote seen from the side, pointing at the screen, tip a little up. Drawn on a 400 x 150 sheet. */
final class Hold extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    Hold(Context c) { super(c); }
    private void box(Canvas c, int colour, float l, float t, float r, float b) { p.setColor(colour); c.drawRect(l, t, r, b, p); }
    @Override protected void onDraw(Canvas c) {
        c.scale(getWidth() / 400f, getHeight() / 150f);
        box(c, 0xff0c2450, 0, 0, 400, 150);
        box(c, 0xffffffff, 346, 26, 354, 124);             // the screen, from the side
        for (int i = 0; i < 4; i++) box(c, 0x90ffffff, 236 + i * 26, 60 - i * 2, 250 + i * 26, 64 - i * 2);
        c.rotate(-10, 120, 85);
        box(c, 0xffffffff, 36, 70, 214, 100);              // the remote
        box(c, 0xff1f6fb2, 150, 61, 172, 70);              // A, on top
        box(c, 0xffc9d3dc, 146, 100, 176, 111);            // B, underneath
        box(c, 0xff10202c, 208, 76, 214, 94);              // the dark front
    }
}
