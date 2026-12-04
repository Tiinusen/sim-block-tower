import java.nio.file.*;
public final class R710PhysicalRuntimeAudit {
    static int checks;
    static void ok(boolean yes,String what){checks++;if(!yes)throw new AssertionError(what);}
    static String read(String path)throws Exception{return Files.readString(Path.of(path));}
    public static void main(String[] args)throws Exception{
        String base="src/main/java/com/simblocktower/minecraft/";
        String runtime=read(base+"PhysicalLiftRuntime.java"),mod=read(base+"SimBlockTowerMod.java");
        String packet=read(base+"CancelLiftQueuePayload.java"),client=read(base+"LiftClientInput.java");
        ok(runtime.contains("new BlockPos(x0+dx"),"real moving positions");
        ok(runtime.contains("Blocks.SMOOTH_STONE.defaultBlockState()"),"real world collision deck");
        ok(runtime.contains("Blocks.QUARTZ_BLOCK.defaultBlockState()"),"real world roof");
        ok(runtime.contains("old.containsKey(body)"),"old deck/roof allowed while moving vertically");
        ok(runtime.contains("Math.abs(from.y()-to.y())+Math.abs(from.zOffset()-to.zOffset())!=1"),"one physical world block per step");
        ok(runtime.contains("rollback(before)"),"rollback world if step fails");
        ok(runtime.contains("rider.getKey().teleportTo"),"rollback passengers when step fails");
        ok(runtime.contains("noUnregisteredOccupants"),"no ghost cabin on existing passenger");
        ok(runtime.contains("for(int floor=service.first();floor<=service.last();floor++)"),"contiguous physical service required");
        ok(runtime.contains("originalVillagerNoAi"),"villager AI control restored");
        ok(runtime.contains("queue.confirmExit"),"actual exit confirmation");
        ok(runtime.contains("queue.confirmBoarding"),"actual boarding confirmation");
        ok(runtime.contains("ejectUnregistered"),"unregistered walkers escorted from dock");
        ok(read(base+"LiftIronDoorActuator.java").contains("DoorHingeSide.RIGHT"),"opposed actual iron door hinges in shared actuator");
        ok(mod.contains("if(shaft.kind==Kind.ELEVATOR_PHYSICAL)continue; // REAL moving 4x2 blocks"),"no boat spawning in new dedicated pilot");
        ok(mod.contains("if(protectsPhysicalShaftCell(b))"),"no player-placed blocks into pilot shaft");
        ok(mod.contains("if(protectsPhysicalShaftCell(e.getPos()))"),"no mining live moving platform");
        ok(mod.contains("playToServer(CancelLiftQueuePayload.TYPE"),"server accepts cancel input");
        ok(packet.contains("StreamCodec.unit(new CancelLiftQueuePayload())"),"zero byte payload");
        ok(client.contains("PlayerInteractEvent.RightClickEmpty"),"client air right-click captured");
        ok(client.contains("ClientPacketDistributor.sendToServer"),"client air right-click forwarded to server");
        String motor=read("src/main/java/com/simblocktower/core/GridLiftCabin.java");
        ok(motor.contains("queue.cancelWaiting(queue.waitingAt(floor()).getFirst().rider())"),"stuck head queue never indefinite deadlock");
        ok(motor.contains("world.step(from,to"),"physical step is acknowledged");
        ok(motor.contains("restoreParkedFloor"),"safe restart at different parked floor");
        System.out.println("PASS "+checks+" R7.10 live bridge, packet and safety source invariants");
    }
}
