package ca.grandroid.hy300.home;

import java.io.File;
import java.nio.file.Files;
import java.util.*;

/** Plain checks of the parts with no Android in them. Run with test/run.sh. */
public class LogicTest {
    static int n;
    static void eq(Object want, Object got, String what) {
        n++;
        if (!Objects.equals(want, got)) throw new AssertionError(what + ": want " + want + ", got " + got);
    }
    public static void main(String[] a) throws Exception {
        // The Wi-Fi: every mix of joined, checked, login page, just started
        for (int m = 0; m < 16; m++) {
            boolean joined = (m & 1) != 0, checked = (m & 2) != 0, login = (m & 4) != 0, start = (m & 8) != 0;
            int want = joined && checked ? Logic.ONLINE : joined && login ? Logic.NEEDS_LOGIN
                    : start ? Logic.CONNECTING : joined ? Logic.NO_INTERNET : Logic.OFFLINE;
            eq(want, Logic.wifi(joined, checked, login, start), "Wi-Fi " + m);
        }
        eq("Off", Logic.status(Logic.OFFLINE), "not connected");
        eq("Connecting", Logic.status(Logic.CONNECTING), "just started or just joined");
        eq("No internet", Logic.status(Logic.NEEDS_LOGIN), "login page");
        eq("No internet", Logic.status(Logic.NO_INTERNET), "connected, but no internet");
        eq("On", Logic.status(Logic.ONLINE), "connected");
        eq(90_000L, Logic.waitUntil(60_000, true), "waits 30 seconds after a start");
        eq(0L, Logic.waitUntil(60_000, false), "Wi-Fi switched off: no wait");
        eq(0L, Logic.waitUntil(3_600_000, true), "running for an hour: no wait");

        eq(true, Logic.starting(60_000, false), "starting"); eq(false, Logic.starting(60_000, true), "someone is there"); eq(false, Logic.starting(180_000, false), "started");
        eq(3, Logic.AIRPLAY_STEPS.length, "three steps");
        board();
        mount();

        // List of videos: five rows on screen
        eq(0, Logic.firstRow(0, 4, 5, 12), "fifth row still fits");
        eq(1, Logic.firstRow(0, 5, 5, 12), "sixth row scrolls by one");
        eq(3, Logic.firstRow(7, 3, 5, 12), "scrolls back");
        eq(0, Logic.firstRow(7, 2, 5, 3), "list became short");

        // Finding videos
        File tmp = Files.createTempDirectory("videos").toFile();
        File movies = new File(tmp, "Movies"), stick = new File(tmp, "1234-ABCD");
        make(movies, "Old_trip.mp4", 1000);
        make(movies, "sub/Birthday.MKV", 3000);
        make(movies, "notes.txt", 9000);
        make(movies, ".hidden.mp4", 9000);
        make(stick, "DCIM/a/New one.mov", 5000);
        make(stick, "$RECYCLE.BIN/x.mp4", 9000);
        make(stick, "System Volume Information/x.mp4", 9000);
        make(stick, "Android/data/x.mp4", 9000);
        Files.createFile(new File(stick, "empty.mp4").toPath());
        List<Videos.Video> both = Videos.find(List.of(movies, new File(tmp, "gone")), false);
        both.addAll(Videos.find(List.of(stick), true));
        List<Videos.Video> v = Videos.newest(both);
        StringJoiner names = new StringJoiner("|");
        for (Videos.Video x : v) names.add((x.usb ? "usb:" : "own:") + Videos.title(x.file.getName()));
        eq("usb:New one|own:Birthday|own:Old trip", names.toString(), "newest first, junk left out");
        eq(0, Videos.find(List.of(new File(tmp, "gone")), true).size(), "no folder, no videos");
        List<Videos.Video> many = new ArrayList<>();
        for (int i = 0; i < 5000; i++) many.add(new Videos.Video(new File("/s/" + i), i, true));
        eq(1000, Videos.newest(many).size(), "not too many");
        eq(4999L, Videos.newest(many).get(0).time, "the newest are kept");
        many.clear();
        for (int i = 0; i < 900; i++) many.add(new Videos.Video(new File("/" + "x".repeat(999)), i, true));
        eq(150, Videos.newest(many).size(), "long names: still small enough to hand over");
        eq("video/mp4", Videos.mime("A.MP4"), "mp4");
        eq("video/*", Videos.mime("A.mkv"), "other types");
        eq(false, Videos.isVideo("mp4"), "no name");
        photos(new File(tmp, "photos"));
        family(new File(tmp, "family"));
        forYou();
        steady();
        help();
        frame();
        fire(new File(tmp, "fire"));
        devices(new File(tmp, "hid"));
        System.out.println("LogicTest: " + n + " checks passed");
    }

