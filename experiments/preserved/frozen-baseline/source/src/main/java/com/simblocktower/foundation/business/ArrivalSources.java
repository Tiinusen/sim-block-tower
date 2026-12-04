package com.simblocktower.foundation.business;

import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.person.PersonRegistry;
import com.simblocktower.foundation.person.TripCoordinator;
import com.simblocktower.foundation.person.PopulationLifecycle.*;
import com.simblocktower.foundation.tower.TowerRegistry;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Special external entrances. No person creation, trip, physical vehicle or monetary authority here.
 * Parking holds active capacity until proven external retirement; metro counts admissions in fixed logical windows. */
public final class ArrivalSources implements ArrivalGate {
    public enum Kind { PARKING, METRO }
    public record Source(UUID entrance,UUID section,TowerId tower,Kind kind,int capacity,long interval,long revision,boolean enabled){
        public Source{Objects.requireNonNull(entrance);Objects.requireNonNull(section);Objects.requireNonNull(tower);Objects.requireNonNull(kind);
            if(capacity<1||revision<1||(kind==Kind.PARKING?interval!=0:interval<1))throw new IllegalArgumentException("arrival source shape");}
    }
    public record Window(long index,int count){public Window{if(index<0||count<1)throw new IllegalArgumentException("metro window");}}
    private static final String REGISTER="arrival.source.v1",CHANGE="arrival.source.change.v1",ADMIT="arrival.admit.v1",RELEASE="arrival.parking.release.v1";
    private final JournalEngine journal;private final CalendarTimeline calendar;private final BuildPlanRegistry builds;private final TowerRegistry towers;private final RouteNetwork routes;private final PersonRegistry people;private final TripCoordinator trips;
    private final Map<UUID,Source> sources=new TreeMap<>();private final Set<UUID> sections=new HashSet<>();
    private final Map<UUID,Window> windows=new TreeMap<>();private final Map<UUID,UUID> parked=new TreeMap<>();private final Map<UUID,Integer> occupied=new HashMap<>();
    private Predicate<UUID> otherOwner=s->false;
    private java.util.function.BiPredicate<UUID,UUID> externalObligation=(p,e)->false;
    public ArrivalSources(JournalEngine j,CalendarTimeline calendar,BuildPlanRegistry builds,TowerRegistry towers,RouteNetwork routes,PersonRegistry people,TripCoordinator trips){
        journal=j;this.calendar=calendar;this.builds=builds;this.towers=towers;this.routes=routes;this.people=people;this.trips=trips;
        j.registerModule(new CheckpointModule("arrival-sources-v1",Map.of(REGISTER,this::installSource,CHANGE,this::change,ADMIT,this::admit,RELEASE,this::release),Map.of("snapshot.arrival.source.v1",this::installSource,"snapshot.arrival.window.v1",this::restoreWindow,"snapshot.arrival.parking.v1",this::restoreParking),this::snapshot));
        j.registerTransactionValidator(this::validateFrame);
    }
    public void installOtherOwner(Predicate<UUID> guard){journal.checkThread();otherOwner=Objects.requireNonNull(guard);}
    public void installExternalObligation(java.util.function.BiPredicate<UUID,UUID> guard){journal.checkThread();externalObligation=Objects.requireNonNull(guard);}
    public boolean ownsSection(UUID section){journal.requireHealthy();return sections.contains(section);}
    public Optional<Source> source(UUID entrance){journal.requireHealthy();return Optional.ofNullable(sources.get(entrance));}
    public Optional<UUID> parking(UUID person){journal.requireHealthy();return Optional.ofNullable(parked.get(person));}
    public int occupied(UUID entrance){journal.requireHealthy();return occupied.getOrDefault(entrance,0);}
    public Optional<Window> window(UUID entrance){journal.requireHealthy();return Optional.ofNullable(windows.get(entrance));}
    public Transition<Source> planRegister(Source source,ReceptionBook.Qualification qualification){
        journal.requirePlanning();var old=sources.get(source.entrance());if(old!=null){if(!old.equals(source))throw new IllegalArgumentException("entrance already owned");return Transition.done(old);}
        var section=validateGeometry(source);
        if(source.revision()!=1||sections.contains(source.section())||otherOwner.test(source.section())||!qualified(section,qualification))throw new IllegalArgumentException("source not commissioned");
        return Transition.of(source,sourceEvent(REGISTER,source));
    }
    public Transition<Source> planEnabled(UUID entrance,long revision,boolean enabled,ReceptionBook.Qualification qualification){
        journal.requirePlanning();var s=requireSource(entrance);if(s.revision()!=revision)throw new IllegalArgumentException("stale source revision");
        if(enabled&&!qualified(validateGeometry(s),qualification))throw new IllegalArgumentException("source not qualified");
        if(s.enabled()==enabled)return Transition.done(s);
        var next=new Source(s.entrance(),s.section(),s.tower(),s.kind(),s.capacity(),s.interval(),Math.addExact(revision,1),enabled);
        return Transition.of(next,sourceEvent(CHANGE,next));
    }
    private boolean qualified(BuildPlanRegistry.Section section,ReceptionBook.Qualification q){return builds.summary(section.id()).allSpecifiedCellsVerified()&&q.current(section);}
    private BuildPlanRegistry.Section validateGeometry(Source s){
        var section=builds.section(s.section()).orElseThrow();var node=routes.node(s.entrance()).orElseThrow();var core=towers.core(s.tower().value()).orElseThrow();int ground=core.placement().origin().y();
        if(!section.tower().equals(s.tower())||!node.tower().equals(s.tower())||node.kind()!=RouteNetwork.NodeKind.ENTRANCE||node.anchor().y()>=ground)throw new IllegalArgumentException("source requires own underground entrance");
        if(section.kind()!=BuildPlanRegistry.Kind.ROOM&&section.kind()!=BuildPlanRegistry.Kind.TRANSIT)throw new IllegalArgumentException("source section kind");
        if(section.specs().stream().anyMatch(c->c.cell().y()>=ground)||section.specs().stream().noneMatch(c->c.cell().equals(node.anchor())&&c.target().equals("air")))throw new IllegalArgumentException("source anchor outside underground section");
        return section;
    }
    /** Composed only with existing admission and initial trip; physical proof must be supplied anew for each offer. */
    @Override public List<Event> plan(UUID entrance,UUID person,ArrivalPurpose purpose,ArrivalProof proof){
        journal.requirePlanning();var s=sources.get(entrance);if(s==null){requireOrdinaryEntrance(entrance);return List.of();}long tick=calendar.state().orElseThrow().cursor();
        if(!s.enabled()||!builds.summary(s.section()).allSpecifiedCellsVerified()||!proof.current(entrance,s.revision(),tick))throw new ArrivalUnavailable("SPECIAL_ENTRANCE_UNAVAILABLE");
        if(purpose==null||s.kind()==Kind.PARKING&&purpose==ArrivalPurpose.APPLICANT)throw new ArrivalUnavailable("SPECIAL_ENTRANCE_PURPOSE_UNSUPPORTED");
        if(!capacityAvailable(s,tick))throw new ArrivalUnavailable("SPECIAL_ENTRANCE_CAPACITY");
        return List.of(admissionEvent(s,person,purpose,tick));
    }
    private void requireOrdinaryEntrance(UUID entrance){
        var node=routes.node(entrance).orElseThrow();var core=towers.core(node.tower().value()).orElseThrow();
        if(node.kind()==RouteNetwork.NodeKind.ENTRANCE&&node.anchor().y()<core.placement().origin().y())throw new ArrivalUnavailable("UNREGISTERED_UNDERGROUND_ENTRANCE");
    }
    @Override public boolean mustReturn(UUID person){journal.requireHealthy();return parked.containsKey(person);}
    @Override public List<Event> planRetainedExit(PersonRegistry.Person p){
        journal.requirePlanning();if(!retained(p)||!p.anchor().equals(parked.get(p.id())))throw new IllegalArgumentException("retained parking exit not reached");
        return List.of(releaseEvent(p.id(),p.anchor()));
    }
    private static boolean retained(PersonRegistry.Person p){return p.depth()==PersonRegistry.Depth.PERSISTENT||p.job().type()!=PersonRegistry.Employment.UNEMPLOYED;}
    private boolean capacityAvailable(Source s,long tick){
        if(s.kind()==Kind.PARKING)return occupied.getOrDefault(s.entrance(),0)<s.capacity();
        var w=windows.get(s.entrance());return w==null||w.index()<tick/s.interval()||w.index()==tick/s.interval()&&w.count()<s.capacity();
    }
    public List<Event> retirementEvents(UUID person){journal.requirePlanning();var entrance=parked.get(person);if(entrance==null)return List.of();if(!people.require(person).anchor().equals(entrance))throw new IllegalArgumentException("parking exit not reached");return List.of(releaseEvent(person,entrance));}
    private void validateFrame(List<Event> frame){
        var admissions=frame.stream().filter(e->e.kind().equals(ADMIT)).toList();if(admissions.size()>1)throw new IllegalArgumentException("one special admission per frame");
        var released=new HashSet<UUID>();
        var registering=new HashSet<UUID>();for(var e:frame)if(e.kind().equals(REGISTER))registering.add(uuid(e.fields(),0));
        for(var e:frame){switch(e.kind()){
            case "person.managed.create.v1" -> validateCreation(e,admissions,registering);
            case "person.create.v1" -> validateLegacyCreation(e,registering);
            case ADMIT -> validateAdmission(e,frame);
            case "person.managed.retire.v1" -> validateRetirement(e,frame);
            case RELEASE -> {if(!released.add(uuid(e.fields(),0)))throw new IllegalArgumentException("duplicate parking release");validateRelease(e,frame);}
            case "service.demand.release.v1", "hotel.external.release.v1" -> validateOwnerRelease(e,frame);
            default -> {}
        }}
    }
    private void validateCreation(Event e,List<Event> admissions,Set<UUID> registering){var f=e.fields();var entrance=uuid(f,3);if(registering.contains(entrance)||sources.containsKey(entrance)&&admissions.stream().noneMatch(a->a.fields().get(0).equals(f.get(3))&&a.fields().get(1).equals(f.get(0))))throw new IllegalArgumentException("special source requires atomic admission after registration");}
    private void validateLegacyCreation(Event e,Set<UUID> registering){var f=e.fields();var entrance=uuid(f,3);if(f.get(2).equals("VISITOR")&&(sources.containsKey(entrance)||registering.contains(entrance)))throw new IllegalArgumentException("special visitors require managed admission");}
    private void validateAdmission(Event e,List<Event> frame){
        var f=e.fields();var s=requireSource(uuid(f,0));var person=uuid(f,1);var purpose=ArrivalPurpose.valueOf(f.get(2));long tick=calendar.cursorForFrameValidation();
        if(!s.enabled()||!capacityAvailable(s,tick)||s.kind()==Kind.PARKING&&(parked.containsKey(person)||purpose==ArrivalPurpose.APPLICANT)||!e.equals(admissionEvent(s,person,purpose,tick)))throw new IllegalArgumentException("invalid special admission");
        if(!matchesCreation(frame,person,s.entrance())||!hasEvent(frame,"trip.start.v1",0,person)||!matchesPurpose(frame,purpose,person,s.entrance()))throw new IllegalArgumentException("admission requires person, trip and activity");
    }
    private static boolean matchesCreation(List<Event> frame,UUID p,UUID entry){return frame.stream().anyMatch(e->e.kind().equals("person.managed.create.v1")&&e.fields().get(0).equals(p.toString())&&e.fields().get(3).equals(entry.toString())&&e.fields().get(2).equals("VISITOR"));}
    private static boolean hasEvent(List<Event> frame,String kind,int field,UUID id){return frame.stream().anyMatch(e->e.kind().equals(kind)&&e.fields().get(field).equals(id.toString()));}
    private static boolean matchesPurpose(List<Event> frame,ArrivalPurpose purpose,UUID person,UUID entry){return switch(purpose){
        case SERVICE -> matchesOwner(frame,"service.demand.admit.v1",1,2,person,entry);
        case HOTEL -> matchesOwner(frame,"hotel.external.admit.v1",1,2,person,entry);
        case APPLICANT -> matchesOwner(frame,"applicant.admit.v1",2,3,person,entry);
    };}
    private static boolean matchesOwner(List<Event> frame,String kind,int p,int e,UUID person,UUID entrance){return frame.stream().anyMatch(x->x.kind().equals(kind)&&x.fields().get(p).equals(person.toString())&&x.fields().get(e).equals(entrance.toString()));}
    private void validateRetirement(Event e,List<Event> frame){UUID p=uuid(e.fields(),0);UUID entry=parked.get(p);if(entry!=null&&!frame.contains(releaseEvent(p,entry)))throw new IllegalArgumentException("parking release required");}
    private void validateOwnerRelease(Event e,List<Event> frame){var p=uuid(e.fields(),1);var entry=parked.get(p);if(entry!=null&&!frame.contains(releaseEvent(p,entry)))throw new IllegalArgumentException("external owner must release parking at exit");}
    private void validateRelease(Event e,List<Event> frame){
        UUID p=uuid(e.fields(),0),entry=uuid(e.fields(),1);var person=people.forFrameValidation(p);
        if(!entry.equals(parked.get(p))||!person.anchor().equals(entry)||trips.activeForFrameValidation(p))throw new IllegalArgumentException("parking exit not reached");
        if(hasEvent(frame,"person.managed.retire.v1",0,p))return;
        if(!retained(person)||!(hasEvent(frame,"service.demand.release.v1",1,p)||hasEvent(frame,"hotel.external.release.v1",1,p)))throw new IllegalArgumentException("parking release without closed external obligation");
    }
    private void installSource(Event e){var s=decode(e);if(sources.putIfAbsent(s.entrance(),s)!=null||!sections.add(s.section()))throw new IllegalStateException("duplicate special source");}
    private void change(Event e){var n=decode(e);var s=requireSource(n.entrance());if(!n.equals(new Source(s.entrance(),s.section(),s.tower(),s.kind(),s.capacity(),s.interval(),Math.addExact(s.revision(),1),!s.enabled())))throw new IllegalStateException("invalid source revision");sources.put(n.entrance(),n);}
    private void admit(Event e){var f=e.fields();var s=requireSource(uuid(f,0));if(s.kind()==Kind.PARKING){addParking(uuid(f,1),s);return;}long index=Long.parseLong(f.get(4))/s.interval();var old=windows.get(s.entrance());windows.put(s.entrance(),new Window(index,old!=null&&old.index()==index?Math.addExact(old.count(),1):1));}
    private void addParking(UUID p,Source s){if(s.kind()!=Kind.PARKING||occupied.getOrDefault(s.entrance(),0)>=s.capacity()||parked.putIfAbsent(p,s.entrance())!=null)throw new IllegalStateException("invalid parking reservation");occupied.merge(s.entrance(),1,Math::addExact);}
    private void release(Event e){var f=e.fields();var entry=uuid(f,1);if(!entry.equals(parked.remove(uuid(f,0))))throw new IllegalStateException("invalid parking release");occupied.compute(entry,(k,n)->n==1?null:n-1);}
    private void restoreParking(Event e){addParking(uuid(e.fields(),0),requireSource(uuid(e.fields(),1)));}
    private void restoreWindow(Event e){var f=e.fields();var s=requireSource(uuid(f,0));var w=new Window(Long.parseLong(f.get(1)),Integer.parseInt(f.get(2)));if(s.kind()!=Kind.METRO||w.count()>s.capacity()||windows.putIfAbsent(s.entrance(),w)!=null)throw new IllegalStateException("invalid metro snapshot");}
    public void validateRestored(){journal.requireHealthy();for(var s:sources.values()){validateGeometry(s);if(otherOwner.test(s.section()))throw new IllegalStateException("conflicting arrival source owner");}for(var e:parked.entrySet()){people.require(e.getKey());if(!externalObligation.test(e.getKey(),e.getValue()))throw new IllegalStateException("orphan parking reservation");}for(var e:windows.entrySet())if(e.getValue().index()>calendar.state().orElseThrow().cursor()/requireSource(e.getKey()).interval())throw new IllegalStateException("future metro window");}
    private Source requireSource(UUID e){return Objects.requireNonNull(sources.get(e),"unknown source");}
    private static UUID uuid(List<String> f,int i){return UUID.fromString(f.get(i));}
    private static Event sourceEvent(String k,Source s){return Event.of(k,s.entrance(),s.section(),s.tower().value(),s.kind(),s.capacity(),s.interval(),s.revision(),s.enabled());}
    private static Source decode(Event e){var f=e.fields();return new Source(uuid(f,0),uuid(f,1),new TowerId(uuid(f,2)),Kind.valueOf(f.get(3)),Integer.parseInt(f.get(4)),Long.parseLong(f.get(5)),Long.parseLong(f.get(6)),Boolean.parseBoolean(f.get(7)));}
    private static Event admissionEvent(Source s,UUID p,ArrivalPurpose purpose,long tick){return Event.of(ADMIT,s.entrance(),p,purpose,s.revision(),tick);}
    private static Event releaseEvent(UUID p,UUID e){return Event.of(RELEASE,p,e);}
    private Stream<Event> snapshot(){return Stream.concat(sources.values().stream().map(s->sourceEvent("snapshot.arrival.source.v1",s)),Stream.concat(windows.entrySet().stream().map(e->Event.of("snapshot.arrival.window.v1",e.getKey(),e.getValue().index(),e.getValue().count())),parked.entrySet().stream().map(e->Event.of("snapshot.arrival.parking.v1",e.getKey(),e.getValue()))));}
}
