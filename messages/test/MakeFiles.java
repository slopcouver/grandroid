package ca.grandroid.sharing;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;

/** Made-up photos for the page: nobody's pictures. */
public class MakeFiles {
    public static void main(String[] a) throws Exception {
        File d = new File(a[0]);
        // Upright 3024 x 4032, stored lying down as a phone does, with its orientation written in.
        BufferedImage up = Pictures.corners(3024, 4032);
        Pictures.jpeg(new File(d, "turned.jpg"), Pictures.stored(up, 6), 6);
        Pictures.jpeg(new File(d, "wide.jpg"), Pictures.scene(4000, 2250), 1);
        Pictures.jpeg(new File(d, "small.jpg"), Pictures.scene(800, 600), 1);
        Pictures.png(new File(d, "drawn.png"), Pictures.scene(1000, 1000));
        for (int i = 0; i < 12; i++) Pictures.jpeg(new File(d, "many" + i + ".jpg"), Pictures.scene(500 + i * 40, 400), 1);
        Files.write(new File(d, "broken.jpg").toPath(), new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10});
        Files.writeString(new File(d, "words.txt").toPath(), "not a picture at all");
    }
}
