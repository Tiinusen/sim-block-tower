import com.simblocktower.core.*;
import com.simblocktower.core.RoomTemplate.Kind;
import java.util.*;
/** Exact live timeline and cabin controller, deterministic fake world. */
public class R729FleetIntegrationTest {
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);}
 static class Car implements GridLiftCabin.WorldPort {
  final UUID id=UUID.randomUUID(),rider=UUID.randomUUID(); final int f,t,h;
  final LiftPassengerQueue q=new LiftPassengerQueue(-1,20,3,8); final GridLiftCabin m;
  boolean active,retired,door,arrived; FleetTimeline.Pose before,next;
  Car(int f,int t,int h){this.f=f;this.t=t;this.h=h;m=new GridLiftCabin(64,-1,20,h,q,8,4);q.enqueue(rider,f,t);m.scheduleRoute(List.of(f,t,h));}
  FleetTimeline.Route route(){return new FleetTimeline.Route(id,List.of(f,t),h);}
  FleetTimeline.Pose pose(){var p=m.pose();return active?new FleetTimeline.Pose(p.y(),p.zOffset()):null;}
  public boolean doorwayClear(int f){return true;}
  public boolean doors(int f,boolean open){door=open;return true;}
  public boolean canStep(GridLiftCabin.Pose a,GridLiftCabin.Pose b){return Objects.equals(before,new FleetTimeline.Pose(a.y(),a.zOffset()))&&Objects.equals(next,new FleetTimeline.Pose(b.y(),b.zOffset()));}
  public boolean step(GridLiftCabin.Pose a,GridLiftCabin.Pose b,Set<UUID> r){ok(!door,"move while open");return true;}
  void tick(){if(before==null&&next!=null&&!active&&!retired)active=true;if(!active)return;m.tick(this);ok(m.state()!=GridLiftCabin.State.BLOCKED,m.error());if(door){if(m.floor()==f&&!q.waitingAt(f).isEmpty()){ok(q.confirmBoarding(rider,f,true,true),"boarding");m.boardingActivity();}if(m.floor()==t&&!q.riding().isEmpty()){ok(q.confirmExit(rider,t,true,true),"exit");m.boardingActivity();arrived=true;}}if(before!=null&&next==null&&m.routeComplete()){ok(q.riding().isEmpty()&&!door&&m.floor()==h,"empty only at home");active=false;retired=true;}}
 }
 record Result(int ticks,int slots,int peak){}
 static Result run(List<Car> cars){var s=FleetTimeline.plan(cars.stream().map(Car::route).toList(),64);int ticks=0,peak=0;for(int slot=1;slot<=s.slots();slot++){for(Car c:cars){c.before=s.at(c.id,slot-1);c.next=s.at(c.id,slot);}for(int a=0;a<cars.size();a++)for(int b=a+1;b<cars.size();b++){Car x=cars.get(a),y=cars.get(b);ok(!FleetTimeline.conflicts(x.before,x.next,y.before,y.next),"swept collision");}boolean done=false;for(int wait=0;wait<1500&&!done;wait++){ticks++;for(Car c:cars)c.tick();peak=Math.max(peak,(int)cars.stream().filter(c->c.active).count());done=cars.stream().allMatch(c->Objects.equals(c.pose(),c.next));}ok(done,"slot stalled "+slot+" "+cars.stream().map(c->c.m.state()+":"+c.m.pose()+" -> "+c.next).toList());}for(Car c:cars)ok(c.arrived&&c.retired,"rider not delivered or car not retired");return new Result(ticks,s.slots(),peak);}
 public static void main(String[] args) throws Exception{
  for(Kind k:List.of(Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_EXPRESS)){ok(k.fleetElevator(),"shared kind");ok(LiftCabinProfile.of(k).maxCars()==8,"8 cars");}
  ok(!Kind.ELEVATOR_PHYSICAL.availableToBuild(),"pilot retired");ok(LiftStopRules.extension(Kind.ELEVATOR_EXPRESS,0,1,100).size()==15,"express through shaft");ok(LiftStopRules.extension(Kind.ELEVATOR_EXPRESS,15,-1,100).getLast()==0,"express reverse");ok(LiftStopRules.spanAllowed(Kind.ELEVATOR_STANDARD,-1,28)&&!LiftStopRules.spanAllowed(Kind.ELEVATOR_SERVICE,-1,29),"30-floor span");
  FleetCarConfig config=new FleetCarConfig();var floors=List.of(0,1,2);config.direction=FleetCarConfig.Direction.UP;ok(config.serves(0,2,floors)&&!config.serves(2,0,floors),"direction");config.setHome(2,floors);config.toggle(0,floors);config.toggle(1,floors);ok(config.stops(floors).equals(new TreeSet<>(List.of(2))),"one stop allowed");try{config.toggle(2,floors);throw new AssertionError("removed last stop");}catch(IllegalStateException expected){}
  var universe=new TowerWorld.Universe();var tower=universe.create(UUID.randomUUID(),"R729",new Geometry.Pos(0,64,0),-64,1088);
  var shaft=new ElevatorSystem.Shaft(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,0,29,2);shaft.anchorX=3;shaft.waitingCarResponseFloors=8;shaft.departureDelaySeconds=12;tower.shafts.put(shaft.id,shaft);
  var owned=shaft.cars.getFirst();owned.config.direction=FleetCarConfig.Direction.DOWN;owned.config.setHome(2,floors);owned.config.toggle(0,floors);
  var tmp=java.nio.file.Files.createTempFile("r729-persistence",".dat");try{BinaryStore.save(tmp,universe);var restored=BinaryStore.load(tmp).towers.get(tower.id).shafts.get(shaft.id);var c=restored.cars.getFirst();ok(restored.cars.size()==2&&c.id.equals(owned.id)&&c.config.direction==FleetCarConfig.Direction.DOWN&&c.config.home.equals(2)&&c.config.allowed.equals(owned.config.allowed),"per-car configuration persisted");ok(restored.waitingCarResponseFloors==8&&restored.departureDelaySeconds==12,"shaft regulation persisted");}finally{java.nio.file.Files.deleteIfExists(tmp);java.nio.file.Files.deleteIfExists(tmp.resolveSibling(tmp.getFileName()+".bak"));}
  for(var kind:List.of(Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_EXPRESS)){
    var layout=RoomTemplate.layout(kind,3,64,0);long doors=layout.values().stream().filter(v->v==RoomTemplate.Material.ELEVATOR_DOOR).count();ok(doors==2L*LiftCabinProfile.of(kind).doorColumns(),"matching door width");
    if(kind==Kind.ELEVATOR_EXPRESS){var through=RoomTemplate.layout(kind,3,64,1);ok(through.keySet().stream().noneMatch(pos->pos.z()>13)&&!through.containsValue(RoomTemplate.Material.ELEVATOR_DOOR),"no extra landing or door on non-stop");}
  }
  int baseline=0;for(int size:new int[]{1,2,4,8}){int ticks=0,slots=0,peak=0;for(int i=0;i<8;i+=size){List<Car> cars=new ArrayList<>();for(int j=i;j<i+size;j++)cars.add(new Car(j%2==0?0:12,j%2==0?12:0,0));Result r=run(cars);ticks+=r.ticks;slots+=r.slots;peak=Math.max(peak,r.peak);}System.out.printf("cars=%d riders=8 ticks=%d slots=%d peak=%d%n",size,ticks,slots,peak);if(size==1)baseline=ticks;else ok(ticks<baseline&&peak>1,"parallel capacity");}
  System.out.println("PASS sparse express, shared home: "+run(List.of(new Car(0,15,0),new Car(15,0,0))));
 }
}
