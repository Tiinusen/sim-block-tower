import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.Tower;
import java.util.*;

/** Workers may traverse real stairs, but cannot park to build within a rising
 * stair footprint. Tests both the pre-registration construction phase and
 * a completed stair used while a different crew constructs nearby. */
public final class CrewStairWorksitePolicyTest {
    static int checks;
    static void ok(boolean b,String description){checks++;if(!b)throw new AssertionError(description);}
    public static void main(String[] args){
        Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Stair crew sites",new Pos(0,64,8),12000,42);
        var flight=StairwayBlueprint.plan(t,0,0);
        int left=flight.steps().getFirst().block().x(),z=t.frontZ()+TransitSystem.CORRIDOR_STAIR_Z;
        var transit=ConstructionOrders.enqueue(t,ConstructionOrders.Type.TRANSIT,null,0,120,
            Map.of(flight.steps().getFirst().block(),Material.STAIR));
        transit.transitAnchorX=0;
        for(int x=left;x<=left+5;x++){
            ok(!CrewStairWorksitePolicy.safe(t,transit,new Pos(x,65,z)),"prepaid unregistered flight reserves tread line "+x);
            ok(CrewStairWorksitePolicy.safe(t,transit,new Pos(x,65,z-1)),"room-side corridor remains a worksite "+x);
            ok(!CrewStairWorksitePolicy.safe(t,transit,new Pos(x,70,z)),"upper landing cannot become a workshop "+x);
        }
        ok(CrewStairWorksitePolicy.safe(t,transit,new Pos(left-2,65,z)),"unrelated corridor X is still walkable worksite");
        ok(!CrewStairWorksitePolicy.safe(t,null,new Pos(left+1,65,z)),"paid unbuilt flight excludes OTHER shell and room crews");
        var link=new TransitSystem.Link(UUID.randomUUID(),TransitSystem.Type.STAIR,0,0,TransitSystem.Direction.BOTH,true);
        t.transitLinks.put(link.id(),link);
        ok(!CrewStairWorksitePolicy.safe(t,null,new Pos(left+1,65,z)),"completed link protects worksite from other paid crews");
        ok(CrewStairWorksitePolicy.safe(t,null,new Pos(left+1,65,z-1)),"completed flight leaves adjoining walking lane clear");
        ok(CrewStairWorksitePolicy.safe(t,null,new Pos(left+1,78,z)),"far upstairs flight cannot reserve unrelated floors");
        t.transitLinks.clear();
        ok(!CrewStairWorksitePolicy.safe(t,null,new Pos(left+1,65,z)),"paid construction still excludes outsiders after link removal");
        transit.commissioned=true;
        ok(CrewStairWorksitePolicy.safe(t,null,new Pos(left+1,65,z)),"finished and unlinked flight releases all worksite reservations");
        System.out.println("PASS "+checks+" stair worksite isolation, upper landings and crew walkway invariants");
    }
}
