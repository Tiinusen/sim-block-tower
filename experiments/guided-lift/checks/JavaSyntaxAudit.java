import javax.tools.*;
import com.sun.source.util.JavacTask;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Parses ALL Java source without NeoForge classes; this is NOT a real build. */
public final class JavaSyntaxAudit {
    public static void main(String[] args) throws Exception {
        Path root=Path.of(args.length==0?"src/main/java":args[0]);
        List<Path> paths;
        try(var walk=Files.walk(root)) {paths=walk.filter(p->p.toString().endsWith(".java")).sorted().toList();}
        if(paths.isEmpty()) throw new AssertionError("No Java source files");
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics=new DiagnosticCollector<>();
        try(StandardJavaFileManager fm=compiler.getStandardFileManager(diagnostics,null,StandardCharsets.UTF_8)) {
            var files=fm.getJavaFileObjectsFromPaths(paths);
            JavacTask task=(JavacTask)compiler.getTask(null,fm,diagnostics,List.of("--release","21","-proc:none"),null,files);
            int count=0;
            for(var unit:task.parse()) count++;
            for(Diagnostic<? extends JavaFileObject> d:diagnostics.getDiagnostics())
                if(d.getKind()==Diagnostic.Kind.ERROR)throw new AssertionError("Source parse failed: "+d);
            if(count!=paths.size())throw new AssertionError("Parsed "+count+" of "+paths.size());
            System.out.println("PASS Java syntax parse-only " + count + " source files (NeoForge types NOT checked)");
        }
    }
}
