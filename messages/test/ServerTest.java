package ca.grandroid.sharing;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/** Starts the real server on 127.0.0.1 and talks to it as a phone, a stranger and a broken connection would. */
public class ServerTest {
    static final String NAME = "projector-maple.example.ts.net";
    static final long T = new GregorianCalendar(2026, Calendar.DECEMBER, 27, 22, 41).getTimeInMillis(), HOUR = 3_600_000, DAY = 24 * HOUR;
    static int n;
    static File root;
    static final AtomicLong free = new AtomicLong(2_400_000_000L), clock = new AtomicLong(T), ticks = new AtomicLong(1_000_000);
    static List<InetAddress> tunnel = List.of();
    static final List<String> log = Collections.synchronizedList(new ArrayList<>());
    static Store store;
    static Phones phones;
    static Server server;
    static int port;
    static String key;

    static void eq(Object want, Object got) { n++; if (!Objects.equals(want, got)) throw new AssertionError("want " + want + ", got " + got); }
    static void yes(boolean b, String what) { n++; if (!b) throw new AssertionError(what); }

    // ------------------------------------------------------------ a phone made of a socket

    static final class Reply {
        int status; String head; byte[] body;
        Map<String, Object> json() { return Json.object(new String(body, StandardCharsets.UTF_8)); }
        String error() { return (String) json().get("error"); }
    }

