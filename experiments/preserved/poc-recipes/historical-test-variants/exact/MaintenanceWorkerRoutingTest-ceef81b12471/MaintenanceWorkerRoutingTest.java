import com.simblocktower.core.*;
import com.simblocktower.core.TowerWorld.Tower;
import com.simblocktower.core.TransitSystem.*;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.minecraft.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import java.util.*;

/** Real adapter transport of a *persistent* worker, unlike disposable
 * evacuation passengers. No teleport, no absent lift-stop shortcuts.
 */
public class MaintenanceWorkerRoutingTest {
    static int checked;
    static void ok(boolean b,String why){checked++;if(!b)throw new AssertionError(why);}
    public static void main(String[] args){
        Tower t=TowerVisitorTrafficTest.t();ServerLevel l=new ServerLevel();
        TowerVisitorTrafficTest.fill(l,t,0);TowerVisitorTrafficTest.fill(l,t,1);
        TowerVisitorTrafficTest.lobby(l,t);
        var fleet=TowerVisitorTrafficTest.shaft(l,t,Kind.ELEVATOR_STANDARD,10,List.of(0,1),1);
        TowerVisitorTraffic controller=new TowerVisitorTraffic();
        Villager worker=TowerVisitorTrafficTest.spawn(l,t,0,0);
        controller.assignWorker(t,worker,new Node(1,15));
        boolean rode=false;
        for(int tick=0;tick<6000&&!controller.takeWorkerArrival(worker.getUUID());tick++){
            fleet.tick(l.getServer());controller.tick(l,Map.of(t.id,t),Map.of(fleet.shaftId,fleet),tick);
            rode|=fleet.controls(worker.getUUID());
        }
        ok(rode,"maintenance worker must use an actual cabin");
        ok(worker.isAlive(),"worker remains alive at destination, never despawns");
        System.out.println("Maintenance ride physics: teleportCalls="+worker.teleports+", physicalSteps="+worker.moves+", Y="+worker.getY());
        ok(worker.moves>10,"corridor walking is physical; cabin uses its own passenger mover");
        ok(Math.abs(worker.getY()-(t.core.y()+6))<.2,"physical upper landing");
        controller.assignWorker(t,worker,new Node(0,0));
        boolean home=false;
        for(int tick=6000;tick<13000;tick++){
            fleet.tick(l.getServer());controller.tick(l,Map.of(t.id,t),Map.of(fleet.shaftId,fleet),tick);
            if(controller.takeWorkerArrival(worker.getUUID())){home=true;break;}
        }
        ok(home&&worker.isAlive()&&worker.getY()<t.core.y()+2,"worker physically returns to reception");
        ok(worker.moves>20,"worker walked during both journeys");
        // Floor-0 tasks must end AT THE HALL, not trigger the public-visitor
        // exit/despawn path (which left a worker outside the entrance arch).
        controller.assignWorker(t,worker,new Node(0,-2));
        boolean floorZeroTask=false;
        for(int tick=13000;tick<17000;tick++){
            fleet.tick(l.getServer());controller.tick(l,Map.of(t.id,t),Map.of(fleet.shaftId,fleet),tick);
            if(controller.takeWorkerArrival(worker.getUUID())){floorZeroTask=true;break;}
        }
        ok(floorZeroTask,"worker reaches floor 0 repair destination");
        ok(worker.isAlive()&&worker.getZ()>=t.frontZ()+14&&worker.getZ()<t.frontZ()+16,
            "worker remains inside the tower corridor rather than walking out the lobby exit");
        ok(Math.abs(worker.getX()+1.5)<2.0,"worker reached chosen floor-0 X location");
        System.out.println("PASS "+checked+" maintenance worker: physical cabin transit, persistent identity, return trip and floor-0 worksite");
    }
}
