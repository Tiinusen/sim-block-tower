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
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Disposable D1 experiment: real no-collision world-block scaffold, per-segment
 * multi-builder leases and progressive retire. Separate from production mod.
 * Builders remain physical Villagers, and scripted scaffold traversal uses
 * bounded collision-aware Entity.move with a proven lease at each segment.
 * This does not prove elevator or autonomous path integration.
 */
final class A3SharedScaffoldSuite {
    private static final int PAUSE=100, REST=38, TIMEOUT=570;
    private static final String SUITE="A3_SL0_SL9_MULTI_BUILDER_LEASE";
    private static final String[] TESTS={
        "SL0_shared_lease_two_workers_no_early_removal",
        "SL1_two_workers_sequential_bridge_roundtrip",
        "SL2_two_opposite_bank_workers_shared_route",
        "SL3_abort_first_worker_second_still_needs_bridge",
        "SL4_reserved_queued_worker_while_first_finishes",
        "SL5_external_world_edit_conflict_preserved",
        "SL6_lost_worker_requires_explicit_recovery",
        "SL7_duplicate_release_and_four_builder_reservation",
        "SL8_64_segments_four_builders_progressive_cleanup",
        "SL9_body_in_scaffold_blocks_unsafe_retirement"
    };
    private static final class Segment {
        final BlockPos pos;
        final LinkedHashSet<Integer> holders=new LinkedHashSet<>();
        Segment(BlockPos p){pos=p;}
    }
    private final ServerLevel level;
    private final ServerPlayer observer;
    private final BlockPos anchor;
    private final LinkedHashMap<BlockPos,BlockState> fixture=new LinkedHashMap<>();
    private final LinkedHashMap<BlockPos,Segment> segments=new LinkedHashMap<>();
    private final ArrayList<UUID> builderIds=new ArrayList<>();
    private final ArrayList<List<Vec3>> routes=new ArrayList<>();
    private final int[] nodeIndex=new int[4];
    private final String[] outcomes=new String[TESTS.length];
    private final StringBuilder pending=new StringBuilder();
    private String runId,tag;
    private int test,phase,age,pause,rest,lines,created,retired,acquired,released;
    private int removalDenied,occupiedDenied,externalConflicts,protectedChecks,duplicateReleases;
    private int foreignRemoved,foreignSkipped,foreignPresent,actualMovementTicks,controlledSteps,finishedActors;
    private int maxHolders,forcedCleanup,fixtureConflicts;
    private double maxMovement;
    private boolean done,started,ioError,abortIssued,externalEditPreserved,explicitRecovery;

