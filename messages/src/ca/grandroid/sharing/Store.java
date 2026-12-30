package ca.grandroid.sharing;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.LongSupplier;
import java.util.function.UnaryOperator;

/**
 * The messages and their files. No Android classes, so the very same code is tested on the Mac.
 *
 * Kept in the app's own folder: messages/ID.json for each message, sending/ID.json for each one that is
 * still arriving, stills/ID.jpg, and small pictures that can be made again. The photos, videos and songs are in
 * the shared folders, named .part until they are whole.
 *
 * What is in memory is always right and never waits for the disk. One thread writes the message files, in order.
 */
final class Store {
    /** This much stays free, always. A message that would go below it is refused before it is sent. */
    static final long FREE = 700_000_000L;
    /** Something else filled the projector meanwhile: here even a message under way stops. */
    static final long STOP = 300_000_000L;
    static final long HALF = 24 * 3_600_000L;
    static final int PHOTOS = 10, NOTE = 200, PIECE = 4 * 1024 * 1024, SMALL = 360;
    static final long PHOTO_MOST = 12_000_000;

    /** Makes a small JPEG of a JPEG, no side longer than most. False if it cannot be read. */
    interface Shrink { boolean small(File from, File to, int most) throws IOException; }

    /** One file of a message that is arriving. */
    private static final class Part {
        final String what;      // Kinds.PHOTO, Message.VIDEO or Message.SONG
        final File base;        // without its ending
        final long size;
        volatile long have;
        Object writer;          // the connection that may write; an older one stops
        File whole;             // when it has its real name
        Part(String what, File base, long size) { this.what = what; this.base = base; this.size = size; }
        File part() { return new File(base.getPath() + ".part"); }
    }

    private static final class Sending {
        String id, phone, from, note, name, video, kind;
        long made, sentAt, seconds;
        boolean still, over;
        final List<Part> parts = new ArrayList<>();
    }

    private final File messages, sending, stills, smalls, shared;
    private final LongSupplier free, clock;
    private final Shrink shrink;
    private final List<Runnable> watchers = new CopyOnWriteArrayList<>();
    private final ExecutorService disk = Executors.newSingleThreadExecutor(r -> daemon(r, "messages-disk"));
    private final Map<String, Sending> arriving = new HashMap<>();
    private volatile List<Message> all = Collections.emptyList();     // newest first; a new list for each change
    private long seq;

    /** own: the app's own folder. shared: /sdcard. free: bytes left there. */
    Store(File own, File shared, LongSupplier free, LongSupplier clock, Shrink shrink) {
        this.shared = shared;
        this.free = free;
        this.clock = clock;
        this.shrink = shrink;
        messages = folder(own, "messages");
        sending = folder(own, "sending");
        stills = folder(own, "stills");
        smalls = folder(own, "small");
        load();
    }

