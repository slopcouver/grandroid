package ca.grandroid.sharing;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The small web server: the page for the phone, and what that page asks. No Android classes, so the very same
 * code is tested on the Mac. See SPEC.md for every address.
 *
 * It listens on this device itself and on Tailscale's address, never on Wi-Fi. One request per connection.
 */
final class Server {
    /** 5555, 7000, 8090 (YouTube casting), 8873 and 47160 are taken on the projectors. */
    static final int PORT = 8020, MOST = 6, HEAD = 8 * 1024, JSON = 64 * 1024, PAGE = 30;
    static final int LOOK = 15_000, ANSWER = 60_000, HEAD_WAIT = 10_000, SILENCE = 30_000;

    interface Assets { byte[] read(String name) throws IOException; }

    private static final String SAFE = "default-src 'none'; script-src 'self'; style-src 'self'; connect-src 'self'; "
            + "img-src 'self' blob:; media-src blob:; frame-ancestors 'none'; base-uri 'none'; form-action 'none'";

    private final Store store;
    private final Phones phones;
    private final Assets assets;
    private final Supplier<List<InetAddress>> tunnel;
    private final Supplier<String> host;
    private final Consumer<String> log;
    private final Map<InetAddress, ServerSocket> open = new HashMap<>();
    private final Map<Socket, Long> lines = new ConcurrentHashMap<>();     // open ones, and since when we answer; 0: not yet
    private final Semaphore places = new Semaphore(MOST, true);
    private final Map<InetAddress, String> shut = new HashMap<>();         // where we should listen but cannot, and why
    private volatile String says = "Not started.";
    private volatile boolean reachable = true;
    private int port;
    private Thread looker;

    /** tunnel: Tailscale's addresses now. host: this projector's name on the tailnet, or null. */
    Server(Store store, Phones phones, Assets assets, Supplier<List<InetAddress>> tunnel, Supplier<String> host, int port, Consumer<String> log) {
        this.store = store;
        this.phones = phones;
        this.assets = assets;
        this.tunnel = tunnel;
        this.host = host;
        this.port = port;
        this.log = log;
    }

    String name() { return Words.name(host.get()); }

    /** What to type on the phone. */
    String address() {
        String h = host.get();
        if (h != null && !h.isEmpty()) return h + ":" + port();
        List<InetAddress> t = tunnel.get();
        return (t.isEmpty() ? "127.0.0.1" : t.get(0).getHostAddress()) + ":" + port();
    }

    synchronized int port() { return port; }

    /** False while a phone cannot connect, because another app has our port. Never waits. */
    boolean reachable() { return reachable; }

    /** How it is now, in plain words, for the log and dumpsys. */
    String says() { return says; }

    /** After each look. Said in the log only when it changed. */
    private void sum() {
        List<String> on = new ArrayList<>(), not = new ArrayList<>();
        boolean tail = false;
        for (InetAddress a : open.keySet()) { on.add(a.getHostAddress() + ":" + port); tail |= Net.tailscale(a); }
        for (Map.Entry<InetAddress, String> e : shut.entrySet()) not.add(e.getKey().getHostAddress() + ":" + port + " (" + e.getValue() + ")");
        reachable = tail || not.isEmpty();
        String now = !reachable ? "PHONES CANNOT CONNECT. Another app may have port " + port + ". Messages can still be read here."
                : tail ? "Phones can connect." : "No phone can connect: Tailscale is off.";
        now += " Open: " + (on.isEmpty() ? "nothing" : String.join(", ", on)) + ".";
        if (!not.isEmpty()) now += " Not open: " + String.join(", ", not) + ", tried again every " + LOOK / 1000 + " seconds.";
        tell(now);
    }

    private void tell(String now) {
        if (now.equals(says)) return;
        says = now;
        log.accept(now);
    }

    // ------------------------------------------------------------ listening

