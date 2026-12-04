import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.TowerWorld.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Executable, no-Minecraft-type regressions for R7.14 station maintenance.
 * Source-level checks below are explicitly not NeoForge type compilation.
 */
public final class R714MaintenanceAndDispatchTest {
    private static int checks;
    private static void check(boolean yes,String why){checks++;if(!yes)throw new AssertionError(why);}
    private static class Port implements GridLiftCabin.WorldPort {
        int steps, openedAtDisabled;
        final List<Integer> opened=new ArrayList<>();
        final Set<Integer> forbidden=new HashSet<>();
        public boolean doorwayClear(int floor){return true;}
        public boolean doors(int floor,boolean open){
            if(open){opened.add(floor);if(forbidden.contains(floor))openedAtDisabled++;}
            return true;
        }
        public boolean step(GridLiftCabin.Pose from,GridLiftCabin.Pose to,Set<UUID> riders){
            check(Math.abs(from.y()-to.y())+Math.abs(from.zOffset()-to.zOffset())==1,
                "cabins cannot jump across multiple cells");
            steps++;
            return true;
        }
    }
    private static void run(GridLiftCabin motor,Port port,int ticks){for(int t=0;t<ticks;t++)motor.tick(port);}
    public static void main(String[] args)throws Exception {
        Universe world=new Universe();
        Tower tower=world.create(UUID.randomUUID(),"Maintenance",new Pos(0,80,0),-64,1000);
        tower.minX=-10;tower.maxX=20;
        Room r0=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,2,0);
        Room r1=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,2,1);
        Room r2=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,2,2);
        r0.status=r1.status=r2.status=Status.ACTIVE;
        r0.everActive=r1.everActive=r2.everActive=true;
        tower.rooms.put(r0.id,r0);tower.rooms.put(r1.id,r1);tower.rooms.put(r2.id,r2);
        ElevatorSystem.Shaft shaft=new ElevatorSystem.Shaft(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,0,5,0);
        shaft.anchorX=LiftConstruction.anchor(Kind.ELEVATOR_PHYSICAL,2);
        tower.shafts.put(shaft.id,shaft);
        check(shaft.cars.isEmpty(),"new shaft should be empty before first cabin purchase");
        check(LiftConstruction.builtFloors(tower,shaft).equals(new TreeSet<>(Set.of(0,1,2))),
            "three purchased floors must be considered structural even without cars");
        check(LiftConstruction.serviceFloors(tower,shaft).size()==3,"three active stops");
        check(LiftConstruction.maxCars(3)==6,"per-floor fleet formula unchanged");
        shaft.disabledStops.add(1);
        check(LiftConstruction.serviceFloors(tower,shaft).equals(new TreeSet<>(Set.of(0,2))),
            "disabled floor no longer callable");
        check(LiftConstruction.builtFloors(tower,shaft).contains(1),"disabled floor still exists physically");
        check(!LiftStationPolicy.maintenanceDoorAllowed(LiftConstruction.serviceFloors(tower,shaft),0,false,false),
            "active floor doors never opened manually");
        check(LiftStationPolicy.maintenanceDoorAllowed(LiftConstruction.serviceFloors(tower,shaft),1,false,false),
            "disabled empty stop may open for maintenance");
        check(!LiftStationPolicy.maintenanceDoorAllowed(LiftConstruction.serviceFloors(tower,shaft),1,true,false),
            "cannot open maintenance gate where cabin is docked");
        check(!LiftStationPolicy.maintenanceDoorAllowed(LiftConstruction.serviceFloors(tower,shaft),1,false,true),
            "cannot open maintenance gate on top of rider");
        check(LiftStationPolicy.nearest(List.of(0,2),1).orElseThrow()==0,
            "tied nearest safe station picks lower floor deterministically");
        check(LiftStationPolicy.disposition(List.of(2),2,true)
            ==LiftStationPolicy.Disposition.DRAIN_THEN_DISABLE,
            "occupied last stop must drain before full shutdown");
        check(LiftStationPolicy.disposition(List.of(2),2,false)
            ==LiftStationPolicy.Disposition.DISABLE_NOW,
            "empty last stop can turn off without waiting");
        UUID rider=UUID.randomUUID(),waiting=UUID.randomUUID(),other=UUID.randomUUID();
        LiftPassengerQueue queue=new LiftPassengerQueue(0,3,2,10);
        queue.enqueue(rider,0,1);
        check(queue.confirmBoarding(rider,0,true,true),"real boarding required");
        queue.enqueue(waiting,1,2);
        queue.enqueue(other,2,1);
        check(queue.cancelAffectedWaiting(1).size()==2,
            "stop shutdown cancels both its waiting riders and remote requests to it");
        var reroute=queue.divertRiders(1,List.of(0,2));
        check(reroute.get(rider)==0,"rider diverted to nearest enabled stop");
        check(queue.ticket(rider).orElseThrow().status()==LiftPassengerQueue.Status.RIDING,
            "diversion may not mark a rider arrived");
        check(!queue.confirmExit(rider,1,true,true),"disabled destination cannot complete trip");
        check(queue.confirmExit(rider,0,true,true),"physically verified exit completes rerouted trip");
        // Ensure an empty cabin physically departs a disabled station rather
        // than teleporting to the new parking floor.
        LiftPassengerQueue idle=new LiftPassengerQueue(0,2,2,5);
        GridLiftCabin motor=new GridLiftCabin(80,0,2,0,idle);
        Port port=new Port();
        motor.parkAt(2);
        run(motor,port,2000);
        check(motor.state()==GridLiftCabin.State.PARKED_CLOSED&&motor.docked()&&motor.floor()==2,
            "empty car must reach new parking floor and close doors");
        check(port.steps>=20,"real 5+5 vertical and 5+5 docking steps required");
        check(!port.opened.contains(2),"reparking must not open doors without waiting riders");
        int priorSteps=port.steps;
        motor.parkAt(0);run(motor,port,2000);
        check(motor.floor()==0&&motor.state()==GridLiftCabin.State.PARKED_CLOSED,
            "empty car can leave a newly disabled station");
        check(port.steps>priorSteps,"return is physical, not an instant snap");
        // Critical race: shutdown destination WHILE the car is approaching a dock.
        LiftPassengerQueue mid=new LiftPassengerQueue(0,2,2,5);
        UUID traveller=UUID.randomUUID();
        mid.enqueue(traveller,2,0);
        GridLiftCabin moving=new GridLiftCabin(80,0,2,0,mid);
        Port midPort=new Port();
        for(int i=0;i<2000&&moving.state()!=GridLiftCabin.State.DOCKING;i++)moving.tick(midPort);
        check(moving.state()==GridLiftCabin.State.DOCKING&&moving.floor()==2,
            "precondition: moving cabin on approach to targeted floor");
        check(mid.cancelAffectedWaiting(2).size()==1,"call is cancelled at disabled station");
        midPort.forbidden.add(2);
        moving.parkAt(0);
        run(moving,midPort,2500);
        check(midPort.openedAtDisabled==0,"disabled dock must NEVER open after withdrawn call");
        check(moving.state()==GridLiftCabin.State.PARKED_CLOSED&&moving.floor()==0,
            "cancelled dock backs out and physically returns to safe parking");
        // Persistence: empty shafts and disabled stations survive restart.
        Path file=Files.createTempFile("sbt-r714-save-",".dat");
        try{
            BinaryStore.save(file,world);
            var reloaded=BinaryStore.load(file);
            ElevatorSystem.Shaft copy=reloaded.towers.get(tower.id).shafts.get(shaft.id);
            check(copy.cars.isEmpty(),"saved empty shaft must NOT auto-purchase a cabin");
            check(copy.disabledStops.equals(new TreeSet<>(Set.of(1))),
                "disabled stations must persist across load");
            check(LiftConstruction.serviceFloors(reloaded.towers.get(tower.id),copy).size()==2,
                "reloaded station gating uses saved disabled floors");
        }finally{Files.deleteIfExists(file);Files.deleteIfExists(file.resolveSibling(file.getFileName()+".bak"));}
        // Source contract checks are useful but cannot verify a real client.
        String mod=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        String runtime=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/PhysicalLiftRuntime.java"));
        String view=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/MinecraftWorldView.java"));
        check(mod.contains("repairLiftButton("),"repair action wired in mod");
        check(mod.contains("toggleLiftMaintenanceDoor("),"maintenance interaction wired in mod");
        check(mod.contains("if(!work.shaft().disabledStops.contains(floor)"),"active door guard wired");
        check(mod.contains("previousPilot.safeToExtend()"),"draining runtime not torn down mid-ride");
        check(runtime.contains("pendingFinalShutdown"),"last-floor drain logic in live bridge");
        check(runtime.contains("inspectShaftAndStations("),"server scans reserved shaft periodically");
        check(runtime.contains("autoDisabled.remove(floor);"),"re-enabled obstructed station can be automatically stopped again");
        check(runtime.contains("r.status==Status.ACTIVE||r.everActive"),"damaged lowest station does not prevent selecting this shaft geometry");
        check(Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/LiftIronDoorActuator.java")).contains("Blocks.IRON_DOOR.defaultBlockState()"),"automatic iron door models in shared actuator");
        check(view.contains("approvedOpenElevatorDoor("),"open doors do not corrupt room validation");
        System.out.println("PASS "+checks+" R7.14 independent stations, queued reroute, mid-dock cancellation, persistence, maintenance contracts");
    }
}
