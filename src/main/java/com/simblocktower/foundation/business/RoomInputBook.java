package com.simblocktower.foundation.business;

import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.world.WorldMutationGateway;
import com.simblocktower.foundation.world.WorldCellsPort;
import com.simblocktower.foundation.world.CellInputWatch;
import java.util.*;
import java.util.stream.Stream;
import static com.simblocktower.foundation.business.CashTypes.*;

/** Last accepted actual functional input per commissioned section. Historical input is NOT
 * a fresh observation, operational certificate, or permission to write. No offscreen mandate.
 * Unknown/partial observations retain the last fact without issuing authority. The raw
 * observed vanilla tick and commit cursor are separate; neither is a historical interval proof. */
public final class RoomInputBook {
    public enum Condition { FUNCTIONAL, BLOCKED }
    public record Fact(UUID section,UUID room,TowerId tower,String profile,long revision,long acceptedAt,long observedVanillaTick,Condition condition){
        public Fact{Objects.requireNonNull(section);Objects.requireNonNull(room);Objects.requireNonNull(tower);Objects.requireNonNull(condition);
            if(profile==null||!profile.matches("[0-9a-f]{64}")||revision<1||acceptedAt<0)throw new IllegalArgumentException("room input shape");}
    }
    public record Observation(RoomVolumeReadback.Status status,Optional<Fact> lastFact){public Observation{Objects.requireNonNull(status);Objects.requireNonNull(lastFact);}}
    private static final String CHANGE="room.input.v1",SNAP="snapshot.room.input.v1";
    private final JournalEngine journal;private final CalendarTimeline calendar;private final RoomCommissioning commissioning;
    private final BuildPlanRegistry builds;private final RouteNetwork routes;private final WorldMutationGateway gateway;
    private final OfficeBook offices;private final ManagerCash cash;private final SaveIdentity saveIdentity;
    private final Map<UUID,Fact> facts=new TreeMap<>();
    private final RoomProfileBindings bindings=new RoomProfileBindings();
    private RoomInputInbox ordered;
    public RoomInputBook(JournalEngine j,CalendarTimeline calendar,RoomCommissioning commissioning,BuildPlanRegistry builds,RouteNetwork routes,WorldMutationGateway gateway,OfficeBook offices,ManagerCash cash,SaveIdentity saveIdentity){
        journal=j;this.calendar=calendar;this.commissioning=commissioning;this.builds=builds;this.routes=routes;this.gateway=gateway;this.offices=offices;this.cash=cash;this.saveIdentity=Objects.requireNonNull(saveIdentity);
        j.registerModule(new CheckpointModule("room-inputs-v1",Map.of(CHANGE,this::install,RoomProfileBindings.BIND,bindings::install,RoomProfileBindings.COMMISSION_BIND,bindings::install,RoomProfileBindings.SUSPEND,bindings::suspend,RoomProfileBindings.REVIEW,this::installReview),Map.of(SNAP,this::restore,RoomProfileBindings.SNAP,bindings::install,RoomProfileBindings.STATE,bindings::restoreState),this::snapshot));j.registerTransactionValidator(this::validateFrame);
    }
    boolean matchesStoredBoundary(SaveIdentity.WorldBoundary boundary){return saveIdentity.matchedStartupBoundary().filter(boundary::equals).isPresent();}
    public Optional<Fact> lastFact(UUID section){journal.requireHealthy();return Optional.ofNullable(facts.get(section));}
    /** Durable reviewed definition, not an observation. Must be committed before opting into
     * automatic restart binding; no implicit grant even if the scope has never produced a fact. */
    public Transition<Boolean> planBindProfile(RoomVolumeReadback p){
        journal.requirePlanning();var intent=requireScope(p);var section=p.profile().section();var old=bindings.get(section.id());
        var binding=new RoomProfileBindings.Binding(section.id(),intent.room(),section.tower(),p.profileIdentity(),p.expected().size(),RoomProfileRecipe.of(p.profile()));
        if(old.isPresent()){if(!old.get().equals(binding))throw new IllegalArgumentException("explicit reprofile required");return Transition.done(false);}
        if(!p.logicalDependenciesCurrent(builds,routes,gateway,section))throw new IllegalArgumentException("reviewed profile dependencies not current");
        var fact=facts.get(section.id());if(fact!=null&&!fact.profile().equals(binding.digest()))throw new IllegalArgumentException("profile differs from accepted fact");
        if(ordered!=null&&!ordered.matchesRegisteredProfile(section.id(),binding.digest()))throw new IllegalArgumentException("different live observation profile");
        bindings.validateNew(binding);return Transition.of(true,RoomProfileBindings.event(RoomProfileBindings.BIND,binding));
    }
    /** Physical-only transit commission: the actual complete static profile is the only
     * registration witness, and its reviewed recipe and commissioned phase commit together. */
    public Transition<RoomCommissioning.Step> planCommissionTransit(RoomVolumeReadback p,WorldCellsPort world){
        journal.requirePlanning();var section=p.profile().section();var v=commissioning.view(section.id()).orElseThrow(()->new IllegalArgumentException("transit not declared"));
        var i=v.intent();var phase=commissioning.transitPhase(i);
        if(!p.boundToWorld(world)||!TransitRoomProfile.current(i,p.profile(),builds))return Transition.done(new RoomCommissioning.Step(false,"CURRENT_TRANSIT_OWNERSHIP_REQUIRED"));
        Event binding;try{binding=commissionBinding(i,p,false);}catch(IllegalArgumentException ex){return Transition.done(new RoomCommissioning.Step(false,"REVIEWED_TRANSIT_PROFILE_REJECTED"));}
        if(!p.current(section))return Transition.done(new RoomCommissioning.Step(false,"CURRENT_FULL_TRANSIT_PROOF_MISSING"));
        return Transition.of(new RoomCommissioning.Step(true,"TRANSIT_COMMISSIONED"),phase,binding);
    }
    /** All offices in this explicitly composed runtime require a reviewed profile at commission.
     * Missing or rejected profiles wait in the ordinary commission sweep; other room kinds and
     * legacy test/runtime composition are unchanged. No observation fact or offscreen proof. */
    public void installReviewedOfficeCommissioning(java.util.function.Function<UUID,Optional<RoomVolumeReadback>> resolver){commissioning.installReviewedOffices(resolver,this::commissionBinding);}
        /** Diagnostic only: a fixture composition, not product-profile acceptance.
     * Installation does not grant any physical access or manufacture actual room facts. */
    public void installDiagnosticProjectedOfficeCommissioning(java.util.function.Function<UUID,Optional<RoomVolumeReadback>> resolver,java.util.function.Function<UUID,Optional<RoomVolumeReadback.ProjectedCertificate>> authority){
        installReviewedOfficeCommissioning(resolver);commissioning.installProjectedOffices(authority);
    }
    /** Logical operation scope; use only for authorized logical commands, not physical access. */
    public ReceptionBook.Qualification logicalQualification(ReceptionBook.Qualification physical){
        return new RoomCommissioning.LogicalQualification(builds,physical,this::projectedCurrent);
    }
    private boolean projectedCurrent(BuildPlanRegistry.Section s){
        var binding=bindings.get(s.id()).orElse(null);return binding!=null&&bindings.generation(s.id())==1&&commissioning.projectedCurrent(s,binding.digest());
    }
    /** Pending projection has no actual-input source; use a current certificate only at the
     * exact original due, not catch-up. Same cash owner/agenda. No room.input fact fabricated. */
    public Optional<Transition<CalendarTimeline.Series>> planProjectedOfficeDue(UUID room,long generation,long rawTick,PeriodProof other){
        journal.requirePlanning();var office=offices.office(room).orElseThrow();var section=office.layout().section();
        if(commissioning.operationalReceipt(section).isEmpty()||builds.summary(section).allSpecifiedCellsVerified())return Optional.empty();
        var s=builds.section(section).orElseThrow();
        var time=calendar.state().orElseThrow();boolean exact=time.anchor().elapsedTicks(rawTick)==time.cursor()&&(ordered==null||!ordered.rewound(rawTick));
        var proof=logicalQualification(ignored->false);if(!exact||!proof.current(s))return Optional.of(cash.planDue(room,generation,ignored->false,(o,k,d)->RevenueProof.UNKNOWN));
        var rent=cash.planDue(room,generation,proof,other);if(!proof.current(s))throw new IllegalStateException("projected authority changed during due planning");return Optional.of(rent);
    }
    private Event commissionBinding(RoomCommissioning.Intent i,RoomVolumeReadback p,boolean projected){
        journal.requirePlanning();var s=p.profile().section();
        if(!s.id().equals(i.section())||!s.tower().equals(i.tower())||!p.boundToLedger(builds,routes,gateway)||!projected&&!p.logicalDependenciesCurrent(builds,routes,gateway,s))throw new IllegalArgumentException("review does not match canonical commission scope");
        requireReviewedAnchors(i,p);
        if(facts.containsKey(s.id()))throw new IllegalArgumentException("preexisting room fact");
        var b=new RoomProfileBindings.Binding(s.id(),i.room(),s.tower(),p.profileIdentity(),p.expected().size(),RoomProfileRecipe.of(p.profile()));bindings.validateNew(b);
        return RoomProfileBindings.event(RoomProfileBindings.COMMISSION_BIND,b);
    }
    private static void requireReviewedAnchors(RoomCommissioning.Intent i,RoomVolumeReadback p){
        var ids=p.profile().nodes().stream().map(RouteNetwork.Node::id).collect(java.util.stream.Collectors.toSet());if(!ids.containsAll(i.nodes()))throw new IllegalArgumentException("review omits room anchor");
    }
    public record ProfileState(UUID section,UUID room,TowerId tower,String identity,long generation,boolean active){}
    public Optional<ProfileState> profileState(UUID section){journal.requireHealthy();return bindings.guard(section).map(g->new ProfileState(g.section(),g.room(),g.tower(),g.digest(),g.generation(),g.active()));}
    /** Explicit durable pause. No operational room closure or legacy fallback. Release the live
     * producer first; an already captured sample may not be discarded by this operation. */
    public Transition<Boolean> planSuspendProfile(UUID section,long expectedGeneration){
        journal.requirePlanning();var g=bindings.requireGeneration(section,expectedGeneration);if(!g.active())return Transition.done(false);
        requireDetached(section);return Transition.of(true,bindings.suspendEvent(section,expectedGeneration));
    }
    /** Explicitly reviewed replacement; never infer a new digest from a changed route. The old
     * fact remains in the journal but cannot describe the newly reviewed scope. No world read,
     * operational activation, or historical observation is issued by this transition. */
    public Transition<Boolean> planReviewProfile(RoomVolumeReadback p,long expectedGeneration){
        journal.requirePlanning();var i=scopeIntent(p);requireReviewedAnchors(i,p);var s=p.profile().section();var g=bindings.requireGeneration(s.id(),expectedGeneration);
        var b=new RoomProfileBindings.Binding(s.id(),i.room(),s.tower(),p.profileIdentity(),p.expected().size(),RoomProfileRecipe.of(p.profile()));
        if(!p.logicalDependenciesCurrent(builds,routes,gateway,s)||i.kind()==RoomCommissioning.Kind.TRANSIT&&!TransitRoomProfile.current(i,p.profile(),builds))throw new IllegalArgumentException("review dependencies not current");
        if(g.active()&&bindings.get(s.id()).filter(b::equals).isPresent())return Transition.done(false);
        requireDetached(s.id());return Transition.of(true,bindings.reviewEvent(b,expectedGeneration));
    }
    private void requireDetached(UUID section){if(ordered!=null&&ordered.hasLiveScope(section))throw new IllegalArgumentException("detach live producer before profile change");}
    private void installReview(Event e){var b=bindings.validateReview(e);bindings.review(e);facts.remove(b.section());}
    /** Session-local change token for committed reviewed-profile metadata only. Never a
     * world observation, durable revision, or cross-session proof. */
    public long profileCatalogRevision(){journal.requireHealthy();return bindings.revision();}
    public record BoundProfile(UUID section,UUID room,TowerId tower,String identity){}
    public List<BoundProfile> boundProfiles(){journal.requireHealthy();return bindings.values().stream().map(b->new BoundProfile(b.section(),b.room(),b.tower(),b.digest())).toList();}
    public boolean matchesReviewedProfile(RoomVolumeReadback p){journal.requireHealthy();var section=p.profile().section().id();var f=facts.get(section);return bindings.permits(section,p.profileIdentity())&&(f==null||f.profile().equals(p.profileIdentity()));}
    public boolean tracksSection(UUID section){journal.requireHealthy();return facts.containsKey(section)||bindings.contains(section);}
    /** Resolve immutable reviewed recipe against current canonical section and route owners.
     * A stale revision or unavailable logical dependency leaves the durable guard in place.
     * Does not read the physical world and creates no historical/session observation. */
    public Optional<RoomVolumeReadback> resolveBoundProfile(UUID section,WorldCellsPort port){
        journal.requireHealthy();var b=bindings.get(section).orElse(null);if(b==null)return Optional.empty();var s=builds.section(section).orElseThrow();
        var resolved=b.recipe().resolve(s,routes,b.digest()).map(p->new RoomVolumeReadback(p,builds,routes,gateway,port));
        return resolved.filter(p->p.expected().size()==b.cells()&&p.logicalDependenciesCurrent(builds,routes,gateway,s)&&transitCurrent(p));
    }
    private boolean transitCurrent(RoomVolumeReadback p){
        var i=commissioning.view(p.profile().section().id()).orElseThrow().intent();return i.kind()!=RoomCommissioning.Kind.TRANSIT||TransitRoomProfile.current(i,p.profile(),builds);
    }
    public int retainedFacts(){journal.requireHealthy();return facts.size();}
    /** Must be planned at the current owner-thread observation, never from a captured boolean.
     * Only transitions of known condition are journaled; unchanged observations do not grow the log. */
    public Transition<Observation> planObserve(RoomVolumeReadback p,long observedVanillaTick){
        journal.requirePlanning();requireCurrentDirectInput(observedVanillaTick);var intent=requireScope(p);return planCondition(p,intent,observedVanillaTick,p.completeCheck(p.profile().section()).status());
    }
    private void requireCurrentDirectInput(long rawTick){
        if(ordered==null)return;var state=calendar.state().orElseThrow();
        if(state.anchor().elapsedTicks(rawTick)!=state.cursor()||ordered.rewound(rawTick)||ordered.pendingTick().orElse(Long.MAX_VALUE)<=state.cursor())throw new IllegalArgumentException("direct observation crosses ordered input boundary; use Post ingress");
    }
    private Transition<Observation> planCondition(RoomVolumeReadback p,RoomCommissioning.Intent intent,long observedVanillaTick,RoomVolumeReadback.Status status){
        var s=p.profile().section();var old=facts.get(s.id());String identity=p.profileIdentity();
        if(old!=null&&!old.profile().equals(identity))throw new IllegalArgumentException("explicit reprofile required");
        var condition=condition(status);
        if(condition==null||old!=null&&old.condition()==condition)return Transition.done(new Observation(status,Optional.ofNullable(old)));
        var next=new Fact(s.id(),intent.room(),s.tower(),identity,old==null?1:Math.addExact(old.revision(),1),calendar.state().orElseThrow().cursor(),observedVanillaTick,condition);
        return Transition.of(new Observation(status,Optional.of(next)),event(CHANGE,next));
    }
    private RoomCommissioning.Intent requireScope(RoomVolumeReadback p){
        bindings.requireDigest(p.profile().section().id(),p.profileIdentity());return scopeIntent(p);
    }
    private RoomCommissioning.Intent scopeIntent(RoomVolumeReadback p){
        var s=p.profile().section();if(!p.boundToLedger(builds,routes,gateway))throw new IllegalArgumentException("foreign room observation owner");
        var v=commissioning.view(s.id()).orElseThrow(()->new IllegalArgumentException("room not declared"));
        if(v.phase()!=RoomCommissioning.Phase.COMMISSIONED||!v.intent().tower().equals(s.tower())||!builds.section(s.id()).filter(s::equals).isPresent())throw new IllegalArgumentException("room not commissioned or wrong profile");
        return v.intent();
    }
    /** Composition before driver starts. The queue is session-local and can never issue positive
     * historical or offscreen authority. It reuses the actual input reducer. */
    public RoomInputInbox orderedInbox(int capacity){
        if(!journal.idle()||ordered!=null)throw new IllegalStateException("input inbox requires idle owner and single session composition");
        var inbox=new RoomInputInbox(this,journal,calendar,capacity);calendar.installInputBoundary(inbox::pendingTick);ordered=inbox;return inbox;
    }
    CellInputWatch.Witness captureScope(RoomVolumeReadback p){
        requireScope(p);var f=facts.get(p.profile().section().id());
        if(f!=null&&!f.profile().equals(p.profileIdentity()))throw new IllegalArgumentException("explicit reprofile required");
        if(!p.logicalDependenciesCurrent(builds,routes,gateway,p.profile().section()))throw new IllegalArgumentException("capture dependencies not current");
        return gateway.watchInputs(p.expected().keySet());
    }
    boolean captureScopeCurrent(RoomVolumeReadback p,CellInputWatch.Witness witness){
        if(!witness.unchanged()||!p.logicalDependenciesCurrent(builds,routes,gateway,p.profile().section()))return false;
        var v=commissioning.view(p.profile().section().id()).orElse(null);var f=facts.get(p.profile().section().id());
        if(!bindings.permits(p.profile().section().id(),p.profileIdentity()))return false;
        return v!=null&&v.phase()==RoomCommissioning.Phase.COMMISSIONED&&(f==null||f.profile().equals(p.profileIdentity()));
    }
    Transition<Observation> planCaptured(RoomVolumeReadback p,long rawTick,RoomVolumeReadback.Status status){
        journal.requirePlanning();var s=calendar.state().orElseThrow();
        if(s.anchor().elapsedTicks(rawTick)!=s.cursor()||condition(status)==null)throw new IllegalArgumentException("captured input must be at its original cursor");
        var f=facts.get(p.profile().section().id());
        if(f!=null&&f.observedVanillaTick()>rawTick)throw new IllegalArgumentException("captured input predates accepted fact");
        return planCondition(p,requireScope(p),rawTick,status);
    }
    /** Rejoin/session-local logical dependency witness. Requires the actual complete room state
     * to agree with the committed fact at capture. Does not cover physical continuity or grant
     * revenue/commissioning authority. Explicit close releases the bounded reverse index. */
    public final class DependencyWitness implements AutoCloseable {
        private final RoomVolumeReadback readback;private final Fact fact;private final CellInputWatch.Witness cells;private final long generation;
        private DependencyWitness(RoomVolumeReadback p,Fact f,CellInputWatch.Witness cells){readback=p;fact=f;this.cells=cells;generation=bindings.generation(f.section());}
        public boolean unchanged(){journal.requireHealthy();return bindings.generation(fact.section())==generation&&bindings.permits(fact.section(),fact.profile())&&cells.unchanged()&&fact.equals(facts.get(fact.section()))&&readback.logicalDependenciesCurrent(builds,routes,gateway,readback.profile().section());}
        @Override public void close(){cells.close();}
    }
    public Optional<DependencyWitness> openDependencyWitness(RoomVolumeReadback p){
        if(!journal.idle())throw new IllegalStateException("capture requires committed idle projection");requireScope(p);var f=facts.get(p.profile().section().id());
        if(f==null||!f.profile().equals(p.profileIdentity())||condition(p.completeCheck(p.profile().section()).status())!=f.condition())return Optional.empty();
        return Optional.of(new DependencyWitness(p,f,gateway.watchInputs(p.expected().keySet())));
    }
    private static Condition condition(RoomVolumeReadback.Status s){return switch(s){case MATCH->Condition.FUNCTIONAL;case FINGERPRINT_CHANGED->Condition.BLOCKED;default->null;};}
    /** Normal office due with an explicitly installed reviewed profile. The physical observation
     * and rent/agenda transition are atomic; the historical fact alone is NEVER a proof. Other
     * operational evidence still belongs to the existing PeriodProof and ManagerCash owners. */
    public Transition<CalendarTimeline.Series> planOfficeDue(UUID room,long generation,RoomVolumeReadback p,long observedVanillaTick,PeriodProof other){
        journal.requirePlanning();var office=offices.office(room).orElseThrow();
        if(!office.layout().section().equals(p.profile().section().id())||!requireScope(p).room().equals(room))throw new IllegalArgumentException("office input profile mismatch");
        if(office.phase()!=OfficeBook.Phase.ACTIVE)return cash.planDue(room,generation,p,other);
        var time=calendar.state().orElseThrow();
        // Current readback cannot answer a past due during catch-up or a rewound clock.
        if(time.anchor().elapsedTicks(observedVanillaTick)!=time.cursor()||ordered!=null&&ordered.rewound(observedVanillaTick))return cash.planDue(room,generation,s->false,(o,k,d)->RevenueProof.UNKNOWN);
        var observation=planObserve(p,observedVanillaTick);var status=observation.value().status();
        var rent=cash.planDue(room,generation,p,(o,k,d)->switch(status){case MATCH->other.status(o,k,d);case FINGERPRINT_CHANGED->RevenueProof.NOT_OPERATING;default->RevenueProof.UNKNOWN;});
        // If a second read detects a change while planning, do not persist a contradictory fact.
        if(p.completeCheck(p.profile().section()).status()!=status)throw new IllegalStateException("room observation changed during occurrence planning");
        var events=new ArrayList<>(observation.events());events.addAll(rent.events());return new Transition<>(events,rent.value(),rent.afterInstall());
    }
    Transition<CalendarTimeline.Series> planOrderedOfficeDue(UUID room,long generation,RoomVolumeReadback p,long rawTick,PeriodProof other,RoomInputInbox inbox){
        journal.requirePlanning();var time=calendar.state().orElseThrow();
        requireOfficeInputScope(room,p);
        var covered=inbox.coveredAt(p,time.cursor(),rawTick);
        if(covered.isPresent()){
            var rent=planCoveredDue(room,generation,p,other,covered.get());
            if(!inbox.coveredAt(p,time.cursor(),rawTick).equals(covered))throw new IllegalStateException("room coverage changed during occurrence planning");
            return rent;
        }
        if(time.anchor().elapsedTicks(rawTick)==time.cursor()&&!inbox.rewound(rawTick)){
            // Negative-only partial proof from this exact ordered observation; no historical interval.
            if(inbox.blockedAt(p,time.cursor())&&p.capturePhysicalChange().status()==RoomVolumeReadback.Status.FINGERPRINT_CHANGED){
                requireOfficeInputScope(room,p);return cash.planDue(room,generation,s->false,(o,k,d)->RevenueProof.NOT_OPERATING);
            }
            return planOfficeDue(room,generation,p,rawTick,other);
        }
        requireOfficeInputScope(room,p);
        var proof=inbox.blockedAt(p,time.cursor())?RevenueProof.NOT_OPERATING:RevenueProof.UNKNOWN;
        return cash.planDue(room,generation,s->false,(o,k,d)->proof);
    }
    private Transition<CalendarTimeline.Series> planCoveredDue(UUID room,long generation,RoomVolumeReadback p,PeriodProof other,Condition condition){
        // Only the scope-matched functional-room qualification is substituted; ordinary manager,
        // lease, due, and other operational evidence remain owned by ManagerCash/OfficeBook.
        return cash.planDue(room,generation,s->condition==Condition.FUNCTIONAL&&p.profile().section().equals(s),(o,k,d)->condition==Condition.BLOCKED?RevenueProof.NOT_OPERATING:other.status(o,k,d));
    }
    private void requireOfficeInputScope(UUID room,RoomVolumeReadback p){
        if(!offices.office(room).orElseThrow().layout().section().equals(p.profile().section().id())||!requireScope(p).room().equals(room))throw new IllegalArgumentException("office input profile mismatch");
    }
    private void validateFrame(List<Event> events){
        var changed=new HashSet<UUID>();for(var e:events){if(e.kind().equals(RoomProfileBindings.BIND)){validateBindingFrame(events,e);continue;}if(e.kind().equals(RoomProfileBindings.COMMISSION_BIND)){validateCommissionBinding(events,e);continue;}if(e.kind().equals(RoomProfileBindings.SUSPEND)||e.kind().equals(RoomProfileBindings.REVIEW)){validateLifecycleFrame(events,e);continue;}if(!e.kind().equals(CHANGE))continue;var f=decode(e);
            if(!changed.add(f.section())||f.acceptedAt()!=calendar.cursorForFrameValidation()||!commissioning.matchesCommittedInputScope(f.section(),f.room(),f.tower()))throw new IllegalArgumentException("invalid room input frame");
            validateNext(f);validateComposition(events,f);
        }
    }
    private void validateCommissionBinding(List<Event> events,Event e){
        var b=RoomProfileBindings.decode(e);bindings.validateNew(b);
        if(facts.containsKey(b.section()))throw new IllegalArgumentException("preexisting room fact");
        var transit=commissioning.transitIntentForFrame(b.section());
        if(transit.isPresent()){
            if(!commissioning.matchesPendingTransitInputFrame(b,events))throw new IllegalArgumentException("profile binding requires same-frame transit commission");
            validateTransitProfileForFrame(transit.orElseThrow(),b);
        }else if(!commissioning.matchesPendingOfficeInputFrame(b.section(),b.room(),b.tower(),events))throw new IllegalArgumentException("profile binding requires same-frame office commission");
    }
    private void validateTransitProfileForFrame(RoomCommissioning.Intent i,RoomProfileBindings.Binding b){
        var section=builds.verifiedSectionForFrame(b.section()).orElseThrow(()->new IllegalArgumentException("transit section not verified"));
        var p=b.recipe().resolveForFrame(section,routes,b.digest()).orElseThrow(()->new IllegalArgumentException("transit reviewed route/digest mismatch"));
        if(section.specs().size()+b.recipe().external().size()!=b.cells()||!TransitRoomProfile.forFrame(i,p,builds))throw new IllegalArgumentException("transit canonical scope not verified");
    }
    private void validateLifecycleFrame(List<Event> events,Event e){
        if(events.size()!=1)throw new IllegalArgumentException("profile lifecycle must be isolated");
        if(e.kind().equals(RoomProfileBindings.SUSPEND)){var g=bindings.validateSuspend(e);requireCommittedScope(g.section(),g.room(),g.tower());requireDetached(g.section());}
        else{var b=bindings.validateReview(e);requireCommittedScope(b.section(),b.room(),b.tower());requireDetached(b.section());commissioning.transitIntentForFrame(b.section()).ifPresent(i->validateTransitProfileForFrame(i,b));}
    }
    private void requireCommittedScope(UUID section,UUID room,TowerId tower){if(!commissioning.matchesCommittedInputScope(section,room,tower))throw new IllegalArgumentException("invalid profile lifecycle scope");}
    private void validateBindingFrame(List<Event> events,Event e){
        var b=RoomProfileBindings.decode(e);bindings.validateNew(b);var f=facts.get(b.section());
        if(events.size()!=1||!commissioning.matchesCommittedInputScope(b.section(),b.room(),b.tower())||f!=null&&!f.profile().equals(b.digest()))throw new IllegalArgumentException("invalid profile binding frame");
    }
    private static void validateComposition(List<Event> events,Fact f){
        if(events.stream().anyMatch(x->!inputFrameKind(x.kind())))throw new IllegalArgumentException("room input cannot be composed with unrelated changes");
        for(var e:events){if(e.kind().equals("cash.earn.v1")||e.kind().equals("cash.pending.v1")){if(!e.fields().getFirst().equals(f.room().toString()))throw new IllegalArgumentException("foreign room income frame");}
            if(e.kind().equals("calendar.series.v1")&&!e.fields().getFirst().equals(OfficeBook.rentSeries(f.room())))throw new IllegalArgumentException("foreign room agenda frame");}
    }
    private static boolean inputFrameKind(String k){return k.equals(CHANGE)||k.equals("cash.earn.v1")||k.equals("cash.pending.v1")||k.equals("calendar.series.v1");}
    private void validateNext(Fact f){bindings.requireDigest(f.section(),f.profile());var old=facts.get(f.section());if(old==null){if(f.revision()!=1)throw new IllegalArgumentException("initial room input revision");return;}
        if(f.revision()!=Math.addExact(old.revision(),1)||f.acceptedAt()<old.acceptedAt()||!f.profile().equals(old.profile())||!f.room().equals(old.room())||!f.tower().equals(old.tower())||f.condition()==old.condition())throw new IllegalArgumentException("invalid room input transition");
    }
    private void install(Event e){var f=decode(e);validateNext(f);facts.put(f.section(),f);}
    private void restore(Event e){var f=decode(e);if(facts.putIfAbsent(f.section(),f)!=null)throw new IllegalStateException("duplicate room input snapshot");}
    public void validateRestored(){journal.requireHealthy();validateBindingsRestored();for(var f:facts.values()){var v=commissioning.view(f.section()).orElseThrow();if(v.phase()!=RoomCommissioning.Phase.COMMISSIONED||!v.intent().room().equals(f.room())||!v.intent().tower().equals(f.tower())||f.acceptedAt()>calendar.state().orElseThrow().cursor())throw new IllegalStateException("invalid restored room input scope");}}
    private void validateBindingsRestored(){
        validateCommittedTransitGuards();
        for(var g:bindings.guards()){
        var v=commissioning.view(g.section()).orElseThrow();var f=facts.get(g.section());if(v.phase()!=RoomCommissioning.Phase.COMMISSIONED||!v.intent().room().equals(g.room())||!v.intent().tower().equals(g.tower())||f!=null&&!f.profile().equals(g.digest()))throw new IllegalStateException("invalid restored profile guard");
    }for(var b:bindings.values()){
        var v=commissioning.view(b.section()).orElseThrow();var s=builds.section(b.section()).orElseThrow();var f=facts.get(b.section());
        if(v.phase()!=RoomCommissioning.Phase.COMMISSIONED||!v.intent().room().equals(b.room())||!s.tower().equals(b.tower())||s.specs().size()+b.recipe().external().size()!=b.cells()||f!=null&&!f.profile().equals(b.digest()))throw new IllegalStateException("invalid restored profile binding");
        validateRestoredTransitBinding(v.intent(),b);
    }}
    private void validateCommittedTransitGuards(){
        for(var i:commissioning.committedTransit())if(bindings.guard(i.section()).filter(g->g.room().equals(i.room())&&g.tower().equals(i.tower())).isEmpty())throw new IllegalStateException("committed transit without reviewed profile guard");
    }
    private static void validateRestoredTransitBinding(RoomCommissioning.Intent i,RoomProfileBindings.Binding b){
        if(i.kind()==RoomCommissioning.Kind.TRANSIT&&(!Set.copyOf(i.nodes()).equals(Set.copyOf(b.recipe().nodes()))||!b.recipe().states().isEmpty()))throw new IllegalStateException("invalid restored transit scope");
    }
    private static Event event(String kind,Fact f){return Event.of(kind,f.section(),f.room(),f.tower().value(),f.profile(),f.revision(),f.acceptedAt(),f.observedVanillaTick(),f.condition());}
    private static Fact decode(Event e){var f=e.fields();return new Fact(UUID.fromString(f.get(0)),UUID.fromString(f.get(1)),new TowerId(UUID.fromString(f.get(2))),f.get(3),Long.parseLong(f.get(4)),Long.parseLong(f.get(5)),Long.parseLong(f.get(6)),Condition.valueOf(f.get(7)));}
    private Stream<Event> snapshot(){return Stream.concat(bindings.snapshot(),facts.values().stream().map(f->event(SNAP,f)));}
}