    static Reply read(Socket s) throws IOException {
        s.setSoTimeout(15_000);
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] c = new byte[65536];
        for (int k; (k = s.getInputStream().read(c)) > 0; ) b.write(c, 0, k);
        String all = b.toString("ISO-8859-1");
        if (all.startsWith("HTTP/1.1 100")) all = all.substring(all.indexOf("\r\n\r\n") + 4);
        Reply r = new Reply();
        if (all.isEmpty()) return r;
        r.status = Integer.parseInt(all.substring(9, 12));
        int at = all.indexOf("\r\n\r\n");
        r.head = all.substring(0, at);
        r.body = all.substring(at + 4).getBytes("ISO-8859-1");
        return r;
    }

    static Reply raw(String s) throws IOException { return raw(s.getBytes(StandardCharsets.UTF_8)); }
    static Reply raw(byte[] b) throws IOException {
        try (Socket s = new Socket("127.0.0.1", port)) {
            s.getOutputStream().write(b);
            return read(s);
        }
    }

    static byte[] request(String what, String key, byte[] body, String... more) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        String host = NAME + ":" + port;
        StringBuilder h = new StringBuilder(what + " HTTP/1.1\r\nHost: " + host + "\r\n");
        if (!what.startsWith("GET")) h.append("Origin: http://" + host + "\r\n");
        if (key != null) h.append("X-Sharing-Key: " + key + "\r\n");
        if (body != null) h.append("Content-Length: " + body.length + "\r\n");
        for (String m : more) h.append(m).append("\r\n");
        b.write((h + "\r\n").getBytes(StandardCharsets.UTF_8));
        if (body != null) b.write(body);
        return b.toByteArray();
    }

    static Reply get(String path) throws IOException { return raw(request("GET " + path, key, null)); }
    static Reply post(String path, Object json) throws IOException { return raw(request("POST " + path, key, json == null ? new byte[0] : Json.write(json).getBytes(StandardCharsets.UTF_8))); }
    static Reply put(String id, int part, long at, byte[] b) throws IOException { return raw(request("PUT /api/messages/" + id + "/parts/" + part + "?at=" + at, key, b)); }
    static Reply delete(String path) throws IOException { return raw(request("DELETE " + path, key, null)); }

    static String id() { return UUID.randomUUID().toString(); }
    static Map<String, Object> message(String id, String note, List<Object> photos, Object play) { return Json.map("id", id, "sentAt", clock.get(), "note", note, "photos", photos, "play", play); }

    static byte[] some(int size, String start) {
        byte[] b = new byte[size];
        new Random(size).nextBytes(b);
        System.arraycopy(start.getBytes(StandardCharsets.ISO_8859_1), 0, b, 0, start.length());
        return b;
    }
    static byte[] photo(int w, int h) throws IOException {
        File f = new File(root, "made.jpg");
        javax.imageio.ImageIO.write(Pictures.scene(w, h), "jpg", f);
        return Files.readAllBytes(f.toPath());
    }

    /** A whole message, as the page sends it. */
    static String send(String note, List<byte[]> photos, Map<String, Object> play, byte[]... files) throws IOException {
        String id = id();
        List<Object> sizes = new ArrayList<>();
        for (byte[] p : photos) sizes.add((long) p.length);
        Reply r = post("/api/messages", message(id, note, sizes, play));
        eq(200, r.status);
        List<byte[]> all = new ArrayList<>(photos);
        all.addAll(Arrays.asList(files));
        eq(all.size(), ((List<?>) r.json().get("parts")).size());
        for (int i = 0; i < all.size(); i++) eq((long) all.get(i).length, put(id, i, 0, all.get(i)).json().get("have"));
        r = post("/api/messages/" + id + "/done", null);
        eq(200, r.status);
        eq(id, r.json().get("id"));
        clock.addAndGet(1000);
        return id;
    }

    static void open() throws Exception {
        if (server != null) server.stop();
        File own = new File(root, "own");
        own.mkdirs();
        store = new Store(own, new File(root, "sdcard"), free::get, clock::get, MacServer::small);
        phones = new Phones(own, clock::get, ticks::get);
        server = new Server(store, phones, MacServer.page(), () -> tunnel, () -> NAME, 0, log::add);
        server.start();
        port = server.port();
    }

    static String hash(File f) throws Exception {
        MessageDigest d = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(f)) { byte[] b = new byte[65536]; for (int k; (k = in.read(b)) > 0; ) d.update(b, 0, k); }
        return Base64.getEncoder().encodeToString(d.digest());
    }
    static List<String> files(String dir) { String[] l = new File(root, "sdcard/" + dir).list(); if (l == null) return List.of(); Arrays.sort(l); return List.of(l); }

    interface Check { void run() throws Exception; }
    static void check(String what, Check c) throws Exception {
        int was = n;
        long t = System.nanoTime();
        c.run();
        System.out.printf("  %-52s %4d ok, %d ms%n", what, n - was, (System.nanoTime() - t) / 1_000_000);
    }

    public static void main(String[] a) {
        try { run(new File(a[0])); } catch (Throwable t) { t.printStackTrace(); System.exit(1); }
        System.out.println("server: " + n + " checks");
        System.exit(0);
    }

    static void run(File dir) throws Exception {
        root = dir;
        check("words, days, links", ServerTest::words);
        check("kinds of files", ServerTest::kinds);
        check("JSON", ServerTest::json);
        check("which presses count", ServerTest::hands);
        check("which addresses are ours", ServerTest::addresses);
        open();
        check("the page", ServerTest::page);
        check("numbers: right, wrong, old, used, locked", ServerTest::numbers);
        check("another page, another name, no key", ServerTest::strangers);
        check("broken requests", ServerTest::broken);
        check("messages of every kind", ServerTest::messages);
        check("what is refused", ServerTest::refused);
        check("seen, thumbs up, a wrong clock", ServerTest::seen);
        check("no room", ServerTest::room);
        check("a 120 MB video, cut off three times", ServerTest::video);
        check("a connection that hangs, and a new one", ServerTest::hangs);
        check("two phones at once, and too many", ServerTest::both);
        check("the power goes at any moment", ServerTest::power);
        check("removing", ServerTest::removing);
        check("a hundred messages, page by page", ServerTest::many);
        check("a phone that tries https first", ServerTest::https);
        check("the viewer never waits for a slow disk", ServerTest::slowDisk);
        check("the last bytes before a power cut are not trusted", ServerTest::tail);
        check("another app has the port", ServerTest::taken);
        check("off and on", ServerTest::offOn);
        eq(List.of(), log.stream().filter(s -> s.startsWith("failed") || s.startsWith("accept")).toList());
    }

    // ------------------------------------------------------------ without the server

    static void words() {
        eq("Today, 10:41 PM", Words.when(T, T + 1000));
        eq("Yesterday, 10:41 PM", Words.when(T, T + 2 * HOUR));
        eq("Sunday", Words.when(T, T + 2 * DAY));
        eq("Sunday", Words.day(T, T + 6 * DAY));
        eq("27 December", Words.when(T, T + 7 * DAY));
        eq("27 December 2026", Words.when(T, T + 330 * DAY));
        eq("Today, 10:41 PM", Words.when(T, T - 60_000));       // two clocks are never the same
        eq("", Words.when(T, T - HOUR)); eq("", Words.when(0, T));
        eq("dQw4w9WgXcQ", Words.youtube("https://youtu.be/dQw4w9WgXcQ?si=abc"));
        for (String s : new String[] {"https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=3", "https://m.youtube.com/watch?app=x&v=dQw4w9WgXcQ", "http://youtube.com/shorts/dQw4w9WgXcQ",
                "https://music.youtube.com/watch?v=dQw4w9WgXcQ", " https://www.youtube.com/live/dQw4w9WgXcQ?feature=share "}) eq("dQw4w9WgXcQ", Words.youtube(s));
        for (String s : new String[] {"", "x", "https://youtube.com.example.org/watch?v=dQw4w9WgXcQ", "https://example.org/dQw4w9WgXcQ", "javascript:alert(1)", "https://a@youtu.be/dQw4w9WgXcQ",
                "https://youtu.be:81/dQw4w9WgXcQ", "https://youtu.be/short", "https://www.youtube.com/playlist?list=PL1", "https://youtu.be/dQw4w9WgXcQ/..", "intent://youtu.be/dQw4w9WgXcQ"}) eq(null, Words.youtube(s));
        eq("Maple", Words.name(NAME)); eq("Projector", Words.name(null));
        eq("ab c", Words.clean(" a\u0000b\u202E\nc ".replace("\u0000", ""), 20, false));
        eq("a\nb", Words.clean("a\r\nb", 20, true));
        eq("a\n\nb", Words.clean("a\n\n\n \n\nb", 20, true));
        eq(200, Words.letters(Words.clean("\uD83C\uDF3C".repeat(250), 200, true)));
        eq("x", Words.clean("x\uD83C", 9, true));
        Message m = new Message();
        m.note = "";
        m.photos = List.of(new File("a")); eq("A photo", Words.first(m, 60));
        m.photos = List.of(new File("a"), new File("b"), new File("c")); eq("3 photos", Words.first(m, 60));
        m.play = new Message.Play(); m.play.kind = Message.SONG; eq("A song", Words.first(m, 60));
        m.play.kind = Message.VIDEO; eq("A video", Words.first(m, 60));
        m.note = "word ".repeat(30); eq(true, Words.letters(Words.first(m, 60)) <= 60); eq(true, Words.first(m, 60).endsWith("\u2026"));
    }

    static void kinds() throws Exception {
        String[][] all = {{Kinds.PHOTO, "\u00FF\u00D8\u00FF\u00E0........", ".jpg"}, {Kinds.PHOTO, "\u0089PNG........", null}, {Kinds.PHOTO, "<html>......", null},
                {Message.VIDEO, "\0\0\0\30ftypisom", ".mp4"}, {Message.VIDEO, "\0\0\0\30ftypqt  ", ".mov"}, {Message.VIDEO, "\0\0\0\30ftypM4V ", ".m4v"}, {Message.VIDEO, "\0\0\0\30ftypheic", null},
                {Message.VIDEO, "\0\0\0\30moov....", ".mov"}, {Message.VIDEO, "RIFF....AVI ", null}, {Message.VIDEO, "MZ..........", null},
                {Message.SONG, "\0\0\0\30ftypM4A ", ".m4a"}, {Message.SONG, "ID3.........", ".mp3"}, {Message.SONG, "\u00FF\u00FB..........", ".mp3"}, {Message.SONG, "\u00FF\u00F1..........", ".aac"},
                {Message.SONG, "RIFF....WAVE", ".wav"}, {Message.SONG, "OggS........", null}, {Message.SONG, "\u00FF\u00D8\u00FF.........", null}};
        for (String[] k : all) eq(k[2], Kinds.ending(k[0], k[1].getBytes(StandardCharsets.ISO_8859_1)));
        photo(640, 480); eq("[640, 480]", Arrays.toString(Kinds.shape(new File(root, "made.jpg"))));
        Pictures.jpeg(new File(root, "exif.jpg"), Pictures.scene(300, 500), 1); eq("[300, 500]", Arrays.toString(Kinds.shape(new File(root, "exif.jpg"))));
        Files.write(new File(root, "exif.jpg").toPath(), new byte[] {-1, -40, -1, -32, 0, 0, 1}); eq(null, Kinds.shape(new File(root, "exif.jpg"))); eq(null, Kinds.shape(new File(root, "none.jpg")));
        for (String f : new String[] {"made.jpg", "exif.jpg"}) new File(root, f).delete();
    }

    static void json() {
        String s = "{\"a\":[1,-2,3.5,true,null,{}],\"b\":\"x\\n\\\"\\u00e9\uD83C\uDF3C\"}";
        eq(Json.read(s), Json.read(Json.write(Json.read(s))));
        eq(1L, ((List<?>) Json.object(s).get("a")).get(0));
        for (String bad : new String[] {"", "{", "{}x", "[1,]", "{\"a\"}", "'a'", "01", "\"\n\"", "\"\\x\"", "[[[[[[[[[[1]]]]]]]]]]", "nul", "{\"a\":1,}", "99999999999999999999e", "\"\\u12\""}) {
            try { Json.read(bad); } catch (IllegalArgumentException e) { n++; continue; }
            throw new AssertionError("read: " + bad);
        }
    }

    static int press(Hands h, int key, long at) { if (h.down(key, 0, at)) return 1; return h.up(key, false, at + 60) ? 1 : 0; }
    static void hands() {
        Hands h = new Hands();
        h.fresh(0);
        eq(0, press(h, Hands.OK, 300)); eq(0, press(h, Hands.OK, 690)); eq(0, press(h, Hands.OK, 1000));   // three quick ones on a new screen: none
        eq(1, press(h, Hands.OK, 1600)); eq(0, press(h, Hands.OK, 2000)); eq(1, press(h, Hands.OK, 2700));
        eq(1, press(h, Hands.BACK, 2800)); eq(0, press(h, Hands.BACK, 3100)); eq(1, press(h, Hands.BACK, 3500));
        eq(1, press(h, Hands.LEFT, 4000)); eq(0, press(h, Hands.LEFT, 4150)); eq(1, press(h, Hands.RIGHT, 4160)); eq(1, press(h, Hands.LEFT, 4300));
        eq(true, h.down(Hands.DOWN, 0, 5000)); for (int i = 1; i < 20; i++) eq(false, h.down(Hands.DOWN, i, 5000 + i * 50));         // held
        eq(false, h.down(Hands.OK, 0, 7000)); for (int i = 1; i < 20; i++) eq(false, h.down(Hands.OK, i, 7000 + i * 50)); eq(true, h.up(Hands.OK, false, 8000));
        eq(false, h.up(Hands.OK, false, 8900));                                                                                          // was pressed in another app
        eq(false, h.down(Hands.OK, 0, 10_000)); h.fresh(10_050); eq(false, h.up(Hands.OK, false, 10_100));                              // the screen changed under the thumb
        eq(false, h.down(Hands.OK, 0, 12_000)); eq(false, h.up(Hands.OK, true, 12_050));
    }

    static void addresses() throws Exception {
        for (String s : new String[] {"100.64.0.0", "100.100.1.1", "100.127.255.255"}) eq(true, Net.tailscale(InetAddress.getByName(s)));
        for (String s : new String[] {"100.63.255.255", "100.128.0.0", "10.0.0.147", "192.168.1.5", "127.0.0.1", "::1", "fd7a:115c:a1e0::1"}) eq(false, Net.tailscale(InetAddress.getByName(s)));
        InetAddress us = InetAddress.getByName("100.100.1.1"), phone = InetAddress.getByName("100.70.1.2"), wifi = InetAddress.getByName("192.168.1.81"), pc = InetAddress.getByName("192.168.1.20"), self = InetAddress.getByName("127.0.0.1");
        eq(true, Net.allowed(us, phone)); eq(true, Net.allowed(self, self));
        eq(false, Net.allowed(wifi, pc)); eq(false, Net.allowed(us, pc)); eq(false, Net.allowed(wifi, phone)); eq(false, Net.allowed(self, pc)); eq(false, Net.allowed(self, phone));
    }

    // ------------------------------------------------------------ the server

    static void page() throws Exception {
        key = null;
        Reply r = get("/");
        eq(200, r.status);
        String s = new String(r.body, StandardCharsets.UTF_8);
        yes(s.contains("<title>Maple</title>") && !s.contains("{{"), "the name");
        yes(r.head.contains("Content-Security-Policy: default-src 'none'; script-src 'self'") && r.head.contains("X-Frame-Options: DENY") && !r.head.contains("Access-Control"), r.head);
        yes(get("/page.js").head.contains("text/javascript") && get("/page.css").head.contains("text/css") && get("/icon.png").head.contains("image/png"), "types");
        eq("{\"name\":\"Maple\",\"v\":1}", new String(get("/api/hello").body));
        for (String p : new String[] {"/../AndroidManifest.xml", "/page.js/..", "/%2e%2e/own/phones.json", "/own/phones.json", "/favicon.ico", "//", "/api", "/index.html"}) eq(404, get(p).status);
    }

    static Reply pair(String code) throws IOException { return post("/api/pair", Json.map("code", code, "name", " Sam ", "device", "iPhone")); }
    static String not(String code) { return String.format("%06d", (Integer.parseInt(code) + 1) % 1_000_000); }

    static void numbers() throws Exception {
        key = null;
        eq(0L, pair("123456").json().get("left"));                                  // no numbers on show: nothing to guess
        String c = phones.code().digits;
        eq(c, phones.code().digits);
        eq("{\"left\":4,\"error\":\"code\"}", new String(pair(not(c)).body));
        ticks.addAndGet(Phones.CODE);
        eq(0L, pair(c).json().get("left"));                                         // too old
        c = phones.code().digits;
        for (int i = 4; i > 0; i--) eq((long) i, pair(not(c)).json().get("left"));
        Reply r = pair(not(c));
        eq(429, r.status); eq(900L, r.json().get("seconds"));
        eq(429, pair(c).status);                                                   // locked, also with the right ones
        eq(null, phones.code().digits); eq(Phones.LOCK, phones.code().left);
        ticks.addAndGet(Phones.LOCK - 1); eq(429, pair(c).status);
        ticks.addAndGet(1); c = phones.code().digits; yes(c != null, "the lock ends");
        for (int i = 0; i < 5; i++) pair(not(c));
        eq(null, phones.code().digits);
        c = phones.fresh().digits; yes(c != null, "from afar the lock ends at once");
        eq(400, post("/api/pair", Json.map("code", c, "name", "  ", "device", "")).status);
        eq(0, phones.all().size());
        r = pair(c.substring(0, 3) + " " + c.substring(3));
        eq(200, r.status);
        key = (String) r.json().get("key");
        eq(43, key.length());
        eq("Sam", phones.all().get(0).name);
        String k = key; key = null;
        eq(0L, pair(c).json().get("left"));                                        // they work once
        key = k;
        String kept = Safe.read(new File(root, "own/phones.json"));
        yes(!kept.contains(key), "the key itself is kept nowhere");
        eq(200, get("/api/state").status);
        Map<String, Object> s = get("/api/state").json();
        eq("Maple", s.get("name")); eq(1_700_000_000L, s.get("room")); eq(phones.all().get(0).id, s.get("me"));
        eq(204, post("/api/me", Json.map("name", "Sam B")).status); eq("Sam B", phones.all().get(0).name);
        eq(400, post("/api/me", Json.map("name", "")).status);
        eq(204, post("/api/me", Json.map("name", "Sam")).status);
        // A second phone, with numbers the first one shows.
        c = (String) post("/api/code", null).json().get("code");
        key = null; String second = (String) pair(c).json().get("key"); key = second;
        eq(200, get("/api/state").status);
        String him = phones.all().get(1).id;
        key = k;
        eq(204, delete("/api/phones/" + him).status); eq(204, delete("/api/phones/" + him).status);
        key = second; eq(401, get("/api/state").status);
        key = k;
        // After a restart the phone is still known.
        open(); eq(200, get("/api/state").status);
    }

    static void strangers() throws Exception {
        String us = NAME + ":" + port, ok = "X-Sharing-Key: " + key + "\r\n";
        for (String h : new String[] {us, "projector-maple:" + port, "127.0.0.1:" + port, us.toUpperCase()}) eq(200, raw("GET /api/state HTTP/1.1\r\nHost: " + h + "\r\n" + ok + "\r\n").status);
        for (String h : new String[] {"evil.example.org:" + port, NAME, NAME + ":80", "projector-birch.example.ts.net:" + port, "192.168.1.81:" + port, "", us + ".evil.org", "localhost:" + port})
            eq(421, raw("GET / HTTP/1.1\r\nHost: " + h + "\r\n" + ok + "\r\n").status);
        eq(421, raw("GET / HTTP/1.1\r\n\r\n").status);
        eq(400, raw("GET / HTTP/1.1\r\nHost: " + us + "\r\nHost: evil.org\r\n\r\n").status);
        for (String o : new String[] {"", "Origin: http://evil.example.org\r\n", "Origin: null\r\n", "Origin: https://" + us + "\r\n", "Origin: http://" + NAME + "\r\n", "Origin: http://127.0.0.1:" + port + "\r\n"}) {
            for (String w : new String[] {"POST /api/code", "POST /api/pair", "DELETE /api/messages/" + id(), "PUT /api/messages/" + id() + "/parts/0", "OPTIONS /api/state"})
                eq("origin", raw(w + " HTTP/1.1\r\nHost: " + us + "\r\n" + o + ok + "Content-Length: 0\r\n\r\n").error());
            if (!o.isEmpty()) eq(403, raw("GET /api/state HTTP/1.1\r\nHost: " + us + "\r\n" + o + ok + "\r\n").status);
        }
        String k = key;
        String id = send("Hello", List.of(photo(400, 300)), null);
        for (String bad : new String[] {null, "", "x", k.substring(1), k + "A", (k.charAt(0) == 'A' ? 'B' : 'A') + k.substring(1), phones.all().get(0).hash}) {
            key = bad;
            for (String p : new String[] {"/api/state", "/api/messages", "/api/messages/" + id + "/pictures/0", "/api/nothing"}) eq("key", get(p).error());
            eq(401, post("/api/messages", message(id(), "x", List.of(), null)).status); eq(401, post("/api/code", null).status);
            eq(401, put(id, 0, 0, some(4_000_000, "")).status);           // the answer arrives although we had not listened to all of it
            eq(401, delete("/api/messages/" + id).status); eq(401, post("/api/messages/" + id + "/done", null).status);
        }
        key = k;
        eq(1, store.all().size());
        eq(204, delete("/api/messages/" + id).status);
    }

    static void broken() throws Exception {
        String h = " HTTP/1.1\r\nHost: " + NAME + ":" + port + "\r\nOrigin: http://" + NAME + ":" + port + "\r\nX-Sharing-Key: " + key + "\r\n";
        for (String s : new String[] {"nonsense\r\n\r\n", "GET /\r\n\r\n", "GET / HTTP/2\r\n\r\n", "GET http://x/ HTTP/1.1\r\n\r\n", "GET /" + h + "no colon\r\n\r\n", "GET /" + h + " folded: x\r\n\r\n",
                "POST /api/me" + h + "Content-Length: -1\r\n\r\n", "POST /api/me" + h + "Content-Length: 1x\r\n\r\n", "POST /api/me" + h + "Content-Length: 3\r\n\r\n{a}", "POST /api/me" + h + "Content-Length: 2\r\n\r\n[]",
                "GET /api/messages?before=x" + h + "\r\n", "GET /api/messages?before=1&x=2" + h + "\r\n"}) eq(400, raw(s).status);
        eq(411, raw("POST /api/me" + h + "Transfer-Encoding: chunked\r\n\r\n2\r\n{}\r\n0\r\n\r\n").status);
        eq(411, raw("POST /api/me" + h + "\r\n").status);
        eq(413, raw("POST /api/me" + h + "Content-Length: 70000\r\n\r\n").status);
        eq(431, raw("GET /" + h + "X: " + "x".repeat(9000) + "\r\n\r\n").status);
        eq(404, raw("POST /" + h + "Content-Length: 0\r\n\r\n").status);
        for (String p : new String[] {"/api/messages/../../own/phones.json/pictures/0", "/api/messages/x/pictures/0", "/api/messages/" + id() + "/pictures/0", "/api/state/x", "/api/messages/"}) eq(404, get(p).status);
        eq(200, raw("POST /api/me" + h + "Expect: 100-continue\r\nContent-Length: 14\r\n\r\n{\"name\":\"Sam\"}").status == 204 ? 200 : 0);
        try (Socket s = new Socket("127.0.0.1", port)) { }                         // opened and closed
        try (Socket s = new Socket("127.0.0.1", port)) { s.getOutputStream().write("GET / HT".getBytes()); }
        eq(200, get("/api/state").status);
    }

    static void messages() throws Exception {
        byte[] a = photo(1920, 1080), b = photo(900, 1200);
        String one = send("Two photos \uD83C\uDF3C", List.of(a, b), null);
        Message m = store.get(one);
        eq("Two photos \uD83C\uDF3C", m.note); eq("Sam", m.from); eq(2, m.photos.size());
        yes(Arrays.equals(a, Files.readAllBytes(m.photos.get(0).toPath())) && Arrays.equals(b, Files.readAllBytes(m.photos.get(1).toPath())), "the same bytes");
        eq(List.of("message-" + one + "-1.jpg", "message-" + one + "-2.jpg"), files("Pictures/Family"));
        yes(Arrays.equals(b, get("/api/messages/" + one + "/pictures/1").body), "a photo comes back");
        Reply r = get("/api/messages/" + one + "/pictures/1?small=1");
        yes(r.head.contains("image/jpeg"), r.head);
        java.awt.image.BufferedImage small = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(r.body));
        eq("270x360", small.getWidth() + "x" + small.getHeight());
        eq(404, get("/api/messages/" + one + "/pictures/2").status);

        byte[] film = some(3_000_000, "\0\0\0\30ftypqt  ");
        String two = send("", List.of(), Json.map("kind", "video", "size", (long) film.length, "seconds", 24, "still", (long) a.length), a, film);
        m = store.get(two);
        eq("message-" + two + ".mov", m.play.file.getName()); yes(m.play.still.isFile(), "still"); eq(24L, m.play.seconds);
        eq(List.of("message-" + two + ".mov"), files("Movies/Family"));
        eq(2, files("Pictures/Family").size());                                    // the still is not a family photo
        eq(200, get("/api/messages/" + two + "/pictures/0?small=1").status);
        String bare = send("", List.of(), Json.map("kind", "video", "size", (long) film.length, "seconds", 24.6), film);
        eq(404, get("/api/messages/" + bare + "/pictures/0").status);

        byte[] song = some(500_000, "ID3");
        String three = send("Listen", List.of(a), Json.map("kind", "song", "size", (long) song.length, "seconds", 180, "name", "Evening on the lake"), song);
        eq(List.of("message-" + three + ".mp3"), files("Music/Family")); eq("Evening on the lake", store.get(three).play.name);
        String four = send("A tune", List.of(), Json.map("kind", "youtube", "url", "https://youtu.be/dQw4w9WgXcQ"));
        eq("dQw4w9WgXcQ", store.get(four).play.video);
        String five = send("Good morning!\nIt is snowing.", List.of(), null);

        Map<String, Object> l = get("/api/messages").json();
        List<Object> ids = new ArrayList<>();
        for (Object o : (List<?>) l.get("messages")) ids.add(((Map<?, ?>) o).get("id"));
        eq(List.of(five, four, three, bare, two, one), ids); eq(false, l.get("more"));
        String s = Json.write(((List<?>) l.get("messages")).get(2));
        yes(!s.contains("sdcard") && s.contains("\"photos\":1") && s.contains("\"seenAt\":null"), s);
        eq(6, store.unread());
        // Asking again changes nothing.
        eq(200, post("/api/messages/" + five + "/done", null).status);
        r = post("/api/messages", message(one, "other words", List.of((long) a.length, (long) b.length), null));
        eq((long) a.length, ((Map<?, ?>) ((List<?>) r.json().get("parts")).get(0)).get("have"));
        eq("Two photos \uD83C\uDF3C", store.get(one).note); eq(6, store.all().size());
        // The clock goes back: the order stays.
        clock.addAndGet(-DAY);
        String six = send("Later", List.of(), null);
        eq(six, store.all().get(0).id);
        clock.addAndGet(DAY);
        for (Message x : store.all()) eq(204, delete("/api/messages/" + x.id).status);
        for (String d : new String[] {"Pictures/Family", "Movies/Family", "Music/Family"}) eq(List.of(), files(d));
    }

    static void refused() throws Exception {
        Object[][] all = {{message("x", "a", List.of(), null), "bad"}, {message(id().toUpperCase(), "a", List.of(), null), "bad"}, {message("../../../../etc/passwd-1234-1234-123456", "a", List.of(), null), "bad"},
                {message(id(), " \n ", List.of(), null), "empty"}, {message(id(), "x".repeat(201), List.of(), null), "note"}, {message(id(), "a", Collections.nCopies(11, 5L), null), "photos"},
                {message(id(), "a", List.of(0L), null), "bad"}, {message(id(), "a", List.of(-5L), null), "bad"}, {message(id(), "a", List.of("5"), null), "bad"}, {message(id(), "a", List.of(50_000_000L), null), "large"},
                {message(id(), "a", List.of(5L), Json.map("kind", "video", "size", 5L)), "photos"}, {message(id(), "a", List.of(), Json.map("kind", "film", "size", 5L)), "bad"},
                {message(id(), "a", List.of(), Json.map("kind", "video")), "bad"}, {message(id(), "a", List.of(), Json.map("kind", "youtube", "url", "https://example.org/x")), "link"},
                {Json.map("id", id(), "note", "a"), "bad"}, {Json.map(), "bad"}};
        for (Object[] x : all) eq(x[1], post("/api/messages", x[0]).error());
        eq(200, post("/api/messages", message("aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee", "\uD83C\uDF3C".repeat(200), List.of(), null)).status);
        eq(204, delete("/api/messages/aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee").status);
        String id = id();
        byte[] web = some(5000, "<html><script>");
        eq(200, post("/api/messages", message(id, "", List.of(5000L), null)).status);
        eq("parts", post("/api/messages/" + id + "/done", null).error());
        eq("size", put(id, 0, 0, new byte[5001]).error()); eq("none", put(id, 1, 0, web).error()); eq("none", put(id(), 0, 0, web).error()); eq("large", put(id, 0, 0, new byte[Store.PIECE + 1]).error());
        eq(200, put(id, 0, 0, web).status);
        eq("at", put(id, 0, 0, web).error());
        eq("kind", post("/api/messages/" + id + "/done", null).error());           // not a photo, whatever it says
        eq(List.of("message-" + id + "-1.part"), files("Pictures/Family"));
        eq(204, delete("/api/messages/" + id).status); eq(List.of(), files("Pictures/Family"));
        eq(0, store.all().size());
    }

    static void seen() throws Exception {
        String id = send("Look", List.of(), null);
        int[] told = {0};
        Runnable r = () -> told[0]++;
        store.watch(r);
        long at = clock.addAndGet(HOUR);
        store.see(id); store.see(id);
        clock.addAndGet(HOUR);
        store.thumb(id); store.thumb(id);
        store.unwatch(r);
        eq(2, told[0]);
        store.played(id); store.settle(); yes(store.get(id).played && Safe.read(new File(root, "own/messages/" + id + ".json")).contains("\"played\":true"), "kept");
        yes(!new String(get("/api/messages").body).contains("played"), "no phone is told");
        Map<?, ?> m = (Map<?, ?>) ((List<?>) get("/api/messages").json().get("messages")).get(0);
        eq(true, m.get("seen")); eq(at, m.get("seenAt")); eq(true, m.get("thumb")); eq(at + HOUR, m.get("thumbAt"));
        store.settle(); open();
        eq(true, store.get(id).played); eq(true, store.get(id).thumb); eq(at, store.get(id).seenAt); eq(0, store.unread());
        delete("/api/messages/" + id);
        // The projector's clock is years behind: no times.
        id = send("Look", List.of(), null);
        long now = clock.get();
        clock.set(1_000_000);
        store.thumb(id);
        m = (Map<?, ?>) ((List<?>) get("/api/messages").json().get("messages")).get(0);
        eq(true, m.get("seen")); eq(null, m.get("seenAt")); eq(true, m.get("thumb")); eq(null, m.get("thumbAt")); eq("", Words.when(store.get(id).sentAt, store.now()));
        clock.set(now);
        delete("/api/messages/" + id);
        store.see(id);                                                             // it is gone: nothing
        store.settle(); eq(0, new File(root, "own/messages").list().length);
    }

    static Map<String, Object> film(long size) { return Json.map("kind", "video", "size", size, "seconds", 60); }

    static void room() throws Exception {
        free.set(Store.FREE + 10_000_000);
        Reply r = post("/api/messages", message(id(), "", List.of(), film(10_000_001)));
        eq(507, r.status); eq(10_000_001L, r.json().get("need")); eq(10_000_000L, r.json().get("room")); eq(List.of(), files("Movies/Family"));
        String id = id();
        eq(200, post("/api/messages", message(id, "", List.of(), film(9_000_000))).status);
        eq(1_000_000L, get("/api/state").json().get("room"));                      // what is on its way counts already
        eq(507, post("/api/messages", message(id(), "", List.of(), film(2_000_000))).status);
        eq(200, put(id, 0, 0, some(1_000_000, "\0\0\0\30ftypisom")).status);
        free.addAndGet(-1_000_000); eq(1_000_000L, get("/api/state").json().get("room"));
        free.set(Store.STOP);                                                      // something else filled it
        eq("room", put(id, 0, 1_000_000, new byte[1000]).error());
        String note = send("Words always fit", List.of(), null);
        delete("/api/messages/" + note); delete("/api/messages/" + id);
        eq(0L, get("/api/state").json().get("room"));
        free.set(2_400_000_000L);
    }

    static void video() throws Exception {
        long size = 120_000_000;
        File film = new File(root, "film");
        try (OutputStream o = Files.newOutputStream(film.toPath())) {
            for (int i = 0; i < 120; i++) { byte[] b = some(1_000_000, i == 0 ? "\0\0\0\30ftypisom" : "" + i); o.write(b); }
        }
        String id = id(), body = "messages/" + id;
        post("/api/messages", message(id, "Long", List.of(), film(size)));
        Runtime.getRuntime().gc();
        long at = 0, most = 0;
        int cuts = 0;
        try (java.io.RandomAccessFile f = new java.io.RandomAccessFile(film, "r")) {
            while (at < size) {
                byte[] b = new byte[(int) Math.min(Store.PIECE, size - at)];
                f.seek(at); f.readFully(b);
                byte[] q = request("PUT /api/" + body + "/parts/0?at=" + at, key, b);
                if (cuts < 3 && at > (cuts + 1) * 30_000_000L) {                   // the connection breaks in the middle of a piece
                    cuts++;
                    try (Socket s = new Socket("127.0.0.1", port)) { s.setSoLinger(cuts == 2, 0); s.getOutputStream().write(q, 0, q.length / 3 + cuts * 12345); s.getOutputStream().flush(); if (cuts != 2) Thread.sleep(50); }
                    Thread.sleep(200);
                    if (cuts == 3) open();                                         // and the projector is switched off and on
                    long have = (Long) ((Map<?, ?>) ((List<?>) post("/api/messages", message(id, "Long", List.of(), film(size))).json().get("parts")).get(0)).get("have");
                    // After the power went, the last piece is not trusted.
                    yes(have >= (cuts == 3 ? at - Store.PIECE : at) && have < at + b.length, "kept: " + have);
                    eq(have, put(id, 0, at + 5, new byte[5]).status == 409 ? have : -1);
                    at = have;
                    continue;
                }
                at = (Long) raw(q).json().get("have");
                eq(List.of("message-" + id + ".part"), files("Movies/Family"));    // not to be seen before it is whole
                most = Math.max(most, Runtime.getRuntime().totalMemory());
            }
        }
        eq(3, cuts);
        eq(0, store.all().size());
        eq(200, post("/api/" + body + "/done", null).status);
        eq(hash(film), hash(store.get(id).play.file));
        yes(most <= 64L << 20, "memory " + most);
        film.delete();
        delete("/api/" + body);
    }

    static void hangs() throws Exception {
        String id = id();
        byte[] b = photo(1200, 900);
        post("/api/messages", message(id, "", List.of((long) b.length), null));
        byte[] q = request("PUT /api/messages/" + id + "/parts/0?at=0", key, b);
        try (Socket old = new Socket("127.0.0.1", port)) {
            old.getOutputStream().write(q, 0, q.length / 2);
            Thread.sleep(200);
            long have = (Long) ((Map<?, ?>) ((List<?>) post("/api/messages", message(id, "", List.of((long) b.length), null)).json().get("parts")).get(0)).get("have");
            yes(have > 1000 && have < b.length, "half: " + have);
            eq((long) b.length, put(id, 0, have, Arrays.copyOfRange(b, (int) have, b.length)).json().get("have"));   // the new one goes on
            old.getOutputStream().write(q, q.length / 2, q.length - q.length / 2);                                         // and the old one wakes up
            eq("at", read(old).error());
        }
        eq(200, post("/api/messages/" + id + "/done", null).status);
        yes(Arrays.equals(b, Files.readAllBytes(store.get(id).photos.get(0).toPath())), "whole");
        delete("/api/messages/" + id);
    }

    static void both() throws Exception {
        ExecutorService many = Executors.newFixedThreadPool(12);
        List<Future<String>> f = new ArrayList<>();
        for (int i = 0; i < 24; i++) {
            int k = i;
            f.add(many.submit(() -> {
                byte[] b = some(700_000 + k, "\u00FF\u00D8\u00FF\u00E0");
                String id = id();
                post("/api/messages", message(id, "n" + k, List.of((long) b.length), null));
                int half = b.length / 2;
                put(id, 0, 0, Arrays.copyOf(b, half)); put(id, 0, half, Arrays.copyOfRange(b, half, b.length));
                if (post("/api/messages/" + id + "/done", null).status != 200) throw new IllegalStateException();
                if (!Arrays.equals(b, Files.readAllBytes(store.get(id).photos.get(0).toPath()))) throw new IllegalStateException("mixed up");
                return id;
            }));
        }
        Set<String> ids = new HashSet<>();
        for (Future<String> x : f) ids.add(x.get(30, TimeUnit.SECONDS));
        eq(24, ids.size()); eq(24, store.all().size());
        Set<Long> seqs = new HashSet<>();
        for (Message m : store.all()) seqs.add(m.seq);
        eq(24, seqs.size());
        // Six lines that say nothing: the seventh waits, and is answered when one gives up.
        List<Socket> quiet = new ArrayList<>();
        for (int i = 0; i < Server.MOST; i++) quiet.add(new Socket("127.0.0.1", port));
        Future<Reply> late = many.submit(() -> get("/api/state"));
        Thread.sleep(300); eq(false, late.isDone());
        quiet.get(0).close();
        eq(200, late.get(5, TimeUnit.SECONDS).status);
        for (Socket s : quiet) s.close();
        for (String id : ids) delete("/api/messages/" + id);
        many.shutdown();
    }

    static void power() throws Exception {
        byte[] b = photo(800, 600);
        String id = id();
        Object m = message(id, "Kept", List.of((long) b.length, (long) b.length), null);
        post("/api/messages", m); put(id, 0, 0, b); put(id, 1, 0, Arrays.copyOf(b, 1000));
        open();
        List<?> parts = (List<?>) post("/api/messages", m).json().get("parts");
        eq(0L, ((Map<?, ?>) parts.get(0)).get("have")); eq(0L, ((Map<?, ?>) parts.get(1)).get("have"));     // small ones are sent again
        put(id, 0, 0, b); put(id, 1, 0, b);
        // One of the two has its real name already, and then the power goes.
        File p = new File(root, "sdcard/Pictures/Family/message-" + id + "-1");
        yes(new File(p + ".part").renameTo(new File(p + ".jpg")), "rename");
        open();
        parts = (List<?>) post("/api/messages", m).json().get("parts");
        eq((long) b.length, ((Map<?, ?>) parts.get(0)).get("have")); eq(0L, ((Map<?, ?>) parts.get(1)).get("have"));
        put(id, 1, 0, b); eq(200, post("/api/messages/" + id + "/done", null).status);
        eq(2, store.get(id).photos.size()); eq(List.of("message-" + id + "-1.jpg", "message-" + id + "-2.jpg"), files("Pictures/Family"));
        // The power went between the last two steps: the message is there, and it is still in "sending".
        Files.writeString(new File(root, "own/sending/" + id + ".json").toPath(), "{\"id\":\"" + id + "\"}");
        Files.writeString(new File(root, "own/messages/" + id() + ".json").toPath(), "{\"id\":\"half a fi");
        Files.writeString(new File(root, "own/messages/" + id + ".json.new").toPath(), "{");
        open();
        eq(1, store.all().size()); eq(0, new File(root, "own/sending").list().length);
        eq(404, put(id, 0, 0, b).status);
        // Half-sent ones go after a day; everything else stays.
        String half = id();
        post("/api/messages", message(half, "", List.of((long) b.length), null)); put(half, 0, 0, Arrays.copyOf(b, 500));
        clock.addAndGet(23 * HOUR); store.tidy(); eq(3, files("Pictures/Family").size());
        clock.addAndGet(2 * HOUR); store.tidy(); eq(2, files("Pictures/Family").size()); eq(404, put(half, 0, 500, b).status);
        eq(1, store.all().size());
        // The projector starts with a clock that is years behind: what arrived is kept, also when the clock is set right.
        half = id(); m = message(half, "", List.of((long) b.length), null);
        post("/api/messages", m); put(half, 0, 0, Arrays.copyOf(b, 500));
        long right = clock.get(); clock.set(1_000_000); open();
        eq(0L, ((Map<?, ?>) ((List<?>) post("/api/messages", m).json().get("parts")).get(0)).get("have"));
        eq(1, new File(root, "own/sending").list().length);
        String early = id(); clock.set(right); Object e = message(early, "", List.of((long) b.length), null); clock.set(1_000_000);
        post("/api/messages", e); clock.set(right); store.tidy();
        eq(200, put(early, 0, 0, Arrays.copyOf(b, 500)).status); eq(200, put(half, 0, 0, b).status);
        delete("/api/messages/" + half); delete("/api/messages/" + early);
        // A photo somebody else put there is never touched.
        File other = new File(root, "sdcard/Pictures/Family/other.jpg"); Files.write(other.toPath(), b);
        File part = new File(root, "sdcard/Pictures/Family/other.part"); Files.write(part.toPath(), b);
        open(); delete("/api/messages/" + id);
        eq(List.of("other.jpg", "other.part"), files("Pictures/Family"));
        other.delete(); part.delete();
        for (File f : new File(root, "own/messages").listFiles()) f.delete();
        open();
    }

    static void removing() throws Exception {
        String k = key;
        String c = (String) post("/api/code", null).json().get("code");
        String second = (String) pair(c).json().get("key"), him = phones.all().get(1).id;
        key = second;
        String his = send("Stays", List.of(photo(300, 300)), null), half = id();
        post("/api/messages", message(half, "", List.of(900L), null)); put(half, 0, 0, new byte[10]);
        key = k;
        delete("/api/phones/" + him);
        eq(1, store.all().size()); eq(List.of("message-" + his + "-1.jpg"), files("Pictures/Family"));     // its message stays, its half-sent one goes
        get("/api/messages/" + his + "/pictures/0?small=1"); eq(1, new File(root, "own/small").list().length);
        eq(204, delete("/api/messages/" + his).status); eq(204, delete("/api/messages/" + his).status);
        eq(0, new File(root, "own/small").list().length); eq(0, new File(root, "own/messages").list().length);
        // Remove, and finish, at the same moment: never half of it.
        ExecutorService two = Executors.newFixedThreadPool(2);
        byte[] b = photo(300, 300);
        for (int i = 0; i < 40; i++) {
            String id = id();
            post("/api/messages", message(id, "", List.of((long) b.length), null)); put(id, 0, 0, b);
            Future<?> x = two.submit(() -> post("/api/messages/" + id + "/done", null)), y = two.submit(() -> delete("/api/messages/" + id));
            x.get(); y.get();
            Message m = store.get(id);
            store.settle();
            eq(m != null, new File(root, "own/messages/" + id + ".json").exists()); eq(m == null ? 0 : 1, files("Pictures/Family").size());
            delete("/api/messages/" + id);
        }
        two.shutdown();
    }

    static void many() throws Exception {
        for (int i = 0; i < 100; i++) send("n" + i, List.of(), null);
        long before = Long.MAX_VALUE;
        int got = 0, pages = 0;
        for (boolean more = true; more; pages++) {
            Map<String, Object> l = get("/api/messages" + (pages == 0 ? "" : "?before=" + before)).json();
            for (Object o : (List<?>) l.get("messages")) { eq("n" + (99 - got), ((Map<?, ?>) o).get("note")); before = (Long) ((Map<?, ?>) o).get("seq"); got++; }
            more = (Boolean) l.get("more");
        }
        eq(100, got); eq(4, pages);
        open(); eq(100, store.all().size()); eq("n99", store.all().get(0).note);
        send("last", List.of(), null); eq("last", store.all().get(0).note);
        for (Message m : store.all()) store.remove(m.id);
    }

    /** Safari may try https first: it must be told no at once, or the first page takes ten seconds. */
    static void https() throws Exception {
        byte[] hello = some(517, "\u0016\u0003\u0001\u0002\u0000\u0001");
        long at = System.nanoTime();
        try (Socket s = new Socket("127.0.0.1", port)) {
            s.setSoTimeout(12_000);
            s.getOutputStream().write(hello);
            int got;
            try { got = s.getInputStream().read(); } catch (java.net.SocketException e) { got = -1; }
            eq(-1, got);
        }
        long ms = (System.nanoTime() - at) / 1_000_000;
        yes(ms < 1500, "no answer to https for " + ms + " ms");
    }

    /** The screen's thread calls see() and thumb(). While a phone begins to send, the disk may hang for seconds. */
    static void slowDisk() throws Exception {
        CountDownLatch go = new CountDownLatch(1), in = new CountDownLatch(1);
        boolean[] hang = {false};
        File own = new File(root, "slow");
        own.mkdirs();
        Store s = new Store(own, new File(own, "sdcard"), () -> { if (hang[0]) { in.countDown(); try { go.await(); } catch (InterruptedException e) { } } return 2_000_000_000L; }, clock::get, MacServer::small);
        Phones.Phone who = new Phones.Phone();
        who.id = "1"; who.name = "Sam";
        String first = id(), second = id(), third = id();
        s.begin(who, message(first, "Hello", List.of(), null)); s.done(first);
        ExecutorService two = Executors.newCachedThreadPool(r -> Store.daemon(r, "slow"));
        // Asking how much room there is takes long.
        hang[0] = true;
        Future<?> f = two.submit(() -> s.begin(who, message(second, "x", List.of(5L), null)));
        in.await();
        try { two.submit(() -> s.see(first)).get(1, TimeUnit.SECONDS); } catch (TimeoutException e) { throw new AssertionError("the screen waits for the free space"); }
        finally { hang[0] = false; go.countDown(); }
        f.get(5, TimeUnit.SECONDS);
        eq(true, s.get(first).seen);
        // Writing takes long: a pipe that nobody reads yet.
        File pipe = new File(own, "sending/" + third + ".json.new");
        eq(0, new ProcessBuilder("mkfifo", pipe.getPath()).start().waitFor());
        f = two.submit(() -> s.begin(who, message(third, "x", List.of(5L), null)));
        Thread.sleep(300); eq(false, f.isDone());
        Future<?> thumb = two.submit(() -> s.thumb(first));
        String bad = null;
        try { thumb.get(1, TimeUnit.SECONDS); } catch (TimeoutException e) { bad = "the screen waits for the disk"; }
        try (InputStream i = new FileInputStream(pipe)) { while (i.read() >= 0) { } }
        try { f.get(5, TimeUnit.SECONDS); } catch (ExecutionException e) { }       // a pipe cannot be synced; not what is asked here
        if (bad != null) throw new AssertionError(bad);
        eq(true, s.get(first).thumb);
        two.shutdownNow();
    }

    /** After a power cut a file can have its length already, but zeros where the last bytes should be. */
    static void tail() throws Exception {
        byte[] b = some(9_000_000, "\0\0\0\30ftypisom");
        String id = id();
        Object m = message(id, "", List.of(), film(b.length));
        post("/api/messages", m);
        put(id, 0, 0, Arrays.copyOf(b, Store.PIECE));
        put(id, 0, Store.PIECE, Arrays.copyOfRange(b, Store.PIECE, Store.PIECE + 3_000_000));
        try (java.io.RandomAccessFile f = new java.io.RandomAccessFile(new File(root, "sdcard/Movies/Family/message-" + id + ".part"), "rw")) { f.seek(Store.PIECE + 2_000_000); f.write(new byte[1_000_000]); }
        open();
        long at = (Long) ((Map<?, ?>) ((List<?>) post("/api/messages", m).json().get("parts")).get(0)).get("have");
        while (at < b.length) at = (Long) put(id, 0, at, Arrays.copyOfRange(b, (int) at, (int) Math.min(b.length, at + Store.PIECE))).json().get("have");
        eq(200, post("/api/messages/" + id + "/done", null).status);
        yes(Arrays.equals(b, Files.readAllBytes(store.get(id).play.file.toPath())), "the video has a hole");
        delete("/api/messages/" + id);
    }

    static void taken() throws Exception {
        for (int p : new int[] {5555, 7000, 8090, 8873, 47160, 1900}) yes(Server.PORT != p, "taken on the projectors: " + p);
        String id = send("Read me", List.of(), null);
        server.stop();
        int was = log.size();
        try (java.net.ServerSocket other = new java.net.ServerSocket(port, 5, InetAddress.getByName("127.0.0.1"))) {
            server.start();
            for (int i = 0; i < 5; i++) server.look();
            eq(false, server.reachable());
            yes(server.says().startsWith("PHONES CANNOT CONNECT. Another app may have port " + port) && server.says().contains("127.0.0.1:" + port + " (") && server.says().contains("tried again every 15 seconds"), server.says());
            eq(was + 1, log.size());                                                     // said once, not every 15 seconds
            store.see(id); eq(true, store.get(id).seen);
        }
        server.look();
        eq(true, server.reachable()); eq(was + 2, log.size()); eq(200, get("/api/state").status);
        delete("/api/messages/" + id);
    }

    static void offOn() throws Exception {
        // One that waits for its turn while the server stops gets no answer any more.
        List<Socket> quiet = new ArrayList<>();
        for (int i = 0; i < Server.MOST; i++) quiet.add(new Socket("127.0.0.1", port));
        Thread.sleep(200);
        try (Socket late = new Socket("127.0.0.1", port)) {
            late.getOutputStream().write(request("GET /api/state", key, null));
            Thread.sleep(200);
            server.stop();
            int status;
            try { status = read(late).status; } catch (IOException e) { status = 0; }
            eq(0, status);
        } finally { for (Socket s : quiet) s.close(); }
        server.start();
        eq(200, get("/api/state").status);
        // Never on Wi-Fi: this Mac's own other addresses do not answer.
        for (NetworkInterface i : Collections.list(NetworkInterface.getNetworkInterfaces())) for (InetAddress a : Collections.list(i.getInetAddresses())) {
            if (a.isLoopbackAddress() || a.getAddress().length != 4) continue;
            try (Socket s = new Socket()) { s.connect(new java.net.InetSocketAddress(a, port), 700); } catch (IOException e) { n++; continue; }
            throw new AssertionError("answers on " + a);
        }
        // Tailscale comes with an address this Mac does not have: noted, and tried again; the rest goes on.
        tunnel = List.of(InetAddress.getByName("100.64.0.9"), InetAddress.getByName("192.168.1.81"));
        server.look();
        yes(server.says().contains("Not open: 100.64.0.9:" + port), server.says()); eq(false, server.reachable()); yes(log.stream().noneMatch(s -> s.contains("192.168")), "a Wi-Fi address is never tried");
        eq(200, get("/api/state").status);
        tunnel = List.of(); server.look();
        eq(true, server.reachable()); yes(server.says().startsWith("No phone can connect: Tailscale is off."), server.says());
        server.stop();
        try { get("/"); throw new AssertionError("still there"); } catch (java.net.ConnectException e) { n++; }
        server.start(); eq(200, get("/api/state").status);
        server.stop();
    }
}
