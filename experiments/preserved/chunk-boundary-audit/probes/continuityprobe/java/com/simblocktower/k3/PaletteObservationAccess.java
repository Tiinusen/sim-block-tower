package com.simblocktower.k3;

/** Optional probe mixin; never installed in the already accepted K2 runtime. */
public interface PaletteObservationAccess {
    MutationEpoch sbt$observePalette(Thread owner);
    MutationEpoch sbt$observeCell(Thread owner,int x,int y,int z);
}
