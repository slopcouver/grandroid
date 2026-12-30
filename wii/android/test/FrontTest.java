package ca.grandroid.lean;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.ViewGroup;
import java.io.File;
import java.io.FileInputStream;

/** Draws the front page with Android's own drawing code on the Mac: test/front.sh <out folder> */
public class FrontTest {
    static void ok(boolean b, String s) { if (!b) throw new AssertionError(s); }
    static void run(com.android.ide.common.rendering.api.RenderSession s, Runnable r) {
        Throwable[] bad = new Throwable[1];
        s.execute(() -> { try { r.run(); } catch (Throwable t) { bad[0] = t; } });
        if (bad[0] != null) throw new RuntimeException(bad[0]);
    }
    static Bitmap read(String f) { try { return BitmapFactory.decodeStream(new FileInputStream(f)); } catch (java.io.IOException e) { return null; } }
    /** Woolly Owls' words over a picture. */
    static void board(ViewGroup root, Context c, Bitmap under, Board.Now now) {
        root.removeAllViews(); android.widget.ImageView q = new android.widget.ImageView(c); q.setImageBitmap(under); Board b = new Board(c); b.show(now); 
                for (android.view.View z : new android.view.View[] {q, b}) { if (z.getParent() == null) root.addView(z, new ViewGroup.LayoutParams(1280, 720)); }
                for (android.view.View z = b; z != null; z = z.getParent() instanceof android.view.View ? (android.view.View) z.getParent() : null) z.forceLayout(); q.forceLayout();
                root.measure(android.view.View.MeasureSpec.makeMeasureSpec(1280, 1 << 30), android.view.View.MeasureSpec.makeMeasureSpec(720, 1 << 30)); root.layout(0, 0, 1280, 720); q.layout(0, 0, 1280, 720); b.layout(0, 0, 1280, 720); 
    }
    /** The Connect page: looking, found, nothing, the list, choosing a name, and Android's question. */
    static void connect(com.android.ide.common.rendering.api.RenderSession s, ViewGroup root, Context c, String to) throws Exception {
        Connect p = new Connect(RemotesTest.none()); ConnectView[] made = new ConnectView[1]; run(s, () -> { made[0] = new ConnectView(c, p); made[0].time = 1.9f; }); ConnectView v = made[0];
        java.util.List<Connect.Row> two = java.util.List.of(new Connect.Row(2, "Blue", 1, 6, 62), new Connect.Row(1, "White 3", 0, 12, 72), new Connect.Row(3, "White 1", 0, 1, 19));
        run(s, () -> { root.removeAllViews(); root.addView(v, new ViewGroup.LayoutParams(1280, 720)); for (android.view.View q = v; q != null; q = q.getParent() instanceof android.view.View ? (android.view.View) q.getParent() : null) q.forceLayout(); root.measure(android.view.View.MeasureSpec.makeMeasureSpec(1280, 1 << 30), android.view.View.MeasureSpec.makeMeasureSpec(720, 1 << 30)); root.layout(0, 0, 1280, 720); });
        for (int k = 0; k < 6; k++) { int n = k; run(s, () -> {
            if (n == 0) p.open(false); if (n == 1) { p.on(); p.show(two.subList(0, 1)); } if (n == 2) { p.at = Connect.At.NOTHING; }
            if (n == 3) { p.show(two); p.at = Connect.At.LIST; p.row = 0; p.side = 1; } if (n == 4) { p.row = 1; p.side = 0; p.press("a"); p.press("right"); } if (n == 5) { p.choosing = false; p.at = Connect.At.ASK; }
            v.invalidate(); });
            Render.save(s, new File(to, "connect-" + k + ".png")); }
    }
    /** Boots and Feathers' words over the pictures from DanceDump, if they are in the folder's dance part. */
    static void dance(com.android.ide.common.rendering.api.RenderSession s, ViewGroup root, Context c, String to) throws Exception {
        for (int w = 0; w < DanceDump.MOMENTS; w++) {
            Bitmap under = read(to + "/dance/k" + w + ".png"); if (under == null) return; DanceView.Now now = new DanceView.Now(DanceDump.moment(w));
            run(s, () -> { root.removeAllViews(); android.widget.ImageView q = new android.widget.ImageView(c); q.setImageBitmap(under); DanceView b = new DanceView(c); b.show(now); for (android.view.View z : new android.view.View[] {q, b}) root.addView(z, new ViewGroup.LayoutParams(1280, 720));
                for (android.view.View z = b; z != null; z = z.getParent() instanceof android.view.View ? (android.view.View) z.getParent() : null) z.forceLayout(); q.forceLayout();
                root.measure(android.view.View.MeasureSpec.makeMeasureSpec(1280, 1 << 30), android.view.View.MeasureSpec.makeMeasureSpec(720, 1 << 30)); root.layout(0, 0, 1280, 720); q.layout(0, 0, 1280, 720); b.layout(0, 0, 1280, 720); });
            Render.save(s, new File(to, "dance-" + w + ".png"));
        }
    }
    /** Ducks in a Row's words over the pictures from RideDump, if they are in the folder's ride part. */
    static void ride(com.android.ide.common.rendering.api.RenderSession s, ViewGroup root, Context c, String to) throws Exception {
        for (int w = 0; w < RideDump.MOMENTS; w++) {
            Bitmap under = read(to + "/ride/k" + w + ".png"); if (under == null) return; Ride g = RideDump.moment(w, null); RideView.Now now = new RideView.Now(g);
            run(s, () -> { root.removeAllViews(); android.widget.ImageView q = new android.widget.ImageView(c); q.setImageBitmap(under); RideView b = new RideView(c); b.show(now); BalanceView e = new BalanceView(c); e.show(g.phase == Ride.Phase.RIDE && g.balance.on, (float) g.balance.dot(), (float) g.balance.front(), (float) g.balance.line()); for (android.view.View z : new android.view.View[] {q, b, e}) root.addView(z, new ViewGroup.LayoutParams(z == e ? BalanceView.WIDE : 1280, z == e ? BalanceView.HIGH : 720)); e.forceLayout();
                for (android.view.View z = b; z != null; z = z.getParent() instanceof android.view.View ? (android.view.View) z.getParent() : null) z.forceLayout(); q.forceLayout();
                root.measure(android.view.View.MeasureSpec.makeMeasureSpec(1280, 1 << 30), android.view.View.MeasureSpec.makeMeasureSpec(720, 1 << 30)); root.layout(0, 0, 1280, 720); q.layout(0, 0, 1280, 720); b.layout(0, 0, 1280, 720); e.measure(android.view.View.MeasureSpec.makeMeasureSpec(BalanceView.WIDE, 1 << 30), android.view.View.MeasureSpec.makeMeasureSpec(BalanceView.HIGH, 1 << 30)); int left = g.own ? 1280 - 20 - BalanceView.WIDE : 40; e.layout(left, 40, left + BalanceView.WIDE, 40 + BalanceView.HIGH); });
            Render.save(s, new File(to, "ride-" + w + ".png"));
        }
    }
    /** Follow the Goose's words over the pictures from GooseDump, if they are in the folder's goose part. */
    static void goose(com.android.ide.common.rendering.api.RenderSession s, ViewGroup root, Context c, String to) throws Exception {
        for (int w = 0; w < GooseDump.MOMENTS; w++) {
            Bitmap under = read(to + "/goose/k" + w + ".png"); if (under == null) return; GooseView.Now now = new GooseView.Now(GooseDump.moment(w, null));
            run(s, () -> { root.removeAllViews(); android.widget.ImageView q = new android.widget.ImageView(c); q.setImageBitmap(under); GooseView b = new GooseView(c); b.show(now); for (android.view.View z : new android.view.View[] {q, b}) root.addView(z, new ViewGroup.LayoutParams(1280, 720));
                for (android.view.View z = b; z != null; z = z.getParent() instanceof android.view.View ? (android.view.View) z.getParent() : null) z.forceLayout(); q.forceLayout();
                root.measure(android.view.View.MeasureSpec.makeMeasureSpec(1280, 1 << 30), android.view.View.MeasureSpec.makeMeasureSpec(720, 1 << 30)); root.layout(0, 0, 1280, 720); q.layout(0, 0, 1280, 720); b.layout(0, 0, 1280, 720); });
            Render.save(s, new File(to, "goose-" + w + ".png"));
        }
    }
    public static void main(String[] a) throws Exception {
        var s = Render.open(a[0]);
        ViewGroup root = (ViewGroup) s.getRootViews().get(0).getViewObject();
        Context c = root.getContext();
        Front[] v = new Front[1];
        run(s, () -> {
            v[0] = new Front(c, new Bitmap[] {read(a[1] + "/long-tails.jpg"), read(a[1] + "/woolly-owls.jpg"), read(a[1] + "/boots-and-feathers.jpg"), read(a[1] + "/ducks-in-a-row.jpg"), read(a[1] + "/follow-the-goose.jpg")});
            root.addView(v[0], new ViewGroup.LayoutParams(-1, -1));
            v[0].move(-1); ok(v[0].selected() == 0, "stops at the left end"); v[0].select(0, false);
        });
        Render.save(s, new File(a[2], "front-1.png"));
        run(s, () -> v[0].controllers(3, new int[] {ConnectView.SHELL[0], ConnectView.SHELL[1], ConnectView.SHELL[3]}, true, true, ""));
        Render.save(s, new File(a[2], "front-2.png"));
        run(s, () -> { v[0].select(1, false); });
        Render.save(s, new File(a[2], "front-owls.png"));
        run(s, () -> { for (int i = 0; i < 5; i++) v[0].move(1); ok(v[0].selected() == 4, "stops at the right end"); v[0].select(3, false); v[0].controllers(1, new int[] {ConnectView.SHELL[0]}, true, true, "White 1"); });
        Render.save(s, new File(a[2], "front-3.png"));
        run(s, () -> { v[0].select(4, false); });
        Render.save(s, new File(a[2], "front-goose.png"));
        run(s, () -> { v[0].select(0, false); v[0].controllers(0, new int[0], false, true, ""); v[0].up(true); });
        Render.save(s, new File(a[2], "front-4.png"));
        run(s, () -> { v[0].up(false); v[0].select(2, false); v[0].controllers(1, new int[] {ConnectView.SHELL[1]}, false, true, ""); });
        Render.save(s, new File(a[2], "front-boots.png"));
        connect(s, root, c, a[2]);
        dance(s, root, c, a[2]);
        ride(s, root, c, a[2]);
        goose(s, root, c, a[2]);
        run(s, () -> { root.removeAllViews(); });
        run(s, () -> { root.removeAllViews(); root.setBackgroundColor(0xff6f7f95); Hold h = new Hold(c); root.addView(h, new ViewGroup.LayoutParams(800, 300)); for (android.view.View q = h; q != null; q = q.getParent() instanceof android.view.View ? (android.view.View) q.getParent() : null) q.forceLayout(); root.measure(android.view.View.MeasureSpec.makeMeasureSpec(1280, 1 << 30), android.view.View.MeasureSpec.makeMeasureSpec(720, 1 << 30)); root.layout(0, 0, 1280, 720); });
        Render.save(s, new File(a[2], "hold.png"));
        // Woolly Owls' words over the pictures already drawn from OwlsDump, if they are in the folder.
        Owls g = new Owls(7);
        for (int i = 0, w = 0; w < OwlsDump.MOMENTS; i++) {
            g.step(1 / 60f, g.pretend());
            if (!OwlsDump.now(w, g)) continue;
            Bitmap under = read(a[2] + "/k" + w + ".png");
            Board.Now now = new Board.Now(new Together(g, null, "", q -> { }));
            run(s, () -> board(root, c, under, now));
            Render.save(s, new File(a[2], "owls-" + w++ + ".png"));
        }
        for (int i = 0; i < OwlsDump.SWINGS; i++) {
            Bitmap under = read(a[2] + "/k" + (OwlsDump.MOMENTS + i) + ".png");
            Board.Now now = new Board.Now(new Together(OwlsDump.swing(i), null, "", q -> { }), true);
            run(s, () -> board(root, c, under, now));
            Render.save(s, new File(a[2], "swing-" + i + ".png"));
        }
        TogetherDump.play((w, side, two) -> {
            Bitmap under = read(a[2] + "/two/k" + (w * 2 + side) + ".png");
            Board.Now now = new Board.Now(two);
            run(s, () -> board(root, c, under, now));
            try { Render.save(s, new File(a[2], "two-" + w + "-" + (side == 0 ? "echo" : "bravo") + ".png")); } catch (Exception e) { throw new RuntimeException(e); }
        });
        s.dispose();
        System.out.println("front page drawn");
        System.exit(0);
    }
}
