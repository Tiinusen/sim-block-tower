package com.simblocktower.i0.world;
/** Implement in NeoForge only on the server/world thread. Never load a chunk to service a read. */
public interface WorldCellsPort {
    /** null means unloaded/unavailable, NOT air. */
    String readBlock(CellKey cell);
    /** false MUST mean no write was performed. No bypass of vanilla/server protection. */
    boolean compareWrite(CellKey cell,String expected,String replacement);
}
