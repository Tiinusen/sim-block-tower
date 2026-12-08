package com.simblocktower.foundation.lift;

import java.util.Objects;
import java.util.UUID;

/** Finite disposable carrier observation protocol, not position authority.
 * The server must see both current actual poses in the SAME frame's ACK; a
 * previously matching client observation is never cached as positive authority. */
public final class CarrierAckWindow {
    private CarrierAckWindow(){}
    public static final int CLIENT_RETRIES=8;
    private static final double CLIENT_TOLERANCE=.22,SERVER_TOLERANCE=.05,MAX_DELTA=1.25;
    public record Pose(boolean armed,double x,double y,double z){}
    public record Frame(UUID session,long ticket,long sequence,Pose pose,boolean landing){
        public Frame(UUID session,long ticket,long sequence,Pose pose){this(session,ticket,sequence,pose,false);}
        public Frame{Objects.requireNonNull(session);Objects.requireNonNull(pose);if(ticket<1||sequence<1||!finite(pose)||landing&&pose.armed())throw new IllegalArgumentException("carrier observation frame");}
    }
    public enum Retry { NONE, OBSERVE, MOVE }
    private static boolean finite(Pose p){return Double.isFinite(p.x())&&Double.isFinite(p.y())&&Double.isFinite(p.z());}
    private static boolean near(Pose a,Pose b,double tolerance){
        if(!finite(a)||!finite(b))return false;
        double dx=a.x()-b.x(),dy=a.y()-b.y(),dz=a.z()-b.z();return dx*dx+dy*dy+dz*dz<=tolerance*tolerance;
    }
    public static boolean clientMatches(Frame frame,Pose sample){return frame.pose().armed()==sample.armed()&&near(frame.pose(),sample,frame.landing()?SERVER_TOLERANCE:CLIENT_TOLERANCE)&&(!frame.landing()||Math.abs(frame.pose().y()-sample.y())<=.001);}
    public static boolean serverMatches(Frame frame,Pose sample){return frame.pose().armed()==sample.armed()&&near(frame.pose(),sample,SERVER_TOLERANCE);}
    public static boolean dualMatch(Frame frame,Pose server,Pose client){return serverMatches(frame,server)&&clientMatches(frame,client);}
    /** A terminal landing is a different observation from an ordinary unarmed
     * walking frame. Both actual contacts must be sampled for this same frame.
     * Server-side registered support/clearance and the Fleet EXIT remain separate. */
    public static boolean landingMatch(Frame frame,Pose server,Pose client,boolean serverContact,boolean clientContact){
        return frame.landing()&&serverContact&&clientContact&&serverMatches(frame,server)&&clientMatches(frame,client)
            &&Math.abs(server.y()-frame.pose().y())<=.001&&Math.abs(client.y()-frame.pose().y())<=.001;
    }
    public static boolean boundedMove(Frame frame,Pose sample){return near(frame.pose(),sample,MAX_DELTA);}
    /** Do not start a knowingly partial horizontal armed translation into a
     * stale/blocked client sweep. A source already intersected by the newly
     * shifted cabin wall, vertical movement, and ordinary guided walking retain
     * their existing collision-resolution path. This is a WAIT only, never a
     * positive pose, clearance or movement receipt. */
    public static boolean waitForHorizontalClearance(Frame frame,Pose actual,boolean sourceClear,boolean sweptClear){
        var target=frame.pose();return sourceClear&&!sweptClear&&actual.armed()&&target.armed()&&boundedMove(frame,actual)&&Math.abs(actual.y()-target.y())<=.001&&Math.hypot(actual.x()-target.x(),actual.z()-target.z())>.05;
    }
    /** Only the client uses this retry window. Exact same frame can repeat a
     * current observation even after the client has matched; never move back to
     * an older frame after that local match, or after a newer frame supersedes it. */
    public static final class Client {
        private Frame frame;private int remaining;private boolean matched;
        public Frame current(){return frame;}
        public void clear(){frame=null;remaining=0;matched=false;}
        public boolean install(Frame next){
            Objects.requireNonNull(next);
            if(frame!=null&&(!frame.session().equals(next.session())||frame.ticket()!=next.ticket()||next.sequence()<frame.sequence()||next.sequence()==frame.sequence()&&!next.equals(frame)))return false;
            if(next.equals(frame)){remaining=CLIENT_RETRIES;return true;}
            frame=next;remaining=CLIENT_RETRIES;matched=false;return true;
        }
        public Retry initial(Pose actual){
            if(frame==null)return Retry.NONE;
            if(clientMatches(frame,actual)){matched=true;return Retry.OBSERVE;}
            return !matched&&boundedMove(frame,actual)?Retry.MOVE:Retry.NONE;
        }
        public void observed(Pose actual){if(frame!=null&&clientMatches(frame,actual))matched=true;}
        public Retry next(Pose actual){
            if(frame==null||remaining<=0)return Retry.NONE;remaining--;
            if(clientMatches(frame,actual)){matched=true;return Retry.OBSERVE;}
            if(!matched&&frame.pose().armed()&&boundedMove(frame,actual))return Retry.MOVE;
            return Retry.NONE;
        }
    }
}
