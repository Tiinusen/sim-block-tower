import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.core.Ids.TowerId;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.core.Ids.CellKey;
import java.nio.file.Path;
import java.util.UUID;
/** Compile against unmodified I0.6b only. */
public final class ExportI06bCheckpoint {
    public static void main(String[] args)throws Exception{
        try(var r=new SimulationRoot(new FileJournal(Path.of(args[0])))){
            var host=new Actor(new UUID(905,0),true);var member=new Actor(new UUID(905,101),false);var core=new UUID(905,1);
            r.towers.issue(host,core,member.player());r.towers.place(member,core,0,"migration",new Placement(new CellKey("world",32,64,0),Facing.NORTH,new Template(12,5,5,10),new HeightLimits(-64,320)));r.towers.start(host);
            var lane=r.enableRuntime(8);var t=lane.submit(()->r.treasury.planOpen(new TowerId(core),4,64)).orElseThrow();while(!lane.idle()){lane.pump();Thread.sleep(1);}if(!t.value())throw new AssertionError("treasury open");lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(Path.of(args[0])))){r.exportCheckpoint(Path.of(args[1]));}
    }
}
