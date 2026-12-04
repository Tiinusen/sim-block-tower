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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Disposable G2 PHYSICAL pilot – server-world blocks form a 2x2 moving cabin.
 * Real Villagers walk on and off using vanilla PathNavigation. During travel
 * occupants move only through collision-aware Entity.move – never setPos/teleport.
 * Cabin is intentionally moved by whole block cells: visuals/ride comfort are
 * not the final elevator implementation. No save/reload guarantee is claimed.
 */
final class A3PhysicalLiftSuite {
    static final String SUITE="A3_G2_SAME_SIDE_HEALTH_V34";
    static final String[] CASES={
        "HC0_one_F0_to_F1_same_side_no_health_loss",
        "HC1_one_F1_to_F0_same_side_no_health_loss",
        "HC2_two_F0_to_F1_same_side_no_health_loss",
        "HC3_two_F1_to_F0_same_side_no_health_loss",
        "HC4_four_F0_to_F1_two_FIFO_trips_same_side",
        "HC5_four_F1_to_F0_two_FIFO_trips_same_side"
    };
    /** All six are new-geometry + damage trials, NOT repeats of already-pass results. */
    private int physicalCase(){return switch(test){case 0->0;case 1->1;case 2->2;case 3->10;case 4->3;default->11;};}
    private boolean isDown(){return physicalCase()==1||physicalCase()==10||physicalCase()==11;}
    private boolean isFour(){return physicalCase()==3||physicalCase()==11;}
    private boolean isTwo(){return physicalCase()==2||physicalCase()==10;}
    private static final int FIRST_PAUSE=100, BETWEEN=20, STOP_GAP=5;
    private static final BlockState DECK=Blocks.IRON_BLOCK.defaultBlockState();
    private static final BlockState WALL=Blocks.GLASS.defaultBlockState();
    private static final BlockState ROOF=Blocks.STONE_BRICKS.defaultBlockState();
    private final ServerPlayer observer;
    private final ServerLevel level;
    private final BlockPos anchor;
    private final LinkedHashMap<BlockPos,BlockState> fixedBefore=new LinkedHashMap<>();
    private final LinkedHashMap<BlockPos,BlockState> fixedExpected=new LinkedHashMap<>();
    private final LinkedHashMap<BlockPos,BlockState> cabinBefore=new LinkedHashMap<>();
    private final LinkedHashMap<BlockPos,BlockState> cabinLive=new LinkedHashMap<>();
    private final List<UUID> passengers=new ArrayList<>();
    /** Stored before any travel. No healing, no invulnerability, no source-body drop. */
    private final List<Float> startingHealth=new ArrayList<>();
    private final List<Float> minimumHealth=new ArrayList<>();
    private final LinkedHashSet<Integer> completed=new LinkedHashSet<>();
    private final LinkedHashSet<Integer> boarded=new LinkedHashSet<>();
    private final String[] outcomes=new String[CASES.length];
    private final StringBuilder pending=new StringBuilder();
    private String runId,tag,step="",lastDenial="NONE";
    private int test,phase,firstWait,rest,ticks,lines,deckY,stepDelay;
    private int queueCursor,boardCursor,exitCursor,tripCount,boardedTotal,exitedTotal;
    private int movementSteps,doorsOpened,doorsClosed,stepRejected,foreignTargets,ownedWrites;
    private int noProgressTicks,passengersLost,externalPreserved,forcedDropsRemoved,mobCleanup;
    private int crossingIn,crossingOut,stallTicks,stepsChecked,bodyClearanceChecks,bodyClearanceDeferrals;
    private int healthTicks,carriedFallResets,damageDetected,healthObservationTicks;
    private int lastHealthRecord=-1;
    private boolean started,done,ioFailure,up,upperDock,lowerDoorOpen,upperDoorOpen,blocked,lease;
    private boolean stepPayloadPreserved,upperDockCommissioned,doorWasBlocked,insideSensorConfirmed;
    private BlockPos injectedBlock;
    private static final int POST_EXIT_HEALTH_TICKS=40;
    private BlockState injectedState;
    private UUID blockerId;
    private int lastStageAt,boardingGrantedAt=-1,exitingGrantedAt=-1;
    private A3PhysicalLiftSuite(ServerPlayer p,BlockPos a){
        observer=p;level=p.level();anchor=a;Arrays.fill(outcomes,"NOT_RUN");
    }
    static A3PhysicalLiftSuite start(ServerPlayer p){
        ServerLevel l=p.level();
        if(!p.isCreative()||!l.getChunkSource().getGenerator().getClass().getSimpleName()
                .toLowerCase(Locale.ROOT).contains("flat")){
            p.sendSystemMessage(Component.literal("A3 LIFT: Enbart Creative Superflat i lokal testvarld."));return null;
        }
        BlockPos at=p.blockPosition();
        int[][] offsets={{12,10},{40,10},{-40,10},{12,-40},{40,-40},{-40,-40},{12,40},{-40,40}};
        for(int[] o:offsets){
            BlockPos probe=at.offset(o[0],0,o[1]);
            if(!l.hasChunkAt(probe))continue;
            BlockPos a=l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,probe);
            if(!free(l,a,p))continue;
            A3PhysicalLiftSuite s=new A3PhysicalLiftSuite(p,a);
            s.clearWildMobs();
            if(!s.protectedEntitiesAbsent())continue;
            return s.setup()?s:null;
        }
        p.sendSystemMessage(Component.literal("A3 LIFT: Ingen ren laddad testyta. Inget skapades."));
        return null;
    }
    boolean finished(){return done;}
    private BlockPos at(int x,int y,int z){return anchor.offset(x,y,z);}
    private static AABB arena(BlockPos a){
        return new AABB(a.getX()+2,a.getY()-2,a.getZ()+2,a.getX()+21,a.getY()+12,a.getZ()+9);
    }
    private static boolean free(ServerLevel l,BlockPos a,ServerPlayer p){
        for(int x=3;x<=19;x++)for(int z=3;z<=8;z++){
            BlockPos pos=a.offset(x,0,z);
            if(!l.hasChunkAt(pos)||!l.getBlockState(pos.below()).isSolid())return false;
            for(int y=0;y<=10;y++)if(!l.getBlockState(pos.above(y)).isAir())return false;
        }
        // Unnamed ambient mobs are deliberately removed ONLY inside this
        // disposable arena by clearWildMobs(); protected entities block use.
        return true;
    }
    /** Diagnostic-only, NEVER clears or replaces an unknown world block. */
    private String arenaPreflight(){
        for(int x=3;x<=19;x++)for(int z=3;z<=8;z++){
            BlockPos p=at(x,0,z);
            if(!level.hasChunkAt(p))return "UNLOADED:"+p.toShortString();
            if(!level.getBlockState(p.below()).isSolid())
                return "NON_SOLID_BASE:"+p.below().toShortString()+":"+level.getBlockState(p.below());
            for(int y=0;y<=10;y++){
                BlockPos q=p.above(y);
                if(!level.getBlockState(q).isAir())
                    return "OCCUPIED:"+q.toShortString()+":"+level.getBlockState(q);
            }
        }
        return "READY";
    }
    private boolean protectedEntitiesAbsent(){
        return level.getEntitiesOfClass(LivingEntity.class,arena(anchor),e->e.isAlive()&&
            !e.getUUID().equals(observer.getUUID())&&
            (tag==null||!e.entityTags().contains(tag))).isEmpty();
    }
    private void clearWildMobs(){
        for(LivingEntity e:level.getEntitiesOfClass(LivingEntity.class,arena(anchor))){
            if(e.getUUID().equals(observer.getUUID()) || e.getCustomName()!=null || !(e instanceof Mob))continue;
            if(e.getType()==EntityTypes.SHEEP||e.getType()==EntityTypes.PIG||
                e.getType()==EntityTypes.COW||e.getType()==EntityTypes.CHICKEN||
                e.getType()==EntityTypes.ZOMBIE||e.getType()==EntityTypes.SKELETON||
                e.getType()==EntityTypes.CREEPER||e.getType()==EntityTypes.SPIDER||
                e.getType()==EntityTypes.SLIME){e.discard();mobCleanup++;}
        }
    }
    private static String f(double a){return String.format(Locale.ROOT,"%.3f",a);}
    private static String xyz(Entity v){return f(v.getX())+","+f(v.getY())+","+f(v.getZ());}
    private void msg(String s){observer.sendSystemMessage(Component.literal("A3 LIFT: "+s));}
    private void log(String event,String...values){
        if(runId==null)return;
        StringBuilder line=new StringBuilder("{\"schema\":19,\"suite\":\""+SUITE+"\",\"run_id\":\""+runId+
            "\",\"event\":\""+event+"\",\"time\":\""+Instant.now()+"\"");
        for(int i=0;i+1<values.length;i+=2){
            line.append(",\"").append(values[i]).append("\":\"")
                .append(values[i+1].replace("\\","\\\\").replace("\"","\\\"")).append('"');
        }
        pending.append(line).append("}\n");lines++;
        if(lines>=75||event.equals("result")||event.equals("suite_complete"))flush();
    }
    private void flush(){
        if(lines==0)return;
        try{
            java.nio.file.Path dir=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(dir);
            Files.writeString(dir.resolve("events-"+runId+".jsonl"),pending.toString(),StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            pending.setLength(0);lines=0;
        }catch(IOException ex){ioFailure=true;msg("Loggskrivning misslyckades: "+ex.getMessage());}
    }
    private static boolean isOwn(BlockState existing,BlockState expected){return existing.equals(expected);}
    private boolean setFixed(BlockPos pos,BlockState wanted){
        if(!level.hasChunkAt(pos))return false;
        if(!fixedBefore.containsKey(pos))fixedBefore.put(pos,level.getBlockState(pos));
        BlockState actual=level.getBlockState(pos);
        // Set only on original ground or empty cells; never overwrite foreign fixtures.
        if(!(actual.isAir()||pos.getY()<anchor.getY()&&actual.isSolid()))return false;
        if(!level.setBlockAndUpdate(pos,wanted)||!level.getBlockState(pos).equals(wanted))return false;
        fixedExpected.put(pos,wanted);ownedWrites++;
        return true;
    }
    private LinkedHashMap<BlockPos,BlockState> shape(int height){
        LinkedHashMap<BlockPos,BlockState> map=new LinkedHashMap<>();
        for(int x=10;x<=11;x++)for(int z=5;z<=6;z++){
            map.put(at(x,height-1,z),DECK);
            map.put(at(x,height+3,z),ROOF);
        }
        for(int x=10;x<=11;x++)for(int y=height;y<=height+2;y++){
            map.put(at(x,y,4),WALL);
            map.put(at(x,y,7),WALL);
        }
        return map;
    }
    private boolean footprintClear(Map<BlockPos,BlockState> target){
        for(var e:target.entrySet()){
            BlockPos p=e.getKey();if(!level.hasChunkAt(p))return false;
            if(cabinLive.containsKey(p)){
                if(!level.getBlockState(p).equals(cabinLive.get(p)))return false;
            }else if(p.getY()==anchor.getY()-1&&e.getValue().equals(DECK)){
                if(!level.getBlockState(p).isSolid())return false;
            }else if(!level.getBlockState(p).isAir())return false;
        }
        return true;
    }
    private boolean createCabin(int height){
        Map<BlockPos,BlockState> target=shape(height);
        if(!footprintClear(target))return false;
        for(var e:target.entrySet()){
            cabinBefore.putIfAbsent(e.getKey(),level.getBlockState(e.getKey()));
            if(!level.setBlockAndUpdate(e.getKey(),e.getValue()))return false;
            cabinLive.put(e.getKey(),e.getValue());ownedWrites++;
        }
        deckY=height;return cabinConsistent();
    }
    private boolean cabinConsistent(){
        if(cabinLive.size()!=20)return false;
        for(var e:cabinLive.entrySet())if(!level.hasChunkAt(e.getKey())||
            !level.getBlockState(e.getKey()).equals(e.getValue()))return false;
        return true;
    }
    /** One source of truth for the WEST-face station door on every floor. */
    private BlockPos stationDoorPos(int floor){return at(9,floor,5);}
    private boolean placeDoor(int floor){
        BlockPos pos=stationDoorPos(floor),upper=pos.above(),support=pos.below();
        if(!level.hasChunkAt(pos)||!level.hasChunkAt(upper)||!level.hasChunkAt(support)){
            log("door_fixture_preflight_refused","floor",Integer.toString(floor),
                "reason","unloaded_door_or_support","door",pos.toShortString());return false;
        }
        // Door halves MUST be air before our own write. A floor below the lower
        // half is essential: placing an unsupported door is not a valid fixture.
        BlockState beforeLow=level.getBlockState(pos),beforeUpper=level.getBlockState(upper);
        BlockState floorBelow=level.getBlockState(support);
        if(!beforeLow.isAir()||!beforeUpper.isAir()||!floorBelow.isSolid()){
            log("door_fixture_preflight_refused","floor",Integer.toString(floor),
                "reason","occupied_halves_or_no_solid_support",
                "door",pos.toShortString(),"lower_before",beforeLow.toString(),
                "upper_before",beforeUpper.toString(),"support",support.toShortString(),
                "support_state",floorBelow.toString());return false;
        }
        // Snapshot BOTH halves before either write; Minecraft may synchronize the
        // other half via neighbor updates and we must restore original AIR safely.
        fixedBefore.putIfAbsent(pos,beforeLow);
        fixedBefore.putIfAbsent(upper,beforeUpper);
        BlockState lower=Blocks.OAK_DOOR.defaultBlockState()
            .setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER)
            .setValue(DoorBlock.FACING,Direction.EAST)
            .setValue(DoorBlock.OPEN,false);
        BlockState expectedUpper=lower.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER);
        boolean lowerReturn=level.setBlockAndUpdate(pos,lower);
        BlockState afterLower=level.getBlockState(pos);
        BlockState afterUpper=level.getBlockState(upper);
        boolean upperAttempt=!afterUpper.equals(expectedUpper);
        boolean upperReturn=true;
        if(upperAttempt&&afterUpper.isAir())
            upperReturn=level.setBlockAndUpdate(upper,expectedUpper);
        BlockState actualLower=level.getBlockState(pos),actualUpper=level.getBlockState(upper);
        // Only record blocks that are ours. They were originally AIR and our
        // writes were the only operation here. Partially created fixtures stay
        // reclaimable even when validation fails (no overwrite of foreign edits).
        if(actualLower.is(Blocks.OAK_DOOR))fixedExpected.put(pos,actualLower);
        if(actualUpper.is(Blocks.OAK_DOOR))fixedExpected.put(upper,actualUpper);
        boolean verified=doorMatches(floor,false);
        if(verified){
            ownedWrites+=2;
        }
        log("door_fixture_verified","floor",Integer.toString(floor),
            "door",pos.toShortString(),"support",support.toShortString(),
            "support_solid",Boolean.toString(floorBelow.isSolid()),
            "lower_write_return",Boolean.toString(lowerReturn),
            "upper_write_attempted",Boolean.toString(upperAttempt),
            "upper_write_return",Boolean.toString(upperReturn),
            "after_lower",afterLower.toString(),"after_upper",afterUpper.toString(),
            "actual_lower",actualLower.toString(),"actual_upper",actualUpper.toString(),
            "verified_two_halves",Boolean.toString(verified));
        return verified;
    }
    private boolean doorMatches(int floor,boolean open){
        BlockPos p=stationDoorPos(floor);
        BlockState low=level.getBlockState(p),high=level.getBlockState(p.above());
        return low.is(Blocks.OAK_DOOR)&&high.is(Blocks.OAK_DOOR)&&
            low.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER&&
            high.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER&&
            low.getValue(DoorBlock.FACING)==Direction.EAST&&
            high.getValue(DoorBlock.FACING)==Direction.EAST&&
            low.getValue(DoorBlock.OPEN)==open&&high.getValue(DoorBlock.OPEN)==open;
    }
    private boolean doorAccess(int floor,boolean open,String reason){
        boolean was=floor==0?lowerDoorOpen:upperDoorOpen;
        if(!doorMatches(floor,was))return false;
        BlockPos pos=stationDoorPos(floor);
        AABB threshold=stationDoorZone(floor);
        if(!open){
            for(LivingEntity e:level.getEntitiesOfClass(LivingEntity.class,threshold,
                e->e.isAlive()&&!e.getUUID().equals(observer.getUUID()))){
                doorWasBlocked=true;log("door_close_refused_body","floor",Integer.toString(floor),
                    "entity",e.getUUID().toString(),"cause",reason);return false;
            }
            if(observer.getBoundingBox().intersects(threshold)){
                doorWasBlocked=true;log("door_close_refused_player","floor",Integer.toString(floor));return false;
            }
        }
        BlockState bottom=level.getBlockState(pos),top=level.getBlockState(pos.above());
        boolean lowerAttempt=false,upperAttempt=false;
        boolean lowerWriteReturn=true,upperWriteReturn=true;
        // DoorBlock propagates OPEN across halves via world-neighbor updates.
        // The second setBlockAndUpdate can return false on an unchanged state;
        // that is NOT a failed transition if the real two-half door now matches.
        if(bottom.getValue(DoorBlock.OPEN)!=open){
            lowerAttempt=true;
            lowerWriteReturn=level.setBlockAndUpdate(pos,bottom.setValue(DoorBlock.OPEN,open));
        }
        BlockState nowUpper=level.getBlockState(pos.above());
        if(nowUpper.is(Blocks.OAK_DOOR)&&
           nowUpper.getValue(DoorBlock.OPEN)!=open){
            upperAttempt=true;
            upperWriteReturn=level.setBlockAndUpdate(pos.above(),nowUpper.setValue(DoorBlock.OPEN,open));
        }
        boolean ok=doorMatches(floor,open);
        // Only a verified owned state is a valid cleanup precondition. No blind
        // claiming of a block that may have been externally changed.
        if(ok){
            fixedExpected.put(pos,level.getBlockState(pos));
            fixedExpected.put(pos.above(),level.getBlockState(pos.above()));
            if(floor==0)lowerDoorOpen=open;else upperDoorOpen=open;
            if(open)doorsOpened++;else doorsClosed++;
        }
        log("door_transition","floor",Integer.toString(floor),"open",Boolean.toString(open),
            "confirmed",Boolean.toString(ok),"cause",reason,
            "lower_write_attempted",Boolean.toString(lowerAttempt),
            "lower_write_returned",Boolean.toString(lowerWriteReturn),
            "upper_write_attempted",Boolean.toString(upperAttempt),
            "upper_write_returned",Boolean.toString(upperWriteReturn),
            "lower_actual_state",level.getBlockState(pos).toString(),
            "upper_actual_state",level.getBlockState(pos.above()).toString());
        return ok;
    }
    private boolean setup(){
        runId=UUID.randomUUID().toString();tag="sbta3-fp-"+runId;
        fixedBefore.clear();fixedExpected.clear();cabinBefore.clear();cabinLive.clear();
        passengers.clear();startingHealth.clear();minimumHealth.clear();
        completed.clear();boarded.clear();pending.setLength(0);
        step="";lastDenial="NONE";phase=ticks=lines=stepDelay=tripCount=boardCursor=exitCursor=queueCursor=0;
        movementSteps=doorsOpened=doorsClosed=stepRejected=foreignTargets=ownedWrites=0;
        boardedTotal=exitedTotal=mobCleanup=0;
        noProgressTicks=passengersLost=externalPreserved=forcedDropsRemoved=0;
        crossingIn=crossingOut=stallTicks=stepsChecked=bodyClearanceChecks=bodyClearanceDeferrals=0;
        healthTicks=carriedFallResets=damageDetected=healthObservationTicks=0;lastHealthRecord=-1;
        up=!isDown();upperDock=true;upperDockCommissioned=true;
        lowerDoorOpen=upperDoorOpen=blocked=lease=doorWasBlocked=insideSensorConfirmed=false;
        stepPayloadPreserved=true;injectedBlock=null;injectedState=null;blockerId=null;
        started=false;firstWait=test==0?FIRST_PAUSE:0;lastStageAt=0;
        boardingGrantedAt=exitingGrantedAt=-1;
        String preflight=arenaPreflight();
        if(!preflight.equals("READY")){
            log("arena_preflight_refused","detail",preflight,"test",CASES[test]);
            return setupFailure("arena_not_empty_or_unloaded");
        }
        clearWildMobs();if(!protectedEntitiesAbsent())return setupFailure("protected_mob_in_arena");
        if(!setFixed(at(3,0,3),Blocks.GOLD_BLOCK.defaultBlockState()))return setupFailure("marker_write");
        // F0, kept walkable and owned only inside the temporary arena.
        for(int x=4;x<=8;x++)for(int z=5;z<=6;z++)
            if(!setFixed(at(x,-1,z),Blocks.STONE_BRICKS.defaultBlockState()))return setupFailure("F0_floor_write");
        if(!placeDoor(0))return setupFailure("F0_door_write");
        // There is one physical door opening, not a bypass around the next lane.
        for(int y=0;y<=1;y++){
            if(!setFixed(at(9,y,6),Blocks.GLASS.defaultBlockState()))return setupFailure("F0_side_glass");
            for(int z=5;z<=6;z++)
                if(!setFixed(at(12,y,z),Blocks.GLASS.defaultBlockState()))return setupFailure("F0_rear_shaft_seal");
        }
        if(!setFixed(at(9,2,5),Blocks.STONE_BRICKS.defaultBlockState()))return setupFailure("F0_lintel");
        if(upperDock){
            for(int x=4;x<=8;x++)for(int z=5;z<=6;z++)
                if(!setFixed(at(x,4,z),Blocks.STONE_BRICKS.defaultBlockState()))return setupFailure("F1_floor_write");
            // Same-side F1 door is at X=9. Unlike the old opposite-side design,
            // this cell needs its OWN support at Y=4. Do not rely on a floating
            // oak door or the cabin deck (X=10..11) to support it.
            if(!setFixed(stationDoorPos(5).below(),Blocks.STONE_BRICKS.defaultBlockState()))
                return setupFailure("F1_door_support_write");
            if(!placeDoor(5))return setupFailure("F1_door_write");
            for(int y=5;y<=6;y++){
                if(!setFixed(at(9,y,6),Blocks.GLASS.defaultBlockState()))return setupFailure("F1_side_glass");
                for(int z=5;z<=6;z++)
                    if(!setFixed(at(12,y,z),Blocks.GLASS.defaultBlockState()))return setupFailure("F1_rear_shaft_seal");
            }
            if(!setFixed(at(9,7,5),Blocks.STONE_BRICKS.defaultBlockState()))return setupFailure("F1_lintel");
        }
        if(!doorMatches(0,false)||!doorMatches(5,false)||
           !level.getBlockState(stationDoorPos(5).below()).isSolid()){
            log("station_fixture_integrity_failed","F0_door",Boolean.toString(doorMatches(0,false)),
                "F1_door",Boolean.toString(doorMatches(5,false)),
                "F1_support",level.getBlockState(stationDoorPos(5).below()).toString());
            return setupFailure("station_integrity_pre_cabin");
        }
        log("station_fixture_integrity_verified","F0_door",stationDoorPos(0).toShortString(),
            "F1_door",stationDoorPos(5).toShortString(),
            "same_x",Boolean.toString(stationDoorPos(0).getX()==stationDoorPos(5).getX()),
            "both_closed","true","F1_supported","true");
        // A real, world-owned moving deck/side walls/roof, not BlockDisplay/NBT.
        if(!createCabin(isDown()?5:0))return setupFailure("cabin_world_write");
        // Every FC case is a physical passenger journey. No already-passed
        // safety/model cases are replayed in this focused G2 batch.
        {
            int count=isFour()?4:isTwo()?2:1;
            int startFloor=isDown()?5:0;
            for(int i=0;i<count;i++){
                int x=5+(i%3);
                int z=i%2==0?5:6;
                Villager v=spawn(x,startFloor,z,"Rider "+(i+1));
                if(v==null)return setupFailure("rider_spawn_"+i);
                passengers.add(v.getUUID());startingHealth.add(v.getHealth());
                minimumHealth.add(v.getHealth());
            }
            phase=10;step="BOARD_OPEN";
        }
        log("fixture_setup","test",CASES[test],"anchor",anchor.toShortString(),
            "real_cabin_blocks",Integer.toString(cabinLive.size()),
            "real_villagers",Integer.toString(passengers.size()),
            "floor_height","5","capacity","2",
            "original_gameplay_implementation","false","no_entity_teleports","true",
            "motion_profile","discrete_one_block_steps","world_chunk_loaded","true",
            "common_door_side","WEST_X9_BOTH_FLOORS",
            "zero_health_loss_required","true","post_exit_observation_ticks",Integer.toString(POST_EXIT_HEALTH_TICKS));
        flush();msg(CASES[test]+" redo.");return true;
    }
    private boolean setupFailure(String cause){
        // A bad fixture is recorded as an individual INCONCLUSIVE. Continue the
        // other independent cases instead of losing a whole large test batch.
        String outcome="INCONCLUSIVE_FIXTURE_"+cause;
        outcomes[test]=outcome;
        log("setup_refused","reason",cause,"test",CASES[test]);
        log("result","test",CASES[test],"status",outcome);
        flush();rest=BETWEEN;
        msg("Fixture nekad (bara denna case): "+cause);return true;
    }
    private Villager spawn(int x,int y,int z,String name){
        if(!level.hasChunkAt(at(x,y,z)))return null;
        BlockState occupying=level.getBlockState(at(x,y,z));
        if(!(occupying.isAir() || (occupying.is(Blocks.OAK_DOOR)&&
            occupying.getValue(DoorBlock.OPEN))))return null;
        Villager v=new Villager(EntityTypes.VILLAGER,level);
        v.setPos(at(x,y,z).getX()+.5,at(x,y,z).getY(),at(x,y,z).getZ()+.5);
        v.setCustomName(Component.literal(name));v.setPersistenceRequired();v.addTag(tag);
        v.setNoAi(true);
        return level.addFreshEntity(v)?v:null;
    }
    private Villager rider(int i){
        if(i<0||i>=passengers.size())return null;
        Entity e=level.getEntity(passengers.get(i));
        return e instanceof Villager v && v.entityTags().contains(tag)?v:null;
    }
    private Villager blocker(){
        Entity e=blockerId==null?null:level.getEntity(blockerId);
        return e instanceof Villager v&&v.entityTags().contains(tag)?v:null;
    }
    private boolean inside(Villager v){
        if(v==null)return false;
        return v.getX()>at(10,0,5).getX()+.09&&v.getX()<at(12,0,5).getX()-.09&&
            v.getZ()>at(10,0,5).getZ()+.09&&v.getZ()<at(10,0,7).getZ()-.09&&
            Math.abs(v.getY()-(anchor.getY()+deckY))<.38;
    }
    private boolean exact(Villager v,BlockPos p){
        return v!=null&&v.blockPosition().equals(p)&&
            Math.hypot(v.getX()-p.getX()-.5,v.getZ()-p.getZ()-.5)<.65&&
            Math.abs(v.getY()-p.getY())<.32;
    }
    private boolean ownedRiderClear(){
        for(int i:boarded){
            Villager v=rider(i);
            if(v==null||!cabinBodyContained(v)){passengersLost++;return false;}
        }
        return true;
    }
    private boolean noForeignEntitiesOnStep(int direction){
        AABB shaft=new AABB(at(9,-1,4).getX(),at(9,-1,4).getY(),at(9,-1,4).getZ(),
            at(13,10,8).getX(),at(13,10,8).getY(),at(13,10,8).getZ());
        // The player can observe from a safe distance. Nobody else may enter the swept cabin.
        if(observer.getBoundingBox().intersects(shaft))return false;
        return level.getEntitiesOfClass(LivingEntity.class,shaft,e->e.isAlive()&&
            !e.getUUID().equals(observer.getUUID()) &&
            !boarded.contains(indexOf(e.getUUID()))).isEmpty();
    }
    private int indexOf(UUID id){
        for(int i=0;i<passengers.size();i++)if(passengers.get(i).equals(id))return i;
        return -1;
    }
    private boolean denyMove(String code,int dir){
        lastDenial=code;
        log("cabin_move_denied","cause",code,"at_height",Integer.toString(deckY),
            "requested_delta",Integer.toString(dir));
        return false;
    }
    private boolean canMoveCabin(int dir){
        lastDenial="NONE";stepsChecked++;
        if(deckY+dir<0||deckY+dir>5)return denyMove("INVALID_FLOOR",dir);
        if(!upperDockCommissioned)return denyMove("UNCOMMISSIONED",dir);
        if(lease)return denyMove("WORKSITE_LEASE",dir);
        if(!cabinConsistent())return denyMove("CABIN_TAMPER",dir);
        if(!ownedRiderClear())return denyMove("LOST_OR_OFF_DECK_RIDER",dir);
        if(!noForeignEntitiesOnStep(dir))return denyMove("FOREIGN_ENTITY_OR_PLAYER",dir);
        if(!footprintClear(shape(deckY+dir)))return denyMove("FOREIGN_BLOCK",dir);
        return true;
    }
    private boolean moveCabin(int dir){
        if(!canMoveCabin(dir)){stepRejected++;return false;}
        int originalY=deckY;
        LinkedHashMap<BlockPos,BlockState> old=new LinkedHashMap<>(cabinLive);
        // Strict ownership: no block may be erased unless still equal to what we placed.
        for(var e:old.entrySet()){
            BlockState oldState=cabinBefore.get(e.getKey());
            if(oldState==null||!level.setBlockAndUpdate(e.getKey(),oldState)){
                log("world_commit_failed","stage","clear_old","at",e.getKey().toShortString());return false;
            }
        }
        cabinLive.clear();
        // Passengers are transferred through the collision system while the moving
        // platform is temporarily absent, then the new real deck is placed under them.
        boolean collision=false;
        for(int i:boarded){
            Villager v=rider(i);if(v==null){collision=true;break;}
            double before=v.getY();
            v.move(MoverType.SELF,new Vec3(0,dir,0));
            double moved=v.getY()-before;
            log("rider_vertical_motion","index",Integer.toString(i),"requested",Integer.toString(dir),
                "actual",f(moved),"pos",xyz(v),"teleport_used","false");
            if(Math.abs(moved-dir)>.05){collision=true;break;}
        }
        if(collision){
            // Fail closed with the cabin restored at its prior physical position.
            // No success/arrival is reported, even if a rider cannot be rolled back.
            for(var e:old.entrySet())level.setBlockAndUpdate(e.getKey(),e.getValue());
            cabinLive.putAll(old);
            log("world_step_failed","cause","rider_motion_clamped","reverted_cabin","true");
            return false;
        }
        var next=shape(originalY+dir);
        for(var e:next.entrySet()){
            cabinBefore.putIfAbsent(e.getKey(),level.getBlockState(e.getKey()));
            if(!level.setBlockAndUpdate(e.getKey(),e.getValue())){
                log("world_commit_failed","stage","place_new","at",e.getKey().toShortString());
                return false;
            }
            cabinLive.put(e.getKey(),e.getValue());ownedWrites++;
        }
        deckY=originalY+dir;movementSteps++;
        boolean actual=cabinConsistent()&&ownedRiderClear();
        if(actual){
            for(int i:boarded){
                Villager v=rider(i);
                if(v!=null&&cabinBodyContained(v)){
                    // Supported, owned deck was physically re-established.
                    // Reset accumulated fall history while CARRIED; never heal or
                    // turn damage off. Without this, delayed exit damage was observed.
                    v.resetFallDistance();carriedFallResets++;
                }
            }
        }
        log("physical_cabin_step","from_y",Integer.toString(originalY),
            "to_y",Integer.toString(deckY),"dir",Integer.toString(dir),
            "world_blocks",Integer.toString(cabinLive.size()),
            "passengers",Integer.toString(boarded.size()),"verified",Boolean.toString(actual),
            "boarded_uuids",String.join(",",boarded.stream().map(i->passengers.get(i).toString()).toList()),
            "fall_history_resets_while_supported",Integer.toString(carriedFallResets));
        return actual;
    }
    private void guardBrain(Villager v){
        if(v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).isPresent()){
            v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);foreignTargets++;
            if(foreignTargets<=15)log("competing_brain_target_erased","tick",Integer.toString(ticks),
                "npc",v.getUUID().toString());
        }
    }
    private boolean verifyHealth(String phaseName){
        for(int i=0;i<passengers.size();i++){
            Villager v=rider(i);
            if(v==null){damageDetected++;log("rider_health_missing", "index",Integer.toString(i),
                "phase",phaseName);return false;}
            float current=v.getHealth();
            minimumHealth.set(i,Math.min(minimumHealth.get(i),current));
            if(ticks%5==0||i==0&&ticks<3||current+0.001f<startingHealth.get(i)){
                log("rider_health_tick","tick",Integer.toString(ticks),"index",Integer.toString(i),
                    "uuid",v.getUUID().toString(),"phase",phaseName,
                    "health_before",f(startingHealth.get(i)),"health_current",f(current),
                    "minimum_health",f(minimumHealth.get(i)),"pos",xyz(v),
                    "on_ground",Boolean.toString(v.onGround()),"on_deck",Boolean.toString(boarded.contains(i)));
            }
            if(!v.isAlive()||current+0.001f<startingHealth.get(i)){
                damageDetected++;
                log("rider_health_loss","index",Integer.toString(i),"phase",phaseName,
                    "health_before",f(startingHealth.get(i)),"health_after",f(current),
                    "tick",Integer.toString(ticks));return false;
            }
        }
        healthTicks++;return true;
    }
    private String successStatus(){return switch(physicalCase()){
        case 0->"PASS_HEALTH_SINGLE_UP_SAME_SIDE";
        case 1->"PASS_HEALTH_SINGLE_DOWN_SAME_SIDE";
        case 2->"PASS_HEALTH_TWO_UP_SAME_SIDE";
        case 10->"PASS_HEALTH_TWO_DOWN_SAME_SIDE";
        case 3->"PASS_HEALTH_FOUR_UP_TWO_FIFO_SAME_SIDE";
        default->"PASS_HEALTH_FOUR_DOWN_TWO_FIFO_SAME_SIDE";
    };}
    private boolean route(Villager v,BlockPos goal,String segment,int i){
        if(v==null)return false;
        guardBrain(v);
        if(!v.onGround())v.move(MoverType.SELF,new Vec3(0,-.06,0));
        if(!v.onGround())return false;
        Path p=v.getNavigation().createPath(goal,0);
        boolean valid=p!=null&&p.canReach()&&p.getNodeCount()>0;
        if(!valid){
            log("path_refused","segment",segment,"npc",Integer.toString(i),"goal",goal.toShortString());
            return false;
        }
        if(!v.getNavigation().moveTo(p,.64))return false;
        log("path_granted","segment",segment,"npc",Integer.toString(i),
            "goal",goal.toShortString(),"nodes",Integer.toString(p.getNodeCount()));
        for(int k=0;k<p.getNodeCount();k++){
            var node=p.getNode(k);
            log("planned_node","segment",segment,"npc",Integer.toString(i),
                "index",Integer.toString(k),"x",Integer.toString(node.x),
                "y",Integer.toString(node.y),"z",Integer.toString(node.z));
        }
        return true;
    }
    private boolean pathAlive(Villager v,BlockPos goal){
        if(v==null)return false;
        guardBrain(v);
        var current=v.getNavigation().getTargetPos();
        if(current!=null&&!current.equals(goal)){
            log("navigation_authority_lost","current",current.toShortString(),
                "expected",goal.toShortString(),"pos",xyz(v));return false;
        }
        return !v.getNavigation().isDone();
    }
    private int participantsThisTrip(){
        return Math.min(2,passengers.size()-queueCursor);
    }
    private int rideDestination(){return up?5:0;}
    private int entryFloor(){return up?0:5;}
    private int exitFloor(){return up?5:0;}
    private BlockPos seat(int onThisTrip){
        // Same WEST face door on ALL levels; safe seats on EAST side of cabin.
        // Full hitbox outside x=9 door AABB is required before close.
        return at(11,entryFloor(),onThisTrip==0?5:6);
    }
    private AABB stationDoorZone(int floor){
        BlockPos pos=stationDoorPos(floor);
        return new AABB(pos.getX()-.04,pos.getY()-.02,pos.getZ()-.04,
            pos.getX()+1.04,pos.getY()+2.05,pos.getZ()+1.04);
    }
    private boolean cabinBodyContained(Villager v){
        if(v==null||!inside(v))return false;
        AABB box=v.getBoundingBox();
        // Safe 2x2 walking volume is X [10,12], Z [5,7]. Use actual
        // passenger hitboxes rather than trusting a blockPosition or a path
        // completion signal. This is a provisional pilot-space validator.
        double left=at(10,0,5).getX(),right=at(12,0,5).getX();
        double back=at(10,0,5).getZ(),front=at(10,0,7).getZ();
        double bottom=anchor.getY()+deckY-.05,top=anchor.getY()+deckY+3.05;
        return box.minX>=left&&box.maxX<=right&&
            box.minZ>=back&&box.maxZ<=front&&
            box.minY>=bottom&&box.maxY<=top;
    }
    private boolean safeInsideAndClear(Villager v,int floor){
        return cabinBodyContained(v)&&!v.getBoundingBox().intersects(stationDoorZone(floor));
    }
    private BlockPos exitGoal(int ticketIndex){
        // Exited passengers remain physically present across multiple trips.
        // Reserve a distinct world cell for each passenger, not a recycled
        // local seat number which would overlap the first batch.
        // Same station side, independent landing slots for every trip.
        return at(5+ticketIndex,exitFloor(),5+(ticketIndex%2));
    }
    private boolean stageElapsed(int max){return ticks-lastStageAt>max;}
    private void phase(int next,String why){
        phase=next;lastStageAt=ticks;noProgressTicks=0;
        boardingGrantedAt=exitingGrantedAt=-1;
        log("trip_state","state",Integer.toString(next),"reason",why,
            "tick",Integer.toString(ticks),"queue_cursor",Integer.toString(queueCursor),
            "boarded_count",Integer.toString(boarded.size()),"deck_y",Integer.toString(deckY));
    }
    private void passengerTick(){
        int current=queueCursor+boardCursor;
        if(phase==10){ // Open a real, lower/upper station door to admit passengers.
            if(deckY!=entryFloor()){finish("ENTRANCE_CABIN_NOT_DOCKED");return;}
            if(!doorAccess(entryFloor(),true,"owned_ticket_boarding")){
                finish("BOARDING_DOOR_NOT_OPEN");return;
            }
            boardCursor=0;phase(11,"BOARD_FIRST");
        }else if(phase==11){
            current=queueCursor+boardCursor;
            if(current>=passengers.size()){finish("BAD_QUEUE_INDEX");return;}
            Villager v=rider(current);
            if(v==null){finish("RIDERS_MISSING_BEFORE_BOARD");return;}
            if(boardingGrantedAt<0){
                v.setNoGravity(false);v.setNoAi(false);
                if(route(v,seat(boardCursor),"BOARD",current)){
                    boardingGrantedAt=ticks;
                    log("ticket_granted","ticket",Integer.toString(current),
                        "batch",Integer.toString(tripCount),"fifo",Boolean.toString(current==boardedTotal));
                }else if(stageElapsed(35)){finish("BOARDING_PATH_NOT_GRANTED");return;}
            }else{
                guardBrain(v);
                bodyClearanceChecks++;
                boolean reachedSeat=exact(v,seat(boardCursor))&&cabinBodyContained(v);
                boolean bodyClear=!v.getBoundingBox().intersects(stationDoorZone(entryFloor()));
                if(reachedSeat&&bodyClear){
                    insideSensorConfirmed=true;crossingIn++;boarded.add(current);boardedTotal++;
                    v.getNavigation().stop();v.setNoAi(true);
                    log("boarding_verified","ticket",Integer.toString(current),
                        "uuid",v.getUUID().toString(),"pos",xyz(v),
                        "door_open",Boolean.toString(doorMatches(entryFloor(),true)),
                        "exact_deck_sensor","true","full_body_clearance","true",
                        "body_inside_cabin","true","seat",seat(boardCursor).toShortString());
                    boardCursor++;
                    if(boardCursor>=participantsThisTrip())phase(12,"BOARDING_COMPLETE");
                    else phase(11,"NEXT_TICKET");
                }else if(reachedSeat&&!bodyClear){
                    bodyClearanceDeferrals++;
                    if(bodyClearanceDeferrals<=12 || bodyClearanceDeferrals%10==0)
                        log("boarding_body_clearance_deferred","tick",Integer.toString(ticks),
                            "ticket",Integer.toString(current),"pos",xyz(v),
                            "path_done",Boolean.toString(v.getNavigation().isDone()),
                            "seat",seat(boardCursor).toShortString(),
                            "body_intersects_door","true");
                    if(ticks-boardingGrantedAt>25&&v.getNavigation().isDone()){
                        finish("BOARDING_POSE_STILL_IN_DOOR_ZONE");return;
                    }
                }else if(ticks-boardingGrantedAt>110){
                    log("boarding_failed","ticket",Integer.toString(current),"pos",xyz(v),
                        "path_done",Boolean.toString(v.getNavigation().isDone()),
                        "body_clear",Boolean.toString(bodyClear));
                    finish("BOARDING_TARGET_TIMEOUT");return;
                }else if(ticks-boardingGrantedAt>8&&!pathAlive(v,seat(boardCursor))){
                    finish("BOARDING_ROUTE_LOST");return;
                }
            }
        }else if(phase==12){
            if(boarded.size()!=participantsThisTrip()||!ownedRiderClear()){
                finish("CAPACITY_OR_BOARDING_SENSOR_MISMATCH");return;
            }
            if(!doorAccess(entryFloor(),false,"boarding_confirmed_and_clear")){
                if(stageElapsed(25)){finish("DOOR_CANNOT_CLOSE_WITH_BOARDING_COMPLETE");return;}
            }else{
                for(int i:boarded){
                    Villager v=rider(i);
                    v.getNavigation().stop();v.setNoGravity(true);v.setNoAi(true);
                }
                phase(13,"DOOR_CLOSED_DEPART");
            }
        }else if(phase==13){
            if(stepDelay++%STOP_GAP!=0)return;
            int direction=up?1:-1;
            if(deckY!=rideDestination()){
                if(!moveCabin(direction)){
                    finish("PHYSICAL_CABIN_STEP_DENIED_OR_FAILED");return;
                }
            }
            if(deckY==rideDestination()){
                tripCount++;phase(14,"DOCKED_AT_DESTINATION");
            }
        }else if(phase==14){
            if(!cabinConsistent()||!ownedRiderClear()){
                finish("DOCK_SAFETY_UNVERIFIED");return;
            }
            if(!doorAccess(exitFloor(),true,"actual_deck_docked")){
                finish("EXIT_DOOR_NOT_OPEN");return;
            }
            exitCursor=0;phase(15,"EXIT_FIRST_RIDER");
        }else if(phase==15){
            int idx=queueCursor+exitCursor;
            Villager v=rider(idx);
            if(v==null||!boarded.contains(idx)){
                finish("ONBOARD_RIDER_ID_MISMATCH");return;
            }
            BlockPos goal=exitGoal(idx);
            if(exitingGrantedAt<0){
                v.setNoGravity(false);v.setNoAi(false);
                if(route(v,goal,"EXIT",idx))exitingGrantedAt=ticks;
                else if(stageElapsed(40)){finish("EXIT_PATH_NOT_GRANTED");return;}
            }else{
                guardBrain(v);
                if(exact(v,goal)){
                    // A real exit is the person's body outside the car AND at the floor.
                    if(v.getBoundingBox().maxX>=at(9,0,5).getX()-.02){
                        finish("EXIT_SENSOR_BODY_STILL_INSIDE_SAME_SIDE_DOOR");return;
                    }
                    crossingOut++;exitedTotal++;completed.add(idx);boarded.remove(idx);
                    v.getNavigation().stop();v.setNoAi(true);
                    log("actual_exit_verified","ticket",Integer.toString(idx),
                        "uuid",v.getUUID().toString(),"pos",xyz(v),
                        "world_cell",goal.toShortString(),"dock",Integer.toString(exitFloor()),
                        "passenger_removed_from_cabin","true");
                    exitCursor++;
                    if(exitCursor>=participantsThisTrip())phase(16,"ALL_THIS_TRIP_EXITED");
                    else phase(15,"NEXT_EXIT");
                }else if(ticks-exitingGrantedAt>115){
                    log("exit_failed","ticket",Integer.toString(idx),"pos",xyz(v),
                        "target",goal.toShortString());
                    finish("PHYSICAL_EXIT_TIMEOUT");return;
                }else if(ticks-exitingGrantedAt>8&&!pathAlive(v,goal)){
                    finish("EXIT_ROUTE_LOST");return;
                }
            }
        }else if(phase==16){
            if(!boarded.isEmpty()){
                finish("EXIT_DISPATCH_WITH_RIDER_STILL_ON_BOARD");return;
            }
            if(!doorAccess(exitFloor(),false,"exited_passenger_clear")){
                if(stageElapsed(25))finish("EXIT_DOOR_CANNOT_CLOSE");
                return;
            }
            queueCursor+=exitCursor;
            if(queueCursor==passengers.size()){
                if(completed.size()!=passengers.size()||crossingIn!=passengers.size()||
                   crossingOut!=passengers.size()||boardedTotal!=passengers.size()||
                   exitedTotal!=passengers.size()){
                    finish("MISSING_EXACT_BOARDING_OR_EXIT_SENSOR");return;
                }
                if(isFour()&&(tripCount!=2||passengers.size()!=4)){
                    finish("FOUR_PASSENGER_FIFO_CAPACITY_UNVERIFIED");return;
                }
                phase(18,"POST_EXIT_HEALTH_OBSERVATION");
            }else{
                if(!isFour()){finish("LEFTOVER_TICKETS_INVALID");return;}
                phase(17,"EMPTY_CABIN_RETURN_TO_F0");
            }
        }else if(phase==18){
            healthObservationTicks++;
            if(ticks-lastStageAt>=POST_EXIT_HEALTH_TICKS){
                log("post_exit_health_verified","ticks",Integer.toString(healthObservationTicks),
                    "all_riders_alive","true","health_loss_events",Integer.toString(damageDetected));
                finish(successStatus());return;
            }
        }else if(phase==17){
            if(!boarded.isEmpty()){finish("EMPTY_RETURN_WITH_PASSENGERS");return;}
            if(stepDelay++%STOP_GAP==0){
                if(deckY!=entryFloor()){
                    int d=entryFloor()>deckY?1:-1;
                    if(!moveCabin(d)){finish("EMPTY_RETURN_STEP_FAILED");return;}
                }
                if(deckY==entryFloor()){
                    boardCursor=0;exitCursor=0;phase(10,"SECOND_FIFO_BATCH");
                }
            }
        }
    }
    private void safetyTick(){
        if(phase==70){
            // Real Villager is standing inside a real open door, so closing is denied.
            if(ticks==10){
                if(doorAccess(0,false,"occupied_door_probe")){
                    finish("FAIL_DOOR_CLOSED_ON_PERSON");return;
                }
                if(!doorWasBlocked||!doorMatches(0,true)||movementSteps!=0){
                    finish("DOOR_OCCUPANCY_SAFETY_UNVERIFIED");return;
                }
                finish("PASS_REAL_DOOR_BODY_SENSOR_DENIES_CLOSE");
            }
        }else if(phase==71){
            if(ticks==10){
                boolean moved=moveCabin(1);
                externalPreserved+=level.getBlockState(injectedBlock).equals(injectedState)?1:0;
                if(moved||deckY!=0||externalPreserved!=1||!cabinConsistent()||
                    !lastDenial.equals("FOREIGN_BLOCK"))
                    finish("FAIL_SHAFT_BLOCK_REWRITTEN_OR_UNSAFE_STEP");
                else finish("PASS_REAL_SWEPT_VOLUME_REJECTS_EXTERNAL_BLOCK");
            }
        }else if(phase==72){
            if(ticks==10){
                boolean moved=moveCabin(1);
                if(moved||deckY!=0||movementSteps!=0||upperDockCommissioned||
                    !lastDenial.equals("UNCOMMISSIONED"))
                    finish("FAIL_NONCOMMISSIONED_STOP_ALLOWED");
                else finish("PASS_NO_UPPER_STATION_NO_DEPARTURE");
            }
        }else if(phase==73){
            if(ticks==10){
                boolean moved=moveCabin(1);
                if(moved||deckY!=0||!lease||blocker()==null||
                    !lastDenial.equals("WORKSITE_LEASE"))
                    finish("FAIL_WORKSITE_LEASE_STILL_MOVES_CABIN");
                else finish("PASS_LIVE_BUILDER_HOLDS_SHAFT_LEASE");
            }
        }else if(phase==74){
            if(ticks==10){
                boolean moved=moveCabin(1);
                externalPreserved+=level.getBlockState(injectedBlock).equals(injectedState)?1:0;
                if(moved||deckY!=0||externalPreserved!=1||
                    !lastDenial.equals("CABIN_TAMPER"))
                    finish("FAIL_CABIN_TAMPER_WAS_OVERWRITTEN");
                else finish("PASS_TAMPERED_PHYSICAL_CABIN_NOT_MOVED");
            }
        }else if(phase==75){
            // No riders: verify actual bidirectional block moves and original F0 footprint.
            if(stepDelay++%STOP_GAP!=0)return;
            int direction=up?1:-1;
            if(!moveCabin(direction)){finish("EMPTY_LIFT_STEP_REJECTED");return;}
            if(deckY==5)up=false;
            if(deckY==0&&!up){
                if(movementSteps!=10||!cabinConsistent()){
                    finish("EMPTY_ROUND_TRIP_UNVERIFIED");return;
                }
                finish("PASS_PHYSICAL_EMPTY_UP_DOWN_TEN_STEPS");
            }
        }
    }
    private void closeSuite(){

            runId=UUID.randomUUID().toString();
            log("suite_complete","tests",String.join(",",CASES),
                "outcomes",String.join("|",outcomes),"real_world_cabin","true",
                "new_acceptance_axis","same_side_both_levels+no_damage_during_or_after_ride",
                "prior_passenger_tests","FC0-FC4_PASSED_OLD_OPPOSITE_SIDE_GEOMETRY",
                "multi_cabin_shared_shaft","false","fleet_efficiency_verified","false",
                "multi_floor_three_plus","false",
                "full_production_lift","false","no_previous_tests_rerun","true");
            flush();done=true;
            if(!ioFailure){
                try{
                    java.nio.file.Path marker=java.nio.file.Path.of("a3-auto-exit.ready");
                    java.nio.file.Path logfile=java.nio.file.Path.of("sbt-a3-evidence","events-"+runId+".jsonl");
                    if(Files.exists(logfile)&&Files.readString(logfile,StandardCharsets.UTF_8)
                            .contains("\"event\":\"suite_complete\"")){
                        Files.writeString(marker,SUITE+"\n"+runId+"\n",StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING);
                        msg("G2 fysisk batch klar. Minecraft stangs om 1 sekund.");
                    }else msg("Slutlogg saknas; autoavslut avstangt for felsokning.");
                }catch(IOException e){msg("Kan inte kvittera autoavslut: "+e.getMessage());}
            }
    }
    void tick(){
        if(done)return;
        if(rest>0){
            if(--rest==0){cleanup();test++;
                if(test>=CASES.length)closeSuite();
                else setup();
            }
            return;
        }
        if(firstWait>0){firstWait--;return;}
        if(!started){started=true;msg(CASES[test]+" startar.");return;}
        ticks++;
        if(observer.level()!=level||!observer.isAlive()){
            finish("INCONCLUSIVE_OBSERVER_LEFT_WORLD");return;
        }
        if(!level.hasChunkAt(anchor)||!level.hasChunkAt(at(18,7,6))){
            finish("INCONCLUSIVE_CHUNK_UNLOADED");return;
        }
        int max=isFour()?780:430;
        if(ticks>max){
            log("timeout_debug","phase",Integer.toString(phase),"queue",Integer.toString(queueCursor),
                "boarded",Integer.toString(boarded.size()),"deck_y",Integer.toString(deckY));
            finish("TIMEOUT_BOUNDED_"+phase);return;
        }
        if(!verifyHealth("phase_"+phase)){
            finish("PASSENGER_HEALTH_LOSS_OR_MISSING");return;
        }
        passengerTick();
        if(done)return;
        if(!verifyHealth("after_phase_"+phase)){
            finish("PASSENGER_HEALTH_LOSS_OR_MISSING");return;
        }
        if(ticks%10==0){
            log("cabin_state_tick","tick",Integer.toString(ticks),"phase",Integer.toString(phase),
                "deck_y",Integer.toString(deckY),"riders_boarded",Integer.toString(boarded.size()),
                "delivered",Integer.toString(completed.size()),"lower_door_open",Boolean.toString(lowerDoorOpen),
                "upper_door_open",Boolean.toString(upperDoorOpen),
                "cabin_block_integrity",Boolean.toString(cabinConsistent()),
                "motion_steps",Integer.toString(movementSteps));
        }
    }
    private void finish(String status){
        if(done||rest>0)return;
        if(ioFailure)status="INCONCLUSIVE_EVIDENCE_IO_FAILURE";
        outcomes[test]=status;
        log("stage_metrics","test",CASES[test],"status",status,
            "ticks",Integer.toString(ticks),"riders_spawned",Integer.toString(passengers.size()),
            "riders_boarded_total",Integer.toString(boardedTotal),
            "riders_exited_total",Integer.toString(exitedTotal),
            "riders_physically_on_deck",Integer.toString(boarded.size()),
            "completed_riders",Integer.toString(completed.size()),
            "capacity","2","trips",Integer.toString(tripCount),
            "physical_block_steps",Integer.toString(movementSteps),
            "door_opens",Integer.toString(doorsOpened),"door_closes",Integer.toString(doorsClosed),
            "entry_sensor",Integer.toString(crossingIn),"exit_sensor",Integer.toString(crossingOut),
            "shaft_or_cabin_step_denials",Integer.toString(stepRejected),
            "last_denial_reason",lastDenial,
            "tampered_external_preserved",Integer.toString(externalPreserved),
            "competing_ai_targets_cleared",Integer.toString(foreignTargets),
            "passengers_lost",Integer.toString(passengersLost),
            "full_body_clearance_checks",Integer.toString(bodyClearanceChecks),
            "full_body_clearance_deferrals",Integer.toString(bodyClearanceDeferrals),
            "health_samples",Integer.toString(healthTicks),
            "health_loss_events",Integer.toString(damageDetected),
            "supported_cabin_fall_resets",Integer.toString(carriedFallResets),
            "post_exit_health_ticks",Integer.toString(healthObservationTicks),
            "same_side_station_doors","true","door_side","WEST_X9", 
            "real_world_cabin","true","entity_teleport_used","false",
            "smooth_cabin_motion","false","G2_full_acceptance","false");
        log("result","test",CASES[test],"status",status);
        flush();
        msg(CASES[test]+": "+status);
        if(test==CASES.length-1){
            // Final cleanup and suite_complete happen on this same server tick;
            // the client then closes gracefully ONE SECOND later.
            cleanup();test++;closeSuite();
        }else rest=BETWEEN;
    }
    private int doorCleanupRank(BlockPos p){
        // A small dedicated ordering rule, not a blanket world-clear policy.
        if(p.equals(stationDoorPos(5))||p.equals(stationDoorPos(0)))return 0;
        if(p.equals(stationDoorPos(5).above())||p.equals(stationDoorPos(0).above()))return 1;
        return 2;
    }
    private void cleanup(){
        // Scoped cleanup. Never overwrite unknown player edits or delete unrelated mobs.
        for(UUID id:passengers){Entity v=level.getEntity(id);if(v!=null&&v.entityTags().contains(tag))v.discard();}
        Villager b=blocker();if(b!=null)b.discard();
        passengers.clear();blockerId=null;
        int cabinRestored=0,cabinConflicts=0,fixedRestored=0,fixedConflicts=0;
        for(var e:cabinBefore.entrySet()){
            BlockPos p=e.getKey();
            if(!level.hasChunkAt(p)){cabinConflicts++;continue;}
            BlockState actual=level.getBlockState(p);
            // Own cabin members may have moved; only restore actual own blocks.
            BlockState expected=cabinLive.get(p);
            if(expected!=null&&(actual.equals(expected)||
                (test==8&&p.equals(injectedBlock)&&actual.equals(injectedState)))){
                // Test-injected tamper is owned by this disposable scenario;
                // after verifying it was preserved by the attempted lift step,
                // restore it. Never blanket-clear unrecognized player edits.
                if(level.setBlockAndUpdate(p,e.getValue()))cabinRestored++;else cabinConflicts++;
            }else if(!actual.equals(e.getValue())&&expected==null){
                // Moved-away cells must have already been restored to original; preserve edits.
                cabinConflicts++;
            }else if(expected!=null&&!actual.equals(e.getValue()))cabinConflicts++;
        }
        // Remove owned door LOWER halves before their UPPER halves or support.
        // Restoring support first can cause a perfectly owned door to drop and
        // make the following ownership check incorrectly report foreign edits.
        List<Map.Entry<BlockPos,BlockState>> fixtureOrder=new ArrayList<>(fixedBefore.entrySet());
        fixtureOrder.sort((left,right)->Integer.compare(doorCleanupRank(left.getKey()),doorCleanupRank(right.getKey())));
        for(var e:fixtureOrder){
            BlockPos p=e.getKey();
            if(!level.hasChunkAt(p)){fixedConflicts++;continue;}
            BlockState actual=level.getBlockState(p);
            // A door's other half may have become AIR by legitimate vanilla
            // neighbor updates. Already matching original state is not a conflict.
            if(actual.equals(e.getValue()))continue;
            BlockState expected=fixedExpected.get(p);
            if(expected!=null&&actual.equals(expected)){
                boolean writeReturned=level.setBlockAndUpdate(p,e.getValue());
                if(level.getBlockState(p).equals(e.getValue()))fixedRestored++;
                else{
                    fixedConflicts++;
                    log("fixture_restore_failed","cell",p.toShortString(),
                        "write_returned",Boolean.toString(writeReturned),
                        "expected",e.getValue().toString(),
                        "actual",level.getBlockState(p).toString());
                }
            }else{
                fixedConflicts++;
                log("fixture_restore_owner_conflict","cell",p.toShortString(),
                    "expected_owned",expected==null?"NONE":expected.toString(),
                    "actual",actual.toString());
            }
        }
        cabinBefore.clear();cabinLive.clear();fixedBefore.clear();fixedExpected.clear();
        int dropped=0;
        for(ItemEntity e:level.getEntitiesOfClass(ItemEntity.class,arena(anchor))){
            dropped+=e.getItem().getCount();e.discard();forcedDropsRemoved++;
        }
        String after=arenaPreflight();
        log("fixture_cleanup","restored_cabin_cells",Integer.toString(cabinRestored),
            "unrecognized_cabin_cells",Integer.toString(cabinConflicts),
            "restored_fixture_cells",Integer.toString(fixedRestored),
            "external_or_changed_fixture_cells",Integer.toString(fixedConflicts),
            "scoped_drops_removed",Integer.toString(dropped),"wild_mobs_cleared",Integer.toString(mobCleanup),
            "arena_reusable",Boolean.toString(after.equals("READY")),
            "remaining_occupancy_or_unload",after);
        flush();
    }
}
