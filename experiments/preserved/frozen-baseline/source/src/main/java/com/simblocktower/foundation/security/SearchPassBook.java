package com.simblocktower.foundation.security;

import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.navigation.RoutePlanner;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.tower.TowerRegistry;
import java.util.*;
import java.util.stream.Stream;

/** One shared search pass per tower. Search proof is physical, not a logical trip arrival. */
public final class SearchPassBook {
    public record Pass(TowerId tower,long serial,boolean open) {}
    public record Area(TowerId tower,long serial,UUID node,long generation,UUID guard,long jobGeneration,boolean checked,long lastReport) {
        public Area{Objects.requireNonNull(tower);Objects.requireNonNull(node);if(serial<1||generation<0||jobGeneration<0||lastReport<0||(guard==null)!=(jobGeneration==0)||checked&&guard!=null)throw new IllegalArgumentException("invalid search area");}
    }
    @FunctionalInterface public interface Coverage { boolean complete(TowerId tower,List<UUID> nodes); }
    @FunctionalInterface public interface Inspection { boolean current(PersonRegistry.Person guard,RouteNetwork.Node node); }
    @FunctionalInterface public interface GuardOffer {Optional<UUID> candidate(Area area);}
    @FunctionalInterface public interface CustodyProof {boolean noRemainingAcuteOrCustody(TowerId tower);}
    public record Ports(GuardOffer guards,Inspection inspection,Coverage coverage,CustodyProof custody){public Ports{Objects.requireNonNull(guards);Objects.requireNonNull(inspection);Objects.requireNonNull(coverage);Objects.requireNonNull(custody);}}
    public record Step(boolean progressed,String reason){}
    /** Canonical area order; ordinal 512 is the closure gate, present only when coverage is checked. */
    public record WorkKey(TowerId tower,long serial,int ordinal) implements Comparable<WorkKey>{
        public int compareTo(WorkKey other){int c=tower.value().compareTo(other.tower.value());if(c!=0)return c;c=Long.compare(serial,other.serial);return c==0?Integer.compare(ordinal,other.ordinal):c;}
    }
    private java.util.function.Predicate<UUID> admission=id->true;
    public void installAdmissionGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();admission=Objects.requireNonNull(guard);}
    private static final int CLOSURE=512;
    private final NavigableMap<WorkKey,UUID> work=new TreeMap<>();
    private final Map<TowerId,Map<UUID,WorkKey>> areaKeys=new HashMap<>();
    private final Map<TowerId,Integer> unchecked=new HashMap<>();
    private final JournalEngine journal;
    private final TowerRegistry towers;
    private final RouteNetwork routes;
    private final PersonRegistry people;
    private final TripCoordinator trips;
    private final SecurityIncidents incidents;
    private final HazardBook hazards;
    private final Map<TowerId,Pass> passes=new HashMap<>();
    private final Map<TowerId,LinkedHashMap<UUID,Area>> areas=new HashMap<>();
    private final Map<UUID,Area> assignments=new HashMap<>();
    public SearchPassBook(JournalEngine j,TowerRegistry towers,RouteNetwork routes,PersonRegistry people,TripCoordinator trips,SecurityIncidents incidents,HazardBook hazards){
        journal=j;this.towers=towers;this.routes=routes;this.people=people;this.trips=trips;this.incidents=incidents;this.hazards=hazards;
        j.registerModule(new CheckpointModule("security-search-v1",Map.of("search.start.v1",this::start,"search.area.v1",this::update,"search.close.v1",this::close),Map.of("snapshot.search.pass.v1",this::restorePass,"snapshot.search.area.v1",this::restoreArea),this::snapshot));
    }
    public Optional<Pass> pass(TowerId t){journal.requireHealthy();return Optional.ofNullable(passes.get(t));}
    public List<Area> areas(TowerId t){journal.requireHealthy();return List.copyOf(areas.getOrDefault(t,new LinkedHashMap<>()).values());}
    public Optional<Area> assignment(UUID guard){journal.requireHealthy();return Optional.ofNullable(assignments.get(guard));}
    public int activeCount(){journal.requireHealthy();return work.size();}
    public Optional<WorkKey> nextActive(WorkKey after){journal.requireHealthy();if(work.isEmpty())return Optional.empty();var next=after==null?work.firstKey():work.higherKey(after);return Optional.of(next==null?work.firstKey():next);}
    public Transition<Step> planStep(WorkKey key,Ports ports,int budget){
        journal.requirePlanning();if(!work.containsKey(key))return waitFor("NO_ACTIVE_SEARCH_WORK");
        if(key.ordinal()==CLOSURE)return step(planClose(key.tower(),key.serial(),ports.coverage(),ports.custody().noRemainingAcuteOrCustody(key.tower())),"SEARCH_CLOSED");
        var a=areas.get(key.tower()).get(work.get(key));
        return a.guard()==null?assign(a,ports,budget):inspect(a,ports);
    }
    private Transition<Step> assign(Area a,Ports ports,int budget){
        var candidate=ports.guards().candidate(a);if(candidate.isEmpty())return waitFor("NO_GUARD");
        var p=people.person(candidate.get()).orElse(null);
        if(p==null||!admission.test(p.id())||!guardCurrent(p,a.tower(),p.jobGeneration())||assignments.containsKey(p.id())||!trips.canStart(p.id())||!bodyCurrent(p))return waitFor("GUARD_UNAVAILABLE");
        try{var planned=planAssign(a.tower(),a.serial(),a.node(),a.generation(),p.id(),p.jobGeneration(),budget);return new Transition<>(planned.events(),new Step(true,"SEARCH_ASSIGNED"),planned.afterInstall());}
        catch(TripCoordinator.NoRoute|RoutePlanner.BudgetExceeded ex){return waitFor("SEARCH_ROUTE_UNAVAILABLE");}
    }
    private Transition<Step> inspect(Area a,Ports ports){
        if(trips.trip(a.guard()).isPresent())return waitFor("SEARCH_TRAVEL_ACTIVE");
        var p=people.person(a.guard()).orElse(null);
        if(p==null||!guardCurrent(p,a.tower(),a.jobGeneration())||!p.anchor().equals(a.node()))return step(planRelease(a),"SEARCH_RELEASED");
        return step(planInspect(a,ports.inspection()),"AREA_CHECKED");
    }
    private boolean bodyCurrent(PersonRegistry.Person p){return p.body().state()==PersonRegistry.BodyState.NONE||people.authorizes(p.id(),p.body().entity(),p.body().generation());}
    private static Transition<Step> waitFor(String reason){return Transition.done(new Step(false,reason));}
    private static Transition<Step> step(Transition<Boolean> p,String reason){return new Transition<>(p.events(),new Step(p.value(),p.value()?reason:"AWAITING_EVIDENCE"),p.afterInstall());}
    private Pass requireOpen(TowerId t,long serial){var p=passes.get(t);if(p==null||!p.open()||p.serial()!=serial)throw new IllegalArgumentException("stale search pass");return p;}
    private RouteNetwork.Node requireNode(TowerId t,UUID n){var node=routes.node(n).orElseThrow(()->new IllegalArgumentException("unknown search area"));if(!t.equals(node.tower()))throw new IllegalArgumentException("foreign search area");return node;}
    /** Ordered canonical coverage supplied by the registered-room/area producer; not arbitrary client nodes. */
    public Transition<Boolean> planStart(TowerId t,long serial,List<UUID> nodes,Coverage coverage){
        journal.requirePlanning();var old=passes.get(t);long last=old==null?0:old.serial();
        if(serial<=last)return Transition.done(false);
        if(serial!=Math.addExact(last,1)||old!=null&&old.open())throw new IllegalArgumentException("search already active or serial gap");
        if(towers.status(t.value())!=TowerRegistry.CoreStatus.ACTIVE||nodes.isEmpty()||nodes.size()>512||new HashSet<>(nodes).size()!=nodes.size())throw new IllegalArgumentException("search coverage shape");
        for(UUID n:nodes)requireNode(t,n);
        if(!coverage.complete(t,List.copyOf(nodes)))throw new IllegalArgumentException("coverage unverified");
        var events=new ArrayList<Event>();events.add(passEvent("search.start.v1",new Pass(t,serial,true)));
        for(UUID n:nodes)events.add(areaEvent("search.area.v1",new Area(t,serial,n,0,null,0,false,0)));
        return Transition.of(true,events);
    }
    private Area requireArea(TowerId t,long serial,UUID node,long generation){requireOpen(t,serial);var a=areas.get(t).get(node);if(a==null||a.generation()!=generation)throw new IllegalArgumentException("stale search area");return a;}
    private boolean guardCurrent(PersonRegistry.Person p,TowerId t,long gen){return p.depth()==PersonRegistry.Depth.PERSISTENT&&p.job().type()==PersonRegistry.Employment.TOWER&&t.equals(p.job().tower())&&p.job().role().equals("GUARD")&&p.jobGeneration()==gen;}
    /** Start the existing trip in the same frame as the exclusive assignment. No second movement owner. */
    public Transition<Area> planAssign(TowerId t,long serial,UUID node,long generation,UUID guard,long jobGeneration,int budget){
        journal.requirePlanning();var a=requireArea(t,serial,node,generation);var p=people.require(guard);
        if(!admission.test(guard)||a.checked()||a.guard()!=null||assignments.containsKey(guard)||!guardCurrent(p,t,jobGeneration)||trips.trip(guard).isPresent())throw new IllegalArgumentException("guard or area unavailable");
        var next=new Area(t,serial,node,Math.addExact(generation,1),guard,jobGeneration,false,a.lastReport());
        var events=new ArrayList<Event>();
        if(!p.anchor().equals(node))events.addAll(trips.planStart(guard,p.revision(),node,EnumSet.of(RouteNetwork.Mode.WALK,RouteNetwork.Mode.STAIRS,RouteNetwork.Mode.ESCALATOR,RouteNetwork.Mode.LIFT),budget).events());
        events.add(areaEvent("search.area.v1",next));return Transition.of(next,events);
    }
    public Transition<Boolean> planInspect(Area mandate,Inspection proof){
        journal.requirePlanning();var a=requireArea(mandate.tower(),mandate.serial(),mandate.node(),mandate.generation());
        if(!a.equals(mandate)||a.guard()==null||a.checked())return Transition.done(false);
        var p=people.person(a.guard()).orElse(null);
        if(p==null||!guardCurrent(p,a.tower(),a.jobGeneration())||trips.trip(p.id()).isPresent()||!p.anchor().equals(a.node())||!bodyCurrent(p)||!proof.current(p,requireNode(a.tower(),a.node())))return Transition.done(false);
        return Transition.of(true,areaEvent("search.area.v1",released(a,true)));
    }
    /** Release a lost assignment without claiming the area was searched. Existing trip must first be recovered by its owner. */
    public Transition<Boolean> planRelease(Area mandate){
        journal.requirePlanning();var a=requireArea(mandate.tower(),mandate.serial(),mandate.node(),mandate.generation());
        if(!a.equals(mandate)||a.guard()==null||trips.trip(a.guard()).isPresent())return Transition.done(false);
        return Transition.of(true,areaEvent("search.area.v1",released(a,false)));
    }
    /** Fresh concrete report may reopen a checked area. Proof must be a current identified observation. */
    public Transition<Boolean> planReinspect(TowerId t,long serial,UUID node,long generation,long reportSerial,boolean verifiedNewReport){
        journal.requirePlanning();var a=requireArea(t,serial,node,generation);
        if(!verifiedNewReport||!a.checked()||reportSerial<=a.lastReport())return Transition.done(false);
        var next=new Area(t,serial,node,Math.addExact(generation,1),null,0,false,reportSerial);
        return Transition.of(true,areaEvent("search.area.v1",next));
    }
    public Transition<Boolean> planClose(TowerId t,long serial,Coverage coverage,boolean noRemainingAcuteOrCustody){
        journal.requirePlanning();requireOpen(t,serial);var current=areas(t);
        if(!noRemainingAcuteOrCustody||incidents.activeFor(t)||hazards.critical(t)||current.stream().anyMatch(a->!a.checked())||!coverage.complete(t,current.stream().map(Area::node).toList()))return Transition.done(false);
        return Transition.of(true,passEvent("search.close.v1",new Pass(t,serial,false)));
    }
    private static Area released(Area a,boolean checked){return new Area(a.tower(),a.serial(),a.node(),Math.addExact(a.generation(),1),null,0,checked,a.lastReport());}
    private void start(Event e){var p=decodePass(e);var old=passes.get(p.tower());if(!p.open()||p.serial()!=(old==null?1:Math.addExact(old.serial(),1))||old!=null&&old.open())throw new IllegalStateException("search start");restorePass(e);}
    private void close(Event e){var p=decodePass(e);requireOpen(p.tower(),p.serial());if(p.open()||areas.get(p.tower()).values().stream().anyMatch(a->!a.checked()))throw new IllegalStateException("incomplete search");areas.remove(p.tower());areaKeys.remove(p.tower());unchecked.remove(p.tower());work.remove(closure(p));passes.put(p.tower(),p);}
    private void restorePass(Event e){var p=decodePass(e);passes.put(p.tower(),p);if(p.open()){areas.put(p.tower(),new LinkedHashMap<>());areaKeys.put(p.tower(),new HashMap<>());unchecked.put(p.tower(),0);work.put(closure(p),null);}}
    private void update(Event e){var a=decodeArea(e);requireOpen(a.tower(),a.serial());var old=areas.get(a.tower()).get(a.node());if(a.generation()!=(old==null?0:Math.addExact(old.generation(),1)))throw new IllegalStateException("area generation");if(old!=null&&old.guard()!=null)assignments.remove(old.guard(),old);restoreArea(e);}
    private void restoreArea(Event e){var a=decodeArea(e);requireOpen(a.tower(),a.serial());if(a.guard()!=null&&assignments.putIfAbsent(a.guard(),a)!=null)throw new IllegalStateException("duplicate guard assignment");var old=areas.get(a.tower()).put(a.node(),a);indexArea(a,old);}
    private static WorkKey closure(Pass p){return new WorkKey(p.tower(),p.serial(),CLOSURE);}
    private void indexArea(Area a,Area old){
        var keys=areaKeys.get(a.tower());var key=keys.computeIfAbsent(a.node(),n->new WorkKey(a.tower(),a.serial(),keys.size()));
        if(key.ordinal()>=CLOSURE)throw new IllegalStateException("search area bound");
        int delta=(a.checked()?0:1)-(old==null||old.checked()?0:1);
        int count=unchecked.merge(a.tower(),delta,Math::addExact);
        if(a.checked())work.remove(key);else work.put(key,a.node());
        var closing=new WorkKey(a.tower(),a.serial(),CLOSURE);
        if(count==0)work.put(closing,null);else work.remove(closing);
    }
    public void validateRestored(){
        journal.requireHealthy();for(var p:passes.values()){
            if(towers.status(p.tower().value())!=TowerRegistry.CoreStatus.ACTIVE||p.serial()<1)throw new IllegalStateException("invalid search tower");
            if(p.open()&&(areas.get(p.tower()).isEmpty()||areas.get(p.tower()).size()>512))throw new IllegalStateException("missing search coverage");
        }
        for(var map:areas.values())for(var a:map.values()){
            requireNode(a.tower(),a.node());
            if(a.guard()!=null&&people.person(a.guard()).isEmpty())throw new IllegalStateException("missing search guard");
        }
    }
    private static Event passEvent(String k,Pass p){return Event.of(k,p.tower().value(),p.serial(),p.open());}
    private static Pass decodePass(Event e){var f=e.fields();return new Pass(new TowerId(UUID.fromString(f.get(0))),Long.parseLong(f.get(1)),Boolean.parseBoolean(f.get(2)));}
    private static Event areaEvent(String k,Area a){return Event.of(k,a.tower().value(),a.serial(),a.node(),a.generation(),a.guard()==null?"":a.guard(),a.jobGeneration(),a.checked(),a.lastReport());}
    private static Area decodeArea(Event e){var f=e.fields();return new Area(new TowerId(UUID.fromString(f.get(0))),Long.parseLong(f.get(1)),UUID.fromString(f.get(2)),Long.parseLong(f.get(3)),f.get(4).isEmpty()?null:UUID.fromString(f.get(4)),Long.parseLong(f.get(5)),Boolean.parseBoolean(f.get(6)),Long.parseLong(f.get(7)));}
    private Stream<Event> snapshot(){return Stream.concat(passes.values().stream().map(p->passEvent("snapshot.search.pass.v1",p)),areas.values().stream().flatMap(m->m.values().stream()).map(a->areaEvent("snapshot.search.area.v1",a)));}
}
