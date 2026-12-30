package ca.grandroid.sharing;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.LongSupplier;

/** The phones that may send, and the six numbers that add one. No Android classes. */
final class Phones {
    static final long CODE = 5 * 60_000, LOCK = 15 * 60_000, NOTE_USE = 10 * 60_000;
    static final int TRIES = 5, NAME = 20;

    static final class Phone {
        String id, name, device, hash;
        long used;
    }

    /** The numbers on show, or a lock. */
    static final class Code {
        final String digits;    // null: locked
        final long left;        // milliseconds
        Code(String digits, long left) { this.digits = digits; this.left = left; }
    }

    private final File file;
    private final LongSupplier clock, ticks;    // the time of day; and one that only goes forward
    private final SecureRandom random = new SecureRandom();
    private final List<Phone> phones = new ArrayList<>();
    private final List<Runnable> watchers = new CopyOnWriteArrayList<>();
    private String digits;
    private long until, locked = Long.MIN_VALUE;
    private int wrong;

    Phones(File own, LongSupplier clock, LongSupplier ticks) {
        file = new File(own, "phones.json");
        this.clock = clock;
        this.ticks = ticks;
        try {
            for (Object o : (List<?>) Json.object(Safe.read(file)).get("phones")) {
                Map<?, ?> m = (Map<?, ?>) o;
                Phone p = new Phone();
                p.id = (String) m.get("id"); p.name = (String) m.get("name"); p.device = (String) m.get("device");
                p.hash = (String) m.get("hash"); p.used = (Long) m.get("used");
                phones.add(p);
            }
        } catch (IOException | RuntimeException e) {
            // None yet, or not readable: the phones are connected again with numbers.
        }
    }

    /** Called after a phone came or went. */
    void watch(Runnable r) { watchers.add(r); }
    void unwatch(Runnable r) { watchers.remove(r); }

    synchronized List<Phone> all() { return new ArrayList<>(phones); }

    // ------------------------------------------------------------ the numbers

    /** The numbers that work now, new ones if there are none, or the lock. */
    synchronized Code code() {
        long now = ticks.getAsLong();
        if (now < locked) return new Code(null, locked - now);
        if (digits == null || now >= until) {
            digits = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
            until = now + CODE;
            wrong = 0;
        }
        return new Code(digits, until - now);
    }

    /** From someone who may: ends a lock, and makes new numbers. */
    synchronized Code fresh() {
        locked = Long.MIN_VALUE;
        digits = null;
        return code();
    }

    /** Adds a phone. Returns its key, which is kept nowhere here, and its id. */
    Map<String, Object> pair(String typed, String name, String device) throws Refused, IOException {
        Map<String, Object> answer;
        synchronized (this) {
            long now = ticks.getAsLong();
            if (now < locked) throw locked(now);
            if (digits == null || now >= until) { digits = null; throw new Refused(403, "code", "left", 0); }
            if (!same(typed, digits)) {
                if (++wrong >= TRIES) {
                    digits = null;
                    locked = now + LOCK;
                    throw locked(now);
                }
                throw new Refused(403, "code", "left", TRIES - wrong);
            }
            byte[] b = new byte[32];
            random.nextBytes(b);
            String key = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
            Phone p = new Phone();
            p.id = String.format("%08x", random.nextInt());
            p.name = name;
            p.device = device;
            p.hash = hash(key);
            p.used = clock.getAsLong();
            phones.add(p);
            try { save(); } catch (IOException e) { phones.remove(p); throw e; }
            digits = null;
            answer = Json.map("key", key, "id", p.id);
        }
        tell();
        return answer;
    }

    private Refused locked(long now) { return new Refused(429, "locked", "seconds", (locked - now + 999) / 1000); }

    // ------------------------------------------------------------ the phones

    /** Whose key this is, or null. */
    synchronized Phone who(String key) {
        if (key == null || key.length() != 43) return null;
        String h = hash(key);
        Phone found = null;
        for (Phone p : phones) if (same(h, p.hash)) found = p;
        long now = clock.getAsLong();
        if (found != null && Math.abs(now - found.used) > NOTE_USE) {
            found.used = now;
            try { save(); } catch (IOException e) { }     // only for the list on the phone
        }
        return found;
    }

    synchronized void rename(String id, String name) throws IOException {
        for (Phone p : phones) if (p.id.equals(id)) p.name = name;
        save();
    }

    void remove(String id) throws IOException {
        synchronized (this) {
            if (!phones.removeIf(p -> p.id.equals(id))) return;
            save();
        }
        tell();
    }

    private void tell() { for (Runnable r : watchers) r.run(); }

    private void save() throws IOException {
        List<Object> l = new ArrayList<>();
        for (Phone p : phones) l.add(Json.map("id", p.id, "name", p.name, "device", p.device, "hash", p.hash, "used", p.used));
        Safe.write(file, Json.write(Json.map("phones", l)));
    }

    private static boolean same(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    private static String hash(String key) {
        try {
            StringBuilder s = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8))) s.append(String.format("%02x", b));
            return s.toString();
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
