package com.simblocktower.foundation.construction;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.world.WorldMutationGateway.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Shared construction/terrain microstep driver. No direct setter; never asserts offscreen physical completion. */
public final class CellWorkDriver {
    public enum Source { CONSTRUCTION, LAND_PREPARATION, LAND_EXPANSION, SCAFFOLD, SCAFFOLD_RETIREMENT, SCAFFOLD_FLOOR_HANDOFF }
    public record Work(Source source,UUID project,TowerId tower,CellKey cell,String target,long attempt) {
        public Work(Source source,UUID project,TowerId tower,CellKey cell,String target){this(source,project,tower,cell,target,0);}
        public Work {Objects.requireNonNull(source);Objects.requireNonNull(project);Objects.requireNonNull(tower);Objects.requireNonNull(cell);com.simblocktower.foundation.core.Ids.text(target);if(attempt<0||attempt>0&&source!=Source.CONSTRUCTION)throw new IllegalArgumentException("work attempt");}
        public OperationId operation(){return derived("world",0);}
        OperationId manual(long revision){return derived("manual",revision);}
        private OperationId derived(String kind,long revision){
            String key="sbt-build-v1/"+source+"/"+kind+"/"+project+"/"+tower.value()+"/"+cell.dimension().length()+":"+cell.dimension()+"/"+cell.x()+"/"+cell.y()+"/"+cell.z()+"/"+revision;
            if(attempt>0)key+="/attempt/"+attempt;
            return new OperationId(UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)));
        }
    }
    public enum Status { WAIT_UNLOADED, BLOCKED, PROGRESS, VERIFIED }
    public record Step(Status status,String reason) {}
    /** Server-validated current authorization; physical compareWrite must independently check it again.
     * ADOPT_MANUAL requires explicit valid provenance. Merely seeing the right fingerprint is not sufficient. */
    public enum Access { DENY, ALLOW, ADOPT_MANUAL }
    @FunctionalInterface public interface AccessPort {
        Access check(Work work,WorldCellsPort.Observation observation);
        /** Explicit full-volume recovery proof for the recorded expected baseline, never a generic ALLOW. */
        default boolean restored(Work work,WorldCellsPort.Observation observation){return false;}
    }
    private final WorldMutationGateway world;
    private java.util.function.Predicate<Work> guard=w->true;
    public void installGuard(java.util.function.Predicate<Work> guard){this.guard=Objects.requireNonNull(guard);}
    public CellWorkDriver(WorldMutationGateway world){this.world=Objects.requireNonNull(world);}
    /** No-write fast path: never stages an operation, never adopts a mismatching claimed cell. */
    Transition<Step> planUnchanged(Work work,WorldCellsPort port,AccessPort access){
        if(!guard.test(work))return done(Status.BLOCKED,"SHAFT_WORK_MANDATE_REQUIRED");
        var observation=port.observe(work.cell());
        if(observation.availability()!=WorldCellsPort.Availability.ENTITY_TICKING||!work.target().equals(observation.fingerprint()))return done(Status.BLOCKED,"NOT_CURRENT_TARGET");
        if(Objects.requireNonNull(access.check(work,observation))==Access.DENY)return done(Status.BLOCKED,"ACCESS_DENIED");
        var t=world.planConfirmUnchanged(work.cell(),work.tower(),work.target(),observation,port);
        if(!guard.test(work))return done(Status.BLOCKED,"SHAFT_WORK_MANDATE_LOST");
        if(t.value().code()==Code.COMPLETED&&t.value().reason().equals("FRESH_NO_WRITE_TARGET"))return mapped(t,new Step(Status.VERIFIED,"FRESH_NO_WRITE_TARGET"));
        return gateway(t);
    }
    boolean recoveryAllowed(Work work,WorldCellsPort port,AccessPort access,WorldCellsPort.Observation observation){
        return observation.availability()==WorldCellsPort.Availability.ENTITY_TICKING&&guard.test(work)&&access.check(work,observation)!=Access.DENY&&access.restored(work,observation)&&guard.test(work)&&port.observe(work.cell()).equals(observation);
    }
    public Transition<Step> planStep(Work work,WorldCellsPort port,AccessPort access){
        if(!guard.test(work))return done(Status.BLOCKED,"SHAFT_WORK_MANDATE_REQUIRED");
        var observed=port.observe(work.cell());
        if(observed.availability()!=WorldCellsPort.Availability.ENTITY_TICKING)return done(Status.WAIT_UNLOADED,"NOT_ENTITY_TICKING");
        Access decision=Objects.requireNonNull(access.check(work,observed));
        if(decision==Access.DENY||!guard.test(work))return done(Status.BLOCKED,"ACCESS_DENIED");
        var cell=world.cellState(work.cell()).orElse(null);
        if(cell==null)return gateway(world.planClaim(work.cell(),work.tower(),observed.fingerprint(),port));
        if(!cell.owner().equals(work.tower())||cell.quarantined())return done(Status.BLOCKED,"CELL_OWNER_OR_QUARANTINE");
        var existing=world.operation(work.operation()).orElse(null);
        // An unresolved attempt is never adopted as a manual completion, even if its target is now visible.
        if(existing!=null&&existing.phase()==Phase.ATTEMPTED&&sameWork(work,existing.intent()))return gateway(world.planAdvance(work.operation(),port));
        if(work.target().equals(observed.fingerprint()))return verifyExisting(work,port,decision,cell,observed);
        if(!cell.expected().equals(observed.fingerprint()))return gateway(world.planAudit(work.cell(),port));
        var op=world.operation(work.operation()).orElse(null);
        if(op==null)return gateway(world.planStage(new MutationIntent(work.operation(),work.tower(),work.cell(),cell.revision(),cell.expected(),work.target())));
        if(!sameWork(work,op.intent()))return done(Status.BLOCKED,"OPERATION_ID_REUSE");
        if(op.phase()!=Phase.PREPARED&&op.phase()!=Phase.ATTEMPTED)return done(Status.BLOCKED,"TERMINAL_OPERATION_REQUIRES_REPLAN");
        return gateway(world.planAdvance(work.operation(),port));
    }
    private Transition<Step> verifyExisting(Work work,WorldCellsPort port,Access access,Cell cell,WorldCellsPort.Observation observed){
        var active=world.activeOperation(work.cell()).orElse(null);
        if(!cell.expected().equals(work.target())){
            if(access!=Access.ADOPT_MANUAL)return gateway(world.planAudit(work.cell(),port));
            var request=new Reconciliation(work.manual(cell.revision()),work.cell(),work.tower(),cell.revision(),work.target());
            return gateway(world.planAcceptManual(request,work.operation(),observed,port));
        }
        if(active!=null)return done(Status.BLOCKED,"OTHER_ACTIVE_WORLD_OPERATION");
        var audit=world.planAudit(work.cell(),port);
        if(audit.value().code()==Code.COMPLETED&&audit.value().reason().equals("CURRENT_READBACK_MATCHES")&&!guard.test(work))return done(Status.BLOCKED,"SHAFT_WORK_MANDATE_LOST");
        if(audit.value().code()==Code.COMPLETED&&audit.value().reason().equals("CURRENT_READBACK_MATCHES"))return mapped(audit,new Step(Status.VERIFIED,"FRESH_TARGET_READBACK"));
        return gateway(audit);
    }
    private static boolean sameWork(Work work,MutationIntent i){return i.tower().equals(work.tower())&&i.cell().equals(work.cell())&&i.after().equals(work.target());}
    private static Transition<Step> gateway(Transition<Result> t){
        var r=t.value();Status status=switch(r.code()){
            case ACCEPTED,COMPLETED -> Status.PROGRESS; // a durable historical receipt alone never completes a construction task
            case PENDING -> r.reason().equals("UNLOADED")||r.reason().equals("STALE_OR_UNLOADED_NO_WRITE")?Status.WAIT_UNLOADED:t.events().isEmpty()?Status.BLOCKED:Status.PROGRESS;
            default -> Status.BLOCKED;
        };return mapped(t,new Step(status,r.reason()));
    }
    private static Transition<Step> mapped(Transition<Result> source,Step step){return new Transition<>(source.events(),step,source.afterInstall());}
    static Transition<Step> done(Status s,String reason){return Transition.done(new Step(s,reason));}
}
