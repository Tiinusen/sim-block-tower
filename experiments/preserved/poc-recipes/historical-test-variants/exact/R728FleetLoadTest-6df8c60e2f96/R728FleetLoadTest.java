import com.simblocktower.core.*;
import com.simblocktower.core.RoomTemplate.Kind;
import java.util.*;

/** Eight owned cars, randomized OD pairs, finite demand, randomized tick order.
 * Reservation before boarding is intentionally conservative: overlapping
 * swept route intervals cannot both become loaded. Different intervals run
 * concurrently. This is not a claim of optimal throughput or legacy recovery. */
public final class R728FleetLoadTest {
    static long checks;static int maxConcurrent;static int worstTicks;
    static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    static ThreeLaneLiftTraffic.Pose p(int y,int z){return new ThreeLaneLiftTraffic.Pose(y,z);}
    static void run(Kind kind,int seed,boolean sparse){
        Random rng=new Random(seed);
        List<Integer> decks=sparse?List.of(-5,0,75,150,225,300,375,450):List.of(0,5,10,15,20,25,30,35);
        var registry=sparse?ThreeLaneLiftTraffic.Registry.forShaft(kind,0,List.of(-1,0,15,30,45,60,75,90))
            :new ThreeLaneLiftTraffic.Registry(kind,decks);
        var dispatch=new FleetTripAdmission(registry);
        List<FleetTripAdmission.Trip> trips=new ArrayList<>();
        for(int i=0;i<8;i++){
            int g=rng.nextInt(7);if(g>=i)g++;
            UUID id=new UUID(0,i+1);
            ok(registry.purchaseDormant(id),"owns eight cars");
            ok(dispatch.request(id,decks.get(i),decks.get(g)),"queued real differing endpoints");
            trips.add(new FleetTripAdmission.Trip(id,decks.get(i),decks.get(g)));
        }
        Set<UUID> complete=new HashSet<>();
        for(int tick=0;tick<(sparse?6000:3000);tick++){
            Optional<FleetTripAdmission.Trip> grant;
            while((grant=dispatch.admitNext()).isPresent()){
                ok(dispatch.materialize(grant.get().car()),"granted empty car materializes at origin");
            }
            maxConcurrent=Math.max(maxConcurrent,registry.active().size());
            Collections.shuffle(trips,rng);
            for(var t:trips){
                UUID id=t.car();var phase=dispatch.phase(id);if(phase==null)continue;
                var at=registry.active().get(id);int y=at.deckY(),z=at.zOffset(),lane=t.to()>t.from()?0:4;
                switch(phase){
                    case RESERVED -> throw new AssertionError("grant not materialized in test");
                    case STAGED -> dispatch.depart(id);
                    case OUTBOUND -> {
                        if(z==lane)ok(dispatch.finishTransfer(id),"outbound ends at travel lane");
                        else dispatch.step(id,p(y,z-1));
                    }
                    case TRAVEL -> {
                        if(y==t.to())dispatch.dock(id);
                        else dispatch.step(id,p(y+Integer.signum(t.to()-y),z));
                    }
                    case INBOUND -> {
                        if(z==ThreeLaneLiftTraffic.DOCK_Z)ok(dispatch.finishTransfer(id),"inbound ends at dock");
                        else dispatch.step(id,p(y,z+1));
                    }
                    case ARRIVED -> {
                        ok(y==t.to()&&z==ThreeLaneLiftTraffic.DOCK_Z,"destination is physically reached");
                        ok(!dispatch.retire(id,false,true),"passenger present prohibits despawn");
                        ok(dispatch.retire(id,true,true),"test confirms disembark and closed doors");
                        complete.add(id);
                    }
                }
            }
            var poses=new ArrayList<>(registry.active().values());
            for(int i=0;i<poses.size();i++)for(int j=i+1;j<poses.size();j++)
                ok(!registry.overlaps(poses.get(i),poses.get(j)),"no overlapping hulls at any tick");
            if(complete.size()==8){
                ok(registry.dormant().size()==8&&dispatch.reservedCount()==0&&dispatch.waitingCount()==0,"no lost IDs or leaked reservations");
                worstTicks=Math.max(worstTicks,tick);return;
            }
        }
        throw new AssertionError("finite fleet batch stalled: "+kind+" seed="+seed+" completed="+complete.size());
    }
    static void lifecycle(){
        var r=new ThreeLaneLiftTraffic.Registry(Kind.ELEVATOR_STANDARD,List.of(0,5,10,15));
        var d=new FleetTripAdmission(r);UUID a=UUID.randomUUID(),b=UUID.randomUUID(),c=UUID.randomUUID();
        for(UUID id:List.of(a,b,c))ok(r.purchaseDormant(id),"registered");
        ok(d.request(a,0,5)&&d.request(b,5,10)&&d.request(c,10,15),"three requests");
        ok(d.admitNext().orElseThrow().car().equals(a),"first FIFO permit");
        ok(d.admitNext().isEmpty(),"younger conflict cannot starve older waiting permit");
        ok(d.cancelUnmaterialized(a),"unmaterialized reservation released");
        ok(d.admitNext().orElseThrow().car().equals(b),"second gains permit");
        ok(d.materialize(b)&&!d.cancelUnmaterialized(b),"cannot cancel owned physical blocks with logical cancellation");
        ok(!d.retire(b,false,true),"cannot release occupied staged car");
        ok(d.retire(b,true,true),"empty staged retirement releases permit");
        ok(d.admitNext().orElseThrow().car().equals(c),"third progresses");
    }
    public static void main(String[] args){
        lifecycle();
        for(Kind kind:List.of(Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_EXPRESS))
            for(int seed=0;seed<100;seed++)run(kind,seed,false);
        for(int seed=0;seed<10;seed++)run(Kind.ELEVATOR_EXPRESS,seed,true);
        ok(maxConcurrent>=2,"not a single-car-only scheduler");
        System.out.println("PASS "+checks+" R7.28: 310 seeded eight-car batches, 2480 completed trips (80 real sparse Express routes); max concurrent="+maxConcurrent+", worst ticks="+worstTicks);
    }
}
