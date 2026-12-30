package ca.grandroid.wii;

import java.util.HashMap;
import java.util.Map;

/** One press counts once: after it, the same button is ignored for half a second, so a shaky finger doesn't press twice. */
public final class Once {
    public static final long REST = 500;
    private final Map<String, Long> last = new HashMap<>();
    public synchronized boolean counts(String key, long now) {
        Long l = last.get(key);
        if (l != null && now - l < REST && now >= l) return false;
        last.put(key, now);
        return true;
    }
}
