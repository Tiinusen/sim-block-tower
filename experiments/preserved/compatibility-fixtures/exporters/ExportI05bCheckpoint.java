import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.economy.TreasuryRecord.*;
import java.nio.file.Path;
import java.util.UUID;
import java.util.function.Supplier;
/** Compile against original I0.5b production sources, never I0.6a. */
public final class ExportI05bCheckpoint {
    private static <T>T run(AsyncCommandLane lane,Supplier<Transition<T>> cmd)throws Exception{
        var t=lane.submit(cmd).orElseThrow();long end=System.nanoTime()+10_000_000_000L;
        while(t.state()==AsyncCommandLane.State.QUEUED||t.state()==AsyncCommandLane.State.PERSISTING){lane.pump();if(System.nanoTime()>end)throw new IllegalStateException("deadline");Thread.yield();}
        return t.value();
    }
    public static void main(String[] args)throws Exception{
        UUID core=new UUID(93,1);var tower=new TowerId(core);var player=new Actor(new UUID(93,2),false);var host=new Actor(new UUID(93,3),true);Path source=Path.of(args[0]);
        try(var root=new SimulationRoot(new FileJournal(source))){
            root.towers.issue(host,core,player.player());root.towers.place(player,core,0,"legacy I05b",new Placement(new CellKey("world",0,64,0),Facing.NORTH,new Template(12,5,5,10),new HeightLimits(-64,320)));root.towers.start(host);
            var lane=root.enableRuntime(4);run(lane,()->root.treasury.planOpen(tower,4,64));run(lane,()->root.treasury.planInbound(new Receipt(new UUID(93,4),tower,Kind.INBOUND,new Coins(1,1),"legacy fixture exclusive transfer"),0));lane.stopAccepting();
        }
        try(var root=new SimulationRoot(new FileJournal(source))){root.exportCheckpoint(Path.of(args[1]));}
    }
}
