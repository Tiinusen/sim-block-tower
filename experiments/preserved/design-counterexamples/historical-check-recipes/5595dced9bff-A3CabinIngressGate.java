package com.simblocktower.a3;

/**
 * Small deterministic safety rule for the physical cabin's inner door aisle.
 * All coordinates are WORLD Z, not logical seat slots.
 *
 * The 0.35 block margin behind the front deck cell center is not a waiver
 * of Entity.move collisions. It is an additional conservative gate: if any
 * continuing passenger's true bounding box reaches this plane, do not
 * permit the next boarding window to start.
 *
 * This class is deliberately free of Minecraft API types so the SAME rule
 * used by the test harness can be checked locally before a runtime test.
 */
final class A3CabinIngressGate {
    private static final double FRONT_CENTER_REAR_MARGIN = .35;
    private A3CabinIngressGate() {}

    static double safePlane(double frontStripBlockWorldZ) {
        return frontStripBlockWorldZ + .5 - FRONT_CENTER_REAR_MARGIN;
    }

    static boolean realBodyBehindPlane(double actualAabbMaxZ, double frontStripBlockWorldZ) {
        return Double.isFinite(actualAabbMaxZ) &&
            actualAabbMaxZ <= safePlane(frontStripBlockWorldZ);
    }
}
