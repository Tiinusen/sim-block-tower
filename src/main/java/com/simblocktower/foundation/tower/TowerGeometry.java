package com.simblocktower.foundation.tower;

import com.simblocktower.foundation.core.Ids.CellKey;
import java.util.Objects;

/** Pure logical geometry. Dimensions are supplied by the selected template, not the old PoC. */
public final class TowerGeometry {
    private TowerGeometry() {}
    public enum Facing { NORTH, EAST, SOUTH, WEST }
    public record Template(int width, int depth, int floorStep, int monumentHeight) {
        public Template {
            if (width <= 0 || depth <= 0 || floorStep <= 0 || monumentHeight <= 0)
                throw new IllegalArgumentException("positive template dimensions required");
        }
    }
    /** Max Y is exclusive, as in the world adapter contract. */
    public record HeightLimits(int minY, int maxYExclusive) {
        public HeightLimits { if (minY >= maxYExclusive) throw new IllegalArgumentException("invalid height limits"); }
    }
    public record Footprint(String dimension, int minX, int maxX, int minZ, int maxZ) {
        public Footprint {
            if (dimension == null || dimension.isBlank() || minX > maxX || minZ > maxZ)
                throw new IllegalArgumentException("invalid footprint");
        }
        public boolean intersects(Footprint other) {
            return dimension.equals(other.dimension) && minX <= other.maxX && other.minX <= maxX
                    && minZ <= other.maxZ && other.minZ <= maxZ;
        }
        public boolean contains(CellKey cell) {
            return dimension.equals(cell.dimension()) && cell.x() >= minX && cell.x() <= maxX
                    && cell.z() >= minZ && cell.z() <= maxZ;
        }
    }
    public record Placement(CellKey origin, Facing facing, Template template, HeightLimits limits) {
        public Placement {
            Objects.requireNonNull(origin); Objects.requireNonNull(facing);
            Objects.requireNonNull(template); Objects.requireNonNull(limits);
            if (origin.y() < limits.minY || (long) origin.y() + template.floorStep > limits.maxYExclusive)
                throw new IllegalArgumentException("F0 does not fit");
            footprintOf(origin, facing, template);
        }
        public CellKey local(int x, int y, int z) { return transform(origin, facing, x, y, z); }
        public Footprint footprint() { return footprintOf(origin, facing, template); }
        public int floorY(int floor) { return Math.toIntExact((long)origin.y() + (long) floor * template.floorStep); }
        public long aboveGroundFloors() { return ((long)limits.maxYExclusive - origin.y()) / template.floorStep; }
        public long missingBlocksFor100() { return Math.max(0L, 100L * template.floorStep - ((long)limits.maxYExclusive - origin.y())); }
        public java.util.OptionalLong highestMonumentFloor() {
            long available = (long)limits.maxYExclusive - origin.y() - Math.max(template.monumentHeight, template.floorStep);
            return available < 0 ? java.util.OptionalLong.empty() : java.util.OptionalLong.of(available / template.floorStep);
        }
    }
    private static CellKey transform(CellKey origin, Facing facing, int x, int y, int z) {
        long dx = switch (facing) {case NORTH -> x; case EAST -> -(long)z; case SOUTH -> -(long)x; case WEST -> z;};
        long dz = switch (facing) {case NORTH -> z; case EAST -> x; case SOUTH -> -(long)z; case WEST -> -(long)x;};
        return new CellKey(origin.dimension(), Math.toIntExact(origin.x()+dx), Math.toIntExact((long)origin.y()+y), Math.toIntExact(origin.z()+dz));
    }
    private static Footprint footprintOf(CellKey origin, Facing facing, Template t) {
        CellKey far = transform(origin, facing, t.width-1, 0, t.depth-1);
        return new Footprint(origin.dimension(), Math.min(origin.x(),far.x()),Math.max(origin.x(),far.x()),
                Math.min(origin.z(),far.z()),Math.max(origin.z(),far.z()));
    }
    public record VerticalBand(int minY, int maxYExclusive) {
        public VerticalBand { if (minY >= maxYExclusive) throw new IllegalArgumentException("empty band"); }
    }
    /** Planned preparation only. Does not authorize payment, clearing, or overwriting any block. */
    public static VerticalBand preparationBand(Placement p, int lowestFloor, int highestFloor) {
        if (lowestFloor > highestFloor) throw new IllegalArgumentException("floor range");
        long low = (long)p.origin.y() + (long)lowestFloor*p.template.floorStep;
        long high = (long)p.origin.y() + (long)highestFloor*p.template.floorStep;
        if (low < p.limits.minY || high+p.template.floorStep > p.limits.maxYExclusive)
            throw new IllegalArgumentException("registered floor does not fit");
        return new VerticalBand(Math.toIntExact(Math.max(p.limits.minY,low-p.template.floorStep)),
                Math.toIntExact(Math.min(p.limits.maxYExclusive,high+p.template.floorStep+1)));
    }
}
