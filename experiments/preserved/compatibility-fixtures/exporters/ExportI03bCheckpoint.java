import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.tower.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Supplier;
/** Build against exact I0.3b source, not the new land v2 implementation. */
public final class ExportI03bCheckpoint {
    static UUID id(long n){return new UUID(808,n);}
    static <T>T run(AsyncCommandLane lane,Supplier<Transition<T>> command)throws Exception{
        var t=lane.submit(command).orElseThrow();while(!lane.idle()){lane.pump();Thread.sleep(1);}return t.value();
    }
    public static void main(String[] args)throws Exception{
        var tower=new TowerId(id(2));var owner=new Actor(id(1),false);var host=new Actor(id(0),true);
        try(var r=new SimulationRoot(new FileJournal(Path.of(args[0])))){
            r.towers.issue(host,tower.value(),owner.player());r.towers.place(owner,tower.value(),0,"legacy-land",new Placement(new CellKey("world",0,64,0),Facing.NORTH,new Template(3,2,2,4),new HeightLimits(-64,320)));r.towers.start(host);
            var lane=r.enableRuntime(8);run(lane,()->r.treasury.planOpen(tower,1,64));run(lane,()->r.treasury.planInbound(new Receipt(id(3),tower,Kind.INBOUND,new Coins(5,0),"fixture"),0));
            run(lane,()->r.land.planPurchase(owner,new LandPurchases.Quote(id(4),tower,owner.player(),1,1,3,3,1000,"legacy-v1")));lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(Path.of(args[0])))){r.exportCheckpoint(Path.of(args[1]));}
    }
}
