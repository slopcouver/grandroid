package ca.grandroid.sharing;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import javax.imageio.ImageIO;

/**
 * The very same server, on the Mac, only on 127.0.0.1. Started by serve.sh and by phone.mjs.
 * MacServer FOLDER PORT HOST. Then one command on each line; each is answered with one line:
 * code | fresh | list | see | thumb | off | on | room BYTES | end     (see and thumb: the newest message)
 */
public class MacServer {
    /** As Android does it on the projector. */
    static boolean small(File from, File to, int most) throws IOException {
        BufferedImage i = ImageIO.read(from);
        if (i == null) return false;
        double s = Math.min(1, most / (double) Math.max(i.getWidth(), i.getHeight()));
        BufferedImage o = new BufferedImage((int) Math.max(1, Math.round(i.getWidth() * s)), (int) Math.max(1, Math.round(i.getHeight() * s)), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = o.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(i, 0, 0, o.getWidth(), o.getHeight(), null);
        return ImageIO.write(o, "jpg", to);
    }

    static Server.Assets page() { return n -> Files.readAllBytes(new File(System.getProperty("page"), n).toPath()); }

    public static void main(String[] a) throws Exception {
        File in = new File(a[0]);
        AtomicLong free = new AtomicLong(2_400_000_000L);
        new File(in, "own").mkdirs();
        Store store = new Store(new File(in, "own"), new File(in, "sdcard"), free::get, System::currentTimeMillis, MacServer::small);
        Phones phones = new Phones(new File(in, "own"), System::currentTimeMillis, () -> System.nanoTime() / 1_000_000);
        Server server = new Server(store, phones, page(), List::of, () -> a[2], Integer.parseInt(a[1]), s -> System.err.println("  " + s));
        server.start();
        System.out.println("ready " + server.port());
        BufferedReader r = new BufferedReader(new InputStreamReader(System.in));
        for (String l; (l = r.readLine()) != null && !l.equals("end"); ) {
            String[] w = l.trim().split(" ");
            Message m = store.all().isEmpty() ? null : store.all().get(0);
            switch (w[0]) {
                case "code": System.out.println(phones.code().digits); break;
                case "fresh": System.out.println(phones.fresh().digits); break;
                case "list": { StringBuilder b = new StringBuilder("["); for (Message x : store.all()) b.append(b.length() > 1 ? "," : "").append(Json.write(x.kept())); System.out.println(b + "]"); break; }
                case "see": store.see(m.id); System.out.println("ok"); break;
                case "thumb": store.thumb(m.id); System.out.println("ok"); break;
                case "off": server.stop(); System.out.println("ok"); break;
                case "on": server.start(); System.out.println("ok"); break;
                case "room": free.set(Long.parseLong(w[1]) + Store.FREE); System.out.println("ok"); break;
                default: System.out.println("?");
            }
        }
        System.exit(0);
    }
}
