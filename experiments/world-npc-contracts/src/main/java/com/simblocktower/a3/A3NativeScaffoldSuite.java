package com.simblocktower.a3;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.item.ItemEntity;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * D1 grid-aligned registered WORLD BLOCK scaffold experiment.
 * Physical block state in the world, deliberately noCollision; the worker uses
 * a bounded support-owned Entity.move adapter rather than claiming vanilla walks
 * on non-solid scaffolds. No teleport, no global mob cleanup, no real lift.
 * This test class is throwaway experimental evidence, not production design.
 */
final class A3NativeScaffoldSuite {
    private static final int PAUSE=100, REST=38, TIMEOUT=310;
    private static final String SUITE="A3_NB0_NB8_NATIVE_SCAFFOLD";
    private static final String[] TESTS={
        "NB0_real_block_grid_and_glass_refusal",
        "NB1_native_blocks_vertical_ascent_and_return",
        "NB2_native_blocks_downward_extension",
        "NB3_native_blocks_floorless_bridge_work_and_return",
        "NB4_native_blocks_midspan_abort_and_return",
        "NB5_atomic_partial_extension_refusal_and_rollback",
        "NB6_external_world_edit_ownership_preservation",
        "NB7_64_segment_two_level_batch_lifecycle",
        "NB8_missing_world_support_denied_before_bridge_abort"};
    private final ServerPlayer observer;
    private final ServerLevel level;
    private final BlockPos anchor;
    private final LinkedHashMap<BlockPos,BlockState> owned=new LinkedHashMap<>();
    private final ArrayList<BlockPos> supportNodes=new ArrayList<>();
    private final ArrayList<BlockPos> nativeExpected=new ArrayList<>();
    private final String[] outcomes=new String[TESTS.length];
    private final StringBuilder pending=new StringBuilder();
    private String runId,tag;
    private UUID workerId;
    private int test,stage,pause,rest,tick,lines,segmentIndex,stepTicks,created,removed,refused,visited,verticalUp,verticalDown,bridgeTicks,placed,forcedCleanup;
    private int foreignMobs,actualCollision,zeroSupportViolations,externalConflicts;
    private boolean complete,started,ioError,returnTrip,aborted,bridgeReachedRight,workCommitted,groundContact,glassClearanceOk,scaffoldStateIntact,externalPreserved,foreignEditRolledBack;
    private double maxDelta,prevX,prevY,prevZ;
    private BlockPos start,work,glassWall;
    private List<Vec3> route;
    private A3NativeScaffoldSuite(ServerPlayer p,BlockPos a){observer=p;level=p.level();anchor=a;java.util.Arrays.fill(outcomes,"NOT_RUN");}
    static A3NativeScaffoldSuite start(ServerPlayer p){
        ServerLevel level=p.level();BlockPos at=p.blockPosition();
        int[][] offsets={{8,8},{36,8},{-36,8},{8,-36},{36,-36},{-36,-36},{8,36},{-8,-36}};
        for(int[] offset:offsets){
            BlockPos probe=new BlockPos(at.getX()+offset[0],at.getY(),at.getZ()+offset[1]);
            if(!level.hasChunkAt(probe))continue;
            BlockPos a=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,probe);
            if(!available(level,a,p))continue;
            A3NativeScaffoldSuite s=new A3NativeScaffoldSuite(p,a);
            return s.setup()?s:null;
        }
        p.sendSystemMessage(Component.literal("A3 SCAFFOLD: Ingen ledig, laddad testyta. Testet startades inte."));
        return null;
    }
    boolean finished(){return complete;}
    private static AABB area(BlockPos a){return new AABB(a.getX()+1,a.getY()-2,a.getZ()+1,a.getX()+22,a.getY()+9,a.getZ()+9);}
    private static boolean available(ServerLevel l,BlockPos a,ServerPlayer p){
        for(int x=2;x<=20;x++)for(int z=2;z<=8;z++){
            BlockPos ground=a.offset(x,0,z);
            if(!l.hasChunkAt(ground)||!l.getBlockState(ground.below()).isSolid())return false;
            for(int y=0;y<=7;y++)if(!l.getBlockState(ground.above(y)).isAir())return false;
        }
        return l.getEntitiesOfClass(LivingEntity.class,area(a),
            e->e.isAlive()&&!e.getUUID().equals(p.getUUID())).isEmpty();
    }
    private BlockPos at(int x,int y,int z){return anchor.offset(x,y,z);}
    private Vec3 center(int x,double y,int z){return new Vec3(anchor.getX()+x+.5,anchor.getY()+y,anchor.getZ()+z+.5);}
    private boolean setup(){
        runId=UUID.randomUUID().toString();tag="sbta3-sc-"+runId;
        owned.clear();supportNodes.clear();nativeExpected.clear();pending.setLength(0);
        workerId=null;pause=rest=tick=lines=segmentIndex=stepTicks=created=removed=refused=visited=verticalUp=verticalDown=bridgeTicks=placed=forcedCleanup=0;
        foreignMobs=actualCollision=zeroSupportViolations=externalConflicts=0;
        maxDelta=0;started=complete=returnTrip=aborted=bridgeReachedRight=workCommitted=groundContact=false;
        glassClearanceOk=scaffoldStateIntact=true;externalPreserved=foreignEditRolledBack=false;glassWall=null;work=null;route=new ArrayList<>();stage=0;
        if(!available(level,anchor,observer))return setupFail("fixture_area_changed");
        LinkedHashMap<BlockPos,BlockState> plan=new LinkedHashMap<>();
        // Marker always visible; never write outside the inspected disposable fixture.
        plan.put(at(2,0,2),Blocks.GOLD_BLOCK.defaultBlockState());
        if(test==0){
            for(int x=5;x<=12;x++)for(int y=0;y<=4;y++)
                plan.put(at(x,y,6),Blocks.GLASS.defaultBlockState());
            glassWall=at(7,1,6);start=at(6,0,5);
        } else if(test==1){
            start=at(9,0,5);work=at(11,3,5);
            for(int x=8;x<=11;x++)for(int y=0;y<=4;y++)
                plan.put(at(x,y,6),Blocks.GLASS.defaultBlockState());
        } else if(test==2){
            start=at(10,3,5);
            // One raised staging platform. Below x=11 there is no floor at y=2.
            plan.put(at(10,2,5),Blocks.STONE_BRICKS.defaultBlockState());
            for(int y=0;y<=4;y++)plan.put(at(10,y,6),Blocks.GLASS.defaultBlockState());
            for(int y=0;y<=3;y++)plan.put(at(11,y,6),Blocks.GLASS.defaultBlockState());
        } else if(test==3||test==4||test==8) {
            start=at(6,3,5);work=at(15,4,5);
            // Floating platforms separated by FIVE empty support cells (x=8..12).
            for(int x=5;x<=7;x++)plan.put(at(x,2,5),Blocks.STONE_BRICKS.defaultBlockState());
            for(int x=13;x<=16;x++)plan.put(at(x,2,5),Blocks.STONE_BRICKS.defaultBlockState());
            for(int x=5;x<=16;x++)for(int y=2;y<=4;y++)
                plan.put(at(x,y,6),Blocks.GLASS.defaultBlockState());
        } else {
            start=at(6,0,5);work=null;
            // NB5: explicitly occupied final cell, to prove an atomic extension refusal.
            if(test==5)plan.put(at(14,1,5),Blocks.GLASS.defaultBlockState());
        }
        for(var e:plan.entrySet()){
            if(!level.hasChunkAt(e.getKey())||!level.getBlockState(e.getKey()).isAir())
                return setupFail("fixture_cell_occupied_"+e.getKey().toShortString());
        }
        for(var e:plan.entrySet()){
            owned.put(e.getKey(),e.getValue());
            if(!level.setBlockAndUpdate(e.getKey(),e.getValue())||!level.getBlockState(e.getKey()).equals(e.getValue()))
                return setupFail("fixture_write_failed_"+e.getKey().toShortString());
        }
        if(test!=0&&(test<=4||test==8)){
            Villager v=new Villager(EntityTypes.VILLAGER,level);
            v.setPos(start.getX()+.5,start.getY(),start.getZ()+.5);
            v.setCustomName(Component.literal("A3 Scaffold Builder"));
            v.setPersistenceRequired();v.addTag(tag);v.setNoAi(true);
            if(!level.addFreshEntity(v))return setupFail("worker_spawn_failed");
            workerId=v.getUUID();v.setNoGravity(true);
            prevX=v.getX();prevY=v.getY();prevZ=v.getZ();
        }
        log("fixture_setup","test",TESTS[test],"mock_shaft","true","real_lift","false",
            "origin",anchor.toShortString(),"start",start.toShortString(),
            "glass_wall",glassWall==null?"none":glassWall.toShortString(),
            "support_type","registered_server_world_block_plus_controlled_support_graph",
            "physical_scaffold_blocks","true","block_registry","sbta3probe:temporary_scaffold",
            "no_collision_intended","true","five_second_observation","true");
        flush();say(TESTS[test]+" uppsatt; observera 5 sekunder.");return true;
    }
    private boolean setupFail(String reason){
        log("setup_refused","reason",reason);cleanup();flush();complete=true;
        say("Setup nekades: "+reason+". Skicka råloggarna.");return false;
    }
    private Villager worker(){
        Entity e=workerId==null?null:level.getEntity(workerId);
        return e instanceof Villager v&&v.entityTags().contains(tag)?v:null;
    }
    private static String fmt(double d){return String.format(Locale.ROOT,"%.3f",d);}
    private static String xyz(Entity e){return fmt(e.getX())+","+fmt(e.getY())+","+fmt(e.getZ());}
    private void say(String msg){observer.sendSystemMessage(Component.literal("A3 SCAFFOLD: "+msg));}
    private void log(String ev,String...kv){
        StringBuilder b=new StringBuilder("{\"schema\":13,\"suite\":\""+SUITE+"\",\"run_id\":\""+runId+"\",\"event\":\""+ev+"\",\"time\":\""+Instant.now()+"\"");
        for(int i=0;i+1<kv.length;i+=2)b.append(",\"").append(kv[i]).append("\":\"")
            .append(kv[i+1].replace("\\","\\\\").replace("\"","\\\"")).append('"');
        pending.append(b).append("}\n");lines++;
        if(lines>=90||ev.equals("result")||ev.equals("suite_complete")||ev.equals("setup_refused"))flush();
    }
    private void flush(){
        if(lines==0)return;
        try{java.nio.file.Path folder=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(folder);
            Files.writeString(folder.resolve("events-"+runId+".jsonl"),pending.toString(),StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);pending.setLength(0);lines=0;
        }catch(IOException ex){ioError=true;say("Evidensfilfel: "+ex.getMessage());}
    }
    /** Server-owned, grid-aligned actual BLOCK placement. Never overwrite an occupied cell. */
    private boolean addSupport(BlockPos p,String intent){
        if(supportNodes.contains(p))return level.getBlockState(p).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get());
        if(!level.hasChunkAt(p)||!level.getBlockState(p).isAir()){
            refused++;log("native_scaffold_refused","tick",Integer.toString(tick),
                "cell",p.toShortString(),"reason","occupied_or_unloaded_world_cell","intent",intent);return false;
        }
        BlockState state=A3NativeScaffoldBlocks.TEST_SCAFFOLD.get().defaultBlockState();
        if(!level.setBlockAndUpdate(p,state)||!level.getBlockState(p).equals(state)){
            log("native_scaffold_commit_failed","cell",p.toShortString());return false;
        }
        if(!state.getCollisionShape(level,p).isEmpty()){
            // Fail closed: this disposable test owns the just-written block.
            level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
            log("native_scaffold_nonpassable","cell",p.toShortString());return false;
        }
        supportNodes.add(p);nativeExpected.add(p);created++;
        log("native_scaffold_created","tick",Integer.toString(tick),"section_index",Integer.toString(created),
            "cell",p.toShortString(),"intent",intent,"grid_origin_x",Integer.toString(p.getX()),
            "grid_origin_y",Integer.toString(p.getY()),"grid_origin_z",Integer.toString(p.getZ()),
            "world_block",level.getBlockState(p).getBlock().toString(),"render","baked_blockstate_model",
            "collision_shape_empty",Boolean.toString(state.getCollisionShape(level,p).isEmpty()));
        return true;
    }
    private boolean checkSupports(){
        for(BlockPos p:supportNodes)
            if(!level.hasChunkAt(p)||!level.getBlockState(p).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get()))return false;
        return true;
    }
    private boolean moveTo(Villager v,Vec3 goal,BlockPos mandatorySupport,String label){
        if(mandatorySupport!=null&&!supportNodes.contains(mandatorySupport)){
            zeroSupportViolations++;
            log("travel_without_support_refused","tick",Integer.toString(tick),"cell",mandatorySupport.toShortString());
            return false;
        }
        if(mandatorySupport!=null&&!checkSupports())return false;
        Vec3 delta=goal.subtract(v.position());
        if(delta.length()<.055){
            if(delta.length()>1.0e-5)v.move(MoverType.SELF,delta);
            return true;
        }
        Vec3 wanted=delta.normalize().scale(Math.min(.11,delta.length()));
        Vec3 before=v.position();v.move(MoverType.SELF,wanted);
        double moved=v.position().distanceTo(before);
        if(moved<.015){actualCollision++;log("scaffold_travel_collision","tick",Integer.toString(tick),
            "segment",label,"pos",xyz(v),"requested",fmt(wanted.length()));return false;}
        if(moved>.18){finish("MOVEMENT_JUMP");return false;}
        if(v.getY()>start.getY()+4.2||v.getY()<anchor.getY()-.04){finish("ESCAPED_OWNED_WORK_VOLUME");return false;}
        stepTicks++;bridgeTicks+=(mandatorySupport!=null&&test>=3?1:0);
        if(Math.abs(wanted.y)>.02){if(wanted.y>0)verticalUp++;else verticalDown++;}
        log("scaffold_route_tick","tick",Integer.toString(tick),"segment",label,
            "support",mandatorySupport==null?"STAGING_FLOOR":mandatorySupport.toShortString(),
            "pos",xyz(v),"wanted_delta",fmt(wanted.length()),"actual_delta",fmt(moved),
            "no_teleport","true","native_world_block_support_exists",Boolean.toString(mandatorySupport==null||level.getBlockState(mandatorySupport).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get())));
        return false;
    }
    private void addRouteNode(int x,double y,int z){route.add(center(x,y,z));}
    private void prepareRoute(){
        route.clear();segmentIndex=0;
        if(test==1){for(int y=1;y<=3;y++)addRouteNode(9,y,5);
            for(int y=2;y>=0;y--)addRouteNode(9,y,5);
        }else if(test==2){
            addRouteNode(11,3,5);for(int y=2;y>=0;y--)addRouteNode(11,y,5);
            addRouteNode(12,0,5);
        }else if(test==3){
            for(int x=7;x<=14;x++)addRouteNode(x,3,5);
            for(int x=13;x>=6;x--)addRouteNode(x,3,5);
        }else if(test==4||test==8){
            // Deliberate abort in the middle of an unsupported span (x=10),
            // not after reaching the far platform.
            for(int x=7;x<=10;x++)addRouteNode(x,3,5);
            for(int x=9;x>=6;x--)addRouteNode(x,3,5);
        }
    }
    private BlockPos sectionFor(Vec3 goal){
        if(test==1)return at(9,(int)Math.round(Math.max(0,Math.min(3,goal.y-anchor.getY()))),5);
        if(test==2){int x=(int)Math.floor(goal.x-anchor.getX());
            return x==12?null:at(11,(int)Math.round(Math.max(0,Math.min(2,goal.y-anchor.getY()-1))),5);
        }
        if(test==3||test==4||test==8){int x=(int)Math.floor(goal.x-anchor.getX());return x>=8&&x<=12?at(x,2,5):null;}
        return null;
    }
    private boolean bridgeCellsSafe(){
        for(int x=8;x<=12;x++){
            BlockPos p=at(x,2,5);BlockState state=level.getBlockState(p);
            if(state.isAir())continue;
            if(state.is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get())&&supportNodes.contains(p))continue;
            return false;
        }
        return true;
    }
    private boolean bridgeWorldRestoredToAir(){
        for(int x=8;x<=12;x++)if(!level.getBlockState(at(x,2,5)).isAir())return false;
        return true;
    }
    void tick(){
        if(complete)return;
        if(rest>0){if(--rest==0){cleanup();test++;if(test>=TESTS.length){
            runId=UUID.randomUUID().toString();log("suite_complete","tests",String.join(",",TESTS),
                "outcomes",String.join(",",outcomes),"real_lift","false","previous_display_tests_rerun","false","new_world_block_material","true");
            flush();complete=true;say("A3 NATIVE_SCAFFOLD_BATCH KLAR. Stang Minecraft for autoexport.");
        }else setup();}return;}
        if(pause++<PAUSE)return;
        if(!started){started=true;log("observation_finished","tick","0");say(TESTS[test]+" startar.");return;}
        tick++;
        if(observer.level()!=level||!observer.isAlive()){finish("INCONCLUSIVE_OBSERVER_LEFT");return;}
        if(!level.hasChunkAt(anchor)||!level.hasChunkAt(at(16,3,5))){finish("INCONCLUSIVE_CHUNK_UNLOADED");return;}
        if(!level.getEntitiesOfClass(LivingEntity.class,area(anchor),
            e->e.isAlive()&&!e.getUUID().equals(observer.getUUID())&&!e.getUUID().equals(workerId)).isEmpty()){
            foreignMobs++;finish("INCONCLUSIVE_FOREIGN_MOB");return;
        }
        Villager v=worker();
        if((test>=1&&test<=4||test==8)&&v==null){finish("WORKER_MISSING");return;}
        if(v!=null){
            double d=Math.sqrt(Math.pow(v.getX()-prevX,2)+Math.pow(v.getY()-prevY,2)+Math.pow(v.getZ()-prevZ,2));
            maxDelta=Math.max(maxDelta,d);prevX=v.getX();prevY=v.getY();prevZ=v.getZ();
            if(d>0.35){finish("UNEXPECTED_POSITION_JUMP");return;}
        }
        if(stage==0){
            if(test==5||test==6||test==7){stage=6;segmentIndex=0;
            }else if(test==8){
                BlockPos p=at(8,2,5);Vec3 initial=v.position();
                boolean permitted=moveTo(v,center(8,3,5),p,"negative_missing_world_block");
                if(permitted||v.position().distanceTo(initial)>0.001||zeroSupportViolations!=1){
                    finish("MISSING_WORLD_SUPPORT_ALLOWED_MOVEMENT");return;
                }
                log("missing_support_denial_verified","cell",p.toShortString(),"no_movement","true");
                prepareRoute();stage=1;
            }else if(test==0){
                if(addSupport(glassWall,"deliberate_occupied_glass_probe")){
                    finish("GLASS_OCCUPIED_CELL_ACCEPTED");return;
                }
                for(int y=0;y<=3;y++)if(!addSupport(at(7,y,5),"grid_aligned_native_blocks_next_to_glass")){
                    finish("NATIVE_WORLD_STACK_CREATION_FAILED");return;
                }
                stage=5;
            }else{
                if(test==1){
                    if(!addSupport(at(9,0,5),"initial_ground_scaffold")){
                        finish("BASE_SCAFFOLD_FAILED");return;
                    }
                }
                prepareRoute();stage=1;
            }
        }else if(stage==1){
            if(segmentIndex>=route.size()){
                stage=2;
            }else{
                Vec3 target=route.get(segmentIndex);
                BlockPos support=sectionFor(target);
                if(test==1&&support!=null&&!supportNodes.contains(support)){
                    if(!addSupport(support,"grow_during_ascent")){finish("UPWARD_SUPPORT_CREATION_FAILED");return;}
                }else if(test==2&&support!=null&&!supportNodes.contains(support)){
                    if(!addSupport(support,"grow_during_descent")){finish("DOWNWARD_SUPPORT_CREATION_FAILED");return;}
                }else if((test==3||test==4||test==8)&&support!=null&&!supportNodes.contains(support)){
                    if(!addSupport(support,"grow_bridge_over_no_floor")){finish("BRIDGE_SECTION_CREATION_FAILED");return;}
                }
                String label="node_"+segmentIndex+"_"+(returnTrip?"RETURN":"OUTWARD");
                if(moveTo(v,target,support,label)){
                    visited++;log("scaffold_route_node_confirmed","tick",Integer.toString(tick),
                        "index",Integer.toString(segmentIndex),"pos",xyz(v),
                        "support",support==null?"PLATFORM":support.toShortString());
                    segmentIndex++;
                    if(test==1&&segmentIndex==3){
                        if(work==null||!level.getBlockState(work).isAir()||
                           v.getBoundingBox().intersects(new AABB(work))){
                            finish("UPPER_WORK_CELL_OCCUPIED");return;
                        }
                        owned.put(work,Blocks.GLASS.defaultBlockState());
                        if(!level.setBlockAndUpdate(work,Blocks.GLASS.defaultBlockState())){
                            finish("UPPER_WORK_WRITE_FAILED");return;
                        }
                        placed++;workCommitted=true;
                        log("elevated_scaffold_work_placed","tick",Integer.toString(tick),
                            "cell",work.toShortString(),"pos",xyz(v));
                    }
                    if(test==3&&segmentIndex>=8&&!bridgeReachedRight){
                        bridgeReachedRight=true;log("bridge_far_platform_reached","tick",Integer.toString(tick),
                            "pos",xyz(v),"floorless_gap",Boolean.toString(bridgeCellsSafe()));
                    }
                    if((test==3||test==4||test==8)&&segmentIndex>=(test==3?8:4)&&!returnTrip){
                        if(test==4||test==8){aborted=true;
                            log("work_abort_injected","tick",Integer.toString(tick),
                                "before_work_placement","true","mid_span","true",
                                "pos",xyz(v),"bridge_sections_current",Integer.toString(supportNodes.size()));
                        }else{
                            // Work cell above the far platform is owned and disjoint from worker hitbox.
                            if(v.getBoundingBox().intersects(new AABB(work))||!level.getBlockState(work).isAir()){
                                finish("WORK_CELL_OCCUPIED_OR_CHANGED");return;
                            }
                            owned.put(work,Blocks.GLASS.defaultBlockState());
                            if(!level.setBlockAndUpdate(work,Blocks.GLASS.defaultBlockState())){
                                finish("WORK_BLOCK_COMMIT_FAILED");return;
                            }
                            placed++;workCommitted=true;
                            log("bridge_work_placed","tick",Integer.toString(tick),"cell",work.toShortString(),"pos",xyz(v));
                        }
                        returnTrip=true;
                    }
                }
            }
        }else if(stage==2){
            if(test==1){
                if(Math.abs(v.getY()-anchor.getY())>.07){finish("VERTICAL_RETURN_NOT_AT_FLOOR");return;}
                if(!v.onGround()){v.setNoGravity(false);v.move(MoverType.SELF,new Vec3(0,-.08,0));}
                if(v.onGround())groundContact=true;
            }else if(test==2){
                if(Math.abs(v.getY()-anchor.getY())>.07){finish("DESCENT_NOT_AT_GROUND");return;}
                v.setNoGravity(false);if(!v.onGround())v.move(MoverType.SELF,new Vec3(0,-.08,0));
                if(v.onGround())groundContact=true;
            }else{
                if(!bridgeCellsSafe()||(test==3&&!bridgeReachedRight)||
                   ((test==4||test==8)&&!aborted)){
                    finish("BRIDGE_GEOMETRY_OR_EGRESS_UNVERIFIED");return;
                }
                // Raised source platform must still support the worker at return.
                if(!level.getBlockState(at(6,2,5)).isSolid()){
                    finish("RETURNED_DECK_SUPPORT_MISSING");return;
                }
                v.setNoGravity(false);if(!v.onGround())v.move(MoverType.SELF,new Vec3(0,-.08,0));
                if(v.onGround())groundContact=true;
            }
            if(groundContact){stage=3;
                log("safe_return_confirmed","tick",Integer.toString(tick),"pos",xyz(v),
                    "on_ground","true","support_sections",Integer.toString(supportNodes.size()));}
        }else if(stage==3){
            if(!removeAll("worker_returned_to_safe_floor")){finish("SCAFFOLD_LIFECYCLE_CLEANUP_FAILED");return;}
            stage=4;
        }else if(stage==4){finish(verdict());return;
        }else if(stage==5){
            if(tick>=40){
                if(test==6){finish(verdict());return;}
                if(!removeAll("grid_aligned_native_world_block_checked"))finish("NATIVE_BLOCK_CLEANUP_FAILED");
                else finish(verdict());return;
            }
        }else if(stage==6){
            // Extra independent world-write tests bundled with the movement experiments.
            if(test==5){
                if(segmentIndex<6){
                    if(!addSupport(at(8+segmentIndex,1,5),"progressive_partial_extension")){
                        finish("PARTIAL_EXTENSION_FAILED");return;
                    }
                    segmentIndex++;
                }else{
                    if(addSupport(at(14,1,5),"deliberate_glass_occupied_cell")){
                        finish("UNSAFE_OCCUPIED_BLOCK_OVERWRITE");return;
                    }
                    stage=7;
                }
            }else if(test==6){
                BlockPos p=at(9,1,5);
                if(!addSupport(p,"external_edit_ownership_probe")){
                    finish("OWNERSHIP_FIXTURE_FAILED");return;
                }
                // Simulate a foreign block edit after our lease was issued.
                if(!level.getBlockState(p).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get())){
                    finish("OWNER_CELL_CHANGED_BEFORE_INJECTION");return;
                }
                if(!level.setBlockAndUpdate(p,Blocks.STONE_BRICKS.defaultBlockState())){
                    finish("EXTERNAL_EDIT_INJECTION_FAILED");return;
                }
                boolean teardownSucceeded=removeAll("foreign_world_edit_must_not_be_overwritten");
                externalPreserved=!teardownSucceeded&&level.getBlockState(p).is(Blocks.STONE_BRICKS);
                if(!externalPreserved){finish("FOREIGN_BLOCK_REMOVED_OR_NOT_DETECTED");return;}
                // The stone-brick edit was deliberately made by THIS test, so its
                // disposal is safe only after verifying the foreign-ownership rule.
                foreignEditRolledBack=level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
                log("foreign_edit_ownership_proved","preserved",Boolean.toString(externalPreserved),
                    "simulated_edit_rolled_back",Boolean.toString(foreignEditRolledBack),
                    "foreign_conflicts",Integer.toString(externalConflicts));
                stage=5;
            }else if(test==7){
                if(segmentIndex<64){
                    int i=segmentIndex;
                    BlockPos p=at(4+i%16,1+i/32,4+(i/16)%2);
                    if(!addSupport(p,"large_batch_multilevel_section_"+i)){
                        finish("MULTI_SECTION_BATCH_WRITE_FAILED");return;
                    }
                    segmentIndex++;
                }else{log("large_batch_all_sections_committed","count",Integer.toString(created));stage=7;}
            }
        }else if(stage==7){
            if(test==5||test==7){
                if(test==5&&!level.getBlockState(at(14,1,5)).is(Blocks.GLASS)){
                    finish("OCCUPIED_GLASS_MODIFIED");return;
                }
                if(tick < (test==7?100:35))return;
                if(!removeAll("native_world_block_section_teardown")){
                    finish("PARTIAL_OR_BULK_BLOCK_REMOVAL_FAILED");return;
                }
                finish(verdict());return;
            }
        }
        if(!checkSupports()){
            if(!supportNodes.isEmpty()){
                scaffoldStateIntact=false;finish("NATIVE_SCAFFOLD_WORLD_STATE_CHANGED");return;
            }
        }
        if(tick>=TIMEOUT)finish("TIMEOUT_SCAFFOLD_ROUTE");
    }
    private boolean removeAll(String reason){
        int count=0,conflict=0;boolean ok=true;
        for(BlockPos p:supportNodes){
            if(!level.hasChunkAt(p)){conflict++;ok=false;continue;}
            if(!level.getBlockState(p).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get())){
                // External edits are NOT ours to erase.
                conflict++;ok=false;
                log("native_scaffold_ownership_conflict","cell",p.toShortString(),
                    "observed",level.getBlockState(p).getBlock().toString());
                continue;
            }
            if(level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState())&&level.getBlockState(p).isAir())count++;
            else ok=false;
        }
        removed+=count;externalConflicts+=conflict;
        ok&=count==supportNodes.size()&&nativeExpected.size()==supportNodes.size();
        log("native_scaffold_sections_removed","tick",Integer.toString(tick),"count",Integer.toString(count),
            "conflicts",Integer.toString(conflict),"reason",reason,"all_removed",Boolean.toString(ok));
        supportNodes.clear();nativeExpected.clear();return ok;
    }
    private String verdict(){
        if(test==6)return externalPreserved&&foreignEditRolledBack&&externalConflicts==1&&
            level.getBlockState(at(9,1,5)).isAir()
            ?"PASS_EXTERNAL_EDIT_PRESERVED_AND_EXPLICIT_TEST_EDIT_RESTORED":"EXTERNAL_EDIT_OWNERSHIP_UNVERIFIED";
        if(created==0||removed!=created||!supportNodes.isEmpty()||!scaffoldStateIntact)
            return "NATIVE_SCAFFOLD_BLOCK_LIFECYCLE_FAILED";
        if(test==0)return refused==1&&created==4&&level.getBlockState(glassWall).is(Blocks.GLASS)
            ?"PASS_NATIVE_GRID_GLASS_CLEARANCE_REFUSAL":"NATIVE_GLASS_CLEARANCE_UNVERIFIED";
        if(test==5)return created==6&&refused==1&&level.getBlockState(at(14,1,5)).is(Blocks.GLASS)
            ?"PASS_PARTIAL_EXTENSION_DENIED_AND_ROLLED_BACK":"PARTIAL_ROLLBACK_UNVERIFIED";
        if(test==7)return created==64&&removed==64&&externalConflicts==0
            ?"PASS_64_NATIVE_BLOCK_SECTIONS_BATCH_BUILD_AND_CLEAR":"BULK_LIFECYCLE_UNVERIFIED";
        if(!groundContact||visited!=route.size()||maxDelta>.35)return "UNSAFE_RETURN_OR_INCOMPLETE_ROUTE";
        if(test==1)return created==4&&verticalUp>=20&&verticalDown>=20&&visited==6&&
            workCommitted&&placed==1&&level.getBlockState(work).is(Blocks.GLASS)
            ?"PASS_NATIVE_BLOCKS_INCREMENTAL_VERTICAL_WORK":"NATIVE_VERTICAL_WORK_UNVERIFIED";
        if(test==2)return created==3&&verticalDown>=20&&visited==5
            ?"PASS_NATIVE_BLOCKS_DOWNWARD_EXTENSION":"NATIVE_DOWNWARD_UNVERIFIED";
        if(bridgeTicks<30||!bridgeWorldRestoredToAir())return "NATIVE_BRIDGE_SAFETY_UNVERIFIED";
        if(test==3)return created==5&&bridgeReachedRight&&placed==1&&workCommitted&&
            level.getBlockState(work).is(Blocks.GLASS)
            ?"PASS_NATIVE_BLOCKS_FLOORLESS_BRIDGE_WORK_RETURN":"NATIVE_BRIDGE_WORK_UNVERIFIED";
        if(test==8)return created==3&&aborted&&placed==0&&!workCommitted&&zeroSupportViolations>=1
            ?"PASS_MISSING_SUPPORT_DENIED_THEN_SAFE_ABORT_RETURN":"MISSING_SUPPORT_GATE_UNVERIFIED";
        return created==3&&aborted&&placed==0&&!workCommitted&&level.getBlockState(work).isAir()
            ?"PASS_NATIVE_BLOCKS_MIDSPAN_ABORT_RETURN":"NATIVE_BRIDGE_ABORT_UNVERIFIED";
    }
    private void finish(String outcome){
        if(rest>0||complete)return;
        if(ioError)outcome="INCONCLUSIVE_EVIDENCE_IO";
        outcomes[test]=outcome;
        log("stage_metrics","test",TESTS[test],"status",outcome,
            "ticks",Integer.toString(tick),"sections_created",Integer.toString(created),
            "sections_removed",Integer.toString(removed),"occupied_cell_refusals",Integer.toString(refused),
            "route_nodes_reached",Integer.toString(visited),"route_nodes_expected",Integer.toString(route.size()),
            "ascend_motion_ticks",Integer.toString(verticalUp),"descend_motion_ticks",Integer.toString(verticalDown),
            "bridge_motion_ticks",Integer.toString(bridgeTicks),"work_blocks_written",Integer.toString(placed),
            "abort_injected",Boolean.toString(aborted),"safe_ground_contact",Boolean.toString(groundContact),
            "max_position_step",fmt(maxDelta),"actual_collision_events",Integer.toString(actualCollision),
            "missing_support_denials",Integer.toString(zeroSupportViolations),
            "foreign_mob_events",Integer.toString(foreignMobs),"real_lift_test","false",
            "native_registered_scaffold_world_blocks","true","bounded_entity_move","true",
            "external_ownership_conflicts",Integer.toString(externalConflicts));
        log("result","test",TESTS[test],"status",outcome,
            "scope","D1_native_grid_world_block_prerequisite_not_final_lift_integration");
        flush();say(TESTS[test]+": "+outcome);rest=REST;
    }
    private void cleanup(){
        Villager v=worker();if(v!=null)v.discard();workerId=null;
        for(BlockPos p:new ArrayList<>(supportNodes)){
            if(level.hasChunkAt(p)&&level.getBlockState(p).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get())&&
                level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState()))forcedCleanup++;
        }
        int cleared=0,conflicts=0,missing=0;
        for(var e:owned.entrySet()){
            BlockPos p=e.getKey();
            if(!level.hasChunkAt(p)){conflicts++;continue;}
            if(level.getBlockState(p).isAir()){missing++;continue;}
            if(level.getBlockState(p).is(e.getValue().getBlock())){
                if(level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState()))cleared++;else conflicts++;
            }else conflicts++;
        }
        owned.clear();supportNodes.clear();nativeExpected.clear();
        int beforeDrops=0;
        for(ItemEntity drop:level.getEntitiesOfClass(ItemEntity.class,area(anchor))){
            beforeDrops+=drop.getItem().getCount();drop.discard();
        }
        int afterDrops=level.getEntitiesOfClass(ItemEntity.class,area(anchor)).size();
        int remainingNative=0;
        for(int x=2;x<=20;x++)for(int y=0;y<=7;y++)for(int z=2;z<=8;z++){
            BlockPos p=at(x,y,z);
            if(level.hasChunkAt(p)&&level.getBlockState(p).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get()))remainingNative++;
        }
        int invBefore=0,invAfter=0;
        for(int i=0;i<observer.getInventory().getContainerSize();i++)invBefore+=observer.getInventory().getItem(i).getCount();
        observer.getInventory().clearContent();observer.containerMenu.setCarried(ItemStack.EMPTY);
        for(int i=0;i<observer.getInventory().getContainerSize();i++)invAfter+=observer.getInventory().getItem(i).getCount();
        log("fixture_cleanup","blocks_removed",Integer.toString(cleared),"missing_blocks",Integer.toString(missing),
            "foreign_or_unloaded_blocks",Integer.toString(conflicts),"forced_native_block_cleanup",Integer.toString(forcedCleanup),
            "remaining_native_blocks",Integer.toString(remainingNative),"drops_before",Integer.toString(beforeDrops),
            "drops_after",Integer.toString(afterDrops),"inventory_before",Integer.toString(invBefore),
            "inventory_after",Integer.toString(invAfter));flush();
    }
}
