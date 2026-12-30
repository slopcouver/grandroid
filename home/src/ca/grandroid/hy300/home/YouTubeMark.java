package ca.grandroid.hy300.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** The YouTube logo, from its well-known outline: red with slightly bulging sides, and a white triangle. */
final class YouTubeMark extends View {
    /** Its height for a width of 1. */
    static final float SHAPE = 16.91f / 24;
    private static final int RED = 0xFFFF0033;
    /** In a field 24 wide, from the right side below the top corner and round against the clock: each line is one curve. */
    private static final float[] EDGE = {
            23.222f, 5.147f, 22.414f, 4.333f, 21.376f, 4.05f,
            19.505f, 3.545f, 12, 3.545f, 12, 3.545f,
            12, 3.545f, 4.495f, 3.545f, 2.624f, 4.05f,
            1.586f, 4.333f, 0.778f, 5.147f, 0.502f, 6.186f,
            0, 8.07f, 0, 12, 0, 12,
            0, 12, 0, 15.93f, 0.502f, 17.814f,
            0.778f, 18.853f, 1.586f, 19.667f, 2.624f, 19.95f,
            4.495f, 20.455f, 12, 20.455f, 12, 20.455f,
            12, 20.455f, 19.505f, 20.455f, 21.376f, 19.95f,
            22.414f, 19.667f, 23.222f, 18.853f, 23.498f, 17.814f,
            24, 15.93f, 24, 12, 24, 12,
            24, 12, 24, 8.07f, 23.498f, 6.186f};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    YouTubeMark(Context c) { super(c); }

    /** x, y: its top left corner. */
    static void draw(Canvas c, Paint p, float x, float y, float wide) {
        c.save();
        c.translate(x, y);
        c.scale(wide / 24, wide / 24);
        c.translate(0, -3.545f);
        p.setStyle(Paint.Style.FILL);
        Path s = new Path();
        s.moveTo(23.498f, 6.186f);
        for (int i = 0; i < EDGE.length; i += 6) s.cubicTo(EDGE[i], EDGE[i + 1], EDGE[i + 2], EDGE[i + 3], EDGE[i + 4], EDGE[i + 5]);
        s.close();
        p.setColor(RED);
        c.drawPath(s, p);
        Path play = new Path();
        play.moveTo(9.545f, 15.568f);
        play.lineTo(9.545f, 8.432f);
        play.lineTo(15.818f, 12);
        play.close();
        p.setColor(Color.WHITE);
        c.drawPath(play, p);
        c.restore();
    }

    @Override protected void onDraw(Canvas c) { draw(c, paint, 0, (getHeight() - getWidth() * SHAPE) / 2, getWidth()); }
}
