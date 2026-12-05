package com.simblocktower.foundation.business;

import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.journal.*;
import java.util.*;
import java.util.stream.Stream;

/** Evaluation history within HotelBook's owner/module. No other booking, movement or income authority. */
public final class HotelVip {
    /** Explicit reviewed policy, never a default gameplay threshold. Elapsed intervals are not pure waiting time. */
    public record Terms(String version,long maxApproachTicks,long maxExitTicks){
        public Terms{com.simblocktower.foundation.core.Ids.text(version);if(maxApproachTicks<1||maxExitTicks<1)throw new IllegalArgumentException("VIP terms");}
    }
    public enum StayOutcome { PENDING, COMPLETED, ABANDONED }
    public enum Concern { TRANSPORT_STRESS, SUITE_CONDITION, HOTEL_SERVICE, PARKING }
    public enum Result { POSITIVE, NEGATIVE, UNVERIFIED }
    public record Active(TowerId tower,UUID room,UUID person,long stayGeneration,Terms terms,long admittedAt,long checkedInAt,long endedAt,StayOutcome outcome){
        public Active{
            Objects.requireNonNull(tower);Objects.requireNonNull(room);Objects.requireNonNull(person);Objects.requireNonNull(terms);Objects.requireNonNull(outcome);
            if(stayGeneration<1||admittedAt<0||checkedInAt< -1||endedAt< -1||checkedInAt>=0&&checkedInAt<admittedAt||endedAt>=0&&endedAt<Math.max(admittedAt,checkedInAt))throw new IllegalArgumentException("VIP timestamps");
            if((outcome==StayOutcome.PENDING)!=(endedAt==-1)||outcome==StayOutcome.COMPLETED&&checkedInAt<0)throw new IllegalArgumentException("VIP outcome");
        }
        Active checkIn(long now){if(checkedInAt>=0||outcome!=StayOutcome.PENDING)throw new IllegalArgumentException("VIP check-in already resolved");return new Active(tower,room,person,stayGeneration,terms,admittedAt,now,-1,outcome);}
        Active finish(long now,StayOutcome next){if(outcome!=StayOutcome.PENDING||next==StayOutcome.PENDING)throw new IllegalArgumentException("VIP stay already resolved");return new Active(tower,room,person,stayGeneration,terms,admittedAt,checkedInAt,now,next);}
    }
    /** Empty = evidence unavailable, not positive. An empty present set certifies that none of the scoped concerns occurred. */
    @FunctionalInterface public interface EvidencePort {Optional<Set<Concern>> concerns(Active visit);}
    public record Report(Active visit,long resolvedAt,boolean departed,Optional<Set<Concern>> evidence){
        public Report{Objects.requireNonNull(visit);Objects.requireNonNull(evidence);evidence=evidence.map(Set::copyOf);if(visit.outcome()==StayOutcome.PENDING||resolvedAt<visit.endedAt())throw new IllegalArgumentException("VIP report time/outcome");}
        public List<String> reasons(){
            var out=new ArrayList<String>();
            if(!departed)out.add("DEPARTURE_NOT_COMPLETED");
            if(visit.outcome()!=StayOutcome.COMPLETED)out.add("STAY_NOT_COMPLETED");
            if(visit.checkedInAt()>=0&&visit.checkedInAt()-visit.admittedAt()>visit.terms().maxApproachTicks())out.add("APPROACH_INTERVAL_EXCEEDED");
            if(departed&&resolvedAt-visit.endedAt()>visit.terms().maxExitTicks())out.add("EXIT_INTERVAL_EXCEEDED");
            if(evidence.isEmpty())out.add("SERVICE_EVIDENCE_UNAVAILABLE");else evidence.get().stream().sorted().map(Enum::name).forEach(out::add);
            return List.copyOf(out);
        }
        public Result result(){
            if(!departed)return Result.UNVERIFIED;
            var reasons=reasons();if(reasons.stream().anyMatch(x->!x.equals("SERVICE_EVIDENCE_UNAVAILABLE")))return Result.NEGATIVE;
            return evidence.isEmpty()?Result.UNVERIFIED:Result.POSITIVE;
        }
    }
    private final JournalEngine journal;
    private final Map<TowerId,Active> active=new HashMap<>();
    private final Map<TowerId,Report> latest=new HashMap<>();
    HotelVip(JournalEngine j){journal=j;}
    public Optional<Active> active(TowerId tower){journal.requireHealthy();return Optional.ofNullable(active.get(tower));}
    public Optional<Report> latest(TowerId tower){journal.requireHealthy();return Optional.ofNullable(latest.get(tower));}
    public boolean positive(TowerId tower){return latest(tower).filter(r->r.result()==Result.POSITIVE).isPresent();}
    Active stored(TowerId tower){return active.get(tower);}
    Collection<Active> activeVisits(){journal.requireHealthy();return List.copyOf(active.values());}
    Collection<Report> latestReports(){journal.requireHealthy();return List.copyOf(latest.values());}
    static Active start(HotelBook.Room r,HotelBook.ExternalGuest a,Terms terms,long now){return new Active(r.layout().tower(),a.room(),a.person(),a.stayGeneration(),terms,now,-1,-1,StayOutcome.PENDING);}
    static Event admitEvent(Active a){return activeEvent("hotel.vip.admit.v1",a);}
    static Event progressEvent(Active a){return activeEvent("hotel.vip.progress.v1",a);}
    static Event finishEvent(Report r){return reportEvent("hotel.vip.finish.v1",r);}
    private static List<String> fields(Active a){return Event.of("hotel.vip.fields",a.tower().value(),a.room(),a.person(),a.stayGeneration(),a.terms().version(),a.terms().maxApproachTicks(),a.terms().maxExitTicks(),a.admittedAt(),a.checkedInAt(),a.endedAt(),a.outcome()).fields();}
    private static Event activeEvent(String kind,Active a){return new Event(kind,fields(a));}
    private static Event reportEvent(String kind,Report r){var f=new ArrayList<>(fields(r.visit()));f.add(Long.toString(r.resolvedAt()));f.add(Boolean.toString(r.departed()));f.add(Boolean.toString(r.evidence().isPresent()));f.add(String.join(",",r.evidence().orElse(Set.of()).stream().sorted().map(Enum::name).toList()));return new Event(kind,f);}
    static Active decodeActive(Event e){var f=e.fields();return new Active(new TowerId(UUID.fromString(f.get(0))),UUID.fromString(f.get(1)),UUID.fromString(f.get(2)),Long.parseLong(f.get(3)),new Terms(f.get(4),Long.parseLong(f.get(5)),Long.parseLong(f.get(6))),Long.parseLong(f.get(7)),Long.parseLong(f.get(8)),Long.parseLong(f.get(9)),StayOutcome.valueOf(f.get(10)));}
    static Report decodeReport(Event e){var f=e.fields();var concerns=EnumSet.noneOf(Concern.class);if(!f.get(14).isEmpty())for(String c:f.get(14).split(","))if(!concerns.add(Concern.valueOf(c)))throw new IllegalArgumentException("duplicate VIP concern");boolean known=Boolean.parseBoolean(f.get(13));if(!known&&!concerns.isEmpty())throw new IllegalArgumentException("unknown VIP evidence");return new Report(decodeActive(e),Long.parseLong(f.get(11)),Boolean.parseBoolean(f.get(12)),known?Optional.of(concerns):Optional.empty());}
    void admit(Event e){var a=decodeActive(e);if(a.checkedInAt()!=-1||a.outcome()!=StayOutcome.PENDING||active.putIfAbsent(a.tower(),a)!=null)throw new IllegalStateException("duplicate or noninitial VIP");}
    void restoreActive(Event e){var a=decodeActive(e);if(active.putIfAbsent(a.tower(),a)!=null)throw new IllegalStateException("duplicate VIP");}
    static boolean sameVisit(Active a,HotelBook.Room r){return a!=null&&a.room().equals(r.layout().room())&&a.person().equals(r.guest())&&a.stayGeneration()==r.stayGeneration();}
    void progress(Event e){
        var a=decodeActive(e);var old=active.get(a.tower());if(old==null)throw new IllegalStateException("unknown VIP");
        var expected=a.outcome()==StayOutcome.PENDING?old.checkIn(a.checkedInAt()):old.finish(a.endedAt(),a.outcome());
        if(!expected.equals(a))throw new IllegalStateException("invalid VIP progress");active.put(a.tower(),a);
    }
    void finish(Event e){var r=decodeReport(e);var a=r.visit();if(!active.remove(a.tower(),a))throw new IllegalStateException("VIP report without active visit");var previous=latest.get(a.tower());if(previous!=null&&previous.visit().person().getLeastSignificantBits()>=a.person().getLeastSignificantBits())throw new IllegalStateException("VIP report reused");latest.put(a.tower(),r);}
    void restoreReport(Event e){var r=decodeReport(e);if(latest.putIfAbsent(r.visit().tower(),r)!=null)throw new IllegalStateException("duplicate VIP report");}
    Stream<Event> snapshot(){return Stream.concat(active.values().stream().map(a->activeEvent("snapshot.hotel.vip.active.v1",a)),latest.values().stream().map(r->reportEvent("snapshot.hotel.vip.report.v1",r)));}
}
