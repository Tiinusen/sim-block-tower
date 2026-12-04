package com.simblocktower.a3;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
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

/** D1 disposable FS0-FS8: native scaffold -> permanent floor handoff, safe progressive retire.
 * Collision-aware bounded movement in THIS lab is NOT a production NPC Movement Controller.
 */
final class A3FloorTakeoverSuite {
    static final String SUITE="A3_FS0_FS8_FLOOR_TAKEOVER";
    private static final String[] NAMES={
        "FS0_floor_first_no_scaffold",
        "FS1_one_builder_return_converts_support_to_floor",
        "FS2_two_builders_shared_scaffold_to_floor",
        "FS3_four_builders_shared_scaffold_to_floor",
        "FS4_abort_midspan_gradual_scaffold_retire",
        "FS5_external_floor_edit_preserved",
        "FS6_body_occupancy_blocks_retirement",
        "FS7_64_sections_256_leases_floor_takeover_stress",
        "FS8_opposite_directions_heading_speed_and_retire"};
    private static final int REST=20, FIRST_PAUSE=100;
    // Tick budgets by case: single 14s, 2/abort 17s, four/reverse 20s.
    // Previously 1450 ticks (over 70s) hid a lifecycle guard defect.
    private int deadline(){return test==3||test==8?400:test==2?340:test==4?300:280;}
    private static final double SPEED=.18;
    private final ServerLevel level;
    private final ServerPlayer observer;
    private final BlockPos anchor;
    private final LinkedHashMap<BlockPos,BlockState> fixture=new LinkedHashMap<>();
    private final LinkedHashMap<BlockPos,Cell> cells=new LinkedHashMap<>();
    private final ArrayList<UUID> workers=new ArrayList<>();
    private final String[] results=new String[NAMES.length];
    private static final int[] OPEN_RETESTS={1,2,3,4,8};
    private boolean targetedOnly;
    private final StringBuilder pending=new StringBuilder();
    private String runId,tag;
    private int test,phase,rest,ticks,pause,lines,created,removed,floors,release,claims;
    private int deferredBody,deferredLease,skippedForeign,forcedClean,travelTicks,backwardTicks;
    private int startedTrips,completedTrips,stepUpdates,mobRemoved,externalChanges,headingGood;
    private int stressIndex,stressPhase,gradualRemovals,retiredDuringReturn;
    private int lastProgressTick, diagnosticSnapshots, movementStalls;
    private double speedMax,speedMin=1,headingErrorMax,observedSpeed;
    private boolean done, ioFailure, abort, displayStarted, firstCross, prepared, externalPreserved;
    private boolean[] headed=new boolean[4],returned=new boolean[4],releaseLogged=new boolean[4];
    private static final class Cell {
        final BlockPos at;
        final LinkedHashSet<Integer> holders=new LinkedHashSet<>();
        boolean scaffold, floor, external;
        Cell(BlockPos at){this.at=at;}
    }
    private A3FloorTakeoverSuite(ServerPlayer player,BlockPos a,boolean targeted){
        observer=player;level=player.level();anchor=a;targetedOnly=targeted;
        Arrays.fill(results,"NOT_RUN_ALREADY_VERIFIED_OR_SKIPPED");
        if(targetedOnly)test=OPEN_RETESTS[0];
    }
    static A3FloorTakeoverSuite start(ServerPlayer player){return start(player,false);}
    static A3FloorTakeoverSuite startFocused(ServerPlayer player){return start(player,true);}
    private static A3FloorTakeoverSuite start(ServerPlayer player,boolean targeted){
        ServerLevel l=player.level();
        String gen=l.getChunkSource().getGenerator().getClass().getSimpleName();
        if(!gen.toLowerCase(Locale.ROOT).contains("flat")){
            player.sendSystemMessage(Component.literal("A3 FS: Enbart separat Superflat-testvarld tillats."));return null;
        }
        BlockPos base=player.blockPosition();
        for(int[] off:new int[][]{{12,10},{38,10},{-38,10},{12,-38},{38,-38},{-38,-38},{12,38}}){
            BlockPos probe=base.offset(off[0],0,off[1]);
            if(!l.hasChunkAt(probe))continue;
            BlockPos a=l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,probe);
            if(!free(l,a,player))continue;
            A3FloorTakeoverSuite s=new A3FloorTakeoverSuite(player,a,targeted);
            s.pruneWildMobs();
            if(!s.noProtectedMobs())continue;
            return s.setup()?s:null;
        }
        player.sendSystemMessage(Component.literal("A3 FS: Ingen ren laddad yta; inga tester startades."));
        return null;
    }
    boolean finished(){return done;}
    String[] focusedOutcomes(){
        String[] a=new String[OPEN_RETESTS.length];
        for(int i=0;i<a.length;i++)a[i]=NAMES[OPEN_RETESTS[i]]+":"+results[OPEN_RETESTS[i]];
        return a;
    }
    private BlockPos at(int x,int y,int z){return anchor.offset(x,y,z);}
    private static AABB area(BlockPos a){return new AABB(a.getX()+1,a.getY()-2,a.getZ()+2,a.getX()+21,a.getY()+8,a.getZ()+10);}
    private static boolean free(ServerLevel l,BlockPos a,ServerPlayer p){
        for(int x=2;x<=19;x++)for(int z=3;z<=9;z++){
            BlockPos q=a.offset(x,0,z);
            if(!l.hasChunkAt(q)||!l.getBlockState(q.below()).isSolid())return false;
            for(int y=0;y<=7;y++)if(!l.getBlockState(q.above(y)).isAir())return false;
        }
        return true;
    }
    private boolean noProtectedMobs(){
        return level.getEntitiesOfClass(LivingEntity.class,area(anchor),e->e.isAlive()&&
            !e.getUUID().equals(observer.getUUID())&&
            (tag==null||!e.entityTags().contains(tag))).isEmpty();
    }
    private void pruneWildMobs(){
        for(LivingEntity entity:level.getEntitiesOfClass(LivingEntity.class,area(anchor))){
            if(entity.getUUID().equals(observer.getUUID()) ||
                (tag!=null&&entity.entityTags().contains(tag)))continue;
            boolean wild=entity.getCustomName()==null&&entity instanceof Mob&&(
                entity.getType()==EntityTypes.SHEEP||entity.getType()==EntityTypes.PIG||
                entity.getType()==EntityTypes.COW||entity.getType()==EntityTypes.CHICKEN||
                entity.getType()==EntityTypes.ZOMBIE||entity.getType()==EntityTypes.SKELETON||
                entity.getType()==EntityTypes.CREEPER||entity.getType()==EntityTypes.SPIDER||
                entity.getType()==EntityTypes.SLIME);
            if(wild){entity.discard();mobRemoved++;}
        }
    }
    private void msg(String s){observer.sendSystemMessage(Component.literal("A3 FS: "+s));}
    private static String n(double v){return String.format(Locale.ROOT,"%.3f",v);}
    private static String xyz(Entity e){return n(e.getX())+","+n(e.getY())+","+n(e.getZ());}
    private void log(String kind,String...pairs){
        StringBuilder line=new StringBuilder("{\"schema\":15,\"suite\":\""+SUITE+"\",\"run_id\":\""+runId+"\",\"event\":\""+kind+"\",\"time\":\""+Instant.now()+"\"");
        for(int i=0;i+1<pairs.length;i+=2)line.append(",\"").append(pairs[i]).append("\":\"")
            .append(pairs[i+1].replace("\\","\\\\").replace("\"","\\\"")).append('"');
        pending.append(line).append("}\n");lines++;
        if(lines>=110||kind.equals("result")||kind.equals("suite_complete"))flush();
    }
    private void flush(){
        if(lines==0)return;
        try{
            java.nio.file.Path folder=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(folder);
            Files.writeString(folder.resolve("events-"+runId+".jsonl"),pending.toString(),StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);pending.setLength(0);lines=0;
        }catch(IOException ex){ioFailure=true;msg("Loggfel: "+ex.getMessage());}
    }
    private int participants(){return test==3?4:test==2||test==8?2:1;}
    private boolean setup(){
        runId=UUID.randomUUID().toString();tag="sbta3-fs-"+runId;
        fixture.clear();cells.clear();workers.clear();pending.setLength(0);
        phase=ticks=pause=lines=created=removed=floors=release=claims=0;
        deferredBody=deferredLease=skippedForeign=forcedClean=travelTicks=backwardTicks=0;
        startedTrips=completedTrips=stepUpdates=mobRemoved=externalChanges=headingGood=0;
        stressIndex=stressPhase=gradualRemovals=retiredDuringReturn=0;
        lastProgressTick=diagnosticSnapshots=movementStalls=0;
        speedMax=observedSpeed=headingErrorMax=0;speedMin=1;
        abort=displayStarted=firstCross=prepared=externalPreserved=false;
        Arrays.fill(headed,false);Arrays.fill(returned,false);Arrays.fill(releaseLogged,false);
        if(!free(level,anchor,observer))return setupFail("fixture_modified");
        pruneWildMobs();
        if(!noProtectedMobs())return setupFail("protected_entity_in_test_arena");
        fixture.put(at(2,0,2),Blocks.GOLD_BLOCK.defaultBlockState());
        if(test!=5&&test!=6&&test!=7){
            for(int x=2;x<=7;x++)for(int z=4;z<=6;z++)fixture.put(at(x,2,z),Blocks.STONE_BRICKS.defaultBlockState());
            for(int x=13;x<=18;x++)for(int z=4;z<=6;z++)fixture.put(at(x,2,z),Blocks.STONE_BRICKS.defaultBlockState());
            for(int x=2;x<=18;x++)for(int y=2;y<=4;y++)fixture.put(at(x,y,7),Blocks.GLASS.defaultBlockState());
        }
        for(var entry:fixture.entrySet()){
            if(!level.getBlockState(entry.getKey()).isAir())return setupFail("fixture_nonempty");
        }
        for(var entry:fixture.entrySet())if(!level.setBlockAndUpdate(entry.getKey(),entry.getValue()))
            return setupFail("fixture_block_write_failed");
        if(test!=0&&test!=7){
            for(int i=0;i<participants();i++){
                Villager v=new Villager(EntityTypes.VILLAGER,level);
                int x=test==6?8:(test==5?7:(test==8&&i==1?16:6-i));
                v.setPos(at(x,3,5).getX()+.5,at(x,3,5).getY(),at(x,3,5).getZ()+.5);
                v.setNoAi(true);v.setNoGravity(true);v.setPersistenceRequired();
                v.setCustomName(Component.literal("A3 FS Builder "+i));v.addTag(tag);
                if(!level.addFreshEntity(v))return setupFail("npc_spawn_failed");
                workers.add(v.getUUID());
            }
        }
        log("fixture_setup","test",NAMES[test],"builders",Integer.toString(workers.size()),
            "scaffold_prebuilt","false","permanent_floor_is_native_block","true",
            "real_lift_verified","false");
        flush();msg(NAMES[test]+" redo.");return true;
    }
    private boolean setupFail(String reason){log("setup_refused","reason",reason);cleanup();flush();done=true;msg(reason);return false;}
    private Villager worker(int i){
        if(i<0||i>=workers.size())return null;
        Entity e=level.getEntity(workers.get(i));
        return e instanceof Villager v&&v.entityTags().contains(tag)?v:null;
    }
    private Cell get(int x,int z){return cells.computeIfAbsent(at(x,2,z),Cell::new);}
    private boolean reserve(int actor,Cell c){
        if(c.floor)return true; // permanent floor subsumes a temporary scaffold lease
        if(!c.holders.add(actor))return true;
        claims++;return true;
    }
    private boolean scaffoldNear(int actor,Cell c,Villager v){
        if(c.floor)return level.getBlockState(c.at).is(Blocks.STONE_BRICKS);
        if(!c.holders.contains(actor))return false;
        if(c.scaffold)return level.getBlockState(c.at).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get());
        double dst=Math.hypot(v.getX()-c.at.getX()-.5,v.getZ()-c.at.getZ()-.5);
        if(dst>1.60||!level.getBlockState(c.at).isAir())return false;
        BlockState scaffold=A3NativeScaffoldBlocks.TEST_SCAFFOLD.get().defaultBlockState();
        if(!level.setBlockAndUpdate(c.at,scaffold))return false;
        if(!scaffold.getCollisionShape(level,c.at).isEmpty())return false;
        c.scaffold=true;created++;lastProgressTick=ticks;
        log("scaffold_just_in_time","tick",Integer.toString(ticks),"actor",Integer.toString(actor),
            "cell",c.at.toShortString(),"approach_distance",n(dst));return true;
    }
    private boolean occupied(Cell c){
        AABB bodyVolume=new AABB(c.at.getX()-.02,c.at.getY()+.92,c.at.getZ()-.02,
            c.at.getX()+1.02,c.at.getY()+2.80,c.at.getZ()+1.02);
        for(int i=0;i<workers.size();i++){
            Villager v=worker(i);if(v!=null&&v.getBoundingBox().intersects(bodyVolume))return true;
        }
        return observer.getBoundingBox().intersects(bodyVolume);
    }
    private boolean turnover(Cell c,boolean floor){
        if(!c.holders.isEmpty()){deferredLease++;return false;}
        if(occupied(c)){deferredBody++;return false;}
        if(!level.hasChunkAt(c.at))return false;
        if(!c.scaffold)return false;
        if(!level.getBlockState(c.at).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get())){
            skippedForeign++;return false;
        }
        if(!level.setBlockAndUpdate(c.at,floor?Blocks.STONE_BRICKS.defaultBlockState():Blocks.AIR.defaultBlockState()))return false;
        removed++;gradualRemovals++;lastProgressTick=ticks;
        if(floor){c.floor=true;floors++;}c.scaffold=false;
        log(floor?"scaffold_replaced_by_permanent_floor":"scaffold_retired_behind_last_builder",
            "tick",Integer.toString(ticks),"cell",c.at.toShortString(),"remaining_temp",Integer.toString(created-removed),
            "active_users","0","body_clear","true");return true;
    }
    private boolean move(Villager v,double targetX,double speed,int actor,String leg){
        double d=targetX-v.getX();
        if(Math.abs(d)<.075)return true;
        double step=Math.copySign(Math.min(speed,Math.abs(d)),d);
        float yaw=step>=0?-90f:90f;
        v.setYRot(yaw);v.setYHeadRot(yaw);v.setYBodyRot(yaw);
        Vec3 before=v.position();v.move(MoverType.SELF,new Vec3(step,0,0));
        double moved=v.position().distanceTo(before);
        if(moved<.01){
            movementStalls++;
            if(movementStalls==1||movementStalls%20==0){
                log("worker_move_no_progress","tick",Integer.toString(ticks),
                    "actor",Integer.toString(actor),"leg",leg,
                    "target_world_x",n(targetX),"actual_world_x",n(v.getX()),
                    "no_progress_ticks",Integer.toString(movementStalls));
            }
            return false;
        }
        movementStalls=0;lastProgressTick=ticks;
        speedMax=Math.max(speedMax,moved);speedMin=Math.min(speedMin,moved);observedSpeed+=moved;
        float angle=Math.abs(net.minecraft.util.Mth.wrapDegrees(v.getYRot()-yaw));
        headingErrorMax=Math.max(headingErrorMax,angle);if(angle<8)headingGood++;
        travelTicks++;if(step<0)backwardTicks++;
        if(travelTicks%8==0)log("worker_movement_trace","tick",Integer.toString(ticks),
            "actor",Integer.toString(actor),"leg",leg,"pos",xyz(v),"yaw",n(v.getYRot()),
            "expected_yaw",n(yaw),"speed_blocks_per_tick",n(moved));
        return false;
    }
    private boolean safeGround(Villager v,double x){return v!=null&&Math.abs(v.getX()-x)<.15&&
        Math.abs(v.getY()-(anchor.getY()+3))<.2;}
    void tick(){
        if(done)return;
        if(rest>0){
            if(--rest==0){cleanup();
                if(targetedOnly){
                    int next=-1;
                    for(int i=0;i<OPEN_RETESTS.length;i++)
                        if(OPEN_RETESTS[i]==test&&i+1<OPEN_RETESTS.length){next=OPEN_RETESTS[i+1];break;}
                    if(next<0){
                        done=true;
                        msg("A3 FS G1 retest klar. G2-kontraktproven fortsatter automatiskt.");
                    }else{test=next;setup();}
                }else{
                    test++;
                    if(test>=NAMES.length){
                        runId=UUID.randomUUID().toString();
                        log("suite_complete","tests",String.join(",",NAMES),"outcomes",String.join(",",results),
                            "older_tests_repeated","false","real_lift_verified","false");flush();done=true;
                        armExit();msg("A3 FLOOR_TAKEOVER KLAR. Automatisk stangning om 10 sekunder.");
                    }else setup();
                }
            }return;
        }
        if(pause++<((targetedOnly&&test==OPEN_RETESTS[0])||test==0?FIRST_PAUSE:0))return;
        ticks++;
        if(observer.level()!=level||!observer.isAlive()){finish("INCONCLUSIVE_OBSERVER_LEFT");return;}
        if(!level.hasChunkAt(anchor)){finish("INCONCLUSIVE_CHUNK_LOST");return;}
        if(ticks>deadline()){
            logRetirementDiagnostic("CASE_DEADLINE",-1);
            finish("TIMEOUT_CASE_BUDGET_"+deadline());return;
        }
        pruneWildMobs();
        if(!noProtectedMobs()){finish("INCONCLUSIVE_PROTECTED_ENTITY_ENTERED");return;}
        // Each case validates a DISTINCT constraint; don't silently turn a fixture failure into PASS.
        if(test==0){
            if(ticks<=5){Cell c=get(7+ticks,5);
                if(!level.getBlockState(c.at).isAir()){finish("CELL_PREOCCUPIED");return;}
                if(!level.setBlockAndUpdate(c.at,Blocks.STONE_BRICKS.defaultBlockState())){finish("FLOOR_WRITE_FAILED");return;}
                c.floor=true;floors++;log("permanent_floor_built_directly","cell",c.at.toShortString(),
                    "temporary_scaffold_present","false");
            }else finish(created==0&&floors==5?"PASS_FLOOR_FIRST_FIVE_SECTIONS_NO_SCAFFOLD":"FLOOR_FIRST_FAILED");
        }else if(test==5){
            Cell c=get(8,5);
            if(ticks==1){reserve(0,c);
                if(!level.setBlockAndUpdate(c.at,Blocks.STONE_BRICKS.defaultBlockState())){finish("EXTERNAL_WRITE_FAILED");return;}
                c.external=true;externalChanges++;
            }else if(ticks==2){
                boolean denied=!scaffoldNear(0,c,worker(0));
                skippedForeign+=denied?1:0;
                externalPreserved=denied&&level.getBlockState(c.at).is(Blocks.STONE_BRICKS);
                finish(externalPreserved?"PASS_EXTERNAL_PERMANENT_FLOOR_PRESERVED":"FOREIGN_FLOOR_OVERWRITTEN");
            }
        }else if(test==7){runStress();}
        else if(test==6){runBody();}
        else {runTravel();}
    }
    private void reserveBridge(){
        for(int x=8;x<=12;x++){
            Cell c=get(x,5);
            for(int actor=0;actor<participants();actor++)reserve(actor,c);
        }
        prepared=true;log("route_reserved_without_world_scaffold","claims",Integer.toString(claims),
            "physical_scaffolds","0");
    }
    private void runTravel(){
        if(!prepared)reserveBridge();
        if(phase==0){
            phase=1;msg(NAMES[test]+" startar.");return;
        }
        int n=participants();
        for(int i=0;i<n;i++){
            Villager v=worker(i);if(v==null){finish("WORKER_MISSING");return;}
            int startX=(test==8&&i==1)?16:6-i;
            double home=at(startX,3,5).getX()+.5;
            double far=at(test==8&&i==1?6:14,3,5).getX()+.5;
            boolean goingEast=far>home;
            if(!headed[i]){
                if(test==8&&i==1&&!returned[0])continue; // opposing trips are staggered to avoid same-cell NPC collision
                if(test==4&&v.getX()>=at(10,3,5).getX()+.5&&!abort){
                    abort=true;headed[i]=true;
                    log("midspan_abort","tick",Integer.toString(ticks),"pos",xyz(v),
                        "future_scaffold_retained","true");continue;
                }
                if(ticks<15+i*14)continue; // stagger physically present builders
                int next=(int)Math.floor(v.getX()+(goingEast?.55:-.55))-anchor.getX();
                if(next>=8&&next<=12){
                    Cell c=get(next,5);
                    if(!scaffoldNear(i,c,v) && !c.floor){finish("NEARBY_SCAFFOLD_DEPLOY_FAILED");return;}
                }
                if(move(v,far,SPEED,i,"OUTBOUND")){headed[i]=true;startedTrips++;}
            }else if(!returned[i]){
                if(ticks<75+i*14)continue;
                // Abort probe switches to retreat while on the bridge, not at the far bank.
                if(test==4&&i==0&&!abort){abort=true;log("midspan_abort","tick",Integer.toString(ticks));}
                if(move(v,home,SPEED,i,"RETURN")){returned[i]=true;completedTrips++;}
            }
        }
        // One retired/replaced cell PER tick, only when every holder has passed it
        // on the way home, with no one inside the cell's safety volume.
        if(ticks>35){
            for(int x=12;x>=8;x--){
                Cell c=get(x,5);
                if(!c.scaffold)continue;
                boolean allReturnedPast=true;
                for(int i=0;i<n;i++){
                    Villager v=worker(i);
                    if(v==null){finish("WORKER_LOST_DURING_RETURN");return;}
                    boolean returningToLeft=!(test==8&&i==1);
                    // This MUST be the real block X, not local fixture x (8..12).
                    // v.getX() is a WORLD coordinate. v31 used x-.20/x+1.20,
                    // so the guard never cleared outside the origin region.
                    double cellWorldX=c.at.getX();
                    boolean past=headed[i] && (returningToLeft
                        ? v.getX()<cellWorldX-.20
                        : v.getX()>cellWorldX+1.20);
                    if(!past){allReturnedPast=false;break;}
                }
                if(allReturnedPast){c.holders.clear();
                    boolean makeFloor=test!=4&&test!=8;
                    if(turnover(c,makeFloor))retiredDuringReturn++;
                    break;
                }
            }
        }
        if(ticks%40==0&&created>removed&&diagnosticSnapshots<12){
            logRetirementDiagnostic("PERIODIC",-1);diagnosticSnapshots++;
        }
        if(ticks>=145&&created>removed&&ticks-lastProgressTick>50){
            // Bounded, explicit failure rather than another 70-second silent TIMEOUT.
            logRetirementDiagnostic("NO_PROGRESS_50_TICKS",-1);
            finish("STALL_NO_MOVEMENT_OR_RETIREMENT_50_TICKS");return;
        }
        if(completedTrips==n){
            log("physical_floor_handoff_audit","test",NAMES[test],
                "scaffold_created",Integer.toString(created),"scaffold_removed",Integer.toString(removed),
                "permanent_floor_written",Integer.toString(floors),
                "retired_on_return",Integer.toString(retiredDuringReturn));
            int count=0;for(Cell c:cells.values())if(c.scaffold)count++;
            if(count>0)return;
            boolean allSafe=true;
            for(int i=0;i<n;i++){
                int startX=test==8&&i==1?16:6-i;
                allSafe &=safeGround(worker(i),at(startX,3,5).getX()+.5);
            }
            String result=allSafe && created==5 && removed==5 && retiredDuringReturn>0 &&
                (test==4||test==8?floors==0:floors==5)&&headingGood>10&&speedMax<=SPEED+.03
                ? (test==1?"PASS_ONE_BUILDER_PROGRESSIVE_FLOOR_TAKEOVER":
                   test==2?"PASS_TWO_BUILDERS_SHARED_FLOOR_TAKEOVER":
                   test==3?"PASS_FOUR_BUILDERS_SHARED_FLOOR_TAKEOVER":
                   test==4?"PASS_ABORT_PROGRESSIVE_RETIRE":
                   "PASS_OPPOSITE_DIRECTIONS_HEADING_SPEED")
                :"FLOOR_HANDOFF_VISUAL_OR_SAFETY_UNVERIFIED";
            finish(result);
        }
    }
    private void logRetirementDiagnostic(String reason,int candidateLocalX){
        StringBuilder builders=new StringBuilder();
        for(int i=0;i<participants();i++){
            if(i>0)builders.append(";");
            Villager v=worker(i);
            builders.append(i).append(":").append(v==null?"MISSING":n(v.getX()))
                .append(":out=").append(headed[i]).append(":returned=").append(returned[i]);
        }
        StringBuilder live=new StringBuilder();
        for(int x=8;x<=12;x++){
            Cell c=get(x,5);
            if(x>8)live.append(";");
            live.append(x).append("@").append(c.at.getX())
                .append(":").append(c.scaffold?"S":c.floor?"F":"AIR")
                .append(":holders=").append(c.holders.size());
        }
        log("scaffold_retirement_diagnostic","tick",Integer.toString(ticks),
            "reason",reason,"candidate_local_x",Integer.toString(candidateLocalX),
            "anchor_world_x",Integer.toString(anchor.getX()),
            "builders_world_x_and_state",builders.toString(),
            "cells_local_and_world_x",live.toString(),
            "trips_finished",Integer.toString(completedTrips),
            "created",Integer.toString(created),"removed",Integer.toString(removed),
            "last_progress_tick",Integer.toString(lastProgressTick));
    }
    private void runBody(){
        Villager v=worker(0);if(v==null){finish("MISSING_OCCUPANT");return;}
        Cell c=get(8,5);
        if(ticks==1){reserve(0,c);if(!scaffoldNear(0,c,v)){finish("BODY_SETUP_FAILED");return;}}
        if(ticks==2){c.holders.clear();if(!turnover(c,false))deferredBody++;else{finish("BODY_PROTECTION_FAILED");return;}}
        if(ticks>2&&ticks<20){move(v,at(10,3,5).getX()+.5,SPEED,0,"LEAVE_SECTION");}
        if(ticks>=20){
            if(occupied(c)){finish("OCCUPANT_NOT_CLEAR");return;}
            if(!turnover(c,false)){finish("UNABLE_TO_RETIRE_AFTER_OCCUPANCY");return;}
            finish(deferredBody>0&&removed==1?"PASS_BODY_PRESENCE_PROTECTS_REMOVAL":"BODY_GUARD_NOT_VERIFIED");
        }
    }
    private void runStress(){
        if(stressIndex<64){
            int x=3+stressIndex%8,z=2+stressIndex/8;
            Cell c=get(x,z);for(int i=0;i<4;i++)reserve(i,c);
            if(!level.getBlockState(c.at).isAir()){finish("STRESS_OCCUPIED_CELL");return;}
            if(!level.setBlockAndUpdate(c.at,A3NativeScaffoldBlocks.TEST_SCAFFOLD.get().defaultBlockState())){finish("STRESS_WRITE_FAILED");return;}
            c.scaffold=true;created++;stressIndex++;
        }else if(stressPhase++<64){
            Cell c=new ArrayList<>(cells.values()).get(stressPhase-1);c.holders.clear();
            if(!turnover(c,true)){finish("STRESS_FLOOR_CONVERSION_FAILED");return;}
        }else finish(created==64&&removed==64&&floors==64&&claims==256?
            "PASS_STRESS_64_SCAFFOLD_TO_FLOOR_256_CLAIMS":"STRESS_METRICS_MISMATCH");
    }
    private void finish(String status){
        if(rest>0||done)return;
        if(ioFailure)status="INCONCLUSIVE_EVIDENCE_IO";
        results[test]=status;
        log("stage_metrics","test",NAMES[test],"status",status,"ticks",Integer.toString(ticks),
            "builders",Integer.toString(workers.size()),"native_scaffolds_created",Integer.toString(created),
            "native_scaffolds_removed",Integer.toString(removed),"permanent_floors_written",Integer.toString(floors),
            "retired_during_return",Integer.toString(retiredDuringReturn),
            "deadline_ticks",Integer.toString(deadline()),
            "last_progress_tick",Integer.toString(lastProgressTick),
            "world_anchor_x",Integer.toString(anchor.getX()),
            "detected_stall_ticks",Integer.toString(movementStalls),
            "max_speed_blocks_per_tick",n(speedMax),"mean_motion_speed",n(travelTicks==0?0:observedSpeed/travelTicks),
            "max_heading_error_degrees",n(headingErrorMax),"heading_valid_ticks",Integer.toString(headingGood),
            "body_removal_denials",Integer.toString(deferredBody),"lease_denials",Integer.toString(deferredLease),
            "foreign_blocks_preserved",Integer.toString(skippedForeign),"wild_mobs_removed",Integer.toString(mobRemoved),
            "active_claims",Integer.toString(claims),
            "safe_return",Boolean.toString(completedTrips==participants()),
            "production_lift_verified","false");
        log("result","test",NAMES[test],"status",status,
            "scope","D1_floor_takeover_and_progressive_scaffold_retirement_not_final_lift_integration");
        flush();msg(NAMES[test]+": "+status);
        rest=test==NAMES.length-1?1:REST;
    }
    private void cleanup(){
        for(int i=0;i<workers.size();i++){Villager v=worker(i);if(v!=null)v.discard();}workers.clear();
        int worldRemoved=0,foreign=0;
        for(Cell c:cells.values()){
            if(!level.hasChunkAt(c.at)){foreign++;continue;}
            BlockState state=level.getBlockState(c.at);
            if(c.external){
                // This foreign-looking block was deliberately created by this fixture.
                // Assert preservation BEFORE cleanup; then reclaim only this test-owned edit.
                if(state.is(Blocks.STONE_BRICKS)){
                    externalPreserved=true;
                    if(level.setBlockAndUpdate(c.at,Blocks.AIR.defaultBlockState()))worldRemoved++;
                }else foreign++;
                continue;
            }
            if((c.scaffold&&state.is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get()))||
                (c.floor&&state.is(Blocks.STONE_BRICKS))){
                if(level.setBlockAndUpdate(c.at,Blocks.AIR.defaultBlockState()))worldRemoved++;
            }else if(!state.isAir())foreign++;
        }
        cells.clear();
        for(var entry:fixture.entrySet())if(level.hasChunkAt(entry.getKey())&&
                level.getBlockState(entry.getKey()).equals(entry.getValue()))
            level.setBlockAndUpdate(entry.getKey(),Blocks.AIR.defaultBlockState());
        fixture.clear();
        int dropsBefore=0;for(ItemEntity item:level.getEntitiesOfClass(ItemEntity.class,area(anchor))){
            dropsBefore+=item.getItem().getCount();item.discard();
        }
        int invBefore=0;for(int i=0;i<observer.getInventory().getContainerSize();i++)
            invBefore+=observer.getInventory().getItem(i).getCount();
        observer.getInventory().clearContent();observer.containerMenu.setCarried(ItemStack.EMPTY);
        log("fixture_cleanup","own_blocks_removed",Integer.toString(worldRemoved),
            "foreign_blocks_untouched",Integer.toString(foreign),"dropped_items_before",Integer.toString(dropsBefore),
            "dropped_items_after",Integer.toString(level.getEntitiesOfClass(ItemEntity.class,area(anchor)).size()),
            "inventory_before",Integer.toString(invBefore),"inventory_after","0");flush();
    }
    private void armExit(){
        if(ioFailure)return;
        try{
            java.nio.file.Path path=java.nio.file.Path.of("sbt-a3-evidence","events-"+runId+".jsonl");
            if(Files.exists(path)&&Files.readString(path,StandardCharsets.UTF_8)
                    .contains("\"event\":\"suite_complete\"")){
                Files.writeString(java.nio.file.Path.of("a3-auto-exit.ready"),SUITE+"\n"+runId+"\n",
                    StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING);
            }
        }catch(IOException e){msg("Auto-stangning nekad: "+e.getMessage());}
    }
}
