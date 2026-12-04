import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.Tower;
import java.util.*;
public final class ReceptionPlanTest {
 static int checks;
 static void ok(boolean yes,String why){checks++;if(!yes)throw new AssertionError(why);}
 public static void main(String[] args){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Studio",new Pos(44,72,-18),8000,50);
  var f=ReceptionPlan.fixtures(t);
  var positions=new HashSet<Pos>();for(var cell:f){ok(positions.add(cell.pos()),"no overlapping fixtures");
   ok(Math.abs(cell.pos().x()-t.core.x())<=2&&Math.abs(cell.pos().z()-t.core.z())<=2,"5x5 footprint");
   ok(cell.pos().y()>t.core.y()&&cell.pos().y()<=t.core.y()+4,"pitch 5");}
  ok(!positions.contains(ReceptionPlan.treasury(t)),"real treasury chest never replaced");
  ok(f.stream().noneMatch(x->x.kind().name().contains("BLUEPRINT")),"old blueprint inventory retired");
  ok(f.stream().filter(x->x.kind()==ReceptionPlan.Cell.REGISTER).count()==4,"four distinct counters");
  ok(f.stream().filter(x->x.kind()==ReceptionPlan.Cell.GATE_OPEN).count()==2,"two hall access gates");
  ok(f.stream().filter(x->x.kind()==ReceptionPlan.Cell.AVAILABLE_KEYS).count()==1,"one available key barrel");
  ok(f.stream().filter(x->x.kind()==ReceptionPlan.Cell.RETURNED_KEYS).count()==1,"one returned key barrel");
  ok(f.stream().filter(x->x.kind()==ReceptionPlan.Cell.LAMP).count()==1,"center ceiling light");
  ok(f.stream().filter(x->x.kind()==ReceptionPlan.Cell.CORNER_POST).count()==4,
      "one spruce fence block per reception corner at Y2");
  for(int dx=-1;dx<=1;dx++)for(int dz:new int[]{-2,2}){
    Pos at=t.core.plus(dx,3,dz);
    ok(f.stream().anyMatch(x->x.pos().equals(at)&&x.kind()==ReceptionPlan.Cell.OAK_WALL),
        "former blueprint-barrel wall cell restored at "+at);
  }

  for(String role:List.of("cashier","builder","maintenance","checkin")){
   Pos station=ReceptionPlan.station(t,role);
   ok(!positions.contains(station),"staff standing position must be free for "+role);
   ok(!station.equals(ReceptionPlan.treasury(t)),"do not stand in treasury");
  }
  ok(LobbyEntrance.STARTER_HALF_WIDTH>=5,"wider land holds reception and queue");
  System.out.println("PASS "+checks+" reception plan geometry, inventory stations and safe core placement checks");
 }
}
