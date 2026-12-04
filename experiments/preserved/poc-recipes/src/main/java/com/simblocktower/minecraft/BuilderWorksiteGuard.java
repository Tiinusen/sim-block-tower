package com.simblocktower.minecraft;

import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.ConstructionOrders.Job;
import com.simblocktower.core.TowerWorld.Tower;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Proactive collision-box safety for a crew's paid, unbuilt cells.
 * Execution happens before the worker allocator; a standing builder may no
 * longer silently reserve an impossible block position for the whole job.
 * Movement and teleport are deliberately limited to known tower Builders.
 * Other staff/players are never secretly relocated by this guard. */
final class BuilderWorksiteGuard {
    private static final long WALK_TIMEOUT=100; // 5 s to reach a nearby escape
    private static final long MOVE_TIMEOUT=40; // 2 s with no meaningful move
    private static final int[][] AXES={{1,0},{-1,0},{0,1},{0,-1}};
    private record Escape(UUID jobId,BlockPos destination,long issuedAt,
                          long lastRealMovement,double oldX,double oldY,double oldZ) {}
    private record Footprint(int progressCount,Set<Pos> future,Set<Pos> removals){}
    private final NpcStallMonitor motion=new NpcStallMonitor();
    private final Map<UUID,Escape> escapes=new HashMap<>();
    /** Rebuild only after a block is really placed, not every server tick. */
    private final Map<UUID,Footprint> footprints=new HashMap<>();
    private Set<Pos> pending(Job job){
        Footprint old=footprints.get(job.id);
        if(old==null||old.progressCount()!=job.finished.size()){
            old=new Footprint(job.finished.size(),WorksiteObstructionPolicy.unfinishedSolidCells(job),
                WorksiteObstructionPolicy.unfinishedRemovals(job));
            footprints.put(job.id,old);
        }
        return old.future();
    }
    private Set<Pos> removals(Job job){pending(job);return footprints.get(job.id).removals();}
    private boolean hazard(Job job,double x,double y,double z){
        return WorksiteObstructionPolicy.near(pending(job),x,y,z)
            ||WorksiteObstructionPolicy.overFutureHole(removals(job),x,y,z);
    }
    /** Hazard ownership is per paid CELL, never tied to the villager's
     * original crew. A returning/idle Builder may block a completely
     * different paid job in the same tower. */
    private Job threatening(Job own,Collection<Job> all,double x,double y,double z){
        if(own!=null&&!own.commissioned&&!own.complete()&&hazard(own,x,y,z))return own;
        for(Job other:all)if(other!=own&&!other.commissioned&&!other.complete()
            &&hazard(other,x,y,z))return other;
        return null;
    }
    private boolean globalHazard(Collection<Job> all,double x,double y,double z){
        for(Job job:all)if(!job.commissioned&&!job.complete()&&hazard(job,x,y,z))return true;
        return false;
    }

    void reset(){motion.reset();escapes.clear();footprints.clear();}
    void retain(Set<UUID> living,Set<UUID> activeJobs){
        motion.retain(living);escapes.keySet().retainAll(living);
        footprints.keySet().retainAll(activeJobs);
    }
    void forget(UUID worker){motion.forget(worker);escapes.remove(worker);}

