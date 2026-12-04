import com.simblocktower.core.*;
import java.util.*;

public final class LiftPassengerQueueTest {
    static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    public static void main(String[] args){
        LiftPassengerQueue q=new LiftPassengerQueue(0,6,2,5);
        UUID a=UUID.randomUUID(),b=UUID.randomUUID(),c=UUID.randomUUID();
        q.enqueue(a,0,3);q.enqueue(b,0,5);q.enqueue(c,0,2);
        check(q.waitingAt(0).size()==3,"three real FIFO travellers");
        check(q.indexInQueue(c)==2,"last person starts last");
        check(!q.confirmBoarding(c,0,true,true),"no cutting");
        check(!q.confirmBoarding(a,0,false,true),"no phantom entry");
        check(q.confirmBoarding(a,0,true,true),"head may board");
        check(q.indexInQueue(b)==0&&q.indexInQueue(c)==1,"line advances visually");
        check(q.confirmBoarding(b,0,true,true),"second boards");
        check(!q.confirmBoarding(c,0,true,true),"capacity 2 enforced");
        check(q.requestedStops().equals(new TreeSet<>(List.of(0,3,5))),"different destinations give separate stops");
        check(!q.confirmExit(a,3,false,true),"must actually exit");
        check(!q.confirmExit(a,2,true,true),"wrong floor cannot finish");
        check(!q.confirmExit(a,3,true,false),"closed doors cannot finish");
        check(q.confirmExit(a,3,true,true),"physical exit acknowledged");
        check(q.ticket(a).orElseThrow().status()==LiftPassengerQueue.Status.ARRIVED,"arrived only on physical exit");
        check(q.confirmBoarding(c,0,true,true),"released capacity allows remaining head");
        check(q.requestedStops().contains(2)&&q.requestedStops().contains(5),"other passenger requests preserved");
        check(q.nextStop(0).getAsInt()==2,"SCAN starts nearest");
        check(q.nextStop(2).getAsInt()==2,"stop at current floor");
        check(q.confirmExit(c,2,true,true),"last rider at floor 2 exits");
        check(q.nextStop(2).getAsInt()==5,"continues upwards");
        UUID d=UUID.randomUUID(),e=UUID.randomUUID();
        q.enqueue(d,1,6);q.enqueue(e,1,4);
        check(q.cancelWaiting(d),"right-click cancel anywhere");
        check(q.indexInQueue(e)==0,"cancelled traveller removed from line");
        check(!q.cancelWaiting(d),"cancel is idempotent");
        check(!q.confirmBoarding(e,1,true,false),"closed door admission rejected");
        List<LiftQueueLayout.Point> line=LiftQueueLayout.slots(12,9,15,63,15);
        check(line.size()==4&&line.get(0).x()==12&&line.get(1).x()==13,"physical straight line from door");
        check(line.stream().allMatch(p->p.z()==15&&p.floorY()==63),"only second corridor row");
        check(LiftQueueLayout.slots(14,9,15,63,15).get(1).x()==13,"line runs to available side");
        int[] expected={12,13,14,15,14,13,12,13,14,15};
        for(int i=0;i<expected.length;i++)check(LiftQueueLayout.foldedSlot(line,i).x()==expected[i],"folded queue slot "+i);
        check(LiftQueueLayout.foldedSlot(List.of(line.getFirst()),1000000).equals(line.getFirst()),"single physical cell supports all logical positions");
        check(LiftQueueLayout.foldedSlot(line,Integer.MAX_VALUE).x()==13,"no overflow at integer limit");
        var huge=LiftStressDistribution.plan(List.of(new LiftStressDistribution.Origin(a,0,List.of(1),Integer.MAX_VALUE),new LiftStressDistribution.Origin(b,0,List.of(1),Integer.MAX_VALUE)),777,new Random(739));
        check(huge.size()==777,"uncapped stress distribution, long accumulated weights");
        System.out.println("PASS lift visible queue, cancellation, FIFO, capacity, multi-stop, observed exit");
    }
}
