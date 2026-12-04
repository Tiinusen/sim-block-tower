import javax.tools.*;
import com.sun.source.util.JavacTask;
import java.util.*;
public class GuParse {
  public static void main(String[] args) throws Exception {
    var compiler=ToolProvider.getSystemJavaCompiler();
    var diagnostics=new DiagnosticCollector<JavaFileObject>();
    try(var fm=compiler.getStandardFileManager(diagnostics,null,null)){
      var task=(JavacTask)compiler.getTask(null,fm,diagnostics,List.of("-proc:none"),null,fm.getJavaFileObjectsFromStrings(Arrays.asList(args)));
      int n=0; for(var unit:task.parse()) n++;
      for(var d:diagnostics.getDiagnostics())System.out.println(d);
      if(diagnostics.getDiagnostics().stream().anyMatch(d->d.getKind()==Diagnostic.Kind.ERROR))System.exit(1);
      System.out.println("JAVA_SYNTAX_PARSE_PASS "+n+" sources; NO_MINECRAFT_TYPECHECK");
    }
  }
}
