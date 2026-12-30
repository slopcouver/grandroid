package ca.grandroid.lean;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Who we are, who the other home is, and the secret both share. Put on each projector by hand; never in the app, the source or git:
 *   me = Projector Maple | 100.x.x.x
 *   other = Projector Birch | 100.y.y.y
 *   secret = 64 letters and digits (0-9, a-f), the same on both
 */
final class Home {
    static final int PORT = 47160;
    final String name, other; final byte[] address, otherAddress, secret;
    Home(String name, byte[] address, String other, byte[] otherAddress, byte[] secret) { this.name = name; this.address = address; this.other = other; this.otherAddress = otherAddress; this.secret = secret; }

    /**
     * Looks where the file may have been put by hand, checks it, and keeps a copy in the app's own private folder. A wrong or unreadable one is
     * said in the log, and what was set up before still counts. The log never holds the secret.
     */
    static Home find(File own, Consumer<String> log, File... put) {
        for (File f : put) {
            try {
                byte[] b = bytes(f);
                parse(new String(b, "UTF-8"));
                Files.write(own.toPath(), b);
                log.accept("two homes: copied" + (f.delete() ? "" : ", please remove the outer file " + f));
            } catch (NoSuchFileException e) { /* nothing there, which is usual */ } catch (IOException | RuntimeException e) { log.accept("two homes: cannot use " + f + " (" + e + ")"); }
        }
        try {
            Home h = parse(new String(bytes(own), "UTF-8"));
            log.accept("two homes: this is " + h.name + ", the other is " + h.other);
            return h;
        } catch (NoSuchFileException e) { /* one home */ } catch (IOException | RuntimeException e) { log.accept("two homes: not set up (" + e + ")"); }
        return null;
    }
    private static byte[] bytes(File f) throws IOException {
        if (f.length() > 2000) throw new IOException("too long");
        return Files.readAllBytes(f.toPath());
    }
    static Home parse(String s) throws IOException {
        Map<String, String> m = new HashMap<>();
        for (String l : s.split("\n")) { int i = l.indexOf('='); if (i > 0 && !l.trim().startsWith("#")) m.put(l.substring(0, i).trim(), l.substring(i + 1).trim()); }
        String[] me = part(m, "me"), other = part(m, "other");
        String k = m.getOrDefault("secret", "");
        if (!k.matches("[0-9a-fA-F]{64}")) throw new IOException("secret must be 64 letters and digits, 0-9 and a-f");
        byte[] secret = new byte[32];
        for (int i = 0; i < 32; i++) secret[i] = (byte) Integer.parseInt(k.substring(i * 2, i * 2 + 2), 16);
        byte[] a = address(me[1]), b = address(other[1]);
        if (java.util.Arrays.equals(a, b)) throw new IOException("both addresses are the same");
        return new Home(me[0], a, other[0], b, secret);
    }
    private static String[] part(Map<String, String> m, String k) throws IOException {
        String[] p = m.getOrDefault(k, "").split("\\|");
        if (p.length != 2 || p[0].trim().isEmpty() || p[0].trim().length() > 24) throw new IOException(k + " must be: name | address");
        return new String[] {p[0].trim(), p[1].trim()};
    }
    /** Only Tailscale's own range (100.64 to 100.127), so it can never listen on the home Wi-Fi. Plain numbers, never looked up. */
    private static byte[] address(String s) throws IOException {
        String[] p = s.split("\\.");
        byte[] b = new byte[4];
        try { if (p.length != 4) throw new IOException("not an address: " + s); for (int i = 0; i < 4; i++) { int v = Integer.parseInt(p[i]); if (v < 0 || v > 255) throw new IOException("not an address: " + s); b[i] = (byte) v; } }
        catch (NumberFormatException e) { throw new IOException("not an address: " + s); }
        if (b[0] != 100 || (b[1] & 0xc0) != 64) throw new IOException("not a Tailscale address: " + s);
        return b;
    }
}
