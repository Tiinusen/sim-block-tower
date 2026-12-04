import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import java.nio.file.*;
import java.util.*;

/** Pure-Java system invariants for catastrophic lift ownership release.
 * No Minecraft JVM or fake success based only on source snippets.
 */
public final class R717CatastrophicLiftFailureTest {
    private static int checks;
    private static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    private static final class World implements WorldView {
        final Map<Pos,Material> blocks=new HashMap<>();
        final Set<Pos> ownedMoving=new HashSet<>();
        @Override public Material read(Pos p){return blocks.getOrDefault(p,Material.AIR);}
        @Override public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
        @Override public void put(Pos p,Material m){if(m==Material.AIR)blocks.remove(p);else blocks.put(p,m);}
        @Override public boolean approvedMovingElevatorSurface(Pos p,Material actual){
            return ownedMoving.contains(p)&&(actual==Material.FLOOR||actual==Material.CEILING);
        }
    }
    private static Room installed(Tower t, World w,int left,int floor){
        Room room=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,left,floor);
        t.rooms.put(room.id,room);
        for(var cell:t.plan(room).entrySet())
            if(cell.getValue()!=Material.FREE&&cell.getValue()!=Material.AIR)
                w.put(cell.getKey(),cell.getValue());
        check(Builder.validate(t,room,w)==Status.ACTIVE,"complete physical shaft room should validate");
        return room;
    }
    private static Pos structural(Tower tower,Room r){
        return tower.plan(r).entrySet().stream().filter(e->e.getValue()==Material.WALL)
            .map(Map.Entry::getKey).findFirst().orElseThrow();
    }
    public static void main(String[] args)throws Exception {
        Universe universe=new Universe();
        Tower tower=universe.create(UUID.randomUUID(),"Audit",new Pos(0,80,0),-64,1000);
        tower.minX=-32;tower.maxX=40;
        World world=new World();
        Room a=installed(tower,world,10,0);
        Room b=installed(tower,world,10,1);
        Room c=installed(tower,world,10,2);
        ElevatorSystem.Shaft shaft=new ElevatorSystem.Shaft(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,0,15,1);
        shaft.anchorX=LiftConstruction.anchor(Kind.ELEVATOR_PHYSICAL,a.leftX);
        tower.shafts.put(shaft.id,shaft);
        Pos ma=new Pos(10,82,tower.frontZ()+14),mb=new Pos(10,87,tower.frontZ()+14);
        tower.roomMarkers.put(ma,new Tower.Marker(ma,Kind.ELEVATOR_PHYSICAL,a.id));
        tower.roomMarkers.put(mb,new Tower.Marker(mb,Kind.ELEVATOR_PHYSICAL,b.id));
        Pos foreignMarker=new Pos(-10,82,tower.frontZ()+14);
        tower.roomMarkers.put(foreignMarker,new Tower.Marker(foreignMarker,Kind.OFFICE,null));
        Pos ownedInside=new Pos(12,81,tower.frontZ()+4);
        Pos ownedOutside=new Pos(-10,81,tower.frontZ()+4);
        tower.playerPlacedPositions.add(ownedInside);tower.playerPlacedPositions.add(ownedOutside);
        check(LiftLifecycle.inspect(tower,shaft,true)==LiftLifecycle.Decision.KEEP,"three valid stops");
        boolean prematureRejected=false;
        try{LiftLifecycle.detach(tower,shaft,true);}catch(IllegalStateException expected){prematureRejected=true;}
        check(prematureRejected,"a healthy shaft cannot be accidentally detached by a caller");
        shaft.disabledStops.addAll(Set.of(0,1,2));
        check(LiftLifecycle.inspect(tower,shaft,true)==LiftLifecycle.Decision.KEEP,
            "all stops disabled for maintenance is NOT catastrophic structural loss");
        shaft.disabledStops.clear();
        // An incomplete new/never-commissioned build must not be deleted.
        ElevatorSystem.Shaft pending=new ElevatorSystem.Shaft(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,0,15,0);
        pending.anchorX=LiftConstruction.anchor(Kind.ELEVATOR_PHYSICAL,-20);
        tower.shafts.put(pending.id,pending);
        Room pendingBlueprint=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,-20,0);
        tower.rooms.put(pendingBlueprint.id,pendingBlueprint);
        check(LiftLifecycle.inspect(tower,pending,true)==LiftLifecycle.Decision.KEEP,
            "uncommissioned zero-car shaft must survive");
        // Damage at a single station: only this station should fail, not the whole shaft.
        world.put(structural(tower,a),Material.AIR);
        check(Builder.validate(tower,a,world)==Status.INVALID,"destroyed fixed wall makes room INVALID");
        check(LiftLifecycle.inspect(tower,shaft,true)==LiftLifecycle.Decision.KEEP,
            "remaining built stations still own the shaft");
        world.put(structural(tower,b),Material.AIR);
        check(Builder.validate(tower,b,world)==Status.INVALID,"second lost station invalid");
        check(LiftLifecycle.inspect(tower,shaft,true)==LiftLifecycle.Decision.KEEP,
            "the last remaining valid station prevents full detachment");
        // Moving cabin deck in the middle of the height MUST NOT count as damage.
        Pos moving=world.blocks.keySet().stream().filter(p->
            p.x()>=c.leftX+1&&p.x()<=c.leftX+4 &&p.y()==tower.core.y()+2*5+1
            &&tower.plan(c).get(p)==Material.FREE).findFirst().orElse(null);
        if(moving==null){
            moving=tower.plan(c).entrySet().stream().filter(e->e.getValue()==Material.FREE
                &&e.getKey().y()==tower.core.y()+2*5+1).map(Map.Entry::getKey).findFirst().orElseThrow();
        }
        world.put(moving,Material.FLOOR);world.ownedMoving.add(moving);
        check(Builder.validate(tower,c,world)==Status.ACTIVE,
            "live moving Y1 floor must not condemn structurally intact stop");
        world.ownedMoving.clear();
        check(Builder.validate(tower,c,world)==Status.INVALID,
            "same Y1 block without motor authorization is obstruction");
        world.put(moving,Material.AIR);
        check(Builder.validate(tower,c,world)==Status.ACTIVE,"removing obstruction restores station");
        // Final structural loss is the only genuine permanent failure.
        world.put(structural(tower,c),Material.AIR);
        check(Builder.validate(tower,c,world)==Status.INVALID,"last station failed");
        check(LiftLifecycle.inspect(tower,shaft,false)==LiftLifecycle.Decision.WAIT_FOR_LOADED_WORLD,
            "unloaded world may not decommission an installed shaft");
        check(LiftLifecycle.inspect(tower,shaft,true)==LiftLifecycle.Decision.DETACH,
            "all commissioned stations invalid permits detachment");
        boolean rejected=false;
        try{LiftLifecycle.detach(tower,shaft,false);}catch(IllegalStateException expected){rejected=true;}
        check(rejected,"must not detach when world inspection is incomplete");
        Map<Pos,Material> physicalBefore=new HashMap<>(world.blocks);
        LiftLifecycle.Detached detached=LiftLifecycle.detach(tower,shaft,true);
        check(detached.rooms().equals(Set.of(a.id,b.id,c.id)),"all associated rooms forgotten");
        check(detached.markers().equals(Set.of(ma,mb)),"associated markers forgotten, not physically removed");
        check(detached.carIds().equals(Set.of(shaft.cars.getFirst().id)),"registered moving car removed");
        check(detached.releasedBlockMarks()==1,"owned block tags only within failed shaft released");
        check(world.blocks.equals(physicalBefore),"catastrophic detachment must not change ANY world block");
        check(!tower.shafts.containsKey(shaft.id)&&!tower.rooms.containsKey(a.id)
            &&!tower.rooms.containsKey(b.id)&&!tower.rooms.containsKey(c.id),
            "shaft and rooms must be wholly removed from world registration");
        check(tower.shafts.containsKey(pending.id)&&tower.rooms.containsKey(pendingBlueprint.id),
            "neighbor shaft AND its independent blueprint must not be affected");
        check(tower.roomMarkers.containsKey(foreignMarker),"unrelated room marker must remain");
        check(!tower.playerPlacedPositions.contains(ownedInside)
            &&tower.playerPlacedPositions.contains(ownedOutside),
            "orphaned blocks cannot be reclaimed by the nightly cleanup");
        // Passenger tickets are invalidated without any physical relocation.
        LiftPassengerQueue q=new LiftPassengerQueue(0,3,2,16);
        UUID p1=UUID.randomUUID(),p2=UUID.randomUUID();
        q.enqueue(p1,0,2);q.enqueue(p2,0,1);
        check(q.confirmBoarding(p1,0,true,true),"verified rider boarded");
        check(q.abandonAll().equals(Set.of(p1,p2)),"both rider and waiters released");
        check(q.waitingCount()==0&&q.riding().isEmpty()&&q.requestedStops().isEmpty(),
            "destroyed elevator leaves no zombie queue or phantom destinations");
        check(q.abandonAll().isEmpty(),"abandon is idempotent");
        // Repeated randomized model audits: KEEP if ANY valid room, otherwise
        // DETACH only after previous commissioning and full observation.
        Random rng=new Random(717);
        for(int iteration=0;iteration<2500;iteration++){
            Tower t=universe.create(UUID.randomUUID(),"Random",new Pos(iteration*100+100,80,0),-64,1000);
            ElevatorSystem.Shaft sh=new ElevatorSystem.Shaft(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,0,12,0);
            sh.anchorX=LiftConstruction.anchor(Kind.ELEVATOR_PHYSICAL,2);t.shafts.put(sh.id,sh);
            boolean anyActive=false,anyEver=false;
            int count=1+rng.nextInt(7);
            for(int i=0;i<count;i++){
                Room rr=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,2,i);
                rr.status=Status.values()[rng.nextInt(4)];rr.everActive=rng.nextBoolean();
                if(rr.status==Status.ACTIVE){rr.everActive=true;anyActive=true;}
                anyEver|=rr.everActive;t.rooms.put(rr.id,rr);
            }
            var state=LiftLifecycle.inspect(t,sh,true);
            check(state==(anyActive||!anyEver?LiftLifecycle.Decision.KEEP:LiftLifecycle.Decision.DETACH),
                "randomized status truth table #"+iteration);
            check(LiftLifecycle.inspect(t,sh,false)==LiftLifecycle.Decision.WAIT_FOR_LOADED_WORLD,
                "unloaded world always defers #"+iteration);
        }
        // An orphaned saved car with no room is an actual orphan and may be
        // retired; a zero-car, never-built reservation must remain intact.
        Tower isolated=universe.create(UUID.randomUUID(),"Orphan",new Pos(1000000,80,0),-64,1000);
        ElevatorSystem.Shaft orphan=new ElevatorSystem.Shaft(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,0,15,1);
        isolated.shafts.put(orphan.id,orphan);
        check(LiftLifecycle.inspect(isolated,orphan,true)==LiftLifecycle.Decision.DETACH,
            "saved car without any attached room must never retain shaft ownership");
        check(LiftLifecycle.inspect(isolated,orphan,false)==LiftLifecycle.Decision.WAIT_FOR_LOADED_WORLD,
            "unknown world still defers orphan removal");
        check(LiftLifecycle.detach(isolated,orphan,true).carIds().size()==1,
            "orphan car registration is removed, without a block mutation");
        // Debouncing must survive only CONSECUTIVE full observations.
        LiftFailureDebounce debounce=new LiftFailureDebounce();
        UUID doomed=UUID.randomUUID(),healthy=UUID.randomUUID();
        check(!debounce.confirmed(doomed,LiftLifecycle.Decision.DETACH),
            "first failed inspection is provisional");
        check(!debounce.confirmed(doomed,LiftLifecycle.Decision.WAIT_FOR_LOADED_WORLD),
            "an unloaded-chunk interruption resets suspicion");
        check(!debounce.confirmed(doomed,LiftLifecycle.Decision.DETACH),
            "first failure after unload must not decommission");
        check(!debounce.confirmed(doomed,LiftLifecycle.Decision.KEEP),
            "a repaired floor resets the catastrophic counter");
        check(!debounce.confirmed(doomed,LiftLifecycle.Decision.DETACH),
            "failure after repair needs a second observation");
        check(!debounce.confirmed(healthy,LiftLifecycle.Decision.DETACH),
            "interleaved shafts have independent counters");
        check(debounce.confirmed(doomed,LiftLifecycle.Decision.DETACH),
            "second consecutive verified failure confirms the crash");
        check(debounce.confirmed(doomed,LiftLifecycle.Decision.DETACH),
            "confirmed result is stable until explicitly forgotten");
        debounce.forget(doomed);
        check(!debounce.confirmed(doomed,LiftLifecycle.Decision.DETACH),
            "deleted identity cannot inherit the previous failure streak");
        debounce.clear();
        check(!debounce.confirmed(healthy,LiftLifecycle.Decision.DETACH),
            "server restart clears stale suspicion");
        // Persistence: once gone, deleted ownership does NOT reappear on reload.
        Path save=Files.createTempFile("sbt-r717-failure",".dat");
        try{
            BinaryStore.save(save,universe);
            Tower reloaded=BinaryStore.load(save).towers.get(tower.id);
            check(!reloaded.shafts.containsKey(shaft.id),"orphan shaft does not return after restart");
            check(!reloaded.rooms.containsKey(a.id)&&!reloaded.roomMarkers.containsKey(ma),
                "damaged room/marker ownership stays forgotten on disk");
        }finally{Files.deleteIfExists(save);Files.deleteIfExists(save.resolveSibling(save.getFileName()+".bak"));}
        String adapter=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        String runtime=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/PhysicalLiftRuntime.java"));
        check(adapter.contains("auditRuinedElevators(e.getServer())"),"server tick must run the audit");
        check(adapter.contains("ruinedShaftInspections.confirmed(shaft.id,decision)"),
            "two independently observed inspections required");
        check(adapter.contains("pilot.abandon(server)"),"live passenger controls must be released");
        check(adapter.contains("demonstrationVillagers.removeAll(stranded)"),
            "stranded temporary NPCs must survive demo cleanup");
        check(adapter.contains("LiftLifecycle.detach(tower,shaft,true)"),"server uses tested model detachment");
        check(runtime.contains("queue.abandonAll()"),"physical runtime drops rider/queue state");
        check(adapter.contains("pilot.movingSurfaceAt(at,material)"),"world validation recognizes moving motor cells");
        System.out.println("PASS "+checks+" R7.17 catastrophic detachment and transient cabin safety checks");
    }
}
