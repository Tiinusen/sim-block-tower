import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;

/** Real production RoomTemplate and PlacementSearch for a purchased Express
 * shaft from lobby to F15. No phantom middle stop, no unsupported section
 * purchase, and one durable job for the entire physical vertical structure. */
public final class Express15FloorPlanTest {
 static int checks;
 static void ok(boolean v,String label){checks++;if(!v)throw new AssertionError(label);}
 public static void main(String[] args){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Express geometry",new Pos(0,64,8),300000,60);
  t.minX=-25;t.maxX=25;
  var existing=new Room(UUID.randomUUID(),Kind.ELEVATOR_EXPRESS,-12,0);
  existing.status=Status.ACTIVE;existing.everActive=true;t.rooms.put(existing.id,existing);
  var continuation=LiftStopRules.extension(Kind.ELEVATOR_EXPRESS,0,1,t.maxFloors);
  ok(continuation.size()==15 && continuation.getFirst()==1 && continuation.getLast()==15,
    "single lobby-to-F15 express extension has all 15 structural slices");
  var serving=new HashSet<Integer>(continuation);serving.add(0);
  Map<Pos,Material> paid=new LinkedHashMap<>();
  for(int floor:continuation){
   var check=PlacementSearch.inspect(null,t,Kind.ELEVATOR_EXPRESS,floor,-12,1,null,true);
   ok(check.possible()||LiftConstruction.plannedBatchSupport(check,serving),
     "atomic express batch can purchase F"+floor+": "+check.reason());
   var section=new Room(UUID.randomUUID(),Kind.ELEVATOR_EXPRESS,-12,floor);
   Map<Pos,Material> plan=t.plan(section);
   ok(ExpressShaftConstructionPolicy.correctDoors(Kind.ELEVATOR_EXPRESS,floor,plan),
     "only valid Express stop can have doors: F"+floor);
   boolean door=plan.values().stream().anyMatch(m->m==Material.ELEVATOR_DOOR);
   ok(door==(floor==15),"intermediate floor has NO elevator doors: F"+floor);
   for(int dz=1;dz<=Geometry.ROOM_BACK_Z;dz++)for(int dy=0;dy<Geometry.FLOOR_PITCH;dy++){
    int y=Geometry.floorY(t.core.y(),floor)+dy;
    ok(plan.get(new Pos(-12,y,t.frontZ()+dz))!=null,
      "exterior fixed shaft wall must span every block on F"+floor);
   }
   paid.putAll(plan);
  }
  var job=ConstructionOrders.enqueue(t,ConstructionOrders.Type.ELEVATOR,null,1,24000,paid);
  job.liftKind=Kind.ELEVATOR_EXPRESS;
  ok(job.cells.size()>2000&&job.cells.size()<8192,"single bounded paid job spans complete 15-floor shaft");
  ok(ExpressShaftConstructionPolicy.activeFloor(job,t.core.y(),Set.of())==1,"starts bottom-up at F1");
  for(int floor=1;floor<=15;floor++){
   final int prev=floor;
   for(var cell:job.cells)if(ExpressShaftConstructionPolicy.sliceFloor(t.core.y(),cell)<prev)
    job.finished.add(cell.pos());
   ok(ExpressShaftConstructionPolicy.activeFloor(job,t.core.y(),Set.of())==floor,
     "next build stage F"+floor+" without skipping structural slices");
  }
  System.out.println("PASS "+checks+" Express lobby-to-F15 full-geometry and paid-phase assertions; physical cells="+job.cells.size());
 }
}
