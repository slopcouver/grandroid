package ca.grandroid.sharing;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** What a file is, from its first bytes: never from its name. No Android classes. */
final class Kinds {
    static final String PHOTO = "photo";

    private Kinds() { }

    /** The ending for this file, such as ".jpg", or null if it is not what it should be. want: PHOTO, VIDEO or SONG. */
    static String ending(String want, File f) throws IOException {
        byte[] b = new byte[12];
        int n = 0;
        try (InputStream in = new FileInputStream(f)) {
            for (int r; n < b.length && (r = in.read(b, n, b.length - n)) > 0; ) n += r;
        }
        return n < b.length ? null : ending(want, b);
    }

    static String ending(String want, byte[] b) {
        int one = b[0] & 255, two = b[1] & 255;
        if (want.equals(PHOTO)) return one == 0xFF && two == 0xD8 && (b[2] & 255) == 0xFF ? ".jpg" : null;
        String box = text(b, 4), brand = text(b, 8);
        boolean film = box.equals("ftyp") && !brand.matches("hei.|hev.|mif1|msf1|avi.|3g..");   // those are pictures, or old phones
        if (want.equals(Message.VIDEO)) {
            if (film) return brand.equals("qt  ") ? ".mov" : brand.startsWith("M4V") ? ".m4v" : ".mp4";
            return box.matches("moov|mdat|wide|free|skip") ? ".mov" : null;
        }
        if (film) return ".m4a";
        if (text(b, 0).equals("RIFF") && brand.equals("WAVE")) return ".wav";
        if (text(b, 0).startsWith("ID3")) return ".mp3";
        if (one == 0xFF && (two & 0xF6) == 0xF0) return ".aac";
        return one == 0xFF && (two & 0xE0) == 0xE0 && (two & 6) != 0 ? ".mp3" : null;
    }

    /** Width and height of a JPEG, from its first part only; null if it is none. */
    static int[] shape(File f) {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(f)))) {
            if (in.readUnsignedShort() != 0xFFD8) return null;
            for (;;) {
                if (in.readUnsignedByte() != 0xFF) return null;
                int m = in.readUnsignedByte();
                while (m == 0xFF) m = in.readUnsignedByte();
                int n = in.readUnsignedShort() - 2;
                if (m >= 0xC0 && m <= 0xCF && m != 0xC4 && m != 0xC8 && m != 0xCC) {
                    in.readUnsignedByte();
                    int h = in.readUnsignedShort(), w = in.readUnsignedShort();
                    return w > 0 && h > 0 ? new int[] {w, h} : null;
                }
                if (m == 0xDA || m == 0xD9 || n < 0) return null;
                while (n > 0) { int k = in.skipBytes(n); if (k <= 0) return null; n -= k; }
            }
        } catch (IOException e) { return null; }
    }

    private static String text(byte[] b, int from) { return new String(b, from, 4, StandardCharsets.ISO_8859_1); }
}
