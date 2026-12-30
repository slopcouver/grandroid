package ca.grandroid.hy300.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Low on the picture. With only fires: an arrow, a square for each with the one that burns filled, an arrow. With scenes: its name between the arrows. */
final class FireHint extends View {
    /** How long it shows. */
    static final long TIME = 4_000;
    /** Half clear, on a thin dark edge so that it can be seen on bright flames too. */
    private static final int LIGHT = 0x8CFFFFFF, DARK = 0x59000000;
    private static final int SIDE = 18, STEP = 36, MOST = 900, MIDDLE = 672;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int at, count;
    private String name;                     // or null for the squares

    FireHint(Context c) { super(c); }

    /** name: null for the squares. count: 1 is no arrows. */
    void show(int at, int count, String name) {
        this.at = at;
        this.count = count;
        this.name = name;
        setContentDescription(name);
        setVisibility(VISIBLE);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        c.scale(getWidth() / (float) Logic.W, getWidth() / (float) Logic.W);
        float step = Math.min(STEP, MOST / (float) count), side = SIDE * step / STEP;
        float left = (Logic.W - step * (count - 1)) / 2;
        if (name != null) { name(c); return; }
        for (int i = 0; i < count; i++) {
            Path p = new Path();
            float x = left + i * step, h = side / 2;
            p.addRect(x - h, MIDDLE - h, x + h, MIDDLE + h, Path.Direction.CW);
            draw(c, p, i == at);
        }
        arrow(c, left - STEP - 10, -1);
        arrow(c, Logic.W - left + STEP + 10, 1);
    }

    private void name(Canvas c) {
        paint.setTypeface(Piece.BOLD);
        paint.setTextSize(44);
        float wide = paint.measureText(name);
        if (wide > MOST) { paint.setTextSize(44 * MOST / wide); wide = MOST; }
        float x = (Logic.W - wide) / 2, room = count > 1 ? 64 : 26, y = MIDDLE - 12;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xB3000000);
        c.drawRect(x - room, y - 36, x + wide + room, y + 36, paint);
        paint.setColor(0xFFFFFFFF);
        c.drawText(name, x, y - (paint.ascent() + paint.descent()) / 2, paint);
        if (count < 2) return;
        for (int way = -1; way < 2; way += 2) {
            float at = way < 0 ? x - 36 : x + wide + 36;
            Path p = new Path();
            p.moveTo(at + way * 9, y);
            p.lineTo(at - way * 9, y - 15);
            p.lineTo(at - way * 9, y + 15);
            p.close();
            c.drawPath(p, paint);
        }
    }

    private void arrow(Canvas c, float x, int way) {
        Path p = new Path();
        p.moveTo(x + way * 9, MIDDLE);
        p.lineTo(x - way * 9, MIDDLE - 15);
        p.lineTo(x - way * 9, MIDDLE + 15);
        p.close();
        draw(c, p, true);
    }

    private void draw(Canvas c, Path p, boolean filled) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(6);
        paint.setColor(DARK);
        c.drawPath(p, paint);
        paint.setStyle(filled ? Paint.Style.FILL : Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        paint.setColor(LIGHT);
        c.drawPath(p, paint);
    }
}