    /** What is paired: names, order and batteries, from made-up folders. */
    static void devices(File hid) throws Exception {
        for (String[] x : new String[][] {{"Nintendo RVL-CNT-01", "00:00:00:00:0A:01", "Wii Remote White 1"}, {"Nintendo RVL-CNT-01", "00:00:00:00:0a:02", "Wii Remote Blue"}, {"Nintendo RVL-CNT-01-TR", "00:00:00:00:0A:03", "Wii Remote White 3"},
                {"Nintendo RVL-CNT-01", "00:00:00:00:00:01", "Wii Remote"}, {"Nintendo RVL-WBC-01", "00:00:00:00:0A:01", "Balance board"}, {" Pedal ", "00:00:00:00:0A:01", "Pedal"}, {null, "00:00:00:00:00:02", "Bluetooth device"}, {"", "x", "Bluetooth device"}})
            eq(x[2], Devices.name(x[0], x[1]), "its name");
        eq(-1, Devices.battery(hid, "00:00:00:00:0A:01"), "no folder");
        String[][] all = {{"0005:057E:0306.0001", "00:00:00:00:0A:01", "78\n"}, {"0005:057E:0306.0002", "00:00:00:00:0a:02", null}, {"0005:057E:0306.0003", "00:00:00:00:0A:03", "odd"}, {"0005:1234:0306.0004", "00:00:00:00:00:04", "140"}};
        for (String[] x : all) {
            File d = new File(hid, x[0]), p = new File(d, "power_supply/battery");
            if (!(x[2] == null ? d : p).mkdirs()) throw new java.io.IOException("no folder");
            java.nio.file.Files.write(new File(d, "uevent").toPath(), ("DRIVER=wiimote\nHID_NAME=Nintendo\nHID_UNIQ=" + x[1] + "\nMODALIAS=hid\n").getBytes());
            if (x[2] != null) java.nio.file.Files.write(new File(p, "capacity").toPath(), x[2].getBytes());
        }
        if (!new File(hid, "gone").mkdirs()) throw new java.io.IOException("no folder");
        eq(78, Devices.battery(hid, "00:00:00:00:0A:01"), "its battery"); eq(78, Devices.battery(hid, "00:00:00:00:0A:01".toLowerCase()), "in small letters");
        eq(-1, Devices.battery(hid, "00:00:00:00:0A:02"), "it has none"); eq(-1, Devices.battery(hid, "00:00:00:00:0A:03"), "no number"); eq(100, Devices.battery(hid, "00:00:00:00:00:04"), "never more than full"); eq(-1, Devices.battery(hid, "00:00:00:00:00:05"), "another one");
        List<Devices.One> l = Devices.sorted(List.of(new Devices.One("B", "", false, -1), new Devices.One("C", "", true, 50), new Devices.One("a", "", false, -1)));
        eq("C a B", l.get(0).name + " " + l.get(1).name + " " + l.get(2).name, "connected ones first"); eq(1, Devices.connected(l), "how many");
        eq("Battery 16%", new Devices.One("x", "", true, 16).says(), "enough"); eq("Low battery, 15%", new Devices.One("x", "", true, 15).says(), "low"); eq("Connected", new Devices.One("x", "", true, -1).says(), "it does not say"); eq("Not connected", new Devices.One("x", "", false, -1).says(), "off");
    }

    /** The two pages: where the buttons are, and every arrow, with three and with four buttons in the row at the bottom, with and without the weather. */
    static void board() {
        for (boolean four : new boolean[] {false, true}) for (boolean weather : new boolean[] {false, true}) board(four, weather);
        eq("youtube games fireplace", String.join(" ", Board.page(false, false).subList(6, 9)), "three"); eq("youtube second games fireplace", String.join(" ", Board.page(true, true).subList(6, 10)), "four");
        // What is chosen when it opens, and what the frame says
        for (int w = 0; w < 5; w++) for (int fresh : new int[] {0, 1, 3}) for (String was : new String[] {null, "games", "photo"}) {
            boolean off = w == Logic.OFFLINE || w == Logic.NEEDS_LOGIN;
            eq(off ? "wifi" : fresh > 0 ? "photo" : was == null ? "youtube" : was, Board.first(w, fresh, was), "first, Wi-Fi " + w);
            for (boolean kin : new boolean[] {true, false})
                eq(w == Logic.OFFLINE ? "Connect to Wi-Fi" : w == Logic.NEEDS_LOGIN ? "Log in to Wi-Fi" : !kin ? "My photos"
                        : fresh == 0 ? "Photos" : fresh == 1 ? "1 new photo" : "3 new photos", Board.frame(w, kin, fresh), "the frame, Wi-Fi " + w);
        }
    }

    static void board(boolean four, boolean weather) {
        for (List<String> page : List.of(Board.page(four, weather), Board.MORE_PAGE)) {
            for (String id : page) {
                eq(page == Board.MORE_PAGE, Board.more(id), "its page");
                int[] rest = Board.place(id, false, four), on = Board.place(id, true, four);
                eq(true, rest[0] >= 32 && rest[1] >= 28 && rest[0] + rest[2] <= 1248 && rest[1] + rest[3] <= 692, id + " is on the screen");
                eq(true, on[0] >= 0 && on[1] >= 0 && on[0] + on[2] <= 1280 && on[1] + on[3] <= 720, id + " also when chosen");
                eq(true, on[0] < rest[0] && on[1] < rest[1] && on[0] + on[2] > rest[0] + rest[2] && on[1] + on[3] > rest[1] + rest[3], id + " grows on all sides");
                for (String other : page) {
                    if (other.equals(id)) continue;
                    int[] o = Board.place(other, false, four);
                    eq(true, on[0] >= o[0] + o[2] || o[0] >= on[0] + on[2] || on[1] >= o[1] + o[3] || o[1] >= on[1] + on[3], id + ", chosen, covers nothing of " + other);
                }
            }
        }
        eq(Board.place("air", false, four)[3], Board.place("more", false, four)[3], "AirPlay and More are equally high");

        // from: left, up, right, down; - is nowhere. Down from the photos is where one came from
        String[][] arrows = {
                {"photo", "-", "-", "tailscale", "games"},
                {"wifi", "photo", "-", "-", "bluetooth"},
                {"bluetooth", "photo", "wifi", "-", "tailscale"},
                {"tailscale", "photo", "bluetooth", "-", weather ? "weather" : "air"},
                {"weather", "photo", "tailscale", "-", "air"},
                {"air", "photo", weather ? "weather" : "tailscale", "more", "fireplace"},
                {"more", "air", weather ? "weather" : "tailscale", "-", "fireplace"},
                {"youtube", "-", "photo", four ? "second" : "games", "-"},
                {"second", "youtube", "photo", "games", "-"},
                {"games", four ? "second" : "youtube", "photo", "fireplace", "-"},
                {"fireplace", "games", "more", "-", "-"},
                {"home", "-", "-", "-", "mine"},
                {"mine", "-", "home", "airplay", "picture"},
                {"airplay", "mine", "home", "hdmi", "settings"},
                {"hdmi", "airplay", "home", "-", "party"},
                {"picture", "-", "mine", "settings", "-"},
                {"settings", "picture", "airplay", "party", "-"},
                {"party", "settings", "hdmi", "-", "-"}};
        eq(18, arrows.length, "every button");
        for (String[] x : arrows) for (int k = 0; k < 4; k++) {
            if (!four && x[0].equals("second") || !weather && x[0].equals("weather")) continue;
            String to = Board.next(x[0], k, "games", four, weather);
            eq(x[k + 1].equals("-") ? x[0] : x[k + 1], to, x[0] + ", arrow " + k);
            if (to.equals(x[0])) continue;
            int[] f = Board.place(x[0], false, four), b = Board.place(to, false, four);
            eq(true, k == Logic.LEFT ? b[0] < f[0] : k == Logic.RIGHT ? b[0] > f[0] : k == Logic.UP ? b[1] < f[1] : b[1] > f[1], "left is left, up is up: " + x[0] + " to " + to);
            if ((k == Logic.UP || k == Logic.DOWN) && !to.equals("home")) eq(true, b[0] < f[0] + f[2] && f[0] < b[0] + b[2], "straight up or down: " + x[0] + " to " + to);
            // The Wi-Fi row is only reached from the row below it
            if (to.equals("wifi")) eq("bluetooth", x[0], "not by accident");
        }
        // From each button to each other one of its page, whatever was chosen before; and never to the other page
        for (List<String> page : List.of(Board.page(four, weather), Board.MORE_PAGE)) for (String from : page) for (String low : four ? List.of("youtube", "second", "games") : List.of("youtube", "games")) {
            Set<String> seen = new HashSet<>();
            Deque<String[]> todo = new ArrayDeque<>(List.<String[]>of(new String[] {from, Board.below(from, low)}));
            Set<String> been = new HashSet<>();
            while (!todo.isEmpty()) {
                String[] at = todo.pop();
                seen.add(at[0]);
                for (int k = 0; k < 4; k++) {
                    String to = Board.next(at[0], k, at[1], four, weather), then = Board.below(to, at[1]);
                    eq(true, page.contains(to), "stays on its page");
                    if (been.add(to + " " + then)) todo.add(new String[] {to, then});
                }
            }
            eq(new HashSet<>(page), seen, "all reachable from " + from);
        }
        for (String id : List.of("youtube", "games")) eq(id, Board.next("photo", Logic.DOWN, Board.below(id, "youtube"), four, weather), "up and down again");
        eq("games", Board.below("fireplace", "games"), "the fireplace is not below the photos");
    }

