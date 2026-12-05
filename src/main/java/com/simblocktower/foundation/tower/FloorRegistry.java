package com.simblocktower.foundation.tower;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import java.util.*;
import java.util.stream.Stream;

/** Registered logical floor levels, not a certificate of physical floor support. F0 is implicit. */
public final class FloorRegistry {
    public record Range(int lowest,int highest,long revision) {}
    private final JournalEngine journal;
    private final TowerRegistry towers;
    private final Map<TowerId,NavigableSet<Integer>> levels=new HashMap<>();
    public FloorRegistry(JournalEngine journal,TowerRegistry towers){this.journal=journal;this.towers=towers;}
    /** Register in composition root after predecessor modules; no runtime registration. */
    public void registerModule(){
        journal.registerModule(new CheckpointModule("floor-registry-v1",Map.of("floor.register.v1",this::install),
                Map.of("snapshot.floor.v1",this::install),this::snapshot));
    }
    public Range range(TowerId tower){
        journal.requireHealthy();requireActive(tower);var set=levels.get(tower);
        return set==null?new Range(0,0,0):new Range(Math.min(0,set.first()),Math.max(0,set.last()),set.size());
    }
    /** Only an approved structural design can call this. No free-standing placement or physical floor grant. */
    public Transition<Boolean> planRegister(TowerId tower,int level){
        journal.requirePlanning();var p=requireActive(tower);TowerGeometry.preparationBand(p,Math.min(0,level),Math.max(0,level));
        if(level==0||levels.getOrDefault(tower,Collections.emptyNavigableSet()).contains(level))return Transition.done(false);
        return Transition.of(true,event("floor.register.v1",tower,level));
    }
    public boolean containsHeight(TowerId tower,int y){
        journal.requireHealthy();var p=requireActive(tower);long delta=(long)y-p.origin().y();long step=p.template().floorStep();
        if(y<p.limits().minY()||y>=p.limits().maxYExclusive())return false;
        long floor=Math.floorDiv(delta,step);if(floor<Integer.MIN_VALUE||floor>Integer.MAX_VALUE)return false;
        return registered(tower,(int)floor)||(Math.floorMod(delta,step)==0&&floor>Integer.MIN_VALUE&&registered(tower,(int)floor-1));
    }
    private boolean registered(TowerId tower,int floor){return floor==0||levels.getOrDefault(tower,Collections.emptyNavigableSet()).contains(floor);}
    private TowerGeometry.Placement requireActive(TowerId tower){
        var core=towers.core(tower.value()).orElseThrow(()->new IllegalArgumentException("unknown tower"));
        if(towers.status(core.id())!=TowerRegistry.CoreStatus.ACTIVE)throw new IllegalArgumentException("inactive tower");
        return core.placement();
    }
    // Replay reducers run before root is healthy, so validate tower/geometry after complete replay.
    private void install(Event e){var f=e.fields();var t=new TowerId(UUID.fromString(f.get(0)));int level=Integer.parseInt(f.get(1));
        if(level==0||!levels.computeIfAbsent(t,k->new TreeSet<>()).add(level))throw new IllegalStateException("duplicate floor");}
    public void validateRestored(){for(var t:levels.keySet()){var r=range(t);TowerGeometry.preparationBand(requireActive(t),r.lowest(),r.highest());}}
    private static Event event(String kind,TowerId tower,int level){return Event.of(kind,tower.value(),level);}
    private Stream<Event> snapshot(){return levels.entrySet().stream().flatMap(e->e.getValue().stream().map(n->event("snapshot.floor.v1",e.getKey(),n)));}
}
