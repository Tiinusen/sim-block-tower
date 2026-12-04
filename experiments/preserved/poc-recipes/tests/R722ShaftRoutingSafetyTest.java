import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import com.sun.source.util.JavacTask;
import javax.tools.*;
import java.nio.file.*;
import java.util.*;

/** R7.22 regression: overlap-based snapping, single-floor extensions,
 * uncapped pilot travel lane, preserved parked cabin deck/roof, actionable
 * motor errors, and no forced passenger control after a blocked motor.
 * Source/parser tests do not imply compilation against NeoForge.
 */
public final class R722ShaftRoutingSafetyTest {
    private static int checks;
    private static void check(boolean okay,String why){checks++;if(!okay)throw new AssertionError(why);}
    private static String source(String file)throws Exception{
        return Files.readString(Path.of("src/main/java/com/simblocktower/"+file));
    }
    public static void main(String[] args)throws Exception{
        Universe universe=new Universe();
        Tower t=universe.create(UUID.randomUUID(),"Snap Test",new Pos(0,80,0),-64,1000);
        t.minX=-90;t.maxX=90;
        Room existing=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,10,0);
        existing.status=Status.ACTIVE;existing.everActive=true;
        t.rooms.put(existing.id,existing);
        SortedSet<Integer> lowerShell=new TreeSet<>();
        for(int x=-90;x<=90;x++)lowerShell.add(x);
        t.shellColumns.put(0,lowerShell);
        // Faraway tentative projections must not attach to an arbitrary nearby shaft.
        for(int markerX=40;markerX<=65;markerX++){
            var plan=PlacementSearch.search(universe,t,Kind.ELEVATOR_PHYSICAL,1,markerX,true);
            check(!plan.possible()||plan.leftX()!=existing.leftX,
                "far marker at X="+markerX+" unexpectedly snapped across space");
            check(LiftRoomContext.reference(t,1,markerX).isEmpty(),
                "outside the X span is not an existing physical worksite");
        }
        for(int markerX:new int[]{7,8,9,10,11,12,13,14,15}){
            var plan=PlacementSearch.search(universe,t,Kind.ELEVATOR_PHYSICAL,1,markerX,true);
            check(plan.possible()&&plan.leftX()==10,
                "actual overlap of marker or projected X range must align same shaft X="+markerX);
        }
        check(LiftRoomContext.reference(t,1,30).isEmpty(),
            "shaft lookup has no unlimited cross-floor proximity radius");
        // Every one of the 4x12 travel-lane columns must be open at Y0/Y4.
        var plan=RoomTemplate.layout(Kind.ELEVATOR_PHYSICAL,10,80,0);
        for(int x=11;x<=14;x++)for(int z=GridLiftCabin.TRAVEL_Z;
            z<=GridLiftCabin.TRAVEL_Z+GridLiftCabin.DOCK_OFFSET+GridLiftCabin.DEPTH-1;z++){
            check(plan.get(new Pos(x,80,z))==Material.FREE,"no fixed hatch floor at Z"+z);
            check(plan.get(new Pos(x,84,z))==Material.FREE,"no fixed hatch ceiling at Z"+z);
            for(int dy=1;dy<4;dy++)
                check(plan.get(new Pos(x,80+dy,z))==Material.FREE,
                    "three free standing-height cells at Z"+z);
            check(LiftConstruction.hatch(t,existing,new Pos(x,80,t.frontZ()+z)),"bottom cell is part of lift hatch");
            check(LiftConstruction.hatch(t,existing,new Pos(x,84,t.frontZ()+z)),"top cell is part of lift hatch");
            check(LiftConstruction.approvedShaftOpening(t,new Pos(x,80,t.frontZ()+z),Material.FLOOR,Material.AIR),
                "physical terminal may stay uncapped at floor");
            check(LiftConstruction.approvedShaftOpening(t,new Pos(x,84,t.frontZ()+z),Material.CEILING,Material.AIR),
                "physical terminal may stay uncapped at roof");
        }
        check(!LiftConstruction.hatch(t,existing,new Pos(10,80,t.frontZ()+6)),
            "stationary side wall is NOT a moving lane hatch");
        // The adapter must build only the target floor for an existing shaft,
        // and never delete roof/floor of a parked real cabin as 'shell caps'.
        String adapter=source("minecraft/SimBlockTowerMod.java");
        String runtime=source("minecraft/PhysicalLiftRuntime.java");
        String construction=source("core/LiftConstruction.java");
        check(adapter.contains("?List.of(base.floor()+delta)")
                &&adapter.contains("LiftConstruction.selectedFloors(base.floor(),delta,tower.maxFloors)"),
            "existing physical stop is NOT rebuilt during Build Above/Below");
        check(adapter.contains("marker.kind==Kind.ELEVATOR_PHYSICAL||linked"),
            "physical lift never creates a stationary terminal slab");
        String guard="previousPilot.movingSurfaceAt(at,world.read(at))";
        check(adapter.split(java.util.regex.Pattern.quote(guard),-1).length>=3,
            "both new-room and old-neighbor hatch passes protect the real car roof/deck");
        check(runtime.contains("openPurchasedTravelLane(found)"),
            "a saved cabin is revalidated against ALL newly purchased stops");
        check(runtime.contains("for(int z=z0;z<=z0+GridLiftCabin.DOCK_OFFSET+GridLiftCabin.DEPTH-1;z++)"),
            "restart checks full horizontal journey, not only rear vertical lane");
        check(runtime.contains("!level.getBlockState(item.getKey()).equals(item.getValue())")
                &&runtime.contains("Lift extension preflight rolled back"),
            "changes during shaft-cap removal rollback safely");
        check(runtime.contains("lastStepIssue=reason")
                &&runtime.contains("Foreign block ahead of moving cabin at"),
            "motor failure identifies the exact block position");
        check(runtime.contains("queue.abandonAll()")
                &&runtime.contains("Elevator stopped. You can move freely"),
            "blocked motor releases controls, does not force player back to the seat");
        check(construction.contains("LiftRoomContext.markerOrProjectionOverlaps(tower,kind,markerX,r.leftX)"),
            "alignment requires physical overlap, never nearest lift anywhere");
        check(adapter.contains("Lift cannot start: "+"\"+runtime.issue()"),
            "unavailable elevator reports actual fault, not misleading missing floors");
        // Parse all recently edited source files, catching broken Java syntax.
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        check(compiler!=null,"JDK javac required");
        DiagnosticCollector<JavaFileObject> diagnostics=new DiagnosticCollector<>();
        try(StandardJavaFileManager fm=compiler.getStandardFileManager(diagnostics,null,null)){
            var files=fm.getJavaFileObjectsFromStrings(List.of(
                "src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java",
                "src/main/java/com/simblocktower/minecraft/PhysicalLiftRuntime.java",
                "src/main/java/com/simblocktower/core/LiftConstruction.java",
                "src/main/java/com/simblocktower/core/PlacementSearch.java"));
            JavacTask task=(JavacTask)compiler.getTask(null,fm,diagnostics,List.of("-proc:none"),null,files);
            for(var unused:task.parse())checks++;
        }
        check(diagnostics.getDiagnostics().stream().noneMatch(d->d.getKind()==Diagnostic.Kind.ERROR),
            "Java syntax errors in R722: "+diagnostics.getDiagnostics());
        System.out.println("PASS "+checks+" R7.22 overlap, shaft continuity, cabin preservation, error recovery and parser checks");
    }
}
