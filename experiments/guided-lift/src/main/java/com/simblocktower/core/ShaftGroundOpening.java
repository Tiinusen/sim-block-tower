package com.simblocktower.core;

import java.util.ArrayList;
import java.util.List;

/** Immutable, Minecraft-free construction geometry for FLOOR ZERO only.
 * The 2x12 inner shaft MUST be open at the natural Superflat surface level
 * before a docked physical deck or moving cabin visual can occupy it.
 * Walls X0/X3, doors Z12 and all public corridor cells are NEVER excavation.
 */
public final class ShaftGroundOpening {
    private ShaftGroundOpening() {}
    public record Cell(int xOffset,int zOffset) {}
    public static List<Cell> cells(){
        var result=new ArrayList<Cell>();
        for(int x=1;x<=ShaftPlan.STANDARD_INNER_WIDTH;x++)
            for(int z=ShaftPlan.UP_Z;z<ShaftPlan.LANE_DEPTH;z++)
                result.add(new Cell(x,z));
        return List.copyOf(result);
    }
    /** Allow only air or originally natural topsoil; existing journal-owned
     * spaces must still match the last verified write and already be air.
     * Never treat random stone, doors, player buildings or bedrock as terrain.
     */
    public static boolean mayPrepare(boolean journalOwned,boolean revisionMatches,
                                     boolean isAir,boolean isNaturalTopsoil){
        return journalOwned ? revisionMatches&&isAir : isAir||isNaturalTopsoil;
    }
}
