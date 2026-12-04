package com.simblocktower.foundation.tower;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.calendar.CalendarTimeline;
import java.util.*;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/** One authoritative Core/tower/membership register. All methods are owner-thread commands or reads.
 * Actor and placement evidence must be supplied by a trusted server adapter, never decoded from client assertions. */
public final class TowerRegistry {
    public record Actor(UUID player, boolean serverHost) { public Actor { Objects.requireNonNull(player); } }
    public enum CoreStatus { ISSUED, PROVISIONAL, ACTIVE, INVALIDATED }
    public record Core(UUID id, UUID recipient, boolean issuedAfterStart, long revision,
                       String name, TowerGeometry.Placement placement) {
        public Core {
            Objects.requireNonNull(id); Objects.requireNonNull(recipient); Objects.requireNonNull(name);
            if (revision < 0 || name.length() > 128 || (placement == null ? !name.isEmpty() : name.isBlank()))
                throw new IllegalArgumentException("invalid Core state");
        }
        public TowerId tower() { return new TowerId(id); }
    }
    public record Membership(TowerId tower, long generation) {}
    public record Application(UUID player, TowerId tower, long generation) {}
    public record StartState(boolean started, boolean autostart) {}
    private final JournalEngine journal;
    private final RandomGenerator random;
    private final Map<UUID,Core> cores = new LinkedHashMap<>();
    private final NavigableSet<UUID> placed=new TreeSet<>();
    private final Map<UUID,Membership> members = new HashMap<>();
    private final Map<TowerId,Set<UUID>> roster = new HashMap<>();
    private final Map<TowerId,UUID> administrators = new HashMap<>();
    private final Map<UUID,Application> applications = new HashMap<>();
    private final EstateIndex estate = new EstateIndex();
    EstateIndex estate(){return estate;}
    private long generation;
    private int preIssued, prePlaced;
    private boolean started, autostart;

    public TowerRegistry(JournalEngine journal, RandomGenerator random) {
        this.journal=Objects.requireNonNull(journal); this.random=Objects.requireNonNull(random);
        Map<String,Consumer<Event>> commands = Map.ofEntries(
                Map.entry("tower.core.issue.v1",this::applyCore), Map.entry("tower.core.place.v1",this::applyPlace),
                Map.entry("tower.core.unplace.v1",this::applyUnplace), Map.entry("tower.start.v1",e -> started=true),
                Map.entry("tower.autostart.v1",e -> autostart=Boolean.parseBoolean(e.fields().getFirst())),
                Map.entry("tower.member.add.v1",this::applyMember),Map.entry("tower.member.remove.v1",this::applyRemove),
                Map.entry("tower.admin.v1",this::applyAdmin),Map.entry("tower.application.v1",this::applyApplication));
        Map<String,Consumer<Event>> restore = Map.of("snapshot.tower.lifecycle.v1",this::restoreLifecycle,
                "snapshot.tower.core.v1",this::applyCore,"snapshot.tower.member.v1",this::applyMember,
                "snapshot.tower.admin.v1",this::applyAdmin,"snapshot.tower.application.v1",this::applyApplication);
        journal.registerModule(new CheckpointModule("tower-registry-v1",commands,restore,this::snapshot));
    }
    public StartState state(){journal.requireHealthy();return new StartState(started,autostart);}
    public Optional<Core> core(UUID id){journal.requireHealthy();return Optional.ofNullable(cores.get(id));}
    public CoreStatus status(UUID id){journal.requireHealthy();return statusOf(requireCore(id));}
    private CoreStatus statusOf(Core c){
        if(c.placement()!=null)return started?CoreStatus.ACTIVE:CoreStatus.PROVISIONAL;
        return started&&!c.issuedAfterStart()?CoreStatus.INVALIDATED:CoreStatus.ISSUED;
    }
    public Optional<Membership> membership(UUID player){journal.requireHealthy();return Optional.ofNullable(members.get(player));}
    public Optional<UUID> administrator(TowerId tower){journal.requireHealthy();return Optional.ofNullable(administrators.get(tower));}
    public Optional<Application> application(UUID player){journal.requireHealthy();return Optional.ofNullable(applications.get(player));}
    public List<Core> activeTowers(){journal.requireHealthy();return started?cores.values().stream().filter(c->c.placement()!=null).toList():List.of();}
    public int activeCount(){journal.requireHealthy();return started?placed.size():0;}
    public Optional<TowerId> nextActive(UUID after){journal.requireHealthy();if(!started||placed.isEmpty())return Optional.empty();UUID id=after==null?placed.first():placed.higher(after);return Optional.of(new TowerId(id==null?placed.first():id));}
    public Optional<TowerId> ownerAt(CellKey cell){
        journal.requireHealthy();return estate.ownerAt(cell);
    }
    private Core requireCore(UUID id){var c=cores.get(id);if(c==null)throw new IllegalArgumentException("unknown Core");return c;}
    private void requireHost(Actor actor){if(!actor.serverHost())throw new IllegalArgumentException("server host required");}
    private void requireActive(TowerId tower){if(statusOf(requireCore(tower.value()))!=CoreStatus.ACTIVE)throw new IllegalArgumentException("active tower required");}
    private void requireAdmin(Actor actor,TowerId tower){requireActive(tower);if(!actor.player().equals(administrators.get(tower)))throw new IllegalArgumentException("tower administrator required");}
    private long nextGeneration(){return Math.addExact(generation,1);}

