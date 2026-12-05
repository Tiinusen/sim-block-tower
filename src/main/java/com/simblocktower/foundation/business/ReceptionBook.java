package com.simblocktower.foundation.business;

import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.person.PersonRegistry;
import com.simblocktower.foundation.person.TripCoordinator;
import java.util.*;
import java.util.stream.Stream;

/** Registered station layout and staff assignment. Physical commissioning remains a trusted proof boundary. */
public final class ReceptionBook {
    public enum Role { RENTAL, CASHIER, MAINTENANCE, GUARD }
    public record Layout(TowerId tower,UUID section,List<UUID> stations,UUID returns,UUID queue,UUID rentalApplicant) {
        /** Historical fixture/layout. No distinct applicant footprint has been declared. */
        public Layout(TowerId tower,UUID section,List<UUID> stations,UUID returns,UUID queue){this(tower,section,stations,returns,queue,null);}
        public Layout {
            Objects.requireNonNull(tower);Objects.requireNonNull(section);Objects.requireNonNull(returns);Objects.requireNonNull(queue);
            stations=List.copyOf(stations);
            if(stations.size()!=Role.values().length||new HashSet<>(stations).size()!=stations.size()||stations.contains(returns)||stations.contains(queue)||returns.equals(queue))throw new IllegalArgumentException("distinct reception stations required");
            if(rentalApplicant!=null&&(stations.contains(rentalApplicant)||rentalApplicant.equals(returns)||rentalApplicant.equals(queue)))throw new IllegalArgumentException("distinct rental applicant station required");
        }
        public UUID station(Role role){return stations.get(role.ordinal());}
        public boolean distinctRentalApplicant(){return rentalApplicant!=null;}
        /** Legacy callers remain readable, but new native custody requires a declared distinct footprint. */
        public UUID rentalHandover(){return distinctRentalApplicant()?rentalApplicant:station(Role.RENTAL);}
        public List<UUID> nodes(){var n=new ArrayList<>(stations);n.add(returns);n.add(queue);if(rentalApplicant!=null)n.add(rentalApplicant);return List.copyOf(n);}
    }
    public record Post(TowerId tower,Role role,UUID person,long jobGeneration,long revision) {}
    @FunctionalInterface public interface Qualification {boolean current(BuildPlanRegistry.Section section);}
    @FunctionalInterface public interface Presence {boolean current(PersonRegistry.Person person,UUID node);}
    private record Key(TowerId tower,Role role) {}
    private final JournalEngine journal;
    private final BuildPlanRegistry builds;
    private final RouteNetwork routes;
    private final PersonRegistry people;
    private final TripCoordinator trips;
    private final Map<TowerId,Layout> layouts=new HashMap<>();
    private final Map<Key,Post> posts=new HashMap<>();
    private final Map<UUID,Key> assigned=new HashMap<>();
    public ReceptionBook(JournalEngine journal,BuildPlanRegistry builds,RouteNetwork routes,PersonRegistry people,TripCoordinator trips){
        this.journal=journal;this.builds=builds;this.routes=routes;this.people=people;this.trips=trips;
        journal.registerModule(new CheckpointModule("reception-book-v1",Map.of("reception.layout.v1",this::installLayout,"reception.layout.v2",this::installLayout,"reception.post.v1",this::installPost),Map.of("snapshot.reception.layout.v1",this::installLayout,"snapshot.reception.layout.v2",this::installLayout,"snapshot.reception.post.v1",this::installPost),this::snapshot));
    }
    public Optional<Layout> layout(TowerId tower){journal.requireHealthy();return Optional.ofNullable(layouts.get(tower));}
    public Optional<Post> post(TowerId tower,Role role){journal.requireHealthy();return Optional.ofNullable(posts.get(new Key(tower,role)));}
    /** This does not spawn staff or commission an unobserved structure. */
    private java.util.function.BiPredicate<TowerId,UUID> commissionGuard=(t,s)->true;
    public void installCommissionGuard(java.util.function.BiPredicate<TowerId,UUID> guard){journal.checkThread();commissionGuard=Objects.requireNonNull(guard);}
    public Transition<Boolean> planRegister(Layout layout,Qualification proof){
        journal.requirePlanning();if(!commissionGuard.test(layout.tower(),layout.section()))throw new IllegalArgumentException("commission coordinator required");var old=layouts.get(layout.tower());
        if(old!=null){if(!old.equals(layout))throw new IllegalArgumentException("layout replacement requires explicit protocol");return Transition.done(false);}
        var section=validateLayout(layout);
        if(!builds.summary(section.id()).allSpecifiedCellsVerified()||!proof.current(section))throw new IllegalArgumentException("reception not qualified");
        return Transition.of(true,event(layout.distinctRentalApplicant()?"reception.layout.v2":"reception.layout.v1",layout));
    }
    public Transition<Post> planAssign(TowerId tower,Role role,UUID person,long expectedRevision){
        journal.requirePlanning();if(!layouts.containsKey(tower))throw new IllegalArgumentException("no reception");
        var key=new Key(tower,role);var old=posts.get(key);long revision=old==null?0:old.revision();
        if(revision!=expectedRevision)throw new IllegalArgumentException("stale post revision");
        var p=people.person(person).orElseThrow();requireEmployment(p,tower,role);
        if(assigned.containsKey(person)&&!assigned.get(person).equals(key))throw new IllegalArgumentException("already assigned elsewhere");
        if(old!=null&&old.person().equals(person)&&old.jobGeneration()==p.jobGeneration())return Transition.done(old);
        var next=new Post(tower,role,person,p.jobGeneration(),Math.addExact(revision,1));
        return Transition.of(next,event("reception.post.v1",next));
    }
    public boolean staffedAt(TowerId tower,Role role,Qualification qualification,Presence presence){
        journal.requireHealthy();var layout=layouts.get(tower);var post=posts.get(new Key(tower,role));
        if(layout==null||post==null||!qualified(layout,qualification))return false;
        var p=people.person(post.person()).orElse(null);if(p==null||!employmentMatches(p,tower,role)||p.jobGeneration()!=post.jobGeneration())return false;
        UUID node=layout.station(role);
        return p.anchor().equals(node)&&trips.trip(p.id()).isEmpty()&&presence.current(p,node);
    }
    public boolean includesCell(Layout layout,CellKey cell){return validateLayout(layout).specs().stream().anyMatch(s->s.cell().equals(cell));}
    public boolean qualified(Layout layout,Qualification proof){var s=validateLayout(layout);return builds.summary(s.id()).allSpecifiedCellsVerified()&&proof.current(s);}
    private BuildPlanRegistry.Section validateLayout(Layout l){
        var s=builds.section(l.section()).orElseThrow();
        if(s.kind()!=BuildPlanRegistry.Kind.RECEPTION||!s.tower().equals(l.tower()))throw new IllegalArgumentException("wrong reception section");
        var anchors=new HashSet<CellKey>();for(UUID node:l.nodes()){
            var actual=requireNode(l.tower(),node);
            if(l.distinctRentalApplicant()&&!anchors.add(actual.anchor()))throw new IllegalArgumentException("reception stations share physical footprint");
        }return s;
    }
    private RouteNetwork.Node requireNode(TowerId tower,UUID id){var n=routes.node(id).orElseThrow();if(!n.tower().equals(tower))throw new IllegalArgumentException("station outside tower");return n;}
    private static boolean employmentMatches(PersonRegistry.Person p,TowerId tower,Role role){return p.depth()==PersonRegistry.Depth.PERSISTENT&&p.job().type()==PersonRegistry.Employment.TOWER&&tower.equals(p.job().tower())&&role.name().equals(p.job().role());}
    private static void requireEmployment(PersonRegistry.Person p,TowerId tower,Role role){if(!employmentMatches(p,tower,role))throw new IllegalArgumentException("wrong post employment");}
    private void installLayout(Event e){var f=e.fields();boolean distinct=e.kind().endsWith(".v2");if(f.size()!=(distinct?9:8))throw new IllegalStateException("reception layout event shape");var l=new Layout(tower(f.get(0)),uuid(f.get(1)),f.subList(2,6).stream().map(UUID::fromString).toList(),uuid(f.get(6)),uuid(f.get(7)),distinct?uuid(f.get(8)):null);if(layouts.putIfAbsent(l.tower(),l)!=null)throw new IllegalStateException("duplicate reception");}
    private void installPost(Event e){var f=e.fields();var p=new Post(tower(f.get(0)),Role.valueOf(f.get(1)),uuid(f.get(2)),Long.parseLong(f.get(3)),Long.parseLong(f.get(4)));var key=new Key(p.tower(),p.role());var old=posts.get(key);
        if(p.revision()<1||p.jobGeneration()<1||!layouts.containsKey(p.tower())||old!=null&&p.revision()!=old.revision()+1)throw new IllegalStateException("invalid post");
        if(old!=null)assigned.remove(old.person(),key);if(assigned.putIfAbsent(p.person(),key)!=null)throw new IllegalStateException("duplicate staff post");posts.put(key,p);
    }
    public void validateRestored(){journal.requireHealthy();layouts.values().forEach(this::validateLayout);for(var p:posts.values())if(people.person(p.person()).isEmpty())throw new IllegalStateException("missing staff identity");}
    private static Event event(String kind,Layout l){var fields=new ArrayList<String>();fields.add(l.tower().value().toString());fields.add(l.section().toString());l.nodes().forEach(n->fields.add(n.toString()));return new Event(kind,fields);}
    private static Event event(String kind,Post p){return Event.of(kind,p.tower().value(),p.role(),p.person(),p.jobGeneration(),p.revision());}
    private static UUID uuid(String s){return UUID.fromString(s);}private static TowerId tower(String s){return new TowerId(uuid(s));}
    private Stream<Event> snapshot(){return Stream.concat(layouts.values().stream().map(l->event(l.distinctRentalApplicant()?"snapshot.reception.layout.v2":"snapshot.reception.layout.v1",l)),posts.values().stream().map(p->event("snapshot.reception.post.v1",p)));}
}
