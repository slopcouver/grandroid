package ca.grandroid.lean;

import android.content.Context;
import android.content.SharedPreferences;
import ca.grandroid.wii.Zero;
import java.util.Map;

/** Each remote's own zero, kept between games. */
final class Zeros {
    static void load(Context c, Map<Integer, Zero> to) {
        for (Map.Entry<String, ?> z : c.getSharedPreferences("zero", 0).getAll().entrySet()) try { to.put(Integer.parseInt(z.getKey()), new Zero((String) z.getValue())); } catch (RuntimeException e) { /* learn it again */ }
    }
    static void save(Context c, Map<Integer, Zero> from) {
        SharedPreferences.Editor e = c.getSharedPreferences("zero", 0).edit();
        for (Map.Entry<Integer, Zero> z : from.entrySet()) if ((z.getKey() >> 24) == 1 && z.getValue().save() != null) e.putString("" + z.getKey(), z.getValue().save());      // only numbers that stay the same for a remote
        e.apply();
    }
}
