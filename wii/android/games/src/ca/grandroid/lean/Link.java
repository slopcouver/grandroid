package ca.grandroid.lean;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.util.Arrays;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.function.Consumer;
import javax.crypto.Mac;

/**
 * Carries messages to the one other projector while Woolly Owls is open, and closes with it. Listens on one address only.
 * Something from anyone else, of another size, or without the secret is dropped: nothing is answered, saved or opened.
 */
final class Link implements Together.Post {
    private static final int MOST = 60;                    // a second; the other side sends ten
    private final InetSocketAddress here, there;
    private final byte[] me, other, secret;
    private final Consumer<String> log;
    private final ArrayBlockingQueue<Wire> in = new ArrayBlockingQueue<>(32);
    private final ArrayBlockingQueue<byte[]> out = new ArrayBlockingQueue<>(8);
    private final Mac signer;
    private volatile DatagramSocket socket;
    private volatile boolean open = true;

    Link(Home h, Consumer<String> log) throws IOException { this(h, new InetSocketAddress(java.net.InetAddress.getByAddress(h.address), Home.PORT), new InetSocketAddress(java.net.InetAddress.getByAddress(h.otherAddress), Home.PORT), log); }
    /** For the Mac test, which has both homes on one machine. */
    Link(Home h, InetSocketAddress here, InetSocketAddress there, Consumer<String> log) {
        this.here = here; this.there = there; me = h.address; other = h.otherAddress; secret = h.secret; this.log = log;
        signer = Wire.mac(secret);
        Thread a = new Thread(this::listen, "owls in"), b = new Thread(this::speak, "owls out");
        a.setDaemon(true); b.setDaemon(true);
        a.start(); b.start();
    }
    @Override public void send(Wire w) { out.offer(w.pack(signer, me)); }
    @Override public Wire next() { return in.poll(); }

    private void listen() {
        Mac mac = Wire.mac(secret);
        byte[] d = new byte[Wire.SIZE + 1];                // one more, so a longer message shows
        long second = 0; int n = 0; boolean said = false;
        while (open) {
            try (DatagramSocket s = new DatagramSocket(here)) {
                socket = s;
                if (!open) return;
                log.accept("two homes: ready"); said = false;
                DatagramPacket p = new DatagramPacket(d, d.length);
                while (open) {
                    p.setLength(d.length);
                    s.receive(p);
                    if (!there.equals(p.getSocketAddress())) continue;
                    long now = System.nanoTime() / 1000000000L;
                    if (now != second) { second = now; n = 0; }
                    if (++n > MOST) continue;
                    Wire w = Wire.read(d, p.getLength(), mac, other);
                    if (w != null) in.offer(w);
                }
            } catch (IOException e) { if (open && !said) { said = true; log.accept("two homes: not now (" + e.getMessage() + ")"); } }
            finally { socket = null; }
            // Tailscale may not be up yet; look again in a while.
            for (int i = 0; open && i < 30; i++) try { Thread.sleep(100); } catch (InterruptedException e) { return; }
        }
    }
    private void speak() {
        while (open || !out.isEmpty()) {
            try {
                byte[] d = out.poll(200, java.util.concurrent.TimeUnit.MILLISECONDS);
                DatagramSocket s = socket;
                if (d != null && s != null) s.send(new DatagramPacket(d, d.length, there));
            } catch (IOException e) { /* the other one is not there: the game notices the silence */ } catch (InterruptedException e) { break; }
        }
        DatagramSocket s = socket;
        if (s != null) s.close();                          // this ends listening
    }
    /** Says what is waiting to be sent, then closes the port. */
    @Override public void close() { open = false; }
}
