import com.simblocktower.core.*;
import java.util.*;

public class GridLiftCabinTest {
    static void ok(boolean b,String s){if(!b)throw new AssertionError(s);}
    static class Port implements GridLiftCabin.WorldPort {
        GridLiftCabin.Pose p;boolean door;int steps;int downSteps;boolean obstruct;
        Port(int y){p=new GridLiftCabin.Pose(y,GridLiftCabin.DOCK_OFFSET);}
        public boolean doorwayClear(int f){return !obstruct;}
        public boolean doors(int f,boolean open){if(obstruct)return false;door=open;return true;}
        public boolean step(GridLiftCabin.Pose from,GridLiftCabin.Pose to,Set<UUID>riders){
            if(!from.equals(p)||obstruct)return false;
            ok(!door,"no movement while doors open");
            ok(Math.abs(from.y()-to.y())+Math.abs(from.zOffset()-to.zOffset())==1,"one BLOCK per step");
            ok(to.zOffset()>=0&&to.zOffset()<=GridLiftCabin.DOCK_OFFSET,"dock limits");
            p=to;steps++;if(to.y()<from.y())downSteps++;return true;
        }
    }
    public static void main(String[] a){
        LiftPassengerQueue q=new LiftPassengerQueue(0,3,2,5);
        GridLiftCabin car=new GridLiftCabin(64,0,3,0,q);Port p=new Port(64);
        UUID ada=UUID.randomUUID(),bob=UUID.randomUUID();
        q.enqueue(ada,0,2);q.enqueue(bob,0,1);
        for(int i=0;i<4;i++)car.tick(p);
        ok(car.state()==GridLiftCabin.State.BOARDING&&p.door,"door opens for waiting queue");
        ok(q.confirmBoarding(ada,0,true,p.door),"head boards");
        ok(q.confirmBoarding(bob,0,true,p.door),"second boards");
        boolean seenFirst=false,seenSecond=false;
        for(int i=0;i<750;i++){
            car.tick(p);
            if(car.state()==GridLiftCabin.State.BOARDING&&car.floor()==1&&!seenFirst){
                seenFirst=true;
                ok(q.confirmExit(bob,1,true,p.door),"first passenger alights");
            }
            if(car.state()==GridLiftCabin.State.BOARDING&&car.floor()==2&&!seenSecond){
                seenSecond=true;
                ok(q.confirmExit(ada,2,true,p.door),"second passenger alights");
            }
            if(seenFirst&&seenSecond)break;
        }
        ok(seenFirst&&seenSecond,"both different destination floors docked");
        ok(p.steps>=20,"actual vertical and horizontal block moves");
        ok(q.riding().isEmpty(),"no phantom remaining rider");
        UUID carol=UUID.randomUUID();q.enqueue(carol,2,0);
        for(int i=0;i<3;i++)car.tick(p);
        ok(car.state()==GridLiftCabin.State.BOARDING&&p.door,"second ride begins at current dock");
        ok(q.confirmBoarding(carol,2,true,p.door),"new passenger boards after previous departures");
        boolean arrivedDown=false;
        for(int i=0;i<1000;i++){
            car.tick(p);
            if(car.state()==GridLiftCabin.State.BOARDING&&car.floor()==0){
                ok(q.confirmExit(carol,0,true,p.door),"downward ride confirmed at actual dock");
                arrivedDown=true;break;
            }
        }
        ok(arrivedDown&&p.downSteps>=10,"downward travel moves floor block by block");
        LiftPassengerQueue q2=new LiftPassengerQueue(0,2,2,4);
        GridLiftCabin car2=new GridLiftCabin(64,0,2,0,q2);
        Port p2=new Port(64);q2.enqueue(UUID.randomUUID(),1,2);
        for(int i=0;i<15;i++)car2.tick(p2);
        p2.obstruct=true;
        for(int i=0;i<100;i++)car2.tick(p2);
        ok(car2.state()==GridLiftCabin.State.BLOCKED,"obstructed shaft fails closed");
        ok(car2.pose().equals(p2.p),"never advance controller if world refused step");
        LiftPassengerQueue fresh=new LiftPassengerQueue(0,3,2,4);
        GridLiftCabin restored=new GridLiftCabin(64,0,3,0,fresh);
        restored.restoreParkedFloor(2);
        ok(restored.floor()==2&&restored.docked(),"empty saved car can restore at valid parked floor");
        fresh.enqueue(UUID.randomUUID(),2,3);
        try{restored.restoreParkedFloor(1);throw new AssertionError("repositioned a queued parked car");}
        catch(IllegalStateException expected){}
        LiftPassengerQueue timed=new LiftPassengerQueue(0,1,2,4);
        GridLiftCabin stalled=new GridLiftCabin(64,0,1,0,timed);
        Port stalledWorld=new Port(64);
        UUID blockedHead=UUID.randomUUID();timed.enqueue(blockedHead,0,1);
        for(int i=0;i<900;i++)stalled.tick(stalledWorld);
        ok(timed.ticket(blockedHead).orElseThrow().status()==LiftPassengerQueue.Status.CANCELLED,
            "stalled boarding head must be released rather than trapping the lift");
        LiftPassengerQueue delayQueue=new LiftPassengerQueue(0,1,2,4);GridLiftCabin delayed=new GridLiftCabin(64,0,1,0,delayQueue);Port delayedWorld=new Port(64);
        delayed.setDepartureDelaySeconds(5);UUID traveler=UUID.randomUUID();delayQueue.enqueue(traveler,0,1);delayed.tick(delayedWorld);
        ok(delayQueue.confirmBoarding(traveler,0,true,delayedWorld.door),"delayed passenger boards");delayed.boardingActivity();
        for(int i=0;i<150;i++){delayed.tick(delayedWorld);ok(delayedWorld.door,"extra 5 seconds after baseline dwell");}
        for(int i=0;i<30;i++)delayed.tick(delayedWorld);ok(!delayedWorld.door,"door closes after configured extra delay");
        System.out.println("PASS 4x2 cabin, up/down block steps, restart, FIFO timeout, dock, riders, abort safety");
    }
}
