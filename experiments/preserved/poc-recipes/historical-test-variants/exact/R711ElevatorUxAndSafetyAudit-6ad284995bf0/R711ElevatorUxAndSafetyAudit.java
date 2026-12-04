import java.nio.file.*;
/** Source-level guardrails only: NOT a substitute for the NeoForge build. */
public final class R711ElevatorUxAndSafetyAudit {
    static int checks;
    static void ok(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    static String read(String file)throws Exception{return Files.readString(Path.of(file));}
    public static void main(String[] unused)throws Exception{
        String root="src/main/java/com/simblocktower/";
        String mod=read(root+"minecraft/SimBlockTowerMod.java");
        String pilot=read(root+"minecraft/PhysicalLiftRuntime.java");
        String placement=read(root+"core/PlacementSearch.java");
        String support=read(root+"core/LiftConstruction.java");
        String validation=read(root+"core/TowerWorld.java");
        String legacy=read("src/main/resources/data/simblocktower/dialog/elevator_hall.json");
        ok(mod.contains("showPhysicalDestinations(player,choice)"),"hallway button uses dynamic native menu");
        ok(mod.contains("pilot.servedFloors()"),"menu derives live shaft floors");
        ok(mod.contains("filter(f->f!=panel.floor())"),"current floor omitted");
        ok(mod.contains("new MultiActionDialog("),"actual button dialog constructed");
        ok(!legacy.contains("slider"),"obsolete debug slider removed");
        ok(!legacy.contains("Test: queue nearby villager"),"obsolete debug button removed");
        ok(mod.contains("spawnLiftDemo(pilot,panel,1+ThreadLocalRandom.current().nextInt(2),1)"),"NPC may queue ahead with reserved player place");
        ok(mod.contains("spawnLiftDemo(pilot,panel,ThreadLocalRandom.current().nextInt(3),0)"),"NPC may queue after player");
        ok(mod.contains("pilot.join(player,panel.floor(),target)"),"player uses same real FIFO system");
        ok(mod.contains("ticket.get().status()==LiftPassengerQueue.Status.RIDING"),"NPC cleanup preserves riders in transit");
        ok(mod.contains("cleanupLiftDemo(server)"),"NPC cleanup executed after movement updates");
        ok(mod.contains("floor>0&&serving.contains(floor-1)"),"physical lift may extend to unbuilt upper floor");
        ok(support.contains("supportedByLift"),"lift-supported room search");
        ok(placement.contains("LiftConstruction.supportedByLift"),"placement allows supported upper floor");
        ok(validation.contains("Kind.ELEVATOR_PHYSICAL"),"room validation knows physical lift exception");
        ok(pilot.contains("LinkedHashMap<BlockPos,BlockState> obsoleteCaps"),"fresh pilot checks leftovers");
        ok(pilot.contains("Untracked or obstructing shaft block at"),"unknown blocks fail closed with exact position");
        ok(pilot.contains("rollback(prior)"),"initialization has rollback");
        ok(pilot.contains("safeQueueCapacity"),"demo cannot exceed physical corridor");
        ok(mod.contains("cancelWaitIfPresent(player)"),"manual queue cancellation retained");
        System.out.println("PASS "+checks+" R7.11 elevator native menu, demo queue, upper stop and cabin startup source guards");
    }
}
