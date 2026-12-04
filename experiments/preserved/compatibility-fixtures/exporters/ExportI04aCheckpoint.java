import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import java.nio.file.Path;
import java.util.UUID;
import java.util.List;
/** Compile against original I0.4a only. */
public final class ExportI04aCheckpoint {
    public static void main(String[] args)throws Exception{
        try(var r=new SimulationRoot(new FileJournal(Path.of(args[0])))){
            UUID core=new UUID(90,1);var host=new Actor(new UUID(90,2),true);var owner=new Actor(new UUID(90,3),false);
            var origin=new CellKey("world",0,64,0);r.towers.issue(host,core,owner.player());r.towers.place(owner,core,0,"historical",new Placement(origin,Facing.NORTH,new Template(12,5,5,10),new HeightLimits(-64,320)));r.towers.start(host);
            var lane=r.enableRuntime(8);var section=new Section(new UUID(90,4),new TowerId(core),Kind.RECEPTION,Policy.STRICT,List.of(new Spec(origin,"stone",List.of())));
            var t=lane.submit(()->r.builds.planRegister(section)).orElseThrow();while(!lane.idle()){lane.pump();Thread.sleep(1);}if(t.state()!=com.simblocktower.foundation.journal.AsyncCommandLane.State.SUCCEEDED)throw new AssertionError(t.reason());lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(Path.of(args[0])))){r.exportCheckpoint(Path.of(args[1]));}
    }
}
