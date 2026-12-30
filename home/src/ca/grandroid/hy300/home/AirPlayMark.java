package ca.grandroid.hy300.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** The usual sign for AirPlay: a screen, open at the bottom in the middle, and a solid triangle pointing up into the gap. */
final class AirPlayMark extends View {
    /** Its height for a width of 1. */
    static final float SHAPE = 0.86f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    AirPlayMark(Context c) { super(c); }

    /** x, y: its top left corner. */
    static void draw(Canvas c, Paint p, int colour, float x, float y, float wide) {
        float t = wide * 0.085f, h = t / 2, low = wide * 0.7f, side = wide * 0.23f;
        p.setColor(colour);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(t);
        p.setStrokeJoin(Paint.Join.MITER);
        p.setStrokeCap(Paint.Cap.BUTT);
        Path s = new Path();
        s.moveTo(x + side, y + low);
        s.lineTo(x + h, y + low);
        s.lineTo(x + h, y + h);
        s.lineTo(x + wide - h, y + h);
        s.lineTo(x + wide - h, y + low);
        s.lineTo(x + wide - side, y + low);
        c.drawPath(s, p);
        p.setStyle(Paint.Style.FILL);
        Path up = new Path();
        up.moveTo(x + wide / 2, y + wide * 0.49f);
        up.lineTo(x + wide * 0.79f, y + wide * SHAPE);
        up.lineTo(x + wide * 0.21f, y + wide * SHAPE);
        up.close();
        c.drawPath(up, p);
    }

    @Override protected void onDraw(Canvas c) { draw(c, paint, Piece.INK, 0, (getHeight() - getWidth() * SHAPE) / 2, getWidth()); }
}
