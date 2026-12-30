package ca.grandroid.wii;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Which controllers have been on for ten minutes without a button pressed. Each is counted by itself. Plain Java, checked on the Mac. */
public final class Rest {
    /** If one did not go off, ask again after this long. */
    public static final long AGAIN = 60000;
    private final long limit;
    private final Map<String, Long> last = new HashMap<>();
    public Rest(long limit) { this.limit = limit; }

    /** Someone pressed a button on this one. */
    public void touch(String address, long now) { if (last.containsKey(address)) last.put(address, now); }

    /** Those to switch off now. here: every controller that is on. A new one starts at nothing; while a game is open they all do. */
    public List<String> due(Collection<String> here, boolean playing, long now) {
        List<String> off = new ArrayList<>();
        last.keySet().retainAll(here);
        for (String a : here) {
            Long l = last.get(a);
            if (l == null || playing) last.put(a, now);
            else if (now - l >= limit) { off.add(a); last.put(a, now - limit + AGAIN); }
        }
        return off;
    }
    /** Seconds until this one goes off, for the notes. */
    public long left(String address, long now) { Long l = last.get(address); return l == null ? -1 : Math.max(0, (limit - now + l) / 1000); }
}
