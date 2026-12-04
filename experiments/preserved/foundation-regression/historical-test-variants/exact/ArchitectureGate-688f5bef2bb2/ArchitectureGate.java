package com.simblocktower.foundation;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.spi.ToolProvider;

/** Compiled dependency gate, not a regex scan of imports. Update explicit layer rules on new domains. */
public final class ArchitectureGate {
    private static final String PREFIX = "com.simblocktower.foundation";
    private static final Map<String, Set<String>> ALLOWED = Map.of(
            "root", Set.of("core", "journal", "application", "scheduler", "resources", "world"),
            "core", Set.of(), "journal", Set.of(),
            "application", Set.of("core", "journal"),
            "scheduler", Set.of("core", "journal"),
            "resources", Set.of("core", "journal"),
            "world", Set.of("core", "journal", "application", "resources"));
    private static String top(String name) { return name.split("\\$", 2)[0]; }
    private static String layer(String name) {
        String suffix = name.substring(PREFIX.length() + 1);
        int dot = suffix.indexOf('.');
        return dot < 0 ? "root" : suffix.substring(0, dot);
    }
    public static void main(String[] args) throws Exception {
        Set<String> production = new HashSet<>();
        Path src = Path.of("src/main/java");
        try (var files = Files.walk(src)) {
            for (Path p : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String name = src.relativize(p).toString().replace('\\', '.').replace('/', '.');
                production.add(name.substring(0, name.length() - 5));
            }
        }
        if (production.isEmpty()) throw new AssertionError("production source missing");
        var jdeps = ToolProvider.findFirst("jdeps").orElseThrow();
        var out = new StringWriter();
        var err = new StringWriter();
        Path compiled = Path.of(ArchitectureGate.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        int status = jdeps.run(new PrintWriter(out), new PrintWriter(err), "-verbose:class", "-filter:none", compiled.toString());
        if (status != 0) throw new AssertionError("jdeps failure " + err + out);
        Set<String> visited = new HashSet<>();
        Set<String> edges = new TreeSet<>();
        int dependencies = 0;
        for (String line : out.toString().split("\\R")) {
            String[] tokens = line.strip().split("\\s+");
            if (tokens.length < 3 || !tokens[1].equals("->") || !production.contains(top(tokens[0]))) continue;
            String from = top(tokens[0]), to = top(tokens[2]);
            visited.add(from); dependencies++;
            if (!from.startsWith(PREFIX + ".")) throw new AssertionError("unregistered source " + from);
            String a = layer(from);
            if (!ALLOWED.containsKey(a)) throw new AssertionError("unregistered layer " + a);
            if (to.startsWith("java.")) continue;
            if (!production.contains(to)) throw new AssertionError("external/test dependency " + from + " -> " + to);
            String b = layer(to);
            if (a.equals(b)) continue;
            if (!ALLOWED.get(a).contains(b)) throw new AssertionError("forbidden layer dependency " + a + " -> " + b);
            edges.add(a + " -> " + b);
        }
        if (!visited.equals(production)) throw new AssertionError("not all source classes checked: " + visited.size() + "/" + production.size());
        System.out.println("PASS architecture gate: " + production.size() + " production classes, " + dependencies + " compiled dependency rows, no external/Minecraft/test dependency; allowed directed layer edges: " + edges);
    }
}