    synchronized void start() {
        if (looker != null) return;
        look();
        looker = Store.daemon(() -> {
            try {
                for (int i = 1; ; i++) {
                    Thread.sleep(LOOK);
                    look();
                    if (i % 240 == 0) store.tidy();     // every hour
                }
            } catch (InterruptedException e) { }        // stopped
        }, "messages-look");
        looker.start();
    }

    synchronized void stop() {
        if (looker == null) return;
        looker.interrupt();
        looker = null;
        for (ServerSocket s : open.values()) close(s);
        open.clear();
        for (Socket s : lines.keySet()) close(s);
        shut.clear();
        tell("Stopped.");
    }

    /** Tailscale may come, go or change its address at any time. */
    synchronized void look() {
        // A phone that is gone while we write to it would keep its place for a quarter of an hour.
        for (Map.Entry<Socket, Long> e : lines.entrySet()) if (e.getValue() != 0 && System.nanoTime() - e.getValue() > ANSWER * 1_000_000L) close(e.getKey());
        List<InetAddress> want = new ArrayList<>();
        want.add(Net.itself());
        for (InetAddress a : tunnel.get()) if (Net.tailscale(a)) want.add(a);
        open.entrySet().removeIf(e -> {
            if (want.contains(e.getKey()) && !e.getValue().isClosed()) return false;
            close(e.getValue());
            return true;
        });
        shut.keySet().retainAll(want);
        for (InetAddress a : want) {
            if (open.containsKey(a)) continue;
            ServerSocket s = null;
            try {
                s = new ServerSocket();
                s.setReuseAddress(true);
                s.bind(new InetSocketAddress(a, port), 16);
                if (port == 0) port = s.getLocalPort();
                open.put(a, s);
                shut.remove(a);
                ServerSocket mine = s;
                Store.daemon(() -> listen(mine), "messages-listen").start();
            } catch (IOException e) {
                if (s != null) close(s);
                shut.put(a, String.valueOf(e.getMessage()));     // tried again at the next look
            }
        }
        sum();
    }

    private static void close(java.io.Closeable c) { try { c.close(); } catch (IOException e) { } }

    private void listen(ServerSocket on) {
        while (!on.isClosed()) {
            Socket s;
            try {
                s = on.accept();
            } catch (IOException e) {
                if (on.isClosed()) return;
                log.accept("accept: " + e.getMessage());
                close(on);                              // opened again at the next look
                return;
            }
            if (!Net.allowed(s.getLocalAddress(), s.getInetAddress())) { close(s); continue; }
            places.acquireUninterruptibly();            // the others wait their turn
            if (on.isClosed()) { close(s); places.release(); return; }      // it ended meanwhile
            try {
                Store.daemon(() -> {
                    try { serve(s); } finally { close(s); places.release(); }
                }, "messages-phone").start();
            } catch (Throwable t) { close(s); places.release(); }
        }
    }

    // ------------------------------------------------------------ one request

    private static final class Request {
        String method, path, query = "";
        final Map<String, String> head = new HashMap<>();
        InputStream in;
        OutputStream out;
        long length;            // of the body
        InetAddress local;
    }

    private static final class Answer {
        int status = 200;
        String type = "application/json; charset=utf-8";
        byte[] body = new byte[0];
        File file;
        Answer(int status) { this.status = status; }
        Answer(String type, byte[] body) { this.type = type; this.body = body; }
        Answer(Object json) { body = Json.write(json).getBytes(StandardCharsets.UTF_8); }
    }

