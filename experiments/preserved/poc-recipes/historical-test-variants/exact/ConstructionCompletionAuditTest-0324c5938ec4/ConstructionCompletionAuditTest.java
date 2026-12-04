import java.util.*;
import com.simblocktower.core.*;
import com.simblocktower.core.ConstructionOrders.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.*;

/** A paid order must not complete while a previously placed block vanished. */
public final class ConstructionCompletionAuditTest {
    static int n;
    static void ok(boolean yes,String label){n++;if(!yes)throw new AssertionError(label);}
    public static void main(String[] args){
        Tower tower=new Universe().create(UUID.randomUUID(),"Audited",new Pos(0,64,8),-64,2048);
        Map<Pos,Material> requested=new LinkedHashMap<>();
        int y=tower.core.y()+1,z=tower.frontZ()+3;
        Pos left=new Pos(-1,y,z),middle=new Pos(0,y,z),right=new Pos(1,y,z);
        requested.put(left,Material.WALL);
        requested.put(middle,Material.WALL);
        requested.put(right,Material.WALL);
        Job paid=ConstructionOrders.enqueue(tower,Type.SHELL,null,0,1000,requested);
        UUID id=paid.id;int crew=paid.crewSlot;long funds=paid.paid;
        Set<Pos> actual=new HashSet<>(requested.keySet());
        WorldView world=new WorldView(){
            public Material read(Pos p){return actual.contains(p)?requested.get(p):Material.AIR;}
            public void put(Pos p,Material m){if(m==Material.AIR)actual.remove(p);else actual.add(p);}
            public boolean canPlace(Pos p,Material m){return !actual.contains(p);}
        };
        for(Cell cell:paid.cells)paid.finished.add(cell.pos());
        ok(paid.complete(),"receipt records three installed cells");
        actual.remove(middle);
        int reopened=ConstructionCompletionAudit.reopenMismatches(paid,
            c->ConstructionCompletionAudit.physicallyMatches(tower,c,world));
        ok(reopened==1,"exactly one missing wall reopened");
        ok(paid.remaining()==1,"same order stays unfinished");
        ok(paid.finished.contains(left)&&paid.finished.contains(right),"valid cells retained");
        ok(!paid.finished.contains(middle),"missing cell back in paid queue");
        ok(paid.id.equals(id)&&paid.crewSlot==crew&&paid.paid==funds,
            "no second payment, worker reassignment or new order ID");
        actual.add(middle);paid.finished.add(middle);
        ok(ConstructionCompletionAudit.reopenMismatches(paid,
            c->ConstructionCompletionAudit.physicallyMatches(tower,c,world))==0,
            "fully physical build may commission");
        paid.commissioned=true;
        actual.remove(left);
        ok(ConstructionCompletionAudit.reopenMismatches(paid,
            c->ConstructionCompletionAudit.physicallyMatches(tower,c,world))==0,
            "maintenance, not the Builder, owns later damage after commissioning");
        ok(paid.complete(),"commissioned receipt preserved for economy and saves");
        System.out.println("PASS "+n+" audited physical completion / missing-cell recovery checks");
    }
}
