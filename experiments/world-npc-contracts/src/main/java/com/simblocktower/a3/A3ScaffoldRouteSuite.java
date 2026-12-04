package com.simblocktower.a3;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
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
 * Disposable D1 scaffold ROUTE-CONTRACT probe, NOT Minecraft native scaffold physics.
 * The rendered scaffolds are collisionless block displays. Only an active, logged
 * graph node authorizes collision-aware Entity.move inside the mock work zone.
 * No teleport on an already spawned NPC, no global mob cleanup, no real lift.
 */
final class A3ScaffoldRouteSuite {
    private static final int PAUSE=100, REST=38, TIMEOUT=310;
    private static final String SUITE="A3_SC0_SC4_SCAFFOLD_ROUTE";
    private static final String[] TESTS={
        "SC0_glass_clearance_and_occupied_cell_refusal",
        "SC1_incremental_up_and_down_work",
        "SC2_incremental_downward_extension",
        "SC3_floorless_bridge_work_and_return",
        "SC4_floorless_bridge_abort_and_return"};
    private final ServerPlayer observer;
    private final ServerLevel level;
    private final BlockPos anchor;
    private final LinkedHashMap<BlockPos,BlockState> owned=new LinkedHashMap<>();
    private final ArrayList<BlockPos> supportNodes=new ArrayList<>();
    private final ArrayList<BlockPos> displaysExpected=new ArrayList<>();
    private final String[] outcomes={"NOT_RUN","NOT_RUN","NOT_RUN","NOT_RUN","NOT_RUN"};
    private final StringBuilder pending=new StringBuilder();
    private String runId,tag;
    private UUID workerId;
    private int test,stage,pause,rest,tick,lines,segmentIndex,stepTicks,created,removed,refused,visited,verticalUp,verticalDown,bridgeTicks,placed,forcedCleanup;
    private int foreignMobs,actualCollision,zeroSupportViolations;
    private boolean complete,started,ioError,returnTrip,aborted,bridgeReachedRight,workCommitted,groundContact,glassClearanceOk,worldStillAir;
    private double maxDelta,prevX,prevY,prevZ;
    private BlockPos start,work,glassWall;
    private List<Vec3> route;
    private A3ScaffoldRouteSuite(ServerPlayer p,BlockPos a){observer=p;level=p.level();anchor=a;}
    static A3ScaffoldRouteSuite start(ServerPlayer p){
        ServerLevel level=p.level();BlockPos at=p.blockPosition();
        int[][] offsets={{8,8},{36,8},{-36,8},{8,-36},{36,-36},{-36,-36},{8,36},{-8,-36}};
        for(int[] offset:offsets){
            BlockPos probe=new BlockPos(at.getX()+offset[0],at.getY(),at.getZ()+offset[1]);
            if(!level.hasChunkAt(probe))continue;
            BlockPos a=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,probe);
            if(!available(level,a,p))continue;
            A3ScaffoldRouteSuite s=new A3ScaffoldRouteSuite(p,a);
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
        owned.clear();supportNodes.clear();displaysExpected.clear();pending.setLength(0);
        workerId=null;pause=rest=tick=lines=segmentIndex=stepTicks=created=removed=refused=visited=verticalUp=verticalDown=bridgeTicks=placed=forcedCleanup=0;
        foreignMobs=actualCollision=zeroSupportViolations=0;
        maxDelta=0;started=complete=returnTrip=aborted=bridgeReachedRight=workCommitted=groundContact=false;
        glassClearanceOk=worldStillAir=true;glassWall=null;work=null;route=new ArrayList<>();stage=0;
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
        } else {
            start=at(6,3,5);work=at(15,4,5);
            // Floating platforms separated by FIVE empty support cells (x=8..12).
            for(int x=5;x<=7;x++)plan.put(at(x,2,5),Blocks.STONE_BRICKS.defaultBlockState());
            for(int x=13;x<=16;x++)plan.put(at(x,2,5),Blocks.STONE_BRICKS.defaultBlockState());
            for(int x=5;x<=16;x++)for(int y=2;y<=4;y++)
                plan.put(at(x,y,6),Blocks.GLASS.defaultBlockState());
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
        if(test!=0){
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
            "support_type","logical_route_graph_with_collisionless_block_displays",
            "physical_scaffold_blocks","false","five_second_observation","true");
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
    private List<Display.BlockDisplay> displays(){return level.getEntitiesOfClass(Display.BlockDisplay.class,area(anchor),e->e.entityTags().contains(tag));}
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
    /** A section is a logical route support AND a narrow centered visual; not a solid world block. */
    private boolean addSupport(BlockPos p,String intent){
        if(supportNodes.contains(p))return true;
        if(!level.hasChunkAt(p)||!level.getBlockState(p).isAir()){
            refused++;log("scaffold_section_refused","tick",Integer.toString(tick),
                "cell",p.toShortString(),"reason","occupied_world_cell","intent",intent);return false;
        }
        // A 0.64 x 1.00 x 0.64 render footprint is inset 0.18 from cell boundaries.
        // Thus placing beside glass does not make the display geometry enter the glass cell.
        String cmd="summon minecraft:block_display "+p.getX()+" "+p.getY()+" "+p.getZ()+
            " {block_state:{id:\"minecraft:scaffolding\"},transformation:{translation:[0.18f,0.0f,0.18f],"+
            "scale:[0.64f,1.0f,0.64f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]},"+
            "Tags:[\""+tag+"\"]}";
        int before=displays().size();
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withLevel(level),cmd);
        if(displays().size()!=before+1){log("scaffold_display_spawn_failed","cell",p.toShortString());return false;}
        supportNodes.add(p);displaysExpected.add(p);created++;
        log("scaffold_section_created","tick",Integer.toString(tick),"section_index",Integer.toString(created),
            "cell",p.toShortString(),"intent",intent,"visual_width","0.64","visual_inset","0.18",
            "world_cell_still_air",Boolean.toString(level.getBlockState(p).isAir()),
            "display_count",Integer.toString(displays().size()));
        return level.getBlockState(p).isAir();
    }
    private boolean checkSupports(){
        if(displays().size()!=supportNodes.size())return false;
        for(BlockPos p:supportNodes)if(!level.getBlockState(p).isAir())return false;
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
            "no_teleport","true","rendered_support_exists",Boolean.toString(mandatorySupport==null||supportNodes.contains(mandatorySupport)));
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
        }else if(test==4){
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
        if(test>=3){int x=(int)Math.floor(goal.x-anchor.getX());return x>=8&&x<=12?at(x,2,5):null;}
        return null;
    }
    private boolean allBridgeCellsAir(){
        for(int x=8;x<=12;x++)if(!level.getBlockState(at(x,2,5)).isAir())return false;
        return true;
    }
    void tick(){
        if(complete)return;
        if(rest>0){if(--rest==0){cleanup();test++;if(test>=TESTS.length){
            runId=UUID.randomUUID().toString();log("suite_complete","tests",String.join(",",TESTS),
                "outcomes",String.join(",",outcomes),"real_lift","false","no_prior_tests_rerun","true");
            flush();complete=true;say("A3 SCAFFOLD_ROUTE KLAR. Stang Minecraft for autoexport.");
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
        if(test>0&&v==null){finish("WORKER_MISSING");return;}
        if(v!=null){
            double d=Math.sqrt(Math.pow(v.getX()-prevX,2)+Math.pow(v.getY()-prevY,2)+Math.pow(v.getZ()-prevZ,2));
            maxDelta=Math.max(maxDelta,d);prevX=v.getX();prevY=v.getY();prevZ=v.getZ();
            if(d>0.35){finish("UNEXPECTED_POSITION_JUMP");return;}
        }
        if(stage==0){
            if(test==0){
                if(addSupport(glassWall,"deliberate_occupied_glass_probe")){
                    finish("GLASS_OCCUPIED_CELL_ACCEPTED");return;
                }
                for(int y=0;y<=3;y++)if(!addSupport(at(7,y,5),"vertical_inset_next_to_glass")){
                    finish("VISUAL_STACK_CREATION_FAILED");return;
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
                }else if(test>=3&&support!=null&&!supportNodes.contains(support)){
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
                            "pos",xyz(v),"floorless_gap",Boolean.toString(allBridgeCellsAir()));
                    }
                    if(test>=3&&segmentIndex>=(test==3?8:4)&&!returnTrip){
                        if(test==4){aborted=true;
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
                if(!allBridgeCellsAir()||(test==3&&!bridgeReachedRight)||
                   (test==4&&!aborted)){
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
            if(tick>=40){if(!removeAll("visual_clearance_verified"))finish("VISUAL_CLEANUP_FAILED");
                else finish(verdict());return;}
        }
        if(!checkSupports()){
            if(!supportNodes.isEmpty()){worldStillAir=false;finish("VISUAL_SUPPORT_GRAPH_OR_WORLD_WRITE_CHANGED");return;}
        }
        if(tick>=TIMEOUT)finish("TIMEOUT_SCAFFOLD_ROUTE");
    }
    private boolean removeAll(String reason){
        int count=0;for(Display.BlockDisplay d:displays()){d.discard();count++;}
        removed+=count;
        boolean ok=displays().isEmpty()&&count==displaysExpected.size();
        for(BlockPos p:supportNodes)ok&=level.getBlockState(p).isAir();
        log("scaffold_segments_removed","tick",Integer.toString(tick),"count",Integer.toString(count),
            "reason",reason,"all_air",Boolean.toString(ok));
        supportNodes.clear();displaysExpected.clear();return ok;
    }
    private String verdict(){
        if(created==0||removed!=created||!displays().isEmpty()||!worldStillAir)return "SCAFFOLD_VISUAL_LIFECYCLE_FAILED";
        if(test==0){
            return refused==1&&created==4&&level.getBlockState(glassWall).is(Blocks.GLASS)
                ?"PASS_GLASS_CLEARANCE_AND_REFUSAL":"GLASS_CLEARANCE_UNVERIFIED";
        }
        if(!groundContact||visited!=route.size()||maxDelta>.35)return "UNSAFE_RETURN_OR_INCOMPLETE_ROUTE";
        if(test==1)return created==4&&verticalUp>=20&&verticalDown>=20&&visited==6&&
            workCommitted&&placed==1&&level.getBlockState(work).is(Blocks.GLASS)
            ?"PASS_INCREMENTAL_VERTICAL_UP_DOWN_WORK":"VERTICAL_STEPS_OR_WORK_UNVERIFIED";
        if(test==2)return created==3&&verticalDown>=20&&visited==5
            ?"PASS_INCREMENTAL_DOWNWARD_EXTENSION":"DOWNWARD_STEPS_UNVERIFIED";
        if(bridgeTicks<30||!allBridgeCellsAir())return "FLOORLESS_SCAFFOLD_BRIDGE_UNVERIFIED";
        if(test==3)return created==5&&bridgeReachedRight&&placed==1&&workCommitted&&
            level.getBlockState(work).is(Blocks.GLASS)
            ?"PASS_FLOORLESS_BRIDGE_WORK_AND_SAFE_RETURN":"BRIDGE_WORK_UNVERIFIED";
        return created==3&&aborted&&placed==0&&!workCommitted&&level.getBlockState(work).isAir()
            ?"PASS_ABORT_MIDSPAN_BRIDGE_RETURN_NO_WORK_WRITE":"BRIDGE_ABORT_UNVERIFIED";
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
            "vanilla_native_scaffold_physics_test","false","bounded_entity_move","true");
        log("result","test",TESTS[test],"status",outcome,
            "scope","D1_scaffold_route_precondition_only_not_native_scaffold_or_lift_integration");
        flush();say(TESTS[test]+": "+outcome);rest=REST;
    }
    private void cleanup(){
        Villager v=worker();if(v!=null)v.discard();workerId=null;
        for(Display.BlockDisplay d:displays()){d.discard();forcedCleanup++;}
        int cleared=0,conflicts=0,missing=0;
        for(var e:owned.entrySet()){
            BlockPos p=e.getKey();
            if(!level.hasChunkAt(p)){conflicts++;continue;}
            if(level.getBlockState(p).isAir()){missing++;continue;}
            if(level.getBlockState(p).is(e.getValue().getBlock())){
                if(level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState()))cleared++;else conflicts++;
            }else conflicts++;
        }
        owned.clear();supportNodes.clear();displaysExpected.clear();
        int beforeDrops=0;
        for(ItemEntity drop:level.getEntitiesOfClass(ItemEntity.class,area(anchor))){
            beforeDrops+=drop.getItem().getCount();drop.discard();
        }
        int afterDrops=level.getEntitiesOfClass(ItemEntity.class,area(anchor)).size();
        int invBefore=0,invAfter=0;
        for(int i=0;i<observer.getInventory().getContainerSize();i++)invBefore+=observer.getInventory().getItem(i).getCount();
        observer.getInventory().clearContent();observer.containerMenu.setCarried(ItemStack.EMPTY);
        for(int i=0;i<observer.getInventory().getContainerSize();i++)invAfter+=observer.getInventory().getItem(i).getCount();
        log("fixture_cleanup","blocks_removed",Integer.toString(cleared),"missing_blocks",Integer.toString(missing),
            "foreign_or_unloaded_blocks",Integer.toString(conflicts),"forced_display_cleanup",Integer.toString(forcedCleanup),
            "remaining_displays",Integer.toString(displays().size()),"drops_before",Integer.toString(beforeDrops),
            "drops_after",Integer.toString(afterDrops),"inventory_before",Integer.toString(invBefore),
            "inventory_after",Integer.toString(invAfter));flush();
    }
}
