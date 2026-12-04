import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.ElevatorSystem.*;
import java.util.*;

/** Deterministic multi-tower exercise, no Minecraft runtime required. */
public final class CoreScaleTest {
    static int assertions;
    static void check(boolean condition,String message){assertions++;if(!condition)throw new AssertionError(message);}
    public static void main(String[] args){
        Universe world=new Universe();
        List<Shaft> shafts=new ArrayList<>();
        List<Tower> towers=new ArrayList<>();
        for(int i=0;i<8;i++){
            Tower t=world.create(UUID.randomUUID(),"Tower-"+i,new Pos(i*500,85,0),-64,1088);
            check(t.maxFloors==100,"100-floor custom-world math failed");
            check(world.canExpand(t,i*500-40,i*500+40),"safe expansion denied");
            Shaft s=new Shaft(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,0,30,8);
            t.shafts.put(s.id,s);shafts.add(s);towers.add(t);
            for(int j=0;j<80;j++){
                int from=(j*7+i)%30;
                int to=(j*11+17+i)%30;
                if(to==from)to=(from+1)%30;
                s.request(UUID.randomUUID(),from,to);
            }
        }
        check(!world.canExpand(towers.get(0),0,520),"overlapping zone accepted");
        // Shared registry: residents can work in a different tower.
        for(int i=0;i<5000;i++){
            Tower home=towers.get(i%8),work=towers.get((i+3)%8);
            var person=world.population.add("Villager-"+i,home.id,work.id);
            world.population.travel(person.id,work.id,0,20+(i%100));
        }
        check(world.population.alive()==5000,"population count");
        long maxIterations=18000;
        for(int tick=0;tick<maxIterations;tick++){
            world.step(); for(Shaft s:shafts)s.tick(); // Legacy logical engine exercised explicitly; fleet is world-driven.
            if(tick%100==0)for(Shaft s:shafts)check(s.noDoubleDock(),"dock conflict");
            boolean done=true;
            for(Shaft s:shafts)done &= s.arrivedCount()==80;
            if(done)break;
            if(tick==maxIterations-1)throw new AssertionError("queued trips not finished");
        }
        for(Shaft s:shafts){check(s.arrivedCount()==80,"undelivered passenger");check(s.cars.size()==8,"incorrect car limit");}
        check(world.population.people.size()==5000,"identity count");
        for(var p:world.population.people.values())check(p.location==PopulationSystem.Location.WORK,"work commute failed");
        for(Tower t:towers){
            world.tick=18000;
            long money=t.money.balance();world.closeMidnight();
            check(t.money.balance()<=money,"empty-room operating cost invalid");
            long settled=t.money.balance();world.closeMidnight();check(t.money.balance()==settled,"duplicate midnight charge");
        }
        System.out.println("PASS "+assertions+" multi-tower assertions; 8 shafts / 64 cars / 640 rides / 5000 people.");
    }
}
