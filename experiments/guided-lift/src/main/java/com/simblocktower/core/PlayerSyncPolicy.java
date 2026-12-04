package com.simblocktower.core;

/** Pure protocol validator. A client packet is only an observation and can
 * never authorize a ticket or override the server's collision/health/UUID.
 * The caller ALSO enforces the authenticated ServerPlayer UUID.
 */
public final class PlayerSyncPolicy {
    private PlayerSyncPolicy(){}
    public static final double POSITION_TOLERANCE=0.22;
    public static boolean accepts(long activeTicket,long pendingSeq,long acknowledgedSeq,
                                  double expectedX,double expectedY,double expectedZ,
                                  long packetTicket,long packetSeq,
                                  double observedX,double observedY,double observedZ){
        if(activeTicket<0||packetTicket!=activeTicket||pendingSeq<=0||
            packetSeq!=pendingSeq||acknowledgedSeq>=pendingSeq)return false;
        if(!Double.isFinite(observedX)||!Double.isFinite(observedY)||!Double.isFinite(observedZ)||
            !Double.isFinite(expectedX)||!Double.isFinite(expectedY)||!Double.isFinite(expectedZ))return false;
        double dx=expectedX-observedX,dy=expectedY-observedY,dz=expectedZ-observedZ;
        return dx*dx+dy*dy+dz*dz<=POSITION_TOLERANCE*POSITION_TOLERANCE;
    }
}
