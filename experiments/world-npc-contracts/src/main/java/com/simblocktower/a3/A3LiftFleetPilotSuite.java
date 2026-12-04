package com.simblocktower.a3;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * G2 v35 disposable physical 2-car/3-station lift-bank evidence harness.
 * Both cabins are world blocks, in separate parallel lanes of ONE bank footprint.
 * Passengers board/leave via vanilla PathNavigation, ride via collision-aware
 * Entity.move and never use setPos after spawn. Models 2-lane dispatch; not a
 * final game LiftController, animated ride, multiplayer or persistent scheduler.
 */
final class A3LiftFleetPilotSuite {
    static final String SUITE="A3_G2_BANK2_FLOORS3_V35";
    static final String[] CASES={
        "BF0_two_cabins_simultaneous_opposite_full_height",
        "BF1_midfloor_pickups_and_returns",
        "BF2_two_cabins_two_riders_each_capacity",
        "BF3_six_riders_mixed_destinations",
        "BF4_empty_car_pickup_reposition",
        "BF5_eight_ticket_burst_no_starvation",
        "BF6_door_close_body_interlock",
        "BF7_foreign_world_block_step_denial"
    };
    private static final int PAUSE=100, BETWEEN=20, MAX_TICKS=850, POST_HEALTH=40, STEP_DELAY=4;
    private static final int[] FLOORS={0,5,10};
    private static final BlockState DECK=Blocks.IRON_BLOCK.defaultBlockState();
    private static final BlockState WALL=Blocks.GLASS.defaultBlockState();
    private static final BlockState ROOF=Blocks.STONE_BRICKS.defaultBlockState();
    private final ServerPlayer player;
    private final ServerLevel level;
    private final BlockPos anchor;
    private final LinkedHashMap<BlockPos,BlockState> fixedBefore=new LinkedHashMap<>();
    private final LinkedHashMap<BlockPos,BlockState> fixedExpected=new LinkedHashMap<>();
    private final List<Ticket> tickets=new ArrayList<>();
    private final Cabin[] cars={new Cabin(0,5),new Cabin(1,9)};
    private final String[] outcomes=new String[CASES.length];
    private final StringBuilder pending=new StringBuilder();
    private String runId,tag;
    private int test,pause,rest,ticks,lines,postTicks,healthSamples,damageEvents;
    private int totalSteps,emptySteps,loadedSteps,doorOpens,doorCloses,boarded,alighted;
    private int foreignBrain,blockedClosures,bodyCloseDenials,externalDenials,bodyViolations,mobCleanup,cleanupConflicts;
    private int occupancyTicks,capacityTicks,maxQueue,unassignedWaitMax;
    private boolean done,started,ioFailure,foreignMutation;
    private BlockPos injectedExternal;
    private static final class Ticket {
        final int id,origin,dest,lane,release;
        UUID uuid;
        int car=-1,assignTick=-1,boardTick=-1,exitTick=-1;
        int status=0; // 0 queued, 1 assigned, 2 boarded, 3 arrived
        float initialHealth,minimumHealth;
        BlockPos exitGoal;
        Ticket(int id,int origin,int dest,int lane,int release){
            this.id=id;this.origin=origin;this.dest=dest;this.lane=lane;this.release=release;
        }
    }
    private static final class Cabin {
        final int id,z;
        final LinkedHashMap<BlockPos,BlockState> original=new LinkedHashMap<>();
        final LinkedHashMap<BlockPos,BlockState> live=new LinkedHashMap<>();
        final List<Integer> trip=new ArrayList<>();
        int y=0,target=0,phase=0,phaseTick=0,stepDelay=0,boardIndex=0,exitIndex=0;
        int rides=0,steps=0,boardingStarted=-1,exitingStarted=-1;
        boolean[] doorOpen={false,false,false};
        Cabin(int id,int z){this.id=id;this.z=z;}
    }
    private A3LiftFleetPilotSuite(ServerPlayer p,BlockPos a){
        player=p;level=p.level();anchor=a;Arrays.fill(outcomes,"NOT_RUN");
    }
    static A3LiftFleetPilotSuite start(ServerPlayer p){
        ServerLevel l=p.level();
        if(!p.isCreative()||!l.getChunkSource().getGenerator().getClass().getSimpleName()
            .toLowerCase(Locale.ROOT).contains("flat")){
            p.sendSystemMessage(Component.literal("A3 BANK: Bara Creative Superflat i isolerad testvarld."));return null;
        }
        int[][] offsets={{12,10},{48,10},{-48,10},{12,-48},{48,-48},{-48,-48}};
        for(int[] o:offsets){
            BlockPos probe=p.blockPosition().offset(o[0],0,o[1]);
            if(!l.hasChunkAt(probe))continue;
            BlockPos a=l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,probe);
            if(!free(l,a))continue;
            A3LiftFleetPilotSuite rig=new A3LiftFleetPilotSuite(p,a);
            rig.clearWildMobs();
            if(!rig.protectedBodiesAbsent())continue;
            return rig.setup()?rig:null;
        }
        p.sendSystemMessage(Component.literal("A3 BANK: Ingen ledig laddad arena; inga block andrade."));
        return null;
    }
    boolean finished(){return done;}
    private BlockPos at(int x,int y,int z){return anchor.offset(x,y,z);}
    private static AABB volume(BlockPos a){return new AABB(a.getX()+2,a.getY()-2,a.getZ()+2,a.getX()+18,a.getY()+16,a.getZ()+13);}
    private static boolean free(ServerLevel l,BlockPos a){
        for(int x=3;x<=16;x++)for(int z=3;z<=12;z++){
            BlockPos p=a.offset(x,0,z);
            if(!l.hasChunkAt(p)||!l.getBlockState(p.below()).isSolid())return false;
            for(int y=0;y<=15;y++)if(!l.getBlockState(p.above(y)).isAir())return false;
        }
        return true;
    }
    private void clearWildMobs(){
        for(LivingEntity e:level.getEntitiesOfClass(LivingEntity.class,volume(anchor))){
            if(e.getUUID().equals(player.getUUID())||e.getCustomName()!=null||!(e instanceof Mob))continue;
            if(e.getType()==EntityTypes.SHEEP||e.getType()==EntityTypes.PIG||
               e.getType()==EntityTypes.COW||e.getType()==EntityTypes.CHICKEN||
               e.getType()==EntityTypes.ZOMBIE||e.getType()==EntityTypes.SKELETON||
               e.getType()==EntityTypes.CREEPER||e.getType()==EntityTypes.SPIDER||
               e.getType()==EntityTypes.SLIME){e.discard();mobCleanup++;}
        }
    }
    private boolean protectedBodiesAbsent(){
        return level.getEntitiesOfClass(LivingEntity.class,volume(anchor),e->e.isAlive()&&
            !e.getUUID().equals(player.getUUID())&&e.getCustomName()!=null).isEmpty();
    }
    private static String f(double d){return String.format(Locale.ROOT,"%.3f",d);}
    private static String xyz(Entity e){return f(e.getX())+","+f(e.getY())+","+f(e.getZ());}
    private void msg(String s){player.sendSystemMessage(Component.literal("A3 BANK: "+s));}
    private void log(String event,String...kv){
        if(runId==null)return;
        StringBuilder b=new StringBuilder("{\"schema\":21,\"suite\":\""+SUITE+"\",\"run_id\":\""+runId+
            "\",\"event\":\""+event+"\",\"time\":\""+Instant.now()+"\"");
        for(int i=0;i+1<kv.length;i+=2)b.append(",\"").append(kv[i]).append("\":\"")
            .append(kv[i+1].replace("\\","\\\\").replace("\"","\\\"")).append('"');
        pending.append(b).append("}\n");lines++;
        if(lines>=100||event.equals("result")||event.equals("suite_complete"))flush();
    }
    private void flush(){
        if(lines==0)return;
        try{
            java.nio.file.Path folder=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(folder);
            Files.writeString(folder.resolve("events-"+runId+".jsonl"),pending.toString(),
                StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            pending.setLength(0);lines=0;
        }catch(IOException ex){ioFailure=true;msg("Loggfilfel "+ex.getMessage());}
    }
    private BlockPos door(Cabin c,int floor){return at(9,floor,c.z);}
    private int floorIndex(int floor){for(int i=0;i<FLOORS.length;i++)if(FLOORS[i]==floor)return i;return -1;}
    private boolean snapshotFixed(BlockPos p,BlockState state){
        if(!level.hasChunkAt(p))return false;
        BlockState present=level.getBlockState(p);
        if(!present.isAir())return false;
        fixedBefore.putIfAbsent(p,present);
        if(!level.setBlockAndUpdate(p,state)||!level.getBlockState(p).equals(state))return false;
        fixedExpected.put(p,state);return true;
    }
    private boolean placedDoor(Cabin c,int floor){
        BlockPos p=door(c,floor);
        if(!level.getBlockState(p).isAir()||!level.getBlockState(p.above()).isAir()||
            !level.getBlockState(p.below()).isSolid())return false;
        fixedBefore.putIfAbsent(p,level.getBlockState(p));
        fixedBefore.putIfAbsent(p.above(),level.getBlockState(p.above()));
        BlockState lower=Blocks.OAK_DOOR.defaultBlockState()
            .setValue(DoorBlock.FACING,Direction.EAST)
            .setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER)
            .setValue(DoorBlock.OPEN,false);
        BlockState upper=lower.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER);
        level.setBlockAndUpdate(p,lower);
        if(level.getBlockState(p.above()).isAir())level.setBlockAndUpdate(p.above(),upper);
        BlockState lowNow=level.getBlockState(p),upNow=level.getBlockState(p.above());
        if(lowNow.is(Blocks.OAK_DOOR))fixedExpected.put(p,lowNow);
        if(upNow.is(Blocks.OAK_DOOR))fixedExpected.put(p.above(),upNow);
        return doorMatches(c,floor,false);
    }
    private boolean doorMatches(Cabin c,int floor,boolean open){
        BlockPos p=door(c,floor);
        BlockState low=level.getBlockState(p),up=level.getBlockState(p.above());
        return low.is(Blocks.OAK_DOOR)&&up.is(Blocks.OAK_DOOR)&&
            low.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER&&
            up.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER&&
            low.getValue(DoorBlock.FACING)==Direction.EAST&&up.getValue(DoorBlock.FACING)==Direction.EAST&&
            low.getValue(DoorBlock.OPEN)==open&&up.getValue(DoorBlock.OPEN)==open;
    }
    private AABB threshold(Cabin c,int floor){
        BlockPos p=door(c,floor);
        return new AABB(p.getX()-.02,p.getY()-.02,p.getZ()-.02,
            p.getX()+1.02,p.getY()+2.02,p.getZ()+1.02);
    }
    private boolean access(Cabin c,int floor,boolean open,String reason){
        int ix=floorIndex(floor);
        if(ix<0||!doorMatches(c,floor,c.doorOpen[ix]))return false;
        if(!open){
            for(LivingEntity e:level.getEntitiesOfClass(LivingEntity.class,threshold(c,floor),
                e->e.isAlive()&&!e.getUUID().equals(player.getUUID()))){
                blockedClosures++;bodyCloseDenials++;
                log("door_close_body_denied","car",Integer.toString(c.id),"floor",Integer.toString(floor),
                    "entity",e.getUUID().toString());return false;
            }
            if(player.getBoundingBox().intersects(threshold(c,floor))){blockedClosures++;return false;}
        }
        BlockPos p=door(c,floor);
        BlockState low=level.getBlockState(p);
        level.setBlockAndUpdate(p,low.setValue(DoorBlock.OPEN,open));
        BlockState upper=level.getBlockState(p.above());
        if(upper.is(Blocks.OAK_DOOR)&&upper.getValue(DoorBlock.OPEN)!=open)
            level.setBlockAndUpdate(p.above(),upper.setValue(DoorBlock.OPEN,open));
        if(!doorMatches(c,floor,open))return false;
        c.doorOpen[ix]=open;
        fixedExpected.put(p,level.getBlockState(p));
        fixedExpected.put(p.above(),level.getBlockState(p.above()));
        if(open)doorOpens++;else doorCloses++;
        log("door_transition","car",Integer.toString(c.id),"floor",Integer.toString(floor),
            "open",Boolean.toString(open),"reason",reason,"verified_both_halves","true");
        return true;
    }
    private LinkedHashMap<BlockPos,BlockState> shape(Cabin c,int y){
        LinkedHashMap<BlockPos,BlockState> map=new LinkedHashMap<>();
        for(int x=10;x<=11;x++)for(int z=c.z;z<=c.z+1;z++){
            map.put(at(x,y-1,z),DECK);map.put(at(x,y+3,z),ROOF);
        }
        for(int x=10;x<=11;x++)for(int k=y;k<=y+2;k++){
            map.put(at(x,k,c.z-1),WALL);map.put(at(x,k,c.z+2),WALL);
        }
        return map;
    }
    private boolean footprintClear(Cabin c,Map<BlockPos,BlockState> target){
        for(var e:target.entrySet()){
            BlockPos p=e.getKey();if(!level.hasChunkAt(p))return false;
            if(c.live.containsKey(p)){
                if(!level.getBlockState(p).equals(c.live.get(p)))return false;
            }else if(p.getY()==anchor.getY()-1&&e.getValue().equals(DECK)){
                if(!level.getBlockState(p).isSolid())return false;
            }else if(!level.getBlockState(p).isAir())return false;
        }
        return true;
    }
    private boolean createCar(Cabin c,int y){
        Map<BlockPos,BlockState> sh=shape(c,y);
        if(!footprintClear(c,sh))return false;
        for(var e:sh.entrySet()){
            c.original.putIfAbsent(e.getKey(),level.getBlockState(e.getKey()));
            if(!level.setBlockAndUpdate(e.getKey(),e.getValue()))return false;
            c.live.put(e.getKey(),e.getValue());
        }
        c.y=y;c.target=y;return consistent(c);
    }
    private boolean consistent(Cabin c){
        if(c.live.size()!=20)return false;
        for(var e:c.live.entrySet())if(!level.hasChunkAt(e.getKey())||
            !level.getBlockState(e.getKey()).equals(e.getValue()))return false;
        return true;
    }
    private boolean cabinBodyContained(Cabin c,Villager v){
        AABB box=v.getBoundingBox();
        return box.minX>at(10,0,c.z).getX()+.08&&
            box.maxX<at(12,0,c.z).getX()-.08&&
            box.minZ>at(10,0,c.z).getZ()+.08&&
            box.maxZ<at(10,0,c.z+2).getZ()-.08&&
            Math.abs(v.getY()-(anchor.getY()+c.y))<.36;
    }
    private boolean cabinSafety(Cabin c,int direction){
        if(!consistent(c))return false;
        if(c.y+direction<0||c.y+direction>10)return false;
        for(boolean d:c.doorOpen)if(d)return false;
        AABB shaft=new AABB(at(9,-1,c.z-1).getX(),at(9,-1,c.z-1).getY(),at(9,-1,c.z-1).getZ(),
            at(13,15,c.z+3).getX(),at(13,15,c.z+3).getY(),at(13,15,c.z+3).getZ());
        if(player.getBoundingBox().intersects(shaft))return false;
        Set<UUID> occupants=new HashSet<>();
        for(int ix:c.trip){
            Ticket t=tickets.get(ix);
            if(t.status==2){
                Villager v=rider(t);
                if(v==null||!cabinBodyContained(c,v))return false;
                occupants.add(v.getUUID());
            }
        }
        if(!level.getEntitiesOfClass(LivingEntity.class,shaft,
            e->e.isAlive()&&!occupants.contains(e.getUUID())).isEmpty())return false;
        return footprintClear(c,shape(c,c.y+direction));
    }
    private boolean stepCar(Cabin c,int d){
        if(!cabinSafety(c,d)){externalDenials++;log("physical_step_denied","car",Integer.toString(c.id),
            "height",Integer.toString(c.y),"delta",Integer.toString(d));return false;}
        LinkedHashMap<BlockPos,BlockState> old=new LinkedHashMap<>(c.live);
        for(var e:old.entrySet()){
            BlockState prior=c.original.get(e.getKey());
            if(prior==null||!level.getBlockState(e.getKey()).equals(e.getValue())||
                !level.setBlockAndUpdate(e.getKey(),prior))return false;
        }
        c.live.clear();
        // The moving world deck is temporarily absent; bodies must move via physics.
        for(int ix:c.trip){
            Ticket t=tickets.get(ix);
            if(t.status!=2)continue;
            Villager v=rider(t);if(v==null)return false;
            double before=v.getY();v.move(MoverType.SELF,new Vec3(0,d,0));
            double actual=v.getY()-before;
            if(Math.abs(actual-d)>.05){
                for(var e:old.entrySet())level.setBlockAndUpdate(e.getKey(),e.getValue());
                c.live.putAll(old);
                log("physics_carry_failed","car",Integer.toString(c.id),"ticket",Integer.toString(t.id),
                    "actual_delta",f(actual));return false;
            }
            v.resetFallDistance();
            log("rider_vertical_motion","car",Integer.toString(c.id),"ticket",Integer.toString(t.id),
                "requested",Integer.toString(d),"actual",f(actual),"pos",xyz(v),"no_teleport","true");
        }
        for(var e:shape(c,c.y+d).entrySet()){
            c.original.putIfAbsent(e.getKey(),level.getBlockState(e.getKey()));
            if(!level.setBlockAndUpdate(e.getKey(),e.getValue()))return false;
            c.live.put(e.getKey(),e.getValue());
        }
        c.y+=d;c.steps++;totalSteps++;
        int count=0;for(int ix:c.trip)if(tickets.get(ix).status==2)count++;
        if(count==0)emptySteps++;else loadedSteps++;
        log("physical_cabin_step","car",Integer.toString(c.id),"height",Integer.toString(c.y),
            "occupancy",Integer.toString(count),"real_world_blocks",Integer.toString(c.live.size()),
            "other_car_height",Integer.toString(cars[1-c.id].y));
        return true;
    }
    private boolean setup(){
        runId=UUID.randomUUID().toString();tag="sbta3-bank-"+runId;
        tickets.clear();fixedBefore.clear();fixedExpected.clear();pending.setLength(0);
        for(Cabin c:cars){c.original.clear();c.live.clear();c.trip.clear();c.phase=c.phaseTick=c.stepDelay=0;
            c.boardIndex=c.exitIndex=0;c.rides=0;c.y=0;c.target=0;c.boardingStarted=-1;c.exitingStarted=-1;
            Arrays.fill(c.doorOpen,false);}
        pause=rest=ticks=lines=postTicks=healthSamples=damageEvents=0;
        totalSteps=emptySteps=loadedSteps=doorOpens=doorCloses=boarded=alighted=0;
        foreignBrain=blockedClosures=bodyCloseDenials=externalDenials=bodyViolations=cleanupConflicts=0;
        occupancyTicks=capacityTicks=maxQueue=unassignedWaitMax=0;
        done=started=foreignMutation=false;injectedExternal=null;
        if(!free(level,anchor))return setupFailed("arena_not_empty_or_unloaded");
        // Shared shaft housing: two physical lanes (Z5 and Z9) under one rear wall.
        for(int y=0;y<=14;y++)for(int z=4;z<=11;z++)
            if(!snapshotFixed(at(13,y,z),Blocks.GLASS.defaultBlockState()))return setupFailed("bank_rear_wall");
        for(int floor:FLOORS){
            if(floor>0)for(int x=3;x<=9;x++)for(int z=4;z<=11;z++)
                if(!snapshotFixed(at(x,floor-1,z),Blocks.STONE_BRICKS.defaultBlockState()))
                    return setupFailed("lobby_floor_"+floor);
            for(Cabin c:cars){
                if(!placedDoor(c,floor))return setupFailed("station_door_"+c.id+"_"+floor);
                if(!snapshotFixed(at(9,floor+2,c.z),Blocks.STONE_BRICKS.defaultBlockState()))
                    return setupFailed("station_lintel_"+c.id+"_"+floor);
                if(!snapshotFixed(at(9,floor,c.z+1),Blocks.GLASS.defaultBlockState())||
                    !snapshotFixed(at(9,floor+1,c.z+1),Blocks.GLASS.defaultBlockState()))
                    return setupFailed("station_side_"+c.id+"_"+floor);
            }
        }
        if(!createCar(cars[0],0)||!createCar(cars[1],10))return setupFailed("physical_car_spawn");
        defineCases();
        for(Ticket t:tickets){
            t.exitGoal=at(4+(t.id%5),t.dest,cars[t.lane].z+1);
            // Do not create future-wave passengers early. A dormant body at F1
            // may obstruct a legitimate alighting corridor before its own turn.
            if(t.release==0&&!spawnTicket(t))return setupFailed("rider_spawn_failed_"+t.id);
        }
        log("fixture_setup","test",CASES[test],"anchor",anchor.toShortString(),
            "real_world_cabins","2","car_block_count_each","20","shared_bank","true",
            "floors","F0,F1,F2","station_heights","0,5,10","car_initial_heights","0,10",
            "doors_all_west_same_side","true","passengers",Integer.toString(tickets.size()),
            "capacity_per_cabin","2","no_teleport","true","smooth_motion","false",
            "traffic_baseline_comparison","NOT_YET_VERIFIED","final_G2_acceptance","false");
        flush();msg(CASES[test]+" klar. Observera innan start.");return true;
    }
    private boolean setupFailed(String why){
        outcomes[test]="INCONCLUSIVE_FIXTURE_"+why;
        log("setup_refused","reason",why,"test",CASES[test]);
        log("result","test",CASES[test],"status",outcomes[test]);flush();rest=BETWEEN;
        msg("Fixture nekad: "+why);return true;
    }
    private void ticket(int from,int to,int lane,int release){
        tickets.add(new Ticket(tickets.size(),from,to,lane,release));
    }
    private void defineCases(){
        if(test==0){ticket(0,10,0,0);ticket(10,0,1,0);}
        if(test==1){ticket(0,5,0,0);ticket(10,5,1,0);ticket(5,0,0,220);ticket(5,10,1,220);}
        if(test==2){ticket(0,10,0,0);ticket(0,10,0,0);ticket(10,0,1,0);ticket(10,0,1,0);}
        if(test==3){ticket(0,5,0,0);ticket(0,5,0,0);ticket(10,5,1,0);
            ticket(10,5,1,0);ticket(5,10,0,220);ticket(5,0,1,220);}
        if(test==4){ticket(5,10,0,0);ticket(5,0,1,0);}
        if(test==5){ticket(0,10,0,0);ticket(0,10,0,0);ticket(10,0,1,0);ticket(10,0,1,0);
            ticket(5,0,0,220);ticket(5,10,1,220);ticket(0,5,0,420);ticket(10,5,1,420);}
    }
    private boolean spawnTicket(Ticket t){
        BlockPos spawn=at(4+(t.id%4),t.origin,cars[t.lane].z);
        if(!level.hasChunkAt(spawn)||!level.getBlockState(spawn).isAir())return false;
        AABB bodySpace=new AABB(spawn.getX()+.14,spawn.getY(),spawn.getZ()+.14,
            spawn.getX()+.86,spawn.getY()+1.95,spawn.getZ()+.86);
        if(!level.getEntitiesOfClass(LivingEntity.class,bodySpace,
            e->e.isAlive()&&!e.getUUID().equals(player.getUUID())).isEmpty())return false;
        Villager v=new Villager(EntityTypes.VILLAGER,level);
        v.setPos(spawn.getX()+.5,spawn.getY(),spawn.getZ()+.5);
        v.setCustomName(Component.literal("Bank rider "+t.id));v.setPersistenceRequired();v.addTag(tag);
        v.setNoAi(true);
        if(!level.addFreshEntity(v))return false;
        t.uuid=v.getUUID();t.initialHealth=t.minimumHealth=v.getHealth();
        log("rider_spawned_at_release","ticket",Integer.toString(t.id),
            "release_tick",Integer.toString(t.release),"pose",xyz(v));
        return true;
    }
    private Villager rider(Ticket t){
        Entity e=t.uuid==null?null:level.getEntity(t.uuid);
        return e instanceof Villager v&&v.entityTags().contains(tag)?v:null;
    }
    private void guardedBrain(Villager v){
        if(v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent()){
            v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);foreignBrain++;
        }
    }
    private BlockPos seat(Cabin c,int index){return at(index==0?11:10,c.y,c.z);}
    private boolean exact(Villager v,BlockPos p){
        return v!=null&&v.blockPosition().equals(p)&&
            Math.hypot(v.getX()-p.getX()-.5,v.getZ()-p.getZ()-.5)<.60&&
            Math.abs(v.getY()-p.getY())<.35;
    }
    private boolean travel(Villager v,BlockPos p,Cabin c,String kind,int ticket){
        if(v==null||!v.onGround())return false;
        guardedBrain(v);v.getNavigation().stop();
        Path path=v.getNavigation().createPath(p,0);
        if(path==null||!path.canReach()||path.getNodeCount()==0)return false;
        if(!v.getNavigation().moveTo(path,.48))return false;
        log("route_granted","car",Integer.toString(c.id),"ticket",Integer.toString(ticket),
            "kind",kind,"nodes",Integer.toString(path.getNodeCount()),"target",p.toShortString());
        for(int ix=0;ix<path.getNodeCount();ix++){
            var node=path.getNode(ix);
            log("planned_path_node","car",Integer.toString(c.id),"ticket",Integer.toString(ticket),
                "kind",kind,"index",Integer.toString(ix),
                "x",Integer.toString(node.x),"y",Integer.toString(node.y),"z",Integer.toString(node.z));
        }
        return true;
    }
    private boolean activePath(Villager v,BlockPos p){
        Path path=v.getNavigation().getPath();
        return path!=null&&!v.getNavigation().isDone()&&v.getNavigation().getTargetPos()!=null&&
            v.getNavigation().getTargetPos().equals(p);
    }
    private void phase(Cabin c,int next,String why){
        c.phase=next;c.phaseTick=ticks;c.boardingStarted=c.exitingStarted=-1;
        log("car_state","car",Integer.toString(c.id),"state",Integer.toString(next),
            "reason",why,"height",Integer.toString(c.y),"target",Integer.toString(c.target),
            "tickets",c.trip.toString());
    }
    private void dispatch(){
        // Shared landing allows riders from either entry lane to reach either
        // cabin door. Assign nearest available car, with waiting-age credit.
        // This is a *pilot dispatcher*, not the optimized fleet controller.
        for(Cabin c:cars)if(c.phase==0){
            Ticket choice=null;
            int bestScore=Integer.MAX_VALUE;
            for(Ticket t:tickets)if(t.status==0&&t.release<=ticks&&t.uuid!=null){
                int score=Math.abs(c.y-t.origin)*10-Math.min(100,(ticks-t.release)/8);
                if(score<bestScore||(score==bestScore&&(choice==null||t.id<choice.id))){
                    choice=t;bestScore=score;
                }
            }
            if(choice==null)continue;
            c.trip.clear();c.trip.add(choice.id);choice.status=1;choice.car=c.id;choice.assignTick=ticks;
            for(Ticket t:tickets)if(c.trip.size()<2&&t.status==0&&t.release<=ticks&&t.uuid!=null&&
                t.origin==choice.origin&&t.dest==choice.dest){
                t.status=1;t.car=c.id;t.assignTick=ticks;c.trip.add(t.id);
            }
            c.target=choice.origin;c.boardIndex=c.exitIndex=0;
            log("fleet_assignment","car",Integer.toString(c.id),"ticket_ids",c.trip.toString(),
                "pickup",Integer.toString(choice.origin),"dropoff",Integer.toString(choice.dest),
                "idle_car_height",Integer.toString(c.y),"dispatch_policy","nearest_idle_shared_lobby_with_age_credit");
            phase(c,c.y==c.target?10:1,"ASSIGNED_PICKUP");
        }
    }
    private void tickCar(Cabin c){
        if(c.phase==0)return;
        if(c.phase==1||c.phase==30){ // empty reposition OR loaded trip
            if(c.stepDelay++%STEP_DELAY!=0)return;
            if(c.y!=c.target){
                if(!stepCar(c,Integer.compare(c.target,c.y))){finish("PHYSICAL_STEP_DENIED_CAR_"+c.id);return;}
            }
            if(c.y==c.target){
                if(c.phase==1)phase(c,10,"PICKUP_DOCKED");
                else {c.rides++;phase(c,40,"DESTINATION_DOCKED");}
            }
        }else if(c.phase==10){
            if(!access(c,c.target,true,"BOARDING_ACCESS")){finish("BOARDING_DOOR_DENIED_CAR_"+c.id);return;}
            phase(c,11,"FIRST_PASSENGER_BOARD");
        }else if(c.phase==11){
            Ticket t=tickets.get(c.trip.get(c.boardIndex));Villager v=rider(t);
            if(v==null){finish("BOARDING_RIDER_MISSING");return;}
            BlockPos target=seat(c,c.boardIndex);
            if(c.boardingStarted<0){
                v.setNoGravity(false);v.setNoAi(false);
                if(travel(v,target,c,"BOARD",t.id)){c.boardingStarted=ticks;}
                else if(ticks-c.phaseTick>55){finish("BOARDING_PATH_NOT_GRANTED");}
            }else{
                guardedBrain(v);
                if(exact(v,target)&&cabinBodyContained(c,v)&&
                    !v.getBoundingBox().intersects(threshold(c,c.target))){
                    t.status=2;t.boardTick=ticks;boarded++;v.getNavigation().stop();v.setNoAi(true);
                    log("boarding_verified","car",Integer.toString(c.id),"ticket",Integer.toString(t.id),
                        "pose",xyz(v),"full_body_clearance","true");
                    c.boardIndex++;
                    if(c.boardIndex==c.trip.size())phase(c,20,"BOARDING_COMPLETE");
                    else phase(c,11,"NEXT_BOARD");
                }else if(ticks-c.boardingStarted>120||
                    (ticks-c.boardingStarted>10&&!activePath(v,target)&&!exact(v,target))){
                    finish("BOARDING_PATH_LOST_OR_TIMEOUT");
                }
            }
        }else if(c.phase==20){
            if(!access(c,c.target,false,"ALL_BODIES_CLEAR")){
                if(ticks-c.phaseTick>30)finish("BOARDING_DOOR_CLOSE_TIMEOUT");return;
            }
            for(int ix:c.trip){Villager v=rider(tickets.get(ix));if(v!=null){
                v.getNavigation().stop();v.setNoAi(true);v.setNoGravity(true);
            }}
            c.target=tickets.get(c.trip.get(0)).dest;phase(c,30,"DEPARTED_WITH_RIDERS");
        }else if(c.phase==40){
            if(!access(c,c.target,true,"ALIGHT_ACCESS")){finish("EXIT_DOOR_DENIED");return;}
            // Exit closest door first; FIFO on boarding remains strict.
            c.exitIndex=c.trip.size()-1;phase(c,41,"ALIGHT_FIRST");
        }else if(c.phase==41){
            Ticket t=tickets.get(c.trip.get(c.exitIndex));Villager v=rider(t);
            if(v==null){finish("EXIT_RIDER_MISSING");return;}
            if(c.exitingStarted<0){
                v.setNoGravity(false);v.setNoAi(false);
                if(travel(v,t.exitGoal,c,"EXIT",t.id))c.exitingStarted=ticks;
                else if(ticks-c.phaseTick>55)finish("EXIT_ROUTE_NOT_GRANTED");
            }else{
                guardedBrain(v);
                if(exact(v,t.exitGoal)&&
                    v.getBoundingBox().maxX<door(c,c.target).getX()-.02){
                    t.status=3;t.exitTick=ticks;alighted++;v.getNavigation().stop();v.setNoAi(true);
                    log("exit_verified","car",Integer.toString(c.id),"ticket",Integer.toString(t.id),
                        "pose",xyz(v),"wait_ticks",Integer.toString(t.boardTick-t.release),
                        "journey_ticks",Integer.toString(t.exitTick-t.release),"destination",t.exitGoal.toShortString());
                    c.exitIndex--;
                    if(c.exitIndex<0)phase(c,50,"ALL_ALIGHTED");
                    else phase(c,41,"NEXT_ALIGHT");
                }else if(ticks-c.exitingStarted>120||
                    (ticks-c.exitingStarted>10&&!activePath(v,t.exitGoal)&&!exact(v,t.exitGoal))){
                    finish("EXIT_PATH_LOST_OR_TIMEOUT");
                }
            }
        }else if(c.phase==50){
            if(!access(c,c.target,false,"DESTINATION_CLEAR")){
                if(ticks-c.phaseTick>35)finish("DESTINATION_DOOR_CLOSE_TIMEOUT");return;
            }
            log("trip_complete","car",Integer.toString(c.id),"tickets",c.trip.toString(),
                "floor",Integer.toString(c.y),"rides",Integer.toString(c.rides));
            c.trip.clear();phase(c,0,"IDLE_READY");
        }
    }
    private boolean allComplete(){
        if(tickets.isEmpty())return false;
        for(Ticket t:tickets)if(t.status!=3)return false;
        for(Cabin c:cars)if(c.phase!=0)return false;
        return true;
    }
    private boolean healthOk(){
        for(Ticket t:tickets){
            if(t.uuid==null&&ticks<t.release)continue;
            Villager v=rider(t);if(v==null||!v.isAlive())return false;
            t.minimumHealth=Math.min(t.minimumHealth,v.getHealth());
            healthSamples++;
            if(v.getHealth()<t.initialHealth-.001){damageEvents++;
                log("rider_health_loss","ticket",Integer.toString(t.id),"health",f(v.getHealth()),
                    "initial",f(t.initialHealth),"pos",xyz(v));return false;
            }
        }
        return true;
    }
    private void trackQueues(){
        int waiters=0;
        for(Ticket t:tickets){if(t.release<=ticks&&t.status==0){
            waiters++;unassignedWaitMax=Math.max(unassignedWaitMax,ticks-t.release);
        }}
        maxQueue=Math.max(maxQueue,waiters);
        for(Cabin c:cars){
            int occupied=0;for(int ix:c.trip)if(tickets.get(ix).status==2)occupied++;
            if(c.phase==30){occupancyTicks+=occupied;capacityTicks+=2;}
        }
    }
    private boolean negativeSetup(){
        // The actual real two-car bank is built; cases BF6/BF7 test physical
        // interlocks without bringing passengers, not simulator-only policies.
        if(test==6){
            Cabin c=cars[0];
            if(!access(c,0,true,"BLOCKER_PREP"))return false;
            Villager v=new Villager(EntityTypes.VILLAGER,level);
            BlockPos p=door(c,0);
            v.setPos(p.getX()+.5,p.getY(),p.getZ()+.5);
            v.setCustomName(Component.literal("A3 interlock body"));v.setNoAi(true);v.addTag(tag);
            if(!level.addFreshEntity(v))return false;
            boolean denied=!access(c,0,false,"BODY_STILL_INSIDE_DOOR");
            v.discard();
            boolean closed=access(c,0,false,"BODY_REMOVED_AFTER_DENIAL");
            finish(denied&&closed&&bodyCloseDenials>0?"PASS_REAL_DOOR_BODY_INTERLOCK":"FAIL_REAL_DOOR_BODY_INTERLOCK");
            return true;
        }
        if(test==7){
            Cabin c=cars[0];BlockPos obstacle=at(10,4,c.z);
            if(!level.getBlockState(obstacle).isAir())return false;
            // A foreign in-world block; NEVER included in our ownership ledger.
            if(!level.setBlockAndUpdate(obstacle,Blocks.REDSTONE_BLOCK.defaultBlockState()))return false;
            injectedExternal=obstacle;foreignMutation=true;
            // Distinguish a genuine BLOCK preflight refusal from a refusal caused
            // by an observer/body occupying the shaft volume.
            AABB region=new AABB(at(9,-1,c.z-1).getX(),at(9,-1,c.z-1).getY(),at(9,-1,c.z-1).getZ(),
                at(13,15,c.z+3).getX(),at(13,15,c.z+3).getY(),at(13,15,c.z+3).getZ());
            if(player.getBoundingBox().intersects(region)||
                !level.getEntitiesOfClass(LivingEntity.class,region,LivingEntity::isAlive).isEmpty()){
                finish("INCONCLUSIVE_OBSERVER_OR_BODY_IN_SHAFT");return true;
            }
            boolean physicalBlockRefusal=!footprintClear(c,shape(c,1));
            boolean denied=!stepCar(c,1);
            boolean preserved=level.getBlockState(obstacle).is(Blocks.REDSTONE_BLOCK);
            log("external_block_preserved","cell",obstacle.toShortString(),"preserved",Boolean.toString(preserved),
                "physical_step_denied",Boolean.toString(denied));
            finish(denied&&physicalBlockRefusal&&preserved?
                "PASS_FOREIGN_SHAFT_BLOCK_DENIAL":"FAIL_FOREIGN_SHAFT_BLOCK_DENIAL");
            return true;
        }
        return false;
    }
    void tick(){
        if(done)return;
        if(rest>0){if(--rest==0){cleanup();test++;
            if(test>=CASES.length){
                runId=UUID.randomUUID().toString();
                log("suite_complete","tests",String.join(",",CASES),
                    "outcomes",String.join("|",outcomes),"physical_two_cars","true",
                    "three_station_levels","true","dispatch_baseline_verified","false",
                    "G2_full_acceptance","false","previous_HC_tests_rerun","false");
                flush();done=true;
                if(!ioFailure){
                    try{
                        java.nio.file.Path marker=java.nio.file.Path.of("a3-auto-exit.ready");
                        java.nio.file.Path logfile=java.nio.file.Path.of("sbt-a3-evidence","events-"+runId+".jsonl");
                        if(Files.exists(logfile)&&Files.readString(logfile,StandardCharsets.UTF_8)
                            .contains("\"event\":\"suite_complete\"")){
                            Files.writeString(marker,SUITE+"\n"+runId+"\n",StandardCharsets.UTF_8,
                                StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING);
                            msg("A3 BANK2 FLOORS3 KLAR. Minecraft stangs normalt om 1 sekund.");
                        }else msg("Slutlogg saknas. Automatisk stangning avstangd for felsokning.");
                    }catch(IOException ex){msg("Autoavslut kunde inte kvitteras: "+ex.getMessage());}
                }
            }else setup();
        }return;}
        if(pause++<PAUSE)return;
        if(!started){started=true;log("observation_finished","tick","0");msg(CASES[test]+" startar.");return;}
        ticks++;
        if(player.level()!=level||!player.isAlive()){finish("INCONCLUSIVE_PLAYER_LEFT");return;}
        if(!level.hasChunkAt(at(12,12,11))){finish("INCONCLUSIVE_CHUNK_UNLOADED");return;}
        if(test>=6){if(ticks==1&&!negativeSetup())finish("NEGATIVE_FIXTURE_SETUP_FAILED");return;}
        for(Ticket t:tickets)if(t.uuid==null&&ticks>=t.release){
            if(!spawnTicket(t)){finish("INCONCLUSIVE_RELEASE_SPAWN_BLOCKED_"+t.id);return;}
        }
        if(!healthOk()){finish("HEALTH_LOSS_OR_MISSING_PASSENGER");return;}
        if(ticks%2==0)for(Ticket t:tickets){
            Villager v=rider(t);
            if(v!=null&&t.release<=ticks){
                log("rider_pose_tick","tick",Integer.toString(ticks),"ticket",Integer.toString(t.id),
                    "car",Integer.toString(t.car),"state",Integer.toString(t.status),
                    "pose",xyz(v),"health",f(v.getHealth()),
                    "path_done",Boolean.toString(v.getNavigation().isDone()),
                    "target",v.getNavigation().getTargetPos()==null?"none":v.getNavigation().getTargetPos().toShortString());
            }
        }
        trackQueues();
        dispatch();
        for(Cabin c:cars){tickCar(c);if(rest>0)return;}
        if(allComplete()){
            if(++postTicks>=POST_HEALTH){finish("PASS_PHYSICAL_TWO_CAR_BANK");return;}
        }else postTicks=0;
        if(ticks%20==0)for(Cabin c:cars)
            log("fleet_tick","tick",Integer.toString(ticks),"car",Integer.toString(c.id),
                "height",Integer.toString(c.y),"state",Integer.toString(c.phase),"queue",c.trip.toString(),
                "waiting",Integer.toString(maxQueue),"completed",Integer.toString(alighted));
        if(ticks>MAX_TICKS)finish("TIMEOUT_PHYSICAL_FLEET");
    }
    private String metricWait(boolean p95){
        List<Integer> waits=new ArrayList<>();for(Ticket t:tickets)if(t.boardTick>=0)
            waits.add(t.boardTick-t.release);
        if(waits.isEmpty())return "none";
        waits.sort(Integer::compare);
        int index=p95?(int)Math.ceil(.95*waits.size())-1:waits.size()/2;
        return Integer.toString(waits.get(Math.min(index,waits.size()-1)));
    }
    private void finish(String status){
        if(rest>0||done)return;
        if(ioFailure)status="INCONCLUSIVE_EVIDENCE_IO";
        outcomes[test]=status;
        int count=0;for(Ticket t:tickets)if(t.status==3)count++;
        log("stage_metrics","test",CASES[test],"status",status,"ticks",Integer.toString(ticks),
            "tickets",Integer.toString(tickets.size()),"ticket_completed",Integer.toString(count),
            "boardings",Integer.toString(boarded),"alightings",Integer.toString(alighted),
            "cabin_0_height",Integer.toString(cars[0].y),"cabin_1_height",Integer.toString(cars[1].y),
            "car0_rides",Integer.toString(cars[0].rides),"car1_rides",Integer.toString(cars[1].rides),
            "physical_steps",Integer.toString(totalSteps),"loaded_steps",Integer.toString(loadedSteps),
            "empty_steps",Integer.toString(emptySteps),"door_opens",Integer.toString(doorOpens),
            "door_closes",Integer.toString(doorCloses),"health_samples",Integer.toString(healthSamples),
            "health_loss_events",Integer.toString(damageEvents),"brain_targets_cleared",Integer.toString(foreignBrain),
            "door_body_denials",Integer.toString(bodyCloseDenials),
            "all_door_close_denials",Integer.toString(blockedClosures),
            "shaft_step_denials",Integer.toString(externalDenials),
            "max_waiting_tickets",Integer.toString(maxQueue),"max_unassigned_wait_ticks",Integer.toString(unassignedWaitMax),
            "waiting_p50_ticks",metricWait(false),"waiting_p95_ticks",metricWait(true),
            "occupancy_person_ticks",Integer.toString(occupancyTicks),"capacity_person_ticks",Integer.toString(capacityTicks),
            "baseline_dispatch","NOT_COMPARED","real_world_two_cars","true","three_floors","true",
            "body_collision_checks","true","passenger_teleport","false","G2_final_signoff","false");
        log("result","test",CASES[test],"status",status);flush();msg(CASES[test]+": "+status);rest=BETWEEN;
    }
    private void cleanup(){
        for(Ticket t:tickets){Villager v=rider(t);if(v!=null)v.discard();}
        // Remove only tagged test actors. Never touch other named mobs.
        for(LivingEntity e:level.getEntitiesOfClass(LivingEntity.class,volume(anchor),
            e->e.entityTags().contains(tag)))e.discard();
        int carWrites=0,modified=0,fixedWrites=0;
        for(Cabin c:cars){
            for(var e:c.live.entrySet()){
                BlockPos p=e.getKey();if(!level.hasChunkAt(p)){modified++;continue;}
                if(level.getBlockState(p).equals(e.getValue())){
                    BlockState restore=c.original.get(p);
                    if(restore!=null&&level.setBlockAndUpdate(p,restore))carWrites++;
                }else modified++;
            }
            c.live.clear();
        }
        // Doors first, before their floor supports; each half only if still owned.
        for(var e:fixedExpected.entrySet())if(e.getValue().is(Blocks.OAK_DOOR)){
            BlockPos p=e.getKey();
            if(level.hasChunkAt(p)&&level.getBlockState(p).equals(e.getValue())){
                BlockState restore=fixedBefore.get(p);
                if(restore!=null){level.setBlockAndUpdate(p,restore);fixedWrites++;}
            }else if(!level.getBlockState(p).equals(fixedBefore.get(p)))modified++;
        }
        for(var e:fixedExpected.entrySet())if(!e.getValue().is(Blocks.OAK_DOOR)){
            BlockPos p=e.getKey();
            if(level.hasChunkAt(p)&&level.getBlockState(p).equals(e.getValue())){
                BlockState restore=fixedBefore.get(p);
                if(restore!=null){level.setBlockAndUpdate(p,restore);fixedWrites++;}
            }else if(!level.getBlockState(p).equals(fixedBefore.get(p)))modified++;
        }
        fixedBefore.clear();fixedExpected.clear();
        // This obstacle was injected BY the disposable test, but deliberately
        // treated as foreign to cabin movement. It has a separate fixture claim.
        int injectedRemoved=0;
        if(injectedExternal!=null&&level.hasChunkAt(injectedExternal)&&
            level.getBlockState(injectedExternal).is(Blocks.REDSTONE_BLOCK)){
            if(level.setBlockAndUpdate(injectedExternal,Blocks.AIR.defaultBlockState()))injectedRemoved++;
        }
        injectedExternal=null;
        int drops=0;for(ItemEntity e:level.getEntitiesOfClass(ItemEntity.class,volume(anchor))){
            drops+=e.getItem().getCount();e.discard();
        }
        int invBefore=0;for(int i=0;i<player.getInventory().getContainerSize();i++)
            invBefore+=player.getInventory().getItem(i).getCount();
        player.getInventory().clearContent();player.containerMenu.setCarried(ItemStack.EMPTY);
        log("fixture_cleanup","restored_car_cells",Integer.toString(carWrites),
            "restored_fixed_cells",Integer.toString(fixedWrites),"unrecognized_changed_cells",Integer.toString(modified),
            "drops_removed",Integer.toString(drops),"inventory_before",Integer.toString(invBefore),
            "external_block_preserved_before_fixture_cleanup",Boolean.toString(foreignMutation),
            "injected_foreign_fixture_removed",Integer.toString(injectedRemoved),
            "arena_reusable",Boolean.toString(free(level,anchor)));
        flush();
    }
}
