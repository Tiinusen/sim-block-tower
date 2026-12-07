package com.simblocktower.foundation.construction;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.navigation.RoutePlanner;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerRegistry;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

/** A paid section and its dedicated crew. No external inventory mutation, spawn or teleport here. */
public final class CrewOrders {
    public record Order(UUID section,TowerId tower,UUID buyer,long membershipGeneration,UUID payment,long price,int size,UUID reception,UUID foreman){
        public Order(UUID section,TowerId tower,UUID buyer,long membershipGeneration,UUID payment,long price,int size,UUID reception){this(section,tower,buyer,membershipGeneration,payment,price,size,reception,null);}
        public boolean bootstrap(){return foreman!=null;}
        public Order{Objects.requireNonNull(section);Objects.requireNonNull(tower);Objects.requireNonNull(buyer);Objects.requireNonNull(payment);Objects.requireNonNull(reception);if(membershipGeneration<1||size<1||size>128||(foreman==null?price<=0:price!=0||size!=1||!payment.equals(section)))throw new IllegalArgumentException("order shape");}
    }
    public record Member(UUID section,UUID person,long jobGeneration){}
    public record View(Order order,boolean closed,List<Member> members){public View{members=List.copyOf(members);}}
    /** Must establish actual exclusive, durably consumed payment for exactly this quote/section.
     * This is a trusted receipt admission, NOT the external debit/custody protocol. */
    @FunctionalInterface public interface PaymentProof {boolean consumed(Order order,BuildPlanRegistry.Section section);}
    public interface Ports extends ApplicantArrivals.Departure {
        default boolean mayReturn(ApplicantArrivals.Pending a,Person p){return false;}
        default boolean departed(ApplicantArrivals.Pending a,Person p){return false;}
        /** A registered, currently available applicant at the reception, with no other obligations. */
        default Optional<UUID> applicant(Order order){return Optional.empty();}
        /** >0 selects from the registry; legacy trusted candidate selection is unchanged at 0. */
        default int indexedRecruitmentBudget(){return 0;}
        default Optional<com.simblocktower.foundation.person.ApplicantArrivals.Offer> externalApplicant(Order order){return Optional.empty();}
        boolean canRecruit(Order order,Person person);
        boolean safeReturn(Order order,Person person);
        /** Current departure and all support/body/cash/route obligations closed; not mere absence. */
        boolean departed(Order order,Person person);
        default boolean lostWorker(Order order,Person person){return false;}
    }
    public record Step(boolean progressed,String reason){}
    private static final class Record {final Order order;boolean closed;final NavigableMap<UUID,Member> members=new TreeMap<>();Record(Order o){order=o;}View view(){return new View(order,closed,new ArrayList<>(members.values()));}}
    private final JournalEngine journal;private final TowerRegistry towers;private final BuildPlanRegistry builds;private final PersonRegistry people;private final TripCoordinator trips;private final WorksiteBook sites;private final BuildAssignments leases;
    private final Function<TowerId,Optional<UUID>> reception;
    private final Map<UUID,Record> orders=new HashMap<>();private final Map<UUID,UUID> payments=new HashMap<>();private final Map<UUID,Member> members=new HashMap<>();private final NavigableSet<UUID> active=new TreeSet<>();
    private final Map<TowerId,UUID> bootstraps=new HashMap<>();
    private final Set<UUID> bootstrapForemen=new HashSet<>();
    private java.util.function.Predicate<Order> paymentGuard=o->true;
    private java.util.function.BiPredicate<TowerId,UUID> commissioned=(t,s)->false;
    public void installPaymentGuard(java.util.function.Predicate<Order> guard){journal.checkThread();paymentGuard=Objects.requireNonNull(guard);}
    public void installReceptionCommission(java.util.function.BiPredicate<TowerId,UUID> guard){journal.checkThread();commissioned=Objects.requireNonNull(guard);}
    public boolean paymentUsed(UUID id){journal.requireHealthy();return payments.containsKey(id);}
    public boolean permitsCancellation(UUID section){var r=orders.get(section);return r==null||!r.order.bootstrap();}
    public Optional<View> bootstrap(TowerId tower){journal.requireHealthy();return Optional.ofNullable(bootstraps.get(tower)).flatMap(this::view);}
    private final Map<UUID,UUID> cursors=new HashMap<>();
    private record ApplicantCursor(Employment employment,UUID after){}
    private final Map<UUID,ApplicantCursor> applicantCursors=new HashMap<>();
    private java.util.function.Predicate<UUID> recruitmentGuard=id->true;
    public void installRecruitmentGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();recruitmentGuard=Objects.requireNonNull(guard);}
    private com.simblocktower.foundation.person.ApplicantArrivals arrivals;
    public void installApplicantArrivals(com.simblocktower.foundation.person.ApplicantArrivals a){journal.checkThread();if(arrivals!=null)throw new IllegalStateException("applicant producer installed");arrivals=Objects.requireNonNull(a);}
    private UUID returnScope;
    private java.util.function.Predicate<UUID> workFinished;
    public void installLogicalCompletion(java.util.function.Predicate<UUID> finished){journal.checkThread();workFinished=Objects.requireNonNull(finished);}
    public CrewOrders(JournalEngine j,TowerRegistry towers,BuildPlanRegistry builds,PersonRegistry people,TripCoordinator trips,WorksiteBook sites,BuildAssignments leases,Function<TowerId,Optional<UUID>> reception){
        journal=j;this.towers=towers;this.builds=builds;this.people=people;this.trips=trips;this.sites=sites;this.leases=leases;this.reception=reception;workFinished=s->builds.summary(s).returnCrew();
        j.registerModule(new CheckpointModule("crew-orders-v1",Map.of("crew.order.v1",this::install,"crew.join.v1",this::join,"crew.leave.v1",this::leave,"crew.close.v1",this::close),Map.of("snapshot.crew.order.v1",this::install,"snapshot.crew.member.v1",this::join),this::snapshot));
        j.registerTransactionValidator(this::validateFrame);
    }
    public boolean drainedForShaftTransferFrame(UUID section){journal.requireFrameValidation();var r=orders.get(section);return r==null||r.closed;}
    public Optional<View> view(UUID section){journal.requireHealthy();return Optional.ofNullable(orders.get(section)).map(Record::view);}
    public Optional<Member> member(UUID id){journal.requireHealthy();return Optional.ofNullable(members.get(id));}
    /** Historical paid scope; not evidence of physical arrival or a live lease. */
    public boolean hasOrderForFrame(UUID section){journal.requireFrameValidation();return orders.containsKey(section);}
    public Optional<UUID> paidMemberForFrame(WorksiteBook.Mandate mandate){
        journal.requireFrameValidation();var r=orders.get(mandate.section());var m=members.get(mandate.builder());
        return r!=null&&!r.closed&&!r.order.bootstrap()&&r.order.tower().equals(mandate.tower())&&m!=null&&m.section().equals(mandate.section())&&m.jobGeneration()==mandate.jobGeneration()?Optional.of(r.order.payment()):Optional.empty();
    }
    public boolean busy(UUID id){return members.containsKey(id);}
    public boolean permitsTrip(UUID id){return !busy(id)||id.equals(returnScope);}
    public boolean permitsWork(UUID id,UUID section){
        var m=members.get(id);var r=orders.get(section);
        if(m==null)return r==null&&!bootstrapForemen.contains(id);
        return r!=null&&!r.closed&&m.section().equals(section)&&current(m,r);
    }
    private boolean current(Member m,Record r){return people.isBuilder(m.person(),r.order.tower())&&people.require(m.person()).jobGeneration()==m.jobGeneration();}
    public int activeCount(){journal.requireHealthy();return active.size();}
    public Optional<UUID> next(UUID after){journal.requireHealthy();if(active.isEmpty())return Optional.empty();UUID n=after==null?active.first():active.higher(after);return Optional.of(n==null?active.first():n);}
    public Transition<View> planPurchase(TowerRegistry.Actor actor,Order order,BuildPlanRegistry.Section section,PaymentProof proof){
        var plan=planOrder(actor,order,section);
        if(!plan.events().isEmpty()&&InitialDoorPlacement.shape(section).isPresent())throw new IllegalArgumentException("paired door requires durable BuildPayments receipt");
        if(!plan.events().isEmpty()&&!proof.consumed(order,section))throw new IllegalArgumentException("exclusive payment unverified");
        return plan;
    }
    /** Package-local composition: no commit without trusted legacy proof or BuildPayments same-frame consumption. */
    Transition<View> planOrder(TowerRegistry.Actor actor,Order order,BuildPlanRegistry.Section section){
        journal.requirePlanning();if(order.bootstrap())throw new IllegalArgumentException("bootstrap is not a purchase");if(!actor.player().equals(order.buyer())||!order.section().equals(section.id())||!order.tower().equals(section.tower()))throw new IllegalArgumentException("order identity");
        var old=orders.get(order.section());if(old!=null){if(!old.order.equals(order)||!builds.section(section.id()).filter(section::equals).isPresent())throw new IllegalArgumentException("order ID reuse");return Transition.done(old.view());}
        if(!towers.membership(actor.player()).filter(m->m.tower().equals(order.tower())&&m.generation()==order.membershipGeneration()).isPresent()||!reception.apply(order.tower()).filter(order.reception()::equals).isPresent())throw new IllegalArgumentException("order membership/reception");
        if(!paymentGuard.test(order)||payments.containsKey(order.payment())||builds.section(section.id()).isPresent())throw new IllegalArgumentException("payment or section already used");
        var plan=builds.planRegister(section);
        var events=new ArrayList<>(plan.events());events.add(orderEvent("crew.order.v1",order,false));return Transition.of(new View(order,false,List.of()),events);
    }
    /** Server bootstrap component: must compose with a same-frame first reception commissioning declaration. */
    public Transition<View> planBootstrap(TowerRegistry.Actor host,Order order,BuildPlanRegistry.Section section,String name){
        journal.requirePlanning();
        if(!host.serverHost()||!order.bootstrap()||section.kind()!=BuildPlanRegistry.Kind.RECEPTION||section.policy()!=BuildPlanRegistry.Policy.STRICT||!section.id().equals(order.section())||!section.tower().equals(order.tower()))throw new IllegalArgumentException("invalid bootstrap authority/section");
        var prior=bootstrap(order.tower());if(prior.isPresent()){
            if(!prior.get().order().equals(order)||!builds.section(section.id()).filter(section::equals).isPresent())throw new IllegalArgumentException("bootstrap already admitted");
            return Transition.done(prior.get());
        }
        if(towers.status(order.tower().value())!=TowerRegistry.CoreStatus.ACTIVE||!towers.membership(order.buyer()).filter(m->m.tower().equals(order.tower())&&m.generation()==order.membershipGeneration()).isPresent()||reception.apply(order.tower()).isPresent()||builds.section(section.id()).isPresent())throw new IllegalArgumentException("bootstrap tower already built or not active");
        var person=people.planCreateForeman(order.foreman(),name,order.tower(),order.reception());
        var plan=builds.planRegister(section);var m=new Member(section.id(),order.foreman(),person.value().jobGeneration());
        var events=new ArrayList<>(plan.events());events.addAll(person.events());events.add(orderEvent("crew.order.v1",order,false));events.add(memberEvent("crew.join.v1",m));
        return Transition.of(new View(order,false,List.of(m)),events);
    }
    public Transition<Step> planStep(UUID section,Ports ports,Set<Mode> modes,int routeBudget){
        journal.requirePlanning();var r=orders.get(section);if(r==null||r.closed)return waitFor("ORDER_CLOSED");
        boolean finished=workFinished.test(section);
        if(r.members.isEmpty()&&builds.summary(section).returnCrew()&&(!r.order.bootstrap()||commissioned.test(r.order.tower(),section)))return Transition.of(new Step(true,"ORDER_CLOSED"),Event.of("crew.close.v1",section));
        if(needsApplicant(r,finished)){
            var recruit=selectRecruit(r,ports,modes,routeBudget);if(recruit.value().progressed())return recruit;
        }
        if(r.members.isEmpty())return waitFor(finished?"MATERIALIZATION_PENDING":"RECRUITMENT_WAIT");
        var after=cursors.get(section);var id=after==null?r.members.firstKey():r.members.higherKey(after);if(id==null)id=r.members.firstKey();cursors.put(section,id);
        return memberStep(r,r.members.get(id),finished,ports,modes,routeBudget);
    }
    public boolean matchesApplicantOrder(TowerId tower,UUID reception,UUID section){journal.requireHealthy();var r=orders.get(section);return r!=null&&!r.order.bootstrap()&&r.order.tower().equals(tower)&&r.order.reception().equals(reception);}
    public boolean needsApplicant(UUID section){journal.requireHealthy();var r=orders.get(section);return r!=null&&!r.closed&&needsApplicant(r,workFinished.test(section));}
    private boolean needsApplicant(Record r,boolean finished){return !r.order.bootstrap()&&!finished&&r.members.size()<r.order.size()&&reception.apply(r.order.tower()).filter(r.order.reception()::equals).isPresent();}
    private Transition<Step> selectRecruit(Record r,Ports ports,Set<Mode> modes,int routeBudget){
        int budget=ports.indexedRecruitmentBudget();if(budget<0||budget>128)throw new IllegalArgumentException("recruitment budget");
        if(budget==0){var c=ports.applicant(r.order);return c.isEmpty()?waitFor("RECRUITMENT_WAIT"):recruit(r,c.get(),ports,false);}
        var section=r.order.section();var cursor=applicantCursors.getOrDefault(section,new ApplicantCursor(Employment.UNEMPLOYED,null));
        var page=people.applicants(r.order.reception(),cursor.employment(),cursor.after(),budget);
        for(var id:page){var t=recruit(r,id,ports,true);if(t.value().progressed()){applicantCursors.remove(section);return t;}}
        if(page.size()==budget){applicantCursors.put(section,new ApplicantCursor(cursor.employment(),page.getLast()));return waitFor("APPLICANT_SEARCH_PENDING");}
        if(cursor.employment()==Employment.UNEMPLOYED)applicantCursors.put(section,new ApplicantCursor(Employment.OUT_OF_TOWN,null));
        else {
            applicantCursors.remove(section);
            if(arrivals!=null){var a=arrivals.planDemand(r.order.tower(),r.order.reception(),r.order.section(),()->ports.externalApplicant(r.order),modes,routeBudget);return new Transition<>(a.events(),new Step(a.value().progressed(),a.value().reason()),a.afterInstall());}
        }
        return waitFor("RECRUITMENT_WAIT");
    }
    private Transition<Step> recruit(Record r,UUID id,Ports ports,boolean indexed){
        var p=people.person(id).orElse(null);if(p==null||!eligibleJob(p,indexed)||!recruitmentFree(p,r)||indexed&&!bodyAvailable(p)||!ports.canRecruit(r.order,p))return waitFor("APPLICANT_NOT_AVAILABLE");
        var employment=people.planEmployment(id,p.revision(),new Job(Employment.TOWER,r.order.tower(),"BUILDER"));
        var m=new Member(r.order.section(),id,employment.value().jobGeneration());var events=new ArrayList<>(employment.events());events.add(memberEvent("crew.join.v1",m));if(arrivals!=null)events.addAll(arrivals.recruitmentEvents(id));return Transition.of(new Step(true,"CREW_RECRUITED"),events);
    }
    private static boolean eligibleJob(Person p,boolean indexed){return p.job().type()==Employment.UNEMPLOYED||indexed&&p.job().type()==Employment.OUT_OF_TOWN;}
    private boolean recruitmentFree(Person p,Record r){var id=p.id();return !members.containsKey(id)&&recruitmentGuard.test(id)&&p.anchor().equals(r.order.reception())&&trips.trip(id).isEmpty()&&!sites.busy(id)&&leases.builderFree(id);}
    private boolean bodyAvailable(Person p){return p.body().state()==BodyState.NONE||people.authorizes(p.id(),p.body().entity(),p.body().generation());}
    private Transition<Step> memberStep(Record r,Member m,boolean finished,Ports ports,Set<Mode> modes,int budget){
        var p=people.require(m.person());if(sites.busy(p.id())||trips.trip(p.id()).isPresent()||!leases.builderFree(p.id()))return waitFor("WORKSITE_OR_TRAVEL_ACTIVE");
        if(r.order.bootstrap())return foremanStep(r,m,p,finished,ports,modes,budget);
        if(!current(m,r))return p.body().state()==BodyState.NONE&&ports.lostWorker(r.order,p)?Transition.of(new Step(true,"STALE_MEMBER_CLEARED"),memberEvent("crew.leave.v1",m)):waitFor("STALE_MEMBER_CLEARANCE");
        if(!finished)return waitFor("CREW_WORK_ACTIVE");
        if(!p.anchor().equals(r.order.reception()))return returnTrip(r,p,ports,modes,budget);
        if(p.body().state()!=BodyState.NONE||!ports.departed(r.order,p))return waitFor("DEPARTURE_UNVERIFIED");
        var employment=people.planEmployment(p.id(),p.revision(),new Job(Employment.OUT_OF_TOWN,null,""));var events=new ArrayList<>(employment.events());events.add(memberEvent("crew.leave.v1",m));return Transition.of(new Step(true,"CREW_DEPARTED"),events);
    }
    private Transition<Step> foremanStep(Record r,Member m,Person p,boolean finished,Ports ports,Set<Mode> modes,int budget){
        if(!current(m,r))return waitFor("FOREMAN_REPLACEMENT_REQUIRED");
        if(!finished)return waitFor("FOREMAN_WORK_ACTIVE");
        if(!commissioned.test(r.order.tower(),r.order.section()))return waitFor("RECEPTION_COMMISSION_PENDING");
        if(!p.anchor().equals(r.order.reception()))return returnTrip(r,p,ports,modes,budget);
        if(!ports.safeReturn(r.order,p))return waitFor("FOREMAN_STATION_UNVERIFIED");
        return Transition.of(new Step(true,"FOREMAN_RETURNED"),memberEvent("crew.leave.v1",m));
    }
    private Transition<Step> returnTrip(Record r,Person p,Ports ports,Set<Mode> modes,int budget){
        if(!ports.safeReturn(r.order,p))return waitFor("RETURN_NOT_SAFE");
        returnScope=p.id();try{var trip=trips.planStart(p.id(),p.revision(),r.order.reception(),modes,budget);return new Transition<>(trip.events(),new Step(true,"RETURN_STARTED"),trip.afterInstall());}
        catch(TripCoordinator.NoRoute|RoutePlanner.BudgetExceeded e){return waitFor("RETURN_ROUTE_UNAVAILABLE");}finally{returnScope=null;}
    }
    private static Transition<Step> waitFor(String reason){return Transition.done(new Step(false,reason));}
    private void install(Event e){var o=decode(e);var r=new Record(o);r.closed=Boolean.parseBoolean(e.fields().get(8));if(orders.putIfAbsent(o.section(),r)!=null||(o.bootstrap()?bootstraps.putIfAbsent(o.tower(),o.section())!=null:payments.putIfAbsent(o.payment(),o.section())!=null))throw new IllegalStateException("duplicate crew order/payment");if(o.bootstrap()&&!bootstrapForemen.add(o.foreman()))throw new IllegalStateException("duplicate bootstrap foreman");if(!r.closed)active.add(o.section());}
    private void join(Event e){var m=decodeMember(e);var r=orders.get(m.section());if(r==null||r.closed||r.members.size()>=r.order.size()||members.putIfAbsent(m.person(),m)!=null||r.members.putIfAbsent(m.person(),m)!=null)throw new IllegalStateException("duplicate/invalid crew member");}
    private void leave(Event e){var m=decodeMember(e);var r=orders.get(m.section());if(!members.remove(m.person(),m)||!r.members.remove(m.person(),m))throw new IllegalStateException("stale crew release");}
    private void close(Event e){var id=UUID.fromString(e.fields().getFirst());var r=orders.get(id);if(r==null||r.closed||!r.members.isEmpty())throw new IllegalStateException("order still active");r.closed=true;active.remove(id);cursors.remove(id);applicantCursors.remove(id);}
    private void validateFrame(List<Event> frame){
        for(var e:frame){
            if(e.kind().equals("crew.order.v1")){
                var o=decode(e);if(frame.stream().noneMatch(f->f.kind().equals("build.section.v1")&&f.fields().get(0).equals(o.section().toString())&&f.fields().get(1).equals(o.tower().value().toString())))throw new IllegalArgumentException("order requires same-frame section");
                if(o.bootstrap())validateBootstrapFrame(o,frame);
            }
            if(e.kind().equals("person.create.v1")&&e.fields().get(6).equals("FOREMAN")&&frame.stream().noneMatch(f->f.kind().equals("crew.order.v1")&&Objects.equals(decode(f).foreman(),UUID.fromString(e.fields().getFirst()))))throw new IllegalArgumentException("initial foreman requires bootstrap frame");
        }
    }
    private static void validateBootstrapFrame(Order o,List<Event> frame){
        if(frame.stream().noneMatch(f->f.kind().equals("person.create.v1")&&f.fields().get(0).equals(o.foreman().toString())&&f.fields().get(5).equals(o.tower().value().toString())&&f.fields().get(6).equals("FOREMAN")&&f.fields().get(2).equals("PERSISTENT")&&f.fields().get(3).equals(o.reception().toString())&&f.fields().get(12).equals("1"))||!frame.contains(memberEvent("crew.join.v1",new Member(o.section(),o.foreman(),1))))throw new IllegalArgumentException("bootstrap requires same-frame Foreman");
        if(frame.stream().noneMatch(f->f.kind().equals("commission.declare.new.v1")&&f.fields().get(0).equals(o.section().toString())&&f.fields().get(1).equals(o.tower().value().toString())&&f.fields().get(3).equals("RECEPTION")))throw new IllegalArgumentException("bootstrap requires same-frame commissioning intent");
    }
    public void validateRestored(){journal.requireHealthy();for(var r:orders.values()){var section=builds.section(r.order.section()).orElseThrow();if(r.order.bootstrap()&&(section.kind()!=BuildPlanRegistry.Kind.RECEPTION||people.person(r.order.foreman()).isEmpty()||r.members.values().stream().anyMatch(m->!m.person().equals(r.order.foreman()))||r.closed&&!commissioned.test(r.order.tower(),section.id())))throw new IllegalStateException("invalid bootstrap");if(!section.tower().equals(r.order.tower())||r.closed&&(!r.members.isEmpty()||!builds.summary(section.id()).returnCrew()))throw new IllegalStateException("invalid crew order");for(var m:r.members.values())if(people.require(m.person()).jobGeneration()<m.jobGeneration())throw new IllegalStateException("future crew generation");}}
    static Event orderEvent(String kind,Order o,boolean closed){var e=Event.of(kind,o.section(),o.tower().value(),o.buyer(),o.membershipGeneration(),o.payment(),o.price(),o.size(),o.reception(),closed);if(!o.bootstrap())return e;var f=new ArrayList<>(e.fields());f.add(o.foreman().toString());return new Event(kind,f);}
    static Order decode(Event e){var f=e.fields();if(f.size()!=9&&f.size()!=10)throw new IllegalArgumentException("crew order schema");return new Order(UUID.fromString(f.get(0)),new TowerId(UUID.fromString(f.get(1))),UUID.fromString(f.get(2)),Long.parseLong(f.get(3)),UUID.fromString(f.get(4)),Long.parseLong(f.get(5)),Integer.parseInt(f.get(6)),UUID.fromString(f.get(7)),f.size()==9?null:UUID.fromString(f.get(9)));}
    private static Event memberEvent(String kind,Member m){return Event.of(kind,m.section(),m.person(),m.jobGeneration());}
    private static Member decodeMember(Event e){var f=e.fields();return new Member(UUID.fromString(f.get(0)),UUID.fromString(f.get(1)),Long.parseLong(f.get(2)));}
    private Stream<Event> snapshot(){return orders.values().stream().flatMap(r->Stream.concat(Stream.of(orderEvent("snapshot.crew.order.v1",r.order,r.closed)),r.members.values().stream().map(m->memberEvent("snapshot.crew.member.v1",m))));}
}
