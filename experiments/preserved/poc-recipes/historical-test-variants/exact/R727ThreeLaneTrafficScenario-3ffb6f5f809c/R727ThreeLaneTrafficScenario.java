import com.simblocktower.core.*;
import com.simblocktower.core.RoomTemplate.Kind;
import java.util.*;

/** Step-by-step collision simulation for three ACTIVE cabins at the same
 * time: A up, B down, C exits dock into DOWN and later docks again. The
 * reservations must yield without the motor treating a wait as damage.
 */
public final class R727ThreeLaneTrafficScenario {
    static long checks;
    static void yes(boolean good,String reason){checks++;if(!good)throw new AssertionError(reason);}
    static void run(Kind kind){
        var traffic=new ThreeLaneLiftTraffic.Registry(kind,List.of(-5,0,5,10,15));
        UUID a=UUID.randomUUID(),b=UUID.randomUUID(),c=UUID.randomUUID(),d=UUID.randomUUID();
        yes(traffic.registerExisting(a,new ThreeLaneLiftTraffic.Pose(-5,0)),"up car");
        yes(traffic.registerExisting(b,new ThreeLaneLiftTraffic.Pose(15,4)),"down car");
        yes(traffic.registerExisting(c,new ThreeLaneLiftTraffic.Pose(5,8)),"car at dock");
        yes(traffic.purchaseDormant(d),"extra purchased car is dormant");
        boolean exitReserved=false,exitFinished=false,dockingStarted=false,docked=false;
        int upSteps=0,downSteps=0,thirdSteps=0,waitSteps=0;
        for(int tick=0;tick<4000;tick++){
            var locations=traffic.active();
            var pc=locations.get(c);
            if(!exitReserved){
                if(traffic.departing(c,true)&&traffic.beginCrossing(c,4))exitReserved=true;
                else traffic.departing(c,false);
            }
            if(exitReserved&&!exitFinished){
                if(pc.zOffset()>4){
                    if(traffic.step(c,new ThreeLaneLiftTraffic.Pose(pc.deckY(),pc.zOffset()-1)))thirdSteps++;
                    else waitSteps++;
                }else{
                    yes(traffic.finishCrossing(c),"dock departure lock ends at DOWN lane");
                    exitFinished=true;
                }
            }else if(exitFinished&&!dockingStarted){
                if(pc.deckY()>-5){
                    if(pc.deckY()==0)traffic.reserveArrival(c,-5);
                    if(traffic.step(c,new ThreeLaneLiftTraffic.Pose(pc.deckY()-1,4)))thirdSteps++;
                    else waitSteps++;
                }else{
                    if(traffic.reserveArrival(c,-5)&&traffic.beginCrossing(c,8))dockingStarted=true;
                    else waitSteps++;
                }
            }else if(dockingStarted&&!docked){
                if(pc.zOffset()<8){
                    if(traffic.step(c,new ThreeLaneLiftTraffic.Pose(pc.deckY(),pc.zOffset()+1)))thirdSteps++;
                    else waitSteps++;
                }else{
                    yes(traffic.finishCrossing(c),"C returns to docking position");
                    docked=true;
                }
            }
            var pa=traffic.active().get(a);
            if(pa.deckY()<15){
                if(traffic.step(a,new ThreeLaneLiftTraffic.Pose(pa.deckY()+1,0)))upSteps++;
                else waitSteps++;
            }
            var pb=traffic.active().get(b);
            if(pb.deckY()>0){
                if(traffic.step(b,new ThreeLaneLiftTraffic.Pose(pb.deckY()-1,4)))downSteps++;
                else waitSteps++;
            }
            if(traffic.active().get(a).deckY()==15&&traffic.active().get(b).deckY()==0&&docked)break;
        }
        yes(upSteps==20,"UP car completed twenty genuine block steps");
        yes(downSteps==15,"DOWN car completed fifteen genuine block steps while C owns lower dock");
        yes(thirdSteps==18,"dock departure / ten down steps / return total correct");
        yes(docked,"docking car did not deadlock in shared corridor");
        yes(traffic.checkStep(b,new ThreeLaneLiftTraffic.Pose(-1,4))==ThreeLaneLiftTraffic.Result.WAIT,
            "follower waits while lower dock remains occupied");
        yes(!traffic.canMaterialize(d,new ThreeLaneLiftTraffic.Pose(-5,8)),
            "dormant cab cannot spawn on occupied dock");
        yes(traffic.total()==4,"registry still owns all four cabin IDs");
        yes(traffic.retire(c,true,true),"idle lower dock retires after passengers exit");
        for(int y=0;y>-5;y--)yes(traffic.step(b,new ThreeLaneLiftTraffic.Pose(y-1,4)),"waiting follower completes after dock clears");
    }
    public static void main(String[] args){
        for(Kind k:List.of(Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_EXPRESS))run(k);
        System.out.println("PASS "+checks+" R7.27 three simultaneous lanes, dock exit priority, yielding, 1-block movement");
    }
}
