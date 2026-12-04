import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;

/** Future tablets and legacy blueprint purchases must share one footprint. */
public class TransitPlacementPolicyTest {
 static int checks;
 static void ok(boolean b,String message){checks++;if(!b)throw new AssertionError(message);}
 static Tower tower(){Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Placement",new Pos(0,64,8),15000,50);t.minX=-20;t.maxX=20;return t;}
 public static void main(String[] args){
  Tower t=tower();
  ok(TransitPlacementPolicy.valid(t,0,-12),"ordinary corridor flight permitted");
  ok(!TransitPlacementPolicy.valid(t,0,0),"lobby entrance kept free");
  ok(TransitPlacementPolicy.valid(t,1,0),"upper floor may align above lobby when no lobby doorway");
  Room lift=new Room(UUID.randomUUID(),Kind.ELEVATOR_SERVICE,-14,0);
  t.rooms.put(lift.id,lift);
  ok(!TransitPlacementPolicy.valid(t,0,-12),"flight may not intersect elevator on lower floor");
  ok(TransitPlacementPolicy.valid(t,1,-12),"lift on unrelated lower floor does not own upper corridor");
  t.rooms.clear();
  var link=new TransitSystem.Link(UUID.randomUUID(),TransitSystem.Type.STAIR,-12,0,TransitSystem.Direction.BOTH,true);
  t.transitLinks.put(link.id(),link);
  ok(TransitPlacementPolicy.snapX(t,1,-10)==-12,"snap to adjacent-floor flight");
  ok(TransitPlacementPolicy.snapX(t,0,10)==10,"do not snap to far away flight");
  ok(!TransitPlacementPolicy.valid(t,0,-9),"neighbouring stair overlap denied");
  ok(TransitPlacementPolicy.valid(t,0,12),"distant stair remains available");
  var below=StairwayBlueprint.plan(t,-1,-12);
  var above=StairwayBlueprint.plan(t,0,-12);
  ok(below.supports().isEmpty()&&above.supports().isEmpty(),"open stair treads have no full-block supports");
  ok(below.steps().getFirst().block().z()==t.frontZ()+15,"glass-side corridor lane");
  ok(above.lowerLanding().z()==t.frontZ()+14,"walking lane remains free");
  System.out.println("PASS "+checks+" transit footprint, snapping, elevator separation and open stairs checks");
 }
}
