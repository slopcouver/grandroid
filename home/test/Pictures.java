package ca.grandroid.hy300.home;

import java.awt.*;
import java.awt.geom.GeneralPath;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import javax.imageio.ImageIO;

/** Made-up pictures for the photo checks. Drawn here, nobody's photos. */
class Pictures {
    /** Hills under a sun, with a frame right at the edge: if the frame is not all there, something was cut off. */
    static BufferedImage scene(int w, int h) {
        BufferedImage i = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = i.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(0x6FA8DC), 0, h, new Color(0xFCE5CD)));
        g.fillRect(0, 0, w, h);
        g.setColor(new Color(0xFFD966));
        g.fillOval(w * 7 / 10, h / 8, w / 8, w / 8);
        int[] colours = {0x93A8AC, 0x6A8D73, 0x38593F};
        for (int k = 0; k < 3; k++) {
            GeneralPath p = new GeneralPath();
            p.moveTo(0, h);
            for (int x = 0; x <= w; x += Math.max(1, w / 100)) {
                p.lineTo(x, h * (0.55 + 0.13 * k) + h * 0.07 * Math.sin(x * (6.0 + 2 * k) / w + k * 2));
            }
            p.lineTo(w, h);
            p.closePath();
            g.setColor(new Color(colours[k]));
            g.fill(p);
        }
        int e = Math.max(2, Math.min(w, h) / 60);
        g.setColor(new Color(0xCC0000));
        g.setStroke(new BasicStroke(e));
        g.drawRect(e / 2, e / 2, w - e, h - e);
        return i;
    }

    /** Red, green / blue, white. */
    static BufferedImage corners(int w, int h) {
        BufferedImage i = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int k = 0; k < 4; k++) {
            Graphics2D g = i.createGraphics();
            g.setColor(new Color(new int[] {0xFF0000, 0x00FF00, 0x0000FF, 0xFFFFFF}[k]));
            g.fillRect(k % 2 * w / 2, k / 2 * h / 2, w / 2, h / 2);
        }
        return i;
    }

    static String name(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        return r > 200 && g > 200 && b > 200 ? "white" : r < 40 && g < 40 && b < 40 ? "black"
                : r > 200 && g < 60 && b < 60 ? "red" : g > 200 && r < 60 && b < 60 ? "green"
                : b > 200 && r < 60 && g < 60 ? "blue" : Integer.toHexString(c);
    }

    static String at(File png, int x, int y) throws IOException { return name(ImageIO.read(png).getRGB(x, y)); }

    /** How a camera stores this upright picture under an EXIF orientation: which side the first row and column are. */
    static BufferedImage stored(BufferedImage up, int turn) {
        int w = up.getWidth(), h = up.getHeight();
        boolean side = turn >= 5;
        BufferedImage i = new BufferedImage(side ? h : w, side ? w : h, BufferedImage.TYPE_INT_RGB);
        for (int row = 0; row < i.getHeight(); row++) for (int col = 0; col < i.getWidth(); col++) {
            int x, y;
            switch (turn) {
                case 2: x = w - 1 - col; y = row; break;           // top, right
                case 3: x = w - 1 - col; y = h - 1 - row; break;   // bottom, right
                case 4: x = col; y = h - 1 - row; break;           // bottom, left
                case 5: x = row; y = col; break;                   // left, top
                case 6: x = w - 1 - row; y = col; break;           // right, top
                case 7: x = w - 1 - row; y = h - 1 - col; break;   // right, bottom
                case 8: x = row; y = h - 1 - col; break;           // left, bottom
                default: x = col; y = row;                         // top, left
            }
            i.setRGB(col, row, up.getRGB(x, y));
        }
        return i;
    }

    static void png(File f, BufferedImage i) throws IOException {
        f.getParentFile().mkdirs();
        ImageIO.write(i, "png", f);
    }

    /** A JPEG with the EXIF orientation written into it. */
    static void jpeg(File f, BufferedImage i, int turn) throws IOException {
        f.getParentFile().mkdirs();
        ByteArrayOutputStream j = new ByteArrayOutputStream(), all = new ByteArrayOutputStream();
        ImageIO.write(i, "jpg", j);
        byte[] exif = {(byte) 0xFF, (byte) 0xE1, 0, 34, 'E', 'x', 'i', 'f', 0, 0, 'M', 'M', 0, 42, 0, 0, 0, 8,
                0, 1, 1, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) turn, 0, 0, 0, 0, 0, 0};
        all.write(j.toByteArray(), 0, 2);
        all.write(exif);
        all.write(j.toByteArray(), 2, j.size() - 2);
        Files.write(f.toPath(), all.toByteArray());
    }
}
