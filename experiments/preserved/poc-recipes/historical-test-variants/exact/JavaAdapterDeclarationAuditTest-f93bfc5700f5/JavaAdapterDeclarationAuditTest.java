import java.io.File;
import java.nio.file.*;
import java.util.*;
import javax.tools.*;
import com.sun.source.tree.*;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreeScanner;

/** Source-AST quality gate for integration classes not covered by our
 * lightweight Minecraft stub compiler. Catches REAL R7.73/R7.74 Windows
 * compilation errors: duplicate Universe simulation fields and calls to
 * nonexistent local methods, before a NeoForge/JDK25 release attempt.
 *
 * This is not a full Java/NeoForge type checker. It deliberately limits the
 * call-resolution check to UNQUALIFIED calls in the integration class.
 */
public final class JavaAdapterDeclarationAuditTest {
    static int checks;
    static void check(boolean yes,String reason){checks++;if(!yes)throw new AssertionError(reason);}
    public static void main(String[] args)throws Exception {
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        check(compiler!=null,"A full JDK is required for the architecture gate");
        Path file=Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java");
        DiagnosticCollector<JavaFileObject> errors=new DiagnosticCollector<>();
        try(StandardJavaFileManager manager=compiler.getStandardFileManager(errors,null,null)){
            var units=manager.getJavaFileObjects(file.toFile());
            JavacTask task=(JavacTask)compiler.getTask(null,manager,errors,
                List.of("-proc:none"),null,units);
            for(CompilationUnitTree unit:task.parse()){
                for(Tree type:unit.getTypeDecls()){
                    if(!(type instanceof ClassTree cls)
                        ||!cls.getSimpleName().contentEquals("SimBlockTowerMod"))continue;
                    Set<String> fields=new HashSet<>(),methods=new HashSet<>();
                    for(Tree member:cls.getMembers()){
                        if(member instanceof VariableTree variable){
                            String field=variable.getName().toString();
                            check(fields.add(field),"Duplicate member field in SimBlockTowerMod: "+field);
                        }
                        if(member instanceof MethodTree method)
                            methods.add(method.getName().toString());
                    }
                    check(fields.contains("simulation"),"Universe simulation field must exist");
                    check(methods.size()>60,"Actual integration class methods were inspected");
                    Set<String> missing=new TreeSet<>();
                    var inherited=Set.of("toString","hashCode","equals","getClass",
                        "wait","notify","notifyAll","clone","finalize","super","this");
                    for(Tree member:cls.getMembers())if(member instanceof MethodTree method){
                        new TreeScanner<Void,Void>(){
                            @Override public Void visitMethodInvocation(MethodInvocationTree call,Void unused){
                                if(call.getMethodSelect() instanceof IdentifierTree direct){
                                    String name=direct.getName().toString();
                                    if(!methods.contains(name)&&!inherited.contains(name))
                                        missing.add(name);
                                }else if(call.getMethodSelect() instanceof MemberSelectTree member
                                    &&member.getExpression() instanceof IdentifierTree target
                                    &&target.getName().contentEquals("this")){
                                    String name=member.getIdentifier().toString();
                                    if(!methods.contains(name)&&!inherited.contains(name))
                                        missing.add("this."+name);
                                }
                                return super.visitMethodInvocation(call,unused);
                            }
                        }.scan(method.getBody(),null);
                    }
                    check(missing.isEmpty(),"Undeclared local method call(s): "+missing);
                    System.out.println("PASS "+checks+" adapter AST declaration checks; "+
                        fields.size()+" unique fields, "+methods.size()+" declared method names");
                    return;
                }
            }
        }
        throw new AssertionError("Could not parse SimBlockTowerMod.java");
    }
}
