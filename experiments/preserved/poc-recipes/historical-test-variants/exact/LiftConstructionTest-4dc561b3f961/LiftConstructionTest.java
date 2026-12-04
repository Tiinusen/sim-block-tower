import java.util.*;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.RoomTemplate.Kind;

public final class LiftConstructionTest {
 static int checks;
 static void ok(boolean b,String message){checks++;if(!b)throw new AssertionError(message);}
 public static void main(String[] args){
  for(Kind type:List.of(Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_EXPRESS)){
   var t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Shaft budget",new Pos(0,80,0),100000,100);
   t.minX=-100;t.maxX=200;
   int expected=type==Kind.ELEVATOR_SERVICE?16:8;
   int seats=type==Kind.ELEVATOR_SERVICE?11:type==Kind.ELEVATOR_STANDARD?21:42;
   ok(LiftCabinProfile.of(type).passengerCapacity()==seats,"explicit seat limit "+type);
   for(int i=0;i<expected;i++){
     int left=10+i*5;ok(LiftConstruction.shaftSlotAvailable(t,type,left),"shaft slot "+i);
     var sh=new ElevatorSystem.Shaft(UUID.randomUUID(),type,0,99,0);sh.anchorX=LiftConstruction.anchor(type,left);t.shafts.put(sh.id,sh);
   }
   ok(!LiftConstruction.shaftSlotAvailable(t,type,150),"no extra shaft "+type);
   ok(LiftConstruction.shaftSlotAvailable(t,type,10),"existing shaft extends at limit");
   ok(!PlacementSearch.inspect(null,t,type,0,150,1).possible(),"placement respects limit");
   ok(LiftConstruction.shaftSlotAvailable(t,type==Kind.ELEVATOR_SERVICE?Kind.ELEVATOR_STANDARD:Kind.ELEVATOR_SERVICE,150),"independent type allocation");
   ok(LiftCabinProfile.of(type).maxCars()==8,"unchanged max cars per shaft");
  }
  for(int i=0;i<12;i++)ok(LiftConstruction.maxCars(i)==Math.min(8,i*2),"cab cap floors "+i);
  var world=new Universe();var tower=world.create(UUID.randomUUID(),"Lift test",new Pos(0,80,0),-64,1088);
  tower.minX=-20;tower.maxX=20;
  Kind k=Kind.ELEVATOR_STANDARD;
  Room f0=new Room(UUID.randomUUID(),k,6,0);f0.status=Status.ACTIVE;tower.rooms.put(f0.id,f0);
  // The lower shell provides structural support for the aligned upper room.
  for(int x=6;x<6+k.width;x++)tower.shellColumns.computeIfAbsent(0,ignored->new TreeSet<>()).add(x);
  // Next floor can align on the exact same X, independent of the marker X.
  var plan=PlacementSearch.search(world,tower,k,1,15,true);
  ok(plan.possible()&&plan.leftX()==6,"elevator did not snap to active lower shaft");
  ok(LiftConstruction.anchor(k,plan.leftX())==LiftConstruction.anchor(k,f0.leftX),"shaft anchor drift");
  var shaft=new ElevatorSystem.Shaft(UUID.randomUUID(),k,0,15,1);
  shaft.anchorX=LiftConstruction.anchor(k,6);tower.shafts.put(shaft.id,shaft);
  ok(LiftConstruction.serviceFloors(tower,shaft).equals(new TreeSet<>(Set.of(0))),"only active floor 0 allowed");
  shaft.addCar(1);ok(shaft.cars.size()==2,"1 floor: 2 cabins");
  try{shaft.addCar(1);throw new AssertionError("exceeded 2");}catch(IllegalStateException expected){checks++;}
  Room f1=new Room(UUID.randomUUID(),k,6,1);f1.status=Status.ACTIVE;tower.rooms.put(f1.id,f1);
  ok(LiftConstruction.serviceFloors(tower,shaft).size()==2,"2 operational floors");
  shaft.addCar(2);shaft.addCar(2);ok(shaft.cars.size()==4,"2 floors: 4 cabins");
  try{shaft.addCar(2);throw new AssertionError("exceeded 4");}catch(IllegalStateException expected){checks++;}
  UUID called=shaft.callHall(1);ok(called!=null,"hall call must dispatch to cabin");
  ok(shaft.cars.stream().anyMatch(c->c.stops.contains(1)),"hall stop must be queued");
  ok(LiftConstruction.selectedFloors(1,-1,100).equals(List.of(1,0)),"-1 selector");
  ok(LiftConstruction.selectedFloors(1,0,100).equals(List.of(1)),"0 selector");
  ok(LiftConstruction.selectedFloors(1,1,100).equals(List.of(1,2)),"+1 selector");
  ok(LiftConstruction.selectedFloors(0,-1,100).equals(List.of(0,-1)),"B1 adjacent selector");
  try{LiftConstruction.selectedFloors(-1,-1,100);throw new AssertionError("B2 selected");}
  catch(IllegalArgumentException expected){checks++;}
  var solo=new ElevatorSystem.Shaft(UUID.randomUUID(),k,0,15,1);
  UUID rider=UUID.randomUUID();
  var first=solo.request(rider,0,1);
  first.phase=ElevatorSystem.TripPhase.CANCELLED;
  var again=solo.request(rider,0,1);
  ok(!again.id.equals(first.id),"Cancelled trips must permit reboarding later");
  for(Kind regular:List.of(Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_SERVICE)){
   for(int n=0;n<=10;n++)ok(LiftConstruction.fleetMaxCars(regular,n,n)==Math.min(8,n),"regular physical cap "+n);
  }
  var express=new ElevatorSystem.Shaft(UUID.randomUUID(),Kind.ELEVATOR_EXPRESS,0,15,0);
  express.anchorX=LiftConstruction.anchor(express.kind,-10);tower.shafts.put(express.id,express);
  ok(LiftConstruction.fleetMaxCars(tower,express)==0,"unbuilt express has no capacity");
  var lobby=new Room(UUID.randomUUID(),express.kind,-10,0);lobby.status=Status.ACTIVE;lobby.everActive=true;tower.rooms.put(lobby.id,lobby);
  ok(LiftConstruction.fleetMaxCars(tower,express)==1,"express lobby alone");
  var upper=new Room(UUID.randomUUID(),express.kind,-10,15);tower.rooms.put(upper.id,upper);
  ok(LiftConstruction.fleetMaxCars(tower,express)==1,"uncommissioned endpoint does not grant cars");
  upper.status=Status.ACTIVE;upper.everActive=true;
  ok(LiftConstruction.fleetMaxCars(tower,express)==8,"lobby to 15 grants all eight cars");
  express.disabledStops.add(15);upper.status=Status.INVALID;
  ok(LiftConstruction.fleetMaxCars(tower,express)==8,"maintenance does not reduce ownership limit");
  var registry=ThreeLaneLiftTraffic.Registry.forShaft(express.kind,80,List.of(0,15));
  ok(registry.limit()==8,"express registry uses identical cap");
  for(int i=0;i<8;i++)ok(registry.purchaseDormant(UUID.randomUUID()),"express purchase "+i);
  ok(!registry.purchaseDormant(UUID.randomUUID()),"ninth car refused");
  ok(ThreeLaneLiftTraffic.Registry.forShaft(express.kind,80,List.of(-1,0)).limit()==2,"short basement span stays two");
  var basement=new ElevatorSystem.Shaft(UUID.randomUUID(),express.kind,-1,0,0);
  basement.anchorX=LiftConstruction.anchor(express.kind,11);
  var bLobby=new Room(UUID.randomUUID(),express.kind,11,0);bLobby.status=Status.ACTIVE;tower.rooms.put(bLobby.id,bLobby);
  var b1=new Room(UUID.randomUUID(),express.kind,11,-1);tower.rooms.put(b1.id,b1);
  ok(LiftConstruction.fleetMaxCars(tower,basement)==1,"unbuilt basement does not increase cap");
  b1.status=Status.ACTIVE;b1.everActive=true;
  ok(LiftConstruction.fleetMaxCars(tower,basement)==2,"commissioned B1 plus lobby allows two, not eight");
  var above=new ElevatorSystem.Shaft(UUID.randomUUID(),express.kind,-1,15,0);
  above.anchorX=basement.anchorX;
  var bUpper=new Room(UUID.randomUUID(),express.kind,11,15);bUpper.status=Status.ACTIVE;tower.rooms.put(bUpper.id,bUpper);
  ok(LiftConstruction.fleetMaxCars(tower,above)==8,"B1 to 15 remains capped at eight");
  ok(ThreeLaneLiftTraffic.Registry.forShaft(express.kind,80,List.of(15,30)).limit()==8,"an upper 15-floor express extension also allows eight");
  ok(ThreeLaneLiftTraffic.Registry.forShaft(express.kind,80,List.of(-1,0,15)).limit()==8,"basement plus express span never exceeds eight");
  // Production purchase with registration bounds wider than actual stops.
  for(Kind type:List.of(Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_EXPRESS)){
   var t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Upper",new Pos(0,80,0),100000,100);
   t.minX=-30;t.maxX=30;
   int left=8, low=type==Kind.ELEVATOR_EXPRESS?15:2, high=type==Kind.ELEVATOR_EXPRESS?30:3;
   var s=new ElevatorSystem.Shaft(UUID.randomUUID(),type,0,99,0);s.anchorX=LiftConstruction.anchor(type,left);t.shafts.put(s.id,s);
   Room firstLanding=new Room(UUID.randomUUID(),type,left,low);firstLanding.status=Status.ACTIVE;firstLanding.everActive=true;t.rooms.put(firstLanding.id,firstLanding);
   var purchased=LiftConstruction.purchaseFleetCar(t,s);ok(purchased.currentFloor()==low&&purchased.config.home==low,"first purchase starts at built upper stop "+type);
   Room next=new Room(UUID.randomUUID(),type,left,high);next.status=Status.ACTIVE;next.everActive=true;t.rooms.put(next.id,next);
   var extra=LiftConstruction.purchaseFleetCar(t,s);ok(extra.currentFloor()==low,"extra purchase uses real stop "+type);
   s.disabledStops.add(low);ok(LiftConstruction.repairUnplacedFleetCars(t,s)==0&&purchased.currentFloor()==low,"disabled parking is NOT phantom");s.disabledStops.clear();
   int otherLeft=left-type.width-1;var other=new ElevatorSystem.Shaft(UUID.randomUUID(),type,0,99,0);other.anchorX=LiftConstruction.anchor(type,otherLeft);t.shafts.put(other.id,other);
   Room otherRoom=new Room(UUID.randomUUID(),type,otherLeft,high);otherRoom.status=Status.ACTIVE;otherRoom.everActive=true;t.rooms.put(otherRoom.id,otherRoom);
   ok(LiftConstruction.purchaseFleetCar(t,other).currentFloor()==high,"adjacent independent shaft "+type);
   var legacy=new ElevatorSystem.Shaft(UUID.randomUUID(),type,0,99,0);legacy.anchorX=s.anchorX;
   legacy.addCar();legacy.addCar();legacy.addCar();legacy.addCar();
   var phantom=legacy.cars.get(0);phantom.config.home=high;
   var previouslyPhysical=legacy.cars.get(1);previouslyPhysical.fleetDeckY=80;
   var wreck=legacy.cars.get(2);wreck.fleetMaterialized=true;
   var outOfService=legacy.cars.get(3);outOfService.phase=ElevatorSystem.Phase.OUT_OF_SERVICE;
   ok(LiftConstruction.repairUnplacedFleetCars(t,legacy)==1,"only never placed phantom repaired "+type);
   ok(phantom.currentFloor()==low&&phantom.config.home==high,"preserve configured home, correct initial origin");
   ok(previouslyPhysical.currentFloor()==0&&wreck.currentFloor()==0&&outOfService.currentFloor()==0,"historical cars untouched");
   ok(LiftConstruction.repairUnplacedFleetCars(t,legacy)==0,"repair idempotent");
  }
  System.out.println("PASS "+checks+" shaft alignment, service and 2/4/6/8 car limits");
 }
}