    private void serve(Socket s) {
        Request r = new Request();
        lines.put(s, 0L);
        try {
            s.setTcpNoDelay(true);
            s.setSoTimeout(HEAD_WAIT);
            r.in = new BufferedInputStream(s.getInputStream(), 16 * 1024);
            r.out = s.getOutputStream();
            r.local = s.getLocalAddress();
            Answer a;
            try {
                if (!head(r)) return;                   // opened and closed again without a word
                s.setSoTimeout(SILENCE);
                a = answer(r);
            } catch (Refused e) {
                a = new Answer(e.body);
                a.status = e.status;
            } catch (Gone e) {
                return;
            } catch (IOException | RuntimeException e) {
                log.accept("failed: " + r.method + " " + e);
                a = new Answer(Json.map("error", "storage"));
                a.status = 500;
            }
            lines.put(s, System.nanoTime());
            send(r, a);
            // Closing with unread bytes would throw our answer away before the phone has read it.
            s.shutdownOutput();
            s.setSoTimeout(2_000);
            byte[] b = new byte[16 * 1024];
            long end = System.nanoTime() + 5_000_000_000L;
            while (r.in.read(b) > 0 && System.nanoTime() < end) { }
        } catch (IOException e) {
            // The phone is gone. What arrived is kept.
        } finally {
            lines.remove(s);
        }
    }

    private static Refused bad() { return new Refused(400, "bad"); }

    /** Reads the first line and the headers. False if there was nothing at all. */
    private static boolean head(Request r) throws IOException, Refused {
        StringBuilder b = new StringBuilder();
        long end = System.nanoTime() + HEAD_WAIT * 1_000_000L;
        for (int same = 0; same < 4; ) {                // until \r\n\r\n
            int c;
            try { c = r.in.read(); } catch (IOException e) { throw new Gone(); }
            if (c < 0) { if (b.length() == 0) return false; throw bad(); }
            if (c == 0x16 && b.length() == 0) throw new Gone();     // https: a phone may try that first, and must not wait for us
            if (b.length() >= HEAD) throw new Refused(431, "headers");
            if (System.nanoTime() > end) throw new Gone();
            same = c == "\r\n\r\n".charAt(same) ? same + 1 : c == '\r' ? 1 : 0;
            b.append((char) c);
        }
        String[] lines = b.toString().substring(0, b.length() - 4).split("\r\n", -1);
        String[] first = lines[0].split(" ", -1);
        if (first.length != 3 || !first[2].matches("HTTP/1\\.[01]") || !first[0].matches("[A-Z]{1,10}") || !first[1].startsWith("/")) throw bad();
        r.method = first[0];
        int q = first[1].indexOf('?');
        r.path = q < 0 ? first[1] : first[1].substring(0, q);
        if (q >= 0) r.query = first[1].substring(q + 1);
        for (int i = 1; i < lines.length; i++) {
            int c = lines[i].indexOf(':');
            if (c <= 0 || !lines[i].substring(0, c).matches("[!#$%&'*+.^_`|~0-9A-Za-z-]+")) throw bad();
            String k = lines[i].substring(0, c).toLowerCase(Locale.ROOT);
            if (r.head.put(k, lines[i].substring(c + 1).trim()) != null && Set.of("host", "origin", "content-length", "x-sharing-key").contains(k)) throw bad();
        }
        return true;
    }

