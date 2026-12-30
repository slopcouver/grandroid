package ca.grandroid.sharing;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** The few signs, drawn here so that they look the same everywhere. Each fits a square of 24. */
enum Sign {
    THUMB, PLAY, STOP, NOTE, LETTER;

    private final Path path = new Path();

    static {
        Path p = THUMB.path;
        p.addRect(1, 9, 5, 21, Path.Direction.CW);
        p.moveTo(23, 10);
        p.rCubicTo(0, -1.1f, -0.9f, -2, -2, -2);
        p.rLineTo(-6.31f, 0);
        p.rLineTo(0.95f, -4.57f);
        p.rLineTo(0.03f, -0.32f);
        p.rCubicTo(0, -0.41f, -0.17f, -0.79f, -0.44f, -1.06f);
        p.lineTo(14.17f, 1);
        p.lineTo(7.59f, 7.59f);
        p.cubicTo(7.22f, 7.95f, 7, 8.45f, 7, 9);
        p.rLineTo(0, 10);
        p.rCubicTo(0, 1.1f, 0.9f, 2, 2, 2);
        p.rLineTo(9, 0);
        p.rCubicTo(0.83f, 0, 1.54f, -0.5f, 1.84f, -1.22f);
        p.rLineTo(3.02f, -7.05f);
        p.rCubicTo(0.09f, -0.23f, 0.14f, -0.47f, 0.14f, -0.73f);
        p.close();
        p = PLAY.path;
        p.moveTo(6, 3); p.lineTo(6, 21); p.lineTo(21, 12); p.close();
        STOP.path.addRect(5, 5, 19, 19, Path.Direction.CW);
        p = NOTE.path;
        p.addRect(9, 3, 11.5f, 18, Path.Direction.CW);
        p.addRect(9, 3, 20, 8, Path.Direction.CW);
        p.addCircle(7.7f, 18, 3.8f, Path.Direction.CW);
        p = LETTER.path;
        p.moveTo(2, 5); p.lineTo(22, 5); p.lineTo(12, 13); p.close();
        p.moveTo(2, 7.5f); p.lineTo(12, 15.5f); p.lineTo(22, 7.5f); p.lineTo(22, 19); p.lineTo(2, 19); p.close();
    }

    /** The paint's colour; left, top and side of the square. */
    void draw(Canvas c, Paint p, float x, float y, float side) {
        c.save();
        c.translate(x, y);
        c.scale(side / 24, side / 24);
        p.setStyle(Paint.Style.FILL);
        c.drawPath(path, p);
        c.restore();
    }
}