    /** Result true means this tick belongs to a safe escape and the job
     * allocator MUST NOT steer the same worker to its old work position. */
    boolean update(ServerLevel level,Tower tower,Job job,Villager actor,
                   long tick,TowerVisitorTraffic traffic,Runnable release){
        return update(level,tower,job,job==null?List.of():List.of(job),actor,tick,traffic,release);
    }
    boolean update(ServerLevel level,Tower tower,Job ownJob,Collection<Job> jobs,Villager actor,
                   long tick,TowerVisitorTraffic traffic,Runnable release){
        UUID id=actor.getUUID();
        // A boarding/operating cabin or stair is a controlled vertical trip.
        // Recovery cannot steal that passenger from the traffic engine.
        if(traffic.workerOnTransport(id)){
            motion.moved(id,actor.getX(),actor.getY(),actor.getZ(),tick);
            escapes.remove(id);return false;
        }
        Escape active=escapes.get(id);
        if(active!=null){
            Job escapeOwner=jobs.stream().filter(j->j.id.equals(active.jobId())
                &&!j.commissioned&&!j.complete()).findFirst().orElse(null);
            if(escapeOwner==null){escapes.remove(id);return false;}
            return follow(level,tower,escapeOwner,jobs,actor,tick,release,active);
        }
        boolean stationary=motion.stagnant(id,actor.getX(),actor.getY(),actor.getZ(),tick);
        if(!stationary)return false;
        Job job=threatening(ownJob,jobs,actor.getX(),actor.getY(),actor.getZ());
        if(job==null)return false;
        Set<Pos> future=pending(job);
        // A blocked hall request is not an ongoing cabin ride. Release only
        // this stationary Builder's non-boarding trip, then try to free it.
        if(traffic.workerAssigned(id)&&!traffic.abandonWorker(id))return false;
        BlockPos start=actor.blockPosition();
        ArrayList<BlockPos> places=new ArrayList<>();
        for(int d=2;d<=5;d++)for(int[] axis:AXES){
            int x=start.getX()+axis[0]*d,z=start.getZ()+axis[1]*d;
            if(!WorksiteObstructionPolicy.escapeDisplacement(start.getX(),start.getZ(),x,z))continue;
            for(int dy:new int[]{0,1,-1}){
                BlockPos candidate=new BlockPos(x,start.getY()+dy,z);
                if(safe(level,tower,job,jobs,actor,candidate,future))places.add(candidate);
            }
        }
        if(places.isEmpty())return false;
        BlockPos preferred=places.stream().min(Comparator
            .comparingInt((BlockPos p)->Math.abs(p.getY()-start.getY()))
            .thenComparingInt(p->p.getZ()==tower.frontZ()+Geometry.CORRIDOR_START_Z
                ||p.getZ()==tower.frontZ()+Geometry.CORRIDOR_END_Z?0:1)
            .thenComparingInt(p->Math.abs(p.getX()-start.getX())+Math.abs(p.getZ()-start.getZ())))
            .orElseThrow();
        // We prefer walking, but a worker already trapped inside a wall may
        // have no valid starting route. Do not wait a full minute to release
        // a paid obstruction when there is a safe nearby landing.
        // A Builder may START inside the future construction footprint.
        // Forbidding every intermediate near-footprint tile would prevent
        // walking out (the first legal cardinal step is still adjacent).
        // The final landing is safety-checked by safe(); intermediate route
        // cells require real-world physical collision clearance. No job
        // allocator may steer this Builder while the escape owns its tick.
        List<BlockPos> route=TowerLocalRouting.walk(level,tower,start,List.of(preferred),
            p->CrewStairWorksitePolicy.safe(tower,job,new Pos(p.getX(),p.getY(),p.getZ())));
        release.run();
        if(route.isEmpty()){
            if(teleport(level,tower,job,jobs,actor,preferred,future)){
                motion.moved(id,actor.getX(),actor.getY(),actor.getZ(),tick);
                return true;
            }
            return false;
        }
        escapes.put(id,new Escape(job.id,preferred,tick,tick,actor.getX(),actor.getY(),actor.getZ()));
        return follow(level,tower,job,jobs,actor,tick,release,escapes.get(id));
    }
    private boolean follow(ServerLevel level,Tower tower,Job job,Collection<Job> jobs,Villager actor,
                           long tick,Runnable release,Escape active){
        UUID id=actor.getUUID();
        Set<Pos> future=pending(job);
        BlockPos goal=active.destination();
        if(!safe(level,tower,job,jobs,actor,goal,future)){
            escapes.remove(id);return false;
        }
        if(actor.distanceToSqr(goal.getX()+.5,goal.getY(),goal.getZ()+.5)<.12*.12){
            escapes.remove(id);motion.moved(id,actor.getX(),actor.getY(),actor.getZ(),tick);
            release.run();return true;
        }
        double dx=actor.getX()-active.oldX(),dy=actor.getY()-active.oldY(),dz=actor.getZ()-active.oldZ();
        if(dx*dx+dy*dy+dz*dz>.55*.55)
            active=new Escape(active.jobId(),goal,active.issuedAt(),tick,actor.getX(),actor.getY(),actor.getZ());
        if(tick-active.lastRealMovement()>=MOVE_TIMEOUT||tick-active.issuedAt()>=WALK_TIMEOUT){
            if(teleport(level,tower,job,jobs,actor,goal,future)){
                escapes.remove(id);release.run();
                motion.moved(id,actor.getX(),actor.getY(),actor.getZ(),tick);
                return true;
            }
            escapes.remove(id);return false;
        }
        escapes.put(id,active);
        List<BlockPos> route=TowerLocalRouting.walk(level,tower,actor.blockPosition(),List.of(goal),
            p->CrewStairWorksitePolicy.safe(tower,job,new Pos(p.getX(),p.getY(),p.getZ())));
        if(route.isEmpty()){
            if(teleport(level,tower,job,jobs,actor,goal,future)){
                escapes.remove(id);release.run();motion.moved(id,actor.getX(),actor.getY(),actor.getZ(),tick);
            }
            return true;
        }
        GuidedWalk.followRoute(level,actor,route,.19);
        return true;
    }
    private boolean safe(ServerLevel level,Tower tower,Job job,Collection<Job> jobs,Villager actor,
                                BlockPos at,Set<Pos> future){
        if(at.getX()<tower.minX||at.getX()>tower.maxX||at.getZ()<tower.frontZ()
            ||at.getZ()>=tower.frontZ()+Geometry.DEPTH
            ||!GuidedWalk.supportedForRoute(level,at)
            ||!CrewStairWorksitePolicy.safe(tower,job,new Pos(at.getX(),at.getY(),at.getZ()))
            ||WorksiteObstructionPolicy.near(future,at.getX()+.5,at.getY(),at.getZ()+.5)
            ||globalHazard(jobs,at.getX()+.5,at.getY(),at.getZ()+.5))return false;
        AABB body=new AABB(at.getX()+.20,at.getY()+.001,at.getZ()+.20,
            at.getX()+.80,at.getY()+1.95,at.getZ()+.80);
        return level.noBlockCollision(actor,body)
            &&level.getEntitiesOfClass(Entity.class,body,e->e.isAlive()&&e!=actor).isEmpty();
    }
    private boolean teleport(ServerLevel level,Tower t,Job job,Collection<Job> jobs,Villager actor,
                                    BlockPos destination,Set<Pos> future){
        if(!safe(level,t,job,jobs,actor,destination,future))return false;
        // Teleport never invents a block, pays for a cell, or relocates an
        // entity without a stable, collision-tested floor under its feet.
        GuidedWalk.cancelTerrainStep(actor);
        actor.teleportTo(destination.getX()+.5,destination.getY(),destination.getZ()+.5);
        return true;
    }
}
