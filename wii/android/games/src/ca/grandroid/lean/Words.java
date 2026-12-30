package ca.grandroid.lean;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** What the words of Boots and Feathers and Ducks in a Row are drawn with, for 1280 x 720: boxes, buttons and arrows. Right is yellow, left is blue. */
abstract class Words extends View {
    static final int BAND = 0xff0a1226, WHITE = 0xffffffff, INK = 0xff0a1226, LINE = 0xff8fb2dc, RIGHT = 0xff000000 | DanceArt.RIGHT, LEFT = 0xff000000 | DanceArt.LEFT;
    static final float EDGE = 40;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    Words(Context c) { super(c); }
    void arrow(Canvas c, float x, float y, int way, int colour) {
        for (int k = 0; k < 2; k++) {
            float g = k == 0 ? 12 : 0;
            path.rewind(); path.moveTo(x + way * (56 + g * 1.5f), y); path.lineTo(x - way * (36 + g), y - 54 - g * 1.6f); path.lineTo(x - way * (36 + g), y + 54 + g * 1.6f); path.close();
            p.setStyle(Paint.Style.FILL); p.setColor(k == 0 ? BAND : colour); c.drawPath(path, p);
        }
    }
    /** Yellow: OK works on this. White edge: chosen, but the choice is on another row. */
    void key(Canvas c, String s, float x, float y, float w, boolean chosen, boolean here) {
        box(c, x, y, x + w, y + 74, here ? RIGHT : chosen ? WHITE : LINE);
        if (!here) box(c, x + (chosen ? 6 : 3), y + (chosen ? 6 : 3), x + w - (chosen ? 6 : 3), y + 74 - (chosen ? 6 : 3), BAND);
        middle(c, s, x + w / 2, y + 53, 46, here ? INK : WHITE);
    }
    void box(Canvas c, float l, float t, float r, float b, int colour) { p.setStyle(Paint.Style.FILL); p.setColor(colour); c.drawRect(l, t, r, b, p); }
    void middle(Canvas c, String s, float x, float y, float size, int colour) { p.setTextSize(size); text(c, s, x - p.measureText(s) / 2, y, size, colour); }
    void text(Canvas c, String s, float x, float y, float size, int colour) { p.setStyle(Paint.Style.FILL); p.setTextSize(size); p.setColor(colour); c.drawText(s, x, y, p); }
}
