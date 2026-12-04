import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.Depth;
import java.nio.file.Path;
import java.util.*;
/** Compile with original I0.4b only; active lift leg existed before fleet registration. */
public final class ExportI04bCheckpoint {
    private static UUID id(long n){return new UUID(502,n);}
    public static void main(String[] args)throws Exception{
        try(var r=new SimulationRoot(new FileJournal(Path.of(args[0])))){
            var host=new Actor(id(1),true);var owner=new Actor(id(2),false);var tower=new TowerId(id(3));
            var origin=new CellKey("world",0,64,0);r.towers.issue(host,tower.value(),owner.player());r.towers.place(owner,tower.value(),0,"legacy-person",new Placement(origin,Facing.NORTH,new Template(12,5,5,10),new HeightLimits(-64,320)));r.towers.start(host);
            var lane=r.enableRuntime(8);
            var a=new Node(id(4),tower,new CellKey("world",1,64,0),NodeKind.INTERIOR);var b=new Node(id(5),tower,new CellKey("world",1,69,0),NodeKind.INTERIOR);
            run(lane,()->r.floors.planRegister(tower,1));run(lane,()->r.routes.planNode(a));run(lane,()->r.routes.planNode(b));run(lane,()->r.routes.planEdge(new Edge(id(6),a.id(),b.id(),Mode.LIFT,5,1,true)));
            run(lane,()->r.people.planCreate(id(7),"legacy",Depth.PERSISTENT,a.id()));run(lane,()->r.trips.planStart(id(7),r.people.require(id(7)).revision(),b.id(),Set.of(Mode.LIFT),4096));lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(Path.of(args[0])))){r.exportCheckpoint(Path.of(args[1]));}
    }
    private static <T>void run(com.simblocktower.foundation.journal.AsyncCommandLane lane,java.util.function.Supplier<com.simblocktower.foundation.journal.Transition<T>> plan)throws Exception{
        var t=lane.submit(plan).orElseThrow();while(!lane.idle()){lane.pump();Thread.sleep(1);}if(t.state()!=com.simblocktower.foundation.journal.AsyncCommandLane.State.SUCCEEDED)throw new AssertionError(t.reason());
    }
}