    private A3SharedScaffoldSuite(ServerPlayer p,BlockPos a){observer=p;level=p.level();anchor=a;Arrays.fill(outcomes,"NOT_RUN");}
    static A3SharedScaffoldSuite start(ServerPlayer player){
        ServerLevel level=player.level();
        // Never clear arbitrary survival/creative worlds: this is an intentionally
        // disposable SUPERFLAT-only sandbox. Marker is only this probe's own tag.
        String generator=level.getChunkSource().getGenerator().getClass().getSimpleName();
        if(!generator.toLowerCase(Locale.ROOT).contains("flat")){
            player.sendSystemMessage(Component.literal("A3 SL: /a3 test tillats endast i separat Superflat-testvarld. Inga mobs rensades."));
            return null;
        }
        BlockPos feet=player.blockPosition();
        int[][] offsets={{12,10},{38,10},{-38,10},{12,-38},{38,-38},{-38,-38},{12,38},{-12,-38}};
        for(int[] o:offsets){
            BlockPos probe=new BlockPos(feet.getX()+o[0],feet.getY(),feet.getZ()+o[1]);
            if(!level.hasChunkAt(probe))continue;
            BlockPos a=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,probe);
            if(!freeTerrain(level,a))continue;
            // Safe, scoped mob cleanup in the disposable TEST AREA, not a global
            // kill command. Named/owned/untested mobs are left untouched.
            A3SharedScaffoldSuite s=new A3SharedScaffoldSuite(player,a);
            s.pruneWildMobsInArena();
            if(!level.getEntitiesOfClass(LivingEntity.class,area(a),e->e.isAlive()&&
                !e.getUUID().equals(player.getUUID())).isEmpty())continue;
            return s.setup()?s:null;
        }
        player.sendSystemMessage(Component.literal("A3 SL: Ingen tom laddad Superflat-testyta. Skyddade mobs lamnades kvar."));
        return null;
    }
    boolean finished(){return done;}
    private static AABB area(BlockPos a){return new AABB(a.getX()+1,a.getY()-1,a.getZ()+1,a.getX()+22,a.getY()+7,a.getZ()+9);}
    private static boolean freeTerrain(ServerLevel l,BlockPos a){
        for(int x=2;x<=20;x++)for(int z=2;z<=8;z++){
            BlockPos p=a.offset(x,0,z);
            if(!l.hasChunkAt(p)||!l.getBlockState(p.below()).isSolid())return false;
            for(int y=0;y<=6;y++)if(!l.getBlockState(p.above(y)).isAir())return false;
        }
        return true;
    }
    private BlockPos at(int x,int y,int z){return anchor.offset(x,y,z);}
    private Vec3 center(int x,int y,int z){return new Vec3(anchor.getX()+x+.5,anchor.getY()+y,anchor.getZ()+z+.5);}
    private void pruneWildMobsInArena(){
        int n=0,spared=0;
        for(LivingEntity e:level.getEntitiesOfClass(LivingEntity.class,area(anchor))){
            if(e.getUUID().equals(observer.getUUID())||
                (tag!=null&&e.entityTags().contains(tag)))continue;
            // Allowlist only the common natural ambient test-world mobs, never
            // villagers/pets/named mobs, other players, or persistent citizens.
            boolean natural=e.getCustomName()==null&&e instanceof Mob&&(
                e.getType()==EntityTypes.SHEEP||e.getType()==EntityTypes.PIG||
                e.getType()==EntityTypes.COW||e.getType()==EntityTypes.CHICKEN||
                e.getType()==EntityTypes.ZOMBIE||e.getType()==EntityTypes.SKELETON||
                e.getType()==EntityTypes.CREEPER||e.getType()==EntityTypes.SPIDER||
                e.getType()==EntityTypes.SLIME);
            if(natural){e.discard();n++;}else spared++;
        }
        foreignRemoved+=n;foreignSkipped+=spared;
    }
    private Villager builder(int i){
        if(i<0||i>=builderIds.size())return null;
        Entity e=level.getEntity(builderIds.get(i));
        return e instanceof Villager v&&v.entityTags().contains(tag)?v:null;
    }
    private int count(){return test==7||test==8?4:2;}
    private boolean setup(){
        runId=UUID.randomUUID().toString();tag="sbta3-sl-"+runId;
        age=pause=rest=lines=phase=created=retired=acquired=released=removalDenied=occupiedDenied=0;
        externalConflicts=protectedChecks=duplicateReleases=foreignPresent=actualMovementTicks=controlledSteps=0;
        finishedActors=maxHolders=forcedCleanup=fixtureConflicts=0;maxMovement=0;
        started=abortIssued=externalEditPreserved=explicitRecovery=false;
        fixture.clear();segments.clear();builderIds.clear();routes.clear();pending.setLength(0);
        Arrays.fill(nodeIndex,0);
        if(!freeTerrain(level,anchor))return failSetup("changed_terrain");
        pruneWildMobsInArena();
        if(!level.getEntitiesOfClass(LivingEntity.class,area(anchor),e->e.isAlive()&&!e.getUUID().equals(observer.getUUID())).isEmpty())
            return failSetup("protected_mob_in_fixture");
        LinkedHashMap<BlockPos,BlockState> plan=new LinkedHashMap<>();
        plan.put(at(2,0,2),Blocks.GOLD_BLOCK.defaultBlockState());
        if(test<=4||test==6||test==9){
            // Left and right staging platforms at Y+2; FIVE unsupported cells x8..12.
            for(int x=2;x<=7;x++)for(int z=3;z<=5;z++)plan.put(at(x,2,z),Blocks.STONE_BRICKS.defaultBlockState());
            for(int x=13;x<=18;x++)for(int z=3;z<=5;z++)plan.put(at(x,2,z),Blocks.STONE_BRICKS.defaultBlockState());
            for(int x=2;x<=18;x++)for(int y=2;y<=4;y++)plan.put(at(x,y,6),Blocks.GLASS.defaultBlockState());
        }
        for(var entry:plan.entrySet()){
            if(!level.hasChunkAt(entry.getKey())||!level.getBlockState(entry.getKey()).isAir())return failSetup("occupied_fixture_cell");
        }
        for(var entry:plan.entrySet()){
            fixture.put(entry.getKey(),entry.getValue());
            if(!level.setBlockAndUpdate(entry.getKey(),entry.getValue()))return failSetup("fixture_write_failed");
        }
        int n=count();
        for(int i=0;i<n;i++){
            Villager v=new Villager(EntityTypes.VILLAGER,level);
            int x=test==2&&i==1?16:6-i;
            int z=5;
            v.setPos(at(x,test<=4||test==6||test==9?3:0,z).getX()+.5,
                at(x,test<=4||test==6||test==9?3:0,z).getY(),at(x,test<=4||test==6||test==9?3:0,z).getZ()+.5);
            v.setNoAi(true);v.setNoGravity(true);v.setPersistenceRequired();
            v.setCustomName(Component.literal("A3 Shared Builder "+(i+1)));
            v.addTag(tag);
            if(!level.addFreshEntity(v))return failSetup("builder_spawn_failed");
            builderIds.add(v.getUUID());
            routes.add(new ArrayList<>());
        }
        log("fixture_setup","test",TESTS[test],"builders",Integer.toString(n),
            "shared_scaffold","true","real_world_blocks","true","real_lift","false",
            "scene_origin",anchor.toShortString(),"wild_mobs_cleared",Integer.toString(foreignRemoved),
            "protected_mobs_skipped",Integer.toString(foreignSkipped));
        flush();say(TESTS[test]+": 5 sekunders observationspaus.");return true;
    }
    private boolean failSetup(String reason){
        log("setup_refused","reason",reason);cleanup();flush();done=true;
        say("Fixture nekad: "+reason);return false;
    }
    private void say(String text){observer.sendSystemMessage(Component.literal("A3 SHARED: "+text));}
    private static String fmt(double d){return String.format(Locale.ROOT,"%.3f",d);}
    private static String xyz(Entity e){return fmt(e.getX())+","+fmt(e.getY())+","+fmt(e.getZ());}
    private void log(String event,String...args){
        StringBuilder line=new StringBuilder("{\"schema\":14,\"suite\":\""+SUITE+"\",\"run_id\":\""+runId+
            "\",\"event\":\""+event+"\",\"time\":\""+Instant.now()+"\"");
        for(int i=0;i+1<args.length;i+=2)line.append(",\"").append(args[i]).append("\":\"")
            .append(args[i+1].replace("\\","\\\\").replace("\"","\\\"")).append('"');
        pending.append(line).append("}\n");lines++;
        if(lines>=95||event.equals("result")||event.equals("suite_complete")||event.equals("setup_refused"))flush();
    }
    private void flush(){
        if(lines==0)return;
        try{
            java.nio.file.Path folder=java.nio.file.Path.of("sbt-a3-evidence");Files.createDirectories(folder);
            Files.writeString(folder.resolve("events-"+runId+".jsonl"),pending.toString(),StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            pending.setLength(0);lines=0;
        }catch(IOException ex){ioError=true;say("Loggfel: "+ex.getMessage());}
    }
    private boolean acquire(int actor,BlockPos p){
        if(actor<0||actor>=count())return false;
        Segment s=segments.get(p);
        if(s==null){
            if(!level.hasChunkAt(p)||!level.getBlockState(p).isAir()){
                log("lease_acquire_refused","actor",Integer.toString(actor),"cell",p.toShortString(),"reason","occupied_or_unloaded");return false;
            }
            BlockState b=A3NativeScaffoldBlocks.TEST_SCAFFOLD.get().defaultBlockState();
            if(!level.setBlockAndUpdate(p,b)||!level.getBlockState(p).is(b.getBlock())||
                !b.getCollisionShape(level,p).isEmpty())return false;
            s=new Segment(p);segments.put(p,s);created++;
            log("native_section_created","cell",p.toShortString(),"owned_world_block","true");
        }
        if(!level.getBlockState(p).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get())){
            externalConflicts++;return false;
        }
        if(s.holders.add(actor)){
            acquired++;maxHolders=Math.max(maxHolders,s.holders.size());
            log("lease_acquired","actor",Integer.toString(actor),"cell",p.toShortString(),
                "holders",Integer.toString(s.holders.size()));
        }else log("idempotent_duplicate_acquire","actor",Integer.toString(actor),"cell",p.toShortString());
        return true;
    }
    private void release(int actor,BlockPos p){
        Segment s=segments.get(p);
        if(s==null||!s.holders.remove(actor)){
            duplicateReleases++;log("idempotent_duplicate_release","actor",Integer.toString(actor),"cell",p.toShortString());return;
        }
        released++;log("lease_released","actor",Integer.toString(actor),"cell",p.toShortString(),
            "holders_remaining",Integer.toString(s.holders.size()));
    }
    private boolean acquireAll(int actor){
        for(int x=8;x<=12;x++)if(!acquire(actor,at(x,2,5)))return false;
        return true;
    }
    private void releaseAll(int actor){for(int x=8;x<=12;x++)release(actor,at(x,2,5));}
    private int holders(){int n=0;for(Segment s:segments.values())n+=s.holders.size();return n;}
    private int heldSections(){int n=0;for(Segment s:segments.values())if(!s.holders.isEmpty())n++;return n;}
    private int liveSections(){return segments.size();}
    private boolean isOccupied(BlockPos p){
        AABB volume=new AABB(p.getX()-.02,p.getY()-.02,p.getZ()-.02,p.getX()+1.02,p.getY()+2.02,p.getZ()+1.02);
        for(int i=0;i<builderIds.size();i++){
            Villager v=builder(i);
            if(v!=null&&v.getBoundingBox().intersects(volume))return true;
        }
        return observer.getBoundingBox().intersects(volume);
    }
    private boolean tryRetire(BlockPos pos){
        Segment s=segments.get(pos);
        if(s==null)return false;
        if(!s.holders.isEmpty()){
            removalDenied++;log("retire_denied_live_lease","cell",pos.toShortString(),"holders",Integer.toString(s.holders.size()));return false;
        }
        if(isOccupied(pos)){
            occupiedDenied++;log("retire_denied_body_in_volume","cell",pos.toShortString());return false;
        }
        if(!level.hasChunkAt(pos)){
            externalConflicts++;log("retire_denied_unloaded_chunk","cell",pos.toShortString());return false;
        }
        if(!level.getBlockState(pos).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get())){
            externalConflicts++;log("retire_denied_external_block","cell",pos.toShortString(),
                "actual",level.getBlockState(pos).getBlock().toString());return false;
        }
        if(!level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState()))return false;
        segments.remove(pos);retired++;
        log("section_retired","cell",pos.toShortString(),"remaining",Integer.toString(segments.size()),
            "removed_one_by_one","true");return true;
    }
    private boolean retireOne(){
        ArrayList<BlockPos> points=new ArrayList<>(segments.keySet());
        for(int i=points.size()-1;i>=0;i--){
            Segment s=segments.get(points.get(i));
            if(s!=null&&s.holders.isEmpty()&&!isOccupied(s.pos)&&
                level.getBlockState(s.pos).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get()))
                return tryRetire(s.pos);
        }
        return false;
    }
    private boolean reserveBridgeForAll(){
        for(int actor=0;actor<count();actor++)for(int x=8;x<=12;x++)
            if(!acquire(actor,at(x,2,5)))return false;
        return true;
    }
    private boolean sharedBlocksStillThere(){
        for(int x=8;x<=12;x++)if(!level.getBlockState(at(x,2,5)).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get()))return false;
        return true;
    }
    private boolean safeWorkers(){
        for(int i=0;i<builderIds.size();i++){
            Villager v=builder(i);
            if(v!=null){
                if(v.getX()>at(7,3,5).getX()+1.01&&v.getX()<at(13,3,5).getX()-.01)return false;
            }
        }
        return true;
    }
    private void paths(boolean opposite,boolean midAbort){
        List<Vec3> a=routes.get(0);a.clear();
        a.add(center(midAbort?10:14,3,5));a.add(center(6,3,5));a.add(center(6,3,3));
        List<Vec3> b=routes.get(1);b.clear();
        if(opposite){b.add(center(5,3,5));b.add(center(16,3,5));b.add(center(16,3,3));}
        else{b.add(center(14,3,5));b.add(center(5,3,5));b.add(center(5,3,3));}
    }
    private boolean walkOne(int i){
        Villager v=builder(i);if(v==null){finish("INCONCLUSIVE_BUILDER_MISSING_ON_ROUTE");return false;}
        List<Vec3> nodes=routes.get(i);
        if(nodeIndex[i]>=nodes.size())return true;
        Vec3 goal=nodes.get(nodeIndex[i]);
        BlockPos support=at((int)Math.floor(goal.x-anchor.getX()),2,5);
        if(support.getX()>=at(8,2,5).getX()&&support.getX()<=at(12,2,5).getX()){
            Segment s=segments.get(support);
            if(s==null||!s.holders.contains(i)||!level.getBlockState(support).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get())){
                finish("UNOWNED_SCAFFOLD_ROUTE_MOVEMENT_REFUSED");return false;
            }
        }
        Vec3 delta=goal.subtract(v.position());
        // The waypoint can be on a safe platform, but the intermediate positions
        // may be over a floorless span. Enforce support on EVERY movement tick.
        if(delta.length()>=.06){
            Vec3 next=v.position().add(delta.normalize().scale(Math.min(.105,delta.length())));
            int ix=(int)Math.floor(next.x-anchor.getX());
            if(ix>=8&&ix<=12){
                BlockPos stepping=at(ix,2,5);
                Segment active=segments.get(stepping);
                if(active==null||!active.holders.contains(i)||
                   !level.getBlockState(stepping).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get())){
                    finish("UNSUPPORTED_INTERMEDIATE_STEP_REFUSED");return false;
                }
            }
        }
        if(delta.length()<.06){nodeIndex[i]++;log("builder_node_arrived","builder",Integer.toString(i),
            "node_index",Integer.toString(nodeIndex[i]),"pos",xyz(v));return nodeIndex[i]>=nodes.size();}
        Vec3 before=v.position();
        Vec3 move=delta.normalize().scale(Math.min(.105,delta.length()));
        v.move(MoverType.SELF,move);
        double motion=v.position().distanceTo(before);
        maxMovement=Math.max(maxMovement,motion);
        if(motion<.014){finish("BUILDER_COLLISION_OR_STALL");return false;}
        if(motion>.16||Math.abs(v.getY()-(anchor.getY()+3))>.22){finish("BUILDER_MOVEMENT_OUT_OF_BOUNDS");return false;}
        controlledSteps++;actualMovementTicks++;
        if(controlledSteps%8==0)log("builder_movement","builder",Integer.toString(i),
            "tick",Integer.toString(age),"pos",xyz(v),"step",fmt(motion),
            "support_valid",Boolean.toString(sharedBlocksStillThere()));
        return false;
    }
    private boolean checkFixture(){
        if(!level.hasChunkAt(anchor))return false;
        for(var e:fixture.entrySet())if(!level.getBlockState(e.getKey()).equals(e.getValue()))return false;
        return true;
    }
    void tick(){
        if(done)return;
        if(rest>0){
            if(--rest==0){cleanup();test++;
                if(test>=TESTS.length){
                    runId=UUID.randomUUID().toString();log("suite_complete","tests",String.join(",",TESTS),
                        "outcomes",String.join(",",outcomes),"previous_passed_NB_tests_rerun","false",
                        "real_lift_verified","false");flush();done=true;
                    say("A3 SHARED_SCAFFOLD KLAR. Stang Minecraft for autoexport.");
                }else setup();
            }return;
        }
        if(pause++<PAUSE)return;
        if(!started){started=true;age=0;say(TESTS[test]+" startar.");log("observation_pause_ended");return;}
        age++;
        if(observer.level()!=level||!observer.isAlive()){finish("INCONCLUSIVE_OBSERVER_GONE");return;}
        if(!level.hasChunkAt(anchor)||!checkFixture()){finish("INCONCLUSIVE_FIXTURE_MUTATED");return;}
        // Natural mobs in the controlled lab are cleaned without disturbing any
        // named, tamed or citizen entity. Unknown visitors fail closed.
        pruneWildMobsInArena();
        int alien=level.getEntitiesOfClass(LivingEntity.class,area(anchor),e->e.isAlive()&&
            !e.getUUID().equals(observer.getUUID())&&!e.entityTags().contains(tag)).size();
        if(alien>0){foreignPresent+=alien;finish("INCONCLUSIVE_PROTECTED_MOB_ENTERED");return;}
        if(test==9){
            if(phase==0){
                if(!acquireAll(0)){finish("OCCUPANCY_BRIDGE_RESERVATION_FAILED");return;}
                routes.get(0).add(center(10,3,5));
                routes.get(0).add(center(6,3,5));
                routes.get(0).add(center(6,3,3));
                phase=1;
            }else if(phase==1){
                walkOne(0);
                if(nodeIndex[0]==1){
                    BlockPos p=at(10,2,5);
                    // Deliberately simulate a lost ledger entry while worker
                    // physically stands on the section. Body check must win.
                    release(0,p);
                    if(tryRetire(p)||occupiedDenied<1||
                        !level.getBlockState(p).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get())){
                        finish("OCCUPIED_SECTION_WAS_REMOVED");return;
                    }
                    protectedChecks++;
                    if(!acquire(0,p)){finish("OCCUPANCY_RESCUE_LEASE_FAILED");return;}
                    log("body_protected_then_lease_recovered","cell",p.toShortString());
                    phase=2;
                }
            }else if(phase==2){
                if(walkOne(0)){
                    finishedActors++;releaseAll(0);phase=10;
                }
            }
        }else if(test<=4){
            if(phase==0){
                if(!reserveBridgeForAll()){finish("SHARED_BRIDGE_RESERVATION_FAILED");return;}
                if(test==2)paths(true,false);else paths(false,test==3);
                phase=1;
                log("shared_bridge_reservation_complete","workers",Integer.toString(count()),
                    "total_claims",Integer.toString(holders()),"blocks",Integer.toString(liveSections()));
            }else if(test==0||test==4){
                // No travel needed for these separately isolated future-lease tests.
                if(phase==1){releaseAll(0);protectedChecks++;
                    if(tryRetire(at(10,2,5))||liveSections()!=5){finish("EARLY_SHARED_SCAFFOLD_REMOVAL");return;}
                    if(test==4)log("queued_builder_reservation_remains","builder","1","not_started","true");
                    phase=2;
                }else if(phase==2&&age>=45){releaseAll(1);phase=10;}
            }else{
                if(phase==1){
                    if(test==3&&nodeIndex[0]>=1&&!abortIssued){
                        abortIssued=true;
                        log("worker_a_abort_midspan","actor","0","remaining_builder_lease_count",Integer.toString(holders()));
                    }
                    if(walkOne(0)){
                        finishedActors++;releaseAll(0);
                        if(tryRetire(at(10,2,5))||liveSections()!=5){finish("SECOND_BUILDER_STRANDED");return;}
                        protectedChecks++;phase=2;log("first_builder_done_second_still_leased",
                            "remaining_claims",Integer.toString(holders()),"scaffold_intact",Boolean.toString(sharedBlocksStillThere()));
                    }
                }else if(phase==2){
                    if(walkOne(1)){
                        finishedActors++;releaseAll(1);phase=10;
                        log("second_builder_returned_safe","claims",Integer.toString(holders()),
                            "both_bodies_exist",Boolean.toString(builder(0)!=null&&builder(1)!=null));
                    }
                }
            }
        }else if(test==5){
            if(phase==0){
                if(!reserveBridgeForAll()){finish("RESERVATION_FAILED");return;}
                // Simulate a strictly foreign/edited world block in the middle.
                BlockPos p=at(10,2,5);
                if(!level.setBlockAndUpdate(p,Blocks.STONE_BRICKS.defaultBlockState())){finish("EDIT_INJECTION_FAILED");return;}
                phase=1;log("external_edit_injected","cell",p.toShortString(),"block","stone_bricks");
            }else if(phase==1){
                releaseAll(0);releaseAll(1);
                BlockPos p=at(10,2,5);
                if(tryRetire(p)||!level.getBlockState(p).is(Blocks.STONE_BRICKS)){finish("FOREIGN_EDIT_OVERWRITTEN");return;}
                externalEditPreserved=true;
                log("external_world_edit_preserved","cell",p.toShortString());
                // Only the simulator's OWN injected edit is explicitly reversed;
                // never use generic teardown to overwrite unknown world content.
                if(!level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState())){finish("TEST_EDIT_RESTORE_FAILED");return;}
                segments.remove(p); // externally changed segment was *not* deleted by generic teardown
                retired++;log("explicit_test_edit_restored", "cell",p.toShortString(),
                    "generic_teardown_did_not_overwrite", "true");
                phase=10;
            }
        }else if(test==6){
            if(phase==0){if(!reserveBridgeForAll()){finish("RESERVATION_FAILED");return;}phase=1;}
            else if(phase==1){
                Villager v=builder(0);
                if(v==null){finish("BUILDER_NOT_SPAWNED");return;}
                v.discard(); // single isolated lost-worker simulation
                releaseAll(1);
                if(tryRetire(at(10,2,5))||liveSections()!=5){finish("LOST_BUILDER_TRIGGERED_EARLY_REMOVAL");return;}
                protectedChecks++;phase=2;
                log("lost_builder_lease_retained_until_recovery","holders",Integer.toString(holders()));
            }else if(phase==2&&age>=45){
                // Explicit controller acknowledgement, not implicit entity disappearance.
                explicitRecovery=true;releaseAll(0);phase=10;
                log("lost_builder_recovered_by_controller","safe_revoke","true");
            }
        }else if(test==7){
            if(phase==0){if(!reserveBridgeForAll()){finish("RESERVATION_FAILED");return;}phase=1;}
            else if(phase==1){
                releaseAll(1);releaseAll(1);duplicateReleases+=0;
                releaseAll(2);releaseAll(3);
                if(tryRetire(at(10,2,5))){finish("EARLY_REMOVAL_WITH_ONE_OWNER");return;}
                protectedChecks++;releaseAll(0);phase=10;
            }
        }else if(test==8){
            if(phase==0){
                for(int x=3;x<=18;x++)for(int y=0;y<=1;y++)for(int z=3;z<=4;z++){
                    BlockPos p=at(x,y,z);
                    for(int i=0;i<4;i++)if(!acquire(i,p)){finish("BULK_RESERVATION_FAILED");return;}
                }
                if(created!=64||holders()!=256){finish("BULK_LEASE_COUNT_MISMATCH");return;}
                phase=1;log("bulk_shared_lease_set","sections","64","leases","256");
            }else if(phase==1){
                for(BlockPos p:new ArrayList<>(segments.keySet())){release(0,p);release(1,p);release(2,p);}
                if(retireOne()||liveSections()!=64){finish("BULK_EARLY_RETIREMENT");return;}
                protectedChecks++;for(BlockPos p:new ArrayList<>(segments.keySet()))release(3,p);
                phase=10;
            }
        }
        if(phase==10){
            if(holders()>0||!safeWorkers()){finish("UNSAFE_RECLAMATION_WHILE_DEPENDENTS_ACTIVE");return;}
            // One WORLD BLOCK per tick, never mass delete a shared platform.
            if(liveSections()>0){
                if(!retireOne()){finish("PROGRESSIVE_RECLAIM_STALLED");return;}
            }else finish(verdict());
        }
        if(age>=TIMEOUT)finish("TIMEOUT_SHARED_SCAFFOLD");
    }
    private String verdict(){
        if(liveSections()!=0||holders()!=0||retired!=created)return "SCAFFOLD_LEASE_OR_BLOCK_LEAK";
        if(maxMovement>.16)return "UNEXPECTED_BUILDER_JUMP";
        if(test==0)return protectedChecks>=1&&maxHolders==2&&removalDenied>=1
            ?"PASS_TWO_SHARED_LEASES_NO_EARLY_REMOVAL":"SHARED_LEASE_UNVERIFIED";
        if(test==1)return finishedActors==2&&actualMovementTicks>80&&maxHolders==2
            ?"PASS_TWO_BUILDERS_RETURN_SHARED_BRIDGE":"TWO_BUILDER_ROUTE_UNVERIFIED";
        if(test==2)return finishedActors==2&&actualMovementTicks>80&&maxHolders==2
            ?"PASS_OPPOSITE_BANK_SHARED_BRIDGE":"OPPOSITE_DIRECTION_UNVERIFIED";
        if(test==3)return finishedActors==2&&maxHolders==2&&protectedChecks>=1&&abortIssued
            ?"PASS_ABORT_FIRST_BUILDER_SECOND_RETURNS":"MULTI_ABORT_UNVERIFIED";
        if(test==4)return protectedChecks>=1&&removalDenied>=1
            ?"PASS_QUEUED_RESERVATION_NOT_PREMATURELY_RETIRED":"QUEUED_RESERVATION_UNVERIFIED";
        if(test==5)return externalEditPreserved&&externalConflicts>=1
            ?"PASS_EXTERNAL_EDIT_PRESERVED":"EXTERNAL_EDIT_UNVERIFIED";
        if(test==6)return explicitRecovery&&protectedChecks>=1
            ?"PASS_LOST_WORKER_LEASE_RECOVERY":"LOST_WORKER_RECOVERY_UNVERIFIED";
        if(test==7)return maxHolders==4&&duplicateReleases>=5&&protectedChecks>=1
            ?"PASS_FOUR_BUILDERS_IDEMPOTENT_LEASES":"FOUR_WAY_IDEMPOTENCY_UNVERIFIED";
        if(test==8)return created==64&&retired==64&&maxHolders==4&&protectedChecks>=1
            ?"PASS_64_BLOCKS_256_LEASES_ONE_BY_ONE_RETIRE":"BULK_OWNERSHIP_UNVERIFIED";
        return occupiedDenied>=1&&protectedChecks>=1&&finishedActors==1
            ?"PASS_PHYSICAL_BODY_OCCUPANCY_PREVENTS_REMOVAL":"BODY_OCCUPANCY_UNVERIFIED";
    }
    private void finish(String status){
        if(done||rest>0)return;
        if(ioError)status="INCONCLUSIVE_EVIDENCE_IO";
        outcomes[test]=status;
        log("stage_metrics","test",TESTS[test],"status",status,
            "ticks",Integer.toString(age),"builders_spawned",Integer.toString(builderIds.size()),
            "sections_created",Integer.toString(created),"sections_retired",Integer.toString(retired),
            "live_sections",Integer.toString(liveSections()),"live_lease_claims",Integer.toString(holders()),
            "max_leaseholders_per_section",Integer.toString(maxHolders),
            "lease_acquires",Integer.toString(acquired),"lease_releases",Integer.toString(released),
            "early_removal_denials",Integer.toString(removalDenied),"body_occupancy_denials",Integer.toString(occupiedDenied),
            "duplicate_release_count",Integer.toString(duplicateReleases),"foreign_edit_conflicts",Integer.toString(externalConflicts),
            "protected_check_count",Integer.toString(protectedChecks),"builder_trip_completions",Integer.toString(finishedActors),
            "builder_movement_ticks",Integer.toString(actualMovementTicks),"maximum_move_step",fmt(maxMovement),
            "abort_first_builder",Boolean.toString(test==3),"explicit_lost_worker_recovery",Boolean.toString(explicitRecovery),
            "wild_mobs_removed_in_arena",Integer.toString(foreignRemoved),"protected_mobs_skipped",Integer.toString(foreignSkipped),
            "foreign_entities_remaining",Integer.toString(foreignPresent),"real_lift_verified","false",
            "native_scaffold_blocks","true","progressive_world_retirement","true");
        log("result","test",TESTS[test],"status",status,"scope","D1_shared_scaffold_lease_precondition_not_final_integrated_lift");
        flush();say(TESTS[test]+": "+status);rest=REST;
    }
    private void cleanup(){
        // In a failed/inconclusive experiment, cleanup is still NOT a PASS.
        // Discard only builders created and tagged by this suite; never outsiders.
        for(int i=0;i<builderIds.size();i++){Villager v=builder(i);if(v!=null)v.discard();}
        builderIds.clear();
        int removedOnCleanup=0,foreignBlockLeft=0;
        for(Segment s:new ArrayList<>(segments.values())){
            BlockPos p=s.pos;
            if(level.hasChunkAt(p)&&level.getBlockState(p).is(A3NativeScaffoldBlocks.TEST_SCAFFOLD.get())){
                if(level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState()))removedOnCleanup++;
            }else foreignBlockLeft++;
        }
        forcedCleanup+=removedOnCleanup;segments.clear();
        for(var e:fixture.entrySet()){
            if(!level.hasChunkAt(e.getKey())){fixtureConflicts++;continue;}
            if(level.getBlockState(e.getKey()).is(e.getValue().getBlock())){
                level.setBlockAndUpdate(e.getKey(),Blocks.AIR.defaultBlockState());
            }else fixtureConflicts++;
        }
        fixture.clear();
        int droppedBefore=0;
        for(ItemEntity drop:level.getEntitiesOfClass(ItemEntity.class,area(anchor))){
            droppedBefore+=drop.getItem().getCount();drop.discard();
        }
        int invBefore=0,invAfter=0;
        for(int i=0;i<observer.getInventory().getContainerSize();i++)invBefore+=observer.getInventory().getItem(i).getCount();
        observer.getInventory().clearContent();observer.containerMenu.setCarried(ItemStack.EMPTY);
        for(int i=0;i<observer.getInventory().getContainerSize();i++)invAfter+=observer.getInventory().getItem(i).getCount();
        log("fixture_cleanup","forced_scaffold_blocks_removed",Integer.toString(removedOnCleanup),
            "unknown_block_preserved",Integer.toString(foreignBlockLeft),"fixture_conflicts",Integer.toString(fixtureConflicts),
            "drops_before",Integer.toString(droppedBefore),"drops_after",Integer.toString(level.getEntitiesOfClass(ItemEntity.class,area(anchor)).size()),
            "inventory_before",Integer.toString(invBefore),"inventory_after",Integer.toString(invAfter));flush();
    }
}
