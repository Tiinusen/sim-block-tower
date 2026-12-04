package com.simblocktower.core;

import java.util.*;

/**
 * Fixed 4x2 shaft envelope for one future colliding physical elevator.
 *
 * Coordinates: X runs along the tower; Z runs from the door toward the rear glass.
 * The cabin floor (Y0) and roof (Y4) occupy x=0..3,z=0..1.
 * The physical runtime additionally moves side/front/rear real-glass cells;
 * see PhysicalCabinEnvelope for the complete moving profile. There are three
 * standing-air levels Y1-Y3 in the 2x2 center area.
 * Permanent front doors and rear glass form the stationary shaft Z faces;
 * permanent stone forms both X side walls, entirely OUTSIDE the moving volume.
 * Intermediate floor seams are clear across the FULL 4x2 footprint. Only the
 * bottom and top terminals may have stationary structural caps.
 *
 * This specification must be honored before enabling block-step motion in
 * Minecraft. The legacy 2x2 shaft opening is intentionally not considered safe.
 */
public final class LiftShaftGeometry {
    private LiftShaftGeometry() {}
    public static final int WIDTH = 4;
    public static final int DEPTH = 2;
    public static final int CABIN_HEIGHT = 5;

    public enum FixedFace { REAR_GLASS, FRONT_DOORS, LEFT_STONE, RIGHT_STONE }
    public record Cell(int x, int y, int z) {}
    public record Envelope(Set<Cell> movingFloor, Set<Cell> movingRoof,
                           Set<Cell> rearGlass, Set<Cell> frontDoors,
                           Set<Cell> leftStone, Set<Cell> rightStone) {}

    public static Envelope envelope() {
        Set<Cell> floor = new LinkedHashSet<>();
        Set<Cell> roof = new LinkedHashSet<>();
        Set<Cell> glass = new LinkedHashSet<>();
        Set<Cell> doors = new LinkedHashSet<>();
        Set<Cell> left = new LinkedHashSet<>();
        Set<Cell> right = new LinkedHashSet<>();
        for (int x=0; x<WIDTH; x++) {
            for (int z=0; z<DEPTH; z++) {
                floor.add(new Cell(x, 0, z));
                roof.add(new Cell(x, CABIN_HEIGHT-1, z));
            }
            for (int y=1; y<CABIN_HEIGHT-1; y++) {
                glass.add(new Cell(x,y,DEPTH)); // immediately beyond far Z edge
                doors.add(new Cell(x,y,-1));    // immediately beyond near Z edge
            }
        }
        for (int z=0; z<DEPTH; z++) for (int y=1; y<CABIN_HEIGHT-1; y++) {
            left.add(new Cell(-1,y,z));       // outside the moving X envelope
            right.add(new Cell(WIDTH,y,z));
        }
        return new Envelope(Set.copyOf(floor),Set.copyOf(roof),Set.copyOf(glass),
            Set.copyOf(doors),Set.copyOf(left),Set.copyOf(right));
    }
    /** The entire moving footprint must pass between connected floors. */
    public static Set<Cell> intermediateOpening() { return envelope().movingFloor(); }

    /** Structural terminal caps are NOT cabin floors/roofs; they stay fixed. */
    public static Set<Cell> terminalCap(boolean shaftContinues) {
        return shaftContinues ? Set.of() : intermediateOpening();
    }
}