    /** Photos in the frame. */
    static void mount() {
        int[][] windows = {{820, 408}, {844, 356}};           // resting, chosen
        for (int[] s : new int[][] {{1920, 1080}, {868, 488}}) eq(true, Mount.fills(s[0], s[1], 820, 408), "a TV-shaped one fills it");
        for (int[] s : new int[][] {{4000, 3000}, {3000, 2000}, {1000, 1000}, {3000, 4000}, {3000, 1000}}) for (int[] w : windows)
            eq(false, Mount.fills(s[0], s[1], w[0], w[1]), "nothing is cut off " + s[0] + "x" + s[1]);
        Random r = new Random(1);
        for (int i = 0; i < 20_000; i++) {
            int w = 50 + r.nextInt(4000), h = 50 + r.nextInt(4000);
            for (int[] o : windows) {
                int[] c = Mount.cut(w, h, o[0], o[1], 0.5f);
                eq(true, c[0] >= 0 && c[1] >= 0 && c[2] <= w && c[3] <= h && c[2] > c[0] && c[3] > c[1], "inside the photo");
                double left = (c[2] - c[0]) * (double) (c[3] - c[1]) / (w * (double) h);
                if (Mount.fills(w, h, o[0], o[1])) eq(true, left > 1 - Mount.LOSS - 0.02, "little is lost: " + left);
            }
            int[] k = Mount.keep(w, h);
            eq(true, k[0] <= Mount.WIDE && k[1] <= Mount.HIGH && k[0] <= w && k[1] <= h, "small enough to keep");
            int[][] sizes = i % 2 == 0 ? new int[][] {{w, h}} : new int[][] {{w, h}, {50 + r.nextInt(2000), 50 + r.nextInt(2000)}};
            float[][] at = Mount.whole(sizes, 34, 38, 804, 334);
            for (int j = 0; j < at.length; j++) {
                eq(true, at[j][0] > 33.9 && at[j][1] > 37.9 && at[j][2] < 838.1 && at[j][3] < 372.1, "inside the frame");
                eq(true, Math.abs((at[j][2] - at[j][0]) / (at[j][3] - at[j][1]) / (sizes[j][0] / (float) sizes[j][1]) - 1) < 0.01, "in its own shape");
            }
            eq(true, Math.abs(at[0][0] - 34 - (838 - at[at.length - 1][2])) < 0.1, "in the middle");
            if (at.length > 1) eq(true, Math.abs(at[1][0] - at[0][2] - Mount.GAP) < 0.1, "a gap between two");
        }
    }

