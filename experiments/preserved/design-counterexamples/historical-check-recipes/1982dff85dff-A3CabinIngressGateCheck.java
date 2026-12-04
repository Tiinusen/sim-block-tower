package com.simblocktower.a3;

/** Independent no-NeoForge executable check of the EXACT v63 gate. */
public final class A3CabinIngressGateCheck {
    public static void main(String[] args) {
        int checks=0;
        // F3 world positions directly from v62's Q149 failing raw JSONL:
        // continuing rider ticket #2 at Z29.459, entrant ticket #6 at
        // Z30.126. Even before the entrant crosses the door, ticket #2's
        // bounding box still obstructs the safe physical ingress aisle.
        double frontBlockZ=29.0;
        double blockedMaxZ=29.459+.3;
        if(A3CabinIngressGate.realBodyBehindPlane(blockedMaxZ,frontBlockZ))
            throw new AssertionError("v62 blocker wrongly accepted");
        checks++;
        // A real self-moved resident centered on Z28.500 has maxZ28.800.
        if(!A3CabinIngressGate.realBodyBehindPlane(28.5+.3,frontBlockZ))
            throw new AssertionError("v63 clear rear resident wrongly refused");
        checks++;
        if(A3CabinIngressGate.realBodyBehindPlane(Double.NaN,frontBlockZ))
            throw new AssertionError("NaN AABB wrongly accepted");
        checks++;
        if(A3CabinIngressGate.realBodyBehindPlane(Double.POSITIVE_INFINITY,frontBlockZ))
            throw new AssertionError("infinite AABB wrongly accepted");
        checks++;
        // Same rule must be independent of world origin, and frame-local.
        for(int floor=0;floor<30;floor++) {
            double block=29+floor*5;
            if(A3CabinIngressGate.realBodyBehindPlane(block+.459+.3,block))
                throw new AssertionError("relative blocker was cleared at F"+floor);
            checks++;
            if(!A3CabinIngressGate.realBodyBehindPlane(block-.5+.3,block))
                throw new AssertionError("relative rear resident was denied at F"+floor);
            checks++;
        }
        System.out.println("PASS_A3_V63_REAL_INGRESS_AABB_GATE checks="+checks);
    }
}
