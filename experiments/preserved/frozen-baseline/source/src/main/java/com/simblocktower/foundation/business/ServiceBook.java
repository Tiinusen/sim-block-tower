package com.simblocktower.foundation.business;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.tower.TowerRegistry;
import java.util.*;
import java.util.stream.Stream;

/** Qualified room and job-generation-bound staffing. Profiles are server inputs, not final game balance. */
public final class ServiceBook {
    public enum Kind { FAST_FOOD, RETAIL, RESTAURANT, MEDICAL, HOTEL_OPERATOR }
    public record Layout(UUID room,TowerId tower,UUID section,UUID managerAnchor,UUID corridor,UUID exit,List<UUID> stations){
        public Layout{
            Objects.requireNonNull(room);Objects.requireNonNull(tower);Objects.requireNonNull(section);
            stations=List.copyOf(stations);
            var nodes=new HashSet<>(stations);nodes.add(Objects.requireNonNull(managerAnchor));nodes.add(Objects.requireNonNull(corridor));nodes.add(Objects.requireNonNull(exit));
            if(stations.isEmpty()||stations.size()>16||nodes.size()!=stations.size()+3)throw new IllegalArgumentException("distinct bounded station anchors");
        }
    }
    /** Day-relative interval, wrapping midnight supported; equal endpoints means all day. */
    public record Profile(Kind kind,long open,long close,int internalCapacity,int corridorCapacity,long serviceTicks,long patience,long fee,String version){
        public Profile{
            Objects.requireNonNull(kind);com.simblocktower.foundation.core.Ids.text(version);
            if(open<0||open>=24000||close<0||close>=24000||internalCapacity<1||internalCapacity>64||corridorCapacity<1||corridorCapacity>512||serviceTicks<1||patience<1||fee<0)throw new IllegalArgumentException("invalid service profile");
        }
        public boolean openAt(long elapsed){long t=Math.floorMod(elapsed,24000);return open==close||(open<close?t>=open&&t<close:t>=open||t<close);}
    }
    public record Room(Layout layout,Profile profile,long generation,long revision,boolean active,UUID manager,long managerJob){
        public Room{Objects.requireNonNull(layout);Objects.requireNonNull(profile);if(generation<0||revision<1||active&&(manager==null||managerJob<1||generation<1)||manager==null&&managerJob!=0)throw new IllegalArgumentException("room state");}
    }
    public record Staff(UUID room,int station,UUID person,long jobGeneration,long revision){
        public Staff{Objects.requireNonNull(room);Objects.requireNonNull(person);if(station<0||jobGeneration<1||revision<1)throw new IllegalArgumentException("staff state");}
    }
    private record Post(UUID room,int station){}
    /** Must attest exclusive handover of the registered room key/contract, not merely a selected NPC. */
    @FunctionalInterface public interface LeaseProof {boolean exclusive(Room room,PersonRegistry.Person manager,long generation);}
    private final JournalEngine journal;private final TowerRegistry towers;private final BuildPlanRegistry builds;
    private final RouteNetwork routes;private final PersonRegistry people;private final TripCoordinator trips;private final OfficeBook offices;
    private java.util.function.BiPredicate<UUID,UUID> otherRoomOwner=(r,s)->false;
    public void installOtherRoomGuard(java.util.function.BiPredicate<UUID,UUID> guard){journal.checkThread();otherRoomOwner=Objects.requireNonNull(guard);}
    private final Map<UUID,Room> rooms=new HashMap<>();private final NavigableSet<UUID> activeRooms=new TreeSet<>();private final Set<UUID> sections=new HashSet<>();
    private final Map<Post,Staff> staff=new HashMap<>();private final Map<UUID,Post> staffByPerson=new HashMap<>();private final Map<UUID,UUID> managerRooms=new HashMap<>();
    public ServiceBook(JournalEngine j,TowerRegistry towers,BuildPlanRegistry builds,RouteNetwork routes,PersonRegistry people,TripCoordinator trips,OfficeBook offices){
        journal=j;this.towers=towers;this.builds=builds;this.routes=routes;this.people=people;this.trips=trips;this.offices=offices;
        j.registerModule(new CheckpointModule("service-book-v1",Map.of("service.room.create.v1",this::restoreRoom,"service.room.update.v1",this::applyRoom,"service.staff.v1",this::applyStaff,"service.staff.remove.v1",this::removeStaff),Map.of("snapshot.service.room.v1",this::restoreRoom,"snapshot.service.staff.v1",this::restoreStaff),this::snapshot));
    }
    public int activeCount(){journal.requireHealthy();return activeRooms.size();}
    public Optional<CashTypes.SourceKey> nextActive(UUID after){journal.requireHealthy();if(activeRooms.isEmpty())return Optional.empty();var id=after==null?activeRooms.first():activeRooms.higher(after);var r=rooms.get(id==null?activeRooms.first():id);return Optional.of(new CashTypes.SourceKey(r.layout().room(),r.generation()));}
    public Optional<Room> room(UUID id){journal.requireHealthy();return Optional.ofNullable(rooms.get(id));}
    public Optional<Staff> staff(UUID room,int station){journal.requireHealthy();return Optional.ofNullable(staff.get(new Post(room,station)));}
    public boolean ownsSection(UUID id){journal.requireHealthy();return sections.contains(id);}
    public boolean assigned(UUID person){journal.requireHealthy();return staffByPerson.containsKey(person)||managerRooms.containsKey(person);}
    private java.util.function.BiPredicate<UUID,UUID> commissionGuard=(r,s)->true;
    public void installCommissionGuard(java.util.function.BiPredicate<UUID,UUID> guard){journal.checkThread();commissionGuard=Objects.requireNonNull(guard);}
    public Transition<Room> planRegister(Layout layout,Profile profile,ReceptionBook.Qualification qualification){
        journal.requirePlanning();if(!commissionGuard.test(layout.room(),layout.section()))throw new IllegalArgumentException("commission coordinator required");if(rooms.containsKey(layout.room())||sections.contains(layout.section())||otherRoomOwner.test(layout.room(),layout.section())||offices.office(layout.room()).isPresent()||offices.ownsSection(layout.section())||!qualified(layout,qualification))throw new IllegalArgumentException("room not available/qualified");
        var r=new Room(layout,profile,0,1,false,null,0);return Transition.of(r,roomEvent("service.room.create.v1",r));
    }
    public Transition<Room> planActivate(UUID id,long revision,TowerRegistry.Actor actor,UUID manager,LeaseProof lease,ReceptionBook.Qualification qualification,ReceptionBook.Presence presence){
        Room r=expected(id,revision);member(actor,r);var p=people.require(manager);
        if(r.active()||r.manager()!=null||assigned(manager)||!employment(p,r.layout().tower(),"SERVICE_MANAGER")||!at(p,r.layout().managerAnchor(),presence)||!qualified(r.layout(),qualification))throw new IllegalArgumentException("manager/room not ready");
        long generation=Math.addExact(r.generation(),1);if(!lease.exclusive(r,p,generation))throw new IllegalArgumentException("lease proof denied");
        var next=new Room(r.layout(),r.profile(),generation,Math.addExact(r.revision(),1),true,manager,p.jobGeneration());return Transition.of(next,roomEvent("service.room.update.v1",next));
    }
    public Transition<Staff> planAssign(UUID id,int station,UUID person,long expectedRevision){
        journal.requirePlanning();Room r=require(id);stationNode(r,station);var p=people.require(person);var old=staff.get(new Post(id,station));
        if(!r.active()||old!=null||expectedRevision!=0||assigned(person)||!employment(p,r.layout().tower(),"SERVICE_WORKER"))throw new IllegalArgumentException("staff assignment unavailable");
        // Person job generation, not a reused station counter, fences the old authority.
        var s=new Staff(id,station,person,p.jobGeneration(),1);return Transition.of(s,staffEvent("service.staff.v1",s));
    }
    /** Explicit release only after employment has been changed or the service lease closed. */
    public Transition<Boolean> planReleaseStaff(UUID id,int station,UUID person,long jobGeneration){
        journal.requirePlanning();var s=staff.get(new Post(id,station));if(s==null)return Transition.done(false);
        if(!s.person().equals(person)||s.jobGeneration()!=jobGeneration||require(id).active()&&currentStaff(s))throw new IllegalArgumentException("staff release still active or stale");
        return Transition.of(true,staffEvent("service.staff.remove.v1",s));
    }
    public Transition<Room> planDisable(UUID id,long revision,TowerRegistry.Actor actor){Room r=expected(id,revision);member(actor,r);return Transition.of(disable(r).value(),closureEvents(r));}
    private Transition<Room> disable(Room r){if(!r.active())return Transition.done(r);var next=new Room(r.layout(),r.profile(),r.generation(),Math.addExact(r.revision(),1),false,r.manager(),r.managerJob());return Transition.of(next,roomEvent("service.room.update.v1",next));}
    /** Immediate logical closure. All assigned service workers lose their actual jobs in the same frame.
     * Generic death/physical key recovery is still the caller's responsibility. */
    List<Event> managerDeathEvents(UUID manager){
        journal.requirePlanning();UUID id=managerRooms.get(manager);if(id==null)return List.of();Room r=require(id);return closureEvents(r);
    }
    private List<Event> closureEvents(Room r){
        if(!r.active())return List.of();UUID id=r.layout().room();
        var events=new ArrayList<>(disable(r).events());
        for(int i=0;i<r.layout().stations().size();i++){var s=staff.get(new Post(id,i));if(s==null)continue;
            if(currentStaff(s)){var p=people.require(s.person());events.addAll(people.planEmployment(p.id(),p.revision(),new PersonRegistry.Job(PersonRegistry.Employment.UNEMPLOYED,null,"")).events());}
            events.add(staffEvent("service.staff.remove.v1",s));
        }
        return List.copyOf(events);
    }
    public boolean operating(Room r,long now,ReceptionBook.Qualification q){return r.active()&&r.profile().openAt(now)&&managerCurrent(r)&&qualified(r.layout(),q);}
    public boolean managerCurrent(Room r){return r.manager()!=null&&people.person(r.manager()).filter(p->p.jobGeneration()==r.managerJob()&&employment(p,r.layout().tower(),"SERVICE_MANAGER")).isPresent();}
    public boolean staffed(Room r,int station,ReceptionBook.Presence presence){var s=staff.get(new Post(r.layout().room(),station));return s!=null&&currentStaff(s)&&at(people.require(s.person()),stationNode(r,station),presence);}
    private boolean currentStaff(Staff s){return people.person(s.person()).filter(p->p.jobGeneration()==s.jobGeneration()&&employment(p,require(s.room()).layout().tower(),"SERVICE_WORKER")).isPresent();}
    public boolean at(PersonRegistry.Person p,UUID node,ReceptionBook.Presence proof){return p.anchor().equals(node)&&trips.trip(p.id()).isEmpty()&&proof.current(p,node);}
    public boolean qualified(Layout l,ReceptionBook.Qualification proof){var s=validateLayout(l);return builds.summary(s.id()).allSpecifiedCellsVerified()&&proof.current(s);}
    // Reducers/transaction validators run before open or while an ACK is being installed.
    Room stored(UUID id){var r=rooms.get(id);if(r==null)throw new IllegalArgumentException("unknown service room");return r;}
    Room require(UUID id){journal.requireHealthy();return stored(id);}
    private Room expected(UUID id,long revision){journal.requirePlanning();Room r=require(id);if(r.revision()!=revision)throw new IllegalArgumentException("stale service room");return r;}
    private void member(TowerRegistry.Actor a,Room r){if(towers.membership(a.player()).filter(m->m.tower().equals(r.layout().tower())).isEmpty())throw new IllegalArgumentException("tower member required");}
    private static boolean employment(PersonRegistry.Person p,TowerId tower,String role){return p.job().type()==PersonRegistry.Employment.TOWER&&tower.equals(p.job().tower())&&role.equals(p.job().role());}
    static UUID stationNode(Room r,int i){if(i<0||i>=r.layout().stations().size())throw new IllegalArgumentException("unknown service station");return r.layout().stations().get(i);}
    private BuildPlanRegistry.Section validateLayout(Layout l){
        var s=builds.section(l.section()).orElseThrow();if(s.kind()!=BuildPlanRegistry.Kind.ROOM||!s.tower().equals(l.tower()))throw new IllegalArgumentException("wrong service section");
        var nodes=new ArrayList<>(l.stations());nodes.addAll(List.of(l.managerAnchor(),l.corridor(),l.exit()));
        for(UUID n:nodes)if(!routes.node(n).orElseThrow().tower().equals(l.tower()))throw new IllegalArgumentException("wrong service node");return s;
    }
    public void validateRestored(){journal.requireHealthy();for(var r:rooms.values()){validateLayout(r.layout());if(otherRoomOwner.test(r.layout().room(),r.layout().section())||offices.office(r.layout().room()).isPresent()||offices.ownsSection(r.layout().section()))throw new IllegalStateException("two room owners");if(r.manager()!=null&&people.person(r.manager()).isEmpty())throw new IllegalStateException("missing service manager");}for(var s:staff.values()){stationNode(require(s.room()),s.station());people.require(s.person());}}
    private void restoreRoom(Event e){Room r=decodeRoom(e);if(rooms.putIfAbsent(r.layout().room(),r)!=null||!sections.add(r.layout().section()))throw new IllegalStateException("duplicate service room");indexManager(r);}
    private void applyRoom(Event e){Room r=decodeRoom(e);Room old=rooms.get(r.layout().room());if(old==null||!old.layout().equals(r.layout())||!old.profile().equals(r.profile())||r.revision()!=old.revision()+1||r.generation()<old.generation()||r.generation()-old.generation()>1)throw new IllegalStateException("service room revision");if(old.manager()!=null)managerRooms.remove(old.manager(),old.layout().room());indexManager(r);rooms.put(r.layout().room(),r);}
    private void indexManager(Room r){if(r.active())activeRooms.add(r.layout().room());else activeRooms.remove(r.layout().room());if(r.manager()!=null&&managerRooms.putIfAbsent(r.manager(),r.layout().room())!=null)throw new IllegalStateException("duplicate service manager");}
    private void applyStaff(Event e){restoreStaff(e);}
    private void restoreStaff(Event e){var s=decodeStaff(e);var key=new Post(s.room(),s.station());if(staff.putIfAbsent(key,s)!=null||staffByPerson.putIfAbsent(s.person(),key)!=null)throw new IllegalStateException("duplicate service staff");}
    private void removeStaff(Event e){var s=decodeStaff(e);var key=new Post(s.room(),s.station());if(!staff.remove(key,s)||!staffByPerson.remove(s.person(),key))throw new IllegalStateException("stale staff release");}
    private static Event roomEvent(String kind,Room r){var l=r.layout();var p=r.profile();return Event.of(kind,l.room(),l.tower().value(),l.section(),l.managerAnchor(),l.corridor(),l.exit(),String.join(",",l.stations().stream().map(UUID::toString).toList()),p.kind(),p.open(),p.close(),p.internalCapacity(),p.corridorCapacity(),p.serviceTicks(),p.patience(),p.fee(),p.version(),r.generation(),r.revision(),r.active(),r.manager()==null?"":r.manager(),r.managerJob());}
    private static Room decodeRoom(Event e){var f=e.fields();var l=new Layout(id(f,0),new TowerId(id(f,1)),id(f,2),id(f,3),id(f,4),id(f,5),Arrays.stream(f.get(6).split(",")).map(UUID::fromString).toList());var p=new Profile(Kind.valueOf(f.get(7)),n(f,8),n(f,9),Math.toIntExact(n(f,10)),Math.toIntExact(n(f,11)),n(f,12),n(f,13),n(f,14),f.get(15));return new Room(l,p,n(f,16),n(f,17),Boolean.parseBoolean(f.get(18)),f.get(19).isEmpty()?null:id(f,19),n(f,20));}
    private static Event staffEvent(String kind,Staff s){return Event.of(kind,s.room(),s.station(),s.person(),s.jobGeneration(),s.revision());}
    private static Staff decodeStaff(Event e){var f=e.fields();return new Staff(id(f,0),Math.toIntExact(n(f,1)),id(f,2),n(f,3),n(f,4));}
    private static UUID id(List<String> f,int i){return UUID.fromString(f.get(i));}private static long n(List<String> f,int i){return Long.parseLong(f.get(i));}
    private Stream<Event> snapshot(){return Stream.concat(rooms.values().stream().map(r->roomEvent("snapshot.service.room.v1",r)),staff.values().stream().map(s->staffEvent("snapshot.service.staff.v1",s)));}
}
