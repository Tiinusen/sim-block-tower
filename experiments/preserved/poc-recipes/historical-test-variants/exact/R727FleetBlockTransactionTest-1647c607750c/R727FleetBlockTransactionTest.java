import com.simblocktower.core.*;
import com.simblocktower.core.RoomTemplate.Kind;
import java.util.*;

/** Real per-cell material exchange, registered rider moves and rollback. */
public final class R727FleetBlockTransactionTest {
    static int checks;
    static void check(boolean pass,String why){checks++;if(!pass)throw new AssertionError(why);}
    static final class World implements FleetBlockTransaction.World {
        Map<FleetBlockTransaction.Pos,FleetBlockTransaction.Material> blocks=new HashMap<>();
        Map<UUID,FleetBlockTransaction.Point> people=new HashMap<>();
        int failOnWrite=-1,writes=0;
        boolean foreignOccupant;
        public FleetBlockTransaction.Material read(FleetBlockTransaction.Pos pos){
            return blocks.getOrDefault(pos,FleetBlockTransaction.Material.AIR);
        }
        public boolean safe(FleetBlockTransaction.Pos pos){return true;}
        public void write(FleetBlockTransaction.Pos pos,FleetBlockTransaction.Material m){
            if(++writes==failOnWrite){failOnWrite=-1;throw new IllegalStateException("simulated setBlock exception");}
            if(m==FleetBlockTransaction.Material.AIR)blocks.remove(pos);else blocks.put(pos,m);
        }
        public FleetBlockTransaction.Point person(UUID id){return people.get(id);}
        public boolean sweepClear(ThreeLaneLiftTraffic.Pose from,
            ThreeLaneLiftTraffic.Pose to,Set<UUID> riders){return !foreignOccupant;}
        public void position(UUID id,FleetBlockTransaction.Point pos){people.put(id,pos);}
    }
    static void run(Kind kind){
        LiftCabinProfile p=LiftCabinProfile.of(kind);
        World w=new World();
        ThreeLaneLiftTraffic.Pose start=new ThreeLaneLiftTraffic.Pose(0,4);
        var contents=FleetBlockTransaction.envelope(p,10,100,start);
        w.blocks.putAll(contents);
        UUID person=UUID.randomUUID();
        w.people.put(person,new FleetBlockTransaction.Point(10.5,1.0,105.5));
        var next=new ThreeLaneLiftTraffic.Pose(-1,4);
        var result=FleetBlockTransaction.move(w,p,10,100,start,next,Set.of(person));
        check(result.moved(),"valid down step moves all block materials and rider");
        check(w.blocks.equals(FleetBlockTransaction.envelope(p,10,100,next)),"entire moving envelope exact after step");
        check(w.people.get(person).y()==0,"person follows exactly one block downward");
        // An unknown block must stop the transaction with no cell changed.
        var further=new ThreeLaneLiftTraffic.Pose(-2,4);
        var unknown=new FleetBlockTransaction.Pos(10,-2,104);
        w.blocks.put(unknown,FleetBlockTransaction.Material.FOREIGN);
        var snapshot=new HashMap<>(w.blocks);
        result=FleetBlockTransaction.move(w,p,10,100,next,further,Set.of(person));
        check(!result.moved()&&w.blocks.equals(snapshot),"foreign block cannot be overwritten");
        w.blocks.remove(unknown);
        snapshot=new HashMap<>(w.blocks);
        w.failOnWrite=w.writes+7;
        result=FleetBlockTransaction.move(w,p,10,100,next,further,Set.of(person));
        check(!result.moved(),"simulated Java block update failure is observable");
        check(w.blocks.equals(snapshot),"all partially replaced materials were rolled back");
        check(w.people.get(person).y()==0,"registered rider did not move on failed step");
        check(!FleetBlockTransaction.move(w,p,10,100,next,new ThreeLaneLiftTraffic.Pose(-5,4),Set.of()).moved(),
            "no four-block teleport");
        w.foreignOccupant=true;
        check(!FleetBlockTransaction.move(w,p,10,100,next,further,Set.of(person)).moved(),
            "unregistered person must prevent cabin movement");
        w.foreignOccupant=false;
        // No one may be taken aboard from the hallway by a block step.
        w.people.put(person,new FleetBlockTransaction.Point(99,0,99));
        check(!FleetBlockTransaction.move(w,p,10,100,next,further,Set.of(person)).moved(),
            "rider must physically board before being carried");
    }
    public static void main(String[] args){
        for(Kind kind:List.of(Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_EXPRESS))run(kind);
        System.out.println("PASS "+checks+" R7.27 atomic moving metal/glass cabin and rider transaction");
    }
}
