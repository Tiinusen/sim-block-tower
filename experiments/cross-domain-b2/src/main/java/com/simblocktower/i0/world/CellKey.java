package com.simblocktower.i0.world;
/** World cell identity includes dimension; logical floor is NOT physical Y. */
public record CellKey(String dimension, int x, int y, int z) {
    public CellKey { if(dimension==null||dimension.isBlank()) throw new IllegalArgumentException("dimension"); }
}
