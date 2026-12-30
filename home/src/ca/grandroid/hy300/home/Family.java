package ca.grandroid.hy300.home;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;

/** The family's photos and videos, and which are new. No Android classes, so it is tested on the Mac. */
final class Family {
    /** On the screen this long: seen. */
    static final long SEEN = 1_000;
    /** A file nobody has written to for this long is whole. */
    static final long STILL = 10_000;

    /** What is in the folder. */
    static final class Found {
        /** Whole files only, newest first. */
        final List<Videos.Video> all = new ArrayList<>();
        /** What each is remembered by: its name and size, so another picture under an old name is new. */
        final Map<File, String> names = new HashMap<>();
        /** Some are not whole yet. */
        boolean waiting;
    }

    private final Map<File, long[]> before = new HashMap<>();   // size, date, and since when they are like this

    /** Takes a moment. wall: the time of day. now: since the projector's start. A name ending in .part is neither a photo nor a video. */
    synchronized Found find(File dir, long wall, long now) {
        Found f = new Found();
        List<Videos.Video> whole = new ArrayList<>();
        Set<File> there = new HashSet<>();
        for (Videos.Video v : Videos.find(List.of(dir), false, n -> Videos.isVideo(n) || Photos.isPhoto(n))) {
            there.add(v.file);
            if (whole(v.file, wall, now)) whole.add(v); else f.waiting = true;
        }
        before.keySet().retainAll(there);
        f.all.addAll(Videos.newest(whole));
        int cut = dir.getPath().length() + 1;
        for (Videos.Video v : f.all) f.names.put(v.file, v.file.getPath().substring(cut) + "|" + v.file.length());
        return f;
    }

    /**
     * Not being copied any more. Its date says when it was last written to, but the projector's
     * clock may have been set meanwhile, so it is also enough if the file has not changed for a while.
     */
    synchronized boolean whole(File f, long wall, long now) {
        long size = f.length(), date = f.lastModified();
        long[] was = before.get(f);
        if (was == null || was[0] != size || was[1] != date || now < was[2]) before.put(f, was = new long[] {size, date, now});
        return size > 0 && (wall - date >= STILL || now - was[2] >= STILL);
    }

    static boolean inside(File f, File dir) { return f.getPath().startsWith(dir.getPath() + File.separator); }

    /** The ones not seen yet, newest first. bad: those that did not open; they are not announced. */
    static List<File> fresh(Found f, Collection<String> seen, Collection<File> bad) {
        List<File> l = new ArrayList<>();
        for (Videos.Video v : f.all) if (!seen.contains(f.names.get(v.file)) && !bad.contains(v.file)) l.add(v.file);
        return l;
    }

    /** With this one seen too, and without those that are gone. */
    static Set<String> seen(Found f, Collection<String> seen, String name) {
        Set<String> s = new HashSet<>(seen);
        s.retainAll(f.names.values());
        s.add(name);
        return s;
    }

    /** For the photo frame: the new ones first, the newest of them at the very beginning; then the rest as it is. */
    static List<Videos.Video> first(List<File> fresh, List<Videos.Video> all) {
        List<Videos.Video> l = new ArrayList<>();
        for (File f : fresh) for (Videos.Video v : all) if (v.file.equals(f)) l.add(v);
        for (Videos.Video v : all) if (!fresh.contains(v.file)) l.add(v);
        return l;
    }

    /** The first one that opens, from "from" on in that direction (1 is older), or -1. It ends at the newest and at the oldest. */
    static int firstThatOpens(int from, int way, int n, IntPredicate opens) {
        for (int at = from; at >= 0 && at < n; at += way) if (opens.test(at)) return at;
        return -1;
    }
}
