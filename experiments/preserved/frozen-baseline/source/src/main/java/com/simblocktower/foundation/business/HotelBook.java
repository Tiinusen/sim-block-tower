package com.simblocktower.foundation.business;

import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.navigation.RoutePlanner;
import com.simblocktower.foundation.person.*;
import java.util.*;
import java.util.stream.Stream;

/** Hotel-room hygiene is separate from construction validity. One active guest/cleaning mandate per person.
 * The registered hotel operator uses the same local receivable and manager cash chain as other services. */
public final class HotelBook {
    public enum Phase { CLEAN, RESERVED, OCCUPIED, DIRTY, ASSIGNED, CLEANING, INFESTED }
    public enum Kind { SINGLE, DOUBLE, SUITE }
    public record Layout(UUID room,TowerId tower,UUID section,UUID anchor,UUID exit,UUID operator){
        public Layout{Objects.requireNonNull(room);Objects.requireNonNull(tower);Objects.requireNonNull(section);Objects.requireNonNull(anchor);Objects.requireNonNull(exit);Objects.requireNonNull(operator);if(anchor.equals(exit)||room.equals(operator))throw new IllegalArgumentException("hotel layout");}
    }
    public record Profile(Kind kind,long stayTicks,long cleaningTicks,long infestationTicks,long fee,String version){
        public Profile{Objects.requireNonNull(kind);com.simblocktower.foundation.core.Ids.text(version);if(stayTicks<1||cleaningTicks<1||infestationTicks<1||fee<0)throw new IllegalArgumentException("hotel profile");}
    }
    public record Room(Layout layout,Profile profile,long revision,long stayGeneration,Phase phase,UUID guest,long operatorLease,long due,long dirtySince,UUID cleaner,long cleanerJob){
        public Room{
            Objects.requireNonNull(layout);Objects.requireNonNull(profile);Objects.requireNonNull(phase);
            if(revision<1||stayGeneration<0||operatorLease<0||due<0||dirtySince< -1||cleanerJob<0)throw new IllegalArgumentException("hotel state");
            validateGuest(phase,guest,operatorLease);
            validateCleaner(phase,cleaner,cleanerJob);
            validateTiming(phase,guest,due,dirtySince);
        }
        private static void validateGuest(Phase phase,UUID guest,long lease){
            boolean requiresGuest=phase==Phase.RESERVED||phase==Phase.OCCUPIED;
            boolean permitsGuest=requiresGuest||phase==Phase.DIRTY;
            if(requiresGuest&&guest==null||guest!=null&&!permitsGuest||(guest==null)!=(lease==0))throw new IllegalArgumentException("hotel guest custody");
        }
        private static void validateCleaner(Phase phase,UUID cleaner,long job){
            boolean assigned=phase==Phase.ASSIGNED||phase==Phase.CLEANING;
            if(assigned!=(cleaner!=null)||(cleaner==null)!=(job==0))throw new IllegalArgumentException("hotel cleaner custody");
        }
        private static void validateTiming(Phase phase,UUID guest,long due,long dirty){
            if((phase==Phase.OCCUPIED||phase==Phase.CLEANING)!=(due>0))throw new IllegalArgumentException("hotel due shape");
            boolean requiresDirty=phase==Phase.ASSIGNED||phase==Phase.CLEANING||phase==Phase.INFESTED||phase==Phase.DIRTY&&guest==null;
            if(requiresDirty&&dirty<0||(phase==Phase.CLEAN||phase==Phase.RESERVED||phase==Phase.OCCUPIED)&&dirty!=-1)throw new IllegalArgumentException("hotel hygiene shape");
        }
    }
    /** Full server proof, including room dependency volume and service access, not a client supplied flag. */
    @FunctionalInterface public interface CleaningAccess {boolean current(Room room,PersonRegistry.Person cleaner);}
    @FunctionalInterface public interface CleaningRoute {boolean allowed(Room room,TripCoordinator.Trip trip);}
    @FunctionalInterface public interface StayProof {boolean completed(Room room,long now);}
    @FunctionalInterface public interface CleaningProof {boolean completed(Room room,long now);}
    private WasteBook waste;
    public void installWaste(WasteBook owner){journal.checkThread();waste=Objects.requireNonNull(owner);}
    private final JournalEngine journal;private final ServiceBook services;private final OfficeBook offices;private final BuildPlanRegistry builds;
    private final RouteNetwork routes;private final PersonRegistry people;private final TripCoordinator trips;private final CalendarTimeline calendar;private final ManagerCash cash;
    private java.util.function.Predicate<UUID> visiting=id->false;
    public void installVisitGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();visiting=Objects.requireNonNull(guard);}
    public boolean blocksNewVisit(UUID person){journal.requireHealthy();UUID room=guests.get(person);return cleaners.containsKey(person)||room!=null&&blocksGuestActivity(rooms.get(room))||room==null&&externalByPerson.containsKey(person);}
    private boolean blocksGuestActivity(Room r){return r.phase()!=Phase.OCCUPIED||now()>=r.due();}
    private final Map<UUID,Room> rooms=new HashMap<>();private final Set<UUID> sections=new HashSet<>();
    // Derived from existing room state, never a new persistent source of truth.
    private final NavigableSet<UUID> active=new TreeSet<>(), clean=new TreeSet<>();
    private record Wake(long at,UUID room) implements Comparable<Wake>{public int compareTo(Wake other){int c=Long.compare(at,other.at);return c==0?room.compareTo(other.room):c;}}
    private final NavigableSet<Wake> deadlines=new TreeSet<>();
    private java.util.function.Predicate<UUID> otherActivity=id->false,admission=id->true;
    public void installAdmissionGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();admission=Objects.requireNonNull(guard);}
    private UUID travelScope;
    public void installActivityGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();otherActivity=Objects.requireNonNull(guard);}
    public boolean permitsTrip(UUID person){return !blocksNewVisit(person)||visiting.test(person)||person.equals(travelScope);}
    /** A cleaning route must be re-approved by the owning hotel after any cancellation, never generically replaced. */
    public boolean requiresCleaningRoute(UUID person){journal.requireHealthy();return cleaners.containsKey(person);}
    public int activeCount(){journal.requireHealthy();return active.size();}
    public Optional<UUID> nextActive(UUID after){journal.requireHealthy();if(active.isEmpty())return Optional.empty();UUID next=after==null?active.first():active.higher(after);return Optional.of(next==null?active.first():next);}
    public OptionalLong nextFutureDue(){journal.requireHealthy();if(deadlines.isEmpty())return OptionalLong.empty();long now=now();var next=deadlines.higher(new Wake(now,new UUID(Long.MAX_VALUE,Long.MAX_VALUE)));return next==null?OptionalLong.empty():OptionalLong.of(next.at());}
    private static Optional<Wake> wake(Room r){
        if(r.due()>0)return Optional.of(new Wake(r.due(),r.layout().room()));
        if(r.phase()==Phase.DIRTY&&r.guest()==null&&r.dirtySince()>=0){long at=r.dirtySince()>Long.MAX_VALUE-r.profile().infestationTicks()?Long.MAX_VALUE:r.dirtySince()+r.profile().infestationTicks();return Optional.of(new Wake(at,r.layout().room()));}
        return Optional.empty();
    }
    private void indexWork(Room r){if(r.phase()==Phase.CLEAN)clean.add(r.layout().room());else if(r.phase()!=Phase.INFESTED)active.add(r.layout().room());wake(r).ifPresent(deadlines::add);}
    private void unindexWork(Room r){active.remove(r.layout().room());clean.remove(r.layout().room());wake(r).ifPresent(deadlines::remove);}

    private final Map<UUID,UUID> guests=new HashMap<>(),cleaners=new HashMap<>();
    public HotelBook(JournalEngine j,ServiceBook services,OfficeBook offices,BuildPlanRegistry builds,RouteNetwork routes,PersonRegistry people,TripCoordinator trips,CalendarTimeline calendar,ManagerCash cash,PopulationLifecycle population){
        journal=j;this.services=services;this.offices=offices;this.builds=builds;this.routes=routes;this.people=people;this.trips=trips;this.calendar=calendar;this.cash=cash;this.population=population;this.vip=new HotelVip(j);
        j.registerModule(new CheckpointModule("hotel-book-v1",Map.of("hotel.create.v1",this::restore,"hotel.update.v1",this::apply,"hotel.checkout.v1",this::checkout,"hotel.external.admit.v1",this::installExternal,"hotel.external.release.v1",this::releaseExternal,"hotel.vip.admit.v1",vip::admit,"hotel.vip.progress.v1",vip::progress,"hotel.vip.finish.v1",vip::finish),Map.of("snapshot.hotel.v1",this::restore,"snapshot.hotel.external.v1",this::installExternal,"snapshot.hotel.vip.active.v1",vip::restoreActive,"snapshot.hotel.vip.report.v1",vip::restoreReport),this::snapshot));
        j.registerTransactionValidator(this::validateCheckoutFrame);
        j.registerTransactionValidator(this::validateRetirementFrame);
        j.registerTransactionValidator(this::validateExternalFrame);
        j.registerTransactionValidator(this::validateVipFrame);
    }
    public Optional<Room> room(UUID id){journal.requireHealthy();return Optional.ofNullable(rooms.get(id));}
    public boolean ownsSection(UUID id){journal.requireHealthy();return sections.contains(id);}
    private java.util.function.BiPredicate<UUID,UUID> otherRoom=(r,s)->false;
    public void installOtherRoomGuard(java.util.function.BiPredicate<UUID,UUID> guard){journal.checkThread();otherRoom=Objects.requireNonNull(guard);}
    public boolean obligated(UUID person){journal.requireHealthy();return guests.containsKey(person)||cleaners.containsKey(person)||externalByPerson.containsKey(person);}
    private java.util.function.BiPredicate<UUID,UUID> commissionGuard=(r,s)->true;
    public void installCommissionGuard(java.util.function.BiPredicate<UUID,UUID> guard){journal.checkThread();commissionGuard=Objects.requireNonNull(guard);}
    public Transition<Room> planRegister(Layout layout,Profile profile,ReceptionBook.Qualification q){
        journal.requirePlanning();if(!commissionGuard.test(layout.room(),layout.section()))throw new IllegalArgumentException("commission coordinator required");if(rooms.containsKey(layout.room())||sections.contains(layout.section())||otherRoom.test(layout.room(),layout.section())||services.room(layout.room()).isPresent()||services.ownsSection(layout.section())||offices.office(layout.room()).isPresent()||offices.ownsSection(layout.section())||!qualified(layout,q))throw new IllegalArgumentException("hotel room not available");
        var r=new Room(layout,profile,1,0,Phase.CLEAN,null,0,0,-1,null,0);return Transition.of(r,event("hotel.create.v1",r));
    }
    /** One outstanding generated guest per room; the room and person remain owned by existing reducers. */
    public record ExternalGuest(UUID room,UUID person,UUID entrance,long stayGeneration){}
    public record Offer(UUID entrance,String name,HotelVip.Terms vip,PopulationLifecycle.ArrivalProof access){public Offer(UUID entrance,String name){this(entrance,name,null);}public Offer(UUID entrance,String name,HotelVip.Terms vip){this(entrance,name,vip,PopulationLifecycle.NO_SPECIAL_PROOF);}public Offer{Objects.requireNonNull(access);Objects.requireNonNull(entrance);if(name==null||name.isBlank()||name.length()>128)throw new IllegalArgumentException("hotel visitor name");}}
    @FunctionalInterface public interface Demand {Optional<Offer> offer(Room room,long now);}
    public record DemandPorts(Demand demand,ServiceDemand.ReturnPermission returning,PopulationLifecycle.ClosurePort departure,HotelVip.EvidencePort vipEvidence){
        public DemandPorts(Demand demand,ServiceDemand.ReturnPermission returning,PopulationLifecycle.ClosurePort departure){this(demand,returning,departure,a->Optional.empty());}
        public DemandPorts{Objects.requireNonNull(demand);Objects.requireNonNull(returning);Objects.requireNonNull(departure);Objects.requireNonNull(vipEvidence);}
    }
    private final PopulationLifecycle population;
    private final HotelVip vip;
    public Optional<HotelVip.Active> activeVip(TowerId tower){return vip.active(tower);}
    public Optional<HotelVip.Report> latestVip(TowerId tower){return vip.latest(tower);}
    public boolean positiveVip(TowerId tower){return vip.positive(tower);}
    private final NavigableMap<UUID,ExternalGuest> external=new TreeMap<>();
    private final Map<UUID,ExternalGuest> externalByPerson=new HashMap<>();
    private UUID retiring;
    public boolean blocksRetirement(UUID person){journal.requireHealthy();return guests.containsKey(person)||cleaners.containsKey(person)||externalByPerson.containsKey(person)&&!person.equals(retiring);}
    public Optional<ExternalGuest> externalGuest(UUID room){journal.requireHealthy();return Optional.ofNullable(external.get(room));}
    public boolean ownsExternalReturn(UUID person,UUID entrance){journal.requireHealthy();var a=externalByPerson.get(person);return a!=null&&a.entrance().equals(entrance);}
    public int externalCount(){journal.requireHealthy();return external.size();}
    public int cleanCount(){journal.requireHealthy();return clean.size();}
    public Optional<UUID> nextClean(UUID after){journal.requireHealthy();return nextKey(clean,after);}
    public Optional<UUID> nextExternal(UUID after){journal.requireHealthy();return nextKey(external.navigableKeySet(),after);}
    private static Optional<UUID> nextKey(NavigableSet<UUID> keys,UUID after){if(keys.isEmpty())return Optional.empty();UUID next=after==null?keys.first():keys.higher(after);return Optional.of(next==null?keys.first():next);}
    public Transition<Step> planIntake(UUID id,ReceptionBook.Qualification q,DemandPorts ports,Set<RouteNetwork.Mode> modes,int budget){
        journal.requirePlanning();var r=rooms.get(id);if(r==null||r.phase()!=Phase.CLEAN||external.containsKey(id))return waiting("HOTEL_INTAKE_UNAVAILABLE");
        var op=operator(r);if(!services.operating(op,now(),q)||!qualified(r.layout(),q))return waiting("HOTEL_INTAKE_UNQUALIFIED");
        var offer=ports.demand().offer(r,now());if(offer.isEmpty())return waiting("NO_HOTEL_DEMAND");
        var o=offer.get();if(o.vip()!=null&&(r.profile().kind()!=Kind.SUITE||vip.active(r.layout().tower()).isPresent()))return waiting("VIP_SUITE_OR_VISIT_UNAVAILABLE");
        var entry=routes.node(o.entrance()).orElse(null);
        if(entry==null||entry.kind()!=RouteNetwork.NodeKind.ENTRANCE||!entry.tower().equals(r.layout().tower())||entry.id().equals(r.layout().anchor())||entry.id().equals(r.layout().exit()))return waiting("INVALID_HOTEL_ENTRANCE");
        return admitExternal(r,op,o,modes,budget);
    }
    private Transition<Step> admitExternal(Room r,ServiceBook.Room op,Offer o,Set<RouteNetwork.Mode> modes,int budget){
        try{
            var arrival=population.planVisitorArrival(o.name(),o.entrance(),r.layout().anchor(),r.layout().exit(),modes,budget,PopulationLifecycle.ArrivalPurpose.HOTEL,o.access());
            var reservation=change(r,Phase.RESERVED,Math.addExact(r.stayGeneration(),1),arrival.value(),op.generation(),0,-1,null,0);
            var a=new ExternalGuest(r.layout().room(),arrival.value(),o.entrance(),reservation.value().stayGeneration());
            var events=new ArrayList<>(arrival.events());events.addAll(reservation.events());events.add(externalEvent("hotel.external.admit.v1",a));
            if(o.vip()!=null)events.add(HotelVip.admitEvent(HotelVip.start(r,a,o.vip(),now())));
            return Transition.of(new Step(true,o.vip()==null?"HOTEL_EXTERNAL_ADMITTED":"HOTEL_VIP_ADMITTED"),events);
        }catch(PopulationLifecycle.ArrivalUnavailable ex){return waiting(ex.getMessage());}catch(TripCoordinator.NoRoute|RoutePlanner.BudgetExceeded ex){return waiting("HOTEL_EXTERNAL_ROUTE_UNAVAILABLE");}
    }
    public Transition<Step> planExternalDeparture(UUID id,DemandPorts ports,Set<RouteNetwork.Mode> modes,int budget){
        journal.requirePlanning();var a=external.get(id);if(a==null)return waiting("NO_EXTERNAL_HOTEL_GUEST");var p=people.require(a.person());
        if(guests.containsKey(p.id())||cleaners.containsKey(p.id())||trips.trip(p.id()).isPresent()||visiting.test(p.id())||otherActivity.test(p.id()))return waiting("HOTEL_ACTIVITY_ACTIVE");
        boolean retained=p.depth()==PersonRegistry.Depth.PERSISTENT||p.job().type()!=PersonRegistry.Employment.UNEMPLOYED;
        if(retained&&!population.requiresSourceReturn(p.id()))return Transition.of(new Step(true,"HOTEL_PERSON_RETAINED"),departureEvents(a,ports,false));
        if(!p.anchor().equals(a.entrance()))return externalReturn(a,p,ports,modes,budget);
        if(retained)return retainedExternalExit(a,p,ports);
        return retireExternal(a,p,ports);
    }
    private Transition<Step> externalReturn(ExternalGuest a,PersonRegistry.Person p,DemandPorts ports,Set<RouteNetwork.Mode> modes,int budget){
        if(!currentBody(p)||!ports.returning().mayReturn(p,routes.node(a.entrance()).orElseThrow())||!canTravel(p.id()))return waiting("HOTEL_RETURN_UNVERIFIED");
        try{return progressed(trip(p.id(),a.entrance(),modes,budget),"HOTEL_RETURN_STARTED");}catch(TripCoordinator.NoRoute|RoutePlanner.BudgetExceeded ex){return waiting("HOTEL_RETURN_UNAVAILABLE");}
    }
    private Transition<Step> retainedExternalExit(ExternalGuest a,PersonRegistry.Person p,DemandPorts ports){
        var exit=population.planRetainedSourceExit(p,ports.departure());if(exit.isEmpty())return waiting("RETAINED_SOURCE_EXIT_UNVERIFIED");
        var events=new ArrayList<>(exit.get());events.addAll(departureEvents(a,ports,false));return Transition.of(new Step(true,"HOTEL_RETAINED_SOURCE_EXIT"),events);
    }
    private Transition<Step> retireExternal(ExternalGuest a,PersonRegistry.Person p,DemandPorts ports){
        retiring=p.id();try{
            if(!population.retirementReady(p)||!ports.departure().allClosed(p))return waiting("HOTEL_DEPARTURE_UNVERIFIED");
            var retirement=population.planRetireVisitor(p.id(),p.revision(),p::equals);var events=new ArrayList<>(retirement.events());events.addAll(departureEvents(a,ports,true));
            return new Transition<>(events,new Step(true,"HOTEL_EXTERNAL_RETIRED"),retirement.afterInstall());
        }finally{retiring=null;}
    }
    private List<Event> departureEvents(ExternalGuest a,DemandPorts ports,boolean departed){
        var v=vip.stored(rooms.get(a.room()).layout().tower());var release=releaseEvent(a);
        if(v==null||!v.person().equals(a.person()))return List.of(release);
        var evidence=departed?ports.vipEvidence().concerns(v):Optional.<Set<HotelVip.Concern>>empty();
        return List.of(release,HotelVip.finishEvent(new HotelVip.Report(v,now(),departed,evidence)));
    }
    private Transition<Room> withVipProgress(Room old,Transition<Room> t,HotelVip.StayOutcome outcome){
        var v=vip.stored(old.layout().tower());if(!HotelVip.sameVisit(v,old))return t;
        var next=outcome==HotelVip.StayOutcome.PENDING?v.checkIn(now()):v.finish(now(),outcome);
        var events=new ArrayList<>(t.events());events.add(HotelVip.progressEvent(next));return new Transition<>(events,t.value(),t.afterInstall());
    }
    private void validateVipFrame(List<Event> frame){
        for(var e:frame)switch(e.kind()){
            case "hotel.vip.admit.v1" -> validateVipAdmission(HotelVip.decodeActive(e),frame);
            case "hotel.vip.progress.v1" -> validateVipProgress(HotelVip.decodeActive(e),frame);
            case "hotel.vip.finish.v1" -> validateVipFinish(HotelVip.decodeReport(e),frame);
            case "hotel.update.v1","hotel.checkout.v1" -> requireVipProgress(e,frame);
            case "hotel.external.release.v1" -> requireVipReport(decodeExternal(e),frame);
            default -> {}
        }
    }
    private void validateVipAdmission(HotelVip.Active v,List<Event> frame){
        if(v.admittedAt()!=calendar.cursorForFrameValidation())throw new IllegalArgumentException("VIP admission time");
        var r=rooms.get(v.room());if(r==null||r.profile().kind()!=Kind.SUITE||!r.layout().tower().equals(v.tower())||vip.stored(v.tower())!=null)throw new IllegalArgumentException("VIP suite or admission unavailable");
        if(frame.stream().filter(e->e.kind().equals("hotel.external.admit.v1")).map(HotelBook::decodeExternal).noneMatch(a->matchesVip(v,a)))throw new IllegalArgumentException("VIP needs atomic external admission");
    }
    private static boolean matchesVip(HotelVip.Active v,ExternalGuest a){return v!=null&&a!=null&&v.room().equals(a.room())&&v.person().equals(a.person())&&v.stayGeneration()==a.stayGeneration();}
    private HotelVip.Active expectedVipProgress(Event e,long at){
        var r=decode(e);var old=rooms.get(r.layout().room());var v=vip.stored(r.layout().tower());if(old==null||!HotelVip.sameVisit(v,old))return null;
        if(old.phase()==Phase.RESERVED&&r.phase()==Phase.OCCUPIED)return v.checkIn(r.due()-r.profile().stayTicks());
        if(e.kind().equals("hotel.checkout.v1"))return v.finish(r.dirtySince(),HotelVip.StayOutcome.COMPLETED);
        if((old.phase()==Phase.RESERVED||old.phase()==Phase.OCCUPIED)&&r.phase()==Phase.DIRTY)return v.finish(r.dirtySince()>=0?r.dirtySince():at,HotelVip.StayOutcome.ABANDONED);
        return null;
    }
    private void validateVipProgress(HotelVip.Active v,List<Event> frame){
        long at=v.outcome()==HotelVip.StayOutcome.PENDING?v.checkedInAt():v.endedAt();
        if(at!=calendar.cursorForFrameValidation())throw new IllegalArgumentException("VIP milestone time");
        if(frame.stream().filter(e->e.kind().equals("hotel.update.v1")||e.kind().equals("hotel.checkout.v1")).noneMatch(e->v.equals(expectedVipProgress(e,at))))throw new IllegalArgumentException("VIP progress needs actual hotel transition");
    }
    private void requireVipProgress(Event e,List<Event> frame){
        var r=decode(e);var old=rooms.get(r.layout().room());var v=vip.stored(r.layout().tower());if(old==null||!HotelVip.sameVisit(v,old)||v.outcome()!=HotelVip.StayOutcome.PENDING)return;
        // For a reservation cancelled before check-in, dirtySince=-1, but a durable event must still carry the observed cancellation tick.
        var expected=expectedVipProgress(e,calendar.cursorForFrameValidation());if(expected==null)return;
        if(frame.stream().filter(x->x.kind().equals("hotel.vip.progress.v1")).map(HotelVip::decodeActive).noneMatch(x->matchesProgress(e,x)))throw new IllegalArgumentException("VIP transition missing evaluation milestone");
    }
    private boolean matchesProgress(Event e,HotelVip.Active v){long at=v.outcome()==HotelVip.StayOutcome.PENDING?v.checkedInAt():v.endedAt();return v.equals(expectedVipProgress(e,at));}
    private void validateVipFinish(HotelVip.Report r,List<Event> frame){
        if(r.resolvedAt()!=calendar.cursorForFrameValidation())throw new IllegalArgumentException("VIP report time");
        var v=r.visit();if(!v.equals(vip.stored(v.tower())))throw new IllegalArgumentException("VIP report without current visit");
        if(frame.stream().filter(e->e.kind().equals("hotel.external.release.v1")).map(HotelBook::decodeExternal).noneMatch(a->matchesVip(v,a)))throw new IllegalArgumentException("VIP report requires external release");
        boolean retired=frame.stream().anyMatch(e->e.kind().equals("person.managed.retire.v1")&&e.fields().getFirst().equals(v.person().toString()));
        if(retired!=r.departed())throw new IllegalArgumentException("VIP report falsely claims departure");
    }
    private void requireVipReport(ExternalGuest a,List<Event> frame){
        var v=vip.stored(rooms.get(a.room()).layout().tower());if(matchesVip(v,a)&&frame.stream().filter(e->e.kind().equals("hotel.vip.finish.v1")).map(HotelVip::decodeReport).noneMatch(r->r.visit().equals(v)))throw new IllegalArgumentException("VIP release needs durable evaluation");
    }
    private void validateVipRestored(){
        for(var v:vip.activeVisits()){
            var r=rooms.get(v.room());if(r==null||r.profile().kind()!=Kind.SUITE||!r.layout().tower().equals(v.tower())||!matchesVip(v,external.get(v.room())))throw new IllegalStateException("VIP external reference missing");
            if(v.outcome()==HotelVip.StayOutcome.PENDING&&(!HotelVip.sameVisit(v,r)||r.phase()!=(v.checkedInAt()<0?Phase.RESERVED:Phase.OCCUPIED)))throw new IllegalStateException("VIP pending hotel milestone mismatch");
        }
        for(var report:vip.latestReports()){var v=report.visit();var r=rooms.get(v.room());if(r==null||r.profile().kind()!=Kind.SUITE||!r.layout().tower().equals(v.tower())||r.stayGeneration()<v.stayGeneration())throw new IllegalStateException("VIP report reference missing");if(report.departed()&&!people.retired(v.person()))throw new IllegalStateException("VIP departure missing retired identity");}
    }
    private Stream<Event> snapshot(){return Stream.concat(Stream.concat(rooms.values().stream().map(r->event("snapshot.hotel.v1",r)),external.values().stream().map(a->externalEvent("snapshot.hotel.external.v1",a))),vip.snapshot());}
    private static Event externalEvent(String kind,ExternalGuest a){return Event.of(kind,a.room(),a.person(),a.entrance(),a.stayGeneration());}
    private static Event releaseEvent(ExternalGuest a){return externalEvent("hotel.external.release.v1",a);}
    private static ExternalGuest decodeExternal(Event e){var f=e.fields();return new ExternalGuest(id(f,0),id(f,1),id(f,2),n(f,3));}
    private void installExternal(Event e){var a=decodeExternal(e);if(external.putIfAbsent(a.room(),a)!=null||externalByPerson.putIfAbsent(a.person(),a)!=null)throw new IllegalStateException("duplicate external hotel guest");}
    private void releaseExternal(Event e){var a=decodeExternal(e);if(!external.remove(a.room(),a)||!externalByPerson.remove(a.person(),a))throw new IllegalStateException("invalid hotel release");}
    private void validateExternalFrame(List<Event> frame){
        for(var e:frame){
            if(e.kind().equals("hotel.external.admit.v1"))validateExternalAdmission(decodeExternal(e),frame);
            if(e.kind().equals("person.managed.retire.v1")){var a=externalByPerson.get(id(e.fields(),0));if(a!=null&&!frame.contains(releaseEvent(a)))throw new IllegalArgumentException("hotel return obligation remains");}
            if(e.kind().equals("hotel.external.release.v1"))validateExternalRelease(decodeExternal(e),frame);
        }
    }
    private void validateExternalAdmission(ExternalGuest a,List<Event> frame){
        var r=rooms.get(a.room());String person=a.person().toString();
        if(r==null||r.phase()!=Phase.CLEAN||external.containsKey(a.room())||a.stayGeneration()!=r.stayGeneration()+1)throw new IllegalArgumentException("external hotel admission stale");
        boolean created=frame.stream().anyMatch(x->x.kind().equals("person.managed.create.v1")&&x.fields().get(0).equals(person)&&x.fields().get(3).equals(a.entrance().toString()));
        boolean route=frame.stream().anyMatch(x->x.kind().equals("trip.start.v1")&&x.fields().get(0).equals(person)&&x.fields().get(1).equals("1")&&x.fields().get(2).equals(r.layout().anchor().toString()));
        boolean reserved=frame.stream().filter(x->x.kind().equals("hotel.update.v1")).map(HotelBook::decode).anyMatch(x->x.layout().equals(r.layout())&&x.phase()==Phase.RESERVED&&a.person().equals(x.guest())&&a.stayGeneration()==x.stayGeneration());
        if(!created||!route||!reserved)throw new IllegalArgumentException("external hotel admission requires atomic person, route and stay");
    }
    private void validateExternalRelease(ExternalGuest a,List<Event> frame){
        if(!a.equals(external.get(a.room()))||guests.containsKey(a.person())||cleaners.containsKey(a.person())||trips.hasTripForFrameValidation(a.person()))throw new IllegalArgumentException("external hotel guest not released");
        var p=people.forFrameValidation(a.person());if(p.depth()==PersonRegistry.Depth.PERSISTENT||p.job().type()!=PersonRegistry.Employment.UNEMPLOYED)return;
        if(!p.anchor().equals(a.entrance())||frame.stream().noneMatch(e->e.kind().equals("person.managed.retire.v1")&&e.fields().getFirst().equals(p.id().toString())))throw new IllegalArgumentException("hotel guest requires actual exit and retirement");
    }
    private void validateExternalRestored(){for(var a:external.values()){
        var p=people.require(a.person());var r=rooms.get(a.room());var entry=routes.node(a.entrance()).orElseThrow();
        if(r==null||a.stayGeneration()<1||a.stayGeneration()>r.stayGeneration()||entry.kind()!=RouteNetwork.NodeKind.ENTRANCE||!entry.tower().equals(r.layout().tower())||!p.id().equals(PersonRegistry.managedId(p.id().getLeastSignificantBits()))||guests.containsKey(p.id())&&(!a.room().equals(guests.get(p.id()))||a.stayGeneration()!=r.stayGeneration()))throw new IllegalStateException("invalid external hotel reference");
    }}
    public Transition<Room> planReserve(UUID id,long revision,UUID guest,ReceptionBook.Qualification q){
        Room r=expected(id,revision,Phase.CLEAN);people.require(guest);var operator=operator(r);
        if(!admission.test(guest)||obligated(guest)||visiting.test(guest)||otherActivity.test(guest)||!services.operating(operator,now(),q)||!qualified(r.layout(),q))throw new IllegalArgumentException("room or guest unavailable");
        return change(r,Phase.RESERVED,Math.addExact(r.stayGeneration(),1),guest,operator.generation(),0,-1,null,0);
    }
    public Transition<TripCoordinator.Trip> planGuestTrip(UUID id,long revision,Set<RouteNetwork.Mode> modes,int budget){
        Room r=expected(id,revision);if(r.guest()==null)throw new IllegalArgumentException("no guest");
        UUID target=switch(r.phase()){case RESERVED->r.layout().anchor();case DIRTY->r.layout().exit();default->throw new IllegalArgumentException("not a guest travel phase");};
        return trip(r.guest(),target,modes,budget);
    }
    public Transition<Room> planCheckIn(UUID id,long revision,ReceptionBook.Qualification q,ReceptionBook.Presence p){
        Room r=expected(id,revision,Phase.RESERVED);
        if(!reservationQualified(r,q)||!guestAt(r,r.layout().anchor(),p))throw new IllegalArgumentException("check-in not verified");
        return checkInTransition(r);
    }
    public Transition<Room> planCheckout(UUID id,long revision,ReceptionBook.Qualification q,ReceptionBook.Presence p,StayProof proof){
        Room r=expected(id,revision,Phase.OCCUPIED);var op=operator(r);
        if(!checkoutQualified(r,op,q)||!guestAt(r,r.layout().anchor(),p)||!completionCurrent(r.guest(),()->proof.completed(r,now())))throw new IllegalArgumentException("stay not completed/qualified");
        return checkoutTransition(r,op);
    }
    private Transition<Room> checkoutTransition(Room r,ServiceBook.Room op){
        var next=next(r,Phase.DIRTY,r.stayGeneration(),r.guest(),r.operatorLease(),0,now(),null,0);var events=new ArrayList<Event>();events.add(checkoutEvent(next,r.profile().fee()));
        if(r.profile().fee()>0)events.addAll(cash.planHotelEarn(op,r.profile().fee()).events());
        if(waste!=null)events.addAll(waste.production(r.layout().tower(),WasteBook.Source.HOTEL));
        return withVipProgress(r,Transition.of(next,events),HotelVip.StayOutcome.COMPLETED);
    }
    /** Cancellation/no-paid-stay must be explicit. An occupied room is still dirty; a reservation never occupied is clean after departure. */
    public Transition<Room> planAbandon(UUID id,long revision,java.util.function.Predicate<Room> noPayment){
        Room r=expected(id,revision,Phase.RESERVED,Phase.OCCUPIED);if(!noPayment.test(r))throw new IllegalArgumentException("unresolved hotel payment");
        return abandonTransition(r);
    }
    public Transition<Room> planGuestDeparted(UUID id,long revision,ReceptionBook.Presence p){
        Room r=expected(id,revision,Phase.DIRTY);if(r.guest()==null||!guestAt(r,r.layout().exit(),p))throw new IllegalArgumentException("guest exit not verified");
        return exitTransition(r);
    }
    public Transition<Room> planAssignCleaner(UUID id,long revision,UUID person,ReceptionBook.Qualification q,CleaningAccess access){
        Room r=expected(id,revision,Phase.DIRTY);var p=people.require(person);
        if(r.guest()!=null||r.dirtySince()<0||!qualified(r.layout(),q)||!availableCleaner(r,p,access))throw new IllegalArgumentException("cleaning assignment unavailable");
        return assignTransition(r,p);
    }
    public Transition<TripCoordinator.Trip> planCleaningTrip(UUID id,long revision,Set<RouteNetwork.Mode> modes,int budget,CleaningRoute route){
        Room r=expected(id,revision,Phase.ASSIGNED);requireCleaner(r);var plan=trip(r.cleaner(),r.layout().anchor(),modes,budget);
        if(!route.allowed(r,plan.value()))throw new IllegalArgumentException("cleaning requires service-access route");return plan;
    }
    public Transition<Room> planStartCleaning(UUID id,long revision,ReceptionBook.Qualification q,ReceptionBook.Presence p,CleaningAccess access){
        Room r=expected(id,revision,Phase.ASSIGNED);var cleaner=requireCleaner(r);if(!cleaningQualified(r,cleaner,q,access)||!at(cleaner.id(),r.layout().anchor(),p))throw new IllegalArgumentException("cleaner not at qualified room");
        return startCleaningTransition(r);
    }
    public Transition<Room> planFinishCleaning(UUID id,long revision,ReceptionBook.Qualification q,ReceptionBook.Presence p,CleaningAccess access,CleaningProof proof){
        Room r=expected(id,revision,Phase.CLEANING);var cleaner=requireCleaner(r);
        if(now()<r.due()||!cleaningQualified(r,cleaner,q,access)||!at(cleaner.id(),r.layout().anchor(),p)||!completionCurrent(cleaner.id(),()->proof.completed(r,now())))throw new IllegalArgumentException("cleaning not verified");
        return finishCleaningTransition(r);
    }
    public Transition<Room> planCancelCleaning(UUID id,long revision,java.util.function.Predicate<Room> safeRelease){
        Room r=expected(id,revision,Phase.ASSIGNED,Phase.CLEANING);if(trips.trip(r.cleaner()).isPresent()||!safeRelease.test(r))throw new IllegalArgumentException("cleaning custody unresolved");
        return releaseCleaningTransition(r);
    }
    /** No automatic demolition/world write. Severe neglect becomes a durable condition requiring safe intervention. */
    public Transition<Room> planInfestation(UUID id,long revision){
        Room r=expected(id,revision,Phase.DIRTY);if(r.guest()!=null||r.dirtySince()<0||now()-r.dirtySince()<r.profile().infestationTicks())throw new IllegalArgumentException("infestation threshold not reached");
        return change(r,Phase.INFESTED,r.stayGeneration(),null,0,0,r.dirtySince(),null,0);
    }
    /** Policies supply a bounded candidate, actual work authorization and current proofs; no invented guest/worker or rate.
     * abandonUnpaid is an explicit cancellation decision AND no-paid-stay proof, not merely an unpaid observation.
     * releaseCleaner is proof of safe custody release, not a timer or job-generation mismatch. */
    public record Ports(ReceptionBook.Presence presence,StayProof stay,CleaningProof cleaning,CleaningAccess access,CleaningRoute route,
                        java.util.function.Function<Room,Optional<UUID>> cleaner,java.util.function.Predicate<Room> abandonUnpaid,
                        java.util.function.Predicate<Room> releaseCleaner){
        public Ports{Objects.requireNonNull(presence);Objects.requireNonNull(stay);Objects.requireNonNull(cleaning);Objects.requireNonNull(access);Objects.requireNonNull(route);Objects.requireNonNull(cleaner);Objects.requireNonNull(abandonUnpaid);Objects.requireNonNull(releaseCleaner);}
    }
    public record Step(boolean progressed,String reason){}
    /** One microstep for an already admitted hotel stay or hygiene obligation. No silent payment/custody recovery. */
    public Transition<Step> planStep(UUID id,ReceptionBook.Qualification q,Ports p,Set<RouteNetwork.Mode> modes,int budget){
        journal.requirePlanning();var r=rooms.get(id);if(r==null)return waiting("UNKNOWN_HOTEL");
        return switch(r.phase()){
            case CLEAN,INFESTED -> waiting("NO_ACTIVE_HOTEL_WORK");
            case RESERVED -> reservedStep(r,q,p,modes,budget);
            case OCCUPIED -> occupiedStep(r,q,p,modes,budget);
            case DIRTY -> dirtyStep(r,q,p,modes,budget);
            case ASSIGNED,CLEANING -> cleaningStep(r,q,p,modes,budget);
        };
    }
    private Transition<Step> reservedStep(Room r,ReceptionBook.Qualification q,Ports p,Set<RouteNetwork.Mode> modes,int budget){
        if(p.abandonUnpaid().test(r))return abandoned(r);
        if(!reservationQualified(r,q))return waiting("HOTEL_ADMISSION_BLOCKED");
        if(guestBusy(r))return waiting("GUEST_BUSY");
        if(!at(r.guest(),r.layout().anchor(),p.presence()))return routeStep(r,r.guest(),r.layout().anchor(),modes,budget,null);
        return progressed(checkInTransition(r),"CHECKED_IN");
    }
    private Transition<Step> occupiedStep(Room r,ReceptionBook.Qualification q,Ports p,Set<RouteNetwork.Mode> modes,int budget){
        if(p.abandonUnpaid().test(r))return abandoned(r);
        var op=operator(r);
        if(!checkoutQualified(r,op,q))return waiting("STAY_NOT_DUE_OR_OPERATOR_BLOCKED");
        if(guestBusy(r))return waiting("GUEST_BUSY");
        if(!at(r.guest(),r.layout().anchor(),p.presence()))return routeStep(r,r.guest(),r.layout().anchor(),modes,budget,null);
        if(!completionCurrent(r.guest(),()->p.stay().completed(r,now())))return waiting("STAY_UNVERIFIED");
        return progressed(checkoutTransition(r,op),"CHECKED_OUT");
    }
    private Transition<Step> abandoned(Room r){return progressed(abandonTransition(r),"STAY_ABANDONED_UNPAID");}
    private Transition<Step> dirtyStep(Room r,ReceptionBook.Qualification q,Ports p,Set<RouteNetwork.Mode> modes,int budget){
        if(r.guest()!=null){
            if(guestBusy(r))return waiting("GUEST_BUSY");
            if(!at(r.guest(),r.layout().exit(),p.presence()))return routeStep(r,r.guest(),r.layout().exit(),modes,budget,null);
            return progressed(exitTransition(r),"GUEST_EXITED");
        }
        if(now()-r.dirtySince()>=r.profile().infestationTicks())return progressed(planInfestation(r.layout().room(),r.revision()),"INFESTED");
        if(!qualified(r.layout(),q))return waiting("DIRTY_ROOM_UNQUALIFIED");
        var candidate=p.cleaner().apply(r).flatMap(people::person).orElse(null);
        if(!availableCleaner(r,candidate,p.access()))return waiting("NO_AVAILABLE_CLEANER");
        return progressed(assignTransition(r,candidate),"CLEANER_ASSIGNED");
    }
    private boolean availableCleaner(Room r,PersonRegistry.Person p,CleaningAccess proof){
        return p!=null&&admission.test(p.id())&&cleanerJob(r,p)&&!obligated(p.id())&&!visiting.test(p.id())&&!otherActivity.test(p.id())&&trips.trip(p.id()).isEmpty()&&completionCurrent(p.id(),()->proof.current(r,p));
    }
    private Transition<Step> cleaningStep(Room r,ReceptionBook.Qualification q,Ports p,Set<RouteNetwork.Mode> modes,int budget){
        if(p.releaseCleaner().test(r)&&trips.trip(r.cleaner()).isEmpty())return progressed(releaseCleaningTransition(r),"CLEANING_RELEASED");
        var worker=people.require(r.cleaner());
        if(!cleaningQualified(r,worker,q,p.access()))return waiting("CLEANING_AUTHORITY_UNAVAILABLE");
        if(!at(worker.id(),r.layout().anchor(),p.presence()))return r.phase()==Phase.ASSIGNED?routeStep(r,worker.id(),r.layout().anchor(),modes,budget,p.route()):waiting("CLEANER_PRESENCE_UNVERIFIED");
        if(r.phase()==Phase.ASSIGNED)return progressed(startCleaningTransition(r),"CLEANING_STARTED");
        if(now()<r.due()||!completionCurrent(worker.id(),()->p.cleaning().completed(r,now())))return waiting("CLEANING_UNVERIFIED");
        return progressed(finishCleaningTransition(r),"CLEANING_COMPLETED");
    }
    private Transition<Step> routeStep(Room r,UUID person,UUID target,Set<RouteNetwork.Mode> modes,int budget,CleaningRoute allowed){
        var p=people.require(person);
        if(p.anchor().equals(target)||!canTravel(person)||!currentBody(p))return waiting("HOTEL_TRAVEL_OR_PRESENCE_PENDING");
        try{var t=trip(person,target,modes,budget);if(allowed!=null&&!completionCurrent(person,()->allowed.allowed(r,t.value())))return waiting("CLEANING_ROUTE_DENIED");return progressed(t,"HOTEL_TRIP_STARTED");}
        catch(TripCoordinator.NoRoute|RoutePlanner.BudgetExceeded e){return waiting("HOTEL_ROUTE_UNAVAILABLE");}
    }
    private static Transition<Step> waiting(String reason){return Transition.done(new Step(false,reason));}
    private static <T> Transition<Step> progressed(Transition<T> t,String reason){return new Transition<>(t.events(),new Step(true,reason),t.afterInstall());}
    private boolean reservationQualified(Room r,ReceptionBook.Qualification q){var op=operator(r);return op.generation()==r.operatorLease()&&services.operating(op,now(),q)&&qualified(r.layout(),q);}
    private boolean checkoutQualified(Room r,ServiceBook.Room op,ReceptionBook.Qualification q){return now()>=r.due()&&op.generation()==r.operatorLease()&&op.active()&&services.managerCurrent(op)&&services.qualified(op.layout(),q)&&qualified(r.layout(),q);}
    private boolean guestAt(Room r,UUID target,ReceptionBook.Presence p){return !guestBusy(r)&&at(r.guest(),target,p);}
    private boolean guestBusy(Room r){return visiting.test(r.guest())||otherActivity.test(r.guest());}
    private boolean cleaningQualified(Room r,PersonRegistry.Person p,ReceptionBook.Qualification q,CleaningAccess access){return cleanerJob(r,p)&&p.jobGeneration()==r.cleanerJob()&&qualified(r.layout(),q)&&completionCurrent(p.id(),()->access.current(r,p));}
    private Transition<Room> checkInTransition(Room r){return withVipProgress(r,change(r,Phase.OCCUPIED,r.stayGeneration(),r.guest(),r.operatorLease(),Math.addExact(now(),r.profile().stayTicks()),-1,null,0),HotelVip.StayOutcome.PENDING);}
    private Transition<Room> abandonTransition(Room r){return withVipProgress(r,change(r,Phase.DIRTY,r.stayGeneration(),r.guest(),r.operatorLease(),0,r.phase()==Phase.RESERVED?-1:now(),null,0),HotelVip.StayOutcome.ABANDONED);}
    private Transition<Room> exitTransition(Room r){return change(r,r.dirtySince()<0?Phase.CLEAN:Phase.DIRTY,r.stayGeneration(),null,0,0,r.dirtySince(),null,0);}
    private Transition<Room> assignTransition(Room r,PersonRegistry.Person p){return change(r,Phase.ASSIGNED,r.stayGeneration(),null,0,0,r.dirtySince(),p.id(),p.jobGeneration());}
    private Transition<Room> startCleaningTransition(Room r){return change(r,Phase.CLEANING,r.stayGeneration(),null,0,Math.addExact(now(),r.profile().cleaningTicks()),r.dirtySince(),r.cleaner(),r.cleanerJob());}
    private Transition<Room> finishCleaningTransition(Room r){return change(r,Phase.CLEAN,r.stayGeneration(),null,0,0,-1,null,0);}
    private Transition<Room> releaseCleaningTransition(Room r){return change(r,Phase.DIRTY,r.stayGeneration(),null,0,0,r.dirtySince(),null,0);}
    private boolean qualified(Layout l,ReceptionBook.Qualification q){var s=validateLayout(l);return builds.summary(s.id()).allSpecifiedCellsVerified()&&q.current(s);}
    private BuildPlanRegistry.Section validateLayout(Layout l){
        var s=builds.section(l.section()).orElseThrow();var op=services.require(l.operator());
        if(s.kind()!=BuildPlanRegistry.Kind.ROOM||!s.tower().equals(l.tower())||!op.layout().tower().equals(l.tower())||op.profile().kind()!=ServiceBook.Kind.HOTEL_OPERATOR)throw new IllegalArgumentException("hotel layout/operator mismatch");
        for(UUID n:List.of(l.anchor(),l.exit()))if(!routes.node(n).orElseThrow().tower().equals(l.tower()))throw new IllegalArgumentException("hotel node mismatch");return s;
    }
    private Room expected(UUID id,long rev,Phase... phases){journal.requirePlanning();var r=rooms.get(id);if(r==null||r.revision()!=rev||phases.length>0&&!List.of(phases).contains(r.phase()))throw new IllegalArgumentException("stale hotel revision/phase");return r;}
    private boolean at(UUID person,UUID node,ReceptionBook.Presence proof){var p=people.require(person);long epoch=people.observationEpoch(person);return currentBody(p)&&services.at(p,node,proof)&&epoch==people.observationEpoch(person)&&currentBody(p);}
    private boolean completionCurrent(UUID id,java.util.function.BooleanSupplier proof){var p=people.require(id);long epoch=people.observationEpoch(id);return currentBody(p)&&proof.getAsBoolean()&&epoch==people.observationEpoch(id)&&currentBody(p);}
    private boolean currentBody(PersonRegistry.Person p){var b=p.body();return b.state()==PersonRegistry.BodyState.NONE||people.authorizes(p.id(),b.entity(),b.generation());}
    private static boolean cleanerJob(Room r,PersonRegistry.Person p){return p.job().type()==PersonRegistry.Employment.TOWER&&r.layout().tower().equals(p.job().tower())&&p.job().role().equals("HOUSEKEEPER");}
    private PersonRegistry.Person requireCleaner(Room r){var p=people.require(r.cleaner());if(!cleanerJob(r,p)||p.jobGeneration()!=r.cleanerJob())throw new IllegalArgumentException("stale cleaner employment");return p;}
    private ServiceBook.Room operator(Room r){return services.require(r.layout().operator());}
    private Transition<TripCoordinator.Trip> trip(UUID person,UUID target,Set<RouteNetwork.Mode> modes,int budget){var p=people.require(person);travelScope=person;try{return trips.planStart(person,p.revision(),target,modes,budget);}finally{travelScope=null;}}
    private boolean canTravel(UUID person){travelScope=person;try{return trips.canStart(person);}finally{travelScope=null;}}
    private long now(){return calendar.state().orElseThrow().cursor();}
    private static Room next(Room r,Phase p,long gen,UUID guest,long lease,long due,long dirty,UUID cleaner,long job){return new Room(r.layout(),r.profile(),Math.addExact(r.revision(),1),gen,p,guest,lease,due,dirty,cleaner,job);}
    private static Transition<Room> change(Room r,Phase p,long gen,UUID guest,long lease,long due,long dirty,UUID cleaner,long job){var n=next(r,p,gen,guest,lease,due,dirty,cleaner,job);return Transition.of(n,event("hotel.update.v1",n));}
    private void restore(Event e){Room r=decode(e);if(rooms.putIfAbsent(r.layout().room(),r)!=null||!sections.add(r.layout().section()))throw new IllegalStateException("duplicate hotel");index(r);indexWork(r);}
    private void index(Room r){UUID id=r.layout().room();if(r.guest()!=null&&(cleaners.containsKey(r.guest())||guests.putIfAbsent(r.guest(),id)!=null)||r.cleaner()!=null&&(guests.containsKey(r.cleaner())||cleaners.putIfAbsent(r.cleaner(),id)!=null))throw new IllegalStateException("duplicate hotel custody");}
    private Room validateUpdate(Room r){var old=rooms.get(r.layout().room());if(old==null||!old.layout().equals(r.layout())||!old.profile().equals(r.profile())||r.revision()!=old.revision()+1||r.stayGeneration()!=(old.phase()==Phase.CLEAN?Math.addExact(old.stayGeneration(),1):old.stayGeneration())||!allowed(old.phase(),r.phase()))throw new IllegalStateException("invalid hotel transition");return old;}
    private static boolean allowed(Phase a,Phase b){return switch(a){case CLEAN->b==Phase.RESERVED;case RESERVED->b==Phase.OCCUPIED||b==Phase.DIRTY;case OCCUPIED->b==Phase.DIRTY;case DIRTY->b==Phase.DIRTY||b==Phase.CLEAN||b==Phase.ASSIGNED||b==Phase.INFESTED;case ASSIGNED->b==Phase.CLEANING||b==Phase.DIRTY;case CLEANING->b==Phase.CLEAN||b==Phase.DIRTY;case INFESTED->false;};}
    private void install(Room old,Room r){if(old.guest()!=null)guests.remove(old.guest(),old.layout().room());if(old.cleaner()!=null)cleaners.remove(old.cleaner(),old.layout().room());index(r);unindexWork(old);indexWork(r);rooms.put(r.layout().room(),r);}
    private void apply(Event e){var r=decode(e);install(validateUpdate(r),r);}
    private void checkout(Event e){var r=decode(e);var old=validateUpdate(r);if(old.phase()!=Phase.OCCUPIED||r.phase()!=Phase.DIRTY)throw new IllegalStateException("invalid checkout");install(old,r);}
    private void validateRetirementFrame(List<Event> frame){for(Event e:frame)if(e.kind().equals("person.managed.retire.v1")){UUID p=id(e.fields(),0);if(guests.containsKey(p)||cleaners.containsKey(p))throw new IllegalArgumentException("hotel obligation remains");}}
    private void validateCheckoutFrame(List<Event> frame){
        var checkouts=frame.stream().filter(e->e.kind().equals("hotel.checkout.v1")).toList();var earnings=frame.stream().filter(e->e.kind().equals("cash.hotel.earn.v1")).toList();if(checkouts.isEmpty()&&earnings.isEmpty())return;
        if(checkouts.size()!=1)throw new IllegalArgumentException("one checkout per frame");var event=checkouts.getFirst();var r=decode(event);var old=validateUpdate(r);long fee=n(event.fields(),21);var op=services.stored(r.layout().operator());
        if(old.phase()!=Phase.OCCUPIED||r.phase()!=Phase.DIRTY||fee!=r.profile().fee()||earnings.size()!=(fee>0?1:0))throw new IllegalArgumentException("hotel checkout/fee mismatch");
        if(fee>0&&!cash.matchesServiceEarn(earnings.getFirst(),op,fee))throw new IllegalArgumentException("hotel earning mismatch");
        if(waste!=null&&!waste.production(r.layout().tower(),WasteBook.Source.HOTEL).equals(WasteBook.productionEvents(frame)))throw new IllegalArgumentException("hotel outcome/waste mismatch");
    }
    public void validateRestored(){journal.requireHealthy();validateExternalRestored();validateVipRestored();for(var r:rooms.values()){validateLayout(r.layout());if(offices.office(r.layout().room()).isPresent()||offices.ownsSection(r.layout().section())||services.room(r.layout().room()).isPresent()||services.ownsSection(r.layout().section()))throw new IllegalStateException("duplicate hotel room ownership");if(r.guest()!=null)people.require(r.guest());if(r.cleaner()!=null)people.require(r.cleaner());}}
    private static Event event(String kind,Room r){var l=r.layout();var p=r.profile();return Event.of(kind,l.room(),l.tower().value(),l.section(),l.anchor(),l.exit(),l.operator(),p.kind(),p.stayTicks(),p.cleaningTicks(),p.infestationTicks(),p.fee(),p.version(),r.revision(),r.stayGeneration(),r.phase(),r.guest()==null?"":r.guest(),r.operatorLease(),r.due(),r.dirtySince(),r.cleaner()==null?"":r.cleaner(),r.cleanerJob());}
    private static Event checkoutEvent(Room r,long fee){var f=new ArrayList<>(event("hotel.checkout.v1",r).fields());f.add(Long.toString(fee));return new Event("hotel.checkout.v1",f);}
    private static Room decode(Event e){var f=e.fields();var l=new Layout(id(f,0),new TowerId(id(f,1)),id(f,2),id(f,3),id(f,4),id(f,5));var p=new Profile(Kind.valueOf(f.get(6)),n(f,7),n(f,8),n(f,9),n(f,10),f.get(11));return new Room(l,p,n(f,12),n(f,13),Phase.valueOf(f.get(14)),f.get(15).isEmpty()?null:id(f,15),n(f,16),n(f,17),n(f,18),f.get(19).isEmpty()?null:id(f,19),n(f,20));}
    private static UUID id(List<String> f,int i){return UUID.fromString(f.get(i));}private static long n(List<String> f,int i){return Long.parseLong(f.get(i));}
}
