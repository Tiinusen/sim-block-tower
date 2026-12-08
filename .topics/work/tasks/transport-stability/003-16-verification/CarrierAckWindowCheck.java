package com.simblocktower.foundation;

import com.simblocktower.foundation.lift.CarrierAckWindow;
import static com.simblocktower.foundation.lift.CarrierAckWindow.*;
import java.util.UUID;

/** Deterministic protocol controls. No Minecraft physics, input or tick evidence. */
public final class CarrierAckWindowCheck {
    private static int count;
    private static void check(boolean pass,String what){if(!pass)throw new AssertionError(what);System.out.println("PASS "+(++count)+" "+what);}
    private static Pose pose(boolean armed,double y){return new Pose(armed,0,y,0);}
    public static void main(String[] args){
        var session=new UUID(1,2);var f=new Frame(session,7,1,pose(true,10));var c=new Client();
        check(c.next(pose(true,10))==Retry.NONE,"no active frame");
        check(c.install(f),"first frame");
        check(c.initial(pose(false,10))==Retry.MOVE,"initial gravity correction");
        check(c.next(pose(true,9.5))==Retry.MOVE,"bounded collision retry before match");
        check(c.next(pose(true,8))==Retry.NONE,"large move denied");
        c.observed(pose(true,10));
        check(c.next(pose(true,10))==Retry.OBSERVE,"repeat actual observation after match");
        check(!dualMatch(f,pose(true,10.06),pose(true,10)),"historical server disagreement cannot authorize");
        check(dualMatch(f,pose(true,10.02),pose(true,10)),"later simultaneous current pose match");
        check(!dualMatch(f,pose(true,10),pose(true,10.23)),"client tolerance retained");
        check(!dualMatch(f,pose(false,10),pose(true,10)),"server gravity required");
        check(!dualMatch(f,pose(true,10),pose(false,10)),"client gravity required");
        check(!dualMatch(f,pose(true,Double.NaN),pose(true,10)),"nonfinite server sample denied");
        check(!boundedMove(f,pose(true,Double.POSITIVE_INFINITY)),"nonfinite movement denied");
        check(c.next(pose(true,10.8))==Retry.NONE,"after local match never move backwards");
        check(c.install(f)&&c.initial(pose(true,10.8))==Retry.NONE,"same frame retransmit cannot rearm movement");
        check(c.next(pose(true,10))==Retry.OBSERVE,"exact retransmit can refresh actual ACK");
        check(!c.install(new Frame(session,7,1,pose(true,11))),"conflicting same sequence rejected");
        check(!c.install(new Frame(session,8,2,pose(true,11))),"different ticket rejected");
        check(!c.install(new Frame(new UUID(2,3),7,2,pose(true,11))),"different session rejected");
        var next=new Frame(session,7,2,pose(true,12));
        check(c.install(next)&&c.initial(pose(true,10))==Retry.NONE,"newer frame supersedes even outside movement bound");
        check(!c.install(f)&&c.current().equals(next),"late older frame rejected");
        check(c.next(pose(true,11.5))==Retry.MOVE,"retry newer bounded pose");
        for(int i=1;i<CLIENT_RETRIES;i++)c.next(pose(true,12));
        check(c.next(pose(true,12))==Retry.NONE,"finite retry budget");
        var landing=new Frame(session,7,3,pose(false,12));
        check(c.install(landing)&&c.initial(pose(true,12))==Retry.MOVE,"unarmed first receipt allows gravity transition");
        check(c.next(pose(true,12))==Retry.NONE,"unarmed retries never move");
        check(c.next(pose(false,12))==Retry.OBSERVE,"unarmed actual observation");
        check(c.install(landing)&&c.initial(pose(false,12.5))==Retry.NONE,"duplicate landing cannot pull body back");
        c.clear();check(c.current()==null&&c.next(pose(false,12))==Retry.NONE,"release clears retries");
        try{new Frame(session,0,1,pose(true,10));throw new AssertionError();}catch(IllegalArgumentException expected){check(true,"invalid ticket rejected");}
        try{new Frame(session,1,1,pose(true,Double.NaN));throw new AssertionError();}catch(IllegalArgumentException expected){check(true,"invalid frame pose rejected");}
        System.out.println("PASS CarrierAckWindowCheck "+count);
    }
}
