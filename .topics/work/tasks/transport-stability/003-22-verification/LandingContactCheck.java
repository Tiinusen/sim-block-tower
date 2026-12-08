package com.simblocktower.foundation;

import com.simblocktower.foundation.lift.CarrierAckWindow;
import static com.simblocktower.foundation.lift.CarrierAckWindow.*;
import java.util.UUID;

/** Deterministic receipt controls; actual Minecraft collision is not simulated here. */
public final class LandingContactCheck {
    private static int checks;
    private static void ok(boolean pass,String what){if(!pass)throw new AssertionError(what);System.out.println("PASS "+(++checks)+" "+what);}
    public static void main(String[] args){
        var id=new UUID(1,2);var pose=new Pose(false,41.5,75,16.5);
        var walk=new Frame(id,3,1,pose);var landing=new Frame(id,3,2,pose,true);
        ok(dualMatch(walk,pose,pose)&&!landingMatch(walk,pose,pose,true,true),"ordinary unarmed receipt is not a terminal contact receipt");
        ok(dualMatch(landing,pose,pose)&&!landingMatch(landing,pose,pose,true,false),"matching position and server contact alone cannot complete landing");
        ok(!landingMatch(landing,pose,pose,false,true),"matching client contact alone cannot complete landing");
        ok(!landingMatch(landing,pose,pose,false,false),"no inferred physical contact");
        ok(landingMatch(landing,pose,pose,true,true),"both exact contacts on same frame");
        var armed=new Pose(true,41.5,75,16.5);ok(!landingMatch(landing,armed,pose,true,true)&&!landingMatch(landing,pose,armed,true,true),"either armed body denies landing");
        try{new Frame(id,3,2,armed,true);throw new AssertionError();}catch(IllegalArgumentException ex){ok(true,"armed terminal frame forbidden");}
        var near=new Pose(false,41.54,75,16.5);ok(landingMatch(landing,near,near,true,true),"bounded .05 horizontal tolerance remains");
        var oldTolerance=new Pose(false,41.65,75,16.5);ok(clientMatches(walk,oldTolerance)&&!clientMatches(landing,oldTolerance)&&!landingMatch(landing,pose,oldTolerance,true,true),"ordinary .22 client tolerance retained, terminal contact tightened to .05");
        var offDeck=new Pose(false,41.5,75.01,16.5);ok(!clientMatches(landing,offDeck)&&!landingMatch(landing,offDeck,pose,true,true),"same feet plane independently required");
        ok(!landingMatch(landing,pose,new Pose(false,41.5,Double.NaN,16.5),true,true),"nonfinite contact denied");
        var c=new Client();ok(c.install(walk)&&c.initial(pose)==Retry.OBSERVE,"ordinary current pose observation");
        c.observed(pose);ok(c.install(landing)&&c.initial(pose)==Retry.OBSERVE,"new terminal frame remains observable at same position without unnecessary horizontal movement");
        for(int i=0;i<CLIENT_RETRIES;i++)ok(c.next(pose)==Retry.OBSERVE,"bounded repeat current contact sample "+i);
        ok(c.next(pose)==Retry.NONE,"terminal retry budget finite");
        ok(c.install(landing)&&c.initial(pose)==Retry.OBSERVE,"exact retransmission requests another actual observation");
        ok(!c.install(new Frame(id,3,2,pose,false)),"same sequence cannot downgrade contact requirement");
        ok(!c.install(walk),"older noncontact frame rejected");
        ok(!c.install(new Frame(new UUID(2,3),3,3,pose,true))&&!c.install(new Frame(id,4,3,pose,true)),"foreign session or ticket cannot replace landing frame");
        c.observed(pose);ok(c.next(oldTolerance)==Retry.NONE,"already observed terminal position cannot pull player back");
        var later=new Frame(id,3,3,new Pose(false,41.5,75,16.625),true);ok(c.install(later)&&c.initial(pose)==Retry.MOVE,"new bounded exact terminal pose may be observed through actual collision move");
        c.clear();ok(c.install(new Frame(new UUID(2,3),4,1,pose,true)),"release permits a distinct future session");
        System.out.println("LANDING_CONTACT_CHECKS="+checks+"; NATIVE_NOT_RUN");
    }
}
