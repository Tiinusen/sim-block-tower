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
    private static final Map<String, Set<String>> ALLOWED = Map.ofEntries(
            Map.entry("root", Set.of("core", "journal", "application", "scheduler", "resources", "world", "tower", "calendar", "economy", "construction", "navigation", "person", "lift", "business", "maintenance", "security", "progression")),
            Map.entry("core", Set.of()), Map.entry("journal", Set.of()),
            Map.entry("application", Set.of("core", "journal")),
            Map.entry("scheduler", Set.of("core", "journal")),
            Map.entry("resources", Set.of("core", "journal")),
            Map.entry("world", Set.of("core", "journal", "application", "resources")),
            Map.entry("tower", Set.of("core", "journal", "economy", "calendar")), Map.entry("calendar", Set.of("core", "journal")),
            Map.entry("economy", Set.of("core", "journal")),
            Map.entry("construction", Set.of("core", "journal", "world", "tower", "resources", "person", "navigation", "economy")),
            Map.entry("navigation", Set.of("core", "journal", "tower")),
            Map.entry("person", Set.of("core", "journal", "navigation", "tower", "calendar")),
            Map.entry("lift", Set.of("core", "journal", "navigation", "person", "calendar")),
            Map.entry("business", Set.of("core", "journal", "navigation", "person", "calendar", "tower", "economy", "construction", "application", "world")),
            Map.entry("maintenance", Set.of("core", "journal", "business", "construction", "world", "resources", "economy", "person")),
            Map.entry("security", Set.of("core", "journal", "business", "application", "economy", "tower", "person", "navigation", "calendar")),
            Map.entry("progression",Set.of("core","journal","tower")));
    private static String top(String name) { return name.split("\\$", 2)[0]; }
    private static String layer(String name) {
        String suffix = name.substring(PREFIX.length() + 1);
        int dot = suffix.indexOf('.');
        return dot < 0 ? "root" : suffix.substring(0, dot);
    }
    private static void visitLayer(String layer, Set<String> active, Set<String> done) {
        if (done.contains(layer)) return;
        if (!ALLOWED.containsKey(layer) || !active.add(layer)) throw new AssertionError("cyclic or unknown layer: " + layer);
        for (String dependency : ALLOWED.get(layer)) visitLayer(dependency, active, done);
        active.remove(layer); done.add(layer);
    }
    public static void main(String[] args) throws Exception {
        Set<String> done = new HashSet<>();
        for (String layer : ALLOWED.keySet()) visitLayer(layer, new HashSet<>(), done);
        Set<String> production = new HashSet<>();
        if (args.length != 2) throw new IllegalArgumentException("Expected active source root and clean Foundation class directory");
        Path src = Path.of(args[0]);
        Path foundation = src.resolve("com/simblocktower/foundation");
        try (var files = Files.walk(foundation)) {
            for (Path p : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String name = src.relativize(p).toString().replace('\\', '.').replace('/', '.');
                production.add(name.substring(0, name.length() - 5));
            }
        }
        if (production.isEmpty()) throw new AssertionError("production source missing");
        var jdeps = ToolProvider.findFirst("jdeps").orElseThrow();
        var out = new StringWriter();
        var err = new StringWriter();
        Path compiled = Path.of(args[1]);
        if (!Files.isDirectory(compiled)) throw new AssertionError("compiled Foundation missing");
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
        System.out.println("PASS architecture gate: " + production.size() + " production classes, " + dependencies + " compiled dependency rows, acyclic allowed layer graph, no external/Minecraft/test dependency; observed edges: " + edges);
    }
}
