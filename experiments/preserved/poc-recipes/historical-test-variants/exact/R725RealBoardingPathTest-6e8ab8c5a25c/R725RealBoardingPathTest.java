import com.simblocktower.core.*;
import java.nio.file.*;
import java.util.*;

/** Physical path regression: NOT instant ticket-confirmBoarding. Models
 * the corridor + both 1-block-wide passenger lanes and a true doorway.
 * The motor can depart with two villagers while a player waits for the
 * second trip. The actual Minecraft adapter uses the same route helper.
 */
public final class R725RealBoardingPathTest {
    static long checks;
    static void ok(boolean yes,String why){checks++;if(!yes)throw new AssertionError(why);}
    static final class Actor {
        final UUID id=UUID.randomUUID();
        double x,z,y=1;
        int seat=-1;
        Actor(double x,double z){this.x=x;this.z=z;}
    }
    static final class World implements GridLiftCabin.WorldPort {
        final LiftPassengerQueue queue;
        final Map<UUID,Actor> people;
        boolean doors;
        int steps,openings,closed;
        World(LiftPassengerQueue q,Map<UUID,Actor> p){queue=q;people=p;}
        public boolean doorwayClear(int floor){
            for(Actor a:people.values()){
                if(!queue.ticket(a.id).map(t->t.status()==LiftPassengerQueue.Status.WAITING
                    ||t.status()==LiftPassengerQueue.Status.RIDING).orElse(false))continue;
                if(Math.abs(a.y-(1+floor*5))>.8)continue;
                // Models the real game's threshold: z 12.9..14.25 plus 0.3
                // of entity hitbox on either side.
                if(a.z+.3>12.9&&a.z-.3<14.25)return false;
            }
            return true;
        }
        public boolean doors(int f,boolean open){doors=open;if(open)openings++;else closed++;return true;}
        public boolean step(GridLiftCabin.Pose before,GridLiftCabin.Pose after,Set<UUID> riders){
            int dy=after.y()-before.y(),dz=after.zOffset()-before.zOffset();
            ok(Math.abs(dy)+Math.abs(dz)==1,"every cabin move is exactly one world cell");
            for(UUID id:riders){Actor a=people.get(id);ok(a!=null,"rider must exist");a.y+=dy;a.z+=dz;}
            steps++;return true;
        }
    }
    static boolean move(Actor a,double x,double z,LiftPassengerMotion.Route route){
        var step=LiftPassengerMotion.next(a.x,a.z,x,z,.19,route);
        a.x=step.x();a.z=step.z();
        return route==LiftPassengerMotion.Route.BOARD
            ?LiftPassengerMotion.seatedPrecisely(a.x,a.z,x,z)
            :LiftPassengerMotion.arrived(a.x,a.z,x,z);
    }
    static void oneTrip(List<Actor> actors, LiftPassengerQueue queue,GridLiftCabin cabin,World world,
                        int maxTicks,int expectedArrived){
        for(int tick=0;tick<maxTicks;tick++){
            // Faithful adapter order: approach passengers, tick motor, approach
            // them again. Never confirm a ticket until physically inside/out.
            for(int pass=0;pass<2;pass++){
                for(int floor=0;floor<=1;floor++){
                    List<LiftPassengerQueue.Ticket> waiting=queue.waitingAt(floor);
                    for(int i=0;i<waiting.size();i++){
                        var t=waiting.get(i);
                        Actor a=actors.stream().filter(it->it.id.equals(t.rider())).findFirst().orElseThrow();
                        if(i==0&&cabin.doorsOpen()&&cabin.floor()==floor
                           &&queue.riding().size()<queue.capacity()){
                            a.seat=(a.seat<0?usedSeat(actors,queue,a):a.seat);
                            double targetX=20.5+a.seat;
                            double targetZ=1+cabin.pose().zOffset()+1.5;
                            if(move(a,targetX,targetZ,LiftPassengerMotion.Route.BOARD)){
                                ok(queue.confirmBoarding(a.id,floor,true,world.doors),"actual standing in cabin required");
                                cabin.boardingActivity();
                            }
                        }else{
                            List<LiftQueueLayout.Point> slots=LiftQueueLayout.slots(20,19,30,floor*5,15);
                            var slot=slots.get(i);
                            move(a,slot.x()+.5,slot.z()+.5,LiftPassengerMotion.Route.HALL);
                        }
                    }
                }
                for(var t:List.copyOf(queue.riding())){
                    Actor a=actors.stream().filter(it->it.id.equals(t.rider())).findFirst().orElseThrow();
                    if(cabin.doorsOpen()&&cabin.floor()==t.to()){
                        if(move(a,20.5+a.seat,15.5,LiftPassengerMotion.Route.EXIT)
                           &&a.z>14.8){
                            ok(queue.confirmExit(a.id,t.to(),true,world.doors),"verified exit");
                            a.seat=-1;cabin.boardingActivity();
                        }
                    }
                }
                if(pass==0)cabin.tick(world);
            }
            if(cabin.state()==GridLiftCabin.State.BLOCKED){
                for(Actor a:actors)System.err.println("actor="+a.id+" x="+a.x+" z="+a.z+" y="+a.y+" seat="+a.seat+" status="+queue.ticket(a.id));
                throw new AssertionError("blocked real walking test at tick "+tick+" floor="+cabin.floor()+" pose="+cabin.pose()+": "+cabin.error());
            }
            long arrived=actors.stream().filter(a->queue.ticket(a.id)
                .map(t->t.status()==LiftPassengerQueue.Status.ARRIVED).orElse(false)).count();
            if(arrived==expectedArrived)return;
        }
        throw new AssertionError("No completed real boarding/exit cycle in "+maxTicks+" ticks");
    }
    static int usedSeat(List<Actor> actors,LiftPassengerQueue queue,Actor actor){
        boolean firstReserved=actors.stream().anyMatch(a->!a.id.equals(actor.id)&&a.seat==0&&
            queue.ticket(a.id).map(t->t.status()==LiftPassengerQueue.Status.RIDING).orElse(false));
        return firstReserved?1:0;
    }
    public static void main(String[] args)throws Exception {
        var spots=LiftQueueLayout.slots(20,19,30,0,15);
        ok(spots.get(0).x()!=spots.get(1).x(),"demo NPCs should not spawn stacked");
        var a=new Actor(spots.get(0).x()+.5,15.5);
        var b=new Actor(spots.get(1).x()+.5,15.5);
        var player=new Actor(spots.get(2).x()+.5,15.5);
        var q=new LiftPassengerQueue(0,1,2,10);
        for(Actor v:List.of(a,b,player))q.enqueue(v.id,0,1);
        GridLiftCabin cabin=new GridLiftCabin(0,0,1,0,q);
        var world=new World(q,Map.of(a.id,a,b.id,b,player.id,player));
        // The first TWO villagers must make a trip before the player boards.
        oneTrip(List.of(a,b,player),q,cabin,world,7000,2);
        ok(q.ticket(player.id).orElseThrow().status()==LiftPassengerQueue.Status.WAITING,
            "third rider must wait in the HALL instead of trapping the full cabin");
        oneTrip(List.of(a,b,player),q,cabin,world,7000,3);
        ok(world.closed>=3&&world.openings>=4,"doors closed on real departure and opened at arrivals");
        ok(world.steps>60,"actual cabin steps, not instant teleportation");
        ok(!LiftPassengerMotion.arrived(1,15.5,2,12.5),"not instantly considered inside");
        ok(LiftPassengerMotion.arrived(20.5,12.65,20.5,12.5)
           &&!LiftPassengerMotion.seatedPrecisely(20.5,12.65,20.5,12.5),
           "regression: permissive 0.16 proximity MUST NOT count as completed boarding");
        var align=LiftPassengerMotion.next(3.5,15.5,2.5,12.5,.19,LiftPassengerMotion.Route.BOARD);
        ok(align.z()==15.5&&align.x()<3.5,"must move toward OWN seat laterally before entering door");
        var exit=LiftPassengerMotion.next(2.5,12.5,3.5,15.5,.19,LiftPassengerMotion.Route.EXIT);
        ok(exit.x()==2.5&&exit.z()>12.5,"must exit straight through OWN lane before crossing hallway");
        String adapter=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/PhysicalLiftRuntime.java"));
        String mod=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        ok(adapter.contains("LiftPassengerMotion.Route.BOARD"),"live runtime uses tested boarding route");
        ok(adapter.contains("LiftPassengerMotion.Route.EXIT"),"live runtime uses tested egress route");
        ok(adapter.contains("seat.remove(ticket.rider()); // timed-out boarding"),"timed-out boarding releases seat");
        ok(adapter.contains("queue.waitingAt(floor).size();")&&adapter.contains("spots.get(index).feet()"),
            "demo NPC starts at its own hall slot");
        ok(mod.contains("if(entry==null)break;"),"spawn loop skips physically occupied queue slots");
        // No one loses their boarding opportunity merely because a previous
        // person consumed most of the opening window.
        LiftPassengerQueue slow=new LiftPassengerQueue(0,1,2,4);
        UUID slowA=UUID.randomUUID(),slowB=UUID.randomUUID();
        slow.enqueue(slowA,0,1);slow.enqueue(slowB,0,1);
        GridLiftCabin slowCar=new GridLiftCabin(0,0,1,0,slow);
        GridLiftCabin.WorldPort clearPort=new GridLiftCabin.WorldPort(){
            public boolean doorwayClear(int floor){return true;}
            public boolean doors(int floor,boolean open){return true;}
            public boolean step(GridLiftCabin.Pose from,GridLiftCabin.Pose to,Set<UUID> riders){return true;}
        };
        for(int t=0;t<210;t++)slowCar.tick(clearPort);
        ok(slowCar.doorsOpen()&&slow.waitingAt(0).size()==2,
            "slow first traveller has not timed out before boarding deadline");
        ok(slow.confirmBoarding(slowA,0,true,true),"first slow passenger finally boards");
        slowCar.boardingActivity();
        for(int t=0;t<160;t++)slowCar.tick(clearPort);
        ok(slow.waitingAt(0).size()==1&&slow.waitingAt(0).getFirst().rider().equals(slowB),
            "boarding progress gives the next FIFO head a full new deadline");
        // If someone never boards, cancellation of ticket A must not also
        // cancel B within the very next few ticks.
        LiftPassengerQueue timedOut=new LiftPassengerQueue(0,1,1,4);
        UUID abandoned=UUID.randomUUID(),stillWaiting=UUID.randomUUID();
        timedOut.enqueue(abandoned,0,1);timedOut.enqueue(stillWaiting,0,1);
        GridLiftCabin timeoutCar=new GridLiftCabin(0,0,1,0,timedOut);
        for(int t=0;t<380;t++)timeoutCar.tick(clearPort);
        ok(timedOut.ticket(abandoned).orElseThrow().status()==LiftPassengerQueue.Status.CANCELLED,
            "genuinely unreachable first rider is cancelled after finite timeout");
        ok(timedOut.ticket(stillWaiting).orElseThrow().status()==LiftPassengerQueue.Status.WAITING,
            "timed-out previous head does not instantly cancel the next rider");
        // Temporary hallway traffic must NOT force an immediate emergency stop
        // when the elevator is still parked and the iron doors are closed.
        LiftPassengerQueue hallwayBusy=new LiftPassengerQueue(0,1,1,3);
        hallwayBusy.enqueue(UUID.randomUUID(),0,1);
        GridLiftCabin hallCar=new GridLiftCabin(0,0,1,0,hallwayBusy);
        final boolean[] passageFree={false};
        GridLiftCabin.WorldPort busyPort=new GridLiftCabin.WorldPort(){
            public boolean doorwayClear(int floor){return passageFree[0];}
            public boolean doors(int floor,boolean open){return true;}
            public boolean step(GridLiftCabin.Pose from,GridLiftCabin.Pose to,Set<UUID> ids){return true;}
        };
        for(int t=0;t<100;t++)hallCar.tick(busyPort);
        ok(hallCar.state()==GridLiftCabin.State.BOARDING,
            "opening removes door cells, so a hallway crowd cannot delay opening");
        passageFree[0]=true;
        hallCar.tick(busyPort);
        ok(hallCar.state()==GridLiftCabin.State.BOARDING,
            "temporary corridor obstruction clears and the car opens normally");
        LiftPassengerQueue jamQ=new LiftPassengerQueue(0,1,1,3);
        UUID jamRider=UUID.randomUUID();jamQ.enqueue(jamRider,0,1);
        GridLiftCabin jamCar=new GridLiftCabin(0,0,1,0,jamQ);
        passageFree[0]=false;
        jamCar.tick(busyPort);
        ok(jamQ.confirmBoarding(jamRider,0,true,true),"jam test rider boarded");
        for(int t=0;t<GridLiftCabin.DOORWAY_BLOCK_LIMIT_TICKS*3+100;t++)jamCar.tick(busyPort);
        ok(jamCar.state()==GridLiftCabin.State.BLOCKED,
            "genuine permanently occupied open doorway cannot close and still times out");
        System.out.println("PASS "+checks+" R7.25 real boarding, full-cabin departure, egress, fair deadlines, transient door crowds");
    }
}
