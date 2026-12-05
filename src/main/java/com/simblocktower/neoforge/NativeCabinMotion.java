package com.simblocktower.neoforge;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.Transition;
import com.simblocktower.foundation.lift.CabinGeometry;
import com.simblocktower.foundation.lift.StationDoor;
import com.simblocktower.foundation.lift.CabinGeometry.*;
import com.simblocktower.foundation.lift.LiftFleet;
import com.simblocktower.foundation.lift.LiftStepper;
import com.simblocktower.foundation.lift.LiftTypes.Phase;
import com.simblocktower.foundation.lift.LiftTypes.Action;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.world.WorldCellsPort.*;
import net.minecraft.world.entity.MoverType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Explicit loaded carrier integration candidate. Not a scheduler, pose register, door
 * authority or EvidencePort. Only the existing gateway can invoke the physical operation.
 * No default install: native PlayerCarrier and complete recovery acceptance are still required. */
public final class NativeCabinMotion implements LiftStepper.MotionPort, AutoCloseable {
    private final ServerFoundationRuntime runtime;
    private final NativeStationPresence presence;
    private final NativeCabinReadback read;
    private final Palette palette;
    private final UUID service;
    private final Thread owner=Thread.currentThread();
    private boolean closed;
    NativeCabinMotion(ServerFoundationRuntime runtime,NativeStationPresence presence,UUID service,Palette palette){
        this.runtime=runtime;this.presence=presence;this.service=service;this.palette=palette;
        read=new NativeCabinReadback(runtime,presence,service,palette);
    }
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("carrier owner only");}
    /** Caller submits through the runtime command lane. Re-derive authority on every invocation;
     * do not infer position from elapsed time or a cached successful write. */
    public Transition<WorldMutationGateway.Result> planStep(Action action,Pose from){
        owner();if(closed||runtime.root.lifts.car(action.car()).filter(c->c.service().equals(service)).isEmpty())return pending("CARRIER_SCOPE_UNAVAILABLE");
        var group=runtime.root.carrierGroup(action,from,palette).orElse(null);
        return group==null?pending("CARRIER_GROUP_AUTHORITY_WAIT"):runtime.root.world.planGroupAdvance(group,new StepPort(action,from));
    }
    private static Transition<WorldMutationGateway.Result> pending(String reason){return Transition.done(new WorldMutationGateway.Result(WorldMutationGateway.Code.PENDING,reason));}
    private static Optional<Transition<LiftFleet.Result>> waiting(String reason){return Optional.of(Transition.done(new LiftFleet.Result(LiftFleet.Outcome.WAITING,reason)));}
    /** Derive the outstanding physical step from the already durable original receipts.
     * No transient/durable duplicate car pose. Bounded by actual shaft height in this
     * vanilla-height overworld candidate. Only full matching target readback delegates
     * to the independent Fleet ARRIVE evidence. */
    @Override public Optional<Transition<LiftFleet.Result>> planMoving(Action action){
        owner();var cursor=cursor(action);
        if(cursor==null)return waiting("CARRIER_ITINERARY_OR_AUTHORITY_WAIT");
        if(cursor.destination())return destinationObserved(action)?Optional.empty():waiting("CARRIER_DESTINATION_READBACK_WAIT");
        return movingTransition(cursor.original()!=null&&cursor.original().phase()==WorldMutationGateway.Phase.QUARANTINED?reopen(action,cursor.pose()):planStep(action,cursor.pose()));
    }
    private record Cursor(Pose pose,WorldMutationGateway.GroupEntry original,boolean destination){}
    private Cursor cursor(Action a){
        var car=runtime.root.lifts.car(a.car()).orElse(null);
        if(closed||car==null||!service.equals(car.service())||car.phase()!=Phase.MOVING||!runtime.root.lifts.action(car.id()).filter(a::equals).isPresent())return null;
        var s=runtime.root.lifts.service(service).orElseThrow();var pose=new Pose(s.station(car.station()).height(),8);long span=Math.abs((long)s.station(car.target()).height()-pose.feetY());if(span>512)return null;
        for(int i=0;i<=span+16;i++){
            var next=CabinGeometry.next(s,car,pose);
            if(next.isEmpty())return new Cursor(pose,null,true);
            var original=runtime.root.world.group(CabinGeometry.stepId(car.id(),car.revision(),pose)).orElse(null);
            if(original==null||original.phase()!=WorldMutationGateway.Phase.VERIFIED)return new Cursor(pose,original,false);
            if(!original.intent().command().equals(CabinGeometry.command(pose,palette)))return null;
            pose=next.get();
        }return null;
    }
    NativeCabinReadback observations(){owner();return read;}
    private boolean destinationObserved(Action a){
        var car=runtime.root.lifts.car(a.car()).orElseThrow();
        return read.destination(a).status()==NativeCabinReadback.Status.MATCH&&read.doorObserved(a,car.station(),false)&&read.doorObserved(a,car.target(),false);
    }
    boolean arrivalObserved(Action a){owner();var cursor=cursor(a);return cursor!=null&&cursor.destination()&&destinationObserved(a);}
    /** Rejoin only at the fully observed receipt-derived deck, never an attempted or
     * ambiguous step. This opens a new client handshake, not a physical receipt. */
    boolean rearmSafe(Action a,com.simblocktower.foundation.lift.LiftTypes.Ticket ticket,ServerPlayer player){
        owner();var c=cursor(a);return c!=null&&(c.original()==null||c.original().phase()==WorldMutationGateway.Phase.PREPARED)&&read.rearmAt(a,c.pose(),c.original()==null?null:c.original().intent().id(),ticket,player);
    }
    /** Door work shares this action's ordinary driver round. No phase advancement
     * until a real group receipt AND a fresh matching readback exist. */
    @Override public Optional<Transition<LiftFleet.Result>> planDock(Action a){
        owner();var car=runtime.root.lifts.car(a.car()).orElse(null);
        if(closed||car==null||!service.equals(car.service())||!runtime.root.lifts.doorAuthority(a))return waiting("DOOR_AUTHORITY_WAIT");
        boolean open=a.phase()==Phase.OPENING;
        var original=runtime.root.world.group(StationDoor.id(a)).orElse(null);
        if(original!=null&&original.phase()==WorldMutationGateway.Phase.VERIFIED){
            return read.stationary(a).status()==NativeCabinReadback.Status.MATCH&&read.doorObserved(a,car.station(),open)?Optional.empty():waiting("DOOR_FRESH_READBACK_WAIT");
        }
        boolean recovery=original!=null&&original.phase()==WorldMutationGateway.Phase.QUARANTINED;
        var group=runtime.root.stationDoorGroup(a,recovery).orElse(null);if(group==null)return waiting("DOOR_GROUP_AUTHORITY_WAIT");
        var port=new CellGroup.Port(){
            public Observation observe(CellKey key){return runtime.port.observe(key);}
            public boolean ready(CellGroup g,Map<CellKey,Observation> observed){return read.stationary(a).status()==NativeCabinReadback.Status.MATCH&&runtime.port.doorCellsReady(g,observed);}
            public WriteResult compareWrite(CellGroup g,Map<CellKey,Observation> observed){
                if(!ready(g,observed))return WriteResult.REFUSED_NO_WRITE;
                var result=runtime.port.doorWrite(g,observed);
                System.out.println("SBT_STATION_DOOR operation="+g.id().value()+" car="+a.car()+" station="+car.station()+" phase="+a.phase()+" cells="+g.cells()+" result="+result+" post="+runtime.posts());
                return result;
            }
        };
        return movingTransition(recovery?runtime.root.world.planReopenRestoredGroup(group,port):runtime.root.world.planGroupAdvance(group,port));
    }
    /** Demand-driven removal/revival of an EMPTY car. Like a carrier step, this
     * is one original group with durable intent, fresh preflight and final readback. */
    @Override public Optional<Transition<LiftFleet.Result>> planDockLifecycle(Action a){
        owner();var car=runtime.root.lifts.car(a.car()).orElse(null);
        if(closed||car==null||!service.equals(car.service())||!runtime.root.lifts.dockLifecycleAuthority(a))return waiting("DOCK_LIFECYCLE_AUTHORITY_WAIT");
        var original=runtime.root.world.group(CabinGeometry.lifecycleId(a)).orElse(null);
        if(original!=null&&original.phase()==WorldMutationGateway.Phase.VERIFIED)return lifecycleObserved(a)?Optional.empty():waiting("DOCK_LIFECYCLE_READBACK_WAIT");
        boolean recovery=original!=null&&original.phase()==WorldMutationGateway.Phase.QUARANTINED;
        var group=runtime.root.dockLifecycleGroup(a,palette,recovery).orElse(null);if(group==null)return waiting("DOCK_LIFECYCLE_GROUP_WAIT");
        boolean park=a.phase()==Phase.PARKING;int deck=runtime.root.lifts.service(service).orElseThrow().station(car.station()).height()-1;
        var port=new CellGroup.Port(){
            public Observation observe(CellKey key){return runtime.port.observe(key);}
            public boolean ready(CellGroup g,Map<CellKey,Observation> observed){return read.lifecycleObserved(a,park)&&runtime.port.carrierCellsReady(g,observed);}
            public WriteResult compareWrite(CellGroup g,Map<CellKey,Observation> observed){
                if(!ready(g,observed))return WriteResult.REFUSED_NO_WRITE;
                var result=runtime.port.carrierWrite(g,observed,deck,deck,()->true,()->read.lifecycleObserved(a,!park));
                System.out.println("SBT_DOCK_LIFECYCLE operation="+g.id().value()+" car="+a.car()+" station="+car.station()+" phase="+a.phase()+" cells="+g.cells().size()+" result="+result+" post="+runtime.posts());
                return result;
            }
        };
        return movingTransition(recovery?runtime.root.world.planReopenRestoredGroup(group,port):runtime.root.world.planGroupAdvance(group,port));
    }
    boolean lifecycleObserved(Action a){
        owner();var original=runtime.root.world.group(CabinGeometry.lifecycleId(a)).orElse(null);
        if(original==null||original.phase()!=WorldMutationGateway.Phase.VERIFIED||!original.intent().command().equals(CabinGeometry.lifecycleCommand(palette)))return false;
        for(var d:original.intent().cells())if(runtime.root.world.cellState(d.key()).filter(c->!c.quarantined()&&c.owner().equals(original.intent().tower())&&c.expected().equals(d.after())&&c.revision()==d.revision()+(d.changes()?1:0)).isEmpty()||runtime.root.world.activeOperation(d.key()).isPresent())return false;
        return read.lifecycleObserved(a,a.phase()==Phase.RESTORING);
    }
    private Transition<WorldMutationGateway.Result> reopen(Action a,Pose from){
        var g=runtime.root.carrierRecoveryGroup(a,from,palette).orElse(null);
        if(g==null)return Transition.done(new WorldMutationGateway.Result(WorldMutationGateway.Code.QUARANTINED,"CARRIER_RECOVERY_AUTHORITY_WAIT"));
        return runtime.root.world.planReopenRestoredGroup(g,new StepPort(a,from));
    }
    private static Optional<Transition<LiftFleet.Result>> movingTransition(Transition<WorldMutationGateway.Result> t){
        // Only a new durable attempt or verified physical receipt is progress.
        // A reverted/refused attempt is not progress, even if it has journal events.
        var r=t.value();boolean progressed=!t.events().isEmpty()&&(
            r.reason().equals("GROUP_ATTEMPT_DURABLE")||r.reason().equals("GROUP_PHYSICAL_READBACK_CONFIRMED"));
        var outcome=r.code()==WorldMutationGateway.Code.QUARANTINED?LiftFleet.Outcome.BLOCKED:
            progressed?LiftFleet.Outcome.PHYSICAL_PROGRESS:LiftFleet.Outcome.WAITING;
        return Optional.of(new Transition<>(t.events(),new LiftFleet.Result(outcome,t.value().reason()),t.afterInstall()));
    }
    private final class StepPort implements CellGroup.Port {
        final Action action;final Pose from;
        StepPort(Action action,Pose from){this.action=action;this.from=from;}
        public Observation observe(CellKey key){return runtime.port.observe(key);}
        private NativeCabinReadback.Sample sample(CellGroup g,Map<CellKey,Observation> observed){
            if(closed||!runtime.port.carrierCellsReady(g,observed))return null; // Gateway independently checks the exact original/current Fleet authority.
            var car=runtime.root.lifts.car(action.car()).orElseThrow();
            if(!read.doorObserved(action,car.station(),false)||!read.doorObserved(action,car.target(),false))return null;
            var result=read.step(action,from);
            return result.status()==NativeCabinReadback.Status.MATCH&&result.cells().equals(observed)?result:null;
        }
        public boolean ready(CellGroup g,Map<CellKey,Observation> observed){
            var before=sample(g,observed);if(before==null)return false;
            var step=runtime.root.lifts.carrierStep(action,from,palette).orElseThrow();
            var a=step.before().volume();var b=step.after().volume();
            return clearTranslation(before,g,step,b.minX()-a.minX(),b.minY()-a.minY(),b.minZ()-a.minZ());
        }
        public WriteResult compareWrite(CellGroup g,Map<CellKey,Observation> observed){
            var before=sample(g,observed);if(before==null)return WriteResult.REFUSED_NO_WRITE;
            var step=runtime.root.lifts.carrierStep(action,from,palette).orElse(null);if(step==null)return WriteResult.REFUSED_NO_WRITE;
            var a=step.before().volume();var b=step.after().volume();
            double dx=b.minX()-a.minX(),dy=b.minY()-a.minY(),dz=b.minZ()-a.minZ();
            if(Math.abs(dx)+Math.abs(dy)+Math.abs(dz)!=1||!clearTranslation(before,g,step,dx,dy,dz))return WriteResult.REFUSED_NO_WRITE;
            var result=runtime.port.carrierWrite(g,observed,Math.toIntExact(a.minY()),Math.toIntExact(b.minY()),()->move(before,dx,dy,dz),()->confirmStep(before,step,dx,dy,dz));
            if(result==WriteResult.APPLIED)publishPlayers(before);
            System.out.println("SBT_CARRIER_STEP operation="+g.id().value()+" car="+g.subject()+" revision="+g.revision()+" session="+g.session()+" epoch="+g.epoch()+" from="+from+" to="+step.after().pose()+" cells="+g.cells().size()+" riders="+before.riders().stream().map(r->r.person()+":"+r.entity()+":"+r.generation()+":"+r.epoch()).toList()+" result="+result+" post="+runtime.posts());
            return result;
        }
    }
    private void publishPlayers(NativeCabinReadback.Sample sample){
        for(var rider:sample.riders())if(rider.playerSession()!=null){
            var t=runtime.root.lifts.ticket(rider.person()).orElseThrow();runtime.playerCarrier().translated(t);
        }
    }
    /** Entity.move can clear onGround even after a successful translation. Native
     * NoAI suppresses normal travel, so waiting another tick is not a contact proof.
     * Within the SAME gateway effect, first verify the entire new deck and original
     * rider identities, then let vanilla resolve a tiny downward collision. No fake
     * flag, new pose owner, second operation, or movement on an unverified deck. */
    private boolean confirmStep(NativeCabinReadback.Sample before,Step step,double dx,double dy,double dz){
        if(!read.moved(before,step,dx,dy,dz))return false;
        for(var rider:before.riders()){
            var v=read.body(rider);if(v==null)return false;
            if(rider.playerSession()!=null){
                if(!NativeCabinReadback.playerSupported(runtime,v,step.after().interior().minY()))return false;
                v.resetFallDistance();continue;
            }
            if(v.onGround())continue;
            var box=v.getBoundingBox();
            if(Math.abs(box.minY-step.after().interior().minY())>.001)return false;
            v.move(MoverType.SELF,new Vec3(0,-.01,0));
            if(!v.onGround()||Math.abs(v.getBoundingBox().minY-box.minY)>.001)return false;
            v.resetFallDistance();
        }
        return read.moved(before,step,dx,dy,dz);
    }
    /** Reject paths through unchanged solid carrier blocks before any removal. The real
     * movement still uses Minecraft collision; it may never be replaced by setPos. */
    private static boolean clearTranslation(NativeCabinReadback.Sample sample,CellGroup group,Step step,double dx,double dy,double dz){
        for(var r:sample.riders()){
            var target=new AABB(r.minX()+dx,r.minY()+dy,r.minZ()+dz,r.maxX()+dx,r.maxY()+dy,r.maxZ()+dz);
            if(!NativeCabinReadback.inside(target,step.after().interior()))return false;
            var swept=new AABB(Math.min(r.minX(),target.minX),Math.min(r.minY(),target.minY),Math.min(r.minZ(),target.minZ),Math.max(r.maxX(),target.maxX),Math.max(r.maxY(),target.maxY),Math.max(r.maxZ(),target.maxZ));
            for(var d:group.cells())if(!d.changes()&&!d.before().equals("air")&&intersects(swept,d.key()))return false;
        }
        return true;
    }
    private static boolean intersects(AABB b,CellKey c){return b.minX<c.x()+1&&b.maxX>c.x()&&b.minY<c.y()+1&&b.maxY>c.y()&&b.minZ<c.z()+1&&b.maxZ>c.z();}
    private boolean move(NativeCabinReadback.Sample sample,double dx,double dy,double dz){
        for(var rider:sample.riders()){
            var v=read.body(rider);
            if(v==null||!NativeCabinReadback.translated(rider,v.getBoundingBox(),0,0,0))return false;
            if(v instanceof ServerPlayer)v.setDeltaMovement(0,0,0);
            v.move(MoverType.SELF,new Vec3(dx,dy,dz));
            if(v instanceof ServerPlayer)v.setDeltaMovement(0,0,0);
            if(!NativeCabinReadback.translated(rider,v.getBoundingBox(),dx,dy,dz))return false;
            v.resetFallDistance();
        }
        return true;
    }
    @Override public void close(){owner();if(!closed){closed=true;read.close();}}
}
