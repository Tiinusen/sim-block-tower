package com.simblocktower.a0;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ConcurrentHashMap;

/** Extra disposable probes; not production NPC, scaffold, fleet or scheduler code.
 * Callbacks only enqueue immutable observations. World reads occur in later server ticks. */
final class GuRuntime {
    static final String[] CASES={"GU1_REAL_ENTITY_TICKING_CONTROL","GU1_DATA_PRESENT_NOT_TICKING","GU3_PARTIAL_VOLUME_REFUSAL","GU2_TWO_BODY_CYCLE1","GU2_TWO_BODY_CYCLE2",
        "GU2_OFFSCREEN_NO_BODY_TICKS","GU6_CALLBACK_RECONCILE","GU6_STALE_BINDING_FENCE",
        "GU4_BODY_SUPPORT_REJOIN","GU4_OCCUPIED_SUPPORT_REFUSAL","GU7_INDEPENDENT_WORLD_PROGRESS","GU7_LOCAL_CONFLICT_ISOLATION","GU0_VANILLA_INGRESS_OBSERVED","GU0_VANILLA_CONFLICT_REFUSED","GU5_STALE_GENERATION","GU5_SECOND_REAL_MENU"};
    private static final class ProbeVillager extends Villager {
        ProbeVillager(ServerLevel level){super(EntityTypes.VILLAGER,level);}
        @Override public boolean isPushable(){return false;}
    }
    private record Signal(UUID uuid,String kind,long posted){}
    private final GuFixture f; private final GuEvidence log;
    private final String tag;
    private final BlockPos[] supports;
    private final UUID[] ids=new UUID[2];
    private final Villager[] oldBodies=new Villager[2];
    private final int[] joins=new int[2], leaves=new int[2], priorJoins=new int[2], priorLeaves=new int[2];
    private final long[] absentTicks=new long[2];
    private final Map<UUID,Long> ticks=new ConcurrentHashMap<>();
    private final Queue<Signal> signals=new ConcurrentLinkedQueue<>();
    private volatile long post;
    private int epoch=1,cycle; private boolean initialized,absent,controlReported,allAbsentNoTicks=true;
    private boolean callbackOk=true,staleOk=true,supportOk=true,occupiedRefusalOk=true; private int reboundCycles;
    private long lastLeftTicks=-1,lastRightTicks=-1;private int dataOnlyTicks;private boolean dataOnlyReported;
    private boolean remoteWritten,remoteTried;
    private final BlockPos[] dynamic;
    private boolean dynamicStarted,dynamicDone;private int dynamicAge;
    GuRuntime(GuFixture f,GuEvidence log){
        this.f=f;this.log=log;tag="sbt-gu-"+log.run;
        supports=new BlockPos[]{f.a[0].offset(-7,0,11),f.a[1].offset(5,0,11)};
        dynamic=new BlockPos[]{f.a[0].offset(0,0,10),f.a[1].offset(0,0,10)};
    }
    boolean setup(){
        for(BlockPos p:supports){if(!f.loaded(p)||!f.level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK))return false;
            for(int y=0;y<4;y++)if(!f.level.getBlockState(p.offset(0,y,0)).isAir())return false;}
        for(BlockPos p:dynamic){if(!f.loaded(p)||!f.level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK))return false;
            for(int y=0;y<5;y++)if(!f.level.getBlockState(p.offset(0,y,0)).isAir())return false;}
        if(!f.write(dynamic[0],Blocks.AIR.defaultBlockState(),Blocks.STONE_BRICKS.defaultBlockState()))return false;
        for(int i=0;i<2;i++){
            BlockPos p=supports[i];if(!f.write(p,Blocks.AIR.defaultBlockState(),Blocks.IRON_BLOCK.defaultBlockState()))return false;
            Villager v=new ProbeVillager(f.level);v.setPos(p.getX()+.5,p.getY()+1,p.getZ()+.5);
            v.setNoAi(true);v.setPersistenceRequired();v.addTag(tag);v.setCustomName(Component.literal("GU body witness "+i+" - leave alive"));
            ids[i]=v.getUUID();ticks.put(ids[i],0L);oldBodies[i]=v;
            if(!f.level.addFreshEntity(v))return false;
        }
        initialized=true;log.event("two_real_body_fixture","uuid_left",ids[0].toString(),"uuid_right",ids[1].toString(),"scope","STATIC_NO_AI_BODY_WITNESSES_NOT_NAVIGATION");return true;
    }
    private int index(UUID id){for(int i=0;i<2;i++)if(id.equals(ids[i]))return i;return -1;}
    // No world queries, no entity spawn, no synchronous waits in these callbacks.
    void signal(Entity e,String kind){if(e.level()!=f.level||index(e.getUUID())<0)return;signals.add(new Signal(e.getUUID(),kind,post));}
    void entityTick(Entity e){if(e.level()!=f.level||index(e.getUUID())<0)return;ticks.merge(e.getUUID(),1L,Long::sum);}
    void post(){
        post++;
        if(initialized){
            long left=ticks.getOrDefault(ids[0],0L),right=ticks.getOrDefault(ids[1],0L);
            if(f.allLoaded()&&left==lastLeftTicks&&right==lastRightTicks&&left>0&&right>0)dataOnlyTicks++;else dataOnlyTicks=0;
            if(!dataOnlyReported&&dataOnlyTicks>=10){dataOnlyReported=true;
                log.result("GU1_DATA_PRESENT_NOT_TICKING","PASS","BOTH_CHUNK_DATA_PRESENT_BUT_NO_OWNED_BODY_TICKS_FOR_10_SERVER_POSTS;NOT_CLIENT_VISIBILITY_PROOF");}
            lastLeftTicks=left;lastRightTicks=right;
        }
        // Skip the first Post after observation, then consume bounded observations only.
        for(int n=0;n<16;n++){
            Signal s=signals.peek();if(s==null||post-s.posted()<2)break;signals.poll();int i=index(s.uuid());if(i<0)continue;
            if(s.kind().equals("JOIN"))joins[i]++;else leaves[i]++;
            log.event("deferred_entity_observation","uuid",s.uuid().toString(),"kind",s.kind(),"post_delay",Long.toString(post-s.posted()));
        }
    }
    void loadedControl(){
        if(!initialized||controlReported)return;controlReported=true;
        boolean good=true;for(int i=0;i<2;i++)good&=ticks.getOrDefault(ids[i],0L)>0;
        log.result("GU1_REAL_ENTITY_TICKING_CONTROL",good?"PASS":"NOT_RUN","ACTUAL_ENTITY_TICK_POST_COUNTS="+ticks+";NOT_CLIENT_RENDER_OR_PATHFINDING");
    }
    void beginAbsent(int cycle){
        this.cycle=cycle;absent=true;epoch++;
        for(int i=0;i<2;i++){absentTicks[i]=ticks.getOrDefault(ids[i],0L);priorJoins[i]=joins[i];}
        log.event("body_epoch_invalidated","cycle",Integer.toString(cycle),"epoch",Integer.toString(epoch),"last_tick_counts",ticks.toString());
    }
    void absentTick(){
        if(!absent||!f.allAbsent())return;
        for(int i=0;i<2;i++)if(ticks.getOrDefault(ids[i],0L)!=absentTicks[i])allAbsentNoTicks=false;
        // A real independent world effect, only where the player has loaded a distant chunk.
        if(cycle==1&&!remoteTried){
            BlockPos p=f.away.offset(2,-2,2);
            if(f.loaded(p)){
                remoteTried=true;
                if(f.level.getBlockState(p).isAir()&&f.level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)){
                    remoteWritten=f.level.setBlock(p,Blocks.IRON_BLOCK.defaultBlockState(),3)&&f.level.getBlockState(p).is(Blocks.IRON_BLOCK)&&f.allAbsent();
                    log.result("GU7_INDEPENDENT_WORLD_PROGRESS",remoteWritten?"PASS":"FAIL","DISTANT_ACTUAL_WORLD_WRITE_WHILE_HOME_TWO_CHUNKS_ABSENT;NOT_PRODUCTION_SCHEDULER;pos="+GuFixture.xyz(p));
                }else log.result("GU7_INDEPENDENT_WORLD_PROGRESS","NOT_RUN","REMOTE_FIXTURE_NOT_EMPTY_NATURAL_GROUND");
            }
        }
    }
    private List<Villager> bodies(int i){
        BlockPos p=supports[i];return f.level.getEntitiesOfClass(Villager.class,new AABB(p.getX()-1,p.getY()-1,p.getZ()-1,p.getX()+2,p.getY()+5,p.getZ()+2),v->v.entityTags().contains(tag));
    }
    // Called only after stable loaded server ticks. A missing body is not permission to spawn one.
    boolean observeRejoin(int which){
        if(!initialized||!f.allLoaded()||!absent)return false;
        Villager[] current=new Villager[2];boolean support=true;
        for(int i=0;i<2;i++){
            List<Villager> list=bodies(i);
            if(list.size()!=1||!list.get(0).getUUID().equals(ids[i])||list.get(0)==oldBodies[i]||ticks.getOrDefault(ids[i],0L)<=absentTicks[i])return false;
            current[i]=list.get(0);BlockPos p=supports[i];
            support&=f.level.getBlockState(p).is(Blocks.IRON_BLOCK)&&Math.abs(current[i].getY()-(p.getY()+1))<.15;
            int before=f.writes();boolean allowed=canRetireOccupiedSupport(i,current[i]);
            occupiedRefusalOk&=!allowed&&before==f.writes()&&f.level.getBlockState(p).is(Blocks.IRON_BLOCK);
        }
        absent=false;reboundCycles++;
        for(int i=0;i<2;i++){
            callbackOk&=joins[i]>priorJoins[i]&&leaves[i]>priorLeaves[i];priorLeaves[i]=leaves[i];oldBodies[i]=current[i];
        }
        // An actual current entity is used for the binding check; the stale request is injected by the harness.
        staleOk&=!acceptBinding(epoch-1,current[0],0)&&acceptBinding(epoch,current[0],0)&&!acceptBinding(epoch,current[0],1);
        supportOk&=support;
        log.result(which==1?"GU2_TWO_BODY_CYCLE1":"GU2_TWO_BODY_CYCLE2","PASS","TWO_DISTINCT_UUIDS_NEW_INSTANCES_REAL_ENTITY_TICKS_AFTER_REJOIN;NO_RESPAWN_BY_PROBE;cycle="+which);
        log.event("rebind_observed","cycle",Integer.toString(which),"joins",Arrays.toString(joins),"leaves",Arrays.toString(leaves),"support_readback",Boolean.toString(support),"epoch",Integer.toString(epoch));
        return true;
    }
    // A retirement request sees a real body resting above the registered support.
    // A denied request does not call the world writer; this is not a native scaffold algorithm.
    private boolean canRetireOccupiedSupport(int i,Villager v){
        BlockPos p=supports[i];var box=v.getBoundingBox();
        boolean resting=box.maxX>p.getX()&&box.minX<p.getX()+1&&box.maxZ>p.getZ()&&box.minZ<p.getZ()+1&&Math.abs(box.minY-(p.getY()+1))<.15;
        return f.allLoaded()&&!resting;
    }
    void reportMissing(int which,boolean observed){
        if(observed||!initialized||!f.allLoaded())return;
        String detail="";boolean duplicate=false;
        for(int i=0;i<2;i++){List<Villager> list=bodies(i);duplicate|=list.size()>1||(list.size()==1&&!list.get(0).getUUID().equals(ids[i]));detail+=";i="+i+";count="+list.size()+";tick="+ticks.getOrDefault(ids[i],0L);}
        log.result(which==1?"GU2_TWO_BODY_CYCLE1":"GU2_TWO_BODY_CYCLE2",duplicate?"FAIL":"NOT_RUN","BODY_REBIND_OR_TICK_EVIDENCE_MISSING"+detail);
    }
    private boolean acceptBinding(int g,Villager v,int i){return !absent&&g==epoch&&v==oldBodies[i]&&v.getUUID().equals(ids[i]);}
    void startDynamic(){
        if(dynamicStarted||dynamicDone||!f.allLoaded())return;dynamicStarted=true;
        // A non-player vanilla gravity change from OUTSIDE the reserved target. Separate negative fixture.
        BlockPos source=dynamic[1].offset(0,3,0);
        if(!f.baseMatches(dynamic)||!f.write(source,Blocks.AIR.defaultBlockState(),Blocks.SAND.defaultBlockState())){
            dynamicDone=true;log.result("GU0_VANILLA_INGRESS_OBSERVED","NOT_RUN","DYNAMIC_FIXTURE_NOT_READY");
        }
    }
    void dynamicTick(){
        if(!dynamicStarted||dynamicDone||!f.allLoaded())return;
        dynamicAge++;
        if(f.level.getBlockState(dynamic[1]).is(Blocks.SAND)){
            dynamicDone=true;int before=f.writes();boolean refused=!f.project(dynamic)&&f.writes()==before&&f.level.getBlockState(dynamic[0]).is(Blocks.STONE_BRICKS)&&f.level.getBlockState(dynamic[1]).is(Blocks.SAND);
            log.result("GU0_VANILLA_INGRESS_OBSERVED","PASS","ACTUAL_GRAVITY_PLACED_SAND_IN_RESERVED_AIR;PLAYER_ONLY_FENCE_ASSUMPTION_FALSIFIED;DYNAMIC_PAIR_NOT_CERTIFIED");
            log.result("GU0_VANILLA_CONFLICT_REFUSED",refused?"PASS":"FAIL","NO_STALE_PAIR_WRITE;REAL_FALLEN_SAND_PRESERVED");
            BlockPos other=dynamic[0].offset(-2,0,0);
            if(refused&&f.loaded(other)&&f.level.getBlockState(other).isAir()&&f.level.getBlockState(other.below()).is(Blocks.GRASS_BLOCK)){
                boolean otherOk=f.write(other,Blocks.AIR.defaultBlockState(),Blocks.GLASS.defaultBlockState());
                log.result("GU7_LOCAL_CONFLICT_ISOLATION",otherOk?"PASS":"FAIL","ACTUAL_UNRELATED_CELL_WRITE_AFTER_VANILLA_CONFLICT;NOT_PRODUCTION_SCHEDULER");
            }
        }else if(dynamicAge>=100){dynamicDone=true;log.result("GU0_VANILLA_INGRESS_OBSERVED","NOT_RUN","FALLING_SAND_DID_NOT_REACH_TARGET_WITHIN_100_LOADED_TICKS;NO_SAFETY_INFERENCE");}
    }
    boolean dynamicDone(){return dynamicDone;}
    boolean guards(BlockPos p){return Arrays.asList(dynamic).contains(p)||Arrays.asList(supports).contains(p);}
    void finish(){
        log.result("GU2_OFFSCREEN_NO_BODY_TICKS",reboundCycles==2?(allAbsentNoTicks?"PASS":"FAIL"):"NOT_RUN","ACTUAL_ENTITY_TICK_POST_COUNTERS_STABLE_DURING_BOTH_ABSENT_INTERVALS");
        log.result("GU6_CALLBACK_RECONCILE",reboundCycles==2?(callbackOk?"PASS":"FAIL"):"NOT_RUN","TWO_JOIN_LEAVE_CYCLES;DEFERRED_SIGNALS;WORLD_READBACK_ON_LATER_POST;NOT_CHUNKEVENT_API_TEST");
        log.result("GU6_STALE_BINDING_FENCE",reboundCycles==2?(staleOk?"PASS":"FAIL"):"NOT_RUN","INJECTED_OLD_EPOCH_AND_WRONG_PERSON_REJECTED_AGAINST_REAL_REJOINED_BODY;NOT_NETWORK_PACKET");
        log.result("GU4_OCCUPIED_SUPPORT_REFUSAL",reboundCycles==2?(occupiedRefusalOk?"PASS":"FAIL"):"NOT_RUN","ACTUAL_BODY_AABB_REJECTS_INJECTED_SUPPORT_RETIRE_REQUEST_WITH_NO_WRITE;SOLID_SUPPORT_ONLY");
        log.result("GU4_BODY_SUPPORT_REJOIN",reboundCycles==2?(supportOk?"PASS":"FAIL"):"NOT_RUN","REAL_SOLID_SUPPORT_PRESERVED_AND_BODY_Y_READBACK;NOT_NATIVE_PASSABLE_SCAFFOLD_OR_FS4");
    }
}