    /** Asking Tailscale to connect. */
    static void help() {
        long s = 1000, m = 60 * s, t = 100 * m;
        for (int k = 0; k < 8; k++) {
            boolean there = (k & 1) != 0, net = (k & 2) != 0, vpn = (k & 4) != 0;
            eq(there && net && !vpn, Help.ask(there, net, vpn, Help.NEVER, 0, t), "first look, case " + k);
            eq(there && net && !vpn, Help.ask(there, net, vpn, t - 60 * m, 9, t), "long after, case " + k);
            eq(there && net && !vpn, Help.ask(there, net, vpn, t + m, 9, t), "time went back, case " + k);
        }
        eq(true, Help.ask(true, true, false, Help.NEVER, 0, 0), "right at the start");
        for (int tries = 1; tries < 5; tries++) {
            eq(false, Help.ask(true, true, false, t, tries, t), "just asked");
            eq(false, Help.ask(true, true, false, t, tries, t + m - 1), "not before a minute");
            eq(true, Help.ask(true, true, false, t, tries, t + m), "after a minute");
        }
        for (int tries = 5; tries < 8; tries++) {
            eq(false, Help.ask(true, true, false, t, tries, t + 15 * m - 1), "five did not help: not before 15 minutes");
            eq(true, Help.ask(true, true, false, t, tries, t + 15 * m), "after 15 minutes");
        }
        eq(false, Help.ask(true, true, false, t, 0, t + m - 1), "a VPN came and went: still a minute");
        for (int k = 0; k < 4; k++) {
            boolean there = (k & 1) != 0, wifi = (k & 2) != 0;
            eq(k == 3, Help.keepAirplay(there, wifi, Help.NEVER, t), "AirPlay, first time, case " + k);
            eq(k == 3, Help.keepAirplay(there, wifi, t, t + m), "AirPlay, a minute later, case " + k);
            eq(k == 3, Help.keepAirplay(there, wifi, t, t - 1), "AirPlay, time went back, case " + k);
            eq(false, Help.keepAirplay(there, wifi, t, t + m - 1), "AirPlay, too soon, case " + k);
        }
        eq("0 60000 1 0 900000 1 0 0", Help.left(Help.NEVER, 0, t) + " " + Help.left(t, 1, t) + " " + Help.left(t, 4, t + m - 1) + " "
                + Help.left(t, 4, t + m) + " " + Help.left(t, 5, t) + " " + Help.left(t, 5, t + 15 * m - 1) + " "
                + Help.left(t, 5, t + 15 * m) + " " + Help.left(t, 5, t - 1), "how long until it may be asked");
        eq(1, Help.count(Help.NEVER, 0, t), "first try");
        eq(5, Help.count(t, 4, t + m), "one more");
        eq(1, Help.count(t, 5, t - 1), "time went back: counts from one");
        // Looked at every second for two hours, never a VPN
        int asked = 0, tries = 0;
        long last = Help.NEVER;
        for (long now = 0; now < 120 * m; now += s) {
            if (!Help.ask(true, true, false, last, tries, now)) continue;
            tries = Help.count(last, tries, now);
            last = now;
            asked++;
        }
        eq(12, asked, "at 0 to 4 minutes, then at 19, 34 and so on to 109");
    }

    static String fires(List<File> l) {
        StringJoiner j = new StringJoiner("|");
        for (File f : l) j.add(f.getName());
        return j.toString();
    }

