package com.simblocktower.transportprobe;

/** Test-only deterministic control for the recovery probe's deadline policy.
 * No server tick, world, player, journal or fabricated physical evidence. */
public final class RecoveryDeadlineAudit {
    private static void expect(String actual,String expected){
        if(!java.util.Objects.equals(actual,expected))throw new AssertionError(actual+" != "+expected);
    }
    public static void main(String[] args){
        long s=TransportDeadline.SECOND, hard=60*s, stagnant=20*s;
        var d=new TransportDeadline();
        d.start(0);d.progress(0,"WAIT_RESTORED_CHUNKS");
        expect(d.expired(19*s,hard,stagnant),null);
        d.progress(19*s,"WAIT_RESTORED_CHUNKS");
        expect(d.expired(20*s,hard,stagnant),"NO_PROGRESS");
        d.start(0);d.progress(0,"WAIT_RESTORED_CHUNKS");
        d.progress(19*s,"WAIT_FRESH_PLAYER_ACK");
        expect(d.expired(20*s,hard,stagnant),null);
        expect(d.expired(39*s,hard,stagnant),"NO_PROGRESS");
        d.start(0);d.progress(0,"WAIT_RESTORED_CHUNKS");
        d.progress(19*s,"BODY_SUPPORT");d.progress(38*s,"WAIT_FRESH_PLAYER_ACK");
        d.progress(57*s,"ARMED_BOARD");
        expect(d.expired(59*s,hard,stagnant),null);
        expect(d.expired(60*s,hard,stagnant),"STEP_DEADLINE");
        System.out.println("RECOVERY_DEADLINE_PASS six controls; unchanged reason does not extend timeout");
    }
}
