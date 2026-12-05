package com.simblocktower.foundation.business;

import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.journal.Event;
import java.util.*;
import java.util.stream.Stream;

/** Internal durable registration index of RoomInputBook. Bounded by active reviewed scope budget.
 * No session proof, cached condition, new room owner, or automatic reprofile. */
final class RoomProfileBindings {
    static final String BIND="room.input.bind.v1", SNAP="snapshot.room.input.bind.v1";
    static final String COMMISSION_BIND="room.input.bind-commission.v1";
    static final String SUSPEND="room.input.suspend.v1", REVIEW="room.input.review.v1", STATE="snapshot.room.input.profile-state.v1";
    static final int MAX_SCOPES=256,MAX_CELLS=4096;
    record Binding(UUID section,UUID room,TowerId tower,String digest,int cells,RoomProfileRecipe recipe){
        Binding{Objects.requireNonNull(section);Objects.requireNonNull(room);Objects.requireNonNull(tower);Objects.requireNonNull(recipe);if(!digest.matches("[0-9a-f]{64}")||cells<1||cells>512||recipe.external().size()>=cells)throw new IllegalArgumentException("profile binding shape");}
    }
    /** One compact guard per reviewed section, even when its recipe is no longer active. */
    record Guard(UUID section,UUID room,TowerId tower,String digest,long generation,boolean active){
        Guard{Objects.requireNonNull(section);Objects.requireNonNull(room);Objects.requireNonNull(tower);if(!digest.matches("[0-9a-f]{64}")||generation<1)throw new IllegalArgumentException("profile guard shape");}
    }
    private final Map<UUID,Guard> guards=new TreeMap<>();
    private final Map<UUID,Binding> bySection=new TreeMap<>();private final Set<UUID> rooms=new HashSet<>();private int cells;private long revision;
    long revision(){return revision;}
    Optional<Binding> get(UUID section){return Optional.ofNullable(bySection.get(section));}
    List<Binding> values(){return List.copyOf(bySection.values());}
    boolean contains(UUID section){return guards.containsKey(section);}
    Optional<Guard> guard(UUID section){return Optional.ofNullable(guards.get(section));}
    List<Guard> guards(){return List.copyOf(guards.values());}
    long generation(UUID section){var g=guards.get(section);return g==null?0:g.generation();}
    boolean permits(UUID section,String digest){var g=guards.get(section);return g==null||g.active()&&g.digest().equals(digest);}
    void requireDigest(UUID section,String digest){if(!permits(section,digest))throw new IllegalArgumentException("durable reviewed profile suspended or mismatched");}
    void validateNew(Binding b){if(guards.containsKey(b.section())||rooms.contains(b.room())||guards.size()>=MAX_SCOPES||b.cells()>MAX_CELLS-cells)throw new IllegalArgumentException("durable profile duplicate/budget");}
    void install(Event e){var b=decode(e);validateNew(b);put(b,1);rooms.add(b.room());}
    private void put(Binding b,long generation){revision=Math.addExact(revision,1);bySection.put(b.section(),b);cells+=b.cells();guards.put(b.section(),new Guard(b.section(),b.room(),b.tower(),b.digest(),generation,true));}
    Guard requireGeneration(UUID section,long expected){var g=guards.get(section);if(g==null||g.generation()!=expected)throw new IllegalArgumentException("stale profile generation");return g;}
    private void removeRecipe(UUID section){var b=bySection.remove(section);if(b!=null)cells-=b.cells();}
    Event suspendEvent(UUID section,long expected){var g=requireGeneration(section,expected);if(!g.active())throw new IllegalArgumentException("profile already suspended");return guardEvent(SUSPEND,new Guard(section,g.room(),g.tower(),g.digest(),Math.addExact(expected,1),false));}
    Event reviewEvent(Binding b,long expected){validateReview(b,expected);var f=new ArrayList<>(event(REVIEW,b).fields());f.addFirst(Long.toString(Math.addExact(expected,1)));return new Event(REVIEW,f);}
    private void validateReview(Binding b,long expected){var g=requireGeneration(b.section(),expected);var old=bySection.get(b.section());
        if(!g.room().equals(b.room())||!g.tower().equals(b.tower())||b.cells()>MAX_CELLS-cells+(old==null?0:old.cells()))throw new IllegalArgumentException("profile review owner/budget");}
    Guard validateSuspend(Event e){var n=decodeGuard(e);if(!e.equals(suspendEvent(n.section(),Math.subtractExact(n.generation(),1))))throw new IllegalArgumentException("invalid profile suspension");return n;}
    void suspend(Event e){var n=validateSuspend(e);removeRecipe(n.section());guards.put(n.section(),n);revision=Math.addExact(revision,1);}
    Binding validateReview(Event e){var b=decode(new Event(REVIEW,e.fields().subList(1,e.fields().size())));validateReview(b,Math.subtractExact(Long.parseLong(e.fields().getFirst()),1));return b;}
    void review(Event e){var b=validateReview(e);removeRecipe(b.section());put(b,Long.parseLong(e.fields().getFirst()));}
    private static Event guardEvent(String kind,Guard g){return Event.of(kind,g.section(),g.room(),g.tower().value(),g.digest(),g.generation(),g.active());}
    private static Guard decodeGuard(Event e){var f=e.fields();if(f.size()!=6||!Set.of("true","false").contains(f.get(5)))throw new IllegalArgumentException("profile guard fields");return new Guard(UUID.fromString(f.get(0)),UUID.fromString(f.get(1)),new TowerId(UUID.fromString(f.get(2))),f.get(3),Long.parseLong(f.get(4)),Boolean.parseBoolean(f.get(5)));}
    void restoreState(Event e){var g=decodeGuard(e);var b=bySection.get(g.section());
        if(g.generation()<2)throw new IllegalArgumentException("profile state generation");
        if(g.active()){var prior=guards.get(g.section());if(b==null||prior==null||prior.generation()!=1||!prior.room().equals(g.room())||!prior.tower().equals(g.tower())||!prior.digest().equals(g.digest()))throw new IllegalArgumentException("profile state mismatch");}
        else if(b!=null||guards.containsKey(g.section())||guards.size()>=MAX_SCOPES||!rooms.add(g.room()))throw new IllegalArgumentException("duplicate suspended scope");
        guards.put(g.section(),g);revision=Math.addExact(revision,1);
    }
    Stream<Event> snapshot(){return Stream.concat(bySection.values().stream().map(b->event(SNAP,b)),guards.values().stream().filter(g->g.generation()>1).map(g->guardEvent(STATE,g)));}
    static Event event(String kind,Binding b){var fields=new ArrayList<String>(List.of(b.section().toString(),b.room().toString(),b.tower().value().toString(),b.digest(),Integer.toString(b.cells())));fields.addAll(b.recipe().encode());return new Event(kind,fields);}
    static Binding decode(Event e){var f=e.fields();if(f.size()<6)throw new IllegalArgumentException("missing profile recipe");return new Binding(UUID.fromString(f.get(0)),UUID.fromString(f.get(1)),new TowerId(UUID.fromString(f.get(2))),f.get(3),Integer.parseInt(f.get(4)),RoomProfileRecipe.decode(f.subList(5,f.size())));}
}
