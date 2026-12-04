import java.util.*;
import java.nio.file.*;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.TowerWorld.*;

/** Deterministic regression: purchasing upper lift and lower lift together. */
public final class R712LiftAuditTest {
    private static int checks;
    private static void ok(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception {
        Universe u=new Universe();
        Tower t=u.create(UUID.randomUUID(),"Batch lift audit",new Pos(0,80,0),-64,1088);
        t.minX=-20;t.maxX=20;
        int left=6;
        // Ground-level shell exists in the selected X columns, but NOTHING
        // has been built or shell-certified on floor 1.
        for(int x=left;x<left+Kind.ELEVATOR_PHYSICAL.width;x++)
            t.shellColumns.computeIfAbsent(0,n->new TreeSet<>()).add(x);
        var f0=PlacementSearch.inspect(u,t,Kind.ELEVATOR_PHYSICAL,0,left,1);
        var f1=PlacementSearch.inspect(u,t,Kind.ELEVATOR_PHYSICAL,1,left,1);
        ok(f0.possible(),"ground lift may start on its purchased, certified shell");
        ok(f1.possible(),"initial 0+1 batch already has support from the ground-floor shell");
        Room lower=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,left,0);
        lower.status=Status.ACTIVE;t.rooms.put(lower.id,lower);
        Room upper=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,left,1);
        upper.status=Status.ACTIVE;t.rooms.put(upper.id,upper);
        // Now try one combined purchase for floors 2 and 3, immediately
        // above the two active lower stops. Floor 2 is supported by floor 1;
        // floor 3 is not yet supported because floor 2 is only planned.
        var f2=PlacementSearch.inspect(u,t,Kind.ELEVATOR_PHYSICAL,2,left,1);
        var f3=PlacementSearch.inspect(u,t,Kind.ELEVATOR_PHYSICAL,3,left,1);
        ok(f2.possible(),"floor 2 is supported by active floor 1 lift");
        ok(f3.verdict()==PlacementSearch.Verdict.NO_SUPPORT,
            "floor 3 depends on the floor 2 lift purchased in the same batch");
        ok(!LiftConstruction.plannedBatchSupport(f3,Set.of(3)),
            "cannot treat an unsupported solo upper floor as supported");
        ok(LiftConstruction.plannedBatchSupport(f3,Set.of(2,3)),
            "atomic two-floor lift purchase may support its immediate upper floor");
        ok(!LiftConstruction.plannedBatchSupport(f3,Set.of(1,3)),
            "no virtual connection across a missing intermediate stop");
        var ordinary=PlacementSearch.inspect(u,t,Kind.OFFICE,3,left,1);
        ok(!LiftConstruction.plannedBatchSupport(ordinary,Set.of(2,3)),
            "ordinary rooms cannot borrow physical-lift support exception");
        var out=PlacementSearch.inspect(u,t,Kind.ELEVATOR_PHYSICAL,3,19,1);
        ok(!LiftConstruction.plannedBatchSupport(out,Set.of(2,3)),
            "upper floor cannot secretly extend beyond purchased ground");
        var supported=PlacementSearch.inspect(u,t,Kind.ELEVATOR_PHYSICAL,1,left,1,upper.id);
        ok(supported.possible(),"already active lower stop supports subsequent upper stops");
        var shaft=new ElevatorSystem.Shaft(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,0,12,1);
        shaft.anchorX=LiftConstruction.anchor(Kind.ELEVATOR_PHYSICAL,left);
        ok(LiftConstruction.serviceFloors(t,shaft).equals(new TreeSet<>(Set.of(0,1))),
            "new pilot must detect both active floors");
        Room third=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,left,2);
        third.status=Status.ACTIVE;t.rooms.put(third.id,third);
        ok(LiftConstruction.serviceFloors(t,shaft).equals(new TreeSet<>(Set.of(0,1,2))),
            "newly commissioned upper floor appears in rebuilt motor's service list");
        String mod=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        String runtime=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/PhysicalLiftRuntime.java"));
        ok(mod.contains("LiftConstruction.plannedBatchSupport(proposal,serving)"),
            "live purchase path uses the preflighted batch support exception");
        ok(mod.contains("physicalPilots.remove(previousPilot.shaftId)"),
            "live lift service cache is invalidated after extension");
        ok(mod.contains("if(!running.safeToExtend())"),
            "fleet extension waits for dormant cars");
        ok(runtime.contains("motor.state()==GridLiftCabin.State.PARKED_CLOSED"),
            "runtime permits extension only when stationary at a stop");
        String sh=Files.readString(Path.of("scripts/test-core.sh"));
        String bat=Files.readString(Path.of("scripts/test-core.bat"));
        ok(sh.contains("R729FleetIntegrationTest")
          && bat.contains("R729FleetIntegrationTest"),
          "both Windows and Linux include the current R7.29 integration test");
        System.out.println("PASS "+checks+" R7.12 upper-stop support and safe service refresh");
    }
}
