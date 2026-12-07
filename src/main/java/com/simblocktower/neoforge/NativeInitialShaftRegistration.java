package com.simblocktower.neoforge;

import com.simblocktower.foundation.InitialShaftCommissioning;
import com.simblocktower.foundation.lift.InitialShaftGeometry.*;
import com.simblocktower.foundation.journal.AsyncCommandLane;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import java.util.*;

/** Save-local first-shaft watch, before a registered car or station presence exists.
 * No force load, placement, direct ownership claim or driver installation. */
public final class NativeInitialShaftRegistration implements AutoCloseable {
    private final ServerFoundationRuntime runtime;
    private final InitialShaftCommissioning commissioning;
    private final Plan plan;
    private final NeoForgeCellPort.WatchLease watch;
    private final long prepared;
    private final Thread owner=Thread.currentThread();
    private boolean closed;
    private AsyncCommandLane.Ticket<Boolean> ticket;
    NativeInitialShaftRegistration(ServerFoundationRuntime runtime,InitialShaftCommissioning commissioning,Plan plan){
        this.runtime=runtime;this.commissioning=commissioning;this.plan=plan;prepared=runtime.posts();
        watch=runtime.port.retainAll(plan.cells());
    }
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("shaft registration owner only");}
    /** Explicit single submission after a real later Post. Failed or closed scopes
     * require caller disposition; no permanent positive receipt is cached. */
    public Optional<AsyncCommandLane.Ticket<Boolean>> tryRegister(){return tryRegister(false);}
    public Optional<AsyncCommandLane.Ticket<Boolean>> tryRegisterFromConstruction(){return tryRegister(true);}
    private Optional<AsyncCommandLane.Ticket<Boolean>> tryRegister(boolean construction){
        owner();if(closed||ticket!=null||runtime.posts()<=prepared||!runtime.lane.idle()||!watch.allMayReadEntityCells())return Optional.empty();
        var result=construction?commissioning.inspectConstructionHandover(plan.proposal(),runtime.port,this::clear):commissioning.inspect(plan.proposal(),runtime.port,this::clear);
        if(result.status()!=InitialShaftCommissioning.Status.READY)return Optional.empty();
        var submitted=runtime.lane.submit(()->{
            if(closed)throw new IllegalStateException("first shaft observation closed");
            return construction?commissioning.planRegisterConstruction(plan.proposal(),runtime.port,this::clear):commissioning.planRegister(plan.proposal(),runtime.port,this::clear);
        });
        submitted.ifPresent(t->ticket=t);return submitted;
    }
    private boolean clear(Plan current){
        return !closed&&plan.equals(current)&&watch.allMayReadEntityCells()&&clearLoaded(runtime,current);
    }
    static boolean clearLoaded(ServerFoundationRuntime runtime,Plan current){
        if(!runtime.port.noBlockEntities(current.cells()))return false;
        var b=current.volume();
        // Include the complete observed door cells and a small body-contact margin.
        double minX=b.minX(),minZ=b.minZ(),maxX=b.maxX(),maxZ=b.maxZ();
        for(var c:current.cells()){minX=Math.min(minX,c.x());minZ=Math.min(minZ,c.z());maxX=Math.max(maxX,(long)c.x()+1);maxZ=Math.max(maxZ,(long)c.z()+1);}
        return runtime.level().getEntitiesOfClass(Entity.class,new AABB(minX-.03,b.minY()-.03,minZ-.03,maxX+.03,b.maxY()+.05,maxZ+.03),e->true).isEmpty();
    }
    /** Closing before planning cancels authorization, not an already persisted frame. */
    @Override public void close(){owner();if(!closed){closed=true;watch.close();}}
}