    static void scenes(File movies) throws Exception {
        eq(0, Scenes.all(movies).size(), "no folder at all");
        make(movies, "Fireplace.mp4", 1000);
        eq(0, Scenes.all(movies).size(), "no Scenes");
        File in = new File(movies, "Scenes"); in.mkdirs();
        eq(0, Scenes.all(movies).size(), "empty");
        for (String x : new String[] {".hidden.jpg", "._1 Sea.mp4", "notes.txt", "sub/3 Deeper.jpg"}) make(movies, "Scenes/" + x, 1000);
        Files.createFile(new File(in, "2 Empty.jpg").toPath());
        make(movies, "Scenes/4 Locked.jpg", 1000); new File(in, "4 Locked.jpg").setReadable(false);
        eq(0, Scenes.all(movies).size(), "nothing that can be read");
        for (String x : new String[] {"10 Pier.mp4", "9 Monet.JPG", "12 Sunflowers.jpg", "1 Sea.mp4", "Zebra.png", "Fireplace.mp4"}) make(movies, "Scenes/" + x, 1000);
        List<File> all = Scenes.all(movies);
        eq("1 Sea.mp4|9 Monet.JPG|10 Pier.mp4|12 Sunflowers.jpg|Fireplace.mp4|Zebra.png", fires(all), "by name, videos and pictures mixed");
        String[][] names = {{"12 Sunflowers.jpg", "Sunflowers"}, {"Sunflowers.jpg", "Sunflowers"}, {"03_Water_lilies.jpeg", "Water lilies"}, {"7 - The pier.mp4", "The pier"}, {"7. The pier.mp4", "The pier"},
                {"7-Pier.mp4", "Pier"}, {"12.jpg", "12"}, {"12 .jpg", "12"}, {"3D fish.mp4", "3D fish"}, {"20 1000 islands.jpg", "1000 islands"}, {"5 Mt. Baker.jpg", "Mt. Baker"}, {"Fireplace 2.mp4", "Fireplace 2"}};
        for (String[] x : names) eq(x[1], Scenes.name(new File(in, x[0])), "the name of " + x[0]);
        eq(true, Scenes.inside(new File(in, "a.jpg"), movies), "not in the list"); eq(true, Scenes.inside(new File(in, "sub/a.jpg"), movies), "nor deeper"); eq(true, Scenes.inside(new File(movies, "scenes/a.jpg"), movies), "capitals do not count");
        eq(false, Scenes.inside(new File(movies, "a.jpg"), movies), "others are"); eq(false, Scenes.inside(new File(movies, "Trip/Scenes/a.jpg"), movies), "another folder of that name");

        // Fires, then scenes, in one circle; and a scene with the name of a fire is not mixed up with it
        List<File> both = Fire.all(movies); both.addAll(all);
        Fires g = new Fires(both, "");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 8; i++) { b.append(Scenes.key(g.now())).append('|'); g.step(1); }
        eq("Fireplace.mp4|Scenes/1 Sea.mp4|Scenes/9 Monet.JPG|Scenes/10 Pier.mp4|Scenes/12 Sunflowers.jpg|Scenes/Fireplace.mp4|Scenes/Zebra.png|Fireplace.mp4|", b.toString(), "one circle");
        for (File x : both) eq(x, new Fires(both, Scenes.key(x)).now(), "remembered");
        eq(both.get(0), new Fires(both, "Scenes/Gone.jpg").now(), "gone: the first fire");
        g = new Fires(both, "Scenes/9 Monet.JPG");
        for (String want : new String[] {"12 Sunflowers.jpg", "Zebra.png", "9 Monet.JPG", "12 Sunflowers.jpg"}) { eq(true, g.nextPicture(), "by itself"); eq(want, g.now().getName(), "from picture to picture"); }
        g.nextPicture(); g.failed(g.now()); eq("9 Monet.JPG", g.now().getName(), "a broken one is passed over, to a picture");
        g.nextPicture(); g.step(1); g.failed(g.now()); eq("Fireplace.mp4", Scenes.key(g.now()), "after a key the next one, whatever it is");
        g = new Fires(both.subList(0, 3), "Scenes/9 Monet.JPG"); eq(false, g.nextPicture(), "the only picture stays");
        g = new Fires(both.subList(0, 2), ""); eq(false, g.nextPicture(), "no picture at all");
    }

    /** The fireplace. */
    static void fire(File movies) throws Exception {
        File f = new File(movies, "Fireplace.mp4");
        eq(0, Fire.all(movies).size(), "no folder");
        movies.mkdirs();
        eq(0, Fire.all(movies).size(), "no video");
        Files.createFile(f.toPath());
        eq(0, Fire.all(movies).size(), "an empty file");
        make(movies, "Fireplace.mp4", 1000);
        eq("Fireplace.mp4", fires(Fire.all(movies)), "the single old one");
        for (String x : new String[] {"Fireplace 10.mp4", "Fireplace 2.mp4", "fireplace 3.MP4", "Fireplace 1.mp4", "Garden.mp4",
                "Fireplace.txt", "My Fireplace.mp4", "sub/Fireplace 5.mp4", "._Fireplace 1.mp4"}) make(movies, x, 1000);
        eq("Fireplace.mp4|Fireplace 1.mp4|Fireplace 2.mp4|fireplace 3.MP4|Fireplace 10.mp4", fires(Fire.all(movies)), "by name, numbers by size");
        new File(movies, "Fireplace 2.mp4").setReadable(false);
        eq("Fireplace.mp4|Fireplace 1.mp4|fireplace 3.MP4|Fireplace 10.mp4", fires(Fire.all(movies)), "one that may not be read");
        eq(true, Fire.is(new File(movies, "Fireplace 2.mp4"), movies), "but it is no video in the list either");
        eq(false, Fire.is(new File(movies, "sub/Fireplace.mp4"), movies), "one in another folder is a video like any other");
        eq(false, Fire.is(new File(movies, "Garden.mp4"), movies), "another name");
        String[] order = {"Fireplace.mp4", "Fireplace 1.mp4", "Fireplace 2.mp4", "Fireplace 2b.mp4", "Fireplace 10.mp4", "Fireplace oak.mp4"};
        for (int a = 0; a < order.length; a++) for (int b = 0; b < order.length; b++)
            eq(Integer.compare(a, b), Integer.signum(Fire.byName(order[a], order[b])), order[a] + " and " + order[b]);

        // Which one burns
        File[] x = new File[4];
        for (int i = 0; i < 4; i++) x[i] = new File("/m/Fireplace " + (i + 1) + ".mp4");
        Fires four = new Fires(List.of(x), "");
        eq("0 4", four.at() + " " + four.size(), "the first at first");
        for (int i = 1; i < 9; i++) { four.step(1); eq(x[i % 4], four.now(), "right, round and round"); }
        for (int i = 7; i > 0; i--) { four.step(-1); eq(x[i % 4], four.now(), "left, round and round"); }
        eq(x[2], new Fires(List.of(x), "Fireplace 3.mp4").now(), "remembered");
        eq(x[0], new Fires(List.of(x), "Fireplace 9.mp4").now(), "it is gone: the first");
        eq(false, new Fires(List.of(x[0]), "").step(1), "only one: nowhere to go");
        for (int way : new int[] {1, -1}) for (int from = 0; from < 4; from++) {
            Fires g = new Fires(List.of(x), x[from].getName());
            g.step(way);
            File bad = g.now();
            eq(true, g.failed(bad), "others are left");
            eq(x[Math.floorMod(from + 2 * way, 4)], g.now(), "the next one the same way, from " + from + " way " + way);
            eq("3", "" + g.size(), "it is left out");
            File now = g.now();
            g.failed(bad); eq(now, g.now(), "told twice");
            for (File y : x) if (!y.equals(now)) { g.failed(y); eq(now, g.now(), "another one failed: this one stays"); }
            eq(false, g.failed(now), "none is left");
        }

        // From one to the next
        Fade d = new Fade();
        d.want(x[0]);
        eq(true, d.step(), "nothing is open: at once"); eq(x[0], d.open(), "the first");
        eq(false, d.step(), "no picture yet"); eq(0f, d.level(), "black"); eq(false, d.done(), "waits");
        d.picture();
        for (int i = 1; i <= 10; i++) { eq(false, d.step(), "up"); eq(i / 10f, d.level(), "step " + i); }
        eq(true, d.done(), "0.3 seconds"); eq(300L, Fade.STEP * Fade.STEPS / Fade.QUICK, "down in 0.3 seconds"); eq(1200L, Fade.STEP * Fade.STEPS / Fade.SLOW, "slowly");
        d.want(x[1]); eq(false, d.done(), "another one");
        for (int i = 9; i > 0; i--) { eq(false, d.step(), "down"); eq(i / 10f, d.level(), "step " + i); }
        d.want(x[2]); eq(true, d.step(), "black: now"); eq(x[2], d.open(), "the last one wanted");
        d.picture(); d.step(); d.step(); d.want(x[3]); d.step(); d.want(x[2]); eq(false, d.step(), "back again"); eq(0.2f, d.level(), "up from where it was");
        while (!d.done()) d.step();
        d.want(x[1], true); int down = 1; while (!d.step()) down++; eq(40, down, "slowly down"); d.picture(); int up = 0; while (!d.done()) { d.step(); up++; } eq(40, up, "slowly up");
        d.want(x[2], true); d.step(); d.want(x[2]); down = 1; while (!d.step()) down++; eq(10, down, "a key makes it quick"); d.picture();
        d.closed(); eq(0f, d.level(), "closed"); eq(true, d.step(), "opened again"); eq(x[2], d.open(), "the same");
        scenes(new File(movies, "with"));
        long h = 3_600_000;
        eq(4 * h, Fire.left(5 * h, 5 * h), "just lit");
        eq(1L, Fire.left(5 * h, 9 * h - 1), "nearly four hours");
        eq(0L, Fire.left(5 * h, 9 * h), "four hours");
        eq(0L, Fire.left(5 * h, 20 * h), "long after");
        eq(1f, Fire.level(0), "all of it");
        eq(0.5f, Fire.level(Fire.STEPS / 2), "half");
        eq(0f, Fire.level(Fire.STEPS), "out");
    }

    /** The photo frame. */
    static void frame() {
        long m = 60_000, t = 500 * m;
        eq(false, Frame.due(true, true, t, t + 10 * m - 1), "not yet");
        eq(true, Frame.due(true, true, t, t + 10 * m), "ten quiet minutes");
        eq(false, Frame.due(false, true, t, t + 99 * m), "another page of ours");
        eq(false, Frame.due(true, false, t, t + 99 * m), "another app in front");
        eq(false, Frame.black(t, t + 120 * m - 1), "still photos");
        eq(true, Frame.black(t, t + 120 * m), "black after two hours");

        eq(false, Frame.clockIsSet(0), "no time yet");
        eq(false, Frame.clockIsSet(new GregorianCalendar(2025, Calendar.DECEMBER, 31, 23, 59).getTimeInMillis()), "2025");
        eq(true, Frame.clockIsSet(new GregorianCalendar(2026, Calendar.JANUARY, 1, 0, 0).getTimeInMillis()), "2026");

        Set<String> spots = new HashSet<>();
        for (long i = 0; i < 120 * m; i += 20_000) {
            int[] p = Frame.spot(t, t + i);
            eq(true, p[0] >= 0 && p[1] >= 0 && p[0] <= 100 && p[1] <= 100, "the clock moves a little");
            eq(Arrays.toString(Frame.spot(t, t + i / (3 * m) * 3 * m)), Arrays.toString(p), "still for three minutes");
            spots.add(Arrays.toString(p));
        }
        eq(7, spots.size(), "it moves");
        eq(false, Arrays.equals(Frame.spot(t, t), Frame.spot(t, t + 3 * m)), "after three minutes");

        // Beside the photo or on it
        eq("[96, 40, 0]", Arrays.toString(Frame.clock(437, 330, 0)), "a tall photo: beside it, full size");
        eq("[96, 67, 0]", Arrays.toString(Frame.clock(437, 330, 90)), "it moves only as far as there is room");
        eq("[84, 40, 0]", Arrays.toString(Frame.clock(370, 330, 0)), "a phone photo: beside it, a little smaller");
        eq("[64, 40, 1]", Arrays.toString(Frame.clock(160, 330, 0)), "a wide one: on it");
        eq("[64, 130, 1]", Arrays.toString(Frame.clock(0, 330, 90)), "no margin: on it");
        for (int margin = 0; margin < 540; margin++) for (int right : new int[] {0, 24, 90}) {
            int[] c = Frame.clock(margin, 330, right);
            int wide = (int) Math.ceil(330 * c[0] / 96.0);
            eq(true, c[1] >= 40 && c[0] >= 64 && c[0] <= 96 && (c[2] == 1 || c[1] + wide <= margin - 40), "40 from the edge and the photo: " + margin);
        }
        for (String[] x : new String[][] {{"12:59 PM", "5 8"}, {"7:51 p.m.", "4 9"}, {"19:51", "5 5"}, {"PM 7:51", "0 3"}, {"", "0 0"}}) {
            int[] pm = Logic.pm(x[0]);
            eq(x[1], pm[0] + " " + pm[1], "the small part of " + x[0]);
        }

        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < 100; i++) all.add(i);
        List<Integer> mixed = Frame.shuffled(all, new Random(1));
        eq(false, all.equals(mixed), "shuffled");
        eq(new HashSet<>(all), new HashSet<>(mixed), "each photo once");
        eq(100, mixed.size(), "none twice");
        eq(0, all.get(0), "the list itself is left alone");

        // The first key ends the photo frame and does nothing else
        int ok = 23, left = 21;
        Frame f = new Frame();
        eq(false, f.eat(false, ok, true, 0), "no photo frame: a key is a key");
        eq(false, f.eat(false, ok, false, 0), "and its release");
        eq(true, f.eat(true, ok, true, 0), "first key");
        eq(true, f.eat(false, ok, true, 1), "held");
        eq(true, f.eat(false, ok, false, 0), "let go");
        eq(false, f.eat(false, ok, true, 0), "second press works");
        f.eat(true, ok, true, 0);
        eq(false, f.eat(false, left, true, 0), "another key works at once");
        eq(true, f.eat(false, ok, false, 0), "the first one is still let go in silence");
        f.eat(true, ok, true, 0);
        eq(false, f.eat(false, ok, true, 0), "its release was never seen: a new press works");
        eq(false, f.eat(false, ok, false, 0), "with its release");
        eq(true, f.eat(true, ok, false, 0), "a key held since before the photos: its release is not for the home screen");
    }

    static void photos(File tmp) throws Exception {
        // Which files, and in what order
        for (String s : "a.jpg a.JPEG a.png a.webp a.HEIC".split(" ")) eq(true, Photos.isPhoto(s), s);
        for (String s : "jpg .jpg a.gif a.mp4 a.jpg.part".split(" ")) eq(false, Photos.isPhoto(s), s);
        File dcim = new File(tmp, "DCIM"), stick = new File(tmp, "1234-ABCD");
        make(dcim, "Camera/b.jpg", 2000);
        make(dcim, "Camera/a.jpg", 2000);
        make(dcim, ".thumbnails/1.jpg", 9000);
        make(dcim, "Camera/.trash/2.jpg", 9000);
        make(dcim, "Camera/._b.jpg", 9000);
        make(stick, "Trip/new.HEIC", 5000);
        make(stick, "Trip/clip.mp4", 6000);
        make(stick, "old.png", 1000);
        Files.createFile(new File(stick, "empty.jpg").toPath());
        List<Videos.Video> all = Videos.find(List.of(dcim, new File(tmp, "gone")), false, Photos::isPhoto);
        all.addAll(Videos.find(List.of(stick), true, x -> Photos.isPhoto(x) || Videos.isVideo(x)));
        StringJoiner j = new StringJoiner(" ");
        for (Videos.Video x : Videos.newest(Videos.only(all, Photos::isPhoto), Photos.MAX_LETTERS)) j.add(x.file.getName());
        eq("new.HEIC a.jpg b.jpg old.png", j.toString(), "photos newest first, then by name, hidden ones left out");
        eq(1, Videos.newest(Videos.only(all, Videos::isVideo)).size(), "a photo is not a video");
        eq(0, Videos.find(List.of(dcim), false).size(), "the video search does not see photos");
        List<Videos.Video> many = new ArrayList<>();
        for (int i = 0; i < 5000; i++) many.add(new Videos.Video(new File("/s/" + i + ".jpg"), i, true));
        eq(1000, Videos.newest(Videos.only(many, Photos::isPhoto), Photos.MAX_LETTERS).size(), "not too many photos");

        // How large a photo is read
        eq("[960, 720]", Arrays.toString(Photos.readSize(4000, 3000)), "phone photo");
        eq("[540, 720]", Arrays.toString(Photos.readSize(3000, 4000)), "upright phone photo");
        eq("[1280, 720]", Arrays.toString(Photos.readSize(1920, 1080)), "same shape as the screen");
        eq("[1280, 26]", Arrays.toString(Photos.readSize(10000, 200)), "very wide");
        eq("[300, 200]", Arrays.toString(Photos.readSize(300, 200)), "small ones are not enlarged in memory");
        Random r = new Random(1);
        for (int i = 0; i < 2000; i++) {
            int w = 1 + r.nextInt(12000), h = 1 + r.nextInt(12000);
            int[] to = Photos.readSize(w, h);
            eq(true, to[0] >= 1 && to[1] >= 1 && to[0] <= 1280 && to[1] <= 720 && to[0] <= w && to[1] <= h, "fits: " + w + "x" + h);
            float[] p = Photos.place(to[0], to[1], 1280, 720);
            eq(true, p[0] > -0.1 && p[1] > -0.1 && p[2] < 1280.1 && p[3] < 720.1
                    && (p[2] - p[0] > 1279.9 || p[3] - p[1] > 719.9), "all of it on screen, as large as it can be");
        }
        eq("[160.0, 0.0, 1120.0, 720.0]", Arrays.toString(Photos.place(960, 720, 1280, 720)), "in the middle");
        eq(false, Photos.bigEnough(199, 3000), "tiny");
        eq(true, Photos.bigEnough(200, 200), "just large enough");

        // One after the other, leaving out what does not open
        eq(0, Photos.step(4, 1, 5), "after the last comes the first");
        eq(4, Photos.step(0, -1, 5), "before the first comes the last");
        eq(0, Photos.step(0, 1, 0), "no photos");
        Set<Integer> good = Set.of(0, 3);
        eq(3, Photos.firstThatOpens(1, 1, 5, good::contains), "forward past broken ones");
        eq(0, Photos.firstThatOpens(4, 1, 5, good::contains), "forward past the end");
        eq(3, Photos.firstThatOpens(4, -1, 5, good::contains), "back past broken ones");
        eq(3, Photos.firstThatOpens(3, 1, 5, good::contains), "opens itself");
        int[] tried = new int[1];
        eq(-1, Photos.firstThatOpens(2, 1, 5, x -> { tried[0]++; return false; }), "none opens");
        eq(5, tried[0], "each tried once, then it stops");
    }

    static String names(List<File> l) {
        StringJoiner j = new StringJoiner(" ");
        for (File f : l) j.add(f.getName());
        return j.toString();
    }
    static String files(List<Videos.Video> l) {
        List<File> f = new ArrayList<>();
        for (Videos.Video v : l) f.add(v.file);
        return names(f);
    }

    /** The family's photos and videos. */
    static void family(File dir) throws Exception {
        long wall = 1_800_000_000_000L;
        Family k = new Family();
        eq(0, k.find(new File(dir, "gone"), wall, 0).all.size(), "no folder, nothing");
        make(dir, "a.jpg", wall - 50_000); make(dir, "b.mp4", wall - 40_000); make(dir, "Sent/c.JPG", wall - 30_000);
        make(dir, "d.jpg.part", wall - 90_000); make(dir, "e.mp4.part", wall - 90_000); make(dir, ".f.jpg", wall - 90_000);
        make(dir, ".Sent/g.jpg", wall - 90_000); make(dir, "notes.txt", wall - 90_000);
        Files.createFile(new File(dir, "empty.jpg").toPath());
        Family.Found f = k.find(dir, wall, 0);
        eq("c.JPG b.mp4 a.jpg", files(f.all), "photos and videos, newest first; no junk, nothing half-copied");
        eq(false, f.waiting, "nothing is being copied");

        // Still growing
        File g = new File(dir, "new.jpg");
        make(dir, "new.jpg", wall);
        f = k.find(dir, wall + 1_000, 1_000);
        eq(3, f.all.size(), "just written: not yet"); eq(true, f.waiting, "look again soon");
        Files.write(g.toPath(), new byte[2]); g.setLastModified(wall + 9_000);
        eq(3, k.find(dir, wall + 11_000, 11_000).all.size(), "it grew: not yet");
        eq(3, k.find(dir, wall + 18_999, 18_999).all.size(), "nine seconds later: not yet");
        eq("new.jpg c.JPG b.mp4 a.jpg", files(k.find(dir, wall + 19_000, 19_000).all), "ten seconds without a change");
        // The projector's clock is behind, so the date is in the future: only the wait counts
        g.setLastModified(wall + 86_400_000L);
        eq(3, k.find(dir, wall, 20_000).all.size(), "a date in the future: not yet");
        eq(3, k.find(dir, wall, 29_999).all.size(), "not yet");
        eq(4, k.find(dir, wall, 30_000).all.size(), "it has not changed for ten seconds");
        Files.write(g.toPath(), new byte[3]); g.setLastModified(wall + 86_400_000L);
        eq(false, k.whole(g, wall, 40_000), "same date but larger: not yet");
        eq(false, k.whole(g, wall, 5), "the projector was restarted: the wait begins again");
        eq(true, k.whole(g, wall, 10_005), "and ends");
        eq(true, Family.inside(g, dir), "inside"); eq(false, Family.inside(new File(dir.getPath() + "2/a.jpg"), dir), "a folder with a longer name");

        // What is new
        f = k.find(dir, wall, 10_006);
        Set<String> seen = new HashSet<>();
        eq("new.jpg c.JPG b.mp4 a.jpg", names(Family.fresh(f, seen, Set.of())), "all are new at first");
        seen = Family.seen(f, seen, f.names.get(g));
        seen = Family.seen(f, seen, f.names.get(new File(dir, "b.mp4")));
        eq("c.JPG a.jpg", names(Family.fresh(f, seen, Set.of())), "two were seen");
        eq("a.jpg", names(Family.fresh(f, seen, Set.of(new File(dir, "Sent/c.JPG")))), "one that does not open is not announced");
        Files.write(new File(dir, "b.mp4").toPath(), new byte[7]); new File(dir, "b.mp4").setLastModified(wall - 20_000);
        g.delete();
        f = k.find(dir, wall, 10_007);
        eq("b.mp4 c.JPG a.jpg", names(Family.fresh(f, seen, Set.of())), "another video under an old name is new");
        eq(1, Family.seen(f, seen, f.names.get(new File(dir, "a.jpg"))).size(), "what is gone is forgotten");

        // First in the photo frame
        List<Videos.Video> all = new ArrayList<>();
        for (String s : "p q a.jpg r c.JPG".split(" ")) all.add(new Videos.Video(new File(s.equals("c.JPG") ? new File(dir, "Sent") : dir, s), 1, false));
        eq("c.JPG a.jpg p q r", files(Family.first(Family.fresh(f, seen, Set.of()), all)), "new ones first, videos left out, the others as they were");
        eq("p q a.jpg r c.JPG", files(Family.first(List.of(), all)), "none new");

        // It ends at both ends
        eq(2, Family.firstThatOpens(1, 1, 3, x -> x == 2), "older, past a broken one");
        eq(-1, Family.firstThatOpens(1, 1, 3, x -> x == 0), "nothing older");
        eq(-1, Family.firstThatOpens(-1, -1, 3, x -> true), "nothing newer");
        eq(0, Family.firstThatOpens(2, -1, 3, x -> x == 0), "newer");
    }

    static void forYou() {
        String list = "https://www.youtube.com/playlist?list=", video = "https://www.youtube.com/watch?v=";
        String[][] good = {
                {"https://www.youtube.com/playlist?list=PL_a-9Z", list + "PL_a-9Z"},
                {"https://youtube.com/playlist?list=PLx&si=abc%20", list + "PLx"},
                {" HTTPS://WWW.YouTube.com/playlist?list=PLx \n", list + "PLx"},
                {"https://www.youtube.com/watch?v=dQ-w_9&list=PLx&index=3", list + "PLx"},
                {"https://www.youtube.com/watch?v=dQ-w_9&t=10s#a", video + "dQ-w_9"},
                {"https://youtu.be/dQ-w_9?si=zz", video + "dQ-w_9"},
                {"https://youtu.be/dQ-w_9?list=PLx", list + "PLx"}};
        for (String[] g : good) eq(g[1], ForYou.link(g[0]), g[0]);
        String[] bad = {null, "", "null", "PLx", "http://www.youtube.com/playlist?list=PLx", "https://m.youtube.com/playlist?list=PLx",
                "https://www.youtube.com.evil.com/playlist?list=PLx", "https://evilyoutube.com/playlist?list=PLx", "https://evil.com/www.youtube.com/playlist?list=PLx",
                "https://www.youtube.com@evil.com/playlist?list=PLx", "https://me:pw@www.youtube.com/playlist?list=PLx", "https://www.youtube.com:444/playlist?list=PLx",
                "https://www.youtube.com/", "https://www.youtube.com/playlist", "https://www.youtube.com/playlist?list=", "https://www.youtube.com/playlist?list=PL%20x",
                "https://www.youtube.com/playlist?list=PL.x", "https://www.youtube.com/playlist?list=PLx;reboot", "https://www.youtube.com/playlist?list=PLx&list=PLy",
                "https://www.youtube.com/playlist?v=abc", "https://www.youtube.com/watch?x=1", "https://www.youtube.com/watch?v=a/b", "https://www.youtube.com/redirect?v=abc",
                "https://youtu.be/", "https://youtu.be/a/b", "https://youtu.be", "https://youtu.be/%61", "intent://www.youtube.com/playlist?list=PLx", "vnd.youtube:abc",
                "https:www.youtube.com/playlist?list=PLx", "https://www.youtube.com/playlist?list=PL x", "https://www.youtube.com/playlist?list=" + "x".repeat(65)};
        for (String b : bad) eq(null, ForYou.link(b), "not accepted: " + b);
    }

    static void steady() {
        Steady s = new Steady();
        eq(true, s.may(0), "the first press, right after a start");
        eq(true, s.may(10), "nothing has counted yet");
        s.counted(10_000);
        eq(false, s.may(10_000), "at once"); eq(false, s.may(10_499), "too soon"); eq(true, s.may(10_500), "half a second");
        eq(false, s.may(10_300), "an ignored press does not make it longer");
        eq(true, s.may(3), "the projector was restarted");
    }

    static void make(File dir, String path, long time) throws Exception {
        File f = new File(dir, path);
        f.getParentFile().mkdirs();
        Files.write(f.toPath(), new byte[] {1});
        f.setLastModified(time);
    }
}
