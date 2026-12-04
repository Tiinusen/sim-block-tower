import java.nio.file.*;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.RoomTemplate.*;
import java.util.*;
/** Source guard only; NOT Java 25 / NeoForge type-check. */
public final class R77ElevatorSourceAudit {
 static int checks;
 static void ok(boolean b,String msg){checks++;if(!b)throw new AssertionError(msg);}
 public static void main(String[] args) throws Exception{
  String src=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
  for(String needle:List.of("private int buildLiftBatch(","LiftConstruction.selectedFloors(",
    "purchaseComponent(player,tower,src.getLevel(),desired,coinsPerBlock,",
    "private int callPhysicalLift(","private void updatePhysicalCabins(",
    "EntityTypes.OAK_BOAT.create(level,EntitySpawnReason.COMMAND)",
    "player.getVehicle()!=cabin","elevator_cabin","showPhysicalDestinations",
    "int limit=LiftConstruction.maxCars(active);",
    "new PassengerRide(tower.id,shaft.id,ticket.id,player.blockPosition())",
    "ticket.phase=ElevatorSystem.TripPhase.CANCELLED","recycleSalvagedBlocks(player,recyclable)",
    "originals.get(at)","vehicle.setPos(shaft.anchorX+1.0"))
   ok(src.contains(needle),"Missing elevator safety/interface contract: "+needle);
  ok(!src.contains("player.teleportTo("),"Passenger teleport must not exist");
  ok(src.contains("if(!shaft.cars.isEmpty())throw new IllegalStateException"),
      "Extra physical car purchase must be locked before collisions exist");
  var r=RoomTemplate.layout(Kind.ELEVATOR_STANDARD,10,80,0);
  ok(r.get(new Pos(11,81,8))==Material.FREE,"passable cabin entrance missing");
  for(int x:List.of(11,12))for(int z:List.of(6,7)){
    ok(r.get(new Pos(x,80,z))==Material.FREE,"lower shaft slab obstructs moving cabin");
    ok(r.get(new Pos(x,84,z))==Material.FREE,"upper shaft slab obstructs moving cabin");
  }
  ok(r.get(new Pos(11,80,5))==Material.FLOOR,"shaft clearance extended into unrelated floor");
  ok(r.get(new Pos(11,84,8))==Material.CEILING,"shaft clearance extended into walkway ceiling");
  for(String name:List.of("elevator_cabin.json","elevator_room_construction.json")){
    String j=Files.readString(Path.of("src/main/resources/data/simblocktower/dialog",name));
    ok(j.contains("multi_action")&&j.contains("run_command"),"Elevator HUD missing "+name);
  }
  String batch=Files.readString(Path.of("src/main/resources/data/simblocktower/dialog/elevator_room_construction.json"));
  ok(batch.contains("\"start\": -1")&&batch.contains("\"end\": 1"),"Floor range -1..+1 missing");
  System.out.println("PASS "+checks+" physical elevator/source/shaft opening assertions (not full NeoForge compile)");
 }
}
