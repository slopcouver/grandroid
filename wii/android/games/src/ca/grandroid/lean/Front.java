package ca.grandroid.lean;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/** The front page's picture: the chosen game fills the screen, with a row of small ones to choose from. Drawn for 1280 x 720 and scaled. */
final class Front extends View {
    static final String[] NAME = {"Long Tails", "Woolly Owls", "Boots and Feathers", "Ducks in a Row", "Follow the Goose"}, WHO = {"Wii Remote, 1 to 4 people", "Any remote, 1 to 6 people", "Dance along, standing or sitting", "Lean to surf, standing or sitting", "Copy the goose, standing or sitting"};
    private static final int BLUE = 0xff24508a;
    private static final float TW = 208, TH = 117, GAP = 24, LEFT = 72, TOP = 524;
    private final Bitmap[] art;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), shade = new Paint(), top = new Paint();
    private final RectF r = new RectF();
    private final Rect cut = new Rect();
    private final float[] big = new float[NAME.length];     // 1 = chosen; moves there in about a fifth of a second
    private int chosen, before, remotes;
    private int[] shells = {};                             // the colour of each remote that is on
    private boolean board, known, up;                      // known: a remote is paired but off; up: the button at the top is chosen
    private String low = "";
    private long last;

    Front(Context c, Bitmap[] art) {
        super(c);
        this.art = new Bitmap[art.length];
        for (int i = 0; i < art.length; i++) if (art[i] != null) {      // the files are kept without the colour curve, so the number works here too
            int w = art[i].getWidth(), h = art[i].getHeight();
            int[] d = new int[w * h];
            art[i].getPixels(d, 0, w, 0, 0, w, h);
            Grade.apply(d, Grade.number);
            this.art[i] = Bitmap.createBitmap(d, w, h, Bitmap.Config.ARGB_8888);
        }
        big[0] = 1;
        shade.setShader(new LinearGradient(0, 230, 0, 720, 0x0024508a, 0xe824508a, Shader.TileMode.CLAMP));
        top.setShader(new LinearGradient(0, 0, 0, 150, 0xc024508a, 0x0024508a, Shader.TileMode.CLAMP));
    }
    int selected() { return chosen; }
    void move(int by) { if (!up) select(chosen + by, true); }
    /** Up to the Connect button, down to the games. */
    void up(boolean u) { if (u != up) { up = u; invalidate(); } }
    boolean up() { return up; }
    void select(int n, boolean slide) {
        n = Math.max(0, Math.min(NAME.length - 1, n));
        if (n != chosen) before = chosen;
        chosen = n;
        if (!slide) for (int i = 0; i < big.length; i++) big[i] = i == chosen ? 1 : 0;
        last = 0;
        setContentDescription(NAME[chosen] + ", " + WHO[chosen]);
        invalidate();
    }
    /** low: which remote needs batteries, or empty. */
    void controllers(int remotes, int[] shells, boolean board, boolean known, String low) { if (remotes != this.remotes || !java.util.Arrays.equals(shells, this.shells) || board != this.board || known != this.known || !low.equals(this.low)) { this.remotes = remotes; this.shells = shells; this.board = board; this.known = known; this.low = low; invalidate(); } }

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? .016f : Math.min(.05f, (now - last) / 1000f);
        boolean moving = false;
        for (int i = 0; i < big.length; i++) {
            float to = i == chosen ? 1 : 0;
            big[i] += (to - big[i]) * Math.min(1, dt * 14);
            if (Math.abs(to - big[i]) < .004f) big[i] = to; else moving = true;
        }
        last = moving ? now : 0;

        c.save();
        float u = Math.max(getWidth() / 1280f, getHeight() / 720f);
        c.translate((getWidth() - 1280 * u) / 2, (getHeight() - 720 * u) / 2);
        c.scale(u, u);
        r.set(0, 0, 1280, 720);
        picture(c, before, 255);
        picture(c, chosen, Math.round(255 * big[chosen]));
        c.drawRect(0, 230, 1280, 720, shade);
        c.drawRect(0, 0, 1280, 150, top);

        int ink = 0xffffffff;
        text(c, NAME[chosen], LEFT, 392, 76, true, ink);
        text(c, WHO[chosen], LEFT, 446, 36, true, ink);
        for (int i = 0; i < NAME.length; i++) if (i != chosen) tile(c, i, ink);
        tile(c, chosen, ink);
        controllers(c, ink);
        c.restore();
        if (moving) postInvalidateOnAnimation();
    }

    private void tile(Canvas c, int i, int ink) {
        float g = 9 * big[i], x = LEFT + i * (TW + GAP);
        r.set(x - g * TW / TH, TOP - g, x + TW + g * TW / TH, TOP + TH + g);
        float e = 3 + 5 * big[i];
        p.setStyle(Paint.Style.FILL);
        p.setColor(ink);
        p.setAlpha(Math.round(110 + (up ? 40 : 145) * big[i]));
        c.drawRect(r.left - e, r.top - e, r.right + e, r.bottom + e, p);
        picture(c, i, 255);
    }
    /** One game's picture, filling r. */
    private void picture(Canvas c, int i, int alpha) {
        if (alpha == 0) return;
        p.setStyle(Paint.Style.FILL);
        p.setColor(BLUE);
        p.setAlpha(alpha);
        Bitmap b = art[i];
        if (b == null) { c.drawRect(r, p); return; }
        cut.set(0, 0, b.getWidth(), b.getHeight());
        c.drawBitmap(b, cut, r, p);
    }

    /** Top right, always in the same place: the button to connect or name remotes, with one small remote for each that is on, and the board. */
    private void controllers(Canvas c, int ink) {
        String s = remotes == 0 ? "Connect a Wii Remote" : "Wii Remotes";
        float l = 772, b = 40, r = 1208, e = 120;
        p.setStyle(Paint.Style.FILL);
        if (up) { p.setColor(ink); c.drawRect(l - 7, b - 7, r + 7, e + 7, p); }
        p.setColor(up ? 0xffffd257 : 0xff0b2346); c.drawRect(l, b, r, e, p);
        int word = up ? 0xff10202c : ink, hole = up ? 0xffffd257 : 0xff0b2346;
        p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(36); p.setColor(word);
        c.drawText(s, remotes == 0 ? (l + r - p.measureText(s)) / 2 : l + 24, 93, p);
        float x = r - 22;
        if (board && remotes > 0) {
            p.setColor(word); c.drawRect(x - 64, 60, x, 100, p);
            p.setColor(hole); c.drawRect(x - 59, 65, x - 34, 95, p); c.drawRect(x - 30, 65, x - 5, 95, p);
            x -= 80;
        }
        for (int i = 0; i < Math.min(4, remotes); i++, x -= 30) {
            int shell = i < shells.length ? shells[i] : 0xfff6f6f4;
            p.setColor(word); c.drawRect(x - 20, 53, x + 2, 107, p);
            p.setColor(shell); c.drawRect(x - 18, 55, x, 105, p);
            p.setColor(shell == 0xff14181e ? 0xffffffff : 0xff10202c); c.drawRect(x - 11, 61, x - 7, 73, p); c.drawRect(x - 15, 65, x - 3, 69, p); c.drawCircle(x - 9, 82, 4, p);
        }
        String under = !low.isEmpty() ? low + " needs new batteries soon" : remotes == 0 && known ? "or press A on yours" : remotes == 0 && board ? "Balance Board is on" : "";
        p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(32);
        if (under.isEmpty()) return;
        float w = p.measureText(under);
        p.setColor(0xff0b2346); c.drawRect(r - w - 32, e + 12, r, e + 66, p);
        p.setColor(ink); c.drawText(under, r - w - 16, e + 50, p);
    }
    private void text(Canvas c, String s, float x, float y, float size, boolean bold, int colour) {
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        p.setTextSize(size);
        p.setStyle(Paint.Style.STROKE); p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeWidth(4 + size * .08f); p.setColor(0xff10202c);
        c.drawText(s, x, y, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(colour);
        c.drawText(s, x, y, p);
    }
}
