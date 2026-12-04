package com.simblocktower.minecraft;

import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.Tower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.*;

/** The user's 5x5 reception, protected by preflight and the existing core
 * geometry. Installation only happens after a fresh tower's atomic terrain
 * preparation. Older saves are never auto-remodelled.
 */
final class ReceptionLayout {
    private ReceptionLayout(){}
    static BlockPos at(Pos p){return new BlockPos(p.x(),p.y(),p.z());}
    static BlockState material(Tower t,ReceptionPlan.Cell cell){return switch(cell){
        case OAK_WALL->Blocks.SPRUCE_PLANKS.defaultBlockState();
        case CORNER_POST->(t.receptionStyle>=3?Blocks.SPRUCE_FENCE:Blocks.SPRUCE_PLANKS).defaultBlockState();
        case ENTRANCE_POST->Blocks.SPRUCE_LOG.defaultBlockState();
        case ENTRANCE_BEAM->Blocks.SPRUCE_PLANKS.defaultBlockState();
        case LOWER_COUNTER->Blocks.SPRUCE_PLANKS.defaultBlockState();
        case GATE_OPEN->Blocks.SPRUCE_FENCE_GATE.defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.EAST)
            .setValue(BlockStateProperties.OPEN,true);
        case REGISTER->SimBlockTowerMod.RECEPTION_BELL.get().defaultBlockState();
        case AVAILABLE_KEYS,RETURNED_KEYS->Blocks.BARREL.defaultBlockState();
        case ROOF->Blocks.QUARTZ_BLOCK.defaultBlockState();
        case LAMP->Blocks.SEA_LANTERN.defaultBlockState();
    };}
    /** The new tower registers the exact plan *without* placing all blocks in
     * one tick. R7.52 towers retain their original scheme as style 1; new
     * towers use style 3 (spruce + arches), which resumes after server restart. */
    static void installOnNewTower(ServerLevel level,Tower t){
        if(t.receptionBuilt)throw new IllegalStateException("Reception is already installed");
        if(t.entranceHalfWidth<5)throw new IllegalStateException("Reception requires the expanded starter land");
        // Register the new style only after validating a complete footprint.
        // Its entrance arches are part of the SAME durable builder plan.
        t.receptionStyle=3;
        var fixtures=ReceptionPlan.fixtures(t);
        try{for(var cell:fixtures){
            BlockPos p=at(cell.pos());
            if(!level.isInWorldBounds(p)||!level.hasChunkAt(p)||!level.getBlockState(p).isAir()
                ||level.getBlockEntity(p)!=null)
                throw new IllegalStateException("Reception conflicts with occupied cell "+p.toShortString());
        }}catch(RuntimeException failure){t.receptionStyle=0;throw failure;}
        // Only the blueprint is committed; the physical Builder performs
        // every entrance and reception block during the introduction.
        t.receptionBuilt=true;
    }
    static boolean complete(ServerLevel level,Tower t){
        if(!t.receptionBuilt)return false;
        if(t.receptionStyle<2)return true; // preserve earlier, player-built reception
        for(var c:ReceptionPlan.fixtures(t)){
            BlockPos at=at(c.pos());
            if(!level.hasChunkAt(at)||!level.getBlockState(at).is(material(t,c.kind()).getBlock()))return false;
        }
        return true;
    }
    private static boolean occupied(ServerLevel level,BlockPos p){
        return !level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,
            new net.minecraft.world.phys.AABB(p.getX(),p.getY(),p.getZ(),p.getX()+1,p.getY()+1,p.getZ()+1),
            net.minecraft.world.entity.Entity::isAlive).isEmpty();
    }
    private static final class Progress {
        int step;
        BlockPos lockedFixture,lockedStand,lastBuilt;
        List<BlockPos> route=List.of();
        final Map<BlockPos,Integer> blockedUntil=new HashMap<>();
        final Map<BlockPos,Integer> fixtureRetry=new HashMap<>();
    }
    private static final Map<UUID,Progress> progress=new HashMap<>();
    static void clearProgress(){progress.clear();}
    private static final int WALK_RETRY_STEPS=32;
    /** A reachable exterior or interior cell adjacent to the CURRENT fixture.
     * The Builder is never teleported inside the building site. Every candidate
     * must have a real supported route from its current physical position.
     */
    static List<BlockPos> workSites(ServerLevel level,Tower t,BlockPos target){
        int y=t.core.y()+1;
        ArrayList<BlockPos> result=new ArrayList<>();
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
            if(Math.max(Math.abs(dx),Math.abs(dz))!=1&&Math.max(Math.abs(dx),Math.abs(dz))!=2)continue;
            BlockPos p=new BlockPos(target.getX()+dx,y,target.getZ()+dz);
            if(p.getX()<t.minX||p.getX()>t.maxX||p.getZ()<t.frontZ()-1
                ||p.getZ()>t.frontZ()+Geometry.DEPTH||!GuidedWalk.supported(level,p))continue;
            // Only work from within two blocks of the actual fixture; no
            // imaginary remote repairs or build-through-walls.
            if(Math.abs(dx)>1||Math.abs(dz)>1)continue;
            result.add(p);
        }
        return result;
    }
    private static boolean moveOneStep(ServerLevel level,Villager worker,List<BlockPos> route,BlockPos stand){
        BlockPos current=worker.blockPosition();
        if(route.size()>1){
            // Center ONLY the axis perpendicular to travel. Centering the
            // movement axis each tick would oscillate forever between 0.50
            // and 0.33 of a block (the R7.53 freeze seen in the playtest).
            BlockPos next=route.get(1);
            if(next.getX()!=current.getX()&&Math.abs(worker.getZ()-(current.getZ()+.5))>.06)
                return GuidedWalk.step(level,worker,worker.getX(),current.getY(),current.getZ()+.5,.17);
            if(next.getZ()!=current.getZ()&&Math.abs(worker.getX()-(current.getX()+.5))>.06)
                return GuidedWalk.step(level,worker,current.getX()+.5,current.getY(),worker.getZ(),.17);
            return GuidedWalk.step(level,worker,next.getX()+.5,next.getY(),next.getZ()+.5,.17);
        }
        return GuidedWalk.step(level,worker,stand.getX()+.5,stand.getY(),stand.getZ()+.5,.17);
    }
    /** True if the worker has a physically reachable destination.  Blocked
     * positions/other NPCs are skipped; the builder continues other work and
     * retries after a cooldown, without a death/respawn reset.
     */
    private enum Approach { ARRIVED, MOVING, UNREACHABLE }
    private static Approach visit(ServerLevel level,Tower t,Villager worker,BlockPos target,Progress state){
        BlockPos from=worker.blockPosition();
        if(target.equals(state.lockedFixture)&&state.lockedStand!=null){
            if(worker.distanceToSqr(state.lockedStand.getX()+.5,state.lockedStand.getY(),
                state.lockedStand.getZ()+.5)<.17)return Approach.ARRIVED;
            List<BlockPos> path=state.route;
            if(path.contains(from)&&!path.isEmpty()&&GuidedWalk.supportedForRoute(level,path.getLast())){
                List<BlockPos> tail=path.subList(path.indexOf(from),path.size());
                if(moveOneStep(level,worker,tail,state.lockedStand))return Approach.MOVING;
            }
            state.lockedStand=null;state.route=List.of();
        }
        ArrayList<BlockPos> options=new ArrayList<>(workSites(level,t,target));
        options.sort(Comparator.comparingDouble(p->worker.distanceToSqr(p.getX()+.5,p.getY(),p.getZ()+.5)));
        for(BlockPos stand:options){
            if(state.blockedUntil.getOrDefault(stand,0)>state.step)continue;
            List<BlockPos> route=TowerVisitorTraffic.lobbyRoute(level,t,from,stand);
            if(route.isEmpty())continue;
            state.lockedFixture=target;state.lockedStand=stand;state.route=route;
            if(worker.distanceToSqr(stand.getX()+.5,stand.getY(),stand.getZ()+.5)<.17)return Approach.ARRIVED;
            if(moveOneStep(level,worker,route,stand))return Approach.MOVING;
            state.blockedUntil.put(stand,state.step+WALK_RETRY_STEPS);
            state.lockedStand=null;state.route=List.of();
        }
        return Approach.UNREACHABLE;
    }
    static boolean supportedFixture(ServerLevel level,Tower t,ReceptionPlan.Fixture fixture){
        BlockPos at=at(fixture.pos());
        // Every new course needs a real physical neighbor. Floor-level posts
        // ordinarily rest on GroundWorks' actual prepared foundation.
        // Never infer support from a paid blueprint or absolute-world-Y modulo.
        BlockPos below=at.below();
        if(level.hasChunkAt(below)&&!level.getBlockState(below).getCollisionShape(level,below).isEmpty())return true;
        for(Direction direction:List.of(Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST)){
            BlockPos n=at.relative(direction);
            if(level.hasChunkAt(n)&&!level.getBlockState(n).getCollisionShape(level,n).isEmpty())return true;
        }
        return false;
    }
    /** Step the original, persistent blueprint.  Arch posts and beams go
     * FIRST; only after both entrances can the 5x5 reception start.  Never
     * replace any non-air block, inventory or entity, including during repair.
     */
    static void builderStep(ServerLevel level,Tower t,Villager worker){
        if(t.receptionStyle<2||!t.receptionBuilt||worker==null||!worker.isAlive())return;
        Progress state=progress.computeIfAbsent(worker.getUUID(),unused->new Progress());state.step++;
        if(t.receptionCommissioned){
            // Completed once: Foreman walks home but NEVER rebuilds damaged
            // fixtures. Those belong exclusively to Maintenance from now on.
            BlockPos home=at(ReceptionPlan.station(t,"builder"));
            if(GuidedWalk.supported(level,home)&&worker.distanceToSqr(home.getX()+.5,home.getY(),home.getZ()+.5)>.17){
                List<BlockPos> route=TowerVisitorTraffic.lobbyRoute(level,t,worker.blockPosition(),home);
                if(!route.isEmpty())moveOneStep(level,worker,route,home);
            }
            return;
        }
        List<ReceptionPlan.Fixture> pending=new ArrayList<>(ReceptionPlan.fixtures(t));
        pending.sort(Comparator
            // Complete the closer entrance entirely before walking to the
            // opposite arch; sorting solely by Y made Foreman cross the
            // whole lobby for every vertical layer.
            .comparingInt((ReceptionPlan.Fixture c)->c.kind()==ReceptionPlan.Cell.ENTRANCE_POST||c.kind()==ReceptionPlan.Cell.ENTRANCE_BEAM?0:1)
            .thenComparingInt(c->c.kind()==ReceptionPlan.Cell.ENTRANCE_POST||c.kind()==ReceptionPlan.Cell.ENTRANCE_BEAM?
                Math.abs(c.pos().z()-t.frontZ()):0)
            .thenComparingInt(c->c.pos().y())
            .thenComparingInt(c->c.kind()==ReceptionPlan.Cell.CORNER_POST?0:1));
        // An arch is completed as a complete physical unit before the next
        // arch. Reception wall columns/adjacent roof then grow locally rather
        // than layer-by-layer back-and-forth. Never create unsupported roofs.
        List<ReceptionPlan.Fixture> unfinished=new ArrayList<>();
        for(var c:pending){
            BlockPos p=at(c.pos());
            if(!level.isInWorldBounds(p)||!level.hasChunkAt(p))continue;
            if(!level.getBlockState(p).is(material(t,c.kind()).getBlock()))unfinished.add(c);
        }
        int front=t.frontZ(),rear=t.frontZ()+Geometry.DEPTH-1;
        boolean frontPending=unfinished.stream().anyMatch(c->(c.kind()==ReceptionPlan.Cell.ENTRANCE_POST
            ||c.kind()==ReceptionPlan.Cell.ENTRANCE_BEAM)&&c.pos().z()==front);
        boolean rearPending=unfinished.stream().anyMatch(c->(c.kind()==ReceptionPlan.Cell.ENTRANCE_POST
            ||c.kind()==ReceptionPlan.Cell.ENTRANCE_BEAM)&&c.pos().z()==rear);
        List<ReceptionPlan.Fixture> ready=new ArrayList<>();
        for(var c:unfinished){
            boolean arch=c.kind()==ReceptionPlan.Cell.ENTRANCE_POST||c.kind()==ReceptionPlan.Cell.ENTRANCE_BEAM;
            if(frontPending&&(!arch||c.pos().z()!=front))continue;
            if(!frontPending&&rearPending&&(!arch||c.pos().z()!=rear))continue;
            if(!frontPending&&!rearPending&&arch)continue;
            BlockPos p=at(c.pos());
            BlockState found=level.getBlockState(p);
            if(!found.isAir()||level.getBlockEntity(p)!=null||occupied(level,p)
                ||state.fixtureRetry.getOrDefault(p,0)>state.step||!supportedFixture(level,t,c))continue;
            ready.add(c);
        }
        ReceptionPlan.Fixture chosen=null;
        if(state.lockedFixture!=null)
            for(var c:ready)if(at(c.pos()).equals(state.lockedFixture)){chosen=c;break;}
        if(chosen==null&&!ready.isEmpty()){
            if(state.lastBuilt==null){
                chosen=ready.get(Math.floorMod(Objects.hash(t.id,worker.getUUID()),ready.size()));
            }else{
                BlockPos origin=state.lastBuilt;
                chosen=ready.stream().min(Comparator.comparingInt((ReceptionPlan.Fixture c)->
                    c.pos().x()==origin.getX()&&c.pos().z()==origin.getZ()?0:1)
                    .thenComparingLong(c->Math.abs((long)c.pos().x()-origin.getX())
                        +Math.abs((long)c.pos().z()-origin.getZ())
                        +3*Math.abs((long)c.pos().y()-origin.getY()))).orElse(null);
            }
        }
        if(chosen!=null){
            BlockPos goal=at(chosen.pos());
            Approach approach=visit(level,t,worker,goal,state);
            if(approach==Approach.MOVING)return;
            if(approach==Approach.UNREACHABLE){
                state.fixtureRetry.put(goal,state.step+WALK_RETRY_STEPS);
                state.lockedFixture=null;state.lockedStand=null;state.route=List.of();return;
            }
            if(level.setBlock(goal,material(t,chosen.kind()),Block.UPDATE_ALL)){
                state.lastBuilt=goal;
            }
            state.lockedFixture=null;state.lockedStand=null;state.route=List.of();return;
        }
        if(complete(level,t)){
            t.receptionCommissioned=true;
            BlockPos home=at(ReceptionPlan.station(t,"builder"));
            if(GuidedWalk.supported(level,home)&&worker.distanceToSqr(home.getX()+.5,home.getY(),home.getZ()+.5)>.17){
                List<BlockPos> route=TowerVisitorTraffic.lobbyRoute(level,t,worker.blockPosition(),home);
                if(!route.isEmpty())moveOneStep(level,worker,route,home);
            }
        }
    }
    /** Exactly two actual barrels remain: Available Keys and Returned Keys.
     * No self-replenishing blueprint inventory exists. */
    static BarrelBlockEntity keyBarrel(ServerLevel level,Tower t,boolean returned){
        if(!t.receptionBuilt)return null;
        BlockPos location=at(ReceptionPlan.keys(t,returned));
        return level.hasChunkAt(location)&&level.getBlockEntity(location) instanceof BarrelBlockEntity b?b:null;
    }
    static boolean queueKey(ServerLevel level,Tower t,ItemStack key){
        BarrelBlockEntity barrel=keyBarrel(level,t,false);if(barrel==null)return false;
        for(int i=0;i<barrel.getContainerSize();i++)if(barrel.getItem(i).isEmpty()){
            barrel.setItem(i,key.copy());barrel.setChanged();return true;
        }
        return false;
    }
}
