package ca.grandroid.hy300.home;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * The fires there are, then the scenes, and which one is on. Made afresh each time the fireplace opens, so one that
 * would not play gets another chance then. No Android classes, so it is tested on the Mac.
 */
final class Fires {
    private final List<File> files;
    private int at, way = 1;        // way: where the last step went
    private boolean alone;          // the last step was from picture to picture, without a key

    /** last: the key of the one that was on last, see Scenes, or "". If it is gone, the first one. */
    Fires(List<File> all, String last) {
        files = new ArrayList<>(all);
        for (int i = 0; i < files.size(); i++) if (Scenes.key(files.get(i)).equals(last)) at = i;
    }

    int size() { return files.size(); }
    int at() { return at; }
    File now() { return files.get(at); }

    /** The next one (1) or the one before (-1), round in a circle. False if there is no other. */
    boolean step(int way) {
        this.way = way;
        alone = false;
        if (files.size() < 2) return false;
        at = Math.floorMod(at + way, files.size());
        return true;
    }

    /** From a picture to the next picture, past the videos: they would stay. False if there is no other. */
    boolean nextPicture() {
        int to = picture(at + 1);
        if (to < 0 || to == at) return false;
        way = 1;
        alone = true;
        at = to;
        return true;
    }

    /** The first picture from there on, round in a circle, or -1. */
    private int picture(int from) {
        for (int i = 0; i < files.size(); i++) {
            int k = Math.floorMod(from + i, files.size());
            if (Photos.isPhoto(files.get(k).getName())) return k;
        }
        return -1;
    }

    /** This one does not play: it is left out, and if it was its turn the next one in the same direction has it. False if none is left. */
    boolean failed(File f) {
        int i = files.indexOf(f);
        if (i >= 0) {
            boolean mine = i == at;
            files.remove(i);
            if (i < at || i == at && way < 0) at--;
            if (!files.isEmpty()) at = Math.floorMod(at, files.size());
            if (mine && alone && picture(at) >= 0) at = picture(at);
        }
        return !files.isEmpty();
    }
}
