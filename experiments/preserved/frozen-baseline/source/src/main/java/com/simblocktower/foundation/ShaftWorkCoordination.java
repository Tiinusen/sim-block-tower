package com.simblocktower.foundation;

import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.CrewDispatch.Selection;
import com.simblocktower.foundation.person.PersonRegistry;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.journal.Transition;
import java.util.Optional;

/** Stateless cross-domain composition; Fleet and WorksiteBook retain their existing ownership. */
final class ShaftWorkCoordination {
    private final LiftFleet lifts;
    ShaftWorkCoordination(LiftFleet lifts){this.lifts=lifts;}
    private static ShaftSpaceIndex.Box volume(WorksiteBook.ShaftSite scope){var a=scope.lower();var b=scope.upperExclusive();return new ShaftSpaceIndex.Box(a.dimension(),a.x(),a.y(),a.z(),b.x(),b.y(),b.z());}
    private static Transition<Selection> blocked(WorksiteBook.Mandate m,String reason){return Transition.done(new Selection(Optional.of(m.cell()),1,new CellWorkDriver.Step(CellWorkDriver.Status.BLOCKED,reason)));}
    /** Before earning time or assigning a setter, obtain the existing Fleet's
     * durable station permit. The same routed sweep releases it before the site.
     * Null means no new transition is needed; no new scheduler/queue is introduced. */
    Transition<Selection> step(PersonRegistry.Person p,WorksiteBook.Mandate m,BuildPlanRegistry.Task task,WorksiteBook.SitePort locations,boolean leaving){
        if(lifts.allowsOrdinaryWrite(m.cell()))return null;
        var held=lifts.managedWorkAt(m.cell()).orElse(null);
        var scope=locations.shaftSite(p,m,task).orElse(null);
        if(scope==null)return held==null?null:blocked(m,"SHAFT_WORK_SCOPE_MISSING");
        if(held!=null)return heldShaftAccess(m,task,scope,held,leaving);
        if(leaving)return null;
        var begin=lifts.planBeginStationWork(lifts.workWatermark(),scope.service(),scope.station(),task.work().operation(),m.cell(),volume(scope),p0->scope.entry().getAsBoolean());
        return shaftResult(begin,begin.value().isPresent(),m,"SHAFT_WORK_GRANTED","WAIT_SHAFT_WORK_CLEARANCE");
    }
    private Transition<Selection> heldShaftAccess(WorksiteBook.Mandate m,BuildPlanRegistry.Task task,WorksiteBook.ShaftSite scope,LiftFleet.WorkPermit held,boolean leaving){
        if(!held.service().equals(scope.service())||!held.station().equals(scope.station())||!held.volume().equals(volume(scope)))return blocked(m,"SHAFT_WORK_SCOPE_CHANGED");
        if(leaving||!held.operation().equals(task.work().operation())){
            var end=lifts.planFinishStationWork(held,p0->scope.clearance().getAsBoolean(),p0->scope.restored().getAsBoolean());
            return shaftResult(end,end.value(),m,"SHAFT_WORK_RELEASED","WAIT_SHAFT_WORK_RESTORE");
        }
        if(lifts.allowsWrite(held.operation(),m.tower(),m.cell()))return null;
        var rejoin=lifts.planReconcileWork(held,p0->scope.entry().getAsBoolean());
        return shaftResult(rejoin,rejoin.value(),m,"SHAFT_WORK_REARMED","WAIT_SHAFT_WORK_REARM");
    }
    private static Transition<Selection> shaftResult(Transition<?> t,boolean progress,WorksiteBook.Mandate m,String ok,String wait){
        return new Transition<>(t.events(),new Selection(Optional.of(m.cell()),1,new CellWorkDriver.Step(progress?CellWorkDriver.Status.PROGRESS:CellWorkDriver.Status.BLOCKED,progress?ok:wait)),t.afterInstall());
    }
}
