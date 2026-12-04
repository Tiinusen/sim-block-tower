import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** R7.69.1: Linux and Windows world/fast test scripts must compile the
 * same explicitly listed Java sources. A missing adapter helper can pass
 * all Linux tests while making the Windows distribution unbuildable. */
public final class R769WindowsHarnessParityTest {
    private static final Pattern JAVA_SOURCE = Pattern.compile(
        "(?:src/main/java|tests)/[A-Za-z0-9_./-]+\\.java");

    private static Set<String> sources(String filename) throws Exception {
        String s = Files.readString(Path.of("scripts", filename)).replace('\\', '/');
        Matcher m = JAVA_SOURCE.matcher(s);
        Set<String> out = new TreeSet<>();
        while (m.find()) out.add(m.group());
        return out;
    }

    public static void main(String[] args) throws Exception {
        for (String script : List.of("test-fast", "test-fleet-world", "test-reception-world", "test-core")) {
            Set<String> unix = sources(script + ".sh");
            Set<String> windows = sources(script + ".bat");
            if (!unix.equals(windows)) {
                Set<String> missing = new TreeSet<>(unix);
                missing.removeAll(windows);
                Set<String> extra = new TreeSet<>(windows);
                extra.removeAll(unix);
                throw new AssertionError(script + " platform source-list mismatch; Windows missing: "
                    + missing + "; Windows extra: " + extra);
            }
        }
        String fleet = Files.readString(Path.of("scripts/test-fleet-world.bat"));
        if (!fleet.contains("ShaftWeatherSnow.java"))
            throw new AssertionError("Windows world harness must compile weather-snow helper");
        System.out.println("PASS 4 Windows/Linux Java source-list parity checks, including ShaftWeatherSnow");
    }
}
