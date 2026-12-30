package ca.grandroid.hy300.home;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/** Finds video files in folders, and photos if asked. No Android classes, so it is tested on the Mac. */
final class Videos {
    /** The common file types from the built-in player's own list. */
    static final Set<String> TYPES = new HashSet<>(Arrays.asList(
            "mp4", "m4v", "mkv", "mov", "avi", "webm", "mpg", "mpeg", "ts", "m2ts", "vob",
            "wmv", "asf", "flv", "f4v", "3gp", "3g2", "divx", "rm", "rmvb", "tp"));
    static final int MAX_DEPTH = 6, MAX_FOLDERS = 3000, MAX_FILES = 1000;
    /** Most letters of file names handed from one process to the other: Android's limit is about 1 MB. */
    static final int MAX_LETTERS = 150_000;

    static final class Video {
        final File file;
        final long time;
        final boolean usb;
        Video(File file, long time, boolean usb) { this.file = file; this.time = time; this.usb = usb; }
    }

    private final List<Video> found = new ArrayList<>();
    private final Predicate<String> wanted;
    private int folders;

    private Videos(Predicate<String> wanted) { this.wanted = wanted; }

    /** All videos in these folders. A folder that is missing or cannot be read counts as empty. */
    static List<Video> find(List<File> places, boolean usb) { return find(places, usb, Videos::isVideo); }

    /** The same for the files whose name is wanted. Hidden files and folders are never looked at. */
    static List<Video> find(List<File> places, boolean usb, Predicate<String> wanted) {
        Videos v = new Videos(wanted);
        for (File f : places) { v.folders = 0; v.walk(f, 0, usb); }
        return v.found;
    }

    /** Only those whose name is wanted. */
    static List<Video> only(List<Video> all, Predicate<String> wanted) {
        List<Video> v = new ArrayList<>();
        for (Video x : all) if (wanted.test(x.file.getName())) v.add(x);
        return v;
    }

    /** Newest first, not too many. */
    static List<Video> newest(List<Video> all) { return newest(all, MAX_LETTERS); }

    static List<Video> newest(List<Video> all, int maxLetters) {
        List<Video> v = new ArrayList<>(all);
        Collections.sort(v, (a, b) -> {
            int c = Long.compare(b.time, a.time);
            return c != 0 ? c : a.file.getPath().compareToIgnoreCase(b.file.getPath());
        });
        int n = 0, letters = 0;
        while (n < v.size() && n < MAX_FILES && (letters += v.get(n).file.getPath().length()) <= maxLetters) n++;
        return new ArrayList<>(v.subList(0, n));
    }

    private void walk(File dir, int depth, boolean usb) {
        if (depth > MAX_DEPTH || ++folders > MAX_FOLDERS) return;
        File[] list = dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            String n = f.getName();
            if (n.startsWith(".") || n.startsWith("$")) continue;
            if (f.isDirectory()) {
                if (depth == 0 && (n.equals("Android") || n.equals("System Volume Information"))) continue;
                walk(f, depth + 1, usb);
            } else if (wanted.test(n) && f.length() > 0) {
                found.add(new Video(f, f.lastModified(), usb));
            }
        }
    }

    static boolean isVideo(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 && TYPES.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    /** File name as people read it: no ending, no underscores. */
    static String title(String name) {
        int dot = name.lastIndexOf('.');
        String t = (dot > 0 ? name.substring(0, dot) : name).replace('_', ' ').trim();
        return t.isEmpty() ? name : t;
    }

    static String mime(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.endsWith(".mp4") || n.endsWith(".m4v") ? "video/mp4" : "video/*";
    }
}
