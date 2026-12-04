import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.core.Ids.TowerId;
import java.nio.file.Path;
import java.util.UUID;
/** Compile against original I0.5a source only. */
public final class ExportI05aCheckpoint {
    public static void main(String[] args)throws Exception{
        try(var root=new SimulationRoot(new FileJournal(Path.of(args[0])))){
            var core=new UUID(90,1);var player=new Actor(new UUID(90,2),false);var host=new Actor(new UUID(90,3),true);
            root.towers.issue(host,core,player.player());root.towers.place(player,core,0,"legacy",new Placement(new CellKey("world",0,64,0),Facing.NORTH,new Template(12,5,5,10),new HeightLimits(-64,320)));root.towers.start(host);
            root.exportCheckpoint(Path.of(args[1]));
        }
    }
}
