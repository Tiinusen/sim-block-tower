package com.simblocktower.foundation.person;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.tower.TowerRegistry;
import java.util.*;
import java.util.stream.Stream;

/** One durable identity per NPC, independent of entity and chunk. No player authority in this registry. */
public final class PersonRegistry {
    public enum Depth { VISITOR, PERSISTENT }
    public enum Employment { UNEMPLOYED, OUT_OF_TOWN, TOWER }
    public enum BodyState { NONE, RESERVED, ACTIVE }
    public record Job(Employment type,TowerId tower,String role) {
        public Job {
            Objects.requireNonNull(type);Objects.requireNonNull(role);
            if((type==Employment.TOWER)!=(tower!=null)||role.length()>128||type==Employment.TOWER&&role.isBlank())throw new IllegalArgumentException("employment shape");
        }
    }
    public record Body(long generation,UUID entity,BodyState state) {
        public Body {Objects.requireNonNull(state);if(generation<0||(state==BodyState.NONE)!=(entity==null)||state!=BodyState.NONE&&generation==0)throw new IllegalArgumentException("body shape");}
    }
    public record Person(UUID id,String name,Depth depth,UUID anchor,Job job,Body body,long revision,long tripSerial,long jobGeneration) {
        public Person {Objects.requireNonNull(id);Objects.requireNonNull(depth);Objects.requireNonNull(anchor);Objects.requireNonNull(job);Objects.requireNonNull(body);if(name==null||name.isBlank()||name.length()>128||revision<0||tripSerial<0||jobGeneration<0)throw new IllegalArgumentException("person record");}
    }
    /** Server-side observations. Absence must cover entity-ticking, stale body, and observer/custody constraints. */
    public interface BodyPort {
        boolean uniqueBodyAt(Person person,UUID entity,long generation,RouteNetwork.Node anchor);
        /** Rejoin of an already active body, not an arrival proof; inspect actual current route/position. */
        boolean uniqueCurrentBody(Person person,UUID entity,long generation);
        boolean safeToUnbind(Person person);
        boolean safeToSpawn(Person person,RouteNetwork.Node anchor);
    }
    private static final long MANAGED_NAMESPACE=0x5342545045525331L;
    private long admittedThrough;
    private final JournalEngine journal;
    private final RouteNetwork network;
    private final TowerRegistry towers;
    private final Map<UUID,Person> people=new HashMap<>();
    private final NavigableSet<UUID> builders=new TreeSet<>();
    // Derived demand index, not a second body ledger. Generation>0 never qualifies for
    // first materialization; ambiguous/reloaded bodies need their own reconciliation.
    private final Map<UUID,NavigableSet<UUID>> initialBodies=new HashMap<>();
    public Optional<UUID> nextInitialBodyAt(UUID anchor,UUID after){
        journal.requireHealthy();var ids=initialBodies.get(anchor);if(ids==null||ids.isEmpty())return Optional.empty();
        UUID id=after==null?ids.first():ids.higher(after);return Optional.of(id==null?ids.first():id);
    }
    private void indexInitialBody(Person p){if(p.body().generation()==0)initialBodies.computeIfAbsent(p.anchor(),k->new TreeSet<>()).add(p.id());}
    private void unindexInitialBody(Person p){if(p.body().generation()!=0)return;var ids=initialBodies.get(p.anchor());if(ids==null||!ids.remove(p.id()))throw new IllegalStateException("initial body index mismatch");if(ids.isEmpty())initialBodies.remove(p.anchor());}

    private record Pool(UUID anchor,Employment employment){}
    private final Map<Pool,NavigableSet<UUID>> applicants=new HashMap<>();
    /** Bounded page of local candidates, in stable ID order; availability still needs owner checks. */
    public List<UUID> applicants(UUID anchor,Employment employment,UUID after,int limit){
        journal.requireHealthy();if(employment==Employment.TOWER||limit<1||limit>128)throw new IllegalArgumentException("candidate page");
        var set=applicants.get(new Pool(anchor,employment));if(set==null)return List.of();
        return (after==null?set:set.tailSet(after,false)).stream().limit(limit).toList();
    }
    private void indexApplicant(Person p){if(p.job().type()!=Employment.TOWER)applicants.computeIfAbsent(new Pool(p.anchor(),p.job().type()),k->new TreeSet<>()).add(p.id());}
    private void unindexApplicant(Person p){if(p.job().type()==Employment.TOWER)return;var key=new Pool(p.anchor(),p.job().type());var set=applicants.get(key);if(!set.remove(p.id()))throw new IllegalStateException("applicant index mismatch");if(set.isEmpty())applicants.remove(key);}

