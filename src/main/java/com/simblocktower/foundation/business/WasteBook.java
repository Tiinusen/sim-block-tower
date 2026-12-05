package com.simblocktower.foundation.business;

import com.simblocktower.foundation.calendar.CalendarTimeline;
import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.tower.TowerRegistry;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** One logical waste balance per tower; actual service/stay outcomes create waste in their own frame.
 * Collection is a calendar occurrence, never an entity spawn or world write. */
public final class WasteBook {
    public enum Access { AVAILABLE, BLOCKED, UNKNOWN }
    public enum Source { SERVICE, HOTEL }
    public record Profile(String version,long serviceUnits,long hotelUnits,long interval,long truckCapacity){
        public Profile{
            com.simblocktower.foundation.core.Ids.text(version);
            if(serviceUnits<0||hotelUnits<0||interval<1||truckCapacity<1)throw new IllegalArgumentException("waste profile");
        }
        long units(Source source){return source==Source.SERVICE?serviceUnits:hotelUnits;}
    }
    public record Center(TowerId tower,UUID section,long capacity){
        public Center{Objects.requireNonNull(tower);Objects.requireNonNull(section);if(capacity<1)throw new IllegalArgumentException("center capacity");}
    }
    public record Balance(long generated,long removed){
        public Balance{if(generated<0||removed<0||removed>generated)throw new IllegalArgumentException("waste conservation");}
        public long backlog(){return generated-removed;}
    }
    public record Capacity(long available,boolean unknown){
        public Capacity{if(available<0)throw new IllegalArgumentException("capacity");}
    }
    public record Collection(long generation,long due,long capacity,boolean unknown,long amount){
        public Collection{if(generation<0||due<0||capacity<0||amount<0||amount>capacity)throw new IllegalArgumentException("collection shape");}
    }
    /** Must establish actual service-lift access, center qualification, and adjacency for the current logical occurrence.
     * Missing visuals (e.g. unloaded truck) alone are not a blocker; unknown access may never certify capacity. */
    @FunctionalInterface public interface AccessProof {Access status(Center center,long due);}
    private static final String PREFIX="waste-pickup/";
    private final JournalEngine journal;
    private final CalendarTimeline calendar;
    private final BuildPlanRegistry builds;
    private final TowerRegistry towers;
    private final Map<TowerId,Profile> profiles=new HashMap<>();
    private final Map<TowerId,Balance> balances=new HashMap<>();
    private final Map<TowerId,Collection> latest=new HashMap<>();
    private final Map<UUID,Center> centers=new HashMap<>();
    private final Map<TowerId,NavigableMap<UUID,Center>> byTower=new HashMap<>();
    private final Map<TowerId,Long> installedCapacity=new HashMap<>();
    private Predicate<UUID> otherOwner=s->false;
    public WasteBook(JournalEngine journal,CalendarTimeline calendar,BuildPlanRegistry builds,TowerRegistry towers){
        this.journal=journal;this.calendar=calendar;this.builds=builds;this.towers=towers;
        journal.registerModule(new CheckpointModule("waste-book-v1",Map.of(
                "waste.profile.v1",this::installProfile,"waste.center.v1",this::installCenter,
                "waste.center.remove.v1",this::removeCenter,"waste.generate.v1",this::generate,"waste.pickup.v1",this::collect),Map.of(
                "snapshot.waste.profile.v1",this::installProfile,"snapshot.waste.center.v1",this::installCenter,
                "snapshot.waste.balance.v1",this::restoreBalance,"snapshot.waste.collection.v1",this::restoreCollection),this::snapshot));
        journal.registerTransactionValidator(this::validateFrame);
    }
    public void installOtherOwner(Predicate<UUID> guard){journal.checkThread();otherOwner=Objects.requireNonNull(guard);}
    public boolean ownsSection(UUID section){journal.requireHealthy();return centers.containsKey(section);}
    public Optional<Profile> profile(TowerId tower){journal.requireHealthy();return Optional.ofNullable(profiles.get(tower));}
    public Balance balance(TowerId tower){journal.requireHealthy();return balances.getOrDefault(tower,new Balance(0,0));}
    public Optional<Collection> latest(TowerId tower){journal.requireHealthy();return Optional.ofNullable(latest.get(tower));}
    public static boolean ownsSeries(String id){return id.startsWith(PREFIX);}
    public static TowerId seriesTower(String id){if(!ownsSeries(id))throw new IllegalArgumentException("waste series");return new TowerId(UUID.fromString(id.substring(PREFIX.length())));}
    private static String series(TowerId tower){return PREFIX+tower.value();}
    /** Server-owned rules; no player key, no automatic economic charge, no invented final balance. */
    public Transition<Profile> planConfigure(TowerId tower,Profile profile){
        journal.requirePlanning();if(towers.status(tower.value())!=TowerRegistry.CoreStatus.ACTIVE)throw new IllegalArgumentException("active tower required");
        var old=profiles.get(tower);if(old!=null){if(!old.equals(profile))throw new IllegalArgumentException("waste profile already bound");return Transition.done(old);}
        long due=Math.addExact(calendar.state().orElseThrow().cursor(),profile.interval());
        var schedule=calendar.planSchedule(series(tower),due);var events=new ArrayList<>(schedule.events());events.add(profileEvent("waste.profile.v1",tower,profile));
        return Transition.of(profile,events);
    }
    public Transition<Center> planCenter(Center center,ReceptionBook.Qualification proof){
        journal.requirePlanning();requireProfile(center.tower());var old=centers.get(center.section());
        if(old!=null&&!old.tower().equals(center.tower()))throw new IllegalArgumentException("foreign center");
        var section=validateSection(center);
        if(otherOwner.test(center.section())||!builds.summary(section.id()).allSpecifiedCellsVerified()||!proof.current(section))throw new IllegalArgumentException("unqualified or owned center");
        if(center.equals(old))return Transition.done(old);
        capacityAfter(center,old);
        return Transition.of(center,centerEvent("waste.center.v1",center));
    }
    /** Removing storage never removes accumulated waste. Physical decommission remains with ordinary world/room owners. */
    public Transition<Boolean> planRemoveCenter(TowerId tower,UUID section){
        journal.requirePlanning();var old=centers.get(section);if(old==null)return Transition.done(false);
        if(!old.tower().equals(tower))throw new IllegalArgumentException("foreign center");
        return Transition.of(true,Event.of("waste.center.remove.v1",tower.value(),section));
    }
    private BuildPlanRegistry.Section validateSection(Center center){
        var section=builds.section(center.section()).orElseThrow();
        if(section.kind()!=BuildPlanRegistry.Kind.ROOM||!section.tower().equals(center.tower()))throw new IllegalArgumentException("wrong center section");
        return section;
    }
    /** Pure projection usable during replay validation as well as planning. No independent operation identity is created. */
    List<Event> production(TowerId tower,Source source){
        var p=profiles.get(tower);long amount=p==null?0:p.units(source);
        if(amount==0)return List.of();
        Math.addExact(balances.get(tower).generated(),amount);
        return List.of(Event.of("waste.generate.v1",tower.value(),source,amount));
    }
    static List<Event> productionEvents(List<Event> frame){return frame.stream().filter(e->e.kind().equals("waste.generate.v1")).toList();}
    /** Current available capacity, not installed nameplate capacity. Unknown is explicit. */
    public Capacity capacity(TowerId tower,long due,ReceptionBook.Qualification qualification,AccessProof access){
        journal.requireHealthy();long available=0;boolean unknown=false;
        for(var c:byTower.getOrDefault(tower,Collections.emptyNavigableMap()).values()){
            if(!builds.summary(c.section()).allSpecifiedCellsVerified())continue;
            if(!qualification.current(validateSection(c))){unknown=true;continue;}
            var status=Objects.requireNonNull(access.status(c,due));
            if(status==Access.AVAILABLE)available=Math.addExact(available,c.capacity());else if(status==Access.UNKNOWN)unknown=true;
        }
        return new Capacity(available,unknown);
    }
    public Transition<CalendarTimeline.Series> planDue(TowerId tower,long generation,ReceptionBook.Qualification qualification,AccessProof access){
        journal.requirePlanning();var p=requireProfile(tower);long due=calendar.state().orElseThrow().cursor();
        var capacity=capacity(tower,due,qualification,access);long amount=Math.min(balance(tower).backlog(),Math.min(p.truckCapacity(),capacity.available()));
        var collection=new Collection(generation,due,capacity.available(),capacity.unknown(),amount);
        return calendar.planComplete(series(tower),generation,OptionalLong.of(Math.addExact(due,p.interval())),List.of(collectionEvent("waste.pickup.v1",tower,collection)),null);
    }
    private Profile requireProfile(TowerId tower){var p=profiles.get(tower);if(p==null)throw new IllegalArgumentException("missing waste profile");return p;}
    private void installProfile(Event e){
        var f=e.fields();var tower=tower(f);var p=new Profile(f.get(1),n(f,2),n(f,3),n(f,4),n(f,5));
        if(profiles.putIfAbsent(tower,p)!=null)throw new IllegalStateException("duplicate waste profile");
        if(e.kind().equals("waste.profile.v1"))balances.put(tower,new Balance(0,0));
    }
    private void installCenter(Event e){
        var f=e.fields();var c=new Center(tower(f),UUID.fromString(f.get(1)),n(f,2));requireProfile(c.tower());
        var old=centers.get(c.section());if(old!=null&&(!old.tower().equals(c.tower())||e.kind().startsWith("snapshot.")))throw new IllegalStateException("duplicate/foreign center update");
        installedCapacity.put(c.tower(),capacityAfter(c,old));
        centers.put(c.section(),c);byTower.computeIfAbsent(c.tower(),t->new TreeMap<>()).put(c.section(),c);
    }
    private long capacityAfter(Center next,Center old){return Math.addExact(installedCapacity.getOrDefault(next.tower(),0L)-(old==null?0:old.capacity()),next.capacity());}
    private void removeCenter(Event e){
        var f=e.fields();var tower=tower(f);var section=UUID.fromString(f.get(1));var old=centers.get(section);
        if(old==null||!old.tower().equals(tower))throw new IllegalStateException("invalid center removal");
        centers.remove(section);var map=byTower.get(tower);map.remove(section);
        if(map.isEmpty()){byTower.remove(tower);installedCapacity.remove(tower);}else installedCapacity.put(tower,installedCapacity.get(tower)-old.capacity());
    }
    private void generate(Event e){var f=e.fields();var t=tower(f);var b=balances.get(t);long amount=n(f,2);if(requireProfile(t).units(Source.valueOf(f.get(1)))!=amount||amount<=0)throw new IllegalStateException("invalid waste production");balances.put(t,new Balance(Math.addExact(b.generated(),amount),b.removed()));}
    private void collect(Event e){
        var f=e.fields();var t=tower(f);var c=decodeCollection(f);var old=latest.get(t);var b=balances.get(t);
        if(c.generation()!=(old==null?0:Math.addExact(old.generation(),1))||c.amount()!=Math.min(b.backlog(),Math.min(requireProfile(t).truckCapacity(),c.capacity())))throw new IllegalStateException("invalid waste collection");
        balances.put(t,new Balance(b.generated(),Math.addExact(b.removed(),c.amount())));latest.put(t,c);
    }
    private void restoreBalance(Event e){var f=e.fields();var t=tower(f);requireProfile(t);if(balances.putIfAbsent(t,new Balance(n(f,1),n(f,2)))!=null)throw new IllegalStateException("duplicate balance");}
    private void restoreCollection(Event e){var f=e.fields();var t=tower(f);requireProfile(t);if(latest.putIfAbsent(t,decodeCollection(f))!=null)throw new IllegalStateException("duplicate collection");}
    private void validateFrame(List<Event> frame){
        var changes=frame.stream().filter(e->e.kind().startsWith("waste.")).toList();
        if(changes.size()>1)throw new IllegalArgumentException("one waste transition per frame");
        var production=productionEvents(frame);
        if(!production.isEmpty()&&frame.stream().noneMatch(e->e.kind().equals("service.visit.complete.v1")||e.kind().equals("hotel.checkout.v1")))throw new IllegalArgumentException("waste requires actual service outcome");
        for(var e:frame){
            if(e.kind().equals("waste.profile.v1"))validateProfileFrame(e,frame);
            if(e.kind().equals("waste.pickup.v1"))validatePickupFrame(e,frame);
        }
        for(var e:frame){
            if(!e.kind().startsWith("calendar.series.")||!ownsSeries(e.fields().getFirst()))continue;
            if(!e.kind().equals("calendar.series.v1"))throw new IllegalArgumentException("waste schedule is profile-owned");
            requireWasteOccurrence(e,frame);
        }
    }
    private void requireWasteOccurrence(Event e,List<Event> frame){
        var t=seriesTower(e.fields().getFirst());String kind=n(e.fields(),1)==0?"waste.profile.v1":"waste.pickup.v1";
        if(frame.stream().filter(x->x.kind().equals(kind)&&tower(x.fields()).equals(t)).count()!=1)throw new IllegalArgumentException("waste agenda requires matching occurrence");
    }
    private void validateProfileFrame(Event e,List<Event> frame){
        var f=e.fields();var t=tower(f);long due=Math.addExact(calendar.cursorForFrameValidation(),n(f,4));
        if(profiles.containsKey(t)||!frame.contains(Event.of("calendar.series.v1",series(t),0,due,"SCHEDULED")))throw new IllegalArgumentException("waste profile requires first agenda occurrence");
    }
    private void validatePickupFrame(Event e,List<Event> frame){
        var f=e.fields();var t=tower(f);var c=decodeCollection(f);var old=latest.get(t);var p=requireProfile(t);var b=balances.get(t);
        if(c.capacity()>installedCapacity.getOrDefault(t,0L)||c.due()!=calendar.cursorForFrameValidation()||c.generation()!=(old==null?0:Math.addExact(old.generation(),1))||c.amount()!=Math.min(b.backlog(),Math.min(p.truckCapacity(),c.capacity())))throw new IllegalArgumentException("waste occurrence mismatch");
        long next=Math.addExact(c.due(),p.interval());
        if(!frame.contains(Event.of("calendar.series.v1",series(t),Math.addExact(c.generation(),1),next,"DOMAIN_EVENTS_COMMITTED")))throw new IllegalArgumentException("waste pickup requires atomic agenda advance");
    }
    public void validateRestored(){
        journal.requireHealthy();
        if(!balances.keySet().equals(profiles.keySet()))throw new IllegalStateException("waste balances missing");
        for(var t:profiles.keySet()){
            if(towers.status(t.value())!=TowerRegistry.CoreStatus.ACTIVE)throw new IllegalStateException("waste tower missing");
            var s=calendar.series(series(t)).orElseThrow();var old=latest.get(t);
            if(s.due().isEmpty()||s.generation()!=(old==null?0:Math.addExact(old.generation(),1)))throw new IllegalStateException("waste agenda mismatch");
            if(old!=null&&(s.due().orElseThrow()!=Math.addExact(old.due(),profiles.get(t).interval())||old.amount()>balances.get(t).removed()))throw new IllegalStateException("waste recurrence mismatch");
        }
        for(var c:centers.values()){validateSection(c);if(otherOwner.test(c.section()))throw new IllegalStateException("duplicate center owner");}
    }
    private Stream<Event> snapshot(){
        return Stream.of(profiles.entrySet().stream().map(e->profileEvent("snapshot.waste.profile.v1",e.getKey(),e.getValue())),centers.values().stream().map(c->centerEvent("snapshot.waste.center.v1",c)),balances.entrySet().stream().map(e->Event.of("snapshot.waste.balance.v1",e.getKey().value(),e.getValue().generated(),e.getValue().removed())),latest.entrySet().stream().map(e->collectionEvent("snapshot.waste.collection.v1",e.getKey(),e.getValue()))).flatMap(s->s);
    }
    private static Event profileEvent(String kind,TowerId t,Profile p){return Event.of(kind,t.value(),p.version(),p.serviceUnits(),p.hotelUnits(),p.interval(),p.truckCapacity());}
    private static Event centerEvent(String kind,Center c){return Event.of(kind,c.tower().value(),c.section(),c.capacity());}
    private static Event collectionEvent(String kind,TowerId t,Collection c){return Event.of(kind,t.value(),c.generation(),c.due(),c.capacity(),c.unknown(),c.amount());}
    private static Collection decodeCollection(List<String> f){return new Collection(n(f,1),n(f,2),n(f,3),Boolean.parseBoolean(f.get(4)),n(f,5));}
    private static TowerId tower(List<String> f){return new TowerId(UUID.fromString(f.getFirst()));}
    private static long n(List<String> f,int i){return Long.parseLong(f.get(i));}
}
