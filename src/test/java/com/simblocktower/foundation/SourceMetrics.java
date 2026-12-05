package com.simblocktower.foundation;

import com.sun.source.tree.*;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;
import javax.tools.ToolProvider;
import java.nio.file.*;
import java.util.*;

/** Reproducible review baseline, not a code-coverage or full cyclomatic-complexity tool. */
public final class SourceMetrics {
    private record Method(String source, String name, long line, long span, int decisions) {}
    private static final class Decisions extends TreeScanner<Void, Void> {
        int count;
        @Override public Void scan(Tree tree, Void ignored) {
            if (tree != null) switch (tree.getKind()) {
                case IF, FOR_LOOP, ENHANCED_FOR_LOOP, WHILE_LOOP, DO_WHILE_LOOP, CATCH,
                        CONDITIONAL_EXPRESSION, CONDITIONAL_AND, CONDITIONAL_OR, CASE -> count++;
                default -> { }
            }
            return super.scan(tree, ignored);
        }
        // Anonymous/local classes are separate owners; their methods are measured independently.
        @Override public Void visitClass(ClassTree tree, Void ignored) { return null; }
    }
    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Expected active Foundation source directory");
        Path root = Path.of(args[0]);
        List<Path> paths;
        try (var stream = Files.walk(root)) {
            paths = stream.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
        if (paths.isEmpty()) throw new AssertionError("missing production source");
        var compiler = ToolProvider.getSystemJavaCompiler();
        List<Method> methods = new ArrayList<>();
        long lines = 0;
        for (Path p : paths) try (var stream = Files.lines(p)) { lines += stream.count(); }
        try (var files = compiler.getStandardFileManager(null, null, java.nio.charset.StandardCharsets.UTF_8)) {
            var task = (JavacTask) compiler.getTask(null, files, null, List.of("--release", "21", "-proc:none"), null,
                    files.getJavaFileObjectsFromPaths(paths));
            var trees = Trees.instance(task);
            for (var unit : task.parse()) {
                var positions = trees.getSourcePositions();
                String source = Path.of(unit.getSourceFile().toUri()).getFileName().toString();
                new TreeScanner<Void, Void>() {
                    @Override public Void visitMethod(MethodTree tree, Void ignored) {
                        if (tree.getBody() != null) {
                            long start = positions.getStartPosition(unit, tree), end = positions.getEndPosition(unit, tree);
                            var branches = new Decisions(); branches.scan(tree.getBody(), null);
                            long line = unit.getLineMap().getLineNumber(start);
                            methods.add(new Method(source, tree.getName().toString(), line,
                                    unit.getLineMap().getLineNumber(Math.max(start, end - 1)) - line + 1, branches.count));
                        }
                        return super.visitMethod(tree, ignored);
                    }
                }.scan(unit, null);
            }
        }
        methods.sort(Comparator.comparingInt(Method::decisions).reversed().thenComparing(Method::source).thenComparingLong(Method::line));
        System.out.printf("SOURCE BASELINE: %d files, %d physical source lines, %d method/constructor bodies; branch-point heuristic (not coverage or certified cyclomatic complexity)%n", paths.size(), lines, methods.size());
        methods.stream().limit(10).forEach(m -> System.out.printf("REVIEW %s:%d %s decisions=%d span=%d%n", m.source(), m.line(), m.name(), m.decisions(), m.span()));
        // Heuristic ceiling inherited from I0.15b. Growth requires a deliberate review/refactor, not a silent regression.
        if(methods.getFirst().decisions()>16)throw new AssertionError("branch-point review ceiling exceeded: "+methods.getFirst());
        Map<String,Integer> byClass=new TreeMap<>();for(var m:methods)byClass.merge(m.source(),m.decisions(),Integer::sum);
        byClass.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()).limit(5)
                .forEach(e->System.out.printf("CLASS_HOTSPOT %s totalDecisionPoints=%d%n",e.getKey(),e.getValue()));
    }
}
