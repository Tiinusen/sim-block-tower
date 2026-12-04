package com.simblocktower.core;

/**
 * The station owns one exclusive dock lease. A previously retired, empty car
 * MUST NOT rematerialize into another car's leased dock. Yield the idle owner
 * first; then (and only then) try to revive the incoming car.
 *
 * Pure Java sequencing contract. The Minecraft adapter provides real body,
 * block, and lifecycle safety for retiring/reviving; this class never mutates
 * world blocks or chooses a passenger's car/destination.
 */
public final class DockHandoffCoordinator {
    private DockHandoffCoordinator() {}

    public interface Port {
        int dockOwner(int floor);
        /** Only empty, domain-idle, safe, physical owner may be retired. */
        boolean retireIfSafe(int owner, int floor);
        /** Must acquire lease before changing world/cabin presentation. */
        boolean reviveAtDock(int incoming, int floor);
    }

    public enum Result { READY, OWNER_BUSY, OWNER_LEASE_STILL_HELD, REVIVAL_WAIT, LEASE_CHANGED }

    public static Result prepare(int incoming, int floor, boolean retired, Port port) {
        if (incoming < 0 || floor < 0) throw new IllegalArgumentException("invalid cabin/floor");
        int owner = port.dockOwner(floor);
        if (owner >= 0 && owner != incoming) {
            if (!port.retireIfSafe(owner, floor)) return Result.OWNER_BUSY;
            int after = port.dockOwner(floor);
            if (after >= 0 && after != incoming) return Result.OWNER_LEASE_STILL_HELD;
        }
        if (retired && !port.reviveAtDock(incoming, floor)) return Result.REVIVAL_WAIT;
        int current = port.dockOwner(floor);
        if (current >= 0 && current != incoming) return Result.LEASE_CHANGED;
        return Result.READY;
    }
}
