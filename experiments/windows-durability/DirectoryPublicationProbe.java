import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Comparator;

public class DirectoryPublicationProbe {
    @FunctionalInterface interface Operation { void run() throws IOException; }
    static boolean observe(String name, Operation op) {
        try {
            op.run();
            System.out.println(name + "=PASS");
            return true;
        } catch (IOException | RuntimeException e) {
            System.out.println(name + "=FAIL " + e.getClass().getName() + ": " + e.getMessage());
            return false;
        }
    }
    static void writeForced(Path p, String value) throws IOException {
        try (var ch = FileChannel.open(p, StandardOpenOption.WRITE, StandardOpenOption.CREATE_NEW)) {
            var bytes = ByteBuffer.wrap(value.getBytes(StandardCharsets.UTF_8));
            while (bytes.hasRemaining()) ch.write(bytes);
            ch.force(true);
        }
    }
    static void forceDirectory(Path p) throws IOException {
        try (var ch = FileChannel.open(p, StandardOpenOption.READ)) { ch.force(true); }
    }
    static void require(boolean value) throws IOException {
        if (!value) throw new IOException("unexpected pointer or candidate bytes");
    }
    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("supply a disposable output directory");
        Path base = Path.of(args[0]);
        Files.createDirectories(base);
        Path dir = Files.createTempDirectory(base, "publication-");
        try {
            System.out.println("java=" + System.getProperty("java.runtime.version"));
            System.out.println("vendor=" + System.getProperty("java.vendor"));
            System.out.println("os=" + System.getProperty("os.name") + " " + System.getProperty("os.version"));
            System.out.println("filesystem=" + Files.getFileStore(dir).type());
            Path old = dir.resolve("old.journal"), candidate = dir.resolve("candidate.journal");
            Path current = dir.resolve("CURRENT"), temp = dir.resolve("CURRENT.tmp");
            boolean file = observe("file-force", () -> {
                writeForced(old, "old");
                writeForced(candidate, "new");
                writeForced(current, "old.journal");
                writeForced(temp, "candidate.journal");
            });
            boolean before = observe("directory-force-before", () -> forceDirectory(dir));
            boolean move = observe("atomic-replace-existing", () -> Files.move(temp, current, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING));
            boolean after = observe("directory-force-after", () -> forceDirectory(dir));
            boolean read = observe("reopen-and-retain", () -> {
                require(Files.readString(current).equals("candidate.journal"));
                require(Files.readString(candidate).equals("new"));
                require(Files.readString(old).equals("old"));
                require(!Files.exists(temp));
            });
            System.out.println("all-current-primitives=" + (file && before && move && after && read));
            System.out.println("scope=primitive availability and normal readback only; not power-loss durability");
        } finally {
            try (var paths = Files.walk(dir)) {
                for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
    }
}
