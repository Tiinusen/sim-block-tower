package com.simblocktower.foundation.construction;

import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.world.WorldCellsPort;
import java.util.*;
import java.util.function.BiPredicate;
import static com.simblocktower.foundation.construction.CellWorkDriver.*;
import static com.simblocktower.foundation.construction.ScaffoldSupportRegistry.*;

/** A bounded selector over already admitted JIT support obligations; never creates route needs. */
public final class ScaffoldLifecycle {
    public record Ports(WorldCellsPort world,AccessPort access,NeedPort need,ClearancePort clearance,BiPredicate<Spec,BuildPlanRegistry.Task> preferPermanent){
        public Ports{Objects.requireNonNull(world);Objects.requireNonNull(access);Objects.requireNonNull(need);Objects.requireNonNull(clearance);Objects.requireNonNull(preferPermanent);}
    }
    private final JournalEngine journal;private final ScaffoldSupportRegistry supports;private final BuildPlanRegistry builds;
    public ScaffoldLifecycle(JournalEngine journal,ScaffoldSupportRegistry supports,BuildPlanRegistry builds){this.journal=journal;this.supports=supports;this.builds=builds;}
    public Transition<Step> planStep(UUID id,Ports ports){
        journal.requirePlanning();var v=supports.view(id).orElse(null);
        if(v==null||v.state()==State.CLOSED)return done(Status.BLOCKED,"SUPPORT_CLOSED");
        var observed=ports.world().observe(v.spec().cell());
        if(observed.availability()!=WorldCellsPort.Availability.ENTITY_TICKING)return done(Status.WAIT_UNLOADED,"SUPPORT_UNAVAILABLE");
        // Bounded by registry's 128 users per support, deterministic order. Never release based on age.
        for(var user:v.users().values().stream().sorted(Comparator.comparing(Use::builder)).toList()){
            if(ports.clearance().clearNow(v.spec(),Optional.of(user.builder())))return mapped(supports.planRelease(user,ports.world(),ports.clearance()),"USE_RELEASED");
        }
        return switch(v.state()){
            case REQUESTED -> requested(v,observed,ports);
            case SUPPORTED -> supported(v,ports);
            case HANDOFF -> done(Status.BLOCKED,"FLOOR_HANDOFF_OWNS_REPLACEMENT");
            case PERMANENT -> permanent(v,observed,ports);
            case RETIRING -> supports.planRetireStep(id,ports.world(),ports.access(),ports.clearance());
            case CLOSED -> done(Status.BLOCKED,"SUPPORT_CLOSED");
        };
    }
    private Transition<Step> requested(View v,WorldCellsPort.Observation observed,Ports p){
        if(v.users().isEmpty()&&v.spec().air().equals(observed.fingerprint()))return mapped(supports.planCancelUnplaced(v.spec().id(),p.world(),p.clearance()),"UNPLACED_CANCELLED");
        // An already written support must still complete its receipt even if its users left.
        if(!v.spec().support().equals(observed.fingerprint())&&v.users().values().stream().noneMatch(u->p.need().neededNow(v.spec(),u.builder())))return done(Status.BLOCKED,"NO_CURRENT_JIT_NEED");
        return supports.planCreateStep(v.spec().id(),p.world(),(work,o)->{
            if(!v.spec().support().equals(o.fingerprint())&&v.users().values().stream().noneMatch(u->p.need().neededNow(v.spec(),u.builder())))return Access.DENY;
            return p.access().check(work,o);
        });
    }
    private Transition<Step> supported(View v,Ports p){
        if(!v.users().isEmpty())return done(Status.BLOCKED,"SHARED_SUPPORT_IN_USE");
        var task=builds.claimAt(v.spec().cell()).orElse(null);
        if(task!=null&&task.state()==BuildPlanRegistry.State.PENDING&&!task.spec().target().equals(v.spec().air())&&!task.spec().target().equals(v.spec().support())&&p.preferPermanent().test(v.spec(),task))return done(Status.BLOCKED,"PERMANENT_FLOOR_PREFERRED");
        return mapped(supports.planBeginRetirement(v.spec().id(),p.world(),p.clearance()),"RETIREMENT_STARTED");
    }
    private Transition<Step> permanent(View v,WorldCellsPort.Observation o,Ports p){
        var task=builds.claimAt(v.spec().cell()).orElseThrow();
        var result=task.spec().target().equals(o.fingerprint())?supports.planClosePermanent(v.spec().id(),p.world(),p.clearance()):supports.planCloseDamagedPermanent(v.spec().id(),p.world(),p.clearance());
        return mapped(result,"PERMANENT_OBLIGATION_CLOSED");
    }
    private static Transition<Step> mapped(Transition<Boolean> t,String reason){return new Transition<>(t.events(),new Step(t.value()||!t.events().isEmpty()?Status.PROGRESS:Status.BLOCKED,t.value()?reason:t.events().isEmpty()?"CLEARANCE_OR_AUTHORITY_UNAVAILABLE":"RECONCILIATION_REQUIRED"),t.afterInstall());}
}