    private final Map<UUID,UUID> entityOwners=new HashMap<>();
    private final Map<UUID,Body> confirmedThisSession=new HashMap<>();
    private final Map<UUID,Long> observationEpochs=new HashMap<>();
    public PersonRegistry(JournalEngine journal,RouteNetwork network,TowerRegistry towers){
        this.journal=journal;this.network=network;this.towers=towers;
        journal.registerModule(new CheckpointModule("person-registry-v1",Map.of("person.create.v1",this::installLegacy,"person.update.v1",this::apply,"person.managed.create.v1",this::installManaged,"person.managed.retire.v1",this::retire),Map.of("snapshot.person.v1",this::restore,"snapshot.person.meta.v1",this::restoreMeta),this::snapshot));
    }
    public Optional<Person> person(UUID id){journal.requireHealthy();return Optional.ofNullable(people.get(id));}
    public Person forFrameValidation(UUID id){journal.requireFrameValidation();var p=people.get(id);if(p==null)throw new IllegalArgumentException("unknown person");return p;}
    public Person require(UUID id){return person(id).orElseThrow(()->new IllegalArgumentException("unknown person"));}
    public int size(){journal.requireHealthy();return people.size();}
    public static UUID managedId(long serial){if(serial<1)throw new IllegalArgumentException("person serial");return new UUID(MANAGED_NAMESPACE,serial);}
    private static boolean managed(UUID id){return id.getMostSignificantBits()==MANAGED_NAMESPACE&&id.getLeastSignificantBits()>0;}
    private java.util.function.Predicate<UUID> playerIdentity=id->false;
    private boolean playerIdentityGuardInstalled;
    public void installPlayerIdentityGuard(java.util.function.Predicate<UUID> guard){journal.checkThread();if(playerIdentityGuardInstalled)throw new IllegalStateException("player identity guard installed");playerIdentity=Objects.requireNonNull(guard);playerIdentityGuardInstalled=true;}
    public boolean externalPlayerIdentity(UUID id){journal.requireHealthy();return id.getMostSignificantBits()!=MANAGED_NAMESPACE&&!people.containsKey(id);}
    public long admittedThrough(){journal.requireHealthy();return admittedThrough;}
    public boolean retired(UUID id){journal.requireHealthy();return managed(id)&&id.getLeastSignificantBits()<=admittedThrough&&!people.containsKey(id);}
    public Transition<Person> planCreate(UUID id,String name,Depth depth,UUID anchor){
        journal.requirePlanning();requireNode(anchor);
        if(id.getMostSignificantBits()==MANAGED_NAMESPACE||playerIdentity.test(id))throw new IllegalArgumentException("managed or active player identity");
        var p=new Person(id,name,depth,anchor,new Job(Employment.UNEMPLOYED,null,""),new Body(0,null,BodyState.NONE),0,0,0);
        var old=people.get(id);if(old!=null){if(!old.equals(p))throw new IllegalArgumentException("person ID already issued");return Transition.done(old);}
        return Transition.of(p,event("person.create.v1",p));
    }
    /** Trusted server bootstrap, composed atomically with the first reception order. */
    public Transition<Person> planCreateForeman(UUID id,String name,TowerId tower,UUID anchor){
        journal.requirePlanning();var job=new Job(Employment.TOWER,tower,"FOREMAN");validateJob(job);
        if(!requireNode(anchor).tower().equals(tower)||id.getMostSignificantBits()==MANAGED_NAMESPACE||people.containsKey(id)||playerIdentity.test(id))throw new IllegalArgumentException("foreman identity/anchor");
        var p=new Person(id,name,Depth.PERSISTENT,anchor,job,new Body(0,null,BodyState.NONE),0,0,1);
        return Transition.of(p,event("person.create.v1",p));
    }
    /** Internal producer must persist/retry the same serial; a retired serial is never admitted again. */
    public Transition<Optional<Person>> planCreateManaged(long serial,String name,Depth depth,UUID anchor){
        journal.requirePlanning();UUID id=managedId(serial);requireNode(anchor);
        var p=new Person(id,name,depth,anchor,new Job(Employment.UNEMPLOYED,null,""),new Body(0,null,BodyState.NONE),0,0,0);
        if(serial<=admittedThrough){var old=people.get(id);if(old!=null&&!old.equals(p))throw new IllegalArgumentException("managed person already admitted and changed");return Transition.done(Optional.ofNullable(old));}
        if(serial!=Math.addExact(admittedThrough,1))throw new IllegalArgumentException("managed person serial gap");
        return Transition.of(Optional.of(p),event("person.managed.create.v1",p));
    }
    /** Package-private: the lifecycle coordinator must prove all dependent obligations are closed first. */
    Transition<Boolean> planRetireClosedVisitor(Person p){
        journal.requirePlanning();if(!retirable(p))throw new IllegalArgumentException("person is not a disposable closed visitor");
        return Transition.of(true,Event.of("person.managed.retire.v1",p.id(),p.revision())).after(()->{confirmedThisSession.remove(p.id());observationEpochs.remove(p.id());});
    }
    static boolean retirable(Person p){return managed(p.id())&&p.depth()==Depth.VISITOR&&p.job().type()==Employment.UNEMPLOYED&&p.body().state()==BodyState.NONE;}
    public Transition<Person> planRename(UUID id,long expected,String name){var p=expected(id,expected);return update(p,new Person(id,name,p.depth(),p.anchor(),p.job(),p.body(),nextRevision(p),p.tripSerial(),p.jobGeneration()));}
    public Transition<Person> planEmployment(UUID id,long expected,Job job){
        var p=expected(id,expected);validateJob(job);
        // Recruitment must not steal someone from an existing simulated job. Explicit release first.
        if(p.job().type()==Employment.TOWER&&job.type()==Employment.TOWER&&!p.job().equals(job))throw new IllegalArgumentException("existing employment must be released");
        return update(p,employmentUpdate(p,job));
    }
    private static Person employmentUpdate(Person p,Job job){
        var depth=job.type()==Employment.TOWER?Depth.PERSISTENT:p.depth();
        return new Person(p.id(),p.name(),depth,p.anchor(),job,p.body(),nextRevision(p),p.tripSerial(),p.job().equals(job)?p.jobGeneration():Math.addExact(p.jobGeneration(),1));
    }
    /** Exact pre-frame employment linkage for an atomic office key handover. */
    public boolean matchesEmploymentFrame(UUID id,Job job,long generation,List<Event> updates){
        journal.requireFrameValidation();var p=people.get(id);if(p==null||p.job().type()==Employment.TOWER&&!p.job().equals(job))return false;
        var next=employmentUpdate(p,job);if(next.jobGeneration()!=generation)return false;
        boolean changed=!p.job().equals(next.job())||p.depth()!=next.depth();return changed?updates.equals(List.of(event("person.update.v1",next))):updates.isEmpty();
    }
    public Transition<Person> planPromote(UUID id,long expected){var p=expected(id,expected);return update(p,new Person(id,p.name(),Depth.PERSISTENT,p.anchor(),p.job(),p.body(),nextRevision(p),p.tripSerial(),p.jobGeneration()));}
    /** The candidate UUID is durably reserved before materialization; this event is not spawn success. */
    private java.util.function.Predicate<UUID> carrierCustody=id->false;
    private boolean carrierGuardInstalled;
    /** Composition-root hook: while in a carrier, generic anchor-based spawn/unbind is unsafe. */
    public void installCarrierGuard(java.util.function.Predicate<UUID> guard){
        journal.checkThread();if(carrierGuardInstalled)throw new IllegalStateException("carrier guard already installed");carrierCustody=Objects.requireNonNull(guard);carrierGuardInstalled=true;
    }
    public Transition<Person> planReserveBody(UUID id,long expected,UUID entity,BodyPort port){
        var p=expected(id,expected);Objects.requireNonNull(entity);
        if(carrierCustody.test(id)||p.body().state()!=BodyState.NONE||entityOwners.containsKey(entity)||!port.safeToSpawn(p,requireNode(p.anchor())))throw new IllegalArgumentException("body reservation unsafe");
        return bodyUpdate(p,new Body(Math.addExact(p.body().generation(),1),entity,BodyState.RESERVED));
    }
    public Transition<Person> planConfirmBody(UUID id,long generation,UUID entity,BodyPort port){
        journal.requirePlanning();var p=require(id);var body=p.body();
        if(body.state()==BodyState.NONE||body.generation()!=generation||!Objects.equals(body.entity(),entity))
            throw new IllegalArgumentException("stale body proof");
        long observedEpoch=observationEpochs.getOrDefault(id,0L);
        boolean proven=body.state()==BodyState.RESERVED
                ?port.uniqueBodyAt(p,entity,generation,requireNode(p.anchor()))
                :port.uniqueCurrentBody(p,entity,generation);
        if(!proven)throw new IllegalArgumentException("body proof rejected");
        if(body.state()==BodyState.ACTIVE)return Transition.done(p).after(()->confirmIfCurrent(id,body,observedEpoch));
        var next=new Body(generation,entity,BodyState.ACTIVE);
        return bodyUpdate(p,next).after(()->confirmIfCurrent(id,next,observedEpoch));
    }
    private void confirmIfCurrent(UUID id,Body body,long epoch){
        if(observationEpochs.getOrDefault(id,0L)==epoch)confirmedThisSession.put(id,body);
    }
    /** A stale saved body must lose authority before virtual progress or another reservation. */
    public Transition<Person> planUnbind(UUID id,long generation,BodyPort port){
        journal.requirePlanning();var p=require(id);var b=p.body();
        if(carrierCustody.test(id)||b.generation()!=generation||b.state()==BodyState.NONE||!port.safeToUnbind(p))throw new IllegalArgumentException("body unbind unsafe/stale");
        return bodyUpdate(p,new Body(Math.addExact(generation,1),null,BodyState.NONE)).after(()->confirmedThisSession.remove(id));
    }
    public boolean authorizes(UUID id,UUID entity,long generation){
        journal.requireHealthy();return confirmedInstalledBinding(id,entity,generation);
    }
    /** Passive pair-push observation only. The disk thread never installs reducers;
     * on the server owner thread the last installed binding and its observation
     * remain stable while append/ACK is pending. Lifecycle invalidation still takes
     * effect immediately. This is NOT a permit for motion, arrival, spawn, custody
     * or any world write; those callers must use authorizes/normal journal guards.
     * Never expose an uninstalled or fenced binding. */
    public boolean observesInstalledBodyForPairPush(UUID id,UUID entity,long generation){
        return journal.healthy()&&confirmedInstalledBinding(id,entity,generation);
    }
    private boolean confirmedInstalledBinding(UUID id,UUID entity,long generation){
        var p=people.get(id);return p!=null&&p.body().state()==BodyState.ACTIVE&&p.body().generation()==generation&&Objects.equals(p.body().entity(),entity)&&p.body().equals(confirmedThisSession.get(id));
    }
    /** Adapter lifecycle invalidation only removes local physical permission, never changes logical identity. */
    public void invalidateBodyObservation(UUID id){
        journal.checkThread();if(!people.containsKey(id))return;
        confirmedThisSession.remove(id);observationEpochs.merge(id,1L,Math::addExact);
    }
    /** Native entity lifecycle invalidates the exact reverse-indexed body, even during ACK.
     * No ledger query or physical movement in the callback. */
    public void invalidateEntityObservation(UUID entity){journal.checkThread();var id=entityOwners.get(entity);if(id!=null)invalidateBodyObservation(id);}
    public long observationEpoch(UUID id){journal.requireHealthy();return observationEpochs.getOrDefault(id,0L);}
    private static boolean builderJob(Job job){return job.type()==Employment.TOWER&&(job.role().equals("BUILDER")||job.role().equals("FOREMAN"));}
    public boolean isBuilder(UUID id,TowerId tower){return person(id).map(p->builderJob(p.job())&&tower.equals(p.job().tower())).orElse(false);}
    /** Employment index, not a physical presence certificate. */
    public int builderCount(){journal.requireHealthy();return builders.size();}
    public Optional<Person> nextBuilder(UUID after){journal.requireHealthy();if(builders.isEmpty())return Optional.empty();UUID id=after==null?builders.first():builders.higher(after);return Optional.of(people.get(id==null?builders.first():id));}
    Person expected(UUID id,long revision){journal.requirePlanning();var p=require(id);if(p.revision()!=revision)throw new IllegalArgumentException("stale person revision");return p;}
    boolean matchesLiftArrival(Event update,UUID id,UUID anchor,long serial){
        var old=people.get(id);return old!=null&&tripUpdate(old,anchor,serial).equals(update);
    }
    Event tripUpdate(Person p,UUID anchor,long serial){return event("person.update.v1",new Person(p.id(),p.name(),p.depth(),anchor,p.job(),p.body(),nextRevision(p),serial,p.jobGeneration()));}
    private Transition<Person> bodyUpdate(Person p,Body body){return update(p,new Person(p.id(),p.name(),p.depth(),p.anchor(),p.job(),body,nextRevision(p),p.tripSerial(),p.jobGeneration()));}
    private Transition<Person> update(Person old,Person p){
        if(old.name().equals(p.name())&&old.depth()==p.depth()&&old.job().equals(p.job())&&old.body().equals(p.body()))return Transition.done(old);
        return Transition.of(p,event("person.update.v1",p));
    }
    private static long nextRevision(Person p){return Math.addExact(p.revision(),1);}
    private RouteNetwork.Node requireNode(UUID id){return network.node(id).orElseThrow(()->new IllegalArgumentException("unknown anchor"));}
    private void validateJob(Job job){if(job.type()==Employment.TOWER&&towers.status(job.tower().value())!=TowerRegistry.CoreStatus.ACTIVE)throw new IllegalArgumentException("inactive employer");}
    public void validateRestored(){journal.requireHealthy();for(var p:people.values()){requireNode(p.anchor());validateJob(p.job());}}
    private void index(Person p){indexInitialBody(p);indexApplicant(p);if(builderJob(p.job()))builders.add(p.id());if(p.body().entity()!=null&&entityOwners.putIfAbsent(p.body().entity(),p.id())!=null)throw new IllegalStateException("duplicate body UUID");}
    private void installLegacy(Event e){var p=decode(e);if(p.id().getMostSignificantBits()==MANAGED_NAMESPACE)throw new IllegalStateException("reserved person namespace");insert(p);}
    private void installManaged(Event e){var p=decode(e);if(!managed(p.id())||p.id().getLeastSignificantBits()!=Math.addExact(admittedThrough,1))throw new IllegalStateException("managed person admission gap");insert(p);admittedThrough=p.id().getLeastSignificantBits();}
    private void restoreMeta(Event e){admittedThrough=Long.parseLong(e.fields().getFirst());if(admittedThrough<0)throw new IllegalStateException("invalid person watermark");}
    private void restore(Event e){var p=decode(e);if(p.id().getMostSignificantBits()==MANAGED_NAMESPACE&&(!managed(p.id())||p.id().getLeastSignificantBits()>admittedThrough))throw new IllegalStateException("unadmitted managed person");insert(p);}
    private void retire(Event e){var f=e.fields();var id=uuid(f,0);var p=people.get(id);if(p==null||!retirable(p)||p.revision()!=Long.parseLong(f.get(1)))throw new IllegalStateException("invalid visitor retirement");unindexApplicant(p);unindexInitialBody(p);people.remove(id);}
    private void insert(Person p){if(people.putIfAbsent(p.id(),p)!=null)throw new IllegalStateException("duplicate person");index(p);}
    private void apply(Event e){
        var p=decode(e);var old=Objects.requireNonNull(people.get(p.id()));
        if(p.revision()!=Math.addExact(old.revision(),1)||p.tripSerial()<old.tripSerial()||p.tripSerial()-old.tripSerial()>1||p.body().generation()<old.body().generation()||p.jobGeneration()<old.jobGeneration())throw new IllegalStateException("invalid person revision");
        if(old.body().entity()!=null)entityOwners.remove(old.body().entity(),old.id());builders.remove(p.id());unindexApplicant(old);unindexInitialBody(old);index(p);people.put(p.id(),p);
    }
    private static Event event(String kind,Person p){var b=p.body();var j=p.job();return Event.of(kind,p.id(),p.name(),p.depth(),p.anchor(),j.type(),j.tower()==null?"":j.tower().value(),j.role(),b.generation(),b.entity()==null?"":b.entity(),b.state(),p.revision(),p.tripSerial(),p.jobGeneration());}
    private static Person decode(Event e){var f=e.fields();return new Person(uuid(f,0),f.get(1),Depth.valueOf(f.get(2)),uuid(f,3),new Job(Employment.valueOf(f.get(4)),f.get(5).isEmpty()?null:new TowerId(uuid(f,5)),f.get(6)),new Body(Long.parseLong(f.get(7)),f.get(8).isEmpty()?null:uuid(f,8),BodyState.valueOf(f.get(9))),Long.parseLong(f.get(10)),Long.parseLong(f.get(11)),Long.parseLong(f.get(12)));}
    private static UUID uuid(List<String> f,int i){return UUID.fromString(f.get(i));}
    private Stream<Event> snapshot(){return Stream.concat(Stream.of(Event.of("snapshot.person.meta.v1",admittedThrough)),people.values().stream().map(p->event("snapshot.person.v1",p)));}
}
