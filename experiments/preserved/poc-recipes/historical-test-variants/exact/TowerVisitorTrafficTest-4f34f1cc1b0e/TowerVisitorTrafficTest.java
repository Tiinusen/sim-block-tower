import com.simblocktower.core.*;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TransitSystem.*;
import com.simblocktower.minecraft.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.*;

/** Real journey controller, fleet and cabin adapter against an in-memory world.
 * Collision shapes, gravity, entity crowd physics remain simulated. */
public class TowerVisitorTrafficTest {
    static int checks;
    static void ok(boolean b,String msg){checks++;if(!b)throw new AssertionError(msg);}
    static Tower t(){Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Route lab",new Geometry.Pos(0,64,8),100000,100);t.centeredCore=true;t.minX=-15;t.maxX=20;return t;}
    static void fill(ServerLevel l,Tower t,int f){int y=Geometry.floorY(t.core.y(),f);for(int x=t.minX;x<=t.maxX;x++){
        t.shellColumns.computeIfAbsent(f,k->new TreeSet<>()).add(x);
        for(int z=14;z<=15;z++)l.setBlock(new BlockPos(x,y,t.frontZ()+z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
    }}
    static void lobby(ServerLevel l,Tower t){int y=t.core.y();for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ();z<t.frontZ()+17;z++)l.setBlock(new BlockPos(x,y,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        for(int x=t.minX;x<=t.maxX;x++)for(int z:new int[]{t.frontZ(),t.frontZ()+16})if(Math.abs(x-t.core.x())>1)for(int dy=1;dy<=3;dy++)l.setBlock(new BlockPos(x,y+dy,z),Blocks.STONE_BRICKS.defaultBlockState(),3);
        for(int x=t.core.x()-1;x<=t.core.x()+1;x++)for(int z:new int[]{t.frontZ()-1,t.frontZ()+17})l.setBlock(new BlockPos(x,y,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        // Treasury obstacle in the middle of the lobby must be routed around.
        l.setBlock(new BlockPos(t.core.x(),y+1,t.core.z()),Blocks.STONE_BRICKS.defaultBlockState(),3);
    }
    static Link stair(ServerLevel l,Tower t,int lower,int x,TransitSystem.Type type,TransitSystem.Direction dir){
        var link=TransitSystem.register(t,type,x,lower,dir,true);var p=StairwayBlueprint.plan(t,lower,x);
        for(var c:p.clearance())l.setBlock(MinecraftWorldView.bp(c),Blocks.AIR.defaultBlockState(),3);
        for(var s:p.steps())l.setBlock(MinecraftWorldView.bp(s.block()),Blocks.STONE_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.EAST),3);
        for(var a:List.of(p.lowerLanding(),p.upperLanding()))l.setBlock(MinecraftWorldView.bp(a),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        return link;
    }
    static Villager spawn(ServerLevel l,Tower t,int floor,int x){Villager v=new Villager(l);v.teleportTo(x+.5,Geometry.floorY(t.core.y(),floor)+1,t.frontZ()+15.5);return v;}
    static PhysicalLiftFleet shaft(ServerLevel level,Tower t,Kind kind,int left,List<Integer> stops,int cars){
        ElevatorSystem.Shaft s=new ElevatorSystem.Shaft(UUID.randomUUID(),kind,stops.getFirst(),stops.getLast(),cars);s.anchorX=LiftConstruction.anchor(kind,left);t.shafts.put(s.id,s);
        for(int floor=stops.getFirst();floor<=stops.getLast();floor++){
            Room r=new Room(UUID.randomUUID(),kind,left,floor);r.status=Status.ACTIVE;r.everActive=true;t.rooms.put(r.id,r);
            for(var e:t.plan(r).entrySet()){
                var b=switch(e.getValue()){case FLOOR->Blocks.SMOOTH_STONE;case CEILING->Blocks.QUARTZ_BLOCK;case GLASS->Blocks.LIGHT_BLUE_GLASS;case WALL->Blocks.STONE_BRICKS;case FREE,AIR,ELEVATOR_CAR->Blocks.AIR;default->null;};
                if(b!=null)level.setBlock(MinecraftWorldView.bp(e.getKey()),b.defaultBlockState(),3);
            }
            if(stops.contains(floor)){ok(LiftIronDoorActuator.apply(level,left,Geometry.floorY(t.core.y(),floor),t.frontZ(),false,kind),"door");fill(level,t,floor);}
        }
        for(var c:s.cars)c.config.setHome(stops.getFirst(),stops);
        PhysicalLiftFleet f=new PhysicalLiftFleet(level,t,s);ok(f.initialize(),"initialize "+f.issue());return f;
    }
    static void tick(TowerVisitorTraffic traffic,ServerLevel l,Tower t,Map<UUID,PhysicalLiftFleet> fleets,int ticks){for(int i=1;i<=ticks&&traffic.size()>0;i++){for(var f:fleets.values())f.tick(l.getServer());traffic.tick(l,Map.of(t.id,t),fleets,i);}}
    static void spreadAndWalk(){Tower t=t();ServerLevel l=new ServerLevel();fill(l,t,0);fill(l,t,1);
        var blocked=new BlockPos(0,70,14);l.setBlock(blocked,Blocks.STONE_BRICKS.defaultBlockState(),3);
        var sites=TowerVisitorTraffic.locations(l,t,true);ok(sites.size()==72,"all built X/floors, one slot per X");
        ok(sites.stream().filter(s->s.node().equals(new Node(1,0))).findFirst().orElseThrow().feet().getZ()==15,"alternate empty row");
        var spread=TowerVisitorTraffic.spread(sites,12,new Random(4));ok(spread.getFirst().node().x()<=-13&&spread.getLast().node().x()>=18,"spread covers both ends");
        ok(new HashSet<>(spread).size()==12,"no duplicate spawns when sufficient room");
        var layered=TowerVisitorTraffic.spread(sites,777,new Random(739));ok(layered.size()==777&&new HashSet<>(layered).size()==sites.size(),"exact spawn count above 512 and physical slots, full width");
        TowerVisitorTraffic traffic=new TowerVisitorTraffic();Villager v=spawn(l,t,1,-10);traffic.add(t,v,TowerVisitorTraffic.Role.PUBLIC,false,new Node(1,10));
        tick(traffic,l,t,Map.of(),400);ok(!v.isAlive()&&traffic.status(t).contains("arrived=1"),"walk across hall and despawn at destination");ok(v.teleports==1&&v.moves>40&&v.maxWalk<=.180001,"hall uses native move only, no teleport after spawn");
        Villager w=spawn(l,t,1,-10);traffic.add(t,w,TowerVisitorTraffic.Role.PUBLIC,false,new Node(1,10));l.setBlock(new BlockPos(0,70,15),Blocks.STONE_BRICKS.defaultBlockState(),3);
        tick(traffic,l,t,Map.of(),250);ok(w.isAlive()&&w.getX()<0,"no crossing blocked corridor");l.setBlock(blocked,Blocks.AIR.defaultBlockState(),3);tick(traffic,l,t,Map.of(),500);ok(!w.isAlive(),"replan after repair");
    }
    /** Evacuation from an actual room interior, and a safely sealed room. */
    static void interiorEvacuation(){
        Tower t=t();ServerLevel l=new ServerLevel();lobby(l,t);fill(l,t,1);
        int y=Geometry.floorY(t.core.y(),1);
        for(int x=-6;x<=-3;x++)for(int z=5;z<=15;z++)
            l.setBlock(new BlockPos(x,y,t.frontZ()+z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        PhysicalLiftFleet fleet=shaft(l,t,Kind.ELEVATOR_STANDARD,10,List.of(0,1),2);
        Map<UUID,PhysicalLiftFleet> fleets=Map.of(fleet.shaftId,fleet);
        TowerVisitorTraffic traffic=new TowerVisitorTraffic();traffic.setEvacuation(t,true);fleet.setEvacuationMode(true);
        Villager a=spawn(l,t,1,-5);a.teleportTo(-4.5,y+1,t.frontZ()+7.5);
        traffic.add(t,a,TowerVisitorTraffic.Role.PUBLIC,true,new Node(0,0));
        tick(traffic,l,t,fleets,4500);
        ok(!a.isAlive()&&traffic.status(t).contains("exited=1"),"interior evacuee finds physical hall and real lift: "+traffic.status(t));
        ok(a.moves>35&&a.maxWalk<=.220001,"no instant corridor teleport");
        Villager sealed=spawn(l,t,1,-5);sealed.teleportTo(-4.5,y+1,t.frontZ()+7.5);
        for(int x=-6;x<=-3;x++)for(int dy=1;dy<=2;dy++)l.setBlock(new BlockPos(x,y+dy,t.frontZ()+11),Blocks.STONE_BRICKS.defaultBlockState(),3);
        TowerVisitorTraffic blocked=new TowerVisitorTraffic();blocked.setEvacuation(t,true);
        blocked.add(t,sealed,TowerVisitorTraffic.Role.PUBLIC,true,new Node(0,0));
        tick(blocked,l,t,fleets,300);
        ok(sealed.isAlive()&&sealed.isNoAi()&&blocked.status(t).contains("waiting/no route=1"),"closed room waits, no vanilla zombie or teleport");
        for(int dy=1;dy<=2;dy++)l.setBlock(new BlockPos(-5,y+dy,t.frontZ()+11),Blocks.AIR.defaultBlockState(),3);
        tick(blocked,l,t,fleets,4500);
        ok(!sealed.isAlive()&&blocked.status(t).contains("exited=1"),"opening a real doorway resumes physical evacuation");
    }
    /** Reproduce construction crew travel to a finished SERVICE station on
     * the floor just below an as-yet-unbuilt upper lift station. A worker must
     * physically board, queue and exit at F1, without a floor teleport. */
    static void builderUsesServiceLiftToStaging(){
        Tower t=t();ServerLevel l=new ServerLevel();lobby(l,t);fill(l,t,0);fill(l,t,1);
        PhysicalLiftFleet service=shaft(l,t,Kind.ELEVATOR_SERVICE,10,List.of(0,1),1);
        TowerVisitorTraffic traffic=new TowerVisitorTraffic();
        Villager builder=spawn(l,t,0,-8);builder.addTag("sbt.crew.v1.route-test");
        traffic.assignWorker(t,builder,new Node(1,12));
        boolean arrived=false,boarded=false;
        for(int tick=1;tick<5500&&!arrived;tick++){
            service.tick(l.getServer());
            traffic.tick(l,Map.of(t.id,t),Map.of(service.shaftId,service),tick);
            boarded|=service.controls(builder.getUUID());
            arrived=traffic.takeWorkerArrival(builder.getUUID());
        }
        ok(boarded,"Builder must physically use the service fleet rather than wait at F0: "+traffic.status(t));
        ok(arrived,"Builder must get out of real service lift on F1: "+traffic.status(t));
        ok(Geometry.floorAt(t.core.y(),builder.blockPosition().getY())==1,"Builder reaches actual F1");
        ok(builder.isAlive()&&builder.moves>20,"Builder remains alive and makes physical hall/boarding steps, moves="+builder.moves+", teleports="+builder.teleports);
        System.out.println("PASS service Builder physically boards at F0 and arrives at F1 staging");
    }
    /** Regression: Builder #2 must not remain downstairs when Builder #1
     * uses a shared service shaft. Both workers must queue, board, and leave
     * at F1 with the same real cabin/traffic controller. */
    static void twoBuildersShareServiceLift(){
        Tower t=t();ServerLevel l=new ServerLevel();lobby(l,t);fill(l,t,0);fill(l,t,1);
        PhysicalLiftFleet service=shaft(l,t,Kind.ELEVATOR_SERVICE,10,List.of(0,1),1);
        TowerVisitorTraffic traffic=new TowerVisitorTraffic();
        Villager first=spawn(l,t,0,-9),second=spawn(l,t,0,-7);
        first.addTag("sbt.crew.v1.two-builders-a");
        second.addTag("sbt.crew.v1.two-builders-b");
        traffic.assignWorker(t,first,new Node(1,12));
        traffic.assignWorker(t,second,new Node(1,13));
        boolean firstArrived=false,secondArrived=false,firstBoarded=false,secondBoarded=false;
        for(int tick=1;tick<9000&&!(firstArrived&&secondArrived);tick++){
            service.tick(l.getServer());
            traffic.tick(l,Map.of(t.id,t),Map.of(service.shaftId,service),tick);
            firstBoarded|=service.controls(first.getUUID());
            secondBoarded|=service.controls(second.getUUID());
            firstArrived|=traffic.takeWorkerArrival(first.getUUID());
            secondArrived|=traffic.takeWorkerArrival(second.getUUID());
        }
        ok(firstArrived&&secondArrived,"both Builders must reach F1, not just Builder 1: "+traffic.status(t));
        ok(firstBoarded&&secondBoarded,"both Builders physically board the service cabin");
        ok(Geometry.floorAt(t.core.y(),first.blockPosition().getY())==1
           &&Geometry.floorAt(t.core.y(),second.blockPosition().getY())==1,"both disembark at F1");
        ok(first.moves>20&&second.moves>20,"both walk/queue instead of teleporting");
        System.out.println("PASS 2 Builders independently queue, ride and arrive on F1");
    }
    static void physicalStairsAndExit(){Tower t=t();ServerLevel l=new ServerLevel();fill(l,t,0);fill(l,t,1);fill(l,t,2);lobby(l,t);
        stair(l,t,0,-6,TransitSystem.Type.STAIR,TransitSystem.Direction.BOTH);stair(l,t,1,10,TransitSystem.Type.ESCALATOR,TransitSystem.Direction.UP);
        TowerVisitorTraffic traffic=new TowerVisitorTraffic();Villager v=spawn(l,t,0,-12);traffic.add(t,v,TowerVisitorTraffic.Role.PUBLIC,false,new Node(2,16));
        double previous=v.getY();boolean climbed=false;for(int i=1;i<1800&&v.isAlive();i++){traffic.tick(l,Map.of(t.id,t),Map.of(),i);ok(Math.abs(v.getY()-previous)<.6,"no floor teleport on stairs");climbed|=v.getY()>66;previous=v.getY();}
        ok(climbed&&!v.isAlive(),"two actual flights including one-way escalator");ok(v.teleports==1&&v.moves>100&&v.maxWalk<=.220001,"stairs and escalator use bounded native motion, no teleport after spawn");
        Villager down=spawn(l,t,2,16);traffic.add(t,down,TowerVisitorTraffic.Role.PUBLIC,true,new Node(0,0));tick(traffic,l,t,Map.of(),300);ok(down.isAlive()&&down.getY()>73,"cannot take upward escalator backwards");
        stair(l,t,1,-6,TransitSystem.Type.STAIR,TransitSystem.Direction.BOTH);tick(traffic,l,t,Map.of(),1800);ok(!down.isAlive()&&traffic.status(t).contains("exited=1"),"evacuates using actual stairs and exterior");ok(down.teleports==1&&down.moves>50,"descending stairs and lobby exit never use teleport");
    }
    static void fleetsAndTransfer(){Tower t=t();ServerLevel l=new ServerLevel();for(int f=0;f<=3;f++)fill(l,t,f);lobby(l,t);
        PhysicalLiftFleet a=shaft(l,t,Kind.ELEVATOR_STANDARD,-12,List.of(0,1),2),b=shaft(l,t,Kind.ELEVATOR_STANDARD,10,List.of(1,2,3),2);
        Map<UUID,PhysicalLiftFleet> fleets=Map.of(a.shaftId,a,b.shaftId,b);TowerVisitorTraffic traffic=new TowerVisitorTraffic();
        Villager v=spawn(l,t,0,-8);traffic.add(t,v,TowerVisitorTraffic.Role.PUBLIC,false,new Node(3,16));boolean rodeA=false,rodeB=false;
        for(int i=1;i<10000&&v.isAlive();i++){for(var f:fleets.values())f.tick(l.getServer());traffic.tick(l,Map.of(t.id,t),fleets,i);rodeA|=a.controls(v.getUUID());rodeB|=b.controls(v.getUUID());}
        ok(rodeA&&rodeB&&!v.isAlive(),"real two-fleet transfer and final corridor arrival");
        Villager evac=spawn(l,t,3,18);traffic.add(t,evac,TowerVisitorTraffic.Role.PUBLIC,true,new Node(0,0));tick(traffic,l,t,fleets,10000);ok(!evac.isAlive()&&traffic.status(t).contains("exited=1"),"two lift transfer and actual lobby exit");
    }
    static void servicePolicy(){Tower t=t();ServerLevel l=new ServerLevel();fill(l,t,0);fill(l,t,1);lobby(l,t);PhysicalLiftFleet f=shaft(l,t,Kind.ELEVATOR_SERVICE,10,List.of(0,1),2);Map<UUID,PhysicalLiftFleet> fleets=Map.of(f.shaftId,f);TowerVisitorTraffic traffic=new TowerVisitorTraffic();
        Villager publicRider=spawn(l,t,0,6);traffic.add(t,publicRider,TowerVisitorTraffic.Role.PUBLIC,false,new Node(1,16));Villager worker=spawn(l,t,0,7);traffic.add(t,worker,TowerVisitorTraffic.Role.STAFF,false,new Node(1,16));
        tick(traffic,l,t,fleets,6000);ok(publicRider.isAlive()&&!f.controls(publicRider.getUUID()),"civilian cannot take service");ok(!worker.isAlive(),"staff takes real service elevator");
    }
    static void exitsBlocked(){Tower t=t();ServerLevel l=new ServerLevel();fill(l,t,0);lobby(l,t);
        for(int dx=-1;dx<=1;dx++)for(int z:new int[]{t.frontZ(),t.frontZ()+16})l.setBlock(new BlockPos(dx,65,z),Blocks.STONE_BRICKS.defaultBlockState(),3);
        TowerVisitorTraffic traffic=new TowerVisitorTraffic();Villager v=spawn(l,t,0,12);traffic.add(t,v,TowerVisitorTraffic.Role.PUBLIC,true,new Node(0,0));
        tick(traffic,l,t,Map.of(),200);ok(v.isAlive()&&traffic.status(t).contains("waiting/no route=1"),"closed exits do not despawn evacuees");
        l.setBlock(new BlockPos(1,65,t.frontZ()+16),Blocks.AIR.defaultBlockState(),3);tick(traffic,l,t,Map.of(),500);
        ok(!v.isAlive()&&v.getZ()>t.frontZ()+17,"walk outside actual reopened rear door before despawn");
    }
    static void largerEvacuation(){Tower t=t();ServerLevel l=new ServerLevel();for(int f=0;f<=3;f++)fill(l,t,f);lobby(l,t);
        PhysicalLiftFleet a=shaft(l,t,Kind.ELEVATOR_STANDARD,-12,List.of(0,1,2,3),4),b=shaft(l,t,Kind.ELEVATOR_STANDARD,10,List.of(0,1,2,3),4);
        Map<UUID,PhysicalLiftFleet> fleets=Map.of(a.shaftId,a,b.shaftId,b);TowerVisitorTraffic traffic=new TowerVisitorTraffic();
        List<Villager> actors=new ArrayList<>();for(var site:TowerVisitorTraffic.spread(TowerVisitorTraffic.locations(l,t,true),48,new Random(734))){
            var p=site.feet();Villager v=new Villager(l);v.teleportTo(p.getX()+.5,p.getY(),p.getZ()+.5);traffic.add(t,v,TowerVisitorTraffic.Role.PUBLIC,true,new Node(0,0));actors.add(v);
        }
        int tick=0;boolean usedA=false,usedB=false;while(traffic.size()>0&&tick<24000){tick++;for(var f:fleets.values())f.tick(l.getServer());traffic.tick(l,Map.of(t.id,t),fleets,tick);for(Villager v:actors){usedA|=a.controls(v.getUUID());usedB|=b.controls(v.getUUID());}}
        ok(traffic.size()==0&&traffic.status(t).contains("exited=48"),"48 visitors leave via physical entrances: "+traffic.status(t));ok(usedA&&usedB,"both fleets chosen according to routes");
        System.out.println("PASS 48 dispersed visitors evacuate using two real physical fleets and lobby exits in "+tick+" ticks");
    }
    static void mixedShaftEvacuation(){Tower t=t();ServerLevel l=new ServerLevel();for(int f=0;f<=4;f++)fill(l,t,f);fill(l,t,15);lobby(l,t);
        PhysicalLiftFleet service=shaft(l,t,Kind.ELEVATOR_SERVICE,-12,List.of(0,1),2),standard=shaft(l,t,Kind.ELEVATOR_STANDARD,0,List.of(1,2,3,4),4),express=shaft(l,t,Kind.ELEVATOR_EXPRESS,10,List.of(0,15),8);
        Map<UUID,PhysicalLiftFleet> fleets=Map.of(service.shaftId,service,standard.shaftId,standard,express.shaftId,express);
        TowerVisitorTraffic traffic=new TowerVisitorTraffic();List<Villager> actors=new ArrayList<>();
        for(var site:TowerVisitorTraffic.spread(TowerVisitorTraffic.locations(l,t,true),90,new Random(736))){var p=site.feet();Villager v=new Villager(l);v.teleportTo(p.getX()+.5,p.getY(),p.getZ()+.5);traffic.add(t,v,TowerVisitorTraffic.Role.PUBLIC,true,new Node(0,0));actors.add(v);}
        boolean usedService=false,usedStandard=false,usedExpress=false;int tick=0;
        boolean cacheInvalidated=false;
        while(traffic.size()>0&&tick<40000){tick++;if(tick==300){for(Room r:t.rooms.values())if(r.kind==Kind.ELEVATOR_STANDARD)r.status=Status.INVALID;cacheInvalidated=true;}for(var f:fleets.values()){f.tick(l.getServer());ok(f.ready(),"unexpected halt: "+f.issue());}traffic.tick(l,Map.of(t.id,t),fleets,tick);for(Villager v:actors){usedService|=service.controls(v.getUUID());usedStandard|=standard.controls(v.getUUID());usedExpress|=express.controls(v.getUUID());}}
        ok(traffic.size()==0&&traffic.status(t).contains("exited=90"),"90 mixed-shaft evacuees: "+traffic.status(t));ok(usedService&&usedStandard&&usedExpress&&cacheInvalidated,"all three types used across stale room cache");
        for(String line:traffic.statusLines(t))ok(line.length()<80,"short status line");
        System.out.println("PASS exact mixed-shaft evacuation 90/90, service fallback, standard 1–4, express 0–15 in "+tick+" ticks");
    }
    static void evacuationModeOverridesDirection(){Tower t=t();ServerLevel l=new ServerLevel();for(int f=-1;f<=2;f++)fill(l,t,f);lobby(l,t);
        PhysicalLiftFleet f=shaft(l,t,Kind.ELEVATOR_STANDARD,10,List.of(-1,0,1,2),2);for(var car:f.shaft.cars)car.config.direction=FleetCarConfig.Direction.UP;
        Map<UUID,PhysicalLiftFleet> fleets=Map.of(f.shaftId,f);TowerVisitorTraffic traffic=new TowerVisitorTraffic();traffic.setEvacuation(t,true);f.setEvacuationMode(true);
        Villager a=spawn(l,t,2,16),b=spawn(l,t,-1,16);traffic.add(t,a,TowerVisitorTraffic.Role.PUBLIC,true,new Node(0,0));traffic.add(t,b,TowerVisitorTraffic.Role.PUBLIC,true,new Node(0,0));
        ok(f.canServe(2,0)&&!f.canServe(-1,0)&&f.canServePlayer(-1,0)&&!f.canServe(0,2)&&!f.canServe(0,-1),"evacuation lifts descend only, player can override from basement");
        tick(traffic,l,t,fleets,3000);ok(!a.isAlive()&&b.isAlive()&&traffic.status(t).contains("exited=1"),"basement visitor waits without an upward stair");
        stair(l,t,-1,-6,TransitSystem.Type.STAIR,TransitSystem.Direction.BOTH);
        tick(traffic,l,t,fleets,15000);ok(!b.isAlive()&&traffic.status(t).contains("exited=2"),"basement visitor uses stairs to lobby: "+traffic.status(t));
        ok(b.teleports==1&&b.moves>30,"basement stairs never teleport");
        System.out.println("PASS evacuation lift down-only, player override, basement stairs to lobby");
    }
    /** Both shaft types serving the identical evacuation journey: no artificial
     * service penalty, and real transfer/routing with a crowd bigger than the hall. */
    static void balancedEvacuation(int count){Tower t=t();ServerLevel l=new ServerLevel();for(int f=0;f<=3;f++)fill(l,t,f);lobby(l,t);
        PhysicalLiftFleet service=shaft(l,t,Kind.ELEVATOR_SERVICE,-11,List.of(0,1,2,3),4),standard=shaft(l,t,Kind.ELEVATOR_STANDARD,10,List.of(0,1,2,3),4);
        Map<UUID,PhysicalLiftFleet> fleets=Map.of(service.shaftId,service,standard.shaftId,standard);
        TowerVisitorTraffic traffic=new TowerVisitorTraffic();traffic.setEvacuation(t,true);service.setEvacuationMode(true);standard.setEvacuationMode(true);
        List<Villager> actors=new ArrayList<>();var sites=TowerVisitorTraffic.locations(l,t,false).stream().filter(p->p.node().floor()==3).toList();
        for(var site:TowerVisitorTraffic.spread(sites,count,new Random(739))){var p=site.feet();Villager v=new Villager(l);v.teleportTo(p.getX()+.5,p.getY(),p.getZ()+.5);traffic.add(t,v,TowerVisitorTraffic.Role.PUBLIC,true,new Node(0,0));actors.add(v);}
        Set<UUID> servedService=new HashSet<>(),servedStandard=new HashSet<>(),usedCars=new HashSet<>();int peak=0,tick=0;
        while(traffic.size()>0&&tick<30000){tick++;for(var f:fleets.values()){f.tick(l.getServer());ok(f.ready(),"parallel evac halt "+f.issue());for(var c:f.shaft.cars)if(c.fleetMaterialized)usedCars.add(c.id);}
            traffic.tick(l,Map.of(t.id,t),fleets,tick);for(Villager v:actors){if(service.controls(v.getUUID()))servedService.add(v.getUUID());if(standard.controls(v.getUUID()))servedStandard.add(v.getUUID());}peak=Math.max(peak,service.activeCarCount()+standard.activeCarCount());}
        ok(traffic.size()==0&&traffic.status(t).contains("exited="+count),"all parallel evac visitors exit: "+traffic.status(t));
        ok(servedService.size()>=25&&servedStandard.size()>=25,"both lift types used substantially "+servedService.size()+"/"+servedStandard.size());
        ok(usedCars.size()>=6&&peak>=4,"fleet utilization "+usedCars.size()+"/"+peak);
        System.out.println("PASS "+count+" same-floor evacuees / parallel service+standard: visitors assigned "+servedService.size()+"/"+servedStandard.size()+"; cars used="+usedCars.size()+"; peak="+peak+"; ticks="+tick);
    }
    static void threeLiftEvacuation(){
        Tower t=t();ServerLevel l=new ServerLevel();for(int f=0;f<=4;f++)fill(l,t,f);lobby(l,t);
        PhysicalLiftFleet a=shaft(l,t,Kind.ELEVATOR_SERVICE,-12,List.of(0,1),2),b=shaft(l,t,Kind.ELEVATOR_STANDARD,0,List.of(1,2),2),c=shaft(l,t,Kind.ELEVATOR_STANDARD,10,List.of(2,3,4),3);
        Map<UUID,PhysicalLiftFleet> fleets=Map.of(a.shaftId,a,b.shaftId,b,c.shaftId,c);TowerVisitorTraffic traffic=new TowerVisitorTraffic();traffic.setEvacuation(t,true);for(var fleet:fleets.values())fleet.setEvacuationMode(true);
        var people=new ArrayList<Villager>();for(int i=0;i<53;i++){var v=spawn(l,t,3+i%2,-9+i%27);traffic.add(t,v,TowerVisitorTraffic.Role.PUBLIC,true,new Node(0,0));people.add(v);}
        for(int i=1;i<25000&&traffic.size()>0;i++){for(var fleet:fleets.values()){fleet.tick(l.getServer());ok(fleet.ready(),fleet.issue());}traffic.tick(l,Map.of(t.id,t),fleets,i);}
        ok(traffic.size()==0&&traffic.status(t).contains("exited=53"),"three physical rides / two transfers evacute everyone: "+traffic.status(t));
        System.out.println("PASS 53/53 evacuation using three physical lifts / two transfers");
        // Normal STAFF may use service lift but cannot chain three lift rides.
        // Test the unchanged normal limit separately with only standard lifts.
        Tower n=t();ServerLevel w=new ServerLevel();for(int f=0;f<=3;f++)fill(w,n,f);lobby(w,n);
        var x=shaft(w,n,Kind.ELEVATOR_STANDARD,-12,List.of(0,1),1);var y=shaft(w,n,Kind.ELEVATOR_STANDARD,0,List.of(1,2),1);var z=shaft(w,n,Kind.ELEVATOR_STANDARD,10,List.of(2,3),1);
        var normal=new TowerVisitorTraffic();var visitor=spawn(w,n,3,16);normal.add(n,visitor,TowerVisitorTraffic.Role.PUBLIC,false,new Node(0,0));
        tick(normal,w,n,Map.of(x.shaftId,x,y.shaftId,y,z.shaftId,z),500);ok(visitor.isAlive()&&normal.status(n).contains("waiting/no route=1"),"normal one-transfer limit preserved");
        System.out.println("PASS ordinary journey retains one-transfer limit");
    }
    public static void main(String[] args){if(args.length>0&&args[0].equals("stress")){balancedEvacuation(args.length>1?Integer.parseInt(args[1]):168);return;}threeLiftEvacuation();spreadAndWalk();interiorEvacuation();physicalStairsAndExit();fleetsAndTransfer();servicePolicy();builderUsesServiceLiftToStaging();twoBuildersShareServiceLift();exitsBlocked();largerEvacuation();mixedShaftEvacuation();evacuationModeOverridesDirection();System.out.println("PASS "+checks+" whole-tower visitor checks: corridor spread, blockage/replan, physical stairs/escalators, real two-fleet transfer, lobby exits and service policy");}
}
