package com.simblocktower.foundation.construction;

import com.simblocktower.foundation.core.IronDoorFingerprint;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.world.WorldCellsPort.*;
import com.simblocktower.foundation.world.WorldMutationGateway.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import static com.simblocktower.foundation.construction.CellWorkDriver.*;

/** Initial paired physical effect for a dedicated three-cell STRICT SHAFT section.
 * The build registry owns targets and completion, the shared gateway owns attempts,
 * effects and fences. No Fleet or crew-work authority is inferred from this seam. */
public final class InitialDoorPlacement {
    public static final String COMMAND="initial-iron-door-v1";
    public interface Port extends WorldCellsPort,CellGroup.Port {
        /** Fresh physical after-state, including native support/observation checks. */
        boolean currentPlaced(CellGroup group,Map<CellKey,Observation> after);
    }
    public record Shape(Spec support,Spec lower,Spec upper){
        public Set<CellKey> cells(){return Set.of(support.cell(),lower.cell(),upper.cell());}
        public boolean leaf(CellKey c){return lower.cell().equals(c)||upper.cell().equals(c);}
    }
    public record Authority(UUID session,long epoch){public Authority{Objects.requireNonNull(session);if(epoch<1)throw new IllegalArgumentException("door authority epoch");}}
    @FunctionalInterface public interface ScopeAuthority {Optional<Authority> current(Section section,BuildAssignments.Token token,boolean crew);}
    private record Pair(Section section,Shape shape,Task lower,Task upper,Authority authority) {
        OperationId id(){return groupId(lower);}
    }
    static OperationId groupId(Task lower){return new OperationId(UUID.nameUUIDFromBytes((COMMAND+":"+lower.work().operation().value()).getBytes(StandardCharsets.UTF_8)));}
    private final JournalEngine journal;
    private final BuildPlanRegistry plans;
    private final BuildAssignments assignments;
    private final WorldMutationGateway world;
    private final ScopeAuthority scope;
    private BuildAssignments.Token armed;
    private boolean armedCrew;
    public InitialDoorPlacement(JournalEngine journal,BuildPlanRegistry plans,BuildAssignments assignments,WorldMutationGateway world,ScopeAuthority scope){
        this.journal=journal;this.plans=plans;this.assignments=assignments;this.world=world;this.scope=scope;
    }
    private static CellKey dy(CellKey c,int delta){return new CellKey(c.dimension(),c.x(),Math.addExact(c.y(),delta),c.z());}
    /** Producer input is exact reviewed geometry, not independent half-block targets. */
    public static Section section(UUID id,TowerId tower,CellKey lower,String lowerTarget,String upperTarget,String supportTarget){
        var support=dy(lower,-1);var upper=dy(lower,1);
        var section=new Section(id,tower,Kind.SHAFT,Policy.STRICT,List.of(new Spec(support,supportTarget,List.of()),new Spec(lower,lowerTarget,List.of(support)),new Spec(upper,upperTarget,List.of(support))));
        if(shape(section).isEmpty())throw new IllegalArgumentException("closed iron door pair required");
        return section;
    }
    public static Optional<Shape> shape(Section section){
        if(section.kind()!=Kind.SHAFT||section.policy()!=Policy.STRICT||section.specs().size()!=3)return Optional.empty();
        var s=section.specs().get(0);var l=section.specs().get(1);var u=section.specs().get(2);
        if(!column(s.cell(),l.cell(),u.cell())||!IronDoorFingerprint.support(s.target())||!IronDoorFingerprint.closedPair(l.target(),u.target()))return Optional.empty();
        if(!s.prerequisites().isEmpty()||!l.prerequisites().equals(List.of(s.cell()))||!u.prerequisites().equals(List.of(s.cell())))return Optional.empty();
        return Optional.of(new Shape(s,l,u));
    }
    private static boolean column(CellKey s,CellKey l,CellKey u){
        return sameColumn(s,l)&&sameColumn(l,u)&&(long)s.y()+1==l.y()&&(long)l.y()+1==u.y();
    }
    private static boolean sameColumn(CellKey a,CellKey b){return a.dimension().equals(b.dimension())&&a.x()==b.x()&&a.z()==b.z();}
    /** Exact command vocabulary, also enforced independently by the physical adapter. */
    public static boolean groupShape(CellGroup g){
        if(!COMMAND.equals(g.command())||g.cells().size()!=3||g.revision()!=1)return false;
        var s=g.cells().get(0);var l=g.cells().get(1);var u=g.cells().get(2);
        return column(s.key(),l.key(),u.key())&&!s.changes()&&IronDoorFingerprint.support(s.before())&&l.before().equals("air")&&u.before().equals("air")&&IronDoorFingerprint.closedPair(l.after(),u.after());
    }
    public Optional<Shape> reviewed(UUID section){return plans.section(section).flatMap(InitialDoorPlacement::shape);}
    public boolean reservedLeaf(CellKey c){return plans.claimAt(c).filter(t->t.state()==State.PENDING&&t.kind()==Kind.SHAFT&&t.spec().target().startsWith("lift-door:")).flatMap(t->reviewed(t.section())).filter(s->s.leaf(c)).isPresent();}
    private boolean owns(Task t){return plans.claimAt(t.spec().cell()).filter(t::equals).isPresent();}
    private Optional<Pair> pair(BuildAssignments.Token t,boolean crew){
        if(!assignments.valid(t))return Optional.empty();
        var section=plans.section(t.section()).orElseThrow();var shape=shape(section).orElse(null);
        if(shape==null||!shape.lower().cell().equals(t.cell()))return Optional.empty();
        var authority=scope.current(section,t,crew).orElse(null);if(authority==null)return Optional.empty();
        var lower=plans.task(section.id(),shape.lower().cell()).orElseThrow();var upper=plans.task(section.id(),shape.upper().cell()).orElseThrow();
        var support=plans.task(section.id(),shape.support().cell()).orElseThrow();
        if(!pending(lower)||!pending(upper)||support.state()!=State.VERIFIED||!owns(support))return Optional.empty();
        if(!assignments.unassigned(upper.spec().cell())||!assignments.unassigned(support.spec().cell()))return Optional.empty();
        return Optional.of(new Pair(section,shape,lower,upper,authority));
    }
    private boolean pending(Task task){return task.state()==State.PENDING&&task.attempt()==0&&owns(task);}
    private boolean available(CellKey key,Cell c,Pair pair,String expected){
        return c!=null&&!c.quarantined()&&c.owner().equals(pair.section().tower())&&c.expected().equals(expected)&&!world.hasPhysicalFence(key)&&world.activeOperation(key).map(pair.id()::equals).orElse(true);
    }
    private Optional<CellGroup> request(Pair p,BuildAssignments.Token t){
        var deltas=new ArrayList<CellGroup.Delta>();
        for(var spec:p.section().specs()){
            var key=spec.cell();var before=p.shape().leaf(key)?"air":spec.target();var c=world.cellState(key).orElse(null);
            if(!available(key,c,p,before)||c.revision()==Long.MAX_VALUE)return Optional.empty();
            deltas.add(new CellGroup.Delta(key,c.revision(),before,spec.target()));
        }
        return Optional.of(new CellGroup(p.id(),p.section().tower(),p.section().id(),1,p.authority().session(),p.authority().epoch(),COMMAND,deltas));
    }
    /** Composition root's group guard: exact scope and assignment re-derived even at the last gateway check.
     * A raw caller cannot arm this command by supplying a matching group. */
    public boolean current(CellGroup g){return armed!=null&&pair(armed,armedCrew).flatMap(p->request(p,armed)).filter(g::equals).isPresent();}
    public Transition<Step> planStep(BuildAssignments.Token t,Port port,AccessPort access){
        return planStep(t,port,access,false);
    }
    Transition<Step> planCrewStep(BuildAssignments.Token t,Port port,AccessPort access){return planStep(t,port,access,true);}
    private Transition<Step> planStep(BuildAssignments.Token t,Port port,AccessPort access,boolean crew){
        journal.requirePlanning();var p=pair(t,crew).orElse(null);
        if(p==null)return done(Status.BLOCKED,"INITIAL_DOOR_SCOPE_OR_ASSIGNMENT_WAIT");
        var old=world.group(p.id()).orElse(null);
        if(old!=null&&old.phase()==Phase.QUARANTINED)return done(Status.BLOCKED,"INITIAL_DOOR_GROUP_QUARANTINED");
        if(old!=null&&old.phase()==Phase.VERIFIED)return confirm(p,t,old.intent(),port,access,crew);
        var claim=claimMissing(p,port,access);if(claim!=null)return claim;
        var g=request(p,t).orElse(null);
        if(g==null)return done(Status.BLOCKED,"INITIAL_DOOR_CELL_AUTHORITY_WAIT");
        if(armed!=null)throw new IllegalStateException("reentrant initial door planning");
        armed=t;armedCrew=crew;
        try{return step(world.planGroupAdvance(g,guarded(p,port,access)));}finally{armed=null;armedCrew=false;}
    }
    private Transition<Step> claimMissing(Pair p,Port port,AccessPort access){
        // Missing cells can only be claimed as freshly observed AIR; neither foreign doors nor
        // an unknown previous write are adopted. Do not claim anything until support is current.
        var s=p.shape().support();var support=world.cellState(s.cell()).orElse(null);
        if(!available(s.cell(),support,p,s.target()))return done(Status.BLOCKED,"INITIAL_DOOR_SUPPORT_WAIT");
        if(world.cellState(p.shape().lower().cell()).isPresent()&&world.cellState(p.shape().upper().cell()).isPresent())return null;
        for(var spec:List.of(p.shape().lower(),p.shape().upper())){var old=world.cellState(spec.cell()).orElse(null);if(old!=null&&!available(spec.cell(),old,p,"air"))return done(Status.BLOCKED,"INITIAL_DOOR_CELL_AUTHORITY_WAIT");}
        var seen=sample(p,port,false);if(seen.isEmpty()||!allowed(p,seen,access))return done(Status.BLOCKED,"INITIAL_DOOR_BASELINE_WAIT");
        for(var spec:List.of(p.shape().lower(),p.shape().upper()))if(world.cellState(spec.cell()).isEmpty())
            return step(world.planConfirmUnchanged(spec.cell(),p.section().tower(),"air",seen.get(spec.cell()),port));
        return null;
    }
    private Map<CellKey,Observation> sample(Pair p,Port port,boolean placed){
        if(!port.roomExposureAllowed(p.shape().cells()))return Map.of();
        var seen=new LinkedHashMap<CellKey,Observation>();
        for(var spec:p.section().specs()){
            var o=port.observe(spec.cell());var expected=placed||!p.shape().leaf(spec.cell())?spec.target():"air";
            if(o.availability()!=Availability.ENTITY_TICKING||!expected.equals(o.fingerprint()))return Map.of();
            seen.put(spec.cell(),o);
        }
        return Map.copyOf(seen);
    }
    private static boolean allowed(Pair p,Map<CellKey,Observation> observed,AccessPort access){
        return access.check(p.lower().work(),observed.get(p.lower().spec().cell()))==Access.ALLOW&&access.check(p.upper().work(),observed.get(p.upper().spec().cell()))==Access.ALLOW;
    }
    private CellGroup.Port guarded(Pair p,Port port,AccessPort access){
        return new CellGroup.Port(){
            public Observation observe(CellKey c){return port.observe(c);}
            public boolean ready(CellGroup g,Map<CellKey,Observation> o){return current(g)&&allowed(p,o,access)&&port.ready(g,o);}
            public WriteResult compareWrite(CellGroup g,Map<CellKey,Observation> o){return current(g)&&allowed(p,o,access)?port.compareWrite(g,o):WriteResult.REFUSED_NO_WRITE;}
        };
    }
    private boolean matchesReceipt(Pair p,CellGroup g){
        if(!groupShape(g)||!p.id().equals(g.id())||!p.section().id().equals(g.subject())||!p.section().tower().equals(g.tower())||!p.shape().cells().equals(g.keys()))return false;
        for(var spec:p.section().specs()){
            var key=spec.cell();var delta=g.cells().stream().filter(d->d.key().equals(key)).findFirst().orElseThrow();var c=world.cellState(key).orElse(null);
            if(!spec.target().equals(delta.after())||!available(key,c,p,spec.target())||c.revision()!=delta.revision()+(delta.changes()?1:0)||world.activeOperation(key).isPresent())return false;
        }
        return true;
    }
    private Transition<Step> confirm(Pair p,BuildAssignments.Token t,CellGroup g,Port port,AccessPort access,boolean crew){
        if(!matchesReceipt(p,g))return done(Status.BLOCKED,"INITIAL_DOOR_RECEIPT_SCOPE_WAIT");
        var seen=sample(p,port,true);
        if(seen.isEmpty()||!allowed(p,seen,access)||!port.currentPlaced(g,seen))return done(Status.BLOCKED,"INITIAL_DOOR_FRESH_READBACK_WAIT");
        for(var spec:p.section().specs()){
            var r=world.planConfirmUnchanged(spec.cell(),p.section().tower(),spec.target(),seen.get(spec.cell()),port);
            if(r.value().code()!=Code.COMPLETED||!r.events().isEmpty())return done(Status.BLOCKED,"INITIAL_DOOR_FRESH_READBACK_WAIT");
        }
        if(pair(t,crew).filter(p::equals).isEmpty()||!matchesReceipt(p,g)||!seen.equals(sample(p,port,true))||!port.currentPlaced(g,seen))return done(Status.BLOCKED,"INITIAL_DOOR_SCOPE_CHANGED");
        return Transition.of(new Step(Status.VERIFIED,"INITIAL_DOOR_PAIR_VERIFIED"),plans.confirmation(p.lower()),plans.confirmation(p.upper())).after(()->assignments.release(t));
    }
    private static Transition<Step> step(Transition<Result> r){return new Transition<>(r.events(),new Step(r.events().isEmpty()?Status.BLOCKED:Status.PROGRESS,r.value().reason()),r.afterInstall());}
}
