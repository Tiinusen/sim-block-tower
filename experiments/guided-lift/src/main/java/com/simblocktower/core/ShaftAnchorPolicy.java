package com.simblocktower.core;

/** Pure-world fixture anchoring: placement comes from terrain, never player Y.
 * The Minecraft adapter supplies an inspected natural surface cell.
 */
public final class ShaftAnchorPolicy {
    private ShaftAnchorPolicy() {}
    public static int deckFromNaturalSurface(int surfaceY, boolean naturalGrass, boolean dirtBelow,
                                             int worldMinY, int worldMaxY, int floors) {
        if(!naturalGrass || !dirtBelow)throw new IllegalArgumentException("NATURAL_SUPERFLAT_SURFACE_REQUIRED");
        if(floors<=0 || surfaceY<worldMinY+1 ||
           surfaceY+(long)(floors-1)*ShaftPlan.FLOOR_PITCH+5>=worldMaxY)
            throw new IllegalArgumentException("SHAFT_OUTSIDE_BUILD_HEIGHT");
        return surfaceY;
    }
}
