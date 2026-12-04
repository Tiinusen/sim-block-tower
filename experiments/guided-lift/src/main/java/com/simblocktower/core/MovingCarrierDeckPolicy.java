package com.simblocktower.core;

import java.util.*;

/** Minecraft-free handoff plan for a REAL 2x4 moving cabin floor.
 * The physical adapter performs world writes and real entity movement;
 * this only prevents invalid footprints, missing floor, and silent overwrite.
 */
public final class MovingCarrierDeckPolicy {
    private MovingCarrierDeckPolicy() {}
    public record Cell(int x,int y,int z) {}
    public record Handoff(Set<Cell> remove,Set<Cell> retain,Set<Cell> add) {}
    public static Set<Cell> footprint(int originX,int y,int originZ) {
        Set<Cell> cells=new LinkedHashSet<>();
        for(int x=1;x<=2;x++)for(int z=0;z<4;z++)cells.add(new Cell(originX+x,y,originZ+z));
        return Set.copyOf(cells);
    }
    public static Handoff plan(Set<Cell> oldFloor,Set<Cell> newFloor,Set<Cell> obstacles) {
        if(oldFloor==null||newFloor==null||oldFloor.size()!=8||newFloor.size()!=8)
            throw new IllegalArgumentException("CARRIER_FLOOR_MUST_HAVE_EIGHT_BLOCKS");
        Set<Cell> retained=new HashSet<>(oldFloor);retained.retainAll(newFloor);
        Set<Cell> removed=new HashSet<>(oldFloor);removed.removeAll(retained);
        Set<Cell> added=new HashSet<>(newFloor);added.removeAll(retained);
        for(Cell c:added)if(obstacles.contains(c))throw new IllegalStateException("CARRIER_FLOOR_FOREIGN_BLOCK:"+c);
        if(removed.size()!=added.size())throw new IllegalStateException("CARRIER_DECK_VOLUME_CHANGED");
        return new Handoff(Set.copyOf(removed),Set.copyOf(retained),Set.copyOf(added));
    }
}
