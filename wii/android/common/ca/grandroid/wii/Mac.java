package ca.grandroid.wii;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** The other way to reach the board: lab/server.mjs on a Mac on this Wi-Fi. Found by itself, since its address can change. */
public final class Mac {
    public interface Skip { boolean now(); }
    private final int port;
    private final Skip skip;
    private volatile boolean running = true;
    private volatile String host, live;
    private volatile long at;
    private volatile HttpURLConnection open;

    /** last is where the Mac was before, or null. While skip says so (the board is connected directly) it doesn't search. */
    public Mac(String last, int port, Skip skip) { host = last; this.port = port; this.skip = skip; new Thread(this::run).start(); }
    public void stop() { running = false; HttpURLConnection c = open; if (c != null) new Thread(c::disconnect).start(); }

    /** The newest reading from the Mac as JSON, or null if none came in the last two seconds. */
    public String live() { return live != null && System.nanoTime() - at < 2000000000L ? live : null; }
    public String host() { return live() == null ? null : host; }

    private void run() {
        int wait = 5;
        while (running) {
            if (host != null && isGame(host, port, 2500)) { wait = 5; follow(); }
            else if (!skip.now()) {
                String h = search(port);
                if (h != null) { host = h; continue; }
                wait = Math.min(60, wait * 2);          // no Mac here: ask the network less and less often
            }
            for (int i = 0; running && i < wait * 4; i++) try { Thread.sleep(250); } catch (InterruptedException e) { return; }
        }
    }

    private void follow() {
        try {
            HttpURLConnection c = open = (HttpURLConnection) new URL("http://" + host + ":" + port + "/live").openConnection();
            c.setConnectTimeout(2500);
            c.setReadTimeout(5000);
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
                for (String l; running && (l = r.readLine()) != null; )
                    if (l.startsWith("data: {") && l.endsWith("}")) { live = l.substring(6); at = System.nanoTime(); }
            }
        } catch (Exception e) { /* gone or asleep: the loop asks again */ }
        open = null;
    }

    private static boolean isGame(String host, int port, int wait) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL("http://" + host + ":" + port + "/").openConnection();
            c.setConnectTimeout(wait);
            c.setReadTimeout(wait);
            byte[] b = new byte[400];
            int n = 0, k;
            try (InputStream in = c.getInputStream()) { while (n < b.length && (k = in.read(b, n, b.length - n)) > 0) n += k; }
            return new String(b, 0, n, "UTF-8").contains("<title>Lean</title>");
        } catch (Exception e) { return false; } finally { if (c != null) c.disconnect(); }
    }

    /** Asks every address on this home network for the game page. */
    private static String search(int port) {
        ExecutorService pool = Executors.newFixedThreadPool(32);
        try {
            List<Callable<String>> asks = new ArrayList<>();
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (n.isLoopback() || !n.isUp()) continue;
                for (InterfaceAddress a : n.getInterfaceAddresses()) {
                    InetAddress ip = a.getAddress();
                    if (!(ip instanceof Inet4Address) || !ip.isSiteLocalAddress()) continue;
                    String s = ip.getHostAddress(), base = s.substring(0, s.lastIndexOf('.') + 1);
                    for (int i = 1; i < 255; i++) { final String h = base + i; if (!h.equals(s)) asks.add(() -> isGame(h, port, 1200) ? h : null); }
                }
            }
            for (Future<String> r : pool.invokeAll(asks)) if (r.get() != null) return r.get();
        } catch (Exception e) { /* no network yet: try again shortly */ } finally { pool.shutdownNow(); }
        return null;
    }
}
