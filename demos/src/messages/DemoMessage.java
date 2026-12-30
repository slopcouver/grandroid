package ca.grandroid.sharing;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Random;
import android.widget.FrameLayout;

/**
 * The real Messages screen with a made-up message in it, sent the way a phone sends one, to the real server on this Mac only.
 * Everything is as the projector does it: opened from the home screen it shows the newest new one, and OK answers with a thumb.
 * DemoMessage <layoutlib data> <out> <work folder>
 */
public class DemoMessage {
    /** Hills, a sun and yellow roses, drawn here. Nobody's photo. */
    static BufferedImage roses(int w, int h) {
        BufferedImage from = Pictures.scene(w + 80, h + 80), i = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB); Graphics2D g = i.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g.drawImage(from, -40, -40, null);      // without the test's red edge
        Random r = new Random(4); int n = 26;
        for (int k = 0; k < n; k++) {
            double near = k / (double) n, s = h * (.040 + .055 * near); int x = (int) ((k * .618 % 1) * w), y = (int) (h * (.66 + .27 * near) + r.nextInt(h / 30));
            g.setColor(new Color(0x2F5233)); g.setStroke(new BasicStroke((float) (s * .18), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.drawLine(x, y, x + (int) (s * .3 * (r.nextDouble() - .5)), h + 20);
            g.fill(leaf(x, y + s * 1.7, s * 1.3, .5)); g.fill(leaf(x, y + s * 2.2, s * 1.3, 2.6));
            int[] c = {0xE8A317, 0xF6BE2C, 0xFFD24A, 0xFFE071, 0xF3B21F};
            for (int ring = 0; ring < 5; ring++) { double q = s * (1 - ring * .19); g.setColor(new Color(c[ring])); for (int p = 0; p < 5 - ring / 2; p++) { double t = p * 2 * Math.PI / (5 - ring / 2) + ring * .7 + k, d = q * .42; g.fillOval((int) (x + Math.cos(t) * d - q * .62), (int) (y + Math.sin(t) * d * .85 - q * .56), (int) (q * 1.24), (int) (q * 1.12)); } }
        }
        g.dispose(); return i;
    }
    private static Shape leaf(double x, double y, double s, double turn) { return java.awt.geom.AffineTransform.getRotateInstance(turn, x, y).createTransformedShape(new java.awt.geom.Ellipse2D.Double(x, y - s * .2, s, s * .4)); }

    public static void main(String[] a) {
        try {
            ScreenTest.out = new File(a[1]); ScreenTest.out.mkdirs(); ServerTest.root = new File(a[2]); ServerTest.root.mkdirs();
            ServerTest.clock.set(new GregorianCalendar(2026, Calendar.DECEMBER, 27, 19, 51).getTimeInMillis());
            ServerTest.open(); ScreenTest.s = Render.open(a[0]); ScreenTest.root = (FrameLayout) ScreenTest.s.getRootViews().get(0).getViewObject();
            ScreenTest.start(false); ScreenTest.connect("Sam"); ScreenTest.pass(3000); ScreenTest.key(ScreenTest.BACK); ScreenTest.tv.finished = false;
            ScreenTest.send("The yellow roses are out at last. These are for you. \uD83C\uDF3C", List.of(ScreenTest.photo(roses(1600, 1200))), null);
            ScreenTest.home(); ScreenTest.has("From Sam"); ScreenTest.has("Today, 7:51 PM"); ScreenTest.eq("Thumbs up", ScreenTest.lit()); ScreenTest.pass(3500); ScreenTest.shot("note");
            ScreenTest.key(ScreenTest.OK); ScreenTest.has("Thumbs up sent"); ScreenTest.shot("sent");
            ScreenTest.pass(2700); System.out.println("after that it says: " + ScreenTest.says()); ScreenTest.shot("after");
            System.exit(0);
        } catch (Throwable t) { t.printStackTrace(); System.exit(1); }
    }
}
