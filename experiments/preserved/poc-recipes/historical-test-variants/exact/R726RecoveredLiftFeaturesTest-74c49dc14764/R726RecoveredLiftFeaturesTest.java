import com.simblocktower.core.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.Geometry.Pos;
import java.util.*;
import java.nio.file.*;

/** R7.26 feature contract. Does not impersonate a Minecraft/NeoForge build. */
public final class R726RecoveredLiftFeaturesTest {
    static long checks;
    static void yes(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
    static String file(String p)throws Exception{return Files.readString(Path.of(p));}
    public static void main(String[] args)throws Exception {
        for(Kind k:List.of(Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_EXPRESS)){
            yes(LiftStopRules.permitted(k,0),k+" must serve lobby");
            yes(LiftStopRules.permitted(k,-1),k+" must allow B1");
            yes(LiftStopRules.permitted(k,15),k+" may serve 15");
            yes(!LiftStopRules.permitted(k,-2),"no arbitrary basement");
        }
        yes(LiftStopRules.permitted(Kind.ELEVATOR_EXPRESS,30),"express sky lobby 30");
        yes(LiftStopRules.permitted(Kind.ELEVATOR_EXPRESS,45),"express sky lobby 45");
        for(int f=1;f<100;f++)
            yes(LiftStopRules.permitted(Kind.ELEVATOR_EXPRESS,f)==(f%15==0),
                "express never stops on non-sky-lobby "+f);
        yes(LiftStopRules.permitted(Kind.ELEVATOR_STANDARD,7),"standard serves intermediate floor");
        yes(LiftStopRules.permitted(Kind.ELEVATOR_SERVICE,7),"service serves intermediate floor");
        yes(PlacementSearch.inspect(null,new Universe().create(UUID.randomUUID(),"stop",new Pos(0,100,0),-64,1000),
            Kind.ELEVATOR_EXPRESS,1,10,1).verdict()==PlacementSearch.Verdict.NO_SUPPORT,
            "express invalid stop cannot be built");
        for(Kind kind:List.of(Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_STANDARD,
            Kind.ELEVATOR_EXPRESS,Kind.ELEVATOR_PHYSICAL)){
            LiftCabinProfile p=LiftCabinProfile.of(kind);
            yes(p.fitsRoom(kind),"shared profile fits owned room");
            yes(p.standingDepth()==2&&p.height()==5&&p.maxCars()==8,"common profile geometry");
            yes(p.standingWidth()==p.doorColumns(),"real door opening matches clear interior");
            yes(p.movingFloorWidth()>=p.standingWidth(),"floor supports all riders");
        }
        yes(LiftCabinProfile.of(Kind.ELEVATOR_SERVICE).standingCells()==2,"service clear 1x2");
        yes(LiftCabinProfile.of(Kind.ELEVATOR_STANDARD).standingCells()==4,"standard clear 2x2");
        yes(LiftCabinProfile.of(Kind.ELEVATOR_EXPRESS).standingCells()==6,"express clear 3x2");
        yes(LiftCabinProfile.of(Kind.ELEVATOR_PHYSICAL).movingSideGlass(),"legacy 6-wide pilot must not silently migrate");
        for(int f=-1;f<100;f++)yes(LiftStopRules.label(f).length()<=3,"button fits 3 chars");
        yes(LiftStopRules.label(-1).equals("B1"),"B1 label");
        yes(LiftStopRules.label(0).equals("LOB"),"lobby label");
        yes(LiftStopRules.label(99).equals("99"),"upper label");
        var universe=new Universe();
        var tower=universe.create(UUID.randomUUID(),"recover",new Pos(0,90,0),-64,1000);
        tower.minX=-30;tower.maxX=30;
        int left=9;
        Room lobby=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,left,0);
        lobby.status=Status.ACTIVE;lobby.everActive=true;tower.rooms.put(lobby.id,lobby);
        yes(Geometry.floorY(90,-1)==85,"B1 actual height");
        yes(LiftConstruction.selectedFloors(0,-1,100).equals(List.of(0,-1)),"B1 selector");
        yes(LiftConstruction.supportedByLift(tower,Kind.ELEVATOR_PHYSICAL,-1,left),"paid lobby physically supports B1");
        yes(!LiftConstruction.supportedByLift(tower,Kind.ELEVATOR_PHYSICAL,-1,left+7),"no distant B1 snap");
        yes(PlacementSearch.inspect(universe,tower,Kind.ELEVATOR_PHYSICAL,-1,left,1).verdict()==PlacementSearch.Verdict.READY,"B1 bypasses *shell* not payment");
        yes(PlacementSearch.inspect(universe,tower,Kind.ELEVATOR_PHYSICAL,-1,left+9,1).verdict()==PlacementSearch.Verdict.NO_SUPPORT,"B1 cannot appear without lobby shaft");
        yes(PlacementSearch.inspect(universe,tower,Kind.ELEVATOR_PHYSICAL,-2,left,1).verdict()==PlacementSearch.Verdict.NO_SUPPORT,"B2 disallowed");
        Map<Pos,Material> facade=Map.of(new Pos(left,92,tower.frontZ()),Material.GLASS);
        yes(!LiftRoomContext.facadeConflicts(tower,0,facade),"same front glass may coexist with room");
        Map<Pos,Material> badFacade=Map.of(new Pos(left,92,tower.frontZ()+5),Material.GLASS);
        yes(LiftRoomContext.facadeConflicts(tower,0,badFacade),"room stone must not be overwritten by glass");
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();
        List<LiftStressDistribution.Origin> locations=List.of(
            new LiftStressDistribution.Origin(a,0,List.of(1,2,3),8),
            new LiftStressDistribution.Origin(a,1,List.of(0,2),5),
            new LiftStressDistribution.Origin(b,0,List.of(1),7),
            new LiftStressDistribution.Origin(b,3,List.of(0,1),4));
        for(int seed=0;seed<120;seed++){
            List<LiftStressDistribution.Ride> rides=LiftStressDistribution.plan(locations,256,new Random(seed));
            yes(rides.size()==24,"cannot exceed four real hall capacities");
            for(LiftStressDistribution.Origin origin:locations){
                long used=rides.stream().filter(ride->ride.shaftId().equals(origin.shaftId())&&ride.from()==origin.from()).count();
                yes(used<=origin.available(),"bounded origin "+origin);
            }
            yes(rides.stream().anyMatch(ride->ride.shaftId().equals(a)),"shaft a receives load");
            yes(rides.stream().anyMatch(ride->ride.shaftId().equals(b)),"shaft b receives load");
            yes(rides.stream().allMatch(ride->ride.to()!=ride.from()),"different destinations");
        }
        String mod=file("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java");
        String motor=file("src/main/java/com/simblocktower/minecraft/PhysicalLiftRuntime.java");
        yes(mod.contains("import net.minecraft.world.entity.Entity;"),
            "B1 excavation entity collision check must resolve Minecraft Entity");
        yes(mod.contains("getEntitiesOfClass(Entity.class,occupied,Entity::isAlive)"),
            "B1 terrain excavation protects living entities with matching import");
        yes(mod.contains("spawn-elevator-queue"),"literal user test command");
        yes(mod.contains("pilot.join(villager,ride.from(),ride.to())"),"stress guests use real FIFO");
        yes(mod.contains("ALPHA_LIFT_QUEUE_DEMO=false"),"normal players no unsolicited villagers");
        yes(mod.contains("LIFT_PANEL_PAGE_SIZE=24"),"button pagination");
        yes(mod.contains("LiftStopRules.label(floor)),46"),"3-character compact 46px button");
        yes(mod.contains("levels.contains(Geometry.MIN_BASEMENT_FLOOR)"),"B1 source hook installed");
        yes(mod.contains("salvage.containsKey(physicalAt)"),"paired excavation/placement transaction supports original blocks");
        yes(mod.contains("LiftRoomContext.facadeConflicts"),"glass compatibility wired to live shell");
        yes(motor.contains("BAD_DOCK_CONFIRMATIONS=3"),"persistent obstruction checks");
        yes(!motor.contains("stationInvalid=!LiftConstruction.serviceFloors"),"no transient-room-status auto-disable");
        yes(motor.contains("shaft.cars.size()!=1"),"multi-car must remain SAFELY locked until a real dispatcher exists");
        System.out.println("PASS "+checks+" R7.26 recovered stop policy, UI, B1, shell, stress traffic and safety hooks");
    }
}
