package ca.grandroid.wii;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Buttons that have just gone down. One already held when its controller first shows up doesn't count: that press only woke the controller. */
public final class Press {
    private final Map<Integer, Integer> was = new HashMap<>();
    public List<String> look(List<Pads.Pad> all) {
        List<String> now = new ArrayList<>();
        Map<Integer, Integer> is = new HashMap<>();
        for (Pads.Pad p : all) {
            int k = p.keys, old = was.containsKey(p.id) ? was.get(p.id) : k;
            for (int i = 0; i < Pads.KEYS.length; i++) if ((k & ~old) >> i == 0) break; else if (((k & ~old) >> i & 1) == 1) now.add(Pads.KEYS[i]);
            is.put(p.id, k);
        }
        was.clear();
        was.putAll(is);
        return now;
    }
}
