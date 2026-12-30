package ca.grandroid.wiipair;

import android.os.Process;
import android.os.SystemClock;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructPollfd;
import ca.grandroid.wii.Nodes;
import ca.grandroid.wii.Pads;
import java.io.FileDescriptor;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Reads buttons, tilt and the board's corners from the kernel, because Android itself throws tilt away. One thread for everything.
 * The "input" group comes with the platform-only permission DIAGNOSTIC. It opens only what Nodes picks out, and only to read.
 */
final class Inputs implements Runnable {
    interface Out { void state(int[] all); void say(String s); }
    private static final int GAP = 12;                     // send at most this often, in milliseconds: faster than a picture changes
    private static final class Open { Nodes.Node node; FileDescriptor fd; int id; }

    private final Out out;
    private final Pads pads = new Pads();
    private final List<Open> open = new ArrayList<>();
    private volatile boolean running = true, again = true;
    private String trouble = "";
    Inputs(Out o) { out = o; new Thread(this, "wii-inputs").start(); }
    void stop() { running = false; }
    /** Someone new is listening: send what we know even if nothing changes. */
    void again() { again = true; }

    @Override public void run() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_DISPLAY);
        int size = Process.is64Bit() ? 24 : 16;
        byte[] b = new byte[size * 64];
        long looked = 0, sent = 0;
        boolean fresh = false;
        while (running) {
            long now = SystemClock.elapsedRealtime();
            if (looked == 0 || now - looked >= 500) { looked = now; fresh |= look(); }
            if (again) { again = false; fresh = true; }
            if (!running) break;
            if (fresh && now - sent >= GAP) { out.state(pads.pack()); sent = now; fresh = false; }
            int wait = fresh ? (int) Math.max(1, GAP - (now - sent)) : 200;
            StructPollfd[] p = new StructPollfd[open.size()];
            for (int i = 0; i < p.length; i++) { p[i] = new StructPollfd(); p[i].fd = open.get(i).fd; p[i].events = (short) OsConstants.POLLIN; }
            try { if (p.length == 0) Thread.sleep(wait); else Os.poll(p, wait); } catch (InterruptedException | ErrnoException e) { continue; }
            for (int i = p.length - 1; i >= 0; i--) {
                Open o = open.get(i);
                if (p[i].revents == 0) continue;
                int n = -1;
                if ((p[i].revents & OsConstants.POLLIN) != 0) try { n = Os.read(o.fd, b, 0, b.length); }
                    catch (ErrnoException e) { if (e.errno == OsConstants.EAGAIN || e.errno == OsConstants.EINTR) n = 0; } catch (java.io.IOException e) { n = -1; }
                if (n < 0) { close(o); open.remove(i); fresh = true; continue; }
                for (int k = 0; k + size <= n; k += size) { int[] e = Nodes.decode(b, k, size); if (e[0] == 1 || e[0] == 3) { pads.linux(o.id, e[0], e[1], e[2]); fresh = true; } }
            }
        }
        for (Open o : open) close(o);                      // the kernel turns the tilt sensor off when nobody reads it
    }

    /** True if a controller came or went. */
    private boolean look() {
        List<Nodes.Node> now;
        try { now = Nodes.find(text("/proc/bus/input/devices")); } catch (Exception e) { trouble("Cannot list the controllers: " + e); return false; }
        boolean changed = false;
        for (Iterator<Open> i = open.iterator(); i.hasNext(); ) {
            Open o = i.next();
            boolean still = false;
            for (Nodes.Node n : now) still |= n.event.equals(o.node.event) && n.parent.equals(o.node.parent);
            if (!still) { i.remove(); close(o); changed = true; }
        }
        for (Nodes.Node n : now) {
            boolean have = false;
            for (Open o : open) have |= n.event.equals(o.node.event);
            if (have) continue;
            Open o = new Open();
            o.node = n;
            String u = null;
            try { u = text("/sys" + n.parent + "/uevent"); } catch (Exception e) { /* then the running number does */ }
            o.id = Nodes.id(u, n.number);
            try { o.fd = Os.open("/dev/input/" + n.event, OsConstants.O_RDONLY | OsConstants.O_NONBLOCK | OsConstants.O_CLOEXEC, 0); }
            catch (ErrnoException e) { if (e.errno != OsConstants.ENOENT) trouble("Cannot read the controllers: " + e.getMessage()); continue; }
            Pads.Pad p = pads.get(o.id);
            if (p == null || n.board) pads.add(o.id, n.board);
            open.add(o);
            changed = true;
            trouble = "";
        }
        return changed;
    }
    private void close(Open o) {
        try { Os.close(o.fd); } catch (ErrnoException e) { /* already gone */ }
        for (Open x : open) if (x != o && x.id == o.id) return;
        pads.remove(o.id);
    }
    private void trouble(String s) { if (!s.equals(trouble)) out.say(trouble = s); }
    private static String text(String f) throws java.io.IOException { return new String(Files.readAllBytes(Paths.get(f)), StandardCharsets.UTF_8); }
}