    public boolean issue(Actor host,UUID id,UUID recipient){return journal.execute(()->planIssue(host,id,recipient));}
    public Transition<Boolean> planIssue(Actor host,UUID id,UUID recipient){
        journal.requirePlanning();requireHost(host);Objects.requireNonNull(id);Objects.requireNonNull(recipient);
        Core old=cores.get(id);
        if(old!=null){if(!old.recipient().equals(recipient))throw new IllegalArgumentException("Core ID reuse");return Transition.done(false);}
        return Transition.of(true,coreEvent("tower.core.issue.v1",new Core(id,recipient,started,0,"",null)));
    }
    public boolean autostart(Actor host,boolean enabled){return journal.execute(()->planAutostart(host,enabled));}
    /** Compatibility/headless convenience: observed tick zero. Runtime must pass actual server observation. */
    public Transition<Boolean> planAutostart(Actor host,boolean enabled){return planAutostart(host,enabled,0);}
    public Transition<Boolean> planAutostart(Actor host,boolean enabled,long observedVanillaTick){
        journal.requirePlanning();requireHost(host);
        if(started||enabled==autostart)return Transition.done(false);
        var events=new ArrayList<Event>();events.add(Event.of("tower.autostart.v1",enabled));
        if(enabled&&preIssued>0&&preIssued==prePlaced)addStart(events,observedVanillaTick);
        return Transition.of(true,events);
    }
    public boolean start(Actor host){return journal.execute(()->planStart(host));}
    public Transition<Boolean> planStart(Actor host){return planStart(host,0);}
    public Transition<Boolean> planStart(Actor host,long observedVanillaTick){
        journal.requirePlanning();requireHost(host);if(started)return Transition.done(false);
        var events=new ArrayList<Event>();addStart(events,observedVanillaTick);return Transition.of(true,events);
    }
    private static void addStart(List<Event> events,long observedVanillaTick){events.add(Event.of("tower.start.v1"));events.add(CalendarTimeline.startAnchor(observedVanillaTick));}
    /** Registration requires a fresh, server-validated physical placement, including dimension/terrain/permission.
     * The pure domain verifies its own logical conflicts; the caller may not infer world permission from this result. */
    public boolean place(Actor holder,UUID id,long revision,String name,TowerGeometry.Placement placement){
        return journal.execute(()->planPlace(holder,id,revision,name,placement));
    }
    public Transition<Boolean> planPlace(Actor holder,UUID id,long revision,String name,TowerGeometry.Placement placement){return planPlace(holder,id,revision,name,placement,0);}
    public Transition<Boolean> planPlace(Actor holder,UUID id,long revision,String name,TowerGeometry.Placement placement,long observedVanillaTick){
        journal.requirePlanning();Core old=requireCore(id);validatePlacement(holder,old,revision,name,placement);
        if(placement.equals(old.placement())&&name.equals(old.name()))return Transition.done(false);
        var next=new Core(id,old.recipient(),old.issuedAfterStart(),Math.addExact(revision,1),name,placement);
        var events=new ArrayList<Event>();events.add(coreEvent("tower.core.place.v1",next));
        if(old.placement()==null){events.add(memberEvent("tower.member.add.v1",holder.player(),next.tower(),nextGeneration()));events.add(adminEvent("tower.admin.v1",next.tower(),holder.player()));}
        if(!started&&autostart&&preIssued>0&&prePlaced+(old.placement()==null?1:0)==preIssued)addStart(events,observedVanillaTick);
        return Transition.of(true,events);
    }
    private void validatePlacement(Actor holder,Core old,long revision,String name,TowerGeometry.Placement p){
        if(!old.recipient().equals(holder.player())||old.revision()!=revision||statusOf(old)==CoreStatus.INVALIDATED||statusOf(old)==CoreStatus.ACTIVE)
            throw new IllegalArgumentException("invalid/stale Core placement");
        if(name==null||name.isBlank()||name.length()>128||p==null)throw new IllegalArgumentException("invalid registration");
        Membership member=members.get(holder.player());
        if(member!=null&&!member.tower().equals(old.tower()))throw new IllegalArgumentException("one tower per player");
        requireFreeFootprint(old.id(),p.footprint());
    }
    private void requireFreeFootprint(UUID coreId,TowerGeometry.Footprint footprint){
        estate.requireFree(new EstateIndex.Key(true,coreId),footprint);
    }
    public boolean unplace(Actor holder,UUID id,long revision){return journal.execute(()->planUnplace(holder,id,revision));}
    public Transition<Boolean> planUnplace(Actor holder,UUID id,long revision){
        journal.requirePlanning();Core old=requireCore(id);
        if(started||!old.recipient().equals(holder.player())||old.revision()!=revision||old.placement()==null)throw new IllegalArgumentException("not movable");
        return Transition.of(true,coreEvent("tower.core.unplace.v1",new Core(id,old.recipient(),false,Math.addExact(revision,1),"",null)),
                removeEvent(holder.player(),old.tower()),adminEvent("tower.admin.v1",old.tower(),null));
    }
    public long apply(Actor player,TowerId tower){return journal.execute(()->planApply(player,tower));}
    public Transition<Long> planApply(Actor player,TowerId tower){
        journal.requirePlanning();requireActive(tower);if(members.containsKey(player.player()))throw new IllegalArgumentException("already member");
        Application old=applications.get(player.player());if(old!=null&&old.tower().equals(tower))return Transition.done(old.generation());
        long gen=nextGeneration();return Transition.of(gen,applicationEvent("tower.application.v1",new Application(player.player(),tower,gen)));
    }
    /** A server-validated application may be accepted only by the current admin, or atomically by an adminless tower. */
    public boolean accept(Actor actor,UUID applicant,TowerId tower,long applicationGeneration){return journal.execute(()->planAccept(actor,applicant,tower,applicationGeneration));}
    public Transition<Boolean> planAccept(Actor actor,UUID applicant,TowerId tower,long applicationGeneration){
        journal.requirePlanning();requireActive(tower);Application a=applications.get(applicant);
        if(a==null||!a.tower().equals(tower)||a.generation()!=applicationGeneration||members.containsKey(applicant))return Transition.done(false);
        UUID admin=administrators.get(tower);
        if(admin==null?!actor.player().equals(applicant):!admin.equals(actor.player()))throw new IllegalArgumentException("acceptance authority");
        var events=new ArrayList<Event>();events.add(memberEvent("tower.member.add.v1",applicant,tower,nextGeneration()));
        if(admin==null)events.add(adminEvent("tower.admin.v1",tower,applicant));return Transition.of(true,events);
    }
    public boolean leave(Actor actor,long membershipGeneration){return journal.execute(()->planLeave(actor,membershipGeneration));}
    public Transition<Boolean> planLeave(Actor actor,long membershipGeneration){
        journal.requirePlanning();Membership m=members.get(actor.player());
        if(m==null||m.generation()!=membershipGeneration)return Transition.done(false);requireActive(m.tower());
        var events=new ArrayList<Event>();events.add(removeEvent(actor.player(),m.tower()));
        if(actor.player().equals(administrators.get(m.tower()))){
            var candidates=roster.get(m.tower()).stream().filter(id->!id.equals(actor.player())).sorted().toList();
            UUID chosen=candidates.isEmpty()?null:candidates.get(random.nextInt(candidates.size()));
            events.add(adminEvent("tower.admin.v1",m.tower(),chosen));
        }
        return Transition.of(true,events);
    }
    public boolean expel(Actor actor,UUID player,long membershipGeneration){return journal.execute(()->planExpel(actor,player,membershipGeneration));}
    public Transition<Boolean> planExpel(Actor actor,UUID player,long membershipGeneration){
        journal.requirePlanning();Membership m=members.get(player);if(m==null||m.generation()!=membershipGeneration)return Transition.done(false);
        requireAdmin(actor,m.tower());if(actor.player().equals(player))throw new IllegalArgumentException("administrator must leave");
        return Transition.of(true,removeEvent(player,m.tower()));
    }
    private static Event memberEvent(String kind,UUID player,TowerId tower,long gen){return Event.of(kind,player,tower.value(),gen);}
    private static Event removeEvent(UUID player,TowerId tower){return Event.of("tower.member.remove.v1",player,tower.value());}
    private static Event adminEvent(String kind,TowerId tower,UUID admin){return Event.of(kind,tower.value(),admin==null?"":admin);}
    private static Event applicationEvent(String kind,Application a){return Event.of(kind,a.player(),a.tower().value(),a.generation());}
    private static Event coreEvent(String kind,Core c){
        if(c.placement()==null)return Event.of(kind,c.id(),c.recipient(),c.issuedAfterStart(),c.revision(),c.name());
        var p=c.placement();var o=p.origin();var t=p.template();var l=p.limits();
        return Event.of(kind,c.id(),c.recipient(),c.issuedAfterStart(),c.revision(),c.name(),o.dimension(),o.x(),o.y(),o.z(),p.facing(),t.width(),t.depth(),t.floorStep(),t.monumentHeight(),l.minY(),l.maxYExclusive());
    }
    private static Core decodeCore(Event e){
        var f=e.fields();TowerGeometry.Placement p=null;
        if(f.size()==16)p=new TowerGeometry.Placement(new CellKey(f.get(5),Integer.parseInt(f.get(6)),Integer.parseInt(f.get(7)),Integer.parseInt(f.get(8))),
                TowerGeometry.Facing.valueOf(f.get(9)),new TowerGeometry.Template(Integer.parseInt(f.get(10)),Integer.parseInt(f.get(11)),Integer.parseInt(f.get(12)),Integer.parseInt(f.get(13))),
                new TowerGeometry.HeightLimits(Integer.parseInt(f.get(14)),Integer.parseInt(f.get(15))));
        else if(f.size()!=5)throw new IllegalStateException("invalid Core schema");
        return new Core(UUID.fromString(f.get(0)),UUID.fromString(f.get(1)),Boolean.parseBoolean(f.get(2)),Long.parseLong(f.get(3)),f.get(4),p);
    }
    private void applyCore(Event e){Core c=decodeCore(e);if(cores.putIfAbsent(c.id(),c)!=null)throw new IllegalStateException("duplicate Core");if(!c.issuedAfterStart())preIssued++;index(c);}
    private void index(Core c){
        if(c.placement()==null)return;
        if(!placed.add(c.id()))throw new IllegalStateException("duplicate placed tower");
        var footprint=c.placement().footprint();
        requireFreeFootprint(c.id(),footprint);
        if(!c.issuedAfterStart())prePlaced++;
        estate.add(new EstateIndex.Key(true,c.id()),c.tower(),footprint);
    }
    private void unindex(Core c){if(c.placement()!=null){if(!placed.remove(c.id()))throw new IllegalStateException("missing placed tower");if(!c.issuedAfterStart())prePlaced--;estate.remove(new EstateIndex.Key(true,c.id()),c.placement().origin().dimension());}}
    private void applyPlace(Event e){
        Core c=decodeCore(e);Core old=requireCore(c.id());
        if(c.revision()!=Math.addExact(old.revision(),1)||!c.recipient().equals(old.recipient())||c.issuedAfterStart()!=old.issuedAfterStart())
            throw new IllegalStateException("Core transition mismatch");
        unindex(old);cores.put(c.id(),c);index(c);
    }
    private void applyUnplace(Event e){applyPlace(e);}
    private void applyMember(Event e){
        var f=e.fields();UUID player=UUID.fromString(f.get(0));TowerId tower=new TowerId(UUID.fromString(f.get(1)));long gen=Long.parseLong(f.get(2));
        if(members.putIfAbsent(player,new Membership(tower,gen))!=null)throw new IllegalStateException("duplicate member");
        roster.computeIfAbsent(tower,t->new HashSet<>()).add(player);applications.remove(player);generation=Math.max(generation,gen);
    }
    private void applyRemove(Event e){
        var f=e.fields();UUID player=UUID.fromString(f.get(0));TowerId tower=new TowerId(UUID.fromString(f.get(1)));
        Membership old=members.get(player);
        if(old==null||!old.tower().equals(tower))throw new IllegalStateException("wrong membership");
        members.remove(player);Set<UUID> people=roster.get(tower);people.remove(player);
        if(people.isEmpty())roster.remove(tower);
    }
    private void applyAdmin(Event e){var f=e.fields();TowerId tower=new TowerId(UUID.fromString(f.get(0)));if(f.get(1).isEmpty())administrators.remove(tower);else administrators.put(tower,UUID.fromString(f.get(1)));}
    private void applyApplication(Event e){var f=e.fields();var a=new Application(UUID.fromString(f.get(0)),new TowerId(UUID.fromString(f.get(1))),Long.parseLong(f.get(2)));applications.put(a.player(),a);generation=Math.max(generation,a.generation());}
    /** Validate cross-record ownership after complete replay; no world reads or mutation. */
    public void validateRestored(){
        journal.requireHealthy();
        for(var e:members.entrySet()){
            Core c=requireCore(e.getValue().tower().value());
            if(c.placement()==null||!roster.getOrDefault(c.tower(),Set.of()).contains(e.getKey()))
                throw new IllegalStateException("orphan membership");
        }
        for(var e:administrators.entrySet()){
            Membership m=members.get(e.getValue());
            if(m==null||!m.tower().equals(e.getKey()))throw new IllegalStateException("orphan administrator");
        }
        for(var a:applications.values()){
            if(members.containsKey(a.player()))throw new IllegalStateException("member has application");
            requireActive(a.tower());
        }
    }
    private void restoreLifecycle(Event e){var f=e.fields();started=Boolean.parseBoolean(f.get(0));autostart=Boolean.parseBoolean(f.get(1));generation=Long.parseLong(f.get(2));}
    private Stream<Event> snapshot(){
        return Stream.of(Stream.of(Event.of("snapshot.tower.lifecycle.v1",started,autostart,generation)),
                cores.values().stream().map(c->coreEvent("snapshot.tower.core.v1",c)),
                members.entrySet().stream().map(e->memberEvent("snapshot.tower.member.v1",e.getKey(),e.getValue().tower(),e.getValue().generation())),
                administrators.entrySet().stream().map(e->adminEvent("snapshot.tower.admin.v1",e.getKey(),e.getValue())),
                applications.values().stream().map(a->applicationEvent("snapshot.tower.application.v1",a))).flatMap(s->s);
    }
}