    static Thread daemon(Runnable r, String name) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        return t;
    }

    private static File folder(File in, String name) {
        File f = new File(in, name);
        f.mkdirs();
        return f;
    }

    // ------------------------------------------------------------ where files go

    private File photoFolder() { return new File(shared, "Pictures/Family"); }
    private File songFolder() { return new File(shared, "Music/Family"); }

    /**
     * USB STICK, LATER: this is the only place that decides where a video goes. When a stick is in, return a
     * folder on it. Each message keeps the whole path of its video, so older ones are still found. room() then
     * has to ask the stick, not the projector, for a message with a video.
     */
    File videoFolder() { return new File(shared, "Movies/Family"); }

    // ------------------------------------------------------------ reading

    void watch(Runnable r) { watchers.add(r); }
    void unwatch(Runnable r) { watchers.remove(r); }
    private void changed() { for (Runnable r : watchers) r.run(); }

    /** Newest first. The list never changes; a later call gives another one. */
    List<Message> all() { return all; }

    Message get(String id) {
        for (Message m : all) if (m.id.equals(id)) return m;
        return null;
    }

    int unread() {
        int n = 0;
        for (Message m : all) if (!m.seen) n++;
        return n;
    }

    long now() { return clock.getAsLong(); }

    /** A small picture of this message, made when it is first asked for; null if there is none. */
    File small(Message m, int n) throws IOException {
        List<File> p = m.pictures();
        if (n < 0 || n >= p.size() || !p.get(n).isFile()) return null;
        File f = new File(smalls, m.id + "-" + n + ".jpg");
        synchronized (smalls) {
            if (f.isFile()) return f;
            File t = new File(f.getPath() + ".new");
            if (!shrink.small(p.get(n), t, SMALL)) { t.delete(); return null; }
            Safe.move(t, f);
        }
        if (get(m.id) == null) f.delete();      // removed meanwhile
        return f;
    }

    private void load() {
        List<Message> l = new ArrayList<>();
        for (File f : list(messages)) {
            if (!f.getName().endsWith(".json")) { f.delete(); continue; }
            try { l.add(Message.of(Json.object(Safe.read(f)))); } catch (IOException | RuntimeException e) { }   // one that is broken is left out
        }
        l.sort((a, b) -> Long.compare(b.seq, a.seq));
        all = l;
        seq = l.isEmpty() ? 0 : l.get(0).seq;
        for (File f : list(sending)) {
            try {
                if (!f.getName().endsWith(".json")) throw new IOException();
                Sending s = sending(Json.object(Safe.read(f)));
                if (get(s.id) != null) throw new IOException();     // it was finished just before the power went
                for (Part p : s.parts) found(p);
                arriving.put(s.id, s);
            } catch (IOException | RuntimeException e) { f.delete(); }
        }
        tidy();
    }

    private static File[] list(File dir) {
        File[] f = dir.listFiles();
        return f == null ? new File[0] : f;
    }

    /** How much of this one is here. After a power cut a file can have its length, but zeros at its end: what write()
     *  had not yet put on the disk for certain, at most one piece, is sent again. */
    private static void found(Part p) {
        p.have = Math.max(0, Math.min(p.size, p.part().length()) - PIECE);
        for (String e : new String[] {".jpg", ".mp4", ".mov", ".m4v", ".m4a", ".mp3", ".aac", ".wav"}) {
            File w = new File(p.base.getPath() + e);
            if (w.isFile() && w.length() == p.size) { p.whole = w; p.have = p.size; }
        }
    }

    /** Half-sent messages go after a day, and pieces that belong to nothing. Nothing else ever goes by itself.
     *  After a power cut the clock can be years behind until the network sets it: then nothing is old. */
    void tidy() {
        long now = clock.getAsLong();
        List<Sending> old = new ArrayList<>();
        List<File> pieces = new ArrayList<>();
        for (File dir : new File[] {photoFolder(), songFolder(), videoFolder(), stills})
            for (File f : list(dir)) if (f.getName().matches("message-.*\\.part")) pieces.add(f);
        synchronized (this) {
            for (Sending s : arriving.values()) if (now - Math.max(s.made, s.sentAt) > HALF) old.add(s);
            for (Sending s : old) arriving.remove(s.id);
            List<File> used = new ArrayList<>();
            for (Sending s : arriving.values()) for (Part p : s.parts) used.add(p.part());
            for (Sending s : old) for (Part p : s.parts) used.add(p.part());    // drop() does those
            for (File f : pieces) if (!used.contains(f)) f.delete();
        }
        for (Sending s : old) drop(s);
    }

    // ------------------------------------------------------------ what the viewer does

    void see(String id) { change(id, m -> m.seen ? null : seen(m)); }

    /** Its song or video was begun. That it was seen is all a phone is told. */
    void played(String id) {
        change(id, m -> {
            if (m.played) return null;
            Message n = seen(m);
            n.played = true;
            return n;
        });
    }

    void thumb(String id) {
        change(id, m -> {
            if (m.thumb) return null;
            Message n = seen(m);
            n.thumb = true;
            n.thumbAt = known(m);
            return n;
        });
    }

    private Message seen(Message m) {
        Message n = m.copy();
        if (!n.seen) { n.seen = true; n.seenAt = known(m); }
        return n;
    }

    /** The time, or 0 if this projector's clock cannot be right. */
    private long known(Message m) {
        long now = clock.getAsLong();
        return now < m.sentAt - Words.CLOCKS ? 0 : now;
    }

    private void change(String id, UnaryOperator<Message> how) {
        synchronized (this) {
            List<Message> l = new ArrayList<>(all);
            boolean done = false;
            for (int i = 0; i < l.size(); i++) if (l.get(i).id.equals(id)) {
                Message n = how.apply(l.get(i));
                if (n == null) return;
                l.set(i, n);
                done = true;
            }
            if (!done) return;
            all = l;
            disk.execute(() -> {
                Message now = get(id);
                if (now != null) try { Safe.write(new File(messages, id + ".json"), Json.write(now.kept())); } catch (IOException e) { }
            });
        }
        changed();
    }

    // ------------------------------------------------------------ what a phone does

    /** Bytes that may still be sent. */
    long room() { return room(free.getAsLong()); }

    private synchronized long room(long left) {
        long r = left - FREE;
        for (Sending s : arriving.values()) for (Part p : s.parts) r -= p.size - p.have;
        return Math.max(0, r);
    }

    /** Begins a message, or tells how far it is. The screen's thread needs our lock: nothing here holds it while it waits for the disk. */
    Map<String, Object> begin(Phones.Phone who, Map<String, Object> in) throws Refused, IOException {
        Sending s = read(who, in);
        long left = free.getAsLong();
        synchronized (this) {
            Message there = get(s.id);
            if (there != null) {
                List<Object> parts = new ArrayList<>();
                for (Part p : s.parts) parts.add(Json.map("n", parts.size(), "size", p.size, "have", p.size));
                return Json.map("id", s.id, "parts", parts);
            }
            Sending was = arriving.get(s.id);
            if (was != null) return answer(was);
            long need = 0, room = room(left);
            for (Part p : s.parts) need += p.size;
            if (need > room) throw new Refused(507, "room", "need", need, "room", room);
            arriving.put(s.id, s);
        }
        File f = new File(sending, s.id + ".json");
        synchronized (s) {
            try {
                for (Part p : s.parts) if (!p.base.getParentFile().isDirectory() && !p.base.getParentFile().mkdirs()) throw new IOException("no folder");
                Safe.write(f, Json.write(kept(s)));
            } catch (IOException e) {
                synchronized (this) { arriving.remove(s.id, s); }
                drop(s);
                throw e;
            }
            boolean on;
            synchronized (this) { on = arriving.get(s.id) == s; }
            if (!on) f.delete();        // removed, or even finished, meanwhile
        }
        return answer(s);
    }

    private static Map<String, Object> answer(Sending s) {
        List<Object> parts = new ArrayList<>();
        for (Part p : s.parts) parts.add(Json.map("n", parts.size(), "size", p.size, "have", p.have));
        return Json.map("id", s.id, "parts", parts);
    }

    static boolean isId(String s) { return s.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"); }

    /** What the phone wants to send. Nothing in it is believed. */
    private Sending read(Phones.Phone who, Map<String, Object> in) throws Refused {
        try {
            Sending s = new Sending();
            s.id = (String) in.get("id");
            if (!isId(s.id)) throw new IllegalArgumentException();
            s.phone = who.id;
            s.from = who.name;
            s.made = clock.getAsLong();
            s.sentAt = Math.max(0, (Long) in.get("sentAt"));
            String note = in.get("note") == null ? "" : (String) in.get("note");
            if (Words.letters(note.trim()) > NOTE) throw new Refused(400, "note");
            s.note = Words.clean(note, NOTE, true);
            List<?> photos = in.get("photos") == null ? Collections.emptyList() : (List<?>) in.get("photos");
            if (photos.size() > PHOTOS) throw new Refused(400, "photos");
            for (Object size : photos) s.parts.add(new Part(Kinds.PHOTO, new File(photoFolder(), "message-" + s.id + "-" + (s.parts.size() + 1)), size(size, PHOTO_MOST)));
            Map<?, ?> play = (Map<?, ?>) in.get("play");
            if (play != null) {
                s.kind = (String) play.get("kind");
                s.seconds = play.get("seconds") == null ? 0 : Math.max(0, Math.min(1_000_000, ((Number) play.get("seconds")).longValue()));
                s.name = play.get("name") == null ? "" : Words.clean((String) play.get("name"), 60, false);
                if (s.kind.equals(Message.VIDEO)) {
                    if (!photos.isEmpty()) throw new Refused(400, "photos");
                    if (play.get("still") != null) {
                        s.still = true;
                        s.parts.add(new Part(Kinds.PHOTO, new File(stills, "message-" + s.id), size(play.get("still"), PHOTO_MOST)));
                    }
                    s.parts.add(new Part(Message.VIDEO, new File(videoFolder(), "message-" + s.id), size(play.get("size"), Long.MAX_VALUE)));
                } else if (s.kind.equals(Message.SONG)) {
                    s.parts.add(new Part(Message.SONG, new File(songFolder(), "message-" + s.id), size(play.get("size"), Long.MAX_VALUE)));
                } else if (s.kind.equals(Message.YOUTUBE)) {
                    s.video = Words.youtube((String) play.get("url"));
                    if (s.video == null) throw new Refused(400, "link");
                } else throw new IllegalArgumentException();
            }
            if (s.note.isEmpty() && s.parts.isEmpty() && play == null) throw new Refused(400, "empty");
            return s;
        } catch (ClassCastException | NullPointerException | IllegalArgumentException e) {
            throw new Refused(400, "bad");
        }
    }

    private static long size(Object o, long most) throws Refused {
        long n = (Long) o;
        if (n <= 0 || n > 1_000_000_000_000L) throw new IllegalArgumentException();
        if (n > most) throw new Refused(413, "large");
        return n;
    }

    /** Writes this many bytes of a part, from "at" on. What arrived before a connection broke is kept. */
    long write(String id, int n, long at, InputStream in, long length) throws Refused, IOException {
        Sending s;
        synchronized (this) { s = arriving.get(id); }
        if (s == null || n < 0 || n >= s.parts.size()) throw new Refused(404, "none");
        Part p = s.parts.get(n);
        if (length > PIECE) throw new Refused(413, "large");
        if (at < 0 || length <= 0 || at + length > p.size) throw new Refused(400, "size");
        if (free.getAsLong() - length < STOP) throw new Refused(507, "room", "need", p.size - at, "room", 0);
        Object me = new Object();
        try (RandomAccessFile f = open(s, p, at, me)) {
            byte[] b = new byte[64 * 1024];
            while (length > 0) {
                int got;
                try {
                    got = in.read(b, 0, (int) Math.min(b.length, length));
                    if (got < 0) throw new Server.Gone();
                } catch (IOException e) { f.getFD().sync(); throw e; }
                synchronized (p) {
                    if (s.over) throw new Refused(404, "none");
                    if (p.writer != me) throw new Refused(409, "at", "have", p.have);     // the phone came back on another connection
                    try { f.write(b, 0, got); } catch (IOException e) { throw new Refused(507, "room", "need", p.size - p.have, "room", 0); }
                    p.have += got;
                }
                length -= got;
            }
            f.getFD().sync();
        }
        synchronized (p) { return p.have; }
    }

    private RandomAccessFile open(Sending s, Part p, long at, Object me) throws Refused, IOException {
        synchronized (p) {
            if (s.over) throw new Refused(404, "none");
            if (at != p.have || p.whole != null) throw new Refused(409, "at", "have", p.have);
            p.writer = me;
            RandomAccessFile f = new RandomAccessFile(p.part(), "rw");
            try { f.setLength(at); f.seek(at); } catch (IOException e) { f.close(); throw e; }
            return f;
        }
    }

    /** Everything is here: the message is on show from now on. */
    Message done(String id) throws Refused, IOException {
        Sending s;
        synchronized (this) {
            Message m = get(id);
            if (m != null) return m;
            s = arriving.get(id);
        }
        if (s == null) throw new Refused(404, "none");
        Message m;
        synchronized (s) {                                          // the phone may ask twice at once
            m = get(id);
            if (m != null) return m;
            if (s.over) throw new Refused(404, "none");
            List<String> endings = new ArrayList<>();
            for (Part p : s.parts) synchronized (p) {
                if (p.have < p.size) throw new Refused(409, "parts");
                String e = p.whole != null ? "" : Kinds.ending(p.what, p.part());
                if (e == null) throw new Refused(415, "kind");
                endings.add(e);
            }
            for (int i = 0; i < s.parts.size(); i++) {
                Part p = s.parts.get(i);
                synchronized (p) {
                    if (p.whole != null) continue;
                    File w = new File(p.base.getPath() + endings.get(i));
                    Safe.move(p.part(), w);
                    p.whole = w;
                }
            }
            m = message(s);
            synchronized (this) {
                if (arriving.get(id) != s) throw new Refused(404, "none");      // removed meanwhile; drop() takes the files
                m.seq = ++seq;
            }
            Safe.write(new File(messages, id + ".json"), Json.write(m.kept()));
            synchronized (this) {
                if (arriving.remove(id) == null) {                  // removed while it was written
                    new File(messages, id + ".json").delete();
                    throw new Refused(404, "none");
                }
                List<Message> l = new ArrayList<>(all);
                int at = 0;
                while (at < l.size() && l.get(at).seq > m.seq) at++;
                l.add(at, m);
                all = l;
            }
            new File(sending, id + ".json").delete();
        }
        changed();
        return m;
    }

    private static Message message(Sending s) {
        Message m = new Message();
        m.id = s.id;
        m.from = s.from;
        m.note = s.note;
        m.sentAt = s.sentAt;
        m.photos = new ArrayList<>();
        if (s.kind != null) {
            m.play = new Message.Play();
            m.play.kind = s.kind;
            m.play.name = s.name;
            m.play.video = s.video;
            m.play.seconds = s.seconds;
        }
        for (Part p : s.parts) {
            if (!p.what.equals(Kinds.PHOTO)) m.play.file = p.whole;
            else if (s.still) m.play.still = p.whole;
            else m.photos.add(p.whole);
        }
        return m;
    }

    /** Takes away a message with its files, or one that is still arriving. Nothing happens if there is none. */
    void remove(String id) throws IOException {
        Message m;
        Sending s;
        synchronized (this) {
            m = get(id);
            s = arriving.remove(id);
            if (m != null) {
                List<Message> l = new ArrayList<>(all);
                l.remove(m);
                all = l;
            }
        }
        if (s != null) drop(s);
        if (m == null) return;
        changed();
        Future<?> f = disk.submit(() -> {
            new File(messages, id + ".json").delete();
            for (File p : m.photos) p.delete();
            if (m.play != null && m.play.file != null) m.play.file.delete();
            if (m.play != null && m.play.still != null) m.play.still.delete();
            synchronized (smalls) { for (int i = 0; i < PHOTOS; i++) new File(smalls, id + "-" + i + ".jpg").delete(); }
        });
        try { f.get(); } catch (InterruptedException | ExecutionException e) { throw new IOException(e); }
    }

    /** What this phone has not finished sending. */
    void forget(String phone) {
        List<Sending> l = new ArrayList<>();
        synchronized (this) {
            for (Sending s : arriving.values()) if (s.phone.equals(phone)) l.add(s);
            for (Sending s : l) arriving.remove(s.id);
        }
        for (Sending s : l) drop(s);
    }

    private void drop(Sending s) {
        synchronized (s) {
            s.over = true;
            for (Part p : s.parts) synchronized (p) {
                p.writer = null;
                p.part().delete();
                if (p.whole != null) p.whole.delete();
            }
            new File(sending, s.id + ".json").delete();
        }
    }

    // ------------------------------------------------------------ our own file for one that is arriving

    private static Map<String, Object> kept(Sending s) {
        List<Object> parts = new ArrayList<>();
        for (Part p : s.parts) parts.add(Json.map("what", p.what, "base", p.base.getPath(), "size", p.size));
        return Json.map("id", s.id, "phone", s.phone, "from", s.from, "note", s.note, "name", s.name, "video", s.video, "kind", s.kind,
                "made", s.made, "sentAt", s.sentAt, "seconds", s.seconds, "still", s.still, "parts", parts);
    }

    private static Sending sending(Map<String, Object> j) {
        Sending s = new Sending();
        s.id = (String) j.get("id"); s.phone = (String) j.get("phone"); s.from = (String) j.get("from"); s.note = (String) j.get("note");
        s.name = (String) j.get("name"); s.video = (String) j.get("video"); s.kind = (String) j.get("kind");
        s.made = (Long) j.get("made"); s.sentAt = (Long) j.get("sentAt"); s.seconds = (Long) j.get("seconds"); s.still = (Boolean) j.get("still");
        for (Object o : (List<?>) j.get("parts")) {
            Map<?, ?> p = (Map<?, ?>) o;
            s.parts.add(new Part((String) p.get("what"), new File((String) p.get("base")), (Long) p.get("size")));
        }
        return s;
    }

    /** For the checks: waits until everything is on the disk. */
    void settle() { try { disk.submit(() -> { }).get(); } catch (InterruptedException | ExecutionException e) { throw new IllegalStateException(e); } }
}
