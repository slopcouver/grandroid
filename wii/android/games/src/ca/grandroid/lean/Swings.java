package ca.grandroid.lean;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The last 20 swings, to set the numbers from real play: when, how it moved, and the speed it got. No names. In the app's own private folder;
 * with any of our pages open, "adb shell dumpsys activity ca.grandroid.lean" prints it.
 */
final class Swings {
    private static final int MOST = 20;
    static synchronized void keep(File f, String line) throws IOException {
        List<String> l = f.exists() ? new ArrayList<>(Files.readAllLines(f.toPath())) : new ArrayList<>();
        l.add(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date()) + " " + line);
        Files.write(f.toPath(), l.subList(Math.max(0, l.size() - MOST), l.size()));
    }
    static synchronized void print(File f, PrintWriter to) {
        try { if (f.exists()) for (String s : Files.readAllLines(f.toPath())) to.println("swing " + s); else to.println("no swings yet"); } catch (IOException e) { to.println("swings: " + e); }
    }
}
