package com.simblocktower.foundation.construction;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import java.util.Objects;

/** Lazy difference of two nested vertical bands over one immutable purchased footprint.
 * Enumerates only newly added lower and/or upper strips, never the previously prepared cells. */
public record PreparationBandDelta(Footprint footprint,VerticalBand before,VerticalBand after,int f0) {
    public PreparationBandDelta {
        Objects.requireNonNull(footprint);Objects.requireNonNull(before);Objects.requireNonNull(after);
        if(after.minY()>before.minY()||after.maxYExclusive()<before.maxYExclusive()||after.equals(before))throw new IllegalArgumentException("non-expanding band");
        count(footprint,before,after);
    }
    private static long area(Footprint f){return Math.multiplyExact((long)f.maxX()-f.minX()+1,(long)f.maxZ()-f.minZ()+1);}
    private static long count(Footprint f,VerticalBand before,VerticalBand after){return Math.multiplyExact(area(f),(long)before.minY()-after.minY()+after.maxYExclusive()-before.maxYExclusive());}
    public long cellCount(){return count(footprint,before,after);}
    public CellKey cellAt(long index){
        if(index<0||index>=cellCount())throw new IndexOutOfBoundsException("extension index");
        long area=area(footprint),width=(long)footprint.maxX()-footprint.minX()+1,lower=Math.multiplyExact(area,(long)before.minY()-after.minY());
        long y=index<lower?after.minY()+index/area:before.maxYExclusive()+(index-lower)/area;
        long within=index%area;
        return new CellKey(footprint.dimension(),Math.toIntExact(footprint.minX()+within%width),Math.toIntExact(y),Math.toIntExact(footprint.minZ()+within/width));
    }
    public String targetAt(long index){return cellAt(index).y()<f0?"minecraft:dirt":"minecraft:air";}
}
