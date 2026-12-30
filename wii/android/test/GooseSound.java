package ca.grandroid.lean;
import java.io.*;
/** Writes Follow the Goose's honks and its song as sound files to listen to: java ca.grandroid.lean.GooseSound <folder> */
public class GooseSound {
    static void wav(File f, short[] s, int n) throws IOException {
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44 + n * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(36 + n * 2).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1).putInt(24000).putInt(48000).putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(n * 2);
        for (int i = 0; i < n; i++) b.putShort(s[i]);
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(b.array()); }
    }
    public static void main(String[] a) throws IOException {
        short[] h = Honk.one(), g = Honk.happy(); wav(new File(a[0], "honk.wav"), h, h.length); wav(new File(a[0], "honk-happy.wav"), g, g.length);
        Song song = new Song(); Song.Player p = song.new Player(-Song.IN, 3 * Song.BEATS); short[] all = new short[24000 * 90], s = new short[480]; int n = 0;
        for (int k; (k = p.fill(s)) > 0; n += k) { System.arraycopy(s, 0, all, n, k); double beat = (n / 24000.0 - Mix.LEAD) * Song.BPM / 60 - Song.IN; p.band = beat > 32 ? 3 : beat > 16 ? 2 : beat > 6 ? 1 : 0; }
        wav(new File(a[0], "row-your-boat.wav"), all, n);
        int top = 0; double sum = 0; for (int i = 0; i < n; i++) { top = Math.max(top, Math.abs(all[i])); sum += all[i] * (double) all[i]; }
        System.out.printf("song %.1f s, loudest %d, usual %.0f%n", n / 24000.0, top, Math.sqrt(sum / n));
    }
}
