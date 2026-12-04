import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import java.nio.file.Path;
import java.util.UUID;
/** Build against unmodified I0.3a sources only. Historical Start has no anchor event. */
public final class ExportI03aCheckpoint {
    public static void main(String[] args)throws Exception{
        try(var r=new SimulationRoot(new FileJournal(Path.of(args[0])))){
            var host=new Actor(new UUID(73,1),true);var player=new Actor(new UUID(73,2),false);var core=new UUID(73,3);
            r.towers.issue(host,core,player.player());r.towers.place(player,core,0,"legacy-started",new Placement(new CellKey("world",0,80,0),Facing.NORTH,new Template(11,18,5,10),new HeightLimits(-64,320)));r.towers.start(host);
            r.exportCheckpoint(Path.of(args[1]));
        }
    }
}
