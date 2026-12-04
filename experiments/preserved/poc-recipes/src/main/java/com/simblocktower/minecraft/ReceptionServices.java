package com.simblocktower.minecraft;

import com.simblocktower.core.TowerWorld.Tower;
import com.simblocktower.core.Geometry;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.ReceptionPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import java.util.*;

/** Demo receptionist at a real, supported lobby position. The vanilla entity
 * persists its own identity; its immutable tower tag ensures a server reload
 * reuses the existing NPC instead of creating duplicates. Never force chunks
 * to load or assume an unloaded receptionist died. */
final class ReceptionServices {
    static final String PREFIX="sbt.reception.v1.";
    static final String CASHIER_PREFIX="sbt.cashier.v1.";
    private ReceptionServices(){}
    static String tag(Tower tower){return PREFIX+tower.id;}
    static String cashierTag(Tower tower){return CASHIER_PREFIX+tower.id;}
    static boolean isCashier(Entity actor){return actor!=null&&actor.entityTags().stream().anyMatch(s->s.startsWith(CASHIER_PREFIX));}
    static Tower cashierOwner(Entity actor,Map<UUID,Tower> towers){
        if(actor==null)return null;
        for(Tower t:towers.values())if(actor.entityTags().contains(cashierTag(t)))return t;
        return null;
    }
    static boolean isReception(Entity actor){return actor!=null&&actor.entityTags().stream().anyMatch(s->s.startsWith(PREFIX));}
    static Tower owner(Entity actor,Map<UUID,Tower> towers){
        if(actor==null)return null;
        for(Tower t:towers.values())if(actor.entityTags().contains(tag(t)))return t;
        return null;
    }
    static Villager find(ServerLevel l,Tower t){
        var b=new BlockPos(t.core.x(),t.core.y()+1,t.frontZ());
        AABB scan=new AABB(b.getX()-8,b.getY()-2,b.getZ()-3,
            b.getX()+9,b.getY()+4,b.getZ()+Geometry.DEPTH+3);
        for(Villager v:l.getEntitiesOfClass(Villager.class,scan,Entity::isAlive))if(v.entityTags().contains(tag(t)))return v;
        return null;
    }
    static Villager findCashier(ServerLevel l,Tower t){
        var b=new BlockPos(t.core.x(),t.core.y()+1,t.frontZ());
        AABB scan=new AABB(b.getX()-9,b.getY()-2,b.getZ()-3,
            b.getX()+10,b.getY()+4,b.getZ()+Geometry.DEPTH+3);
        for(Villager v:l.getEntitiesOfClass(Villager.class,scan,Entity::isAlive))
            if(v.entityTags().contains(cashierTag(t)))return v;
        return null;
    }
    /** Exterior entrance on the nearer Z side of this staff member's station.
     * No instant spawn inside the worksite; both arches leave a 3-wide opening.
     */
    static List<BlockPos> exteriorCandidates(Tower t,String role){
        Pos goal=ReceptionPlan.station(t,role);
        ArrayList<BlockPos> candidates=new ArrayList<>();
        for(int z:new int[]{t.frontZ()-1,t.frontZ()+Geometry.DEPTH})
            for(int dx:new int[]{0,1,-1})
                candidates.add(new BlockPos(t.core.x()+dx,t.core.y()+1,z));
        candidates.sort(Comparator.comparingInt(p->Math.abs(p.getZ()-goal.z())));
        return candidates;
    }
    /** Outside the lobby plot, naturally fallen snow layers can occupy the
     * exact Y+1 entrance landing in snowy biomes. Clear ONLY that superficial
     * snow at a verified, loaded, supported and otherwise unoccupied arrival
     * cell; never bulldoze player-authored solids, liquids or containers.
     */
    static boolean prepareExteriorLanding(ServerLevel level,Tower t,BlockPos p){
        if(p.getX()<t.minX||p.getX()>t.maxX||
           !(p.getZ()==t.frontZ()-1||p.getZ()==t.frontZ()+Geometry.DEPTH)||
           p.getY()!=t.core.y()+1||!level.hasChunkAt(p)||!level.isInWorldBounds(p))return false;
        if(GuidedWalk.supported(level,p))return true;
        if(!level.getBlockState(p).is(Blocks.SNOW)||!level.getFluidState(p).isEmpty()||
           level.getBlockEntity(p)!=null||!GuidedWalk.free(level,p.above())||
           !level.getBlockState(p.below()).isFaceSturdy(level,p.below(),net.minecraft.core.Direction.UP)||
           !level.getEntitiesOfClass(Entity.class,new AABB(p.getX(),p.getY(),p.getZ(),p.getX()+1,p.getY()+2,p.getZ()+1),Entity::isAlive).isEmpty())
            return false;
        return level.setBlock(p,Blocks.AIR.defaultBlockState(),3)&&GuidedWalk.supported(level,p);
    }
    private static boolean spawnExterior(ServerLevel l,Tower t,String role,String name,String tag){
        for(BlockPos p:exteriorCandidates(t,role))if(prepareExteriorLanding(l,t,p)&&spawnAt(l,t,p,name,tag))return true;
        return false;
    }
    static void walkCashierHome(ServerLevel level,Tower t){
        if(t.receptionStyle<3||!t.receptionCommissioned&&!ReceptionLayout.complete(level,t))return;
        Villager cashier=findCashier(level,t);
        if(cashier==null)return;
        BlockPos goal=at(ReceptionPlan.station(t,"cashier"));
        if(!GuidedWalk.supported(level,goal)||cashier.distanceToSqr(goal.getX()+.5,goal.getY(),goal.getZ()+.5)<.16)return;
        List<BlockPos> route=TowerVisitorTraffic.lobbyRoute(level,t,cashier.blockPosition(),goal);
        if(route.isEmpty())return;
        GuidedWalk.followRoute(level,cashier,route,.17);
    }
    private static boolean spawnAt(ServerLevel level,Tower t,BlockPos at,String name,String tag){
        if(!level.hasChunkAt(at)||!GuidedWalk.supported(level,at)
            ||!level.getEntitiesOfClass(Entity.class,new AABB(at.getX(),at.getY(),at.getZ(),at.getX()+1,at.getY()+2,at.getZ()+1),Entity::isAlive).isEmpty())return false;
        Villager npc=new Villager(EntityTypes.VILLAGER,level);
        ReceptionTrades.prepareMerchant(npc);
        npc.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);npc.setNoAi(true);
        npc.setCustomName(Component.literal(name));npc.setCustomNameVisible(true);
        npc.setPersistenceRequired();npc.addTag(tag);return level.addFreshEntity(npc);
    }
    static void ensure(ServerLevel level,Tower t){
        if(!level.hasChunkAt(new BlockPos(t.core.x(),t.core.y(),t.core.z())))return;
        // Do not spawn a duplicate when a nearby reception chunk is unloaded.
        for(int dx:new int[]{-10,10})for(int dz:new int[]{-8,8})
            if(!level.hasChunkAt(new BlockPos(t.core.x()+dx,t.core.y()+1,t.core.z()+dz)))return;
        Villager builder=find(level,t);
        if(builder!=null){
            if(!"Foreman".equals(builder.getCustomName()==null?"":builder.getCustomName().getString()))
                builder.setCustomName(Component.literal("Foreman"));
        }else if(t.receptionStyle>=3){
            spawnExterior(level,t,"builder","Foreman",tag(t));
        }else if(t.receptionBuilt){
            spawnAt(level,t,at(ReceptionPlan.station(t,"builder")),"Foreman",tag(t));
        }else{
            int y=t.core.y()+1;
            for(int dx:new int[]{3,-3,4,-4,2,-2}){
                BlockPos at=new BlockPos(t.core.x()+dx,y,t.frontZ()+10);
                if(spawnAt(level,t,at,"Foreman",tag(t)))break;
            }
        }
        // Clerk and cashier are not staffed until Builder has actually
        // finished the physical introduction; old layouts are unchanged.
        if(!t.receptionCommissioned&&!ReceptionLayout.complete(level,t))return;
        if(findCashier(level,t)==null){
            if(t.receptionStyle>=3)spawnExterior(level,t,"cashier","Cashier",cashierTag(t));
            else if(t.receptionBuilt)spawnAt(level,t,at(ReceptionPlan.station(t,"cashier")),"Cashier",cashierTag(t));
            else for(int dx:new int[]{-4,-5,4,5}){
                BlockPos at=new BlockPos(t.core.x()+dx,t.core.y()+1,t.frontZ()+10);
                if(spawnAt(level,t,at,"Cashier",cashierTag(t)))break;
            }
        }
    }
    private static BlockPos at(com.simblocktower.core.Geometry.Pos p){return new BlockPos(p.x(),p.y(),p.z());}
    /** Optional 3-wide physical desk for demos. Must be explicitly requested:
     * occupied/player-authored cells are never overwritten and staff can stand
     * behind it. No changes to the reserved central treasury or corridor. */
    static int placeDesk(ServerLevel level,Tower t){
        List<BlockPos> sites=new ArrayList<>();int y=t.core.y()+1;
        for(int dx:new int[]{1,2,3}){
            BlockPos p=new BlockPos(t.core.x()+dx,y,t.frontZ()+12);
            if(p.getX()>t.maxX||p.getX()<t.minX||!level.hasChunkAt(p)||!level.getBlockState(p).isAir()
                ||level.getBlockEntity(p)!=null||!level.getBlockState(p.below()).isFaceSturdy(level,p.below(),net.minecraft.core.Direction.UP))
                throw new IllegalStateException("Reception desk needs three empty supported blocks; do not overwrite existing builds");
            if(!level.getEntitiesOfClass(Entity.class,new AABB(p.getX(),p.getY(),p.getZ(),p.getX()+1,p.getY()+2,p.getZ()+1),Entity::isAlive).isEmpty())
                throw new IllegalStateException("Move people away from the reception counter before constructing");
            sites.add(p);
        }
        // A failed world mutation must not leave a half-built counter behind.
        List<BlockPos> built=new ArrayList<>();
        try{
            for(BlockPos p:sites){
                if(!level.setBlock(p,Blocks.QUARTZ_SLAB.defaultBlockState(),3))
                    throw new IllegalStateException("Cannot place reception counter");
                built.add(p);
            }
        }catch(RuntimeException failure){
            Collections.reverse(built);
            for(BlockPos p:built){
                // A new foreign block could have appeared due to another
                // listener. Never overwrite it during rollback.
                if(level.getBlockState(p).is(Blocks.QUARTZ_SLAB))
                    level.setBlock(p,Blocks.AIR.defaultBlockState(),3);
            }
            throw failure;
        }
        return sites.size();
    }
}
