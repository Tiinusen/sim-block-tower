import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.lang.model.element.Modifier;
import javax.tools.*;
import com.sun.source.tree.*;
import com.sun.source.util.*;

/** Resolve host command handlers at the source-AST level even when the
 * NeoForge classpath is unavailable locally. Guarantees that extraction of
 * the command grammar cannot call a missing/private host method. */
public final class CommandRegistrarContractTest {
    static void check(boolean condition,String message){
        if(!condition)throw new AssertionError(message);
    }
    /** Source-level overload check for extracted command handlers. Unlike
     * the historical name-only test, this checks arity and an identifiable
     * first argument (notably c.getSource() -> CommandSourceStack). Unknown
     * arguments remain unconstrained rather than inventing type information.
     * This is still a focused AST gate, not a substitute for NeoForge javac. */
    static boolean hasAccessibleOverload(List<MethodTree> candidates,MethodInvocationTree call){
        int count=call.getArguments().size();
        String first=count==0?null:knownArgumentType(call.getArguments().get(0));
        for(MethodTree method:candidates){
            if(method.getModifiers().getFlags().contains(Modifier.PRIVATE)
                ||method.getParameters().size()!=count)continue;
            if(first!=null){
                String declared=method.getParameters().get(0).getType().toString();
                if(!declared.equals(first)&&!declared.equals("Object")
                    &&!declared.equals("java.lang.Object"))continue;
            }
            return true;
        }
        return false;
    }
    static String knownArgumentType(ExpressionTree expression){
        if(expression instanceof ParenthesizedTree enclosed)return knownArgumentType(enclosed.getExpression());
        if(expression instanceof TypeCastTree cast)return cast.getType().toString();
        if(expression instanceof LiteralTree literal){
            Object value=literal.getValue();
            if(value instanceof Boolean)return "boolean";
            if(value instanceof Integer)return "int";
            if(value instanceof String)return "String";
        }
        if(expression instanceof MethodInvocationTree invoked
            &&invoked.getMethodSelect() instanceof MemberSelectTree selected){
            return switch(selected.getIdentifier().toString()){
                case "getSource" -> "CommandSourceStack";
                case "getPlayerOrException" -> "ServerPlayer";
                case "getString" -> "String";
                case "getInteger" -> "int";
                default -> null;
            };
        }
        return null;
    }
    public static void main(String[] args)throws Exception {
        Path dir=Path.of("src/main/java/com/simblocktower/minecraft");
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        check(compiler!=null,"A JDK is required");
        DiagnosticCollector<JavaFileObject> diags=new DiagnosticCollector<>();
        try(StandardJavaFileManager files=compiler.getStandardFileManager(diags,null,null)){
            var input=files.getJavaFileObjects(dir.resolve("SimBlockTowerMod.java").toFile(),
                dir.resolve("TowerCommandRegistrar.java").toFile(),
                dir.resolve("RoomScanService.java").toFile(),
                dir.resolve("LiftStationInspection.java").toFile(),
                dir.resolve("MaintenanceDeskService.java").toFile(),
                dir.resolve("OfficeLeasingService.java").toFile());
            JavacTask task=(JavacTask)compiler.getTask(null,files,diags,List.of("-proc:none"),null,input);
            Map<String,List<Set<Modifier>>> hostMethods=new HashMap<>();
            Map<String,List<MethodTree>> hostDeclarations=new HashMap<>();
            Map<String,Set<String>> serviceMethods=new HashMap<>();
            Map<String,Map<String,Boolean>> visibility=new HashMap<>();
            Set<String> routed=new HashSet<>();
            List<String> wiringErrors=new ArrayList<>();
            int filesParsed=0;
            List<CompilationUnitTree> parsed=new ArrayList<>();
            for(CompilationUnitTree unit:task.parse()){
                parsed.add(unit);
                filesParsed++;
                for(Tree declaration:unit.getTypeDecls()){
                    if(!(declaration instanceof ClassTree cls))continue;
                    String className=cls.getSimpleName().toString();
                    Map<String,Boolean> declared=new HashMap<>();
                    for(Tree item:cls.getMembers())if(item instanceof MethodTree method)
                        declared.merge(method.getName().toString(),
                            !method.getModifiers().getFlags().contains(Modifier.PRIVATE),
                            (a,b)->a||b);
                    visibility.put(className,declared);
                    serviceMethods.put(className,declared.keySet());
                    if(cls.getSimpleName().contentEquals("SimBlockTowerMod")){
                        for(Tree item:cls.getMembers())if(item instanceof MethodTree method){
                            hostMethods.computeIfAbsent(method.getName().toString(),key->new ArrayList<>())
                                .add(method.getModifiers().getFlags());
                            hostDeclarations.computeIfAbsent(method.getName().toString(),key->new ArrayList<>())
                                .add(method);
                        }
                    }
                    if(cls.getSimpleName().contentEquals("TowerCommandRegistrar")){
                        new TreeScanner<Void,Void>(){
                            @Override public Void visitMethodInvocation(MethodInvocationTree call,Void unused){
                                if(call.getMethodSelect() instanceof MemberSelectTree select
                                    &&select.getExpression() instanceof IdentifierTree receiver
                                    &&receiver.getName().contentEquals("host"))
                                    routed.add(select.getIdentifier().toString());
                                return super.visitMethodInvocation(call,unused);
                            }
                        }.scan(cls,null);
                    }
                }
            }
            check(filesParsed==6,"all six refactored Minecraft classes must parse");
            Map<String,String> receivers=Map.of(
                "host","SimBlockTowerMod",
                "officeLeasing","OfficeLeasingService",
                "MaintenanceDeskService","MaintenanceDeskService",
                "LiftStationInspection","LiftStationInspection",
                "RoomScanService","RoomScanService",
                "SimBlockTowerMod","SimBlockTowerMod");
            for(String name:List.of("OfficeLeasingService","MaintenanceDeskService",
                    "RoomScanService","LiftStationInspection")){
                check(serviceMethods.containsKey(name),"missing extracted service: "+name);
            }
            // Track actual types, not filename-presence. In particular an
            // extracted class may not call an old private/missing member.
            for(CompilationUnitTree unit:parsed)for(Tree declaration:unit.getTypeDecls()){
                if(!(declaration instanceof ClassTree cls))continue;
                String name=cls.getSimpleName().toString();
                for(Tree item:cls.getMembers())if(item instanceof MethodTree method){
                    new TreeScanner<Void,Void>(){
                        @Override public Void visitMethodInvocation(MethodInvocationTree call,Void unused){
                            if(call.getMethodSelect() instanceof IdentifierTree local
                                &&!name.equals("SimBlockTowerMod")){
                                String methodName=local.getName().toString();
                                if(!serviceMethods.getOrDefault(name,Set.of()).contains(methodName))
                                    wiringErrors.add(name+" undeclared local call "+methodName);
                            }
                            if(call.getMethodSelect() instanceof MemberSelectTree selected
                                &&selected.getExpression() instanceof IdentifierTree receiver){
                                String owner=receivers.get(receiver.getName().toString());
                                if(owner!=null){
                                    String target=selected.getIdentifier().toString();
                                    Boolean accessible=visibility.getOrDefault(owner,Map.of()).get(target);
                                    if(accessible==null||!accessible)
                                        wiringErrors.add(name+" "+receiver.getName()+"."+target+
                                            " is missing/private in "+owner);
                                    // A same-name overload with different parameters is NOT
                                    // interchangeable. R7.77 had a public method (Tower,boolean)
                                    // and a private one (CommandSourceStack,boolean): the old
                                    // name-only check incorrectly passed that real Java error.
                                    if(owner.equals("SimBlockTowerMod")&&receiver.getName().contentEquals("host")
                                        &&name.equals("TowerCommandRegistrar")){
                                        List<MethodTree> signatures=hostDeclarations.getOrDefault(target,List.of());
                                        if(!hasAccessibleOverload(signatures,call))
                                            wiringErrors.add("Command registrar cannot access overload: host."
                                                +target+"("+call.getArguments()+")");
                                    }
                                }
                            }
                            return super.visitMethodInvocation(call,unused);
                        }
                    }.scan(method.getBody(),null);
                }
            }
            check(wiringErrors.isEmpty(),"Cross-service wiring errors: "+wiringErrors);
            check(diags.getDiagnostics().stream().noneMatch(d->d.getKind()==Diagnostic.Kind.ERROR),
                "Java parse errors in refactored adapters: "+diags.getDiagnostics());
            check(routed.size()>85,"expected all command route handlers, found "+routed.size());
            for(String name:routed){
                List<Set<Modifier>> modifiers=hostMethods.get(name);
                check(modifiers!=null,"command router calls nonexistent host handler: "+name);
                check(modifiers.stream().anyMatch(m->!m.contains(Modifier.PRIVATE)),
                    "private host handler inaccessible to router: "+name);
            }
            String legacy=Files.readString(dir.resolve("SimBlockTowerMod.java"));
            check(legacy.contains("TowerCommandRegistrar.register(this,event)"),
                "NeoForge event must register the delegated command tree");
            String registry=Files.readString(dir.resolve("TowerCommandRegistrar.java"));
            for(String command:List.of("simblocktower-tablet","simblocktower-reception",
                "simblocktower-maintenance","simblocktower","spawn-tower-visitors"))
                check(registry.contains("Commands.literal(\""+command+"\")"),
                    "missing existing command root: "+command);
            System.out.println("PASS "+filesParsed+" Java source parses, "+routed.size()+
                " command handlers, service-local and cross-class wiring, 5 command roots");
        }
    }
}
