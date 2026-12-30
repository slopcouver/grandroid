package ca.grandroid.hy300.home;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** The scenes that come after the fires: videos and pictures in Movies/Scenes. No Android classes, so it is tested on the Mac. */
final class Scenes {
    static final String FOLDER = "Scenes";
    /** How long each picture stays before the next one comes by itself, in milliseconds. */
    static final long TIME = 45_000;

    private Scenes() { }

    /** Those that can be read, by name as the fires. Hidden ones and other files are left out, and folders in it. */
    static List<File> all(File movies) {
        List<File> l = new ArrayList<>();
        File[] files = new File(movies, FOLDER).listFiles();
        if (files != null) for (File f : files) {
            String n = f.getName();
            if (!n.startsWith(".") && (Videos.isVideo(n) || Photos.isPhoto(n)) && Fire.canPlay(f)) l.add(f);
        }
        l.sort((a, b) -> Fire.byName(a.getName(), b.getName()));
        return l;
    }

    static boolean is(File f) { return f.getParentFile() != null && f.getParentFile().getName().equalsIgnoreCase(FOLDER); }

    /** Somewhere in that folder: then it is not in My photos and videos. */
    static boolean inside(File f, File movies) {
        for (File d = f.getParentFile(); d != null; d = d.getParentFile())
            if (d.getName().equalsIgnoreCase(FOLDER) && movies.equals(d.getParentFile())) return true;
        return false;
    }

    /** What is remembered of the last one. A scene may have the same name as a fire. */
    static String key(File f) { return is(f) ? FOLDER + "/" + f.getName() : f.getName(); }

    /** "12 Sunflowers.jpg" is "Sunflowers". A name that is only a number stays. */
    static String name(File f) {
        String t = Videos.title(f.getName()), s = t.replaceFirst("^[0-9]+(\\s*[.)\\-\u2013]+\\s*|\\s+)", "").trim();
        return s.isEmpty() ? t : s;
    }
}
