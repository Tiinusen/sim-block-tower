package com.simblocktower.k3;

import com.simblocktower.neoforge.RoomMaterializationBarrier;
import com.simblocktower.neoforge.RoomMaterializationBarrier.Scope;
import static com.simblocktower.neoforge.RoomMaterializationBarrier.Channel.*;
import static com.simblocktower.neoforge.RoomMaterializationBarrier.NativeEvidence.*;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.function.*;

/** Disposable native-source stimuli. No direct writes into an armed volume: native game-mode
 * admission, actual explosion, scheduled fluid/falling ticks and a powered piston. These are
 * selected input paths, not a proof of universal vanilla closure or physical NPC service. */
final class K3MaterializationChallenges {
    private final K3OfficeFixture room;private final ServerPlayer player;private final BiConsumer<String,String> log;
    private final Map<UUID,ItemEntity> fixtureDrops=new HashMap<>();
    private UUID controlledDrop;private long refusalsBeforeBody,waitsBeforeBody;
    private final Set<Long> guardedChunks=new HashSet<>(),sent=new HashSet<>();
    private final BlockPos wall,door,blastWitness,fluidSource,fluidTarget,sandSource,sandTarget,piston,stone,power,pistonTarget;
    K3MaterializationChallenges(K3OfficeFixture room,ServerPlayer player,BiConsumer<String,String> log){
        this.room=room;this.player=player;this.log=log;
        wall=at(0,1,2);door=at(0,1,1);blastWitness=at(-2,1,1);
        fluidSource=at(2,2,-2);fluidTarget=at(2,2,-1);sandSource=at(3,7,2);sandTarget=at(3,4,2);
        piston=at(7,2,2);stone=at(6,2,2);power=at(8,2,2);pistonTarget=at(5,2,2);
        room.readback.expected().keySet().forEach(c->guardedChunks.add(key(c.x()>>4,c.z()>>4)));
    }
    private BlockPos at(int x,int y,int z){return new BlockPos(room.origin.x()+x,room.origin.y()+y,room.origin.z()+z);}
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    private static void require(boolean value,String why){if(!value)throw new IllegalStateException(why);}
    private boolean air(BlockPos p){return room.level.getBlockState(p).is(Blocks.AIR);}
    private boolean pendingExact(){var missing=new HashSet<com.simblocktower.foundation.core.Ids.CellKey>();var section=room.layout.profile().section();for(var t:room.rt.root.builds.pending(section.id()))missing.add(t.spec().cell());return missing.size()==2&&room.exact(missing);}
    void sent(LevelChunk chunk){if(chunk.getLevel()==room.level){var p=chunk.getPos();long k=key(p.x(),p.z());if(guardedChunks.contains(k))sent.add(k);}}
    void resetSendWitness(){sent.clear();}
    private void setOutside(BlockPos p,net.minecraft.world.level.block.state.BlockState state){
        var barrier=RoomMaterializationBarrier.forLevel(room.level);require(barrier!=null&&!barrier.covers(p),"fixture source intersects guard "+p);
        require(room.level.hasChunkAt(p),"fixture source chunk unavailable "+p);
        if(!room.level.getBlockState(p).equals(state))require(room.level.setBlock(p,state,3),"fixture source write refused "+p);
    }
    private List<ItemEntity> nearbyPlanks(){var c=blastWitness;return room.level.getEntitiesOfClass(ItemEntity.class,new AABB(c.getX()-5,c.getY()-5,c.getZ()-5,c.getX()+6,c.getY()+6,c.getZ()+6),e->e.getItem().getItem()==Items.OAK_PLANKS&&e.getItem().getCount()==1);}
    private void startExplosion(){
        setOutside(blastWitness,Blocks.OAK_PLANKS.defaultBlockState());var center=at(-1,1,1);var before=new HashSet<UUID>();nearbyPlanks().forEach(e->before.add(e.getUUID()));
        room.level.explode(null,center.getX()+.5,center.getY()+.5,center.getZ()+.5,3.0F,false,Level.ExplosionInteraction.TNT);
        // Only a new single plank from this synchronous disposable fixture action may be moved later.
        for(var e:nearbyPlanks())if(!before.contains(e.getUUID()))fixtureDrops.put(e.getUUID(),e);
        require(fixtureDrops.size()<=1,"unexpected blast drop multiplicity");
    }
    void createControlledBody(){
        // Explicit fixture input: a non-moving single item at the corridor edge, away from roof writes.
        var c=at(5,1,1);var e=new ItemEntity(room.level,c.getX()+.5,c.getY()+.25,c.getZ()+.5,new ItemStack(Items.OAK_PLANKS),0,0,0);
        e.setNoGravity(true);e.setNeverPickUp();require(room.level.addFreshEntity(e),"fixture item spawn refused");controlledDrop=e.getUUID();fixtureDrops.put(controlledDrop,e);refusalsBeforeBody=room.rt.port.refusals();waitsBeforeBody=room.rt.port.preflightWaits(com.simblocktower.foundation.world.WorldCellsPort.WriteReadiness.WAIT_BODY);
    }
    boolean proveBodyWait(Scope scope){
        long waits=room.rt.port.preflightWaits(com.simblocktower.foundation.world.WorldCellsPort.WriteReadiness.WAIT_BODY)-waitsBeforeBody;if(waits<16)return false;
        require(room.rt.port.refusals()==refusalsBeforeBody,"stable body wait entered actual setter");
        var pending=room.rt.root.builds.pending(room.layout.profile().section().id());
        require(pending.size()==2&&pending.stream().allMatch(t->room.rt.root.world.operation(t.work().operation()).filter(e->e.phase()==com.simblocktower.foundation.world.WorldMutationGateway.Phase.PREPARED).isPresent()),"stable body wait must retain original prepared operations");
        require(room.rt.port.writes()==0&&scope.current(),"body obstruction caused write or breach");
        if(room.rt.port.lastReadiness()!=com.simblocktower.foundation.world.WorldCellsPort.WriteReadiness.WAIT_BODY||!scope.lastRejoin().equals("WAIT_BODY"))throw new IllegalStateException("unexpected readiness: "+room.rt.port.lastReadiness()+"; rejoin="+scope.lastRejoin());
        var ids=scope.lastBlockingBodies();require(ids.contains(controlledDrop)&&ids.size()<=fixtureDrops.size()&&fixtureDrops.keySet().containsAll(ids),"unowned body in protected scope: "+ids);
        log.accept("AUTH_BODY_WAIT","actual WAIT_BODY; preflight waits="+waits+"; actual refusals=0; original writes=0; fixture blocker="+controlledDrop+"; blockers="+ids);
        // Diagnostic intervention only, never production cleanup. Preserve exact item identity and contents.
        for(var entry:fixtureDrops.entrySet()){
            var actual=room.level.getEntity(entry.getKey());if(actual==null){require(!entry.getKey().equals(controlledDrop),"controlled item vanished");continue;}
            require(actual==entry.getValue()&&actual instanceof ItemEntity item&&item.getItem().getItem()==Items.OAK_PLANKS&&item.getItem().getCount()==1,"fixture item identity or contents changed");
            var safe=entry.getKey().equals(controlledDrop)?at(8,1,-3):at(-5,1,3);require(room.level.hasChunkAt(safe),"fixture relocation chunk absent");actual.setPos(safe.getX()+.5,safe.getY()+.5,safe.getZ()+.5);actual.setDeltaMovement(0,0,0);
        }
        log.accept("AUTH_BODY_CLEARED","only identified fixture items relocated; no body exclusion; no writes");return true;
    }
    private void startPhysics(){
        for(var d:List.of(Direction.DOWN,Direction.WEST,Direction.EAST,Direction.NORTH))setOutside(fluidSource.relative(d),Blocks.STONE_BRICKS.defaultBlockState());
        setOutside(fluidSource,Blocks.WATER.defaultBlockState());room.level.scheduleTick(fluidSource,Fluids.WATER,1);
        setOutside(sandSource,Blocks.SAND.defaultBlockState());room.level.scheduleTick(sandSource,Blocks.SAND,1);
        setOutside(piston,Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING,Direction.WEST));
        setOutside(stone,Blocks.STONE_BRICKS.defaultBlockState());setOutside(power,Blocks.REDSTONE_BLOCK.defaultBlockState());
    }
    private void playerActions(Scope scope){
        long breaks=scope.refused(PLAYER_BREAK),uses=scope.refused(PLAYER_USE);
        player.gameMode.destroyBlock(wall);
        useDoor();
        require(scope.refused(PLAYER_BREAK)>breaks&&scope.refused(PLAYER_USE)>uses&&pendingExact(),"native player admission did not refuse both whole actions");
    }
    private void useDoor(){player.gameMode.useItemOn(player,room.level,ItemStack.EMPTY,InteractionHand.MAIN_HAND,new BlockHitResult(new Vec3(door.getX()+.5,door.getY()+.5,door.getZ()+.5),Direction.WEST,door,false));}
    void beforeProjection(K3RoomProbe run,Supplier<Scope> scope){
        run.step("native packet selection withheld before materialization",()->scope.get().refused(CHUNK_SEND)>0&&sent.isEmpty());
        run.action("native game-mode break and door use while guarded",()->playerActions(scope.get()));
        run.action("native explosion with outside witness",this::startExplosion);
        run.action("verify explosion affected-list refusal and outside effect",()->require(scope.get().evidence(OCCUPIED_EXPLOSION)>0&&air(blastWitness)&&pendingExact(),"explosion witness or guarded volume mismatch"));
        run.action("schedule actual sand fluid and powered piston outside guarded volume",this::startPhysics);
        run.step("natural falling fluid and piston reached guarded boundary",()->scope.get().refused(FALLING_ENTITY)>0&&scope.get().refused(FLUID_SPREAD)>0&&scope.get().evidence(RESOLVED_PISTON)>0);
        run.action("verify unchanged pending volume and retained native sources",()->{
            var s=scope.get();require(s.current()&&s.observedWrites()==0&&pendingExact()&&air(sandSource)&&room.level.getBlockState(fluidSource).is(Blocks.WATER)&&room.level.getBlockState(stone).is(Blocks.STONE_BRICKS)&&sent.isEmpty(),"source admission/volume before projection");
            log.accept("AUTH_NATIVE_GUARD","break="+s.refused(PLAYER_BREAK)+"; use="+s.refused(PLAYER_USE)+"; explosion="+s.refused(EXPLOSION_BLOCK)+"; falling="+s.refused(FALLING_ENTITY)+"; fluid="+s.refused(FLUID_SPREAD)+"; piston="+s.refused(PISTON)+"; send="+s.refused(CHUNK_SEND)+"; occupiedExplosion="+s.evidence(OCCUPIED_EXPLOSION)+"; resolvedPiston="+s.evidence(RESOLVED_PISTON)+"; baseline=exact; outsideExplosion=applied");
        });
    }
    void afterRelease(K3RoomProbe run,Supplier<Scope> scope){
        run.step("native sends resume after physical release",()->sent.equals(guardedChunks));
        run.action("native break succeeds after release; reset piston power",()->{require(scope.get().state()==RoomMaterializationBarrier.State.RELEASED,"release not committed");useDoor();require(room.level.getBlockState(door).equals(room.lower.setValue(DoorBlock.OPEN,true))&&room.level.getBlockState(door.relative(Direction.UP)).equals(room.upper.setValue(DoorBlock.OPEN,true)),"ordinary door use not restored");require(player.gameMode.destroyBlock(wall)&&air(wall),"ordinary break not restored");setOutside(power,Blocks.AIR.defaultBlockState());});
        run.action("retrigger same native piston",()->setOutside(power,Blocks.REDSTONE_BLOCK.defaultBlockState()));
        run.step("deferred native sand fluid and piston have actual effects",()->room.level.getBlockState(sandTarget).is(Blocks.SAND)&&room.level.getBlockState(fluidTarget).is(Blocks.WATER)&&room.level.getBlockState(pistonTarget).is(Blocks.STONE_BRICKS));
        run.action("record actual post-release effects",()->log.accept("AUTH_NATIVE_RELEASE","chunksSent="+sent.size()+"; break=applied; use=applied; sand=applied; fluid=applied; piston=applied"));
    }
}
