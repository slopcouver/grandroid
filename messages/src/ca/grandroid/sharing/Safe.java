package ca.grandroid.sharing;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/** Files that are either the old one or the whole new one, also after a power cut. No Android classes. */
final class Safe {
    private Safe() { }

    static String read(File f) throws IOException { return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8); }

    static void write(File f, String s) throws IOException {
        File t = new File(f.getPath() + ".new");
        try (FileOutputStream o = new FileOutputStream(t)) {
            o.write(s.getBytes(StandardCharsets.UTF_8));
            o.getFD().sync();
        }
        move(t, f);
    }

    static void move(File from, File to) throws IOException {
        try {
            Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        // The new name must be on the disk too. Not every file system lets us ask for that.
        try (FileChannel c = FileChannel.open(to.getParentFile().toPath(), StandardOpenOption.READ)) { c.force(true); } catch (IOException e) { }
    }
}
