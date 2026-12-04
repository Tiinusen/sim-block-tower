import com.simblocktower.core.*;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.minecraft.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import java.util.*;

/** Executes the real fleet, cabin/block adapter and door actuator with a
 * deterministic, in-memory world. No NeoForge classes or vanilla physics.
 * The fixtures approximate block state, entity AABBs and injected failures.
 * This is a behavioral integration test, not an API-compatibility build. */
public class FleetWorldAdapterTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static final class Fixture {
        final Tower tower=new Tower(UUID.randomUUID(),UUID.randomUUID(),"test",new Geometry.Pos(-8,64,0),100000,100);
        final ServerLevel level=new ServerLevel();
        final ElevatorSystem.Shaft shaft;
        final PhysicalLiftFleet fleet;
        final int left=-1;
        final List<Integer> stops;
        final LiftCabinProfile profile;
        final Kind kind;
        Fixture(Kind kind,int cars,List<Integer> stops){this(kind,cars,stops,18);}
        Fixture(Kind kind,int cars,List<Integer> stops,int right){
            this.kind=kind;this.stops=stops;profile=LiftCabinProfile.of(kind);tower.minX=-12;tower.maxX=right;
            shaft=new ElevatorSystem.Shaft(UUID.randomUUID(),kind,stops.getFirst(),stops.getLast(),cars);shaft.anchorX=LiftConstruction.anchor(kind,left);tower.shafts.put(shaft.id,shaft);
            for(int floor=stops.getFirst();floor<=stops.getLast();floor++){
                Room r=new Room(UUID.randomUUID(),kind,left,floor);r.status=Status.ACTIVE;r.everActive=true;tower.rooms.put(r.id,r);
                for(var e:tower.plan(r).entrySet()){
                    var b=switch(e.getValue()){case FLOOR->Blocks.SMOOTH_STONE;case CEILING->Blocks.QUARTZ_BLOCK;case GLASS->Blocks.LIGHT_BLUE_GLASS;case WALL->Blocks.STONE_BRICKS;default->null;};
                    if(b!=null)level.setBlock(MinecraftWorldView.bp(e.getKey()),b.defaultBlockState(),3);
                }
                if(stops.contains(floor)){
                    int y=Geometry.floorY(64,floor);
                    check(LiftIronDoorActuator.apply(level,left,y,0,false,kind),"initial doors");
                    for(int x=tower.minX;x<=tower.maxX;x++)for(int z=14;z<=15;z++)level.setBlock(new BlockPos(x,y,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                }
            }
            for(int x=left;x<left+kind.width;x++)tower.shellColumns.computeIfAbsent(0,k->new TreeSet<>()).add(x);
            for(var c:shaft.cars)c.config.setHome(stops.getFirst(),stops);
            fleet=new PhysicalLiftFleet(level,tower,shaft);check(fleet.initialize(),"commission "+fleet.issue());
        }
        Villager join(int from,int to){BlockPos p=fleet.demoEntry(from);check(p!=null,"entry "+from);Villager v=new Villager(level);v.teleportTo(p.getX()+.5,p.getY(),p.getZ()+.5);fleet.join(v,from,to);check(v.isNoAi(),"waiting AI disabled");return v;}
        int active(){return (int)shaft.cars.stream().filter(c->c.fleetMaterialized).count();}
        int tickCount;
        final WorldView inspection=new WorldView(){
            public Material read(Geometry.Pos p){var b=level.getBlockState(MinecraftWorldView.bp(p));
                if(b.isAir())return Material.AIR;if(b.is(Blocks.SMOOTH_STONE))return Material.FLOOR;if(b.is(Blocks.QUARTZ_BLOCK))return Material.CEILING;
                if(b.is(Blocks.STONE_BRICKS))return Material.WALL;if(b.is(Blocks.LIGHT_BLUE_GLASS))return Material.GLASS;if(b.is(Blocks.GLASS))return Material.ELEVATOR_GLASS;
                if(b.is(Blocks.IRON_DOOR))return Material.ELEVATOR_DOOR;return Material.CORE;}
            public boolean canPlace(Geometry.Pos p,Material m){return read(p)==Material.AIR;}
            public void put(Geometry.Pos p,Material m){throw new UnsupportedOperationException();}
            public boolean approvedMovingElevatorSurface(Geometry.Pos p,Material m){return fleet.movingSurfaceAt(p,m);}
            public boolean approvedOpenElevatorDoor(Geometry.Pos p){return fleet.doorOpenAt(p);}
        };
        void tick(){fleet.tick(level.getServer());}
        void auditRooms(){for(Room r:tower.rooms.values())check(Builder.validate(tower,r,inspection)==Status.ACTIVE,"self-invalidated floor "+r.floor+" type "+kind);}

        void empty(){for(var p:level.blocks.keySet())check(!(p.getX()>=left+1&&p.getX()<left+1+profile.movingFloorWidth()&&p.getZ()>=1&&p.getZ()<=12&&p.getY()>=Geometry.floorY(64,stops.getFirst())&&p.getY()<=Geometry.floorY(64,stops.getLast())+4),"orphan in shaft "+p);for(int f:stops)check(LiftIronDoorActuator.mode(level,left,Geometry.floorY(64,f),0,kind)==LiftIronDoorActuator.Mode.CLOSED,"doors not closed");}
    }
    static void run(Kind kind,List<Integer> stops){
        Fixture f=new Fixture(kind,2,stops);
        int a=stops.getFirst(),b=stops.getLast();
        f.shaft.cars.get(0).config.direction=FleetCarConfig.Direction.UP;
        f.shaft.cars.get(1).config.direction=FleetCarConfig.Direction.DOWN;
        Villager up=f.join(a,b),down=f.join(b,a);
        int peak=0,ticks=0;
        while(ticks++<25000&&(!f.fleet.safeToExtend()||f.active()>0)){
            f.tick();if(ticks%17==0)f.auditRooms();peak=Math.max(peak,f.active());check(f.fleet.state()!=GridLiftCabin.State.BLOCKED,kind+" halted: "+f.fleet.issue());
            if(!f.fleet.controls(up.getUUID())) {check(Math.abs(up.getY()-Geometry.floorY(64,b)-1)<.01,"up not delivered");f.level.entities.remove(up.getUUID());}
            if(!f.fleet.controls(down.getUUID())) {check(Math.abs(down.getY()-Geometry.floorY(64,a)-1)<.01,"down not delivered");f.level.entities.remove(down.getUUID());}
        }
        check(ticks<25000&&peak==2,"parallel retirement "+kind+" ticks="+ticks+" peak="+peak);
        check(!up.isNoAi()&&!down.isNoAi(),"AI restore");f.empty();
        System.out.println("PASS actual adapter "+kind+" bidirectional fleet ticks="+ticks+" peak="+peak);
    }
    static void failure(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1));Villager rider=f.join(0,1);
        for(int t=0;t<5000&&!f.fleet.hasRiders();t++)f.tick();
        check(f.fleet.hasRiders(),"boarded before fault");
        // Remove a known roof cell while riding; next movement must fail closed.
        var c=f.shaft.cars.getFirst();BlockPos roof=new BlockPos(f.left+1,c.fleetDeckY+4,1+c.fleetZ);
        f.level.setBlock(roof,Blocks.AIR.defaultBlockState(),3);
        for(int t=0;t<2000&&f.fleet.state()!=GridLiftCabin.State.BLOCKED;t++)f.tick();
        check(f.fleet.state()==GridLiftCabin.State.BLOCKED,"fault halted");
        check(f.fleet.preserves(rider.getUUID())&&f.fleet.hasRiders(),"stranded rider survives cleanup");
        check(c.fleetMaterialized&&!f.fleet.maintenanceSafe(),"materialized ownership survives");
        check(!rider.isNoAi(),"rider independent on failure");
        System.out.println("PASS actual adapter fail-closed and stranded-rider ownership");
    }
    static void unloaded(){Fixture f=new Fixture(Kind.ELEVATOR_SERVICE,1,List.of(0,1));f.level.loaded=false;for(int i=0;i<400;i++)f.tick();check(f.shaft.disabledStops.isEmpty(),"unloaded not debris");System.out.println("PASS unloaded station inspections");}
    static void multiStop(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,4,List.of(0,1,2,3,4));
        Map<Villager,Integer> riders=new LinkedHashMap<>();
        // All eight compatible passengers fit into one car; four distinct drops.
        for(int to:new int[]{1,3,2,4,1,3,2,4})riders.put(f.join(0,to),to);
        int peak=0,ticks=0;
        while(ticks++<25000&&(!f.fleet.safeToExtend()||f.active()>0)){
            f.tick();peak=Math.max(peak,f.active());check(f.fleet.state()!=GridLiftCabin.State.BLOCKED,"same-origin fleet halted: "+f.fleet.issue());
            for(var e:riders.entrySet())if(!f.fleet.controls(e.getKey().getUUID())){
                check(Math.abs(e.getKey().getY()-Geometry.floorY(64,e.getValue())-1)<.01,"FIFO passenger not delivered");f.level.entities.remove(e.getKey().getUUID());}
        }
        check(ticks<25000&&peak==1,"same-origin compatible batch should use one car; peak="+peak);f.empty();
        System.out.println("PASS actual adapter eight FIFO passengers / one multi-stop car ticks="+ticks+" peak="+peak);
    }
    static void cancellation(){Fixture f=new Fixture(Kind.ELEVATOR_SERVICE,1,List.of(-1,0,1));f.shaft.cars.getFirst().config.setHome(0,f.stops);for(int i=0;i<10000&&!f.fleet.safeToExtend();i++)f.tick();check(f.fleet.safeToExtend(),"setup cabin physically parked at lobby");Villager rider=f.join(-1,1);
        for(int i=0;i<25;i++)f.tick();check(f.fleet.cancelWaiting(rider),"cancel assigned call");check(!rider.isNoAi(),"cancel original AI");f.level.entities.remove(rider.getUUID());
        for(int i=0;i<5000&&!f.fleet.safeToExtend();i++)f.tick();check(f.fleet.safeToExtend(),"cancelled route returned safely");f.empty();
        System.out.println("PASS actual adapter cancellation with B1 journey");}
    static void maintenance(){Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2));f.fleet.disableStop(1,f.level.getServer());
        check(f.fleet.mayOpenMaintenanceDoor(1),"maintenance permission");check(LiftIronDoorActuator.apply(f.level,f.left,69,0,true,f.kind),"open maintenance door");
        check(!f.fleet.canEnableStop(1),"cannot enable stop with open maintenance door");
        try{f.join(0,2);throw new AssertionError("accepted travel with open maintenance door");}catch(IllegalStateException expected){}
        check(LiftIronDoorActuator.apply(f.level,f.left,69,0,false,f.kind),"close maintenance door");f.fleet.enableStop(1);check(f.fleet.stopActive(1),"re-enable");
        System.out.println("PASS maintenance door gate and re-enable");}
    static boolean onboard(net.minecraft.world.entity.Entity e){return e.getZ()<13&&e.getZ()>1;}
    static void emergencyUntilDone(Fixture f){for(int t=0;t<8000&&f.fleet.evacuating();t++)f.tick();check(!f.fleet.evacuating(),"evacuation deadline");}
    static void evacuateDockObstruction(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2,3));Villager rider=f.join(0,3);
        for(int t=0;t<5000&&(!onboard(rider)||rider.getY()<=65);t++)f.tick();
        check(onboard(rider)&&rider.getY()>65,"rider travelling before dock fault");
        BlockPos obstacle=new BlockPos(f.left+1,Geometry.floorY(64,3)+2,11);
        f.level.setBlock(obstacle,Blocks.STONE_BRICKS.defaultBlockState(),3);
        for(int t=0;t<30&&!f.fleet.evacuating();t++)f.tick();
        check(f.fleet.evacuating()&&f.shaft.disabledStops.contains(3),"local stop disabled while active");
        emergencyUntilDone(f);
        check(f.fleet.ready()&&f.active()==0,"healthy shaft able to resume after dock fault: "+f.fleet.issue());
        check(!onboard(rider)&&!rider.isNoAi()&&!f.fleet.controls(rider.getUUID()),"rider safely released at another landing");
        check(rider.getY()!=Geometry.floorY(64,3)+1&&f.fleet.preserves(rider.getUUID()),"blocked destination bypassed and evac survivor kept");
        check(f.level.getBlockState(obstacle).is(Blocks.STONE_BRICKS),"foreign obstruction unchanged");
        check(f.fleet.canServe(0,1)&&!f.fleet.canServe(0,3),"unaffected stops still serviceable");
        try{f.fleet.enableStop(3);throw new AssertionError("enabled blocked dock");}catch(IllegalStateException expected){}
        f.level.setBlock(obstacle,Blocks.AIR.defaultBlockState(),3);check(f.fleet.enableStop(3),"repair re-enable");f.empty();
        System.out.println("PASS active dock obstruction: per-stop disable, physical evacuation, resume and repair");
    }
    /** Winter deposition may cover a protected lane with a thin snow layer;
     * the fleet clears it safely, but retains hard-obstruction emergencies. */
    static void weatherSnowDoesNotStopLift(){
        Fixture f=new Fixture(Kind.ELEVATOR_SERVICE,1,List.of(0,1,2,3));
        BlockPos weather=new BlockPos(f.left+1,Geometry.floorY(64,2),1);
        f.level.setBlock(weather,Blocks.SNOW.defaultBlockState(),3);
        for(int i=0;i<65;i++)f.tick();
        check(f.level.getBlockState(weather).isAir(),"thin snowfall layer cleared from protected lane");
        check(f.fleet.ready()&&!f.fleet.evacuating(),"natural snowfall cannot emergency-stop a lift");
        f.empty();
        System.out.println("PASS protected shaft ignores and removes thin weather snow; real obstructions still block");
    }
    static void evacuateTravelObstruction(){
        Fixture f=new Fixture(Kind.ELEVATOR_SERVICE,1,List.of(0,1,2,3));Villager rider=f.join(0,3);
        for(int t=0;t<5000&&(!onboard(rider)||rider.getY()<=65);t++)f.tick();
        check(onboard(rider)&&rider.getY()>65,"moving before travel fault");
        BlockPos obstacle=new BlockPos(f.left+1,Geometry.floorY(64,2),1);f.level.setBlock(obstacle,Blocks.STONE_BRICKS.defaultBlockState(),3);
        for(int t=0;t<30&&!f.fleet.evacuating();t++)f.tick();check(f.fleet.evacuating(),"travel fault emergency");emergencyUntilDone(f);
        check(!f.fleet.ready()&&f.active()==0,"whole shaft halted, intact car retired");
        check(!onboard(rider)&&!rider.isNoAi()&&!f.fleet.controls(rider.getUUID()),"travel fault rider evacuated");
        check(f.level.getBlockState(obstacle).is(Blocks.STONE_BRICKS),"foreign travel obstacle preserved");
        System.out.println("PASS active travel obstruction: whole-shaft shutdown, intact car evacuated");
    }
    static void mixedDamage(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,2,List.of(0,1,2,3,4,5));
        var a=f.shaft.cars.get(0);var b=f.shaft.cars.get(1);a.config.direction=FleetCarConfig.Direction.UP;b.config.direction=FleetCarConfig.Direction.DOWN;b.config.setHome(5,f.stops);
        // Set up the actual upper parking position before injecting damage.
        for(int i=0;i<10000&&!f.fleet.safeToExtend();i++)f.tick();
        check(f.fleet.safeToExtend()&&b.currentFloor()==5,"upper car physically parked before explosion scenario");
        Villager up=f.join(0,5),down=f.join(5,0);
        for(int t=0;t<5000&&(!onboard(up)||!onboard(down)||a.fleetZ!=0||b.fleetZ!=4);t++)f.tick();
        check(onboard(up)&&onboard(down)&&a.fleetMaterialized&&b.fleetMaterialized,"both riders in independent travelling cars");
        // Explosion destroys a real fixed wall at an intermediate floor and
        // a roof of the first cabin. The second remains physically intact.
        BlockPos hole=new BlockPos(f.left,Geometry.floorY(64,3)+2,5);
        BlockPos roof=new BlockPos(f.left+1,a.fleetDeckY+4,1+a.fleetZ);
        f.level.setBlock(hole,Blocks.AIR.defaultBlockState(),3);f.level.setBlock(roof,Blocks.AIR.defaultBlockState(),3);
        f.tick();check(!up.isNoAi()&&!f.fleet.controls(up.getUUID()),"damaged car releases immediately");check(f.fleet.preserves(up.getUUID()),"wreck survivor retained");
        emergencyUntilDone(f);
        check(!f.fleet.ready()&&a.fleetMaterialized&&!b.fleetMaterialized,"wreck retained and intact car retired");
        check(!onboard(down)&&!down.isNoAi()&&!f.fleet.controls(down.getUUID()),"intact second car rescued its rider: "+f.fleet.issue());
        check(f.level.getBlockState(hole).isAir()&&f.level.getBlockState(roof).isAir(),"damage not surreptitiously overwritten");
        System.out.println("PASS mixed explosion damage: broken car releases now, intact car evacuates physically");
    }
    static void playerRelease(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2));var at=f.fleet.demoEntry(0);
        net.minecraft.server.level.ServerPlayer player=new net.minecraft.server.level.ServerPlayer(f.level);player.teleportTo(at.getX()+.5,at.getY(),at.getZ()+.5);f.fleet.join(player,0,2);
        for(int t=0;t<5000&&!f.fleet.hasRiders();t++)f.tick();check(f.fleet.hasRiders(),"player boarded");
        var c=f.shaft.cars.getFirst();var broken=new BlockPos(f.left+1,c.fleetDeckY+4,1+c.fleetZ);f.level.setBlock(broken,Blocks.AIR.defaultBlockState(),3);f.tick();
        check(!f.fleet.controls(player.getUUID())&&f.fleet.preserves(player.getUUID()),"player released immediately from wreck");
        System.out.println("PASS damaged cabin player controls released in same tick");
    }
    static void noSafeExitAndManualRecovery(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2));Villager v=f.join(0,2);
        for(int t=0;t<5000&&(!onboard(v)||v.getY()<=65);t++)f.tick();check(onboard(v)&&v.getY()>65,"rider travelling before all exits blocked");
        List<BlockPos> obstacles=new ArrayList<>();
        for(int floor:f.stops){BlockPos p=new BlockPos(f.left+1,Geometry.floorY(64,floor)+1,14);f.level.setBlock(p,Blocks.STONE_BRICKS.defaultBlockState(),3);obstacles.add(p);}
        for(int t=0;t<30&&!f.fleet.evacuating();t++)f.tick();check(f.fleet.evacuating(),"all exits blocked emergency");
        emergencyUntilDone(f);var c=f.shaft.cars.getFirst();
        check(!v.isNoAi()&&!f.fleet.controls(v.getUUID())&&f.fleet.preserves(v.getUUID()),"unreachable intact car releases control instead of hanging");
        check(c.phase==ElevatorSystem.Phase.OUT_OF_SERVICE&&c.fleetMaterialized&&f.fleet.manualRescueAllowed(),"wreck excluded from traffic, manual escape possible");
        check(!f.fleet.canRecoverStopped(),"cannot forget materialized wreck");
        check(f.fleet.maintenanceAccessSafe()&&!f.fleet.safeToExtend(),"stopped wreck allows inspection only, not extension");
        check(f.fleet.disableStop(0,f.level.getServer())||f.shaft.disabledStops.contains(0),"may disable floor despite materialized wreck");
        check(f.fleet.mayOpenMaintenanceDoor(0),"may open disabled inspection door with stopped wreck");
        check(LiftIronDoorActuator.apply(f.level,f.left,64,0,true,f.kind),"manual open after emergency");
        check(f.fleet.stoppedCarReport().stream().anyMatch(x->x.contains("deck Y")),"wreck coordinates in report");
        check(!f.fleet.ready(),"cannot restart while inspecting");
        BlockPos deck=new BlockPos(f.left+1,c.fleetDeckY,1+c.fleetZ);check(!f.fleet.protects(deck),"wreck mining allowed after emergency stops");
        // Manual recovery: remove only the formerly occupied, known hull; do
        // not pretend the controller rescued the rider through solid walls.
        v.teleportTo(10.5,65,15.5);
        for(int x=f.left+1;x<f.left+1+f.profile.movingFloorWidth();x++)for(int z=1+c.fleetZ;z<1+c.fleetZ+f.profile.depth();z++)for(int dy=0;dy<5;dy++)f.level.setBlock(new BlockPos(x,c.fleetDeckY+dy,z),Blocks.AIR.defaultBlockState(),3);
        for(BlockPos p:obstacles)f.level.setBlock(p,Blocks.AIR.defaultBlockState(),3);
        check(f.fleet.canRecoverStopped(),"cleared wreck is eligible");
        try{f.fleet.recoverStopped(f.level.getServer());throw new AssertionError("recovered with open maintenance door");}catch(IllegalStateException expected){}
        check(LiftIronDoorActuator.apply(f.level,f.left,64,0,false,f.kind),"close inspection door");
        check(f.fleet.recoverStopped(f.level.getServer()),"explicit empty wreck recovery");
        for(int floor:f.stops)f.fleet.enableStop(floor);
        check(!c.fleetMaterialized&&c.phase==ElevatorSystem.Phase.IDLE&&f.fleet.canServe(0,2),"owned car can serve after explicit recovery and repair");f.empty();
        System.out.println("PASS no reachable exit: finite fallback, manual empty-wreck recovery and preserved ownership");
    }
    static void stoppedRepairWorkflow(Kind kind,List<Integer> stops){
        Fixture f=new Fixture(kind,1,stops);var car=f.shaft.cars.getFirst();var id=car.id;
        Villager rider=f.join(stops.getFirst(),stops.getLast());
        for(int t=0;t<10000&&(!onboard(rider)||rider.getY()<=65);t++)f.tick();
        check(onboard(rider)&&rider.getY()>65,"rider inside moving car before damage");
        BlockPos roof=new BlockPos(f.left+1,car.fleetDeckY+4,1+car.fleetZ);
        f.level.setBlock(roof,Blocks.AIR.defaultBlockState(),3);f.tick();emergencyUntilDone(f);
        check(f.fleet.hasStoppedWrecks()&&!f.fleet.repairAccessSafe(),"wreck must be dealt with first");
        check(!f.fleet.controls(rider.getUUID()),"damaged rider released");
        var before=new HashMap<>(f.level.blocks);
        try{f.fleet.removeStoppedWrecks(f.level.getServer());throw new AssertionError("occupied wreck removed");}catch(IllegalStateException expected){check(expected.getMessage().contains("occupied"),"specific occupancy reason");}
        check(before.equals(f.level.blocks)&&car.fleetMaterialized,"occupied wreck untouched");
        rider.teleportTo(10.5,65,15.5);
        var roofRider=new Villager(f.level);roofRider.teleportTo(f.left+1.5,car.fleetDeckY+5,1.5+car.fleetZ);
        try{f.fleet.removeStoppedWrecks(f.level.getServer());throw new AssertionError("removed roof under entity");}catch(IllegalStateException expected){}
        roofRider.discard();
        BlockPos foreign=new BlockPos(f.left+1,car.fleetDeckY+2,2+car.fleetZ);
        f.level.setBlock(foreign,Blocks.STONE_BRICKS.defaultBlockState(),3);
        int floor=stops.getFirst(),y=Geometry.floorY(64,floor);
        f.fleet.disableStop(floor,f.level.getServer());check(f.fleet.mayOpenMaintenanceDoor(floor),"inspection while halted");
        check(LiftIronDoorActuator.apply(f.level,f.left,y,0,true,kind),"maintenance doors opened");
        f.level.loaded=false;
        try{f.fleet.removeStoppedWrecks(f.level.getServer());throw new AssertionError("unloaded wreck removed");}catch(IllegalStateException expected){}
        f.level.loaded=true;
        BlockPos second=new BlockPos(f.left+1,car.fleetDeckY,2+car.fleetZ);
        f.level.failAt=second;before=new HashMap<>(f.level.blocks);
        try{f.fleet.removeStoppedWrecks(f.level.getServer());throw new AssertionError("failed removal accepted");}catch(IllegalStateException expected){}
        check(before.equals(f.level.blocks)&&car.fleetMaterialized,"wreck salvage rolls back, ownership retained");
        check(f.fleet.removeStoppedWrecks(f.level.getServer())>0,"explicit salvage removes known parts");
        check(!car.fleetMaterialized&&f.fleet.manualRescueAllowed()&&f.fleet.repairAccessSafe(),"repair available after salvage, no automatic movement");
        check(f.level.getBlockState(foreign).is(Blocks.STONE_BRICKS),"foreign block preserved");
        check(car.id.equals(id)&&car.config.home(stops)==floor,"ownership and home unchanged");
        PhysicalLiftFleet restarted=new PhysicalLiftFleet(f.level,f.tower,f.shaft);
        check(restarted.manualRescueAllowed()&&!restarted.initialize(),"explicit stop survives reload after salvage");
        check(restarted.mayOpenMaintenanceDoor(floor),"reloaded inspection accessible");
        check(LiftIronDoorActuator.apply(f.level,f.left,y,0,false,kind),"close maintenance door");
        BlockPos door=new BlockPos(f.left+1,y+1,13);
        var closed=f.level.getBlockState(door);
        f.level.setBlock(door,closed.setValue(net.minecraft.world.level.block.DoorBlock.OPEN,true),3);
        check(LiftIronDoorActuator.mode(f.level,f.left,y,0,kind)==LiftIronDoorActuator.Mode.DAMAGED,"vanilla open iron door not treated as closed");
        try{restarted.recoverStopped(f.level.getServer());throw new AssertionError("recovered with swung door");}catch(IllegalStateException expected){}
        check(LiftIronDoorActuator.apply(f.level,f.left,y,0,false,kind),"repair swung door");
        check(!restarted.recoverStopped(f.level.getServer())&&restarted.manualRescueAllowed(),"foreign obstruction prevents recommissioning");
        f.level.setBlock(foreign,Blocks.AIR.defaultBlockState(),3);
        check(restarted.recoverStopped(f.level.getServer()),"clear physical obstruction, recover");
        for(int stop:stops)restarted.enableStop(stop);
        check(restarted.canServePlayer(stops.getFirst(),stops.getLast()),"floor operable again");
        f.empty();System.out.println("PASS stopped repair workflow "+kind+": occupied/unloaded protection, rollback, salvage, foreign debris, persistent interlock, door repair, recommission");
    }
    static void directEmptyWreckRecovery(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2));var car=f.shaft.cars.getFirst();
        Villager rider=f.join(0,2);for(int t=0;t<10000&&(!onboard(rider)||rider.getY()<=65);t++)f.tick();
        check(onboard(rider)&&car.fleetMaterialized,"car moving");
        f.level.setBlock(new BlockPos(f.left+1,car.fleetDeckY+4,1+car.fleetZ),Blocks.AIR.defaultBlockState(),3);
        f.tick();emergencyUntilDone(f);check(f.fleet.hasStoppedWrecks(),"broken car remains");
        rider.teleportTo(10.5,65,15.5);
        check(f.fleet.recoverStopped(f.level.getServer()),"Recover directly removes empty known hull and recommissions healthy shaft");
        check(!car.fleetMaterialized&&f.fleet.canServe(0,2),"direct recovery leaves operational fleet");f.empty();
        System.out.println("PASS direct Recover stopped cars action with empty damaged cabin and closed doors");
    }
    static void eightCars(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,8,List.of(0,1,2,3,4,5,6,7));Map<Villager,Integer> riders=new LinkedHashMap<>();
        for(int floor:f.stops){int to=7-floor;riders.put(f.join(floor,to),to);}
        int peak=0,ticks=0;
        while(ticks++<50000&&(!f.fleet.safeToExtend()||f.active()>0)){
            f.tick();peak=Math.max(peak,f.active());check(f.fleet.state()!=GridLiftCabin.State.BLOCKED,"eight world cars halted: "+f.fleet.issue());
            for(var e:riders.entrySet())if(!f.fleet.controls(e.getKey().getUUID())){check(Math.abs(e.getKey().getY()-Geometry.floorY(64,e.getValue())-1)<.01,"eight-car passenger delivered");f.level.entities.remove(e.getKey().getUUID());}
        }
        check(ticks<50000&&peak>=4,"eight physical cars retire safely: peak="+peak+" ticks="+ticks);f.empty();
        System.out.println("PASS actual world adapter eight owned cars, eight journeys, shared home ticks="+ticks+" peak="+peak);
    }
    static void eightExpressCars(){
        Fixture f=new Fixture(Kind.ELEVATOR_EXPRESS,0,List.of(0,15));
        int limit=LiftConstruction.fleetMaxCars(f.tower,f.shaft);
        check(limit==8,"two express landings commissioned; eight owned cars allowed");
        for(int i=0;i<limit;i++){f.shaft.addCar();f.shaft.cars.getLast().config.setHome(0,f.stops);}
        try{f.shaft.addCar();throw new AssertionError("ninth express car");}catch(IllegalStateException expected){}
        Map<Villager,Integer> riders=new LinkedHashMap<>();
        for(int i=0;i<12;i++){riders.put(f.join(0,15),15);riders.put(f.join(15,0),0);}
        int peak=0,ticks=0;
        while(ticks++<60000&&(!f.fleet.safeToExtend()||f.active()>0)){
            f.tick();peak=Math.max(peak,f.active());check(f.fleet.state()!=GridLiftCabin.State.BLOCKED,"eight express halted: "+f.fleet.issue());
            var it=riders.entrySet().iterator();while(it.hasNext()){var e=it.next();if(!f.fleet.controls(e.getKey().getUUID())){
                check(Math.abs(e.getKey().getY()-Geometry.floorY(64,e.getValue())-1)<.01,"express passenger delivered");
                check(!e.getKey().isNoAi(),"express rider released");f.level.entities.remove(e.getKey().getUUID());it.remove();}}
        }
        check(ticks<60000&&riders.isEmpty()&&peak>=2,"eight express cars retire: peak="+peak+" ticks="+ticks);f.empty();
        System.out.println("PASS eight express owned cars, 24 riders, two stops, shared home ticks="+ticks+" peak="+peak);
    }
    /** Real passenger trips at every phase of the 10-tick active inspection.
     * Read back actual door cells and verify vertical movement cadence. */
    static void departurePhasesAndSpeed(){
        int scenarios=0;
        for(Kind kind:List.of(Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_EXPRESS)){
            int target=kind==Kind.ELEVATOR_EXPRESS?15:2;
            int maximum=kind==Kind.ELEVATOR_EXPRESS?6:2;
            for(int offset=0;offset<10;offset++){
                Fixture f=new Fixture(kind,1,kind==Kind.ELEVATOR_EXPRESS?List.of(0,target):List.of(0,1,target));
                for(int t=0;t<offset;t++)f.tick();
                Villager v=f.join(0,target);var car=f.shaft.cars.getFirst();
                int lastY=car.fleetDeckY,lastZ=-1,lastVertical=-1,lastHorizontal=-1,observed=0,horizontal=0,t=0,verticalStep=0;
                while(t++<12000&&!f.fleet.safeToExtend()){
                    f.tick();check(f.fleet.state()!=GridLiftCabin.State.BLOCKED,"phase "+offset+" "+kind+" "+f.fleet.issue());
                    for(int floor:f.stops){int y=Geometry.floorY(64,floor);
                        var mode=LiftIronDoorActuator.mode(f.level,f.left,y,0,kind);
                        check(mode!=LiftIronDoorActuator.Mode.OPEN||f.fleet.doorOpenAt(new Geometry.Pos(f.left+1,y+1,13)),"actual open door lacks live authorization");
                    }
                    if(t%11==0)f.auditRooms();
                    if(car.fleetMaterialized&&lastZ==car.fleetZ&&Math.abs(car.fleetDeckY-lastY)==1){
                        if(lastVertical>=0){int expected=LiftSpeedProfile.ticks(verticalStep,target*Geometry.FLOOR_PITCH-verticalStep,maximum);check(t-lastVertical==expected,"wrong vertical cadence for "+kind+" step="+verticalStep+": "+(t-lastVertical)+" expected="+expected);observed++;}
                        lastVertical=t;verticalStep++;
                    }else if(car.fleetZ!=lastZ){lastVertical=-1;verticalStep=0;}
                    if(car.fleetMaterialized&&lastY==car.fleetDeckY&&Math.abs(car.fleetZ-lastZ)==1){
                        if(lastHorizontal>=0&&t-lastHorizontal<=8){check(t-lastHorizontal==8,"wrong horizontal cadence for "+kind+": "+(t-lastHorizontal));horizontal++;}
                        lastHorizontal=t;
                    }else if(car.fleetDeckY!=lastY)lastHorizontal=-1;
                    lastY=car.fleetDeckY;lastZ=car.fleetZ;
                    if(!f.fleet.controls(v.getUUID())){check(Math.abs(v.getY()-Geometry.floorY(64,target)-1)<.01,"phase rider not delivered");f.level.entities.remove(v.getUUID());}
                }
                check(observed>0&&horizontal>0&&t<12000&&f.shaft.disabledStops.isEmpty(),"phase or cadence regression "+kind);f.empty();scenarios++;
            }
        }
        System.out.println("PASS "+scenarios+" inspection phases / actual door authorization / staged vertical acceleration/deceleration and 8 horizontal tick speed");
    }
    static void markerApproach(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2));
        var door=new Geometry.Pos(f.left+1,70,14);
        check(RoomMarkerPlacement.reservedLiftApproach(f.tower,door),"door approach reserved");
        var safe=RoomMarkerPlacement.liftSideAnchor(f.tower,f.kind,door,Set.of()).orElseThrow().pos();
        check(safe.x()==f.left||safe.x()==f.left+f.kind.width-1,"same shaft side marker");
        check(!RoomMarkerPlacement.reservedLiftApproach(f.tower,safe),"side marker outside approach");
        check(!RoomMarkerPlacement.reservedLiftApproach(f.tower,RoomMarkerPlacement.snap(f.tower,door,Set.of()).pos()),"generic marker must avoid approach");
        var marker=new net.minecraft.world.level.block.Block("room marker");
        BlockPos side=MinecraftWorldView.bp(safe),blocked=MinecraftWorldView.bp(door);
        f.level.setBlock(side,marker.defaultBlockState(),3);
        Villager v=f.join(0,2);
        for(int t=0;t<5000&&(!onboard(v)||v.getY()<=65);t++)f.tick();
        check(onboard(v)&&v.getY()>65,"legal side marker must allow travel");
        f.level.setBlock(blocked,marker.defaultBlockState(),3);
        for(int t=0;t<30&&!f.fleet.evacuating();t++)f.tick();
        check(f.shaft.disabledStops.contains(1)&&f.fleet.issue().contains("blocked corridor")&&f.fleet.issue().contains("room marker"),"unsafe marker precisely diagnosed, not ignored: "+f.fleet.issue());
        emergencyUntilDone(f);
        f.level.setBlock(blocked,Blocks.AIR.defaultBlockState(),3);
        check(f.fleet.enableStop(1),"re-enable after moving marker");
        check(f.level.getBlockState(side).is(marker),"legal marker untouched");f.empty();
        System.out.println("PASS safe side marker placement, existing obstructing marker detection, recovery");
    }
    static void fullCarAndBypass(Kind kind){
        List<Integer> stops=kind==Kind.ELEVATOR_EXPRESS?List.of(0,15,30):List.of(0,1,2);
        int from=stops.get(1),up=stops.get(2),down=stops.getFirst(),capacity=LiftCabinProfile.of(kind).passengerCapacity();
        Fixture f=new Fixture(kind,1,stops,capacity+12);
        f.shaft.cars.getFirst().config.setHome(from,stops);
        BlockPos side=new BlockPos(f.left+kind.width-1,Geometry.floorY(64,from)+1,14);
        var marker=new net.minecraft.world.level.block.Block("room marker");f.level.setBlock(side,marker.defaultBlockState(),3);
        Villager first=f.join(from,up),opposite=f.join(from,down);
        List<Villager> group=new ArrayList<>();group.add(first);
        for(int i=1;i<capacity;i++)group.add(f.join(from,up));
        Villager overflow=f.join(from,up);
        boolean passed=false,compacted=false,full=false,firstTripDone=false;int t=0;
        while(t++<40000&&!f.fleet.safeToExtend()){
            f.tick();check(f.fleet.state()!=GridLiftCabin.State.BLOCKED,"full/mixed queue halted: "+f.fleet.issue());
            check(f.fleet.ridingCount()<=capacity,"registered passengers exceed hard capacity");
            check(f.level.entities.values().stream().filter(FleetWorldAdapterTest::onboard).count()<=capacity,"physical occupants exceed hard capacity");
            if(group.getLast().getZ()<15.2&&f.fleet.waiting(opposite.getUUID())&&opposite.getZ()>15.2)passed=true;
            if(f.fleet.waiting(opposite.getUUID())&&Math.abs(opposite.getX()-.5)<.2)compacted=true;
            if(group.stream().allMatch(v->onboard(v))&&f.fleet.waiting(opposite.getUUID())&&f.fleet.waiting(overflow.getUUID()))full=true;
            if(!f.fleet.controls(first.getUUID())){firstTripDone=true;check(Math.abs(first.getY()-Geometry.floorY(64,up)-1)<.01,"lead not delivered");}
            for(Villager v:group){if(!f.fleet.controls(v.getUUID())){check(Math.abs(v.getY()-Geometry.floorY(64,up)-1)<.01,"full car rider not delivered");f.level.entities.remove(v.getUUID());}}
            if(!f.fleet.controls(opposite.getUUID())){check(firstTripDone&&Math.abs(opposite.getY()-Geometry.floorY(64,down)-1)<.01,"opposite rider served in wrong order or lost");f.level.entities.remove(opposite.getUUID());}
            if(!f.fleet.controls(overflow.getUUID())){check(Math.abs(overflow.getY()-Geometry.floorY(64,up)-1)<.01,"overflow rider lost");f.level.entities.remove(overflow.getUUID());}
        }
        check(t<40000&&passed&&compacted&&full,"mixed queue full load missing: "+kind+" t="+t+" passed="+passed+" compact="+compacted+" full="+full);check(f.level.getBlockState(side).is(marker),"passing must preserve side marker");f.empty();
        System.out.println("PASS "+kind+" full "+capacity+" passenger cabin, visible mixed queue bypass, compaction and overflow ticks="+t);
    }
    static void farBypass(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,2,List.of(0,1,2),100);
        f.shaft.cars.get(0).config.direction=FleetCarConfig.Direction.DOWN;
        f.shaft.cars.get(1).config.direction=FleetCarConfig.Direction.UP;
        for(var c:f.shaft.cars)c.config.setHome(1,f.stops);
        List<Villager> down=new ArrayList<>();for(int i=0;i<90;i++)down.add(f.join(1,0));
        Villager up=f.join(1,2);boolean passed=false;int t=0;
        while(t++<30000&&!f.fleet.safeToExtend()){
            f.tick();check(f.fleet.state()!=GridLiftCabin.State.BLOCKED,"far bypass halted: "+f.fleet.issue());
            if(!f.fleet.controls(up.getUUID())){check(Math.abs(up.getY()-75)<.01,"far eligible rider cancelled or lost");passed|=down.stream().anyMatch(v->f.fleet.waiting(v.getUUID()));f.level.entities.remove(up.getUUID());}
            for(var it=down.iterator();it.hasNext();){Villager v=it.next();if(!f.fleet.controls(v.getUUID())){check(Math.abs(v.getY()-65)<.01,"earlier rider lost");f.level.entities.remove(v.getUUID());it.remove();}}
        }
        check(t<30000&&down.isEmpty()&&passed,"long incompatible queue not bypassed");f.empty();
        System.out.println("PASS 90 down + 1 up: distant eligible rider bypasses older incompatible queue without timeout ticks="+t);
    }
    static void eightExpressLoaded(){
        Fixture f=new Fixture(Kind.ELEVATOR_EXPRESS,8,List.of(0,15),145);
        Map<Villager,Integer> riders=new LinkedHashMap<>();
        for(int i=0;i<128;i++){riders.put(f.join(0,15),15);riders.put(f.join(15,0),0);}
        Set<UUID> dispatched=new HashSet<>();int peak=0,ticks=0;
        while(ticks++<80000&&!f.fleet.safeToExtend()){
            f.tick();peak=Math.max(peak,f.active());check(f.fleet.state()!=GridLiftCabin.State.BLOCKED,"large express load halted: "+f.fleet.issue());
            for(var c:f.shaft.cars)if(c.fleetMaterialized)dispatched.add(c.id);
            var it=riders.entrySet().iterator();while(it.hasNext()){var e=it.next();if(!f.fleet.controls(e.getKey().getUUID())){
                check(Math.abs(e.getKey().getY()-Geometry.floorY(64,e.getValue())-1)<.01,"large express load rider not delivered");
                check(!e.getKey().isNoAi(),"large express load rider not released");f.level.entities.remove(e.getKey().getUUID());it.remove();}}
        }
        check(ticks<80000&&riders.isEmpty()&&dispatched.size()==8&&peak>=4,"large express load failed; cars="+dispatched.size()+" peak="+peak+" remaining="+riders.size());f.empty();
        System.out.println("PASS eight Express cars / 256 riders / two stations: all "+dispatched.size()+" cars materialized, peak="+peak+", ticks="+ticks);
    }
    /** Real R7.34 repro: a stationary corridor user at Z14.5 was inside
     * the obsolete Z14.25-expanded door query because of its body radius. */
    static void crowdedCorridorAndDebugTool(){
        for(Kind kind:List.of(Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_EXPRESS)){
            int dest=kind==Kind.ELEVATOR_EXPRESS?15:1;
            Fixture f=new Fixture(kind,2,List.of(0,dest));
            List<Villager> bystanders=new ArrayList<>();
            for(int floor:f.stops)for(int x=f.left+1;x<f.left+1+f.profile.doorColumns();x++){
                Villager bystander=new Villager(f.level);
                bystander.teleportTo(x+.5,Geometry.floorY(64,floor)+1,14.5);bystanders.add(bystander);
                check(LiftIronDoorActuator.doorwayClear(f.level,f.left,Geometry.floorY(64,floor),0,kind),"normal corridor body outside actual door");
            }
            // Scanner placed in the corridor must not disable a commissioned floor.
            f.level.setBlock(new BlockPos(f.left+1,65,15),Blocks.DEBUG_BLOCK.defaultBlockState(),3);
            List<Villager> riders=new ArrayList<>();for(int i=0;i<Math.min(6,f.profile.passengerCapacity());i++)riders.add(f.join(0,dest));
            int ticks=0;while(ticks++<12000&&!f.fleet.safeToExtend()){
                f.tick();check(f.fleet.state()!=GridLiftCabin.State.BLOCKED,"hall crowd caused false emergency "+kind+": "+f.fleet.issue());
                for(Villager bystander:bystanders)check(Math.abs(bystander.getZ()-14.5)<.01,"unrelated hallway villager was moved by lift");
                for(Villager r:riders)if(!f.fleet.controls(r.getUUID())){check(Math.abs(r.getY()-Geometry.floorY(64,dest)-1)<.01,"not delivered");f.level.entities.remove(r.getUUID());}
            }
            check(ticks<12000&&f.fleet.safeToExtend(),"crowded lift finished");f.empty();
        }
        System.out.println("PASS all three types: stationary corridor crowds, transparent Debug Block, physical delivery and retirement");
    }
    static void trueDoorObstruction(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1));Villager rider=f.join(0,1);
        for(int i=0;i<3000&&!f.fleet.hasRiders();i++)f.tick();check(f.fleet.hasRiders(),"boarded");
        var obstacle=new net.minecraft.world.entity.Entity(f.level);obstacle.teleportTo(f.left+1.5,65,13.5);
        check(!LiftIronDoorActuator.doorwayClear(f.level,f.left,64,0,f.kind),"actual door occupied");
        check(!LiftIronDoorActuator.apply(f.level,f.left,64,0,false,f.kind),"actuator refuses to close on entity");
        for(int i=0;i<150;i++){f.tick();check(f.shaft.cars.getFirst().fleetMaterialized&&f.shaft.cars.getFirst().fleetDeckY==64,"occupied open door prevents departure");check(f.fleet.ready(),"short obstruction is not a disaster");}
        obstacle.discard();for(int i=0;i<5000&&!f.fleet.safeToExtend();i++)f.tick();
        check(f.fleet.safeToExtend()&&Math.abs(rider.getY()-70)<.01,"cleared opening allows trip to finish");f.empty();
        System.out.println("PASS genuine occupied door cannot close or move until obstruction clears");
    }
    static void collectiveAndRolling(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2,3,4));
        Villager a=f.join(0,2),b=f.join(1,4),c=f.join(2,4);int trips=0;boolean prior=false;int tick=0;
        while(tick++<10000&&!f.fleet.safeToExtend()){f.tick();boolean active=f.active()>0;if(active&&!prior)trips++;prior=active;check(f.fleet.ready(),"collective halted "+f.fleet.issue());}
        check(tick<10000&&trips==1&&Math.abs(a.getY()-75)<.01&&Math.abs(b.getY()-85)<.01&&Math.abs(c.getY()-85)<.01,"multi-origin sweep in one physical trip");f.empty();
        Fixture g=new Fixture(Kind.ELEVATOR_STANDARD,2,List.of(0,1,2,3,4,5,6,7,8));Villager early=g.join(0,8);
        for(int i=0;i<1000&&!g.fleet.hasRiders();i++)g.tick();check(g.fleet.hasRiders(),"first trip underway");
        Villager later=g.join(7,6);boolean simultaneous=false;
        for(int i=0;i<20000&&!g.fleet.safeToExtend();i++){g.tick();simultaneous|=g.active()==2;check(g.fleet.ready(),"rolling halt "+g.fleet.issue());}
        check(g.fleet.safeToExtend()&&simultaneous&&Math.abs(early.getY()-105)<.01&&Math.abs(later.getY()-95)<.01,"late call admitted while peer active");g.empty();
        System.out.println("PASS multi-origin pickup sweep and rolling admission of late call");
    }
    static void latePickupWhileTraveling(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2,3,4,5,6,7,8));Villager first=f.join(0,8);
        var owner=f.shaft.cars.getFirst();int tick=0;while(tick++<4000&&!(owner.fleetMaterialized&&owner.fleetZ==ThreeLaneLiftTraffic.UP_Z&&owner.fleetDeckY>64))f.tick();
        check(tick<4000,"first car physically underway");Villager late=f.join(3,6);
        boolean prior=true;int spawnCount=1;while(tick++<16000&&!f.fleet.safeToExtend()){f.tick();boolean active=f.active()>0;if(active&&!prior)spawnCount++;prior=active;check(f.fleet.ready(),"late insert halted "+f.fleet.issue());}
        check(f.fleet.safeToExtend()&&spawnCount==1&&Math.abs(first.getY()-105)<.01&&Math.abs(late.getY()-95)<.01,"new intermediate pickup and drop in existing trip rather than return-home cycle: spawns="+spawnCount);
        f.empty();System.out.println("PASS in-flight insertion of brand-new intermediate pickup and drop, same physical car");
    }
    static void renewWithoutDespawnAndDirection(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2,3,4));Villager a=f.join(0,3);
        int tick=0;while(tick++<4000&&!f.fleet.hasRiders())f.tick();check(f.fleet.hasRiders(),"first aboard");Villager b=f.join(1,4);
        int spawns=1;boolean prior=true;while(tick++<12000&&!f.fleet.safeToExtend()){f.tick();boolean active=f.active()>0;if(active&&!prior)spawns++;prior=active;check(f.fleet.ready(),"renewal halt "+f.fleet.issue());}
        check(f.fleet.safeToExtend()&&spawns==1&&Math.abs(a.getY()-80)<.01&&Math.abs(b.getY()-85)<.01,"closed-dock continuation without home/despawn, spawns="+spawns);f.empty();
        Fixture g=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2,3,4));g.shaft.cars.getFirst().config.direction=FleetCarConfig.Direction.DOWN;
        Villager down=g.join(2,1);int highest=64;boolean beforeBoard=true;int t=0;
        while(t++<15000&&!g.fleet.safeToExtend()){g.tick();var owner=g.shaft.cars.getFirst();if(beforeBoard&&owner.fleetMaterialized)highest=Math.max(highest,owner.fleetDeckY);if(g.fleet.hasRiders())beforeBoard=false;check(g.fleet.ready(),"down sweep halted");}
        check(highest==84&&g.fleet.safeToExtend()&&Math.abs(down.getY()-70)<.01,"down-only runs empty to upper terminal before pickup");g.empty();
        System.out.println("PASS closed-dock renewal without despawn and full one-way terminal sweep");
    }
    static void arrivingDoorMayOpen(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2));Villager rider=f.join(0,2);
        var obstacle=new Villager(f.level);obstacle.teleportTo(f.left+1.5,75,13.5);
        int t=0;boolean opened=false;
        while(t++<10000&&!f.fleet.safeToExtend()){f.tick();opened|=LiftIronDoorActuator.mode(f.level,f.left,74,0,f.kind)==LiftIronDoorActuator.Mode.OPEN;check(f.fleet.ready(),"arriving door falsely halted: "+f.fleet.issue());}
        check(opened&&f.fleet.safeToExtend()&&Math.abs(rider.getY()-75)<.01&&obstacle.getZ()>14,"occupied arrival threshold opens, then clears before departure");f.empty();
        System.out.println("PASS arrival door opens despite NPC in threshold; actual closing safety retained");
    }
    static net.minecraft.server.level.ServerPlayer player(Fixture f,int from,int to){
        var p=new net.minecraft.server.level.ServerPlayer(f.level);p.teleportTo(1.5,Geometry.floorY(64,from)+1,15.5);f.fleet.join(p,from,to);return p;
    }
    static void playerEvacuationPriority(){
        Fixture basement=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(-1,0,1));basement.fleet.setEvacuationMode(true);
        check(!basement.fleet.canServe(-1,0)&&basement.fleet.canServePlayer(-1,0),"evac basement needs stair, player exception remains");
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2),45);
        f.fleet.setEvacuationMode(true);f.shaft.cars.getFirst().config.direction=FleetCarConfig.Direction.UP;
        check(f.fleet.canServe(2,0)&&!f.fleet.canServe(0,2)&&f.fleet.canServePlayer(0,2),"evacuation direction overrides normal car config");
        List<Villager> npcs=new ArrayList<>();for(int i=0;i<21;i++)npcs.add(f.join(2,0));
        var first=player(f,0,2);var second=player(f,0,1);
        boolean firstDone=false,secondDone=false;int delivered=0;
        for(int tick=0;tick<25000&&!f.fleet.safeToExtend();tick++){
            f.tick();check(f.fleet.ready(),"priority halt "+f.fleet.issue());
            if(!firstDone&&!f.fleet.controls(first.getUUID())){firstDone=true;check(first.getY()==75,"first player destination");f.level.entities.remove(first.getUUID());}
            if(!secondDone&&!f.fleet.controls(second.getUUID())){secondDone=true;check(second.getY()==70,"second player destination");f.level.entities.remove(second.getUUID());}
            for(var v:npcs)if(f.level.entities.containsKey(v.getUUID())&&!f.fleet.controls(v.getUUID())){check(firstDone&&secondDone,"NPC dispatched before pending players");check(v.getY()==65,"NPC down only");f.level.entities.remove(v.getUUID());delivered++;}
        }
        check(firstDone&&secondDone&&delivered==21,"all priority riders delivered");f.empty();
        f.fleet.setEvacuationMode(false);check(f.fleet.canServe(0,2)&&!f.fleet.canServe(2,0),"normal car configuration restored");
        System.out.println("PASS evacuation mode, two equal-priority players override up and 21 downward NPCs, normal config restored");
    }
    static void lateEvacuationPlayer(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2,3),44);f.fleet.setEvacuationMode(true);
        List<Villager> npcs=new ArrayList<>();for(int i=0;i<21;i++)npcs.add(f.join(3,0));
        for(int i=0;i<30;i++)f.tick();check(f.active()==1,"car assigned and active before late player");
        var a=player(f,3,0);var b=player(f,3,0);List<UUID> boarded=new ArrayList<>();
        for(int i=0;i<30000&&!f.fleet.safeToExtend();i++){
            f.tick();check(f.fleet.ready(),"late priority halt "+f.fleet.issue());
            for(var v:List.of(a,b))if(f.fleet.controls(v.getUUID())&&!f.fleet.waiting(v.getUUID())&&!boarded.contains(v.getUUID()))boarded.add(v.getUUID());
            for(var v:npcs)if(f.fleet.controls(v.getUUID())&&!f.fleet.waiting(v.getUUID())&&!boarded.contains(v.getUUID()))boarded.add(v.getUUID());
            for(var v:List.of(a,b))if(!f.fleet.controls(v.getUUID())){check(v.getY()==65,"late player delivered");f.level.entities.remove(v.getUUID());}
            for(var v:npcs)if(!f.fleet.controls(v.getUUID())){check(v.getY()==65,"late priority NPC delivered");f.level.entities.remove(v.getUUID());}
        }
        check(boarded.size()==23&&boarded.get(0).equals(a.getUUID())&&boarded.get(1).equals(b.getUUID()),"late player FIFO ahead of reserved hall NPCs: "+boarded.size());f.empty();
        System.out.println("PASS two late evac player calls preempt unboarded NPC reservations in FIFO order");
    }
    static void guidedQueueAndClient(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2));
        var p=new net.minecraft.server.level.ServerPlayer(f.level);
        p.teleportTo(5.5,65,14.5);f.fleet.join(p,0,2);
        Villager v=new Villager(f.level);v.teleportTo(6.5,65,14.5);f.fleet.join(v,0,2);
        int sent=net.neoforged.neoforge.network.PacketDistributor.sent;
        for(int i=0;i<19;i++){f.tick();check(p.teleports==1&&v.teleports==1,"queue walking never teleports");}
        check(p.moves>5&&v.moves>5&&p.maxWalk<=.190001&&v.maxWalk<=.190001,"player and villager each walk in bounded native steps");
        check(net.neoforged.neoforge.network.PacketDistributor.sent>sent,"server sends committed local movement targets to player");
        check(f.fleet.cancelWaiting(p),"walking player can cancel");check(f.fleet.cancelWaiting(v),"walking villager can cancel");
        var local=new net.minecraft.server.level.ServerPlayer(f.level);local.teleportTo(7.5,65,15.5);
        new GuidedWalkPayload(7.69,65,15.5).follow(local);
        check(local.teleports==1&&local.moves==1&&Math.abs(local.getX()-7.69)<1e-6,"local target uses native collision movement");
        new GuidedWalkPayload(7.69,75,15.5).follow(local);
        check(local.moves==1&&local.getY()==65,"stale vertical packet ignored, not a teleport");
        f.level.setBlock(new BlockPos(8,65,15),Blocks.STONE_BRICKS.defaultBlockState(),3);
        new GuidedWalkPayload(8.10,65,15.5).follow(local);
        check(local.getX()<8&&local.teleports==1,"client walk collides with solid obstruction");
        System.out.println("PASS native queue walking for player + villager, client target, cancellation and collision");
    }
    static void dormantRelocation(){
        for(Kind kind:List.of(Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_EXPRESS)){
            List<Integer> stops=kind==Kind.ELEVATOR_EXPRESS?List.of(0,15,30):List.of(0,1,2,3);
            Fixture f=new Fixture(kind,2,stops);var a=f.shaft.cars.getFirst();var b=f.shaft.cars.getLast();
            int target=stops.getLast();a.config.setHome(target,stops);b.config.setHome(target,stops);
            check(a.currentFloor()==0&&b.currentFloor()==0,"config must not overwrite stored origin");
            Map<UUID,Integer> lastY=new HashMap<>();Set<UUID> spawned=new HashSet<>();Map<UUID,Integer> vertical=new HashMap<>();
            for(int t=0;t<30000&&!f.fleet.safeToExtend();t++){
                f.tick();check(f.fleet.ready(),"reposition halted "+f.fleet.issue());
                for(var c:f.shaft.cars)if(c.fleetMaterialized){
                    if(spawned.add(c.id))check(c.fleetDeckY==64&&c.fleetZ==ThreeLaneLiftTraffic.DOCK_Z,"must spawn at previous logical dock");
                    Integer prev=lastY.put(c.id,c.fleetDeckY);if(prev!=null){check(Math.abs(prev-c.fleetDeckY)<=1,"vertical teleport during relocation");if(prev!=c.fleetDeckY)vertical.merge(c.id,1,Integer::sum);}
                }
            }
            check(f.fleet.safeToExtend()&&spawned.size()==2&&f.active()==0,"both cars retire at common new home");
            for(var c:f.shaft.cars)check(c.currentFloor()==target&&vertical.getOrDefault(c.id,0)==target*Geometry.FLOOR_PITCH,"actual physical distance, final stored floor");
            f.empty();
            // The next trip must start there even if the car is dormant.
            a.config.direction=FleetCarConfig.Direction.DOWN;b.config.direction=FleetCarConfig.Direction.UP;
            var rider=f.join(target,0);boolean seen=false;
            for(int t=0;t<30000&&!f.fleet.safeToExtend();t++){
                f.tick();check(f.fleet.ready(),"next trip halted");
                if(a.fleetMaterialized&&!seen){seen=true;check(a.fleetDeckY==Geometry.floorY(64,target),"next trip spawns at last real dock");}
            }
            check(seen&&f.fleet.safeToExtend()&&Math.abs(rider.getY()-65)<.01,"next trip delivered");f.empty();
        }
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2,3));var c=f.shaft.cars.getFirst();
        f.fleet.disableStop(0,f.level.getServer());c.config.setHome(3,f.stops);
        for(int i=0;i<100;i++)f.tick();check(c.currentFloor()==0&&!c.fleetMaterialized,"disabled parking origin cannot teleport or spawn");
        f.fleet.enableStop(0);for(int i=0;i<10000&&!f.fleet.safeToExtend();i++)f.tick();
        check(f.fleet.safeToExtend()&&c.currentFloor()==3,"relocation resumes after origin repair");f.empty();
        System.out.println("PASS dormant relocation all three types, shared destination, physical distance, disabled origin and next trip");
    }
    static void parkedOriginPersistence() throws Exception {
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2,3));var c=f.shaft.cars.getFirst();
        c.config.setHome(1,f.stops);
        for(int i=0;i<10000&&!f.fleet.safeToExtend();i++)f.tick();
        check(c.currentFloor()==1&&!c.fleetMaterialized,"parked on floor 1 before save");
        c.config.setHome(3,f.stops); // Save the new target before any motion.
        Universe u=new Universe();u.towers.put(f.tower.id,f.tower);
        var dir=java.nio.file.Files.createTempDirectory("fleet-parked-origin");var path=dir.resolve("state.dat");
        try{
            BinaryStore.save(path,u);var restored=BinaryStore.load(path).towers.get(f.tower.id);var shaft=restored.shafts.get(f.shaft.id);var car=shaft.cars.getFirst();
            check(car.currentFloor()==1&&car.config.home(f.stops)==3&&!car.fleetMaterialized,"snapshot preserves actual floor AND new target");
            var fleet=new PhysicalLiftFleet(f.level,restored,shaft);check(fleet.initialize(),"reinitialize parked fleet");boolean seen=false;
            for(int i=0;i<10000&&!fleet.safeToExtend();i++){
                fleet.tick(f.level.getServer());check(fleet.ready(),"restored relocation halted");
                if(car.fleetMaterialized&&!seen){seen=true;check(car.fleetDeckY==69,"first spawn after load is actual saved dock");}
            }
            check(seen&&fleet.safeToExtend()&&car.currentFloor()==3&&!car.fleetMaterialized,"restored car really travels to new home");f.empty();
        }finally{java.nio.file.Files.deleteIfExists(path);java.nio.file.Files.deleteIfExists(dir.resolve("state.dat.bak"));java.nio.file.Files.deleteIfExists(dir);}
        System.out.println("PASS persisted parked origin and separate home target across save/load and runtime restart");
    }
    static void activeHomeChange(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2,3,4));var c=f.shaft.cars.getFirst();Villager rider=f.join(0,4);
        for(int i=0;i<5000&&!f.fleet.hasRiders();i++)f.tick();check(f.fleet.hasRiders(),"rider aboard before changing home");
        c.config.setHome(2,f.stops);int lastY=c.fleetDeckY;boolean dormantBeforeTarget=false;
        for(int i=0;i<20000&&!f.fleet.safeToExtend();i++){
            f.tick();check(f.fleet.ready(),"active home change halted "+f.fleet.issue());
            if(c.fleetMaterialized){check(Math.abs(lastY-c.fleetDeckY)<=1,"no pose jump after active home change");lastY=c.fleetDeckY;}
            else if(c.currentFloor()!=2)dormantBeforeTarget=true;
        }
        check(f.fleet.safeToExtend()&&c.currentFloor()==2&&!dormantBeforeTarget&&Math.abs(rider.getY()-85)<.01,"finish passenger trip and drive to new home without despawn");f.empty();
        System.out.println("PASS active home change preserves rider and redirects at empty dock");
    }
    static void layeredQueueAndOverlap() throws Exception {
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,4,List.of(0,1,2,3),7);
        // Right side has plenty of purchased land, but a real wall blocks the
        // old geometric choice; queue doubles back over the longer actual side.
        f.level.setBlock(new BlockPos(3,65,15),Blocks.STONE_BRICKS.defaultBlockState(),3);
        var preview=f.fleet.demoEntry(0);check(preview.getX()==0,"queue starts at door");
        Map<Villager,Integer> riders=new LinkedHashMap<>();List<Integer> positions=new ArrayList<>();
        for(int i=0;i<96;i++){positions.add(f.fleet.demoEntry(0).getX());riders.put(f.join(0,3),3);}
        check(positions.get(1)==-1&&positions.get(12)==-12&&positions.get(13)==-11&&positions.get(24)==0&&positions.get(25)==-1,"one-row folded position order "+positions.subList(0,30));
        check(f.fleet.waitingCount(0)==96,"all queued, not corridor capped");
        int peak=0,peakRiders=0,tick=0;Set<UUID> used=new HashSet<>();
        while(tick++<30000&&!f.fleet.safeToExtend()){
            f.tick();check(f.fleet.ready(),"layered queue emergency "+f.fleet.issue());peak=Math.max(peak,f.active());peakRiders=Math.max(peakRiders,f.fleet.ridingCount());for(var c:f.shaft.cars)if(c.fleetMaterialized)used.add(c.id);
            for(var it=riders.entrySet().iterator();it.hasNext();){var e=it.next();if(!f.fleet.controls(e.getKey().getUUID())){check(Math.abs(e.getKey().getY()-80)<.01,"layered queue rider not delivered");f.level.entities.remove(e.getKey().getUUID());it.remove();}}
        }
        check(riders.isEmpty()&&f.fleet.safeToExtend()&&used.size()==4&&peak>=2,"all finish / four cars used");f.empty();
        System.out.println("PASS 96 passengers fold over 13 cells, all four cars used, peak="+peak+", peak riders="+peakRiders+", ticks="+tick);
        var level=new ServerLevel();var sb=level.getServer().getScoreboard();var original=sb.addPlayerTeam("original");var player=new net.minecraft.server.level.ServerPlayer(level);var npc=new Villager(level);sb.addPlayerToTeam(player.getScoreboardName(),original);
        var tmp=java.nio.file.Files.createTempDirectory("sbt-traffic-teams");var path=tmp.resolve("teams.properties");var overlap=new TrafficOverlap();
        try{overlap.start(level.getServer(),path);overlap.sync(level.getServer(),level,Set.of(player.getUUID(),npc.getUUID()));
            var controlled=sb.getPlayersTeam(player.getScoreboardName());check(controlled==sb.getPlayersTeam(npc.getScoreboardName())&&controlled.getCollisionRule()==net.minecraft.world.scores.Team.CollisionRule.NEVER,"controlled entity push disabled");
            check(java.nio.file.Files.exists(path),"previous team durably recorded");overlap.sync(level.getServer(),level,Set.of(npc.getUUID()));check(sb.getPlayersTeam(player.getScoreboardName())==original,"player original team restored after release");
            overlap.sync(level.getServer(),level,Set.of(player.getUUID(),npc.getUUID()));var restart=new TrafficOverlap();restart.start(level.getServer(),path);
            check(sb.getPlayersTeam(player.getScoreboardName())==original&&sb.getPlayersTeam(npc.getScoreboardName())==null,"startup restores original team and clears stale NPC");restart.stop(level.getServer());
        }finally{java.nio.file.Files.deleteIfExists(path);java.nio.file.Files.deleteIfExists(tmp);}
        System.out.println("PASS temporary vanilla no-push team, restore after release and restart");
    }
    static void upperOnlyPurchasedFleet(Kind kind,List<Integer> stops){
        Fixture f=new Fixture(kind,0,stops);
        f.shaft.minFloor=0;f.shaft.maxFloor=99;
        int low=stops.getFirst(),high=stops.getLast();
        var newCar=LiftConstruction.purchaseFleetCar(f.tower,f.shaft);
        check(newCar.currentFloor()==low,"new purchase real dock");
        f.shaft.addCar();var legacy=f.shaft.cars.getLast();legacy.config.home=high;
        check(legacy.currentFloor()==0,"reproduce R7.39 phantom origin");
        var restarted=new PhysicalLiftFleet(f.level,f.tower,f.shaft);check(restarted.initialize(),"recommission upper fleet");
        check(legacy.currentFloor()==low&&legacy.config.home==high,"legacy correction, home still separate");
        check(restarted.playerDestinations(low).contains(high)&&restarted.playerDestinations(high).contains(low),"hall buttons expose bidirectional stops");
        var actor=new net.minecraft.server.level.ServerPlayer(f.level);
        var pos=restarted.demoEntry(high);actor.teleportTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5);restarted.join(actor,high,low);
        boolean spawned=false;int tick=0;
        while(tick++<30000&&!restarted.safeToExtend()){
            restarted.tick(f.level.getServer());check(restarted.ready(),"upper fleet halted: "+restarted.issue());
            if(legacy.fleetMaterialized&&!spawned){spawned=true;check(legacy.fleetDeckY==Geometry.floorY(64,low),"legacy car physically starts at corrected built dock, not new home");}
        }
        check(spawned&&restarted.safeToExtend()&&!restarted.controls(actor.getUUID())&&Math.abs(actor.getY()-Geometry.floorY(64,low)-1)<.01,"upper fleet actual passenger journey");
        check(newCar.currentFloor()==low&&legacy.currentFloor()==high,"both real parking targets reached");f.empty();
        System.out.println("PASS upper-only "+kind+" new/legacy purchase and player hall destinations, actual ride and relocation");
    }
    static void cachedStatusDoesNotStrandParkedCars(){
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,3,List.of(2,3,4,5));
        // Remove shared rear facade glass, outside the actual lift envelope.
        // This is enough to reproduce the generic validator's INVALID cache.
        for(Room r:f.tower.rooms.values()){
            var rear=new BlockPos(f.left+1,Geometry.floorY(64,r.floor)+2,16);
            f.level.setBlock(rear,Blocks.AIR.defaultBlockState(),3);
            check(Builder.validate(f.tower,r,f.inspection)==Status.INVALID,"real shared facade loss invalidates generic room");
        }
        check(LiftConstruction.serviceFloors(f.tower,f.shaft).isEmpty(),"old path loses all stops");
        check(f.fleet.playerDestinations(3).equals(List.of(2,4,5)),"parked fleet accepts calls despite stale cache");
        var restored=new PhysicalLiftFleet(f.level,f.tower,f.shaft);
        check(restored.initialize()&&restored.canServe(5,2),"restart uses verified physical stops");
        var actor=new net.minecraft.server.level.ServerPlayer(f.level);var p=f.fleet.demoEntry(5);actor.teleportTo(p.getX()+.5,p.getY(),p.getZ()+.5);f.fleet.join(actor,5,2);
        for(int i=0;i<10000&&!f.fleet.safeToExtend();i++){f.tick();check(f.fleet.ready(),"stale cache halted ride: "+f.fleet.issue());}
        check(!f.fleet.controls(actor.getUUID())&&Math.abs(actor.getY()-Geometry.floorY(64,2)-1)<.01,"physical delivery with cached INVALID");
        f.level.entities.remove(actor.getUUID());
        f.fleet.disableStop(3,f.level.getServer());check(!f.fleet.canServe(2,3),"explicit disable not ignored");
        check(f.fleet.canEnableStop(3)&&f.fleet.enableStop(3),"physically safe re-enable despite cache");
        var obstruction=new BlockPos(f.left+1,Geometry.floorY(64,4)+1,10);
        f.level.setBlock(obstruction,Blocks.STONE_BRICKS.defaultBlockState(),3);
        for(int i=0;i<45;i++)f.tick();
        check(f.shaft.disabledStops.contains(4)&&!f.fleet.canServe(2,4)&&f.fleet.canServe(2,5),"local physical obstruction disables only its stop");
        check(!f.fleet.canEnableStop(4),"real damage cannot be enabled");
        f.level.setBlock(obstruction,Blocks.AIR.defaultBlockState(),3);
        check(f.fleet.canEnableStop(4)&&f.fleet.enableStop(4),"repair re-enables stop");
        System.out.println("PASS cached invalid room cannot strand parked fleet; physical damage and explicit maintenance still fail closed");
    }
    static Tower roundTrip(Fixture f) throws Exception {
        return roundTrip(f.tower,f.fleet);
    }
    static Tower roundTrip(Tower tower,PhysicalLiftFleet fleet) throws Exception {
        Universe u=new Universe();u.towers.put(tower.id,tower);fleet.checkpoint();
        var dir=java.nio.file.Files.createTempDirectory("fleet-live-save");var path=dir.resolve("state.dat");
        try {BinaryStore.save(path,u);return BinaryStore.load(path).towers.get(tower.id);}
        finally {java.nio.file.Files.deleteIfExists(path);java.nio.file.Files.deleteIfExists(dir.resolve("state.dat.bak"));java.nio.file.Files.deleteIfExists(dir);}
    }
    static void activeSnapshot(Kind kind,List<Integer> stops,boolean atOpenDoor,boolean missing) throws Exception {
        Fixture f=new Fixture(kind,2,stops);int from=stops.getFirst(),to=stops.getLast();
        Villager rider=f.join(from,to);var owner=f.shaft.cars.getFirst();
        for(int i=0;i<16000;i++){f.tick();if(owner.fleetMaterialized && f.fleet.hasRiders() && (atOpenDoor?owner.fleetZ==f.profile.dockOffset():owner.fleetDeckY>Geometry.floorY(64,from)&&owner.fleetDeckY<Geometry.floorY(64,to)))break;}
        check(owner.fleetMaterialized&&f.fleet.hasRiders(),"save with real boarded passenger");
        if(atOpenDoor)check(LiftIronDoorActuator.mode(f.level,f.left,owner.fleetDeckY,0,kind)==LiftIronDoorActuator.Mode.OPEN,"actual doors open at snapshot");
        int savedY=owner.fleetDeckY,savedZ=owner.fleetZ;var before=Map.copyOf(f.level.blocks);
        Tower t=roundTrip(f);var shaft=t.shafts.get(f.shaft.id);var saved=shaft.cars.getFirst();
        check(saved.fleetMaterialized&&saved.fleetResumeSafe&&saved.fleetRiders.contains(rider.getUUID()),"durable active manifest");
        check(saved.fleetDeckY==savedY&&saved.fleetZ==savedZ,"exact saved pose");
        f.fleet.shutdown(f.level.getServer());
        var restart=new PhysicalLiftFleet(f.level,t,shaft);
        if(missing){f.level.entities.remove(rider.getUUID());check(!restart.initialize()&&!restart.evacuating()&&!restart.manualRescueAllowed(),"wait for missing saved rider");check(f.level.blocks.equals(before),"no edits before rider loads");f.level.entities.put(rider.getUUID(),rider);}
        f.level.loaded=false;check(!restart.initialize()&&!restart.manualRescueAllowed(),"unloaded recovery waits");f.level.loaded=true;
        restart.initialize();check(restart.evacuating()&&!restart.ready()&&f.level.blocks.equals(before),"adopt read-only at actual position");
        int previousY=savedY,previousZ=savedZ;boolean displaced=false;
        for(int i=0;i<18000&&(restart.evacuating()||!restart.safeToExtend());i++){
            restart.tick(f.level.getServer());
            if(saved.fleetMaterialized){check(Math.abs(saved.fleetDeckY-previousY)+Math.abs(saved.fleetZ-previousZ)<=1,"no cabin teleport during recovery");displaced|=saved.fleetDeckY!=savedY||saved.fleetZ!=savedZ;previousY=saved.fleetDeckY;previousZ=saved.fleetZ;}
            else{previousY=saved.fleetDeckY;previousZ=saved.fleetZ;}
            check(!restart.manualRescueAllowed(),"healthy restart not a stopped wreck: "+restart.issue());
        }
        check(restart.ready()&&restart.safeToExtend()&&!saved.fleetMaterialized,"healthy restart recommissioned: "+restart.issue());
        check(rider.isAlive()&&!rider.isNoAi()&&rider.getZ()>=14,"passenger alive, out of actual cabin, controls returned");
        check(atOpenDoor||displaced,"saved in-flight cabin really moved");
        check(saved.config.home(stops)==from&&saved.currentFloor()==from,"owned car returned to configured home physically");f.empty();
        System.out.println("PASS active snapshot "+kind+" open="+atOpenDoor+" missing="+missing+" actual safe landing and restored operation");
    }
    static void simultaneousReload() throws Exception {
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,2,List.of(0,1,2,3,4,5));
        var a=f.shaft.cars.get(0);var b=f.shaft.cars.get(1);
        a.config.direction=FleetCarConfig.Direction.UP;b.config.direction=FleetCarConfig.Direction.DOWN;b.config.setHome(5,f.stops);
        for(int i=0;i<10000&&!f.fleet.safeToExtend();i++)f.tick();
        check(f.fleet.safeToExtend()&&b.currentFloor()==5,"second car parked above");
        var at=f.fleet.demoEntry(0);var player=new net.minecraft.server.level.ServerPlayer(f.level);
        player.teleportTo(at.getX()+.5,at.getY(),at.getZ()+.5);f.fleet.join(player,0,5);
        Villager down=f.join(5,0);
        for(int i=0;i<5000&&(a.fleetZ!=0||b.fleetZ!=4||!a.fleetMaterialized||!b.fleetMaterialized||!onboard(player)||!onboard(down));i++)f.tick();
        check(a.fleetMaterialized&&b.fleetMaterialized&&onboard(player)&&onboard(down),"both cars and riders in flight");
        f.fleet.setEvacuationMode(true);f.tower.evacuationMode=true;
        f.level.entities.remove(player.getUUID());var cells=Map.copyOf(f.level.blocks);
        for(int i=0;i<200;i++)f.tick();check(f.level.blocks.equals(cells),"offline onboard player pauses movement");
        Tower t=roundTrip(f);check(t.evacuationMode,"evacuation mode persisted");var shaft=t.shafts.get(f.shaft.id);
        check(shaft.cars.stream().allMatch(c->c.fleetResumeSafe),"both checkpoints healthy");
        check(shaft.cars.stream().anyMatch(c->c.fleetRiders.contains(player.getUUID())),"offline player retained in manifest");
        f.fleet.shutdown(f.level.getServer());var restart=new PhysicalLiftFleet(f.level,t,shaft);
        check(!restart.initialize()&&!restart.evacuating()&&f.level.blocks.equals(cells),"no movement before player reconnects");
        f.level.entities.put(player.getUUID(),player);restart.initialize();check(restart.evacuating(),"both real envelopes recovered");
        for(int i=0;i<16;i++)restart.tick(f.level.getServer());
        check(restart.evacuating()&&shaft.cars.stream().anyMatch(c->c.fleetMaterialized),"save again while recovery in progress");
        Tower second=roundTrip(t,restart);var secondShaft=second.shafts.get(shaft.id);restart.shutdown(f.level.getServer());
        var secondCells=Map.copyOf(f.level.blocks);restart=new PhysicalLiftFleet(f.level,second,secondShaft);restart.initialize();
        check(restart.evacuating()&&f.level.blocks.equals(secondCells),"repeated recovery snapshot read-only adoption");
        for(int i=0;i<18000&&(restart.evacuating()||!restart.safeToExtend());i++){
            restart.tick(f.level.getServer());check(!restart.manualRescueAllowed(),"two healthy cars must not become wrecks: "+restart.issue());
        }
        check(restart.ready()&&restart.safeToExtend(),"two recovered cars return to service: "+restart.issue());
        check(player.getZ()>=14&&down.getZ()>=14&&!down.isNoAi(),"both occupants on real landings and released");f.empty();
        System.out.println("PASS two opposed active cabins, offline player, persisted evacuation mode and repeated physical restart recovery");
    }
    static void damagedSnapshot() throws Exception {
        Fixture f=new Fixture(Kind.ELEVATOR_STANDARD,1,List.of(0,1,2));Villager rider=f.join(0,2);
        for(int i=0;i<5000&&!f.fleet.hasRiders();i++)f.tick();
        var c=f.shaft.cars.getFirst();Tower t=roundTrip(f);var shaft=t.shafts.get(f.shaft.id);
        BlockPos roof=new BlockPos(f.left+1,c.fleetDeckY+4,1+c.fleetZ);
        f.level.setBlock(roof,Blocks.AIR.defaultBlockState(),3);var before=Map.copyOf(f.level.blocks);
        var restart=new PhysicalLiftFleet(f.level,t,shaft);check(!restart.initialize()&&restart.manualRescueAllowed(),"mismatch must fail closed");
        check(f.level.blocks.equals(before)&&shaft.cars.getFirst().fleetMaterialized&&rider.isAlive(),"never delete damaged saved hull or riders");
        System.out.println("PASS mismatched checkpoint leaves damaged blocks and occupants intact");
    }
    public static void main(String[] a) throws Exception {if(a.length>0&&a[0].equals("restart")){activeSnapshot(Kind.ELEVATOR_SERVICE,List.of(0,1,2),false,true);activeSnapshot(Kind.ELEVATOR_STANDARD,List.of(0,1,2,3),true,false);activeSnapshot(Kind.ELEVATOR_EXPRESS,List.of(0,15),false,false);damagedSnapshot();simultaneousReload();return;}if(a.length>0&&a[0].equals("stress")){eightExpressLoaded();farBypass();return;}activeSnapshot(Kind.ELEVATOR_SERVICE,List.of(0,1,2),false,true);activeSnapshot(Kind.ELEVATOR_STANDARD,List.of(0,1,2,3),true,false);activeSnapshot(Kind.ELEVATOR_EXPRESS,List.of(0,15),false,false);damagedSnapshot();simultaneousReload();cachedStatusDoesNotStrandParkedCars();upperOnlyPurchasedFleet(Kind.ELEVATOR_SERVICE,List.of(1,2,3));upperOnlyPurchasedFleet(Kind.ELEVATOR_STANDARD,List.of(2,3,4));upperOnlyPurchasedFleet(Kind.ELEVATOR_EXPRESS,List.of(15,30));layeredQueueAndOverlap();run(Kind.ELEVATOR_SERVICE,List.of(0,1,2));run(Kind.ELEVATOR_STANDARD,List.of(0,1,2));run(Kind.ELEVATOR_EXPRESS,List.of(0,15));failure();unloaded();multiStop();cancellation();maintenance();evacuateDockObstruction();weatherSnowDoesNotStopLift();evacuateTravelObstruction();mixedDamage();playerRelease();noSafeExitAndManualRecovery();stoppedRepairWorkflow(Kind.ELEVATOR_SERVICE,List.of(0,1,2));stoppedRepairWorkflow(Kind.ELEVATOR_STANDARD,List.of(0,1,2));stoppedRepairWorkflow(Kind.ELEVATOR_EXPRESS,List.of(0,15));directEmptyWreckRecovery();eightCars();eightExpressCars();markerApproach();departurePhasesAndSpeed();crowdedCorridorAndDebugTool();trueDoorObstruction();collectiveAndRolling();latePickupWhileTraveling();renewWithoutDespawnAndDirection();arrivingDoorMayOpen();playerEvacuationPriority();lateEvacuationPlayer();guidedQueueAndClient();dormantRelocation();parkedOriginPersistence();activeHomeChange();for(Kind k:List.of(Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_EXPRESS))fullCarAndBypass(k);}
}