    private Answer answer(Request r) throws IOException, Refused {
        // Another web page, or a name that points here, gets no further than this.
        String h = r.head.getOrDefault("host", "").toLowerCase(Locale.ROOT);
        if (!isUs(h, r.local)) throw new Refused(421, "host");
        String origin = r.head.get("origin");
        boolean get = r.method.equals("GET");
        if (origin == null ? !get : !origin.toLowerCase(Locale.ROOT).equals("http://" + h)) throw new Refused(403, "origin");

        if (r.head.containsKey("transfer-encoding")) throw new Refused(411, "length");
        String length = r.head.get("content-length");
        if (length == null && !get && !r.method.equals("DELETE")) throw new Refused(411, "length");
        if (length != null) {
            if (!length.matches("[0-9]{1,18}")) throw bad();
            r.length = Long.parseLong(length);
        }

        if (!r.path.startsWith("/api/")) return page(r);
        String[] p = r.path.substring(5).split("/", -1);
        String what = r.method + " " + p[0] + (p.length > 2 ? " " + p[2] : "") + " " + p.length;
        if (what.equals("GET hello 1")) return new Answer(Json.map("name", name(), "v", 1));
        if (what.equals("POST pair 1")) {
            Map<String, Object> in = json(r);
            String code = text(in, "code", 12).replaceAll("[^0-9]", ""), device = text(in, "device", 30);
            return new Answer(phones.pair(code, name(in), device.isEmpty() ? "Phone" : device));
        }
        Phones.Phone me = phones.who(r.head.get("x-sharing-key"));
        if (me == null) throw new Refused(401, "key");
        switch (what) {
            case "GET state 1": {
                List<Object> l = new ArrayList<>();
                for (Phones.Phone x : phones.all()) l.add(Json.map("id", x.id, "name", x.name, "device", x.device, "used", x.used));
                return new Answer(Json.map("name", name(), "room", store.room(), "me", me.id, "phones", l));
            }
            case "POST me 1":
                phones.rename(me.id, name(json(r)));
                return new Answer(204);
            case "POST code 1": {
                Phones.Code c = phones.code();
                if (c.digits == null) throw new Refused(429, "locked", "seconds", (c.left + 999) / 1000);
                return new Answer(Json.map("code", c.digits, "seconds", c.left / 1000));
            }
            case "DELETE phones 2":
                phones.remove(p[1]);
                store.forget(p[1]);
                return new Answer(204);
            case "GET messages 1": return new Answer(some(number(r.query, "before", Long.MAX_VALUE)));
            case "POST messages 1": return new Answer(store.begin(me, json(r)));
            default:
        }
        if (p.length > 1 && p[0].equals("messages") && Store.isId(p[1])) {
            switch (what) {
                case "DELETE messages 2":
                    store.remove(p[1]);
                    return new Answer(204);
                case "POST messages done 3": return new Answer(store.done(p[1]).json());
                case "PUT messages parts 4": {
                    if (r.length > Store.PIECE) throw new Refused(413, "large");
                    goOn(r);
                    InputStream in = new Body(r);
                    return new Answer(Json.map("have", store.write(p[1], count(p[3]), number(r.query, "at", 0), in, r.length)));
                }
                case "GET messages pictures 4": {
                    Message m = store.get(p[1]);
                    int n = count(p[3]);
                    File f = m == null || n < 0 || n >= m.pictures().size() ? null
                            : r.query.equals("small=1") ? store.small(m, n) : m.pictures().get(n);
                    if (f == null || !f.isFile()) throw new Refused(404, "none");
                    Answer a = new Answer("image/jpeg", null);
                    a.file = f;
                    return a;
                }
                default:
            }
        }
        throw new Refused(404, "none");
    }

    /** host: with the port, as the phone wrote it. */
    private boolean isUs(String h, InetAddress local) {
        String end = ":" + port();
        if (!h.endsWith(end)) return false;
        h = h.substring(0, h.length() - end.length());
        if (h.equals(local.getHostAddress())) return true;
        String us = host.get();
        if (us == null || us.isEmpty()) return false;
        us = us.toLowerCase(Locale.ROOT);
        return h.equals(us) || h.equals(us.split("\\.")[0]);
    }

    private Map<String, Object> some(long before) {
        List<Object> l = new ArrayList<>();
        boolean more = false;
        for (Message m : store.all()) {
            if (m.seq >= before) continue;
            if (l.size() == PAGE) { more = true; break; }
            l.add(m.json());
        }
        return Json.map("messages", l, "more", more);
    }

    private Answer page(Request r) throws IOException, Refused {
        if (!r.method.equals("GET")) throw new Refused(404, "none");
        switch (r.path) {
            case "/": {
                String s = new String(assets.read("index.html"), StandardCharsets.UTF_8), n = name();
                return new Answer("text/html; charset=utf-8", s.replace("{{name}}", n.replaceAll("[^\\p{L}\\p{N} -]", "")).getBytes(StandardCharsets.UTF_8));
            }
            case "/page.js": return new Answer("text/javascript; charset=utf-8", assets.read("page.js"));
            case "/page.css": return new Answer("text/css; charset=utf-8", assets.read("page.css"));
            case "/icon.png": return new Answer("image/png", assets.read("icon.png"));
            default: throw new Refused(404, "none");
        }
    }

