package com.simblocktower.minecraft;

import com.simblocktower.core.*;
import com.simblocktower.core.ConstructionOrders.*;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/** Server-only, temporary construction access to an ALREADY BUILT lower lift
 * stop. A running car/fleet is never interrupted or disabled implicitly.
 * Access is reconstructed from durable paid jobs after a server restart;
 * no separate non-durable door owner may silently strand a Builder. */
final class ConstructionLiftAccess {
    private record Lease(UUID towerId,UUID jobId,int floor,int left,
                         RoomTemplate.Kind kind,int maxWorkY) {}
    private final Map<UUID,Lease> leases=new HashMap<>();
    void reset(){leases.clear();}
    boolean claims(Tower tower,ElevatorSystem.Shaft shaft){
        for(Lease l:leases.values())if(l.towerId().equals(tower.id)
            &&l.kind()==shaft.kind
            &&LiftConstruction.anchor(l.kind(),l.left())==shaft.anchorX)return true;
        return false;
    }
    private record Span(int firstX,int lastX){
        Span join(int x){return new Span(Math.min(firstX,x),Math.max(lastX,x));}
        boolean intersects(Room r){return firstX<=r.rightX()&&lastX>=r.leftX;}
    }
    /** For F0->F15 the nearest finished stop may be FIFTEEN floors below
     * the new landing. Do not require an adjacent built F14, nor scan the
     * thousands of paid Express cells once for every candidate room. */
    private static Room lowerStation(Tower tower,Job job){
        if(job.type!=Type.ELEVATOR)return null;
        Room linked=job.roomId==null?null:tower.rooms.get(job.roomId);
        RoomTemplate.Kind kind=job.liftKind!=null?job.liftKind:linked==null?null:linked.kind;
        HashMap<Integer,Span> covered=new HashMap<>();
        for(Cell cell:job.cells){
            int floor=Geometry.floorAt(tower.core.y(),cell.pos().y());
            if(floor<1)continue;
            covered.merge(floor,new Span(cell.pos().x(),cell.pos().x()),
                (a,b)->a.join(b.firstX()));
        }
        Room best=null;int nearest=Integer.MAX_VALUE;
        for(Room target:tower.rooms.values()){
            Span footprint=covered.get(target.floor);
            if(!target.kind.fleetElevator()||footprint==null||!footprint.intersects(target)
                ||(kind!=null&&kind!=target.kind))continue;
            for(Room lower:tower.rooms.values()){
                if(lower.kind!=target.kind||lower.leftX!=target.leftX
                    ||lower.floor>=target.floor||!LiftRoomContext.established(lower))continue;
                int distance=target.floor-lower.floor;
                if(distance<nearest){nearest=distance;best=lower;}
            }
        }
        return best;
    }
    private static boolean inactiveAndEmpty(Tower tower,Room lower,
                                         Collection<PhysicalLiftFleet> fleets){
        int anchor=LiftConstruction.anchor(lower.kind,lower.leftX);
        for(PhysicalLiftFleet fleet:fleets)if(fleet.towerId.equals(tower.id)
            &&fleet.shaft.kind==lower.kind&&fleet.shaft.anchorX==anchor)return false;
        for(ElevatorSystem.Shaft shaft:tower.shafts.values())if(shaft.kind==lower.kind
            &&shaft.anchorX==anchor&&shaft.cars.stream().anyMatch(c->c.fleetMaterialized))return false;
        return true;
    }
    private static Lease leaseFor(Tower tower,Job job,Room lower){
        int maxY=job.cells.stream().mapToInt(c->c.pos().y()).max()
            .orElse(Geometry.floorY(tower.core.y(),lower.floor)+4)+3;
        return new Lease(tower.id,job.id,lower.floor,lower.leftX,lower.kind,maxY);
    }
    /** Check the ENTIRE construction shaft, not only the F0 door. A crew
     * working at F15 must be able to return through its F0 entrance.
     * Unloaded tracked Builders conservatively hold the door open too. */
    private static boolean occupantsInside(ServerLevel level,Tower tower,Lease lease){
        int y=Geometry.floorY(tower.core.y(),lease.floor());
        AABB volume=new AABB(lease.left(),y,tower.frontZ(),
            lease.left()+lease.kind().width,lease.maxWorkY(),tower.frontZ()+14);
        for(Entity entity:level.getEntitiesOfClass(Entity.class,volume,Entity::isAlive))
            if(entity.isAlive())return true;
        // Only unloaded members of THIS job hold the lease. An unloaded
        // worker from an unrelated roof job elsewhere must not keep this
        // lift door open forever; visible foreign crews are caught by AABB.
        Job owner=tower.constructionJobs.get(lease.jobId());
        if(owner!=null&&owner.crewSlot>=0)
            for(int i=0;i<ConstructionCrew.BUILDERS_PER_ORDER;i++){
                UUID id=tower.constructionWorkers.get(owner.crewSlot*ConstructionCrew.BUILDERS_PER_ORDER+i);
                if(id!=null&&level.getEntity(id)==null)return true;
            }
        return false;
    }
    void tick(ServerLevel level,Collection<Tower> towers,Collection<PhysicalLiftFleet> fleets){
        Map<UUID,Tower> byId=new HashMap<>();
        for(Tower t:towers)byId.put(t.id,t);
        // Reacquire already-open construction doors following Save & Quit.
        // A completed job also needs one final safe closeout, but may not
        // reopen a closed door just because its receipt is still retained.
        for(Tower tower:towers)for(Job job:tower.constructionJobs.values()){
            if(leases.containsKey(job.id)||job.type!=Type.ELEVATOR)continue;
            Room lower=lowerStation(tower,job);
            if(lower==null||!inactiveAndEmpty(tower,lower,fleets))continue;
            int y=Geometry.floorY(tower.core.y(),lower.floor);
            var mode=LiftIronDoorActuator.mode(level,lower.leftX,y,tower.frontZ(),lower.kind);
            boolean active=!job.commissioned&&!job.complete();
            boolean hasCrew=job.crewSlot>=0
                &&tower.constructionWorkers.keySet().stream().anyMatch(slot->
                    slot/ConstructionCrew.BUILDERS_PER_ORDER==job.crewSlot);
            // An old retained receipt must not seize a door deliberately
            // opened by the player after that crew has gone home.
            if(mode==LiftIronDoorActuator.Mode.OPEN&&(active||hasCrew))
                leases.put(job.id,leaseFor(tower,job,lower));
        }
        // Reconcile an existing lease first. Closing is deferred until EVERY
        // observed actor has left, including a crew from a different order.
        for(var entry:new ArrayList<>(leases.entrySet())){
            Lease lease=entry.getValue();Tower tower=byId.get(lease.towerId());
            if(tower==null)continue;
            Job job=tower.constructionJobs.get(lease.jobId());
            if(job!=null&&!job.commissioned&&!job.complete())continue;
            // Several independently paid jobs may share ONE construction
            // entrance. A retiring lease cannot close a still active one's
            // door; release only the completed lease in that situation.
            boolean activeOther=leases.values().stream().anyMatch(other->{
                if(other.jobId().equals(lease.jobId())
                    ||!other.towerId().equals(lease.towerId())
                    ||other.floor()!=lease.floor()||other.left()!=lease.left()
                    ||other.kind()!=lease.kind())return false;
                Job pending=tower.constructionJobs.get(other.jobId());
                return pending!=null&&!pending.commissioned&&!pending.complete();
            });
            if(activeOther){leases.remove(entry.getKey());continue;}
            if(occupantsInside(level,tower,lease))continue;
            int y=Geometry.floorY(tower.core.y(),lease.floor());
            if(LiftIronDoorActuator.apply(level,lease.left(),y,tower.frontZ(),false,lease.kind()))
                leases.remove(entry.getKey());
        }
        // No physical car, no running fleet, a finished lower landing and a
        // DURABLE paid upper job are mandatory for opening a station.
        for(Tower tower:towers)for(Job job:tower.constructionJobs.values()){
            if(job.commissioned||job.complete()||leases.containsKey(job.id))continue;
            Room lower=lowerStation(tower,job);
            if(lower==null||!inactiveAndEmpty(tower,lower,fleets))continue;
            int y=Geometry.floorY(tower.core.y(),lower.floor);
            var mode=LiftIronDoorActuator.mode(level,lower.leftX,y,tower.frontZ(),lower.kind);
            if(mode!=LiftIronDoorActuator.Mode.CLOSED&&mode!=LiftIronDoorActuator.Mode.OPEN)continue;
            if(LiftIronDoorActuator.apply(level,lower.leftX,y,tower.frontZ(),true,lower.kind))
                leases.put(job.id,leaseFor(tower,job,lower));
        }
    }
}
