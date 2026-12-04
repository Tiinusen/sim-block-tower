import java.nio.file.*;
import java.util.*;
import javax.tools.*;
import com.sun.source.util.JavacTask;

/** Java parser check without the proprietary/uncached Minecraft compile classpath.
 * Only checks syntax, not API signatures or Java type resolution.
 */
public class AdapterSyntaxAudit {
    public static void main(String[] args)throws Exception {
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        if(compiler==null)throw new AssertionError("JDK compiler unavailable");
        DiagnosticCollector<JavaFileObject> diagnostics=new DiagnosticCollector<>();
        List<java.io.File> files=new ArrayList<>();
        try(var walk=Files.walk(Path.of("src/main/java"))){
            walk.filter(p->p.toString().endsWith(".java")).forEach(p->files.add(p.toFile()));
        }
        try(StandardJavaFileManager fm=compiler.getStandardFileManager(diagnostics,null,null)){
            Iterable<? extends JavaFileObject> units=fm.getJavaFileObjectsFromFiles(files);
            JavacTask task=(JavacTask)compiler.getTask(null,fm,diagnostics,List.of("-proc:none"),null,units);
            task.parse();
        }
        StringBuilder errors=new StringBuilder();
        for(Diagnostic<? extends JavaFileObject> d:diagnostics.getDiagnostics())
            if(d.getKind()==Diagnostic.Kind.ERROR)errors.append(d.getMessage(Locale.ENGLISH)).append(" at line ").append(d.getLineNumber()).append('\n');
        if(!errors.isEmpty())throw new AssertionError("Minecraft adapter has syntax errors:\n"+errors);
        System.out.println("PASS parsed "+files.size()+" Java source files (syntax only, not NeoForge types)");
    }
}