    // ------------------------------------------------------------ parts of a request

    private static Map<String, Object> json(Request r) throws IOException, Refused {
        if (r.length > JSON) throw new Refused(413, "large");
        goOn(r);
        byte[] b = new byte[(int) r.length];
        InputStream in = new Body(r);
        long end = System.nanoTime() + SILENCE * 1_000_000L;
        for (int n = 0, got; n < b.length; n += got) {
            got = in.read(b, n, b.length - n);
            if (got < 0 || System.nanoTime() > end) throw new Gone();
        }
        try { return Json.object(new String(b, StandardCharsets.UTF_8)); } catch (IllegalArgumentException e) { throw bad(); }
    }

    /** The phone went away, or said nothing for too long. Not a fault here. */
    static final class Gone extends IOException { }

    /** The body, so that a broken connection is not taken for a broken disk. */
    private static final class Body extends InputStream {
        private final Request r;
        Body(Request r) { this.r = r; }
        @Override public int read() throws IOException { throw new IOException("not used"); }
        @Override public int read(byte[] b, int from, int n) throws IOException {
            try { return r.in.read(b, from, n); } catch (IOException e) { throw new Gone(); }
        }
    }

    private static void goOn(Request r) throws IOException {
        if (!"100-continue".equalsIgnoreCase(r.head.get("expect"))) return;
        r.out.write("HTTP/1.1 100 Continue\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
        r.out.flush();
    }

    private static String text(Map<String, Object> in, String k, int most) throws Refused {
        Object o = in.get(k);
        if (o != null && !(o instanceof String)) throw bad();
        return o == null ? "" : Words.clean((String) o, most, false);
    }

    private static String name(Map<String, Object> in) throws Refused {
        String n = text(in, "name", Phones.NAME);
        if (n.isEmpty()) throw new Refused(400, "name");
        return n;
    }

    private static int count(String s) { return s.matches("[0-9]{1,3}") ? Integer.parseInt(s) : -1; }

    private static long number(String query, String k, long without) throws Refused {
        if (query.isEmpty()) return without;
        if (!query.matches(k + "=[0-9]{1,18}")) throw bad();
        return Long.parseLong(query.substring(k.length() + 1));
    }

    // ------------------------------------------------------------ the answer

    private static final Map<Integer, String> SAYS = Map.of(200, "OK", 204, "No Content", 400, "Bad Request", 401, "Unauthorized",
            403, "Forbidden", 404, "Not Found", 409, "Conflict", 500, "Internal Server Error", 507, "Insufficient Storage");

    private static void send(Request r, Answer a) throws IOException {
        long n = a.file != null ? a.file.length() : a.body.length;
        StringBuilder b = new StringBuilder("HTTP/1.1 " + a.status + " " + SAYS.getOrDefault(a.status, "Refused") + "\r\n");
        if (a.status != 204) b.append("Content-Type: ").append(a.type).append("\r\nContent-Length: ").append(n).append("\r\n");
        b.append("Connection: close\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\n")
                .append("Referrer-Policy: same-origin\r\nCross-Origin-Resource-Policy: same-origin\r\nContent-Security-Policy: ").append(SAFE).append("\r\n\r\n");
        r.out.write(b.toString().getBytes(StandardCharsets.ISO_8859_1));
        if (a.status != 204 && a.file == null) r.out.write(a.body);
        if (a.file != null) try (InputStream in = new FileInputStream(a.file)) {
            byte[] c = new byte[64 * 1024];
            for (int got; n > 0 && (got = in.read(c, 0, (int) Math.min(c.length, n))) > 0; n -= got) r.out.write(c, 0, got);
        }
        r.out.flush();
    }
}
