import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.TowerWorld.*;
import java.lang.reflect.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import javax.tools.*;

/** Compile the actual source fragment from selectedLiftWorksite against real
 * project core types. This catches reintroduced Java lambda-capture errors.
 * Does NOT replace a full NeoForge/JDK25 compilation on Windows.
 */
public final class R720LiftWorksiteCompileTest {
    static int checks;
    static void ok(boolean value,String msg){
        checks++;
        if(!value)throw new AssertionError(msg);
    }
    static String between(String source,String begin,String end){
        int a=source.indexOf(begin),b=source.indexOf(end,a+begin.length());
        ok(a>=0&&b>a,"Source section must exist: "+begin);
        return source.substring(a,b);
    }
    public static void main(String[] args)throws Exception {
        String source=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        String method=between(source,
            "private LiftWorksite selectedLiftWorksite(CommandSourceStack src){",
            "private int buyLiftCar(CommandSourceStack src)");
        ok(method.contains("Room room=LiftRoomContext.sameFloor("),
            "worksite must prioritize existing commissioned room at physical marker X");
        ok(method.contains("if(room==null&&marker.roomId!=null)room=tower.rooms.get(marker.roomId);"),
            "fallback room still exists without overriding an already commissioned shaft");
        ok(!method.contains(".filter(sh->sh.kind==room.kind"),
            "never capture the reassigned room in a Shaft lookup lambda");
        ok(method.contains("for(ElevatorSystem.Shaft candidate:tower.shafts.values())"),
            "shaft must be selected with a type-safe imperative loop");
        String selector=between(method,"int shaftAnchor=LiftConstruction.anchor(room.kind,room.leftX);",
            "return new LiftWorksite(tower,room,shaft);");
        ok(selector.contains("candidate.kind==room.kind&&candidate.anchorX==shaftAnchor"),
            "match both kind and anchor, avoiding selection of another lift");
        ok(selector.contains("if(shaft==null)throw new IllegalStateException("),
            "a missing shaft must be diagnosed, not silently ignored");

        // Compile EXACT original code fragment, not a hand-written imitation.
        String className="R720GeneratedLiftSelector";
        String wrapper="import com.simblocktower.core.*;\n"
            +"import com.simblocktower.core.TowerWorld.*;\n"
            +"public class "+className+" {\n"
            +"  public static ElevatorSystem.Shaft select(Tower tower, Room room){\n"
            +selector
            +"    return shaft;\n  }\n}\n";
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        ok(compiler!=null,"requires JDK with JavaCompiler");
        Path temp=Files.createTempDirectory("r720-worksite-javac-");
        try {
            Path file=temp.resolve(className+".java");
            Files.writeString(file,wrapper);
            DiagnosticCollector<JavaFileObject> diagnostic=new DiagnosticCollector<>();
            try(StandardJavaFileManager manager=compiler.getStandardFileManager(diagnostic,null,null)) {
                var units=manager.getJavaFileObjects(file.toFile());
                var options=List.of("-classpath",System.getProperty("java.class.path"),"-d",temp.toString());
                boolean compiled=Boolean.TRUE.equals(compiler.getTask(null,manager,diagnostic,
                    options,null,units).call());
                ok(compiled,"EXACT shaft lookup fragment must compile: "+diagnostic.getDiagnostics());
            }
            try(URLClassLoader loader=new URLClassLoader(new URL[]{temp.toUri().toURL()},
                                                     R720LiftWorksiteCompileTest.class.getClassLoader())){
                Class<?> witness=loader.loadClass(className);
                Method select=witness.getMethod("select",Tower.class,Room.class);
                Universe world=new Universe();
                Tower tower=world.create(UUID.randomUUID(),"R720",new Pos(0,80,0),-64,1000);
                Room physical=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,2,0);
                ElevatorSystem.Shaft irrelevant=new ElevatorSystem.Shaft(UUID.randomUUID(),
                    Kind.ELEVATOR_PHYSICAL,0,6,0);
                irrelevant.anchorX=LiftConstruction.anchor(Kind.ELEVATOR_PHYSICAL,9);
                tower.shafts.put(irrelevant.id,irrelevant);
                ElevatorSystem.Shaft correct=new ElevatorSystem.Shaft(UUID.randomUUID(),
                    Kind.ELEVATOR_PHYSICAL,0,6,0);
                correct.anchorX=LiftConstruction.anchor(physical.kind,physical.leftX);
                tower.shafts.put(correct.id,correct);
                ok(select.invoke(null,tower,physical)==correct,
                    "physical marker must resolve its own matching shaft");
                Room missing=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,-10,0);
                try {select.invoke(null,tower,missing);throw new AssertionError("Expected missing shaft warning");}
                catch(InvocationTargetException e){
                    ok(e.getCause() instanceof IllegalStateException,
                       "missing shaft must throw the expected user-facing error");
                }
            }
        } finally {
            // No generated compiler smoke artifacts are packaged or retained.
            try(var walk=Files.walk(temp)){
                walk.sorted(Comparator.reverseOrder()).forEach(path->{
                    try{Files.deleteIfExists(path);}catch(Exception ignore){}
                });
            }
        }
        System.out.println("PASS "+checks+" R7.20 real-source worksite lookup compile/selection checks");
    }
}
