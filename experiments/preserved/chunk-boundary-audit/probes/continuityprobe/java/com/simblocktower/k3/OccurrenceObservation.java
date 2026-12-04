package com.simblocktower.k3;

import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.business.OfficeBook;
import com.simblocktower.foundation.business.RoomVolumeReadback;
import com.simblocktower.foundation.business.CashTypes.SourceKey;
import com.simblocktower.foundation.world.ChunkObservationGate;
import java.util.Objects;
import java.util.stream.Collectors;

/** Test-only binding of a clean-continuity candidate to an exact economic occurrence.
 * Does not implement either Qualification or PeriodProof. Does not grant authority.
 * A candidate result still needs proof of controlled input history, physical ingress closure,
 * and explicit acceptance of the certificate method. A later observation cannot witness a past due.
 * Only one captured profile/office revision per instance, no retained history or per-tick ledger. */
public final class OccurrenceObservation {
    public enum Result { CLEAN_ABSENT_DIAGNOSTIC, KNOWN_BLOCKED_ABSENT_DIAGNOSTIC, WRONG_OCCURRENCE, LOGICAL_CHANGED, CONTINUITY_UNKNOWN }
    private final SimulationRoot root;
    private final RoomVolumeReadback readback;
    private final OfficeBook.Office office;
    private final RegionContinuity continuity;
    private final long baselinePost,captureGeneration,inputGeneration;
    private final ObservedRentInputs inputs;
    private final RegionContinuity.BaselineCondition baselineCondition;
    /** Caller must capture actual continuity and current readback together on this Post,
     * at a committed observation. This constructor does not make an arbitrary observer authoritative. */
    public OccurrenceObservation(SimulationRoot root,RoomVolumeReadback readback,OfficeBook.Office office,RegionContinuity continuity,ObservedRentInputs inputs,long post){
        this.root=Objects.requireNonNull(root);this.readback=Objects.requireNonNull(readback);this.office=Objects.requireNonNull(office);this.continuity=Objects.requireNonNull(continuity);baselinePost=post;captureGeneration=continuity.captureGeneration();
        var section=readback.profile().section();
        if(office.phase()!=OfficeBook.Phase.ACTIVE||office.terms()==null||!office.layout().section().equals(section.id())||!office.layout().tower().equals(section.tower())||!root.offices.office(office.layout().room()).filter(office::equals).isPresent())throw new IllegalArgumentException("office/profile scope");
        var required=readback.expected().keySet().stream().map(c->new RegionContinuity.Section(new ChunkObservationGate.Key(c.dimension(),c.x()>>4,c.z()>>4),c.y()>>4)).collect(Collectors.toUnmodifiableSet());
        if(!logicalCurrent()||!continuity.covers(required)||post<0||continuity.status()!=RegionContinuity.Status.LIVE_BASELINE||continuity.observedThrough()!=post )throw new IllegalArgumentException("current complete baseline required");
        baselineCondition=continuity.baselineCondition().orElseThrow();
        var status=readback.completeCheck(section).status();
        if(status!=(baselineCondition==RegionContinuity.BaselineCondition.FUNCTIONAL?RoomVolumeReadback.Status.MATCH:RoomVolumeReadback.Status.FINGERPRINT_CHANGED))throw new IllegalArgumentException("baseline condition not physically verified");
        this.inputs=Objects.requireNonNull(inputs);inputGeneration=inputs.begin(root.sequence());
    }
    public Result inspect(SourceKey key,long period,long due,long normalPost){
        if(key==null||!office.layout().room().equals(key.room())||office.keyGeneration()!=key.lease())return Result.WRONG_OCCURRENCE;
        if(!root.offices.office(key.room()).filter(office::equals).isPresent()||!logicalCurrent()||!inputs.matches(inputGeneration,root.sequence()))return Result.LOGICAL_CHANGED;
        if(!sameOccurrence(key,period,due))return Result.WRONG_OCCURRENCE;
        if(normalPost<=baselinePost||continuity.captureGeneration()!=captureGeneration||continuity.observedThrough()!=normalPost||continuity.status()!=RegionContinuity.Status.CLEAN_ABSENT_CANDIDATE)return Result.CONTINUITY_UNKNOWN;
        return baselineCondition==RegionContinuity.BaselineCondition.FUNCTIONAL?Result.CLEAN_ABSENT_DIAGNOSTIC:Result.KNOWN_BLOCKED_ABSENT_DIAGNOSTIC;
    }
    private boolean logicalCurrent(){return readback.logicalDependenciesCurrent(root.builds,root.routes,root.world,readback.profile().section());}
    private boolean sameOccurrence(SourceKey key,long period,long due){
        if(period<0||due<0||root.calendar.state().orElseThrow().cursor()!=due||root.cash.nextPeriod(key)!=period||root.cash.dueAt(key,period)!=due)return false;
        return root.calendar.series(OfficeBook.rentSeries(key.room())).filter(s->s.due().isPresent()&&s.due().getAsLong()==due).isPresent();
    }
}
