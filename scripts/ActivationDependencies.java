import java.io.PrintWriter;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.spi.ToolProvider;

/** Test-only tool. Passing a classpath as one Java argument avoids Windows command length limits. */
class ActivationDependencies {
    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("jar, classpath file required");
        var paths = Files.readAllLines(Path.of(args[1]));
        if (paths.isEmpty()) throw new IllegalArgumentException("missing actual compile classpath");
        for (String p : paths) if (!Files.isRegularFile(Path.of(p))) throw new IllegalArgumentException("non-jar compile input: " + p);
        var jdeps = ToolProvider.findFirst("jdeps").orElseThrow();
        int result = jdeps.run(new PrintWriter(System.out, true), new PrintWriter(System.err, true),
                "--multi-release", Integer.toString(Runtime.version().feature()),
                "--class-path", String.join(File.pathSeparator, paths),
                "-verbose:class", "-filter:none", args[0]);
        if (result != 0) System.exit(result);
    }
}
