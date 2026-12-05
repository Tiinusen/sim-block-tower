package com.simblocktower.foundation.tower;

import com.simblocktower.foundation.core.Ids.*;
import java.util.*;

/** Shared projection of Core and purchased land, used only for registration/authorization.
 * Per-dimension rectangle index; no voxel allocation or per-NPC scan. */
final class EstateIndex {
    record Key(boolean initial,UUID id) {}
    private record Claim(TowerId owner,TowerGeometry.Footprint footprint) {}
    private final Map<String,Map<Key,Claim>> dimensions=new HashMap<>();
    void requireFree(Key except,TowerGeometry.Footprint footprint){
        for(var e:dimensions.getOrDefault(footprint.dimension(),Map.of()).entrySet())
            if(!e.getKey().equals(except)&&e.getValue().footprint().intersects(footprint))throw new IllegalArgumentException("overlapping registered land");
    }
    void add(Key key,TowerId owner,TowerGeometry.Footprint footprint){
        requireFree(key,footprint);
        if(dimensions.computeIfAbsent(footprint.dimension(),d->new HashMap<>()).putIfAbsent(key,new Claim(owner,footprint))!=null)throw new IllegalStateException("duplicate land key");
    }
    void remove(Key key,String dimension){var map=dimensions.get(dimension);if(map==null||map.remove(key)==null)throw new IllegalStateException("missing land claim");if(map.isEmpty())dimensions.remove(dimension);}
    Optional<Key> keyAt(CellKey cell){return dimensions.getOrDefault(cell.dimension(),Map.of()).entrySet().stream().filter(e->e.getValue().footprint().contains(cell)).map(Map.Entry::getKey).findFirst();}
    Optional<TowerId> ownerAt(CellKey cell){return dimensions.getOrDefault(cell.dimension(),Map.of()).values().stream().filter(c->c.footprint().contains(cell)).map(Claim::owner).findFirst();}
}
