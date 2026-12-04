import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.TowerWorld.*;
import com.sun.source.util.JavacTask;
import javax.tools.*;
import java.nio.file.*;
import java.util.*;

/** Regression for R7.22's broken initial elevator menu.
 * A newly reserved blueprint can be validated as PARTIAL from the surrounding
 * Shell despite having NEVER been purchased. That must show Build, not Repair.
 * This test runs core geometry and checks actual menu source. It is NOT a
 * substitute for the NeoForge adapter's Windows compile or in-game test.
 */
public final class R723UnbuiltLiftMenuTest {
    private static int assertions;
    private static void check(boolean b,String why){assertions++;if(!b)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception {
        Universe universe=new Universe();
        Tower tower=universe.create(UUID.randomUUID(),"Fresh lift",new Pos(0,80,0),-64,1000);
        tower.minX=-20;tower.maxX=35;
        for(int x=tower.minX;x<=tower.maxX;x++)
            tower.shellColumns.computeIfAbsent(0,f->new TreeSet<>()).add(x);
        int left=12;
        Room room=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,left,0);
        tower.rooms.put(room.id,room);
        Pos toolPos=new Pos(left+2,81,tower.frontZ()+Geometry.CORRIDOR_START_Z);
        Tower.Marker marker=new Tower.Marker(toolPos,Kind.ELEVATOR_PHYSICAL,room.id);
        tower.roomMarkers.put(toolPos,marker);
        for(Status before:List.of(Status.BLUEPRINT,Status.PARTIAL,Status.INVALID)){
            room.status=before;room.everActive=false;
            check(!LiftRoomContext.established(room),"unpaid "+before+" isn't a constructed lift");
            check(LiftRoomContext.sameFloor(tower,0,left+2).isEmpty(),
                "unpaid "+before+" must not show 'Repair floor'");
            check(LiftRoomContext.reference(tower,0,left+2).isEmpty(),
                "unpaid "+before+" must not own a purchased shaft");
            check(!LiftRoomContext.overlapsStructure(tower,0,left+2),
                "unpaid "+before+" cannot claim completed shaft area");
            PlacementSearch.Plan plan=PlacementSearch.inspect(universe,tower,Kind.ELEVATOR_PHYSICAL,
                0,left,1,room.id);
            check(plan.possible() && plan.extraColumns()==0,
                "Build this floor must be available for a "+before+" initial blueprint: "+plan);
        }
        room.status=Status.ACTIVE;room.everActive=true;
        check(LiftRoomContext.established(room),"finished lift is built");
        check(LiftRoomContext.sameFloor(tower,0,left+2).orElseThrow()==room,
            "built lift must be found at its coordinates");
        room.status=Status.INVALID;
        check(LiftRoomContext.sameFloor(tower,0,left+2).orElseThrow()==room,
            "damaged once-built lift is still owned and eligible for repair");
        room.status=Status.PARTIAL;
        check(LiftRoomContext.sameFloor(tower,0,left+2).orElseThrow()==room,
            "once-built partially damaged floor is not treated as unpurchased");
        room.everActive=false;room.status=Status.PARTIAL;
        check(LiftRoomContext.sameFloor(tower,0,left+2).isEmpty(),
            "a fresh PARTIAL floor must not become owned after context re-evaluation");
        // A separate new elevator several X columns away must not attach to this blueprint.
        room.status=Status.ACTIVE;room.everActive=true;
        check(LiftRoomContext.sameFloor(tower,0,30).isEmpty(),"unrelated placement is a new elevator");
        String adapter=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        check(adapter.contains("&&attached.floor==floor&&LiftRoomContext.established(attached)"),
            "the fallback marker.roomId branch must not treat PARTIAL as a bought room");
        check(adapter.contains("if(room==null){\n            if(physicalBuildOffer(tower,marker,0))"),
            "new room menu must include Build this floor instead of Repair floor");
        check(adapter.contains("if(repairAccess&&(damage.missing()>0||damage.buttonMissing())&&damage.blocked()==0)"),
            "repair must remain conditional for real constructed floors");
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        check(compiler!=null,"JDK compiler exists");
        DiagnosticCollector<JavaFileObject> errors=new DiagnosticCollector<>();
        try(StandardJavaFileManager fm=compiler.getStandardFileManager(errors,null,null)){
            var units=fm.getJavaFileObjectsFromStrings(List.of(
                "src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java",
                "src/main/java/com/simblocktower/core/LiftRoomContext.java"));
            JavacTask parse=(JavacTask)compiler.getTask(null,fm,errors,List.of("-proc:none"),null,units);
            for(var ignore:parse.parse()){};
        }
        check(errors.getDiagnostics().stream().noneMatch(d->d.getKind()==Diagnostic.Kind.ERROR),
            "source syntax must remain valid: "+errors.getDiagnostics());
        System.out.println("PASS "+assertions+" R7.23 unpaid blueprint vs damaged physical lift menu checks");
    }
}
