import com.simblocktower.core.*;
import java.nio.file.*;
import java.util.*;

/** The last cancelled hallway summon can never strand a moving, empty cabin
 * in BLOCKED merely because its call queue went empty. The audit runs at
 * several horizontal/vertical phases, then randomizes cancellation times.
 */
public final class R718MotorFallbackAndChatUxTest {
    private static int assertions=0;
    private static void check(boolean test,String message){assertions++;if(!test)throw new AssertionError(message);}
    static final class Port implements GridLiftCabin.WorldPort {
        GridLiftCabin.Pose pose;
        boolean open;
        int steps,openedAtUnrequested;
        Port(int y){pose=new GridLiftCabin.Pose(y,GridLiftCabin.DOCK_OFFSET);}
        public boolean doorwayClear(int floor){return true;}
        public boolean doors(int floor,boolean shouldOpen){open=shouldOpen;if(shouldOpen)openedAtUnrequested++;return true;}
        public boolean step(GridLiftCabin.Pose old,GridLiftCabin.Pose next,Set<UUID> riders){
            check(old.equals(pose),"world pose must exactly match controller");
            check(Math.abs(old.y()-next.y())+Math.abs(old.zOffset()-next.zOffset())==1,
                "motor must exchange at most one physical block per tick");
            check(!open,"cannot step with open doors");
            pose=next;steps++;return true;
        }
    }
    private static void evacuateAfterCancellation(int cancelTick,int destination,int safeFloor){
        LiftPassengerQueue queue=new LiftPassengerQueue(0,5,2,6);
        GridLiftCabin motor=new GridLiftCabin(70,0,5,0,queue);
        Port port=new Port(70);
        UUID caller=UUID.randomUUID();queue.enqueue(caller,destination,0);
        for(int tick=0;tick<cancelTick;tick++)motor.tick(port);
        // The boarding timeout may have cancelled late calls by itself.
        // This regression targets calls that are STILL pending when cancelled.
        if(queue.ticket(caller).filter(t->t.status()==LiftPassengerQueue.Status.WAITING).isEmpty())return;
        check(queue.cancelWaiting(caller),"last caller should be able to cancel waiting");
        check(queue.requestedStops().isEmpty(),"no phantom requests left after cancellation");
        // The live Minecraft adapter supplies an enabled floor exactly once,
        // even though no passenger request remains.
        int previouslyOpened=port.openedAtUnrequested;
        motor.parkIfUnassigned(safeFloor);
        for(int tick=0;tick<1500 && !(motor.state()==GridLiftCabin.State.PARKED_CLOSED
            &&motor.floor()==safeFloor&&motor.docked());tick++)motor.tick(port);
        check(motor.state()==GridLiftCabin.State.PARKED_CLOSED,
            "cancelled-in-flight elevator must park, not deadlock / become BLOCKED at tick "+cancelTick);
        check(motor.floor()==safeFloor,"empty car must park at a valid non-disabled floor");
        check(motor.docked(),"fallback parking must finish a full physical dock");
        check(!port.open,"empty cabin should park with doors closed");
        check(port.openedAtUnrequested==previouslyOpened,
            "a cancelled call must never produce a NEW passenger-door opening during empty parking");
        check(motor.pose().equals(port.pose),"physical blocks and logical motor agree");
    }
    public static void main(String[] args)throws Exception {
        for(int tick=0;tick<570;tick+=3){
            evacuateAfterCancellation(tick,4,0);
            evacuateAfterCancellation(tick,4,2);
            evacuateAfterCancellation(tick,5,1);
        }
        for(int i=0;i<600;i++){
            Random random=new Random(i*7001L+1);
            int cancelTick=random.nextInt(1100);
            int pickup=1+random.nextInt(5);
            int safe=random.nextInt(6);
            evacuateAfterCancellation(cancelTick,pickup,safe);
        }
        String adapter=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        String bridge=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/PhysicalLiftRuntime.java"));
        String motor=Files.readString(Path.of("src/main/java/com/simblocktower/core/GridLiftCabin.java"));
        check(adapter.contains("player.sendOverlayMessage(Component.literal(s))"),
            "successful player operations should show brief actionbar messages, not write every success into chat");
        check(adapter.contains("private static void details(CommandSourceStack src,String s)"),
            "explicit diagnostics need a separate copyable chat channel");
        check(adapter.contains("src.sendFailure(Component.literal(\"[SimBlockTower] \""),
            "warnings and errors remain visible in Minecraft chat");
        check(bridge.contains("queue.requestedStops().isEmpty()"),
            "live bridge must recognize cancelled final call");
        check(bridge.contains("motor.parkIfUnassigned(LiftStationPolicy.nearest"),
            "actual adapter must schedule fallback without a teleport");
        check(motor.contains("if(parkingFloor==null)parkAt(floor)"),
            "fallback must not be overwritten by repeated server ticks");
        check(bridge.contains("if(blockedWarningSent)return"),
            "blocked car may not flood diagnostics every few seconds");
        check(bridge.contains("if(!queue.cancelWaiting(ticket.rider()))continue")
              &&bridge.contains("restoreVillager(actor)"),
            "full elevator emergency should release the dead hallway queue and restore villager AI");
        check(bridge.contains("queue.riding()")&&bridge.contains("Elevator stopped. You can move freely"),
            "actual riders are warned in chat rather than teleported on fault");
        check(adapter.contains("runtime.motor.state()==GridLiftCabin.State.BLOCKED"),
            "broken car is rejected BEFORE offering a misleading destination UI");
        System.out.println("PASS "+assertions+" R7.18 abandoned-summon motor recovery, unchanged collision, quiet UI contracts");
    }
}
